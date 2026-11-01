-- OPTIONAL MANUAL DESTRUCTIVE ROLLBACK. Never run as part of startup/deployment.
-- This drops ONLY the newly introduced objects, INCLUDING ALL migrated/new image originals.
-- First stop new BLOB uploads; export originals using STORED_NAME to BOTH WARs' /file folders,
-- back up this table + LOBs and verify the restored images. Then revert application code.
-- Reverting code alone does NOT restore BLOB-only files or remove /file URLs in product content.
-- Confirm no application still uses these objects. Oracle DDL commits implicitly.
DROP TABLE PRODUCT_IMAGE_BLOB;
DROP SEQUENCE PRODUCT_IMAGE_BLOB_SEQ;
