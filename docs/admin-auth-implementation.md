# 관리자 로그인·로그아웃 구현

작성일: 2026-10-28 (Asia/Seoul). 관리자 로그인 기능을 구현한 단계이며 **관리자 전체 접근 제어를 완성한 단계가 아니다.** 실제 DB 변경·초기 계정 생성·AWS 배포·Git commit/push/merge는 수행하지 않았다.

## 기준과 사전 조사

- 브랜치 `feat/admin-server-separation`, 기준 HEAD `618b7448ec69591e3469f8ffb0ed5dbd13f5d37f`.
- `C:\AGENTS.md`, 저장소 루트와 하위 파일 검색에서 적용되는 AGENTS.md를 발견하지 못했다. README의 기존 코드 보존·기능 검증·민감정보 비포함 지침을 따랐으며, 이번 요청에 따라 pull/merge/commit/push는 하지 않았다.
- 시작 시 tracked 수정 없음. 기존 untracked `docs/admin-account-design.md`, `docs/admin-development-baseline.md`, 두 shoppingmall 조사 문서, `scripts/Inspect-AdminAccountMetadata.java`, `scripts/Seed-AdminAccount.py`, `sql/`, `windows_security_checklist.csv`를 보존했다.
- 기능 조사 문서 `docs/shoppingmall-feature-inventory.md`, `docs/shoppingmall-feature-routes.csv`, 계정 설계 `docs/admin-account-design.md` 및 생성/초기 계정 SQL의 실제 존재를 확인했다. common/shared-web/admin 소스에는 관리자 인증 구현이 없었다.
- 고객 최신 코드: 기존 baseline 문서는 아직 미반영으로 기록하고 있다. 작업 시작 시 원격 `develop`/작업 브랜치에 `git ls-remote`를 시도했으나 GitHub 443 연결 실패로 최신 상태를 확인하지 못했다. 로컬 remote-tracking ref나 과거 merge 기록만으로 최신 반영 완료를 주장하지 않는다. 브랜치 전환이나 기존 변경 덮어쓰기는 하지 않았다.

## 변경 파일과 URL

| 생성/수정 | 파일 | 역할 |
|---|---|---|
| 생성 | `admin/src/main/java/stu/admin/login/AdminLoginController.java` | 관리자 전용 화면·POST 로그인·POST 로그아웃 |
| 생성 | `common/src/main/java/stu/admin/login/AdminLoginService.java`, `AdminLoginServiceImpl.java` | 입력 규칙·활성/역할 확인·최근 로그인 갱신·최소 식별값 반환 |
| 생성 | `common/src/main/java/stu/admin/login/AdminAccountDAO.java` | 관리자 계정 전용 MyBatis 세션 사용 |
| 생성 | `common/src/main/resources/mapper/admin/AdminAccount_SQL.xml` | 실제 실행용 계정 조회/최근 로그인 갱신 매퍼 |
| 생성 | `common/src/main/resources/config/spring/context-admin-account.xml` | 기존 Spring context 패턴으로 전용 팩터리/템플릿 등록 |
| 생성 | `common/src/main/resources/config/admin-account-mybatis.xml` | 새 인증 statement만의 로그 접두어 |
| 수정 | `common/src/main/resources/log4j.xml` | 새 `adminAccountPrivate` 로거만 OFF |
| 생성 | `admin/src/main/webapp/WEB-INF/views/admin/adminLogin.jsp` | 관리자 WAR 전용 로그인 화면 |
| 수정 | `shared-web/src/main/webapp/WEB-INF/tiles/tiles.xml`, `adminSide.jsp` | 로그인 view 정의·관리자 이름·로그인 진입·POST 로그아웃 |
| 생성 | `admin/src/test/java/stu/admin/login/AdminLoginTest.java` | DB 없는 JUnit 검증 |
| 생성 | `scripts/Test-AdminAuth.ps1` | 오프라인 환경의 직접 JUnit 실행, 실패 시 비정상 종료 |
| 수정 | `docs/admin-server-separation-deployment.csv` | 실제 인증 URL 3개 추가 |
| 수정 | `scripts/VerifyMvcMappings.java`, `Verify-Deployment.py`, `Verify-ControllerExtraction.py` | 기존 매핑/핸들러 보존 검사와 정확한 인증 추가 목록·WAR 소유권 검사 |
| 생성 | `docs/admin-auth-implementation.md` | 이 구현/검증 기록 |

