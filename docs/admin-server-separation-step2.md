# 관리자 서버 분리 2단계

## 작업 경로와 보존 기준

- 브랜치: `feat/admin-server-separation`, 시작 커밋: `180305f`.
- 작업 프로젝트: `C:\최종프로젝트\app` (기존 Maven 단일 WAR).
- 원본은 실습환경의 `code` 프로젝트에 그대로 보존한다. 정확한 원본 경로는 1단계 inventory 문서에 있다.
- 원본의 `pom.xml`과 `src`에서 528개 파일을 작업 프로젝트로 복사하고 바이트 동일성을 확인했다. `.class` 64개와 생성된 `src/main/webapp/META-INF/maven` 파일 2개는 반입하지 않았다. `bin`, `target`, JDK/JRE, 백업 ZIP, Eclipse의 머신별 설정도 반입하지 않았다.
- 기존 관리자 UI를 포함한 모든 JSP/CSS/JS와 서비스·DAO·Mapper는 그대로 복사했다.
- 기준 소스 반입과 컨트롤러 분리는 별도 로컬 커밋으로 구분한다. 원격 푸시/PR/머지는 하지 않는다.

## 비밀값이 있는 파일의 로컬 보존

기존 실행 설정을 바꾸지 않기 위해 아래 실제 파일은 원래 상대 경로에 그대로 복사한 후 Git에서 제외했다. Git에는 `app/config-examples/` 아래 같은 상대 경로로 값이 제거된 예시만 저장한다.

1. `src/main/resources/config/spring/context-datasource.xml`: DB 설정.
2. `src/main/webapp/WEB-INF/config/action-servlet.xml`: 기존 MVC 설정과 메일 계정 설정.
3. `src/main/webapp/WEB-INF/tiles/header.jsp`: 외부 로그인 식별자.
4. `src/main/webapp/WEB-INF/views/login/loginForm.jsp`: 외부 로그인 식별자 및 기존 주석.
5. `src/main/webapp/WEB-INF/views/loginCallback.jsp`: 외부 로그인 식별자.

실제 파일의 로직·설정값·기존 검증 및 주석 상태는 변경하지 않았다. 예시는 설정값 자리만 `LOCAL_*_VALUE` / `LOCAL_OAUTH_CLIENT_ID`로 대체했으며 자동 로딩되지 않는 프로젝트 루트 아래에 둔다. 원본 설정값은 문서나 커밋에 기록하지 않는다.

새 체크아웃에서는 `app/scripts/Initialize-LocalSettings.ps1`을 실행하면 누락된 실제 파일만 예시에서 복사한다. 이미 있는 파일은 덮어쓰지 않는다. 실제 실행에는 로컬 설정값이 필요하다. 현재 PC에서는 실제 파일 5개가 이미 준비되어 있다. 앞으로 이 파일의 구조를 수정할 때는 비밀값 없는 예시도 함께 관리해야 한다.

## Eclipse 적용

1. 기존 `code` 프로젝트는 원본으로 유지한다. 해당 프로젝트에 F5를 눌러도 `app`의 변경이 들어가는 것은 아니다.
2. `File → Import → Maven → Existing Maven Projects`에서 `C:\최종프로젝트\app`을 선택한다.
3. 프로젝트 Properties → Resource → Location이 `C:\최종프로젝트\app`인지 확인한다. Maven 프로젝트 이름과 기존 프로젝트 이름은 다를 수 있다.
4. 기존 Java 8 프로젝트이므로 Installed JREs/프로젝트 JRE를 Java 8로 맞춘다. 서버 런타임은 기존 `javax.servlet` 기반 Tomcat 환경을 사용한다.
5. Maven → Update Project 후 Java 빌드 결과를 확인한다.
6. Tomcat의 Add and Remove에서 실제 실행할 프로젝트를 `app`에서 가져온 프로젝트로 선택한다. 동일 컨텍스트에 원본과 작업 프로젝트를 동시에 배포하지 않는다.
7. 기존 URL을 비교하려면 기존 컨텍스트 경로를 유지한다. Publish 후 브라우저 캐시를 새로고침한다.

이 단계는 서버를 둘로 나누지 않는다. 기존 DispatcherServlet의 전체 `stu` 스캔이 새 컨트롤러도 등록하는 단일 애플리케이션이다.

