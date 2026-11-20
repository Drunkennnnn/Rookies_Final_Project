package stu.member.login;

import java.util.HashMap;
import java.util.Map;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import org.apache.log4j.Logger;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.javamail.JavaMailSender;

import stu.common.auth.AttemptLimiter;
import stu.common.auth.PasswordPolicy;
import stu.common.auth.ResetCode;
import stu.common.common.CommandMap;
import stu.common.mail.MailFrom;
import stu.common.session.SameSiteCookie;
import stu.common.session.SessionBindingFilter;
import stu.member.join.JoinService;

@Controller
public class LoginController {

	Logger log = Logger.getLogger(this.getClass());

	@Resource(name = "loginService")
	private LoginService loginService;

	@Resource(name = "joinService")
	private JoinService joinService;

	// [PR 조치 보완] 보내는 사람 주소는 서버 메일 설정의 계정을 사용 (MailFrom)
	@Autowired(required = false)
	private JavaMailSender mailSender;


	@RequestMapping(value = "/loginForm.do")
	public ModelAndView loginForm(CommandMap commandMap) throws Exception {
		ModelAndView mv = new ModelAndView("login/loginForm");

		return mv;
	}

	// [AU·BF 조치] 로그인 실패 횟수 제한 (주통기 AU 조치 1 p.778, BF 조치 4 p.728: 3~5회 초과 시 잠금)
	//  - 같은 아이디 5회 실패 → 10분 잠금 / 같은 IP 20회 실패(여러 아이디 대입) → 10분 차단
	private static final AttemptLimiter LOGIN_FAIL_BY_ID = new AttemptLimiter(5, 10 * 60 * 1000L, 10 * 60 * 1000L);
	private static final AttemptLimiter LOGIN_FAIL_BY_IP = new AttemptLimiter(20, 10 * 60 * 1000L, 10 * 60 * 1000L);
	// [PR 조치] 비밀번호 재설정 요청 횟수 제한 (주통기 PR 조치 4 p.736): 같은 아이디·같은 IP 10분에 3회
	private static final AttemptLimiter RESET_REQ_BY_ID = new AttemptLimiter(3, 10 * 60 * 1000L, 10 * 60 * 1000L);
	private static final AttemptLimiter RESET_REQ_BY_IP = new AttemptLimiter(3, 10 * 60 * 1000L, 10 * 60 * 1000L);

	private static String idKey(Object id) {
		return id == null ? null : id.toString().trim().toLowerCase();
	}

	// 로그인 이후 메인페이지 이동
	@RequestMapping(value = "/loginAction.do", method = RequestMethod.POST)
	public ModelAndView loginAction(CommandMap commandMap, HttpServletRequest request, HttpServletResponse response) throws Exception {
		ModelAndView mv = new ModelAndView();

		String idKey = idKey(commandMap.get("MEMBER_ID"));
		String ip = request.getRemoteAddr();
		// [AU·BF 조치] 잠긴 아이디·IP는 비밀번호 비교 전에 거절
		long wait = Math.max(LOGIN_FAIL_BY_ID.lockedFor(idKey), LOGIN_FAIL_BY_IP.lockedFor(ip));
		if (wait > 0) {
			mv.setViewName("login/loginForm");
			mv.addObject("message", "로그인 실패가 반복되어 " + AttemptLimiter.minutes(wait) + "분 후에 다시 시도할 수 있습니다.");
			return mv;
		}

		Map<String, Object> chk = loginService.loginAction(commandMap.getMap());

		// [AU·BF 조치] 아이디 없음·비밀번호 불일치를 같은 문구로 처리하고 실패 횟수 기록
		//  (기존: 비밀번호가 틀리면 화면 지정 없이 끝나 오류 화면, 탈퇴 여부는 비밀번호 확인 전에 노출)
		if (chk == null || !String.valueOf(chk.get("MEMBER_PASSWD")).equals(commandMap.get("MEMBER_PASSWD"))) {
			LOGIN_FAIL_BY_ID.record(idKey);
			LOGIN_FAIL_BY_IP.record(ip);
			mv.setViewName("login/loginForm");
			mv.addObject("message", "해당 아이디 혹은 비밀번호가 일치하지 않습니다.");
			return mv;
		}
		if ("1".equals(String.valueOf(chk.get("MEMBER_DELETE")))) {
			mv.setViewName("login/loginForm");
			mv.addObject("message", "탈퇴한 회원 입니다.");
			return mv;
		}
		LOGIN_FAIL_BY_ID.reset(idKey);

		// [IS·CC 조치] 로그인 성공 시 세션 ID 재발급 + 접속 브라우저·IP 기록
		HttpSession session = SessionBindingFilter.renewSession(request);
		// [CC 조치] 새 세션 쿠키에 SameSite 속성 추가 (주통기 쿠키 변조 조치 3, p.771 예시: 헤더로 세팅)
		SameSiteCookie.apply(response, session);
		session.setAttribute("SESSION_ID", chk.get("MEMBER_ID"));
		session.setAttribute("SESSION_NO", chk.get("MEMBER_NO"));
		session.setAttribute("SESSION_NAME", chk.get("MEMBER_NAME"));
		// [IS 조치] 동시 로그인 제한: 이 세션을 계정의 유일한 유효 세션으로 등록
		SessionBindingFilter.registerLogin(session);

		mv = new ModelAndView("redirect:/main.do");
		mv.addObject("MEMBER", chk);
		return mv;
	}

