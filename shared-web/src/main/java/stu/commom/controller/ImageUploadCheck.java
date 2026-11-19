package stu.commom.controller;

import java.io.ByteArrayInputStream;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;

import javax.imageio.ImageIO;

/**
 * [FU 조치] 주통기 10. 웹 14. 악성 파일 업로드 조치 방법 (p.746~748)
 *  1. 업로드 파일명 정규화(널바이트·경로 문자 제거)
 *  2. 확장자 화이트리스트 + 실제 파일 형식(이미지 시그니처) 검증, 용량 제한
 *  3. 저장 파일명 난수화 (호출하는 쪽에서 UUID + 검증된 확장자로 저장)
 */
final class ImageUploadCheck {

    private static final List<String> ALLOWED_EXTENSIONS = Arrays.asList("jpg", "jpeg", "png", "gif");
    private static final long MAX_BYTES = 5L * 1024 * 1024;   // 리뷰 이미지 5MB

    private ImageUploadCheck() {
    }

    /** 파일명 정규화 (주통기 예시 normalizeFilename과 같은 처리) */
    static String normalize(String filename) {
        if (filename == null) return null;
        String name = Normalizer.normalize(filename, Normalizer.Form.NFC);
        name = name.replace("\0", "");
        name = name.replaceAll("[<>:\"/\\\\|?*]", "");
        name = name.replaceAll("^[.\\s]+|[.\\s]+$", "");
        return name;
    }

    /** 허용된 이미지면 소문자 확장자를, 아니면 null을 돌려준다 */
    static String allowedExtension(String originalName, byte[] bytes) {
        if (bytes == null || bytes.length == 0 || bytes.length > MAX_BYTES) return null;
        String safe = normalize(originalName);
        if (safe == null) return null;
        int dots = safe.length() - safe.replace(".", "").length();
        if (dots != 1) return null;                                   // 이중 확장자(a.jsp.jpg) 차단
        String ext = safe.substring(safe.lastIndexOf('.') + 1).toLowerCase();
        if (!ALLOWED_EXTENSIONS.contains(ext)) return null;           // 확장자 화이트리스트
        try {
            if (ImageIO.read(new ByteArrayInputStream(bytes)) == null) return null;   // 실제 이미지가 아니면 거부
        } catch (Exception e) {
            return null;
        }
        return ext;
    }
}
