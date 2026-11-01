# 고객·관리자 연동 점검 및 통합 준비

> 2026-10-28 담당 범위 정정: `9735f9f`의 고객 화면·주문 생성/취소·상품 DAO 변경은 관리자 담당 범위를 벗어나므로 `c347830` 상태로 복원한다. 관련 연동 테스트 11개도 함께 제거한다. 관리자 Controller와 관리자 JSP 변경은 유지한다. 아래 구현·검증 기록은 복원 전의 이력이며 현재 고객 코드에 해당 수정이 적용되어 있다는 의미가 아니다. 고객 관련 개선 사항은 별도 담당자에게 전달할 제안으로만 관리한다.

담당 범위 복원 후 `.local/admin-scope-restoration-20261028/`에서 빌드, 기존 JUnit 45개, 고객·관리자 매핑 등록, WAR 검사가 통과했다. 이후 매퍼 스캔은 기존 고객 DAO의 `shop.deleteGoodsLike` 미연결 참조 때문에 실패했다(기존 비활성 login 참조 3개도 함께 보고). 고객 영역이므로 재수정하거나 성공으로 숨기지 않았다. 제거한 11개 테스트는 되돌린 고객 기능에 종속된 테스트이며 기존 관리자·클레임 테스트는 유지했다. 복원한 파일에는 기준 커밋에 있던 행 끝 공백도 보존했다. 실제 Oracle·AWS 검증은 수행하지 않았다.

2026-10-28, Asia/Seoul. **고객 담당자의 코드는 나중에 전달받아 통합하며, 지금은 기존 계약을 유지하는 관리자 선행 개발을 진행한다.** 이번 범위는 현재 코드의 연동 오류 수정·화면 검증·계약 정리다. 별도 고객 코드 확보를 개발의 선행조건으로 두지 않는다. 기존 취약점 진단 동작은 유지했고 실제 DB·AWS는 변경하지 않았다.

## 코드 기준과 작업 보존

| 기준 | 저장소·참조·커밋 | 확인 결과 |
|---|---|---|
| 저장소 | `https://github.com/Drunkennnnn/Rookies_Final_Project.git` | `git fetch origin` 성공. 이 작업에서 원격 참조 갱신 확인 |
| develop | `origin/develop`, `94bd8ab` | 기존 관리자 분리 및 게시판 UI가 병합된 공통 기준 |
| 원격 관리자 분리 | `origin/feat/admin-server-separation`, `618b744` | develop에 포함 |
| 원격 게시판 UI | `origin/feature/board-ui`, `51b592a` | develop에 포함. 고객 최신 전달본으로 지정할 근거 없음 |
| 원격 main | `origin/main`, `ef9bf6c` | 고객 최신 전달본으로 간주하지 않음 |
| 현재 관리자 기준 | `feat/admin-auth-order-claims`, `c347830` | 인증·주문·부분 클레임 및 문서가 커밋된 시작점 |
| 통합 준비 브랜치 | `feat/customer-admin-integration` | develop의 후손인 `c347830`에서 분기. 이번 후속 요청에 따라 기능별 로컬 커밋 |
| 고객 최신 기준 | 미확인 | 사용자에게 위치를 요청했으나 알 수 없다는 답변. 임의 선택/병합하지 않음 |

시작 시 작업 트리는 깨끗했다. 공통 조상은 `origin/develop`과 관리자 기준 사이에서 `94bd8ab`이며 관리자 변경은 그 이후 5개 커밋이다. 원격 기능 브랜치의 공통 조상/변경 목록은 최신 고객 전달본이 확인된 후 다시 비교한다. 현재 원격 develop 대비 관리자 변경의 비교는 가능하지만 이를 고객 최신 코드와의 양방향 비교로 표시하지 않는다. 이번에 merge 충돌은 발생하지 않았다.

