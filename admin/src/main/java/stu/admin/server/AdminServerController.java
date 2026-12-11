package stu.admin.server;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;
import stu.common.login.LoginRequired;

@LoginRequired(LoginRequired.Identity.ADMIN)
@Controller
public class AdminServerController {
    @RequestMapping(value="/checkPing.do", method=RequestMethod.GET)
    public ModelAndView command(ModelAndView mv, HttpServletRequest req, HttpServletResponse resp) {
        mv.setViewName("admin/server");
        mv.addObject("out", "");
        String[] checks = req.getParameterValues("check");
        if (checks == null) {
            return mv;
        }
        if (checks.length != 1 || !"status".equals(checks[0])) {
            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            mv.addObject("out", "잘못된 상태 확인 요청입니다.");
            return mv;
        }
        try {
            mv.addObject("out", readStatus());
        } catch (SecurityException e) {
            resp.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            mv.addObject("out", "서버 상태를 확인할 수 없습니다. JVM 상태 조회 권한을 확인해 주세요.");
        }
        return mv;
    }

    protected String readStatus() {
        return new AdminServerStatus().read();
    }
}