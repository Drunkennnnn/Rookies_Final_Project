package stu.admin.main;

import static org.junit.Assert.*;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.*;
import javax.servlet.http.HttpServletRequest;
import org.junit.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;
import stu.admin.goods.AdminGoodsController;
import stu.admin.goods.AdminGoodsDao;
import stu.common.common.CommandMap;

public class AdminBrowserRegressionTest {
    private static void inject(Object target, String name, Object value) throws Exception {
        Field f=target.getClass().getDeclaredField(name); f.setAccessible(true); f.set(target,value);
    }
    private static HttpServletRequest request(final String value) {
        return (HttpServletRequest) Proxy.newProxyInstance(AdminBrowserRegressionTest.class.getClassLoader(),
            new Class<?>[]{HttpServletRequest.class}, (p,m,a)->m.getName().equals("getParameter") ? value : null);
    }
    private static class ClaimDao extends AdminDao {
        int objects; String query; boolean broken;
        @Override public Object selectOne(String id,Object params) {
            if (broken) throw new DataAccessResourceFailureException("metadata unavailable");
            assertEquals("admin.claim_schema_objects",id); return objects;
        }
        @Override public List<Map<String,Object>> selectList(String id,Object params) {
            query=id;
            return Collections.singletonList(Collections.<String,Object>singletonMap("AS_NO",31));
        }
    }
    @Test public void missingSchemaUsesActualLegacyRowsWithoutInventedQuantities() throws Exception {
        ClaimDao dao=new ClaimDao(); CommandMap p=new CommandMap();
        List<Map<String,Object>> rows=dao.as_admin_list(p);
        assertEquals("admin.as_admin_list_legacy",dao.query);
        assertEquals(true,p.get("claimSchemaUnavailable"));
        assertEquals(31,rows.get(0).get("AS_NO"));
        assertFalse(rows.get(0).containsKey("AS_PROCESSED_QTY"));
    }
    @Test public void incompleteSchemaStillUsesLegacyRead() throws Exception {
        ClaimDao dao=new ClaimDao(); dao.objects=7;
        dao.as_admin_list(new CommandMap()); assertEquals("admin.as_admin_list_legacy",dao.query);
    }
    @Test public void completeSchemaKeepsExistingQuery() throws Exception {
        ClaimDao dao=new ClaimDao(); dao.objects=8; CommandMap p=new CommandMap();
        dao.as_admin_list(p); assertEquals("admin.as_admin_list",dao.query);
        assertEquals(false,p.get("claimSchemaUnavailable"));
    }
    @Test(expected=DataAccessResourceFailureException.class)
    public void metadataFailureIsNotReportedAsEmptyHistory() throws Exception {
        ClaimDao dao=new ClaimDao(); dao.broken=true; dao.as_admin_list(new CommandMap());
    }
    @Test public void legacyFlagReachesViewEvenWhenListIsEmpty() throws Exception {
        AdminMainController controller=new AdminMainController();
        inject(controller,"adminMainService",Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class<?>[]{AdminMainService.class}, (p,m,a)->{
                assertEquals("as_admin_list",m.getName());
                ((CommandMap)a[0]).put("claimSchemaUnavailable",true); return Collections.emptyList();
            }));
        ModelAndView view=controller.as_admin_list(new CommandMap(),request(null));
        assertEquals("admin/as_admin",view.getViewName());
        assertEquals(true,view.getModel().get("claimSchemaUnavailable"));
        assertEquals("1",view.getModel().get("as_state"));
    }
    @Test public void productListPaginatesAndKeepsSearchParameter() throws Exception {
        AdminGoodsController controller=new AdminGoodsController();
        inject(controller,"dao",new AdminGoodsDao(){
            @Override public int count(Map<String,Object> p) { return 41; }
            @Override public List<Map<String,Object>> list(Map<String,Object> p) {
                assertEquals(21,p.get("start")); assertEquals(40,p.get("end"));
                assertEquals("2",p.get("keyword"));
                return Collections.singletonList(Collections.<String,Object>singletonMap("TOTAL_COUNT",41));
            }
        });
        ModelAndView view=controller.goodsList(new CommandMap(),request("2"));
        assertEquals("admin/goods_list",view.getViewName()); assertEquals(true,view.getModel().get("hasNext"));
    }
    @Test public void productEditUsesReadOnlyAdminQuery() throws Exception {
        AdminGoodsController controller=new AdminGoodsController();
        inject(controller,"dao",new AdminGoodsDao(){
            @Override public Map<String,Object> edit(Map<String,Object> p) {
                assertEquals("9",String.valueOf(p.get("IDX")));
                return new HashMap<String,Object>(Collections.<String,Object>singletonMap("GOODS_NO",9));
            }
            @Override public List<Map<String,Object>> options(Map<String,Object> p) { return Collections.emptyList(); }
            @Override public List<Map<String,Object>> questions(Map<String,Object> p) { return Collections.emptyList(); }
        });
        CommandMap p=new CommandMap(); p.put("IDX","9");
        ModelAndView view=controller.goodsModifyForm(p,new RedirectAttributesModelMap());
        assertEquals("admin/goods_form",view.getViewName());
        assertEquals(true,view.getModel().get("modify"));
        assertEquals(9,((Map<?,?>)view.getModel().get("form")).get("GOODS_NO"));
    }
    @Test public void missingProductReturnsToAdminList() throws Exception {
        AdminGoodsController controller=new AdminGoodsController();
        inject(controller,"dao",new AdminGoodsDao(){
            @Override public Map<String,Object> edit(Map<String,Object> p) { return null; }
        });
        CommandMap p=new CommandMap(); p.put("IDX","9");
        assertEquals("redirect:/adminGoodsList.do",controller.goodsModifyForm(p,new RedirectAttributesModelMap()).getViewName());
    }
}
