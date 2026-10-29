package stu.admin.event;

import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Repository;
import stu.common.dao.AbstractDao;

@Repository("eventFileDao")
public class EventFileDao extends AbstractDao {
    @SuppressWarnings("unchecked")
    public List<Map<String,Object>> list(Map<String,Object> parameters) {
        return (List<Map<String,Object>>) selectList("eventFile.list", parameters);
    }
    @SuppressWarnings("unchecked")
    public Map<String,Object> find(Map<String,Object> parameters) {
        return (Map<String,Object>) selectOne("eventFile.find", parameters);
    }
    public boolean eventExists(Object eventNo) {
        return ((Number) selectOne("eventFile.eventExists", eventNo)).intValue() == 1;
    }
    public void add(Map<String,Object> parameters) { insert("eventFile.add", parameters); }
}
