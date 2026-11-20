package stu.admin.login;

/** Raised only after the transaction recording the lock has committed. */
public class AdminLoginLockedException extends RuntimeException {
    private static final long serialVersionUID = 1L;
    private final int retryAfterSeconds;

    public AdminLoginLockedException(int retryAfterSeconds) {
        super("Administrator login temporarily locked");
        this.retryAfterSeconds = Math.max(1, retryAfterSeconds);
    }

    public int getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
