package stu.admin.goods;

import java.util.Map;
import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;
import stu.common.common.CommandMap;
import stu.shop.goods.GoodsService;

@Controller
public class AdminGoodsController {

	@Resource(name = "goodsService")
	private GoodsService goodsService;

	@RequestMapping(value = "/shop/openGoodsWrite.do") // url
	public ModelAndView goodsWriteForm(CommandMap commandMap) throws Exception { // 상품등록 폼

		ModelAndView mv = new ModelAndView("shop/goodsWrite");
		mv.addObject("type", "write");
		mv.addObject("title", "상품등록");
		return mv;

	}

	@RequestMapping(value = "/shop/goodsWrite.do", method = RequestMethod.POST) 
	public ModelAndView goodsWrite(CommandMap commandMap, HttpServletRequest request) throws Exception { // 상품등록 

		ModelAndView mv = new ModelAndView("redirect:/main.do");

		goodsService.insertGoods(commandMap.getMap(), request);
		System.out.println("글쓰기입니당" + commandMap.getMap());
		return mv;

	}

	@RequestMapping(value = "/shop/goodsDelete.do", method = RequestMethod.POST) 
	public ModelAndView deleteGoods(CommandMap commandMap, HttpServletRequest request) throws Exception { // 상품삭제(숨김) 

		ModelAndView mv = new ModelAndView("redirect:/shop/goodsModifyForm.do");

		goodsService.deleteGoods(commandMap.getMap(), request);
		mv.addObject("IDX", commandMap.get("IDX"));
		System.out.println("상품삭제(숨김) = " + commandMap.getMap());
		return mv;

	}

	@RequestMapping(value = "/shop/goodsModifyForm.do")
	public ModelAndView goodsModifyForm(CommandMap commandMap, HttpServletRequest request) throws Exception { // 상품 수정폼(관리자)
		ModelAndView mv = new ModelAndView("shop/goodsWrite");

		Map<String, Object> map = goodsService.selectGoodsDetail(commandMap.getMap(), request);
		System.out.println("수정폼1=" + commandMap.getMap());
		System.out.println("수정폼2=" + map);
		mv.addObject("map", map);
		mv.addObject("list", map.get("list"));
		mv.addObject("qnaList", goodsService.selectGoodsQna(commandMap.getMap()));
		mv.addObject("type", "modify");
		mv.addObject("title", "수정하기");
		System.out.println("수정폼3=" + map);
		return mv;
	}
}
