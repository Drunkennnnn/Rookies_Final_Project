# 로그인 안내 및 진단 실습 동작

2026-10-29. 이번 작업은 사용자가 고객·관리자 양쪽 수정을 명시적으로 허용하고, 기능에 맞는 실습용 취약점을 구현하도록 요청한 범위다. 이후 고객 기능 전체를 자유롭게 수정해도 된다는 의미는 아니다.

## 로그인하지 않은 경우

`@LoginRequired`와 공통 MVC 인터셉터로 Controller 실행·인자 바인딩·DB 호출 전에 로그인 여부를 확인한다. 기존 XML의 `stu` 컴포넌트 스캔으로 두 WAR에 등록하므로 개인별 설정 파일을 변경하지 않는다.

- 페이지 이동/폼 제출: HTTP 200 HTML에서 `로그인 후 이용해 주세요.` Alert를 표시하고 로그인 화면으로 이동한다. JavaScript가 꺼져 있으면 로그인 링크를 표시한다.
- jQuery AJAX 또는 `Accept: application/json`: HTTP 401과 `loginRequired`, `message`, `loginUrl` JSON을 반환한다. `X-Login-Required` 헤더를 공통 스크립트가 처리하여 기존 오류 Alert 대신 로그인 안내를 한 번 표시한다.
- 로그인 URL에는 현재 context path가 포함된다. 응답은 `Cache-Control: no-store`로 반환한다.
- 장바구니, 주문 생성/수정, 마이페이지, 회원 수정/탈퇴, 포인트/쿠폰/좋아요, 주문/AS, 상품 문의/후기 작성·수정, 게시판 문의 작성·수정·삭제, 쿠폰 발급과 관리자 업무를 대상으로 한다.
- 상품·공지·FAQ·문의 목록/상세, 이벤트 조회, 로그인·가입·계정 찾기는 공개 상태를 유지한다. 게시판 비밀글 비밀번호 확인 방식도 유지한다.
- 고객은 `SESSION_NO`, 관리자는 `ADMIN_SESSION_NO`의 존재를 확인한다. 세션 재발급, 소유권 검사, SQL/업로드/명령 실행 방식 변경은 포함하지 않는다.

정상 로그인 요청의 기존 URL·파라미터·HTML/JSON 응답은 그대로 사용한다. 로그인하지 않은 AJAX의 401/JSON/헤더 계약만 새로 추가된다. 페이지별 jQuery를 다시 로드하는 구조를 고려해 고객 Tiles 레이아웃의 마지막과 독립 관리자 화면의 공통 사이드바에서 스크립트를 설치한다.

## 의도적으로 남기는 실습 항목

| 항목 | 대상 | 실습 동작 |
|---|---|---|
| 역할 검증 누락 | `/order_detail.do`, `/member_admin.do`, `/member_admin_list.do` | `SIGNED_IN`을 명시하여 일반 고객 로그인도 관리자 조회 기능을 통과시킨다. `ADMIN_SESSION_ROLE`은 검사하지 않는다. 미로그인 시에는 고객 로그인 안내를 반환한다. |
| 공통 관리 기능의 역할 검증 누락 | `/notice/openNoticeWrite.do`, `/notice/insertNotice.do`, `/notice/openNoticeUpdate.do`, `/notice/updateNotice.do`, `/notice/deleteNotice.do`, 대응하는 `/faq/*` 관리 5개 경로, `/shop/goodsModify.do`, `/shop/updateGoodsQna.do` | 고객 WAR에도 존재하는 기존 관리 경로다. `SIGNED_IN`으로 역할 검증을 생략하며 고객/관리자 로그인 중 하나만 있으면 기존 처리에 진입한다. 고객 WAR에 없는 관리자 로그인 URL로 보내지 않는다. 화면에서 버튼이 숨겨져 있어도 직접 호출하는 실습이 가능하다. |
| 객체 소유권 검증 누락(IDOR) 유지 | `/my_detail.do?order_no=<다른 회원 주문번호>` | 로그인만 확인하고 제출된 주문번호를 기존 조회 서비스에 전달한다. 세션 회원과 주문 소유자를 비교하지 않는다. 기존 동작이며 새 소유권 검사를 추가하지 않는다. |

