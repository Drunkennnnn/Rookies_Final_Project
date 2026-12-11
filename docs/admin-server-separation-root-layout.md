# 저장소 루트로 빌드 구조 정렬

## 변경 범위

기준 브랜치 `feat/admin-server-separation`, 기준 커밋 `ebc4151`. main의 빌드 진입점과 같이 저장소 루트에서 `pom.xml`을 사용하도록 기존 `app/` 한 단계를 제거했다. 사용자·관리자 WAR 분리에 필요한 네 모듈은 유지했다. main의 단일 `src/` 구조로 되돌리거나 기존 main의 `bin/target/.class`를 가져온 작업은 아니다.

```text
C:\최종프로젝트\
├─ pom.xml             # 기존 app/pom.xml, 내용 유지
├─ common/             # 공통 서비스·DAO·Mapper
├─ shared-web/         # 공통 컨트롤러·JSP·정적 파일
├─ web/                # 사용자 WAR
├─ admin/              # 관리자 WAR
├─ config-examples/    # 비밀값 없는 설정 예시
├─ scripts/            # 실행·검증 도구
├─ docs/
└─ README.md
```

## 파일 이동과 경로 수정

| 이전 | 현재 |
|---|---|
| `app/pom.xml` | `pom.xml` |
| `app/common/`, `app/shared-web/` | `common/`, `shared-web/` |
| `app/web/`, `app/admin/` | `web/`, `admin/` |
| `app/config-examples/`, `app/scripts/` | `config-examples/`, `scripts/` |
| `app/README.md` | `docs/admin-server-separation-local-run.md` |

기존 루트 README는 보존하고 현재 실행 문서 링크만 추가했다. 단계별 과거 문서와 CSV의 소스 경로는 당시 분석 근거이므로 일괄 치환하지 않았다. 해당 문서의 `app/...` 경로는 현재 `...`에 대응한다.

실행 스크립트의 저장소 루트 계산과 현재 datasource·Java 조사 도구 위치를 수정했다. `git archive 7b6a2ca app`, 기준 커밋의 `app/src/...`, `.local/step4-baseline/app/...`는 과거 소스·증적 위치이므로 유지했다.

실제 설정 5개도 동일 상대 경로로 이동하고 `.gitignore`를 갱신했다. Java/JSP/Mapper/XML/POM 제품 파일의 내용, 기존 URL·접근 조건·취약 동작은 변경하지 않았다. 생성물·IDE 설정은 계속 Git에서 제외한다. 원본 실습환경과 기존 DB 조사 증적은 보존했다.

## Eclipse에서 다음에 할 작업

Eclipse가 실행 중인 상태에서 위치가 변경됐다. 기존 workspace 등록 경로와 실행 중인 서버 설정은 자동 변경하지 않았다. 실행 중인 프로세스도 종료하지 않았다.

1. 사용자가 Eclipse의 `Tomcat-Web`, `Tomcat-Admin`을 중지한다.
2. Servers의 Add and Remove에서 기존 프로젝트 배포 연결을 제거한다. 포트·공유 파일·쿠키 설정은 별도로 기록한다.
3. Eclipse에서 기존 `stu-parent/common/shared-web/web/admin` 프로젝트를 제거한다. **디스크의 프로젝트 삭제 옵션은 선택하지 않는다.**
4. `File → Import → Maven → Existing Maven Projects`에서 `C:\최종프로젝트`를 선택하고 부모와 네 모듈을 가져온다. 원본 실습환경이나 `.local`의 비교 프로젝트를 선택하지 않도록 Selection을 확인한다.
5. JDK 8 지정, Maven → Update Project 실행 후 새 위치를 확인한다.
6. 기존 Tomcat-Web에 새 위치의 stu-web, Tomcat-Admin에 stu-admin을 연결한다. 양쪽 Context Path는 `/`, 사용자 HTTP 포트 `18082`, 관리자 `18081` 설정을 확인한다.
7. 기존 Context의 `WEBJSESSIONID/ADMINJSESSIONID`, `webBaseUrl=http://localhost:18082`, 공통 `/file` 마운트와 `-Dstu.upload.directory=C:/최종프로젝트/.local/shared-uploads/`를 확인한 뒤 Publish한다.

