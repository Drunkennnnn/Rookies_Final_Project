package stu.admin.login;

import java.util.Map;
import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;

@Controller
public class AdminLoginController {
    private static final String[] SESSION_KEYS = {
        "ADMIN_SESSION_NO", "ADMIN_SESSION_ID", "ADMIN_SESSION_NAME", "ADMIN_SESSION_ROLE"
    };

    @Resource(name="adminLoginService")
    private AdminLoginService adminLoginService;

    @RequestMapping(value="/adminLoginForm.do", method=RequestMethod.GET)
    public ModelAndView loginForm() {
        return new ModelAndView("adminLogin");
    }

    @RequestMapping(value="/adminLoginAction.do", method=RequestMethod.POST)
    public ModelAndView loginAction(HttpServletRequest request) {
        HttpSession session = request.getSession();
        // Serialize duplicate submissions in this JVM without rotating the session ID.
        synchronized (session) {
            clearAdminSession(session);
            Map<String, Object> identity;
            try {
                identity = adminLoginService.authenticate(
                    request.getParameter("loginId"), request.getParameter("password"));
            } catch (DataAccessException ex) {
                // Do not expose SQL, account rows or credentials in the model/log.
                return failure("로그인 처리 중 오류가 발생했습니다. 잠시 후 다시 시도해 주세요.");
            }
            if (identity == null) {
                return failure("아이디와 비밀번호를 확인해 주세요. 활성 계정만 로그인할 수 있습니다.");
            }
            for (String key : SESSION_KEYS) {
                session.setAttribute(key, identity.get(key));
            }
            return new ModelAndView("redirect:/adminMain.do");
        }
    }

    @RequestMapping(value="/adminLogout.do", method=RequestMethod.POST)
    public ModelAndView logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            synchronized (session) {
                clearAdminSession(session);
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
