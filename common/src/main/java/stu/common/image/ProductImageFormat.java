package stu.common.image;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Shared by the application and the offline importer; no framework dependency. */
public final class ProductImageFormat {
    // Keep the existing multipartResolver limit (100,000,000 bytes, not 10 MB).
    public static final long MAX_BYTES = 100000000L;
    private ProductImageFormat() { }
    public static boolean validName(String name) {
        return name != null && name.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,254}");
    }
    public static String detect(BufferedInputStream input) throws IOException {
        input.mark(32);
        byte[] b = new byte[16];
        int n = 0, read;
        while (n < b.length && (read = input.read(b, n, b.length - n)) != -1) n += read;
        input.reset();
        if (n >= 8 && (b[0]&255)==137 && b[1]==80 && b[2]==78 && b[3]==71
                && b[4]==13 && b[5]==10 && b[6]==26 && b[7]==10) return "image/png";
        if (n >= 3 && (b[0]&255)==255 && (b[1]&255)==216 && (b[2]&255)==255) return "image/jpeg";
        String header = new String(b, 0, n, StandardCharsets.US_ASCII);
        if (header.startsWith("GIF87a") || header.startsWith("GIF89a")) return "image/gif";
        if (n >= 12 && header.startsWith("RIFF") && header.substring(8,12).equals("WEBP")) return "image/webp";
        if (n >= 2 && b[0]=='B' && b[1]=='M') return "image/bmp";
        throw new IllegalArgumentException("PNG, JPG, GIF, WEBP, BMP 이미지를 선택해 주세요.");
    }
    public static boolean inlineType(String type) {
        return "image/png".equals(type) || "image/jpeg".equals(type) || "image/gif".equals(type)
                || "image/webp".equals(type) || "image/bmp".equals(type);
    }
    public static String extension(String type) {
        if ("image/jpeg".equals(type)) return ".jpg";
        if ("image/png".equals(type)) return ".png";
        if ("image/gif".equals(type)) return ".gif";
        if ("image/webp".equals(type)) return ".webp";
        if ("image/bmp".equals(type)) return ".bmp";
        throw new IllegalArgumentException("지원하지 않는 이미지 형식입니다.");
    }
}
