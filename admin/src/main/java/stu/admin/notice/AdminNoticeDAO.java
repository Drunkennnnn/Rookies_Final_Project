package stu.admin.notice;

import java.util.Map;
import org.springframework.stereotype.Repository;
import stu.common.dao.AbstractDao;

/** Administrator author storage; customer reads and legacy writes stay unchanged. */
@Repository("adminNoticeDAO")
public class AdminNoticeDAO extends AbstractDao {
    public void insertNotice(Map<String, Object> map) {
        insert("adminNotice.insertNotice", map);
    }
    @SuppressWarnings("unchecked")
    public Map<String,Object> detail(Map<String,Object> p) { return (Map<String,Object>) selectOne("adminNotice.detail",p); }
    public int save(Map<String,Object> p) { return ((Number) update("notice.updateNotice",p)).intValue(); }
    public int remove(Map<String,Object> p) { return ((Number) update("notice.deleteNotice",p)).intValue(); }
}
