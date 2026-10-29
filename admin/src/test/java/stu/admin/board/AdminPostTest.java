package stu.admin.board;

import static org.junit.Assert.*;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.*;
import javax.servlet.http.HttpSession;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.session.Configuration;
import org.junit.Before;
import org.junit.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

/** No real posts are deleted: service/controller doubles and actual MyBatis statement parsing. */
public class AdminPostTest {
    private AdminPostService service;
    private FakeDAO dao;
    private AdminPostController controller;

    private static void inject(Object target, String field, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(field);
        f.setAccessible(true); f.set(target, value);
    }
    @Before public void setup() throws Exception {
        dao = new FakeDAO(); service = new AdminPostService();
        inject(service, "dao", dao);
        controller = new AdminPostController(); inject(controller, "service", service);
    }
    private HttpSession session(final boolean admin) {
        return (HttpSession) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{HttpSession.class},
            (proxy, method, args) -> "getAttribute".equals(method.getName()) && admin
                && "ADMIN_SESSION_NO".equals(args[0]) ? 7 : null);
    }
    @Test public void mapperAllKindsAndSearchBindings() throws Exception {
        Configuration config = new Configuration();
        String resource = "mapper/admin/AdminPost_SQL.xml";
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertNotNull(input);
            new XMLMapperBuilder(input, config, resource, config.getSqlFragments()).parse();
        }
        for (org.apache.ibatis.mapping.ResultMapping mapping : config.getResultMap("adminPost.postDetail").getResultMappings()) {
            assertTrue(mapping.getTypeHandler() instanceof org.apache.ibatis.type.StringTypeHandler);
        }
        String[] tables = {"REVIEW", "GOODS_QNA", "QNA", "NOTICE", "NOTICE", "EVENT"};
        int i = 0;
        for (AdminPostKind kind : AdminPostKind.values()) {
            Map<String,Object> p = new HashMap<String,Object>();
            p.put("kind", kind.name()); p.put("postNo", 91L);
            p.put("keyword", "one' OR 1=1 --"); p.put("start", 21); p.put("end", 40);
            for (String operation : new String[]{"count", "list", "detail", "delete"}) {
                BoundSql bound = config.getMappedStatement("adminPost." + operation).getBoundSql(p);
                String sql = bound.getSql().replaceAll("\\s+", " ");
                assertTrue(sql, sql.contains("FROM " + tables[i] + " WHERE"));
                assertFalse(sql.contains(p.get("keyword").toString()));
                if (operation.equals("delete")) {
                    assertTrue(sql.startsWith("DELETE FROM "));
                    assertTrue(sql.contains(" = ?"));
                    assertEquals(1, bound.getParameterMappings().size());
                }
                if (kind == AdminPostKind.FAQ) assertTrue(sql.contains("NOTICE_GUBUN = '1'"));
                if (kind == AdminPostKind.NOTICE) assertTrue(sql.contains("NOTICE_GUBUN = '0'"));
            }
            p.put("keyword", "");
            assertFalse(config.getMappedStatement("adminPost.count").getBoundSql(p).getSql().contains("LIKE"));
            i++;
        }
    }
    @Test public void pageClampsAfterLastRowDeletionAndEmptyList() {
        dao.total = 40;
        Map<String,Object> model = service.list(AdminPostKind.FAQ, "검색", 99);
        assertEquals(2, model.get("page"));
        assertEquals(21, dao.params.get("start")); assertEquals(40, dao.params.get("end"));
        assertEquals("FAQ", dao.params.get("kind")); assertEquals("검색", dao.params.get("keyword"));
        dao.total = 0;
        model = service.list(AdminPostKind.REVIEW, null, -1);
        assertEquals(1, model.get("page")); assertEquals(1, model.get("pages"));
        assertEquals("", model.get("keyword"));
    }
    @Test public void oneDeleteAndRepeatedMissingDeleteHaveDifferentMessages() {
        RedirectAttributesModelMap redirect = new RedirectAttributesModelMap();
        assertEquals("redirect:/adminPosts.do", controller.delete(AdminPostKind.REVIEW, 91, "검색", 3,
            session(true), redirect).getViewName());
        assertEquals("글을 삭제했습니다.", redirect.getFlashAttributes().get("message"));
        assertEquals("검색", redirect.get("keyword")); assertEquals("3", redirect.get("page"));
        assertEquals(91L, dao.params.get("postNo")); assertEquals(1, dao.deletes);
        dao.affected = 0;
        redirect = new RedirectAttributesModelMap();
        controller.delete(AdminPostKind.REVIEW, 91, "", 1, session(true), redirect);
        assertEquals("이미 삭제되었거나 존재하지 않는 글입니다.", redirect.getFlashAttributes().get("message"));
    }
    @Test public void anonymousCannotReadOrDelete() throws Exception {
        assertEquals("redirect:/adminLoginForm.do", controller.list(AdminPostKind.QNA, "", 1, 1L,
            session(false)).getViewName());
        assertEquals("redirect:/adminLoginForm.do", controller.delete(AdminPostKind.QNA, 1, "", 1,
            session(false), new RedirectAttributesModelMap()).getViewName());
        assertEquals(0, dao.reads); assertEquals(0, dao.deletes);
    }
    @Test public void detailReturnsTextAndMissingDetailIsVisible() throws Exception {
        dao.post = new HashMap<String,Object>();
        dao.post.put("POST_CONTENT", "본문");
        dao.post.put("POST_ANSWER", "답변");
        assertEquals("본문", service.detail(AdminPostKind.QNA, 1).get("POST_CONTENT"));
        assertEquals("답변", dao.post.get("POST_ANSWER"));
        dao.post = null;
        ModelAndView mv = controller.list(AdminPostKind.QNA, "", 1, 1L, session(true));
        assertEquals(true, mv.getModel().get("detailRequested"));
        assertNull(mv.getModel().get("selectedPost"));
    }
    @Test public void invalidNumberDoesNotReachDaoAndDatabaseFailureDoesNotReportSuccess() {
        controller.delete(AdminPostKind.REVIEW, 0, "", 1, session(true), new RedirectAttributesModelMap());
        assertEquals(0, dao.deletes);
        dao.fail = true;
        RedirectAttributesModelMap redirect = new RedirectAttributesModelMap();
        try { controller.delete(AdminPostKind.EVENT, 1, "", 1, session(true), redirect); fail(); }
        catch (IllegalStateException expected) { assertTrue(redirect.getFlashAttributes().isEmpty()); }
    }
    @Test public void unavailableTableShowsFailureAndAllowsChangingBoard() throws Exception {
        dao.unavailable = true;
        ModelAndView mv = controller.list(AdminPostKind.EVENT, "find", 1, null, session(true));
        assertNotNull(mv.getModel().get("loadError"));
        assertEquals("find", mv.getModel().get("keyword"));
        assertEquals(6, ((AdminPostKind[]) mv.getModel().get("kinds")).length);
        RedirectAttributesModelMap redirect = new RedirectAttributesModelMap();
        controller.delete(AdminPostKind.EVENT, 1, "", 1, session(true), redirect);
        assertEquals("글을 삭제하지 못했습니다. 다시 시도해 주세요.", redirect.getFlashAttributes().get("message"));
    }
    private static class FakeDAO extends AdminPostDAO {
        int total, reads, deletes, affected = 1;
        boolean fail, unavailable;
        Map<String,Object> params, post;
        @Override public int count(Map<String,Object> p) {
            reads++;
            if (unavailable) throw new DataAccessResourceFailureException("synthetic unavailable table");
            return total;
        }
        @Override public List<Map<String,Object>> list(Map<String,Object> p) {
            reads++; params = new HashMap<String,Object>(p); return Collections.emptyList();
        }
        @Override public Map<String,Object> detail(Map<String,Object> p) { reads++; return post; }
        @Override public int delete(Map<String,Object> p) {
            deletes++; params = new HashMap<String,Object>(p);
            if (unavailable) throw new DataAccessResourceFailureException("synthetic unavailable table");
            if (fail) throw new IllegalStateException("synthetic database failure");
            return affected;
        }
    }
}
