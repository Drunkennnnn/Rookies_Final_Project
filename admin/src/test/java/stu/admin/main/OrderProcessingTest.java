package stu.admin.main;

import static org.junit.Assert.*;
import java.lang.reflect.*;
import java.sql.Connection;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import javax.servlet.http.*;
import org.junit.Before;
import org.junit.Test;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.beans.factory.xml.XmlBeanDefinitionReader;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.ModelAndView;
import org.mybatis.spring.SqlSessionTemplate;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.mapping.SqlCommandType;
import stu.common.common.CommandMap;
import stu.common.dao.AbstractDao;
import stu.member.my.*;

/** Real Spring transaction manager/config + DAO/JDBC doubles. No Oracle connections. */
public class OrderProcessingTest {
    private FakeDao dao;
    private OrderProcessingService service;
    private TransactionTemplate template;
    private DataSource dataSource;
    private AtomicInteger commits, rollbacks;
    private ThreadLocal<Runnable> undo;

    public static void inject(Object target, String name, Object value) throws Exception {
        Class<?> type = target.getClass();
        Field f = null;
        while (type != null) {
            try { f = type.getDeclaredField(name); break; } catch (NoSuchFieldException ex) { type = type.getSuperclass(); }
        }
        f.setAccessible(true); f.set(target, value);
    }
    static Object defaultValue(Class<?> type) {
        if (type == boolean.class) return false;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        return null;
    }
    @SuppressWarnings("unchecked") static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler);
    }

    @Before public void setup() throws Exception {
        commits = new AtomicInteger(); rollbacks = new AtomicInteger(); undo = new ThreadLocal<Runnable>();
        dataSource = proxy(DataSource.class, (p,m,a) -> {
            if (m.getName().equals("getConnection")) return proxy(Connection.class, (c,cm,ca) -> {
                String n = cm.getName();
                if (n.equals("getAutoCommit")) return true;
                if (n.equals("commit")) { commits.incrementAndGet(); undo.remove(); }
                if (n.equals("rollback")) { rollbacks.incrementAndGet(); if (undo.get()!=null) undo.get().run(); undo.remove(); }
                return defaultValue(cm.getReturnType());
            });
            return defaultValue(m.getReturnType());
        });
        template = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
        dao = new FakeDao();
        service = new OrderProcessingService();
        inject(service, "adminDao", dao); inject(service, "transactions", template);
    }

    class FakeDao extends AdminDao {
        volatile String state="0", invoice="0";
        volatile boolean exists=true, fail=false;
        volatile String race;
        CyclicBarrier barrier;
        AtomicInteger writes = new AtomicInteger();
        @Override public Map<String,Object> processingOrder(Map<String,Object> p) {
            if (!exists) return null;
            Map<String,Object> r = new HashMap<String,Object>();
            r.put("ORDER_STATE", state); r.put("ORDER_EXPRESS", invoice);
            if (barrier != null && writes.get()==0) {
                try { barrier.await(5, TimeUnit.SECONDS); } catch (Exception ex) { throw new RuntimeException(ex); }
            }
            return r;
        }
        @Override public synchronized int updateProcessingOrder(Map<String,Object> p, boolean shipping) {
            assertTrue(TransactionSynchronizationManager.hasResource(dataSource));
            assertSame(DataSourceUtils.getConnection(dataSource), DataSourceUtils.getConnection(dataSource));
            if (race != null) { state=race; race=null; }
            if (!state.equals(p.get("expected_state"))) return 0;
            final String old=state, oldInvoice=invoice;
            undo.set(() -> { state=old; invoice=oldInvoice; });
            state=(String)p.get("target_state");
            if (shipping) invoice=(String)p.get("order_express");
            writes.incrementAndGet();
            if (fail) throw new IllegalStateException("Synthetic DB failure after write");
            return 1;
        }
    }
    @Test public void explicitTransitionsAndRepeatedRequest() {
        for (String from : Arrays.asList("0","1","2","3","4")) {
            dao.state=from;
            assertEquals(OrderProcessingResult.UPDATED, service.process("42",from,"00123"));
            String after=dao.state;
            assertEquals(OrderProcessingResult.ALREADY_PROCESSED, service.process("42",from,"00123"));
            assertEquals(after,dao.state);
        }
        assertEquals(5,dao.writes.get());
    }
    @Test public void shippingValidationAndLeadingZeros() {
        dao.state="2";
        for (String invoice : Arrays.asList("", "   ", "123456789012345678901", "가나다라마바사"))
            assertEquals(OrderProcessingResult.INVALID_INPUT, service.process("42","2",invoice));
        assertEquals(OrderProcessingResult.INVALID_INPUT,service.process("42","2",null));
        assertEquals(0,dao.writes.get());
        assertEquals(OrderProcessingResult.UPDATED,service.process("42","2"," 00123456789012345678 "));
        assertEquals("00123456789012345678",dao.invoice); assertEquals("3",dao.state);
        assertEquals(OrderProcessingResult.CONFLICT,service.process("42","2","different"));
    }
    @Test public void missingMalformedAndUnknownOrders() {
        for (String no : Arrays.asList(null,"","x","-1","0","1e2","999999999999999999999999999999999999999"))
            assertEquals(OrderProcessingResult.INVALID_INPUT,service.process(no,"0",null));
        for (String s : Arrays.asList(null,"","x","5","96","97","98","99"))
            assertEquals(OrderProcessingResult.INVALID_INPUT,service.process("42",s,null));
        dao.exists=false;
        assertEquals(OrderProcessingResult.NOT_FOUND,service.process("42","0",null));
    }
    @Test public void staleScreenAndCustomerRaces() {
        dao.state="4";
        assertEquals(OrderProcessingResult.CONFLICT,service.process("42","0",null));
        dao.state="2"; dao.race="98";
        assertEquals(OrderProcessingResult.CONFLICT,service.process("42","2","001")); assertEquals("98",dao.state);
        dao.state="4"; dao.race="5";
        assertEquals(OrderProcessingResult.ALREADY_PROCESSED,service.process("42","4",null)); assertEquals("5",dao.state);
        for (String s : Arrays.asList("96","97","98","99")) {
            dao.state=s;
            assertEquals(OrderProcessingResult.CONFLICT,service.process("42","3",null)); assertEquals(s,dao.state);
        }
    }
    @Test public void simultaneousAdministrators() throws Exception {
        dao.state="2"; dao.barrier=new CyclicBarrier(2);
        ExecutorService pool=Executors.newFixedThreadPool(2);
        try {
            Future<OrderProcessingResult> a=pool.submit(() -> service.process("42","2","001"));
            Future<OrderProcessingResult> b=pool.submit(() -> service.process("42","2","001"));
            List<OrderProcessingResult> results=Arrays.asList(a.get(10,TimeUnit.SECONDS), b.get(10,TimeUnit.SECONDS));
            assertTrue(results.contains(OrderProcessingResult.UPDATED));
            assertTrue(results.contains(OrderProcessingResult.ALREADY_PROCESSED));
            assertEquals(1,dao.writes.get()); assertEquals("3",dao.state);
        } finally { pool.shutdownNow(); }
    }
    @Test public void springRollsBackOnFailure() {
        dao.state="2"; dao.fail=true;
        try { service.process("42","2","001"); fail(); } catch (IllegalStateException expected) { }
        assertEquals("2",dao.state); assertEquals("0",dao.invoice);
        assertEquals(1,rollbacks.get()); assertEquals(0,commits.get());
    }
    @Test public void actualConfigurationAndMapperContracts() throws Exception {
        GenericApplicationContext ctx=new GenericApplicationContext();
        ctx.getBeanFactory().registerSingleton("dataSource",dataSource);
        XmlBeanDefinitionReader reader=new XmlBeanDefinitionReader(ctx);
        reader.loadBeanDefinitions("classpath:config/spring/context-order-transaction.xml", "classpath:config/spring/context-mapper.xml");
        ctx.refresh();
        try {
            SqlSessionFactory f=ctx.getBean("sqlSession",SqlSessionFactory.class);
            DataSourceTransactionManager tm=ctx.getBean("orderTransactionManager",DataSourceTransactionManager.class);
            assertSame(dataSource,tm.getDataSource());
            assertSame(dataSource,f.getConfiguration().getEnvironment().getDataSource());
            assertSame(tm,ctx.getBean("orderTransactionTemplate",TransactionTemplate.class).getTransactionManager());
            for(String action:Arrays.asList("CONFIRM","CANCEL","REJECT","EXCHANGE","REFUND","AS")) {
                Map<String,Object> values=new HashMap<String,Object>();values.put("action",action);
                String sql=f.getConfiguration().getMappedStatement("claims.record").getBoundSql(values).getSql();
                assertTrue(sql.contains("INSERT INTO CLAIM_HISTORY"));
                assertEquals(SqlCommandType.INSERT,f.getConfiguration().getMappedStatement("claims.record").getSqlCommandType());
            }
            for(String id:Arrays.asList("lockOrder","lockLines","claim","lockMember","lockOptions"))
                assertTrue(f.getConfiguration().getMappedStatement("claims."+id).getBoundSql(new HashMap<String,Object>()).getSql().contains("FOR UPDATE"));
            Map<String,Object> p=new HashMap<String,Object>();
            p.put("order_no","42"); p.put("expected_state","2"); p.put("target_state","3"); p.put("order_express","001");
            for(String id:Arrays.asList("admin.order_state","admin.order_state_ex")) {
                assertEquals(SqlCommandType.UPDATE,f.getConfiguration().getMappedStatement(id).getSqlCommandType());
                String sql=f.getConfiguration().getMappedStatement(id).getBoundSql(p).getSql();
                assertTrue(sql.contains("AND order_state = ?")); assertFalse(sql.contains("+ 1"));
                if(id.endsWith("_ex")) assertTrue(sql.contains("order_express = ?"));
            }
            assertEquals(SqlCommandType.UPDATE,f.getConfiguration().getMappedStatement("my.my_order_ok").getSqlCommandType());
            assertTrue(f.getConfiguration().getMappedStatement("my.my_order_ok").getBoundSql(p).getSql().contains("order_state = '4'"));
            assertTrue(f.getConfiguration().getMappedStatement("my.my_list_cancle").getBoundSql(p).getSql().contains("IN ('0', '1', '2')"));
            assertTrue(f.getConfiguration().getMappedStatement("admin.order_detail").getBoundSql(p).getSql().contains("l.order_express"));
            assertTrue(f.getConfiguration().getMappedStatement("my.my_order_list").getBoundSql(p).getSql().contains("l.order_express"));
            AdminDao actual=new AdminDao(); inject(actual,"sqlSession",ctx.getBean("sqlSessionTemplate",SqlSessionTemplate.class));
            // MyBatis-Spring transaction integration uses SpringManagedTransactionFactory.
            assertTrue(f.getConfiguration().getEnvironment().getTransactionFactory() instanceof org.mybatis.spring.transaction.SpringManagedTransactionFactory);
        } finally { ctx.close(); }
    }

    @Test public void customerCancellationStopsOnZeroAndRollsBackCheckedFailure() throws Exception {
        MyOrderServiceImpl customer=new MyOrderServiceImpl();
        AtomicInteger details=new AtomicInteger();
        MyOrderDao customerDao=new MyOrderDao() {
            @Override public int list_cancle(CommandMap p) {
                if (!dao.state.matches("0|1|2")) return 0;
                final String old=dao.state; undo.set(() -> dao.state=old); dao.state="98"; return 1;
            }
            @Override public void detail_cancle(CommandMap p) throws Exception { details.incrementAndGet(); throw new Exception("Synthetic checked failure"); }
        };
        inject(customer,"myOrderDao",customerDao); inject(customer,"transactions",template);
        CommandMap p=new CommandMap(); p.put("order_no","42");
        dao.state="3"; customer.order_state_cancle(p); assertEquals(0,details.get()); assertEquals("3",dao.state);
        dao.state="98"; customer.order_state_cancle(p); assertEquals(0,details.get());
        dao.state="2";
        try { customer.order_state_cancle(p); fail(); } catch (IllegalStateException expected) { }
        assertEquals("2",dao.state); assertEquals(1,rollbacks.get());
    }

    @Test public void customerReceiptIsIdempotentAndDoesNotOverwriteCancellation() throws Exception {
        MyOrderServiceImpl customer=new MyOrderServiceImpl();
        inject(customer,"myOrderDao",new MyOrderDao() {
            @Override public int order_ok(CommandMap p) {
                if (!dao.state.equals("4")) return 0;
                dao.state="5"; return 1;
            }
        });
        CommandMap p=new CommandMap(); p.put("order_no","42");
        dao.state="4"; customer.order_ok(p); assertEquals("5",dao.state);
        customer.order_ok(p); assertEquals("5",dao.state);
        dao.state="98"; customer.order_ok(p); assertEquals("98",dao.state);
        p.put("order_no",null); customer.order_ok(p); assertEquals("98",dao.state);
    }

    @Test public void normalCancellationCommitsAndDuplicateSkipsSideEffects() throws Exception {
        MyOrderServiceImpl customer=new MyOrderServiceImpl();
        AtomicInteger details=new AtomicInteger(), points=new AtomicInteger(), stock=new AtomicInteger();
        inject(customer,"transactions",template);
        inject(customer,"myOrderDao",new MyOrderDao() {
            @Override public int list_cancle(CommandMap p) {
                assertTrue(TransactionSynchronizationManager.hasResource(dataSource));
                if (!dao.state.matches("0|1|2")) return 0;
                dao.state="98"; return 1;
            }
            @Override public void detail_cancle(CommandMap p) { details.incrementAndGet(); }
            @Override public Map<String,Object> claimOrderOwner(CommandMap p) {
                Map<String,Object> owner=new HashMap<String,Object>(); owner.put("member_no",7); return owner;
            }
            @Override public void claimMemberLock(Map<String,Object> owner) {
                assertTrue(TransactionSynchronizationManager.hasResource(dataSource));
            }
            @Override public List<Map<String,Object>> list_point_search(CommandMap p) {
                Map<String,Object> r=new HashMap<String,Object>();
                r.put("ORDER_NO",42); r.put("MEMBER_NO",7); r.put("ORDER_USE_POINT",0);
                r.put("ORDER_SAVE_POINT",10); r.put("POINT_TOTAL",100); r.put("CLAIM_AWARD_STATE","AWARDED");
                return Collections.singletonList(r);
            }
            @Override public void save_point_reset(CommandMap p) { points.incrementAndGet(); }
            @Override public int cancelMemberTotal(CommandMap p) { return 1; }
            @Override public List<Map<String,Object>> list_stock_search(CommandMap p) {
                Map<String,Object> r=new HashMap<String,Object>(); r.put("GOODS_ATT_NO",3); r.put("ORDER_DETAIL_AMOUNT",2);
                return Collections.singletonList(r);
            }
            @Override public void list_stock_reset(CommandMap p) { stock.incrementAndGet(); }
        });
        CommandMap p=new CommandMap(); p.put("order_no","42"); dao.state="2";
        customer.order_state_cancle(p); customer.order_state_cancle(p);
        assertEquals("98",dao.state); assertEquals(1,details.get()); assertEquals(1,points.get()); assertEquals(1,stock.get());
        assertEquals(2,commits.get()); assertEquals(0,rollbacks.get());
    }

    @Test public void exchangeFormIsReadOnlyAndDetailMutationRollsBackTogether() throws Exception {
        AdminMainServiceImpl main=new AdminMainServiceImpl();
        AtomicInteger writes=new AtomicInteger();
        AtomicInteger inserted=new AtomicInteger();
        AdminDao exchange=new AdminDao() {
            @Override public List<Map<String,Object>> change_form_a(CommandMap p) {
                Map<String,Object> r=new HashMap<String,Object>();
                r.put("ORDER_DETAIL_NO",71); r.put("GOODS_NO",9);
                return Collections.singletonList(r);
            }
            @Override public List<Map<String,Object>> change_form_b(CommandMap p) { return Collections.emptyList(); }
            @Override public Object update(String id,Object p) {
                assertTrue(TransactionSynchronizationManager.hasResource(dataSource));
                final String old=dao.state; undo.set(() -> dao.state=old);
                dao.state="20"; writes.incrementAndGet(); return 1;
            }
            @Override public Object insert(String id,Object p) {
                if(dao.fail) throw new IllegalStateException("Synthetic insert failure");
                inserted.incrementAndGet(); return 1;
            }
        };
        inject(main,"adminDao",exchange); inject(main,"orderTransactions",template);
        AdminMainController controller=new AdminMainController(); inject(controller,"adminMainService",main);
        inject(controller,"claimService",new stu.claims.ClaimService() {
            @Override public List<Map<String,Object>> history(Map<String,Object> p) { return Collections.emptyList(); }
            @Override public List<Map<String,Object>> lines(Map<String,Object> p) { return Collections.emptyList(); }
            @Override public Map<String,Object> preview(Map<String,Object> p) { return Collections.emptyMap(); }
        });
        HttpServletRequest request=proxy(HttpServletRequest.class,(p,m,a) -> m.getName().equals("getParameter")?"31":defaultValue(m.getReturnType()));
        controller.asChangeForm(new CommandMap(),request);
        controller.asChangeForm(new CommandMap(),request);
        assertEquals(0,writes.get()); assertEquals(0,inserted.get());
        CommandMap p=new CommandMap(); p.put("as_no","31"); dao.state="10"; dao.fail=true;
        try { main.change_detail_insert(p); fail(); } catch(IllegalStateException expected) { }
        assertEquals("10",dao.state); assertEquals(1,rollbacks.get()); assertEquals(0,inserted.get());
        dao.fail=false; main.change_detail_insert(p);
        assertEquals("20",dao.state); assertEquals(1,inserted.get()); assertEquals(71,p.get("order_detail_no"));
    }

    @Test public void detailReadReturnsInvoiceWithoutMutation() throws Exception {
        AdminMainServiceImpl main=new AdminMainServiceImpl();
        inject(main,"adminDao",new AdminDao() {
            @Override public List<Map<String,Object>> order_detail(CommandMap p) {
                Map<String,Object> r=new HashMap<String,Object>(); r.put("ORDER_STATE","3"); r.put("ORDER_EXPRESS","00123");
                return Collections.singletonList(r);
            }
            @Override public List<Map<String,Object>> order_detail_sub(CommandMap p) { return Collections.emptyList(); }
        });
        AdminMainController controller=new AdminMainController(); inject(controller,"adminMainService",main);
        inject(controller,"claimService",new stu.claims.ClaimService() {
            @Override public List<Map<String,Object>> history(Map<String,Object> p) { return Collections.emptyList(); }
            @Override public List<Map<String,Object>> lines(Map<String,Object> p) { return Collections.emptyList(); }
            @Override public Map<String,Object> preview(Map<String,Object> p) { return Collections.emptyMap(); }
        });
        HttpServletRequest request=proxy(HttpServletRequest.class,(p,m,a) -> m.getName().equals("getParameter")?"42":defaultValue(m.getReturnType()));
        ModelAndView result=controller.order_detail(new CommandMap(),request);
        @SuppressWarnings("unchecked") List<Map<String,Object>> rows=(List<Map<String,Object>>)result.getModel().get("order_detail");
        assertEquals("00123",rows.get(0).get("ORDER_EXPRESS")); assertEquals("3",rows.get(0).get("ORDER_STATE")); assertEquals(0,dao.writes.get());
    }

    @Test public void htmlControllerReportsResultAndRetainsFilter() throws Exception {
        AdminMainServiceImpl main=new AdminMainServiceImpl();
        inject(main,"orderProcessingService",service);
        inject(main,"adminDao",new AdminDao() {
            @Override public List<Map<String,Object>> order_admin_a(CommandMap p) { assertEquals("2",p.get("order_state")); return Collections.emptyList(); }
        });
        AdminMainController controller=new AdminMainController(); inject(controller,"adminMainService",main);
        inject(controller,"claimService",new stu.claims.ClaimService() {
            @Override public List<Map<String,Object>> history(Map<String,Object> p) { return Collections.emptyList(); }
            @Override public List<Map<String,Object>> lines(Map<String,Object> p) { return Collections.emptyList(); }
            @Override public Map<String,Object> preview(Map<String,Object> p) { return Collections.emptyMap(); }
        });
        Map<String,String> params=new HashMap<String,String>(); params.put("os","2"); params.put("order_no","42"); params.put("order_state","2"); params.put("express","");
        AtomicInteger status=new AtomicInteger(200);
        HttpServletRequest request=proxy(HttpServletRequest.class,(p,m,a) -> m.getName().equals("getParameter")?params.get(a[0]):defaultValue(m.getReturnType()));
        HttpServletResponse response=proxy(HttpServletResponse.class,(p,m,a) -> { if(m.getName().equals("setStatus")) status.set((Integer)a[0]); return defaultValue(m.getReturnType()); });
        ModelAndView result=controller.order_state(new CommandMap(),request,response);
        assertEquals("admin/order_admin_a",result.getViewName()); assertEquals("INVALID_INPUT",result.getModel().get("processingResult")); assertEquals(400,status.get());
        params.put("express","001"); dao.state="2";
        result=controller.order_state(new CommandMap(),request,response); assertEquals("UPDATED",result.getModel().get("processingResult")); assertEquals("2",result.getModel().get("order_state"));
        result=controller.order_state(new CommandMap(),request,response); assertEquals("ALREADY_PROCESSED",result.getModel().get("processingResult"));
        dao.state="98";
        result=controller.order_state(new CommandMap(),request,response); assertEquals("CONFLICT",result.getModel().get("processingResult")); assertEquals(409,status.get());
        dao.exists=false;
        result=controller.order_state(new CommandMap(),request,response); assertEquals("NOT_FOUND",result.getModel().get("processingResult")); assertEquals(404,status.get());
        dao.exists=true; dao.state="2"; dao.fail=true;
        result=controller.order_state(new CommandMap(),request,response); assertEquals("FAILED",result.getModel().get("processingResult")); assertEquals(500,status.get()); assertEquals("2",dao.state);
    }
}
