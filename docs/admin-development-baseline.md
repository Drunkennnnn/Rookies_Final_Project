# 관리자 개발 기준선 조사

조사일: 2026-10-28 (Asia/Seoul). 고객 담당자의 최신 수정 코드는 아직 반영되지 않았다. 이 문서는 **현재 체크아웃과 로컬 설정 DB**의 관찰 결과이며 최종 통합 검증 보고서가 아니다.

## 기준과 변경 보존

- 브랜치: `feat/admin-server-separation`
- HEAD: `618b7448ec69591e3469f8ffb0ed5dbd13f5d37f`
- 시작 시 tracked 수정 없음. 기존 untracked: `docs/shoppingmall-feature-inventory.md`, `docs/shoppingmall-feature-routes.csv`, `windows_security_checklist.csv`. 해당 파일은 수정하지 않았다.
- 루트·하위 저장소 및 `C:\AGENTS.md`에서 적용할 `AGENTS.md`를 찾지 못했다. 기존 docs와 scripts 배치를 따랐다. 독립 SQL 배치 관례는 없어 `sql/admin-account/`를 신설했다.
- 앱 Java/JSP/XML/POM 및 인증 동작은 변경하지 않았다. DDL·계정 INSERT·복구 SQL·HTTP 진단 요청·배포·Git commit/push/merge를 실행하지 않았다.

## 모듈과 배포

| 모듈 | 패키징·산출물 | 내용 |
|---|---|---|
| 루트 | `stu-parent`, pom | 4개 모듈 reactor, Java source/target 1.8, Spring 4.0.4 |
| common | `stu-common`, jar | 서비스, DAO, 공통 유틸, `resources/mapper/**/*_SQL.xml`, datasource 설정 |
| shared-web | `stu-shared-web`, jar | 양쪽에 포함되는 17개 컨트롤러. `src/main/webapp`은 WAR webResources로 복사 |
| web | `stu-web`, `web/target/web.war` | common/shared-web 의존, 고객용 web.xml·index.jsp |
| admin | `stu-admin`, `admin/target/admin.war` | 같은 의존성과 화면 + 관리자 전용 컨트롤러 5개, 별도 web.xml·index.jsp |

두 WAR에 shared-web의 JSP·Tiles·JS·CSS 및 common의 매퍼와 관리자 서비스까지 함께 들어간다. webResources에서 `WEB-INF/web.xml`, `index.jsp`를 제외하여 WAR별 파일을 사용한다. 실제 URL 앞에는 배포 context path가 붙으며 WAR 이름만으로 `/` 배포를 단정할 수 없다. AWS EC2/Tomcat/Oracle이라는 배포 전제 외 실제 AWS 설정·리소스·버전은 이번에 확인하지 않았다. 현재 admin web.xml의 `webBaseUrl`은 로컬 고객 서버 주소를 가리키므로 AWS 실제 설정은 재확인 대상이다.

## 관리자 화면·처리·JSON URL

전체 URL/HTTP method/소유 모듈은 기존 [배포 매핑 목록](admin-server-separation-deployment.csv)을 현 소스 및 새 빌드와 대조했다. `ANY`는 RequestMethod 제한이 없다는 뜻이며 읽기 전용이라는 뜻이 아니다. 관리자 전용 34개 **매핑**과 공통 103개 매핑으로 admin 합계 137개다. 전체 고유 경로는 132개이며, 같은 경로의 GET/POST/ANY를 별도 매핑으로 센다.

