import java.io.*;
import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import javax.servlet.*;
import javax.servlet.http.*;
import org.apache.catalina.Context;
import org.apache.catalina.startup.Tomcat;
import org.springframework.transaction.support.*;
import org.springframework.web.servlet.ModelAndView;
import stu.admin.main.*;
import stu.admin.login.*;
import stu.claims.ClaimService;
import stu.common.common.CommandMap;
import stu.member.login.LoginController;

/** Local UI fixture ONLY: real Controllers/JSPs, memory-only service/DAO doubles.
 * No Spring application startup, datasource, Oracle, credentials or external API.
 * Never included in an application WAR. */
public class UiFixtureServer {
    static Map<String,Object> row(Object... values) {
        Map<String,Object> result = new HashMap<String,Object>();
        for (int i=0; i<values.length; i+=2) result.put(values[i].toString(),values[i+1]);
        return result;
    }
    static void inject(Object target, String field, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(field); f.setAccessible(true); f.set(target,value);
    }
    static int orderState=2, claimState=1, type=2, processed=0;
    static boolean failList=false, failProcess=false, failPreview=false, legacySchema=false;
    static String invoice="0";
    static Map<String,Object> order() {
        return row("ORDER_NO",42,"ORDER_STATE",orderState,"ORDER_EXPRESS",invoice,"MEMBER_NO",7,
            "MEMBER_ID","fixture-customer","MEMBER_NAME","Fixture Customer","GOODS_NAME","Fixture Shirt",
            "ORDER_DATE","2026-10-28","ORDER_TOTAL_PAY_PRICE",5800,"ORDER_TOTAL_ORDER_PRICE",3000,
            "ORDER_FEE",3000,"ORDER_USE_POINT",200,"ORDER_NAME","Fixture Receiver","ORDER_PHONE","01000000000",
            "ORDER_ZIPCODE","12345","ORDER_ADDR1","Fixture Street","ORDER_ADDR2","Room 1",
            "ORDER_PAY_BANK","Fixture Bank","ORDER_PAY_OPTION","BANK","HAP_CNT",1);
    }
    static Map<String,Object> claim() {
        return row("AS_NO",31,"AS_STATE",claimState,"AS_GUBUN",type,"ORDER_NO",42,"ORDER_STATE",4,
            "ORDER_DETAIL_NO",71,"GOODS_NO",9,"GOODS_NAME","Fixture Shirt","ORDER_DETAIL_AMOUNT",3,
            "AS_REQUEST_QTY",2,"AS_PROCESSED_QTY",processed,"AS_TITLE","Fixture request",
            "AS_CONTENT","Fixture content","MEMBER_NAME","Fixture Customer","MEMBER_GRADE","NORMAL");
    }
    public static void main(String[] args) throws Exception {
        Path base=Paths.get(args[0]), webapp=Paths.get(args[1]);
        OrderProcessingService processing = new OrderProcessingService();
        inject(processing,"transactions",new TransactionTemplate() {
            @Override public <T>T execute(org.springframework.transaction.support.TransactionCallback<T> callback) {
                return callback.doInTransaction(new SimpleTransactionStatus());
            }
        });
        inject(processing,"adminDao",new AdminDao() {
            @Override public Map<String,Object> processingOrder(Map<String,Object> p) {
                return "42".equals(p.get("order_no")) ? order() : null;
            }
            @Override public int updateProcessingOrder(Map<String,Object> p, boolean shipping) {
                orderState=Integer.parseInt(p.get("target_state").toString());
                if(shipping) invoice=p.get("order_express").toString(); return 1;
            }
        });
        AdminMainService main=(AdminMainService)Proxy.newProxyInstance(UiFixtureServer.class.getClassLoader(),new Class[]{AdminMainService.class},(proxy,m,a)->{
            String name=m.getName();
            CommandMap p = a!=null && a.length>0 && a[0] instanceof CommandMap ? (CommandMap)a[0] : null;
            if(name.equals("processOrder")) {
                if(failProcess) throw new IllegalStateException("Injected processing failure");
                return processing.process(p.get("order_no"),p.get("order_state"),p.get("order_express"));
            }
            if(name.equals("order_admin_a")) return String.valueOf(orderState).equals(p.get("order_state")) ? Arrays.asList(order()) : Collections.emptyList();
            if(name.equals("order_detail")) return "42".equals(String.valueOf(p.get("order_no"))) ? Arrays.asList(order()) : Collections.emptyList();
            if(name.equals("order_detail_sub")) return Arrays.asList(row("GOODS_NO",9,"GOODS_NAME","Fixture Shirt","ORDER_DETAIL_AMOUNT",3,"ORDER_DETAIL_PRICE",3000,"COUPON_DISCOUNT",0,"ORDER_DISCOUNT_APPLY",3000,"ORDER_DETAIL_COLOR","Black","ORDER_DETAIL_SIZE","M"));
            if(name.equals("as_admin_list")) {
                if(failList) throw new IllegalStateException("Injected list failure");
                p.put("claimSchemaUnavailable",legacySchema);
                return String.valueOf(claimState).equals(p.get("as_state")) ? Arrays.asList(claim()) : Collections.emptyList();
            }
            if(name.equals("change_form_a")) return "31".equals(String.valueOf(p.get("as_no"))) ? Arrays.asList(claim()) : Collections.emptyList();
            if(name.equals("change_form_b")) return Arrays.asList(row("GOODS_ATT_NO",10,"GOODS_ATT_COLOR","Black","GOODS_ATT_SIZE","M","GOODS_ATT_AMOUNT",5));
            return Collections.emptyList();
        });
        ClaimService claims=new ClaimService() {
            @Override public List<Map<String,Object>> history(Map<String,Object> p) { return Collections.emptyList(); }
            @Override public List<Map<String,Object>> lines(Map<String,Object> p) { return Collections.emptyList(); }
            @Override public Map<String,Object> preview(Map<String,Object> p) {
                if(failPreview) throw new IllegalArgumentException("Fixture preview conflict");
                long qty=p.get("process_qty")==null ? 2-processed : Long.parseLong(p.get("process_qty").toString());
                if(qty<=0 || qty>2-processed) throw new IllegalArgumentException("Fixture quantity conflict");
                return row("QTY",qty,"REMAINING",2-processed,"CASH_AMOUNT",qty*1000,"USE_POINTS",0,"SAVE_POINTS",30,"RECOVER_POINTS",30,"AWARD_STATE","AWARDED");
            }
            @Override public String process(Map<String,Object> p, String action, Object admin) {
                if(failProcess) throw new IllegalStateException("Injected processing failure");
                if("CONFIRM".equals(action)) claimState=2;
                else if("REJECT".equals(action) || "CANCEL".equals(action)) claimState=3;
                else { processed+=Integer.parseInt(p.get("process_qty").toString()); claimState=processed==2 ? 3 : 2; }
                return "Fixture "+action+" recorded";
            }
        };
        AdminMainController controller=new AdminMainController();
        inject(controller,"adminMainService",main); inject(controller,"claimService",claims);
        stu.admin.goods.AdminGoodsController goods=new stu.admin.goods.AdminGoodsController();
        inject(goods,"adminGoodsDao",new stu.admin.goods.AdminGoodsDao() {
            @Override public List<Map<String,Object>> list(Map<String,Object> p) {
                return Arrays.asList(row("GOODS_NO",9,"GOODS_NAME","Fixture Shirt","GOODS_CATEGORY","top",
                    "GOODS_SELL_PRICE",1000,"GUBUN","0","TOTAL_COUNT",1));
            }
            @Override public Map<String,Object> edit(Map<String,Object> p) {
                return "9".equals(String.valueOf(p.get("IDX")))
                    ? row("GOODS_NO",9,"GOODS_NAME","Fixture Shirt","GOODS_CONTENT","Fixture content") : null;
            }
        });
        AdminLoginController login=new AdminLoginController();
        inject(login,"adminLoginService",(AdminLoginService)(id,password)->"fixture".equals(id) && "fixture".equals(password)
            ? row("ADMIN_SESSION_NO",1,"ADMIN_SESSION_ID","fixture","ADMIN_SESSION_NAME","Fixture Admin","ADMIN_SESSION_ROLE","ADMIN") : null);

        Tomcat tomcat=new Tomcat(); tomcat.setBaseDir(base.toString()); tomcat.setPort(0);
        tomcat.getConnector().setProperty("address","127.0.0.1");
        Context ctx=tomcat.addWebapp("/fixture",webapp.toString());
        ctx.setParentClassLoader(UiFixtureServer.class.getClassLoader());
        Tomcat.addServlet(ctx,"fixture",new HttpServlet() {
            @Override protected void service(HttpServletRequest request,HttpServletResponse response) throws IOException,ServletException {
                request.setCharacterEncoding("UTF-8"); response.setCharacterEncoding("UTF-8");
                String path=request.getServletPath();
                try {
                    if(path.equals("/__reset.do")) {
                        orderState=Integer.parseInt(Optional.ofNullable(request.getParameter("orderState")).orElse("2"));
                        claimState=Integer.parseInt(Optional.ofNullable(request.getParameter("claimState")).orElse("1"));
                        type=Integer.parseInt(Optional.ofNullable(request.getParameter("type")).orElse("2")); processed=0; invoice="0";
                        failList="true".equals(request.getParameter("failList")); failProcess="true".equals(request.getParameter("failProcess")); failPreview="true".equals(request.getParameter("failPreview"));
                        legacySchema="true".equals(request.getParameter("legacySchema"));
                        request.getSession().setAttribute("SESSION_NO",7); response.getWriter().print("RESET"); return;
                    }
                    if(path.equals("/__session.do")) {
                        HttpSession session=request.getSession(false);
                        response.setContentType("application/json"); response.getWriter().print("{\"customer\":"+(session==null?null:session.getAttribute("SESSION_NO"))+",\"admin\":"+(session==null?null:session.getAttribute("ADMIN_SESSION_NO"))+",\"orderState\":"+orderState+",\"claimState\":"+claimState+",\"processed\":"+processed+"}"); return;
                    }
                    if(path.equals("/logout.do")) { new LoginController().logout(request,new HashMap<String,Object>()); response.getWriter().print("LOGOUT"); return; }
                    CommandMap p=new CommandMap();
                    for(Map.Entry<String,String[]> entry:request.getParameterMap().entrySet()) p.put(entry.getKey(),entry.getValue()[0]);
                    ModelAndView mv;
                    switch(path) {
                        case "/adminLoginForm.do": mv=login.loginForm(); break;
                        case "/adminLoginAction.do": mv=login.loginAction(request); break;
                        case "/adminLogout.do": mv=login.logout(request); break;
                        case "/adminMain.do": mv=controller.adminView(p); break;
                        case "/adminGoodsList.do": mv=goods.goodsList(p,request); break;
                        case "/shop/goodsModifyForm.do": mv=goods.goodsModifyForm(p,request); break;
                        case "/order_admin_a.do": mv="POST".equals(request.getMethod()) ? controller.order_state(p,request,response) : controller.order_admin_a(p,request); break;
                        case "/order_detail.do": mv=controller.order_detail(p,request); break;
                        case "/as_admin.do": mv=controller.as_admin_list(p,request); break;
                        case "/as_ok.do": mv=controller.as_ok(p,request,response); break;
                        case "/as_cancle.do": mv=controller.as_cancle(p,request,response); break;
                        case "/asChangeForm.do": mv=controller.asChangeForm(p,request); break;
                        case "/asChange_ok.do": mv=controller.asChange_ok(p,request,response); break;
                        case "/cashback_ok.do": mv=controller.cashback_ok(p,request,response); break;
                        case "/coolAs_ok.do": mv=controller.coolAs_ok(p,request,response); break;
                        default: response.sendError(404); return;
                    }
                    if(mv.getViewName().startsWith("redirect:")) {
                        String url=request.getContextPath()+mv.getViewName().substring(9);
                        if(mv.getModel().containsKey("as_no")) url+="?as_no="+mv.getModel().get("as_no");
                        response.sendRedirect(url); return;
                    }
                    for(Map.Entry<String,Object> entry:mv.getModel().entrySet()) request.setAttribute(entry.getKey(),entry.getValue());
                    String jsp=mv.getViewName().equals("adminLogin") ? "admin/adminLogin" : mv.getViewName();
                    request.getRequestDispatcher("/WEB-INF/views/"+jsp+".jsp").forward(request,response);
                } catch(Exception ex) { throw new ServletException(ex); }
            }
        });
        ctx.addServletMappingDecoded("*.do","fixture");
        tomcat.start();
        Files.write(base.resolve("port.txt"),String.valueOf(tomcat.getConnector().getLocalPort()).getBytes(StandardCharsets.US_ASCII));
        tomcat.getServer().await();
    }
}
