"""Validate packaged WAR ownership, shared assets and actual Spring mapping reports."""
from pathlib import Path
from collections import Counter
import csv
import io
import zipfile
import argparse

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--build-root', type=Path, default=Path(__file__).resolve().parents[1])
parser.add_argument('--reports-dir', type=Path)
args = parser.parse_args()
project = args.build_root.resolve()
workspace = project
reports = args.reports_dir or workspace / '.local/mvc-verification'
with (workspace / 'docs/admin-server-separation-deployment.csv').open(encoding='utf-8-sig', newline='') as handle:
    plan = list(csv.DictReader(handle))
assert len(plan) == 141
all_routes = set()
shared_routes = None
for role, expected_count in [('web', 98), ('admin', 141)]:
    expected = {(row['URL'], row['HTTP methods'], row['Controller'] + '.' + row['Method'])
                for row in plan if row[role] == 'yes'}
    report = reports / (role + '-mappings.tsv')
    actual = []
    for line in report.read_text(encoding='utf-8').splitlines():
        actual_role, path, verbs, handler = line.split('\t')
        assert actual_role == role
        actual.append((path, verbs, handler))
    assert len(actual) == expected_count and len(actual) == len(set(actual))
    assert set(actual) == expected, role + ' runtime mappings differ from deployment plan'
    all_routes |= expected
    shared_routes = expected if shared_routes is None else shared_routes & expected
    with zipfile.ZipFile(project / role / 'target' / (role + '.war')) as war:
        class_entries = [name for name in war.namelist() if name.endswith('.class') and name.startswith('WEB-INF/classes/')]
        classes = [name[len('WEB-INF/classes/'):] for name in class_entries]
        for name in war.namelist():
            if name.startswith('WEB-INF/lib/stu-') and name.endswith('.jar'):
                with zipfile.ZipFile(io.BytesIO(war.read(name))) as jar:
                    classes.extend(path for path in jar.namelist() if path.endswith('.class'))
        assert not [name for name, count in Counter(classes).items() if count > 1], role + ' contains duplicate application classes'
        admin_classes = {'AdminMainController', 'AdminCouponController', 'AdminEventController', 'AdminServerController', 'AdminGoodsController', 'AdminLoginController', 'AdminNoticeController'}
        packaged_admin = {Path(name).stem for name in classes} & admin_classes
        assert packaged_admin == (admin_classes if role == 'admin' else set())
        for asset in (project / 'shared-web/src/main/webapp').rglob('*'):
            if not asset.is_file():
                continue
            relative = asset.relative_to(project / 'shared-web/src/main/webapp').as_posix()
            if relative in ('index.jsp', 'WEB-INF/web.xml', 'META-INF/MANIFEST.MF'):
                continue
            override = project / role / 'src/main/webapp' / relative
            expected_asset = override if override.is_file() else asset
            assert war.read(relative) == expected_asset.read_bytes(), role + ' asset mismatch: ' + relative
        assert war.read('WEB-INF/web.xml') == (project / role / 'src/main/webapp/WEB-INF/web.xml').read_bytes()
        assert war.read('index.jsp') == (project / role / 'src/main/webapp/index.jsp').read_bytes()
    print('PASS:', role, expected_count, 'runtime mappings, class ownership, assets and module web.xml/index')
    with zipfile.ZipFile(project / role / 'target' / (role + '.war')) as war:
        login_jsp = 'WEB-INF/views/admin/adminLogin.jsp'
        assert (login_jsp in war.namelist()) == (role == 'admin')
        if role == 'admin':
            assert war.read(login_jsp) == (project / 'admin/src/main/webapp' / login_jsp).read_bytes()
assert len(all_routes) == 141 and len(shared_routes) == 98
print('PASS: union=141; shared=98; admin-only=43; original mappings retained; auth JSP admin-only')