루트 AGENTS.md를 읽었다. 첫 준비 단계는 첨부 프롬프트에 따라 미커밋으로 남겼고, 이후 사용자가 호환성·화면 검증·기능별 커밋 진행을 요청하여 로컬 커밋까지 수행한다. 푸시·병합·실제 배포는 하지 않는다. 기존 사용자 커밋, 개인 설정, 실행 중인 target, 다른 로컬 검증 디렉터리는 보존했다. 최초 준비 빌드는 `.local/customer-admin-integration-release2-20261028/source`, 최종 후속 빌드는 `.local/admin-contract-ui-build-20261028/source`이며 복사본과 로그는 Git에서 제외한다.

## 확인하여 수정한 연동 오류

| 파일 | 문제와 수정 근거 |
|---|---|
| `common/.../order/OrderServiceImpl.java`, `shared-web/.../order/OrderController.java` | 주문 저장과 회원 구매액 갱신을 하나로 묶어 중간 실패를 롤백한다. 현재 Controller의 두 번째 갱신 호출은 제거했으며, 구형 고객 Controller가 같은 CommandMap으로 `insertOrder → updateMember`를 호출해도 서버가 만든 요청 내부 완료 표식으로 재합산하지 않는다. 새 주문·다른 주문의 갱신은 계속 수행한다. 독립 요청 간 결제 멱등성이나 권한 검사 기능은 추가하지 않았다. |
| `common/.../order/OrderDao.java`, `mapper/order/Order_SQL.xml` | 한 요청에서 생성한 ORDER_NO를 단일/복수 상세에 전달하고 완료 조회에도 사용한다. 회원의 MAX(ORDER_NO)를 재조회해 다른 동시 주문을 표시할 가능성을 제거했다. 기존 URL·응답 Map 키는 유지한다. |
| `views/order/orderWrite.jsp` | 저장 등급 `NORMAL`과 화면의 `NOMAL` 오타 불일치로 일반 회원에게 10%가 적용되던 분기를 기존 3%로 연결했다. 쿠폰 배열의 음수 인덱스를 선택 option의 쿠폰/보유쿠폰 식별값으로 교체하고 기존 hidden input의 이름을 보존하여 select 밖으로 옮겼다. 쿠폰 미사용/미보유도 처리한다. 배송비는 고정 3000 대신 기존 ORDER_FEE 필드를 읽는다. 새 할인·적립률·소수점 반올림 정책은 도입하지 않았다. |
| `MyOrderServiceImpl.java`, `MyOrderDao.java`, `mapper/my/my_SQL.xml` | 전체 취소 시 주문 생성이 더했던 원행 가격 합계만큼 회원 누적 구매액을 차감하고 기존 등급 기준으로 계산한다. 부족한 누적액은 임의 보정하지 않고 전체 롤백한다. PENDING 포인트는 회수하지 않고 AWARDED만 회수한다. UNKNOWN의 양수 예정 적립은 실제 원장 검토가 필요하므로 중단한다. 취소 CAS 안에서 기존 사용포인트 복원·재고 복구와 함께 수행한다. |
| `common/.../goods/GoodsDao.java` | 존재하지 않는 `shop.deleteGoodsLike` 참조를 기존 매퍼의 `goods.deleteGoodsLike`로 연결했다. SQL·인증/소유권 조건은 바꾸지 않았다. |
| `views/my/myOrderList.jsp`, `views/my/my_detail.jsp` | 정의되지 않은 송장확인 함수 대신 기존 고객 상세 URL로 연결하고, 공통 조회 SQL이 이미 반환하는 배송 상태·송장을 표시한다. 수취확인 HTML 응답을 AJAX에서 무조건 성공 처리하던 부분은 일반 폼 제출로 바꾸어 서버의 실제 처리 메시지를 표시한다. 고객 상세의 목록 이동 목적지도 고객 주문 목록으로 맞췄다. |
| 관리자 UI와 테스트 도구 | 기존 거절 처리 URL을 요청거절 버튼에 연결하고 검수 입고량 max, 상세 우편번호 오타, 처리 후 목록 재조회 실패 메시지를 보완했다. 계약 테스트11개와 격리 빌드/매핑/WAR/매퍼/진단 보존 검사, 실제 Controller/JSP를 사용하는 Tomcat·브라우저 가상 데이터 검증 도구를 추가했다. |

