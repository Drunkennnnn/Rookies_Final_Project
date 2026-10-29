# 관리자 담당자 댓글

## 적용 위치와 판단

- `/order_detail.do?order_no=...`: 주문·배송 처리 시 담당자 인수인계 댓글이 없어 추가했다.
- `/asChangeForm.do?as_no=...`: 교환·환불·AS 요청별 협의와 처리 메모가 없어 추가했다. 예상액 조회 또는 처리 기능이 실패해도 요청 상세가 조회되면 댓글을 표시한다.
- 상품 Q&A와 일반 Q&A에는 기존 답변 흐름이 있다. 고객 담당 Controller/JSP/Service/DAO/매퍼는 수정하지 않았다. 공지·FAQ에 일반 댓글을 추가하지 않았다.

두 위치의 댓글은 별도 스레드다. 같은 주문의 AS 댓글을 주문 댓글에 자동 복제하지 않는다. 댓글은 관리자 내부 기록이며 주문·재고·환불·AS 상태 또는 기존 처리 이력을 바꾸지 않는다.

## 기능과 호출 계약

관리자 세션 `ADMIN_SESSION_NO`, `ADMIN_SESSION_NAME`을 사용한다. 조회와 변경 모두 관리자 로그인이 필요하고 작성자 번호·이름은 요청값으로 받지 않는다. 수정·삭제는 작성자와 대상이 일치하는 댓글에만 적용한다.

| 메서드 / 경로 | 파라미터 | 응답 |
| --- | --- | --- |
| GET `/admin/comments.do` | `target_type=ORDER 또는 AS`, `target_no` | `ok`, `comments` 배열 |
| POST `/admin/comments.do` | 위 대상 + `action=create`, `content` | `ok`, `message` |
| POST `/admin/comments.do` | 위 대상 + `action=edit`, `comment_no`, `content` | `ok`, `message` |
| POST `/admin/comments.do` | 위 대상 + `action=remove`, `comment_no` | `ok`, `message` |

본문은 공백만 있는 값을 제외한 1~1000자이며 HTML 원문을 저장한다. 댓글 번호는 JSON에서 문자열이다. 목록은 작성 시각·번호 오름차순이다. 목록 필드는 `COMMENT_NO`, `AUTHOR_NAME`, `CONTENT`, `CREATED_AT`, `UPDATED_AT`, `CAN_EDIT`이다. `CAN_EDIT=1`인 항목만 수정·삭제 버튼을 표시하며 서버도 같은 조건으로 변경을 제한한다.

오류는 JSON `ok=false`, `message`와 HTTP 상태를 반환한다: 400 입력 오류, 401 관리자 세션 없음, 404 대상 또는 본인 댓글 없음, 503 저장소 오류. 저장 성공 후 목록을 별도 조회한다. 목록 조회만 실패했을 때 저장 실패로 표시하거나 입력을 재전송하지 않는다. DB 설치 전에는 기존 상세 페이지를 표시하고 댓글 영역에서 저장소 오류를 알린다.

## DB 및 고객 통합 계약

Oracle 애플리케이션 스키마에 `sql/admin-comments/001-create.sql`을 1회 적용한다. 신규 객체는 `ADMIN_COMMENT`, `ADMIN_COMMENT_SEQ`, `ADMIN_COMMENT_TARGET_IDX`이다. 기존 테이블·컬럼·시퀀스는 변경하지 않는다. 롤백은 `099-rollback.sql`이며 댓글 데이터를 삭제한다.

`TARGET_TYPE=ORDER`는 `ORDER_LIST.ORDER_NO`, `AS`는 `AS_LIST.AS_NO`를 참조한다. 두 기존 테이블은 존재 확인을 위한 SELECT만 한다. 다형 대상이므로 FK 대신 API에서 존재를 확인한다. 고객 측에서 주문이나 AS 요청을 물리 삭제하는 작업을 도입하면 해당 대상의 관리자 댓글 정리 정책을 별도 합의해야 한다.

고객 URL·파라미터·응답·세션·상태값은 유지한다. 고객 담당자에게 요구되는 선행 구현은 없다. 고객 화면에서 이 API를 호출하거나 관리자 내부 댓글을 노출하지 않는다. 고객용 댓글이 필요하면 별도 API와 공개 범위 계약을 먼저 정한다.

## 의도한 진단 취약점: 저장형 XSS

`admin/src/main/webapp/js/admin-comments.js`의 `body.innerHTML = comment.CONTENT`가 의도적인 취약 지점이다. API는 HTML을 그대로 저장하고 조회 시 본문을 이스케이프하지 않는다. 작성자 이름과 시각은 `textContent`로 출력한다. SQL은 바인딩을 사용한다.

진단 실습에서 관리자 로그인 후 주문 또는 AS 상세의 댓글에 다음을 등록한다.

```html
<img src="/missing-comment-image" onerror="alert('comment-lab')">
```

등록 직후와 페이지 재조회 시 경고창이 뜨는지 확인한다. 같은 대상을 조회하는 다른 관리자에게도 저장된 본문이 실행된다. 수정 또는 삭제로 실습 댓글을 정리한다. 진단 취약점은 운영 사용 전 본문을 `textContent`로 출력하도록 변경하여 제거할 수 있다.

## 검증

2026-10-29 검증 결과:

- Java 8, 로컬 Maven 캐시를 이용한 `-pl admin -am -DskipTests package` 성공.
- 새 `AdminCommentTest` 7개 통과: 익명 접근, 대상 검사, 세션 작성자, HTML 원문 보존, 입력 오류, 변경 대상 없음, 저장소 오류, 매퍼 파싱과 변경 조건을 검증했다.
- 전체 JUnit 직접 실행은 70개 중 69개 통과. 기존 `AdminBrowserRegressionTest.productEditUsesReadOnlyAdminQuery`가 `AdminGoodsController.java:81`에서 주입되지 않은 `goodsService`를 사용해 실패했다. 해당 Controller·테스트는 `origin/develop`과 동일하고 이번 작업에서 변경하지 않았다.
- Maven 기본 테스트 실행은 오프라인 캐시에 `surefire-junit4:3.2.5`가 없어 실패했다. 컴파일된 테스트를 JUnit 4.7 `JUnitCore`로 직접 실행하여 위 결과를 얻었다.
- 실제 Tomcat 9에서 변경한 주문·AS JSP 컴파일과 대상별 댓글 영역 출력 성공.
- Chrome에서 실제 댓글 JS·Controller와 메모리 DAO를 사용해 등록·조회·수정·삭제 성공. 본문 이벤트 핸들러가 등록 직후 및 페이지 재조회 후 실행되는 저장형 XSS를 확인했다. 테스트 프로세스는 종료했다.
- API 매핑 검증 성공: 관리자 Controller 24개 / 매핑 143개. 추가된 매핑은 댓글 GET/POST 두 개다.
- `Verify-AdminScope.py --baseline origin/develop`: 고객·공통 보호 파일 518개 불변. `git diff --check` 통과.

브라우저 테스트는 실제 Oracle 저장·조회, 전체 Spring 컨텍스트 기동 또는 배포를 검증하지 않는다. Oracle 설치 SQL은 작성했지만 실행하지 않았다. 기존 실행 서버도 변경하지 않았다. 로컬 검증 증적은 워크트리 `.local/comment-ui/`, 원 작업 디렉터리 `.local/admin-comments-{package,junit-clean}.log`에 있다. 해당 산출물은 커밋하지 않는다.
