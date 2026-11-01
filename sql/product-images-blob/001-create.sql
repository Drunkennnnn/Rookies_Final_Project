-- MANUAL ONLY. Apply to the SAME schema used by both WARs, before deploying the code.
-- Preflight: confirm these names are unused and the account has CREATE TABLE/SEQUENCE,
-- tablespace quota and sufficient LOB/backup capacity. Do not drop existing objects on conflict.
-- Oracle DDL commits implicitly. This is intentionally not an idempotent startup script.
CREATE TABLE PRODUCT_IMAGE_BLOB (
    IMAGE_ID NUMBER(19) NOT NULL,
    STORED_NAME VARCHAR2(255 BYTE) NOT NULL,
    ORIGINAL_NAME VARCHAR2(255 CHAR) NOT NULL,
    CONTENT_TYPE VARCHAR2(100 BYTE) NOT NULL,
    FILE_SIZE NUMBER(19) NOT NULL,
    IMAGE_DATA BLOB NOT NULL,
    CREATED_AT DATE DEFAULT SYSDATE NOT NULL,
    CONSTRAINT PK_PRODUCT_IMAGE_BLOB PRIMARY KEY (IMAGE_ID),
    CONSTRAINT UK_PRODUCT_IMAGE_BLOB_NAME UNIQUE (STORED_NAME),
    CONSTRAINT CK_PRODUCT_IMAGE_BLOB_SIZE CHECK (FILE_SIZE > 0 AND FILE_SIZE <= 100000000)
);
CREATE SEQUENCE PRODUCT_IMAGE_BLOB_SEQ START WITH 1 INCREMENT BY 1 NOCYCLE CACHE 20;
-- The unique constraint supplies the lookup index. No product FK: uploads precede product save.
