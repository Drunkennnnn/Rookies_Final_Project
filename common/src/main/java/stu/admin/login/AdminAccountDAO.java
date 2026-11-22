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

    public Map<String, Object> findLoginStateForUpdate(Map<String, Object> credentials) {
        // Acquire the row first, then read a fresh statement snapshot after any lock wait.
        Object locked = sqlSession.selectOne("adminAccount.lockLoginAccount", credentials);
        return locked == null ? null : sqlSession.selectOne("adminAccount.findLoginState", credentials);
    }

    public boolean matchesPassword(Map<String, Object> credentials) {
        Integer matched = sqlSession.selectOne("adminAccount.matchesPassword", credentials);
        return matched != null && matched == 1;
    }

    public boolean matchesDeletePassword(Map<String,Object> credentials) {
        Integer matched = sqlSession.selectOne("adminAccount.matchesDeletePassword", credentials);
        return matched != null && matched == 1;
    }

    public int recordLoginFailure(Map<String, Object> failure) {
        return sqlSession.update("adminAccount.recordLoginFailure", failure);
    }

    public int updateLastLogin(Object adminNo) {
        return sqlSession.update("adminAccount.updateLastLogin", adminNo);
    }
}
