-- Removes all operational comments. Export required records before rollback.
DROP TABLE ADMIN_COMMENT PURGE;
DROP SEQUENCE ADMIN_COMMENT_SEQ;
