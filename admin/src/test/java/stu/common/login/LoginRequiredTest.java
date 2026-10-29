package stu.common.login;

import static org.junit.Assert.*;
import java.io.*;
import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import javax.script.*;
import javax.servlet.http.*;
import org.junit.*;
import org.springframework.context.annotation.AnnotatedBeanDefinitionReader;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.stereotype.Controller;
import org.springframework.web.context.support.GenericWebApplicationContext;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.*;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/** Actual controller mappings and MVC interceptor discovery, without DB or mutations. */
public class LoginRequiredTest {
    private GenericWebApplicationContext context;
    private RequestMappingHandlerMapping mapping;
    private final LoginRequiredInterceptor interceptor = new LoginRequiredInterceptor();

    @Before public void setup() throws Exception {
        context = new GenericWebApplicationContext();
        new AnnotatedBeanDefinitionReader(context).register(LoginRequiredMvcConfiguration.class);
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(Controller.class));
        for (org.springframework.beans.factory.config.BeanDefinition bean : scanner.findCandidateComponents("stu")) {
            Class<?> type = Class.forName(bean.getBeanClassName());
            // Existing services intentionally remain uninjected: a login rejection must never call them.
            context.getBeanFactory().registerSingleton(type.getName(), type.newInstance());
        }
        context.refresh();
        mapping = new RequestMappingHandlerMapping();
        mapping.setApplicationContext(context);
        mapping.afterPropertiesSet();
    }
    @After public void cleanup() { context.close(); }

    static class Exchange {
        Map<String,Object> identity; // null = expired or nonexistent session
        Map<String,Object> attributes = new HashMap<String,Object>();
        Map<String,String> headers = new HashMap<String,String>(), outputHeaders = new HashMap<String,String>();
        Map<String,String[]> parameters = new HashMap<String,String[]>();
        String path, verb = "GET", contextPath = "/store", contentType;
        int status = 200;
        StringWriter body = new StringWriter();
        Exchange(String path) { this.path = path; }
        Exchange login(String key) { identity = new HashMap<String,Object>(); identity.put(key, 17); return this; }
        HttpSession session() {
            if (identity == null) return null;
            return (HttpSession) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{HttpSession.class},
                (p,m,a) -> {
                    if (m.getName().equals("getAttribute")) return identity.get(a[0]);
                    throw new AssertionError("Must not change the session: " + m.getName());
                });
        }
        HttpServletRequest request() {
            return (HttpServletRequest) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{HttpServletRequest.class},
                (p,m,a) -> {
                    switch(m.getName()) {
                    case "getSession": assertEquals(Boolean.FALSE, a[0]); return session();
                    case "getHeader": return headers.get(a[0]);
                    case "getHeaders": return Collections.enumeration(Collections.emptyList());
                    case "getContextPath": return contextPath;
                    case "getRequestURI": return contextPath + path;
                    case "getServletPath": return path;
                    case "getMethod": return verb;
                    case "getAttribute": return attributes.get(a[0]);
                    case "setAttribute": attributes.put((String)a[0], a[1]); return null;
                    case "removeAttribute": attributes.remove(a[0]); return null;
                    case "getParameterMap": return parameters;
                    case "getParameterNames": return Collections.enumeration(parameters.keySet());
                    case "getParameter": return parameters.containsKey(a[0]) ? parameters.get(a[0])[0] : null;
                    default:
                        if (m.getReturnType() == boolean.class) return false;
                        if (m.getReturnType() == int.class) return 0;
                        return null;
                    }
                });
        }
        HttpServletResponse response() {
            return (HttpServletResponse) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{HttpServletResponse.class},
                (p,m,a) -> {
                    switch(m.getName()) {
                    case "setStatus": status = (Integer)a[0]; return null;
                    case "setHeader": outputHeaders.put((String)a[0], (String)a[1]); return null;
                    case "setContentType": contentType = (String)a[0]; return null;
                    case "getWriter": return new PrintWriter(body);
                    default: throw new AssertionError("Unexpected response: " + m.getName());
                    }
                });
        }
    }

    private HandlerExecutionChain chain(Exchange ex) throws Exception {
        HandlerExecutionChain chain = mapping.getHandler(ex.request());
        assertNotNull("Missing route " + ex.path, chain);
        return chain;
    }
    private boolean proceed(Exchange ex) throws Exception {
        HandlerExecutionChain chain = chain(ex);
        assertNotNull(chain.getInterceptors());
        boolean discovered = false;
        for (HandlerInterceptor next : chain.getInterceptors()) {
            if (next instanceof LoginRequiredInterceptor) {
                discovered = true;
                return next.preHandle(ex.request(), ex.response(), chain.getHandler());
            }
        }
        assertTrue("MappedInterceptor was not discovered", discovered);
        return true;
    }
    private void rejected(Exchange ex, String loginPath) throws Exception {
        assertFalse(proceed(ex));
        assertEquals("no-store", ex.outputHeaders.get("Cache-Control"));
        assertEquals(ex.contextPath + loginPath, ex.outputHeaders.get("X-Login-Required"));
        assertEquals(200, ex.status);
        assertTrue(ex.contentType.startsWith("text/html"));
        assertTrue(ex.body.toString().contains("alert("));
        assertTrue(ex.body.toString().contains("window.location.replace("));
        assertTrue(ex.body.toString().contains("로그인 후 이용해 주세요."));
    }

    @Test public void guestCustomerWorkflowsStopBeforeBindingOrDatabase() throws Exception {
        String[] paths = {"/basket/basketList.do", "/basket/basketModify.do", "/basket/basketDelete.do",
            "/basket/basketAllDelete.do", "/basket/like.do", "/order/basketAllOrderWrite.do",
            "/order/basketSelectOrder.do", "/order/orderPay.do", "/order/orderModify.do",
            "/my/myMain.do", "/my/memberModify.do", "/my/memberModifyAction.do", "/my/memberDelete.do",
            "/my/memberDeleteAction.do", "/my/myPointList.do", "/my/myCouponList.do", "/my/myLikeList.do",
            "/my/goodsLikeDelete.do", "/my_side.do", "/my/openMyGoodsQna.do", "/my/myGoodsQnaList.do",
            "/my/openMyReview.do", "/my/myReviewList.do", "/myOrderList.do", "/order_ok.do",
            "/order_cancle.do", "/order_as_form.do", "/order_change.do", "/password_f.do",
            "/myAsList.do", "/my_detail.do", "/couponSave.do", "/shop/goodsLike.do", "/shop/basketPopUp.do",
            "/shop/insertBasket.do", "/shop/goodsOrder.do", "/shop/openQnaForm.do", "/shop/goodsQnaInsert.do",
            "/shop/openReviewForm.do", "/shop/insertReview.do", "/shop/openReviewUpdateForm.do", "/shop/updateReview.do",
            "/qna/openQnaWrite.do", "/qna/insertQna.do", "/qna/openQnaUpdate.do", "/qna/updateQna.do", "/qna/deleteQna.do"};
        for (String path : paths) {
            Exchange ex = new Exchange(path);
            if (path.matches(".*(memberModifyAction|password_f|goodsLike|insertBasket|goodsOrder|goodsQnaInsert|insertReview|updateReview|insertQna)\\.do")) ex.verb = "POST";
            rejected(ex, "/loginForm.do");
        }
    }

    @Test public void everyMarkedMappingRejectsGuestAndAllowsItsIdentity() throws Exception {
        int protectedCount = 0;
        for (Map.Entry<org.springframework.web.servlet.mvc.method.RequestMappingInfo,HandlerMethod> item : mapping.getHandlerMethods().entrySet()) {
            HandlerMethod handler = item.getValue();
            LoginRequired mark = handler.getMethodAnnotation(LoginRequired.class);
            if (mark == null) mark = handler.getBeanType().getAnnotation(LoginRequired.class);
            if (mark == null) continue;
            protectedCount++;
            Exchange guest = new Exchange("/unused");
            assertFalse(handler.toString(), interceptor.preHandle(guest.request(), guest.response(), handler));
            Exchange signed = new Exchange("/unused").login(mark.value().sessionKey);
            assertTrue(handler.toString(), interceptor.preHandle(signed.request(), signed.response(), handler));
            assertEquals("", signed.body.toString());
            assertNull(signed.outputHeaders.get("X-Login-Required"));
        }
        assertTrue("Missing protected workflows: " + protectedCount, protectedCount >= 80);
        System.out.println("Checked marked MVC mappings: " + protectedCount);
    }

    @Test public void publicBrowseAndAuthenticationStayPublic() throws Exception {
        String[] paths = {"/main.do", "/shop/goodsDetail.do", "/shop/goodsDetailList.do", "/shop/newGoodsList.do",
            "/notice/openNoticeList.do", "/notice/selectNoticeList.do", "/notice/openNoticeDetail.do",
            "/faq/openFaqList.do", "/faq/selectFaqList.do", "/qna/openQnaList.do", "/qna/selectQnaList.do",
            "/event/list.do", "/event/detail.do", "/loginForm.do", "/joinForm.do", "/findId.do", "/findPw.do",
            "/adminLoginForm.do"};
        for (String path : paths) assertTrue(path, proceed(new Exchange(path)));
        assertTrue(proceed(new Exchange("/adminLoginAction.do") {{ verb = "POST"; }}));
        assertTrue(proceed(new Exchange("/loginAction.do") {{ verb = "POST"; }}));
    }

    @Test public void sessionExpiryAndWrongIdentityGetLoginNotice() throws Exception {
        rejected(new Exchange("/my/memberModify.do").login("ADMIN_SESSION_NO"), "/loginForm.do");
        rejected(new Exchange("/adminMain.do").login("SESSION_NO"), "/adminLoginForm.do");
        Exchange blank = new Exchange("/myOrderList.do").login("SESSION_NO");
        blank.identity.put("SESSION_NO", "  "); rejected(blank, "/loginForm.do");
        Exchange empty = new Exchange("/myOrderList.do"); empty.identity = new HashMap<String,Object>();
        rejected(empty, "/loginForm.do");
        assertTrue(proceed(new Exchange("/adminMain.do").login("ADMIN_SESSION_NO")));
    }

    @Test public void ajaxAndJsonUse401WithContextAwareContract() throws Exception {
        for (String header : Arrays.asList("X-Requested-With", "Accept")) {
            Exchange ex = new Exchange("/my/myReviewList.do");
            ex.headers.put(header, header.equals("Accept") ? "application/json" : "XMLHttpRequest");
            assertFalse(proceed(ex)); assertEquals(401, ex.status);
            assertTrue(ex.contentType.startsWith("application/json"));
            Map<?,?> json = new com.fasterxml.jackson.databind.ObjectMapper().readValue(ex.body.toString(), Map.class);
            assertEquals(true, json.get("loginRequired")); assertEquals("/store/loginForm.do", json.get("loginUrl"));
        }
        Exchange root = new Exchange("/adminMain.do"); root.contextPath = "";
        rejected(root, "/adminLoginForm.do");
    }

    @Test public void deliberateMissingRoleAndOwnershipChecksRemainReachable() throws Exception {
        // A regular customer's session intentionally reaches these admin read handlers.
        for (String path : Arrays.asList("/order_detail.do", "/member_admin.do", "/member_admin_list.do",
                "/notice/openNoticeWrite.do", "/faq/openFaqWrite.do", "/shop/goodsModify.do")) {
            assertTrue(path, proceed(new Exchange(path).login("SESSION_NO")));
            assertTrue(path, proceed(new Exchange(path).login("ADMIN_SESSION_NO")));
            rejected(new Exchange(path), "/loginForm.do");
        }
        // Exercise the actual customer controller with an order belonging to someone else.
        Exchange ex = new Exchange("/my_detail.do").login("SESSION_NO");
        assertTrue(proceed(ex)); assertEquals(17, ex.identity.get("SESSION_NO"));
        ex.parameters.put("order_no", new String[]{"42"});
        stu.member.my.MyOrderController controller = new stu.member.my.MyOrderController();
        stu.admin.main.AdminMainService service = (stu.admin.main.AdminMainService) Proxy.newProxyInstance(
            getClass().getClassLoader(), new Class<?>[]{stu.admin.main.AdminMainService.class}, (p,m,a) -> {
                stu.common.common.CommandMap input = (stu.common.common.CommandMap)a[0];
                assertEquals("42", input.get("order_no"));
                assertNull(input.get("member_no"));
                Map<String,Object> foreignOrder = new HashMap<String,Object>();
                foreignOrder.put("ORDER_NO", 42); foreignOrder.put("MEMBER_NO", 99);
                return Collections.singletonList(foreignOrder);
            });
        inject(controller, "adminMainService", service);
        inject(controller, "claimService", new stu.claims.ClaimService() {
            @Override public List<Map<String,Object>> lines(Map<String,Object> p) { return Collections.emptyList(); }
            @Override public List<Map<String,Object>> history(Map<String,Object> p) { return Collections.emptyList(); }
        });
        stu.common.common.CommandMap input = new stu.common.common.CommandMap(); input.put("order_no", "42");
        ModelAndView result = controller.my_detail(input, ex.request());
        List<?> rows = (List<?>)result.getModel().get("my_detail");
        assertEquals(99, ((Map<?,?>)rows.get(0)).get("MEMBER_NO"));
    }

    private static void inject(Object target, String field, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(field); f.setAccessible(true); f.set(target, value);
    }

    @Test public void ajaxAlertIsSingleAndOrdinaryErrorsStillReachPageHandler() throws Exception {
        Path source = Paths.get(System.getProperty("login.test.sourceRoot", ".."),
            "shared-web/src/main/webapp/js/login-required.js");
        ScriptEngine js = new ScriptEngineManager().getEngineByName("nashorn");
        assertNotNull("Run with the project's Java 8 JDK", js);
        js.eval("var alerts=[], urls=[], filters=[], failures=[]; var window={alert:function(s){alerts.push(s);},location:{replace:function(s){urls.push(s);}}};"
            + "var jq={ajaxPrefilter:function(f){filters.push(f);}}; window.jQuery=jq;");
        String script = new String(Files.readAllBytes(source), StandardCharsets.UTF_8);
        js.eval(script); js.eval(script); // repeated includes must not duplicate filters/alerts
        js.eval("var localErrors=0, options={error:function(){localErrors++;}};"
            + "filters[0](options,{}, {fail:function(f){failures.push(f);}});"
            + "var expired={status:401,getResponseHeader:function(){return '/admin/adminLoginForm.do';}};"
            + "failures[0](expired); options.error(expired); options.error(expired);"
            + "if(alerts.length!==1 || urls.length!==1 || localErrors!==0 || filters.length!==1) throw 'duplicate or missing login alert';"
            + "if(urls[0]!=='/admin/adminLoginForm.do') throw 'incorrect redirect';"
            + "options.error({status:500,getResponseHeader:function(){return null;}});"
            + "options.error({status:401,getResponseHeader:function(){return null;}});"
            + "if(localErrors!==2) throw 'unrelated errors swallowed';");
    }
}
