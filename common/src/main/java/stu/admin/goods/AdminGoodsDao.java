package stu.admin.goods;

import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Repository;
import stu.common.dao.AbstractDao;

/** Admin reads include hidden products and never increment storefront views. */
@Repository("adminGoodsDao")
public class AdminGoodsDao extends AbstractDao {
    public List<Map<String,Object>> list(Map<String,Object> parameters) {
        return selectList("admin.goods_list", parameters);
    }

    @SuppressWarnings("unchecked")
    public Map<String,Object> edit(Map<String,Object> parameters) {
        return (Map<String,Object>) selectOne("admin.goods_edit", parameters);
    }
}
