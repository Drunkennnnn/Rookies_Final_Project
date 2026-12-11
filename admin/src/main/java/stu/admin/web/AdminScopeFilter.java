package stu.admin.web;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletContext;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.springframework.core.OrderComparator;
import org.springframework.util.ClassUtils;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.context.support.WebApplicationContextUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.FrameworkServlet;
import org.springframework.web.servlet.HandlerExecutionChain;
import org.springframework.web.servlet.HandlerMapping;

/**
 * 관리자 WAR에만 등록하는 진단 범위 필터.
 * 관리자 호스트에 함께 포함된 고객 화면(공유 컨트롤러·루트 JSP)을 404로 막고,
 * stu.admin 패키지의 관리자 컨트롤러와 관리자 화면이 실제로 쓰는 공유 기능만 통과시킨다.
 * 고객용 WAR와 공유 소스는 변경하지 않는다.
 */
public class AdminScopeFilter implements Filter {
    static final String ADMIN_PACKAGE = "stu.admin.";
    /** 관리자 화면이 호출하지만 공유 컨트롤러에 있는 경로. form_bottom.jspf 의 CKEditor 업로드. */
    static final Set<String> SHARED_ALLOWED = Collections.unmodifiableSet(
        new HashSet<String>(Arrays.asList("/ckeditor/fileupload.do")));
    /** 루트 JSP 중 관리자 첫 화면으로 forward 하는 index.jsp 만 허용. */
    static final Set<String> JSP_ALLOWED = Collections.unmodifiableSet(
        new HashSet<String>(Arrays.asList("/index.jsp")));
    private static final String DISPATCHER_NAME = "action";

    private ServletContext servletContext;

    public void init(FilterConfig config) throws ServletException {
        servletContext = config.getServletContext();
    }

    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest http = (HttpServletRequest) request;
        String path = path(http);
        if (allowed(http, path)) chain.doFilter(request, response);
        else ((HttpServletResponse) response).sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    boolean allowed(HttpServletRequest request, String path) throws ServletException {
        if (path.endsWith(".jsp")) return JSP_ALLOWED.contains(path);
        if (!path.endsWith(".do") || SHARED_ALLOWED.contains(path)) return true;
        Object handler = resolveHandler(request);
        // 매핑이 없는 요청은 기존처럼 DispatcherServlet 이 404 로 처리한다.
        return handler == null || isAdmin(handler);
    }

    static boolean isAdmin(Object handler) {
        Class<?> type = handler instanceof HandlerMethod
            ? ((HandlerMethod) handler).getBeanType() : handler.getClass();
        return ClassUtils.getUserClass(type).getName().startsWith(ADMIN_PACKAGE);
    }

    /** DispatcherServlet 과 같은 순서로 HandlerMapping 을 조회해 실제 처리 컨트롤러를 찾는다. */
    Object resolveHandler(HttpServletRequest request) throws ServletException {
        WebApplicationContext context = WebApplicationContextUtils.getWebApplicationContext(
            servletContext, FrameworkServlet.SERVLET_CONTEXT_PREFIX + DISPATCHER_NAME);
        if (context == null) throw new ServletException("관리자 DispatcherServlet 컨텍스트를 찾을 수 없습니다.");
        List<HandlerMapping> mappings =
            new ArrayList<HandlerMapping>(context.getBeansOfType(HandlerMapping.class).values());
        OrderComparator.sort(mappings);
        for (HandlerMapping mapping : mappings) {
            try {
                HandlerExecutionChain found = mapping.getHandler(request);
                if (found != null) return found.getHandler();
            } catch (Exception error) {
                throw new ServletException(error);
            }
        }
        return null;
    }

    static String path(HttpServletRequest request) {
        String path = request.getServletPath();
        if (request.getPathInfo() != null) path += request.getPathInfo();
        return path;
    }

    public void destroy() { }
}
