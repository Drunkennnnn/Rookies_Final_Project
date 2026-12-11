package stu.admin.csrf;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.handler.HandlerInterceptorAdapter;

/** Admin WAR only. DispatcherServlet resolves multipart form fields before preHandle. */
public final class AdminCsrfInterceptor extends HandlerInterceptorAdapter {
    public static final String SESSION_KEY = "ADMIN_CSRF_TOKEN";
    public static final String REQUEST_ATTRIBUTE = "adminCsrfToken";
    public static final String PARAMETER = "_csrf";
    public static final String HEADER = "X-CSRF-TOKEN";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final ObjectMapper JSON = new ObjectMapper();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
            Object handler) throws IOException {
        boolean protectedAction = handler instanceof HandlerMethod
            && ((HandlerMethod)handler).getMethodAnnotation(AdminCsrfProtected.class) != null;
        HttpSession session = request.getSession(false);
        if (protectedAction) {
            if (!"POST".equals(request.getMethod())) {
                response.setHeader("Allow", "POST");
                return reject(request, response, 405, "POST 요청으로 다시 시도해 주세요.");
            }
            Object expected = session == null ? null : session.getAttribute(SESSION_KEY);
            if (!(expected instanceof String) || !validRequest(request, (String)expected))
                return reject(request, response, 403,
                    "요청을 확인할 수 없습니다. 입력 화면을 다시 열고 시도해 주세요.");
        }
        if (session != null) {
            String token;
            synchronized (session) {
                Object existing = session.getAttribute(SESSION_KEY);
                if (existing instanceof String && ((String)existing).matches("[0-9a-f]{64}")) {
                    token = (String)existing;
                } else {
                    byte[] bytes = new byte[32];
                    RANDOM.nextBytes(bytes);
                    StringBuilder value = new StringBuilder(64);
                    for (byte part : bytes) {
                        value.append(Character.forDigit((part >>> 4) & 15, 16));
                        value.append(Character.forDigit(part & 15, 16));
                    }
                    token = value.toString();
                    session.setAttribute(SESSION_KEY, token);
                }
            }
            request.setAttribute(REQUEST_ATTRIBUTE, token);
            response.setHeader("Cache-Control", "no-store");
        }
        return true;
    }

    private boolean validRequest(HttpServletRequest request, String expected) {
        Enumeration<String> headers = request.getHeaders(HEADER);
        String header = null;
        if (headers != null && headers.hasMoreElements()) {
            header = headers.nextElement();
            if (headers.hasMoreElements() || !matches(expected, header)) return false;
        }
        String[] parameters = request.getParameterValues(PARAMETER);
        if (parameters != null && (parameters.length != 1 || !matches(expected, parameters[0])))
            return false;
        return header != null || parameters != null;
    }

    private boolean matches(String expected, String actual) {
        return actual != null && expected.matches("[0-9a-f]{64}")
            && actual.matches("[0-9a-f]{64}")
            && MessageDigest.isEqual(expected.getBytes(StandardCharsets.US_ASCII),
                                     actual.getBytes(StandardCharsets.US_ASCII));
    }

    private boolean reject(HttpServletRequest request, HttpServletResponse response,
            int status, String message) throws IOException {
        response.setStatus(status);
        response.setHeader("Cache-Control", "no-store");
        String accept = request.getHeader("Accept");
        if ("XMLHttpRequest".equalsIgnoreCase(request.getHeader("X-Requested-With"))
                || (accept != null && accept.contains("application/json"))) {
            response.setContentType("application/json;charset=UTF-8");
            Map<String,Object> body = new LinkedHashMap<String,Object>();
            body.put("csrfError", true);
            body.put("message", message);
            JSON.writeValue(response.getWriter(), body);
        } else {
            response.setContentType("text/html;charset=UTF-8");
            response.getWriter().write("<!doctype html><html lang=\"ko\"><head><meta charset=\"UTF-8\">"
                + "<title>요청 확인</title></head><body>"
                + "<div role=\"alert\" class=\"alert alert-danger\">" + message
                + "</div></body></html>");
        }
        return false;
    }
}
