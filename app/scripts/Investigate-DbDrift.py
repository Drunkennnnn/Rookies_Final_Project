"""Create fresh SELECT-only investigation evidence; never overwrite the step4 run.

Requires the local Java 8 tools, cached Oracle/Gson JARs and local settings.
No application handlers or fixture-writing modes are invoked.
"""
from pathlib import Path
import collections
import hashlib
import json
import re
import subprocess
import uuid

ROOT = Path(__file__).resolve().parents[2]
OLD = ROOT / '.local/step4-run'
OUT = ROOT / ('.local/db-drift-' + uuid.uuid4().hex[:12])
OUT.mkdir()  # Refuse reuse/collisions.
JDK = next(path for path in (ROOT/'.local/tooling/jdk8').iterdir() if path.is_dir())
LIBS = [ROOT/'.local/m2/com/oracle/database/jdbc/ojdbc8/21.5.0.0/ojdbc8-21.5.0.0.jar',
        ROOT/'.local/m2/com/google/code/gson/gson/2.8.2/gson-2.8.2.jar']
CLASSES = OUT/'classes'
CLASSES.mkdir()
SOURCE = ROOT/'app/scripts/InvestigateDbDrift.java'


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def receipt():
    files = [path for path in OLD.rglob('*') if path.is_file()]
    files.append(ROOT/'.local/step4-db-overview.tsv')
    for folder in ('tomcat-web', 'tomcat-admin', 'step4-baseline-tomcat'):
        files.extend(path for path in (ROOT/'.local'/folder).rglob('*.log'))
    return {path.relative_to(ROOT).as_posix(): digest(path) for path in sorted(files)}


original_receipt = receipt()
(OUT/'input-receipt.json').write_text(json.dumps(original_receipt, indent=2), encoding='utf-8')
classpath = ';'.join(map(str, LIBS))
subprocess.run([str(JDK/'bin/javac.exe'), '-encoding', 'UTF-8', '-cp', classpath,
                '-d', str(CLASSES), str(SOURCE)], check=True)
runtime_classpath = str(CLASSES) + ';' + classpath
for encoding in ('UTF-8', 'MS949'):
    result = subprocess.check_output([str(JDK/'bin/java.exe'), '-Dfile.encoding='+encoding,
                                      '-cp', runtime_classpath, 'InvestigateDbDrift', '--self-test'])
    (OUT/('self-test-'+encoding+'.json')).write_bytes(result)
self_tests = [json.loads((OUT/('self-test-'+encoding+'.json')).read_text(encoding='ascii'))
              for encoding in ('UTF-8', 'MS949')]
assert self_tests[0] == self_tests[1], 'Explicit UTF-8 serialization unexpectedly depends on default encoding'
assert all(value is True for key,value in self_tests[0].items() if key!='syntheticUtf8Signature')
subprocess.run([str(JDK/'bin/java.exe'), '-cp', runtime_classpath, 'InvestigateDbDrift',
                str(ROOT/'app/common/src/main/resources/config/spring/context-datasource.xml'),
                str(OLD), str(OUT)], check=True)

manifest = json.loads((OLD/'fixtures.json').read_text(encoding='utf-8'))
owned = {actor['id'] for actor in manifest['actors']}
actor_evidence = json.loads((OLD/'actor-db-evidence.json').read_text(encoding='utf-8'))
owned.update(actor['newGoodsId'] for actor in actor_evidence.values() if actor['newGoodsId'])
log_summary = []
for folder in ('tomcat-web', 'tomcat-admin', 'step4-baseline-tomcat'):
    text = (ROOT/'.local'/folder/'stdout.log').read_bytes().decode('utf-8', errors='replace')
    hits = list(re.finditer(r'\bUPDATE\s+(MEMBER|GOODS)\b', text, re.I))
    for index, hit in enumerate(hits):
        end = hits[index+1].start() if index+1 < len(hits) else len(text)
        segment = text[hit.start():min(end, hit.start()+5000)]
        table = hit[1].upper()
        # Restrict to this statement's WHERE clause, ending before the next SQL.
        next_sql = re.search(r'\n(?:\d{4}-[^\n]*\s)?(?:SELECT|INSERT|DELETE)\s', segment, re.I)
        if next_sql:
            segment = segment[:next_sql.start()]
        where = re.search(r'\bWHERE\s+'+table+r'_NO\s*=\s*\x27?(\d+)\x27?', segment, re.I)
        scope = ('known-test-identifier' if int(where[1]) in owned else 'outside-known-test-identifiers') if where else 'unresolved-where-or-bind'
        # No SQL text, IDs, account values or bind values leave memory.
        log_summary.append({'source': folder, 'table': table, 'scope': scope})
(OUT/'sql-scope-summary.json').write_text(json.dumps(log_summary, indent=2), encoding='utf-8')
settings_paths = [ROOT/'app/common/src/main/resources/config/spring/context-datasource.xml',
                  ROOT/'.local/step4-baseline/app/src/main/resources/config/spring/context-datasource.xml']
baseline = json.loads((ROOT/'.local/app-baseline-manifest.json').read_text(encoding='utf-8'))
original_config_hash = next(row['sha256'] for row in baseline if row['path']=='src/main/resources/config/spring/context-datasource.xml')
config_summary = {'currentAndBaselineSettingsByteEqual': digest(settings_paths[0]) == digest(settings_paths[1]),
                  'currentSettingsMatchOriginalImport': digest(settings_paths[0]) == original_config_hash,
                  'historicalDatabaseIdentityRecorded': False}
(OUT/'settings-equality.json').write_text(json.dumps(config_summary, indent=2), encoding='utf-8')
assert original_receipt == receipt(), 'Original evidence changed during read-only analysis'
(OUT/'preservation-result.json').write_text(json.dumps({'originalEvidenceUnchanged': True,
    'filesChecked':len(original_receipt),'defaultEncodingSelfTestEquivalent':True}, indent=2), encoding='utf-8')
report = json.loads((OUT/'database-investigation.json').read_text(encoding='utf-8'))
historical_columns = collections.defaultdict(list)
overview = ROOT/'.local/step4-db-overview.tsv'
for line in overview.read_text(encoding='utf-8').splitlines():
    fields = line.split('\t')
    if fields[0]=='COLUMN':
        historical_columns[fields[1]].append((fields[2],fields[3]))
column_comparison = {'overviewPredatesBeforeSnapshot':overview.stat().st_mtime <= (OLD/'before.json').stat().st_mtime,
                     'suspectTableColumnOrderAndTypesMatch':{}}
for name in ('GOODS','MEMBER'):
    current=[(item['name'],item['type']) for item in report['tables'][name]['columns']]
    column_comparison['suspectTableColumnOrderAndTypesMatch'][name] = current == historical_columns[name]
(OUT/'historical-column-comparison.json').write_text(json.dumps(column_comparison,indent=2),encoding='utf-8')
print('EVIDENCE_DIRECTORY='+str(OUT.relative_to(ROOT)))
print('Repeated snapshot stable tables:', sum(t['sameReadOnlySnapshotStable'] for t in report['tables'].values()))
print('Current differs from original before:', [name for name,t in report['tables'].items() if not t['matchesStoredBefore']])
print('Current differs from stored after:', [name for name,t in report['tables'].items() if not t['matchesStoredAfter']])
print('Logged update scope:', dict(collections.Counter(row['scope'] for row in log_summary)))
print('Existing evidence preserved:', len(original_receipt), 'files')