| HTTP | context 내부 URL | 동작 |
|---|---|---|
| GET | `/adminLoginForm.do` | 로그인 화면, 기존 관리자 인증 속성은 유지 |
| POST | `/adminLoginAction.do` | `loginId`, `password` 입력, 성공 시 `/adminMain.do`로 redirect |
| POST | `/adminLogout.do` | 관리자 속성만 제거 후 `/adminLoginForm.do`로 redirect |

기존 설계의 후보 URL과 중복이 없음을 확인하고 채택했다. 새 form action, 메뉴 링크, CSS는 `c:url`로 context path를 반영하며 Spring의 `redirect:/…`도 현재 context를 사용한다. 기존 관리자 메뉴의 다른 절대 경로 링크는 이번 범위에서 변경하지 않았다. 로그인 JSP에는 진단 방식·설정·실제 계정 정보를 표시하지 않는다. 관리자 계정 생성/비밀번호 변경 화면은 없다.

## 인증과 로그아웃 흐름

1. 로그인 POST 시작 시 관리자 세션 키 4개를 제거한다. 이전 성공 후 잘못된 계정·입력 누락·비활성·DB 오류로 재로그인하면 이전 관리자 인증이 남지 않는다. 화면 GET만으로는 지우지 않는다.
2. 설계의 LOGIN_ID 소문자 ASCII 규칙(`[a-z0-9][a-z0-9_.-]{0,49}`), 비밀번호 필수/최대 100을 서비스에서 검사한다. ID/비밀번호를 trim하거나 대소문자 변환하지 않는다. 누락/부적합 입력은 DAO를 호출하지 않고 실패 안내를 표시한다.
3. `ADMIN_ACCOUNT.LOGIN_ID`와 `ADMIN_PASSWD`를 입력과 직접 평문 일치 비교한다. 바인드 값은 새 기능의 기본 작성 방식이며 기존 고객/주문 SQL 치환이나 비교 방식을 바꾸지 않았다. SELECT는 `ADMIN_NO, LOGIN_ID, ADMIN_NAME, ADMIN_ROLE, ACTIVE_YN`만 반환한다. 비밀번호/전체 조회 Map은 Controller에 반환하지 않는다.
4. 조회 결과 없음·`ACTIVE_YN != Y`·`ADMIN_ROLE != ADMIN`은 같은 실패 안내를 사용한다. 성공 후보는 ADMIN_NO로 `LAST_LOGIN_AT = SYSDATE`를 갱신한다. UPDATE에도 활성/역할 조건을 두며 갱신 건수가 1이 아니면 인증을 저장하지 않는다. 갱신 DB 예외 역시 실패 처리한다. 조회와 갱신을 묶는 새 트랜잭션/권한 체계는 추가하지 않았다.
5. 서비스는 세션 키 4개만 담은 새 식별 Map을 반환하고 Controller는 이 값만 세션에 저장한다. 성공 redirect 모델은 비어 있으며 실패 모델에는 고정 `loginError`만 있다. DB 오류의 SQL·접속정보·파라미터·예외 상세를 제품 화면/로그에 새로 출력하지 않는다.
6. 같은 HttpSession의 새 로그인/관리자 로그아웃은 JVM 안에서 동기화한다. 반복 로그인은 동일 식별값과 최근 로그인일을 다시 설정하며 계정 생성/시퀀스 소비는 없다. 최근 로그인 갱신은 재시도마다 발생할 수 있다. 클러스터 전체의 동시성이나 기존 고객 invalidate와의 경합을 해결하는 기능은 아니다.
7. 관리자 로그아웃은 세션이 있으면 관리자 속성만 제거한다. 세션이 없거나 이미 제거됐어도 로그인 화면으로 redirect한다. 전체 invalidate를 호출하지 않는다.

