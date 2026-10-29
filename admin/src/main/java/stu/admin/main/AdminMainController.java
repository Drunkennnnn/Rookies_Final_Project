package stu.admin.main;

import stu.common.login.LoginRequired;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.List;
import java.util.Map;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.apache.log4j.Logger;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.view.RedirectView;

import stu.common.common.CommandMap;

@LoginRequired(LoginRequired.Identity.ADMIN)
@Controller
public class AdminMainController {
    @Resource(name="claimService") private stu.claims.ClaimService claimService;

	
	Logger log = Logger.getLogger(this.getClass());
	
	@Resource(name="adminMainService")
	private AdminMainService adminMainService;
	
	/* mvc:annotation-driven을 선언하면 HandlerMethodArgumentResolver가 Map형식일때 동작을 못함 해서
	 * 기본 Map형식이 아닌 map을 가지는 클래스를 만들어 사용 commandMap */
	// adminMain
	@RequestMapping(value="/adminMain.do", method = RequestMethod.GET)
	public ModelAndView adminView(CommandMap commandMap) throws Exception {
		
		ModelAndView mv = new ModelAndView("admin/adminMain");
		
		List<Map<String,Object>> dashList = adminMainService.dashBoard(commandMap);
		mv.addObject("dashList", dashList);
			
		return mv;
	}
	
	// 주문.배송에 STATE별 리스트
	@RequestMapping(value="/order_admin_a.do")
	public ModelAndView order_admin_a(CommandMap commandMap,HttpServletRequest request) throws Exception {
		
		ModelAndView mv = new ModelAndView("admin/order_admin_a");
		
        String filter = request.getParameter("os");
        if (filter == null) filter = request.getParameter("order_state");
        if (filter == null || !filter.matches("0|1|2|3|4|5|96|97|98|99")) filter = "0";
        commandMap.put("order_state", filter);
        mv.addObject("order_state", filter);
        mv.addObject("order_a", adminMainService.order_admin_a(commandMap));
        return mv;
    }

    // Existing POST parameters and HTML response are preserved.
    @RequestMapping(value="/order_admin_a.do", method = RequestMethod.POST)
    public ModelAndView order_state(CommandMap commandMap, HttpServletRequest request,
            HttpServletResponse response) throws Exception {
        commandMap.put("order_no", request.getParameter("order_no"));
        commandMap.put("order_state", request.getParameter("order_state"));
        commandMap.put("order_express", request.getParameter("express"));
        OrderProcessingResult result;
        try {
            result = adminMainService.processOrder(commandMap);
        } catch (RuntimeException ex) {
            result = OrderProcessingResult.FAILED;
        }
        if (result == OrderProcessingResult.INVALID_INPUT) response.setStatus(400);
        else if (result == OrderProcessingResult.NOT_FOUND) response.setStatus(404);
        else if (result == OrderProcessingResult.CONFLICT) response.setStatus(409);
        else if (result == OrderProcessingResult.FAILED) response.setStatus(500);
        ModelAndView mv;
        try {
            mv = order_admin_a(commandMap, request);
        } catch (Exception ex) {
            response.setStatus(500);
            result = OrderProcessingResult.FAILED;
            mv = new ModelAndView("admin/order_admin_a");
            mv.addObject("order_state", "0");
            mv.addObject("order_a", java.util.Collections.emptyList());
        }
        mv.addObject("processingResult", result.name());
        mv.addObject("processingMessage", result.getMessage());
        return mv;
    }

	@RequestMapping(value = "/order_detail.do")
	// Deliberate training weakness: login is checked, administrator role is not.
	@LoginRequired(LoginRequired.Identity.SIGNED_IN)
	public ModelAndView order_detail(CommandMap commandMap, HttpServletRequest request) throws Exception {

		ModelAndView mv = new ModelAndView("admin/order_detail");

        String order_no = request.getParameter("order_no");
        if (!OrderProcessingService.validOrderNo(order_no)) {
            mv.addObject("processingMessage", "올바른 주문번호를 입력해 주세요.");
            return mv;
        }
        commandMap.put("order_no", order_no);

		List<Map<String, Object>> order_detail = adminMainService.order_detail(commandMap);
        if (order_detail.isEmpty()) {
            mv.addObject("processingMessage", "주문을 찾을 수 없습니다.");
            return mv;
        }

		List<Map<String, Object>> order_detail_sub = adminMainService.order_detail_sub(commandMap);


		mv.addObject("order_detail", order_detail);
		mv.addObject("order_detail_sub", order_detail_sub);
        // The customer order is readable even when the optional claim store is unavailable.
        // Do not fabricate claim quantities or let an unavailable store look like no history.
        try {
            List<Map<String,Object>> lines = claimService.lines(commandMap.getMap());
            List<Map<String,Object>> history = claimService.history(commandMap.getMap());
            mv.addObject("claimLines", lines);
            mv.addObject("claimHistory", history);
        } catch (org.springframework.dao.DataAccessException ex) {
            mv.addObject("claimDataUnavailable", true);
            mv.addObject("claimWarning", "주문 정보는 조회했지만 교환·환불 수량과 이력을 불러오지 못했습니다. 반영 내역을 확인한 뒤 다시 조회해 주세요.");
        }

		return mv;
	}
	
