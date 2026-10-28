package stu.claims;

import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import javax.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import static stu.claims.ClaimMath.*;

/** All claim writes use the same Spring transaction / SqlSession dataSource. */
@Service("claimService")
public class ClaimService {
    @Resource(name="claimDao") private ClaimDao dao;
    @Resource(name="orderTransactionTemplate") private TransactionTemplate transactions;

    public List<Map<String,Object>> history(Map<String,Object> p) { return dao.list("history", p); }
    public List<Map<String,Object>> lines(Map<String,Object> p) { return dao.list("lineStatus", p); }

    /** Read-only estimate; completion recomputes under locks. */
    public Map<String,Object> preview(Map<String,Object> input) {
        Map<String,Object> p = new HashMap<String,Object>(input);
        Map<String,Object> ref = dao.one("reference", p);
        require(ref != null, "신청을 찾을 수 없습니다.");
        p.put("order_no", ref.get("ORDER_NO")); p.put("detail_no", ref.get("ORDER_DETAIL_NO"));
        Map<String,Object> claim = dao.one("readClaim", p), line = dao.one("line", p);
        require(claim != null && (number(claim.get("AS_STATE")) == 1 || number(claim.get("AS_STATE")) == 2), "이미 종결된 신청입니다.");
        Map<String,Object> order = dao.one("readOrder", p);
        if (line == null) {
            require(number(dao.one("legacyConflict", p).get("CNT")) == 0, "과거 완료 자료를 먼저 검토해 주세요.");
            for (Map<String,Object> candidate : allocations(p,order,dao.list("readLines",p)))
                if (number(candidate.get("detail_no")) == number(p.get("detail_no"))) {
                    line = candidate; line.put("QTY",candidate.get("qty")); break;
                }
            require(line != null, "원주문 배분 자료를 확인해 주세요.");
        }
        long remaining = number(claim.get("REQUEST_QTY")) - number(claim.get("AS_PROCESSED_QTY"));
        long count = input.get("process_qty") == null || input.get("process_qty").toString().isEmpty() ? remaining : positive(input.get("process_qty"));
        require(count > 0 && count <= remaining, "신청 잔여 수량을 확인해 주세요.");
        Map<String,Object> result = new HashMap<String,Object>();
        result.put("QTY", count); result.put("REMAINING", remaining);
        long retired = number(dao.one("occupancy", p).get("RETIRED"));
        for (String col : Arrays.asList("CASH_AMOUNT","USE_POINTS","SAVE_POINTS"))
            result.put(col, number(claim.get("AS_GUBUN")) == 2 ? delta(number(line.get(col)),retired,count,number(line.get("QTY"))) : 0L);
        String award = Objects.toString(order.get("CLAIM_AWARD_STATE"), "UNKNOWN");
        require(!"UNKNOWN".equals(award) || number(result.get("SAVE_POINTS")) == 0, "과거 주문의 실제 적립 여부를 확인해 주세요.");
        result.put("AWARD_STATE", award);
        result.put("RECOVER_POINTS", "AWARDED".equals(award) ? result.get("SAVE_POINTS") : 0L);
        return result;
    }

    public void apply(final Map<String,Object> input) {
        transactions.execute(status -> {
            Map<String,Object> p = new HashMap<String,Object>();
            p.put("chfSubject", input.get("chfSubject")); p.put("chfContent", input.get("chfContent"));
            p.put("order_no", input.get("chfOrder_no"));
            Map<String,Object> order = lockOrder(p);
            require(Arrays.asList(2L,3L,4L,5L).contains(number(order.get("ORDER_STATE"))), "현재 주문 상태에서는 신청할 수 없습니다.");
            snapshot(p, order);
            String selected = Objects.toString(input.get("select_detail_no"), "");
            require(!selected.isEmpty(), "신청할 상품을 선택해 주세요.");
            Set<String> ids = new TreeSet<String>(Comparator.comparingLong(Long::parseLong));
            for (String id : selected.split(",")) { positive(id); require(ids.add(id), "상품이 중복 선택되었습니다."); }
            long type = positive(input.get("gubun"));
            require(type <= 3, "신청 유형을 확인해 주세요.");
            for (String id : ids) {
                p.put("detail_no", id);
                Map<String,Object> line = dao.one("line", p);
                require(line != null, "주문 상세를 찾을 수 없습니다.");
                Object qty = input.get("request_qty_" + id);
                if (qty == null || qty.toString().isEmpty()) qty = input.get("request_qty");
                long count = qty == null || qty.toString().isEmpty() ? positive(line.get("QTY")) : positive(qty);
                Map<String,Object> used = dao.one("occupancy", p);
                require(count <= number(line.get("QTY")) - number(used.get("RETIRED")) - number(used.get("RESERVED")), "다른 신청 또는 완료 수량과 충돌합니다.");
                p.put("qty", count); p.put("type", type); p.put("member_no", order.get("MEMBER_NO"));
                p.put("order_state", order.get("ORDER_STATE"));
                dao.write("apply", p);
            }
            return null;
        });
    }

