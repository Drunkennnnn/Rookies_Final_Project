# 관리자 서버 분리 1단계: 현재 기능 분류

분석일: 2026-10-27 (Asia/Seoul). 작업 브랜치: `feat/admin-server-separation`. 기준 커밋: `df2e7accb75df303d42c4d3e7eeb37a53697aa84`.

## 범위와 보존 원칙

이 문서는 로컬 애플리케이션의 정적 소스 분석이다. 서버 실행, DB 연결/변경, OS 진단 명령 실행, AWS 변경은 수행하지 않았다. Java/JSP/XML/pom.xml, 파일 위치, 브랜치, 커밋, 원격 저장소는 변경하지 않았다. 분석용 임시 자료는 Git 제외 경로 `.local/`에만 두었다.

의도된 취약 코드는 사용자 서버와 관리자 서버 모두 보존한다. 입력 검증, 인증·인가, CSRF, 비밀번호 처리 강화, 진단용 기능 제거를 이번 작업에 포함하지 않는다. **분류는 기능의 역할과 배치 후보이지 현재 접근 권한을 의미하지 않는다.** 관리자용으로 분류된 URL에도 현재 없는 로그인/권한 검사를 추가하지 않는다.

준비 문서의 비밀값 외부화, 관리자 인증 검증, 사용자 서버 관리자 URL 제외라는 이전 문구는 이번 지시를 자동으로 확장하는 근거로 사용하지 않는다. 비밀값 자체는 분석 결과에 기록하지 않는다. 기능 URL의 배치 경계와 기존 접근 조건 보존이 충돌하는 곳은 아래 미확정 항목으로 남겼다.

## 소스와 분석 방식

- 실제 소스 루트: `(배포용)프로젝트 실습환경/최종프로젝트실습환경 배포파일/최종 프로젝트 전달 파일/code`.
- 원격 기준 커밋의 추적 파일은 README뿐이다. 현재 애플리케이션은 로컬 실습환경에 있으며 `.gitignore`로 제외된 상태다. 기존 관리자 UI 수정도 이 로컬 소스에 포함되어 있다.
- 아래 `src/...` 근거 경로는 모두 위 소스 루트 기준이다. CSV에는 줄 번호가 있다.
- 활성 Java 코드의 클래스/메서드 `@RequestMapping`을 합성했다. 클래스 `/ckeditor` 접두사를 적용하고 주석 처리된 매핑은 제외했다. 메서드 제한이 없는 매핑을 GET으로 추정하지 않았다.
- 서비스 인터페이스 호출을 구현체 → DAO → SQL statement ID로 연결했다. 조건별 호출은 가능한 호출의 합집합이며 매 요청마다 전부 실행된다는 뜻은 아니다. 런타임 AOP/SQL include/동적 SQL 전체를 확정하는 분석은 아니다.
- JSP/JS/HTML의 URL 문자열과 동적 경로 접두사를 조사했다. 문자열이 존재하는 것과 실제 버튼이 노출·실행되는 것은 구분한다. 주석 참조는 별도 표기했다. 미발견은 미사용을 뜻하지 않는다.
- CSV의 응답/뷰는 조건 분기의 합집합이다. `@ResponseBody`와 ModelAndView를 같이 쓰는 기존 선언도 그대로 기록했다. Tiles 실제 정의를 매칭하고, 나머지는 JSP resolver의 fallback 후보를 확인했다.
- 현재 기본 Java는 25이고 Maven은 PATH에 없다. WAR 빌드/기능 테스트는 수행하지 않았다.

## 전체 요청 요약

컨트롤러 **16개**, 활성 메서드 요청 매핑 **137개**, 서로 다른 경로 **132개**다. GET/POST 또는 제한 없는 매핑이 같은 경로를 함께 사용하는 경우 별도 행으로 유지했다. 실제 배포에서 요청을 처리하는지는 DispatcherServlet 매핑과 런타임 선택을 함께 확인해야 한다.