| 영역 | 화면·조회 | 처리 URL (기존 이름 보존) |
|---|---|---|
| 대시보드·회원 | GET `/adminMain.do`, ANY `/member_admin.do` | 회원 JSON ANY `/member_admin_list.do` |
| 주문·배송 | ANY `/order_admin_a.do` (`os`), ANY `/order_detail.do` (`order_no`) | POST `/order_admin_a.do` (`order_state`, `order_no`, `express`) |
| 교환·환불·AS | ANY `/as_admin.do` (`as`), `/asChangeForm.do` (`as_no`) | ANY `/as_cancle.do`, `/as_ok.do`, `/asChange_ok.do`, `/cashback_ok.do`, `/coolAs_ok.do` |
| 상품 | ANY `/shop/openGoodsWrite.do`, `/shop/goodsModifyForm.do` | POST `/shop/goodsWrite.do`, `/shop/goodsDelete.do` |
| 쿠폰 | GET `/adminCouponList.do`, GET `/adminCouponWriteForm.do`, POST `/adminCouponDetailForm.do` | POST `/adminCouponInU.do` (`TYPE=insert/modify`) 및 아래 JSON |
| 이벤트 | GET `/adminEventList.do`, GET `/adminEventWriteForm.do`, POST `/adminEventDetailForm.do` | POST `/adminEventInU.do` 및 아래 JSON |
| 서버 진단 | GET `/serverCheck.do` | ANY `/adminServer.do`, GET `/checkPing.do` (실행 금지, 소스 검토만) |

| 관리자 JSON 경로 | method | 기존 응답 키·주의 |
|---|---|---|
| `/member_admin_list.do` | ANY | `member_admin_list`, `TOTAL` |
| `/adminCouponList.do` | ANY (GET은 별도 화면) | `list`, `TOTAL`, `cmd1`, `cdm2` (기존 철자) |
| `/adminCouponDetail.do` | POST | `list`; 누락 입력 시 redirect 분기 |
| `/adminCouponWrite.do` | ANY | `NEXT_COUPON_NO`; 조회처럼 보여도 시퀀스 소비 |
| `/adminEventList.do` | POST | `list`, `TOTAL` |
| `/adminEventDetail.do` | ANY | `list`; 입력 누락 시 쿠폰 목록으로 redirect하는 기존 분기 |
| `/adminEventWrite.do` | ANY | `list`; 이벤트 번호 조회 경로의 실제 DAO 부작용 주의 |
| `/adminServer.do` | ANY | `out`; OS 프로세스 실행과 쿠폰 시퀀스 소비, 단순 JSON 조회가 아님 |

JSP는 주로 `shared-web/src/main/webapp/WEB-INF/views/{admin,coupon,event,shop}`에 있고 Tiles가 연결한다. 관리자 이름을 갖지만 **양 WAR 공통**인 `shared-web/src/main/java/stu/admin/{notice,faq}/Admin*Controller.java`도 있다. `/notice/openNoticeWrite.do`, `/notice/insertNotice.do`, `/notice/openNoticeUpdate.do`, `/notice/updateNotice.do`, `/notice/deleteNotice.do` 및 대응 `/faq/…` 5개는 고객 WAR에서도 등록된다. `/shop/goodsModify.do` 역시 공통 GoodsController의 POST 처리다. `/common/redirection.do`, `/common/downloadFile.do`, CKEditor 업로드도 공통이다. URL 접두어 `/admin`만 검사하면 모든 관리자 기능을 구분할 수 없다.

admin WAR의 공통 컨트롤러에는 고객 로그인·가입·비밀번호 찾기, 상품조회/리뷰/찜, 장바구니, 주문, 마이페이지/교환요청, 게시판, 이벤트/쿠폰, 첨부·외부 URL 요청 기능이 포함된다. WAR 분리만으로 고객용 기능이 관리자 서버에서 사라지지 않는다.

## 로그인·세션·관리자 판별 (소스 기준)

