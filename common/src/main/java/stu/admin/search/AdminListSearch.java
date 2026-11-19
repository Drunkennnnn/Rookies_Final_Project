package stu.admin.search;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/** Validation for the two administrator list searches, independent of browser checks. */
public final class AdminListSearch {
    private AdminListSearch() {}

    public static Map<String, Object> member(Map<String, Object> input) {
        Map<String, Object> result = common(input);
        result.put("searchOption", choice(input, "searchOption", "all",
                "all", "MEMBER_ID", "MEMBER_NAME", "MEMBER_GRADE"));
        return result;
    }

    public static Map<String, Object> coupon(Map<String, Object> input) {
        Map<String, Object> result = common(input);
        result.put("searchOption", choice(input, "searchOption", "COUPON_NO",
                "COUPON_NO", "COUPON_ID"));
        result.put("type", choice(input, "type", "all", "all", "ing", "pre", "end"));
        return result;
    }

    private static Map<String, Object> common(Map<String, Object> input) {
        Map<String, Object> result = new HashMap<String, Object>(input);
        String keyword = text(input, "keyword", "");
        if (keyword.length() > 200) {
            throw invalid("검색어는 200자 이하로 입력해 주세요.");
        }
        for (String token : new String[]{"'", "\"", ";", "--", "#", "/*", "*/", "\\", "`"}) {
            if (keyword.contains(token)) {
                throw invalid("검색어에 따옴표, 세미콜론, SQL 주석 기호 등 허용되지 않는 문자를 사용할 수 없습니다.");
            }
        }
        for (int i = 0; i < keyword.length(); i++) {
            if (Character.isISOControl(keyword.charAt(i))) {
                throw invalid("검색어에 줄바꿈이나 제어 문자를 사용할 수 없습니다.");
            }
        }
        int page = positive(input, "PAGE_INDEX", 1);
        int rows = positive(input, "PAGE_ROW", 15);
        if (rows > 100 || (long) page * rows > Integer.MAX_VALUE) {
            throw invalid("페이지 범위를 확인해 주세요. 페이지당 조회 건수는 1~100입니다.");
        }
        result.put("keyword", keyword);
        // AbstractDao's existing paging contract expects decimal strings.
        result.put("PAGE_INDEX", Integer.toString(page));
        result.put("PAGE_ROW", Integer.toString(rows));
        return result;
    }

    private static int positive(Map<String, Object> input, String name, int defaultValue) {
        String value = text(input, name, "");
        if (value.isEmpty()) return defaultValue;
        if (!value.matches("[1-9][0-9]{0,9}")) {
            throw invalid("페이지 값은 양의 정수로 입력해 주세요.");
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw invalid("페이지 값이 허용 범위를 초과했습니다.");
        }
    }

    private static String choice(Map<String, Object> input, String name, String fallback, String... allowed) {
        String value = text(input, name, fallback);
        if (!Arrays.asList(allowed).contains(value)) {
            throw invalid("허용되지 않은 검색 조건입니다.");
        }
        return value;
    }

    private static String text(Map<String, Object> input, String name, String fallback) {
        Object value = input.get(name);
        if (value == null) return fallback;
        if (!(value instanceof String)) {
            throw invalid("검색 조건과 페이지 값은 하나씩만 전달해 주세요.");
        }
        return (String) value;
    }

    private static InvalidSearchException invalid(String message) {
        return new InvalidSearchException(message);
    }

    public static final class InvalidSearchException extends IllegalArgumentException {
        private static final long serialVersionUID = 1L;
        public InvalidSearchException(String message) {
            super(message);
        }
    }
}
