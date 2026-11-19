package stu.common.csrf;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

/**
 * [CF 조치] 사용자 웹 CSRF 방어 필터 (고객 WAR 전용, web/web.xml 에만 등록)
 *
 * 주통기 2026 10. Web Application - CF(크로스사이트 요청 위조) 조치 방법
 *  - 조치 1: 세션별 예측 불가능한 토큰(SecureRandom) 발급 → 요청 속성 csrfToken 으로 화면에 전달
 *  - 조치 2: 중요 요청(PROTECTED)은 서버에서 토큰 검증, 누락·위조 시 403 차단
 *            (검증 성공 시 토큰 교체 = 1회용 토큰)
 *  - 조치 3: Origin/Referer 헤더가 있으면 호스트가 자기 사이트인지 확인, 다르면 403
 *  - 조치 4·5: SameSite=Lax, Secure/HttpOnly 는 CC 조치(SameSiteCookie)·Tomcat 설정으로 기적용
 */
public class CsrfFilter implements Filter {

    public static final String SESSION_KEY = "csrfToken";
    public static final String REQUEST_ATTR = "csrfToken";
    public static final String PARAM_NAME = "_csrf";
    public static final String HEADER_NAME = "X-CSRF-TOKEN";

    /** 결과보고서 CF 대상 상태변경 요청 (메서드와 무관하게 토큰 필수 → GET 우회도 차단) */
    static final Set<String> PROTECTED = Collections.unmodifiableSet(new HashSet<String>(Arrays.asList(
            "/my/memberDeleteAction.do",   // 회원 탈퇴
            "/my/memberModifyAction.do",   // 회원정보 수정
            "/order/orderModify.do",       // 주문 상세(my_detail.do) 배송지 변경
            "/basket/basketModify.do",     // 장바구니 수량 변경
            "/qna/insertQna.do"            // QnA 글 등록 (openQnaWrite.do 화면에서 전송)
    )));

    private static final SecureRandom RANDOM = new SecureRandom();

    public void init(FilterConfig filterConfig) throws ServletException { }
    public void destroy() { }

    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;

        String path = request.getRequestURI().substring(request.getContextPath().length());
        int semi = path.indexOf(';');
        if (semi >= 0) path = path.substring(0, semi);

        if (PROTECTED.contains(path)) {
            HttpSession session = request.getSession(false);
            String expected = session == null ? null : (String) session.getAttribute(SESSION_KEY);

            if (!sameOrigin(request)) {               // 조치 3
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "CSRF origin check failed");
                return;
            }
            String actual = request.getHeader(HEADER_NAME);
            if (actual == null || actual.length() == 0) actual = request.getParameter(PARAM_NAME);
            if (!matches(expected, actual)) {         // 조치 2
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "CSRF token invalid");
                return;
            }
            // 1회용: 검증 성공 시 새 토큰으로 교체
            String fresh = newToken();
            session.setAttribute(SESSION_KEY, fresh);
            request.setAttribute(REQUEST_ATTR, fresh);
            response.setHeader(HEADER_NAME, fresh);   // Ajax 화면이 새 토큰을 이어받도록
        } else {
            HttpSession session = request.getSession(false);
            if (session != null) {                    // 조치 1
                String token = (String) session.getAttribute(SESSION_KEY);
                if (token == null) {
                    token = newToken();
                    session.setAttribute(SESSION_KEY, token);
                }
                request.setAttribute(REQUEST_ATTR, token);
            }
        }
        chain.doFilter(req, res);
    }

    /** Origin(없으면 Referer) 호스트가 요청 Host 와 같으면 true. 둘 다 없으면 토큰 검증에 맡김 */
    static boolean sameOrigin(HttpServletRequest request) {
        String source = request.getHeader("Origin");
        if (source == null || source.length() == 0 || "null".equals(source)) {
            source = request.getHeader("Referer");
        }
        if (source == null || source.length() == 0) return true;
        try {
            String host = new URI(source).getHost();
            return host != null && host.equalsIgnoreCase(request.getServerName());
        } catch (Exception e) {
            return false;
        }
    }

    static boolean matches(String expected, String actual) {
        if (expected == null || actual == null) return false;
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                                     actual.getBytes(StandardCharsets.UTF_8));
    }

    static String newToken() {
        byte[] b = new byte[32];
        RANDOM.nextBytes(b);
        StringBuilder sb = new StringBuilder(64);
        for (byte x : b) sb.append(String.format("%02x", x & 0xff));
        return sb.toString();
    }
}
