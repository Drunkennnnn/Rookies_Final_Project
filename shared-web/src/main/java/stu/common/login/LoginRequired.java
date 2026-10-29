package stu.common.login;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Marks existing customer/admin workflows that need a logged-in identity. */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
public @interface LoginRequired {
    Identity value() default Identity.CUSTOMER;

    enum Identity {
        CUSTOMER("SESSION_NO", "/loginForm.do"),
        ADMIN("ADMIN_SESSION_NO", "/adminLoginForm.do"),
        // Deliberate lab scenario: any logged-in identity, without an admin role check.
        SIGNED_IN("SESSION_NO", "/loginForm.do");

        final String sessionKey;
        final String loginPath;

        Identity(String sessionKey, String loginPath) {
            this.sessionKey = sessionKey;
            this.loginPath = loginPath;
        }
    }
}
