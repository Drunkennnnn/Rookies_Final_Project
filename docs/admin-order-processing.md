# 관리자 주문·배송 처리 안정화

작성일: 2026-10-28 (Asia/Seoul). 기준 브랜치 `feat/admin-server-separation`, HEAD `618b7448ec69591e3469f8ffb0ed5dbd13f5d37f`.

## 조사 기준과 기존 작업 보존

- `C:\AGENTS.md`, 저장소 루트 및 하위 파일 검색에서 적용되는 AGENTS.md를 발견하지 못했다. README의 기존 코드 보존·민감정보 비공개 지침을 확인했다. 사용자 지시에 따라 pull/브랜치 전환/commit/push/merge는 하지 않았다.
- `shoppingmall-feature-inventory.md`, `shoppingmall-feature-routes.csv`, `admin-account-design.md`, `admin-auth-implementation.md`, `admin-development-baseline.md`를 현 소스와 대조했다. 문서의 이전 단계 완료를 전제하지 않았다.
- 시작 시 기존 tracked 변경: `common/src/main/resources/log4j.xml`, `docs/admin-server-separation-deployment.csv`, `scripts/Verify-ControllerExtraction.py`, `scripts/Verify-Deployment.py`, `scripts/VerifyMvcMappings.java`, `shared-web/.../tiles/adminSide.jsp`, `tiles.xml`. 이 파일들은 이번 작업에서 수정하지 않았다.
- 기존 untracked 로그인 Controller/Service/DAO/매퍼/설정/JSP/테스트, 계정 SQL·문서·검사/seed 스크립트, 기능 조사표와 체크리스트도 보존했다. 이번 테스트는 기존 `admin/src/test` 아래 별도 패키지에 추가했다.
- 고객 담당자 최신 코드 반영 여부: **미확인**. baseline 문서는 미반영이라고 기록하고 있고, 로컬 HEAD/이력만으로 담당자의 최신 전달본 포함 여부를 확인할 수 없다. 원격 pull/merge로 작업 트리를 변경하지 않았다.
- 관리자 로그인은 현재 작업 트리에 실제 존재한다. `ADMIN_SESSION_NO/ID/NAME/ROLE`을 사용하며 전체 관리자 접근 제한은 구현되어 있지 않다. ADMIN_ACCOUNT의 실제 DB 존재·계정 적용 상태는 이번에 접속/조회하지 않아 미확인이다.

실행 매퍼는 `common/src/main/resources/mapper/**/*_SQL.xml`이다. `shared-web/src/main/webapp/WEB-INF/views/board/mapper`는 화면 배포에 포함되는 사본이며 수정하지 않았다.

## 이번 변경 파일

| 경로 | 변경 |
|---|---|
| `admin/src/main/java/stu/admin/main/AdminMainController.java` | 결과별 HTML/HTTP 처리, 상세 입력 검사, 교환 폼 쓰기 제거 |
| `common/src/main/java/stu/admin/main/OrderProcessingService.java`, `OrderProcessingResult.java` | 명시 전이, 입력 검사, CAS, 업무 결과 |
| 같은 패키지 `AdminMainService.java`, `AdminMainServiceImpl.java`, `AdminDao.java` | 업무 서비스 위임, 영향 행 수, 교환 상세 변경 실행 시점 이동 |
| `common/src/main/java/stu/member/my/MyOrderDao.java`, `MyOrderServiceImpl.java` | 고객 수취확인·취소 조건부 처리와 취소 트랜잭션 |
| `common/src/main/resources/config/spring/context-order-transaction.xml` | 실행 DataSource와 동일한 트랜잭션 매니저/템플릿 |
| `common/src/main/resources/mapper/admin/Admin_SQL.xml`, `mapper/my/my_SQL.xml` | 실행용 상태 전이·송장·고객 CAS SQL |
| `shared-web/src/main/java/stu/member/my/MyOrderController.java` | 기존 고객 HTML에 처리 결과 제공 |
| `shared-web/src/main/webapp/WEB-INF/views/admin/order_admin_a.jsp`, `order_detail.jsp`, `asChangeForm.jsp` | 주문별 송장 입력, 결과 안내, 조회와 목록 복귀 |
| `shared-web/src/main/webapp/WEB-INF/views/my/myOrderList.jsp` | 고객 처리 안내 문구 |
| `admin/src/test/java/stu/admin/main/OrderProcessingTest.java`, `scripts/Test-AdminOrder.ps1` | DB 접속 없는 회귀 테스트와 실행기 |
| `docs/admin-order-processing.md` | 조사·설계·검증·후속 조건 |

