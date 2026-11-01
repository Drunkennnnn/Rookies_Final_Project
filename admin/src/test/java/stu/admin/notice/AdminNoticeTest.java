package stu.admin.notice;

import static org.junit.Assert.*;
import java.io.InputStream;
import java.lang.reflect.*;
import java.util.*;
import javax.servlet.http.*;
import org.junit.Before;
import org.junit.Test;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.session.Configuration;
import stu.board.notice.*;
import stu.common.common.CommandMap;

/** In-memory DAO boundary tests, including the intentionally missing authorization. */
public class AdminNoticeTest {
    private AdminNoticeController controller;
    private Map<String,Object> row, session;
    private NoticeServiceImpl service;
    private final HttpServletRequest request = (HttpServletRequest) Proxy.newProxyInstance(
        getClass().getClassLoader(), new Class<?>[]{HttpServletRequest.class}, (p,m,a) -> {
            if (!m.getName().equals("getSession")) throw new AssertionError(m.getName());
            if (session == null) return null;
            return Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{HttpSession.class},
                (sp,sm,sa) -> {
                    if (sm.getName().equals("getAttribute")) return session.get(sa[0]);
                    throw new AssertionError("Session must remain unchanged: " + sm.getName());
                });
        });

    private static void inject(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name); f.setAccessible(true); f.set(target,value);
    }
    @Before public void setup() throws Exception {
        session = new HashMap<String,Object>();
        session.put("ADMIN_SESSION_NO", 91); session.put("ADMIN_SESSION_ROLE", "ADMIN");
        session.put("SESSION_NO", 14); session.put("SESSION_NAME", "customer");
        NoticeDAO dao = new NoticeDAO() {
            public Map<String,Object> selectNoticeDetail(Map<String,Object> p) { return row; }
            public List<Map<String,Object>> selectNoticeList(Map<String,Object> p) {
                return row == null ? Collections.emptyList() : Collections.singletonList(row);
            }
            public void updateNotice(Map<String,Object> p) {
                row.put("NOTICE_TITLE", p.get("NOTICE_TITLE")); row.put("NOTICE_CONTENT", p.get("NOTICE_CONTENT"));
            }
            public void deleteNotice(Map<String,Object> p) { row = null; }
        };
        service = new NoticeServiceImpl(); inject(service,"noticeDAO",dao);
        controller = new AdminNoticeController(); inject(controller,"noticeService",service);
        inject(controller,"adminNoticeDAO",new AdminNoticeDAO() {
            public void insertNotice(Map<String,Object> p) {
                row = new HashMap<String,Object>(p); row.put("NOTICE_NO", "101"); row.put("TOTAL_COUNT", 1);
            }
        });
    }
    private CommandMap params() {
        CommandMap p = new CommandMap(); p.put("NOTICE_TITLE", "notice");
        p.put("NOTICE_CONTENT", "content"); p.put("NOTICE_NO", "101"); return p;
    }
    @Test public void authorUsesAdminSessionWithoutCustomerIdentity() throws Exception {
        CommandMap p=params(); p.put("MEMBER_NO",999); p.put("ADMIN_NO",999);
        assertEquals("redirect:/notice/openNoticeList.do",controller.insertNotice(p,request).getViewName());
        assertEquals(91,row.get("ADMIN_NO")); assertNull(row.get("MEMBER_NO"));
        assertEquals(14,session.get("SESSION_NO")); assertEquals("customer",session.get("SESSION_NAME"));
    }
    @Test public void adminWriteIsVisibleThroughExistingReadService() throws Exception {
        controller.insertNotice(params(),request);
        assertEquals("notice",service.selectNoticeList(params().getMap()).get(0).get("NOTICE_TITLE"));
        assertEquals(row, service.selectNoticeDetail(params().getMap()).get("map"));
    }
    @Test public void updateRedirectAndDeleteReuseExistingService() throws Exception {
        controller.insertNotice(params(),request);
        CommandMap p=params(); p.put("NOTICE_TITLE","changed"); p.put("ADMIN_NO",999);
        assertEquals("/board/noticeUpdate",controller.openNoticeUpdate(p).getViewName());
        assertEquals("101",controller.updateNotice(p,request).getModel().get("NOTICE_NO"));
        assertEquals("changed", row.get("NOTICE_TITLE")); assertEquals(91,row.get("ADMIN_NO"));
        assertEquals("redirect:/notice/openNoticeList.do",controller.deleteNotice(p).getViewName());
        assertTrue(service.selectNoticeList(p.getMap()).isEmpty());
    }
    @Test public void existingUnauthenticatedMutationRemainsObservable() throws Exception {
        session=null; controller.insertNotice(params(),request);
        assertNull(row.get("ADMIN_NO")); assertNull(row.get("MEMBER_NO"));
        controller.updateNotice(params(),request); controller.deleteNotice(params()); assertNull(row);
    }
    @Test public void mapperSeparatesIdentityDomainsAndBindsNullableAdminAsNumber() throws Exception {
        Configuration c=new Configuration();
        try (InputStream in=getClass().getResourceAsStream("/mapper/admin/AdminNotice_SQL.xml")) {
            assertNotNull(in); new XMLMapperBuilder(in,c,"adminNotice",c.getSqlFragments()).parse();
        }
        BoundSql sql=c.getMappedStatement("adminNotice.insertNotice").getBoundSql(params().getMap());
        String text=sql.getSql().replaceAll("\\s+"," ");
        assertTrue(text.contains("MEMBER_NO, ADMIN_NO")); assertTrue(text.contains("SYSDATE, NULL,"));
        assertEquals("ADMIN_NO",sql.getParameterMappings().get(3).getProperty());
        assertEquals(org.apache.ibatis.type.JdbcType.NUMERIC,sql.getParameterMappings().get(3).getJdbcType());
        assertTrue(c.hasStatement("adminNotice.insertNotice!selectKey"));
    }
}