- `shared-web/src/main/java/stu/member/login/LoginController.java`: ANY `/loginForm.do`, POST `/loginAction.do`, POST JSON `/socialLoginAction.do`, ANY `/loginCallback.do`, POST JSON `/logout.do`.
- 일반 로그인은 `loginService → LoginDAO → mapper/login/login_SQL.xml:loginAction`, MEMBER의 ID/비밀번호 직접 일치 조회 후 탈퇴값과 평문을 비교한다. 세션 `SESSION_ID=MEMBER_ID`, `SESSION_NO=MEMBER_NO`, `SESSION_NAME=MEMBER_NAME`. `getMaxInactiveInterval()` 호출은 시간 설정이 아니며 web.xml의 기본 timeout은 60분이다.
- 소셜 경로는 요청 JSON의 `ID`, `Name`으로 같은 키를 저장하며 `SESSION_NO`에도 `ID`를 넣는다. 실제 고객 번호와 자료형/의미가 달라질 수 있다. 관리자 판별 근거로 사용할 수 없다.
- 로그아웃은 현재 HttpSession 전체 invalidate 후 JSON `URL`을 반환한다. 두 WAR에 동일한 코드가 있고 redirect/URL은 현재 요청 host/port/context로 만든다. 회원 탈퇴 시 myController는 고객 세션 세 키를 제거한다.
- 관리자 전용 로그인 컨트롤러·관리자 세션·계정 조회·역할 판별 로직은 소스에서 발견하지 못했다. web.xml은 인코딩 필터, action-servlet은 전체 `stu` scan 및 LoggerInterceptor를 사용한다. LoggerInterceptor는 로그 기록 후 부모 preHandle 호출이며 관리자 접근 검사가 아니다. 관리자 컨트롤러 자체에서도 계정/역할 검사를 찾지 못했다. 화면 링크 노출과 서버 접근 제어를 구분해야 한다.
- `OrderDao.updateMember`와 `mapper/member/member_SQL.xml`에서 MEMBER_TOTAL 누적 후 20만원 미만 NORMAL, 20만~50만원 미만 GOLD, 50만원 이상 VIP를 부여한다. 가입 기본 NORMAL. **MEMBER_GRADE는 구매등급이며 관리자 권한으로 재사용하지 않는다.**
- 별도 WAR의 세션은 컨테이너 context별이지만 포트만 다르면 브라우저 쿠키가 분리된다고 보장할 수 없다. 실제 context path/cookie name/domain/path 및 같은 host 배포는 다음 단계 확인 대상이다.

## DB 확인과 공유 데이터

`scripts/Inspect-AdminAccountMetadata.java`는 기존 `ProbeOracleReadOnly.java`의 접속 방식을 참고하여 로컬 datasource를 메모리에서만 읽고 JDBC 접속한다. `SET TRANSACTION READ ONLY` 후 메타데이터 SELECT만 수행하고 finally rollback/close한다. 접속 주소·계정·암호·개별 회원 데이터는 출력하지 않는다. 연결 실패 시 SQLState/오류 번호만 기록한다.

2026-10-28 직접 확인한 **현재 설정의 접속 스키마**:

- DB 제품: Oracle AI Database 26ai Free, Release/Version `23.26.3.0.0`. JDBC 의존성 버전 21.5를 서버 버전으로 간주하지 않았다. AWS Oracle 버전은 미확인.
- USER_TABLES 19개. ADMIN 이름을 가진 USER_OBJECTS는 0개. 계정·역할 유사 컬럼 검색에서 MEMBER_PASSWD(VARCHAR2 100, NOT NULL), MEMBER_GRADE(VARCHAR2 100, NOT NULL), QNA_PASSWD만 확인했다. 관리자 전용 계정/역할 컬럼은 발견하지 못했다.
- 보이는 ADMIN 관련 synonym은 Oracle 시스템 객체들이다. 후보 `ADMIN_ACCOUNT`, `ADMIN_ACCOUNT_NO_SEQ`는 없었다. 다른 스키마·비공개 시스템·고객 미반영 코드의 계정 구조까지 부재를 보장하지 않는다.
- AS_LIST는 AS_NO, AS_GUBUN, MEMBER_NO, AS_TITLE, AS_CONTENT, ORDER_NO, ORDER_DETAIL_NO, AS_STATE, AS_SDATE, AS_EDATE, ORDER_STATE로 구성되며 관리자 참조 컬럼이 없다. MEMBER_NO는 요청 고객이다.
- 저장소에서 독립 CREATE TABLE/SEQUENCE 원본 DDL 및 관리자 계정 정의를 찾지 못했다. 매퍼는 DB 정의 자체가 아니므로 직접 메타데이터 확인 범위와 구분했다.
- 현재 EVENT 테이블이 USER_TABLES에 없다. 소스 매퍼는 EVENT를 참조한다. 기존 문서의 직접 SELECT ORA-00942 결과와 부합하지만 이번에는 EVENT 데이터 SELECT를 반복하지 않았다.

