# 관리자 서버 분리 3단계: 두 WAR 구성

분석/검증일: 2026-10-27 (Asia/Seoul). 작업 브랜치: `feat/admin-server-separation`. 시작 커밋: `7b6a2ca`.

## 결과와 작업 범위

기존 단일 `app`을 부모 POM과 하위 모듈 4개로 구성했다. Java 8 및 기존 직접 의존성의 버전·scope를 유지했다. 원본 실습환경은 변경하지 않았고 AWS·실제 DB 데이터/스키마·원격 저장소에도 변경하지 않았다.

```text
app/
├─ pom.xml                    # stu-parent (packaging pom)
├─ common/                    # stu-common.jar: 서비스/DAO/Mapper/공통 유틸
├─ shared-web/                # stu-shared-web.jar: 호환용 컨트롤러 17개
│  └─ src/main/webapp/         # 공통 JSP/Tiles/CSS/JS/CKEditor 원본
├─ web/                       # web.war: 공통 웹 기능 + 사용자용 배포 설정
├─ admin/                     # admin.war: 공통 웹 기능 + 관리자 전용 컨트롤러 5개
├─ config-examples/           # common 및 shared-web 상대 경로의 설정 예시
└─ scripts/                   # 초기화/검증/로컬 실행 도구
```

산출물:

- `C:\최종프로젝트\app\web\target\web.war`
- `C:\최종프로젝트\app\admin\target\admin.war`

2단계의 `app/target/stu.war`는 과거 빌드 결과이며 이번 배포 대상으로 사용하지 않는다. 부모 `app`과 JAR 모듈은 Tomcat에 배포하지 않는다.

## 요청 배치 및 호환성 결정

전체 요청 배치표는 [admin-server-separation-deployment.csv](admin-server-separation-deployment.csv)에 137행으로 기록했다. 키는 경로와 HTTP 메서드 조건이다. `ANY`는 기존 @RequestMapping에 메서드 제한이 없음을 뜻한다.

| 구분 | 컨트롤러/매핑 | 사용자 WAR | 관리자 WAR |
|---|---|---:|---:|
| 기존 사용자 흐름과 호환용 공통 웹 | 컨트롤러 17개 / 매핑 103개 | 포함 | 포함 |
| 관리자 전용 | 컨트롤러 5개 / 매핑 34개 | 제외 | 포함 |
| 합계 | 고유 매핑 137개 / 경로 132개 | 103개 매핑 | 137개 매핑 |

관리자 전용 5개는 `AdminMainController`(13), `AdminCouponController`(9), `AdminEventController`(7), `AdminGoodsController`(4), `AdminServerController`(1)이다. 컨트롤러 클래스는 관리자 모듈에만 존재하고 사용자 WAR에는 포함되지 않는다.

공통 웹 103개는 1단계의 역할 분류에서 ‘공통’ 19개만을 뜻하지 않는다. 다음 기존 흐름을 그대로 유지하기 위해 사용자 컨트롤러도 관리자 WAR에서 재사용한다. 사용자 컨트롤러를 복제하지 않고 shared-web JAR 하나를 양쪽에서 사용한다.

- `MyOrderController`의 관리자 서비스 호출, 이벤트/쿠폰의 관리자 DAO 사용은 common JAR 내부 직접 호출로 유지한다. 별도 HTTP API로 바꾸지 않는다.
- 관리자 상품 저장 후 `redirect:/main.do`가 관리자 호스트에서도 기존 메인 화면을 열고, 그 화면의 링크/폼/AJAX가 계속 동작하도록 사용자 기능 전체를 관리자 WAR에서도 제공한다.
- `/shop/goodsModify.do`는 원래 GoodsController에 두고 양쪽에서 제공한다. 리뷰 수정의 기존 상품 수정 URL 교차 호출을 바꾸지 않았다.
- 공지/FAQ 조회와 관리 메서드, Q&A, 로그인·회원가입·마이페이지 등 기존 연결 화면을 함께 제공한다. 사용자 호스트에서 원래 가능했던 공지/FAQ 관리 직접 요청도 없애지 않았다.
- 이벤트 조회·쿠폰 받기는 관리자 미리보기 및 본문 링크에서도 기존 동일 호스트 경로로 동작할 수 있다. 본문 `<a href="/couponSave.do?...` 문자열 형식을 바꾸지 않는다.
- 외부 URL 조회 `/common/redirection.do`와 업로드/다운로드는 양쪽에 그대로 둔다. 서버관리 `/checkPing.do`와 `/adminServer.do`는 관리자에만 있다.

