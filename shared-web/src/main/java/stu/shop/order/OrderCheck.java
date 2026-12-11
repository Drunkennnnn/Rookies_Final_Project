package stu.shop.order;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

import stu.common.common.CommandMap;
import stu.shop.basket.BasketService;

/**
 * [PV 조치] 주문·결제 프로세스 서버 검증 (주통기 PV 조치 방법 1·2, p.740)
 *  1) 플로우 제어: 주문서 화면(orderWrite)을 열 때 1회용 주문 토큰과 주문서에 표시한 장바구니 번호를 세션에 저장하고,
 *     결제(orderPay)는 그 토큰·같은 상품 구성일 때만 처리 → 주문서 단계를 건너뛴 직접 요청·같은 요청 재전송 차단
 *  2) 금액·포인트는 브라우저가 보낸 값을 쓰지 않고 서버가 DB 값으로 다시 계산
 *     - 상품 금액: 회원 본인 장바구니의 판매가 × 수량
 *     - 쿠폰: 회원이 가진 미사용·유효 쿠폰일 때만 할인율 적용
 *     - 사용 포인트: 0 이상, 보유 포인트 이하, 할인 후 상품 금액 이하
 *     - 적립 포인트: 회원 등급별 적립률(NORMAL 3%, GOLD 5%, VIP 10%) × 총 주문 금액
 *     - 배송비 3000원, 최종 결제 금액 = 할인 후 상품 금액 − 사용 포인트 + 배송비
 */
public final class OrderCheck {

    private OrderCheck() { }

    static final String FLOW_KEY = "ORDER_FLOW";
    static final long ORDER_FEE = 3000L;
    private static final SecureRandom RANDOM = new SecureRandom();

    /** 주문서 화면을 만들 때 호출. 화면에 넣을 토큰을 돌려줌 */
    public static String issue(HttpSession session, List<Map<String, Object>> rows) {
        List<String> nos = new ArrayList<String>();
        if (rows != null) for (Map<String, Object> r : rows) nos.add(str(r.get("BASKET_NO")));
        byte[] b = new byte[24];
        RANDOM.nextBytes(b);
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02x", x & 0xff));
        String token = sb.toString();
        session.setAttribute(FLOW_KEY, new String[] { token, sortedJoin(nos) });
        return token;
    }

