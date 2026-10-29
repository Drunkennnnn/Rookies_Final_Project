# 관리자 글 조회·삭제

관리자 메뉴의 **게시판관리 → 글 조회·삭제**에서 상품 리뷰, 상품 문의, 일반 QNA, FAQ, 공지사항, 이벤트를 조회하고 삭제한다. 제목 검색, 20개 단위 페이지 이동, 본문·답변 확인, 삭제 확인, 처리 결과 안내를 제공한다. 마지막 페이지의 마지막 글을 삭제하면 남아 있는 마지막 페이지를 표시한다.

고객 Controller·JSP·Service·DAO·매퍼 수정 없이 관리자 WAR에 전용 Controller와 JSP를 추가했다. 공통 모듈에는 `stu.admin.board`와 `mapper/admin/AdminPost_SQL.xml`만 추가했다. 기존 FAQ 목록 삭제 이벤트 오류와 일반 QNA 화면의 삭제 버튼 누락은 고객 공유 화면에 남기고, 관리자 전용 화면에서 삭제할 수 있도록 했다. 공지사항 기존 삭제 URL도 유지한다.

## 호출·DB 계약

| 호출 | 파라미터 | 결과 |
|---|---|---|
| GET `/adminPosts.do` | `kind`(기본 REVIEW), `keyword`, `page`, 선택 `postNo` | 목록 및 선택한 글의 본문·답변 |
| POST `/adminPostDelete.do` | `kind`, `postNo`, `keyword`, `page` | 삭제 후 같은 종류·검색어·페이지로 redirect, 결과는 flash message |

`kind` 값은 REVIEW, GOODS_QNA, QNA, FAQ, NOTICE, EVENT다. 새 관리자 경로는 기존 관리자 식별 키인 `ADMIN_SESSION_NO`를 사용하며, 키가 없으면 기존 관리자 로그인 화면으로 이동한다. 기존 경로의 인증·권한·SQL 치환·업로드·세션·쿠키·외부 요청·명령 실행 진단 동작은 변경하지 않는다. 새 기능과 무관한 취약점도 추가하지 않는다.

| kind | 대상 | 삭제 조건 |
|---|---|---|
| REVIEW | REVIEW | REVIEW_NO |
| GOODS_QNA | GOODS_QNA | GOODS_QNA_NO |
| QNA | QNA | QNA_NO |
| FAQ | NOTICE | NOTICE_NO + NOTICE_GUBUN='1' |
| NOTICE | NOTICE | NOTICE_NO + NOTICE_GUBUN='0' |
| EVENT | EVENT | EVENT_NO |

기존 고객 조회에 삭제 상태 필터가 없으므로 **행 삭제**로 처리한다. 스키마 변경이나 새 상태값은 없다. 문의와 답변은 같은 행이어서 함께 삭제된다. 이벤트 삭제는 쿠폰 지급·회수·쿠폰 상태를 바꾸지 않고 이벤트 행만 삭제한다. 리뷰 삭제는 주문·적립금·재고를 변경하지 않는다. 삭제 결과 0행은 이미 삭제되었거나 없는 글로 안내한다. SQL 예외는 성공으로 처리하지 않는다.

물리 업로드 파일은 삭제하지 않는다. REVIEW_IMAGE는 현재 매퍼상 GOODS_NO만 연결하고 REVIEW_NO가 없어 리뷰 하나의 소유 이미지를 식별할 수 없다. 상품번호로 이미지 행 전체를 지우면 다른 리뷰까지 영향을 주므로 그대로 보존한다. 다른 첨부 파일도 기존 동작을 유지한다.

## 고객 담당자 연동 사항

- 기존 고객 URL·파라미터·응답·세션·조회 SQL은 그대로다. 삭제한 글은 기존 목록 조회에서도 사라진다.
- 삭제된 글의 기존 상세 URL에 대한 고객 화면의 없음 처리, 기존 FAQ 삭제 UI 수정, 고객 화면의 관리자 버튼 연결은 고객 담당자의 별도 작업이다.
- 고객 리뷰 재작성 가능 여부는 기존 주문·리뷰 조회 규칙을 따른다. 삭제 뒤 재작성 금지나 적립금 회수는 이번 계약에 추가하지 않는다.
- 이벤트 테이블 등 운영 DB 객체는 기존 이벤트 매퍼와 동일한 구성이 필요하다. 누락 객체를 자동 생성하거나 배포하지 않는다.

## 검증

Java 8·오프라인 Maven으로 관리자 WAR를 빌드한다. `AdminPostTest`는 실제 MyBatis XML을 파싱해 여섯 종류의 조회·삭제 SQL과 바인딩, FAQ/공지 분리 조건을 확인한다. DAO 대역으로 페이지 보정·빈 목록·CLOB 본문·중복 삭제·잘못된 번호·로그인 이동·실패 시 성공 미표시를 검증한다. 실제 글을 삭제하는 테스트는 실행하지 않는다.

관리자 매핑은 기존 141개에서 143개, Controller는 23개에서 24개가 된다. 고객 매핑 수는 그대로다. `Verify-AdminScope.py --baseline origin/develop`으로 고객 코드 보존을 검사한다. 실제 Oracle 및 브라우저 검증의 결과·제한은 작업 완료 보고에 별도로 기록한다.

### 2026-10-29 검증 결과

- Java 8 오프라인 Maven 관리자 WAR 빌드 성공, `Test-AdminPosts.ps1`의 JUnit 7개 통과.
- Spring MVC와 Tomcat/Jasper에 실제 Controller·JSP를 올린 별도 로컬 대역 환경에서 HTTP 13개 통과: 로그인 이동, 여섯 게시판 표시·상세·삭제 폼, 잘못된 종류, GET 삭제 차단, POST redirect, flash 결과, 빈 목록, 중복 삭제, 없는 상세. 실제 서비스 DB 대신 메모리 대역을 사용했으며 기존 실행 서버를 변경하지 않았다.
- `Verify-MvcMappings.ps1 -Role admin`: 24 Controller / 143 매핑 통과.
- `Verify-AdminScope.py --baseline origin/develop`: 고객·공유 파일 518개 변경 없음.
- `VerifyAdminPostsReadOnly.java`: Oracle 읽기 전용 트랜잭션에서 REVIEW, GOODS_QNA, QNA, FAQ, NOTICE의 목록·건수·상세·검색 SQL 통과. EVENT는 Oracle 942(테이블/뷰 없음)로 검증 불가. 해당 종류는 UI에서 조회 실패 안내를 표시하며, 이벤트 DB 객체 준비는 별도 계약 사항이다.
- 실제 행 삭제, 파일 삭제, DDL, 배포, push, 병합은 수행하지 않았다. 삭제 SQL은 실제 MyBatis 파싱과 대역 동작까지만 검증했다.
