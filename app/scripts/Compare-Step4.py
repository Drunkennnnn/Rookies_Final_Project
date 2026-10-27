"""Run only against the three local servers and explicitly seeded lab fixtures.

No mail, external payment/OAuth provider, command or external-URL diagnostic call.
Raw response bodies and passwords are never written to the report.
"""
from pathlib import Path
import base64, csv, http.cookiejar, json, re, subprocess, time
import urllib.request, urllib.error, urllib.parse

ROOT = Path(__file__).resolve().parents[2]
RUN = ROOT / '.local/step4-run'
SETTINGS = json.loads((ROOT/'.local/local-tomcat.json').read_text(encoding='utf-8-sig'))
FIXTURES = json.loads((RUN/'fixtures.json').read_text(encoding='utf-8'))
if FIXTURES.get('fixtureCleanupCompleted'):
    raise SystemExit('This comparison run is already cleaned; preserve its evidence and prepare a separately approved new run.')
PNG = base64.b64decode('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aD1sAAAAASUVORK5CYII=')
RESULTS, FILES, DB_EVIDENCE = [], [], {}
JDK = next((ROOT/'.local/tooling/jdk8').iterdir())
CP = ';'.join(str(ROOT/p) for p in ['.local/step4-probe','.local/m2/com/oracle/database/jdbc/ojdbc8/21.5.0.0/ojdbc8-21.5.0.0.jar','.local/m2/com/google/code/gson/gson/2.8.2/gson-2.8.2.jar'])


def inspect_db():
    output = subprocess.check_output([str(JDK/'bin/java.exe'),'-cp',CP,'Step4Database','inspect',str(ROOT/'app/common/src/main/resources/config/spring/context-datasource.xml'),str(RUN)])
    return json.loads(output.decode('utf-8'))


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs): return None


class Client:
    def __init__(self, role):
        self.role = role
        self.base = 'http://127.0.0.1:%s' % SETTINGS[role+'Port']
        self.cookies = http.cookiejar.CookieJar()
        self.http = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(self.cookies), NoRedirect())

    def request(self, name, path, data=None, json_body=None, multipart=None):
        headers = {}
        if json_body is not None:
            data=json.dumps(json_body).encode();headers['Content-Type']='application/json'
        elif multipart is not None:
            filename,mime,content=multipart;boundary='step4boundary'
            data=(('--'+boundary+'\r\nContent-Disposition: form-data; name="upload"; filename="'+filename+'"\r\nContent-Type: '+mime+'\r\n\r\n').encode()+content+('\r\n--'+boundary+'--\r\n').encode())
            headers['Content-Type']='multipart/form-data; boundary='+boundary
        elif data is not None:
            data=urllib.parse.urlencode(data).encode();headers['Content-Type']='application/x-www-form-urlencoded'
        request=urllib.request.Request(self.base+path,data=data,headers=headers)
        try:
            with self.http.open(request,timeout=20) as response: status,body,reply=response.status,response.read(),response.headers
        except urllib.error.HTTPError as error: status,body,reply=error.code,error.read(),error.headers
        row={'role':self.role,'scenario':name,'status':status,'response_type':reply.get_content_type(),'location':re.sub(r'http://127\.0\.0\.1:\d+','HOST',reply.get('Location','')),'bytes':len(body)}
        # Oracle error numbers are useful evidence without logging exception messages/data.
        row['oracle_codes']=','.join(sorted(set(x.decode() for x in re.findall(rb'ORA-\d{5}',body))))
        RESULTS.append(row)
        return status,body,reply


def upload(client, name, marker, mime, content, extension, path):
    status,body,headers=client.request(name,path,multipart=(marker+extension,mime,content))
    payload={}
    try:payload=json.loads(body)
    except (ValueError,UnicodeError):pass
    RESULTS[-1]['uploaded']=payload.get('uploaded')==1
    if payload.get('uploaded')==1:
        filename=payload.get('fileName','')
        assert re.fullmatch(r'[a-fA-F0-9]{32}\.(png|txt)',filename)
        folder=ROOT/('.local/step4-baseline-uploads' if client.role=='baseline' else '.local/shared-uploads')
        file=folder/filename
        assert file.is_file() and file.read_bytes()==content,'Uploaded bytes/path mismatch'
        FILES.append(file)
        return payload['url']
    return None