    /** 결제 요청 검증 + 금액 재계산. 정상이면 null, 아니면 사용자 안내 문구 */
    public static String apply(CommandMap cm, HttpSession session, BasketService basketService,
                               OrderService orderService, HttpServletRequest request) throws Exception {
        // 1) 플로우 토큰 (1회용)
        Object flow = session.getAttribute(FLOW_KEY);
        session.removeAttribute(FLOW_KEY);
        if (!(flow instanceof String[])) return "주문서 화면에서 다시 주문해 주세요.";
        String[] f = (String[]) flow;
        String token = str(cm.get("ORDER_STEP"));
        if (!MessageDigest.isEqual(f[0].getBytes(StandardCharsets.UTF_8), token.getBytes(StandardCharsets.UTF_8))) {
            return "주문서 화면에서 다시 주문해 주세요.";
        }
        List<String> nos = list(cm.get("basket_no"));
        if (nos.isEmpty() || !sortedJoin(nos).equals(f[1])) return "주문 상품이 주문서와 다릅니다. 다시 주문해 주세요.";

        // 2) 회원 본인 장바구니에서 상품·가격·수량 조회
        CommandMap q = new CommandMap();
        q.put("MEMBER_NO", cm.get("MEMBER_NO"));
        q.put("SELECT_BASKET_NO", join(nos));
        Map<String, Map<String, Object>> byNo = new HashMap<String, Map<String, Object>>();
        for (Map<String, Object> r : basketService.basketSelectList(q, request)) byNo.put(str(r.get("BASKET_NO")), r);
        if (byNo.size() != nos.size()) return "주문할 수 없는 상품이 있습니다. 장바구니를 확인해 주세요.";

        // 3) 쿠폰: 본인의 미사용·유효 쿠폰만
        String couponStatusNo = str(cm.get("COUPON_STATUS_NO_1"));
        long rate = 0;
        String couponNo = "";
        if (couponStatusNo.length() > 0) {
            Map<String, Object> coupon = null;
            for (Map<String, Object> c : orderService.memberCoupon(q)) {
                if (couponStatusNo.equals(str(c.get("COUPON_STATUS_NO")))) { coupon = c; break; }
            }
            if (coupon == null) return "사용할 수 없는 쿠폰입니다.";
            rate = num(coupon.get("COUPON_VALUE"));
            if (rate < 0 || rate > 100) return "사용할 수 없는 쿠폰입니다.";
            couponNo = str(coupon.get("COUPON_NO"));
        }

        // 4) 상품별 금액 재계산
        int n = nos.size();
        String[] goodsNo = new String[n], attNo = new String[n], color = new String[n], size = new String[n], amount = new String[n],
                 detail = new String[n], discount = new String[n], applied = new String[n];
        long gross = 0, net = 0;
        String grade = "";
        for (int i = 0; i < n; i++) {
            Map<String, Object> r = byNo.get(nos.get(i));
            long price = num(r.get("GOODS_SELL_PRICE"));
            long qty = num(r.get("BASKET_GOODS_AMOUNT"));
            if (price < 0 || qty <= 0) return "주문할 수 없는 상품이 있습니다. 장바구니를 확인해 주세요.";
            long d = Math.multiplyExact(price, qty);
            long c = d * rate / 100;
            goodsNo[i] = str(r.get("GOODS_NO"));
            attNo[i] = str(r.get("GOODS_ATT_NO"));
            color[i] = str(r.get("GOODS_ATT_COLOR"));
            size[i] = str(r.get("GOODS_ATT_SIZE"));
            amount[i] = String.valueOf(qty);
            detail[i] = String.valueOf(d);
            discount[i] = String.valueOf(c);
            applied[i] = String.valueOf(d - c);
            gross += d;
            net += d - c;
            grade = str(r.get("MEMBER_GRADE"));
        }

        // 5) 포인트
        String useStr = str(cm.get("ORDER_USE_POINT")).trim();
        long use;
        try { use = useStr.length() == 0 ? 0 : Long.parseLong(useStr); } catch (NumberFormatException e) { return "사용 포인트를 확인해 주세요."; }
        Map<String, Object> info = orderService.orderMemberInfo(q, request);
        long have = info == null ? 0 : num(info.get("POINT_TOTAL"));
        if (use < 0 || use > have) return "사용 가능한 포인트를 확인해 주세요.";
        if (use > net) return "사용 포인트가 결제 금액보다 큽니다.";
        long save = gross * gradeRate(grade) / 100;

        // 6) 서버 계산값으로 덮어쓰기 (OrderDao 는 상품 1개면 문자열, 2개 이상이면 배열을 기대)
        put(cm, "basket_no", nos.toArray(new String[n]));
        put(cm, "goods_no", goodsNo);
        put(cm, "goods_att_no", attNo);
        put(cm, "goods_att_color", color);
        put(cm, "goods_att_size", size);
        put(cm, "basket_goods_amount", amount);
        put(cm, "ORDER_DETAIL_PRICE", detail);
        put(cm, "COUPON_DISCOUNT", discount);
        put(cm, "ORDER_DISCOUNT_APPLY", applied);
        cm.put("COUPON_STATUS_NO_1", couponStatusNo);
        cm.put("COUPON_NO_1", couponNo);
        cm.put("ORDER_TOTAL_ORDER_PRICE", String.valueOf(gross));
        cm.put("ORDER_FEE", String.valueOf(ORDER_FEE));
        cm.put("ORDER_USE_POINT", String.valueOf(use));
        cm.put("ORDER_SAVE_POINT", String.valueOf(save));
        cm.put("ORDER_TOTAL_PAY_PRICE", String.valueOf(net - use + ORDER_FEE));
        cm.put("POINT_TOTAL", String.valueOf(have - use));
        return null;
    }

    static long gradeRate(String grade) {
        if ("VIP".equals(grade)) return 10;
        if ("GOLD".equals(grade)) return 5;
        return 3; // NORMAL
    }

    private static void put(CommandMap cm, String key, String[] values) {
        cm.remove(key);
        cm.put(key, values.length == 1 ? (Object) values[0] : values);
    }

    static List<String> list(Object v) {
        List<String> out = new ArrayList<String>();
        if (v instanceof String[]) { for (String s : (String[]) v) if (s != null && s.trim().length() > 0) out.add(s.trim()); }
        else if (v != null && v.toString().trim().length() > 0) out.add(v.toString().trim());
        return out;
    }

    static String sortedJoin(List<String> nos) {
        List<String> c = new ArrayList<String>(nos);
        Collections.sort(c);
        return join(c);
    }

    private static String join(List<String> nos) {
        StringBuilder sb = new StringBuilder();
        for (String s : nos) { if (sb.length() > 0) sb.append(','); sb.append(s); }
        return sb.toString();
    }

    static String str(Object o) { return o == null ? "" : o.toString(); }

    static long num(Object o) {
        if (o == null) return 0;
        if (o instanceof Number) return ((Number) o).longValue();
        return new java.math.BigDecimal(o.toString().trim()).longValue();
    }
}