이 수정은 현재 공통 코드의 기능 정합성 보완이다. 미확보 고객 코드의 구현 의도를 대신 정의하지 않는다.

## 실제 구현의 연동 계약

| 기능 | 고객 요청 | 관리자 처리 | DB 입력·상태 | 고객 조회 결과 | 호환 여부 |
|---|---|---|---|---|---|
| 고객 인증 | `/loginAction.do` POST, `/logout.do` POST JSON | 같은 admin WAR에도 공통 Controller 포함 | MEMBER 평문 비교, SESSION_ID/NO/NAME; 로그아웃 전체 invalidate | 기존 JSON URL 등 유지 | 정적 보존. 실제 로그인·OAuth·메일 미실행 |
| 관리자 인증 | 고객 URL과 독립 | GET `/adminLoginForm.do`, POST `/adminLoginAction.do`, `/adminLogout.do` | ADMIN_ACCOUNT, ADMIN_SESSION_NO/ID/NAME/ROLE | 관리자 로그인/로그아웃은 고객 세 키 보존 | 기존 대역 테스트 7개. 고객 로그아웃은 같은 context의 관리자 키도 제거 |
| 주문 생성 | `/order/orderPay.do`, 세션 SESSION_NO→MEMBER_NO | 고객 공통 서비스 사용 | ORDER_LIST 상태0, ORDER_DETAIL 상태0, 사용·즉시 적립 원장, AWARDED, 회원 누적액 | 같은 요청의 ORDER_NO로 완료 표시 | 단일/복수행·실패 롤백 대역 검증. Oracle 미실행 |
| 주문 목록·상세 | `/myOrderList.do`, `/my_detail.do?order_no` | `/order_admin_a.do?os`, `/order_detail.do` | 동일 ORDER_LIST/DETAIL | 고객/관리자 모두 같은 대표 상태·주문금액, 상세에는 공유 수량·이력 | SQL·JSP 정적 확인. 실제 DB 결과 미확인 |
| 확인·배송·송장 | 기존 고객 요청 불변 | POST `/order_admin_a.do`, order_no/order_state/express | 0→1→2→3→4→5, 이전 상태 CAS, 배송 전환에 송장 필요 | ORDER_EXPRESS를 고객 상세에서 표시 | 주문 테스트, 링크/템플릿 검토. 배송사 호출 없음 |
| 전체 취소·수령 | `/order_cancle.do`, `/order_ok.do`, mem_no/order_no | 배송 변경과 같은 주문행에서 충돌 | 취소0/1/2→98, 수령4→5. 활성 신청·완료 클레임이 있으면 전체 취소 거부 | HTML 목록과 processingMessage | 반복 요청·중간 실패 대역 테스트. UI 취소 버튼은0/1에만 노출하는 기존 계약 유지 |
| 교환·환불·AS 신청 | `/order_change.do`, select_detail_no/gubun/chfOrder_no/chfMember_no, request_qty_<상세번호> | `/as_ok.do` 확인, `/asChangeForm.do` 미리보기 | AS_GUBUN 1/2/3, AS_STATE 1→2. 누락 수량은 구형 전량, 임의 축소 없음 | 고객 신청폼·신청목록, 양쪽 상세의 claimLines | 기존 상태2/3/4/5 신청 테스트·계약 확인 |
| 부분 처리 | process_qty/process_key/expected_processed | `/asChange_ok.do`, `/cashback_ok.do`, `/coolAs_ok.do` | 완료2→3, 부분 처리 중2 유지. 요청/누적/잔여 보존 | 공유 claimHistory 및 수량 집계 | 서비스 대역 검증. Oracle 동시 연결 미검증 |
| 잔여 취소·거절 | claim_action=CANCEL, as_no | `/as_cancle.do`, claim_action=REJECT | AS_CLOSE_KIND로 구별, 미처리 예약만 해제 | 완료 이력·이미 반영한 금액은 유지 | 대역 검증. 고객 AS 목록의 고정 member_no=2 진단 동작 유지 |
| 환불·포인트 | 클라이언트 금액은 확정값으로 쓰지 않음 | 처리 시 스냅샷 배분 | 현금성 예산·사용포인트 복원·실제 적립 회수 각각 원장/헤더 반영 | 내부 금액 변경과 이력 표시 | 단위 테스트. 실제 PG 취소 없음 |
| 재고 | 선택한 상세/옵션 | resell_qty 검수입고, 교환 new_goods_att_no 출고 | 정렬 옵션 잠금, 부족 재고/타상품 거부, AS 판매재고 무변경 | 교환 출고 상세의 별도 수량 | 대역 검증. 실제 Oracle 잠금·교착 검증 필요 |
| 처리자·이력 | 고객 취소의 관리자 번호 없음 | ADMIN_SESSION_NO 사용, 없으면 NULL | CLAIM_HISTORY.ADMIN_NO, 원상세·출고상세·키·지문 | 양쪽 상세 공유 fragment | 과거 처리자/금액을 임의 생성하지 않음 |
| 검색·페이징 | 고객 주문/AS 목록은 현재 전체 목록 | 주문 os, AS as 필터; 회원 목록 별도 JSON 페이징 | 주문·AS는 SQL 페이지 범위/검색 계약 없음 | 전체 목록 및 상태 필터 | 기능 없음과 호환 오류를 구분. 새 검색/페이징 요구를 임의 도입하지 않음 |