관리자용 **45개** / 사용자용 **71개** / 공통 **19개** / 판단 필요 **2개**

| 컨트롤러 | 매핑 수 | 분류 | 근거 파일 |
|---|---:|---|---|
| AdminCouponController | 10 | 관리자용 9 / 사용자용 1 | `src/main/java/stu/admin/coupon/AdminCouponController.java` |
| AdminEventController | 11 | 관리자용 7 / 사용자용 4 | `src/main/java/stu/admin/event/AdminEventController.java` |
| AdminMainController | 13 | 관리자용 13 | `src/main/java/stu/admin/main/AdminMainController.java` |
| BasketController | 5 | 사용자용 5 | `src/main/java/stu/shop/basket/BasketController.java` |
| CommonController | 3 | 공통 1 / 판단 필요 1 / 관리자용 1 | `src/main/java/stu/commom/controller/CommonController.java` |
| EditorContorller | 2 | 관리자용 1 / 사용자용 1 | `src/main/java/stu/commom/controller/EditorContorller.java` |
| FaqController | 8 | 공통 3 / 관리자용 5 | `src/main/java/stu/board/faq/FaqController.java` |
| GoodsController | 24 | 사용자용 19 / 관리자용 4 / 판단 필요 1 | `src/main/java/stu/shop/goods/GoodsController.java` |
| JoinController | 6 | 사용자용 6 | `src/main/java/stu/member/join/JoinController.java` |
| LoginController | 9 | 공통 3 / 사용자용 6 | `src/main/java/stu/member/login/LoginController.java` |
| MainController | 2 | 사용자용 2 | `src/main/java/stu/common/main/MainController.java` |
| MyOrderController | 8 | 사용자용 8 | `src/main/java/stu/member/my/MyOrderController.java` |
| NoticeController | 8 | 공통 3 / 관리자용 5 | `src/main/java/stu/board/notice/NoticeController.java` |
| OrderController | 4 | 사용자용 4 | `src/main/java/stu/shop/order/OrderController.java` |
| QnaController | 9 | 공통 9 | `src/main/java/stu/board/qna/QnaController.java` |
| myController | 15 | 사용자용 15 | `src/main/java/stu/member/my/myController.java` |

전체 137행의 URL, HTTP 메서드, 처리 메서드, 뷰, 서비스/DAO/Mapper, 세션, 화면 참조는 [routes CSV](admin-server-separation-routes.csv)에 있다.

## 핵심 혼합 기능과 최소 분리안

### 이벤트 / 쿠폰

- `AdminEventController`의 `/event/list.do` GET/POST, `/event/detailViewForm.do` POST, `/event/detail.do`는 사용자 이벤트 화면이다. 이 4개 매핑을 새 사용자 `EventController`로 옮기고 나머지 7개는 관리자에 둔다. URL·본문·반환 뷰·조건 분기를 유지한다.
- 사용자 조회는 `AdminEventService.common_eventList/common_eventDetail`을 사용한다. `common_eventList`는 `AdminEventDao.auto_update()`를 먼저 호출해 종료 쿠폰 이벤트를 비공개 처리한다. **읽기 전용 서비스로 바꾸면 기존 동작이 달라진다.** 관련 `event.*` SQL과 서비스를 공통 배포 의존성으로 유지한다.
- `/couponSave.do`는 SESSION_NO를 읽고 `AdminCouponService.coupon_state/couponSave`를 호출하는 사용자 기능이다. 새 사용자 `CouponController`로 이 메서드만 옮긴다. 쿠폰 관리 및 진단 9개 매핑은 관리자에 둔다.
- `AdminCouponService`와 DAO는 관리자 목록·등록뿐 아니라 사용자 중복 발급 확인/발급에도 필요하다. 패키지명 때문에 공통 WAR 의존성에서 제외하면 안 된다.
- `AdminEventController.adminEventInU`는 본문의 `<a href="/couponSave.do?COUPON_NO=...` 문자열을 직접 분석한다. 관리자가 작성한 본문을 사용자 호스트에서 렌더링할 때 쿠폰 링크가 사용자 호스트를 가리키도록 현재 본문 형식을 유지한다. 관리자 미리보기·절대 URL 변경은 쿠폰 번호 분석을 깨뜨릴 수 있다.
- `/event/redirect`는 관리자 저장 결과와 사용자 쿠폰 발급 양쪽에서 사용하므로 `event/redirect.jsp`를 양쪽에서 사용할 수 있어야 한다. `urlPage`와 JS history 이동까지 보존한다.

