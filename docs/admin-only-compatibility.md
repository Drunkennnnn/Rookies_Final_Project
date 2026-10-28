# 관리자 담당 범위의 고객 코드 호환성

2026-10-28 (Asia/Seoul). 기준 커밋 `2bc5395`, 브랜치 `fix/customer-admin-integration`.

고객 담당자의 최신 브랜치·커밋은 아직 확인되지 않았다. 이번 작업은 관리자 코드의 조회 의존성만 보완하며 고객 Controller·JSP·Service·DAO·매퍼·공유 클레임 계산 코드를 변경하지 않는다. 이전 고객 변경 11개 파일은 `c347830`으로 복원된 상태를 유지한다.

## 관리자 변경

- 주문이 없으면 주문 상세·클레임 추가 조회를 수행하지 않는다.
- 기본 주문·상품 상세는 조회되었으나 클레임 저장소 조회가 실패하면 기본 정보는 표시하고, 클레임 수량·이력은 확인 불가로 명시한다. 조회 실패를 이력 없음 또는 미처리 0개로 표시하지 않는다.
- 교환 처리 폼만 교환 출고 옵션을 조회한다. 환불·AS 미리보기는 옵션 조회에 의존하지 않는다.
- 교환 상품 식별값이 없으면 NullPointerException 대신 정보 확인 메시지를 표시한다.
- 이력·미리보기 조회 실패 시 처리 폼과 식별자를 생성하지 않는다. 조회 중 데이터 쓰기는 없다. 처리 요청의 실제 검증·트랜잭션은 기존 서비스가 유지한다.
- 모든 DataAccessException을 전역 처리하는 예외 핸들러를 추가하지 않았다. 이번 관리자 상세의 선택적 클레임 조회와 처리 미리보기의 의존성 실패만 구분한다. 기본 스키마·관리자 목록 SQL 오류가 모두 해결되었다는 의미가 아니다.

## 유지하는 진단 동작

관리자 URL·HTTP 메서드·접근 조건·세션·SQL 치환·업로드·비밀번호 저장·외부 URL 요청·명령 실행 코드는 변경하지 않는다. 인증 필터·CSRF 방어·SQL 바인딩 개선도 추가하지 않는다. 소스 보존 검증만 수행하며 위험 기능은 실행하지 않는다.

## 고객 담당자와 맞출 계약

| 항목 | 관리자 전제 | 차이가 있으면 할 일 |
|---|---|---|
| 주문 연결 | ORDER_LIST.ORDER_NO와 ORDER_DETAIL.ORDER_NO가 같은 주문을 가리킴 | 고객 주문 생성 담당자에게 전달. 관리자에서 MAX 번호로 추정하거나 데이터 자동 보정하지 않음 |
| 금액 | ORDER_DETAIL_PRICE·ORDER_DISCOUNT_APPLY는 행 합계, 원 단위 정수 | 단가·소수 처리 규칙을 합의. 임의 곱셈·절사 또는 환불 예산 확대 금지 |
| 포인트 | 사용·적립액과 CLAIM_AWARD_STATE가 실제 원장과 일치 | UNKNOWN을 임의 AWARDED로 전환하지 않음. 확인 전 금액 처리 중단 |
| 신청 | AS_GUBUN 1/2/3, AS_STATE 1/2/3, 동일 주문의 상세번호 | 고객 최신 코드가 다르면 관리자 경계의 명시적 변환을 설계하고 검증 |
| 기존 수량 | AS_REQUEST_QTY NULL은 원주문 상세 전량, AS_PROCESSED_QTY 기본0 | 실제 완료 이력과 대조. 신청 수량을 추정해 축소하거나 과거 완료 내역 생성 금지 |
| DB 확장 | 관리자 계정·클레임 SQL의 테이블·컬럼·시퀀스 적용 | 별도 승인된 환경에서 사전 점검·적용. 조회 메시지가 DDL 적용을 대체하지 않음 |
| 상태 경쟁 | 주문 상태 변경 시 현재 DB 상태와 대조 | 취소·수령·부분 처리 경합을 실제 Oracle에서 추가 검증 |

고객 코드 내부의 오류는 관리자만 수정해서 해결할 수 없는 경우가 있다. 그 경우 실패 원인을 문서화하고 고객 담당자에게 필요한 변경을 전달한다. 성공으로 위장하거나 실제 환불·재고 효과를 임의로 보정하지 않는다.

## 재현과 범위 확인

```powershell
python scripts/Verify-AdminScope.py --baseline 2bc5395
python scripts/Verify-CustomerAdminIntegration.py --java-home .local/tooling/jdk8/jdk8u504-b01 --maven .local/tooling/apache-maven-3.9.9/bin/mvn.cmd --output .local/admin-only-compatibility-20261028
python scripts/Verify-AdminUi.py --build-root .local/admin-only-compatibility-20261028/source --java-home .local/tooling/jdk8/jdk8u504-b01 --tomcat-home .local/tooling/tomcat9/apache-tomcat-9.0.62 --http-only --output .local/admin-only-compatibility-http-20261028
```

출력 경로는 실행마다 새로 지정한다. 범위 검사기는 Git 기준의 고객·공유 구현 파일이 그대로인지 확인한다. Git에서 제외한 개인 설정은 검사 대상이 아니다.

기존 고객 DAO의 `shop.deleteGoodsLike` 참조와 비활성 login 매퍼 참조 3개는 여전히 미연결이다. 통합 검사기는 이 지점에서 실패하도록 유지한다. 관리자 범위 검사·빌드·JUnit·URL 매핑·WAR 결과와 전체 검사 종료 실패를 구분해야 한다.

## 검증 결과

| 검증 | 이번 결과 |
|---|---|
| 고객 범위 보존 | 기준 `2bc5395`의 고객·공유 파일 518개와 동일 |
| 격리 Maven 빌드 | common/shared-web/web/admin 성공 |
| JUnit | 기존 45개 + 관리자 조회 호환성 10개 = 55개 통과 |
| 실제 HandlerMapping 등록 | 고객103 / 관리자140 매핑 통과. 서비스·DB 미기동 |
| WAR 검사 | 양쪽 역할별 클래스·화면·리소스 포함 검사 통과 |
| HTTP/JSP | 로컬 Tomcat·실제 관리자 Controller·JSP·서비스 대역으로 14개 통과. 브라우저 실행 안 함 |
| 통합 스크립트 전체 종료 | 고객 DAO의 기존 shop.deleteGoodsLike 및 기존 비활성 login 매퍼 3개 미연결 때문에 실패. 전체 성공으로 보고하지 않음 |
| 진단 동작 보존 | 고객·공유 소스 범위 보존, 기존 관리자 URL·HTTP 메서드·SQL·인증 코드 변경 없음. 위험 기능 미실행 |

실제 고객 최신 코드 병합, Oracle 연결·DDL·업무 데이터 쓰기, AWS 변경, 실제 PG·메일·OAuth·외부 URL·명령 실행은 수행하지 않았다. 대역 테스트의 트랜잭션·조회 결과를 실제 Oracle 검증으로 간주하지 않는다. 고객 최신 코드를 확보하면 명시적 연동 계약과 실제 양쪽 흐름을 다시 검증해야 하며, 임의의 미래 고객 코드와 무오류를 보장하지 않는다.