### 수량·금액 정책과 남은 결정

- ORDER_DETAIL_PRICE와 ORDER_DISCOUNT_APPLY는 단가가 아니라 **행 합계**다. 전자는 판매단가×수량, 후자는 행합계−행 쿠폰 할인이다. ORDER_USE_POINT/SAVE_POINT/FEE는 주문 단위다.
- 부분 환불 예산은 기존 스냅샷의 원 단위 누적 비례 내림 차이로 분할하며 마지막 수량까지 처리하면 총액이 일치한다. 사용포인트는 할인 후 금액 가중치, 적립포인트는 원행 가격 가중치다. 교환은 배분 잔액을 출고 상세에 승계한다.
- 신청 가능량=원수량−완료 교환/환불−진행 예약. AS 완료는 보유 수량을 소비하지 않는다. 잔여 취소·거절은 이미 완료한 효과를 되돌리지 않는다.
- 기존 구현의 **쿠폰 재발급 없음·최초 배송비 환불 없음·옵션 차액 없음·검수 입고 기본0·사용한 적립포인트의 음수 부채 허용**은 이번에 새로 확정하지 않았다. 실습 업무 정책으로 확정할지 다음 통합 때 확인해야 한다.
- 주문 화면은 비율 계산에 소수가 생길 수 있지만 부분 환불 스냅샷은 정수 원 금액만 허용한다. 신규 결제의 쿠폰/적립 소수점 절사·반올림 기준은 문서/호출부만으로 확정되지 않았다. 원 단위 배분과 별개인 이 정책을 임의 도입하지 않았으며 해당 가격 데이터로 전체 흐름 통과를 주장하지 않는다.
- 과거 UNKNOWN 적립 주문, 누적 구매액이 맞지 않는 주문은 검토 대상이다. 자동 AWARDED 전환·0 보정·가짜 이력 생성은 하지 않는다.

## DB 변경 비교와 적용 순서

현재 저장소 SQL끼리는 계정 객체와 클레임 객체의 이름이 겹치지 않는다. 다만 **고객 최신 SQL과 대상 Oracle 스키마가 없으므로 실제 충돌 없음은 확정할 수 없다.** 새 `sql/integration/000-preflight.sql`은 타입/길이/문자 단위/정밀도/기본값/NULL/제약/시퀀스/동의어/트리거의 읽기 전용 조사용이며 실행하지 않았다.