역할 검증 누락은 로그인 오류를 고치면서 실습 가능하도록 **명시한 동작**이다. 그 외 관리자 기능은 관리자 세션 유무만 확인하고 기존 역할·소유권 진단 동작을 변경하지 않는다. 고객 AS 목록의 고정 회원번호와 기존 SQL 치환 등 이번 수정과 관계없는 기존 취약점도 유지한다. 신규 로그인 우회용 비밀 파라미터나 별도 계정은 만들지 않는다.

실습 예시는 테스트 데이터에서 수행한다.

1. 고객으로 로그인한다.
2. 관리자 WAR의 `/member_admin.do` 또는 `/order_detail.do?order_no=42`를 직접 호출한다. 같은 WAR의 고객 로그인(`/loginForm.do`)을 사용해야 하며, 다른 서버의 세션 쿠키를 자동 공유한다고 가정하지 않는다.
3. 고객 WAR에서 `/my_detail.do?order_no=42`를 호출한다. 자신의 회원번호와 다른 소유자의 주문이 반환되는지 확인한다.
4. 로그아웃하거나 세션을 만료시킨 뒤 같은 요청을 보내면 서버 예외 대신 로그인 안내가 나와야 한다.

## 검증과 한계

- Java 8, 오프라인 Maven 캐시로 전체 모듈을 별도 디렉터리에서 패키징한다. 실행 중인 Tomcat이 기존 `target` JAR을 잠그므로 서버를 중단하거나 배포하지 않는다.
- `LoginRequiredTest`는 실제 Controller 매핑과 `MappedInterceptor` 자동 탐지를 사용한다. 95개 로그인 대상 매핑을 대상으로 미로그인 거부·해당 세션 통과를 확인한다. 공개 경로, 세션 없음/만료/빈 값, 잘못된 세션 종류, context path, AJAX 401 응답도 검증한다.
- 일반 고객의 관리자 조회 진입과, 고객 17이 소유자 99의 주문 42를 조회하는 기존 Controller 동작을 메모리 대역으로 검증한다.
- Java 8 Nashorn에서 실제 공통 JavaScript를 실행하여 중복 설치·동시 로그인 만료 응답이 Alert 한 번과 이동 한 번으로 처리되고, 일반 500/401 오류 콜백은 유지되는지 확인한다.
- 실행 예: `powershell -NoProfile -ExecutionPolicy Bypass -File scripts/Test-LoginRequired.ps1 -JavaHome <Java8경로> -BuildRoot <별도빌드소스경로>`.
- 실제 Oracle 데이터나 외부 로그인·결제·메일은 사용하지 않는다. 실제 브라우저의 Alert 표시와 운영 서버 배포 후 동작은 별도 확인이 필요하다.
- 최종 검증: 전체 모듈 패키징 성공, 로그인 회귀 테스트 7개 통과, 고객 103개·관리자 141개 URL 매핑 및 WAR 소유권·공유 자산 검증 통과.
- 기존 테스트를 포함한 전체 실행은 70개 중 69개 통과다. `AdminBrowserRegressionTest.productEditUsesReadOnlyAdminQuery`는 상품 수정 조회에서 필요한 `goodsService` 대역을 주입하지 않아 `NullPointerException`으로 실패한다. `origin/develop`의 수정 전 `AdminGoodsController`를 별도로 컴파일해도 동일 실패를 재현했다. 이번 로그인 수정과 무관한 기존 테스트 구성 문제로 남긴다.
- 작업 전부터 있던 회원가입 `MEMBER_BIRTH`의 `TO_DATE` 수정은 보존하되 이번 커밋에 포함하지 않는다.
