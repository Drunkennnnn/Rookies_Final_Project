# 관리자 공지 작성과 고객 조회 연동

2026-10-29, 기준 `origin/develop`의 `1fd3e4b`, 작업 브랜치 `fix/admin-notice-flow`.

후속 적용 상태: 사용자의 별도 승인으로 2026-10-29 로컬 공통 DB에 마이그레이션을 적용하고 실제 Oracle 롤백 검증을 완료했다. 아래의 ‘미실행’ 표기는 최초 개발 검증 시점의 기록이다. 현재 적용 결과와 백업·HTTP 검증은 [로컬 DB 반영 기록](admin-notice-db-rollout-20261029.md)을 따른다.

## 확인 결과와 구현

`AGENTS.md`, 루트/모듈 POM, Spring 스캔·매퍼 설정, 관리자 로그인, 공지 Controller·Service·DAO·매퍼·JSP를 확인했다. 기존 `AdminNoticeController`는 이름과 달리 shared-web JAR에 포함되어 양쪽 서버에서 스캔되는 구조였다. 해당 관리자 클래스만 admin 모듈로 이동했다. 고객 Controller·JSP·공지 조회 Service·DAO·매퍼는 수정하지 않았다.

관리자 로그인은 기존 `ADMIN_SESSION_NO/ID/NAME/ROLE`을 그대로 사용한다. 고객 `SESSION_NO/NAME`에 관리자 값을 쓰지 않는다. 관리자 WAR 전용으로 목록·상세·작성·수정 JSP를 재정의하고 POM에서 해당 공유 JSP 네 개를 제외하여 덮어쓰기 순서에 의존하지 않는다. 버튼은 `ADMIN_SESSION_NO` 존재와 `ADMIN_SESSION_ROLE == ADMIN`으로 표시한다. 목록 페이지 번호도 관리자 JSP에서 요청한 페이지로 설정한다. 기존 제목·본문 출력 방식은 유지했다.

등록은 관리자 전용 DAO/매퍼를 사용하고 목록·상세·수정·삭제는 기존 공지 Service·DAO·매퍼를 재사용한다. 관리자 등록 시 요청의 `ADMIN_NO`, `MEMBER_NO`를 신뢰하여 저장하지 않고 세션의 `ADMIN_SESSION_NO`를 별도 관리자 작성자 컬럼으로 전달한다. 고객 번호 hidden 입력은 관리자 작성 폼에서 제거했다. 수정은 기존 작성자를 바꾸지 않으며 삭제는 기존 물리 삭제다.

## 실제 DB 확인과 필요한 스키마 변경

로컬 설정이 가리키는 Oracle에 읽기 전용 트랜잭션으로 연결하여 다음을 확인했다. 계정 값과 접속 정보는 문서에 남기지 않았다.

- `ADMIN_ACCOUNT.ADMIN_NO`: `NUMBER(10,0) NOT NULL`, `PK_ADMIN_ACCOUNT`의 ENABLED 기본키. 회원 연결 컬럼이 없다.
- `NOTICE.MEMBER_NO`: `NUMBER NOT NULL`. `NOTICE_FK_1`은 ENABLED이며 참조 키 `SYS_C009035`가 MEMBER.MEMBER_NO인 것을 확인했다. 기존 DDL의 관계와 일치한다.
- 현재 NOTICE에는 `ADMIN_NO` 컬럼이 없다. ADMIN_NO와 MEMBER_NO를 동일 번호라고 가정할 수 없다.

따라서 임의 회원 생성·번호 대입·관리자 번호의 회원 번호 대입을 하지 않고, `sql/admin-notice/001-admin-author.sql`을 준비했다. 이 SQL은 **이번 작업에서 실행하지 않았다**. 새 관리자 WAR를 배포하기 전에 동일 DB 스키마에 적용해야 한다. 적용 전에는 새 등록 SQL이 존재하지 않는 컬럼 오류를 낸다.

| 컬럼 | 기존 공지 | 새 관리자 공지 |
|---|---|---|
| MEMBER_NO | 원래 값 유지, MEMBER FK 유지 | NULL |
| ADMIN_NO | NULL, 과거 작성자를 추정하여 채우지 않음 | ADMIN_SESSION_NO, ADMIN_ACCOUNT FK |

마이그레이션은 NOTICE.ADMIN_NO와 관리자 FK를 추가하고 MEMBER_NO의 NOT NULL만 해제한다. 기존 회원 FK, 기본키, 공지 번호·구분·제목·본문·날짜와 기존 데이터는 보존한다. 관리자 계정 삭제 시 작성 공지가 있으면 새 FK로 삭제가 제한된다. 이름 변경은 공지 조회 결과에 영향을 주지 않으며 화면 작성자 표시는 기존의 고정 문자열 ‘관리자’다.

