package stu.admin.notice;

import stu.common.login.LoginRequired;

import java.util.Map;
import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.ModelAndView;
import stu.common.common.CommandMap;
import stu.board.notice.NoticeService;
import javax.servlet.http.HttpSession;

@LoginRequired(LoginRequired.Identity.SIGNED_IN)
@Controller
public class AdminNoticeController {

	@Resource(name="noticeService")
	private NoticeService noticeService;

	@Resource(name="adminNoticeDAO")
	private AdminNoticeDAO adminNoticeDAO;

	@RequestMapping(value="/notice/openNoticeWrite.do")
	public ModelAndView openNoticeWrite(CommandMap commandMap) throws Exception{
		ModelAndView mv = new ModelAndView("/board/noticeWrite");
		
		return mv;
	}

	@RequestMapping(value="/notice/insertNotice.do")
	public ModelAndView insertNotice(CommandMap commandMap, HttpServletRequest request) throws Exception{
		ModelAndView mv = new ModelAndView("redirect:/notice/openNoticeList.do");
		
		// ADMIN_NO and MEMBER_NO belong to different identity domains.
		// Preserve the existing absence of authorization checks for the lab.
		HttpSession session = request.getSession(false);
		commandMap.put("ADMIN_NO", session == null ? null : session.getAttribute("ADMIN_SESSION_NO"));
		commandMap.put("MEMBER_NO", null);
		adminNoticeDAO.insertNotice(commandMap.getMap());
		
		return mv;
	}

	@RequestMapping(value="/notice/openNoticeUpdate.do")
	public ModelAndView openNoticeUpdate(CommandMap commandMap) throws Exception{
		ModelAndView mv = new ModelAndView("/board/noticeUpdate");
		
		Map<String,Object> map = noticeService.selectNoticeDetail(commandMap.getMap());
		mv.addObject("map", map.get("map"));
		mv.addObject("list", map.get("list"));
		
		return mv;
	}

	@RequestMapping(value="/notice/updateNotice.do")
	public ModelAndView updateNotice(CommandMap commandMap, HttpServletRequest request) throws Exception{
		ModelAndView mv = new ModelAndView("redirect:/notice/openNoticeDetail.do");
		
		noticeService.updateNotice(commandMap.getMap(), request);
		
		mv.addObject("NOTICE_NO", commandMap.get("NOTICE_NO"));
		return mv;
	}

	@RequestMapping(value="/notice/deleteNotice.do")
	public ModelAndView deleteNotice(CommandMap commandMap) throws Exception{
		ModelAndView mv = new ModelAndView("redirect:/notice/openNoticeList.do");
		
		noticeService.deleteNotice(commandMap.getMap());
		
		return mv;
	}
}