	//어드민 AS요청 LIST
	@RequestMapping(value="/as_admin.do")
	public ModelAndView as_admin_list(CommandMap commandMap, HttpServletRequest request) throws Exception {
		
		ModelAndView mv = new ModelAndView("admin/as_admin");
		
		String as_state = request.getParameter("as");
		if (as_state == null || as_state.isEmpty()) as_state = "1";

		commandMap.put("as_state", as_state);
		
		List<Map<String,Object>> as_admin_list = adminMainService.as_admin_list(commandMap);
		mv.addObject("claimSchemaUnavailable", Boolean.TRUE.equals(commandMap.get("claimSchemaUnavailable")));
		System.out.println("as_state:"+as_state);
		
		if (as_admin_list.isEmpty()) {
			mv.addObject("as_admin_list", as_admin_list);
			mv.addObject("as_state", as_state);
		}else {
			mv.addObject("as_admin_list", as_admin_list);
			mv.addObject("as_state", as_state);
		}
		System.out.println("mv:"+mv);
		return mv;
	}
	
	// AS페이지 - 주문취소
	@RequestMapping(value="/as_cancle.do")
	public ModelAndView as_cancle(CommandMap commandMap,HttpServletRequest request, HttpServletResponse response) throws Exception {
        return claimResult(commandMap, request, response, "REJECT".equals(commandMap.get("claim_action")) ? "REJECT" : "CANCEL");
	}

	// AS페이지 - AS확인&요청처리
	@RequestMapping(value="/as_ok.do")
	public ModelAndView as_ok(CommandMap commandMap,HttpServletRequest request, HttpServletResponse response) throws Exception {
        if ("1".equals(request.getParameter("as_state"))) return claimResult(commandMap, request, response, "CONFIRM");
        // Processing must be explicitly confirmed on the form; navigation never writes.
        ModelAndView mv = new ModelAndView("redirect:/asChangeForm.do");
        mv.addObject("as_no", request.getParameter("as_no"));
        return mv;
	}
	
	// AS페이지 - 교환처리 폼
	@RequestMapping(value="/asChangeForm.do")
	public ModelAndView asChangeForm(CommandMap commandMap,HttpServletRequest request) throws Exception {
		
		ModelAndView mv = new ModelAndView("admin/asChangeForm");

		String as_no = request.getParameter("as_no");
		System.out.println("as_no"+as_no);
		//상품회수후 AS_list에서 정보 가져옴  전부* 
		//주문디테일번호로 교환 요청한 상품에대한정보  goods_no, 속성번호,가격,색상,사이즈,수량
		// 조회만 수행. 상세 반품 상태 변경은 실제 교환 상세 생성 서비스에서 수행한다.
		//goods_no로 goods_attribute 정보 가져옴
		//asChangForm.jsp에 뿌림
		commandMap.put("as_no", as_no);
		List<Map<String,Object>> as_change_form_a = adminMainService.change_form_a(commandMap);
		System.out.println("as_change_form_a :"+as_change_form_a);
		
		if (as_change_form_a.isEmpty()) {
            mv.addObject("processingMessage", "교환 요청을 찾을 수 없습니다.");
            return mv;
        }

		Map<String,Object> claim = as_change_form_a.get(0);
        commandMap.put("order_no", claim.get("ORDER_NO"));
        mv.addObject("as_change_form_a", as_change_form_a);
        // Only exchanges need a replacement SKU. Refunds and repair requests must
        // not depend on the product option lookup succeeding.
        try {
            if ("1".equals(String.valueOf(claim.get("AS_GUBUN")))) {
                if (claim.get("GOODS_NO") == null) {
                    mv.addObject("processingMessage", "교환할 상품 정보를 확인해 주세요.");
                    return mv;
                }
                commandMap.put("goods_no", claim.get("GOODS_NO"));
                mv.addObject("as_change_form_b", adminMainService.change_form_b(commandMap));
            }
            List<Map<String,Object>> history = claimService.history(commandMap.getMap());
            Map<String,Object> preview = claimService.preview(commandMap.getMap());
            mv.addObject("claimHistory", history);
            mv.addObject("claimPreview", preview);
            mv.addObject("processKey", java.util.UUID.randomUUID().toString());
        } catch (IllegalArgumentException ex) {
            mv.addObject("processingMessage", ex.getMessage());
        } catch (org.springframework.dao.DataAccessException ex) {
            mv.addObject("processingMessage", "처리에 필요한 수량·금액·이력을 불러오지 못했습니다. 확인 후 다시 조회해 주세요. 이번 조회로 처리된 내역은 없습니다.");
        }
	
		return mv;
	}
	
