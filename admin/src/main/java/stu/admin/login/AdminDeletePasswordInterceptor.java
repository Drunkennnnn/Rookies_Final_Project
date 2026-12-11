package stu.admin.login;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Resource;
import javax.servlet.http.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.handler.HandlerInterceptorAdapter;

public class AdminDeletePasswordInterceptor extends HandlerInterceptorAdapter {
    @Resource(name="adminDeletePasswordService") private AdminDeletePasswordService service;
    private static final ObjectMapper JSON = new ObjectMapper();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        if (!(handler instanceof HandlerMethod)
                || ((HandlerMethod)handler).getMethodAnnotation(AdminDeletePasswordRequired.class) == null)
            return true;
        response.setHeader("Cache-Control","no-store");
        if (!"POST".equals(request.getMethod())) {
            response.setHeader("Allow","POST");
            return reject(response,405,"POST 요청으로 다시 시도해 주세요.");
        }
        HttpSession session = request.getSession(false);
        Object adminNo = session == null ? null : session.getAttribute("ADMIN_SESSION_NO");
        if (adminNo == null || !"ADMIN".equals(session.getAttribute("ADMIN_SESSION_ROLE")))
            return reject(response,401,"관리자로 다시 로그인해 주세요.");
        String[] passwords = request.getParameterValues("adminDeletePassword");
        if (passwords == null || passwords.length != 1 || passwords[0] == null
                || passwords[0].isEmpty() || passwords[0].length() > 100)
            return reject(response,403,"현재 관리자 비밀번호를 입력해 주세요.");
        try {
            if (service.verify(adminNo,passwords[0])) return true;
            return reject(response,403,"비밀번호가 올바르지 않거나 사용할 수 없는 관리자 계정입니다.");
        } catch (org.springframework.dao.DataAccessException | org.springframework.transaction.TransactionException ex) {
            return reject(response,503,"인증 정보를 확인할 수 없어 삭제를 중단했습니다. 잠시 후 다시 시도해 주세요.");
        }
    }

    @Override
    public void postHandle(HttpServletRequest request, HttpServletResponse response, Object handler,
            org.springframework.web.servlet.ModelAndView view) throws Exception {
        if (!(handler instanceof HandlerMethod)
                || ((HandlerMethod)handler).getMethodAnnotation(AdminDeletePasswordRequired.class) == null
                || !"XMLHttpRequest".equals(request.getHeader("X-Requested-With"))
                || view == null || view.getViewName() == null || !view.getViewName().startsWith("redirect:/"))
            return;
        String path = view.getViewName().substring("redirect:".length());
        org.springframework.web.util.UriComponentsBuilder target =
            org.springframework.web.util.UriComponentsBuilder.fromPath(request.getContextPath() + path);
        for (Map.Entry<String,Object> attribute : view.getModel().entrySet())
            target.queryParam(attribute.getKey(), attribute.getValue());
        String url = target.build().encode("UTF-8").toUriString();
        // Save flash messages without fetching the destination twice.
        org.springframework.web.servlet.FlashMap flash =
            org.springframework.web.servlet.support.RequestContextUtils.getOutputFlashMap(request);
        if (flash != null && !flash.isEmpty()) {
            org.springframework.web.util.UriComponents destination =
                org.springframework.web.util.UriComponentsBuilder.fromUriString(url).build();
            flash.setTargetRequestPath(destination.getPath());
            flash.addTargetRequestParams(destination.getQueryParams());
            org.springframework.web.servlet.FlashMapManager manager =
                org.springframework.web.servlet.support.RequestContextUtils.getFlashMapManager(request);
            if (manager == null) throw new IllegalStateException("FlashMapManager is unavailable");
            manager.saveOutputFlashMap(flash,request,response);
        }
        view.clear();
        response.setContentType("application/json;charset=UTF-8");
        Map<String,Object> body = new LinkedHashMap<String,Object>();
        body.put("redirectUrl",url);
        JSON.writeValue(response.getWriter(),body);
    }

    private boolean reject(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        Map<String,Object> body = new LinkedHashMap<String,Object>();
        body.put("deleteAuthenticationError",true);
        body.put("message",message);
        JSON.writeValue(response.getWriter(),body);
        return false;
    }
}
