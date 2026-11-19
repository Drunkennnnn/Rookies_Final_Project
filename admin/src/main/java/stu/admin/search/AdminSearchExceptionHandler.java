package stu.admin.search;

import javax.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;

@ControllerAdvice(basePackages={"stu.admin.main", "stu.admin.coupon"})
public class AdminSearchExceptionHandler {
    @ExceptionHandler(AdminListSearch.InvalidSearchException.class)
    public ModelAndView invalidSearch(AdminListSearch.InvalidSearchException error,
            HttpServletResponse response) {
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        ModelAndView mv = new ModelAndView("jsonView");
        mv.addObject("validationError", true);
        mv.addObject("message", error.getMessage());
        return mv;
    }
}