	// 소셜로그인 이후 메인페이지 이동
	@RequestMapping(value = "/socialLoginAction.do", method = RequestMethod.POST)
	@ResponseBody
	public Map<String, Object> googleLoginAction(@RequestBody Map<String, Object> map, HttpServletRequest request, HttpServletResponse response)
			throws Exception {

		// [IS·CC 조치] 로그인 성공 시 세션 ID 재발급 + 접속 브라우저·IP 기록
		HttpSession session = SessionBindingFilter.renewSession(request);
		// [CC 조치] 새 세션 쿠키에 SameSite 속성 추가 (주통기 쿠키 변조 조치 3, p.771 예시: 헤더로 세팅)
		SameSiteCookie.apply(response, session);

		session.setAttribute("SESSION_ID", map.get("ID"));
		session.setAttribute("SESSION_NO", map.get("ID"));
		session.setAttribute("SESSION_NAME", map.get("Name"));
		// [IS 조치] 동시 로그인 제한: 이 세션을 계정의 유일한 유효 세션으로 등록
		SessionBindingFilter.registerLogin(session);

		session.getMaxInactiveInterval();

		String url = request.getScheme() + "://" + request.getServerName() + ":" + request.getServerPort()
				+ request.getContextPath() + "/main.do";
		map.put("URL", url);

		return map;
	}

	// 네이버 로그인 Callback 페이지
	@RequestMapping(value = "/loginCallback.do")
	public ModelAndView loginCallback(CommandMap commandMap) throws Exception {
		ModelAndView mv = new ModelAndView("/loginCallback");

		return mv;
	}

	// 로그아웃
	@RequestMapping(value = "/logout.do", method = RequestMethod.POST)
	@ResponseBody
	public Map<String, Object> logout(HttpServletRequest request, @RequestBody Map<String, Object> map) throws Exception {

		HttpSession session = request.getSession(false);
		if (session != null) session.invalidate();

		String url = request.getScheme() + "://" + request.getServerName() + ":" + request.getServerPort()
				+ request.getContextPath() + "/main.do";
		map.put("URL", url);

		return map;
	}

	// 아이디 찾기 폼
	@RequestMapping(value = "/findId.do")
	public ModelAndView findId(CommandMap commandMap) throws Exception {
		ModelAndView mv = new ModelAndView("login/findId");

		return mv;
	}

	// 아이디 찾기
	@RequestMapping(value = "/findIdAction.do", method = RequestMethod.POST)
	public String selectSearchMyId(HttpSession session, CommandMap commandMap, RedirectAttributes ra) throws Exception {
		String email = (String) commandMap.get("MEMBER_EMAIL");
		Map<String, Object> map = loginService.selectFindId(commandMap.getMap());
		if (map == null) {
			ra.addFlashAttribute("resultMsg", "입력된 정보가 일치하지 않습니다.");
			return "redirect:/findId.do";
		}
		String user_name = (String) map.get("MEMBER_NAME");
		String user = (String) map.get("MEMBER_ID");

		String subject = "<JM COLLECTION>" + user_name + "님, 아이디 찾기 결과 입니다.";
		StringBuilder sb = new StringBuilder();
		sb.append("귀하의 아이디는 " + user + " 입니다.");
//		joinService.send(subject, sb.toString(), "1teampjt@gmail.com", email, null);
		ra.addFlashAttribute("resultMsg", "귀하의 아이디는 " + user + " 입니다.");
		ra.addFlashAttribute("isResult", "1");

		return "redirect:/findId.do";
	}

	// 비밀번호 초기화 폼
	@RequestMapping(value = "/findPw.do")
	public ModelAndView findPw(CommandMap commandMap) throws Exception {
		ModelAndView mv = new ModelAndView("login/findPw");

		return mv;
	}