| 변경 | 타입·기본값·의미 | 구버전 호환·주의 |
|---|---|---|
| ADMIN_ACCOUNT | ADMIN_NO NUMBER(10,0), LOGIN_ID VARCHAR2(50 CHAR), 비밀번호/이름100 CHAR, ADMIN_ROLE20 CHAR 기본ADMIN, ACTIVE_YN CHAR(1 CHAR) 기본Y, 생성DATE 기본SYSDATE, 최근로그인DATE NULL | MEMBER_GRADE를 권한으로 쓰지 않는다. 계정/시퀀스/제약/보이는 synonym 충돌 시 중단. LOGIN_ID·필수값/대소문자 규칙은 기존 SQL 유지 |
| AS_LIST 확장 | REQUEST_QTY NUMBER(10) NULL, PROCESSED_QTY NUMBER(10) 기본0 NOT NULL, CLOSE_KIND VARCHAR2(20) NULL, 수량 CHECK | 구형 INSERT 생략 가능. NULL 요청량은 런타임 전량 의미이며 기본0 누적은 과거 실제 처리의 증거가 아님 |
| ORDER_LIST 확장 | CLAIM_AWARD_STATE VARCHAR2(10) 기본UNKNOWN NOT NULL, UNKNOWN/PENDING/AWARDED CHECK | 신규 주문은 PENDING→원장 기록→AWARDED. 기존 주문은 원장 대조 필요 |
| ORDER_DETAIL 확장 | CLAIM_PARENT_DETAIL NUMBER NULL | 교환 출고 부모 참조. 원주문 행 가격을 새 매출로 중복 집계하지 않음 |
| CLAIM_LINE_SNAPSHOT | 상세 PK, 주문/원상세 번호 NUMBER, 수량 NUMBER(10), 금액/포인트 NUMBER(18), 생성DATE | 과거 미확인 금액 재구성 금지. 부분 환불 전 주문·행 합계 검증 |
| CLAIM_HISTORY | 번호/신청/주문/상세 NUMBER, 키VARCHAR2(120), 지문64, 동작20, 수량NUMBER(10), 금액NUMBER(18), 사유1000, 작업자NUMBER NULL, 날짜DATE | (AS_NO, PROCESS_KEY) UNIQUE. 실제 ADMIN_NO만 기록, 과거 값 NULL 유지. 신규 이력 FK를 임의 추가하지 않음 |
| 신규 시퀀스·인덱스 | ADMIN_ACCOUNT_NO_SEQ, CLAIM_HISTORY_SEQ, 상세/이력/스냅샷 조회 인덱스 | NEXTVAL은 검증 중 소비하지 않음. 계정 번호 최대값과 신규 PK 충돌 사전 대조 |

적용 절차는 다음과 같으며 이번에 실행하지 않았다.

1. 고객 코드/SQL 기준을 확보하고 위 사전 조사 결과를 두 SQL과 대조한다. 기본 테이블/시퀀스는 기존 스키마가 필요하며 이 저장소 확장 SQL이 쇼핑몰 전체 DB를 생성하는 것은 아니다.
2. 양쪽 서버의 업무 쓰기·배치 작업을 중단한다. 스키마와 MEMBER/POINT/ORDER_LIST/ORDER_DETAIL/AS_LIST/GOODS_ATTRIBUTE 및 업로드를 같은 시점으로 백업하고 이전 두 WAR·외부 설정·해시를 보관한다.
3. 계정 생성은 **`sql/admin-account/001-create-admin-account.sql` 또는 `01-create.sql` 중 하나만** 실행한다. 두 파일은 대안이다. seed도 자동 클라이언트의 `002-seed-admin-account.sql` 또는 수동 bind용 `02-seed.sql` 중 하나만 선택한다. 계정 값은 버전 파일/명령행에 넣지 않는다. 자동 seed는 성공 COMMIT을 포함하므로 다른 미커밋 작업이 없는 전용 세션을 사용한다.
4. `sql/partial-claims/001-expand.sql` 실행 후 `002-review-legacy.sql`의 후보를 실제 원장과 대조한다. 과거 종결·반품·96/97/99 주문·UNKNOWN 적립을 자동 이관하지 않는다. 확정된 자료만 별도 검토된 이전 절차로 처리한다.
5. 새 common/shared-web이 함께 들어간 **고객·관리자 WAR 두 개를 모두** 교체한다. 쓰기 중단 상태에서 어느 WAR를 먼저 복사해도 되지만 한쪽만 재개하지 않는다. 구형 관리자 처리와 신형 고객 신청의 혼용을 금지한다.
6. 승인된 격리 Oracle/Tomcat에서 아래22개 시나리오를 실제 연결로 확인한 뒤 쓰기를 재개한다.

