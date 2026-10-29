package stu.admin.comment;

import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Repository;
import stu.common.dao.AbstractDao;

@Repository("adminCommentDao")
public class AdminCommentDao extends AbstractDao {
    public boolean targetExists(Map<String,Object> params) {
        return ((Number) selectOne("adminComment.target", params)).intValue() > 0;
    }
    public List<Map<String,Object>> list(Map<String,Object> params) {
        return selectList("adminComment.list", params);
    }
    public void create(Map<String,Object> params) {
        insert("adminComment.create", params);
    }
    public int edit(Map<String,Object> params) {
        return (Integer) update("adminComment.edit", params);
    }
    public int remove(Map<String,Object> params) {
        return (Integer) delete("adminComment.remove", params);
    }
}
