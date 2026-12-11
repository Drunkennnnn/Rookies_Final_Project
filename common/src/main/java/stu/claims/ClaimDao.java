package stu.claims;

import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Repository;
import stu.common.dao.AbstractDao;

@Repository("claimDao")
@SuppressWarnings("unchecked")
public class ClaimDao extends AbstractDao {
    public Map<String,Object> one(String id, Map<String,Object> p) {
        return (Map<String,Object>) selectOne("claims." + id, p);
    }
    public List<Map<String,Object>> list(String id, Map<String,Object> p) {
        return (List<Map<String,Object>>) selectList("claims." + id, p);
    }
    public void write(String id, Map<String,Object> p) {
        int rows = ((Number) update("claims." + id, p)).intValue();
        if (rows != 1) throw new IllegalStateException("처리 충돌: 반영된 행 수를 확인해 주세요.");
    }
}
