package stu.shop.event;

import java.util.List;
import java.util.Map;
import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;
import stu.common.common.CommandMap;
import stu.admin.event.AdminEventService;

@Controller
public class EventController {

    @Resource(name="eventFileService")
    private stu.admin.event.EventFileService eventFileService;

	@Resource(name = "adminEventService")
	private AdminEventService adminEventService;

	@RequestMapping(value = "/event/list.do", method = RequestMethod.GET)
	public ModelAndView eventListView()
	throws Exception {
		ModelAndView mv = new ModelAndView("event/main_eventlist");
		return mv;
	}

	@RequestMapping(value = "/event/list.do", method = RequestMethod.POST)
	public ModelAndView eventListView_POST(CommandMap commandMap, HttpServletRequest request)
	throws Exception {
		ModelAndView mv = new ModelAndView("jsonView");
		
		//쇼핑몰 메인에 이벤트 리스트가 불러지기 전 종료된 쿠폰의 이벤트를 비공개로 업데이트 할 필요성이 있음..
		
		List<Map<String, Object>> list = adminEventService.common_eventList(commandMap.getMap());
		
		mv.addObject("list", list);
		
		if(list.size() > 0) {
			mv.addObject("TOTAL", list.get(0).get("TOTAL_COUNT"));
		}
		else{
			mv.addObject("TOTAL", 0);
		}
		return mv;
	}

	@RequestMapping(value = "/event/detailViewForm.do", method = {RequestMethod.GET, RequestMethod.POST})
	public ModelAndView detailViewForm(CommandMap commandMap, HttpServletRequest request)
	throws Exception {
		ModelAndView mv = new ModelAndView("/event/main_eventDetail");
        // [FD 조치] 다운로드 링크에 저장 경로(DOWNLOAD_PATH)를 넣지 않음 -> 파일 ID(EVENT_NO/FILE_NO)만 노출
        List<Map<String, Object>> eventFiles = eventFileService.list(commandMap.getMap(), false);
        for (Map<String, Object> f : eventFiles) f.remove("DOWNLOAD_PATH");
        mv.addObject("eventFiles", eventFiles);
		return mv;
	}

	@RequestMapping(value = "/event/detail.do")
	public ModelAndView detailView(CommandMap commandMap, HttpServletRequest request)
	throws Exception {
		
		Object EVENT_NO = commandMap.get("EVENT_NO");
		
		if (EVENT_NO == null || EVENT_NO == "") {
			ModelAndView mv = new ModelAndView("redirect:/event/list.do");
			return mv;
		} else {
			ModelAndView mv = new ModelAndView("jsonView");
			
			List<Map<String, Object>> list = adminEventService.common_eventDetail(commandMap.getMap());
			mv.addObject("list", list);
			
			return mv;
		}
		
	}
}
