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
}
