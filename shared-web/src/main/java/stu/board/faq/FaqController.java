package stu.board.faq;

import java.util.List;
import java.util.Map;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;

import org.apache.log4j.Logger;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.ModelAndView;

import stu.common.common.CommandMap;

@Controller
public class FaqController {
	Logger log = Logger.getLogger(this.getClass());
	
	@Resource(name="faqService")
	private FaqService faqService;
	
	@RequestMapping(value="/faq/openFaqList.do")
    public ModelAndView openFaqList(CommandMap commandMap) throws Exception{
    	ModelAndView mv = new ModelAndView("/board/faqList");
    	
    	return mv;
    }
	
	@RequestMapping(value="/faq/selectFaqList.do")
    public ModelAndView selectFaqList(CommandMap commandMap) throws Exception{
    	ModelAndView mv = new ModelAndView("jsonView");
    	
        Map<String,Object> parameters = commandMap.getMap();
        if (parameters.get("KEYWORD") == null) parameters.put("KEYWORD", "");
        Object page = parameters.get("PAGE_INDEX");
        if (page == null || "".equals(page)) parameters.put("PAGE_INDEX", "1");
        parameters.put("PAGE_ROW", "10");
        List<Map<String,Object>> list = faqService.selectFaqList(parameters);
    	mv.addObject("list", list);
    	if(list.size() > 0){
    		mv.addObject("TOTAL", list.get(0).get("TOTAL_COUNT"));
    	}
    	else{
    		mv.addObject("TOTAL", 0);
    	}
    	
    	return mv;
    }
	

	

	
	@RequestMapping(value="/faq/searchFaqList.do")
	public ModelAndView searchFaqList(CommandMap commandMap) throws Exception {
		ModelAndView mv = new ModelAndView("jsonView");
		Map<String,Object> parameters = commandMap.getMap();
		if (parameters.get("KEYWORD") == null) parameters.put("KEYWORD", "");
		Object page = parameters.get("PAGE_INDEX");
		if (page == null || "".equals(page)) parameters.put("PAGE_INDEX", "1");
		parameters.put("PAGE_ROW", "10");
		List<Map<String,Object>> list = faqService.searchFaqList(parameters);
		mv.addObject("list", list);
		if (list.size() > 0) {
			mv.addObject("TOTAL", list.get(0).get("TOTAL_COUNT"));
		} else {
			mv.addObject("TOTAL", 0);
		}
		return mv;
	}

	@RequestMapping(value="/faq/openFaqDetail.do")
	public ModelAndView openFaqDetail(CommandMap commandMap) throws Exception{
		ModelAndView mv = new ModelAndView("/board/faqDetail");
		
		Map<String,Object> map = faqService.selectFaqDetail(commandMap.getMap());
		mv.addObject("map", map.get("map"));
		mv.addObject("list", map.get("list"));
		
		return mv;
	}
	

	

	

}
