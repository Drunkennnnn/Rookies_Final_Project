package stu.admin.faq;

import stu.admin.csrf.AdminCsrfProtected;

import stu.common.login.LoginRequired;

import java.util.Map;
import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.ModelAndView;
import stu.common.common.CommandMap;
import stu.board.faq.FaqService;

@LoginRequired(LoginRequired.Identity.SIGNED_IN)
@Controller
public class AdminFaqController {

	@Resource(name="faqService")
	private FaqService faqService;

	@RequestMapping(value="/faq/openFaqWrite.do")
	public ModelAndView openFaqWrite(CommandMap commandMap) throws Exception{
		ModelAndView mv = new ModelAndView("/board/faqWrite");
		
		return mv;
	}

	@RequestMapping(value="/faq/insertFaq.do")
	public ModelAndView insertFaq(CommandMap commandMap, HttpServletRequest request) throws Exception{
		ModelAndView mv = new ModelAndView("redirect:/faq/openFaqList.do");
		
		faqService.insertFaq(commandMap.getMap(), request);
		
		return mv;
	}

	@RequestMapping(value="/faq/openFaqUpdate.do")
	public ModelAndView openFaqUpdate(CommandMap commandMap) throws Exception{
		ModelAndView mv = new ModelAndView("/board/faqUpdate");
		
		Map<String,Object> map = faqService.selectFaqDetail(commandMap.getMap());
		mv.addObject("map", map.get("map"));
		mv.addObject("list", map.get("list"));
		
		return mv;
	}

    @AdminCsrfProtected
	@RequestMapping(value="/faq/updateFaq.do")
	public ModelAndView updateFaq(CommandMap commandMap, HttpServletRequest request) throws Exception{
		ModelAndView mv = new ModelAndView("redirect:/faq/openFaqDetail.do");
		
		faqService.updateFaq(commandMap.getMap(), request);
		
		mv.addObject("NOTICE_NO", commandMap.get("NOTICE_NO"));
		return mv;
	}

    @stu.admin.login.AdminDeletePasswordRequired
    @AdminCsrfProtected
	@RequestMapping(value="/faq/deleteFaq.do")
	public ModelAndView deleteFaq(CommandMap commandMap) throws Exception{
		ModelAndView mv = new ModelAndView("redirect:/faq/openFaqList.do");
		
		faqService.deleteFaq(commandMap.getMap());
		
		return mv;
	}
}