    public String process(final Map<String,Object> input, final String action, final Object admin) {
        return transactions.execute(status -> processLocked(input, action, admin));
    }

    private String processLocked(Map<String,Object> input, String action, Object admin) {
        Map<String,Object> p = new HashMap<String,Object>();
        for (String name : Arrays.asList("as_no","new_goods_att_no","resell_qty")) p.put(name,input.get(name));
        positive(p.get("as_no"));
        Map<String,Object> reference = dao.one("reference", p);
        require(reference != null, "신청을 찾을 수 없습니다.");
        p.put("order_no", reference.get("ORDER_NO"));
        p.put("detail_no", reference.get("ORDER_DETAIL_NO"));
        Map<String,Object> order = lockOrder(p);
        dao.list("lockLines", p);
        Map<String,Object> claim = dao.one("claim", p);
        require(claim != null, "신청을 찾을 수 없습니다.");
        long before = number(claim.get("AS_STATE")), done = number(claim.get("AS_PROCESSED_QTY"));
        long requested = positive(claim.get("REQUEST_QTY"));
        String rawQty = Objects.toString(input.get("process_qty"), "");
        String key = Objects.toString(input.get("process_key"), "").trim();
        if (key.isEmpty()) key = "legacy-" + action + "-" + Objects.toString(input.get("expected_processed"), "0");
        require(key.length() <= 120, "처리 식별자가 너무 깁니다.");
        p.put("key", key);
        String fingerprint = fingerprint(action, rawQty, input.get("new_goods_att_no"), input.get("resell_qty"), input.get("reason"), input.get("expected_processed"));
        Map<String,Object> previous = dao.one("previous", p);
        if (previous != null) {
            require(fingerprint.equals(previous.get("REQUEST_FINGERPRINT")), "같은 처리 식별자의 내용이 다릅니다.");
            return "이미 반영된 처리입니다. 이력을 확인해 주세요.";
        }
        require(before == 1 || before == 2, "이미 종결된 신청입니다.");
        if (input.get("expected_processed") != null)
            require(number(input.get("expected_processed")) == done, "처리 수량이 변경되었습니다. 다시 확인해 주세요.");
        long count = 0, after;
        require(Arrays.asList("CONFIRM","CANCEL","REJECT","EXCHANGE","REFUND","AS").contains(action), "잘못된 처리입니다.");
        boolean finish = Arrays.asList("EXCHANGE","REFUND","AS").contains(action);
        if (finish) {
            require(before == 2, "먼저 신청을 확인해 주세요.");
            long type = number(claim.get("AS_GUBUN"));
            require(("EXCHANGE".equals(action) && type == 1) || ("REFUND".equals(action) && type == 2) || ("AS".equals(action) && type == 3), "신청 유형이 다릅니다.");
            require(number(order.get("ORDER_STATE")) == 4 || number(order.get("ORDER_STATE")) == 5, "수취 확인 단계에서 회수·검수 후 처리해 주세요.");
            snapshot(p, order);
            Map<String,Object> line = dao.one("line", p);
            count = rawQty.isEmpty() ? requested - done : positive(rawQty);
            require(count > 0 && count <= requested - done, "신청 잔여 수량을 초과했습니다.");
            Map<String,Object> occupancy = dao.one("occupancy", p);
            require(number(occupancy.get("RETIRED")) + number(occupancy.get("RESERVED")) <= number(line.get("QTY")), "다른 진행 신청과 수량이 충돌합니다.");
            p.put("qty", count);
            if (!"AS".equals(action)) {
                p.put("member_no", order.get("MEMBER_NO"));
                require(dao.one("lockMember", p) != null, "회원을 찾을 수 없습니다.");
                long retired = number(occupancy.get("RETIRED"));
                for (String col : Arrays.asList("GROSS_AMOUNT","COUPON_AMOUNT","CASH_AMOUNT","USE_POINTS","SAVE_POINTS"))
                    p.put(col, delta(number(line.get(col)), retired, count, number(line.get("QTY"))));
                stock(p, line, "EXCHANGE".equals(action));
                if ("EXCHANGE".equals(action)) {
                    dao.write("exchangeDetail", p);
                    dao.write("exchangeSnapshot", p);
                } else refund(p, order);
            }
            after = done + count == requested ? 3 : 2;
        } else if ("CONFIRM".equals(action)) {
            require(before == 1, "이미 확인된 신청입니다."); after = 2;
        } else after = 3;
        p.put("before", before); p.put("after", after); p.put("processed", done + count);
        p.put("qty", count); p.put("action", action); p.put("fingerprint", fingerprint);
        p.put("requested", requested); p.put("admin", admin); p.put("type", claim.get("AS_GUBUN"));
        p.put("award_state", order.get("CLAIM_AWARD_STATE"));
        String reason = Objects.toString(input.get("reason"), "");
        require(reason.getBytes(StandardCharsets.UTF_8).length <= 1000, "처리 사유는 UTF-8 1000바이트 이하여야 합니다.");
        p.put("reason", reason);
        dao.write("updateClaim", p); dao.write("record", p);
        return "REFUND".equals(action) ? "내부 환불 반영이 완료되었습니다. 실제 결제 취소는 별도입니다." : "요청 처리가 반영되었습니다.";
    }

