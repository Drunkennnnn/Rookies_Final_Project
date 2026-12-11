package stu.admin.web;

import static org.junit.Assert.*;
import java.lang.reflect.Proxy;
import javax.servlet.FilterChain;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.junit.Test;
import org.springframework.web.method.HandlerMethod;
import stu.admin.server.AdminServerController;
import stu.common.main.MainController;

public class AdminScopeFilterTest {
    private Integer error;
    private boolean passed;

    private static class Fixed extends AdminScopeFilter {
        private final Object handler;
        Fixed(Object handler) { this.handler = handler; }
        @Override Object resolveHandler(HttpServletRequest request) { return handler; }
    }

    private void run(AdminScopeFilter filter, final String path) throws Exception {
        error = null; passed = false;
        HttpServletRequest request = (HttpServletRequest) Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class<?>[]{HttpServletRequest.class},
            (p, m, a) -> m.getName().equals("getServletPath") ? path : null);
        HttpServletResponse response = (HttpServletResponse) Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class<?>[]{HttpServletResponse.class},
            (p, m, a) -> { if (m.getName().equals("sendError")) error = (Integer) a[0]; return null; });
        filter.doFilter(request, response, new FilterChain() {
            public void doFilter(ServletRequest q, ServletResponse s) { passed = true; }
        });
    }

    private static Object handler(Object bean, String method) throws Exception {
        for (java.lang.reflect.Method m : bean.getClass().getMethods())
            if (m.getName().equals(method)) return new HandlerMethod(bean, m);
        throw new AssertionError(method);
    }

    @Test public void customerControllerOnAdminHostIsNotFound() throws Exception {
        run(new Fixed(handler(new MainController(), "openMainList")), "/main.do");
        assertEquals(Integer.valueOf(404), error);
        assertFalse(passed);
    }

    @Test public void adminControllerStillWorks() throws Exception {
        run(new Fixed(handler(new AdminServerController(), "command")), "/checkPing.do");
        assertNull(error);
        assertTrue(passed);
    }

    @Test public void editorUploadUsedByAdminFormsStillWorks() throws Exception {
        run(new Fixed(new Object()), "/ckeditor/fileupload.do");
        assertTrue(passed);
    }

    @Test public void unmappedRequestKeepsDispatcherBehaviour() throws Exception {
        run(new Fixed(null), "/nothing.do");
        assertTrue(passed);
    }

    @Test public void customerRootJspIsNotFoundButIndexForwards() throws Exception {
        run(new Fixed(null), "/joinForm.jsp");
        assertEquals(Integer.valueOf(404), error);
        run(new Fixed(null), "/index.jsp");
        assertTrue(passed);
    }

    @Test public void staticResourcesPass() throws Exception {
        run(new Fixed(null), "/css/admin-ui.css");
        assertTrue(passed);
    }
}
