package stu.member.join;

import java.io.PrintWriter;
import java.util.Map;
import java.util.Random;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import org.apache.log4j.Logger;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.ModelAndView;

import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.javamail.JavaMailSender;

import stu.common.auth.PasswordPolicy;
import stu.common.mail.MailFrom;
import stu.common.common.CommandMap;


@Controller
public class JoinController {
	
	Logger log = Logger.getLogger(this.getClass());
	
	@Resource(name="joinService")
	private JoinService joinService;

	// [PR 조치 보완] 보내는 사람 주소는 서버 메일 설정의 계정을 사용 (MailFrom)
	@Autowired(required = false)
	private JavaMailSender mailSender;
	
	// 회원가입 폼
	@RequestMapping(value="/joinForm.do")
	public ModelAndView joinForm(CommandMap commandMap) throws Exception {
		ModelAndView mv = new ModelAndView("login/joinForm");

		
		return mv;
	}
	
	// 회원가입 처리
	@RequestMapping(value="/joinAction.do", method=RequestMethod.POST)
	public ModelAndView insertMember(CommandMap commandMap, HttpServletRequest request, RedirectAttributes ra) throws Exception {
		// [BF 조치] 브라우저와 같은 비밀번호 규칙을 서버에서 다시 검사 (주통기 BF 조치 방법 2, p.727)
		//  - 웹 프록시로 MEMBER_PASSWD 를 123 등으로 바꿔 보내도 가입되지 않음
		Object pw = commandMap.get("MEMBER_PASSWD");
		String pwErr = PasswordPolicy.check(pw == null ? null : pw.toString(), (String) commandMap.get("MEMBER_ID"));
		if (pwErr == null && !pw.equals(commandMap.get("MEMBER_PASSWD2"))) pwErr = "비밀번호 확인이 일치하지 않습니다.";
		if (pwErr != null) {
			ra.addFlashAttribute("resultMsg", pwErr);
			return new ModelAndView("redirect:/joinForm.do");
		}

		ModelAndView mv = new ModelAndView("login/joinAction");
		// 이메일, SMS 수신 여부
		String email_agree = (String)commandMap.get("EMAIL_AGREE");
		String sms_agree = (String)commandMap.get("SMS_AGREE");
		// 체크를 하지 않으면 '0' 으로 set 후 넘김
		if(email_agree == null) {
			email_agree = "0";
			commandMap.put("EMAIL_AGREE", email_agree);
			mv.addObject("EMAIL_AGREE",email_agree);
		}
		if(sms_agree == null) {
			sms_agree = "0";
			commandMap.put("SMS_AGREE", sms_agree);
			mv.addObject("SMS_AGREE",sms_agree);
		}
		// 이메일
		String email = request.getParameter("MEMBER_EMAIL") + "@" + request.getParameter("MEMBER_EMAIL2");
		System.out.println("이메일 : "+email);
		// 직접입력일 경우
		if(request.getParameter("MEMBER_EMAIL2") == "") {
			email = request.getParameter("MEMBER_EMAIL");
		}
		commandMap.remove("MEMBER_EMAIL");
		commandMap.put("MEMBER_EMAIL", email);
		mv.addObject("MEMBER_EMAIL",email);
		
		String birth = request.getParameter("MEMBER_BIRTH")
					 + request.getParameter("MEMBER_BIRTH2") 
					 + request.getParameter("MEMBER_BIRTH3");	
		commandMap.remove("MEMBER_BIRTH");
		commandMap.put("MEMBER_BIRTH", birth);
		mv.addObject("MEMBER_BIRTH",birth);

		joinService.insertMember(commandMap.getMap());

        mv.addObject("MEMBER_NAME", commandMap.get("MEMBER_NAME")); 
        mv.addObject("MEMBER_ID", commandMap.get("MEMBER_ID"));
        mv.addObject("MEMBER_PW", commandMap.get("MEMBER_PW"));
        mv.addObject("MEMBER_PHONE", commandMap.get("MEMBER_PHONE"));
        mv.addObject("MEMBER_ZIPCODE", commandMap.get("MEMBER_ZIPCODE"));
        mv.addObject("MEMBER_ADDR1", commandMap.get("MEMBER_ADDR1"));
        mv.addObject("MEMBER_ADDR2", commandMap.get("MEMBER_ADDR2"));

		return mv;
	}

	//아이디 중복 체크
	@RequestMapping(value="/selectIdCheck.do", method=RequestMethod.GET)
	@ResponseBody
	public int selectIdCheck(@RequestParam("mem_userid") String mem_userid) throws Exception{
		
		int cnt = joinService.selectIdCheck(mem_userid);
		
		return cnt;
	}
	
	//이메일 중복 체크 - KMK 추가
	@RequestMapping(value="/selectEmailCheck.do", method=RequestMethod.GET)
	@ResponseBody
	public int selectEmailCheck(@RequestParam("user_email") String user_email) throws Exception{
		System.out.println("이메일 체크"+user_email);
		int cnt = joinService.selectEmailCheck(user_email);
		
		return cnt;
	}
	
	//이메일 인증-회원가입
    @RequestMapping(value = "/emailAuth.do", produces = "application/json")
    @ResponseBody
    public boolean sendMailAuth(HttpSession session, @RequestParam String user_email) {
        int ran = new Random().nextInt(100000) + 10000; // 10000 ~ 99999
        String joinCode = String.valueOf(ran);
        session.setAttribute("joinCode", joinCode);
 
        String subject = "<JM COLLECTION> 회원가입 인증 코드입니다.";
        StringBuilder sb = new StringBuilder();
        sb.append("귀하의 인증 코드는 " + joinCode + " 입니다.");
        return joinService.send(subject, sb.toString(), MailFrom.of(mailSender), user_email, null);
    }
     
    //이메일 인증확인 - KMK 추가
    @RequestMapping(value = "/emailAuthCheck.do", produces = "application/json")
    @ResponseBody
    public ModelAndView emailAuth(HttpSession session, @RequestParam String joinCode) {
    	ModelAndView mv = new ModelAndView("jsonView");
    	String originalJoinCode = (String)session.getAttribute("joinCode");
    	log.debug("originalJoinCode >>>>"+originalJoinCode +" & "+joinCode);
    	if(originalJoinCode.equals(joinCode)) mv.addObject("result","complete");
    	else mv.addObject("result","fail");
    	
    	return mv;
    }
}
