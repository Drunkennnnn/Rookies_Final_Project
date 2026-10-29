package stu.admin.login;

import java.util.Map;

public interface AdminLoginService {
    // Returns only the four session identifiers, never the account/password row.
    Map<String, Object> authenticate(String loginId, String password);
}
