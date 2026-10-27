"""Export aggregate lab verification evidence without identities, credentials or bodies."""
from pathlib import Path
import csv,json,collections

workspace=Path(__file__).resolve().parents[2]
run=workspace/'.local/step4-run'
rows=json.loads((run/'http-results.json').read_text(encoding='utf-8'))
output=[]
for row in rows:
    status=row['status']
    if status==404 and row['role']=='web' and row['scenario'] in {
        'admin_product_form','admin_product_create','admin_order_status','as_list',
        'as_accept','admin_coupon_update','as_actual_transition'}:
        outcome='expected-role-boundary'
    elif status==500 and row['scenario']=='event_details_missing_schema':
        outcome='existing-schema-gap-ORA00942'
    elif status==500 and row['scenario']=='product_search':
        outcome='existing-empty-result-failure-image-fixture-absent'
    elif status==500 and row['role']=='baseline' and row['scenario']=='attachment_download':
        outcome='baseline-legacy-directory-unavailable'
    elif status in (200,302):
        outcome='response-observed-check-db-evidence-for-write-success'
    else:
        outcome='unexpected-failure'
    output.append({k:row.get(k,'') for k in ('role','scenario','status','response_type','oracle_codes','uploaded','admin_ui_branch')})
    output[-1]['outcome']=outcome
with (workspace/'docs/admin-server-separation-step4-results.csv').open('w',encoding='utf-8-sig',newline='') as file:
    writer=csv.DictWriter(file,fieldnames=list(output[0]));writer.writeheader();writer.writerows(output)
before=json.loads((run/'before.json').read_text())
after=json.loads((run/'after.json').read_text())
drift=[name for name in before if before[name]!=after[name]]
summary={'observations':len(rows),'statusCounts':dict(collections.Counter(r['status'] for r in rows)),
         'unexpectedHttpFailures':sum(r['outcome']=='unexpected-failure' for r in output),
         'tableCountsRestored':all(before[t]['count']==after[t]['count'] for t in before),
         'beforeRows':sum(v['count'] for v in before.values()),'afterRows':sum(v['count'] for v in after.values()),
         'contentDriftTables':drift,'allOriginalContentsVerified':not drift}
(run/'summary.json').write_text(json.dumps(summary,indent=2),encoding='utf-8')
print(json.dumps(summary))
