package stu.common.xss;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * [XS 조치] 주통기 10. 웹 6. 크로스사이트 스크립트 조치 방법 (p.713)
 *  1. 특수문자를 HTML 엔티티로 바꾸는 필터링 로직을 서버 사이드에서 구현 → escape()  (주통기 Java 예시 sanitizeInput과 같은 치환)
 *  2. 부득이하게 HTML을 써야 하는 경우(에디터로 작성한 본문) 화이트리스트에 있는 태그만 허용 → cleanHtml()
 * 화면으로 내보내기 직전(컨트롤러)에서 적용하므로, 이미 DB에 저장된 스크립트도 실행되지 않는다.
 */
public final class XssFilter {

    private XssFilter() {
    }

    /** 주통기 예시: & < > " ' 를 HTML 엔티티로 치환 */
    public static String escape(String input) {
        if (input == null) return null;
        return input.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    // 허용 태그(속성은 모두 제거): 문단·줄바꿈·글자 강조·목록·인용
    private static final Pattern ALLOWED_TAG = Pattern.compile(
            "&lt;(/?)(p|br|b|strong|i|em|u|s|strike|ol|ul|li|blockquote)(?:\\s(?:(?!&gt;).)*)?/?&gt;",
            Pattern.CASE_INSENSITIVE);
    // 이미지: 우리 서버 업로드 폴더의 이미지 파일만 허용, 다른 속성은 제거
    private static final Pattern IMG_TAG = Pattern.compile("&lt;img\\b((?:(?!&gt;).)*)&gt;", Pattern.CASE_INSENSITIVE);
    private static final Pattern IMG_SRC = Pattern.compile(
            "src=&quot;(/file/[A-Za-z0-9_\\-]{1,64}\\.(?:png|jpe?g|gif))&quot;", Pattern.CASE_INSENSITIVE);
    // 에디터가 넣은 문자 엔티티(&nbsp; &#39; 등)는 원래대로 (태그를 만들 수 없음)
    private static final Pattern ENTITY = Pattern.compile("&amp;(#\\d{1,7}|#x[0-9a-fA-F]{1,6}|[a-zA-Z]{2,8});");

    /** 에디터 본문: 전부 엔티티로 바꾼 뒤 화이트리스트 태그만 되살림 */
    public static String cleanHtml(String input) {
        if (input == null) return null;
        String s = escape(input);
        s = ENTITY.matcher(s).replaceAll("&$1;");

        Matcher m = ALLOWED_TAG.matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String tag = m.group(2).toLowerCase();
            String rep = "br".equals(tag) ? "<br>" : "<" + m.group(1) + tag + ">";
            m.appendReplacement(sb, Matcher.quoteReplacement(rep));
        }
        m.appendTail(sb);
        s = sb.toString();

        m = IMG_TAG.matcher(s);
        sb = new StringBuffer();
        while (m.find()) {
            Matcher src = IMG_SRC.matcher(m.group(1));
            String rep = src.find() ? "<img src=\"" + src.group(1) + "\" alt=\"\">" : "";
            m.appendReplacement(sb, Matcher.quoteReplacement(rep));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    /** 맵의 모든 문자열 값을 escape, richKeys에 든 키는 cleanHtml */
    public static void filterMap(Map<String, Object> row, String... richKeys) {
        if (row == null) return;
        Set<String> rich = new HashSet<String>(Arrays.asList(richKeys));
        for (Map.Entry<String, Object> e : row.entrySet()) {
            Object val = e.getValue();
            if (val instanceof java.sql.Clob) {            // CLOB 컬럼이면 문자열로 읽어서 처리
                try {
                    java.sql.Clob c = (java.sql.Clob) val;
                    val = c.getSubString(1, (int) c.length());
                } catch (Exception ignore) {
                    continue;
                }
            }
            if (val instanceof String) {
                String v = (String) val;
                e.setValue(rich.contains(e.getKey()) ? cleanHtml(v) : escape(v));
            }
        }
    }

    public static void filterList(List<Map<String, Object>> rows, String... richKeys) {
        if (rows == null) return;
        for (Map<String, Object> row : rows) filterMap(row, richKeys);
    }
}