## 세션과 고객 기능 영향

| 세션 키 | 저장값 |
|---|---|
| `ADMIN_SESSION_NO` | ADMIN_NO: Oracle NUMBER의 기존 MyBatis 변환값, 일반적으로 BigDecimal. int로 축소하지 않음 |
| `ADMIN_SESSION_ID` | LOGIN_ID |
| `ADMIN_SESSION_NAME` | ADMIN_NAME |
| `ADMIN_SESSION_ROLE` | ADMIN_ROLE |

비밀번호·조회 Map 전체·ACTIVE_YN·날짜를 세션에 넣지 않는다. 고객 `SESSION_NO`, `SESSION_ID`, `SESSION_NAME`, 가입용 `joinCode`는 로그인 성공/실패·관리자 로그아웃 모두 보존한다. 이름은 메뉴에서 `c:out`으로 표시한다.

기존 고객 `/loginForm.do`, `/loginAction.do`, `/socialLoginAction.do`, `/loginCallback.do`, `/logout.do`의 URL·세션·JSON 응답은 변경하지 않았다. 고객 로그아웃은 기존대로 **전체 invalidate**하므로 같은 context/세션의 관리자 속성도 제거된다. 별도 WAR의 세션/쿠키 분리는 실제 Tomcat context/cookie 설정에 좌우되며 AWS에서 검증하지 않았다.

관리자 WAR에는 고객 공통 Controller도 계속 포함된다. 고객 로그인·주문 서비스/DAO/실행 매퍼/Controller에는 이번 변경이 없고, 주문·재고·포인트·교환·환불 로직도 변경하지 않았다.

## DB 사전 조건과 미적용 SQL

기존 계정 설계와 SQL을 재사용했다. 이번 작업에서 아래 SQL을 실행하거나 DB 접속·실제 계정 조회·계정 생성을 하지 않았다.

- `sql/admin-account/001-create-admin-account.sql`: ADMIN_ACCOUNT, ADMIN_ACCOUNT_NO_SEQ 및 제약 생성. 기존 `01-create.sql`의 대안이므로 둘을 연속 마이그레이션으로 실행하면 안 된다.
- `sql/admin-account/002-seed-admin-account.sql`: 운영자가 제공하는 bind 입력으로 초기 계정 생성. 기존 `02-seed.sql` 대안과 함께 기존 설계의 실행 안내를 대조한다.
- rollback SQL도 이번에 실행하지 않았다. 스키마 변경/계정 입력은 별도의 운영자 작업이다.

인증에 필요한 컬럼/제약은 기존 설계 그대로다: ADMIN_NO NUMBER(10,0), LOGIN_ID VARCHAR2(50 CHAR) UNIQUE, ADMIN_PASSWD VARCHAR2(100 CHAR), ADMIN_NAME VARCHAR2(100 CHAR), ADMIN_ROLE VARCHAR2(20 CHAR), ACTIVE_YN CHAR(1 CHAR), CREATED_AT/LAST_LOGIN_AT DATE. 로그인은 시퀀스를 사용하지 않고 초기 계정 생성에서만 ADMIN_ACCOUNT_NO_SEQ를 사용한다. MEMBER/MEMBER_GRADE는 관리자 인증에 사용하지 않는다.

이전 baseline 조사에서는 로컬 접속 스키마에 관리자 객체가 없었으나 **현재 존재 여부를 이번에 재조회하지 않았다.** 적용 완료 증거가 없으므로 이 구현의 SQL/초기 계정 사전 조건은 미충족·미확인으로 취급한다. AWS 스키마의 객체/제약/동의어·권한·Oracle 버전·NLS 비교 규칙도 별도로 확인해야 한다. 테이블이 없으면 새 로그인은 DB 오류 안내를 표시하며 인증을 저장하지 않는다.

## MyBatis 등록과 비밀정보 로깅