## 상태값과 근거

`Order_SQL.xml` 신규 주문 INSERT는 0을 저장한다. 관리자 `order_admin_a.jsp`, 고객 `myOrderList.jsp`, `my_SQL.xml`, 관리자 AS Controller/매퍼를 함께 조사했다. 숫자 순서만으로 새 상태나 전이를 만들지 않았다.

| ORDER_LIST.ORDER_STATE | 코드·화면상 의미 | 변경 주체/흐름 |
|---|---|---|
| 0 | 신규주문/주문확인중, 결제 전 단계 | 주문 생성; 관리자 확인으로 1 |
| 1 | 입금확인중(관리자 탭 이름: 입금확인) | 관리자 결제 확인으로 2. 실제 PG 확인 기능 없음 |
| 2 | 배송준비중 | 관리자 송장 입력과 함께 3 |
| 3 | 배송중 | 관리자 확인으로 4 |
| 4 | 수취확인을 기다리는 단계 | 고객 수취확인 또는 기존 관리자 확인으로 5 |
| 5 | 거래완료/배송완료 | 일반 주문 처리에서 종결 |
| 96 | AS요청 | 관리자 AS 요청확인에서 지정; 일반 주문 전이 대상 아님 |
| 97 | 교환요청 | 관리자 교환 요청확인에서 지정; 일반 주문 전이 대상 아님 |
| 98 | 주문취소 | 고객 취소; 일반 주문 전이 대상 아님 |
| 99 | 고객 화면상 환불완료 | 관리자 환불 요청확인 시에도 이미 지정됨. 실제 환불 완료 여부와 혼용되는 기존 의미를 유지하며 후속 정리 필요 |

`ORDER_DETAIL_STATE`는 10 정상/출고, 20 반품 상세다. `AS_GUBUN`은 1 교환/2 환불/3 AS, `AS_STATE`는 1 신청/2 처리중/3 종결(취소도 3)이다. `AS_LIST.ORDER_STATE`는 신청 당시 주문 상태 보관/복원용이며 AS 처리 상태가 아니다.

고객 `/order_change.do`는 상세별 AS_LIST 신청을 저장한다. 신청 INSERT 자체가 ORDER_LIST를 96/97/99로 바꾸지는 않는다. 관리자 요청확인 시 변경되며, 취소 시 보관 상태 복원, 교환·AS 완료 매퍼에는 배송준비 2 복귀 의도가 있다. 기존 `AdminDao.change_final_orderState`의 잘못된 매퍼 연결 및 부분 환불 계산은 이번 일반 주문 전이와 구분한 후속 과제다.

## 허용 전이와 요청 결과

기존 POST `order_state` 파라미터는 화면에서 읽었던 **기대 현재 상태**로 보존한다. 서버가 명시적인 대응표로 목표 상태를 정하며, 요청값을 DB 현재 상태라고 믿지 않는다.

| 처리 | 허용 DB 상태→목표 | 정상 | 같은 요청 반복 | 오래된/허용되지 않은 요청 |
|---|---|---|---|---|
| 관리자 신규주문 확인 | 0→1 | UPDATED | 이미 1이면 ALREADY_PROCESSED | 다른 상태면 CONFLICT |
| 관리자 결제 확인 | 1→2 | UPDATED | 이미 2이면 ALREADY_PROCESSED | 다른 상태면 CONFLICT |
| 관리자 배송 시작 | 2→3 + 송장 | 한 UPDATE로 저장 | 이미 3이고 송장도 동일하면 ALREADY_PROCESSED | 다른 송장/다른 상태면 CONFLICT |
| 관리자 배송 확인 | 3→4 | UPDATED | 이미 4이면 ALREADY_PROCESSED | 다른 상태면 CONFLICT |
| 관리자 거래 완료 | 4→5 | UPDATED | 이미 5이면 ALREADY_PROCESSED | 다른 상태면 CONFLICT |
| 고객 수취확인 | 4→5 | 기존 HTML 목록 + 결과 문구 | 상태 유지, 이미 처리/불가 안내 | 취소·교환 등 상태를 덮어쓰지 않음 |
| 고객 주문취소 | 0/1/2→98 | 상세·포인트·재고까지 트랜잭션 | 추가 포인트/재고 변경 없음 | 배송 시작 등이 선행하면 후속 변경 없이 안내 |
| 관리자 입력 오류 | 상태 누락/형식 오류/5·96~99 직접 진행, 잘못된 주문번호, 배송 송장 오류 | INVALID_INPUT | DB 변경 없음 | HTTP 400 + HTML |
| 존재하지 않는 주문 | 없음 | NOT_FOUND | DB 변경 없음 | HTTP 404 + HTML |