Oracle DDL은 암묵적으로 커밋하므로 첫 오류에서 멈춰도 앞선 DDL은 남는다. 실패한 전체 스크립트를 무조건 재실행하지 말고 실제 생성 객체를 대조한다. 신규 데이터가 없을 때만 클레임 `099-rollback.sql`과 선택한 계정 복구 SQL의 가드를 확인해 스키마를 되돌린다. **신규 신청/스냅샷/이력이 생긴 후에는 스키마 제거 또는 옛 WAR 배포만으로 금액·재고·포인트가 복원되지 않는다.** 그 경우 쓰기를 계속 막고 일관 백업 전체 복원 또는 승인된 보정 작업과 양쪽 앱 버전 복구를 함께 계획한다. 새 이력의 ADMIN_NO는 계정 FK로 강제되지 않으므로 계정 복구 전 이력 참조도 수동 확인한다.

## 검증 환경·증거와 한계

실행 도구는 Temurin JDK8 `1.8.0_504-b01`, Maven3.9.9, Java source/target1.8, Spring4.0.4다. 오프라인 로컬 저장소를 사용한다. 로컬 준비된 Tomcat9.0.62는 javax.servlet 계열이며 이번 서버를 기동하지 않았다. Jakarta 전용 Tomcat10+ 호환을 주장하지 않는다. AWS JDK/Tomcat/Oracle 버전은 미확인이다. 기존 조사에 기록된 로컬 Oracle26ai Free `23.26.3.0.0`은 과거 관찰이며 이번 접속 증거가 아니다.

| 검사 | 이번 결과·범위 |
|---|---|
| 별도 Maven package | common/shared-web/web/admin 성공. `-DskipTests`이므로 아래 JUnit 실행과 구분 |
| 별도 JUnit | **56개 통과**: 인증7, 주문13, 클레임25, 새 연동계약11. 실제 Spring 트랜잭션 매니저+JDBC 대역 및 서비스 상태 대역 사용. 구형 두 호출의 재합산 방지와 다음 주문 정상 합산 포함 |
| checkout JavaScript | Java8 Nashorn에서 실제 함수와 document 대역 실행. 쿠폰 식별/미사용·등급·배송비·행합계 확인. 브라우저 DOM·이벤트·HTML 파싱 검증은 아님 |
| 실제 HandlerMapping | 고객103개/17컨트롤러, 관리자140개/23컨트롤러 등록 성공. 서비스 주입·Controller 업무·DB 호출 없이 매핑만 등록 |
| WAR 검사 | 합집합140/공통103/관리자전용37, 중복 애플리케이션 클래스 없음, 공유 JSP/자원 바이트 일치, web.xml/index 분리, 로그인 Controller/JSP 관리자 전용 |
| 매퍼 참조 | 실행 매퍼178개 statement, 리터럴 DAO 참조105개 검사. 잘못된 goods namespace 수정. **기존 미사용 참조3개** `login.logout/selectFindId2/selectFindPw2`는 매퍼 없음. 현재 URL Controller 호출이 없어 새 인증 SQL을 임의 생성하지 않았음. 검증기가 이3개만 명시적으로 보고하고 다른 누락은 실패 처리 |
| MyBatis·트랜잭션 | 기존 테스트의 실제 XML 로딩/동적 SQL 생성 및 동일 datasource 매니저 연결 검사. DB SQL 파싱/제약/잠금 실행 증거는 아님 |
| 진단 보존 | `c347830` 대비 고객 로그인/가입·업로드/외부 URL·관리자 명령 Controller·FileUtils 바이트 비교, 기존 실행 매퍼의 `${...}` 표현 순서 동일. 위험 기능 실행 안 함 |
| 입력 해시 | 최종 복사본의 소스/POM563개 SHA-256 대조. 검증 중 소스가 바뀌면 실패 |
| HTTP·브라우저 | **24개 통과**. 루프백 전용 Tomcat9·실제 Controller와 JSP·가상 서비스/DAO·Chrome headless 사용. 로그인 세션 공존, 주문400/404/409/500 HTML, 목록 재조회500, 유형별 처리폼, 송장·상세·목록 이동, 요청확인·미리보기·부분처리·거절 버튼 확인 |
| JSP 컴파일 | 초기 JspC 단독 실행은 실패했으나 후속 Tomcat 요청으로 로그인·대시보드·주문목록·주문상세·신청목록·처리폼 JSP와 include 파일 컴파일·렌더링 성공. 저장소 전체 JSP 검증은 아님 |
| Oracle·실제 업무/외부 연동 | 실행하지 않음. 가상 데이터는 테스트 JVM에만 생성되어 종료 시 소멸. 실제 업무 DB 생성·정리 없음. 애플리케이션 Spring root context와 실제 datasource는 기동하지 않음 |