매퍼는 `common/src/main/resources/mapper/admin/AdminAccount_SQL.xml`에 있으며 `views/board/mapper` 복사본이 아니다. 공통 `context-mapper.xml`의 패턴과 새 전용 팩터리 양쪽에서 파싱되지만 각각 독립 SqlSessionFactory이므로 namespace 충돌은 없다. 실제 새 DAO는 `@Resource`로 전용 템플릿을 사용한다.

기존 `dataSource`는 JDBC 쿼리/결과 표 로깅 proxy다. 새 계정 DAO에는 같은 실제 풀 `dataSourceSpied`를 직접 사용하는 전용 팩터리를 등록해 비밀번호 입력이 JDBC proxy 로그로 출력되지 않게 했다. MyBatis statement는 `adminAccountPrivate.` 접두어를 붙이고 해당 로거만 OFF로 지정했다. 전역 logImpl을 바꿔 기존 매퍼 로그에 영향을 주지 않는다. 기존 SQL/결과 로거와 다른 매퍼의 진단 동작은 보존한다.

전용 템플릿은 `autowire-candidate=false`로 등록하여 기존 AbstractDao의 타입 기반 SqlSessionTemplate 주입이 모호해지지 않게 했다. 새 DAO의 이름 기반 @Resource 주입은 정상 동작한다. 전용 팩터리는 `databaseIdProvider=null`로 시작 시 불필요한 JDBC vendor 조회를 하지 않는다. 계정 테이블 SELECT/UPDATE는 새 로그인 호출 시에만 실행된다. 따라서 새 매퍼 추가 자체로 고객 WAR 시작에 ADMIN_ACCOUNT가 필수가 되지 않는다. 기존 datasource/팩터리의 DB 연결 사전 조건까지 제거한 것은 아니다.

고객 WAR는 공통 서비스/설정/매퍼를 포함하지만 AdminLoginController와 로그인 JSP는 포함하지 않는다. 공유 Tiles에 view 이름 정의만 있으며 고객 URL로 등록되지 않는다. POM 변경 없이 기존 WAR webResources와 admin 자체 webapp 병합 방식을 사용했다.

## 유지한 진단 동작과 접근 조건

- 설계의 비밀번호 평문 저장/일치 비교, 기존 고객 인증/SQL 치환 및 응답 방식을 유지했다.
- 비밀번호 해시·Spring Security·CSRF 방어·세션 ID 재발급·쿠키 보안속성 강화·전역 인증 필터/인터셉터를 추가하지 않았다. 전체 세션 invalidate도 새 관리자 경로에 추가하지 않았다.
- **기존 관리자 대시보드·목록·처리 API의 접근 조건을 유지했다.** 로그인하지 않아도 접근 가능한 기존 URL을 이번에 일괄 차단하지 않았다. 새 세션의 존재를 모든 기존 URL이 검사하는 것은 아니다.
- 공지/FAQ의 `SESSION_NAME=admin` 화면 분기는 변경하지 않았다. 새 관리자 로그인은 고객 SESSION_NAME을 설정하지 않으므로 그 화면 분기를 자동 활성화하지 않는다.
- 기존 외부 URL 요청·명령 실행·메일·OAuth·PG 관련 코드를 검증 목적으로 호출하지 않았다. 기능과 무관한 취약점을 추가하지 않았다.

## 실행한 검증과 한계

