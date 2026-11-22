package stu.admin.notice;

import stu.admin.csrf.AdminCsrfProtected;
import static stu.admin.form.AdminFormValues.*;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import stu.common.common.CommandMap;
import stu.common.login.LoginRequired;

// Preserve the existing identity policy; this task does not strengthen authorization.
@LoginRequired(LoginRequired.Identity.SIGNED_IN)
@Controller
public class AdminNoticeController {
    @Resource(name="adminNoticeDAO") private AdminNoticeDAO dao;
    @RequestMapping(value="/notice/openNoticeWrite.do")
    public ModelAndView openNoticeWrite() { return form(new HashMap<String,Object>(),false,null); }
    @RequestMapping(value="/notice/openNoticeUpdate.do")
    public ModelAndView openNoticeUpdate(CommandMap p,RedirectAttributes redirect) {
        if (!id(p.get("NOTICE_NO"))) return list(redirect,"공지 번호를 확인해 주세요.");
        Map<String,Object> notice=dao.detail(p.getMap());
        if (notice==null) return list(redirect,"공지사항이 없거나 삭제되었습니다.");
        notice.put("NOTICE_CONTENT",text(notice.get("NOTICE_CONTENT")));
        return form(notice,true,null);
    }
    @RequestMapping(value="/notice/insertNotice.do")
    public ModelAndView insertNotice(CommandMap p,HttpServletRequest request,RedirectAttributes redirect) {
        Map<String,Object> input=p.getMap(); Map<String,String> errors=validate(input,false);
        if (!errors.isEmpty()) return form(input,false,errors);
        HttpSession session=request.getSession(false);
        input.put("ADMIN_NO",session==null?null:session.getAttribute("ADMIN_SESSION_NO"));
        input.put("MEMBER_NO",null); // Keep the existing author identity contract.
        dao.insertNotice(input);
        return list(redirect,"공지사항을 등록했습니다.");
    }
    @AdminCsrfProtected
    @RequestMapping(value="/notice/updateNotice.do")
    public ModelAndView updateNotice(CommandMap p,RedirectAttributes redirect) {
        Map<String,Object> input=p.getMap(); Map<String,String> errors=validate(input,true);
        if (errors.isEmpty() && dao.detail(input)==null) errors.put("NOTICE_NO","공지사항이 없거나 삭제되었습니다.");
        if (!errors.isEmpty()) return form(input,true,errors);
        if (dao.save(input)!=1) return list(redirect,"공지사항이 없거나 삭제되었습니다.");
        return list(redirect,"공지사항을 수정했습니다.");
    }
    @stu.admin.login.AdminDeletePasswordRequired
    @AdminCsrfProtected
    @RequestMapping(value="/notice/deleteNotice.do")
    public ModelAndView deleteNotice(CommandMap p,RedirectAttributes redirect) {
        if (!id(p.get("NOTICE_NO"))) return list(redirect,"공지 번호를 확인해 주세요.");
        return list(redirect,dao.remove(p.getMap())==1?"공지사항을 삭제했습니다.":"이미 삭제되었거나 존재하지 않는 공지입니다.");
    }
    private Map<String,String> validate(Map<String,Object> input,boolean modify) {
        Map<String,String> errors=errors(); required(errors,input,"NOTICE_TITLE","제목");
        if (!html(input.get("NOTICE_CONTENT"))) errors.put("NOTICE_CONTENT","공지 내용을 입력해 주세요.");
        if (modify && !id(input.get("NOTICE_NO"))) errors.put("NOTICE_NO","공지 번호를 확인해 주세요.");
        return errors;
    }
    private ModelAndView form(Map<String,Object> input,boolean modify,Map<String,String> errors) {
        ModelAndView view=new ModelAndView("admin/notice_form");
        view.addObject("form",redisplay(input,errors)); view.addObject("modify",modify); view.addObject("errors",errors);
        view.addObject("formTitle",modify?"공지사항 수정":"공지사항 등록"); return view;
    }
    private ModelAndView list(RedirectAttributes redirect,String message) {
        redirect.addFlashAttribute("message",message);
        ModelAndView view=new ModelAndView("redirect:/adminPosts.do"); view.addObject("kind","NOTICE"); return view;
    }
}
