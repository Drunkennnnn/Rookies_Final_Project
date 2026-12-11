package stu.admin.login;

import java.util.HashMap;
import java.util.Map;
import javax.annotation.Resource;
import org.springframework.stereotype.Service;

@Service("adminDeletePasswordService")
public class AdminDeletePasswordService {
    @Resource(name="adminAccountDAO") private AdminAccountDAO accounts;

    public boolean verify(Object sessionAdminNo, String password) {
        if (sessionAdminNo == null || password == null || password.isEmpty() || password.length() > 100)
            return false;
        Map<String,Object> credentials = new HashMap<String,Object>();
        credentials.put("adminNo", sessionAdminNo);
        credentials.put("password", password);
        // This check never changes login failure counters, lockout state, or last login time.
        return accounts.matchesDeletePassword(credentials);
    }
}