| 검증 | 결과와 범위 |
|---|---|
| JUnit 7개 | 전부 PASS. 합성 계정 DAO 대역과 HttpServletRequest/HttpSession 대역 사용. 정상 로그인/반복 제출, 잘못된 ID·비밀번호/기존 관리자 속성 제거, 비활성/갱신 0건, 입력 누락/형식 거부, DB 예외 안내, 로그아웃/반복/세션 없음, MyBatis 설정·기존/신규 DAO 주입 검증 |
| 비밀번호 비포함 | SELECT 반환 컬럼에 비밀번호 없음, 실제 BoundSql은 `?` 2개 및 입력값 비포함, 인증 statement DEBUG 비활성, 성공 모델 비어 있음·실패 모델 고정 안내만, 관리자 세션은 4개 식별값만 저장함을 검증 |
| 고객 세션/ID | 성공/실패/관리자 로그아웃 후 고객 세 키 및 joinCode 보존·세션 ID 유지, invalidate 호출 시 테스트 실패하도록 검증 |
| DB 없는 설정 초기화 | 실제 Spring XML/MyBatis XML을 로딩하고 신규·기존 DAO 주입 확인. DB 접근 시 즉시 실패하는 DataSource 대역 사용. 기존 팩터리의 vendor 메타데이터 조회만 테스트에서 null로 대체. 새 팩터리는 실제 설정에서 null |
| 전체 reactor package | 원본 target은 기존 프로세스의 web WAR JAR 점유로 실패. 동일 소스를 `.local/admin-auth-review/build-source`에 복사하여 Java 8u504/Maven 3.9.9/기존 로컬 저장소로 전체 SUCCESS, 두 WAR 생성 |
| 테스트 실행기 | 오프라인 캐시에 surefire-junit4:3.2.5가 없어 기본 Maven test 실행은 의존성 해석 실패. `-DskipTests package`로 테스트를 컴파일한 후 `Test-AdminAuth.ps1`에서 JUnitCore로 동일 테스트 7개를 직접 실행하여 통과. 테스트를 실행한 것과 Maven에서 생략한 것을 구분함 |
| 실제 Spring URL 등록 | 새 WAR 기준 web 17 Controller/103 mapping, admin 23 Controller/140 mapping PASS. 핸들러는 실행하지 않음 |
| WAR 배치 검사 | CSV의 정확한 URL/method/handler 목록과 일치, 클래스 중복 없음, 새 Controller/JSP는 admin 전용, 공유 asset·web.xml·index 내용 일치 PASS. 합집합 140/공통 103/관리자 전용 37 |
| 기존 핸들러 보존 | Verify-ControllerExtraction PASS. 원래 137개/132경로 및 기존 handler 본문 보존, 지정한 관리자 인증 3개만 허용. 기존 다운로드 디렉터리 override 예외는 이전 검증 그대로 유지 |
| 고객 로그인·주문 diff | 해당 Controller/Service/DAO/실행 매퍼 변경 없음. 기존 동작의 실제 DB 회귀 테스트를 수행한 것은 아님 |
| JSP | 새 JSP의 WAR 포함 범위/파일 일치·context URL 사용을 정적으로 확인. 추가 Jasper JspC 컴파일 시도는 로컬 도구 class 로딩 실패로 미완료. 브라우저 렌더링/실제 HTTP·Tomcat 세션 테스트는 미수행 |
| 실제 Oracle/AWS | 미검증. Oracle DDL/seed·계정 비교·LAST_LOGIN_AT·NLS·권한과 AWS/Tomcat 운영 동작을 테스트 대역 결과로 대체하지 않음 |

처음 설정 테스트는 기존 MyBatis 팩터리의 vendor 조회를 DataSource 대역이 차단하여 실패했다. 새 팩터리의 불필요한 조회를 끄고, 기존 팩터리 조회는 테스트에서만 제외한 뒤 전부 통과했다. MS949 기본 리소스 인코딩, 기존 cast/mail class-path, WAR plugin 미인식 옵션 등의 빌드 경고는 이번 범위에서 변경하지 않았다.

비공개 증적: `.local/admin-auth-build.log`(원본 경로 실패), `.local/admin-auth-review/build.log`, `tests.log`, `jsp.log`, 복사본 `.local/mvc-verification/{web,admin}-mappings.tsv`. 복사본/생성 WAR에는 기존 로컬 설정이 포함될 수 있으므로 Git 추가·외부 공유 대상이 아니다. 기존 Tomcat을 중단하거나 배포하지 않았다.

재현 명령(설정 값 출력 없음, 루트 기준):

