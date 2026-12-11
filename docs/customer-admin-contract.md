# 고객·관리자 연동 계약

> 2026-10-29 로그인 처리 변경: 고객·관리자 수정 및 진단 취약점 구현에 대한 사용자 명시 요청으로 로그인 확인과 Alert 처리를 추가한다. 미로그인 AJAX의 401/JSON 응답, 의도적인 역할·소유권 검증 누락, 대상 경로는 [로그인 안내 및 진단 실습 동작](login-required-training.md)을 따른다. 아래의 “권한 차단을 추가하지 않았다”는 문구는 이전 구현 기록이다.

> 2026-10-28 담당 범위 정정: 이 문서의 고객 주문 생성·취소·쿠폰·송장 화면 수정 사항은 구현 계약으로 확정하지 않는다. `9735f9f`에 포함된 고객 코드 변경은 `c347830` 상태로 복원한다. 아래 고객 측 개선 내용은 담당자에게 전달할 제안·후속 협의 사항이며 실제 적용을 의미하지 않는다. 관리자 측 변경은 유지한다.

2026-10-28. 고객 담당자에게 전달할 현재 구현 기준이다. 고객 코드는 나중에 이 계약과 비교하여 통합한다. 별도 코드 확보는 관리자 개발의 선행조건이 아니다. 이 저장소는 취약점 진단 실습용이며 기존 인증·권한·소유권·SQL 치환·업로드·세션 진단 동작을 유지한다.

## 유지할 호출 방식

URL 앞에 각 WAR의 context path를 붙인다. 아래 `ANY`는 현재 Controller가 HTTP method를 제한하지 않는다는 의미다. 기존 메서드 제한을 추가하지 않았다. 화면 응답 경로에 JSON을 새로 요구하지 않는다.

| 기능 | URL / method | 입력 | 응답·모델 |
|---|---|---|---|
| 고객 로그인 | `/loginAction.do` POST | 기존 MEMBER_ID / MEMBER_PASSWD | 기존 화면 redirect와 SESSION_ID/NO/NAME 유지 |
| 고객 로그아웃 | `/logout.do` POST JSON | 기존 JSON body | 기존 URL 키. 같은 context의 전체 HttpSession invalidate |
| 관리자 로그인 | `/adminLoginForm.do` GET, `/adminLoginAction.do` POST | loginId / password | HTML, 성공 시 `/adminMain.do` redirect. 기존 고객 SESSION_*를 덮어쓰지 않음 |
| 관리자 로그아웃 | `/adminLogout.do` POST | 추가 필수값 없음 | ADMIN_SESSION_NO/ID/NAME/ROLE만 제거 후 로그인 화면 redirect |
| 주문 생성 | `/order/orderPay.do` ANY | 기존 goods_no / goods_att_no / basket_goods_amount 및 금액·주소 필드 | HTML `order/orderFinish`, map.ORDER_NO |
| 고객 주문 목록 | `/myOrderList.do` ANY | 기존 세션 SESSION_NO | HTML, my_order 목록 |
| 고객 주문 상세 | `/my_detail.do` ANY | order_no | HTML, my_detail / my_detail_sub / claimLines / claimHistory |
| 관리자 주문 목록 | `/order_admin_a.do` ANY 조회 | os, 구형 대체 order_state | HTML, order_state / order_a |
| 관리자 주문 처리 | `/order_admin_a.do` POST | order_no / order_state / express, 목록 복귀용 os | HTML, processingResult / processingMessage. order_state는 **요청 시 알고 있던 이전 상태** |
| 관리자 주문 상세 | `/order_detail.do` ANY | order_no | HTML, order_detail / order_detail_sub / claimLines / claimHistory |
| 수령 확인 | `/order_ok.do` ANY | mem_no / order_no | HTML 고객 목록과 processingMessage. JSON 성공값으로 해석하지 않음 |
| 전체 주문 취소 | `/order_cancle.do` ANY | mem_no / order_no | HTML 고객 목록과 processingMessage |
| 교환·환불·AS 신청폼 | `/order_as_form.do` ANY | mem_no / order_no | HTML, changeForm_a / changeForm_b / claimLines |
| 신청 저장 | `/order_change.do` ANY | chfOrder_no / chfMember_no / select_detail_no / gubun / chfSubject / chfContent | HTML 고객 목록, processingMessage |
| 고객 잔여 신청 취소 | `/order_change.do` ANY | claim_action=CANCEL / as_no, 목록 복귀용 chfMember_no, 선택적 process_key | HTML, 완료 효과는 유지하고 미처리 잔여만 종결 |
| 관리자 신청 목록 | `/as_admin.do` ANY | as=1/2/3 | HTML, as_state / as_admin_list |
| 관리자 신청 확인 | `/as_ok.do` ANY | as_no / as_state | as_state=1이면 확인 처리 후 HTML 목록. 그 외에는 `/asChangeForm.do?as_no=…` redirect |
| 처리 미리보기 | `/asChangeForm.do` ANY | as_no, 선택적 process_qty | HTML, as_change_form_a/b / claimPreview / processKey / claimHistory. 조회만으로 업무 변경 없음 |
| 교환 완료 | `/asChange_ok.do` ANY | as_no / process_qty / new_goods_att_no / resell_qty 등 아래 추가 필드 | HTML 관리자 목록과 processingMessage |
| 환불 완료 | `/cashback_ok.do` ANY | as_no / process_qty / resell_qty 등 | HTML, 내부 금액·포인트 반영이며 PG API 호출 없음 |
| AS 완료 | `/coolAs_ok.do` ANY | as_no / process_qty 등 | HTML, 수량 이력만 반영하며 판매재고·금액·포인트 무변경 |
| 잔여 취소·거절 | `/as_cancle.do` ANY | as_no, claim_action=CANCEL 또는 REJECT | HTML. 기존 철자 cancle 유지. action 생략은 CANCEL |

