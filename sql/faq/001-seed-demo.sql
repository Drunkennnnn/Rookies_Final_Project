-- FAQ 검색 실습용 예시 데이터 3건. 수동 실행용이며 자동 실행하지 않습니다.
-- 배송 기간과 교환/쿠폰 안내는 예시 정책입니다.
-- 재실행하면 같은 내용의 FAQ가 추가됩니다.
WHENEVER SQLERROR EXIT FAILURE ROLLBACK
SET DEFINE OFF

INSERT INTO NOTICE (
    NOTICE_NO, NOTICE_GUBUN, NOTICE_TITLE,
    NOTICE_CONTENT, NOTICE_DATE, MEMBER_NO
) VALUES (
    NOTICE_NO_SEQ.NEXTVAL,
    '1',
    '배송은 얼마나 걸리나요?',
    '<p>상품은 결제 완료 후 영업일 기준 1~3일 이내에 출고됩니다.</p><p>주문량과 배송 지역에 따라 도착 일정이 달라질 수 있으며, 마이페이지의 주문/배송 내역에서 진행 상태를 확인할 수 있습니다.</p>',
    SYSDATE,
    NULL
);

INSERT INTO NOTICE (
    NOTICE_NO, NOTICE_GUBUN, NOTICE_TITLE,
    NOTICE_CONTENT, NOTICE_DATE, MEMBER_NO
) VALUES (
    NOTICE_NO_SEQ.NEXTVAL,
    '1',
    '상품 교환 및 반품은 어떻게 신청하나요?',
    '<p>마이페이지에서 해당 주문을 확인한 후 교환 또는 반품을 신청해 주세요.</p><p>신청 시 사유를 함께 작성해 주시면 담당자가 확인 후 안내해 드립니다. 상품의 사용 여부와 상태에 따라 처리가 제한될 수 있습니다.</p>',
    SYSDATE,
    NULL
);

INSERT INTO NOTICE (
    NOTICE_NO, NOTICE_GUBUN, NOTICE_TITLE,
    NOTICE_CONTENT, NOTICE_DATE, MEMBER_NO
) VALUES (
    NOTICE_NO_SEQ.NEXTVAL,
    '1',
    '할인 쿠폰은 어디에서 사용하나요?',
    '<p>보유한 쿠폰은 마이페이지의 할인쿠폰 메뉴에서 확인할 수 있습니다.</p><p>주문서에서 사용 가능한 쿠폰을 선택하면 할인 금액이 적용됩니다. 쿠폰마다 사용 기간과 최소 주문 금액이 다를 수 있으니 조건을 확인해 주세요.</p>',
    SYSDATE,
    NULL
);

COMMIT;
