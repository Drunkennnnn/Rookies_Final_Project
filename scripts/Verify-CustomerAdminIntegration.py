"""Offline integration preparation: isolated build, JUnit, real MVC registration and WAR checks.

Never starts the application, connects to Oracle, applies SQL or invokes external APIs.
Requires the existing offline Maven repository and a Java 8 JDK.
"""
import argparse
import csv
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import xml.etree.ElementTree as ET


def main():
    root = Path(__file__).resolve().parents[1]
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--java-home', type=Path, required=True)
    parser.add_argument('--maven', type=Path, required=True)
    parser.add_argument('--repository', type=Path, default=root / '.local/m2')
    parser.add_argument('--output', type=Path, required=True,
                        help='New directory under .local; existing directories are never overwritten.')
    args = parser.parse_args()
    output = args.output.resolve()
    if not output.is_relative_to((root / '.local').resolve()):
        parser.error('--output must be under this repository .local directory')
    output.mkdir(parents=True, exist_ok=False)
    build = output / 'source'
    build.mkdir()
    manifest = {}
    for module in ('', 'common', 'shared-web', 'web', 'admin'):
        sources = [root / module / 'pom.xml']
        if module:
            sources += [p for p in (root / module / 'src').rglob('*') if p.is_file()]
        for source in sources:
            relative = source.relative_to(root)
            target = build / relative
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(source, target)
            manifest[relative.as_posix()] = hashlib.sha256(source.read_bytes()).hexdigest()
    (build / 'docs').mkdir()
    shutil.copy2(root / 'docs/admin-server-separation-deployment.csv', build / 'docs')
    java_home = args.java_home.resolve()
    java = str(java_home / 'bin/java.exe')
    javac = str(java_home / 'bin/javac.exe')
    repository = args.repository.resolve()
    env = dict(os.environ, JAVA_HOME=str(java_home))
    env['PATH'] = str(java_home / 'bin') + os.pathsep + env.get('PATH', '')

    def run(name, command, cwd=build):
        with (output / (name + '.log')).open('w', encoding='utf-8') as log:
            result = subprocess.run([str(x) for x in command], cwd=cwd, env=env,
                                    stdout=log, stderr=subprocess.STDOUT)
        if result.returncode:
            raise RuntimeError(name + ' failed; inspect local log: ' + str(output / (name + '.log')))
        print('PASS:', name, flush=True)

    run('java-version', [java, '-version'])
    run('maven-version', [args.maven.resolve(), '-version'])
    run('build', [args.maven.resolve(), '-o', '-f', build / 'pom.xml',
                  '-Dmaven.repo.local=' + str(repository), '-DskipTests', 'package'])
    provided = repository / 'javax/servlet/servlet-api/2.5/servlet-api-2.5.jar'
    junit = repository / 'junit/junit/4.7/junit-4.7.jar'
    classpath = os.pathsep.join(str(x) for x in [
        build / 'admin/target/test-classes', build / 'admin/target/classes',
        build / 'admin/target/admin/WEB-INF/lib/*', provided, junit])
    run('tests', [java, '-Dintegration.sourceRoot=' + str(build), '-cp', classpath,
                  'org.junit.runner.JUnitCore', 'stu.admin.login.AdminLoginTest',
                  'stu.admin.main.OrderProcessingTest', 'stu.claims.ClaimServiceTest',
                  'stu.admin.main.AdminReadCompatibilityTest', 'stu.admin.main.AdminBrowserRegressionTest',
                  'stu.admin.notice.AdminNoticeTest'])
    run('compile-mapping-verifier', [javac, '-encoding', 'UTF-8', '-cp', classpath,
                                    '-d', output, root / 'scripts/VerifyMvcMappings.java'])
    for role in ('web', 'admin'):
        controllers = []
        modules = ['shared-web'] + (['admin'] if role == 'admin' else [])
        for module in modules:
            for source in sorted((build / module / 'src/main/java').rglob('*.java')):
                text = source.read_text(encoding='utf-8-sig')
                if re.search(r'@Controller\b', text):
                    package = re.search(r'package\s+([\w.]+)\s*;', text).group(1)
                    controllers.append(package + '.' + source.stem)
        role_cp = os.pathsep.join(str(x) for x in [output,
            build / role / 'target' / role / 'WEB-INF/classes',
            build / role / 'target' / role / 'WEB-INF/lib/*', provided])
        run(role + '-mappings', [java, '-cp', role_cp, 'VerifyMvcMappings', role,
                                output / (role + '-mappings.tsv'), *controllers])
    run('deployment', [sys.executable, root / 'scripts/Verify-Deployment.py',
                       '--build-root', build, '--reports-dir', output])

    # Check executable mapper IDs and literal DAO references without connecting to DB.
    statements = set()
    for mapper in (build / 'common/src/main/resources/mapper').rglob('*_SQL.xml'):
        xml = ET.parse(mapper).getroot()
        for node in xml:
            if node.tag in ('select', 'insert', 'update', 'delete'):
                key = xml.attrib['namespace'] + '.' + node.attrib['id']
                if key in statements:
                    raise AssertionError('Duplicate mapper statement: ' + key)
                statements.add(key)
    references = set()
    for source in (build / 'common/src/main/java').rglob('*.java'):
        text = re.sub(r'/\*.*?\*/|//[^\n]*', '', source.read_text(encoding='utf-8-sig'), flags=re.S)
        references.update(re.findall(r'\b(?:selectOne|selectList|insert|update|delete)\s*\(\s*"(\w+\.\w+)"', text))
    missing = sorted(references - statements)
    # Existing inactive DAO methods: no mapped controller calls them. Do not invent
    # authentication SQL or change diagnostic behavior to make this scan green.
    inactive_legacy = ['login.logout', 'login.selectFindId2', 'login.selectFindPw2']
    if missing != inactive_legacy:
        raise AssertionError('Unresolved literal mapper IDs: ' + ', '.join(missing))
    print('PASS: literal mapper scan;', len(references), 'references;',
          len(missing), 'documented inactive legacy references remain', flush=True)
    # Diagnostic placeholder expressions and protected flows must remain byte-identical.
    baseline = 'c347830'
    protected = [
        'shared-web/src/main/java/stu/member/login/LoginController.java',
        'shared-web/src/main/java/stu/member/join/JoinController.java',
        'shared-web/src/main/java/stu/commom/controller/CommonController.java',
        'admin/src/main/java/stu/admin/server/AdminServerController.java',
        'common/src/main/java/stu/common/util/FileUtils.java',
    ]
    tracked = set(subprocess.check_output(['git', 'ls-files'], cwd=root).decode('utf-8').splitlines())
    for relative in protected:
        if relative not in tracked:
            raise AssertionError('Protected path missing: ' + relative)
        before = subprocess.check_output(['git', 'show', baseline + ':' + relative], cwd=root)
        # Git stores LF; working tree may use CRLF.
        if before.replace(b'\r\n', b'\n') != (root / relative).read_bytes().replace(b'\r\n', b'\n'):
            raise AssertionError('Protected diagnostic flow changed: ' + relative)
    for relative in manifest:
        if relative.startswith('common/src/main/resources/mapper/') and relative in tracked:
            before = subprocess.check_output(['git', 'show', baseline + ':' + relative], cwd=root).decode('utf-8-sig')
            after = (root / relative).read_text(encoding='utf-8-sig')
            if re.findall(r'\$\{[^}]+\}', before) != re.findall(r'\$\{[^}]+\}', after):
                raise AssertionError('Existing SQL substitution changed: ' + relative)
    for relative, digest in manifest.items():
        if hashlib.sha256((root / relative).read_bytes()).hexdigest() != digest:
            raise AssertionError('Source changed during verification: ' + relative)
    (output / 'manifest.json').write_text(json.dumps(manifest, indent=2), encoding='utf-8')
    (output / 'summary.json').write_text(json.dumps({
        'source_files': len(manifest), 'literal_mapper_references': len(references),
        'mapper_statements': len(statements), 'diagnostic_baseline': baseline,
        'unresolved_inactive_legacy_mapper_references': missing,
        'customer_latest_identified': False, 'oracle_executed': False,
        'http_executed': False, 'browser_executed': False,
        'build_root': str(build), 'protected_flows': protected,
    }, indent=2), encoding='utf-8')
    print('PASS: source manifest and diagnostic preservation; no Oracle/HTTP/browser executed', flush=True)


if __name__ == '__main__':
    main()