관리자 UPDATED/ALREADY_PROCESSED는 HTTP 200, CONFLICT는 409, 실제 DB 실패는 500으로 구분하며 고정 안내 문구를 제공한다. 오류를 성공으로 위장하지 않는다. DB 장애는 실제 실패로 표시하고 SQL·세션·개인정보를 예외 화면에 추가하지 않는다. 갱신 성공 뒤 목록 조회가 실패해도 성공 안내를 확정하지 않고 재조회 필요 오류를 표시한다.

과거 일반 처리의 `order_state + 1`은 중복 요청만으로 상태가 연속 진행되고 취소 98까지 바꿀 수 있는 기능 오류였다. 이를 유지해야 한다는 명시적 진단 시나리오는 발견하지 못했다. 사용자 지시에 따라 이 동작은 수정했다.

## 구현과 동시성

- `OrderProcessingService`에서 조회→상태 확인→조건부 UPDATE를 실행한다. `WHERE order_no = … AND order_state = expected_state`에 목표 상태를 명시하며 영향 행 수 1만 신규 성공이다.
- 0행이면 다시 읽어 동일 목표(배송은 송장도 동일)는 이미 처리, 나머지는 충돌/주문 없음으로 구분한다. 같은 요청이 한 단계 더 진행되지 않는다. 1보다 큰 영향 행 수는 예외로 롤백한다.
- 관리자가 DB를 읽은 후 고객 취소가 먼저 완료되면 관리자 조건부 UPDATE가 0행이다. 수취확인이 먼저 5를 만들면 관리자 4→5는 이미 처리로 안내한다. 교환/AS 상태 96/97/99도 일반 변경이 덮어쓰지 않는다.
- 고객 수취확인 매퍼의 UPDATE를 SELECT로 실행하던 선언도 UPDATE로 바로잡고 4→5만 실행한다. 취소 UPDATE는 고객 화면이 제공하는 0/1/2로 제한하고 0행이면 상세·포인트·재고 처리 전에 종료한다.
- AS 신청은 AS_LIST INSERT이므로 일반 전이와 별도다. AS 승인/복원 코드 전체의 동시성 및 부분 수량 계산은 이번에 재작성하지 않았다. 일반 주문 처리가 완료된 AS 상태를 덮어쓰는 경로는 막았지만, 기존 AS 처리의 반대 방향 무조건 갱신까지 해결했다는 의미는 아니다.
- `AdminMainService.order_state/order_state_ex` 시그니처는 보존하며 동일 처리 서비스로 위임한다. 실패를 void 성공으로 흘리지 않는다. 기존에 이 서비스만 호출하던 `AdminDao`의 두 void 메서드는 제거하고 신규 영향 행 수 반환 메서드를 사용한다. 저장소 내 호출부 검색 및 전체 컴파일로 참조를 확인했다. `AbstractDao` 전체 API는 변경하지 않았다.

## 송장과 화면

