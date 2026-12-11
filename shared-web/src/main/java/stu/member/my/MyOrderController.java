package stu.member.my;

import stu.common.login.LoginRequired;

import java.util.List;
import java.util.Map;

import javax.annotation.Resource;
import javax.servlet.ServletRequest;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

import org.apache.log4j.Logger;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.SessionAttributes;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import stu.common.common.CommandMap;
import stu.common.auth.AccessCheck;
import stu.admin.main.*;

@LoginRequired(LoginRequired.Identity.CUSTOMER)
@Controller
public class MyOrderController {
    @Resource(name="claimService") private stu.claims.ClaimService claimService;


Logger log = Logger.getLogger(this.getClass());
	
	@Resource(name="myOrderService")
	private MyOrderService myOrderService;
	
	@Resource(name="adminMainService")
	private AdminMainService adminMainService;
	
	/* mvc:annotation-driven을 선언하면 HandlerMethodArgumentResolver가 Map형식일때 동작을 못함 해서
	 * 기본 Map형식이 아닌 map을 가지는 클래스를 만들어 사용 commandMap */
	// 마이페이지 - 주문리스트
	@RequestMapping(value="/myOrderList.do")
	public ModelAndView myOrderList(CommandMap commandMap, HttpServletRequest request) throws Exception {
		
		ModelAndView mv = new ModelAndView("/my/myOrderList");
		
		Object MEMBER_NO = ""; 
		//세션값 가져오기 
		HttpSession session = request.getSession(); 
		MEMBER_NO = (Object)session.getAttribute("SESSION_NO"); 
		commandMap.remove("MEMBER_NO"); 
		// 기존 회원번호 데이터 삭제 
		commandMap.put("member_no", MEMBER_NO); 
		// 세션 값으로 적용
		
		List<Map<String,Object>> my_order = myOrderService.myOrderList(commandMap);
		mv.addObject("my_order", my_order);
			
		return mv;
	}
	
	// 마이페이지 - 수취확인
	@RequestMapping(value="/order_ok.do", method=RequestMethod.POST)
	public ModelAndView order_ok(CommandMap commandMap, HttpServletRequest request,
			RedirectAttributes redirectAttributes) throws Exception {
		commandMap.put("order_no", request.getParameter("order_no"));
		myOrderService.order_ok(commandMap);
		redirectAttributes.addFlashAttribute("processingMessage", commandMap.get("processingMessage"));
		return new ModelAndView("redirect:/myOrderList.do");
	}
	
	// [IN 조치] 요청한 주문번호가 로그인 회원 본인의 주문인지 확인 (본인 주문 목록에 있는지)
	private boolean ownsOrder(HttpServletRequest request, Object orderNo) throws Exception {
		Object sessionNo = AccessCheck.sessionMemberNo(request);
		if (sessionNo == null) return false;
		CommandMap mine = new CommandMap();
		mine.put("member_no", sessionNo);
		return AccessCheck.containsValue(myOrderService.myOrderList(mine), "ORDER_NO", orderNo);
	}

	// 마이페이지 - 주문취소
	@RequestMapping(value="/order_cancle.do")
	public ModelAndView order_cancle(CommandMap commandMap,HttpServletRequest request, javax.servlet.http.HttpServletResponse response) throws Exception {
		
		ModelAndView mv = new ModelAndView("my/myOrderList");
		
		/* 추가작업 - 주문 취소시 state에 입금전이라면 Order_list에 주문만 취소 시킴 */
		
		String member_no = ""; String order_no = "";
  
		// [IN 조치] 회원번호는 요청 값(mem_no) 대신 로그인 세션 값 사용, 본인 주문이 아니면 403
		if (request.getParameter("order_no") != null) {
			order_no = request.getParameter("order_no");
		}
		if (!ownsOrder(request, order_no)) {
			AccessCheck.forbid(response);
			return null;
		}
		member_no = String.valueOf(AccessCheck.sessionMemberNo(request));
		commandMap.put("member_no", member_no);
		commandMap.put("order_no", order_no);
		//System.out.println("member_no : "+member_no+" / "+"order_no : "+order_no);
		System.out.println(commandMap.getMap());

		// Sevice단에서 캔슬 로직 처리
		try {
            myOrderService.order_state_cancle(commandMap);
            mv.addObject("processingMessage", commandMap.get("processingMessage"));
        } catch (Exception ex) {
            mv.addObject("processingMessage", "주문 취소 중 오류가 발생했습니다. 최신 상태를 확인해 주세요.");
        }
		
		//처리후 다시 리스트 불러오기
		List<Map<String, Object>> my_order = myOrderService.myOrderList(commandMap);
		mv.addObject("my_order", my_order);
	
		return mv;
	}
	
