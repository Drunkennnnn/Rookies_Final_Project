package stu.admin.main;

import static org.junit.Assert.*;
import java.lang.reflect.Proxy;
import java.util.*;
import javax.servlet.http.HttpServletRequest;
import org.junit.Before;
import org.junit.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.web.servlet.ModelAndView;
import stu.claims.ClaimService;
import stu.common.common.CommandMap;

/** Admin-only boundary tests. Customer code and the database are not modified. */
public class AdminReadCompatibilityTest {
    private AdminMainController controller;
    private FakeClaims claims;
    private Map<String,Object> claim;
    private boolean missingOrder, brokenOptions;
    private int optionReads;

    @Before public void setup() throws Exception {
        controller = new AdminMainController();
        claims = new FakeClaims();
        claim = new HashMap<String,Object>();
        claim.put("ORDER_NO", 42); claim.put("GOODS_NO", 9);
        claim.put("AS_GUBUN", 1); claim.put("AS_REQUEST_QTY", null);
        claim.put("AS_PROCESSED_QTY", 0);
        AdminMainService service = (AdminMainService) Proxy.newProxyInstance(
            getClass().getClassLoader(), new Class<?>[]{AdminMainService.class}, (proxy, method, args) -> {
                switch (method.getName()) {
                    case "order_detail": return missingOrder ? Collections.emptyList()
                        : Collections.singletonList(Collections.<String,Object>singletonMap("ORDER_NO",42));
                    case "order_detail_sub": return Collections.singletonList(Collections.<String,Object>singletonMap("ORDER_DETAIL_AMOUNT",3));
                    case "change_form_a": return Collections.singletonList(claim);
                    case "change_form_b":
                        optionReads++;
                        if (brokenOptions) throw new DataAccessResourceFailureException("synthetic option store failure");
                        return Collections.singletonList(Collections.<String,Object>singletonMap("GOODS_ATT_NO",9));
                    default: throw new AssertionError("Unexpected admin write or query: " + method.getName());
                }
            });
        OrderProcessingTest.inject(controller, "adminMainService", service);
        OrderProcessingTest.inject(controller, "claimService", claims);
    }

    private class FakeClaims extends ClaimService {
        boolean brokenLines, brokenHistory, conflict;
        int reads, previews;
        @Override public List<Map<String,Object>> lines(Map<String,Object> p) {
            reads++;
            if (brokenLines) throw new DataAccessResourceFailureException("synthetic missing claim schema");
            return Collections.singletonList(Collections.<String,Object>singletonMap("ORDER_DETAIL_AMOUNT",3));
        }
        @Override public List<Map<String,Object>> history(Map<String,Object> p) {
            reads++;
            if (brokenHistory) throw new DataAccessResourceFailureException("synthetic missing history");
            return Collections.emptyList();
        }
        @Override public Map<String,Object> preview(Map<String,Object> p) {
            reads++; previews++;
            if (conflict) throw new IllegalArgumentException("Synthetic allocation conflict");
            Map<String,Object> result = new HashMap<String,Object>();
            result.put("QTY",3); result.put("REMAINING",3);
            return result;
        }
        @Override public String process(Map<String,Object> p, String action, Object admin) {
            throw new AssertionError("A read must never process a claim");
        }
    }

    private HttpServletRequest request(String name, String value) {
        return (HttpServletRequest) Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class<?>[]{HttpServletRequest.class}, (proxy, method, args) -> {
                if ("getParameter".equals(method.getName())) return name.equals(args[0]) ? value : null;
                throw new AssertionError("Unexpected request operation: " + method.getName());
            });
    }

    private ModelAndView detail(String id) throws Exception {
        return controller.order_detail(new CommandMap(), request("order_no", id));
    }
    private ModelAndView form() throws Exception {
        return controller.asChangeForm(new CommandMap(), request("as_no", "31"));
    }

    @Test public void missingClaimStoreDoesNotHideCustomerOrder() throws Exception {
        claims.brokenLines = true;
        ModelAndView view = detail("42");
        assertEquals("admin/order_detail",view.getViewName());
        assertNotNull(view.getModel().get("order_detail"));
        assertNotNull(view.getModel().get("order_detail_sub"));
        assertEquals(true,view.getModel().get("claimDataUnavailable"));
        assertFalse(view.getModel().containsKey("claimLines"));
        assertNotNull(view.getModel().get("claimWarning"));
    }
    @Test public void partialClaimReadIsNotPresentedAsVerified() throws Exception {
        claims.brokenHistory = true;
        ModelAndView view = detail("42");
        assertEquals(true,view.getModel().get("claimDataUnavailable"));
        assertFalse(view.getModel().containsKey("claimLines"));
        assertFalse(view.getModel().containsKey("claimHistory"));
    }
    @Test public void missingOrderSkipsAllClaimReads() throws Exception {
        missingOrder = true;
        assertNotNull(detail("42").getModel().get("processingMessage"));
        assertEquals(0,claims.reads);
    }
    @Test public void invalidOrderSkipsAllClaimReads() throws Exception {
        assertNotNull(detail(null).getModel().get("processingMessage"));
        assertEquals(0,claims.reads);
    }
    @Test public void refundPreviewDoesNotDependOnExchangeOptions() throws Exception {
        claim.put("AS_GUBUN",2); claim.remove("GOODS_NO"); brokenOptions = true;
        ModelAndView view = form();
        assertEquals(0,optionReads);
        assertNotNull(view.getModel().get("claimPreview"));
        assertNotNull(view.getModel().get("processKey"));
    }
    @Test public void repairPreviewDoesNotDependOnExchangeOptions() throws Exception {
        claim.put("AS_GUBUN",3); brokenOptions = true;
        assertNotNull(form().getModel().get("claimPreview"));
        assertEquals(0,optionReads);
    }
    @Test public void exchangeStillLoadsReplacementOptions() throws Exception {
        ModelAndView view = form();
        assertEquals(1,optionReads);
        assertNotNull(view.getModel().get("as_change_form_b"));
        assertNotNull(view.getModel().get("claimPreview"));
    }
    @Test public void failedHistoryDoesNotOfferAnUnverifiedProcessingForm() throws Exception {
        claims.brokenHistory = true;
        ModelAndView view = form();
        assertNotNull(view.getModel().get("as_change_form_a"));
        assertNotNull(view.getModel().get("processingMessage"));
        assertFalse(view.getModel().containsKey("claimPreview"));
        assertFalse(view.getModel().containsKey("processKey"));
        assertEquals(0,claims.previews);
    }
    @Test public void allocationConflictDoesNotCreateProcessingToken() throws Exception {
        claims.conflict = true;
        ModelAndView view = form();
        assertNotNull(view.getModel().get("processingMessage"));
        assertFalse(view.getModel().containsKey("claimPreview"));
        assertFalse(view.getModel().containsKey("processKey"));
    }
    @Test public void missingExchangeProductDoesNotProduceNullPointerFailure() throws Exception {
        claim.remove("GOODS_NO");
        ModelAndView view = form();
        assertNotNull(view.getModel().get("processingMessage"));
        assertFalse(view.getModel().containsKey("claimPreview"));
        assertEquals(0,optionReads); assertEquals(0,claims.reads);
    }
}
