package stu.admin.login;

import java.util.Map;

public interface AdminLoginService {
    // Requests without a server-validated CAPTCHA cannot bypass the account threshold.
    default Map<String, Object> authenticate(String loginId, String password) {
        return authenticate(loginId, password, false);
    }

    // captchaVerified comes only from server-side session validation, never an HTTP flag.
    // Returns only the four session identifiers, never the account/password row.
    Map<String, Object> authenticate(String loginId, String password, boolean captchaVerified);
}
