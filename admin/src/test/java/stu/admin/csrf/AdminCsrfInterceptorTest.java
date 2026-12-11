package stu.admin.csrf;

import static org.junit.Assert.*;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.*;
import javax.servlet.http.*;
import org.junit.Before;
import org.junit.Test;
import org.springframework.beans.factory.xml.XmlBeanDefinitionReader;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.io.FileSystemResource;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.handler.MappedInterceptor;

public class AdminCsrfInterceptorTest {
    public static class Actions {
        @AdminCsrfProtected public void save() { }
        public void read() { }
    }
    private final Actions actions = new Actions();
    private AdminCsrfInterceptor interceptor;
    private HandlerMethod save, read;

    @Before public void setup() throws Exception {
        interceptor=new AdminCsrfInterceptor();
        save=new HandlerMethod(actions,Actions.class.getMethod("save"));
        read=new HandlerMethod(actions,Actions.class.getMethod("read"));
    }

    private static class Session {
        final Map<String,Object> values=new HashMap<String,Object>();
        final HttpSession http=(HttpSession)Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class<?>[]{HttpSession.class},(p,m,a)->{
                if (m.getName().equals("getAttribute")) return values.get(a[0]);
                if (m.getName().equals("setAttribute")) {values.put((String)a[0],a[1]);return null;}
                return null;
            });
    }
    private static class Exchange {
        Session session;
        String method="GET", contentType;
        int status=200;
        final Map<String,Object> attributes=new HashMap<String,Object>();
        final Map<String,String[]> parameters=new HashMap<String,String[]>();
        final Map<String,List<String>> headers=new TreeMap<String,List<String>>(String.CASE_INSENSITIVE_ORDER);
        final Map<String,String> responseHeaders=new HashMap<String,String>();
        final StringWriter body=new StringWriter();
        final HttpServletRequest request=(HttpServletRequest)Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class<?>[]{HttpServletRequest.class},(p,m,a)->{
                switch(m.getName()) {
                    case "getSession": return session==null?null:session.http;
                    case "getMethod": return method;
                    case "getHeader": {
                        List<String> values=headers.get(a[0]);return values==null||values.isEmpty()?null:values.get(0);
                    }
                    case "getHeaders": {
                        List<String> values=headers.get(a[0]);return Collections.enumeration(values==null?Collections.<String>emptyList():values);
                    }
                    case "getParameterValues": return parameters.get(a[0]);
                    case "setAttribute": attributes.put((String)a[0],a[1]);return null;
                    case "getAttribute": return attributes.get(a[0]);
                    case "getContextPath": return "";
                    default: return null;
                }
            });
        final HttpServletResponse response=(HttpServletResponse)Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class<?>[]{HttpServletResponse.class},(p,m,a)->{
                switch(m.getName()) {
                    case "setStatus": status=(Integer)a[0];return null;
                    case "setHeader": responseHeaders.put((String)a[0],(String)a[1]);return null;
                    case "setContentType": contentType=(String)a[0];return null;
                    case "getWriter": return new PrintWriter(body);
                    default: return null;
                }
            });
        Exchange(Session session) {this.session=session;}
        Exchange header(String key,String... values){headers.put(key,Arrays.asList(values));return this;}
        Exchange parameter(String... values){parameters.put(AdminCsrfInterceptor.PARAMETER,values);return this;}
    }
    private String issue(Session session) throws Exception {
        Exchange e=new Exchange(session);assertTrue(interceptor.preHandle(e.request,e.response,read));
        String token=(String)e.attributes.get(AdminCsrfInterceptor.REQUEST_ATTRIBUTE);
        assertNotNull(token);assertTrue(token.matches("[0-9a-f]{64}"));
        assertEquals("no-store",e.responseHeaders.get("Cache-Control"));return token;
    }
    private Exchange post(Session session) {Exchange e=new Exchange(session);e.method="POST";return e;}
    private boolean run(Exchange e) throws Exception {return interceptor.preHandle(e.request,e.response,save);}

    @Test public void sessionTokenIsUnpredictableAndDifferentAcrossSessions() throws Exception {
        assertFalse(issue(new Session()).equals(issue(new Session())));
    }
    @Test public void sessionTokenIsStableAcrossFormsAndTabs() throws Exception {
        Session s=new Session();assertEquals(issue(s),issue(s));
    }
    @Test public void anonymousReadDoesNotCreateASessionOrToken() throws Exception {
        Exchange e=new Exchange(null);assertTrue(interceptor.preHandle(e.request,e.response,read));
        assertNull(e.attributes.get(AdminCsrfInterceptor.REQUEST_ATTRIBUTE));
    }
    @Test public void missingSessionIsRejected() throws Exception {
        Exchange e=post(null).parameter("a");
        assertFalse(run(e));assertEquals(403,e.status);
    }
    @Test public void missingTokenIsRejected() throws Exception {
        Session s=new Session();issue(s);Exchange e=post(s);
        assertFalse(run(e));assertEquals(403,e.status);
    }
    @Test public void guessedTokenIsRejected() throws Exception {
        Session s=new Session();issue(s);Exchange e=post(s).parameter(String.join("",Collections.nCopies(64,"0")));
        assertFalse(run(e));assertEquals(403,e.status);
    }
    @Test public void formTokenIsAccepted() throws Exception {
        Session s=new Session();Exchange e=post(s).parameter(issue(s));
        assertTrue(run(e));assertEquals(200,e.status);
    }
    @Test public void ajaxHeaderTokenIsAccepted() throws Exception {
        Session s=new Session();Exchange e=post(s).header(AdminCsrfInterceptor.HEADER,issue(s));
        assertTrue(run(e));
    }
    @Test public void matchingHeaderAndFormTokenAreAccepted() throws Exception {
        Session s=new Session();String token=issue(s);
        assertTrue(run(post(s).parameter(token).header(AdminCsrfInterceptor.HEADER,token)));
    }
    @Test public void anotherSessionsTokenIsRejected() throws Exception {
        Session s=new Session();issue(s);
        Exchange e=post(s).parameter(issue(new Session()));assertFalse(run(e));assertEquals(403,e.status);
    }
    @Test public void duplicateParametersAreRejected() throws Exception {
        Session s=new Session();String token=issue(s);
        assertFalse(run(post(s).parameter(token,token)));
    }
    @Test public void duplicateHeadersAreRejected() throws Exception {
        Session s=new Session();String token=issue(s);
        assertFalse(run(post(s).header(AdminCsrfInterceptor.HEADER,token,token)));
    }
    @Test public void conflictingHeaderAndParameterAreRejected() throws Exception {
        Session s=new Session();String token=issue(s);
        assertFalse(run(post(s).parameter("invalid").header(AdminCsrfInterceptor.HEADER,token)));
    }
    @Test public void malformedTokenValuesAreRejected() throws Exception {
        Session s=new Session();issue(s);
        for(String value:new String[]{"","a","<script>","token token","\n","Ｇ"}) {
            Exchange e=post(s).parameter(value);assertFalse(run(e));assertEquals(403,e.status);
        }
    }
    @Test public void protectedGetAndOtherMethodsAreRejectedEvenWithAToken() throws Exception {
        Session s=new Session();String token=issue(s);
        for(String method:new String[]{"GET","HEAD","PUT","DELETE"}) {
            Exchange e=new Exchange(s).parameter(token);e.method=method;
            assertFalse(run(e));assertEquals(405,e.status);assertEquals("POST",e.responseHeaders.get("Allow"));
        }
    }
    @Test public void invalidRequestsDoNotInvalidateOtherOpenForms() throws Exception {
        Session s=new Session();String token=issue(s);
        assertFalse(run(post(s).parameter("bad")));
        assertTrue(run(post(s).parameter(token)));assertEquals(token,issue(s));
    }
    @Test public void unmarkedAdminActionsAreNotRestricted() throws Exception {
        Exchange e=post(null);assertTrue(interceptor.preHandle(e.request,e.response,read));assertEquals(200,e.status);
    }
    @Test public void ajaxRejectionHasJsonMessageWithoutLeakingTheToken() throws Exception {
        Session s=new Session();String token=issue(s);
        Exchange e=post(s).header("X-Requested-With","XMLHttpRequest");
        assertFalse(run(e));assertEquals("application/json;charset=UTF-8",e.contentType);
        assertTrue(e.body.toString().contains("\"csrfError\":true"));assertFalse(e.body.toString().contains(token));
    }
    @Test public void browserRejectionHasAnHtmlAlert() throws Exception {
        Exchange e=post(null);assertFalse(run(e));
        assertEquals("text/html;charset=UTF-8",e.contentType);
        assertTrue(e.body.toString().contains("role=\"alert\""));
    }
    @Test public void concurrentPagesReceiveOneSessionToken() throws Exception {
        Session s=new Session();ExecutorService pool=Executors.newFixedThreadPool(4);
        try {
            List<Future<String>> values=new ArrayList<Future<String>>();
            for(int i=0;i<12;i++)values.add(pool.submit(()->issue(s)));
            Set<String> tokens=new HashSet<String>();for(Future<String> value:values)tokens.add(value.get());
            assertEquals(1,tokens.size());
        } finally {pool.shutdownNow();}
    }
    @Test public void requestedActionsAndNoticeAliasesAreMarked() throws Exception {
        marked("stu.admin.coupon.AdminCouponController","CouponInU",true);
        marked("stu.admin.event.AdminEventController","adminEventInU",true);
        marked("stu.admin.notice.AdminNoticeController","updateNotice",true);
        marked("stu.admin.notice.AdminNoticeController","deleteNotice",true);
        marked("stu.admin.board.AdminPostController","delete",true);
        marked("stu.admin.faq.AdminFaqController","updateFaq",true);
        marked("stu.admin.faq.AdminFaqController","deleteFaq",true);
        marked("stu.admin.goods.AdminGoodsController","goodsWrite",false);
        marked("stu.admin.event.AdminEventController","deleteEvent",false);
    }
    @Test public void adminServletXmlRegistersTheInterceptor() {
        String root=System.getProperty("admin.test.projectRoot",".");
        GenericApplicationContext context=new GenericApplicationContext();
        try {
            new XmlBeanDefinitionReader(context).loadBeanDefinitions(new FileSystemResource(
                Paths.get(root,"admin/src/main/webapp/WEB-INF/config/admin-csrf-servlet.xml").toFile()));
            context.refresh();
            Map<String,MappedInterceptor> mapped=context.getBeansOfType(MappedInterceptor.class);
            assertEquals(1,mapped.size());
            assertTrue(mapped.values().iterator().next().getInterceptor() instanceof AdminCsrfInterceptor);
        } finally {context.close();}
    }
    private void marked(String type,String name,boolean expected)throws Exception {
        for(Method method:Class.forName(type).getDeclaredMethods())if(method.getName().equals(name)){
            assertEquals(type+"."+name,expected,method.isAnnotationPresent(AdminCsrfProtected.class));return;
        }
        fail("Missing action: "+type+"."+name);
    }
}
