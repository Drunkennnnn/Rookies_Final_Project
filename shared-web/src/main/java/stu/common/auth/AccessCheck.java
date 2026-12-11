package stu.common.auth;

import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

/**
 * [IN 조치] 서버 사이드 사용자 권한 검증 공통 함수 (주통기 IN 조치 방법 1 "세션을 이용한 사용자 검증 로직을 서버 측에 구현").
 * 요청 파라미터의 회원번호를 믿지 않고, 로그인 세션의 회원번호(SESSION_NO)를 기준으로 자원의 소유자인지 확인한다.
 */
public final class AccessCheck {

    private static final String QNA_READABLE_KEY = "QNA_READABLE_NO";

    private AccessCheck() {
    }

    /** 로그인 세션의 회원번호. 로그인하지 않았으면 null */
    public static Object sessionMemberNo(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session == null ? null : session.getAttribute("SESSION_NO");
    }

    /** rows(로그인 회원 본인의 목록) 안에 key 값이 value인 행이 있는지 = 요청한 번호가 본인 소유인지 */
    public static boolean containsValue(List<Map<String, Object>> rows, String key, Object value) {
        if (rows == null || value == null) return false;
        String target = String.valueOf(value).trim();
        if (target.isEmpty()) return false;
        for (Map<String, Object> row : rows) {
            if (target.equals(String.valueOf(row.get(key)).trim())) return true;
        }
        return false;
    }

    /** 고객 쇼핑몰의 관리자 계정 여부 (화면의 관리자 버튼 표시 조건과 같은 기준: SESSION_ID = admin) */
    public static boolean isCustomerAdmin(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object id = session == null ? null : session.getAttribute("SESSION_ID");
        return id != null && "admin".equals(String.valueOf(id).trim());
    }

    /** 비밀글 비밀번호 확인을 통과한 글 번호를 세션에 기록 */
    @SuppressWarnings("unchecked")
    public static void allowQnaRead(HttpServletRequest request, Object qnaNo) {
        if (qnaNo == null) return;
        HttpSession session = request.getSession(true);
        Set<String> allowed = (Set<String>) session.getAttribute(QNA_READABLE_KEY);
        if (allowed == null) {
            allowed = new HashSet<String>();
            session.setAttribute(QNA_READABLE_KEY, allowed);
        }
        allowed.add(String.valueOf(qnaNo).trim());
    }

    /** 비밀번호 확인을 통과한 비밀글인지 */
    @SuppressWarnings("unchecked")
    public static boolean canReadQna(HttpServletRequest request, Object qnaNo) {
        HttpSession session = request.getSession(false);
        if (session == null || qnaNo == null) return false;
        Set<String> allowed = (Set<String>) session.getAttribute(QNA_READABLE_KEY);
        return allowed != null && allowed.contains(String.valueOf(qnaNo).trim());
    }

    /** 권한 없음: 403 Forbidden 응답 (주통기 IN 예시의 FORBIDDEN 처리와 같음). 호출한 컨트롤러는 null을 반환한다 */
    public static void forbid(HttpServletResponse response) throws IOException {
        response.sendError(HttpServletResponse.SC_FORBIDDEN);
    }
}
