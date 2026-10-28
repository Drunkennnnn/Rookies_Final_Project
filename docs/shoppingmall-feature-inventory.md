# 쇼핑몰 기능 존재 여부 조사

조사일: 2026-10-28 (Asia/Seoul). 기준 브랜치: `feat/admin-server-separation`, 커밋: `618b744`.

후속 갱신: 관리자 인증과 부분 클레임 구현 및 이번 연동 준비 변경을 반영했다. 최신 검증 범위·남은 정책·고객 코드 미확보 상태는 [고객·관리자 통합 준비](customer-admin-integration.md)를 기준으로 확인한다. 최초 조사 시점의 설명과 후속 구현 상태를 구분한다.

첨부된 기능 조사 요청을 현재 소스와 대조한 결과다. 취약점 판정·보안 개선·기능 구현은 수행하지 않았다. DB 접속, HTTP 호출, 메일 발송, 외부 인증, 실제 결제, 명령 실행도 수행하지 않았다. 고객 담당자의 미반영 코드는 조사 대상이 아니다.

`있음`은 소스에 해당 처리 경로가 있다는 의미이며 실제 동작 검증을 의미하지 않는다. `일부`는 경로 일부만 있거나 화면·컨트롤러 연결 또는 실제 연동이 빠진 경우다. `없음`은 조사한 애플리케이션 소스·설정에서 확인되지 않은 경우다. 실제 DB·Tomcat·AWS의 별도 설정 존재 여부는 미확인이다.

## 조사 경로와 모듈

- 공통 Controller: `shared-web/src/main/java/stu/` — 사용자·관리자 WAR 양쪽에 포함.
- 관리자 전용 Controller: `admin/src/main/java/stu/admin/` — 관리자 WAR에만 포함.
- 서비스·DAO: `common/src/main/java/stu/`.
- 실행용 MyBatis 매퍼: `common/src/main/resources/mapper/` 아래 15개. `context-mapper.xml`의 `classpath:/mapper/**/*_SQL.xml` 설정 기준이다.
- JSP: `shared-web/src/main/webapp/WEB-INF/views/`, 레이아웃: 같은 webapp의 `WEB-INF/tiles/`.
- 웹 설정: `web/src/main/webapp/WEB-INF/web.xml`, `admin/src/main/webapp/WEB-INF/web.xml`, 공통 `WEB-INF/config/action-servlet.xml`.
- `views/board/mapper/`의 XML 사본은 위 실행용 매퍼 경로와 구분했다.
- 주석을 제외한 소스 매핑 137개: 사용자 WAR 103개, 관리자 WAR 137개. 이는 소스·POM 기준 집계이며 이번 조사에서 WAR를 새로 빌드하거나 Spring을 기동해 확인한 수치는 아니다.
- 개별 URL·HTTP 메서드·Controller·메서드·소스 줄 번호는 [전체 URL 목록](shoppingmall-feature-routes.csv)에 수록했다. `ANY`는 RequestMethod를 명시하지 않은 선언이다. 동일 URL에 GET 전용 선언이 있으면 그 선언과 구분해서 읽어야 한다.

## 1. 회원

| 기능 | 존재 여부 | URL | Controller·메서드 | 주요 파라미터 | 비고 |
|---|---|---|---|---|---|
| 회원가입 폼 | 있음 | `/joinForm.do` | JoinController.joinForm | — | `login/joinForm` |
| 회원가입 처리 | 있음 | `/joinAction.do` POST | JoinController.insertMember | MEMBER_ID, MEMBER_PASSWD, MEMBER_NAME, MEMBER_EMAIL/2, MEMBER_BIRTH/2/3, MEMBER_PHONE, MEMBER_ZIPCODE, MEMBER_ADDR1/2, EMAIL_AGREE, SMS_AGREE | JoinDAO에서 회원·초기 포인트 입력. `member_SQL.xml`의 초기 포인트 10000 |
| ID 중복 확인 | 있음 | `/selectIdCheck.do` GET | JoinController.selectIdCheck | mem_userid | 정수 응답 |
| 이메일 중복 확인 | 있음 | `/selectEmailCheck.do` GET | JoinController.selectEmailCheck | user_email | 정수 응답 |
| 가입 인증메일 발송 | 있음 | `/emailAuth.do` | JoinController.sendMailAuth | user_email | 세션 joinCode 저장 후 JoinService.send 호출. 실제 발송 미검증 |
| 가입 인증 확인 | 있음 | `/emailAuthCheck.do` | JoinController.emailAuth | joinCode | 세션 코드와 비교, result 응답 |
| 로그인 폼·처리 | 있음 | `/loginForm.do`, `/loginAction.do` POST | LoginController.loginForm / loginAction | MEMBER_ID, MEMBER_PASSWD | DB 조회, 탈퇴 여부·비밀번호 비교, 세션 저장 |
| 소셜 로그인 | 일부 | `/socialLoginAction.do` POST, `/loginCallback.do` | LoginController.googleLoginAction / loginCallback | JSON ID, Name | 세션 저장 경로는 있음. 현재 loginForm.jsp의 소셜 버튼과 주요 실행 JS는 JSP 주석 처리. SDK 로드와 외부 인증 완료를 구분 |
| 로그아웃 | 있음 | `/logout.do` POST | LoginController.logout | JSON body | 세션이 있으면 invalidate, URL 응답 |
| 아이디 찾기 | 있음 | `/findId.do`, `/findIdAction.do` POST | LoginController.findId / selectSearchMyId | MEMBER_NAME, MEMBER_EMAIL | 조회 결과를 flash 메시지로 표시 |
| 비밀번호 찾기·초기화 | 있음 | `/findPw.do`, `/findPwAction.do` POST | LoginController.findPw / sendMailPassword | MEMBER_ID, MEMBER_EMAIL | 임시 비밀번호 DB 변경 후 flash 표시 |
| 찾기 결과 메일 발송 | 일부 | 위 findIdAction / findPwAction | LoginController.selectSearchMyId / sendMailPassword | MEMBER_EMAIL | 두 send 호출은 주석 처리 |
| 회원정보 수정 폼·비밀번호 확인 | 있음 | `/my/memberModify.do` GET / POST | myController.pwdCheck / select | MEMBER_PASSWD, 세션 SESSION_ID | `my_SQL.xml`의 pwdCheck 조회 |
| 회원정보 수정 처리 | 있음 | `/my/memberModifyAction.do` POST | myController.memberModifyAction | 회원정보, MEMBER_NEWPASSWD | MEMBER_NO를 SESSION_NO로 덮어씀 |
| 비밀번호 변경 | 있음 | `/my/memberModifyAction.do` POST | myController.memberModifyAction | MEMBER_NEWPASSWD | `my_SQL.xml`의 조건부 MEMBER_PASSWD UPDATE. 별도 URL 없이 회원정보 수정에 통합되어 있다는 이유만으로 미구현 처리하지 않음 |
| 회원 탈퇴 | 있음 | `/my/memberDelete.do`, `/my/memberDeleteAction.do` | myController.memberDelete / memberDeleteAction | 세션 SESSION_ID | MEMBER_DELETE 변경, 세션 속성 3개 제거 |