**이 배치가 관리자 WAR를 사용자 화면이 전혀 없는 애플리케이션으로 만드는 것은 아니다.** 이번 목표는 관리자 전용 코드의 배포 분리와 기존 기능 호환이다. 공통 103개를 관리자에서도 재사용하는 이유를 배치표에 명시했다. 사용자용 WAR 모듈 자체에는 중복 컨트롤러 소스를 두지 않는다.

**호스트 변경에 따른 재현 차이:** 사용자 WAR에서 제외한 관리자 전용 34개 매핑은 이제 사용자 호스트의 같은 URL에서 404다. 관리자 호스트의 동일 경로에서는 기존 접근 조건으로 제공한다. 로그인/권한 검사를 추가한 것은 아니다. 이전 사용자 호스트의 진단 URL을 사용하던 실습은 관리자 호스트로 주소를 바꿔야 한다. 컨트롤러를 다시 사용자 WAR에도 넣어 이 경계를 무효화하지는 않았다.

## Maven / Spring / 화면 구성

- 부모 POM의 원래 의존성 선언·버전·scope, Java 1.8, 기존 컴파일러/war 플러그인을 유지했다. 자식에는 common 및 shared-web 모듈 의존성만 추가했다.
- common JAR에는 컨트롤러가 없고 기존 서비스/DAO/Mapper 및 공통 인자/로그 유틸이 있다. 역할별 WAR는 같은 JAR를 사용하지만 런타임 인스턴스·세션·DB 커넥션 풀은 별개다.
- shared-web에는 호환 컨트롤러와 하나의 JSP/정적 파일 소스를 둔다. 두 WAR의 Maven WAR 플러그인 `webResources`가 동일한 웹 파일을 복사한다. 필터링하지 않으며 WEB-INF/web.xml과 index.jsp만 역할별 소스를 사용한다.
- 실제 action-servlet.xml의 기존 `stu` 전체 스캔, CustomMapArgumentResolver, jsonView, MultipartResolver, Tiles/JSP resolver, 메일 빈과 기존 인터셉터 패턴을 그대로 유지했다. 역할 경계는 실제 패키징되는 컨트롤러 클래스 집합으로 결정된다.
- 자식 web.xml은 각각 독립 파일이며 DispatcherServlet의 `*.do`, 기존 root/child context 설정과 세션 시간 60분을 유지한다. 관리자 스캔에서 공통 컨트롤러를 다시 소스 복제하지 않아 중복 등록을 피했다.
- 사용자 index.jsp는 기존 `/main.do` forward다. 관리자 index.jsp는 `/adminMain.do`로 forward한다. **기존 adminMain JSP 누락 문제를 이번 작업에서 고치지 않았으므로 관리자 첫 화면의 실제 DB/뷰 흐름은 별도 확인 대상**이다. DB 없는 로컬 검증은 `/loginForm.do`와 등록 폼을 사용했다.
- adminSide.jsp의 ‘쇼핑몰로 이동’ 링크 한 곳만 `${initParam.webBaseUrl}/main.do`로 바꿨다. web.xml의 webBaseUrl은 사용자 쪽 빈 문자열, 관리자 쪽 `http://127.0.0.1:8080` 예시다. 실제 호스트는 Tomcat Context의 `<Parameter name="webBaseUrl" ... override="false"/>`로 지정한다. 그 외 메뉴·폼·AJAX·JSP와 기존 관리자 UI는 그대로다.
- Maven이 생성하는 META-INF/MANIFEST.MF는 패키징 메타데이터라 원본 파일과 바이트 비교 대상에서 제외했다. 나머지 공유 화면/정적 파일과 각 모듈의 web.xml/index는 WAR 내용과 바이트 단위로 비교했다.

