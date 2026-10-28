import java.lang.reflect.*;
import java.math.BigDecimal;
import java.nio.file.*;
import java.io.*;
import java.util.*;
import javax.servlet.http.*;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.view.RedirectView;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.mapping.BoundSql;
import stu.common.common.CommandMap;
import stu.board.qna.*;
import stu.member.my.*;
import stu.shop.goods.*;
import stu.admin.goods.AdminGoodsController;
import stu.admin.main.*;

/** Isolated controller/service-double regression checks. Never opens a DB or HTTP connection. */
public class VerifyFeatureRestoration {
    static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }
    static <T> T stub(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler));
    }
    static void inject(Object target, String name, Object value) throws Exception {
        Field field=target.getClass().getDeclaredField(name); field.setAccessible(true); field.set(target,value);
    }
    static CommandMap params(String... pairs) {
        CommandMap map=new CommandMap(); for(int i=0;i<pairs.length;i+=2) map.put(pairs[i],pairs[i+1]); return map;
    }
    static HttpServletRequest request(final Object member) {
        final Map<String,Object> attributes=new HashMap<>();
        final HttpSession session=stub(HttpSession.class,(p,m,a)-> {
            if(m.getName().equals("getAttribute")) return "SESSION_NO".equals(a[0]) ? member : null;
            throw new UnsupportedOperationException(m.getName());
        });
        return stub(HttpServletRequest.class,(p,m,a)-> {
            switch(m.getName()) {
                case "getSession": return session;
                case "getContextPath": return "/lab";
                case "getCharacterEncoding": return "UTF-8";
                case "getParameter": return "MEMBER_EMAIL".equals(a[0]) ? "fixture@example.invalid" : "01";
                case "getAttribute": return attributes.get(a[0]);
                case "setAttribute": attributes.put((String)a[0],a[1]); return null;
                case "getMethod": return "POST";
                case "getQueryString": return null;
                default: throw new UnsupportedOperationException(m.getName());
            }
        });
    }
    static String redirect(ModelAndView mv) throws Exception {
        final String[] result={null};
        HttpServletResponse response=stub(HttpServletResponse.class,(p,m,a)-> {
            if(m.getName().equals("encodeRedirectURL")) return a[0];
            if(m.getName().equals("sendRedirect")) { result[0]=(String)a[0]; return null; }
            throw new UnsupportedOperationException(m.getName());
        });
        new RedirectView(mv.getViewName().substring("redirect:".length()),true).render(mv.getModel(),request("A"),response);
        return result[0];
    }
    public static void main(String[] args) throws Exception {
        org.apache.log4j.BasicConfigurator.configure();
        org.apache.log4j.Logger.getRootLogger().setLevel(org.apache.log4j.Level.ERROR);
        final Map<String,Object> qna=new HashMap<>(); qna.put("QNA_NO","77"); qna.put("QNA_SECRET","1"); qna.put("QNA_PASSWD","fixture");
        QnaController qc=new QnaController();
        inject(qc,"qnaService",stub(QnaService.class,(p,m,a)-> {
            switch(m.getName()) {
                case "updateQna": qna.put("QNA_AN",((Map<?,?>)a[0]).get("QNA_AN")); return null;
                case "selectQnaDetail": return Collections.singletonMap("map",new HashMap<>(qna));
                case "selectQnaPassword": return qna;
                default: throw new UnsupportedOperationException(m.getName());
            }
        }));
        ModelAndView saved=qc.updateQna(params("QNA_NO","77","QNA_AN","updated fixture"),request("A"));
        check(redirect(saved).equals("/lab/qna/openQnaList.do?QNA_NO=77"),"Q&A PRG/context/id");
        check(qc.chkPassword(params("QNA_PASSWD","wrong").getMap())==0,"secret wrong password");
        check(qc.chkPassword(params("QNA_PASSWD","fixture").getMap())==1,"secret correct password");
        check(((Map<?,?>)qc.openQnaDetail(params("QNA_NO","77")).getModel().get("map")).get("QNA_AN").equals("updated fixture"),"Q&A reread");
        qna.put("QNA_SECRET","0"); check(qc.chkPassword(Collections.emptyMap())==1,"public inquiry");
        System.out.println("PASS: Q&A save/list redirect, preserved id/context, password branches and reread (service doubles)");
        for(String member:Arrays.asList("A","B")) {
            myController mc=new myController(); final Map<String,Object> updated=new HashMap<>();
            inject(mc,"myService",stub(myService.class,(p,m,a)-> { if(m.getName().equals("memberModifyAction")) { updated.putAll((Map<String,Object>)a[0]); return null; } throw new UnsupportedOperationException(m.getName()); }));
            ModelAndView result=mc.memberModifyAction(params("MEMBER_NO","OTHER"),request(member));
            check(member.equals(updated.get("MEMBER_NO")),"member must come from session");
            check(redirect(result).equals("/lab/myOrderList.do"),"member PRG/context");
            MyOrderController oc=new MyOrderController();
            inject(oc,"myOrderService",stub(MyOrderService.class,(p,m,a)-> { check(member.equals(((CommandMap)a[0]).get("member_no")),"order list session owner"); return Collections.singletonList(Collections.singletonMap("ORDER_NO","fixture-"+member)); }));
            check(((List<?>)oc.myOrderList(params("MEMBER_NO","OTHER"),request(member)).getModel().get("my_order")).size()==1,"orders populated after redirect");
        }
        System.out.println("PASS: member A/B session ownership, PRG and populated order-list reread (service doubles)");
        final String[] state={"0"}; final int[] answers={0};
        GoodsService gs=stub(GoodsService.class,(p,m,a)-> {
            Map<?,?> map=(Map<?,?>)a[0];
            switch(m.getName()) {
                case "selectGoodsQnaGoodsNo": return "77".equals(map.get("GOODS_QNA_NO")) ? new BigDecimal("101") : null;
                case "updateGoodsQna": answers[0]++; return null;
                case "deleteGoods": check("101".equals(map.get("IDX")),"hide target"); state[0]=(String)map.get("GUBUN"); return null;
                case "selectGoodsDetail": Map<String,Object> goods=new HashMap<>(); goods.put("GOODS_NO","101"); goods.put("GUBUN",state[0]); return goods;
                case "selectGoodsQna": return Collections.emptyList();
                default: throw new UnsupportedOperationException(m.getName());
            }
        });
        GoodsController gc=new GoodsController(); inject(gc,"goodsService",gs);
        ModelAndView answer=gc.updateGoodsQna(params("GOODS_QNA_NO","77","IDX","999","GOODS_QNA_AN","answer"),request("ADMIN"));
        check(redirect(answer).equals("/lab/shop/goodsDetail.do?IDX=101"),"answer uses persisted product, not submitted IDX or inquiry id");
        try { gc.updateGoodsQna(params("GOODS_QNA_NO","missing"),request("ADMIN")); throw new AssertionError("missing inquiry accepted"); } catch(IllegalArgumentException expected) { }
        check(answers[0]==1,"missing inquiry cannot write");
        AdminGoodsController ac=new AdminGoodsController(); inject(ac,"goodsService",gs);
        ModelAndView hidden=ac.deleteGoods(params("IDX","101","GUBUN","1"),request("ADMIN"));
        check(redirect(hidden).equals("/lab/shop/goodsModifyForm.do?IDX=101"),"hide PRG/id/context");
        check("1".equals(((Map<?,?>)ac.goodsModifyForm(params("IDX","101"),request("ADMIN")).getModel().get("map")).get("GUBUN")),"hidden status reread");
        System.out.println("PASS: answer parent resolution, rejected missing inquiry, hide/status reread (service doubles)");
        AdminMainController am=new AdminMainController(); inject(am,"adminMainService",stub(AdminMainService.class,(p,m,a)->Collections.singletonList(Collections.singletonMap("M_CNT",2))));
        check(((List<?>)am.adminView(new CommandMap()).getModel().get("dashList")).size()==1,"admin dashboard binding");
        Configuration config=new Configuration();
        try(java.util.stream.Stream<Path> paths=Files.walk(Paths.get("common/src/main/resources/mapper"))) {
            for(Path path:(Iterable<Path>)paths.filter(p->p.toString().endsWith("_SQL.xml"))::iterator) {
                try(InputStream input=Files.newInputStream(path)) { new XMLMapperBuilder(input,config,path.toString(),config.getSqlFragments()).parse(); }
            }
        }
        BoundSql sql=config.getMappedStatement("goods.selectGoodsQnaGoodsNo").getBoundSql(params("GOODS_QNA_NO","77","IDX","999").getMap());
        check(sql.getParameterMappings().size()==1 && "GOODS_QNA_NO".equals(sql.getParameterMappings().get(0).getProperty()),"parent lookup binding");
        check(sql.getSql().contains("GOODS_NO FROM GOODS_QNA"),"lookup returns product id");
        System.out.println("PASS: admin dashboard binding; all MyBatis mapper parsing and inquiry-parent parameter binding (no DB)");
    }
}
