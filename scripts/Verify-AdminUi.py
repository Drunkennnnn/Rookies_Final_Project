"""Real loopback Tomcat/JSP and headless browser checks with memory-only services.

No application Spring context or datasource is started. CDN requests are blocked;
jQuery CDN responses use the existing repository jQuery solely in this fixture.
Requires Python websockets, Java 8, Tomcat 9 and installed Chrome/Edge.
"""
import argparse
import base64
from http.cookiejar import CookieJar
import json
import os
from pathlib import Path
import shutil
import subprocess
import time
import urllib.error
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET
from websockets.sync.client import connect


def main():
    root = Path(__file__).resolve().parents[1]
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('--build-root', type=Path, required=True)
    p.add_argument('--java-home', type=Path, required=True)
    p.add_argument('--tomcat-home', type=Path, required=True)
    p.add_argument('--browser', type=Path)
    p.add_argument('--http-only', action='store_true', help='Run HTTP/JSP checks without browser/CDP')
    p.add_argument('--storefront-base-url', default='https://storefront.example.test/shop',
                   help='External deployment setting; pass an empty string to test missing configuration')
    p.add_argument('--output', type=Path, required=True)
    args = p.parse_args()
    if not args.http_only and args.browser is None:
        p.error('--browser is required unless --http-only is selected')
    output = args.output.resolve()
    if not output.is_relative_to((root / '.local').resolve()):
        p.error('--output must be under .local')
    output.mkdir(parents=True, exist_ok=False)
    build, tc, jdk = args.build_root.resolve(), args.tomcat_home.resolve(), args.java_home.resolve()
    webapp, base = output / 'webapp', output / 'tomcat'
    base.mkdir()
    shutil.copytree(tc / 'conf', base / 'conf')
    for part in ['css', 'js', 'img', 'ckeditor', 'WEB-INF/views/admin', 'WEB-INF/views/claims', 'WEB-INF/views/shop']:
        shutil.copytree(root / 'shared-web/src/main/webapp' / part, webapp / part)
    (webapp / 'WEB-INF/tiles').mkdir(parents=True)
    shutil.copy2(root / 'shared-web/src/main/webapp/WEB-INF/tiles/adminSide.jsp', webapp / 'WEB-INF/tiles')
    shutil.copy2(root / 'admin/src/main/webapp/WEB-INF/views/admin/adminLogin.jsp', webapp / 'WEB-INF/views/admin')
    (webapp / 'WEB-INF/lib').mkdir()
    shutil.copy2(build / 'admin/target/admin/WEB-INF/lib/jstl-1.2.jar', webapp / 'WEB-INF/lib')
    descriptor = ET.Element('web-app', xmlns='http://xmlns.jcp.org/xml/ns/javaee', version='3.1')
    source = ET.parse(root / 'admin/src/main/webapp/WEB-INF/web.xml').getroot()
    assert not any(param.find('{*}param-name').text == 'webBaseUrl'
                   for param in source.findall('{*}context-param')), 'Do not ship a storefront address in the WAR'
    if args.storefront_base_url:
        context = ET.SubElement(descriptor, 'context-param')
        ET.SubElement(context, 'param-name').text = 'webBaseUrl'
        ET.SubElement(context, 'param-value').text = args.storefront_base_url
    ET.ElementTree(descriptor).write(webapp / 'WEB-INF/web.xml', encoding='utf-8')
    (output / 'classes').mkdir()
    jars = list((tc / 'lib').glob('*.jar')) + [tc / 'bin/tomcat-juli.jar']
    jars += list((build / 'admin/target/admin/WEB-INF/lib').glob('*.jar'))
    cp = os.pathsep.join(str(x) for x in [output / 'classes', build / 'admin/target/classes', *jars])
    env = dict(os.environ, JAVA_HOME=str(jdk))
    env['PATH'] = str(jdk / 'bin') + os.pathsep + env.get('PATH', '')
    hidden = getattr(subprocess, 'CREATE_NO_WINDOW', 0)
    with (output / 'compile.log').open('w', encoding='utf-8') as log:
        subprocess.run([str(jdk / 'bin/javac.exe'), '-encoding', 'UTF-8', '-cp', cp,
                        '-d', str(output / 'classes'), str(root / 'scripts/UiFixtureServer.java')],
                       stdout=log, stderr=subprocess.STDOUT, env=env, check=True, creationflags=hidden)
    results = []
    def check(name, condition):
        if not condition:
            raise AssertionError(name)
        results.append(name)
        print('PASS:', name, flush=True)
    logs = (output / 'tomcat.log').open('w', encoding='utf-8')
    server = subprocess.Popen([str(jdk / 'bin/java.exe'), '-Dfile.encoding=UTF-8', '-cp', cp,
                               'UiFixtureServer', str(base), str(webapp)],
                              env=env, stdout=logs, stderr=subprocess.STDOUT, creationflags=hidden)
    browser = None
    try:
        deadline = time.monotonic() + 40
        while not (base / 'port.txt').exists():
            if server.poll() is not None or time.monotonic() > deadline:
                raise RuntimeError('Fixture did not start; inspect tomcat.log')
            time.sleep(.2)
        origin = 'http://127.0.0.1:' + (base / 'port.txt').read_text()
        urlbase = origin + '/fixture'
        opener = urllib.request.build_opener(urllib.request.ProxyHandler({}), urllib.request.HTTPCookieProcessor(CookieJar()))
        def http(path, data=None):
            data = urllib.parse.urlencode(data).encode() if data is not None else None
            try:
                response = opener.open(urlbase + path, data, timeout=15)
            except urllib.error.HTTPError as ex:
                response = ex
            return response.status, response.read().decode('utf-8'), response.geturl()
        http('/__reset.do')
        status, body, _ = http('/adminLoginForm.do')
        check('login JSP renders with context-aware form', status == 200 and '/fixture/adminLoginAction.do' in body)
        status, body, _ = http('/adminLoginAction.do', {'loginId':'bad', 'password':'bad'})
        check('failed login renders message', status == 200 and 'role="alert"' in body)
        http('/adminLoginAction.do', {'loginId':'fixture', 'password':'fixture'})
        session = json.loads(http('/__session.do')[1])
        check('admin login preserves customer session', session['customer'] == 7 and session['admin'] == 1)
        http('/adminLogout.do', {})
        session = json.loads(http('/__session.do')[1])
        check('admin logout removes only admin session', session['customer'] == 7 and session['admin'] is None)
        for name, number, state, invoice, expected in [
            ('missing invoice',42,2,'',400), ('stale transition',42,0,'',409),
            ('missing order',99,2,'00123',404)]:
            http('/__reset.do')
            status, body, _ = http('/order_admin_a.do', {'order_no':number,'order_state':state,'express':invoice,'os':2})
            check(name + ' returns HTML and expected status', status == expected and 'processing-message' in body)
        http('/__reset.do?failProcess=true')
        status, body, _ = http('/order_admin_a.do', {'order_no':42,'order_state':2,'express':'00123'})
        check('order failure returns usable HTML', status == 500 and 'processing-message' in body)
        http('/__reset.do?failList=true')
        status, body, _ = http('/as_ok.do', {'as_no':31,'as_state':1})
        check('claim list refresh failure returns usable HTML', status == 500 and 'as_admin.do' in body)
        http('/__reset.do?failPreview=true')
        status, body, _ = http('/asChangeForm.do?as_no=31')
        check('preview conflict hides processing form', status == 200 and 'Fixture preview conflict' in body and 'name="process_key"' not in body)
        for typ, action in [(1,'asChange_ok.do'),(2,'cashback_ok.do'),(3,'coolAs_ok.do')]:
            http('/__reset.do?claimState=2&type=' + str(typ))
            status, body, _ = http('/asChangeForm.do?as_no=31')
            check('claim type ' + str(typ) + ' renders matching processing form', status == 200 and '/fixture/'+action in body)
        http('/__reset.do')
        status, body, _ = http('/order_detail.do?order_no=42')
        check('order detail JSP includes postcode', status == 200 and '12345' in body)

        status, body, _ = http('/adminGoodsList.do')
        check('admin product list renders edit link and sidebar route', status == 200 and '/fixture/shop/goodsModifyForm.do?IDX=9' in body and '/fixture/adminGoodsList.do' in body)
        if args.storefront_base_url:
            check('storefront link uses external deployment URL and context path',
                  'href="' + args.storefront_base_url + '/main.do"' in body)
        else:
            check('missing storefront configuration disables navigation',
                  '쇼핑몰 주소 미설정' in body and '쇼핑몰로 이동' not in body)
        status, body, _ = http('/shop/goodsModifyForm.do?IDX=9')
        check('product edit JSP loads existing data', status == 200 and 'Fixture Shirt' in body and '/fixture/shop/goodsModify.do' in body)
        http('/__reset.do?legacySchema=true')
        status, body, _ = http('/as_admin.do')
        check('legacy claim list renders warning without processing buttons', status == 200 and 'DB 확장이 적용되지 않았습니다' in body and '처리 수량·종결 이력 확인 불가' in body and 'onclick="as_ok(' not in body and 'onclick="as_cancle(' not in body)
        http('/__reset.do')

        if args.http_only:
            summary = {'checks':results, 'count':len(results), 'real_controllers':True,
                       'real_jsp_compilation':True, 'real_browser':False, 'service_doubles':True,
                       'oracle_executed':False, 'application_spring_context_started':False}
            (output / 'summary.json').write_text(json.dumps(summary,indent=2),encoding='utf-8')
            print('PASS:',len(results),'HTTP/JSP checks; browser not executed',flush=True)
            return

        profile = output / 'browser-profile'
        blog = (output / 'browser.log').open('w', encoding='utf-8')
        browser = subprocess.Popen([str(args.browser.resolve()), '--headless=new', '--disable-gpu',
            '--disable-background-networking', '--disable-component-update', '--no-first-run',
            '--no-default-browser-check', '--remote-debugging-port=0', '--remote-allow-origins=*',
            '--host-resolver-rules=MAP * ~NOTFOUND, EXCLUDE 127.0.0.1',
            '--user-data-dir=' + str(profile), 'about:blank'],
            stdout=blog, stderr=subprocess.STDOUT, creationflags=hidden)
        deadline = time.monotonic() + 25
        while not (profile / 'DevToolsActivePort').exists():
            if browser.poll() is not None or time.monotonic() > deadline:
                raise RuntimeError('Browser did not start; inspect browser.log')
            time.sleep(.2)
        debug = 'http://127.0.0.1:' + (profile / 'DevToolsActivePort').read_text().splitlines()[0]
        targets = json.loads(opener.open(debug+'/json/list').read())
        page = next(t for t in targets if t['type'] == 'page')
        with connect(page['webSocketDebuggerUrl'], proxy=None, max_size=16*1024*1024) as ws:
            seq = 0
            answers, exceptions, alerts, blocked = {}, [], [], set()
            jquery = base64.b64encode((root / 'shared-web/src/main/webapp/js/jquery.min_dw.js').read_bytes()).decode()
            def send(method, params=None):
                nonlocal seq
                seq += 1
                ws.send(json.dumps({'id':seq,'method':method,'params':params or {}}))
                return seq
            def call(method, params=None):
                target = send(method, params)
                while target not in answers:
                    msg = json.loads(ws.recv(timeout=20))
                    if 'id' in msg:
                        answers[msg['id']] = msg
                        continue
                    kind, v = msg.get('method'), msg.get('params', {})
                    if kind == 'Fetch.requestPaused':
                        u = v['request']['url']
                        if u.startswith(origin + '/'):
                            send('Fetch.continueRequest', {'requestId':v['requestId']})
                        elif u.startswith('http'):
                            blocked.add(urllib.parse.urlsplit(u).netloc)
                            if 'jquery' in u:
                                send('Fetch.fulfillRequest', {'requestId':v['requestId'],'responseCode':200,
                                     'responseHeaders':[{'name':'Content-Type','value':'application/javascript'}], 'body':jquery})
                            else:
                                send('Fetch.failRequest', {'requestId':v['requestId'],'errorReason':'BlockedByClient'})
                        else:
                            send('Fetch.continueRequest', {'requestId':v['requestId']})
                    elif kind == 'Page.javascriptDialogOpening':
                        alerts.append(v.get('message',''))
                        send('Page.handleJavaScriptDialog', {'accept':True})
                    elif kind == 'Runtime.exceptionThrown':
                        exceptions.append(v['exceptionDetails'].get('text','Exception'))
                result = answers.pop(target)
                if 'error' in result:
                    raise RuntimeError(result['error'])
                return result.get('result', {})
            def evaluate(expression):
                result = call('Runtime.evaluate', {'expression':expression,'returnByValue':True,'awaitPromise':True})
                if 'exceptionDetails' in result:
                    raise RuntimeError(str(result['exceptionDetails']))
                return result.get('result',{}).get('value')
            def wait(expression):
                deadline = time.monotonic() + 15
                while time.monotonic() < deadline:
                    try:
                        if evaluate('!!document.body && (' + expression + ')'): return
                    except RuntimeError as ex:
                        if not any(message in str(ex) for message in ['context was destroyed', 'Cannot find context', 'Inspected target navigated']):
                            raise
                    time.sleep(.1)
                raise AssertionError('Browser timeout: '+expression)
            def navigate(path, marker):
                call('Page.navigate', {'url':urlbase+path})
                wait('document.readyState === "complete" && '+marker)
            def screenshot(name):
                content = call('Page.captureScreenshot', {'format':'png','captureBeyondViewport':True})['data']
                (output / (name+'.png')).write_bytes(base64.b64decode(content))
            call('Page.enable'); call('Runtime.enable')
            call('Emulation.setDeviceMetricsOverride', {'width':1440,'height':1000,'deviceScaleFactor':1,'mobile':False})
            call('Fetch.enable', {'patterns':[{'urlPattern':'*'}]})
            navigate('/adminLoginForm.do', '!!document.querySelector("input[name=loginId]")')
            check('browser renders required login fields', evaluate('document.querySelector("input[name=password]").required'))
            screenshot('login')
            navigate('/__reset.do', 'document.body.innerText.includes("RESET")')
            navigate('/order_admin_a.do?os=2', '!!document.querySelector("#express_42")')
            evaluate('document.querySelector("#express_42").value="00123"; order_state(2,42);')
            wait('document.readyState === "complete" && !document.querySelector("#express_42")')
            check('browser order button saves leading-zero invoice', json.loads(http('/__session.do')[1])['orderState'] == 3)
            navigate('/order_admin_a.do?os=3', '!!document.querySelector("input[onclick^=order_detail]")')
            screenshot('orders')
            evaluate('document.querySelector("input[onclick^=order_detail]").click()')
            wait('location.pathname.endsWith("order_detail.do") && document.body.innerText.includes("00123")')
            check('browser detail navigation retains context', evaluate('location.pathname.startsWith("/fixture/") && document.body.innerText.includes("12345")'))
            screenshot('detail')
            evaluate('order_list()')
            wait('location.pathname.endsWith("order_admin_a.do") && location.search === "?os=3"')
            check('browser back link restores list filter', True)
            navigate('/__reset.do', 'document.body.innerText.includes("RESET")')
            navigate('/as_admin.do?as=1', '!!document.querySelector("input[onclick^=as_ok]")')
            evaluate('document.querySelector("input[onclick^=as_ok]").click()')
            wait('document.body.innerText.includes("Fixture CONFIRM recorded")')
            check('browser claim confirmation uses existing POST flow', json.loads(http('/__session.do')[1])['claimState'] == 2)
            evaluate('document.querySelector("input[onclick^=as_ok]").click()')
            wait('location.pathname.endsWith("asChangeForm.do") && !!document.querySelector("input[name=process_key]")')
            check('browser refund form retains identifiers', evaluate('document.querySelector("form[method=post]").action.endsWith("/fixture/cashback_ok.do") && document.querySelector("input[name=expected_processed]").value === "0"'))
            evaluate('document.querySelector("input[name=process_qty]").value=1; document.querySelector("form[method=get]").submit()')
            wait('location.search.includes("process_qty=1") && !!document.querySelector("input[name=process_key]")')
            check('browser preview updates confirmed quantity and resell maximum', evaluate('document.querySelector("form[method=post] input[name=process_qty]").value === "1" && document.querySelector("input[name=resell_qty]").max === "1"'))
            screenshot('refund-preview')
            evaluate('document.querySelector("form[method=post] button[type=submit]").click()')
            wait('document.body.innerText.includes("Fixture REFUND recorded")')
            check('browser partial processing preserves remaining claim', json.loads(http('/__session.do')[1])['processed'] == 1)
            evaluate('document.querySelector("input[onclick*=REJECT]").click()')
            wait('document.body.innerText.includes("Fixture REJECT recorded")')
            check('browser rejection button reaches existing action', json.loads(http('/__session.do')[1])['claimState'] == 3)
            screenshot('claim-result')
            evaluate('document.querySelector("a[href=\\\"/fixture/adminGoodsList.do\\\"]").click()')
            wait('location.pathname.endsWith("adminGoodsList.do") && document.body.innerText.includes("Fixture Shirt")')
            check('browser sidebar opens admin product list', True)
            screenshot('goods-list')
            evaluate('document.querySelector("a[href*=goodsModifyForm]").click()')
            wait('location.pathname.endsWith("goodsModifyForm.do") && !!document.querySelector("input[name=IDX]")')
            check('browser product edit loads selected product', evaluate('document.querySelector("input[name=IDX]").value === "9" && document.querySelector("input[name=GOODS_NAME]").value === "Fixture Shirt"'))
            navigate('/__reset.do?legacySchema=true', 'document.body.innerText.includes("RESET")')
            navigate('/as_admin.do', 'document.body.innerText.includes("DB 확장이 적용되지 않았습니다")')
            check('browser legacy claims explain missing DB setup', evaluate('!document.querySelector("input[onclick^=as_ok]") && !!document.querySelector(".admin-content [role=alert]")'))
            screenshot('legacy-claims')
            check('tested browser pages have no uncaught JavaScript exceptions', not exceptions)
            summary = {'checks':results,'count':len(results),'external_requests_blocked':sorted(blocked),
                       'cdn_jquery_stub':'existing jquery.min_dw.js (3.2.1)', 'javascript_exceptions':exceptions,
                       'real_controllers':True,'real_jsp_compilation':True,'real_browser':True,
                       'service_doubles':True,'oracle_executed':False,'application_spring_context_started':False}
            (output / 'summary.json').write_text(json.dumps(summary,indent=2),encoding='utf-8')
            print('PASS:',len(results),'HTTP/browser checks; no Oracle or external API execution',flush=True)
    finally:
        if browser is not None:
            browser.terminate()
            try: browser.wait(timeout=10)
            except subprocess.TimeoutExpired: browser.kill(); browser.wait()
        server.terminate()
        try: server.wait(timeout=10)
        except subprocess.TimeoutExpired: server.kill(); server.wait()
        logs.close()


if __name__ == '__main__':
    main()
