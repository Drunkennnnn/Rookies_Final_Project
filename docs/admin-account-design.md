# 관리자 전용 계정 DB 설계

설계일: 2026-10-28. [현재 기준선](admin-development-baseline.md)의 로컬 스키마 실측과 소스를 근거로 한다. 애플리케이션 구현과 SQL 실행은 하지 않았다. ADMIN_ACCOUNT와 번호 시퀀스는 현재 스키마에서 발견되지 않았으며 고객 최신 코드/다른 스키마에는 존재할 수 있으므로 적용 직전 재확인이 필요하다.

## Oracle 구조

현재 접속 DB는 Oracle 26ai Free `23.26.3.0.0`, AWS Oracle은 미확인이다. identity, sequence 컬럼 default, IF NOT EXISTS 같은 버전별 확장 없이 명시적 NEXTVAL과 기본 Oracle 자료형/제약으로 설계했다. 실측 버전에서 사용할 수 있는 문법을 선택했지만 실제 DDL 구문 실행 검증은 하지 않았다. [Oracle 자료형 문서](https://docs.oracle.com/en/database/oracle/oracle-database/26/sqlrf/Data-Types.html)에 따라 길이 단위를 CHAR로 명시하고, [제약 문서](https://docs.oracle.com/en/database/oracle/oracle-database/26/sqlrf/constraint.html)에 맞춰 PK/UNIQUE/NOT NULL/CHECK를 구분했다.

| ADMIN_ACCOUNT 컬럼 | 자료형 | 필수/기본값 | 의미 |
|---|---|---|---|
| ADMIN_NO | NUMBER(10,0) | 필수, PK | ADMIN_ACCOUNT_NO_SEQ.NEXTVAL을 명시해서 부여 |
| LOGIN_ID | VARCHAR2(50 CHAR) | 필수, UNIQUE | ASCII 소문자/숫자로 시작, 나머지 소문자·숫자·`_ . -`, 1~50자 |
| ADMIN_PASSWD | VARCHAR2(100 CHAR) | 필수, 기본값 없음 | 기존 MEMBER_PASSWD와 같은 진단용 평문 저장·비교 방식. 해시 도입 안 함 |
| ADMIN_NAME | VARCHAR2(100 CHAR) | 필수, 기본값 없음 | 표시 이름. seed는 공백만 있는 이름 거부 |
| ADMIN_ROLE | VARCHAR2(20 CHAR) | 필수, `'ADMIN'` | 현재 유효값 ADMIN 하나. 다중 권한 체계는 후속 요구 확인 후 확장 |
| ACTIVE_YN | CHAR(1 CHAR) | 필수, `'Y'` | Y/N CHECK. 계정 비활성에 사용 |
| CREATED_AT | DATE | 필수, SYSDATE | DB 서버 시각으로 생성일시 |
| LAST_LOGIN_AT | DATE | NULL 허용 | 최초 로그인 전 NULL, 실제 관리자 인증 성공 후만 SYSDATE 갱신 예정 |

PK_ADMIN_ACCOUNT, UQ_ADMIN_ACCOUNT_LOGIN, CK_ADMIN_ACCOUNT_LOGIN/ROLE/ACTIVE를 사용한다. Oracle 빈 문자열은 NULL이므로 필수값에 빈 문자열을 저장할 수 없다. 비밀번호는 고객처럼 입력 원문을 저장하며 임의 trim/대소문자 변환을 하지 않는다. 길이 초과는 Oracle 오류로 거부한다. 이름과 비밀번호는 DB 문자셋에서 표현 가능해야 한다. DATE는 시간대 정보가 없으므로 DB 서버 시각과 앱 표시 시각 차이는 배포 시 확인한다.

LOGIN_ID는 CHECK로 소문자만 저장하여 대소문자 변형 계정의 중복 의미를 피한다. 관리자 로그인 UI/서비스도 같은 입력 규칙으로 거부하고 임의 정규화하지 않는 것을 후보로 한다. 기존 MEMBER_ID의 규칙은 변경하지 않는다. DB의 NLS/콜레이션이 사용자 정의인지 적용 전 확인하고 고객이 대문자/이메일 형태 ID를 요구하면 이 설계를 먼저 수정한다. 이 규칙은 새 관리자 ID만의 기능 명세이며 기존 SQL 치환/인증 방어를 변경하는 작업은 아니다.

ADMIN_ACCOUNT_NO_SEQ는 START 1, INCREMENT 1, MINVALUE 1, MAXVALUE 9999999999, NOCYCLE, NOCACHE. 번호를 연속적 업무 번호로 해석하지 않으며 rollback/실패/동시 호출로 공백이 생길 수 있다. MEMBER_NO_SEQ와 섞지 않는다. 제약/식별자 이름은 모두 30자 이내다. 계정 추가에는 애플리케이션 DB 사용자의 기존 스키마를 사용하고 새 Oracle 사용자·권한 부여·트리거는 설계에 넣지 않았다.

## 고객 기능과 세션 호환성

MEMBER 테이블·로그인 SQL·기존 세션·URL·파라미터·JSON 응답은 유지한다. 고객 계정을 관리자 계정으로 자동 승격/복사하지 않는다. MEMBER_GRADE는 구매등급이며 관리자 로그인에서 읽지 않는다. 관리자 계정에는 MEMBER_NO FK가 필요하지 않다. ADMIN_NO와 MEMBER_NO는 값이 같아도 서로 다른 식별자다.

다음 단계 후보 세션 키:

| 키 | 저장값 |
|---|---|
| ADMIN_SESSION_NO | ADMIN_NO (Oracle NUMBER의 Java 변환 규칙 확정 필요) |
| ADMIN_SESSION_ID | LOGIN_ID |
| ADMIN_SESSION_NAME | ADMIN_NAME |
| ADMIN_SESSION_ROLE | ADMIN_ROLE |

비밀번호·조회 Map 전체를 세션/모델/응답에 넣지 않는다. 고객 `SESSION_ID/NO/NAME`, 가입용 `joinCode`와 구분한다. ACTIVE_YN=Y와 성공한 관리자 계정 조회가 관리자 세션 설정의 전제이며 고객 세션 존재만으로 관리자라고 보지 않는다. 같은 admin WAR에 고객 기능도 포함되므로 관리자 로그아웃 후보는 관리자 키만 제거하고 고객 키는 보존하는 방식이다. 고객 `/logout.do`는 현재 세션 전체를 invalidate하므로 같은 context에 두 세션 값이 공존하면 관리자 값도 사라진다. 이 기존 동작을 이번에 수정하지 않았다. 별도 WAR/context와 쿠키 이름·경로를 함께 확인해야 한다.

**테이블 추가는 관리자 접근 제어를 완성하지 않는다.** 다음 단계에서 화면/처리/JSON 전체에 어떤 관리자 인증 판별을 연결할지, 진단 시나리오에서 남길 접근 취약 동작은 무엇인지 합의해야 한다. `/admin…` 접두어 검사만으로는 상품·주문·공지·FAQ·공통 기능을 모두 포함할 수 없다. 신규 로그인 구현을 근거로 다른 기존 보안 취약 동작까지 임의 보완하지 않는다.

## 초기 계정 입력과 중복 정책

산출물: [01-create.sql](../sql/admin-account/01-create.sql), [02-seed.sql](../sql/admin-account/02-seed.sql), [03-rollback.sql](../sql/admin-account/03-rollback.sql).

고정 기본 ID/실제 비밀번호를 제공하지 않는다. 02-seed는 `seed_login_id`, `seed_password`, `seed_name`의 **실행 시 VARCHAR2 입력 bind**를 받는다. 이름·ID·암호를 SQL 문자열로 조립하거나 `&password`로 치환하지 않는다. 이는 별도 관리용 SQL 입력 방식이며 기존 애플리케이션 SQL 바인딩을 수정한 것이 아니다.

권장 수동 실행 방법은 Oracle SQL Developer의 전용 연결에서 02-seed의 `DECLARE`부터 `END;`까지만 선택하고 **문장 실행(Ctrl+Enter)**하여 bind 입력 창에 세 값을 입력하는 방식이다. 마지막 `/`는 문장 실행에 포함하지 않는다. 스크립트 실행(F5)은 이 방식에 해당하지 않는다. 도구 버전별 bind 지원·입력 기록/화면 노출은 운영자가 사전 확인한다. JDBC/OCI에서는 동일 블록을 입력 bind API로 전달할 수 있다. SQL*Plus/SQLcl에서는 호스트 VARCHAR2 bind 3개가 외부의 신뢰하는 입력 방식으로 이미 채워져 있어야 한다. 이 파일을 단독 `@02-seed.sql`로 실행해서 값을 자동 프롬프트 받는 형태가 아니다. 비밀번호를 명령행 인자·spool·Git 파일에 적지 않는다.

ID 중복은 `-20011` 오류로 중단하며 기존 비밀번호·역할·활성 상태를 갱신하지 않는다. 동시 INSERT 경쟁은 UNIQUE 제약과 `-20012` 오류로 거부한다. 잘못된 입력은 `-20010`, 길이 초과는 Oracle 기본 오류이며 기존 계정을 수정하지 않는다. 비활성 계정도 ID를 점유한다. 다른 ID로 재실행하면 별도 관리자 계정이 생성되므로 최초 계정의 ID를 운영자가 일관되게 지정해야 한다. seed는 COMMIT하지 않는다. 성공 후 동일 연결에서 ADMIN_NO/LOGIN_ID/ADMIN_ROLE/ACTIVE_YN/CREATED_AT만 제한적으로 확인하고 COMMIT 또는 ROLLBACK을 직접 선택한다. 비밀번호는 SELECT/로그 출력하지 않는다. 확인 결과를 저장소에 복사하지 않는다.

## 향후 연결 대상 파일

| 대상 | 다음 단계 제안 |
|---|---|
| `admin/src/main/java/stu/admin/login/AdminLoginController.java` (신규 후보) | 관리자 로그인 폼/처리·로그아웃. `/adminLoginForm.do`, POST `/adminLoginAction.do`, POST `/adminLogout.do`는 아직 미확정 후보 |
| `common/src/main/java/stu/admin/login/` (신규 후보) | 기존 Service/ServiceImpl/DAO 패턴으로 관리자 계정 조회·최근 로그인 갱신. 웹 모듈에 컨트롤러가 없도록 유지 |
| `common/src/main/resources/mapper/admin/AdminAccount_SQL.xml` (신규 후보) | 신규 namespace `adminAccount`, ADMIN_ACCOUNT 직접 조회. 기존 `admin` 업무 namespace와 충돌 금지 |
| `shared-web/.../WEB-INF/views/admin/`, `tiles/tiles.xml` | 로그인 JSP 및 관리자 표시/로그아웃 연결. 실제 화면 배치 관례 확인 후 관리자 WAR 전용 배치도 검토 |
| `admin/.../WEB-INF/web.xml`, shared action-servlet, 관리자 메뉴 JSP | 컨트롤러 scan·세션·메뉴 연결 범위 확인. 공유 설정 수정은 고객 WAR에 함께 반영되므로 영향 확인 먼저 |
| 기존 `LoginController`, login_SQL, 고객 header.jsp | 고객 동작 비교 기준으로만 사용. 기존 URI·세션·응답 대체 안 함 |

평문 저장·비교는 진단용 프로젝트의 현 구현 방식으로 명시적으로 유지한다. 신규 로그인에 SQL 주입 등 기능과 무관한 취약점을 추가할 요구는 없다. 실제 PG 연동, 기존 주문/환불 금액 처리 변경, CSRF·비밀번호 해시·전면 권한 보강은 범위 밖이다.

## 관리자 작업·교환/환불 이력 확장

현재 AS_LIST.MEMBER_NO는 요청 고객이며 관리자 번호로 바꾸지 않는다. 후속 `ADMIN_ACTION_LOG`와 `AS_PROCESS_HISTORY` 같은 별도 이력 테이블을 추가할 때 `ADMIN_NO NUMBER(10,0)`를 ADMIN_ACCOUNT PK로 참조하는 방향을 제안한다. 업무 대상(AS_NO, ORDER_NO/DETAIL_NO), 처리 전후 상태, 시각, 작업 종류, 결과/사유를 별도 기록한다. 비밀번호/계정 조회 전체 Map을 기록하지 않는다.

작업자는 요청 파라미터가 아닌 관리자 세션의 ADMIN_NO로 정한다. 기존 이력에 작업자가 없으면 NULL/미확인으로 두고 고객 MEMBER_NO나 가짜 기본 관리자 번호를 채우지 않는다. 이력과 실제 금액·재고·포인트·상태 변경은 하나의 업무 트랜잭션으로 연결하는 방향을 후속 설계하며 기존 부분 반영 위험과 구분한다. 이 테이블·FK·트랜잭션 구현은 이번 SQL에 없다.

관리자 퇴사/폐기는 ACTIVE_YN=N으로 처리하여 참조를 보존하고, FK에 ON DELETE CASCADE를 사용하지 않는 방향이다. 마지막 처리자만 AS_LIST에 저장하는 방식은 전체 이력의 대안이 아니다. 이력이 생긴 후 계정 테이블을 DROP하면 FK 오류 또는 추적 손실이 발생하므로 이력 보존 정책을 먼저 결정해야 한다.

## 적용 순서 (이번에는 실행하지 않음)

1. 고객 최신 코드와 AWS 실제 대상 Oracle 버전/스키마를 확인한다. USER_TABLES/USER_OBJECTS/USER_TAB_COLUMNS, 보이는 synonym과 기존 계정용 테이블을 확인한다. 유사 구조가 있으면 자동 중복 생성하지 않고 기존 구조와 통합 설계를 먼저 한다.
2. 별도 DB 연결에서 미완료 DML이 없는지 확인하고 현재 객체/제약/시퀀스·DDL·의존관계 목록과 백업을 보관한다. CREATE TABLE/SEQUENCE 권한과 공간을 확인한다. SQL을 애플리케이션 시작 시 자동 적용하지 않는다.
3. SQL*Plus/SQLcl에서 01-create를 실행한다. 기존 후보 이름·제약·보이는 synonym 충돌 시 DDL 전에 실패한다. 알 수 없는 기존 객체를 DROP/재사용하지 않는다. TABLE → 식별 COMMENT → SEQUENCE 순으로 생성한다.
4. USER_TAB_COLUMNS/USER_CONSTRAINTS/USER_SEQUENCES로 생성 정의와 MAXVALUE/필수값/기본값을 비교한다. 암호 컬럼 값은 조회하지 않는다. 생성한 객체 이름과 성공한 단계만 적용 로그에 기록한다.
5. 02-seed를 위 bind 방식으로 실행하고 제한된 컬럼을 확인하여 COMMIT한다. 잘못된 입력이면 ROLLBACK한다. 실패 시 이미 있는 계정의 값을 바꾸어 재시도하지 않는다.
6. 후속 로그인·로그아웃 구현 후 고객 코드와 격리 환경에서 검증한다. 이번 단계에는 앱이 ADMIN_ACCOUNT를 사용하지 않으므로 계정 생성만으로 관리자 화면 행동은 바뀌지 않는다.

[Oracle DDL은 암묵적으로 COMMIT한다](https://blogs.oracle.com/sql/how-to-rollback-after-create-table-commits-in-oracle-database). `WHENEVER SQLERROR … ROLLBACK`은 이미 성공한 DDL을 취소하지 못한다. 01-create 중간 실패 시 TABLE/COMMENT만 남을 수 있고 무작정 전체 재실행하면 충돌한다. 적용 로그와 메타데이터로 이번에 생긴 객체만 식별하여 정리하거나 나머지 단계를 별도 검토한다. COMMENT 전에 실패했거나 SEQUENCE가 없으면 03-rollback의 보존 장치가 의도적으로 중단하므로 자동 우회하지 않는다. 같은 이름의 기존 객체를 삭제해 재실행하는 방식은 금지한다.

## 복구 순서와 데이터 영향

1. 앱이 신규 테이블을 참조하기 전이라면 이번 객체만 제거할 수 있다. 이미 연동한 경우 로그인/업무 처리를 먼저 별도 계획에 따라 멈추고 계정·작업 이력의 보존/복원 가능성을 확인한다. 이 문서는 실제 중단/삭제의 실행 승인이 아니다.
2. 01-create 적용 로그로 **테이블과 시퀀스 둘 다 이번에 생성된 것**임을 확인한다. 테이블의 식별 COMMENT는 보조 확인이며 소유권의 완전한 증명은 아니다. 03-rollback은 해당 표식·시퀀스 존재·동일 스키마의 참조 FK를 검사한다. 타 스키마 FK·view·외부 보고서·애플리케이션 의존성은 별도 확인한다.
3. 계정 데이터가 있으면 계정 및 이력 백업/보존 정책을 확정한다. 실행 시 VARCHAR2 bind `confirm_drop_admin_account`에 `DROP_ADMIN_ACCOUNT_AND_DATA`를 명시해야 한다. SQL*Plus/SQLcl은 pre-bind한 전용 세션에서 스크립트를 실행한다. SQL Developer라면 보호용 PL/SQL 블록과 이후 DROP 문을 단계별로 실행하고 검사 실패 시 DROP을 실행하지 않는다.
4. 03-rollback은 ADMIN_ACCOUNT를 DROP하고 ADMIN_ACCOUNT_NO_SEQ를 DROP한다. PK/UNIQUE 인덱스 등 그 테이블의 종속 객체도 사라진다. CASCADE CONSTRAINTS/PURGE는 사용하지 않고 MEMBER·주문·상품·포인트 테이블/시퀀스는 참조하지 않는다. 기존 객체 전체 일괄 삭제나 권한 변경은 없다.
5. 계정 비밀번호·최근 로그인일 포함 모든 관리자 계정 행이 삭제되며 일반 ROLLBACK으로 복원할 수 없다. 휴지통/Flashback 설정에 의존하지 않는다. 복원 시 검증한 백업과 다음 번호가 MAX(ADMIN_NO)보다 큰 시퀀스를 복원해야 하며 초기 seed만으로 과거 이력과 번호를 복원할 수 없다.
6. 참조 FK가 있으면 스크립트는 중단한다. 이력을 삭제하거나 FK를 무작정 해제하여 진행하지 않는다. TABLE DROP 후 SEQUENCE DROP 실패 같은 부분 완료도 가능하므로 적용 로그와 객체 목록을 다시 대조한다. 두 객체가 이미 없거나 일부만 남은 경우 재실행을 성공 처리하지 않고 별도 확인한다.

이 설계 및 스크립트는 정적 검토만 완료했다. 버전 문법 선택과 실제 DDL·중복/rollback 실행 시험, 고객 최신 코드 통합 검증은 구분한다.

---

## 2026-10-28 후속 재확인 및 실행 산출물 보완

**이번 작업의 실행 안내는 이 절을 기준으로 한다.** 위 기존 내용과 `sql/admin-account/01-create.sql`, `02-seed.sql`, `03-rollback.sql`은 작업 시작 전에 있던 미추적 산출물이므로 수정하지 않고 보존했다. 위의 bind 사전 입력/SQL Developer 권장 방식 대신 아래의 숨김 입력 보조 도구와 SQL*Plus 절차를 제공한다. SQL Developer bind 창의 비밀번호 마스킹 여부는 검증하지 않았으므로 이번 권장 실행 경로에 포함하지 않는다.

### 기준선과 조사 범위

- 브랜치 `feat/admin-server-separation`, HEAD `618b7448ec69591e3469f8ffb0ed5dbd13f5d37f`. 시작 시 추적 파일 수정 없음.
- 시작 시 미추적: 이 설계 문서, `docs/admin-development-baseline.md`, 두 shoppingmall 조사 파일, `scripts/Inspect-AdminAccountMetadata.java`, `sql/`의 기존 SQL 세 개, `windows_security_checklist.csv`. 기존 문서 본문은 보존하고 이 절만 추가했다. 나머지 기존 파일은 변경하지 않았다.
- `C:\AGENTS.md`, 저장소 루트 및 숨김 경로를 포함한 하위 파일 검색에서 적용할 AGENTS.md를 발견하지 못했다. 저장소에 추적된 독립 `.sql`은 없지만 기존 작업 트리의 `sql/admin-account/` 배치를 존중했다. 따라서 `db/admin/`를 별도로 만들지 않았다.
- [기능 조사](shoppingmall-feature-inventory.md), [경로 CSV](shoppingmall-feature-routes.csv), [기준선 증적](admin-development-baseline.md)을 읽고 로그인·공통 DAO·실행 매퍼·관리자 POM·Spring scan·게시판 JSP를 필요한 범위에서 대조했다. 전체 기능 재조사·전체 빌드·서버 기동은 반복하지 않았다.
- `common/shared-web/web/admin`의 관리자 계정명·역할·관리자 로그인 참조 검색에서 새 관리자 인증 구조를 발견하지 못했다. 기존 SQL은 **설계 산출물**이며 계정 기능 구현 증거가 아니다. 실제 DB의 현재 객체 존재 여부는 이번에 재조회하지 않았다.
- Oracle 버전 근거는 기존 `admin-development-baseline.md`의 **DB 확인과 공유 데이터** 절에 기록된 로컬 실측 Oracle AI Database 26ai Free `23.26.3.0.0`이다. 이번 직접 실측이 아니다. **AWS Oracle 버전은 미확인**이다. JDBC 버전을 서버 버전으로 간주하지 않는다. identity/IF NOT EXISTS/시퀀스 컬럼 DEFAULT 대신 명시적 시퀀스 NEXTVAL을 사용했다.
- DB 접속·진단 엔드포인트 호출·DDL/DML·계정 생성·AWS 배포·Git commit/push/merge는 수행하지 않았다. 기존 메타데이터 조사 Java도 실행하지 않았다.

### 실행 대상 파일과 컬럼 계약

| 파일 | 용도 |
|---|---|
| [001-create-admin-account.sql](../sql/admin-account/001-create-admin-account.sql) | 충돌 사전 검사 후 테이블 → COMMENT → 시퀀스 생성, 단계별 고정 결과 표시 |
| [002-seed-admin-account.sql](../sql/admin-account/002-seed-admin-account.sql) | 입력 bind로 신규 INSERT 또는 기존 ID 유지, 전용 세션에서 COMMIT 후 종료 |
| [001-rollback-admin-account.sql](../sql/admin-account/001-rollback-admin-account.sql) | 스크립트 내부 숫자 확인 입력·표식·시퀀스·참조 FK 검사 후 신규 두 객체만 DROP |
| [Seed-AdminAccount.py](../scripts/Seed-AdminAccount.py) | Python 3 표준 라이브러리 기반 SQL*Plus 숨김 입력 어댑터. 앱 코드가 아니며 명시적 실행 시에만 DB 클라이언트를 시작 |

새 SQL 세 개는 기존 `01/02/03` 초안의 **대체 실행 세트**다. 여섯 파일을 순서대로 실행하는 마이그레이션이 아니다. 생성 정의와 테이블 표식은 기존 초안과 맞췄지만 seed의 트랜잭션/중복 처리 방식은 다르므로 실행 세트를 혼용하지 않는다.

상단 표의 타입·길이·NULL·기본값·제약 설계를 그대로 사용한다. 요청의 기본 컬럼 후보 중 `ADMIN_ID → LOGIN_ID`, `ADMIN_ACTIVE → ACTIVE_YN`, `ADMIN_CREATED_AT → CREATED_AT`, `ADMIN_LAST_LOGIN_AT → LAST_LOGIN_AT`은 **이미 있던 설계 명칭을 보존한 대응**이다. 기존 업무 테이블을 rename하는 작업이 아니다. 실제 앱은 아직 이 컬럼들을 사용하지 않는다. 번호·ID·비밀번호·이름에는 기본값이 없고 최근 로그인일만 NULL을 허용한다. PK/UNIQUE/CHECK, 길이 단위 CHAR, 시퀀스 상한과 NUMBER(10,0)의 범위가 일치한다.

초기 역할은 `ADMIN` 하나만 허용한다. 확장 시 역할 의미·CHECK 변경·서비스/세션 계약을 함께 설계하며 이번에는 역할별 접근 검사를 구현하지 않는다. 기존 초안의 소문자 ID CHECK도 보존했다. 이는 고객 MEMBER_ID의 규칙을 변경하지 않으며, 고객 최신 코드에 다른 관리자 ID 규칙이 있으면 적용 전 설계 통합이 필요하다.

### SQL*Plus 실행 방법과 입력 지원 범위

아래는 **향후 수동 적용 절차**이며 이번에는 실행하지 않았다. Oracle SQL*Plus와 Python 3이 필요하다. SQLcl의 유사 명령 지원은 이번 어댑터에서 검증하지 않았으므로 어댑터 실행 도구는 SQL*Plus로 한정한다.

1. 운영자가 고객 최신 코드·대상 스키마·Oracle 버전·NLS/문자셋·현재 객체와 제약·보이는 synonym·권한·공간을 별도 확인한다. 동등한 계정 구조가 있으면 적용을 중단하고 통합 설계를 먼저 한다. DBA 권한 계정으로 무조건 실행하지 않는다.
2. 별도 전용 세션을 사용한다. 기존 작업의 미완료 DML이 없어야 한다. 해당 스키마로 연결되는 **이미 설정된 외부 인증/Oracle Wallet TNS 별칭**을 사용한다. 어댑터는 앱 datasource나 실제 접속정보를 읽지 않으며 외부 인증 설정·권한 부여·Wallet 생성은 하지 않는다. 외부 인증이 없으면 원문 암호를 명령행/SQL에 넣어 우회하지 말고 별도 입력 어댑터를 설계한다.
3. 저장소 루트에서 `sqlplus -L /nolog`로 시작하여 `CONNECT /@<TNS별칭>` 후 `@sql/admin-account/001-create-admin-account.sql`을 실행한다. `<TNS별칭>`은 운영자가 치환하는 설명용 표기다. 스크립트는 성공/실패로 SQL*Plus를 종료한다. 세 단계의 고정 표식과 메타데이터로 생성 상태를 확인하고 민감하지 않은 적용 이력을 남긴다.
4. 생성 정의 확인 후 `python scripts/Seed-AdminAccount.py --tns-alias <TNS별칭>`을 실행한다. SQL*Plus가 PATH에 없으면 `--sqlplus <실행파일경로>`를 추가한다. 별칭은 영문·숫자·밑줄·점·하이픈만 지원한다. ID·암호 두 번·이름을 모두 숨김 입력한다. 자격증명을 인자·환경변수·파일에 전달하지 않는다. 대화형 터미널이 아니거나 숨김 입력이 불가능하면 실패한다.
5. 성공 결과는 `ADMIN_SEED_CREATED` 또는 `ADMIN_SEED_EXISTS_UNCHANGED`와 `ADMIN_SEED_COMMIT_COMPLETED`만 표시한다. 실제 ID/이름/암호/번호를 출력하지 않는다. 중복 결과는 성공 종료(0)이지만 기존 비밀번호·역할·이름·활성 여부·최근 로그인일을 변경하지 않는다. 다른 암호를 입력해도 기존 암호가 교체되었다고 해석하면 안 된다.

입력 문자열을 UTF-8 바이트의 16진수로 변환하고, 검증된 16진수만 `HEXTORAW`/`UTL_I18N.RAW_TO_CHAR(..., 'AL32UTF8')`를 통해 VARCHAR2 bind로 복원한다. **16진수는 전송 표현이며 비밀번호 해시/암호화가 아니다. DB에는 기존 진단 방식과 같은 평문이 저장된다.** 작은따옴표를 두 번 치환하거나 `&password`로 붙이지 않는다. 이름·암호의 `'`, `&`, `&&`, `%`, `!`, 역슬래시, SQL 구분자 등은 SQL/SQL*Plus 문법이 아닌 입력 데이터로 보존된다. ID는 상단의 기존 ASCII 규칙을 따른다. 암호는 1~100자, 이름은 1~100자이며 공백만 있는 이름은 거부한다. 암호의 앞뒤 공백은 보존한다. 암호 복잡도·해시·실제 로그인 보안 정책을 추가한 것이 아니다.

입력 보조 도구는 CR/LF/NUL을 포함한 U+0000~001F 및 U+007F를 거부한다. 단일 행 입력과 DB 문자셋에서 손실 없이 표현되는 유니코드를 지원한다. 변환 후 AL32UTF8 왕복 비교가 다르면 DML 전에 실패한다. Oracle의 CHAR 길이 계산과 Python의 유니코드 길이 계산이 경계 문자에서 다를 수 있으므로 DB 타입 제약이 최종 기준이다. 빈 문자열은 Oracle에서 NULL이므로 허용하지 않는다.

SQL*Plus는 `-L -S /nolog`로 실행하고 stdin 파이프로만 메모리의 입력을 받는다. ECHO/VERIFY/DEFINE를 끄고 SPOOL을 닫은 뒤 bind를 채운다. CONNECT가 프로필을 실행할 수 있으므로 연결 후에도 설정을 다시 끈다. stdout/stderr는 메모리로 수집하고 **원문을 콘솔·파일에 전달하지 않는다**. 실패 시에도 Oracle 오류 본문·SQL 텍스트·입력값 대신 고정 실패 메시지만 출력한다. 따라서 SQL 오류가 입력 16진수를 포함하더라도 어댑터는 이를 사용자 출력에 복사하지 않는다. 바인드 PRINT, SQL*Plus ACCEPT 원문 치환, 콘솔 spool 및 SQL에 실제 값 삽입은 지원 실행 방법이 아니다.

신뢰할 수 있는 SQL*Plus 실행파일과 `glogin.sql`/`login.sql` 등 클라이언트 프로필을 사용해야 한다. 입력 bind 추적·클라이언트 디버깅·서버 SQL trace/감사에서 값이 수집되는지는 별도 환경 확인 사항이며 이 도구가 서버 기록을 제어하지 않는다. 프로세스 메모리에는 일시적으로 원문·16진수가 존재하고 Python의 메모리 완전 소거를 보장하지 않는다. 실제 계정정보와 실행 캡처는 저장소·보고서에 남기지 않는다.

### 재실행·충돌·부분 실패와 복구

| 상황 | 예상 결과와 후속 조치 |
|---|---|
| 객체가 없는 상태 | TABLE → COMMENT → SEQUENCE 생성. 기존 업무 DML 없음 |
| 같은 객체/제약/synonym 이름 존재 | 사전 검사 오류 및 비정상 종료, 기존 객체 DROP/ALTER/재사용 없음. 완전 동일 정의라도 자동 성공 처리하지 않음 |
| 사전 검사 이후 동시 DDL 충돌 | Oracle 오류로 중단. 먼저 성공한 DDL은 남을 수 있음. 생성 세션 간 동시 적용 금지 |
| TABLE 생성 실패 | 스크립트 신규 객체 없음이 기대되나 실제 메타데이터와 적용 이력으로 확인 |
| COMMENT 또는 SEQUENCE 생성 실패 | 테이블 또는 COMMENT까지 남을 수 있음. 전체 파일 재실행은 충돌함. DDL은 일반 ROLLBACK으로 취소 불가 |
| 정상 신규 ID | 시퀀스 번호로 1행 생성, 역할 ADMIN/활성 Y/생성일 기본값, 최근 로그인 NULL, COMMIT 뒤 정상 종료 |
| 기존 ID | 어떤 기존 컬럼도 변경하지 않고 EXISTS_UNCHANGED 반환. INSERT 및 NEXTVAL 평가 없음 |
| 동시 신규 ID 또는 번호 충돌 | UNIQUE/PK에서 -20012 실패. 성공한 다른 세션 행은 유지. ID 중복인지 시퀀스 불일치인지 별도 확인 후 재시도 |
| 입력/변환/길이/권한 등 SQL 오류 | 실패 종료와 미커밋 DML ROLLBACK. 시퀀스 소비는 되돌아가지 않아 번호 공백 가능 |
| SQL*Plus 명령 오류 또는 도구 실패 | 어댑터는 비정상 반환·ORA/SP2/PLS/TNS 오류·완료 표식 누락을 실패(1)로 처리. 원문 출력 안 함 |
| COMMIT 응답 유실·중단 | 결과 불명 상태일 수 있음. 실패 표시는 미생성을 보장하지 않음. 같은 ID로 재확인/재실행하며 자동 재시도·UPDATE하지 않음 |
| 복구 재실행/객체 일부 부재 | 표식/시퀀스 검사에서 중단. 없음 상태를 성공으로 감추지 않음 |

새 seed는 **전용 세션에서 명시적으로 COMMIT**한다. 상단 기존 초안의 수동 COMMIT 지침과 다르다. 어댑터 없이 미완료 업무 DML이 있는 세션에 붙여 실행하지 않는다. WHENEVER SQLERROR는 SQL 오류를 실패로 반환하지만 SQL*Plus의 모든 SP2 오류를 포착하지는 못하므로 어댑터는 종료 상태와 고정 완료 표식을 함께 검사한다.

복구 전 계정 및 향후 이력의 백업/보존 방침과 적용 로그로 이번 두 객체의 소유를 확인한다. 테이블 표식은 보조 확인이며, 같은 표식을 가진 기존 테이블을 지울 수 있다는 허가가 아니다. 관리자 번호를 참조하는 이력이 생겼다면 앱/보고서/타 스키마 FK·뷰 등의 의존성을 먼저 조사한다. 스크립트는 동일 스키마 FK를 사전 확인하고, DROP에도 `CASCADE CONSTRAINTS`를 사용하지 않는다. 보이지 않는 의존성은 별도 검토한다.

두 객체가 이번에 생성된 것임을 확인하고 일반 전용 SQL*Plus 연결에서 다음 명령을 실행한다. 스크립트의 삭제 확인 질문에 숫자 `1`을 직접 입력해야 진행하며 `0` 또는 빈 입력(기본값 0)은 SQL 오류로 중단한다. `ACCEPT NUMBER FORMAT '9'`로 숫자를 검증한 후에만 SQL로 치환한다. 이것은 비밀값 없는 실행 확인으로, 암호 입력 방식과 구분한다. 외부 bind는 요구하지 않는다. 선언되지 않은 bind로 검사 블록이 SP2-0552에 의해 건너뛰어지는 문제를 피하기 위한 구성이다.

```sql
@sql/admin-account/001-rollback-admin-account.sql
```

이 절차는 DB에서 트랜잭션을 되돌리는 ROLLBACK이 아니라 **ADMIN_ACCOUNT 전체 행과 테이블, ADMIN_ACCOUNT_NO_SEQ를 삭제하는 제거 절차**다. 회원·주문·상품·재고·포인트 및 기존 시퀀스는 삭제하지 않는다. 테이블 종속 PK/UNIQUE 인덱스도 제거된다. 이력이 관리자 번호를 참조하면 삭제로 추적이 손실되므로 단순 seed 재생성은 복원이 아니다. 계정 백업과 MAX(ADMIN_NO)보다 큰 다음 번호를 가진 시퀀스 복구가 필요하다.

생성 도중 실패해 표식이 없거나 시퀀스가 없으면 통상 복구 스크립트는 의도적으로 중단한다. 그 경우 자동 우회하지 않고 적용 전후 목록과 단계 표식으로 **이번에 실제 생성된 객체만** 식별한다. 계정/참조 데이터가 없고 이번 생성임이 입증된 테이블만 남았다면 운영자가 별도 검토한 `DROP TABLE ADMIN_ACCOUNT;`만 실행한다. 시퀀스만 남았다면 같은 기준으로 `DROP SEQUENCE ADMIN_ACCOUNT_NO_SEQ;`만 검토한다. 이름만 보고 삭제하지 않는다. 생성 이후 연동/데이터가 있다면 백업과 영향 분석을 먼저 한다. 테이블 삭제 후 시퀀스 삭제 실패도 부분 완료이므로 같은 방식으로 남은 객체를 확인한다. DDL 직전·성공 후 암묵적 COMMIT은 앞선 DML에도 영향을 줄 수 있어 모든 DDL 절차는 전용 세션이 필요하다.

### 다음 로그인 구현 계약과 후속 결정

상단의 URL/파일/세션 후보를 유지한다. 다음 단계의 실제 파일 후보는 `admin/src/main/java/stu/admin/login/AdminLoginController.java`, `common/src/main/java/stu/admin/login/{AdminLoginService,AdminLoginServiceImpl,AdminLoginDAO}.java`, `common/src/main/resources/mapper/admin/AdminAccount_SQL.xml`(namespace `adminAccount`), `shared-web/src/main/webapp/WEB-INF/views/admin/adminLoginForm.jsp`와 `WEB-INF/tiles/tiles.xml`이다. GET `/adminLoginForm.do`, POST `/adminLoginAction.do`, POST `/adminLogout.do`는 기존 CSV에 없는 후보로 고객 코드 반영 후 중복을 다시 확인한다. JSP 공통 배치는 양 WAR로 복사되므로 관리자 전용 배치 여부도 후속 결정한다.

`LoginController`는 고객 `SESSION_ID/SESSION_NO/SESSION_NAME`을 설정하고 `/logout.do`에서 전체 session.invalidate()를 호출한다. 관리자 후보 `ADMIN_SESSION_NO/ID/NAME/ROLE`만 별도로 설정하고 관리자 로그아웃은 이 키만 제거하는 방향이다. 고객 로그아웃을 바꾸지 않으므로 같은 context의 관리자 키가 함께 사라지는 기존 동작은 문서화하고 연동 시험한다. 다른 WAR의 세션 객체는 별개여도 실제 host/context/cookie name/domain/path가 충돌하는지 AWS/Tomcat에서 확인해야 한다.

공지·FAQ 목록 JSP는 `SESSION_NAME`의 문자열 `admin`을 비교한다(`views/board/noticeList.jsp`, `faqList.jsp`의 sessionName 비교). 새 ADMIN_SESSION_NAME에 관리자 이름을 넣어도 기존 관리 버튼은 자동 노출되지 않는다. 이를 해결하려고 고객 SESSION_NAME을 admin으로 덮어쓰거나 이름을 권한으로 사용하지 않는다. 기존 진단 UI를 그대로 둘지, 관리자 WAR 전용 표시 조건을 추가할지는 고객 시나리오와 함께 **후속 결정**한다.

`admin/pom.xml`은 common/shared-web을 의존하고 shared-web webResources를 복사한다. 공통 action-servlet은 stu를 scan하므로 관리자 WAR에도 고객 로그인·게시판·주문 Controller가 포함된다. common의 서비스·매퍼와 공유 JSP/설정 변경은 고객 WAR에도 배포된다. 신규 Controller는 admin 모듈에 두고 고객 `/loginAction.do`를 대체하지 않는다. MEMBER와 독립된 ADMIN_ACCOUNT만 조회하며 MEMBER_GRADE를 읽거나 기존 업무 데이터를 변경하지 않는다.

향후 로그인 데이터 흐름 후보:

1. 전용 입력 객체로 ID/암호를 받아 Service → DAO → `adminAccount` 매퍼에서 현 진단 방식인 평문 일치 조회를 수행한다. 신규 기능에 SQL 주입을 추가하지 않으며 기존 매퍼의 치환/바인딩을 전면 변경하지 않는다.
2. 로그인 SELECT 결과는 `ADMIN_NO, LOGIN_ID, ADMIN_NAME, ADMIN_ROLE, ACTIVE_YN` 등 필요한 값만 반환한다. 비밀번호를 SELECT 결과 Map에 싣거나 Controller로 되돌리지 않는 방향이다. 입력 암호는 서비스/DAO 호출에만 전달하고 요청 Map 전체·쿼리 파라미터·SQL 실행값을 로그에 출력하지 않는다.
3. 활성 Y인 정상 인증 성공 시에만 최근 로그인일을 SYSDATE로 갱신하고 관리자 세션 키를 설정하는 방향이다. 비활성/실패/단순 화면 접근에는 최근 로그인일을 갱신하지 않는다. 갱신 실패 시 로그인 성공 처리 여부, 비활성 전환 후 기존 세션 재검사 주기는 후속 결정한다.
4. 성공 응답은 화면 이동 또는 합의한 최소 상태만 전달한다. 기존 고객 코드처럼 조회 Map 전체를 ModelAndView에 넣거나 JSON으로 반환하지 않는다. 새 로그인 경로의 MyBatis 파라미터/SQL DEBUG 로깅 설정과 예외 경로를 확인한다. 공통 로그 설정 변경이 필요하면 고객 진단 로그에 미치는 영향을 먼저 기록하고 해당 경로에 한정하는 방법을 결정한다. 이번에는 로그 설정도 바꾸지 않았다.

`ADMIN_ACTIVE` 후보에 대응하는 ACTIVE_YN은 계정 신규 로그인 허용의 데이터 상태이며 기존 관리자 URL 전체의 차단 정책을 자동 결정하지 않는다. 로그인 기능을 추가해도 현재 관리자 페이지/처리/JSON의 접근 조건을 일괄 강화하거나 약화하지 않는다. 기존 진단 접근 조건 유지 대상, 로그인 필수 적용 경로, 역할별 권한, CSRF·세션 정책은 시나리오에 없으므로 후속 결정 사항이다. **테이블과 seed만으로 관리자 인증·권한은 완성되지 않는다.**

향후 ADMIN_ACTION_LOG 및 교환·환불 처리 이력의 작업자에는 관리자 세션의 ADMIN_NO를 남기고 계정 PK와 연결한다. AS_LIST.MEMBER_NO는 요청 고객으로 유지한다. 과거 작업자의 미확인 값은 임의 계정으로 채우지 않는다. 퇴사 시 비활성으로 번호와 이력을 보존하고 FK/계정 물리 삭제 정책은 후속 설계한다. 이력 테이블 추가·기존 AS 컬럼 변경·환불 정합성 수정·실제 PG 연동은 이번에 하지 않았다.

진단용 평문 비밀번호·기존 SQL 치환·CSRF/관리자 접근 제어 부재 등 현 동작은 보존했다. 기존 문서가 지적한 매퍼 연결 불일치나 누락 객체 등의 일반 기능 오류는 의도된 취약점과 구분하며 이번 계정 설계의 적용 근거로 삼아 변경하지 않는다.

### 검증 및 미확인 범위

수행한 검증은 소스/문서 대조, SQL 객체·컬럼·제약·시퀀스 이름/범위 정적 점검, Python AST 구문 검사, DB 없이 실행한 입력 인코딩·거부·결과 출력 모의 검사다. 합성 입력의 작은따옴표/앰퍼샌드/역슬래시/한글 인코딩과 잘못된 별칭·ID·제어문자·빈 암호·길이 초과·공백 이름 거부를 확인했다. subprocess를 모의 객체로 대체하여 신규/기존 ID 성공, 비정상 종료, 종료 코드 0의 SP2 오류, 결과 표식 누락에서 반환 상태와 원문/16진수 비노출을 확인했다. Oracle 클라이언트는 시작하지 않았다.

기존 산출물의 SHA-256 및 기존 설계 본문 prefix 보존을 비교했고 `git diff --check`와 최종 diff/status로 추적된 앱·기존 SQL·설정에 변경이 없음을 확인했다. 신규 SQL은 미추적이므로 git diff에 나오지 않는 점을 고려해 파일 내용을 별도로 읽고 정적 assertion으로 점검했다. 신규/중복/충돌/부분 실패의 표 결과는 **예상 결과**이며 Python 모의 검사 성공이 DB 실행 검증을 대신하지 않는다.

실제 Oracle 파싱·DDL/DML·권한·중복 경쟁·트랜잭션·복구 실행, 실제 SQL*Plus 입력/프로필/Wallet/문자셋, 고객 최신 코드 통합, AWS/Tomcat 동작은 검증하지 않았다. 새 로그인 코드도 구현하지 않았다. 따라서 DB 적용 완료·AWS 배포 준비 완료·고객 코드 완전 호환을 의미하지 않는다. 고객 코드 통합 시 새 계정 구조 존재 여부, 컬럼 계약, ID 규칙/NLS, URL/응답, 관리자 UI, 공통 코드/세션/로그 설정, 이력 참조를 재대조해야 한다.
