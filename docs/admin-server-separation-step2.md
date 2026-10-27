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

기준 소스 반입 시점의 기록이다. 아래에 컨트롤러 추출 및 검증 결과를 이어 기록한다.
