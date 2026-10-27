"""Positive-search, actual AS transition and DB-only checkout/cancel follow-up.

Requires the explicitly approved lab fixtures from Compare-Step4.py. No gateway,
mail, external identity provider or diagnostic endpoint is used.
"""
from pathlib import Path
import importlib.util,json,subprocess

spec=importlib.util.spec_from_file_location('comparison',Path(__file__).with_name('Compare-Step4.py'))
c=importlib.util.module_from_spec(spec);spec.loader.exec_module(c)
c.RESULTS=json.loads((c.RUN/'http-results.json').read_text(encoding='utf-8'))
c.DB_EVIDENCE=json.loads((c.RUN/'actor-db-evidence.json').read_text(encoding='utf-8'))
clients={a['role']:c.Client(a['role']) for a in c.FIXTURES['actors']}
followup={}
try:
    for actor in c.FIXTURES['actors']:
        role,id,marker=actor['role'],actor['id'],actor['marker'];client=clients[role]
        status,_,_=client.request('followup_login','/loginAction.do',{'MEMBER_ID':actor['username'],'MEMBER_PASSWD':actor['password']})
        assert status==302
        folder=c.ROOT/('.local/step4-baseline-uploads' if role=='baseline' else '.local/shared-uploads')
        image=folder/(marker+'.png');assert not image.exists();image.write_bytes(c.PNG);c.FILES.append(image)
        status,body,_=client.request('search_with_fixture_image','/shop/mainSearch.do',{'PAGE_INDEX':1,'PAGE_ROW':10,'START':1,'END':10,'keyword':marker})
        assert status==200 and marker.encode() in body
        client.request('as_actual_transition','/as_ok.do',{'as_no':id,'order_no':id,'as_state':1,'order_state':1,'gubun':2})
        state=c.inspect_db()[role]
        if role!='web':assert state['asState']==2 and state['seedOrderState']==99
        else:assert state['asState']==0 and state['seedOrderState']==0
        followup[role]={'afterAs':state}
        status,body,_=client.request('normal_login_admin_faq_ui','/faq/openFaqList.do')
        assert status==200 and b'$("#wrapBtn").show();' in body
    # All three initial orders were test fixtures. Remove them so legacy MAX(order_no)
    # selection is compared with a genuinely fresh checkout for each test member.
    subprocess.check_call([str(c.JDK/'bin/java.exe'),'-cp',c.CP,'Step4Database','prepare-checkout',str(c.ROOT/'app/common/src/main/resources/config/spring/context-datasource.xml'),str(c.RUN),'--lab-confirmed'])
    for actor in c.FIXTURES['actors']:
        role,id=actor['role'],actor['id'];client=clients[role]
        before=c.inspect_db()[role];assert before['ORDER_LIST']==0
        params={'ORDER_NAME':'fixture','ORDER_ZIPCODE':12345,'ORDER_ADDR1':'fixture','ORDER_ADDR2':'fixture','ORDER_PHONE':1000000000,'ORDER_PAY_NAME':'fixture','ORDER_PAY_OPTION':'bank','ORDER_PAY_BANK':'fixture','ORDER_TOTAL_ORDER_PRICE':1000,'ORDER_TOTAL_PAY_PRICE':1000,'ORDER_USE_POINT':0,'ORDER_SAVE_POINT':0,'ORDER_FEE':0,'goods_no':id,'goods_att_no':id,'ORDER_DETAIL_PRICE':1000,'goods_att_color':'black','goods_att_size':'M','basket_goods_amount':1,'COUPON_DISCOUNT':0,'ORDER_DISCOUNT_APPLY':0,'COUPON_NO_1':0,'COUPON_STATUS_NO_1':'','basket_no':before['basketId']}
        client.request('db_only_checkout','/order/orderPay.do',params)
        after=c.inspect_db()[role]
        followup[role]['checkoutBefore']=before;followup[role]['checkoutAfter']=after
        assert after['ORDER_LIST']==1 and after['stock']==19 and after['BASKET']==0
        status,body,_=client.request('checkout_order_history','/myOrderList.do')
        assert status==200
    clients['web'].request('web_logout_isolation','/logout.do',json_body={})
    status,body,_=clients['web'].request('web_logged_out_faq_ui','/faq/openFaqList.do')
    assert status==200 and b'$("#wrapBtn").show();' not in body
    status,body,_=clients['admin'].request('admin_session_survives_web_logout','/faq/openFaqList.do')
    assert status==200 and b'$("#wrapBtn").show();' in body
finally:
    for file in c.FILES:
        if file.exists():file.unlink()
    (c.RUN/'http-results.json').write_text(json.dumps(c.RESULTS,indent=2),encoding='utf-8')
    (c.RUN/'followup-db-evidence.json').write_text(json.dumps(followup,indent=2),encoding='utf-8')
    print('Total HTTP observations:',len(c.RESULTS),'Follow-up actor evidence:',len(followup))