## 단계별 변경과 검증

### 로컬 커밋 구분

- 기준 소스 반입: `951bb4c` — `feat: 관리자 서버 분리를 위한 기준 소스 반입`.
- 컨트롤러 추출: 별도 후속 커밋 — `refactor: 기존 동작을 유지하며 사용자 관리자 컨트롤러 분리`.
- 원격에는 푸시하지 않는다. 기준 커밋의 `pom.xml`과 컨트롤러를 이용해 변경 전후를 재검증할 수 있다.

### 컨트롤러 추출

| 기존 파일 (src/main/java 기준) | 새 파일 | 이동한 메서드 |
|---|---|---|
| stu/admin/event/AdminEventController.java | stu/shop/event/EventController.java | eventListView, eventListView_POST, detailViewForm, detailView (4개) |
| stu/admin/coupon/AdminCouponController.java | stu/shop/coupon/CouponController.java | couponSave (1개) |
| stu/commom/controller/CommonController.java | stu/admin/server/AdminServerController.java | command: /checkPing.do (1개) |
| stu/board/notice/NoticeController.java | stu/admin/notice/AdminNoticeController.java | openNoticeWrite, insertNotice, openNoticeUpdate, updateNotice, deleteNotice (5개) |
| stu/board/faq/FaqController.java | stu/admin/faq/AdminFaqController.java | openFaqWrite, insertFaq, openFaqUpdate, updateFaq, deleteFaq (5개) |
| stu/shop/goods/GoodsController.java | stu/admin/goods/AdminGoodsController.java | goodsWriteForm, goodsWrite, deleteGoods, goodsModifyForm (4개) |

합계 20개 메서드이며 기존 파일 6개와 신규 파일 6개로 구성한다. 신규 패키지의 서비스 타입 import와 기존 이름 그대로의 @Resource 필드를 연결했다. 신규 컨트롤러는 기존 `stu` 스캔으로 등록된다. 신규 클래스의 불필요한 import만 정리했다.

기존 클래스의 이동 대상 외 메서드와 설정은 유지했다. 특히 `/shop/goodsModify.do`는 GoodsController, `/common/redirection.do`는 CommonController에 남는다. 주석·비활성 분기·OS 명령 실행·외부 URL 조회·에디터 업로드·기존 세션 조건을 바꾸지 않았다. 기존 클래스명에서 사용하던 @Controller 기본 빈 이름은 유지하고 신규 빈 이름만 추가했다.

서비스/DAO/Mapper, 로그인, JSP/Tiles/CSS/JS, 요청 경로, DB 스키마와 파일 저장 경로는 이 추출 작업에서 수정하지 않았다. 메서드 이동으로 남은 기존 설명 주석도 임의 삭제하지 않았다.

### 검증 결과

| 검사 | 결과 | 범위 |
|---|---|---|
| 반입 파일 보존 | 통과 | 원본과 작업 복사본 528개 파일의 바이트 일치 확인 후 기준 커밋 생성 |
| 실제 설정값의 Git 제외 | 통과 | 실제 파일 5개 ignore 확인. 스테이징에서 DB 접속 문자열/비밀번호/외부 로그인 식별자가 발견되지 않음. 기존 코드에 쓰이는 발신 이메일은 비밀값으로 취급하지 않음 |
| 로컬 초기화 스크립트 | 통과 | 이미 있는 설정 파일 5개를 덮어쓰지 않고 유지 |
| 전체 요청 매핑 보존 | 통과 | 137개 매핑, 고유 URL 132개 유지. HTTP method 제한 없음 및 중첩 GET/POST 매핑 유지. 새 중복 매핑 없음 |
| 메서드 보존 | 통과 | 137개 핸들러의 어노테이션·시그니처·본문·내부 주석을 기준 커밋과 비교. CRLF/LF 차이만 정규화했고 공백·검증·서비스 호출 로직은 그대로 |
| 이동 범위 | 통과 | 20개만 신규 컨트롤러 6개로 이동. goodsModify와 redirection은 원래 위치 유지 |
| 분리 전 Maven package | 성공 | Java 8, 기존 pom.xml 그대로 단일 stu.war 생성 |
| 분리 후 Maven clean package | 성공 | Java 8로 전체 70개 Java 소스 컴파일 및 단일 stu.war 생성 |
| Spring MVC 등록 검증 | 통과 | 서비스/DB 설정 없이 컨트롤러 타입만 등록. 22개 컨트롤러에서 137개 매핑, 신규 6개 각각 4/1/1/5/5/4개 등록 확인 |
| 원본 실습환경 | 보존 | 준비 단계 594개 파일 manifest와 해시 비교, 추가/삭제 및 원본 변경 없음 |
| 추출 외 파일 | 보존 | 기준 소스 manifest 대비 기존 Controller 6개 외 pom.xml/src 파일 바이트 변화 없음. 로컬 실제 설정·UI 수정 유지 |