Oracle DDL은 자동 커밋되므로 적용 전 백업과 `000-preflight.sql` 조회가 필요하다. 중간 실패 시 완료된 DDL을 확인하고 이어서 처리해야 한다. 등록 후 MEMBER_NO가 NULL인 공지가 생기면 단순히 컬럼을 삭제하거나 NOT NULL을 복구할 수 없으므로 자동 롤백 SQL은 제공하지 않는다. 공지 삭제나 임의 회원 매핑으로 되돌리지 않는다. DB 적용·배포는 이번 로컬 개발 범위에서 수행하지 않았다.

## 고객 담당자에게 전달할 계약

양 서버는 같은 DB 스키마의 NOTICE 및 NOTICE_NO_SEQ를 사용한다. 서버 간 HTTP 복제나 별도 공지 저장소는 추가하지 않는다.

| 서버 | URL | 입력·결과 |
|---|---|---|
| 양쪽 조회 | `/notice/openNoticeList.do` | 기존 목록 화면 |
| 양쪽 조회 | `/notice/selectNoticeList.do` | PAGE_INDEX, PAGE_ROW → JSON list/TOTAL; NOTICE_GUBUN='0', NOTICE_NO 역순 |
| 양쪽 조회 | `/notice/openNoticeDetail.do` | NOTICE_NO → 기존 map/list 모델; 번호·날짜·제목·본문 |
| 관리자 | `/notice/openNoticeWrite.do`, `/notice/insertNotice.do` | NOTICE_TITLE, NOTICE_CONTENT → 목록 redirect |
| 관리자 | `/notice/openNoticeUpdate.do`, `/notice/updateNotice.do` | NOTICE_NO, NOTICE_TITLE, NOTICE_CONTENT → 상세 redirect와 NOTICE_NO |
| 관리자 | `/notice/deleteNotice.do` | NOTICE_NO → 목록 redirect |

기존 HTTP method 제한·파라미터 이름·조회 응답·리다이렉트는 유지했다. 고객 WAR에는 공지 쓰기 Controller가 더 이상 포함되지 않는다. 고객 서버에 쓰기 기능을 추가하지 않는다.

현재 고객 공유 상세 JSP는 수정 링크를 무조건 표시하고, 목록 JSP는 고객 SESSION_NAME이 admin일 때 글쓰기를 표시한다. 이번에는 고객 JSP를 수정하지 않았다. 고객 담당자는 자신의 최신 코드에서 이 쓰기 링크를 제거하거나 숨겨야 한다. 새 고객 WAR에서 해당 링크를 클릭하면 쓰기 핸들러가 없어 404가 된다. 고객 담당자의 별도 최신 코드는 아직 통합하지 않았다.

기존 조회 SQL은 MEMBER와 INNER JOIN하지 않으므로 새 공지도 그대로 조회한다. 고객 측 별도 코드가 MEMBER_NO의 NOT NULL을 가정하거나 MEMBER와 INNER JOIN한다면 관리자 공지가 누락될 수 있다. 이 가정만 제거하고 기존 응답 필드를 유지하도록 요청한다. ADMIN_NO를 고객 회원 번호로 취급하지 않는다.

## 실제 코드에서 확인한 진단 시나리오

버튼 표시 조건은 서버의 인증·권한 검사가 아니다. 기존 공지 쓰기 Controller, NoticeServiceImpl, NoticeDAO에는 관리자 세션·역할·소유자 검사가 없다. 공유 LoggerInterceptor도 요청을 기록하며 인증을 검증하지 않는다. 이번에는 그 검사를 추가하거나 기존 검사를 제거하지 않았다. 스캔에서 쓰기 Controller를 고객 WAR 밖으로 옮긴 것은 요청한 서버 역할 분리다.

현실적인 시나리오는 **공격자가 관리자 서버의 기존 권한 검증 누락을 통해 공지를 무단 등록·변조하는 흐름**이다. 외부 프록시·방화벽·서버 앞단 인증을 통과하여 관리자 서버의 쓰기 URL에 도달할 수 있어야 한다. 무단 수정·삭제에는 유효한 NOTICE_NO가 필요하다. 등록에는 스키마 마이그레이션과 정상 DB 쓰기 연결이 필요하다. 세션이 없으면 ADMIN_NO는 NULL이며, 기존 권한 검사 누락을 유지하기 위해 NULL 작성자를 인증 거부로 대체하지 않았다. 이는 정상 관리자 계정의 작성으로 기록하지 않는다. 작성자 식별과 권한 검증은 별개다.

