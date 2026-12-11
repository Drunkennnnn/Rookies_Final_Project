<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html><html lang="ko"><head><meta charset="UTF-8"><title>요청 처리 확인</title>
<link href="css/bootstrap.min.css" rel="stylesheet"></head><body><main class="container">
<h2>교환·환불·AS 처리 확인</h2><p><c:out value="${processingMessage}"/></p>
<c:forEach items="${as_change_form_a}" var="a">
<p>신청 ${a.AS_NO} / 주문 ${a.ORDER_NO} / 상세 ${a.ORDER_DETAIL_NO}</p>
<p>상품 <c:out value="${a.GOODS_NAME}"/> / 주문수량 ${a.ORDER_DETAIL_AMOUNT} / 신청 ${a.AS_REQUEST_QTY} (빈 값은 기존 전량 신청)
 / 기처리 ${a.AS_PROCESSED_QTY}</p>
<c:choose><c:when test="${a.AS_GUBUN == 1}"><c:set var="processUrl" value="/asChange_ok.do"/></c:when>
<c:when test="${a.AS_GUBUN == 2}"><c:set var="processUrl" value="/cashback_ok.do"/></c:when>
<c:otherwise><c:set var="processUrl" value="/coolAs_ok.do"/></c:otherwise></c:choose>
<form method="get" action="<c:url value='/asChangeForm.do'/>">
<input type="hidden" name="as_no" value="${a.AS_NO}">
<label>이번 처리 수량 <input type="number" min="1" step="1" name="process_qty" max="${claimPreview.REMAINING}" value="${claimPreview.QTY}"></label>
<button type="submit">수량별 예상액 조회</button></form>
<c:if test="${not empty claimPreview}">
<p>잔여 ${claimPreview.REMAINING} / 이번 처리 ${claimPreview.QTY} / 예상 내부 환불액 ${claimPreview.CASH_AMOUNT}원 /
사용 포인트 복원 ${claimPreview.USE_POINTS} / 적립 포인트 실제 회수 ${claimPreview.RECOVER_POINTS}
<c:if test="${claimPreview.AWARD_STATE == 'PENDING'}"> / 예정 적립액 감소 ${claimPreview.SAVE_POINTS}</c:if></p>
<form method="post" action="<c:url value='${processUrl}'/>">
<input type="hidden" name="as_no" value="${a.AS_NO}">
<input type="hidden" name="process_key" value="${processKey}">
<input type="hidden" name="expected_processed" value="${a.AS_PROCESSED_QTY}">
<input type="hidden" name="process_qty" value="${claimPreview.QTY}">
<c:if test="${a.AS_GUBUN != 3}"><label>회수·검수 후 재판매 가능 입고 수량 <input type="number" min="0" max="${claimPreview.QTY}" step="1" name="resell_qty" value="0"></label></c:if>
<c:if test="${a.AS_GUBUN == 1}"><label>교환 출고 옵션 <select name="new_goods_att_no" required>
<c:forEach items="${as_change_form_b}" var="o"><option value="${o.GOODS_ATT_NO}"><c:out value="${o.GOODS_ATT_COLOR}"/> / <c:out value="${o.GOODS_ATT_SIZE}"/> (재고 ${o.GOODS_ATT_AMOUNT})</option></c:forEach>
</select></label></c:if>
<label>처리 사유 <input type="text" name="reason" maxlength="250"></label>
<p>환불은 원주문 스냅샷의 수량별 금액·포인트로 서버에서 계산합니다. 배송비 환불·쿠폰 재발급·교환 차액 정산은 없습니다.
AS 재발송은 판매 재고를 차감하지 않습니다. 내부 환불 반영과 실제 결제 취소는 별도입니다.</p>
<button type="submit" onclick="return confirm('수량·옵션·검수 입고 수량을 확인했습니까?');">확인 후 처리</button>
</form></c:if></c:forEach>
<%@ include file="../claims/history.jspf" %>
<c:if test="${not empty as_change_form_a}">
    <c:set var="commentTargetType" value="AS"/>
    <c:set var="commentTargetNo" value="${as_change_form_a[0].AS_NO}"/>
    <%@ include file="comments.jspf" %>
</c:if>
<a href="<c:url value='/as_admin.do?as=2'/>">처리중 목록</a></main></body></html>
