-- Create one administrator for the 5-failure / 30-minute lockout test.
-- Requires ADMIN_ACCOUNT, ADMIN_ACCOUNT_NO_SEQ and lockout columns from 005.
-- SQL Developer: select only DECLARE ... END; and run Ctrl+Enter.
-- Test-only password is included below; no input bind is required.
-- Password: 10-100 characters with uppercase, lowercase, digit and punctuation.
-- Then run COMMIT separately in the same connection before testing the login.
-- No password substitution, existing-account update or auto-COMMIT.
-- This known password is for testing only; change or remove the test account after testing.
-- Fixed login ID: test_admin_lock

DECLARE
    v_password VARCHAR2(4000) := 'TestAdmin!2026';
    v_exists NUMBER;
BEGIN
    IF v_password IS NULL
       OR LENGTH(v_password) NOT BETWEEN 10 AND 100
       OR NOT REGEXP_LIKE(v_password, '[A-Z]', 'c')
       OR NOT REGEXP_LIKE(v_password, '[a-z]', 'c')
       OR NOT REGEXP_LIKE(v_password, '[0-9]', 'c')
       OR NOT REGEXP_LIKE(v_password, '[[:punct:]]', 'c') THEN
        RAISE_APPLICATION_ERROR(-20060, 'Test password must satisfy the administrator password policy.');
    END IF;

    SELECT COUNT(*) INTO v_exists
      FROM ADMIN_ACCOUNT WHERE LOGIN_ID = 'test_admin_lock';
    IF v_exists > 0 THEN
        RAISE_APPLICATION_ERROR(-20061, 'test_admin_lock already exists; existing account unchanged.');
    END IF;

    INSERT INTO ADMIN_ACCOUNT (
        ADMIN_NO, LOGIN_ID, ADMIN_PASSWD, ADMIN_NAME,
        ADMIN_ROLE, ACTIVE_YN, LOGIN_FAIL_COUNT, LOGIN_LOCK_UNTIL
    ) VALUES (
        ADMIN_ACCOUNT_NO_SEQ.NEXTVAL, 'test_admin_lock', v_password, 'Lockout Test Admin',
        'ADMIN', 'Y', 0, NULL
    );
EXCEPTION
    WHEN DUP_VAL_ON_INDEX THEN
        RAISE_APPLICATION_ERROR(-20062, 'Unique conflict; existing account unchanged.');
END;
/
-- After the block succeeds, execute COMMIT separately:
--COMMIT;
-- To cancel this uncommitted insert instead: ROLLBACK;