최종 확인에서 원본 594개 파일의 해시와 파일 개수가 일치했고, 작업 복사본의 기존 컨트롤러 6개를 제외한 522개 파일도 반입 시점과 바이트 단위로 일치했다. import 정리 후 오프라인 `clean package`를 다시 수행해 성공했고, 최종 빌드 결과물로 MVC 등록 검사도 통과했다.

빌드 도구는 Git 제외 경로 `.local/tooling`에만 준비했다. 시스템 Java나 PATH는 변경하지 않았다. 실습환경에 동봉된 JDK 1.8.0_202의 java 실행이 Java 런타임 로딩 오류로 실패하여, 별도 Temurin 1.8.0_504 및 Maven 3.9.9를 사용했다. 의존성 캐시도 `.local/m2`에 한정했다. POM 의존성 버전과 저장소 설정은 바꾸지 않았다.

Maven의 JUnit 테스트는 `-DskipTests`로 건너뛰었으며 기존 프로젝트에 Java 테스트 소스는 없다. 검증용 Python 스크립트와 Spring MVC 메타데이터 등록 검사 결과를 JUnit/실제 HTTP 테스트 성공으로 표현하지 않는다.

기존 WAR 플러그인에서 인식하지 않는 설정, 일부 레거시 의존성의 manifest classpath 및 기존 Java 경고가 있다. 소스의 기존 trailing whitespace도 보존해 기준 소스 반입/이동 행에서 whitespace 검사 경고가 발생할 수 있다. 경고를 없애기 위한 코드·POM·기존 공백 일괄 정리는 하지 않았다.

### 재검증 명령

프로젝트 루트에서 실행한다. Java 8 및 Maven 경로는 현재 로컬 도구 경로를 사용한다.

```powershell
$env:JAVA_HOME = (Get-ChildItem .local/tooling/jdk8 -Directory | Select-Object -First 1).FullName
& .local/tooling/apache-maven-3.9.9/bin/mvn.cmd -f app/pom.xml "-Dmaven.repo.local=C:\최종프로젝트\.local\m2" -B -DskipTests clean package
python app/scripts/Verify-ControllerExtraction.py --baseline 951bb4c
& app/scripts/Verify-MvcMappings.ps1 -JavaHome $env:JAVA_HOME
```

`app/target/stu.war`는 로컬 설정이 포함될 수 있는 실행 결과물이며 Git에서 제외한다. 검증 스크립트는 진단용 요청·컨트롤러 메서드·DB를 실행하지 않는다.

### 실행 미검증과 다음 단계

- 실제 Tomcat 배포, JSP 렌더링, 로그인/세션, 주문·쿠폰·이벤트·파일의 DB/HTTP 연동은 실행하지 않았다. 1단계 문서 V01~V15를 Eclipse/Tomcat의 기존 실습환경에서 비교해야 한다.
- 관리자 메인 등 누락된 JSP, Q&A 비밀번호 경로 불일치, FAQ의 공지 URL 연결, 리뷰 수정의 상품 URL 교차 호출은 기존 상태로 남겼다.
- 아직 사용자/관리자 WAR 분리, 도메인 변경, 공통 파일 저장소 전환, 관리자 인증 추가/강화는 하지 않았다.
- 다음 작업은 현재 단일 WAR의 실제 기능 비교와 사용자/관리자 WAR 구성이다. 공유 서비스·게시판 조회·진단 경로 배치, 관리자 호스트의 기존 세션 재현 및 호환 URL 정책을 먼저 확정해야 한다.
- 이후 단계에서도 기존 취약 코드와 접근 조건을 그대로 유지한다. 원격 푸시는 후속 작업까지 마친 뒤 한 번에 수행한다.