- 배포 원본 `db_insert.sql`의 ORDER_LIST 정의는 `ORDER_EXPRESS VARCHAR2(20)`이다. 택배사 전용 컬럼/수정 서비스는 현 소스에서 확인되지 않았다. `ORDER_PAY_BANK`는 결제 은행이며 택배사 저장소로 재사용하지 않는다. 신규 컬럼/테이블/배송사 API는 추가하지 않았다.
- 2→3에서만 `express`가 필수다. 문자열로 취급해 앞자리 0을 보존하며 양끝 공백을 제거한다. 빈 문자열 또는 UTF-8 기준 20바이트 초과를 거절한다. 숫자로 강제 변환하거나 택배사 형식을 추정하지 않는다. 기존 VARCHAR2 BYTE 정의를 고려한 보수적 한도이며 실제 Oracle 문자셋/컬럼 BYTE·CHAR 의미는 AWS에서 재확인해야 한다.
- 상태와 송장은 하나의 UPDATE에 포함된다. 별도 송장 수정 기능은 만들지 않는다. 이미 배송 중인 주문에 다른 송장으로 재전송하면 충돌이다.
- 목록 송장 입력의 중복 `id="express"`를 주문별 ID로 바꿔 다른 주문의 송장을 읽던 오류를 수정했다. AJAX는 기존 HTML 응답에서 결과 문구를 읽으며 실패 콜백도 처리한다. 서버 검사와 별도로 진행 중 클릭을 억제한다.
- 상태 필터 `os`와 빈 목록의 선택 상태를 유지한다. 구형 POST에 `os`가 없으면 기존 `order_state`를 필터로 사용한다. AJAX 완료 뒤 현재 URL을 새로 읽어 쿼리의 페이지값도 보존한다. 현 주문 목록에 서버 페이지 분할은 구현되어 있지 않다.
- 관리자 상세 조회 SQL에 송장을 포함하고 JSP에 표시했다. 상세 진입 전 목록 URL을 저장해 필터/페이지 복귀에 사용한다. 일반 주문 목록·상세 조회는 쓰기 호출이 없다. 잘못된 상세 주문번호/조회 결과 없음도 안내한다.
- 별도 `/asChangeForm.do`에서도 조회 시 상세 상태를 20으로 바꾸던 호출을 제거했다. 실제 `asChange_ok.do`가 호출하는 기존 `change_detail_insert` 서비스에서 DB의 AS 요청으로 원 상세 번호를 조회한 뒤, 원 상세 상태 변경과 새 상세 INSERT를 하나의 템플릿 트랜잭션으로 실행한다. 대상 없음/영향 행 수 불일치/checked 예외는 실패 및 롤백이다. 교환 폼을 반복해서 열어도 상세를 변경하지 않는다. 이는 상세 두 변경의 원자성만 확보하며 기존 교환 전체의 재고·주문·AS 처리 원자성/중복 문제를 해결한 것은 아니다.

## 실제 트랜잭션 적용 근거

`web/admin`의 web.xml은 루트에서 `classpath*:config/spring/context-*.xml`을 읽고, servlet 설정은 자식 컨텍스트에서 `stu`를 스캔한다. 단순 루트 `@Transactional` 설정만으로 자식 서비스 프록시 적용을 가정하지 않았다.

추가한 `context-order-transaction.xml`은 `orderTransactionManager`를 `DataSourceTransactionManager`로 등록하고 `orderTransactionTemplate`을 연결한다. 관리자 주문 서비스와 고객 취소 서비스가 이 템플릿을 **직접 실행**하므로 AOP 프록시/자기 호출 여부에 의존하지 않는다. 빈 이름으로 주입되어 기존 로그인에는 트랜잭션을 추가하지 않는다.

실행 `context-mapper.xml`의 SqlSessionFactory와 신규 매니저는 모두 **같은 `dataSource` 빈 객체**를 참조한다. 이 객체는 기존 log4jdbc 프록시이며 `dataSourceSpied` 풀을 감싼다. 관리자 계정 전용 세션이 참조하는 `dataSourceSpied`를 주문 트랜잭션에 잘못 연결하지 않았다. AbstractDao의 기본 SqlSessionTemplate과 MyBatis SpringManagedTransactionFactory가 Spring 연결을 사용한다.

관리자 DAO DB 예외는 RuntimeException으로 전파되어 템플릿이 롤백한다. 고객 취소의 기존 checked Exception은 콜백에서 RuntimeException으로 감싸 전체 취소를 롤백한다. 고객 수취확인은 하나의 조건부 UPDATE라 별도 다중 변경 트랜잭션을 추가하지 않았다. 고객 취소의 기존 금액/포인트 계산식 자체는 이번 변경에서 보완하지 않았다.

