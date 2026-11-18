package stu.common.session;

import java.io.IOException;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

/**
 * [IS·CC 조치] 고객용 로그인 세션 보호.
 * 1) 로그인 성공 시 기존 세션을 폐기하고 새 세션 ID를 발급한다(세션 고정 방지).
 * 2) 로그인 세션을 발급받은 브라우저(User-Agent)와 접속 IP에 묶고,
 *    다른 브라우저·IP에서 같은 세션 ID로 요청하면 세션을 무효화한다(세션 탈취·쿠키 재사용 방지).
 * 고객 WAR(web)의 web.xml에만 등록한다. 관리자 WAR에는 등록하지 않는다.
 */
public class SessionBindingFilter implements Filter {

    static final String UA_KEY = "SESSION_BIND_UA";
    static final String IP_KEY = "SESSION_BIND_IP";
    static final String LOGIN_KEY = "SESSION_NO";

    /** 로그인 성공 시 호출: 기존 세션을 폐기하고 새 세션을 만들어 접속 정보를 기록한다. */
    public static HttpSession renewSession(HttpServletRequest request) {
        HttpSession old = request.getSession(false);
        if (old != null) {
            try {
                old.invalidate();
            } catch (IllegalStateException alreadyInvalid) {
                // 이미 만료된 세션이면 그대로 진행
            }
        }
        HttpSession session = request.getSession(true);
        session.setAttribute(UA_KEY, userAgent(request));
        session.setAttribute(IP_KEY, remoteIp(request));
        return session;
    }

    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (request instanceof HttpServletRequest) {
            HttpServletRequest http = (HttpServletRequest) request;
            HttpSession session = http.getSession(false);
            if (session != null) {
                try {
                    if (session.getAttribute(LOGIN_KEY) != null && !sameClient(http, session)) {
                        session.invalidate();
                    }
                } catch (IllegalStateException alreadyInvalid) {
                    // 이미 만료된 세션이면 그대로 진행
                }
            }
        }
        chain.doFilter(request, response);
    }

    static boolean sameClient(HttpServletRequest request, HttpSession session) {
        return userAgent(request).equals(session.getAttribute(UA_KEY))
                && remoteIp(request).equals(session.getAttribute(IP_KEY));
    }

    static String userAgent(HttpServletRequest request) {
        String ua = request.getHeader("User-Agent");
        return ua == null ? "" : ua;
    }

    static String remoteIp(HttpServletRequest request) {
        String ip = request.getRemoteAddr();
        return ip == null ? "" : ip;
    }

    public void init(FilterConfig filterConfig) throws ServletException {
    }

    public void destroy() {
    }
}
