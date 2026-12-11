"""Compile/render the packaged admin JSPs in a temporary loopback Tomcat; no DB."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import time
import urllib.request
import zipfile

p = argparse.ArgumentParser(description=__doc__)
p.add_argument('--build-root', type=Path, required=True)
p.add_argument('--java-home', type=Path, required=True)
p.add_argument('--tomcat-home', type=Path, required=True)
p.add_argument('--output', type=Path, required=True)
a = p.parse_args()
root = Path(__file__).resolve().parents[1]
output = a.output.resolve()
assert output.is_relative_to((root / '.local').resolve())
output.mkdir(parents=True, exist_ok=False)
webapp, base = output / 'webapp', output / 'tomcat'
shutil.copytree(a.tomcat_home / 'conf', base / 'conf')
with zipfile.ZipFile(a.build_root / 'admin/target/admin.war') as war:
    for name in war.namelist():
        if name.startswith(('WEB-INF/lib/', 'WEB-INF/views/board/notice')) and not name.endswith('/'):
            target = webapp / name
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(war.read(name))
(webapp / 'WEB-INF/web.xml').write_text('<web-app xmlns="http://xmlns.jcp.org/xml/ns/javaee" version="3.1"/>')
classes = output / 'classes'
classes.mkdir()
cp = os.pathsep.join(map(str, [classes, a.tomcat_home.resolve() / 'lib/*', a.tomcat_home.resolve() / 'bin/tomcat-juli.jar']))
hidden = getattr(subprocess, 'CREATE_NO_WINDOW', 0)
subprocess.run([str(a.java_home / 'bin/javac.exe'), '-encoding', 'UTF-8', '-cp', cp,
                '-d', str(classes), str(root / 'scripts/NoticeJspFixture.java')], check=True, creationflags=hidden)
with (output / 'tomcat.log').open('w', encoding='utf-8') as log:
    server = subprocess.Popen([str(a.java_home / 'bin/java.exe'), '-Dfile.encoding=UTF-8', '-cp', cp,
        'NoticeJspFixture', str(base), str(webapp)], stdout=log, stderr=subprocess.STDOUT, creationflags=hidden)
    try:
        deadline = time.monotonic() + 40
        while not (base / 'port.txt').exists():
            if server.poll() is not None or time.monotonic() > deadline:
                raise RuntimeError('Fixture startup failed; inspect tomcat.log')
            time.sleep(.2)
        origin = 'http://127.0.0.1:' + (base / 'port.txt').read_text() + '/fixture/render'
        http = urllib.request.build_opener(urllib.request.ProxyHandler({}))
        for identity in ['anonymous', 'customer-admin-name', 'admin']:
            for page, buttons in [('List',['write']), ('Write',['write']), ('Detail',['update']), ('Update',['update','delete'])]:
                with http.open(origin + '?identity=' + identity + '&page=' + page, timeout=20) as response:
                    body = response.read().decode('utf-8')
                for button in buttons:
                    assert ('id="' + button + '"' in body) == (identity == 'admin'), (identity,page,button)
                assert 'name="MEMBER_NO"' not in body
                (output / (identity + '-' + page + '.html')).write_text(body, encoding='utf-8')
                print('PASS: JSP', identity, page)
    finally:
        server.terminate()
        server.wait(timeout=20)
