package stu.admin.login;

import java.util.Map;
import javax.annotation.Resource;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.stereotype.Repository;

@Repository("adminAccountDAO")
public class AdminAccountDAO {
    // Isolated template avoids existing JDBC result-table logging of plaintext passwords.
    @Resource(name="adminAccountSqlSessionTemplate")
    private SqlSessionTemplate sqlSession;

    public Map<String, Object> findByCredentials(Map<String, Object> credentials) {
        return sqlSession.selectOne("adminAccount.findByCredentials", credentials);
    }

    public int updateLastLogin(Object adminNo) {
        return sqlSession.update("adminAccount.updateLastLogin", adminNo);
    }
}
