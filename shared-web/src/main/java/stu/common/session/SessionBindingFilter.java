package stu.common.session;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;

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
 * 3) 동시 로그인 제한: 한 계정은 마지막으로 로그인한 세션 하나만 유효하다.
 *    다른 곳에서 새로 로그인하면 이전 세션은 다음 요청 때 무효화된다
 *    (주통기 IS 조치 1 "동시 세션 로그인 여부 검사", 예시 maximumSessions(1)·maxSessionsPreventsLogin(false)와 같은 정책).
 * 고객 WAR(web)의 web.xml에만 등록한다. 관리자 WAR에는 등록하지 않는다.
 */
public class SessionBindingFilter implements Filter {

    static final String UA_KEY = "SESSION_BIND_UA";
    static final String IP_KEY = "SESSION_BIND_IP";
    static final String LOGIN_KEY = "SESSION_NO";

    /** 회원번호 → 현재 유효한(마지막으로 로그인한) 세션 ID */
    private static final ConcurrentHashMap<String, String> ACTIVE_SESSION = new ConcurrentHashMap<String, String>();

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

    /** 로그인 정보(SESSION_NO)를 세션에 기록한 직후 호출: 이 세션을 해당 계정의 유일한 유효 세션으로 등록한다. */
    public static void registerLogin(HttpSession session) {
        Object memberNo = session.getAttribute(LOGIN_KEY);
        if (memberNo != null) {
            ACTIVE_SESSION.put(String.valueOf(memberNo), session.getId());
        }
    }

    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (request instanceof HttpServletRequest) {
            HttpServletRequest http = (HttpServletRequest) request;
            HttpSession session = http.getSession(false);
            if (session != null) {
                try {
                    Object memberNo = session.getAttribute(LOGIN_KEY);
                    if (memberNo != null) {
                        if (!sameClient(http, session)) {
                            session.invalidate();               // 다른 브라우저·IP에서 세션 ID 재사용
                        } else if (!isActiveSession(String.valueOf(memberNo), session.getId())) {
                            session.invalidate();               // 같은 계정이 다른 곳에서 새로 로그인함
                        }
                    }
                } catch (IllegalStateException alreadyInvalid) {
                    // 이미 만료된 세션이면 그대로 진행
                }
            }
        }
        chain.doFilter(request, response);
    }

    static boolean isActiveSession(String memberNo, String sessionId) {
        // 서버 재시작 등으로 등록 정보가 없으면 현재 세션을 유효 세션으로 등록
        String active = ACTIVE_SESSION.putIfAbsent(memberNo, sessionId);
        return active == null || active.equals(sessionId);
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
