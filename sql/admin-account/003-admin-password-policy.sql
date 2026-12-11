-- Existing ADMIN_ACCOUNT: enforce the requested administrator password policy.
-- Run as the table owner in a dedicated SQL*Plus/SQLcl session with no pending DML.
-- Oracle DDL commits implicitly. ROLLBACK cannot undo a successful ALTER TABLE.
-- Policy: 10..100 characters, uppercase ASCII, lowercase ASCII, digit, punctuation.
-- Whitespace alone is not punctuation. Existing plaintext storage/comparison stays unchanged.
-- Never print, spool, hardcode or automatically replace real passwords.
-- New databases: use one CREATE script instead of this ALTER script.
-- Reference: https://docs.oracle.com/en/database/oracle/oracle-database/19/adfns/regexp.html
WHENEVER OSERROR EXIT FAILURE ROLLBACK
WHENEVER SQLERROR EXIT FAILURE ROLLBACK
SET ECHO OFF
SET VERIFY OFF
SET DEFINE OFF
SET FEEDBACK OFF
SPOOL OFF

DECLARE
    n NUMBER;
BEGIN
    SELECT COUNT(*) INTO n FROM USER_CONSTRAINTS
     WHERE CONSTRAINT_NAME = 'CK_ADMIN_ACCOUNT_PASSWD';
    IF n > 0 THEN
        RAISE_APPLICATION_ERROR(-20041,
            'Password constraint already exists; inspect its definition and validation state.');
    END IF;

    -- Count violations only. Do not SELECT password values or account identities.
    SELECT COUNT(*) INTO n FROM ADMIN_ACCOUNT
     WHERE NOT (
        ADMIN_PASSWD IS NOT NULL
        AND LENGTH(ADMIN_PASSWD) BETWEEN 10 AND 100
        AND REGEXP_LIKE(ADMIN_PASSWD, '[A-Z]', 'c')
        AND REGEXP_LIKE(ADMIN_PASSWD, '[a-z]', 'c')
        AND REGEXP_LIKE(ADMIN_PASSWD, '[0-9]', 'c')
        AND REGEXP_LIKE(ADMIN_PASSWD, '[[:punct:]]', 'c')
     );
    IF n > 0 THEN
        RAISE_APPLICATION_ERROR(-20042,
            'Existing passwords violate policy. Update them privately using binds, then retry.');
    END IF;
END;
/

ALTER TABLE ADMIN_ACCOUNT ADD CONSTRAINT CK_ADMIN_ACCOUNT_PASSWD CHECK (
    ADMIN_PASSWD IS NOT NULL
    AND LENGTH(ADMIN_PASSWD) BETWEEN 10 AND 100
    AND REGEXP_LIKE(ADMIN_PASSWD, '[A-Z]', 'c')
    AND REGEXP_LIKE(ADMIN_PASSWD, '[a-z]', 'c')
    AND REGEXP_LIKE(ADMIN_PASSWD, '[0-9]', 'c')
    AND REGEXP_LIKE(ADMIN_PASSWD, '[[:punct:]]', 'c')
) ENABLE VALIDATE;

SELECT CONSTRAINT_NAME, STATUS, VALIDATED
  FROM USER_CONSTRAINTS
 WHERE TABLE_NAME = 'ADMIN_ACCOUNT'
   AND CONSTRAINT_NAME = 'CK_ADMIN_ACCOUNT_PASSWD';

PROMPT ADMIN_PASSWORD_POLICY_ENABLED_VALIDATED
-- No account passwords, login IDs or account data were changed by this script.
EXIT SUCCESS
