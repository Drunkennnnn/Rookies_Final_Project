"""Exercise read-only forms/static resources only; never submit data or diagnostic requests."""
from pathlib import Path
import json
import time
import urllib.request
import urllib.error

workspace = Path(__file__).resolve().parents[2]
settings = json.loads((workspace / '.local/local-tomcat.json').read_text(encoding='utf-8-sig'))
results = []


def fetch(role, path, expected=200):
    port = settings[role + 'Port']
    try:
        with urllib.request.urlopen('http://127.0.0.1:%s%s' % (port, path), timeout=15) as response:
            status, data, headers = response.status, response.read(), response.headers
    except urllib.error.HTTPError as error:
        status, data, headers = error.code, error.read(), error.headers
    assert status == expected, '%s %s expected %s, got %s' % (role, path, expected, status)
    results.append({'role': role, 'path': path, 'status': status, 'bytes': len(data)})
    return data, headers


for role in ('web', 'admin'):
    for attempt in range(45):
        try:
            data, headers = fetch(role, '/loginForm.do')
            assert b'MEMBER_PASSWD' in data
            break
        except (OSError, AssertionError):
            if attempt == 44:
                raise
            time.sleep(1)
    assert role.upper() + 'JSESSIONID=' in headers.get('Set-Cookie', '')
    fetch(role, '/joinForm.do')
    fetch(role, '/faq/openFaqList.do')
    fetch(role, '/css/admin-ui.css')
fetch('web', '/shop/openGoodsWrite.do', 404)
fetch('admin', '/shop/openGoodsWrite.do')
data, _ = fetch('admin', '/adminEventWriteForm.do')
assert ('http://127.0.0.1:%s/main.do' % settings['webPort']).encode() in data
fixture = Path(settings['uploads']) / '_separation_static_check.txt'
assert not fixture.exists(), 'Refusing to replace an existing fixture'
fixture.write_bytes(b'shared-upload-directory-step3')
try:
    for role in ('web', 'admin'):
        data, _ = fetch(role, '/file/' + fixture.name)
        assert data == fixture.read_bytes()
finally:
    fixture.unlink()
report = workspace / '.local/step3-http-smoke.json'
report.write_text(json.dumps(results, indent=2), encoding='utf-8')
print('PASS:', len(results), 'read-only HTTP checks; forms/JSP/CSS, role boundary, link and shared /file resource')
print('NOT TESTED: DB queries/writes, login submission, real upload/download metadata, diagnostic endpoints')