고객 및 관리자 WAR에 공통 Controller가 함께 들어가는 현재 구조를 유지한다. 관리자 Controller와 관리자 로그인 JSP는 admin WAR에만 있다. 별도 권한 차단을 추가하지 않았다.

## 상태와 수량

- 주문 대표 상태: 0 신규 → 1 입금확인 → 2 배송준비 → 3 배송중 → 4 수취확인 단계 → 5 거래완료. 관리자는 한 단계씩 변경한다. 고객 수령 확인은4→5다. 전체 취소는0/1/2→98이며 화면 버튼은 기존처럼0/1에 노출한다.
- 상태2에서3으로 변경할 때 express가 필요하다. 송장은 문자열로 전달하여 선행0을 보존한다. 현재 서버 조건은 비어 있지 않은 UTF-8 20바이트 이하이며 특정 배송사 번호 형식을 새로 요구하지 않는다.
- AS_GUBUN: 1 교환 / 2 환불 / 3 AS. AS_STATE: 1 신청 / 2 처리중 / 3 종결. AS_CLOSE_KIND로 완료/취소/거절을 구분한다. 클레임 진행 때문에 주문 대표 상태를96/97/99로 덮지 않는다. 과거 자료의 해당 상태는 별도 대조 대상이다.
- 신청은 주문 상태2/3/4/5에서 가능하고, 완료 처리는4/5에서 가능하다. 신청 가능량은 원수량−완료 교환/환불−진행 예약이다. AS 완료는 보유 수량을 소비하지 않는다.
- select_detail_no는 상세번호의 콤마 목록이다. `request_qty_<상세번호>`를 우선 사용하고 없으면 공통 `request_qty`를 사용한다. 둘 다 없으면 구형 전량 신청으로 처리한다. 이미 점유한 수량이 있어 전량이 불가능하면 거부하며 가능한 수량으로 몰래 줄이지 않는다.
- process_qty는 이번 처리 수량이다. 없으면 구형 잔여 전량 처리다. 나누어 처리하려면 각 요청에 다른 process_key를 보내고, 화면에서 읽은 AS_PROCESSED_QTY를 expected_processed로 보낸다.
- 같은 process_key와 같은 입력의 재전송은 중복 반영하지 않는다. 같은 키에 수량/옵션/검수량/사유/기대누적이 다르면 충돌이다. 키가 없는 구형 완료는 고정 legacy 키로 재처리를 억제하므로 반복 호출로 분할 처리하지 않는다.
- 부분 처리 후 취소·거절은 남은 예약만 해제한다. 완료 이력·환불액·재고를 자동 원복하는 기능은 아니다.

환불 요청 예시(동일 요청 재전송 시 키·입력 유지):

```text
POST <admin-context>/cashback_ok.do
as_no=31&process_qty=1&expected_processed=0&process_key=<이번-처리-고유값>&resell_qty=0&reason=<사유>
```

클레임 기능 충돌은409, 처리 실패는500과 HTML 메시지를 반환한다. 주문 처리는 잘못된 입력400 / 주문 없음404 / 상태 충돌409 / 실패500이다. HTML processing-message 또는 processingMessage를 표시하며, HTTP200만으로 업무 변경 성공을 단정하지 않는다. 목록 재조회가 실패하면 반영 여부를 확인하라는 메시지를 표시한다. 사용자가 다시 실행하기 전에 최신 상태/이력을 조회하게 한다.

