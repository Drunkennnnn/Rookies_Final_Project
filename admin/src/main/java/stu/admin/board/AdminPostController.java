package stu.admin.board;

import stu.admin.csrf.AdminCsrfProtected;

import javax.annotation.Resource;
import javax.servlet.http.HttpSession;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AdminPostController {
    @Resource(name="adminPostService") private AdminPostService service;

    @RequestMapping(value="/adminPosts.do", method=RequestMethod.GET)
    public ModelAndView list(@RequestParam(value="kind", defaultValue="REVIEW") AdminPostKind kind,
            @RequestParam(value="keyword", defaultValue="") String keyword,
            @RequestParam(value="page", defaultValue="1") int page,
            @RequestParam(value="postNo", required=false) Long postNo, HttpSession session) {
        if (session.getAttribute("ADMIN_SESSION_NO") == null)
            return new ModelAndView("redirect:/adminLoginForm.do");
        ModelAndView mv = new ModelAndView("admin/post_list");
        mv.addObject("kind", kind);
        mv.addObject("kinds", AdminPostKind.values());
        mv.addObject("keyword", keyword);
        mv.addObject("page", Math.max(1, page));
        try {
            mv.addAllObjects(service.list(kind, keyword, page));
            if (postNo != null) {
                mv.addObject("selectedPost", service.detail(kind, postNo));
                mv.addObject("detailRequested", true);
            }
        } catch (DataAccessException ex) {
            mv.addObject("loadError", "글을 불러오지 못했습니다. 잠시 후 다시 시도해 주세요.");
        }
        return mv;
    }

    @RequestMapping(value="/adminQnaAnswer.do", method=RequestMethod.POST)
    public ModelAndView answerQna(@RequestParam(value="postNo",required=false) String number,
            @RequestParam(value="QNA_AN",required=false) String answer,
            @RequestParam(value="keyword",defaultValue="") String keyword,
            @RequestParam(value="page",defaultValue="1") int page,
            HttpSession session,RedirectAttributes redirect) {
        if (session.getAttribute("ADMIN_SESSION_NO")==null)
            return new ModelAndView("redirect:/adminLoginForm.do");
        Long postNo=stu.admin.form.AdminFormValues.id(number)?Long.valueOf(number):null;
        String error=null;
        if (postNo==null) error="문의 번호를 확인해 주세요.";
        else if (!stu.admin.form.AdminFormValues.html(answer)) error="답변 내용을 입력해 주세요.";
        else {
            try {
                if (service.saveQnaAnswer(postNo,answer)) {
                    redirect.addAttribute("kind","QNA"); redirect.addAttribute("postNo",postNo);
                    redirect.addAttribute("keyword",keyword); redirect.addAttribute("page",Math.max(1,page));
                    redirect.addFlashAttribute("message","일반 Q&A 답변을 저장했습니다.");
                    return new ModelAndView("redirect:/adminPosts.do");
                }
                error="문의가 없거나 삭제되어 답변을 저장하지 못했습니다.";
            } catch (DataAccessException ex) {
                error="DB 오류로 답변을 저장하지 못했습니다. DB 상태를 확인한 뒤 다시 시도해 주세요.";
            }
        }
        // Kind is fixed by this endpoint, regardless of a submitted kind parameter.
        ModelAndView view=list(AdminPostKind.QNA,keyword,page,postNo,session);
        view.addObject("answerError",error);
        view.addObject("answerValue",answer==null?"":answer);
        view.addObject("answerSubmitted",true);
        return view;
    }

    @stu.admin.login.AdminDeletePasswordRequired
    @AdminCsrfProtected
    @RequestMapping(value="/adminPostDelete.do", method=RequestMethod.POST)
    public ModelAndView delete(@RequestParam("kind") AdminPostKind kind,
            @RequestParam("postNo") long postNo,
            @RequestParam(value="keyword", defaultValue="") String keyword,
            @RequestParam(value="page", defaultValue="1") int page,
            HttpSession session, RedirectAttributes redirect) {
        if (session.getAttribute("ADMIN_SESSION_NO") == null)
            return new ModelAndView("redirect:/adminLoginForm.do");
        String message;
        try {
            message = postNo <= 0 ? "글 번호가 올바르지 않습니다."
                : kind == AdminPostKind.EVENT ? service.deleteEvent(postNo)
                : service.delete(kind, postNo) ? "글을 삭제했습니다." : "이미 삭제되었거나 존재하지 않는 글입니다.";
        } catch (DataAccessException ex) {
            message = kind != AdminPostKind.EVENT ? "글을 삭제하지 못했습니다. 다시 시도해 주세요."
                : ex instanceof org.springframework.dao.DataIntegrityViolationException
                    ? "연결된 기록이 있어 이벤트를 삭제하지 못했습니다."
                    : "DB 오류로 삭제 결과를 확인하지 못했습니다. 목록과 DB 상태를 확인해 주세요.";
        } catch (org.springframework.transaction.TransactionException ex) {
            if (kind != AdminPostKind.EVENT) throw ex;
            message = "DB 오류로 삭제 결과를 확인하지 못했습니다. 목록과 DB 상태를 확인해 주세요.";
        } catch (IllegalStateException ex) {
            if (kind != AdminPostKind.EVENT) throw ex;
            message = "삭제 건수가 일치하지 않아 DB 변경을 취소했습니다.";
        }
        redirect.addAttribute("kind", kind.name());
        redirect.addAttribute("keyword", keyword);
        redirect.addAttribute("page", Math.max(1, page));
        redirect.addFlashAttribute("message", message);
        return new ModelAndView("redirect:/adminPosts.do");
    }
}
