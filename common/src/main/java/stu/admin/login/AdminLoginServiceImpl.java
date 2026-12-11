package stu.admin.login;

import java.util.HashMap;
import java.util.Map;
import javax.annotation.Resource;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service("adminLoginService")
public class AdminLoginServiceImpl implements AdminLoginService {
    private static final int FAILURE_LIMIT = 5;
    private static final int CAPTCHA_THRESHOLD = 3;
    private static final int LOCK_SECONDS = 30 * 60;

    @Resource(name="adminAccountDAO")
    private AdminAccountDAO adminAccountDAO;
    @Resource(name="adminAccountTransactionTemplate")
    private TransactionTemplate loginTransactions;

    @Override
    public Map<String, Object> authenticate(String loginId, String password, final boolean captchaVerified) {
        if (loginId == null || !loginId.matches("[a-z0-9][a-z0-9_.-]{0,49}")
                || password == null || password.isEmpty() || password.length() > 100) {
            return null;
        }
        final Map<String, Object> credentials = new HashMap<String, Object>();
        credentials.put("loginId", loginId);
        credentials.put("password", password);
        Attempt attempt = loginTransactions.execute(status -> checkAccount(credentials, captchaVerified));
        // Throw after commit: throwing inside the callback would roll back the fifth failure.
        if (attempt.retryAfterSeconds > 0) {
            throw new AdminLoginLockedException(attempt.retryAfterSeconds);
        }
        if (attempt.captchaRequired) {
            throw new AdminLoginCaptchaRequiredException();
        }
        return attempt.identity;
    }

    private Attempt checkAccount(Map<String, Object> credentials, boolean captchaVerified) {
        Map<String, Object> account = adminAccountDAO.findLoginStateForUpdate(credentials);
        if (account == null || !"Y".equals(account.get("ACTIVE_YN"))
                || !"ADMIN".equals(account.get("ADMIN_ROLE"))
                || account.get("ADMIN_NO") == null || account.get("LOGIN_ID") == null
                || account.get("ADMIN_NAME") == null) {
            return new Attempt(null, 0, false);
        }
        if (number(account, "LOGIN_LOCKED") == 1) {
            return new Attempt(null, Math.max(1, number(account, "RETRY_AFTER_SECONDS")), false);
        }
        int previousFailures = number(account, "LOGIN_LOCK_EXPIRED") == 1
                ? 0 : number(account, "LOGIN_FAIL_COUNT");
        if (previousFailures >= CAPTCHA_THRESHOLD && !captchaVerified) {
            // No password comparison query is executed until the challenge is verified.
            return new Attempt(null, 0, true);
        }
        if (!adminAccountDAO.matchesPassword(credentials)) {
            int failures = Math.min(FAILURE_LIMIT, previousFailures + 1);
            Map<String, Object> failure = new HashMap<String, Object>();
            failure.put("adminNo", account.get("ADMIN_NO"));
            failure.put("failureCount", failures);
            if (adminAccountDAO.recordLoginFailure(failure) != 1) {
                throw new DataRetrievalFailureException("Could not record administrator login outcome");
            }
            return new Attempt(null, failures >= FAILURE_LIMIT ? LOCK_SECONDS : 0,
                failures >= CAPTCHA_THRESHOLD && failures < FAILURE_LIMIT);
        }
        // Same plaintext comparison as before, performed by the private bound SQL.
        if (adminAccountDAO.updateLastLogin(account.get("ADMIN_NO")) != 1) {
            return new Attempt(null, 0, false);
        }
        Map<String, Object> identity = new HashMap<String, Object>();
        identity.put("ADMIN_SESSION_NO", account.get("ADMIN_NO"));
        identity.put("ADMIN_SESSION_ID", account.get("LOGIN_ID"));
        identity.put("ADMIN_SESSION_NAME", account.get("ADMIN_NAME"));
        identity.put("ADMIN_SESSION_ROLE", account.get("ADMIN_ROLE"));
        return new Attempt(identity, 0, false);
    }

    private int number(Map<String, Object> account, String key) {
        Object value = account.get(key);
        if (!(value instanceof Number)) {
            throw new DataRetrievalFailureException("Invalid administrator login state");
        }
        return ((Number) value).intValue();
    }

    private static final class Attempt {
        final Map<String, Object> identity;
        final int retryAfterSeconds;
        final boolean captchaRequired;
        Attempt(Map<String, Object> identity, int retryAfterSeconds, boolean captchaRequired) {
            this.identity = identity;
            this.retryAfterSeconds = retryAfterSeconds;
            this.captchaRequired = captchaRequired;
        }
    }
}
