# 관리자 메뉴 오류 수정

이 문서는 코드 수정 당시의 기록이다. 이후 승인된 DB 정리·확장과 로컬 서버 반영 결과는 [후속 적용 기록](admin-local-db-rollout-20261029.md)에 있다.

2026-10-29 (Asia/Seoul), `fix/customer-admin-integration`의 후속 수정.

## 확인한 원인과 변경

| 증상 | 원인 | 변경 |
|---|---|---|
| 쇼핑몰로 이동하면 Burp 오류 | 관리자 web.xml 기본 webBaseUrl이 Burp 리스너인 8080을 가리킴 | 실제 쇼핑몰 18080으로 기본값 수정. Tomcat Context의 webBaseUrl 재정의는 계속 지원 |
| 교환/환불/AS에서 ORA-00904 AS_CLOSE_KIND | 연결 DB에 부분 처리 확장이 미적용됨 | 관리자 DAO에서 선행 객체 존재를 확인하고 미적용이면 기존 컬럼으로 신청 목록 조회. 화면에 미확인 수량·이력과 처리 불가 사유를 표시 |
| 상품목록/수정 클릭 시 이동하지 않음 | 관리자 사이드바의 href가 빈 문자열 | 관리자 전용 GET /adminGoodsList.do와 검색·20개 단위 목록·수정 링크 연결. 숨김 상품도 조회 |

상품 수정폼 조회는 관리자 전용 읽기 SQL을 사용한다. 기존 고객 GoodsService.selectGoodsDetail은 조회수를 증가시키므로 관리자 편집 화면에서 호출하지 않는다. 기존 수정 저장 경로 `/shop/goodsModify.do`, 파라미터 `IDX`와 상품 필드는 유지한다. 고객 Controller·JSP·Service·DAO·매퍼는 변경하지 않았다. 공유 경로의 `WEB-INF/tiles/adminSide.jsp`는 관리자 메뉴이므로 관리자 범위 검사기의 허용 범위에 해당 파일만 추가했다.

기존 SQL 치환, 관리자 인증·접근 조건, 세션, 외부 요청·명령 실행 등 진단 동작은 수정하지 않는다. AS 목록의 기존 상태 파라미터와 현대 스키마용 조회 SQL도 유지한다. DB 접속 실패나 다른 SQL 오류를 정상 목록으로 위장하지 않는다.

## 실제 DB와 남은 적용

실제 연결 DB를 `SET TRANSACTION READ ONLY`로 점검했다. 5개 확장 컬럼, CLAIM_LINE_SNAPSHOT/CLAIM_HISTORY, CLAIM_HISTORY_SEQ가 모두 없어 조회 선행조건은 0/8이다. AS_LIST는 0건이고 GOODS는 5건이었다. 상품 목록·검색·수정 정보 조회와 구형 AS 목록 SQL은 실제 Oracle에서 통과했다. AS 요청 데이터가 없는 실제 DB에서 기존 신청의 표시·처리를 검증했다고 주장하지 않는다.

DB 확장 전에는 목록만 조회할 수 있다. 수량을 0이나 원주문 수량으로 추정하거나 완료 이력을 생성하지 않으며 처리 버튼도 표시하지 않는다. 8개 선행 객체가 존재한다는 검사는 전체 스키마·권한·과거 원장 정합성을 보증하지 않는다.

완전한 처리 복구에는 아래 적용이 남아 있다. 이번 작업에서는 실제 DB DDL/DML과 실행 중인 서버의 배포·재시작을 하지 않았다.

1. `sql/partial-claims/000-preflight.sql`로 확장 컬럼·객체·제약 이름 충돌과 과거 상태를 확인한다. 일부만 적용된 DB에는 기존 확장 SQL 전체를 재실행하지 않는다.
2. 쓰기를 중단하고 AS_LIST/ORDER_LIST/ORDER_DETAIL/GOODS_ATTRIBUTE/POINT/MEMBER의 일관 백업을 확보한다.
3. 검토한 `sql/partial-claims/001-expand.sql`을 적용한다. 컬럼 5개, 테이블 2개, 시퀀스 1개와 제약·인덱스가 추가된다. Oracle DDL은 암묵 커밋하므로 적용 전에 명시적 확인이 필요하다.
4. 기존 주문의 적립 상태 UNKNOWN을 실제 POINT 원장과 대조한다. 적립 여부나 과거 처리 이력을 자동 확정하지 않는다. `002-review-legacy.sql` 및 `docs/admin-partial-claims.md`의 이전 계약을 따른다.
5. 고객 담당자와 공통 DB 확장 계약을 공유하고 새 common을 포함한 WAR를 같은 스키마에 맞춘다. 로컬 관리자에 수정 빌드를 반영하고 실제 DB의 신규 실습 주문에서 교환·환불·AS를 검증한다.

임시 접속: 현재 실행 중인 쇼핑몰은 `http://127.0.0.1:18080/main.do`, 관리자는 `http://localhost:18081/`이다. 다른 환경에서는 Tomcat Context의 `webBaseUrl`을 실제 쇼핑몰 주소로 설정한다. 포트 변경을 위해 Burp의 invisible proxy 설정을 켤 필요는 없다.

## 검증

- 격리 Maven 빌드 성공, JUnit 63개 통과. 신설 회귀 검사 8개는 누락·부분·완전 스키마 분기, 메타데이터 조회 실패 전파, 빈 AS 목록의 경고, 상품 목록 페이지와 읽기 전용 수정폼을 검증한다.
- 실제 Spring URL 매핑 등록: 고객 103 / 관리자 141. WAR 클래스·리소스·배포 계약 검사 통과.
- 고객·공유 구현 보존 검사: 기준 `6c9be03` 대비 보호 대상 517개 파일 동일. 관리자 사이드바는 명시적으로 별도 관리한다.
- 실제 Oracle 읽기 전용 검사: 구형 AS 조회, 상품 5개 목록, 수정 정보, 검색 필터 통과. DDL/DML 미실행.
- 실제 Controller·JSP와 서비스 대역을 사용한 Chrome HTTP/브라우저 31개 검사 통과. 사이드바 클릭 → 상품 목록 → 수정폼 이동, 쇼핑몰 링크 주소, DB 미확장 안내와 처리 버튼 미표시를 확인했다. 테스트 페이지의 미처리 JavaScript 예외는 0개다. 실제 Oracle 업무 처리 테스트와는 구분한다.
- 전체 통합 검사 스크립트는 기존 고객 DAO의 `shop.deleteGoodsLike` 및 비활성 login 매퍼 3개 참조 검사에서 실패한다. 해당 고객 오류를 수정하거나 성공으로 처리하지 않았다. 위 빌드·JUnit·매핑·WAR 검사는 그 전에 각각 성공했다.

검증 산출물은 `.local/browser-errors-20261029-build/`, `.local/browser-errors-20261029-ui-browser/`에 둔다. 초기 제한 환경의 Chrome 실행은 GPU 프로세스 종료로 실패했으며, 동일한 로컬 대역 검사를 실행 권한 조정 후 완료했다. 개인 설정·인증 정보·실행 산출물은 커밋하지 않는다.