	// AS페이지 - 교환처리
	@RequestMapping(value="/asChange_ok.do")
	public ModelAndView asChange_ok(CommandMap commandMap,HttpServletRequest request, HttpServletResponse response) throws Exception {
        return claimResult(commandMap, request, response, "EXCHANGE");
	}
	
	// AS페이지 - 환불처리 
	@RequestMapping(value="/cashback_ok.do")
	public ModelAndView cashback_ok(CommandMap commandMap,HttpServletRequest request, HttpServletResponse response) throws Exception {
        return claimResult(commandMap, request, response, "REFUND");
	}
	
	// AS페이지 - AS처리 
	@RequestMapping(value="/coolAs_ok.do")
	public ModelAndView coolAs_ok(CommandMap commandMap,HttpServletRequest request, HttpServletResponse response) throws Exception {
        return claimResult(commandMap, request, response, "AS");
	}
	 
	//회원 목록
	@RequestMapping(value="/member_admin.do")
	@LoginRequired(LoginRequired.Identity.SIGNED_IN)
	public ModelAndView member_admin(CommandMap commandMap) throws Exception {
		
		ModelAndView mv = new ModelAndView("admin/member_admin");
		
		List<Map<String, Object>> member_admin_list = adminMainService.selectMemberList(commandMap.getMap());
		
		mv.addObject("member_admin_list", member_admin_list);
		
		System.out.println("멤버리스트"+member_admin_list);
		
		return mv;
	}
	
	//회원 목록 페이징
	@RequestMapping(value="/member_admin_list.do")
	@LoginRequired(LoginRequired.Identity.SIGNED_IN)
	public ModelAndView member_admin_list(CommandMap commandMap) throws Exception {
		
		ModelAndView mv = new ModelAndView("jsonView");
		
		List<Map<String, Object>> member_admin_list = adminMainService.selectMemberList(commandMap.getMap());
		
		mv.addObject("member_admin_list", member_admin_list);
		
		if(member_admin_list.size()>0) {
			mv.addObject("TOTAL", member_admin_list.get(0).get("TOTAL_COUNT"));
		}else {
			mv.addObject("TOTAL", 0);
		}
		
		return mv;
	}
	  

    private ModelAndView claimResult(CommandMap map, HttpServletRequest request, HttpServletResponse response, String action) throws Exception {
        ModelAndView mv = new ModelAndView("admin/as_admin");
        Object admin = request.getSession(false) == null ? null : request.getSession(false).getAttribute("ADMIN_SESSION_NO");
        try { mv.addObject("processingMessage", claimService.process(map.getMap(), action, admin)); }
        catch (IllegalArgumentException ex) { response.setStatus(409); mv.addObject("processingMessage", ex.getMessage()); }
        catch (RuntimeException ex) { response.setStatus(500); mv.addObject("processingMessage", "요청 처리에 실패했습니다. 최신 처리 이력을 다시 확인해 주세요."); }
        map.put("as_state", "2");
        mv.addObject("as_state", "2");
        try {
            mv.addObject("as_admin_list", adminMainService.as_admin_list(map));
        } catch (Exception ex) {
            response.setStatus(500);
            mv.addObject("as_admin_list", java.util.Collections.emptyList());
            mv.addObject("processingMessage", "처리 목록을 불러오지 못했습니다. 반영 여부를 확인한 뒤 다시 조회해 주세요.");
        }
        return mv;
    }
}








