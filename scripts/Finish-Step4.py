"""Cancel only the newly created fixture orders; retain aggregate evidence."""
from pathlib import Path
import importlib.util,json
spec=importlib.util.spec_from_file_location('comparison',Path(__file__).with_name('Compare-Step4.py'))
c=importlib.util.module_from_spec(spec);spec.loader.exec_module(c)
c.RESULTS=json.loads((c.RUN/'http-results.json').read_text(encoding='utf-8'))
evidence={}
try:
    for actor in c.FIXTURES['actors']:
        role,id=actor['role'],actor['id'];client=c.Client(role)
        status,_,_=client.request('cancel_phase_login','/loginAction.do',{'MEMBER_ID':actor['username'],'MEMBER_PASSWD':actor['password']})
        assert status==302
        before=c.inspect_db()[role]
        assert before['ORDER_LIST']==1 and before['latestOrderState']==0
        client.request('cancel_fixture_checkout','/order_cancle.do',{'mem_no':id,'order_no':before['latestOrderNo']})
        after=c.inspect_db()[role]
        evidence[role]={'beforeCancel':before,'afterCancel':after}
        assert after['latestOrderState']==98 and after['stock']==20
        # A fresh, unrelated cookie jar checks only the wrong-password branch.
        wrong=c.Client(role)
        status,body,_=wrong.request('wrong_password_branch','/loginAction.do',{'MEMBER_ID':actor['username'],'MEMBER_PASSWD':'deliberately-wrong-fixture-password'})
        assert status==200 and b'MEMBER_PASSWD' in body
        status,body,_=wrong.request('wrong_password_no_admin_ui','/faq/openFaqList.do')
        assert status==200 and b'$("#wrapBtn").show();' not in body
        client.request('final_fixture_logout','/logout.do',json_body={})
finally:
    (c.RUN/'http-results.json').write_text(json.dumps(c.RESULTS,indent=2),encoding='utf-8')
    (c.RUN/'cancellation-db-evidence.json').write_text(json.dumps(evidence,indent=2),encoding='utf-8')
    print('Recorded total',len(c.RESULTS),'HTTP observations; cancellation actor evidence',len(evidence))