```powershell
$jdk = (Resolve-Path '.local/tooling/jdk8/jdk8u504-b01').Path
$repo = (Resolve-Path '.local/m2').Path
$buildRoot = (Resolve-Path '.local/admin-auth-review/build-source').Path
$env:JAVA_HOME = $jdk
$env:Path = "$jdk\bin;$env:Path"
# 위 복사본은 현재 4개 모듈의 pom/src와 루트 pom을 동일 내용으로 준비한 것.
& .local/tooling/apache-maven-3.9.9/bin/mvn.cmd -o -f "$buildRoot/pom.xml" "-Dmaven.repo.local=$repo" -DskipTests package
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/Test-AdminAuth.ps1 -JavaHome $jdk -BuildRoot $buildRoot -DependencyRepository $repo
powershell -NoProfile -ExecutionPolicy Bypass -File "$buildRoot/scripts/Verify-MvcMappings.ps1" -JavaHome $jdk -DependencyRepository $repo -Role web
powershell -NoProfile -ExecutionPolicy Bypass -File "$buildRoot/scripts/Verify-MvcMappings.ps1" -JavaHome $jdk -DependencyRepository $repo -Role admin
python "$buildRoot/scripts/Verify-Deployment.py"
python scripts/Verify-ControllerExtraction.py
```

## 고객 코드 통합·AWS 배포 전에 확인할 항목

1. 고객 담당자의 최신 코드 수령/기준 커밋 확인 후 공통 코드·URL/method·모델/JSON·세션·매퍼·UI 변경을 다시 비교한다. 신규 인증 URL/bean/namespace/계정 객체 이름 충돌 여부도 재검사한다.
2. 대상 Oracle의 ADMIN_ACCOUNT/시퀀스/제약·컬럼 계약·접속 스키마/권한/동의어/NLS와 승인된 활성 관리자 계정을 확인한다. 생성·seed SQL은 운영자가 별도 승인 범위에서 적용한다. 실제 정상/오류/비활성 인증과 최근 로그인 갱신을 확인하기 전 실제 로그인 검증 완료로 간주하지 않는다.
3. 배포물은 최신 common JAR·새 mapper와 두 설정 XML·log4j.xml·admin Controller/JSP·공유 Tiles/menu를 포함한 admin WAR다. 고객 WAR도 공통 설정 포함 상태로 시작 검사를 한다. 비밀번호 입력값 로그를 끄는 새 로거와 raw datasource 참조가 환경별 설정에서도 유지되어야 한다.
4. 환경별 비공개 datasource 설정, 기존 DB 풀 bean `dataSourceSpied`, Tomcat/Java/Oracle 호환성, 실제 WAR context path, `webBaseUrl`, 세션 cookie name/domain/path, 타임아웃, reverse proxy와 DB 시각을 확인한다. 실제 접속정보/초기 비밀번호를 소스에 고정하지 않는다.
5. 실제 Tomcat에서 JSP 렌더링·context 경로 redirect·관리자/고객 세션 공존·반복/동시 제출·고객 로그아웃 invalidate 영향을 확인한다. AWS 배포/서비스 재시작/쿠키 동작은 이번 결과로 완료를 단정할 수 없다.
6. 이후 관리자 전체 접근 제어는 별도 범위로 URL별 정책과 진단 시나리오를 합의한다. 이번 로그인 구현만으로 접근 제어 완료를 주장하지 않는다.

## 다음 작업: 주문·배송 처리 안정화

기존 baseline의 일반 기능 문제를 기준으로 주문 상태 전이·배송 입력·재요청 중복 처리·서비스 트랜잭션/부분 반영을 조사한다. `AdminDao.change_final_orderState`의 매퍼 연결 불일치, 교환 폼 조회의 상세 상태 변경 부작용, 재고·포인트·금액/환불 정합성은 격리 데이터로 검증한 뒤 별도 변경한다. 관리자 작업 이력에 ADMIN_NO를 연결하는 설계도 후속 범위이며, AS_LIST.MEMBER_NO를 관리자 번호로 재사용하지 않는다. 이번 단계에서는 해당 업무 로직을 수정하지 않았다.
