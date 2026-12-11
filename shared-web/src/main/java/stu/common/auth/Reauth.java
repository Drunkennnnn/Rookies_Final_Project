package stu.common.auth;

import javax.servlet.http.HttpSession;

/**
 * [IA 조치] 재인증(비밀번호 재확인) 여부를 서버 세션에서 검증 (주통기 IA 조치 방법 1·2, p.730~732)
 *  - 주통기 p.731 예시의 session "isVerified" 방식: 재확인 성공 시 세션에 시각을 기록하고,
 *    중요 처리(회원정보 수정) 때 서버에서 확인한 뒤 1회 사용으로 지움
 */
public final class Reauth {

    private Reauth() { }

    private static final String KEY = "REAUTH_VERIFIED_AT";
    /** 재확인 후 수정 완료까지 허용 시간 */
    public static final long VALID_MS = 10 * 60 * 1000L;

    public static void markVerified(HttpSession session) {
        session.setAttribute(KEY, Long.valueOf(System.currentTimeMillis()));
    }

    /** 유효한 재확인 기록이 있으면 true 를 돌려주고 기록을 지움(1회용) */
    public static boolean consume(HttpSession session) {
        if (session == null) return false;
        Object v = session.getAttribute(KEY);
        session.removeAttribute(KEY);
        return v instanceof Long && System.currentTimeMillis() - (Long) v <= VALID_MS;
    }
}