무단 저장된 내용은 기존 고객 조회·출력 경로를 통해 노출될 수 있다. 실제 브라우저 스크립트 실행, 공격 페이로드, 인터넷에서 관리자 서버에 접근할 수 있는지, 배포 환경의 CSP·앞단 접근 통제는 검증하지 않았다. ‘관리자가 악성 공지를 작성한다’는 가정이나 실제 침해 발생을 사실로 기록하지 않는다.

## 검증과 제한

검증 실행 결과는 아래에 기록한다. 실제 DB의 스키마 조회와 DDL/DML 실행을 구분한다. 이번 작업에서 실제 공지 데이터 생성·수정·삭제, 마이그레이션 적용, 실행 중 서버 재배포는 하지 않았다. 새 코드로 양쪽 실제 서버를 거치는 종단 검증은 DB 적용 후 별도로 필요하다.

| 검증 | 결과 |
|---|---|
| Java 8·오프라인 Maven, 격리 복사본 전체 모듈 package | BUILD SUCCESS, 양쪽 WAR 생성 |
| JUnit 전체 | 68개 중 67개 통과, 기존 상품 수정폼 테스트 1개 실패 |
| 공지 JUnit 단독 | 5개 모두 통과: 작성자 구분·세션 보존, 공유 조회, 수정·삭제·redirect, 기존 비인증 쓰기 동작, 매퍼 바인딩 |
| 실제 Spring MVC 등록 | 고객 16개 Controller/98개 매핑, 관리자 23개/141개. 공지 쓰기 5개 매핑은 관리자만 등록 |
| WAR 검사 | 클래스 중복 없음, 고객 WAR에 AdminNoticeController 없음, 관리자 JSP 재정의 및 고객 공유 JSP 원본 일치 |
| 임시 loopback Tomcat/Jasper | 실제 패키징 JSP 12개 렌더링 성공. 비인증/고객 이름 admin/관리자 세션 × 네 화면에서 버튼 조건 확인 |
| 고객 변경 범위 검사 | 기준 대비 고객·공유 파일 517개 동일. 공유 관리자 공지 Controller의 명시적 이동만 예외 |
| 실제 Oracle | 읽기 전용 컬럼·기본키·회원 FK 확인. NOTICE.ADMIN_NO 추가 및 공지 쓰기 SQL 실행은 미검증 |

전체 테스트에서 실패한 `AdminBrowserRegressionTest.productEditUsesReadOnlyAdminQuery`는 상품 Controller의 `goodsService`가 테스트에서 주입되지 않아 발생한 NPE다. 해당 Controller와 테스트 소스는 기준 커밋과 동일하며 이번 공지 범위에서 수정하지 않았다. 전체 테스트를 모두 통과했다고 보고하지 않는다.

추가 정적 DAO/매퍼 참조 조사에서는 기존 로그인 참조 세 개 외에 고객 상품의 `shop.deleteGoodsLike`도 미해결인 것을 확인했다. 이 고객 코드와 기존 SQL은 수정하지 않았다. 기존 통합 스크립트의 ‘미해결 참조 세 개’ 가정 역시 현재 기준과 맞지 않으며, 이번 전체 실행은 앞의 상품 테스트 실패에서 중단되어 해당 스크립트 전체 완료를 주장하지 않는다. 공지의 새 매퍼는 개별 MyBatis 파싱·바인딩 테스트와 WAR 검사로 확인했다.

초기 검증에서는 관리자 모듈 아래 새 매퍼 리소스 디렉터리가 기존 `classpath:/mapper/**/*_SQL.xml`의 공통 매퍼 탐색을 가리는 문제도 발견했다. 공지 매퍼를 기존 common의 관리자 매퍼 디렉터리에 배치하여 수정했고, 최종 검증에서 주문 매퍼 테스트는 통과했다. 매퍼 검색 계약을 고객 쪽에서 변경할 필요가 없다.

검증 로그·격리 빌드는 Git에서 제외되는 `.local/notice-verified-build/`, JSP 렌더링 응답은 `.local/notice-jsp/`에 있다. JSP 검증은 `scripts/Verify-NoticeJsp.py`와 `scripts/NoticeJspFixture.java`로 재현할 수 있다. Fixture는 실제 JSP만 렌더링하며 DB에 연결하지 않고 기존 실행 서버를 바꾸지 않는다. 공지 CRUD 단위 테스트는 메모리 DAO 대역을 사용하므로 실제 Oracle DML 성공을 보증하지 않는다.
