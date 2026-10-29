-- One public demo event and a bundled text attachment. No existing rows overwritten.
WHENEVER SQLERROR EXIT FAILURE ROLLBACK
SET DEFINE OFF
SET SERVEROUTPUT ON
LOCK TABLE EVENT IN EXCLUSIVE MODE;
DECLARE
    event_no_value NUMBER;
    file_count NUMBER;
BEGIN
    SELECT MIN(EVENT_NO) INTO event_no_value FROM EVENT
      WHERE EVENT_TITLE = '[실습용] 이벤트 자료 다운로드';
    IF event_no_value IS NULL THEN
        SELECT NVL(MAX(EVENT_NO),0)+1 INTO event_no_value FROM EVENT;
        INSERT INTO EVENT (EVENT_NO,EVENT_GUBUN,EVENT_TITLE,EVENT_CONTENT,EVENT_DATE,EVENT_THUMBNAIL)
        VALUES (event_no_value,'1','[실습용] 이벤트 자료 다운로드',
          '<h2>JM COLLECTION 이벤트 안내</h2><p>이벤트 상세 하단에서 안내 자료를 다운로드할 수 있습니다.</p><p>관리자 이벤트 수정 화면에서 새로운 첨부파일을 등록할 수 있습니다.</p>',SYSDATE,NULL);
    END IF;
    SELECT COUNT(*) INTO file_count FROM EVENT_ATTACHMENT
      WHERE EVENT_NO=event_no_value AND STORAGE_TYPE='BUNDLED' AND STORED_NAME='event-guide.txt';
    IF file_count=0 THEN
        INSERT INTO EVENT_ATTACHMENT (FILE_NO,EVENT_NO,ORIGINAL_NAME,STORED_NAME,STORAGE_TYPE,FILE_SIZE)
        VALUES (EVENT_ATTACHMENT_SEQ.NEXTVAL,event_no_value,'이벤트-안내.txt','event-guide.txt','BUNDLED',486);
    END IF;
    DBMS_OUTPUT.PUT_LINE('DEMO_EVENT_NO|'||event_no_value);
END;
/
COMMIT;