## 금액·포인트·재고

| 값 | 의미 |
|---|---|
| ORDER_DETAIL_PRICE | 판매단가×수량인 **행 합계**. 다시 수량을 곱하지 않음 |
| COUPON_DISCOUNT | 해당 행의 쿠폰 할인 합계 |
| ORDER_DISCOUNT_APPLY | 행 합계−해당 행 쿠폰 할인 |
| ORDER_TOTAL_ORDER_PRICE | 원행 가격 합계 |
| ORDER_TOTAL_PAY_PRICE | 할인 후 행 합계−주문 사용포인트+배송비 |
| ORDER_USE_POINT / ORDER_SAVE_POINT / ORDER_FEE | 주문 단위 값 |
| CLAIM_AWARD_STATE | UNKNOWN 과거 미확인 / PENDING 아직 적립 안 됨 / AWARDED 실제 적립 |
| resell_qty | 이번 회수품 중 관리자가 검수한 판매 가능 입고 수량. 기본0, 이번 처리량 이하 |
| new_goods_att_no | 교환 출고 옵션. 같은 상품 옵션만 허용, 부족 재고는 실패 |

부분 처리 금액은 최초 스냅샷의 누적 비례 내림 차이로 계산하여 마지막 수량에 잔액까지 배분한다. 사용포인트 복원과 현금성 환불액을 중복 합산하지 않는다. AWARDED 적립만 실제 회수한다. UNKNOWN의 양수 적립 조정은 과거 원장 확인이 필요하다. 교환 출고 상세는 부모번호와 배분 예산을 승계하고 새 매출·적립을 만들지 않는다.

쿠폰 재발급 없음·최초 배송비 환불 없음·옵션 차액 없음·사용한 적립포인트의 음수 부채 허용은 현재 실습 구현의 가정이다. **신규 결제에서 쿠폰/적립 소수가 발생할 때의 반올림 기준도 아직 확정하지 않았다.** 고객 담당자와 정책이 다르면 금액 로직을 한쪽으로 덮지 말고 먼저 기준을 맞춘다.

## Java 공통 서비스 호출 호환성

```java
orderService.insertOrder(commandMap, request);
// 기존 고객 Controller가 아래 호출을 유지해도 같은 CommandMap의 구매액은 재합산하지 않는다.
orderService.updateMember(commandMap, request);
Map<String, Object> result = orderService.selectOrder(commandMap, request);
```

insertOrder는 주문·상세·재고·포인트·회원 누적액을 한 트랜잭션에서 변경하고, 생성한 ORDER_NO를 같은 CommandMap에 돌려준다. selectOrder는 그 번호를 사용한다. updateMember는 서버가 만든 완료 표식이 같은 주문/회원에 존재하면 추가 합산하지 않는다. 새 주문 생성 때 표식을 지우므로 같은 Map으로 다음 주문을 만들어도 정상 합산한다. 표식은 요청 메모리 안에서만 사용하며 독립 요청 사이의 결제 멱등성을 보장하는 기능은 아니다. 새 CommandMap으로 분리 호출하거나 회원번호/주문번호를 교체하는 코드가 있다면 통합 시 확인한다.

## DB 및 전달 범위

- 공통 변경은 양쪽 WAR에 함께 들어간다. ADMIN_ACCOUNT 및 부분 클레임 확장 SQL이 필요한 버전이다. 기존 스키마에 신규 SQL을 이미 적용했다고 가정하지 않는다.
- 계정 생성 SQL의 `001-create-admin-account.sql`과 `01-create.sql`은 대안이며 둘 다 실행하지 않는다. seed도 자동/수동 중 하나를 선택한다. 클레임 확장→과거 자료 대조→양쪽 WAR 교체 순서를 따른다.
- 상세 적용/복구 절차와 검증 한계는 [통합 준비 보고서](customer-admin-integration.md), 시나리오별 증거는 [검증 CSV](customer-admin-integration-verification.csv)에 있다.
- 전달받은 코드에서는 URL/HTTP·필드 대소문자·HTML/JSON·세션 키·상태 의미·행합계/단가·서비스 호출 순서·매퍼 namespace·SQL 타입/기본값을 먼저 대조한다. 미확인 과거 금액·처리자를 추정하여 채우지 않는다.
- 현재 고객 AS 목록의 고정 회원번호, 평문 비교, 기존 `${...}` SQL, 기존 진단 경로는 실습 계약으로 남아 있다. 이 문서를 보안 개선 지시로 해석하지 않는다.
