-- SQL*Plus / SQLcl script. Destructive, manual use only after backup/review.
-- Drops only objects introduced by 01-create.sql; never CASCADE or PURGE.
-- Verify the apply log proves ownership of BOTH names before execution.
-- Pre-bind :confirm_drop_admin_account as VARCHAR2 with the exact text
-- DROP_ADMIN_ACCOUNT_AND_DATA after reviewing all account/history impacts.
WHENEVER OSERROR EXIT FAILURE ROLLBACK
WHENEVER SQLERROR EXIT FAILURE ROLLBACK
SET DEFINE OFF
SET ECHO OFF
DECLARE
    n NUMBER;
BEGIN
    IF :confirm_drop_admin_account IS NULL OR
       :confirm_drop_admin_account <> 'DROP_ADMIN_ACCOUNT_AND_DATA' THEN
        RAISE_APPLICATION_ERROR(-20020, 'Explicit drop confirmation bind required.');
    END IF;
    SELECT COUNT(*) INTO n FROM USER_TAB_COMMENTS
     WHERE TABLE_NAME = 'ADMIN_ACCOUNT'
       AND COMMENTS = 'JM_COLLECTION_ADMIN_ACCOUNT_V1_20261028';
    IF n <> 1 THEN
        RAISE_APPLICATION_ERROR(-20021, 'Expected table marker missing; stop and inspect.');
    END IF;
    SELECT COUNT(*) INTO n FROM USER_SEQUENCES
     WHERE SEQUENCE_NAME = 'ADMIN_ACCOUNT_NO_SEQ';
    IF n <> 1 THEN
        RAISE_APPLICATION_ERROR(-20022, 'Expected sequence missing; inspect partial state.');
    END IF;
    SELECT COUNT(*) INTO n FROM USER_CONSTRAINTS
     WHERE CONSTRAINT_TYPE = 'R' AND R_CONSTRAINT_NAME IN
        (SELECT CONSTRAINT_NAME FROM USER_CONSTRAINTS
          WHERE TABLE_NAME = 'ADMIN_ACCOUNT');
    IF n > 0 THEN
        RAISE_APPLICATION_ERROR(-20023, 'Referencing history FK exists; plan retention first.');
    END IF;
END;
/
DROP TABLE ADMIN_ACCOUNT;
DROP SEQUENCE ADMIN_ACCOUNT_NO_SEQ;
-- DDL is not reversible by ROLLBACK. Table data and PK/unique indexes are lost.
