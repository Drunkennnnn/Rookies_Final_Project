package stu.admin.form;
import java.math.BigDecimal;
import java.sql.Clob;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
/** Form checks only; persisted HTML is never transformed. */
public final class AdminFormValues {
    private AdminFormValues() { }
    public static String text(Object value) {
        if (value == null) return "";
        if (value instanceof String[]) {
            String[] items = (String[]) value;
            return items.length == 1 ? items[0] : "";
        }
        if (value instanceof Clob) {
            try { Clob c = (Clob) value; return c.getSubString(1, Math.toIntExact(c.length())); }
            catch (SQLException ex) { throw new IllegalStateException("본문을 읽지 못했습니다.", ex); }
        }
        return value.toString();
    }
    public static String value(Map<String,Object> form, String key) { return text(form.get(key)); }
    public static boolean id(Object value) { return text(value).matches("[1-9][0-9]{0,17}"); }
    public static boolean html(Object value) {
        String html = text(value);
        if (html.matches("(?is).*<(img|video|audio|iframe|object|embed|svg|canvas)\\b.*")) return true;
        return !html.replaceAll("(?s)<[^>]*>", "").replaceAll("(?i)&nbsp;|&#160;|&#x0*a0;", " ")
            .replace('\u00a0',' ').replace("\u200b", "").replace("\ufeff", "").trim().isEmpty();
    }
    public static Map<String,String> errors() { return new LinkedHashMap<String,String>(); }
    public static void required(Map<String,String> errors, Map<String,Object> form, String field, String label) {
        if (value(form,field).trim().isEmpty()) errors.put(field,label+"을(를) 입력해 주세요.");
    }
    public static Map<String,Object> redisplay(Map<String,Object> input, Map<String,String> errors) {
        if (errors == null || errors.isEmpty()) return input;
        Map<String,Object> display = new java.util.HashMap<String,Object>();
        for (Map.Entry<String,Object> entry : input.entrySet())
            display.put(entry.getKey(), org.springframework.web.util.HtmlUtils.htmlEscape(text(entry.getValue())));
        return display;
    }
    public static boolean money(Object value) {
        try { return new BigDecimal(text(value).trim()).signum() >= 0; }
        catch (NumberFormatException ex) { return false; }
    }
}