코드의 인증 코드·임시 비밀번호 생성식은 `nextInt(100000) + 10000`이다. 값 범위는 10000~109999이므로 첨부의 ‘항상 5자리’ 설명과 구분한다.

## 2. 게시판

| 기능 | 존재 여부 | URL | Controller·메서드 | 주요 파라미터 | 비고 |
|---|---|---|---|---|---|
| 공지 목록 | 있음 | `/notice/openNoticeList.do`, `/notice/selectNoticeList.do` | NoticeController.openNoticeList / selectNoticeList | START, END | 화면 + JSON. 실행용 paging 매퍼의 입력 기준 |
| 공지 상세 | 있음 | `/notice/openNoticeDetail.do` | NoticeController.openNoticeDetail | NOTICE_NO | Notice_SQL.xml |
| 공지 작성 | 있음 | `/notice/openNoticeWrite.do`, `/notice/insertNotice.do` | AdminNoticeController.openNoticeWrite / insertNotice | NOTICE_TITLE, NOTICE_CONTENT, MEMBER_NO | Controller는 shared-web에 있어 양쪽 WAR 포함 |
| 공지 수정 | 있음 | `/notice/openNoticeUpdate.do`, `/notice/updateNotice.do` | AdminNoticeController.openNoticeUpdate / updateNotice | NOTICE_NO, 제목·본문 | 위와 동일 |
| 공지 삭제 | 있음 | `/notice/deleteNotice.do` | AdminNoticeController.deleteNotice | NOTICE_NO | 위와 동일 |
| FAQ 목록 | 있음 | `/faq/openFaqList.do`, `/faq/selectFaqList.do` | FaqController.openFaqList / selectFaqList | START, END | 화면 + JSON |
| FAQ 상세 | 있음 | `/faq/openFaqDetail.do` | FaqController.openFaqDetail | NOTICE_NO | Faq_SQL.xml |
| FAQ 작성 | 있음 | `/faq/openFaqWrite.do`, `/faq/insertFaq.do` | AdminFaqController.openFaqWrite / insertFaq | NOTICE_TITLE, NOTICE_CONTENT, MEMBER_NO | shared-web에 있어 양쪽 WAR 포함 |
| FAQ 수정 | 있음 | `/faq/openFaqUpdate.do`, `/faq/updateFaq.do` | AdminFaqController.openFaqUpdate / updateFaq | NOTICE_NO, 제목·본문 | 위와 동일 |
| FAQ 삭제 | 있음 | `/faq/deleteFaq.do` | AdminFaqController.deleteFaq | NOTICE_NO | 위와 동일 |
| QnA 목록 | 있음 | `/qna/openQnaList.do`, `/qna/selectQnaList.do` | QnaController.openQnaList / selectQnaList | START, END | 목록 SQL에 QNA_PASSWD 선택 포함 |
| QnA 상세 | 있음 | `/qna/openQnaDetail.do` POST | QnaController.openQnaDetail | QNA_NO | qnaDetail.jsp |
| QnA 작성 | 있음 | `/qna/openQnaWrite.do`, `/qna/insertQna.do` POST | QnaController.openQnaWrite / insertQna | QNA_NAME, QNA_TITLE, QNA_CONTENT, QNA_CATEGORY, QNA_SECRET, QNA_PASSWD, MEMBER_NO | 비밀글 여부 분기 |
| QnA 수정 | 일부 | `/qna/openQnaUpdate.do`, `/qna/updateQna.do` | QnaController.openQnaUpdate / updateQna | QNA_NO, QNA_AN | SQL은 답변 QNA_AN·QNA_LEVEL 변경. 질문 제목·본문 수정과 구분 |
| QnA 삭제 | 있음 | `/qna/deleteQna.do` | QnaController.deleteQna | QNA_NO | Qna_SQL.xml의 DELETE |
| QnA 비밀글 비밀번호 확인 | 일부 | 선언 `/qna/chkPassword` POST | QnaController.chkPassword | QNA_NO, QNA_PASSWD | JSP는 `./chkPassword.do` 호출, DispatcherServlet은 `*.do`. 선언 URL·클라이언트 호출 불일치로 연결 완성 여부 미확인 |
| 상품문의 목록·내용 조회 | 있음 | `/shop/goodsDetailList.do`, `/my/openMyGoodsQna.do`, `/my/myGoodsQnaList.do` | GoodsController.goodsDetailList / myController.openQnaList / myGoodsQnaList | IDX, START, END, 세션 SESSION_NO | 상품 상세·마이페이지 목록에서 내용 제공. 별도 상세 전용 URL은 확인되지 않음 |
| 상품문의 작성 | 있음 | `/shop/openQnaForm.do`, `/shop/goodsQnaInsert.do` POST | GoodsController.openGoodsQna / insertGoodsQna | IDX, MEMBER_NO, MEMBER_NAME, GOODS_QNA_TITLE/CONTENT/SECRET | Goods_SQL.xml |
| 상품문의 수정 | 일부 | `/shop/updateGoodsQna.do` POST | GoodsController.updateGoodsQna | GOODS_QNA_NO, GOODS_QNA_AN | 답변·답변 상태 변경. 고객 질문 본문 수정은 확인되지 않음 |
| 상품문의 삭제 | 없음 | — | — | — | 실행용 매퍼·Controller에 해당 삭제 경로 확인되지 않음 |
| 리뷰 목록·내용 조회 | 있음 | `/shop/goodsDetailList.do`, `/my/openMyReview.do`, `/my/myReviewList.do` | GoodsController.goodsDetailList / myController.openReviewList / myReviewList | IDX, START, END, 세션 SESSION_NO | 목록 결과에 본문 포함. 별도 상세 전용 URL은 확인되지 않음 |
| 리뷰 작성 | 있음 | `/shop/openReviewForm.do`, `/shop/insertReview.do` POST | GoodsController.reviewForm / insertGoodsReview | IDX, MEMBER_NO, MEMBER_NAME, REVIEW_TITLE/CONTENT/IMG | reviewForm.jsp |
| 리뷰 수정 | 있음 | `/shop/openReviewUpdateForm.do`, `/shop/updateReview.do` POST | GoodsController.reviewUpdateForm / updateReview | REVIEW_NO, IDX, MEMBER_NO, REVIEW_TITLE/CONTENT | Goods_SQL.xml |
| 리뷰 삭제 | 일부 | 연결 URL 없음 | Controller 없음 | REVIEW_NO 등 | `Goods_SQL.xml`의 deleteReview 이름의 UPDATE만 존재. 주석 ‘사용X’, 제목·본문 갱신 형태. 실제 삭제 기능으로 간주하지 않음 |
| 댓글 목록·상세·작성·수정·삭제 | 없음 | — | — | — | 독립 댓글 경로·매퍼 확인되지 않음. QNA_AN·GOODS_QNA_AN 답변 컬럼과 구분. 실제 DB 테이블 존재 여부는 미확인 |