테스트는 실제 설정 XML을 로딩해 매니저·팩토리의 DataSource 객체 동일성과 MyBatis 트랜잭션 팩토리를 검사했다. 실제 Spring 매니저의 스레드 연결 바인딩·commit/rollback 호출도 JDBC 대역으로 확인했다. **Oracle의 잠금·롤백을 실행해 확인한 것은 아니다.**

## 유지한 고객 계약·진단 동작·이력

- URL/HTTP 매핑은 추가·삭제·변경하지 않았다. `/order_admin_a.do` 기존 ANY 조회/POST 변경, `/order_detail.do` ANY, 고객 `/order_ok.do`, `/order_cancle.do`, `/order_change.do` ANY를 유지한다. JSON으로 바꾸지 않고 기존 JSP/HTML 방식과 `order_no`, `order_state`, `express`, `os`, `mem_no` 등을 유지한다.
- `SESSION_NO/ID/NAME`, `ADMIN_SESSION_*`, 세션 생성·삭제·쿠키·CSRF·로그인 비교·권한 검사는 변경하지 않았다. 고객이 전달한 `mem_no`의 소유권 검증이나 관리자 로그인 강제를 추가하지 않았다.
- `${order_no}` 등 기존 SQL 치환을 일괄 바인딩으로 고치지 않았다. 상태 대입과 CAS의 새 값은 명시적인 업무 값이다. 주문번호 형식 검사는 누락/잘못된 요청의 기능 오류 방지를 위해 해당 처리에만 추가되어 이 입력의 비숫자 진단 페이로드 수용 여부는 이전과 달라진다. 전체 SQL 주입 취약점 보완을 주장하지 않는다.
- 평문 로그인, 기존 권한 부재, 다른 진단 URL의 명령 실행/외부 URL 조회 기능은 수정·호출하지 않았다. 메일·실제 PG·배송사·OAuth도 호출하지 않았다.
- 현재 계정 설계에는 작업 이력이 제안되어 있을 뿐, 실행 주문 매퍼/서비스에 구현된 감사 테이블 연동은 발견하지 못했다. 새 이력 테이블이나 가짜 관리자 번호를 추가하지 않았다. 기존 무세션 진단 접근은 계속 처리되며 처리자 미확인 상태다. AS_LIST.MEMBER_NO는 고객으로 유지한다.
- 후속 이력 연결 위치는 `OrderProcessingService`의 조건부 UPDATE 1행 성공 분기이며 같은 템플릿 안에서 기록해야 한다. 처리자가 있으면 요청값 대신 세션 ADMIN_SESSION_NO를 전달하고, 없으면 계정 설계에 따라 NULL/미확인으로 기록해야 한다. 현재는 전달/저장할 이력 구조가 없어 수집하지 않는다.

## 검증 결과

실제 Oracle 접속/쓰기, 스키마 변경, AWS 배포는 수행하지 않았다. 과거 `.local` 검증 파일 존재를 이번 DB 쓰기 허가로 취급하지 않았다.