### 상품 / 리뷰 / Q&A

- `GoodsController`의 상품등록 폼·등록·삭제·수정 폼 4개는 관리자 후보이고 `/shop/goodsModify.do`는 교차 호출 때문에 판단 필요다. 나머지 19개는 사용자 상품·리뷰·Q&A·장바구니·주문 기능이다.
- `adminSide.jsp:49`가 상품등록 폼을 호출하며 `goodsWrite.jsp`가 등록/수정을 전송한다. 상품 삭제는 Java 매핑은 있지만 직접 화면 호출을 발견하지 못했다. 미사용으로 삭제하지 않는다.
- `reviewForm.jsp:204`의 **활성** 리뷰 수정 함수가 `/shop/goodsModify.do`로 전송한다. `goodsQnaForm.jsp:158`의 같은 문자열은 주석이다. 리뷰 수정 URL을 임의로 정상화하거나 상품 수정 경로를 바로 없애면 기존 실습 동작이 바뀐다.
- `goodsDetail.jsp:732`에 상품 수정 폼 이동 함수가 있지만 수정 버튼 자체는 `:438`에서 JSP 주석 처리되어 있다. 함수 존재만으로 정상 진입이 보장되지는 않는다.
- 공통 `GoodsService/GoodsDao`, `goods.*`, `basket.*`, `order.*` SQL 의존성은 유지한다. 상품/리뷰/이벤트 본문 이미지 처리도 별도 서비스 호출 관계를 보존한다.
- 최소안: 새 `AdminGoodsController`에 관리자 전용 4개를 옮기는 계획을 잡되, 수정 처리와 공유 조회/복귀 URL은 두 호스트의 실제 사용 시나리오를 먼저 확정한다. 기존 리뷰의 교차 호출은 버그 수정 대상으로 삼지 않는다.

### 공지 / FAQ / 게시판 Q&A

- 공지·FAQ 각각 목록 화면, 목록 JSON, 상세 3개 매핑은 공통 조회다. `adminSide.jsp`와 사용자 헤더/푸터/게시판 탭이 같은 경로를 이용한다.
- 각 게시판의 작성 폼·저장·수정 폼·수정·삭제 5개는 관리자 역할이다. 목록 JSP는 SESSION_NAME 문자열이 `admin`일 때 관리 UI를 표시하지만 컨트롤러에 대응하는 공통 권한 검사가 있는 것은 아니다. 이 차이를 그대로 유지한다.
- 최소안은 쓰기 메서드만 `AdminNoticeController` / `AdminFaqController`로 분리하고, 관리자가 돌아올 목록/상세/JSON은 양쪽에서 같은 URL로 제공할 수 있게 공통 조회로 남기는 것이다. 이때 관리자 호스트에도 기존 세션값과 Tiles 헤더가 필요한지 확인한다.
- `QnaController`는 사용자 게시판과 관리자 메뉴가 같은 목록/상세/쓰기 흐름을 사용한다. qnaDetail.jsp는 SESSION_NAME/SESSION_ID 기반 admin 분기, qnaWrite.jsp는 사용자 정보, qnaUpdate.jsp는 다른 세션 키를 참조한다. 이름만 보고 관리자 쓰기 메서드를 떼어내지 않고 현재 조건 그대로 양쪽 지원 후보로 둔다.
- 공지·FAQ 쓰기를 사용자 호스트에서 제거하면 기존 직접 접근 실습 경로가 달라진다. 관리자 호스트의 동일 경로에서 동일 접근 조건을 재현하는 것과 기존 사용자 호스트 경로까지 유지하는 것은 별개의 요구다. 후자는 호환 경로 필요 여부를 결정해야 한다.

