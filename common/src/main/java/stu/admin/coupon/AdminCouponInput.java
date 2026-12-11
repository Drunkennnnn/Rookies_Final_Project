package stu.admin.coupon;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;

/** Validate admin write fields independently of browser controls. */
public final class AdminCouponInput {
    private AdminCouponInput() { }

    public static final class InvalidCouponException extends IllegalArgumentException {
        private static final long serialVersionUID = 1L;
        public InvalidCouponException(String message) { super(message); }
    }

    public static String operation(Map<String,Object> input) {
        String type = scalar(input, "TYPE");
        if (!"insert".equals(type) && !"modify".equals(type))
            throw new InvalidCouponException("쿠폰 작업 유형을 확인해 주세요.");
        return type;
    }

    public static Map<String,Object> write(Map<String,Object> input, boolean modify) {
        Map<String,Object> result = new LinkedHashMap<String,Object>();
        String name = scalar(input, "COUPON_ID").trim();
        if (name.isEmpty() || name.length() > 10 || name.matches("(?s).*\\p{Cntrl}.*"))
            throw new InvalidCouponException("쿠폰명은 1~10자로 입력해 주세요.");
        String discount = scalar(input, "COUPON_VALUE");
        if (!discount.matches("[1-9][0-9]?"))
            throw new InvalidCouponException("할인율은 1~99의 정수로 입력해 주세요.");
        LocalDate start = date(input, "COUPON_S_VALIDITY");
        LocalDate end = date(input, "COUPON_E_VALIDITY");
        if (start.isAfter(end))
            throw new InvalidCouponException("쿠폰 시작일은 종료일보다 늦을 수 없습니다.");
        result.put("COUPON_ID", name);
        result.put("COUPON_VALUE", Integer.valueOf(discount));
        result.put("COUPON_S_VALIDITY", start.toString());
        result.put("COUPON_E_VALIDITY", end.toString());
        // Creation IDs are assigned by the database, never copied from the request.
        if (modify) {
            String number = scalar(input, "COUPON_NO");
            if (!number.matches("[1-9][0-9]{0,17}"))
                throw new InvalidCouponException("쿠폰 번호를 확인해 주세요.");
            result.put("COUPON_NO", number);
        }
        return result;
    }

    private static LocalDate date(Map<String,Object> input, String key) {
        String value = scalar(input, key);
        try {
            if (!value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}"))
                throw new DateTimeParseException("format", value, 0);
            LocalDate date = LocalDate.parse(value);
            if (date.getYear() < 1) throw new DateTimeParseException("year", value, 0);
            return date;
        } catch (DateTimeParseException error) {
            throw new InvalidCouponException("쿠폰 기간은 유효한 YYYY-MM-DD 날짜로 입력해 주세요.");
        }
    }

    private static String scalar(Map<String,Object> input, String key) {
        Object value = input == null ? null : input.get(key);
        if (!(value instanceof String))
            throw new InvalidCouponException("쿠폰 입력값이 누락되었거나 중복되었습니다: " + key);
        return (String)value;
    }
}