	// 비밀번호 초기화 1단계: 아이디·이메일 확인 후 등록된 이메일로 인증 코드 발송
	// [PR 조치] 주통기 PR 조치 2·3·4 (p.736): 임시 비밀번호를 화면에 출력하지 않고, 인증된 이메일로만 일회용 코드를 보냄.
	//           예측 가능한 숫자 5자리(Random) 대신 SecureRandom 코드(p.737 예시), 요청 횟수 제한
	@RequestMapping(value = "/findPwAction.do", method = RequestMethod.POST)
	public String sendMailPassword(HttpServletRequest request, HttpSession session, CommandMap commandMap, RedirectAttributes ra) throws Exception {
		String email = (String) commandMap.get("MEMBER_EMAIL");
		String idKey = idKey(commandMap.get("MEMBER_ID"));
		String ip = request.getRemoteAddr();

		long wait = Math.max(RESET_REQ_BY_ID.lockedFor(idKey), RESET_REQ_BY_IP.lockedFor(ip));
		if (wait > 0) {
			ra.addFlashAttribute("resultMsg", "요청이 많아 " + AttemptLimiter.minutes(wait) + "분 후에 다시 시도할 수 있습니다.");
			return "redirect:/findPw.do";
		}
		RESET_REQ_BY_ID.record(idKey);
		RESET_REQ_BY_IP.record(ip);

		String user = loginService.selectFindPw(commandMap.getMap());
		if (user == null) {
			ra.addFlashAttribute("resultMsg", "입력된 정보가 일치하지 않습니다.");
			return "redirect:/findPw.do";
		}

		ResetCode reset = new ResetCode(user);
		String subject = "<JM COLLECTION> 비밀번호 재설정 인증 코드입니다.";
		StringBuilder sb = new StringBuilder();
		sb.append("비밀번호 재설정 인증 코드는 <b>" + reset.code() + "</b> 입니다.<br>");
		sb.append("10분 안에 비밀번호 재설정 화면에 입력해 주세요. 본인이 요청하지 않았다면 이 메일을 무시하세요.");
		boolean sent;
		try {
			sent = joinService.send(subject, sb.toString(), MailFrom.of(mailSender), email, null);
		} catch (RuntimeException e) {
			log.error("비밀번호 재설정 메일 발송 실패", e);
			sent = false;
		}
		if (!sent) {
			session.removeAttribute(ResetCode.SESSION_KEY);
			ra.addFlashAttribute("resultMsg", "메일 발송에 실패했습니다. 잠시 후 다시 시도해 주세요.");
			return "redirect:/findPw.do";
		}
		session.setAttribute(ResetCode.SESSION_KEY, reset);
		ra.addFlashAttribute("resultMsg", "등록된 이메일로 인증 코드를 보냈습니다. 10분 안에 입력해 주세요.");
		ra.addFlashAttribute("step", "code");
		return "redirect:/findPw.do";
	}

	// 비밀번호 초기화 2단계: 인증 코드 확인 후 사용자가 새 비밀번호를 바로 설정
	// [PR 조치] 주통기 PR 조치 4 (p.736): 검증 실패 임계값(5회), 임시 비밀번호 재사용 없이 즉시 새 비밀번호로 재설정
	// [BF 조치] 새 비밀번호에 서버 측 복잡도 검증 (주통기 BF 조치 2)
	@RequestMapping(value = "/findPwReset.do", method = RequestMethod.POST)
	public String resetPassword(HttpSession session, CommandMap commandMap, RedirectAttributes ra) throws Exception {
		ResetCode reset = (ResetCode) session.getAttribute(ResetCode.SESSION_KEY);
		if (reset == null || reset.expired()) {
			session.removeAttribute(ResetCode.SESSION_KEY);
			ra.addFlashAttribute("resultMsg", "인증 시간이 지났거나 요청 정보가 없습니다. 처음부터 다시 요청해 주세요.");
			return "redirect:/findPw.do";
		}
		if (!reset.verify((String) commandMap.get("RESET_CODE"))) {
			if (reset.exhausted()) {
				session.removeAttribute(ResetCode.SESSION_KEY);
				ra.addFlashAttribute("resultMsg", "인증 코드를 " + ResetCode.MAX_TRIES + "회 틀렸습니다. 처음부터 다시 요청해 주세요.");
			} else {
				ra.addFlashAttribute("resultMsg", "인증 코드가 일치하지 않습니다.");
				ra.addFlashAttribute("step", "code");
			}
			return "redirect:/findPw.do";
		}
		String newPw = (String) commandMap.get("MEMBER_NEWPASSWD");
		String err = PasswordPolicy.check(newPw, reset.memberId);
		if (err == null && !newPw.equals(commandMap.get("MEMBER_NEWPASSWD2"))) err = "새 비밀번호가 서로 일치하지 않습니다.";
		if (err != null) {
			ra.addFlashAttribute("resultMsg", err);
			ra.addFlashAttribute("step", "code");
			return "redirect:/findPw.do";
		}

		Map<String, Object> map = new HashMap<String, Object>();
		map.put("MEMBER_ID", reset.memberId);
		map.put("MEMBER_PASSWD", newPw);
		loginService.updatePw(map);
		session.removeAttribute(ResetCode.SESSION_KEY);
		LOGIN_FAIL_BY_ID.reset(idKey(reset.memberId));

		ra.addFlashAttribute("resultMsg", "비밀번호가 변경되었습니다. 새 비밀번호로 로그인해 주세요.");
		ra.addFlashAttribute("isResult", "1");
		return "redirect:/findPw.do";
	}
}
