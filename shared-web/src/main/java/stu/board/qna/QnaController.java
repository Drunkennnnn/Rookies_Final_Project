package stu.board.qna;

import stu.common.login.LoginRequired;

import java.util.List;
import java.util.Map;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.apache.log4j.Logger;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.ModelAndView;

import stu.common.common.CommandMap;
import stu.common.auth.AccessCheck;
import stu.common.auth.AttemptLimiter;
import stu.common.xss.XssFilter;

@Controller
public class QnaController {
	Logger log = Logger.getLogger(this.getClass());
	
	@Resource(name="qnaService")
	private QnaService qnaService;
	
	@RequestMapping(value="/qna/openQnaList.do")
    public ModelAndView openQnaList(CommandMap commandMap) throws Exception{
    	ModelAndView mv = new ModelAndView("/board/qnaList");
    	
    	return mv;
    }
	
	@RequestMapping(value="/qna/selectQnaList.do")
    public ModelAndView selectQnaList(CommandMap commandMap) throws Exception{
    	ModelAndView mv = new ModelAndView("jsonView");

    	List<Map<String,Object>> list = qnaService.selectQnaList(commandMap.getMap());
    	System.out.println(list);
    	// [XS 조치] QnA 목록의 제목·작성자 등 문자열 값을 HTML 엔티티로 치환 (Stored XSS)
    	XssFilter.filterList(list);
    	mv.addObject("list", list);
    	if(list.size() > 0){
    		mv.addObject("TOTAL", list.get(0).get("TOTAL_COUNT"));
    	}
    	else{
    		mv.addObject("TOTAL", 0);
    	}
    	
    	return mv;
    }
	
	@RequestMapping(value="/qna/openQnaWrite.do")
	@LoginRequired(LoginRequired.Identity.CUSTOMER)
	public ModelAndView openQnaWrite(CommandMap commandMap) throws Exception{
		ModelAndView mv = new ModelAndView("/board/qnaWrite");
		
		return mv;
	}
	
	private static final AttemptLimiter QNA_WRITE_LIMIT = new AttemptLimiter(3, 60 * 1000L, 60 * 1000L);

	@RequestMapping(value="/qna/insertQna.do", method = RequestMethod.POST )
	@LoginRequired(LoginRequired.Identity.CUSTOMER)
	public ModelAndView insertQna(CommandMap commandMap, HttpServletRequest request, HttpServletResponse response) throws Exception{
		// [AU 조치] 게시글 반복 등록 제한 (주통기 AU 조치 방법 1, p.778): 같은 회원 1분에 3건까지, 넘으면 1분간 등록 거절
		String writer = String.valueOf(request.getSession().getAttribute("SESSION_NO"));
		long wait = QNA_WRITE_LIMIT.lockedFor(writer);
		if (wait > 0) {
			response.setStatus(429);
			response.setContentType("text/html; charset=UTF-8");
			response.getWriter().write("<script>alert('글 등록이 너무 잦습니다. " + AttemptLimiter.minutes(wait)
					+ "분 후에 다시 시도해 주세요.');history.back();</script>");
			return null;
		}
		QNA_WRITE_LIMIT.record(writer);

		ModelAndView mv = new ModelAndView("redirect:/qna/openQnaList.do");
		if(commandMap.containsKey("QNA_SECRET")==false) {
			commandMap.put("QNA_SECRET","0");
			commandMap.put("QNA_PASSWD","");
		}else{
			commandMap.put("QNA_SECRET","1");
		}
		qnaService.insertQna(commandMap.getMap(), request);
		
		
		
		return mv;
	}
	
	@RequestMapping(value="/qna/openQnaDetail.do", method = RequestMethod.POST )
	public ModelAndView openQnaDetail(CommandMap commandMap, HttpServletRequest request, HttpServletResponse response) throws Exception{
		ModelAndView mv = new ModelAndView("/board/qnaDetail");
		// [IN 조치] 비밀글은 서버에서 비밀번호 확인(chkPassword) 통과 여부를 검증. 관리자는 허용
		Map<String, Object> secret = qnaService.selectQnaPassword(commandMap.getMap());
		if (secret == null) {
			AccessCheck.forbid(response);
			return null;
		}
		if ("1".equals(String.valueOf(secret.get("QNA_SECRET")))
				&& !AccessCheck.canReadQna(request, commandMap.get("QNA_NO"))
				&& !AccessCheck.isCustomerAdmin(request)) {
			AccessCheck.forbid(response);
			return null;
		}
		
		Map<String,Object> map = qnaService.selectQnaDetail(commandMap.getMap());
		// [XS 조치] QnA 상세의 제목·내용·답변 등 문자열 값을 HTML 엔티티로 치환 (Stored XSS)
		XssFilter.filterMap((Map<String, Object>) map.get("map"));
		mv.addObject("map", map.get("map"));
		mv.addObject("list", map.get("list"));
		
		return mv;
	}
	
	@RequestMapping(value="/qna/openQnaUpdate.do")
	@LoginRequired(LoginRequired.Identity.CUSTOMER)
	public ModelAndView openQnaUpdate(CommandMap commandMap) throws Exception{
		ModelAndView mv = new ModelAndView("/board/qnaUpdate");
		
		Map<String,Object> map = qnaService.selectQnaDetail(commandMap.getMap());
		mv.addObject("map", map.get("map"));
		mv.addObject("list", map.get("list"));
		
		return mv;
	}
	
	@RequestMapping(value="/qna/updateQna.do")
	@LoginRequired(LoginRequired.Identity.CUSTOMER)
	public ModelAndView updateQna(CommandMap commandMap, HttpServletRequest request, HttpServletResponse response) throws Exception{
		ModelAndView mv = new ModelAndView("redirect:/qna/openQnaList.do");
		// [IN 조치] 답변 수정은 관리자만
		if (!AccessCheck.isCustomerAdmin(request)) {
			AccessCheck.forbid(response);
			return null;
		}
		
		qnaService.updateQna(commandMap.getMap(), request);
		
		mv.addObject("QNA_NO", commandMap.get("QNA_NO"));
		return mv;
	}
	
	@RequestMapping(value="/qna/deleteQna.do")
	@LoginRequired(LoginRequired.Identity.CUSTOMER)
	public ModelAndView deleteQna(CommandMap commandMap, HttpServletRequest request, HttpServletResponse response) throws Exception{
		ModelAndView mv = new ModelAndView("redirect:/qna/openQnaList.do");
		// [IN 조치] 삭제는 관리자만
		if (!AccessCheck.isCustomerAdmin(request)) {
			AccessCheck.forbid(response);
			return null;
		}
		
		qnaService.deleteQna(commandMap.getMap());
		
		return mv;
	}
	
	@ResponseBody
	@RequestMapping(value="/qna/chkPassword", method = RequestMethod.POST)
	public int chkPassword(@RequestParam Map<String, Object> params, HttpServletRequest request) throws Exception{
		int chkPassword = 0;
		Map<String, Object> passwordMap = qnaService.selectQnaPassword(params);
		if (passwordMap == null) return 0;
		if(String.valueOf(passwordMap.get("QNA_SECRET")).equals("0")) {
			chkPassword = 1;
		}
		else if(String.valueOf(params.get("QNA_PASSWD")).
				equals(String.valueOf(passwordMap.get("QNA_PASSWD")))){
			chkPassword = 1;
		}
		
		// [IN 조치] 비밀번호 확인을 통과한 글 번호를 세션에 기록 → openQnaDetail에서 서버가 검증
		if (chkPassword == 1) AccessCheck.allowQnaRead(request, params.get("QNA_NO"));
		return chkPassword;
	}
	
}