	// 마이페이지 - 교환신청폼
	@RequestMapping(value="/order_as_form.do")
	public ModelAndView order_as_form(CommandMap commandMap,HttpServletRequest request, javax.servlet.http.HttpServletResponse response) throws Exception {
		
		ModelAndView mv = new ModelAndView("my/myOrderChangeForm");
		
		String member_no = ""; String order_no = "";
  
		// [IN 조치] 회원번호는 요청 값(mem_no) 대신 로그인 세션 값 사용, 본인 주문이 아니면 403
		if (request.getParameter("order_no") != null) {
			order_no = request.getParameter("order_no");
		}
		if (!ownsOrder(request, order_no)) {
			AccessCheck.forbid(response);
			return null;
		}
		member_no = String.valueOf(AccessCheck.sessionMemberNo(request));
		commandMap.put("member_no", member_no);
		commandMap.put("order_no", order_no);
		System.out.println("member_no : "+member_no+" / "+"order_no : "+order_no);
		
		// order_list에서 order_no를 통해 주문정보를 가져옴 changeForm_a 리스트맵에 담고
		List<Map<String, Object>> changeForm_a = myOrderService.changeForm_a(commandMap);
		mv.addObject("changeForm_a", changeForm_a);
		
		// order_detail에서 order_no를 통해 주문상품 전체를 가져옴 changeForm_b 리스트맵에 담고
		List<Map<String, Object>> changeForm_b = myOrderService.changeForm_b(commandMap);
		mv.addObject("changeForm_b", changeForm_b);
        mv.addObject("claimLines", claimService.lines(commandMap.getMap()));
		System.out.println("changeForm_b :"+changeForm_b);

		return mv;
	}
	
	// AS_LIST 테이블에 입력
	@RequestMapping(value="/order_change.do")
	public ModelAndView order_change(CommandMap commandMap,HttpServletRequest request, javax.servlet.http.HttpServletResponse response) throws Exception {
        ModelAndView mv = new ModelAndView("my/myOrderList");
        try {
            if ("CANCEL".equals(commandMap.get("claim_action")))
                mv.addObject("processingMessage", claimService.process(commandMap.getMap(), "CANCEL", null));
            else { claimService.apply(commandMap.getMap()); mv.addObject("processingMessage", "신청이 저장되었습니다."); }
        }
        catch (IllegalArgumentException ex) { response.setStatus(409); mv.addObject("processingMessage", ex.getMessage()); }
        catch (RuntimeException ex) { response.setStatus(500); mv.addObject("processingMessage", "신청 처리에 실패했습니다. 신청 목록을 다시 확인해 주세요."); }
        commandMap.put("member_no", commandMap.get("chfMember_no"));
        mv.addObject("my_order", myOrderService.myOrderList(commandMap));
        return mv;
	}
	
	// 비밀번호 가져오기
	@RequestMapping(value="/password_f.do", method = RequestMethod.POST)
	@ResponseBody
	public String password_f(CommandMap commandMap,HttpServletRequest request) throws Exception {
		// [IL 조치] 비밀번호(중요 정보)를 응답으로 내보내지 않고, 서버에서 비교한 결과(1/0)만 반환
		// 회원번호는 요청 값(mem_no) 대신 로그인 세션 값 사용
		Object sessionNo = AccessCheck.sessionMemberNo(request);
		String input = request.getParameter("passwd");
		if (sessionNo == null || input == null) return "0";
		commandMap.put("member_no", sessionNo);
		String dbPasswd = myOrderService.pwd_chk(commandMap);
		return (dbPasswd != null && dbPasswd.equals(input)) ? "1" : "0";
	}
	
	// 마이페이지 - 교환.환불.as 리스트
	@RequestMapping(value="/myAsList.do")
	public ModelAndView myAsList(CommandMap commandMap, HttpServletRequest request) throws Exception {
		
		ModelAndView mv = new ModelAndView("my/myAsList");
		
		// Use the signed-in customer, matching the order-list lookup.
		HttpSession session = request.getSession();
		Object memberNo = session.getAttribute("SESSION_NO");
		commandMap.put("member_no", memberNo);
		
		List<Map<String,Object>> my_as_list = myOrderService.myAsList(commandMap);
		mv.addObject("my_as_list", my_as_list);
			
		return mv;
	}
	
	// 주문/변경 상세보기 
	@RequestMapping(value = "/my_detail.do")
	public ModelAndView my_detail(CommandMap commandMap, HttpServletRequest request, javax.servlet.http.HttpServletResponse response) throws Exception {

		ModelAndView mv = new ModelAndView("my/my_detail");

		String order_no = request.getParameter("order_no");
		// [IN 조치] 본인 주문이 아니면 403
		if (!ownsOrder(request, order_no)) {
			AccessCheck.forbid(response);
			return null;
		}

		List<Map<String, Object>> my_detail = adminMainService.order_detail(commandMap);
		System.out.println("my_detail:" + my_detail);

		List<Map<String, Object>> my_detail_sub = adminMainService.order_detail_sub(commandMap);
		System.out.println("my_detail_sub:" + my_detail_sub);

		mv.addObject("my_detail", my_detail);
		mv.addObject("my_detail_sub", my_detail_sub);
        mv.addObject("claimLines", claimService.lines(commandMap.getMap()));
        mv.addObject("claimHistory", claimService.history(commandMap.getMap()));

		return mv;
	}
	
	
}
