package stu.common.session;

import java.io.IOException;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpServletResponseWrapper;
import javax.servlet.http.HttpSession;

/**
 * [IS 조치 · 결과보고서 외] URL 세션 ID 노출 차단
 *  - Tomcat은 세션 쿠키가 아직 없는 요청에서 링크·리다이렉트 주소에 ";jsessionid=세션ID"를 붙인다(URL rewriting).
 *    URL에 실린 세션 ID는 주소 복사, Referer 헤더, 접근 로그로 유출될 수 있다.
 *  - Servlet 2.5 web.xml에서는 tracking-mode(COOKIE) 설정을 쓸 수 없어 필터로 처리한다.
 *  1) 응답의 encodeURL / encodeRedirectURL 이 URL을 바꾸지 않도록 감싼다 → 세션 ID를 URL에 붙이지 않음
 *  2) URL로 전달된 세션 ID(쿠키가 아닌)는 사용하지 않는다 → 공격자가 준 링크로 세션 고정 방지
 */
public class NoUrlSessionIdFilter implements Filter {

    public void init(FilterConfig filterConfig) throws ServletException {
    }

    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (!(request instanceof HttpServletRequest) || !(response instanceof HttpServletResponse)) {
            chain.doFilter(request, response);
            return;
        }
        HttpServletRequest http = (HttpServletRequest) request;

        if (http.isRequestedSessionIdFromURL()) {           // 예: /main.do;jsessionid=ABC... 로 들어온 요청
            HttpSession urlSession = http.getSession(false);
            if (urlSession != null) {
                try {
                    urlSession.invalidate();                  // URL로 지정된 세션은 폐기
                } catch (IllegalStateException alreadyInvalid) {
                    // 이미 만료된 세션
                }
            }
        }
        chain.doFilter(request, new NoUrlSessionIdResponse((HttpServletResponse) response));
    }

    public void destroy() {
    }

    /** encodeURL 계열이 세션 ID를 붙이지 않고 URL을 그대로 돌려주는 응답 */
    public static class NoUrlSessionIdResponse extends HttpServletResponseWrapper {
        public NoUrlSessionIdResponse(HttpServletResponse response) {
            super(response);
        }

        @Override
        public String encodeURL(String url) {
            return url;
        }

        @Override
        public String encodeRedirectURL(String url) {
            return url;
        }

        @Override
        @SuppressWarnings("deprecation")
        public String encodeUrl(String url) {
            return url;
        }

        @Override
        @SuppressWarnings("deprecation")
        public String encodeRedirectUrl(String url) {
            return url;
        }
    }
}