### 관리자 주문·회원 / 사용자 주문 상세

- `AdminMainController`의 13개 매핑은 관리자 주문·배송·교환/환불·회원 관리로 분류했다. 조건에 따른 여러 DB 상태 변경과 갱신 후 목록 모델 구성을 유지한다.
- 사용자 `MyOrderController.my_detail` (`/my_detail.do`)도 `AdminMainService.order_detail/order_detail_sub`를 사용한다. 이 두 호출은 `AdminDao`와 `admin.order_detail/order_detail_sub` SQL로 이어진다.
- 최소안: 관리자 **컨트롤러**만 관리자 WAR에 두고 관련 서비스·DAO·Mapper는 공통 의존성으로 유지한다. 사용자 주문 상세를 관리자 HTTP API 호출로 재작성할 필요는 없다.

### 공통 컨트롤러 / 진단 기능

- `stu.commom.controller.CommonController`는 공통 다운로드, 외부 URL 응답 조회, 관리자 서버관리 기능이 섞여 있다.
- `/checkPing.do`는 `adminSide.jsp:25`와 `admin/server.jsp`가 사용하며 요청값을 OS 명령 실행에 전달한다. 새 관리자 진단 컨트롤러로 메서드 본문과 URL을 그대로 옮길 후보이며 실행/재현은 이번 분석에서 하지 않았다.
- `/common/redirection.do`는 요청 URL에 연결해 읽은 응답을 writer로 반환한다. 이름과 달리 단순 302 리다이렉트가 아니다. 직접 화면 호출이 없으므로 판단 필요로 두고 진단 대상 배치 결정을 남긴다. 제거·검증 강화는 하지 않는다.
- `AdminCouponController`의 `/serverCheck.do`, `/adminServer.do`도 보존한다. `/adminServer.do`의 프로세스 실행 구조/오류 처리와 `searchCouponList`의 `if(false)` 비활성 분기는 현재 활성 상태 그대로 둔다. 비활성 코드를 활성 취약점으로 집계하지 않는다.
- 프로세스 실행/외부 URL 조회 기능을 옮기면 실행 OS, 네트워크 출발지, 인스턴스 권한과 파일 환경이 관리자 EC2로 바뀐다. 코드 보존만으로 같은 실습 결과가 보장되지는 않는다.

## 로그인·세션·공통 설정의 현재 상태