부모 POM에서 상호 상대 경로를 사용하는 네 모듈을 함께 이동했으므로 POM의 의존성 버전·모듈 이름·WAR 이름을 바꿀 필요는 없다.

## 현재 빌드와 검증 명령

저장소 루트 `C:\최종프로젝트`에서 실행한다.

```powershell
$env:JAVA_HOME = (Get-ChildItem .local/tooling/jdk8 -Directory | Select-Object -First 1).FullName
& .local/tooling/apache-maven-3.9.9/bin/mvn.cmd -o -f pom.xml "-Dmaven.repo.local=C:\최종프로젝트\.local\m2" -B -DskipTests clean package
python scripts/Verify-ControllerExtraction.py --baseline 951bb4c
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/Verify-MvcMappings.ps1 -JavaHome $env:JAVA_HOME -Role web
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/Verify-MvcMappings.ps1 -JavaHome $env:JAVA_HOME -Role admin
python scripts/Verify-Deployment.py
```

WAR 위치는 `web/target/web.war`, `admin/target/admin.war`이다. Eclipse Maven build의 Base directory도 `C:\최종프로젝트`, Goals는 `clean package -DskipTests -Dmaven.repo.local=C:\최종프로젝트\.local\m2`로 변경한다.

기존 `.local/mvc-verification` 출력은 별도 이동 작업 기록에 복사해 보존한 뒤 검증한다. 기존 Tomcat·HTTP·DB 조사 증적은 덮어쓰지 않는다. 이번 작업에서는 서버 기동·HTTP·DB 쓰기 시험을 수행하지 않는다. GOODS/MEMBER 보존 문제는 미해결 상태로 유지한다.

PowerShell 실행 정책 우회는 위 검증 프로세스에만 적용한다. 시스템·사용자의 전역 실행 정책은 변경하지 않는다.

## 수행한 검증 결과

| 검증 | 결과 |
|---|---|
| 루트 POM Java 8 오프라인 clean package | 부모와 네 모듈 모두 BUILD SUCCESS, 두 WAR 생성 |
| 이동 전후 제품·예시·로컬 설정 | 546개 파일 바이트 동일, 실제 설정 5개 Git 제외 유지 |
| 기존 증적 | 이전 step4·DB drift 조사 파일 28개 해시 동일 |
| 컨트롤러 추출 비교 | 기존 137개 매핑·132개 URL 및 20개 추출 유지 |
| 실제 Spring 매핑 등록 | 사용자 17개 컨트롤러/103개 매핑, 관리자 22개/137개 매핑 |
| WAR 패키징 | 클래스 중복 없음, 관리자 전용 클래스 배치와 공유 리소스 일치 |
| 배치표 합집합 | 137개 유지, 공통 103개·관리자 전용 34개 |
| 원본 실습환경 | 기존 594개 파일 해시 동일 |
| 3단계 제품 보존 검사 | 기존 배포 치환 3개 외 533개 파일 및 의존성 유지 |
| 스크립트 구문 | Python·PowerShell 구문 검사 통과 |
| HTTP·DB 기능 실행 | 이번 경로 정렬 작업에서는 미실행 |

추가 실행 기록은 `.local/root-layout-91efee541175`에 보존했다. 기존 증적 파일과 Git 기준 커밋은 덮어쓰지 않았다. 기존 Eclipse workspace 설정이나 노션 문서의 소스 위치도 자동 수정하지 않았다.

## main 반영 시 주의

이번 변경은 작업 브랜치의 파일 위치 정렬이다. main 병합이나 브랜치 이력 재작성은 수행하지 않는다. main의 기존 루트 `src`, `bin`, `target`은 아직 원격 main에 있으므로 이후 통합 시 필요한 소스 변경을 비교하고 중복 프로젝트·추적 생성물을 별도로 정리해야 한다. 경로를 맞춘 것만으로 병합 충돌이 없다고 판단하지 않는다.
