package stu.admin.comment;

import static org.junit.Assert.*;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.io.InputStream;
import java.util.*;
import javax.servlet.http.*;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.Before;
import org.junit.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.web.servlet.ModelAndView;

public class AdminCommentTest {
    private AdminCommentController controller;
    private FakeDao dao;
    private Map<String,String> params;
    private int status;
    private boolean loggedIn;

    @Before public void setup() throws Exception {
        controller = new AdminCommentController();
        dao = new FakeDao();
        Field field = AdminCommentController.class.getDeclaredField("dao");
        field.setAccessible(true); field.set(controller, dao);
        params = new HashMap<String,String>();
        params.put("target_type", "ORDER"); params.put("target_no", "42");
        params.put("action", "create"); params.put("content", "처리 확인");
        loggedIn = true; status = 200;
    }
    private ModelAndView call(boolean write) {
        HttpSession session = (HttpSession) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{HttpSession.class}, (p,m,a) -> {
            if ("getAttribute".equals(m.getName())) return "ADMIN_SESSION_NO".equals(a[0]) ? 7 : "담당자";
            throw new AssertionError(m.getName());
        });
        HttpServletRequest request = (HttpServletRequest) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{HttpServletRequest.class}, (p,m,a) -> {
            if ("getSession".equals(m.getName())) return loggedIn ? session : null;
            if ("getParameter".equals(m.getName())) return params.get(a[0]);
            throw new AssertionError(m.getName());
        });
        HttpServletResponse response = (HttpServletResponse) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{HttpServletResponse.class}, (p,m,a) -> {
            if ("setStatus".equals(m.getName())) { status = (Integer)a[0]; return null; }
            throw new AssertionError(m.getName());
        });
        return write ? controller.save(request,response) : controller.list(request,response);
    }
    @Test public void anonymousReadAndWriteNeverReachStore() {
        loggedIn = false;
        call(false); call(true);
        assertEquals(401,status); assertEquals(0,dao.reads); assertEquals(0,dao.writes);
    }
    @Test public void invalidAndMissingParentsRejectWrite() {
        params.put("target_type", "MEMBER"); call(true);
        assertEquals(400,status); assertEquals(0,dao.reads);
        params.put("target_type", "AS"); dao.exists = false; call(true);
        assertEquals(404,status); assertEquals(0,dao.writes);
    }
    @Test public void createUsesSessionAuthorAndPreservesLabHtml() {
        String html = "<img src=x onerror=\"alert('comment-lab')\">";
        params.put("content",html); params.put("author_no","999");
        assertEquals(true,call(true).getModel().get("ok"));
        assertEquals(7,dao.saved.get("author_no")); assertEquals(html,dao.saved.get("content"));
        assertEquals(1,dao.writes); assertEquals(0,dao.lists);
    }
    @Test public void invalidContentNeverWrites() {
        params.put("content", "  \n "); call(true); assertEquals(400,status);
        params.put("content", String.join("", Collections.nCopies(1001, "a"))); call(true);
        assertEquals(400,status); assertEquals(0,dao.writes);
    }
    @Test public void editsAndDeletesReportMissingOwnedRows() {
        params.put("action", "edit"); params.put("comment_no", "15"); dao.changed = 0;
        call(true); assertEquals(404,status);
        assertEquals("ORDER",dao.saved.get("target_type")); assertEquals("42",dao.saved.get("target_no"));
        params.put("action", "remove"); call(true); assertEquals(404,status);
        assertEquals(2,dao.writes);
    }
    @Test public void readNeverWritesAndFailuresAreNotEmptySuccess() {
        assertNotNull(call(false).getModel().get("comments")); assertEquals(0,dao.writes);
        dao.broken = true;
        assertEquals(false,call(false).getModel().get("ok")); assertEquals(503,status);
    }
    @Test public void mapperParsesAndScopesMutationsToAuthorAndParent() throws Exception {
        Configuration config = new Configuration();
        String resource = "mapper/admin/AdminComment_SQL.xml";
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertNotNull(stream);
            new XMLMapperBuilder(stream, config, resource, config.getSqlFragments()).parse();
        }
        Map<String,Object> values = new HashMap<String,Object>(); values.put("target_type","ORDER");
        assertTrue(config.getMappedStatement("adminComment.target").getBoundSql(values).getSql().contains("ORDER_LIST"));
        values.put("target_type","AS");
        assertTrue(config.getMappedStatement("adminComment.target").getBoundSql(values).getSql().contains("AS_LIST"));
        for (String action : Arrays.asList("edit","remove")) {
            String sql = config.getMappedStatement("adminComment." + action).getBoundSql(values).getSql();
            for (String column : Arrays.asList("AUTHOR_NO=", "TARGET_TYPE=", "TARGET_NO=", "COMMENT_NO="))
                assertTrue(sql, sql.contains(column + "?"));
        }
    }
    private static class FakeDao extends AdminCommentDao {
        boolean exists = true, broken;
        int reads, writes, lists, changed = 1;
        Map<String,Object> saved;
        @Override public boolean targetExists(Map<String,Object> p) { reads++; return exists; }
        @Override public List<Map<String,Object>> list(Map<String,Object> p) {
            lists++;
            if (broken) throw new DataAccessResourceFailureException("synthetic");
            return Collections.emptyList();
        }
        @Override public void create(Map<String,Object> p) { writes++; saved = new HashMap<String,Object>(p); }
        @Override public int edit(Map<String,Object> p) { create(p); return changed; }
        @Override public int remove(Map<String,Object> p) { create(p); return changed; }
    }
}