22개 업무 시나리오의 방법·증거·미검증 범위는 [검증 결과 CSV](customer-admin-integration-verification.csv)에 기록했다. 인증·권한·평문 비밀번호·CSRF·고정 고객번호·비밀번호 조회·세션/쿠키·기존 SQL 치환·업로드·외부 URL·명령 실행 진단 동작을 보안 강화하지 않았다. 새 수량/금액 검사는 기능 정합성 검사다. 기존 코드 전체의 모든 취약 동작을 실행 검증한 것은 아니다.

재현 명령(새 output 경로 사용):

```powershell
python scripts/Verify-CustomerAdminIntegration.py --java-home .local/tooling/jdk8/jdk8u504-b01 --maven .local/tooling/apache-maven-3.9.9/bin/mvn.cmd --output .local/customer-admin-integration-release2-20261028
```

위 명령은 최초 준비 단계 재현 예시이며 새 output 경로가 필요하다. 최종 후속 결과는 `.local/admin-contract-ui-build-20261028/`의 build.log/tests.log/manifest.json/summary.json/매핑 TSV다. WAR는 그 아래 `source/web/target/web.war`, `source/admin/target/admin.war`에 있다. 기준은 c347830에 이번 기능 변경을 더한 복사본이며 c347830 자체의 산출물로 오인하면 안 된다. 복사본·로그·WAR는 기존 비공개 설정을 포함할 수 있어 Git/외부 산출물에 넣지 않는다.

화면 검증 재현 명령은 아래와 같다. Python `websockets`, 설치된 Chrome 또는 Edge, JDK8/Tomcat9가 필요하며 output은 기존 디렉터리를 덮어쓰지 않는다.

```powershell
python scripts/Verify-AdminUi.py --build-root .local/admin-contract-ui-build-20261028/source --java-home .local/tooling/jdk8/jdk8u504-b01 --tomcat-home .local/tooling/tomcat9/apache-tomcat-9.0.62 --browser "C:/Program Files/Google/Chrome/Application/chrome.exe" --output .local/admin-ui-contract-final-20261028
```

최종 화면 증거는 `.local/admin-ui-contract-final-20261028/summary.json`, tomcat.log, compile.log와 login/orders/detail/refund-preview/claim-result.png다. Chrome 하위 프로세스가 제한 실행에서 GPU 접근 거부로 종료되어 일반 로컬 실행으로 검증했다. 테스트 도구의 요청 함수 이름 충돌과 페이지 전환 대기도 수정한 뒤24개를 통과했다. 가상 데이터 도구는 scripts에만 있어 WAR에 포함되지 않는다. 브라우저의 외부 요청은 차단하고 jQuery CDN 응답만 저장소의 기존 jQuery3.2.1로 대체했다. 따라서 운영 CDN 버전·장애·네트워크, 전체 Tiles 레이아웃, 고객 전체 화면, 실제 DB 업무 동작은 이 결과로 입증하지 않는다. 고객 전달용 규격은 [연동 계약서](customer-admin-contract.md)에 따로 정리했다.

## AWS 다음 단계의 전제조건

