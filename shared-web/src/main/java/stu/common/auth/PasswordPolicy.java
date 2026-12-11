package stu.common.auth;

/**
 * [BF 조치] 서버 측 비밀번호 복잡도 검증 (주통기 BF 조치 방법 2, p.727~728)
 *  - 회원가입 화면의 브라우저 규칙(영문·숫자·특수문자 포함 8~20자, 공백 불가)과 같은 규칙을 서버에서 다시 검사
 *  - 주통기 규정 예시 Step 1 "3종류 이상 조합 최소 8자리" 충족, Step 2 "아이디와 비슷한 비밀번호 금지" 반영
 *  - 회원가입·회원정보 수정(새 비밀번호)·비밀번호 재설정에 모두 적용
 */
public final class PasswordPolicy {

    private PasswordPolicy() { }

    public static final String RULE_MESSAGE =
            "비밀번호는 영문, 숫자, 특수문자를 모두 포함한 8~20자로 입력해 주세요. (공백, 아이디 포함 불가)";

    /** 규칙에 맞으면 null, 아니면 사용자에게 보여 줄 안내 문구 */
    public static String check(String password, String memberId) {
        if (password == null) return RULE_MESSAGE;
        int len = password.length();
        if (len < 8 || len > 20) return RULE_MESSAGE;
        boolean letter = false, digit = false, special = false;
        for (int i = 0; i < len; i++) {
            char ch = password.charAt(i);
            if (Character.isWhitespace(ch) || ch < 0x21 || ch > 0x7e) return RULE_MESSAGE; // 공백·한글 등 불가
            if ((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z')) letter = true;
            else if (ch >= '0' && ch <= '9') digit = true;
            else special = true;
        }
        if (!(letter && digit && special)) return RULE_MESSAGE;
        if (memberId != null && memberId.length() >= 3
                && password.toLowerCase().contains(memberId.toLowerCase())) return RULE_MESSAGE;
        return null;
    }
}
