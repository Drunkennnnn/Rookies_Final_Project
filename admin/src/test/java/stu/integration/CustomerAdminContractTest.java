package stu.integration;

import static org.junit.Assert.*;
import static stu.admin.main.OrderProcessingTest.inject;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.Connection;
import java.lang.reflect.Proxy;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import javax.script.*;
import org.junit.Test;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.*;
import stu.common.common.CommandMap;
import stu.shop.order.*;
import stu.member.my.*;

/** Real transaction boundaries and checkout JS with doubles; no network or Oracle. */
public class CustomerAdminContractTest {
    private TransactionTemplate transactions(final AtomicInteger commits, final AtomicInteger rollbacks) {
        DataSource ds = (DataSource) Proxy.newProxyInstance(getClass().getClassLoader(), new Class[]{DataSource.class}, (p,m,a) -> {
            if (m.getName().equals("hashCode")) return System.identityHashCode(p);
            if (m.getName().equals("equals")) return p == a[0];
            if (m.getName().equals("getConnection")) return Proxy.newProxyInstance(getClass().getClassLoader(), new Class[]{Connection.class}, (c,n,b) -> {
                if (n.getName().equals("getAutoCommit")) return true;
                if (n.getName().equals("commit")) commits.incrementAndGet();
                if (n.getName().equals("rollback")) rollbacks.incrementAndGet();
                if (n.getReturnType() == boolean.class) return false;
                if (n.getReturnType() == int.class) return 0;
                return null;
            });
            return null;
        });
        return new TransactionTemplate(new DataSourceTransactionManager(ds));
    }