| 공통 매퍼/서비스 | 공유 테이블과 영향 |
|---|---|
| `mapper/login`, `mapper/member`, `mapper/my`, Login/Join/my 계층 | MEMBER, POINT; 고객 로그인·구매등급·개인정보 |
| `mapper/admin/Admin_SQL.xml`, AdminMainService/Dao | MEMBER, ORDER_LIST/DETAIL, AS_LIST, GOODS/ATTRIBUTE, POINT, GOODS_QNA/QNA; 관리자 조회·재고·환불·상태 처리 |
| `mapper/order/Order_SQL.xml`, Order 계층 | ORDER_LIST/DETAIL, GOODS_ATTRIBUTE, MEMBER, POINT, COUPON_STATUS 등 주문·재고·금액·등급 처리 |
| `mapper/goods`, `mapper/basket` | GOODS, GOODS_ATTRIBUTE, GOODS_IMAGE, GOODS_LIKE, GOODS_QNA, REVIEW, REVIEW_IMAGE, BASKET |
| `mapper/coupon`, `mapper/event` | COUPON/COUPON_STATUS, EVENT (현재 스키마 목록에 없음) |
| `mapper/board`, `mapper/common` | NOTICE(공지 GUBUN=0/FAQ=1), QNA, UPLOAD; 주소 ZIPCODE도 고객 기능에서 사용 |

