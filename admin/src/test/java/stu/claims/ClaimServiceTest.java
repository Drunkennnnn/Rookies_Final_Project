package stu.claims;

import static org.junit.Assert.*;
import org.junit.*;
import java.util.*;
import java.io.*;
import java.util.concurrent.*;
import org.springframework.transaction.support.*;
import static stu.claims.ClaimMath.*;
import static stu.admin.main.OrderProcessingTest.inject;

/** Service + transactional state double, NOT Oracle locking/SQL verification. */
public class ClaimServiceTest {
    ClaimService service; Fake dao;
    static Map<String,Object> row(Object... v) { Map<String,Object> r=new HashMap<>(); for(int i=0;i<v.length;i+=2)r.put(v[i].toString(),v[i+1]);return r; }
    @Before public void setup() throws Exception {
        dao=new Fake(); service=new ClaimService(); inject(service,"dao",dao);
        inject(service,"transactions",new TransactionTemplate(){
            @Override public synchronized <T>T execute(org.springframework.transaction.support.TransactionCallback<T> cb) {
                Map<String,Object> backup=copy(dao.state);
                try { return cb.doInTransaction(new SimpleTransactionStatus()); }
                catch(RuntimeException ex){dao.state=backup;throw ex;}
            }
        });
    }
    @SuppressWarnings("unchecked") static <T>T copy(T x){try{ByteArrayOutputStream b=new ByteArrayOutputStream();new ObjectOutputStream(b).writeObject(x);return (T)new ObjectInputStream(new ByteArrayInputStream(b.toByteArray())).readObject();}catch(Exception e){throw new RuntimeException(e);}}
    Map<String,Object> request(String key,long qty){return row("as_no",1L,"process_key",key,"process_qty",qty,"resell_qty",qty);}
    void process(String key,long qty){service.process(request(key,qty),"REFUND",null);}
    void conflict(Runnable r){try{r.run();fail("Expected conflict");}catch(IllegalArgumentException expected){}}
    @Test public void threeBoughtOneReturned(){process("a",1);assertEquals(1L,dao.done());assertEquals(2L,dao.held());assertEquals(2L,number(dao.claim().get("AS_STATE")));assertEquals(1L,dao.stock(10));}
    @Test public void twoRequestedProcessedSeparately(){dao.claim().put("AS_REQUEST_QTY",2L);process("a",1);assertEquals(2L,number(dao.claim().get("AS_STATE")));process("b",1);assertEquals(3L,number(dao.claim().get("AS_STATE")));assertEquals(1L,dao.held());}
    @Test public void idempotencyAndChangedPayload(){process("a",1);long cash=dao.cash();process("a",1);assertEquals(cash,dao.cash());conflict(()->process("a",2));assertEquals(1L,dao.done());}
    @Test public void concurrentReplay() throws Exception {ExecutorService pool=Executors.newFixedThreadPool(2);try{Future<?> a=pool.submit(()->process("same",1));Future<?> b=pool.submit(()->process("same",1));a.get(5,TimeUnit.SECONDS);b.get(5,TimeUnit.SECONDS);assertEquals(1L,dao.done());}finally{pool.shutdownNow();}}
    @Test public void reservationConflictAndCancellation(){dao.state.put("extra",2L);conflict(()->process("a",1));dao.state.put("extra",0L);dao.claim().put("AS_REQUEST_QTY",2L);process("b",1);service.process(row("as_no",1,"process_key","cancel"),"CANCEL",null);assertEquals(1L,dao.done());assertEquals(0L,dao.reserved());assertEquals(2L,dao.held());}
    @Test public void rejectionReleasesReservationForNewRequest(){service.process(row("as_no",1,"process_key","reject"),"REJECT",null);assertEquals(0L,dao.reserved());service.apply(row("chfOrder_no",1,"select_detail_no","11","gubun",3,"request_qty",3));assertEquals(3L,dao.reserved());assertEquals(0L,dao.cash());}
    @Test public void replayCannotChangeOptionOrInspectionQuantity(){dao.claim().put("AS_GUBUN",1L);Map<String,Object> p=request("exchange",1);p.put("new_goods_att_no",10L);service.process(p,"EXCHANGE",null);p.put("new_goods_att_no",20L);conflict(()->service.process(p,"EXCHANGE",null));p.put("new_goods_att_no",10L);p.put("resell_qty",0L);conflict(()->service.process(p,"EXCHANGE",null));assertEquals(1L,dao.done());assertEquals(0L,dao.stock(10));}
    @Test public void legacyWholeQuantityAndTerminalRepeat(){service.process(row("as_no",1),"REFUND",null);assertEquals(3L,dao.done());service.process(row("as_no",1),"REFUND",null);assertEquals(3L,dao.done());}
    @Test public void splitTotalsAndRounding(){process("a",1);process("b",1);process("c",1);assertEquals(800L,dao.cash());assertEquals(100L,number(dao.state.get("restored")));assertEquals(31L,number(dao.state.get("recovered")));assertEquals(1000L,number(dao.state.get("gross")));}
    @Test public void pendingAndSpentAwards(){dao.order().put("CLAIM_AWARD_STATE","PENDING");process("a",1);assertEquals(0L,number(dao.state.get("recovered")));setupAward();}
    void setupAward(){dao.order().put("CLAIM_AWARD_STATE","AWARDED");dao.state.put("balance",-50L);process("b",1);assertTrue(number(dao.state.get("balance"))<0);}
    @Test public void unknownAwardRollsBack(){dao.order().put("CLAIM_AWARD_STATE","UNKNOWN");conflict(()->process("a",1));assertEquals(0L,dao.done());assertEquals(0L,dao.stock(10));}
    @Test public void exchangeShortageAndSameOption(){dao.claim().put("AS_GUBUN",1L);Map<String,Object> p=request("a",1);p.put("new_goods_att_no",20L);conflict(()->service.process(p,"EXCHANGE",null));assertEquals(0L,dao.stock(10));p.put("new_goods_att_no",10L);service.process(p,"EXCHANGE",null);assertEquals(0L,dao.stock(10));assertEquals(1L,dao.done());assertEquals(0L,dao.cash());assertNotNull(dao.state.get("child"));}
    @Test public void asDoesNotMoveStockOrMoney(){dao.claim().put("AS_GUBUN",3L);service.process(request("as",1),"AS",null);assertEquals(0L,dao.cash());assertEquals(0L,dao.stock(10));assertEquals(3L,dao.held());}
    @Test public void failureRollsBackHistoryAndAllEffects(){dao.failRecord=true;try{process("a",1);fail();}catch(IllegalStateException expected){}assertEquals(0L,dao.done());assertEquals(0L,dao.cash());assertTrue(dao.history().isEmpty());assertEquals(0L,dao.stock(10));}
    @Test public void shippingConflictAndStaleGeneration(){dao.order().put("ORDER_STATE",3L);conflict(()->process("a",1));dao.order().put("ORDER_STATE",5L);Map<String,Object> p=request("b",1);p.put("expected_processed",1);conflict(()->service.process(p,"REFUND",null));}
    @Test public void exactMathAndInvalidInput(){assertEquals(334L,delta(1000,2,1,3));assertEquals(1000L,delta(1000,0,3,3));conflict(()->positive("1.5"));conflict(()->positive(0));conflict(()->process("x",4));assertEquals(Long.MAX_VALUE,share(Long.MAX_VALUE,3,3));}
    @Test public void applyUsesAvailabilityAndLegacyWhole(){dao.state.put("claim",row("AS_NO",1,"AS_STATE",3,"AS_PROCESSED_QTY",0,"AS_REQUEST_QTY",3,"AS_GUBUN",2));Map<String,Object> p=row("chfOrder_no",1,"select_detail_no","11","gubun",2,"request_qty_11",2);service.apply(p);assertEquals(2L,number(dao.claim().get("AS_REQUEST_QTY")));conflict(()->service.apply(p));}

