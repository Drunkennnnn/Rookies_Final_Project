# SK Shieldus Rookies 33기 취약점 진단 프로젝트
## 취하고 싶다

현재 애플리케이션 빌드 위치는 저장소 루트의 `pom.xml`입니다. `common`, `shared-web`, `web`, `admin` 모듈에서 사용자·관리자 WAR를 각각 생성합니다.

- [현재 구조와 Eclipse 재연결](docs/admin-server-separation-root-layout.md)
- [로컬 설정과 실행 방법](docs/admin-server-separation-local-run.md)

기존 단계별 문서의 `app/` 경로는 구조 변경 전 기록입니다. 현재 경로는 해당 접두사를 제거한 위치입니다.

## 1. 프로젝트 소개

### 1.1 프로젝트 개요

본 프로젝트는 기업 환경을 모사한 시스템을 대상으로 웹 애플리케이션, 서버 인프라, 데이터베이스 및 클라우드 환경의 보안 취약점을 진단하고, 점검 결과를 바탕으로 보안 개선 방안을 도출하는 프로젝트입니다.

각 영역별 보안 진단 체크리스트를 기반으로 취약점을 점검하고, 발견된 취약점에 대한 분석 및 개선 방안을 포함한 최종 보안 진단 보고서를 작성합니다.

### 1.2 프로젝트 목표

- 기업 환경을 모사한 보안 진단 대상 구축
- 보안 진단 가이드 기반 취약점 점검
- 웹, 인프라, DB, 클라우드 영역별 보안 취약점 분석
- 발견된 취약점에 대한 위험도 3단계 평가
- 취약점 개선 방안 도출 및 보안 진단 보고서 작성

### 1.3 진단 대상

| 진단 영역 | 진단 대상 | 진단 기준 |
|-----------|-----------|-----------|
| 웹 | JM COLLECTION | 주요정보통신기반시설 기술적 취약점 분석·평가 방법 상세가이드 |
| 인프라 | Linux, Windows | 주요정보통신기반시설 기술적 취약점 분석·평가 방법 상세가이드 |
| DB | Oracle Database | 주요정보통신기반시설 기술적 취약점 분석·평가 방법 상세가이드 |
| 클라우드 | AWS | SK쉴더스 2024 클라우드 보안 가이드 |

### 1.4 진단 수행 절차

1. 진단 대상 및 범위 정의
2. 진단 환경 구축
3. 영역별 보안 체크리스트 선정
4. 취약점 점검 및 증적 수집
5. 취약점 분석 및 위험도 평가
6. 취약점 개선 방안 도출
7. 최종 진단 보고서 작성

---

## 2. 추가 내용

> 추후 작성 예정

---

## 3. GitHub 협업 규칙

### 3.1 브랜치 관리

프로젝트는 다음과 같은 브랜치 전략을 사용합니다.

| 브랜치 | 설명 |
|--------|------|
| `main` | 최종 배포 및 안정화 코드 |
| `develop` | 개발 코드 통합 |
| `feature/기능명` | 기능별 개발 |
| `act/항목` | 웹 보안취약점 개선 |

**브랜치 이름 예시**

```text
feature/web-diagnosis
feature/infra-diagnosis
feature/db-diagnosis
feature/cloud-diagnosis
feature/report
```

### 3.2 커밋 규칙

커밋 메시지는 다음 형식을 따릅니다.

```text
type: 작업 내용
```

| Type | 설명 |
|------|------|
| `feat` | 새로운 기능 추가 |
| `fix` | 오류 수정 |
| `docs` | 문서 수정 |
| `refactor` | 코드 구조 개선 |

**커밋 예시**

```text
feat: 웹 취약점 진단 기능 추가
fix: DB 연결 오류 수정
docs: README 프로젝트 소개 수정
refactor: 진단 결과 처리 로직 개선
```

### 3.3 Git 작업 절차

**1. 최신 코드 가져오기**

```bash
git switch develop
git pull origin develop
```

**2. 작업 브랜치 생성**

```bash
git switch -c feature/web-diagnosis
```

**3. 코드 작성 및 커밋**

```bash
git add .
git commit -m "feat: 웹 취약점 진단 기능 추가"
```

**4. GitHub에 Push**

```bash
git push -u origin feature/web-diagnosis
```

**5. Pull Request 생성**

- GitHub에서 `develop` 브랜치를 대상으로 PR 생성
- 변경 내용 및 테스트 결과 작성
- 팀원 코드 리뷰 진행
- 승인 후 Merge

### 3.4 Pull Request 규칙

- 모든 기능 개발은 별도의 브랜치에서 진행합니다.
- PR 생성 시 변경 내용과 테스트 결과를 작성합니다.
- 최소 1명 이상의 팀원에게 코드 리뷰를 받습니다.
- 리뷰 과정에서 발견된 문제를 수정한 후 Merge합니다.
- Merge 이후 불필요한 작업 브랜치는 삭제합니다.

**PR 작성 양식**

```text
## 작업 내용
- 구현 및 수정한 기능

## 주요 변경사항
- 변경된 코드 및 기능 설명

## 테스트 결과
- 테스트 방법
- 테스트 결과

## 참고사항
- 추가 확인이 필요한 사항
```

### 3.5 협업 규칙

- `main` 브랜치 직접 수정 및 Push를 금지합니다.
- 작업 시작 전 최신 코드를 Pull합니다.
- 기능별 브랜치를 생성하여 독립적으로 작업합니다.
- Pull Request 승인 후 Merge합니다.
- Merge 충돌 발생 시 관련 담당자와 협의하여 해결합니다.
- 다른 팀원의 코드를 임의로 삭제하거나 수정하지 않습니다.
- API Key, 비밀번호, 인증 토큰 등 민감정보를 GitHub에 업로드하지 않습니다.
- `.env`, 개인 설정 파일 등은 `.gitignore`로 관리합니다.
- 작업 내용 및 변경사항은 팀원들과 공유합니다.