참고한 공식 문서: [Maven 외부 웹 리소스](https://maven.apache.org/plugins/maven-war-plugin/examples/adding-filtering-webresources.html), [Tomcat Resources / DirResourceSet](https://tomcat.apache.org/tomcat-9.0-doc/config/resources.html). 기존 WAR 플러그인 버전에서 실제 빌드 결과로 동작을 확인했다.

## 취약 코드 보존과 불가피한 변경 3곳

보안 기능, 입력 검증, 인증·인가, CSRF, 비밀번호 처리, 진단 코드, 비활성 분기, 기존 오류를 수정하지 않았다. 메서드 이동·모듈 배치 자체 외 기존 소스 내용의 변경은 다음 3곳뿐이다.

| 파일 | 전후 차이 | 이유와 보존 조건 |
|---|---|---|
| common/.../FileUtils.java | 고정 filePath → `System.getProperty("stu.upload.directory", 기존경로)` | 두 서버의 첨부 파일 저장 위치 지정. 옵션이 없으면 기존 `D:\sts4File\`. 파일명/검증/처리 방식 유지 |
| shared-web/.../CommonController.java | 다운로드의 경로 문자열만 같은 JVM 옵션으로 선택 | 기존 저장 파일을 같은 디렉터리에서 읽도록 연결. 파일 조회 SQL·다운로드 헤더·취약 동작은 동일 |
| shared-web/.../adminSide.jsp | 쇼핑몰 링크에 webBaseUrl 접두사 추가 | 두 호스트 간 명시적 화면 이동 한 곳만 처리 |

핸들러 136개는 원래 어노테이션·시그니처·본문·주석이 그대로이고, 다운로드 1개는 위 경로 식 한 곳만 바뀐다. 검증 스크립트는 이 정확한 치환만 허용한다. 신규 모듈 POM, 역할별 web.xml/index, 실행 도구는 배포 구성용 추가 파일이다.

## 세션과 파일

### 세션

각 Tomcat의 세션은 독립적이다. 새 관리자 로그인이나 세션 공유를 추가하지 않았다. 관리자 호스트에도 기존 LoginController와 로그인 화면이 있으므로 게시판의 admin 세션 UI를 재현하려면 관리자 호스트에서 기존 로그인 흐름을 사용한다. 기존 SESSION_ID/SESSION_NO/SESSION_NAME과 문자열 비교 조건은 그대로다.

관리자 전용 컨트롤러에 없던 인증 검사를 추가하지 않았다. 로그인/로그아웃은 실행 중인 호스트의 세션만 처리하며, adminSide의 기존 `#` 로그아웃 링크도 바꾸지 않았다. 두 사이트 동시 로그인·로그아웃 기능이 생기는 것은 아니다.

동일한 127.0.0.1의 서로 다른 포트로 두 ROOT 앱을 열면 쿠키는 포트별로 분리되지 않는다. 로컬 실행 도구의 Context에만 `WEBJSESSIONID`와 `ADMINJSESSIONID`를 지정해 서로 덮어쓰지 않게 했다. WAR의 로그인 로직이나 세션 키를 바꾸지 않았고 새 인증 조건도 없다. 실제 서로 다른 도메인 배포에서는 호스트별 기본 쿠키 설정을 사용할 수 있다.

### 파일

- JVM 옵션: `-Dstu.upload.directory=공유절대경로/`. **경로 끝 구분자 포함**. 옵션이 없으면 기존 경로다.
- 로컬 공통 경로: `C:\최종프로젝트\.local\shared-uploads`.
- 각 Tomcat ROOT Context의 PreResources/DirResourceSet이 `/file`을 이 디렉터리에 연결한다. 기존 에디터의 `getRealPath("/file")`·본문 URL·고정 길이 이미지 추출 코드는 바꾸지 않는다.
- 파일 유틸과 다운로드의 JVM 옵션도 같은 디렉터리를 가리킨다. 기존에 다른 두 저장 위치에 있던 실제 파일은 자동으로 이동하지 않았다. 기존 데이터를 사용할 때 필요한 파일을 이 공유 디렉터리에 별도로 준비해야 한다.
- AWS에서 두 인스턴스에 동일한 디렉터리 내용이 보이도록 하는 저장소 마운트는 후속 배포 작업이다. 이 단계에서는 AWS 저장소를 생성하지 않았다.
- OS 명령·외부 URL 조회는 배치된 서버의 OS/권한/네트워크 출발지를 사용한다. 코드가 같아도 실습 대상 환경이 달라지는 점은 유지/기록 대상이다.

## 로컬 설정 파일

실제 설정값은 아래 경로에 그대로 이동했으며 Git에서 제외된다. 예시는 `app/config-examples/` 밑의 같은 모듈/상대 경로에 있다.

1. `common/src/main/resources/config/spring/context-datasource.xml`
2. `shared-web/src/main/webapp/WEB-INF/config/action-servlet.xml`
3. `shared-web/src/main/webapp/WEB-INF/tiles/header.jsp`
4. `shared-web/src/main/webapp/WEB-INF/views/login/loginForm.jsp`
5. `shared-web/src/main/webapp/WEB-INF/views/loginCallback.jsp`

`Initialize-LocalSettings.ps1`은 누락된 파일만 예시에서 복사한다. 현재 로컬 실제 값 5개를 덮어쓰지 않는 것을 확인했다. 예시에는 실제 비밀번호/토큰/외부 로그인 식별자를 넣지 않는다. WAR에는 실행용 실제 설정이 포함되므로 target 결과물도 Git에서 제외한다.

## 빌드와 로컬 실행

프로젝트 루트 `C:\최종프로젝트`에서:

```powershell
$env:JAVA_HOME = (Get-ChildItem .local/tooling/jdk8 -Directory | Select-Object -First 1).FullName
& .local/tooling/apache-maven-3.9.9/bin/mvn.cmd -f app/pom.xml "-Dmaven.repo.local=C:\최종프로젝트\.local\m2" -B -DskipTests clean package
python app/scripts/Verify-ControllerExtraction.py --baseline 951bb4c
& app/scripts/Verify-MvcMappings.ps1 -JavaHome $env:JAVA_HOME -Role web
& app/scripts/Verify-MvcMappings.ps1 -JavaHome $env:JAVA_HOME -Role admin
python app/scripts/Verify-Deployment.py
& app/scripts/Start-LocalTomcat.ps1 -JavaHome $env:JAVA_HOME
python app/scripts/Smoke-LocalTomcat.py
& app/scripts/Stop-LocalTomcat.ps1
```

- 빌드 환경은 2단계의 Temurin 1.8.0_504, Maven 3.9.9 및 `.local/m2`를 재사용했다. 필요한 신규 JAR 패키징 플러그인만 캐시에 내려받았다. 시스템 Java/전역 설정은 바꾸지 않았다.
- 로컬 실행은 기존 Eclipse 설정과 같은 Tomcat 9.0.62를 `.local/tooling/tomcat9`에만 준비했다. 별도 Catalina base는 `.local/tomcat-web`, `.local/tomcat-admin`이다.
- 스크립트는 기본적으로 빈 루프백 포트 두 개를 선택한다. 실제 URL은 콘솔과 `.local/local-tomcat.json`에 기록한다. 고정 포트는 `-WebPort 18080 -AdminPort 18081`처럼 명시하며 사용 중이면 중단한다. `-PrepareOnly`는 설정만 만든다.
- 기존 8080/8081 서비스 및 다른 점유 포트가 확인되어 이번 검증에는 자동 배정된 54446/54447을 사용했다. 기존 서비스는 중지/변경하지 않았다. 검증용 프로세스는 종료한다.
- Start-Process는 숨김 창으로 실행한다. Stop 도구는 PID와 CATALINA_BASE를 확인한 이 작업의 프로세스만 종료한다. 로그와 PID는 `.local`에만 남긴다.
- 기존 실습환경의 Tomcat 설치/DB 실행 상태를 재사용할 수 있는 정보가 확인되지 않아 독립적인 로컬 Tomcat을 준비했다. 실제 DB에 로그인/쿼리를 실행해서 연결을 확인하지 않았다.

## Eclipse Import와 실행

1. 원본 code는 보존하고, 2단계에서 가져온 단일 stu 프로젝트는 서버 배포 대상에서 제거한다. Eclipse 목록에서 제거할 때 디스크 삭제 옵션은 선택하지 않는다.
2. `File → Import → Maven → Existing Maven Projects`에서 `C:\최종프로젝트\app`을 선택해 부모와 common/shared-web/web/admin을 모두 가져온다.
3. 프로젝트 위치와 JDK 8을 확인한 뒤 Maven → Update Project를 수행한다. 기존 Javax 기반 Tomcat 9 런타임을 연결한다.
4. web/admin에 공유 화면이 보이는 이유는 POM의 webResources 설정이다. shared-web의 JSP를 두 곳에 수동 복사하지 않는다. Maven/WTP의 리소스 반영 상태를 확인한다.
5. 서로 다른 포트의 Tomcat 두 개에 stu-web과 stu-admin을 각각 배포한다. 양쪽 모두 컨텍스트를 `/`로 맞춘다. 하나의 Tomcat 루트에 두 앱을 같이 올리지 않는다.
6. 공통 파일을 쓸 때는 위 JVM 옵션과 Context의 /file 리소스 마운트를 양쪽에 동일하게 설정한다. 로컬 스크립트가 생성한 ROOT.xml을 참고하되 docBase는 실제 Eclipse 배포 디렉터리에 맞춘다.
7. 관리자 쇼핑몰 링크의 webBaseUrl과 동일 호스트/포트 테스트의 세션 쿠키 이름도 로컬 Context 설정을 참고한다.
8. Eclipse WTP가 외부 webResources를 반영하지 못하는 환경이면 Maven으로 생성한 각 WAR를 별도 Tomcat에 배포해 검증한다. 본 단계의 실제 기동 검증은 Maven이 만든 exploded WAR를 사용했다. Eclipse UI 자체는 조작/검증하지 않았다.

## 검증 결과와 한계

| 검사 | 결과 | 확인 범위 |
|---|---|---|
| 기존 단일 WAR 기준 | 통과 | 변경 전 기존 정적 추출 검증과 137개 MVC 등록 검사 재확인 |
| Maven reactor clean package | 성공 | 부모/common/shared-web/web/admin 5개 프로젝트, 두 WAR 생성 |
| 의존성 보존 | 통과 | 부모의 기존 직접 의존성 버전·scope 동일 |
| 핸들러 보존 | 통과 | 전체 137개 매핑/132개 경로 유지. 136개 정확 일치, 다운로드 1개 지정 경로 식만 허용 |
| WAR별 실제 Spring 매핑 | 통과 | WAR 클래스/JAR를 classpath로 하여 web 103개/17개 컨트롤러, admin 137개/22개 컨트롤러 등록 |
| 배치표와 일치 | 통과 | 실제 MVC 보고서와 CSV 일치. 합집합 137, 공통 103, 관리자 전용 34, 신규 중복 없음 |
| 클래스와 웹 파일 패키징 | 통과 | 사용자 WAR에 관리자 전용 클래스 없음. 앱 클래스 중복 없음. 공유 화면/정적 파일 및 역할별 web.xml/index 일치 |
| 원본 및 이전 소스 보존 | 통과 | 원본 실습환경 594개 파일 해시/개수 유지. 이동한 533개 파일은 위 명시한 3개 치환 외 바이트 동일 |
| Tomcat 기동 | 통과 | 기존 root/child Spring 설정·DB/메일 빈·서비스 의존성을 포함한 두 실제 앱 기동 |
| 읽기 전용 HTTP | 13건 통과 | 양쪽 로그인·가입·FAQ·CSS, 상품등록 web 404/admin 200, 관리자 이벤트 폼의 쇼핑몰 링크, 양쪽 동일 /file 파일 조회 |
| 실제 DB 기능/진단 실행 | 미검증 | DB 조회·변경·로그인 제출·결제·실제 첨부/다운로드 메타데이터·OS 명령·외부 URL 조회는 실행하지 않음 |

HTTP 검사는 브라우저가 아니므로 JS/AJAX 및 외부 로그인 스크립트를 실행하지 않는다. 파일 검사는 새 테스트 텍스트 파일 하나를 공통 디렉터리에 생성해 두 서버에서 읽고 삭제한 범위이며 실제 업로드 요청이나 기존 파일을 변경한 것이 아니다. 실제 에디터 multipart 업로드·DB 메타데이터 다운로드의 전체 흐름은 아직 확인하지 않았다.

검증 스크립트는 폼/정적 리소스의 허용 목록만 GET한다. 진단용 URL과 DB 조회/쓰기 URL은 임의 호출하지 않는다. Maven JUnit 테스트는 -DskipTests로 건너뛰었으며 위 별도 검증을 JUnit 성공으로 표현하지 않는다. 기존 JSP 누락·Q&A URL 불일치·FAQ 오연결·리뷰 교차 호출·컴파일 경고는 고치지 않았다.

다음은 실습 DB와 기존 파일을 준비한 뒤 1단계 V01~V15를 두 호스트에서 비교하는 작업이다. 실제 AWS 배포·공유 저장소 마운트·도메인/인프라 변경과 원격 푸시는 수행하지 않았다.
