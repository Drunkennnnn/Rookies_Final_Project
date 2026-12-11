-- Bind-only PL/SQL. No hardcoded account, password, substitution or auto-COMMIT.
-- SQL Developer: execute the DECLARE...END block as a statement (Ctrl+Enter)
-- and supply VARCHAR2 input binds in its dialog. Do not use Run Script/F5.
-- JDBC/OCI: bind input strings by name using the client's bind API;
-- omit the trailing slash when submitting through JDBC.
-- SQL*Plus/SQLcl: prepopulate the three VARCHAR2 host binds in a trusted client.
-- Never paste credentials into a versioned script or command line.
-- Inputs: :seed_login_id, :seed_password, :seed_name
-- If an ID exists, raise -20011 and leave the existing row untouched.
DECLARE
    v_login ADMIN_ACCOUNT.LOGIN_ID%TYPE := :seed_login_id;
    v_password ADMIN_ACCOUNT.ADMIN_PASSWD%TYPE := :seed_password;
    v_name ADMIN_ACCOUNT.ADMIN_NAME%TYPE := :seed_name;
    n NUMBER;
BEGIN
    IF v_login IS NULL OR
       NOT REGEXP_LIKE(v_login, '^[a-z0-9][a-z0-9_.-]{0,49}$', 'c') OR
       v_password IS NULL OR TRIM(v_name) IS NULL THEN
        RAISE_APPLICATION_ERROR(-20010, 'Required input missing or login ID invalid.');
    END IF;
    SELECT COUNT(*) INTO n FROM ADMIN_ACCOUNT WHERE LOGIN_ID = v_login;
    IF n > 0 THEN
        RAISE_APPLICATION_ERROR(-20011, 'Login ID exists; existing account unchanged.');
    END IF;
    INSERT INTO ADMIN_ACCOUNT
        (ADMIN_NO, LOGIN_ID, ADMIN_PASSWD, ADMIN_NAME)
    VALUES
        (ADMIN_ACCOUNT_NO_SEQ.NEXTVAL, v_login, v_password, v_name);
EXCEPTION
    WHEN DUP_VAL_ON_INDEX THEN
        RAISE_APPLICATION_ERROR(-20012, 'Concurrent duplicate; no existing account updated.');
END;
/
-- Operator reviews result then explicitly COMMITs or ROLLBACKs in this session.