---


## 4. 코드 작성 규칙

### 4.1 기본 원칙

- 코드의 가독성과 유지보수성을 우선합니다.
- 변수명과 메서드명은 역할을 명확하게 표현합니다.
- 하나의 메서드는 가능한 한 하나의 기능만 수행하도록 작성합니다.
- 중복되는 코드는 공통 메서드 또는 클래스로 분리합니다.
- 불필요한 코드와 디버깅용 출력문은 제거합니다.
- 코드 변경 시 기존 기능의 정상 동작 여부를 확인합니다.

### 4.2 네이밍 규칙

Java 코딩 컨벤션을 따릅니다.

| 구분 | 규칙 | 예시 |
|------|------|------|
| 변수 | camelCase | `scanResult` |
| 메서드 | camelCase | `checkVulnerability()` |
| 클래스 | PascalCase | `VulnerabilityScanner` |
| 상수 | UPPER_SNAKE_CASE | `MAX_RETRY_COUNT` |
| 패키지 | 소문자 | `com.security.scanner` |

### 4.3 메서드 작성 규칙

- 메서드명은 수행하는 동작을 명확히 나타내도록 작성합니다.
- 매개변수와 반환 타입을 명확하게 정의합니다.
- 복잡한 로직은 여러 메서드로 분리합니다.
- 접근 제어자를 적절하게 사용합니다.
- 예외 상황을 고려하여 작성합니다.

**예시**

```java
public class VulnerabilityScanner {

    /**
     * 취약점의 심각도와 발생 가능성을 기반으로 위험도를 계산합니다.
     */
    public int calculateRiskScore(int severity, int likelihood) {
        return severity * likelihood;
    }
}
```

### 4.4 주석 작성 규칙

- 복잡한 로직이나 이해하기 어려운 부분에 주석을 작성합니다.
- 불필요하거나 중복되는 주석은 작성하지 않습니다.
- 주요 클래스와 메서드의 설명에는 JavaDoc을 활용합니다.
- 코드 수정 시 관련 주석도 함께 수정합니다.


### 4.5 보안 규칙

- API Key, 비밀번호 및 인증 토큰을 소스코드에 직접 작성하지 않습니다.
- 민감한 설정값은 환경변수 또는 별도 설정 파일로 관리합니다.
- `.env` 등 민감정보가 포함된 파일은 Git 저장소에 업로드하지 않습니다.
- 진단 대상 시스템의 인증정보와 민감한 데이터는 외부에 공개하지 않습니다.
- 보안 진단은 사전 승인된 범위 내에서만 수행합니다.
- 취약점 진단 결과 및 증적은 지정된 위치에서 관리합니다.

### 4.6 테스트 및 코드 리뷰

- 기능 구현 후 정상 동작 여부를 확인합니다.
- 오류 수정 시 동일한 문제가 재발하지 않는지 확인합니다.
- 주요 기능은 가능한 한 JUnit 등을 활용하여 테스트합니다.
- Pull Request 생성 전 불필요한 코드와 파일을 정리합니다.
- 코드 리뷰 시 가독성, 기능 정확성 및 보안 문제를 확인합니다.

---

## 5. 웹 취약점 조치사항 브랜치명
## 쇼핑몰

| 브랜치명 | 취약점 항목 |
|---|---|
| `act/shop-sql-injection` | SQL 인젝션 |
| `act/shop-error-page` | 에러 페이지 적용 미흡 |
| `act/shop-information-disclosure` | 정보 누출 |
| `act/shop-xss` | 크로스사이트 스크립트 (XSS) |
| `act/shop-csrf` | 크로스사이트 요청 위조 (CSRF) |
| `act/shop-password-policy` | 약한 비밀번호 정책 |
| `act/shop-authentication` | 불충분한 인증 절차 |
| `act/shop-authorization` | 불충분한 권한 검증 |
| `act/shop-password-recovery` | 취약한 비밀번호 복구 절차 |
| `act/shop-process-validation` | 프로세스 검증 누락 |
| `act/shop-file-upload` | 악성 파일 업로드 |
| `act/shop-file-download` | 파일 다운로드 |
| `act/shop-session-management` | 불충분한 세션 관리 |
| `act/shop-plaintext-transmission` | 데이터 평문 전송 |
| `act/shop-cookie-tampering` | 쿠키 변조 |
| `act/shop-automation-attack` | 자동화 공격 |

## 관리자 페이지

| 브랜치명 | 취약점 항목 |
|---|---|
| `act/admin-code-injection` | 코드 인젝션 |
| `act/admin-sql-injection` | SQL 인젝션 |
| `act/admin-error-page` | 에러 페이지 적용 미흡 |
| `act/admin-information-disclosure` | 정보 누출 |
| `act/admin-xss` | 크로스사이트 스크립트 (XSS) |
| `act/admin-csrf` | 크로스사이트 요청 위조 (CSRF) |
| `act/admin-password-policy` | 약한 비밀번호 정책 |
| `act/admin-authentication` | 불충분한 인증 절차 |
| `act/admin-process-validation` | 프로세스 검증 누락 |
| `act/admin-file-upload` | 악성 파일 업로드 |
| `act/admin-file-download` | 파일 다운로드 |
| `act/admin-session-management` | 불충분한 세션 관리 |
| `act/admin-plaintext-transmission` | 데이터 평문 전송 |
| `act/admin-cookie-tampering` | 쿠키 변조 |
| `act/admin-automation-attack` | 자동화 공격 |

**Team 취하고 싶다**
