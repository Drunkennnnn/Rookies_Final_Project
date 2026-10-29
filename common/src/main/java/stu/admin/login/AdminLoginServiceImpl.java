package stu.admin.login;

import java.util.HashMap;
import java.util.Map;
import javax.annotation.Resource;
import org.springframework.stereotype.Service;

@Service("adminLoginService")
public class AdminLoginServiceImpl implements AdminLoginService {
    @Resource(name="adminAccountDAO")
    private AdminAccountDAO adminAccountDAO;

    @Override
    public Map<String, Object> authenticate(String loginId, String password) {
        if (loginId == null || !loginId.matches("[a-z0-9][a-z0-9_.-]{0,49}")
                || password == null || password.isEmpty() || password.length() > 100) {
            return null;
        }
        Map<String, Object> credentials = new HashMap<String, Object>();
        credentials.put("loginId", loginId);
        credentials.put("password", password);
        Map<String, Object> account = adminAccountDAO.findByCredentials(credentials);
        // Preserve the documented training plaintext comparison (no trim/case conversion).
        if (account == null || !"Y".equals(account.get("ACTIVE_YN"))
                || !"ADMIN".equals(account.get("ADMIN_ROLE"))) {
            return null;
        }
        Object number = account.get("ADMIN_NO");
        if (number == null || account.get("LOGIN_ID") == null || account.get("ADMIN_NAME") == null
                || adminAccountDAO.updateLastLogin(number) != 1) {
            return null;
        }
        Map<String, Object> identity = new HashMap<String, Object>();
        identity.put("ADMIN_SESSION_NO", number);
        identity.put("ADMIN_SESSION_ID", account.get("LOGIN_ID"));
        identity.put("ADMIN_SESSION_NAME", account.get("ADMIN_NAME"));
        identity.put("ADMIN_SESSION_ROLE", account.get("ADMIN_ROLE"));
        return identity;
    }
}