def run():
    try:
        clients={a['role']:Client(a['role']) for a in FIXTURES['actors']}
        for role,client in clients.items():
            for attempt in range(50):
                try:
                    status,_,_=client.request('ready_login_form','/loginForm.do')
                    if status==200:break
                except OSError:pass
                if attempt==49:raise RuntimeError('Server did not become ready: '+role)
                time.sleep(1)
        for actor in FIXTURES['actors']:
            role=actor['role'];client=clients[role];id=actor['id'];marker=actor['marker']
            status,_,_=client.request('normal_login','/loginAction.do',{'MEMBER_ID':actor['username'],'MEMBER_PASSWD':actor['password']})
            assert status==302,'Fixture login failed: '+role
            cookie_names=sorted(c.name for c in client.cookies)
            RESULTS[-1]['cookie_names']=','.join(cookie_names)
            page={'START':1,'END':10,'PAGE_INDEX':1,'PAGE_ROW':10}
            client.request('main_page','/main.do')
            client.request('main_json','/mainList.do',page)
            client.request('product_detail','/shop/goodsDetail.do?IDX='+str(id))
            client.request('product_search','/shop/mainSearch.do',dict(page,keyword=marker))
            client.request('product_category','/shop/cateGoodsList/1/1.do',page)
            client.request('my_order_list','/myOrderList.do')
            client.request('my_order_detail','/my_detail.do?order_no='+str(id))
            client.request('cart_insert','/shop/insertBasket.do',{'IDX':id,'ORDER_SIZE':'M','ORDER_COLOR':'black','BASKET_GOODS_AMOUNT':1})
            client.request('cart_page','/basket/basketList.do')
            client.request('like_insert','/shop/goodsLike.do',{'GOODS_NO':id})
            client.request('like_page','/my/myLikeList.do')
            client.request('coupon_issue','/couponSave.do?COUPON_NO='+str(id))
            client.request('coupon_duplicate','/couponSave.do?COUPON_NO='+str(id))
            client.request('member_coupon_page','/my/myCouponList.do')
            client.request('notice_insert','/notice/insertNotice.do',{'MEMBER_NO':id,'NOTICE_TITLE':marker+'_notice','NOTICE_CONTENT':marker,'NOTICE_GUBUN':0})
            client.request('faq_insert','/faq/insertFaq.do',{'MEMBER_NO':id,'NOTICE_TITLE':marker+'_faq','NOTICE_CONTENT':marker,'NOTICE_GUBUN':1})
            client.request('notice_list_json','/notice/selectNoticeList.do',page)
            client.request('faq_list_json','/faq/selectFaqList.do',page)
            client.request('qna_insert','/qna/insertQna.do',{'MEMBER_NO':id,'QNA_NAME':'fixture','QNA_CATEGORY':1,'QNA_TITLE':marker,'QNA_CONTENT':marker,'QNA_LEVEL':0})
            client.request('goods_qna_insert','/shop/goodsQnaInsert.do',{'IDX':id,'MEMBER_NO':id,'MEMBER_NAME':'fixture','GOODS_QNA_TITLE':marker,'GOODS_QNA_CONTENT':marker,'GOODS_QNA_SECRET':0})
            client.request('review_insert','/shop/insertReview.do',{'IDX':id,'MEMBER_NO':id,'MEMBER_NAME':'fixture','REVIEW_TITLE':marker,'REVIEW_CONTENT':marker,'REVIEW_IMG':'','REVIEW_RATING':5})
            client.request('goods_reviews_json','/shop/goodsDetailList.do',dict(page,IDX=id))
            client.request('order_write_page','/order/basketAllOrderWrite.do')
            client.request('order_address_update','/order/orderModify.do',{'ORDER_NO':id,'ORDER_NAME':'fixture-updated','ORDER_PHONE':1000000000,'ORDER_ZIPCODE':12345,'ORDER_ADDR1':'fixture-updated','ORDER_ADDR2':'fixture'})
            client.request('admin_product_form','/shop/openGoodsWrite.do')
            product={'GOODS_CATEGORY':'1','GOODS_NAME':marker+'_created','GOODS_CONTENT':'<p>'+marker+'</p>','GOODS_ORIGIN_PRICE':1000,'GOODS_SELL_PRICE':1000,'GOODS_SALE_PRICE':0,'GOODS_KEYWORD':marker,'GOODS_PICK':'0','GOODS_ATT_SIZE':'M','GOODS_ATT_COLOR':'black','GOODS_ATT_AMOUNT':20}
            client.request('admin_product_create','/shop/goodsWrite.do',product)
            snapshot=inspect_db();new_id=snapshot[role]['newGoodsId']
            if new_id:
                client.request('admin_product_update','/shop/goodsModify.do',dict(product,IDX=new_id,GOODS_SELL_PRICE=1500))
                clients['web'].request('cross_server_product_view_'+role,'/shop/goodsDetail.do?IDX='+str(new_id))
                client.request('admin_product_hide','/shop/goodsDelete.do',{'IDX':new_id,'GUBUN':1})
            client.request('admin_order_status','/order_admin_a.do',{'order_state':1,'order_no':id})
            client.request('as_list','/as_admin.do?as=0')
            client.request('as_accept','/as_ok.do',{'as_no':id,'order_no':id})
            client.request('admin_coupon_update','/adminCouponInU.do',{'TYPE':'modify','COUPON_NO':id,'COUPON_ID':marker,'COUPON_VALUE':6,'COUPON_S_VALIDITY':'2020-01-01','COUPON_E_VALIDITY':'2099-01-01'})
            client.request('event_details_missing_schema','/event/detail.do?EVENT_NO='+str(id))
            image=upload(client,'general_png_upload',marker,'image/png',PNG,'.png','/ckeditor/fileupload.do')
            upload(client,'general_plain_upload_preserved',marker,'text/plain',b'plain harmless fixture','.txt','/ckeditor/fileupload.do')
            upload(client,'review_png_upload',marker,'image/png',PNG,'.png','/ckeditor/fileReviewUpload.do')
            rejected=upload(client,'review_plain_rejection_preserved',marker,'text/plain',b'plain harmless fixture','.txt','/ckeditor/fileReviewUpload.do')
            assert not rejected,'Existing review MIME branch changed'
            if image:
                status,body,_=clients['web' if role!='baseline' else 'baseline'].request('uploaded_image_fetch_'+role,image)
                assert status==200 and body==PNG
            download=ROOT/('.local/step4-baseline-uploads' if role=='baseline' else '.local/shared-uploads')/(marker+'.txt')
            assert not download.exists();download.write_bytes(b'step4-download-check');FILES.append(download)
            status,body,headers=client.request('attachment_download','/common/downloadFile.do?IDX='+str(id))
            if role!='baseline':
                assert status==200 and body==b'step4-download-check'
                assert 'attachment;' in headers.get('Content-Disposition','')
            DB_EVIDENCE[role]=inspect_db()[role]
            client.request('logout','/logout.do',json_body={})
            # Exercise only the existing local JSON branch, not an external identity provider.
            client.request('local_social_session_branch','/socialLoginAction.do',json_body={'ID':str(id),'Name':'admin'})
            status,body,_=client.request('admin_session_faq_ui','/faq/openFaqList.do')
            RESULTS[-1]['admin_ui_branch']=b'$("#wrapBtn").show();' in body
            client.request('logout_after_local_social_branch','/logout.do',json_body={})
        cookie_sets=[{c.name for c in client.cookies} for client in clients.values()]
        assert all(not(a&b) for i,a in enumerate(cookie_sets) for b in cookie_sets[i+1:]),'Cookie names collide across local servers'
    finally:
        for file in FILES:
            if file.exists():file.unlink()
        (RUN/'http-results.json').write_text(json.dumps(RESULTS,indent=2),encoding='utf-8')
        (RUN/'actor-db-evidence.json').write_text(json.dumps(DB_EVIDENCE,indent=2),encoding='utf-8')
        print('Recorded',len(RESULTS),'HTTP observations; removed',len(FILES),'created files')
        print('DB fixtures remain until explicit Step4Database cleanup --lab-confirmed')


if __name__ == "__main__":
    run()