| 대상 | 현재 동작 / 근거 | 분리 영향 |
|---|---|---|
| 일반 로그인 | LoginController:42~70, login.loginAction 조회 후 비밀번호 비교, SESSION_ID/SESSION_NO/SESSION_NAME 설정 | 기존 로직 보존. 별도 관리자 인증/역할을 추가하지 않는다. |
| 소셜 로그인 | LoginController:74~93, 요청 Map의 ID/Name을 세션에 넣고 URL 필드 반환 | 처리·신뢰 조건 그대로 보존. 호스트/포트 기반 URL이 배포 후 달라질 수 있음. |
| 로그아웃 | LoginController:103~115, 현재 세션 invalidate 후 /main.do URL 필드 반환 | 서로 다른 Tomcat의 세션은 코드상 공유되지 않음. 양쪽 동시 로그아웃은 미확정. |
| 회원가입 이메일 | JoinController의 joinCode 세션, JoinServiceImpl의 JavaMailSender | 값은 기록하지 않음. 공통 설정의 메일 빈은 기존 주입 구조와 함께 확인. |
| 사용자 기능 | 찜·장바구니·주문·마이페이지·쿠폰에서 SESSION_NO/SESSION_ID 사용 | CSV의 세션 열은 메서드의 직접 get/set 키이며 모든 하위 코드 검사를 대체하지 않음. |
| 관리자 화면 | AdminMain/Event/Coupon 컨트롤러에 공통 관리자 세션/권한 확인을 발견하지 못함. adminSide 로그아웃 링크는 # | 기존 접근 조건 유지. 새로운 로그인 화면/권한 필터를 분리 작업 명목으로 추가하지 않음. |
| 게시판 | noticeList.jsp/faqList.jsp:117의 SESSION_NAME=admin 분기 | 관리자 호스트에서 기존 세션값을 얻는 방식 미확정. 별도 로그인/세션 공유는 자동 도입하지 않음. |
| DispatcherServlet | WEB-INF/web.xml:47~50의 *.do 매핑 | /qna/chkPassword처럼 .do 없는 매핑은 실제 도달 여부 별도 확인. |
| 컴포넌트 스캔 | WEB-INF/config/action-servlet.xml:12의 stu 전체 스캔 | 후속 단계에서 컨트롤러 등록 경계만 나누고 공유 서비스는 유지. |
| 인터셉터 | action-servlet.xml:26의 /**/ 패턴, LoggerInterceptor는 로깅 후 통과 | 보안 필터로 바꾸거나 패턴을 임의 수정하지 않음. |
| 공통 인자/응답 | CustomMapArgumentResolver, jsonView, MultipartResolver, Tiles/JSP resolver | 각 WAR가 기존 요청 파라미터·모델·JSON·업로드를 동일하게 처리하도록 포함. |
| Mapper 로딩 | context-mapper.xml:10의 classpath:/mapper/**/*_SQL.xml | src/main/resources/mapper가 실제 로딩 대상. views/board/mapper의 복제본과 혼동 금지. |

`제한 없음`은 @RequestMapping에 HTTP method 제한이 없다는 뜻이다. GET/POST를 임의로 좁히지 않는다. 같은 경로의 제한 없는 매핑과 명시 GET/POST 매핑도 합치지 않는다.

## 업로드·다운로드·이미지 의존성

| 기능 | 현재 연결 | 보존해야 할 동작 |
|---|---|---|
| 상품 첨부 파일 | FileUtils.java:22, parseInsertFileInfo → D:\sts4File\; GoodsServiceImpl에서 호출 | 파일명 생성/메타데이터/본문 처리 유지. 다운로드 경로와 같은 실제 파일을 참조해야 함. |
| 다운로드 | CommonController:33 → CommonService.selectFileInfo → CommonDao → common.selectFileInfo (paging_SQL.xml:6) → 파일 바이트 | IDX로 UPLOAD 조회 후 기존 헤더/파일명/응답 반환. 직접 JSP 호출은 미발견. |
| 일반 에디터 | /ckeditor/fileupload.do POST → getRealPath("/file") 저장 → uploaded/fileName/url JSON 텍스트 | 상품등록·이벤트 작성/수정에서 활성 사용. content type 검사 주석 상태 보존. |
| 리뷰 에디터 | /ckeditor/fileReviewUpload.do POST, reviewForm.jsp:156 | 현재 이미지 MIME 접두사 조건을 그대로 유지. 일반 업로드와 조건을 통일하지 않음. |
| 이미지 표시 | MainController/GoodsController의 contextPath+/file/, JSP 본문·썸네일 | 관리자 업로드가 사용자 서버에서도 조회되어야 함. DB 공유만으로 로컬 파일이 공유되지는 않음. |
| 본문 이미지 추출 | GoodsServiceImpl, AdminEventServiceImpl의 src="/file/ 문자열·고정 길이 분석 | 이번 단계에서 절대 URL/파일명 형식으로 바꾸지 않음. 기존 본문·썸네일 추출이 깨질 수 있음. |

