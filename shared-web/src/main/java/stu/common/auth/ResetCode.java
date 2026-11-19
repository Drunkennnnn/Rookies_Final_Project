package stu.common.auth;

import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;

/**
 * [PR 조치] 비밀번호 재설정 인증 코드 (주통기 PR 조치 방법 2·3·4, p.736 / SecureRandom 예시 p.737)
 *  - 등록된 이메일로만 보내는 일회용 코드. 화면에는 출력하지 않음
 *  - 유효 10분, 코드 입력 5회 실패 시 폐기, 확인 후 사용자가 새 비밀번호를 바로 설정(임시 비밀번호 미사용)
 */
public class ResetCode implements Serializable {

    private static final long serialVersionUID = 1L;
    public static final String SESSION_KEY = "PW_RESET";
    public static final long VALID_MS = 10 * 60 * 1000L;
    public static final int MAX_TRIES = 5;

    // 주통기 p.737 예시와 같은 문자 집합(대소문자 영문·숫자), 헷갈리는 0 O 1 l I 제외
    private static final String CHARACTERS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";
    private static final int CODE_LENGTH = 8;
    private static final SecureRandom RANDOM = new SecureRandom();

    public final String memberId;
    private final String code;
    private final long issuedAt;
    private int tries;

    public ResetCode(String memberId) {
        this.memberId = memberId;
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) sb.append(CHARACTERS.charAt(RANDOM.nextInt(CHARACTERS.length())));
        this.code = sb.toString();
        this.issuedAt = System.currentTimeMillis();
    }

    public String code() { return code; }

    public boolean expired() { return System.currentTimeMillis() - issuedAt > VALID_MS; }

    /** 맞으면 true. 틀리면 시도 횟수 증가 */
    public synchronized boolean verify(String input) {
        if (input == null) { tries++; return false; }
        boolean ok = MessageDigest.isEqual(code.getBytes(StandardCharsets.UTF_8),
                                           input.trim().getBytes(StandardCharsets.UTF_8));
        if (!ok) tries++;
        return ok;
    }

    public synchronized boolean exhausted() { return tries >= MAX_TRIES; }
}
