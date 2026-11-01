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
    public int count(Map<String,Object> p) { return ((Number)selectOne("adminGoods.count",p)).intValue(); }
    public int deleteOwnerSchema() { return ((Number)selectOne("adminGoods.deleteOwnerSchema",null)).intValue(); }
    public List<Map<String,Object>> deleteTables() { return selectList("adminGoods.deleteTables",null); }
    public List<Map<String,Object>> deleteForeignKeys() { return selectList("adminGoods.deleteForeignKeys",null); }
    @SuppressWarnings("unchecked")
    public Map<String,Object> lockForDelete(Map<String,Object> p) { return (Map<String,Object>)selectOne("adminGoods.lockForDelete",p); }
    public List<Map<String,Object>> lockOptionsForDelete(Map<String,Object> p) { return selectList("adminGoods.lockOptionsForDelete",p); }
    public List<Map<String,Object>> lockImagesForDelete(Map<String,Object> p) { return selectList("adminGoods.lockImagesForDelete",p); }
    @SuppressWarnings("unchecked")
    public Map<String,Object> deleteReferences(Map<String,Object> p) { return (Map<String,Object>)selectOne("adminGoods.deleteReferences",p); }
    public int removeImages(Map<String,Object> p) { return ((Number)delete("goods.deleteFile",p)).intValue(); }
    public int removeOptions(Map<String,Object> p) { return ((Number)delete("goods.attributeDelete",p)).intValue(); }
    public int removeProduct(Map<String,Object> p) { return ((Number)delete("adminGoods.removeProduct",p)).intValue(); }
    public void create(Map<String,Object> p) { insert("goods.goodsInsert",p); }
    public int save(Map<String,Object> p) { return ((Number) update("goods.updateGoods",p)).intValue(); }
    public void thumbnail(Map<String,Object> p) { update("goods.updateGoodsThumbnail",p); }
    public int state(Map<String,Object> p) { return ((Number) update("goods.deleteGoods",p)).intValue(); }
    public void replaceImages(Map<String,Object> p) {
        delete("goods.deleteFile",p);
        if (!String.valueOf(p.get("UPLOAD_SAVE_NAME")).isEmpty()) insert("goods.insertFile",p);
    }
    @SuppressWarnings("unchecked")
    public Map<String,Object> lock(Map<String,Object> p) { return (Map<String,Object>) selectOne("adminGoods.lock",p); }
    public List<Map<String,Object>> options(Map<String,Object> p) { return selectList("adminGoods.options",p); }
    public void option(Map<String,Object> p) { insert("goods.attributeInsert",p); }
    public void stock(Map<String,Object> p) { update("adminGoods.stock",p); }
    public List<Map<String,Object>> questions(Map<String,Object> p) { return selectList("adminGoods.questions",p); }
    public Object questionProduct(Map<String,Object> p) { return selectOne("goods.selectGoodsQnaGoodsNo",p); }
    public int answer(Map<String,Object> p) { return ((Number) update("goods.updateGoodsQna",p)).intValue(); }
}