    private Map<String,Object> lockOrder(Map<String,Object> p) {
        positive(p.get("order_no"));
        Map<String,Object> order = dao.one("lockOrder", p);
        require(order != null, "주문을 찾을 수 없습니다.");
        return order;
    }

    private void stock(Map<String,Object> p, Map<String,Object> line, boolean exchange) {
        long count = number(p.get("qty"));
        long resell = p.get("resell_qty") == null || p.get("resell_qty").toString().isEmpty() ? 0 : number(p.get("resell_qty"));
        require(resell >= 0 && resell <= count, "검수 입고 수량이 처리 수량을 초과했습니다.");
        p.put("in_att", line.get("GOODS_ATT_NO")); p.put("in_qty", resell);
        if (exchange) { positive(p.get("new_goods_att_no")); p.put("out_att", p.get("new_goods_att_no")); p.put("out_qty", count); }
        List<Map<String,Object>> options = dao.list("lockOptions", p);
        Map<String,Object> source = null, target = null;
        for (Map<String,Object> option : options) {
            if (number(option.get("GOODS_ATT_NO")) == number(p.get("in_att"))) source = option;
            if (number(option.get("GOODS_ATT_NO")) == number(p.get("out_att"))) target = option;
        }
        require(source != null, "회수 옵션을 찾을 수 없습니다.");
        if (exchange) {
            require(target != null && number(target.get("GOODS_NO")) == number(line.get("GOODS_NO")), "같은 상품 옵션만 교환할 수 있습니다.");
            long available = number(target.get("GOODS_ATT_AMOUNT")) + (number(p.get("in_att")) == number(p.get("out_att")) ? resell : 0);
            require(available >= count, "교환 옵션 재고가 부족합니다.");
            p.put("color", target.get("GOODS_ATT_COLOR")); p.put("size", target.get("GOODS_ATT_SIZE")); p.put("goods_no", line.get("GOODS_NO"));
        }
        // Sorted row locks are already held. The entire unit rolls back on any failure.
        p.put("stock_att", p.get("in_att")); p.put("stock_delta", resell); dao.write("stock", p);
        if (exchange) { p.put("stock_att", p.get("out_att")); p.put("stock_delta", -count); dao.write("stock", p); }
    }

