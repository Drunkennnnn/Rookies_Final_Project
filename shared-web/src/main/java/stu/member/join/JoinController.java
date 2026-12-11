package stu.member.join;

import java.io.PrintWriter;
import java.util.Map;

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

import stu.common.auth.AttemptLimiter;
import stu.common.auth.PasswordPolicy;
import stu.common.auth.ResetCode;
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
	
	// [AU 조치] 회원가입 자동화(봇 계정 생성) 방지 (주통기 AU 조치 방법 1, p.778: 횟수 제한·일회성 확인)
	//  - 가입: 이메일 인증을 마친 세션만 가입 가능 + 같은 IP 1시간에 3건
	//  - 인증메일 발송: 같은 IP·같은 이메일 10분에 3회 (메일 폭탄·발신 계정 차단 방지)
	//  - 인증번호: 보안 난수 8자리, 10분 유효, 5회 틀리면 폐기 (비밀번호 재설정과 같은 ResetCode 사용)
	private static final AttemptLimiter JOIN_BY_IP = new AttemptLimiter(3, 60 * 60 * 1000L, 60 * 60 * 1000L);
	private static final AttemptLimiter JOIN_MAIL_BY_IP = new AttemptLimiter(3, 10 * 60 * 1000L, 10 * 60 * 1000L);
	private static final AttemptLimiter JOIN_MAIL_BY_EMAIL = new AttemptLimiter(3, 10 * 60 * 1000L, 10 * 60 * 1000L);
	private static final String JOIN_CODE_KEY = "JOIN_EMAIL_CODE";
	private static final String JOIN_VERIFIED_KEY = "JOIN_EMAIL_VERIFIED";

	private static String emailKey(String email) {
		return email == null ? null : email.trim().toLowerCase();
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
		// 직접입력일 경우 (기존: == "" 로 비교해 항상 거짓 → "주소@" 형태로 저장되던 오류 수정)
		String domain = request.getParameter("MEMBER_EMAIL2");
		if(domain == null || domain.isEmpty()) {
			email = request.getParameter("MEMBER_EMAIL");
		}

		// [AU 조치] 이 세션에서 같은 이메일로 인증을 마쳤는지 서버에서 확인 (화면 검사만으로는 우회 가능)
		HttpSession session = request.getSession();
		Object verified = session.getAttribute(JOIN_VERIFIED_KEY);
		if (verified == null || !verified.equals(emailKey(email))) {
			ra.addFlashAttribute("resultMsg", "이메일 인증을 완료한 뒤 가입해 주세요.");
			return new ModelAndView("redirect:/joinForm.do");
		}
		// [AU 조치] 같은 IP 가입 횟수 제한
		String ip = request.getRemoteAddr();
		long wait = JOIN_BY_IP.lockedFor(ip);
		if (wait > 0) {
			ra.addFlashAttribute("resultMsg", "가입 요청이 많아 " + AttemptLimiter.minutes(wait) + "분 후에 다시 시도할 수 있습니다.");
			return new ModelAndView("redirect:/joinForm.do");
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
		JOIN_BY_IP.record(ip);
		session.removeAttribute(JOIN_VERIFIED_KEY);   // 인증 1회로 계정 1개만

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
    // [AU 조치] 발송 횟수 제한 + 보안 난수 코드 (기존: 제한 없음, java.util.Random 5자리, 로그인 없이 무한 발송 가능)
    @RequestMapping(value = "/emailAuth.do", method = RequestMethod.POST)
    public ModelAndView sendMailAuth(HttpServletRequest request, @RequestParam String user_email) throws Exception {
        ModelAndView mv = new ModelAndView("jsonView");
        String email = emailKey(user_email);
        if (email == null || !email.matches("^[0-9a-z._%+-]+@[0-9a-z.-]+\\.[a-z]{2,}$")) {
            mv.addObject("result", "fail");
            mv.addObject("message", "이메일 형식을 확인해 주세요.");
            return mv;
        }
        if (joinService.selectEmailCheck(email) > 0) {
            mv.addObject("result", "fail");
            mv.addObject("message", "이미 가입된 이메일입니다.");
            return mv;
        }
        String ip = request.getRemoteAddr();
        long wait = Math.max(JOIN_MAIL_BY_IP.lockedFor(ip), JOIN_MAIL_BY_EMAIL.lockedFor(email));
        if (wait > 0) {
            mv.addObject("result", "limit");
            mv.addObject("message", "인증메일 요청이 많아 " + AttemptLimiter.minutes(wait) + "분 후에 다시 시도할 수 있습니다.");
            return mv;
        }
        JOIN_MAIL_BY_IP.record(ip);
        JOIN_MAIL_BY_EMAIL.record(email);

        HttpSession session = request.getSession();
        ResetCode code = new ResetCode(email);          // 발급 대상 이메일을 코드에 묶어 둠
        session.removeAttribute(JOIN_VERIFIED_KEY);
        String subject = "<JM COLLECTION> 회원가입 인증 코드입니다.";
        StringBuilder sb = new StringBuilder();
        sb.append("귀하의 인증 코드는 " + code.code() + " 입니다. (10분 동안 유효)");
        boolean sent = joinService.send(subject, sb.toString(), MailFrom.of(mailSender), email, null);
        if (!sent) {
            mv.addObject("result", "fail");
            mv.addObject("message", "메일 발송에 실패했습니다. 잠시 후 다시 시도해 주세요.");
            return mv;
        }
        session.setAttribute(JOIN_CODE_KEY, code);
        mv.addObject("result", "sent");
        return mv;
    }
     
    //이메일 인증확인 - KMK 추가
    // [AU 조치] 10분 만료·5회 실패 시 폐기, 성공하면 "이 이메일 인증 완료"를 세션에 기록 (가입 처리에서 확인)
    @RequestMapping(value = "/emailAuthCheck.do", method = RequestMethod.POST)
    public ModelAndView emailAuth(HttpSession session, @RequestParam String joinCode) {
    	ModelAndView mv = new ModelAndView("jsonView");
    	ResetCode code = (ResetCode) session.getAttribute(JOIN_CODE_KEY);
    	if (code == null || code.expired()) {
    		session.removeAttribute(JOIN_CODE_KEY);
    		mv.addObject("result", "expired");
    		return mv;
    	}
    	if (code.verify(joinCode)) {
    		session.removeAttribute(JOIN_CODE_KEY);
    		session.setAttribute(JOIN_VERIFIED_KEY, code.memberId);
    		mv.addObject("result", "complete");
    	} else if (code.exhausted()) {
    		session.removeAttribute(JOIN_CODE_KEY);
    		mv.addObject("result", "expired");
    	} else {
    		mv.addObject("result", "fail");
    	}
    	return mv;
    }
}
