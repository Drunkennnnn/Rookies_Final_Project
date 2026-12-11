package stu.admin.board;

import java.util.HashMap;
import java.util.Map;
import javax.annotation.Resource;
import org.springframework.stereotype.Service;

@Service("adminPostService")
public class AdminPostService {
    @Resource(name="adminPostDAO") private AdminPostDAO dao;
    @Resource(name="adminEventOperations") private stu.admin.event.AdminEventOperations events;
    private static final int PAGE_SIZE = 20;
    public String deleteEvent(long postNo) { return events.delete(postNo).getMessage(); }

    private Map<String, Object> params(AdminPostKind kind, String keyword) {
        Map<String, Object> params = new HashMap<String, Object>();
        params.put("kind", kind.name());
        params.put("keyword", keyword == null ? "" : keyword);
        return params;
    }

    public Map<String, Object> list(AdminPostKind kind, String keyword, int requestedPage) {
        Map<String, Object> params = params(kind, keyword);
        int total = dao.count(params);
        int pages = Math.max(1, (int) Math.ceil(total / (double) PAGE_SIZE));
        int page = Math.min(Math.max(1, requestedPage), pages);
        params.put("start", (page - 1) * PAGE_SIZE + 1);
        params.put("end", page * PAGE_SIZE);
        Map<String, Object> model = new HashMap<String, Object>();
        model.put("posts", dao.list(params));
        model.put("total", total);
        model.put("page", page);
        model.put("pages", pages);
        model.put("keyword", params.get("keyword"));
        return model;
    }

    public Map<String, Object> detail(AdminPostKind kind, long postNo) {
        Map<String, Object> params = params(kind, "");
        params.put("postNo", postNo);
        return dao.detail(params);
    }

    public boolean saveQnaAnswer(long postNo,String answer) {
        if (postNo <= 0 || !stu.admin.form.AdminFormValues.html(answer))
            throw new IllegalArgumentException("문의 번호와 답변 내용을 확인해 주세요.");
        Map<String,Object> params=new HashMap<String,Object>();
        params.put("QNA_NO",postNo); params.put("QNA_AN",answer);
        return dao.saveQnaAnswer(params)==1;
    }

    public boolean delete(AdminPostKind kind, long postNo) {
        if (postNo <= 0) throw new IllegalArgumentException("글 번호가 올바르지 않습니다.");
        if (kind == AdminPostKind.EVENT) return events.delete(postNo).isDeleted();
        Map<String, Object> params = params(kind, "");
        params.put("postNo", postNo);
        return dao.delete(params) == 1;
    }
}
