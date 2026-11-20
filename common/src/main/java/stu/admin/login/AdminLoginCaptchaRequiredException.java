package stu.admin.login;

/** Returned after commit so the third/fourth password failure is retained. */
public class AdminLoginCaptchaRequiredException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public AdminLoginCaptchaRequiredException() {
        super("Administrator login requires CAPTCHA verification");
    }
}
