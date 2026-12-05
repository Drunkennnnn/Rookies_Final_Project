package stu.admin.login;

import java.util.Map;
import java.io.IOException;
import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.TransactionException;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;

import stu.common.session.SameSiteCookie;

@Controller
public class AdminLoginController {
    private static final String[] SESSION_KEYS = {
        "ADMIN_SESSION_NO", "ADMIN_SESSION_ID", "ADMIN_SESSION_NAME", "ADMIN_SESSION_ROLE"
    };

    private final AdminLoginCaptcha captcha = new AdminLoginCaptcha();

    @Resource(name="adminLoginService")
    private AdminLoginService adminLoginService;

    @RequestMapping(value="/adminLoginForm.do", method=RequestMethod.GET)
    public ModelAndView loginForm() {
        return new ModelAndView("adminLogin");
    }

    @RequestMapping(value="/adminLoginAction.do", method=RequestMethod.POST)
    public ModelAndView loginAction(HttpServletRequest request, HttpServletResponse response) {
        HttpSession session = request.getSession();
        // Serialize duplicate submissions in this JVM. On success the session ID is
        // rotated below (invalidate + recreate) to block session fixation.
        synchronized (session) {
            clearAdminSession(session);
            Map<String, Object> identity;
            try {
                String loginId = request.getParameter("loginId");
                boolean verified = captcha.verify(session, loginId,
                    request.getParameter("captchaId"), request.getParameter("captchaAnswer"));
                identity = adminLoginService.authenticate(loginId, request.getParameter("password"), verified);
            } catch (AdminLoginCaptchaRequiredException ex) {
                ModelAndView result = failure("아이디와 비밀번호를 확인하고 자동입력방지 문자를 입력해 주세요.");
                result.addObject("captchaRequired", true);
                result.addObject("captchaId", captcha.issue(session, request.getParameter("loginId")));
                result.addObject("loginId", request.getParameter("loginId"));
                return result;
            } catch (AdminLoginLockedException ex) {
                captcha.clear(session);
                response.setStatus(429);
                response.setHeader("Retry-After", Integer.toString(ex.getRetryAfterSeconds()));
                int minutes = (ex.getRetryAfterSeconds() + 59) / 60;
                return failure("로그인 5회 연속 실패로 계정이 잠겨 있습니다. 약 " + minutes + "분 후 다시 시도해 주세요.");
            } catch (DataAccessException | TransactionException ex) {
                // Do not expose SQL, account rows or credentials in the model/log.
                return failure("로그인 처리 중 오류가 발생했습니다. 잠시 후 다시 시도해 주세요.");
            }
            if (identity == null) {
                return failure("아이디와 비밀번호를 확인해 주세요. 활성 계정만 로그인할 수 있습니다.");
            }
            captcha.clear(session);
            // [IS·CC 조치] 로그인 성공 시 세션 고정(session fixation) 방지를 위해 세션을 재발급한다.
            session.invalidate();
            HttpSession newSession = request.getSession(true);
            for (String key : SESSION_KEYS) {
                newSession.setAttribute(key, identity.get(key));
            }
            // [CC 조치] 새 세션 쿠키에 SameSite 속성 추가 (Tomcat이 sameSiteCookies를 지원하지 않는 환경 대응)
            SameSiteCookie.apply(response, newSession);
            return new ModelAndView("redirect:/adminMain.do");
        }
    }

    @RequestMapping(value="/adminLoginCaptcha.do", method=RequestMethod.GET)
    public void captchaImage(HttpServletRequest request, HttpServletResponse response) throws IOException {
        captcha.writeImage(request.getSession(false), request.getParameter("challenge"),
            request.getParameter("refresh") != null, response);
    }

    @RequestMapping(value="/adminLogout.do", method=RequestMethod.POST)
    public ModelAndView logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            synchronized (session) {
                clearAdminSession(session);
                captcha.clear(session);
            }
        }
        return new ModelAndView("redirect:/adminLoginForm.do");
    }

    private void clearAdminSession(HttpSession session) {
        for (String key : SESSION_KEYS) {
            session.removeAttribute(key);
        }
    }

    private ModelAndView failure(String message) {
        return new ModelAndView("adminLogin", "loginError", message);
    }
}
