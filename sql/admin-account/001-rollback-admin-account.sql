-- SQL*Plus / SQLcl. Destructive: ALL ADMIN_ACCOUNT rows will be lost.
-- Require apply log proving ownership of BOTH objects and a reviewed backup.
-- Do not run together with the old 03-rollback.sql.
WHENEVER OSERROR EXIT FAILURE ROLLBACK
WHENEVER SQLERROR EXIT FAILURE ROLLBACK
SET ECHO OFF
SET VERIFY OFF
SET DEFINE ON
SPOOL OFF
-- NUMBER validation occurs in SQL*Plus before substitution; no raw CHAR input.
-- Do not replace with an externally supplied bind: an undeclared bind can cause
-- SP2-0552 and skip the guard block without firing WHENEVER SQLERROR.
UNDEFINE admin_drop_confirmation
ACCEPT admin_drop_confirmation NUMBER FORMAT '9' DEFAULT 0 PROMPT 'Delete ALL admin accounts? Enter 1 to confirm, 0 to abort: '
DECLARE
    n NUMBER;
BEGIN
    IF &admin_drop_confirmation <> 1 THEN
        RAISE_APPLICATION_ERROR(-20020, 'Explicit numeric confirmation required.');
    END IF;
    SELECT COUNT(*) INTO n FROM USER_TAB_COMMENTS
     WHERE TABLE_NAME = 'ADMIN_ACCOUNT'
       AND COMMENTS = 'JM_COLLECTION_ADMIN_ACCOUNT_V1_20261028';
    IF n <> 1 THEN
        RAISE_APPLICATION_ERROR(-20021, 'Table marker absent; inspect partial state.');
    END IF;
    SELECT COUNT(*) INTO n FROM USER_SEQUENCES
     WHERE SEQUENCE_NAME = 'ADMIN_ACCOUNT_NO_SEQ';
    IF n <> 1 THEN
        RAISE_APPLICATION_ERROR(-20022, 'Sequence absent; inspect partial state.');
    END IF;
    SELECT COUNT(*) INTO n FROM USER_CONSTRAINTS
     WHERE CONSTRAINT_TYPE = 'R' AND R_OWNER = USER
       AND R_CONSTRAINT_NAME IN
         (SELECT CONSTRAINT_NAME FROM USER_CONSTRAINTS
           WHERE TABLE_NAME = 'ADMIN_ACCOUNT' AND CONSTRAINT_TYPE IN ('P', 'U'));
    IF n > 0 THEN
        RAISE_APPLICATION_ERROR(-20023, 'History FK exists; plan retention first.');
    END IF;
END;
/
UNDEFINE admin_drop_confirmation
SET DEFINE OFF
DROP TABLE ADMIN_ACCOUNT;
PROMPT ADMIN_ROLLBACK_TABLE_DROPPED
DROP SEQUENCE ADMIN_ACCOUNT_NO_SEQ;
PROMPT ADMIN_ROLLBACK_SEQUENCE_DROPPED
EXIT SUCCESS