    @Test public void memberFailureRollsBackTheCreatedOrder() throws Exception {
        final int[] stored = {0};
        AtomicInteger commits = new AtomicInteger(), rollbacks = new AtomicInteger();
        OrderServiceImpl service = new OrderServiceImpl();
        inject(service, "transactions", transactions(commits, rollbacks));
        inject(service, "orderDao", new OrderDao() {
            @Override public void insertOrder(CommandMap map) {
                assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
                stored[0]++;
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronizationAdapter() {
                    @Override public void afterCompletion(int status) { if (status == STATUS_ROLLED_BACK) stored[0]--; }
                });
            }
            @Override public void updateMember(CommandMap map) { throw new IllegalStateException("Injected member failure"); }
        });
        try { service.insertOrder(new CommandMap(), null); fail(); } catch (IllegalStateException expected) { }
        assertEquals(0, stored[0]); assertEquals(0, commits.get()); assertEquals(1, rollbacks.get());
    }

    @Test public void creationAndMemberTotalsCommitTogetherOnce() throws Exception {
        AtomicInteger commits = new AtomicInteger(), rollbacks = new AtomicInteger(), memberWrites = new AtomicInteger();
        OrderServiceImpl service = new OrderServiceImpl();
        inject(service, "transactions", transactions(commits, rollbacks));
        inject(service, "orderDao", new OrderDao() {
            @Override public void insertOrder(CommandMap map) { map.put("ORDER_NO", 42); }
            @Override public void updateMember(CommandMap map) {
                assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
                assertEquals(42, map.get("ORDER_NO")); memberWrites.incrementAndGet();
            }
        });
        service.insertOrder(new CommandMap(), null);
        assertEquals(1, memberWrites.get()); assertEquals(1, commits.get()); assertEquals(0, rollbacks.get());
    }

    @Test public void everyDetailReceivesItsOwnGeneratedOrderNumber() throws Exception {
        final List<Object> orderNumbers = new ArrayList<Object>();
        OrderDao dao = new OrderDao() {
            @Override public Object selectOne(String id, Object params) { return new HashMap<String,Object>(); }
            @Override public Object insert(String id, Object params) {
                Map<String,Object> p = (Map<String,Object>) params;
                if (id.equals("order.insertOrder")) p.put("ORDER_NO", 42);
                if (id.equals("order.insertOrderDetail")) orderNumbers.add(p.get("ORDER_NO"));
                return 1;
            }
            @Override public Object update(String id, Object params) { return 1; }
            @Override public Object delete(String id, Object params) { return 1; }
        };
        CommandMap p = new CommandMap(); p.put("MEMBER_NO", 7); p.put("ORDER_USE_POINT", "0"); p.put("COUPON_STATUS_NO_1", "");
        String[] names = {"goods_no","goods_att_no","ORDER_DETAIL_PRICE","goods_att_color","goods_att_size","basket_goods_amount","COUPON_DISCOUNT","ORDER_DISCOUNT_APPLY","basket_no"};
        for (String name : names) p.put(name, "1");
        p.put("COUPON_NO_1", ""); dao.insertOrder(p);
        for (String name : names) p.put(name, new String[]{"1","2"});
        dao.insertOrder(p);
        assertEquals(Arrays.<Object>asList(42,42,42), orderNumbers);
    }

    @Test public void legacyInsertThenUpdateMemberDoesNotDoubleCountAndNextOrderStillCounts() throws Exception {
        AtomicInteger commits = new AtomicInteger(), rollbacks = new AtomicInteger(), writes = new AtomicInteger();
        OrderServiceImpl service = new OrderServiceImpl();
        inject(service, "transactions", transactions(commits, rollbacks));
        inject(service, "orderDao", new OrderDao() {
            int nextOrder = 42;
            @Override public void insertOrder(CommandMap map) { map.put("ORDER_NO", nextOrder++); }
            @Override public void claimMemberLock(CommandMap map) { }
            @Override public void updateMember(CommandMap map) { writes.incrementAndGet(); }
        });
        CommandMap p = new CommandMap(); p.put("MEMBER_NO",7);
        service.insertOrder(p, null); service.updateMember(p, null); service.updateMember(p, null);
        assertEquals(1,writes.get()); assertEquals(1,commits.get());
        service.insertOrder(p, null); service.updateMember(p, null);
        assertEquals(2,writes.get()); assertEquals(2,commits.get());
        p.put("ORDER_NO",99); service.updateMember(p, null);
        assertEquals(3,writes.get()); assertEquals(0,rollbacks.get());
    }

    private void cancellation(String award, boolean memberFailure, int expectedBalance, boolean failure) throws Exception {
        final int[] state = {2, 0, 1000, 0}; // order state, point balance, member total, stock
        AtomicInteger commits = new AtomicInteger(), rollbacks = new AtomicInteger();
        MyOrderServiceImpl service = new MyOrderServiceImpl();
        inject(service, "transactions", transactions(commits, rollbacks));
        inject(service, "myOrderDao", new MyOrderDao() {
            @Override public int list_cancle(CommandMap map) {
                if (state[0] != 2) return 0;
                final int[] before = state.clone();
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronizationAdapter() {
                    @Override public void afterCompletion(int status) {
                        if (status == STATUS_ROLLED_BACK) System.arraycopy(before, 0, state, 0, state.length);
                    }
                });
                state[0] = 98; return 1;
            }
            @Override public void detail_cancle(CommandMap map) { }
            @Override public Map<String,Object> claimOrderOwner(CommandMap map) { return Collections.<String,Object>singletonMap("member_no",7); }
            @Override public void claimMemberLock(Map<String,Object> map) { }
            @Override public List<Map<String,Object>> list_point_search(CommandMap map) {
                Map<String,Object> row = new HashMap<String,Object>();
                row.put("ORDER_NO",42); row.put("MEMBER_NO",7); row.put("ORDER_USE_POINT",10);
                row.put("ORDER_SAVE_POINT",40); row.put("POINT_TOTAL",state[1]); row.put("CLAIM_AWARD_STATE",award);
                return Collections.singletonList(row);
            }
            @Override public void use_point_reset(CommandMap map) { state[1] = (Integer)map.get("use_hap"); }
            @Override public void save_point_reset(CommandMap map) { state[1] = (Integer)map.get("save_hap"); }
            @Override public int cancelMemberTotal(CommandMap map) { if(memberFailure) return 0; state[2] -= 1000; return 1; }
            @Override public List<Map<String,Object>> list_stock_search(CommandMap map) {
                Map<String,Object> row = new HashMap<String,Object>(); row.put("GOODS_ATT_NO",3); row.put("ORDER_DETAIL_AMOUNT",2);
                return Collections.singletonList(row);
            }
            @Override public void list_stock_reset(CommandMap map) { state[3] += 2; }
        });
        CommandMap p = new CommandMap(); p.put("order_no","42");
        try { service.order_state_cancle(p); assertFalse("Expected a rollback", failure); }
        catch (IllegalStateException ex) { assertTrue("Unexpected rollback", failure); }
        if (failure) { assertArrayEquals(new int[]{2,0,1000,0},state); assertEquals(1,rollbacks.get()); }
        else {
            assertArrayEquals(new int[]{98,expectedBalance,0,2},state);
            service.order_state_cancle(p); assertArrayEquals(new int[]{98,expectedBalance,0,2},state);
            assertEquals(0,rollbacks.get());
        }
    }
    @Test public void awardedCancellationRestoresUseAndRecoversSpentAwardOnce() throws Exception { cancellation("AWARDED",false,-30,false); }
    @Test public void pendingCancellationDoesNotRecoverUnawardedPoints() throws Exception { cancellation("PENDING",false,10,false); }
    @Test public void unknownHistoricalAwardStopsBeforeInventingPointHistory() throws Exception { cancellation("UNKNOWN",false,0,true); }
    @Test public void inconsistentMemberTotalRollsBackCancellationAndPointRestoration() throws Exception { cancellation("AWARDED",true,0,true); }

    private ScriptEngine checkout() throws Exception {
        Path root = Paths.get(System.getProperty("integration.sourceRoot", "."));
        String jsp = new String(Files.readAllBytes(root.resolve("shared-web/src/main/webapp/WEB-INF/views/order/orderWrite.jsp")), StandardCharsets.UTF_8);
        ScriptEngine js = new ScriptEngineManager().getEngineByName("nashorn");
        assertNotNull("Run these tests with the documented Java 8 JDK", js);
        js.eval("var fields={}; function field(n,v){return fields[n]={value:v};}"
            + "var rows={goods_sell_price:[{value:1000}],basket_goods_amount:[{value:3}],ORDER_DETAIL_PRICE:[{value:3000}],ORDER_DISCOUNT_APPLY:[{value:3000}],COUPON_DISCOUNT:[{value:0}],member_grade:[{value:'NORMAL'}]};"
            + "var document={getElementsByName:function(n){return rows[n];},getElementById:function(n){return fields[n];},orderWrite:fields};"
            + "['ORDER_TOTAL_ORDER_PRICE','ORDER_TOTAL_PAY_PRICE','pay_price1','ORDER_SAVE_POINT','discount','POINT_TOTAL','COUPON_STATUS_NO_1','COUPON_NO_1'].forEach(function(n){field(n,0);});"
            + "field('ORDER_TOTAL_ORDER_PRICE',3000);field('ORDER_FEE',2500);field('ORDER_USE_POINT',100);"
            + "fields.COUPON_VALUE={value:10,selectedIndex:1,options:[{getAttribute:function(n){return null;}},{getAttribute:function(n){return n=='data-status-no'?'71':'9';}}]};"
            + "function alert(m){throw Error(m);} var location={reload:function(){throw Error('reload');}};");
        js.eval(jsp.substring(jsp.indexOf("function fn_allPrice()"), jsp.indexOf("//주문자정보와 동일")).replace("let ", "var "));
        js.eval(jsp.substring(jsp.indexOf("function fn_price()"), jsp.indexOf("//주문완료")).replace("${map.POINT_TOTAL}", "1000"));
        return js;
    }
    @Test public void normalGradeUsesThreePercentAndRowTotalIsNotMultipliedTwice() throws Exception {
        ScriptEngine js = checkout(); js.eval("fn_allPrice();");
        assertEquals(3000d, ((Number)js.eval("fields.ORDER_TOTAL_ORDER_PRICE.value")).doubleValue(), 0);
        assertEquals(90d, ((Number)js.eval("fields.ORDER_SAVE_POINT.value")).doubleValue(), 0);
    }
    @Test public void couponAndPointsUseConfiguredFeeAndCorrectCouponIdentity() throws Exception {
        ScriptEngine js = checkout(); js.eval("fn_price();");
        assertEquals(5100d, ((Number)js.eval("fields.ORDER_TOTAL_PAY_PRICE.value")).doubleValue(), 0);
        assertEquals("71", js.eval("fields.COUPON_STATUS_NO_1.value")); assertEquals("9", js.eval("fields.COUPON_NO_1.value"));
        assertEquals(2700d, ((Number)js.eval("rows.ORDER_DISCOUNT_APPLY[0].value")).doubleValue(), 0);
    }
    @Test public void noCouponAndNoOwnedCouponsDoNotThrowOrKeepStaleIds() throws Exception {
        ScriptEngine js = checkout(); js.eval("fn_price(); fields.COUPON_VALUE.value=0; fields.COUPON_VALUE.selectedIndex=0; fn_price();");
        assertEquals("", js.eval("fields.COUPON_STATUS_NO_1.value")); assertEquals("", js.eval("fields.COUPON_NO_1.value"));
        assertEquals(5400d, ((Number)js.eval("fields.ORDER_TOTAL_PAY_PRICE.value")).doubleValue(), 0);
    }
}
