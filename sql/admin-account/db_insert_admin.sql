-- Admin setup appended to the distributed db_insert.sql for a NEW schema.
-- Run once after the original script. Existing schemas already initialized
-- must not rerun db_insert.sql or this CREATE TABLE block.
-- SQL*Plus/SQLcl: prepopulate the VARCHAR2 host bind :seed_password.
-- Supply the password privately through the client; no password is stored.
-- Account: admin / Administrator. Password: the supplied seed_password.
WHENEVER SQLERROR EXIT FAILURE ROLLBACK
SET DEFINE OFF

BEGIN
    IF :seed_password IS NULL OR LENGTH(:seed_password) > 100 THEN
        RAISE_APPLICATION_ERROR(-20010, 'Administrator password required (1-100 characters).');
    END IF;
END;
/

CREATE TABLE ADMIN_ACCOUNT (
    ADMIN_NO NUMBER(10,0) NOT NULL,
    LOGIN_ID VARCHAR2(50 CHAR) NOT NULL,
    ADMIN_PASSWD VARCHAR2(100 CHAR) NOT NULL,
    ADMIN_NAME VARCHAR2(100 CHAR) NOT NULL,
    ADMIN_ROLE VARCHAR2(20 CHAR) DEFAULT 'ADMIN' NOT NULL,
    ACTIVE_YN CHAR(1 CHAR) DEFAULT 'Y' NOT NULL,
    CREATED_AT DATE DEFAULT SYSDATE NOT NULL,
    LAST_LOGIN_AT DATE,
    CONSTRAINT PK_ADMIN_ACCOUNT PRIMARY KEY (ADMIN_NO),
    CONSTRAINT UQ_ADMIN_ACCOUNT_LOGIN UNIQUE (LOGIN_ID),
    CONSTRAINT CK_ADMIN_ACCOUNT_LOGIN CHECK (
      REGEXP_LIKE(LOGIN_ID, '^[a-z0-9][a-z0-9_.-]{0,49}$', 'c')),
    CONSTRAINT CK_ADMIN_ACCOUNT_ROLE CHECK (ADMIN_ROLE IN ('ADMIN')),
    CONSTRAINT CK_ADMIN_ACCOUNT_ACTIVE CHECK (ACTIVE_YN IN ('Y', 'N'))
);

COMMENT ON TABLE ADMIN_ACCOUNT IS 'JM_COLLECTION_ADMIN_ACCOUNT_V1_20261028';
COMMENT ON COLUMN ADMIN_ACCOUNT.ADMIN_PASSWD IS 'Training plaintext; no real credentials in source';

CREATE SEQUENCE ADMIN_ACCOUNT_NO_SEQ
    START WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 9999999999
    NOCYCLE NOCACHE;

INSERT INTO ADMIN_ACCOUNT
    (ADMIN_NO, LOGIN_ID, ADMIN_PASSWD, ADMIN_NAME, ADMIN_ROLE, ACTIVE_YN)
VALUES
    (ADMIN_ACCOUNT_NO_SEQ.NEXTVAL, 'admin', :seed_password, 'Administrator', 'ADMIN', 'Y');
COMMIT;
