package stu.common.login;

import java.util.LinkedHashMap;
import java.util.Map;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.handler.HandlerInterceptorAdapter;
import org.springframework.web.util.HtmlUtils;

/** Handles missing login before argument binding, service calls or JSP rendering. */
public class LoginRequiredInterceptor extends HandlerInterceptorAdapter {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String MESSAGE = "로그인 후 이용해 주세요.";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
            Object handler) throws Exception {
        if (!(handler instanceof HandlerMethod)) return true;
        HandlerMethod method = (HandlerMethod) handler;
        LoginRequired required = method.getMethodAnnotation(LoginRequired.class);
        if (required == null) {
            required = AnnotationUtils.findAnnotation(method.getBeanType(), LoginRequired.class);
        }
        if (required == null) return true;

        HttpSession session = request.getSession(false);
        if (hasIdentity(session, required.value().sessionKey)
                || (required.value() == LoginRequired.Identity.SIGNED_IN
                    && hasIdentity(session, "ADMIN_SESSION_NO"))) return true;

        String loginUrl = request.getContextPath() + required.value().loginPath;
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("X-Login-Required", loginUrl);
        String accept = request.getHeader("Accept");
        if ("XMLHttpRequest".equalsIgnoreCase(request.getHeader("X-Requested-With"))
                || (accept != null && accept.contains("application/json"))) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json;charset=UTF-8");
            Map<String, Object> body = new LinkedHashMap<String, Object>();
            body.put("loginRequired", true);
            body.put("message", MESSAGE);
            body.put("loginUrl", loginUrl);
            response.getWriter().write(JSON.writeValueAsString(body));
        } else {
            // A redirect alone cannot display an alert, and sendError replaces the body in Tomcat.
            response.setContentType("text/html;charset=UTF-8");
            String jsUrl = JSON.writeValueAsString(loginUrl).replace("<", "\\u003c");
            response.getWriter().write("<!doctype html><html lang=\"ko\"><head><meta charset=\"UTF-8\">"
                + "<title>로그인 안내</title></head><body><script>alert("
                + JSON.writeValueAsString(MESSAGE) + ");window.location.replace(" + jsUrl
                + ");</script><noscript>" + MESSAGE + " <a href=\""
                + HtmlUtils.htmlEscape(loginUrl) + "\">로그인</a></noscript></body></html>");
        }
        return false;
    }

    private boolean hasIdentity(HttpSession session, String key) {
        Object identity = session == null ? null : session.getAttribute(key);
        return identity != null && !identity.toString().trim().isEmpty();
    }
}