- 실제 AWS 변경은 하지 않았다. EC2/Tomcat/Oracle 버전·주소·포트·도메인·context path·대상 스키마·DB 접근 방식·계정 운영 담당자가 필요하다.
- 현재 여러 공유 화면에 `/css`, `/js`, `/my_detail.do` 등 루트 경로가 남아 있다. 기존 `Start-LocalTomcat.ps1`은 별도 서버에 양쪽 ROOT context와 서로 다른 `WEBJSESSIONID/ADMINJSESSIONID`를 준비한다. 이를 AWS 확정 구성으로 간주하지 않는다. ROOT 배포를 선택할지, 비루트 context용 전체 화면 경로를 수정할지 실제 주소가 정해진 뒤 결정한다. 기본 WAR 이름대로 `/web`, `/admin`만 배포하여 모든 화면이 정상이라고 가정하면 안 된다.
- 같은 host는 포트가 달라도 쿠키를 공유할 수 있다. 서로 다른 cookie name/path/domain과 프록시 전달 경로, 고객 전체 invalidate/관리자 키만 제거하는 로그아웃 동작을 실제 두 주소에서 시험한다. 임의 쿠키 보안 정책 추가는 하지 않았다.
- admin web.xml의 webBaseUrl은 로컬 고객 주소다. 기존 외부 Tomcat Context Parameter override 방식으로 실제 고객 URL/context를 지정하고 공유 링크·redirect·정적 자원을 확인한다. 현재 추적된 비공개 설정을 새 파일로 복제하거나 문서에 값으로 노출하지 않았다. 실제 환경의 DB/메일 설정은 배포 담당자가 외부 주입·설치 위치를 확인해야 한다.
- `stu.upload.directory`의 절대 경로와 양쪽 `/file` 조회 매핑을 같은 지속 저장소로 연결한다. 기존 기본 `D:\sts4File\`을 EC2 경로로 가정하지 않는다. WAR 교체 디렉터리 밖에서 유지하고 백업·복구 시점 및 두 서버 접근 권한을 확인한다. 업로드/다운로드 진단은 실행하지 않았다.
- 승인된 격리 DB에서22개 시나리오, 실제 다중연결 경합·롤백, 과거 자료 이전, JSP/브라우저 렌더링, 두 WAR의 세션과 root/nonroot 경로를 먼저 검증한다. 준비된 테스트 계정/상품/주문/재고의 생성·정리 범위도 그 환경에서 승인받아 기록한다.
- 아직 남은 고객 코드 위치는 **저장소 URL+브랜치 또는 커밋 SHA/전달본 경로**다. 확보 시 기준을 고정하고 공통 조상부터 양쪽 diff를 비교하여 이번 변경과 통합한다. 그 전까지 이 산출물은 통합 준비 결과다.

## 2026-10-28 로컬 커밋 전 재검증

- 작업 브랜치: `fix/customer-admin-integration`. 기존 `feat/customer-admin-integration`의 `c347830`에서 후속 변경을 분리했다.
- `.local/precommit-integration-verified-20261028/`에서 격리 빌드, JUnit 56개, 양쪽 실제 HandlerMapping 등록, WAR 패키징 검사, 매퍼 참조 검사, 소스 해시 및 진단 동작 보존 검사가 통과했다. 기존 비활성 DAO의 미연결 매퍼 참조 3개는 검증기가 별도로 보고한다.
- 로컬 Tomcat과 서비스 대역을 사용한 HTTP/JSP 검사 14개가 통과했다. Chrome과 Edge 모두 이후 브라우저 CDP 연결이 끊겨 이번 브라우저 검증은 완료하지 못했다. 앞 절의 과거 24개 통과 기록과 이번 결과를 구분한다.
- 재검증 산출물은 `.local/precommit-admin-ui-20261028/`와 `.local/precommit-admin-ui-edge-20261028/`에 있다. 로컬 로그·WAR·브라우저 프로필·비밀 설정은 커밋하지 않는다.
- 실제 Oracle 연결·SQL 적용·AWS 변경·외부 서비스 호출은 수행하지 않았다.
