package stu.admin.board;

import java.util.List;
import java.util.Map;
import javax.annotation.Resource;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.stereotype.Repository;

@Repository("adminPostDAO")
public class AdminPostDAO {
    @Resource(name="sqlSessionTemplate") private SqlSessionTemplate sqlSession;

    public int count(Map<String, Object> params) {
        return sqlSession.selectOne("adminPost.count", params);
    }
    public List<Map<String, Object>> list(Map<String, Object> params) {
        return sqlSession.selectList("adminPost.list", params);
    }
    public Map<String, Object> detail(Map<String, Object> params) {
        return sqlSession.selectOne("adminPost.detail", params);
    }
    public int saveQnaAnswer(Map<String,Object> params) {
        return sqlSession.update("qna.updateQna",params);
    }
    public int delete(Map<String, Object> params) {
        return sqlSession.delete("adminPost.delete", params);
    }
}