실제 로딩 매퍼는 `common/src/main/resources/mapper`다. `shared-web/.../views/board/mapper` 아래 XML 복사본은 WAR에 포함되지만 현재 classpath 매퍼 경로에 해당하지 않는다. 매퍼를 고칠 때 복사본과 실제 로딩 대상을 혼동하지 않아야 한다. 업로드 공통 `FileUtils`/CommonController는 `stu.upload.directory`, 미지정 시 기존 `D:\sts4File\`를 사용한다.

| 상태 컬럼 | 현 소스/JSP의 코드 의미 (DB 도메인 확정 아님) |
|---|---|
| ORDER_LIST.ORDER_STATE | 0 주문확인중, 1 입금확인중, 2 배송준비중, 3 배송중, 4 수취확인 단계, 5 배송완료, 96 AS요청, 97 교환요청, 98 주문취소, 99 환불완료 |
| ORDER_DETAIL.ORDER_DETAIL_STATE | 10 출고/정상 상세, 20 반품 처리 상세 |
| AS_LIST.AS_GUBUN | 1 교환, 2 환불, 3 AS |
| AS_LIST.AS_STATE | 1 신규요청, 2 처리중, 3 종결(처리 완료와 취소가 같은 상태를 사용) |
| AS_LIST.ORDER_STATE | 요청 시 기존 주문 상태를 보관/복원하는 값. AS_STATE와 혼용 금지 |

## 유지할 진단 동작과 일반 기능 문제

아래는 소스 검토만 수행했다. 원격 요청·프로세스 실행·업로드·SQL 공격 재현을 하지 않았다. 프로젝트의 의도적 취약 환경이라는 전제에 따라 보완하지 않았으며 개별 항목의 최종 진단 시나리오 분류는 고객 코드와 대조해야 한다.

| 분류 | 관찰·근거 |
|---|---|
| 유지할 진단 동작 | LoginController/login_SQL의 평문 저장·비교, 요청 JSON 기반 소셜 세션 설정, 관리자 접근 검사 부재 |
| 유지할 진단 동작 | Admin_SQL/member_SQL 등 `${…}` 문자열 치환, 요청 파라미터에 따른 처리 및 method 제한 없는 변경 URL. 바인딩·CSRF 변경 안 함 |
| 유지할 진단 동작 | `/checkPing.do`의 `check`를 `/bin/sh -c`로 전달. `/adminServer.do`도 프로세스 실행. Windows에서의 실행 가능 여부를 시험하지 않음 |
| 유지할 진단 동작 | `/common/redirection.do?url=…`은 서버 HttpURLConnection 요청 후 본문 반환. 외부 redirect라는 이름만으로 해석하면 안 됨 |
| 추가 검토 대상 | 파일 업로드/다운로드 및 입력값/JSP 출력 경로는 기존 구현 보존. XSS·파일 취약점 전체를 검증 완료했다고 판단하지 않음 |
| 일반 기능 오류, 소스에서 확정 | `common/.../stu/admin/main/AdminDao.java:change_final_orderState`가 `admin.change_final_orderState` 대신 `admin.as_final_state`를 호출. 교환/AS 완료 시 의도된 주문 상태 2 갱신과 불일치 |
| 일반 기능·정합성 위험 | `/asChangeForm.do` 화면 조회가 `change_detail_state`를 호출하여 ORDER_DETAIL을 20으로 바꿈. 폼만 열거나 처리를 중단해도 상태가 바뀔 수 있음 |
| 일반 기능·정합성 위험 | 여러 재고·상세·금액·포인트·AS 변경 호출을 하나의 처리에서 수행하지만 관련 서비스에 트랜잭션 선언을 찾지 못함. 실패 시 부분 반영·재요청 중복 가능성은 후속 격리 DB 검증 필요 |
| 일반 기능·정합성 위험 | 환불 컨트롤러에 MEMBER_TOTAL 차감 필요 주석이 남아 있고 실제 차감 호출이 없음. 포인트 부호·할인금액/수량 계산·중복 처리도 후속 확인 대상 |
| 일반 기능 오류 후보 | AdminCouponController.server의 예외 후 `sb.toString()`은 null 가능. 진단 명령 실행과 별개인 오류 처리 문제 |
| 일반 기능·정합성 위험 | 회원가입 기본 포인트가 `MAX(MEMBER_NO)`로 고객을 찾음. 동시 가입 시 다른 회원 연결 가능성이 있어 의도된 보안 취약점으로 면제하지 않음 |

이 항목들은 이번 문서·DB 설계 작업에서 고치지 않았다. 기존 [DB drift 기록](admin-server-separation-db-drift.md)의 GOODS/MEMBER before/after 차이도 미해결 기록으로 보존하며 이번 메타데이터 조회로 해결됐다고 보지 않는다.

## 실행한 검증과 한계

| 검증 | 결과 |
|---|---|
| Git 상태/HEAD, 모듈·설정·소스 검색 | 위 기준 확인, 기존 사용자 파일 보존 |
| 기존 `python scripts/Verify-ControllerExtraction.py` | PASS: 원래 import `951bb4c` 대비 137 매핑/132 경로, 중복 없음; 136 handler 동일, 다운로드 경로 override 예외만 허용 |
| 기본 경로 Maven offline `package` | common/shared-web 성공 후 web WAR의 common JAR 복사에서 다른 프로세스 파일 점유로 실패, admin skipped. 컴파일 오류로 분류하지 않음 |
| 별도 소스 복사에서 offline `package` | Java 8u504 + Maven 3.9.9 + 기존 `.local/m2`, 전체 reactor 성공, 두 WAR 생성. POM/의존성 버전 변경 없음 |
| 새 WAR의 `Verify-MvcMappings.ps1` (web/admin) | PASS: 17컨트롤러/103매핑, 22컨트롤러/137매핑. 서비스/DB 주입 없이 등록만 검증 |
| 새 WAR `Verify-Deployment.py` | PASS: web 103/admin 137, 합집합 137/공통 103/관리자 전용 34. 매핑 계획, 중복 클래스, 소유 모듈, 공통 asset 및 web.xml/index 비교 통과 |
| 읽기 전용 JDBC 메타데이터 | 접속 성공, 버전·19개 테이블·계정 관련 컬럼·AS_LIST 구조 확인. 개별 계정/암호값 미조회 |
| SQL 산출물 | 정적 검토만. DDL/seed/복구를 Oracle에서 실행하거나 DB 구문 파싱하지 않음 |

처음 매핑 스크립트 호출은 PowerShell 실행 정책에 막혀 보고서가 생성되지 않아 배포 검증도 실패했다. 검토한 기존 스크립트를 별도 PowerShell 프로세스의 `-ExecutionPolicy Bypass`로 실행하여 해결했고 시스템 정책은 변경하지 않았다. PATH 기본 Java는 25이며 빌드에는 기존 로컬 JDK8을 명시했다. 신규 JUnit 테스트 소스는 발견하지 못했고 빌드의 테스트 성공을 업무 시나리오 검증으로 해석하지 않는다.

빌드 입력은 루트 POM 및 모듈 파일 550개를 원본과 SHA-256으로 대조하여 동일함을 확인했다. 기존 빌드 경고에는 MS949 기본 리소스 인코딩, mail JAR의 activation.jar class-path 누락, 불필요한 cast 및 WAR plugin 미인식 설정이 있다. 이번 범위에서 수정하지 않았으며 성공한 package가 해당 경고의 런타임 무해성을 증명하지는 않는다. 일부 기존 콘솔/로그의 한글 경로가 인코딩 때문에 깨져 보이지만 새 문서·SQL·조사 스크립트 자체는 UTF-8 디코딩 및 대체문자/행 끝 공백 검사를 통과했다. 로그 경고를 추가로 출력하던 일회성 Python 명령도 cp949 출력 변환 오류가 있었고 UTF-8 출력으로 재조회했다. 이는 Maven 컴파일 실패와 구분한다.

로컬 비공개 증적: `.local/admin-account-baseline-build.log`, `.local/admin-account-review/build.log`, `db-metadata.txt`, `build-source/.local/mvc-verification/{web,admin}-mappings.tsv`. 복사 빌드에는 Git 제외 로컬 설정도 포함되므로 해당 폴더/생성 WAR를 Git에 추가하거나 외부 공유하지 않는다. 기존 Tomcat 프로세스는 중단하지 않았다.

재현 명령은 저장소 루트 기준이며 설정 값은 출력하지 않는다:

```powershell
$jdk = (Resolve-Path '.local/tooling/jdk8/jdk8u504-b01').Path
$repo = (Resolve-Path '.local/m2').Path
# 위 별도 복사본의 4개 모듈 + 루트 pom.xml에서 실행
$env:JAVA_HOME = $jdk
$env:Path = "$jdk\bin;$env:Path"
& .local/tooling/apache-maven-3.9.9/bin/mvn.cmd -o `
  -f .local/admin-account-review/build-source/pom.xml "-Dmaven.repo.local=$repo" package
& "$jdk/bin/javac.exe" -encoding UTF-8 -d .local/admin-account-review scripts/Inspect-AdminAccountMetadata.java
& "$jdk/bin/java.exe" -cp ".local/admin-account-review;$repo/com/oracle/database/jdbc/ojdbc8/21.5.0.0/ojdbc8-21.5.0.0.jar" `
  InspectAdminAccountMetadata common/src/main/resources/config/spring/context-datasource.xml
```

## 고객 최신 코드 반영 후

고객 URL/method/파라미터·세션/JSON 키, 공통 파일·매퍼 변경, 신규 계정 테이블과 기존 후보 이름 충돌부터 재비교한다. AWS Oracle 버전/스키마·동의어·NLS/ID 비교 방식·세션 쿠키/배포 context·EVENT 누락을 확인한다. 기존 주문·재고·금액·포인트 정합성 문제는 격리된 데이터와 승인된 시나리오에서 후속 검증한다. 실제 DB 적용/계정 생성, 로그인·로그아웃, 관리자 URL 전체의 접근 정책 및 고객 세션 공존은 아직 완료되지 않았다.
