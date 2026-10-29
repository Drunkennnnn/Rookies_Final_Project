# 사용자·관리자 WAR 프로젝트

Java 8 및 기존 라이브러리 버전·취약 동작을 유지하는 Maven 다중 모듈 프로젝트입니다. `common`은 서비스/DAO/Mapper, `shared-web`은 양쪽에서 재사용하는 컨트롤러/화면, `web`과 `admin`은 각각 배포 WAR를 구성합니다.

- 프로젝트 경로: `C:\최종프로젝트` (기존 `app/` 한 단계 제거)
- 기존 실습환경의 `code` 프로젝트는 원본으로 보존합니다.
- Eclipse에서는 `File → Import → Maven → Existing Maven Projects`로 이 폴더의 부모와 하위 모듈 4개를 함께 선택합니다. 기존 단일 `stu` 프로젝트는 서버 모듈에서 제거합니다. 원본 `code`는 보존합니다.
- 산출물은 `web/target/web.war`, `admin/target/admin.war`입니다. WAR 안의 실제 매핑은 각각 103개와 137개이며, 관리자 34개 매핑은 사용자 WAR에서 제외됩니다. 공통 103개는 기존 세션과 화면 흐름 호환을 위해 양쪽에서 제공합니다.
- 현재 PC의 실제 설정 파일 5개는 `common` 및 `shared-web`의 같은 상대 경로로 옮겼습니다. 실제 값은 Git에서 제외합니다.
- 새 체크아웃에서는 `powershell -ExecutionPolicy Bypass -File scripts/Initialize-LocalSettings.ps1`로 예시를 복사한 후 로컬에서 실제 설정값을 입력합니다. 이 스크립트는 기존 파일을 덮어쓰지 않습니다. 예시 값으로는 DB/메일/외부 로그인이 동작하지 않습니다.
- 예시 위치는 `config-examples/common/src/...`, `config-examples/shared-web/src/...`입니다. 런타임 스캔이나 WAR 웹 루트 밖에 둡니다. 실제 파일과 예시는 별개이며 예시를 수정해도 현재 실행 설정은 바뀌지 않습니다.
- 실제 설정 파일의 기존 코드/인증/검증/진단 기능은 변경하지 않습니다. 이후 해당 파일을 수정할 때는 실제 파일과 예시를 함께 관리하되 비밀값은 커밋하지 않습니다.

로컬 전용 파일:

1. `common/src/main/resources/config/spring/context-datasource.xml`
2. `shared-web/src/main/webapp/WEB-INF/config/action-servlet.xml`
3. `shared-web/src/main/webapp/WEB-INF/tiles/header.jsp`
4. `shared-web/src/main/webapp/WEB-INF/views/login/loginForm.jsp`
5. `shared-web/src/main/webapp/WEB-INF/views/loginCallback.jsp`

부모 POM에서 `clean package`를 실행합니다. 공통 화면은 WAR 플러그인의 `webResources`로 두 WAR에 동일하게 포함하므로 파일을 각 모듈에 수동 복제하지 않습니다.

프로젝트 루트에서 `scripts/Start-LocalTomcat.ps1 -JavaHome <Java8경로>`를 실행하면 `.local/tooling/tomcat9`의 Tomcat으로 빈 루프백 포트 두 개에 기동합니다. 실제 URL은 콘솔 및 상위 `.local/local-tomcat.json`에 기록됩니다. 중지는 `scripts/Stop-LocalTomcat.ps1`입니다. 고정 포트는 `-WebPort`와 `-AdminPort`로 지정합니다.

관리자 WAR에는 쇼핑몰 주소 기본값을 넣지 않습니다. 로컬 실행 스크립트는 선택한 웹 포트를 외부 Tomcat Context의 `webBaseUrl`로 자동 지정합니다. Eclipse와 AWS에서는 관리자 Tomcat의 `$CATALINA_BASE/conf/Catalina/localhost/ROOT.xml`(루트 배포 기준)의 기존 `<Context>` 안에 환경별 값을 지정합니다. 예를 들어 아래 도메인은 형식 설명용이며 실제 공개 쇼핑몰 주소로 교체해야 합니다.

```xml
<Parameter name="webBaseUrl" value="https://shop.example.com" override="false" />
```

쇼핑몰이 `/store` 아래 배포되면 `https://shop.example.com/store`처럼 context path까지 포함하고 끝의 `/`는 생략합니다. 메뉴는 이 값 뒤에 `/main.do`를 붙입니다. AWS에서는 사용자의 브라우저가 접속할 수 있는 공개 도메인을 사용합니다. 설정이 없으면 메뉴에 ‘쇼핑몰 주소 미설정’을 표시하고 이동 링크를 만들지 않습니다. 설정 변경 후 관리자 애플리케이션을 재시작합니다. 기존 `Start-LocalTomcat.ps1`의 외부 설정 방식은 그대로 사용합니다.

로컬 실행 도구는 양쪽 `/file`을 상위 `.local/shared-uploads`에 연결합니다. JVM 옵션 `-Dstu.upload.directory=공유절대경로/`가 첨부파일 저장/다운로드도 같은 디렉터리를 사용하게 합니다. 옵션을 생략하면 기존 `D:\sts4File\` 동작입니다. 경로 끝 구분자를 유지해야 합니다. AWS 저장소를 생성하지는 않습니다.

검증: `scripts/Verify-ControllerExtraction.py`, `scripts/Verify-MvcMappings.ps1 -Role web|admin`, `scripts/Verify-Deployment.py`, `scripts/Smoke-LocalTomcat.py`.

자세한 구조·Eclipse 배포·세션·검증 한계는 상위 `docs/admin-server-separation-step3.md`를 확인합니다. 실제 DB 기반 기능과 의도된 진단 동작의 실행 검증은 별도로 필요합니다.

4단계 실습 DB 비교 결과는 `docs/admin-server-separation-step4.md`에 있습니다. 주요 HTTP/DB 기능은 비교했지만 기존 GOODS/MEMBER 내용 해시 차이가 미해결이므로, 전체 데이터 보존 및 AWS 배포 준비 완료로 판단하지 않습니다. 검증 도구는 실습용 테스트 데이터에만 사용하고 현재 결과가 있는 폴더에 쓰기 검증을 반복하지 않습니다.
