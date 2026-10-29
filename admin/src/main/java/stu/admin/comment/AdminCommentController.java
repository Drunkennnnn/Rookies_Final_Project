package stu.admin.comment;

import java.util.HashMap;
import java.util.Map;
import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;

/** Admin-only operational comments; customer answers and claim state are untouched. */
@Controller
public class AdminCommentController {
    @Resource(name="adminCommentDao") private AdminCommentDao dao;

    @RequestMapping(value="/admin/comments.do", method=RequestMethod.GET)
    public ModelAndView list(HttpServletRequest request, HttpServletResponse response) {
        return handle(request, response, false);
    }

    @RequestMapping(value="/admin/comments.do", method=RequestMethod.POST)
    public ModelAndView save(HttpServletRequest request, HttpServletResponse response) {
        return handle(request, response, true);
    }

    private ModelAndView handle(HttpServletRequest request, HttpServletResponse response, boolean write) {
        ModelAndView mv = new ModelAndView("jsonView");
        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("ADMIN_SESSION_NO") == null)
            return error(mv, response, 401, "관리자 로그인이 필요합니다.");
        Map<String,Object> params = new HashMap<String,Object>();
        String type = request.getParameter("target_type");
        String target = request.getParameter("target_no");
        if (!("ORDER".equals(type) || "AS".equals(type)) || !id(target))
            return error(mv, response, 400, "댓글 대상이 올바르지 않습니다.");
        params.put("target_type", type);
        params.put("target_no", target);
        params.put("author_no", session.getAttribute("ADMIN_SESSION_NO"));
        try {
            if (!dao.targetExists(params)) return error(mv, response, 404, "댓글 대상을 찾을 수 없습니다.");
            if (write) {
                String action = request.getParameter("action");
                String comment = request.getParameter("comment_no");
                String content = request.getParameter("content");
                if (!("create".equals(action) || "edit".equals(action) || "remove".equals(action)))
                    return error(mv, response, 400, "댓글 작업을 확인해 주세요.");
                if (!"create".equals(action) && !id(comment))
                    return error(mv, response, 400, "댓글 번호를 확인해 주세요.");
                // Intentional lab behavior: retain HTML for the stored-XSS exercise.
                if (!"remove".equals(action) && (content == null || content.trim().isEmpty() || content.length() > 1000))
                    return error(mv, response, 400, "댓글은 1~1000자로 입력해 주세요.");
                params.put("comment_no", comment);
                params.put("content", content);
                params.put("author_name", session.getAttribute("ADMIN_SESSION_NAME"));
                if ("create".equals(action)) dao.create(params);
                else if (("edit".equals(action) ? dao.edit(params) : dao.remove(params)) == 0)
                    return error(mv, response, 404, "직접 작성한 댓글이 없거나 이미 삭제되었습니다.");
                mv.addObject("message", "댓글을 저장했습니다.");
            }
            // A separate read keeps a failed refresh from being mistaken for a failed write.
        } catch (DataAccessException ex) {
            return error(mv, response, 503, "댓글 저장소를 사용할 수 없습니다. DB 설치 상태와 반영 여부를 확인해 주세요.");
        }
        if (!write) {
            try { mv.addObject("comments", dao.list(params)); }
            catch (DataAccessException ex) {
                return error(mv, response, 503, "댓글을 불러올 수 없습니다. DB 설치 상태를 확인해 주세요.");
            }
        }
        mv.addObject("ok", true);
        return mv;
    }

    private boolean id(String value) { return value != null && value.matches("[1-9][0-9]{0,17}"); }
    private ModelAndView error(ModelAndView mv, HttpServletResponse response, int status, String message) {
        response.setStatus(status);
        mv.addObject("ok", false);
        mv.addObject("message", message);
        return mv;
    }
}