    private void refund(Map<String,Object> p, Map<String,Object> order) {
        String award = Objects.toString(order.get("CLAIM_AWARD_STATE"), "UNKNOWN");
        require(!"UNKNOWN".equals(award) || number(p.get("SAVE_POINTS")) == 0, "과거 주문의 실제 적립 여부를 확인해 주세요.");
        p.put("member_no", order.get("MEMBER_NO"));
        require(dao.one("lockMember", p) != null, "회원을 찾을 수 없습니다.");
        long restore = number(p.get("USE_POINTS")), recover = "AWARDED".equals(award) ? number(p.get("SAVE_POINTS")) : 0;
        if (restore != 0) { p.put("point_delta", restore); dao.write("restorePoints", p); }
        if (recover != 0) { p.put("point_delta", recover); dao.write("recoverPoints", p); }
        p.put("recovered", recover);
        dao.write("refundOrder", p); dao.write("refundMember", p);
    }

    private void snapshot(Map<String,Object> p, Map<String,Object> order) {
        List<Map<String,Object>> details = dao.list("lockLines", p);
        long existing = number(dao.one("snapshotCount", p).get("CNT"));
        if (existing > 0) {
            require(existing == details.size(), "주문 상세가 변경되었습니다. 배분 자료를 확인해 주세요."); return;
        }
        require(number(dao.one("legacyConflict", p).get("CNT")) == 0, "과거 완료·취소 신청 또는 반품 자료를 먼저 대조해 주세요.");
        for (Map<String,Object> s : allocations(p, order, details)) dao.write("snapshot",s);
    }

    private List<Map<String,Object>> allocations(Map<String,Object> p, Map<String,Object> order, List<Map<String,Object>> details) {
        List<Map<String,Object>> result = new ArrayList<Map<String,Object>>();
        long gross = 0, discounted = 0;
        for (Map<String,Object> d : details) {
            positive(d.get("ORDER_DETAIL_AMOUNT"));
            long g = number(d.get("ORDER_DETAIL_PRICE")), c = number(d.get("COUPON_DISCOUNT")), net = number(d.get("ORDER_DISCOUNT_APPLY"));
            require(g >= 0 && c >= 0 && net >= 0 && g - c == net, "주문 당시 행 금액 자료가 일치하지 않습니다.");
            gross = Math.addExact(gross, g); discounted = Math.addExact(discounted, net);
        }
        long use = number(order.get("ORDER_USE_POINT")), save = number(order.get("ORDER_SAVE_POINT"));
        require(!details.isEmpty() && gross > 0 && use >= 0 && use <= discounted && save >= 0 && number(order.get("ORDER_FEE")) >= 0, "주문 배분 자료를 확인해 주세요.");
        require(gross == number(order.get("ORDER_TOTAL_ORDER_PRICE")) && discounted - use + number(order.get("ORDER_FEE")) == number(order.get("ORDER_TOTAL_PAY_PRICE")), "주문 합계와 상세 합계가 다릅니다.");
        long gPos = 0, nPos = 0;
        for (Map<String,Object> d : details) {
            Map<String,Object> s = new HashMap<String,Object>(p);
            long g = number(d.get("ORDER_DETAIL_PRICE")), net = number(d.get("ORDER_DISCOUNT_APPLY"));
            long u = discounted == 0 ? 0 : share(use,nPos+net,discounted)-share(use,nPos,discounted);
            s.put("detail_no", d.get("ORDER_DETAIL_NO")); s.put("qty", d.get("ORDER_DETAIL_AMOUNT"));
            s.put("GROSS_AMOUNT",g); s.put("COUPON_AMOUNT",number(d.get("COUPON_DISCOUNT")));
            s.put("CASH_AMOUNT", net-u); s.put("USE_POINTS",u);
            s.put("SAVE_POINTS",share(save,gPos+g,gross)-share(save,gPos,gross));
            result.add(s); gPos += g; nPos += net;
        }
        return result;
    }

    private static void require(boolean condition, String message) { if (!condition) throw new IllegalArgumentException(message); }
    static String fingerprint(Object... values) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            for (Object value : values) { byte[] b = Objects.toString(value, "").getBytes(StandardCharsets.UTF_8); md.update((b.length+":").getBytes(StandardCharsets.UTF_8)); md.update(b); }
            StringBuilder result = new StringBuilder(); for (byte b : md.digest()) result.append(String.format("%02x", b & 255)); return result.toString();
        } catch (java.security.NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }
}