| 검증 | 결과/경계 |
|---|---|
| 원래 경로 Maven 오프라인 package | common/shared-web 컴파일 성공, web WAR의 기존 target JAR가 다른 프로세스에 잠겨 패키징 실패. 서비스 중단/파일 삭제 안 함 |
| 격리 복사본 전체 Maven package | common/shared-web/web/admin 모두 성공. `-DskipTests`는 테스트 컴파일만 하므로 아래 JUnit을 별도 실행 |
| OrderProcessingTest 13개 | 통과. 명시 전이, 문자열 송장/빈 값/20바이트 초과, 누락·잘못된 형식·존재하지 않는 주문, 반복·오래된 요청, 두 스레드 관리자 경쟁, 고객 취소/수취 경합, 고객 취소 성공·중복 억제, checked 예외 롤백, Spring 설정·실행 매퍼·HTML Controller 결과 검사, 상세 송장 조회 및 교환 폼 조회 무변경/실행 시 상세 변경 롤백 |
| 기존 AdminLoginTest 7개 | 통과. 기존 사용자 로그인 작업 회귀 확인 |
| Verify-MvcMappings web/admin | 각각 103/140개 등록 통과. 실제 HandlerMapping 등록만 하며 핸들러/메일/외부 호출을 실행하지 않음 |
| Verify-Deployment | 고객/관리자 WAR의 매핑·Controller 소유·공유 자산·web.xml/index·관리자 전용 로그인 JSP 검사 통과 |
| Verify-ControllerExtraction | `/order_admin_a.do` 핸들러 본문 동일성 검사에서 실패. 서버 분리 당시 코드 본문 보존용 검사라 이번에 의도적으로 수정한 본문과 불일치함. URL 매핑 실패와 구분; 기존 사용자 검사 스크립트를 느슨하게 수정하지 않음 |
| JSP 사전 컴파일 시도 | Jasper JspC 실행 환경을 로딩하지 못해 미완료. WAR에 수정 JSP가 일치하게 포함된 사실만 확인. 실제 브라우저/JSP 렌더링은 미검증 |
| Oracle 동시 처리/실제 DB 롤백 | 미검증. DAO/JDBC 대역과 실제 Spring 매니저 사용 결과를 Oracle 검증으로 보고하지 않음 |

격리 결과: `.local/order-review/build-source/` (현 소스·설정 복사, Git에 추가하지 않음). 로그: `.local/order-review/build.log`, `tests.log`, `auth-tests.log`, `web-mappings.log`, `admin-mappings.log`. 로컬 비밀 설정은 결과 문서/로그에 출력하지 않았다.

재현 방법(Java 8 JDK와 오프라인 의존성 캐시 필요):

```powershell
# 실행 중인 target을 피하도록 common/shared-web/web/admin의 pom.xml 및 src를
# 별도 작업 디렉터리에 복사하고 루트 pom.xml도 복사한다.
$env:JAVA_HOME = '<Java 8 JDK>'
mvn -o -f <복사본>/pom.xml -Dmaven.repo.local=<캐시 절대경로> -DskipTests package
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/Test-AdminOrder.ps1 -JavaHome <JDK> -BuildRoot <복사본> -DependencyRepository <캐시>
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/Test-AdminAuth.ps1 -JavaHome <JDK> -BuildRoot <복사본> -DependencyRepository <캐시>
```

## AWS 통합 검증과 다음 단계

1. 승인된 격리 Oracle 스키마/테스트 주문을 먼저 마련한다. 실제 업무 주문으로 상태 변경 검증하지 않는다. 실제 컬럼 길이·문자셋·PK/고유 제약·트랜잭션 격리 수준과 DataSource/풀/매퍼 실사용 경로를 확인한다.
2. 두 실제 DB 세션에서 동일 기대 상태의 관리자 처리, 고객 취소와 배송 시작, 수취확인과 관리자 완료를 경쟁시켜 영향 행 수·최종 상태·송장을 확인한다. 서로 다른 송장 재전송도 충돌이어야 한다. 강제 DB 실패 시 주문·상세·재고·포인트까지 롤백되는지 격리 데이터로 확인한다.
3. Tomcat에서 빈 목록 필터, 주문별 송장 입력, 0 시작 송장, 오류 문구, context path, 목록/상세 최신 상태·송장, 돌아가기와 페이지 유지, 중복 클릭·새로고침을 확인한다. 고객 기존 URL/세션/HTML과 최신 담당자 코드를 다시 대조한다.
4. ADMIN_ACCOUNT 적용 및 로그인 상태를 별도로 확인하되 이번 결과를 관리자 접근 통제 완료로 간주하지 않는다. 감사 구조 도입 시 같은 트랜잭션에 연결하고 무세션 처리자 누락 정책을 확정한다.
5. 다음 단계는 상세별 부분 교환·환불·AS의 신청/누적 수량, 잔여 처리 가능 수량, 할인·쿠폰·포인트·배송비·금액 배분, 재고/회원 누적금액 정합성, 중복/경쟁 처리와 이력이다. 교환 전체의 서비스 트랜잭션, 잘못된 완료 매퍼 연결, AS 승인/복원의 무조건 상태 갱신, 취소의 기존 포인트 계산도 함께 검토한다. 실제 PG/배송사 연동은 별도 범위로 남긴다.
