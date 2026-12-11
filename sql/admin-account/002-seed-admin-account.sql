-- SQL*Plus, invoked by scripts/Seed-AdminAccount.py; see design addendum.
-- Requires prepopulated VARCHAR2 binds seed_login_id, seed_password, seed_name.
-- Never use ACCEPT/& substitution for a raw password. No stored credentials here.
WHENEVER OSERROR EXIT FAILURE ROLLBACK
WHENEVER SQLERROR EXIT FAILURE ROLLBACK
SET ECHO OFF
SET VERIFY OFF
SET DEFINE OFF
SET SERVEROUTPUT ON
SET FEEDBACK OFF
SPOOL OFF

DECLARE
    v_login ADMIN_ACCOUNT.LOGIN_ID%TYPE := :seed_login_id;
    v_password ADMIN_ACCOUNT.ADMIN_PASSWD%TYPE := :seed_password;
    v_name ADMIN_ACCOUNT.ADMIN_NAME%TYPE := :seed_name;
    n NUMBER;
BEGIN
    IF v_login IS NULL OR
       NOT REGEXP_LIKE(v_login, '^[a-z0-9][a-z0-9_.-]{0,49}$', 'c') OR
       v_password IS NULL OR TRIM(v_name) IS NULL THEN
        RAISE_APPLICATION_ERROR(-20010, 'Invalid seed input.');
    END IF;
    SELECT COUNT(*) INTO n FROM ADMIN_ACCOUNT WHERE LOGIN_ID = v_login;
    IF n > 0 THEN
        DBMS_OUTPUT.PUT_LINE('ADMIN_SEED_EXISTS_UNCHANGED');
    ELSE
        BEGIN
            INSERT INTO ADMIN_ACCOUNT
                (ADMIN_NO, LOGIN_ID, ADMIN_PASSWD, ADMIN_NAME)
            VALUES (ADMIN_ACCOUNT_NO_SEQ.NEXTVAL, v_login, v_password, v_name);
        EXCEPTION
            WHEN DUP_VAL_ON_INDEX THEN
                -- Could also be a PK/sequence collision; never mislabel as existing ID.
                RAISE_APPLICATION_ERROR(-20012, 'Unique conflict; inspect account/sequence.');
        END;
        DBMS_OUTPUT.PUT_LINE('ADMIN_SEED_CREATED');
    END IF;
    :seed_login_id := NULL;
    :seed_password := NULL;
    :seed_name := NULL;
END;
/
COMMIT;
PROMPT ADMIN_SEED_COMMIT_COMPLETED
EXIT SUCCESS