상품문의·리뷰의 ‘내용 조회’는 목록에 포함된 본문을 뜻한다. 독립 상세 화면을 요구한다면 별도 상세 기능은 확인되지 않은 것으로 분류해야 한다.

## 3. 파일

| 기능 | 존재 여부 | URL | Controller·메서드 | 주요 파라미터 | 비고 |
|---|---|---|---|---|---|
| 에디터 이미지 업로드 | 있음 | `/ckeditor/fileupload.do` POST | EditorContorller.fileUpload | multipart upload | goodsWrite.jsp, eventWrite.jsp, eventDetail.jsp에서 사용 |
| 리뷰 이미지 업로드 | 있음 | `/ckeditor/fileReviewUpload.do` POST | EditorContorller.fileReviewUpload | multipart upload | reviewForm.jsp에서 사용 |
| 업로드 저장·공개 URL | 있음 | `/file/{저장명}` | 위 메서드 | 원본 파일명·확장자 | `getRealPath("/file")`로 얻은 배포 webapp의 file 디렉터리에 저장. 소스 디렉터리에 항상 저장되는 것으로 단정하지 않음. 랜덤 문자열 + 원본 확장자 |
| 파일 다운로드 | 일부 | `/common/downloadFile.do` | CommonController.downloadFile | IDX = UPLOAD_NO | common.selectFileInfo 조회·응답 구현 존재. JSP 호출 링크 확인되지 않음. 업로드와 같은 저장소를 사용하는지는 설정 확인 필요 |
| 다운로드 경로 설정 | 있음 | — | CommonController.downloadFile | JVM 속성 stu.upload.directory | 기본 `D:\sts4File\`. 현재 코드는 시스템 속성으로 변경 가능. 에디터 업로드는 해당 속성 대신 getRealPath 사용 |
| 범용 업로드 유틸 | 일부 | 직접 URL 없음 | FileUtils.parseInsertFileInfo | multipart 파일·map | 같은 JVM 속성·기본 경로 사용. GoodsServiceImpl 주입은 있으나 호출 경로 확인되지 않음 |
| 게시판 파일 첨부 | 일부 | 공지·FAQ·QnA 작성·수정 URL | 해당 Controller | multipart form | 폼 enctype은 있으나 해당 JSP의 파일 input은 확인되지 않음 |
| 파일 형식 검사 | 일부 | 두 CKEditor 업로드 URL | EditorContorller | upload | 일반 업로드의 image MIME 분기는 주석, 리뷰 경로는 MIME startsWith 검사 존재. 판정 없이 구현 상태만 기록 |
| MultipartResolver | 있음 | — | context-common.xml | maxUploadSize, maxInMemorySize | 각 100000000 bytes. 주석의 ‘10MB’와 실제 숫자를 구분 |

## 4. 검색

| 기능 | 존재 여부 | URL | Controller·메서드 | 주요 파라미터 | 비고 |
|---|---|---|---|---|---|
| 상품 통합 검색 | 있음 | `/shop/openMainSearch.do`, `/shop/mainSearch.do` | GoodsController.openMainSearch / mainSearch | keyword, START, END | Goods_SQL.xml의 mainSearch. 이름·키워드 검색 |
| 카테고리 검색·정렬 | 있음 | `/shop/goodsList/{cate}/{orderBy}.do`, `/shop/cateGoodsList/{cate}/{orderBy}.do` | GoodsController.openBoardList / selectGoodsList | cate, orderBy, keyword, START, END | 정렬값 매핑 후 목록 조회 |
| 관리자 회원 검색 | 있음 | `/member_admin.do`, `/member_admin_list.do` | AdminMainController.member_admin / member_admin_list | searchOption, keyword, START, END | all / MEMBER_ID / MEMBER_NAME / MEMBER_GRADE |
| 관리자 쿠폰 검색 | 있음 | `/adminCouponList.do` | AdminCouponController.searchCouponList | searchOption, keyword, 기간·페이징 | GET 화면용 couponList와 구분 |
| 관리자 이벤트 검색 | 있음 | `/adminEventList.do` POST | AdminEventController.searchEventList | searchOption, keyword, 기간·페이징 | GET 화면용 eventList와 구분 |
| 공지·FAQ·QnA 검색 | 없음 | 별도 검색 경로 없음 | 해당 목록 메서드 | — | 실행용 세 게시판 매퍼와 목록 JSP에서 키워드 검색 경로 확인되지 않음 |

## 5. 주문·결제

| 기능 | 존재 여부 | URL | Controller·메서드 | 주요 파라미터 | 비고 |
|---|---|---|---|---|---|
| 장바구니 담기 | 있음 | `/shop/basketPopUp.do` GET, `/shop/insertBasket.do` POST | GoodsController.basketPopUp / insertBasket | IDX, ORDER_SIZE, ORDER_COLOR, BASKET_GOODS_AMOUNT | MEMBER_NO는 세션값으로 대체 |
| 장바구니 목록 | 있음 | `/basket/basketList.do` | BasketController.basketList | 세션 SESSION_NO | Basket_SQL.xml |
| 장바구니 수량 변경 | 있음 | `/basket/basketModify.do` | BasketController.basketModify | BASKET_NO, 수량 | 동일 매퍼 |
| 장바구니 선택·전체 삭제 | 있음 | `/basket/basketDelete.do`, `/basket/basketAllDelete.do` | BasketController.basketDelete / basketAllDelete | BASKET_NO, 세션 SESSION_NO | 동일 매퍼 |
| 찜 목록·추가·삭제 | 있음 | `/basket/like.do`, `/shop/goodsLike.do` POST, `/my/myLikeList.do`, `/my/goodsLikeDelete.do` | BasketController.goodsLike / GoodsController.goodsLike / myController.myLikeList / goodsLikeDelete | IDX 또는 GOODS_NO, 세션 회원번호 | Basket·my 매퍼 |
| 주문서 작성 | 있음 | `/order/basketAllOrderWrite.do`, `/order/basketSelectOrder.do`, `/shop/goodsOrder.do` POST | OrderController.basketAllOrderSelect / basketSelect / GoodsController.goodsOrder | SELECT_BASKET_NO, 상품 옵션·수량, 세션 회원번호 | orderWrite.jsp에 주문·쿠폰 정보 제공 |
| 주문 확정·완료 조회 | 있음 | `/order/orderPay.do` | OrderController.orderPay | 주문·배송·금액·쿠폰·포인트 입력 | insertOrder, updateMember, selectOrder 호출 |
| 실제 PG 연동 | 일부 | 주문서 화면 | orderWrite.jsp / OrderController.orderPay | — | Bootpay SDK script 로드는 있음. 현재 JSP에 BootPay.request 등 결제 실행 호출은 확인되지 않고 주문 폼은 orderPay로 제출. 서버 PG 검증 경로도 확인되지 않음 |
| 주문 정보 변경 | 있음 | `/order/orderModify.do` | OrderController.orderModify | ORDER_NO 및 변경값 | OrderDao.orderModify 참조 |
| 고객 주문 목록·상세 | 있음 | `/myOrderList.do`, `/my_detail.do` | MyOrderController.myOrderList / my_detail | 세션 SESSION_NO, order_no | my_SQL.xml |
| 수령 확인 | 있음 | `/order_ok.do` | MyOrderController.order_ok | mem_no, order_no | 상태 변경 경로 |
| 주문 취소 | 있음 | `/order_cancle.do` | MyOrderController.order_cancle | mem_no, order_no | 요청 회원·주문번호 사용 |
| 교환·환불·AS 신청 | 있음 | `/order_as_form.do`, `/order_change.do` | MyOrderController.order_as_form / order_change | mem_no, order_no, chfOrder_state, chfMember_no, select_detail_no, chfSubject, chfContent | 선택 주문상세번호를 분리해 AS_LIST 입력 |
| 고객 신청 목록 | 있음 | `/myAsList.do` | MyOrderController.myAsList | 세션 SESSION_NO | AS_LIST 조회 |
| 수량별 부분 신청·처리 | 구현, DB 적용 전 | 위 신청·관리자 처리 URL | MyOrderController / AdminMainController / ClaimService | request_qty_<상세번호>, process_qty | 요청·누적·잔여 수량 및 예약 충돌 검사. 고객 상태2/3/4/5 신청 폼 연결. Oracle 실행·최신 고객 코드 통합 미검증 |
| 신청·처리 수량 및 금액 이력 | 구현, DB 적용 전 | 기존 AS/주문 URL 유지 | ClaimService / ClaimDao | request_qty_<상세번호>, process_qty, process_key, expected_processed, resell_qty | 원주문 배분 스냅샷·분할 이력·중복 억제. Oracle 적용/실행 검증 전. [계약](admin-partial-claims.md) |
| 관리자 교환·환불·AS 목록·승인·취소 | 있음 | `/as_admin.do`, `/as_cancle.do`, `/as_ok.do` | AdminMainController.as_admin_list / as_cancle / as_ok | as, as_no, as_state, order_no, order_state, gubun | AS_STATE 1 신청 / 2 처리중 / 3 종결. 취소도 3으로 저장 |
| 교환 처리 | 구현, DB 적용 전 | `/asChangeForm.do`, `/asChange_ok.do` | AdminMainController / ClaimService | as_no, process_qty, new_goods_att_no, resell_qty, process_key | 폼 읽기 전용. 원상세 연결 출고상세 생성·예산 승계, 검수 입고/옵션 출고 원자 처리 |
| 내부 환불 처리 | 구현, DB 적용 전 | `/cashback_ok.do` | AdminMainController / ClaimService | as_no, process_qty, resell_qty, process_key | 분할 금액·사용포인트 복원·적립회수·회원 누적/등급·재고·이력. PG 취소 없음 |
| AS 종결 처리 | 구현, DB 적용 전 | `/coolAs_ok.do` | AdminMainController / ClaimService | as_no, process_qty, process_key | 수량별 완료 이력, 고객 소유품 반송은 판매재고/금액 무변경 |
| AS용 비밀번호 조회 | 있음 | `/password_f.do` POST | MyOrderController.password_f | mem_no | pwd_chk 결과 문자열 응답 |
| 관리자 쿠폰 관리 | 있음 | `/adminCouponList.do`, `/adminCouponWriteForm.do`, `/adminCouponWrite.do`, `/adminCouponDetailForm.do`, `/adminCouponDetail.do`, `/adminCouponInU.do` | AdminCouponController.couponList / searchCouponList / couponInsertForm / couponWrite / couponDetailFormP / detailCouponInfo / CouponInU | COUPON_NO, COUPON_ID, 기간·금액, TYPE | Write는 다음 번호 조회, 실제 등록·수정은 InU 경로 |
| 고객 쿠폰 발급 | 있음 | `/couponSave.do` GET | CouponController.couponSave | COUPON_NO, 세션 SESSION_NO | 현재는 AdminCouponController가 아닌 CouponController |
| 내 쿠폰 조회 | 있음 | `/my/myCouponList.do` | myController.myCouponList | 세션 SESSION_NO | my_SQL.xml |
| 포인트 적립·사용·조회·환불 조정 | 있음 | `/order/orderPay.do`, `/my/myPointList.do`, `/cashback_ok.do` | OrderController.orderPay / myController.myPointList / AdminMainController.cashback_ok | 주문 포인트·세션 회원번호·as_no | Point_SQL.xml 및 Admin_SQL.xml |
| 고객 이벤트 조회 | 있음 | `/event/list.do` GET / POST, `/event/detailViewForm.do` POST, `/event/detail.do` | EventController.eventListView / eventListView_POST / detailViewForm / detailView | EVENT_NO, 검색·기간·페이징 | 현재 관리자용 Controller와 분리 |
| 관리자 이벤트 관리 | 있음 | `/adminEventList.do`, `/adminEventWriteForm.do`, `/adminEventWrite.do`, `/adminEventDetailForm.do`, `/adminEventDetail.do`, `/adminEventInU.do` | AdminEventController.eventList / searchEventList / eventInsertForm / eventWrite / eventDetailForm / eventDetail / adminEventInU | EVENT_NO, 기간·제목·내용, TYPE | 실제 등록·수정은 InU 경로 |

## 6. 관리자

| 기능 | 존재 여부 | URL | Controller·메서드 | 주요 파라미터 | 비고 |
|---|---|---|---|---|---|
| 관리자 대시보드 | 있음 | `/adminMain.do` GET | AdminMainController.adminView | — | `views/admin/adminMain.jsp` 존재, dashList 출력. 첨부의 파일 누락 설명은 현재 소스와 다름 |
| 관리자 계정·전용 로그인 | 구현, DB 적용 전 | `/adminLoginForm.do`, `/adminLoginAction.do`, `/adminLogout.do` | AdminLoginController | loginId, password | ADMIN_ACCOUNT 전용 조회. 실제 대상 DB 적용 및 고객 최신 코드 통합 미확인 |
| 관리자 구분 컬럼·역할 | 구현, DB 적용 전 | 관리자 인증 경로 | AdminLoginServiceImpl | ADMIN_ROLE, ADMIN_SESSION_ROLE | 새 계정 역할과 구매등급 MEMBER_GRADE를 구분. 기존 URL에 새 권한 차단을 추가하지 않음 |
| 관리자 메뉴 | 있음 | adminSide.jsp 링크 | JSP | — | 서버·주문·AS·상품·회원·게시판·쿠폰·이벤트 |
| 관리자 메뉴 로그아웃 | 있음, DB 적용 전 | POST `/adminLogout.do` | AdminLoginController / adminSide.jsp | ADMIN_SESSION_* | 관리자 키만 제거하며 고객 세션 키 보존. 고객 logout.do는 기존 전체 invalidate 유지 |
| 주문·배송 관리 | 있음 | `/order_admin_a.do`, `/order_detail.do` | AdminMainController.order_admin_a / order_state / order_detail | os, order_state, order_no, express | POST 상태변경용 메서드 별도 존재 |
| 회원 관리 | 있음 | `/member_admin.do`, `/member_admin_list.do` | AdminMainController.member_admin / member_admin_list | searchOption, keyword, START, END | 회원 정보 목록·검색. 계정 권한 관리 기능과 구분 |
| 상품 작성·삭제·수정 폼 | 있음 | `/shop/openGoodsWrite.do`, `/shop/goodsWrite.do` POST, `/shop/goodsDelete.do` POST, `/shop/goodsModifyForm.do` | AdminGoodsController.openGoodsWrite / goodsWrite / deleteGoods / goodsModifyForm | 상품번호 IDX, 상품·옵션 입력값 | admin 모듈 전용 |
| 상품 수정 처리 | 있음 | `/shop/goodsModify.do` | GoodsController.goodsModify | IDX, 수정 입력값 | 이름·주석은 관리자 기능이나 shared-web에 있어 양쪽 WAR 포함 |
| 서버 관리 화면·명령 처리 | 있음 | `/checkPing.do` GET, `/adminServer.do` | AdminServerController.command / AdminCouponController.server | check / ping | 소스에 Runtime.exec 경로 있음. 실행하지 않음 |
| 별도 서버 조회 화면 | 일부 | `/serverCheck.do` GET | AdminCouponController.serverCheck | — | 반환 view `/coupon/server`의 JSP 확인되지 않음 |

## 7. 권한 처리

| 기능 | 존재 여부 | URL | Controller·메서드 | 주요 파라미터 | 비고 |
|---|---|---|---|---|---|
| Servlet Filter | 일부 | `*.do` | web.xml | encoding=UTF-8 | CharacterEncodingFilter 존재. 인증 Filter 확인되지 않음 |
| Interceptor | 일부 | 설정 `/**/` | LoggerInterceptor.preHandle / postHandle | request URI | 로깅 후 super.preHandle 호출. 인증 검사 구현 확인되지 않음 |
| Spring Security | 없음 | — | POM·설정 | — | 의존성·설정 확인되지 않음. 라이브러리 부재 자체를 기능 오류로 판정하지 않음 |
| 서버 로그인 체크 | 일부 | `/couponSave.do` 및 각 Controller | CouponController.couponSave 등 | SESSION_NO | 쿠폰 발급은 null 분기 존재. 다수 경로는 세션값을 쿼리 입력으로 사용 |
| 화면 로그인 분기 | 있음 | 상품 상세·장바구니 등 | JSP·JavaScript | SESSION_NO | alert·로그인 이동 분기 |
| 관리자 서버 권한 검사 | 없음 | 관리자 처리 URL | — | — | 공통 권한 검사와 전용 관리자 계정 연계 확인되지 않음 |
| 게시판 관리 버튼 분기 | 일부 | 공지·FAQ 등 | JSP | SESSION_NAME | 이름 admin에 따른 화면 분기와 서버 권한 검사를 구분 |
| 본인 데이터 소유권 확인 | 일부 | 회원수정·탈퇴 및 주문·AS 경로 | myController / MyOrderController | 세션 회원번호 또는 mem_no·order_no | 회원수정·탈퇴는 세션 ID 적용, 주문·AS 일부 경로는 요청 번호 사용. 전체 경로의 소유권 확인 구현은 확인되지 않음 |

## 8. 세션·쿠키

| 기능 | 존재 여부 | URL | Controller·메서드 | 주요 파라미터 | 비고 |
|---|---|---|---|---|---|
| 일반 로그인 세션 | 있음 | `/loginAction.do` | LoginController.loginAction | SESSION_ID / SESSION_NO / SESSION_NAME | MEMBER_ID / MEMBER_NO / MEMBER_NAME 저장 |
| 소셜 처리 세션 | 있음 | `/socialLoginAction.do` | LoginController.googleLoginAction | 같은 세 키 | 요청 ID를 ID·NO에, Name을 NAME에 저장. 외부 인증 완료 여부와 구분 |
| 가입 인증 세션 | 있음 | `/emailAuth.do` | JoinController.sendMailAuth | joinCode | 인증 코드 문자열 |
| 세션 타임아웃 | 있음 | — | 양쪽 web.xml | session-timeout=60 | 분 단위. 로그인 코드의 getMaxInactiveInterval은 조회 호출 |
| 로그인 시 세션 ID 재발급 | 없음 | `/loginAction.do` 등 | LoginController | — | 로그인 경로에서 invalidate 후 재생성·changeSessionId 확인되지 않음 |
| 애플리케이션 직접 쿠키 사용 | 없음 | — | Java·JSP | — | 직접 Cookie 생성·document.cookie 조작 확인되지 않음. 컨테이너·외부 SDK 쿠키와 구분 |
| JSESSIONID 속성 명시 | 없음 | — | 양쪽 web.xml | — | cookie-config / HttpOnly / Secure 명시 확인되지 않음. 실제 Tomcat·프록시 설정은 미확인 |
| 로그아웃 세션 종료 | 있음 | `/logout.do` POST | LoginController.logout | — | 세션 존재 시 invalidate |
| 탈퇴 시 세션 종료 | 일부 | `/my/memberDeleteAction.do` | myController.memberDeleteAction | — | 속성 3개 removeAttribute, invalidate는 확인되지 않음 |

## 9. 에러 처리

| 기능 | 존재 여부 | URL | Controller·메서드 | 주요 파라미터 | 비고 |
|---|---|---|---|---|---|
| web.xml 에러 페이지 | 없음 | — | 양쪽 web.xml | — | error-page 선언 확인되지 않음 |
| 공통 예외 처리 | 없음 | — | ControllerAdvice / ExceptionHandler / SimpleMappingExceptionResolver | — | 애플리케이션 Java·Spring 설정에서 확인되지 않음 |
| JSP 에러 페이지 지정 | 없음 | — | JSP | — | errorPage / isErrorPage 지정 확인되지 않음 |
| 로깅 | 있음 | — | log4j / LoggerInterceptor / 각 Controller | URI·처리값 | System.out.println 호출도 존재. 실제 로그 내용은 수집하지 않음 |

## 10. 외부 연동·서버 처리

| 기능 | 존재 여부 | URL | Controller·메서드 | 주요 파라미터 | 비고 |
|---|---|---|---|---|---|
| 메일 발송 구현 | 있음 | `/emailAuth.do` | JoinController.sendMailAuth → JoinServiceImpl.send | subject, text, from, to, filePath | JavaMailSender·MimeMessageHelper 사용. action-servlet.xml의 SMTP 설정. 비밀값은 기록하지 않음 |
| 아이디·비밀번호 찾기 메일 | 일부 | `/findIdAction.do`, `/findPwAction.do` | LoginController | MEMBER_EMAIL | 메일 호출 주석, 화면 결과 출력은 존재 |
| 서버측 URL 요청 | 있음 | `/common/redirection.do` GET | CommonController.urlRedirect | url | URL → HttpURLConnection → 응답 본문 출력 경로. 실제 호출하지 않음 |
| 명령 실행 경로 1 | 있음 | `/checkPing.do` GET | AdminServerController.command | check | `/bin/sh`, `-c` 배열과 Runtime.exec 호출. 첨부의 CommonController 위치에서 이동 |
| 명령 실행 경로 2 | 있음 | `/adminServer.do` | AdminCouponController.server | ping | `/bin/sh`, `-c`, `ping`, 입력값 배열과 Runtime.exec 호출. 실제 명령 인수 해석·출력은 미검증 |
| 쿠폰 목록 내 명령 분기 | 일부 | `/adminCouponList.do` | AdminCouponController.searchCouponList | cmd | 소스는 있으나 if(false) 내부라 현재 실행되지 않음. 활성 명령 실행 경로에 포함하지 않음 |
| 클라이언트 외부 SDK | 있음 | 로그인·주문·주소 입력 화면 | JSP | — | Google·Naver·Kakao·Bootpay·Daum 주소 SDK 참조. 로드와 완성된 연동을 구분 |
| 서버측 OAuth 교환·검증 | 없음 | — | Java·POM | — | scribejava 의존성은 있으나 서버 OAuth 흐름 사용 확인되지 않음 |
| 요청 데이터 XML 파싱·역직렬화 | 없음 | — | Java | — | DocumentBuilder / SAXParser / XMLReader / JAXB / XStream / ObjectInputStream 사용 확인되지 않음. Spring·MyBatis의 정적 XML 설정 로딩과 구분 |
| 템플릿 엔진 | 있음 | — | JSP·JSTL·TilesConfigurer | — | Apache Tiles 3, tiles.xml |
| WYSIWYG 에디터 | 있음 | CKEditor 업로드 경로 | JSP·번들 | upload | CKEditor 4. 상품문의 폼의 에디터 업로드 설정은 주석 |
| DB 접근 | 있음 | — | MyBatis·Oracle JDBC | 매퍼별 입력값 | 실행용 XML 15개. 실제 Oracle 접속·스키마 조사 미수행 |

## 없음·일부 항목만 모아 보기

### 없음

| 기능 | 확인 범위·근거 |
|---|---|
| 관리자 계정·전용 로그인 | 전용 계정 매퍼·Controller 확인되지 않음. 실제 DB 미확인 |
| 관리자 구분 컬럼·역할 연계 | 소스에서 확인되지 않음. MEMBER_GRADE는 구매등급 |
| 관리자 서버 권한 검사 | 전용·공통 검사 구현 확인되지 않음 |
| 댓글 목록·상세·작성·수정·삭제 | 독립 Controller·매퍼 확인되지 않음 |
| 상품문의 삭제 | Controller·실행용 매퍼 경로 확인되지 않음 |
| 공지·FAQ·QnA 검색 | 목록 JSP·실행용 매퍼에서 키워드 검색 확인되지 않음 |
| 신청·처리 수량 및 금액 이력 | 최초 조사 시 없음. 후속 구현은 위 표와 [처리 계약](admin-partial-claims.md) 참조. DB 적용 전 |
| Spring Security | POM·설정에 확인되지 않음 |
| 로그인 시 세션 ID 재발급 | 로그인 코드에 해당 처리 확인되지 않음 |
| 애플리케이션 직접 쿠키 사용 | Java·JSP에 직접 조작 확인되지 않음 |
| web.xml JSESSIONID 속성 명시 | cookie-config·HttpOnly·Secure 선언 확인되지 않음 |
| web.xml 에러 페이지 | error-page 확인되지 않음 |
| 공통 예외 처리 | ControllerAdvice·ExceptionHandler·SimpleMappingExceptionResolver 확인되지 않음 |
| JSP 에러 페이지 지정 | errorPage·isErrorPage 확인되지 않음 |
| 서버측 OAuth | 의존성만 확인, 사용 흐름 확인되지 않음 |
| 요청 데이터 XML 파싱·역직렬화 | 조사한 파서·역직렬화 API 사용 확인되지 않음 |

### 일부

| 기능 | 확인 범위·근거 |
|---|---|
| 소셜 로그인 | 세션 엔드포인트는 있으나 현재 로그인 폼의 버튼·주요 실행 JS는 주석 |
| 아이디·비밀번호 찾기 메일 | send 호출 주석 |
| QnA 질문 수정 | 답변 변경만 구현 |
| QnA 비밀글 비밀번호 확인 | Controller URL·JSP 호출·Servlet 매핑 연결 불일치 |
| 상품문의 수정 | 답변 변경만 구현 |
| 리뷰 삭제 | 미연결 deleteReview 매퍼만 존재하며 내용 UPDATE 형태 |
| 파일 다운로드 | 처리 코드 있으나 화면 링크 확인되지 않고 저장 경로 설정 확인 필요 |
| 범용 업로드 유틸 | 구현·주입은 있으나 호출 경로 확인되지 않음 |
| 게시판 파일 첨부 | multipart 폼만 있고 파일 input 확인되지 않음 |
| 파일 형식 검사 | 일반·리뷰 업로드 경로의 구현 차이 |
| 실제 PG 연동 | SDK 로드만 확인, 결제 실행·서버 검증 경로 확인되지 않음 |
| 수량별 부분 신청·처리 | 최초 조사 이후 구현됨. 신규 확장 스키마 필요, 실제 Oracle·고객 최신 코드 통합 미검증 |
| 관리자 메뉴 로그아웃 | 더미 링크 |
| /serverCheck.do | 반환 view의 JSP 확인되지 않음 |
| 인증 Filter·Interceptor | 인코딩·로깅 구현만 확인 |
| 서버 로그인 체크 | 일부 경로에만 null 분기 |
| 게시판 관리 버튼 분기 | 화면 분기는 있으나 서버 권한 검사와 별개 |
| 본인 데이터 소유권 확인 | 세션 회원번호 적용 경로와 요청 번호 사용 경로 혼재 |
| 탈퇴 시 세션 종료 | 속성 3개 제거만 구현 |
| 쿠폰 목록 내 명령 분기 | if(false) 내부의 비활성 코드 |

상품문의·리뷰의 독립 상세 전용 URL은 확인되지 않았으나 목록에 본문이 포함되어 ‘내용 조회’는 있음으로 기재했다. 독립 상세 화면 요구사항에는 이 차이를 반영해야 한다.
