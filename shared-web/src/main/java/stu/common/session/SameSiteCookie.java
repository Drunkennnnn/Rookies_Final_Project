package stu.common.session;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

/**
 * [CC 조치] 주통기 10. 웹 18. 쿠키 변조 조치 방법 3 (p.770~771)
 * "SameSite 속성은 Cookie API로 직접 지정 불가 -> 헤더로 세팅" 예시에 따라,
 * 로그인 시 새로 발급된 세션 쿠키의 Set-Cookie 헤더에 SameSite 속성을 붙인다.
 *
 * Tomcat 9.0.12는 SameSite 설정(sameSiteCookies)을 지원하지 않고, 이 프로젝트는 Servlet 2.5 API로
 * 컴파일되므로 응답 헤더 조회(getHeaders, Servlet 3.0)는 실행 중인 Tomcat 객체에서 호출한다.
 * 조회할 수 없는 환경이면 아무것도 바꾸지 않는다(세션 쿠키를 잃지 않도록).
 */
public final class SameSiteCookie {

    private static final String SET_COOKIE = "Set-Cookie";
    private static final String SAME_SITE = "SameSite=Lax";

    private SameSiteCookie() {
    }

    /** session의 ID를 담은 Set-Cookie 헤더(Tomcat이 발급한 세션 쿠키)에 SameSite=Lax 추가 */
    @SuppressWarnings("unchecked")
    public static void apply(HttpServletResponse response, HttpSession session) {
        if (response == null || session == null) return;
        try {
            Method getHeaders = response.getClass().getMethod("getHeaders", String.class);
            Collection<String> headers = (Collection<String>) getHeaders.invoke(response, SET_COOKIE);
            if (headers == null || headers.isEmpty()) return;

            String marker = "=" + session.getId();
            List<String> rewritten = new ArrayList<String>();
            boolean changed = false;
            for (String h : headers) {
                if (h != null && h.contains(marker) && !h.toLowerCase().contains("samesite")) {
                    rewritten.add(h + "; " + SAME_SITE);   // 예: JSESSIONID=...; Path=/; Secure; HttpOnly; SameSite=Lax
                    changed = true;
                } else {
                    rewritten.add(h);                      // 다른 쿠키는 그대로 유지
                }
            }
            if (!changed) return;

            response.setHeader(SET_COOKIE, rewritten.get(0));   // 기존 Set-Cookie 헤더를 모두 교체
            for (int i = 1; i < rewritten.size(); i++) {
                response.addHeader(SET_COOKIE, rewritten.get(i));
            }
        } catch (Exception e) {
            // getHeaders를 쓸 수 없는 환경: 기존 헤더 유지
        }
    }
}