    @Test public void exchangeChildInheritsBudgetAndCanBeRefunded() {
        dao.claim().put("AS_GUBUN",1L); Map<String,Object> p=request("exchange",1); p.put("new_goods_att_no",10L);
        service.process(p,"EXCHANGE",null);
        service.apply(row("chfOrder_no",1,"select_detail_no","12","gubun",2,"request_qty",1));
        service.process(row("as_no",1,"process_key","confirm-child"),"CONFIRM",null);
        process("refund-child",1);
        assertEquals(266L,dao.cash()); assertEquals(2L,dao.held());
        conflict(()->service.apply(row("chfOrder_no",1,"select_detail_no","12","gubun",2,"request_qty",1)));
    }

    @Test public void realSpringRollbackBoundaryWithJdbcDouble() throws Exception {
        final int[] rolledBack={0};
        java.sql.Connection connection=(java.sql.Connection)java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{java.sql.Connection.class},(p,m,a)-> {
            if(m.getName().equals("getAutoCommit"))return true;
            if(m.getName().equals("rollback")){rolledBack[0]++;return null;}
            if(m.getReturnType()==boolean.class)return false;
            if(m.getReturnType()==int.class)return 0;
            return null;
        });
        javax.sql.DataSource ds=(javax.sql.DataSource)java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(),new Class[]{javax.sql.DataSource.class},(p,m,a)-> {
            if(m.getName().equals("getConnection"))return connection;
            if(m.getName().equals("hashCode"))return System.identityHashCode(p);
            if(m.getName().equals("equals"))return p==a[0];
            return null;
        });
        TransactionTemplate template=new TransactionTemplate(new org.springframework.jdbc.datasource.DataSourceTransactionManager(ds));
        inject(service,"transactions",template); dao.failRecord=true;
        Map<String,Object> backup=copy(dao.state);
        try {
            template.execute(status->{
                assertTrue(TransactionSynchronizationManager.hasResource(ds));
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronizationAdapter(){
                    @Override public void afterCompletion(int completion){if(completion==STATUS_ROLLED_BACK)dao.state=backup;}
                });
                return service.process(request("fail",1),"REFUND",null);
            });fail();
        }catch(IllegalStateException expected){}
        assertEquals(1,rolledBack[0]);assertEquals(0L,dao.done());assertTrue(dao.history().isEmpty());
    }

    @Test public void initialSnapshotUsesSavedRowTotals() {
        dao.state.put("snapshots",0L); dao.claim().put("AS_STATE",3L); service.apply(row("chfOrder_no",1,"select_detail_no","11","gubun",2,"request_qty",1));
        assertEquals(800L,number(dao.line().get("CASH_AMOUNT")));assertEquals(100L,number(dao.line().get("USE_POINTS")));
    }

    @Test public void previewIsReadOnlyAndSeparatesPendingAwards() {
        Map<String,Object> before=copy(dao.state);
        Map<String,Object> estimate=service.preview(row("as_no",1,"process_qty",1));
        assertEquals(266L,number(estimate.get("CASH_AMOUNT")));
        assertEquals(10L,number(estimate.get("RECOVER_POINTS")));
        assertEquals(before,dao.state);
        dao.order().put("CLAIM_AWARD_STATE","PENDING");
        estimate=service.preview(row("as_no",1,"process_qty",1));
        assertEquals(10L,number(estimate.get("SAVE_POINTS")));
        assertEquals(0L,number(estimate.get("RECOVER_POINTS")));
    }

    @Test public void invalidAndClosedPreviewsCannotAuthorizeProcessing() {
        conflict(()->service.preview(row("as_no",1,"process_qty",4)));
        dao.order().put("CLAIM_AWARD_STATE","UNKNOWN");
        conflict(()->service.preview(row("as_no",1,"process_qty",1)));
        dao.order().put("CLAIM_AWARD_STATE","AWARDED");
        service.process(row("as_no",1,"process_key","cancel"),"CANCEL",null);
        conflict(()->service.preview(row("as_no",1,"process_qty",1)));
        assertEquals(0L,dao.done());assertEquals(0L,dao.cash());
    }

    @Test public void previewWithoutSnapshotDoesNotCreateOne() {
        dao.state.put("snapshots",0L);dao.state.put("missingSnapshot",true);
        Map<String,Object> before=copy(dao.state);
        assertEquals(266L,number(service.preview(row("as_no",1,"process_qty",1)).get("CASH_AMOUNT")));
        assertEquals(before,dao.state);
    }

    @Test public void legacyTerminalHistoryRequiresReview() {
        dao.state.put("snapshots",0L);dao.state.put("legacy",1L);
        conflict(()->service.apply(row("chfOrder_no",1,"select_detail_no","11","gubun",2)));
        assertEquals(0L,dao.done());
    }

    @Test public void couponAndPointsAcrossRowsPreserveAllRemainders() throws Exception {
        java.lang.reflect.Method m=ClaimService.class.getDeclaredMethod("allocations",Map.class,Map.class,List.class);m.setAccessible(true);
        Map<String,Object> order=row("ORDER_TOTAL_ORDER_PRICE",1002,"ORDER_TOTAL_PAY_PRICE",3799,"ORDER_USE_POINT",101,"ORDER_SAVE_POINT",31,"ORDER_FEE",3000);
        List<Map<String,Object>> details=Arrays.asList(row("ORDER_DETAIL_NO",11,"ORDER_DETAIL_AMOUNT",3,"ORDER_DETAIL_PRICE",501,"COUPON_DISCOUNT",51,"ORDER_DISCOUNT_APPLY",450),row("ORDER_DETAIL_NO",12,"ORDER_DETAIL_AMOUNT",3,"ORDER_DETAIL_PRICE",501,"COUPON_DISCOUNT",51,"ORDER_DISCOUNT_APPLY",450));
        @SuppressWarnings("unchecked") List<Map<String,Object>> result=(List<Map<String,Object>>)m.invoke(service,row("order_no",1),order,details);
        long cash=0,use=0,save=0;
        for(Map<String,Object> r:result){
            for(int i=0;i<3;i++){cash+=delta(number(r.get("CASH_AMOUNT")),i,1,3);use+=delta(number(r.get("USE_POINTS")),i,1,3);save+=delta(number(r.get("SAVE_POINTS")),i,1,3);}
        }
        assertEquals(799L,cash);assertEquals(101L,use);assertEquals(31L,save);
        assertEquals(50L,number(result.get(0).get("USE_POINTS")));assertEquals(51L,number(result.get(1).get("USE_POINTS")));
    }

    static class Fake extends ClaimDao {
        Map<String,Object> state=row("order",row("ORDER_NO",1L,"MEMBER_NO",2L,"ORDER_STATE",5L,"ORDER_TOTAL_ORDER_PRICE",1000L,"ORDER_TOTAL_PAY_PRICE",3800L,"ORDER_FEE",3000L,"ORDER_USE_POINT",100L,"ORDER_SAVE_POINT",31L,"CLAIM_AWARD_STATE","AWARDED"),
            "claim",row("AS_NO",1L,"AS_STATE",2L,"AS_PROCESSED_QTY",0L,"AS_REQUEST_QTY",3L,"AS_GUBUN",2L),
            "line",row("ORDER_DETAIL_NO",11L,"GOODS_NO",5L,"GOODS_ATT_NO",10L,"QTY",3L,"GROSS_AMOUNT",1000L,"COUPON_AMOUNT",100L,"CASH_AMOUNT",800L,"USE_POINTS",100L,"SAVE_POINTS",31L),
            "events",new ArrayList<Map<String,Object>>(),"stock10",0L,"stock20",0L,"extra",0L,"balance",0L,"cash",0L,"gross",0L,"restored",0L,"recovered",0L);
        boolean failRecord;
        @SuppressWarnings("unchecked") Map<String,Object> order(){return (Map<String,Object>)state.get("order");}
        @SuppressWarnings("unchecked") Map<String,Object> claim(){return (Map<String,Object>)state.get("claim");}
        @SuppressWarnings("unchecked") Map<String,Object> line(){return (Map<String,Object>)state.get("line");}
        @SuppressWarnings("unchecked") List<Map<String,Object>> history(){return (List<Map<String,Object>>)state.get("events");}
        long done(){return number(claim().get("AS_PROCESSED_QTY"));}
        long stock(long n){return number(state.get("stock"+n));}
        long cash(){return number(state.get("cash"));}
        long held(){long n=3;for(Map<String,Object> h:history())if(number(h.get("detail_no"))==11&&Arrays.asList("REFUND","EXCHANGE").contains(h.get("action")))n-=number(h.get("qty"));return n;}
        long reserved(){return number(claim().get("AS_STATE"))==3?0:number(claim().get("AS_REQUEST_QTY"))-done();}
        @Override public Map<String,Object> one(String id,Map<String,Object> p){
            if(id.equals("reference"))return row("ORDER_NO",1L,"ORDER_DETAIL_NO",claim().containsKey("ORDER_DETAIL_NO")?claim().get("ORDER_DETAIL_NO"):11L);
            if(id.equals("lockOrder")||id.equals("readOrder"))return order();
            if(id.equals("claim")||id.equals("readClaim")){Map<String,Object> r=new HashMap<>(claim());r.put("REQUEST_QTY",r.get("AS_REQUEST_QTY"));return r;}
            if(id.equals("line"))return Boolean.TRUE.equals(state.get("missingSnapshot"))?null:number(p.get("detail_no"))==12?(Map<String,Object>)state.get("childLine"):line();
            if(id.equals("snapshotCount"))return row("CNT",state.containsKey("snapshots")?state.get("snapshots"):1L);
            if(id.equals("legacyConflict"))return row("CNT",number(state.get("legacy")));
            if(id.equals("lockMember"))return row("MEMBER_NO",2L);
            if(id.equals("occupancy")) {
                long retired=0; for(Map<String,Object> h:history())if(number(h.get("detail_no"))==number(p.get("detail_no"))&&Arrays.asList("REFUND","EXCHANGE").contains(h.get("action")))retired+=number(h.get("qty"));
                long claimDetail=claim().get("ORDER_DETAIL_NO")==null?11:number(claim().get("ORDER_DETAIL_NO"));
                return row("RETIRED",retired,"RESERVED",(claimDetail==number(p.get("detail_no"))?reserved():0)+number(state.get("extra")));
            }
            if(id.equals("previous")){for(Map<String,Object> h:history())if(Objects.equals(h.get("key"),p.get("key")))return row("REQUEST_FINGERPRINT",h.get("fingerprint"));return null;}
            throw new AssertionError(id);
        }
        @Override public List<Map<String,Object>> list(String id,Map<String,Object> p){
            if(id.equals("lockLines")||id.equals("readLines")){
                List<Map<String,Object>> lines=new ArrayList<>();lines.add(row("ORDER_DETAIL_NO",11,"ORDER_DETAIL_AMOUNT",3,"ORDER_DETAIL_PRICE",1000,"COUPON_DISCOUNT",100,"ORDER_DISCOUNT_APPLY",900));
                if(state.containsKey("child"))lines.add(row("ORDER_DETAIL_NO",12,"ORDER_DETAIL_AMOUNT",1));
                return lines;
            }
            if(id.equals("lockOptions"))return Arrays.asList(row("GOODS_ATT_NO",10L,"GOODS_NO",5L,"GOODS_ATT_AMOUNT",stock(10)),row("GOODS_ATT_NO",20L,"GOODS_NO",5L,"GOODS_ATT_AMOUNT",stock(20)));
            if(id.equals("history"))return history();throw new AssertionError(id);
        }
        void add(String k,long x){state.put(k,Math.addExact(number(state.get(k)),x));}
        @Override public void write(String id,Map<String,Object> p){
            if(id.equals("stock")){add("stock"+p.get("stock_att"),number(p.get("stock_delta")));return;}
            if(id.equals("updateClaim")){claim().put("AS_STATE",p.get("after"));claim().put("AS_PROCESSED_QTY",p.get("processed"));return;}
            if(id.equals("record")){if(failRecord)throw new IllegalStateException("Injected DB failure");history().add(new HashMap<>(p));return;}
            if(id.equals("refundOrder")){add("cash",number(p.get("CASH_AMOUNT")));add("gross",number(p.get("GROSS_AMOUNT")));return;}
            if(id.equals("restorePoints")){add("restored",number(p.get("point_delta")));add("balance",number(p.get("point_delta")));return;}
            if(id.equals("recoverPoints")){add("recovered",number(p.get("point_delta")));add("balance",-number(p.get("point_delta")));return;}
            if(id.equals("refundMember"))return;
            if(id.equals("exchangeDetail")){p.put("exchange_detail",12L);state.put("child",12L);state.put("snapshots",2L);return;}
            if(id.equals("exchangeSnapshot")){Map<String,Object> child=new HashMap<>(p);child.put("QTY",p.get("qty"));child.put("GOODS_ATT_NO",p.get("out_att"));child.put("GOODS_NO",5L);state.put("childLine",child);return;}
            if(id.equals("snapshot")){Map<String,Object> line=new HashMap<>(p);line.put("QTY",p.get("qty"));line.put("GOODS_ATT_NO",10L);line.put("GOODS_NO",5L);state.put("line",line);state.put("snapshots",1L);return;}
            if(id.equals("apply")){state.put("claim",row("AS_NO",1,"AS_STATE",1,"ORDER_DETAIL_NO",p.get("detail_no"),"AS_GUBUN",p.get("type"),"AS_REQUEST_QTY",p.get("qty"),"AS_PROCESSED_QTY",0));return;}
            throw new AssertionError(id);
        }
    }
}