일반 에디터와 리뷰 에디터를 서로 다른 컨트롤러 파일로 나눌 필요까지는 없다. 구현을 유지한 공통 구성 또는 메서드별 배치가 가능하다. 보존을 위해 어느 호스트에 노출할지 기능 기준으로 정한다. 파일 내용·파일명·업로드/조회 경로의 기존 재현 조건은 후속 실행 검증 대상이다.

## 화면 이동과 호스트 경계

- 관리자 `adminSide.jsp:29`의 ‘쇼핑몰로 이동’은 상대 `/main.do`다. 관리자 호스트에 그대로 두면 관리자 서버의 /main.do를 찾는다. 사용자 호스트로 보내는 링크 또는 기존 화면 공유 중 어느 쪽을 쓸지 결정해야 한다.
- 상품 등록/수정/삭제는 현재 `redirect:/main.do`로 이동한다. 관리자 WAR만 분리하고 이 경로의 대상 화면을 없애면 저장 후 복귀가 깨진다.
- 관리자 게시판 메뉴는 사용자와 동일한 공지·FAQ·Q&A 조회 경로를 사용한다. 조회 화면·조회 JSON·관련 헤더/푸터/정적 파일을 함께 유지해야 한다.
- 크로스 호스트로 폼·AJAX를 보내는 방식은 현재 세션 및 동일 출처 조건을 바꾼다. 일괄 CORS 허용이나 인증 강화로 해결하지 않고 로컬 양쪽 배치/명시 링크 등 최소 변경을 설계한다.
- 로그인·로그아웃 URL은 request scheme/serverName/serverPort로 생성된다. AWS 프록시 뒤에서의 실제 값은 아직 검증하지 않았다.
- base Tiles는 layout.jsp/header.jsp/footer.jsp와 사용자 메뉴를 포함한다. 관리자 등록 화면에서 shop/*를 재사용하므로 관리자 화면 파일만 복사해서는 충분하지 않을 수 있다. 정적 이미지/CSS/JS/CKEditor와 기존 admin-ui.css도 보존한다.

## 기존 불일치 및 미확인 사항 (이번 단계에서 수정하지 않음)

| 항목 | 정적 확인 | 실행/설계에서 확인할 내용 |
|---|---|---|
| Q&A 비밀번호 URL | QnaController:115는 /qna/chkPassword, qnaList.jsp:118은 ./chkPassword.do, servlet은 *.do | 기존 실패/도달 방식을 기준 실행에서 기록. 임의로 .do를 붙이지 않음. |
| FAQ 상세 UI | faqDetail.jsp:91/98이 공지 목록·공지 수정 URL과 NOTICE_NO를 사용 | 기존 오연결을 고치지 않고 경계 분리로 새 오류가 생기는지만 비교. |
| 리뷰 수정 | reviewForm.jsp:204가 상품 수정 URL 사용 | 실제 수정 버튼 노출 조건과 기존 결과, 호스트 배치 정책 확인. |
| 미발견 JSP | /serverCheck.do → coupon/server, /adminMain.do → admin/adminMain, /my/myMain.do → my/myMain, /my_side.do → mypage의 fallback JSP 파일 없음 | 다른 실행 환경/파일 누락/기존 실패 여부 확인. adminMain_bak.jsp를 임의 연결하지 않음. |
| 직접 호출 미발견 | 상품삭제·일부 AS 처리·FAQ 상세/수정·다운로드·외부 URL 조회 등 | 직접 요청/동적 호출/실습용 접근 가능성을 유지. 삭제 근거로 사용하지 않음. |
| 미등록 화면 참조 | adminMain_bak.jsp, NewFile.jsp, my/goodsDetail2.jsp 등에도 URL 문자열 존재 | 실제 반환되는 화면인지와 주석·미사용 함수 여부를 구분. |
| DB·파일 환경 | URL/계정 설정, Windows 경로, Tomcat realPath, Oracle SQL은 소스에서 확인 | 실제 DB 접근성·테이블/데이터·파일 마운트·Tomcat 설정은 미검증. |
| 관리자 세션 | 컨트롤러 접근은 별도 검사 없음, 게시판 UI만 세션 분기 | 기존 admin 세션의 관리자 호스트 재현 방식은 미확정. 접근 조건을 강화하지 않음. |
| 진단 호스트 | /checkPing.do, /adminServer.do, /common/redirection.do | 배치 변경 시 진단 대상 호스트/네트워크 출발지·OS 권한이 달라지는 점 기록. |
| 사용자 호스트 관리 URL | 관리자 기능을 관리자 호스트로 옮기면 기존 사용자 호스트의 직접 요청은 바뀜 | 관리자 동일 경로 재현으로 충분한지, 기존 사용자 호스트 호환 경로도 필요한지 구현 전 결정. |

## 2단계 수정 후보 (아직 변경하지 않음)

2단계는 먼저 단일 애플리케이션 안에서 컨트롤러 책임만 분리하고, 같은 URL·뷰·서비스·접근 조건으로 비교한다. WAR/도메인 변경은 그 다음 단계로 분리한다.

| 기존 파일 | 예정 작업 | 추가 파일 후보 / 유지 항목 |
|---|---|---|
| stu/admin/event/AdminEventController.java | 사용자 이벤트 4개 매핑만 추출 | 사용자 EventController.java; 기존 서비스/SQL 유지 |
| stu/admin/coupon/AdminCouponController.java | couponSave 1개 매핑만 추출 | 사용자 CouponController.java; 진단 기능과 비활성 분기는 그대로 |
| stu/shop/goods/GoodsController.java | 관리자 상품 메서드 추출; goodsModify 교차 호출 정책 확정 후 포함 | AdminGoodsController.java; 리뷰/Q&A 메서드는 원래 동작 유지 |
| stu/board/notice/NoticeController.java | 관리 5개 메서드 추출; 공통 조회 유지 | AdminNoticeController.java |
| stu/board/faq/FaqController.java | 관리 5개 메서드 추출; 공통 조회 유지 | AdminFaqController.java; 기존 공지 URL 오연결은 수정하지 않음 |
| stu/commom/controller/CommonController.java | checkPing 메서드만 관리자 역할로 추출 | AdminServerController.java; 외부 URL 조회 배치 결정은 별도 |

`AdminMainController`, `QnaController`, `MyOrderController`, `EditorContorller`, 서비스/DAO/Mapper/JSP는 2단계에서 반드시 수정할 파일로 단정하지 않는다. 공통 의존성 유지와 메서드 이동만으로 가능한 범위를 우선한다. 변경된 컨트롤러의 @Resource, import, 빈 이름과 중복 URL 등록을 확인한다.

후속 WAR 분리 단계의 설정 후보는 pom.xml, web.xml, action-servlet.xml, context-common/datasource/mapper.xml, tiles.xml 및 기존 layout/header/footer/adminSide와 화면별 정적 파일이다. 링크·리다이렉트·파일 경로 수정은 기능 분류와 호스트 정책을 확정한 후 필요한 위치에만 적용한다.

## 분리 전후 검증 시나리오

아래는 실행하지 않은 검증 계획이다. 같은 초기 DB/파일/계정 상태로 기존 단일 서버 결과를 먼저 기록하고 분리 후 비교한다. 의도된 실패·취약 동작도 기준 결과에 포함한다.

| 번호 | 흐름 | 비교할 결과 |
|---|---|---|
| V01 | 일반/소셜 로그인 → 세션 사용하는 화면 → 로그아웃 | 동일 세션 키·응답/URL 필드·현재 접근 조건. 관리자 강제 로그인 추가 없음. |
| V02 | 상품 신상/베스트/카테고리/정렬/검색/상세 | URL, 화면, JSON 목록/개수, 조회수 변화, 썸네일/본문 이미지. |
| V03 | 상품등록 → 수정 → 삭제 | 기존 파라미터·DB/속성/첨부파일 변화와 저장 후 /main.do 이동. |
| V04 | 찜 → 장바구니 수량/삭제 → 선택/전체/즉시 주문 → 결제 처리 | 쿠폰·포인트·재고·주문 결과와 기존 실패 분기. |
| V05 | 사용자 주문상세 → 관리자 주문상세/배송상태 변경 → 사용자 재조회 | 공유 admin 서비스 호출과 DB 상태/송장/모델 유지. |
| V06 | 주문취소/교환/환불/AS 요청 및 관리자 처리 | 각 상태 전이·재고·포인트·목록 새로고침 결과. |
| V07 | 쿠폰 등록/수정 → 이벤트 작성/수정 → 사용자 목록·상세·쿠폰 받기 | 공개/비공개, 발급 기간·중복/미로그인 분기, 목록 조회의 auto_update 부수 효과. |
| V08 | 공지/FAQ 목록·상세 및 admin 세션의 쓰기/수정/삭제 | JSP 노출 조건, 원래 권한 검사 유무, 목록/상세 복귀. 직접 접근의 기존 결과도 비교. |
| V09 | 게시판 Q&A 일반/비밀글/관리자 답변 | 기존 비밀번호 요청 URL 불일치와 세션 키 혼용 결과까지 기준과 비교. |
| V10 | 상품 Q&A·리뷰 작성/수정·마이페이지 목록 | 리뷰의 상품 수정 URL 교차 호출, 주석 상태와 실제 노출 흐름 보존. |
| V11 | 상품·이벤트·리뷰 에디터 업로드 → 다른 서버에서 본문·썸네일 조회 → 다운로드 | 각 업로드 조건/파일명/URL/저장 위치/다운로드 헤더가 기준과 일치. |
| V12 | 관리자 서버관리/쿠폰 진단/외부 URL 조회를 기존 승인된 실습 시나리오로 확인 | 동일 코드·파라미터·응답과 OS/출발지 차이 기록. 이번 분석에서는 실행하지 않음. |
| V13 | 관리자 메뉴 → 쇼핑몰 이동, 저장 후 복귀, 게시판 왕복 | .do 경로 유지와 의도한 호스트 도달, 모델/세션 손실 여부. |
| V14 | 메서드 제한 없는 요청과 GET/POST 중첩 매핑 | 기존 요청 선택·상태코드·JSON/HTML 형식. 메서드 제한을 임의 추가하지 않음. |
| V15 | 현재 파일 없는 뷰 및 직접 호출 전용 경로 | 기존 결과를 먼저 기록; 분리 작업으로 우연히 수정/삭제하지 않음. |

## 정적 검증 범위

- CSV 행 수와 활성 메서드 @RequestMapping 수를 비교하고 클래스 접두사와 주석 매핑 제외를 확인했다.
- 서비스/DAO의 SQL ID 연결, 공유 서비스 역참조, JSP/JS 문자열 호출과 주요 주석·오연결을 소스에서 확인했다.
- 기존 소스 보존 여부는 준비 단계 SHA-256 manifest와 비교한다. 최종 검증 결과는 아래에 기록한다.

- 최종 확인: 활성 메서드 매핑 137개와 CSV 137행 일치, 고유 URL 132개, 컨트롤러 16개. 모든 매핑의 파일/줄 번호 및 에디터 클래스 접두사를 검증했다.
- 준비 단계 manifest의 594개 파일 SHA-256이 현재 pom.xml/src와 모두 일치했고 파일 추가·삭제도 없었다. 기존 소스 및 취약 동작은 수정하지 않았다.
- 실행 테스트는 미수행이다. 분류 중 관리자용 45개, 사용자용 71개, 공통 19개, 판단 필요 2개는 정적 역할 분류이며 실제 접근 권한을 뜻하지 않는다.
