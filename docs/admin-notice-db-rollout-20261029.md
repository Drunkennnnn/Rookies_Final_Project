# 관리자 공지 작성자 마이그레이션의 로컬 DB 반영

2026-10-29 (Asia/Seoul). 공지 등록 중 `ORA-00904: ADMIN_NO`가 발생한 뒤 사용자가 로컬 공통 DB 백업과 `sql/admin-notice/001-admin-author.sql` 적용을 승인했다. 기존 `fix/admin-notice-flow` 브랜치에서 후속 작업을 진행했다.

## 적용 대상과 백업

소스 datasource와 Eclipse 관리자·고객 배포본의 공통 JAR에 포함된 datasource가 동일함을 확인했다. 실제 설정 값·인증 정보는 기록하거나 커밋하지 않는다. 원격 DB·원격 서버·배포 설정은 변경하지 않았다.

최초 일관된 스냅샷과 전체 Oracle Data Pump 백업은 22개 테이블·34행이었다. 적용 전 재확인에서 회원·주문·장바구니 생성 및 상품 조회수·재고 등의 변경을 감지하여 DDL 실행 전에 중단했다. 이 데이터를 삭제하거나 원래 값으로 되돌리지 않았다.

최신 데이터로 스냅샷과 전체 스키마 백업을 다시 생성했다. 22개 테이블·40행에 대해 Data Pump 로그의 성공 완료·Oracle 오류 부재·테이블별 내보낸 행 수와 스냅샷의 일치, 덤프 파일 SHA-256을 확인했다. FLASHBACK_SCN으로 일관된 시점의 데이터를 내보냈다. 실제 복원 시험은 수행하지 않았다.

백업·접속 설정을 포함할 수 있는 로컬 증적은 Git에서 제외되는 `.local/notice-migration-20261029/`에 보관한다.

- 적용 기준 백업: `backup-before-2/schema-before.dmp`
- 변경 전 데이터와 컬럼 스냅샷: `backup-before-2/snapshot.json`
- 백업 완료·해시 기록: `backup-before-2/native-export.json`
- 최초 백업은 `backup-before/`에 별도 보존

## 적용 결과

백업 무결성, 대상 DB 식별값, 승인된 SQL 파일 해시, 기존 데이터 일치 및 컬럼·기본키·FK 상태를 확인한 뒤 원본 SQL의 사전 검사와 DDL을 실행했다.

| 항목 | 결과 |
|---|---|
| NOTICE.ADMIN_NO | NUMBER(10,0), NULL 허용, 신규 추가 |
| NOTICE_ADMIN_FK | ADMIN_ACCOUNT의 PK_ADMIN_ACCOUNT 참조, ENABLED/VALIDATED |
| NOTICE.MEMBER_NO | NULL 허용으로 변경 |
| 기존 NOTICE_FK_1 | 기존 회원 FK 유지, ENABLED/VALIDATED |
| 기존 공지 작성자 | 임의 관리자·고객 번호로 채우지 않음 |
| 기존 테이블 데이터 | 최종 22개 테이블·40행의 전체 행 지문이 적용 기준과 동일 |

데이터베이스 DDL은 자동 커밋되며 마이그레이션은 현재 적용 완료 상태다. 적용 SQL을 다시 실행하지 않는다. 이번에는 서버 재시작이나 WAR 재배포 없이 현재 실행 중인 Eclipse 서버의 같은 DB에 반영했다.

## 실제 Oracle 및 서버 검증

기존 활성 관리자 번호를 사용하는 세션 대역과 실제 AdminNoticeController·AdminNoticeDAO·NoticeServiceImpl·NoticeDAO·MyBatis·Oracle 연결을 사용했다. Spring 트랜잭션 안에서 무해한 공지 한 개를 생성하고 다음을 확인한 뒤 전체 롤백했다.

- 입력의 임의 MEMBER_NO/ADMIN_NO가 작성자로 저장되지 않고, 세션 관리자 번호가 ADMIN_NO에 저장됨. MEMBER_NO는 NULL.
- 공통 NoticeController의 목록·상세에서 관리자 등록 내용을 조회함.
- 유효하지 않은 관리자 번호로 변경하면 Oracle FK가 ORA-02291로 거부함.
- 기존 공지 수정·조회·삭제 처리가 실제 SQL로 동작함.
- 고객 세션 값을 변경하지 않으며, 검증 공지가 DB에 남지 않음.

검증에 사용한 NOTICE_NO_SEQ 값 한 개는 Oracle 시퀀스 특성상 롤백되지 않았다. 임의로 되돌리지 않았다. 실제 브라우저 로그인 세션의 HTTP 등록·수정·삭제 요청은 호출하지 않았으며, HTTP 쓰기를 통한 종단 검증까지 수행했다고 주장하지 않는다.

실행 중인 서버에서 다음 여섯 개 요청이 모두 HTTP 200이었다.

| 서버 | 요청 |
|---|---|
| 관리자 18081 | `/adminLoginForm.do` |
| 관리자 18081 | `/notice/openNoticeList.do` |
| 관리자 18081 | `/notice/selectNoticeList.do?PAGE_INDEX=1&PAGE_ROW=10` |
| 고객 18082 | `/` |
| 고객 18082 | `/notice/openNoticeList.do` |
| 고객 18082 | `/notice/selectNoticeList.do?PAGE_INDEX=1&PAGE_ROW=10` |

양쪽 목록 JSON의 list/TOTAL 계약을 확인했다. 최종 스냅샷을 다시 조회해 기존 22개 테이블·40행의 지문 보존, 검증 공지 부재, 백업 파일 해시를 재확인했다.

고객 소스 코드, 기존 인증·권한 검사 누락과 출력 방식, 기존 사용자 데이터는 수정하지 않았다. 관리자 서버 접근 가능 여부와 실습 취약점의 성립 조건은 기존 [연동 계약](admin-notice-integration.md)을 유지한다. 원격 push·PR·병합·배포는 수행하지 않았다.
