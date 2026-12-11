-- Apply separately before deploying the administrator WAR. Oracle DDL auto-commits.
-- Back up first. Run in the shared application schema, with no pending DML.
-- Existing NOTICE rows and NOTICE_FK_1 -> MEMBER(MEMBER_NO) are preserved.
WHENEVER OSERROR EXIT FAILURE ROLLBACK
WHENEVER SQLERROR EXIT FAILURE ROLLBACK
SET DEFINE OFF

DECLARE
    n NUMBER;
BEGIN
    SELECT COUNT(*) INTO n FROM USER_TAB_COLUMNS
     WHERE TABLE_NAME = 'ADMIN_ACCOUNT' AND COLUMN_NAME = 'ADMIN_NO'
       AND DATA_TYPE = 'NUMBER' AND DATA_PRECISION = 10 AND DATA_SCALE = 0;
    IF n <> 1 THEN
        RAISE_APPLICATION_ERROR(-20001, 'Expected ADMIN_ACCOUNT.ADMIN_NO NUMBER(10,0).');
    END IF;
    SELECT COUNT(*) INTO n FROM USER_TAB_COLUMNS
     WHERE TABLE_NAME = 'NOTICE' AND COLUMN_NAME = 'ADMIN_NO';
    IF n <> 0 THEN
        RAISE_APPLICATION_ERROR(-20002, 'NOTICE.ADMIN_NO already exists; inspect partial migration.');
    END IF;
    SELECT COUNT(*) INTO n FROM USER_CONSTRAINTS
     WHERE CONSTRAINT_NAME = 'NOTICE_ADMIN_FK';
    IF n <> 0 THEN
        RAISE_APPLICATION_ERROR(-20003, 'NOTICE_ADMIN_FK name collision.');
    END IF;
END;
/

ALTER TABLE NOTICE ADD (ADMIN_NO NUMBER(10,0));
ALTER TABLE NOTICE ADD CONSTRAINT NOTICE_ADMIN_FK
    FOREIGN KEY (ADMIN_NO) REFERENCES ADMIN_ACCOUNT (ADMIN_NO);
ALTER TABLE NOTICE MODIFY (MEMBER_NO NULL);

COMMENT ON COLUMN NOTICE.ADMIN_NO IS 'Administrator author; independent of customer MEMBER_NO';
-- Do not backfill historical notices with an assumed administrator/member identity.
-- If a DDL fails, inspect completed steps before retrying. Do not blindly rerun.
EXIT SUCCESS
