package stu.shop.basket;

import stu.common.login.LoginRequired;

import java.util.List;
import java.util.Map;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import org.apache.log4j.Logger;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.ModelAndView;

import stu.common.common.CommandMap;
import stu.common.auth.AccessCheck;


@LoginRequired(LoginRequired.Identity.CUSTOMER)
@Controller
public class BasketController {
	
Logger log = Logger.getLogger(this.getClass()); //로그
	
	@Resource(name="basketService")
	private BasketService basketService;
	
	//세션값으로 장바구니 전체리스트
	@RequestMapping(value="/basket/basketList.do")
	public ModelAndView basketList(CommandMap commandMap, HttpServletRequest request) throws Exception {
		
		ModelAndView mv = new ModelAndView("basket/basketList");
		
		Object MEMBER_NO = ""; 
		//세션값 가져오기 
		HttpSession session = request.getSession(); 
		MEMBER_NO = (Object)session.getAttribute("SESSION_NO"); 
		commandMap.remove("MEMBER_NO"); 
		// 기존 회원번호 데이터 삭제 
		commandMap.put("MEMBER_NO", MEMBER_NO); 
		// 세션 값으로 적용
		 
		List<Map<String,Object>> list = basketService.basketList(commandMap);
		//GOODS_NO, BASKET_NO, MEMBER_NO, BASKET_GOODS_AMOUNT, GOODS_ATT_NO, GOODS_ATT_SIZE,
		//GOODS_ATT_COLOR, GOODS_NAME, GOODS_SELL_PRICE, GOODS_SALE_PRICE, UPLOAD_SAVE_NAME, MEMBER_GRADE
		
		mv.addObject("list", list);
		System.out.println(list);
		return mv;
		
	}
	

	// [IN 조치] 요청한 장바구니 번호가 로그인 회원 본인의 장바구니인지 확인 (본인 장바구니 목록에 있는지)
	private boolean ownsBasket(HttpServletRequest request, Object basketNo) throws Exception {
		Object sessionNo = AccessCheck.sessionMemberNo(request);
		if (sessionNo == null) return false;
		CommandMap mine = new CommandMap();
		mine.put("MEMBER_NO", sessionNo);
		return AccessCheck.containsValue(basketService.basketList(mine), "BASKET_NO", basketNo);
	}
	//장바구니 수량 수정
	@RequestMapping(value="/basket/basketModify.do")
	public ModelAndView basketModify(CommandMap commandMap, HttpServletRequest request, HttpServletResponse response) throws Exception {
		
		ModelAndView mv = new ModelAndView("redirect:/basket/basketList.do");
		// [IN 조치] 본인 장바구니가 아니면 403
		if (!ownsBasket(request, commandMap.get("BASKET_NO"))) {
			AccessCheck.forbid(response);
			return null;
		}
		
		//수량수정
		basketService.basketModify(commandMap, request);
		return mv;
	}
	
	//장바구니 선택삭제(1개)
	@RequestMapping(value="/basket/basketDelete.do")
	public ModelAndView basketDelete(CommandMap commandMap, HttpServletRequest request, HttpServletResponse response) throws Exception {
		
		ModelAndView mv = new ModelAndView("redirect:/basket/basketList.do");
		// [IN 조치] 본인 장바구니가 아니면 403
		if (!ownsBasket(request, commandMap.get("BASKET_NO"))) {
			AccessCheck.forbid(response);
			return null;
		}
		System.out.println(commandMap.get("BASKET_NO"));
		basketService.basketDelete(commandMap, request);
		return mv;
	}
	
	//정바구니 전체삭제
	@RequestMapping(value="/basket/basketAllDelete.do")
	public ModelAndView basketAllDelete(CommandMap commandMap, HttpServletRequest request) throws Exception {
		
		Object MEMBER_NO = ""; 
		//세션값 가져오기 
		HttpSession session = request.getSession(); 
		MEMBER_NO = (Object)session.getAttribute("SESSION_NO");
		// 기존 회원번호 데이터 삭제 
		commandMap.remove("MEMBER_NO"); 
		// 세션 값으로 적용
		commandMap.put("MEMBER_NO", MEMBER_NO); 
		
		ModelAndView mv = new ModelAndView("redirect:/basket/basketList.do");
		System.out.println(commandMap.get("MEMBER_NO"));
		basketService.basketAllDelete(commandMap, request);
		return mv;
	}
	
	//장바구니에서 제품 찜하기
	@RequestMapping(value="/basket/like.do")
	public ModelAndView goodsLike(CommandMap commandMap, HttpServletRequest request) throws Exception {
		ModelAndView mv = new ModelAndView("redirect:/basket/basketList.do");
		
		Object MEMBER_NO = ""; 
		//세션값 가져오기 
		HttpSession session = request.getSession(); 
		MEMBER_NO = (Object)session.getAttribute("SESSION_NO");
		// 기존 회원번호 데이터 삭제 
		commandMap.remove("MEMBER_NO"); 
		// 세션 값으로 적용
		commandMap.put("MEMBER_NO", MEMBER_NO); 
		
		//해당제품 찜하기 여부 확인
		Map<String,Object> map = basketService.selectGoodsLike(commandMap, request);
		//이미 있으면'1', 없으면'0'
		String like_cnt = String.valueOf(map.get("LIKE_CNT"));
		 
		//없을때 찜하기 추가
		if(like_cnt.equals("0")) { 
			basketService.insertGoodsLike(commandMap, request);
		}
		return mv;
	}
	
	
	

}
