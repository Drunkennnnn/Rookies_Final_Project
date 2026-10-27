# 단일 WAR 작업 프로젝트

관리자 서버 분리 작업을 위한 원본 보존용 작업 복사본입니다. 아직 사용자/관리자 WAR를 나누지 않았습니다. Maven 좌표, 기존 URL, Java 8 설정과 실행 로직은 유지합니다.

- 프로젝트 경로: `C:\최종프로젝트\app`
- 기존 실습환경의 `code` 프로젝트는 원본으로 보존합니다.
- Eclipse에서는 `File → Import → Maven → Existing Maven Projects`로 이 폴더의 `pom.xml`을 선택합니다. 기존 프로젝트와 서버 모듈을 혼동하지 않도록 실행할 프로젝트를 확인합니다.
- 현재 PC에는 기존 값이 든 설정/화면 파일 5개가 원래 상대 경로에 복사되어 있습니다. 이 파일들은 Git에서 제외합니다.
- 새 체크아웃에서는 `powershell -ExecutionPolicy Bypass -File scripts/Initialize-LocalSettings.ps1`로 예시를 복사한 후 로컬에서 실제 설정값을 입력합니다. 이 스크립트는 기존 파일을 덮어쓰지 않습니다. 예시 값으로는 DB/메일/외부 로그인이 동작하지 않습니다.
- 예시 위치는 `config-examples/src/...`입니다. 런타임 스캔이나 WAR 웹 루트 밖에 둡니다. 실제 파일과 예시는 별개이며 예시를 수정해도 현재 실행 설정은 바뀌지 않습니다.
- 실제 설정 파일의 기존 코드/인증/검증/진단 기능은 변경하지 않습니다. 이후 해당 파일을 수정할 때는 실제 파일과 예시를 함께 관리하되 비밀값은 커밋하지 않습니다.

로컬 전용 파일:

1. `src/main/resources/config/spring/context-datasource.xml`
2. `src/main/webapp/WEB-INF/config/action-servlet.xml`
3. `src/main/webapp/WEB-INF/tiles/header.jsp`
4. `src/main/webapp/WEB-INF/views/login/loginForm.jsp`
5. `src/main/webapp/WEB-INF/views/loginCallback.jsp`

자세한 단계별 변경과 검증 결과는 상위 폴더의 `docs/admin-server-separation-step2.md`를 확인합니다.
