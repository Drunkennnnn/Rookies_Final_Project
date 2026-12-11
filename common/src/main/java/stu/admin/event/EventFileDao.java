package stu.admin.event;

import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Repository;
import stu.common.dao.AbstractDao;

@Repository("eventFileDao")
public class EventFileDao extends AbstractDao {
    public List<Map<String,Object>> list(Map<String,Object> parameters) {
        return selectList("eventFile.list",parameters);
    }
    @SuppressWarnings("unchecked")
    public Map<String,Object> find(Map<String,Object> parameters) {
        return (Map<String,Object>) selectOne("eventFile.find",parameters);
    }
    public Object lockEvent(Object eventNo) { return selectOne("eventFile.lockEvent",eventNo); }
    public Object nextId() { return selectOne("eventFile.nextId"); }
    public int add(Map<String,Object> parameters) { return ((Number)insert("eventFile.add",parameters)).intValue(); }
    public int deleteAttachments(Object eventNo) { return ((Number)delete("eventFile.deleteAttachments",eventNo)).intValue(); }
    public int deleteEvent(Object eventNo) { return ((Number)delete("eventFile.deleteEvent",eventNo)).intValue(); }
}
