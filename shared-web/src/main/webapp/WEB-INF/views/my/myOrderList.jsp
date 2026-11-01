<%@ page language="java" contentType="text/html; charset=UTF-8"
    pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>  
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>   
    
<!DOCTYPE html>
<html lang="ko">
<head>
<meta charset="utf-8">
<meta http-equiv="X-UA-Compatible" content="IE=edge">
<meta name="viewport" content="width=device-width, initial-scale=1">
<!-- 위 3개의 메타 태그는 *반드시* head 태그의 처음에 와야합니다; 어떤 다른 콘텐츠들은 반드시 이 태그들 *다음에* 와야 합니다 -->
<title>my주문상태</title>

<!-- 합쳐지고 최소화된 최신 CSS -->
<link rel="stylesheet" href="/css/bootstrap.min.css">
<!-- Custom styles for this template -->
<!-- Custom styles for this template -->
<script src="http://code.jquery.com/jquery-3.5.1.js"></script>
<!-- 부가적인 테마 -->
<link rel="stylesheet" href="/css/bootstrap-theme.min.css">

<!-- 합쳐지고 최소화된 최신 자바스크립트 -->
<script src="/js/bootstrap.min.js"></script>
<!-- jQuery -->
<script src="http://code.jquery.com/jquery-3.5.1.js"></script>

<script src="/js/common.js" charset="utf-8"></script>

 <script>
 $(document).ready(function(){
		/* alert('동작함'); */
	});
	
 function order_review(orderState, goodsNo) {
	    if (String(orderState) !== "5") {
	        alert("수취확인 후 리뷰를 작성할 수 있습니다.");
	        return;
	    }

	    if (!goodsNo) {
	        alert("상품번호를 확인할 수 없습니다.");
	        return;
	    }

	    var comSubmit = new ComSubmit();
	    comSubmit.setUrl("<c:url value='/shop/openReviewForm.do' />");
	    comSubmit.addParam("IDX", goodsNo);
	    comSubmit.submit();
	}
 
function order_change(mem_no, order_no){
	var mem_no = mem_no;
	var order_no = order_no;
	//alert(mem_no+"/"+order_no);
	if(mem_no == null || order_no == null || mem_no == '' || order_no == '') {
		alert("오류입니다.");
		return;
	}
	var comSubmit = new ComSubmit();
	comSubmit.setUrl("<c:url value='/order_as_form.do' />");
	comSubmit.addParam("mem_no", mem_no);
	comSubmit.addParam("order_no", order_no);
	comSubmit.submit();
}
 
	
function order_cancle(mem_no, order_no){
	if(mem_no == null || order_no == null || mem_no == '' || order_no == '') {
		alert("오류입니다.");
		return;
	}
	if (!confirm("선택한 주문을 취소하시겠습니까?")) {
		return;
	}
	var comSubmit = new ComSubmit();
	comSubmit.setUrl("<c:url value='/order_cancle.do' />");
	comSubmit.addParam("mem_no", mem_no);
	comSubmit.addParam("order_no", order_no);
	comSubmit.submit();
}
 
function order_ok(mem_no, order_no){
	alert("수취확인동작");
	var mem_no = mem_no;
	var order_no = order_no;
	
	if(mem_no == null || order_no == null || mem_no == '' || order_no == '') {
		alert("오류입니다.");
		return;
	}
	
	if(confirm("수취 확인하시겠습니까? 이후에도 남은 수량의 교환·환불·AS 신청이 가능합니다.")){
	$.ajax({
		url: "/order_ok.do",
		data : {"mem_no": mem_no, "order_no": order_no},
		type: "post",
		async:false,
		success : function(data){
		alert("수취확인이 완료되었습니다.");
		location.href = "/myOrderList.do";
		}
	})
	}else{
	return;
	}
}

function order_qna(mem_no, order_no){
	var mem_no = mem_no;
	var order_no = order_no;
	alert("수취확인 후 교환/환불/AS는 상품문의 게시판에서 신청하셔야 합니다.");
	if(mem_no == null || order_no == null || mem_no == '' || order_no == '') {
		alert("오류입니다.");
		return;
	}
	var comSubmit = new ComSubmit();
	comSubmit.setUrl("<c:url value='/board/qnaBoard.do' />");
	comSubmit.addParam("member_no", mem_no);
	comSubmit.addParam("order_no", order_no);
	comSubmit.submit();
}

</script>

<style>

a {
  text-decoration: none;
  color: #666;
  text-decoration:none
}

h1 {
    text-align: center;
    padding: 50px 0;
    font-weight: normal;
    font-size: 2em;
    letter-spacing: 10px;
}  
</style>
 
</head>
<body>
<div class="container mypage-layout">
	<aside class="mypage-navigation" aria-label="마이페이지 메뉴">
		<%@include file="/WEB-INF/tiles/mySide.jsp" %>
	</aside>
	<div id="orderList" class="contents mypage-content">
	<div class="row" align="center">
        <div>
          <h2>주문 배송 내역</h2>
          <p><c:out value="${processingMessage}"/></p>
          <p>배송추적은 '수취확인' 상태부터 가능합니다.</p>
          <p>교환·환불·AS는 신청 가능 수량을 확인한 후 신청해 주세요.</p>
        </div>
	</div>
	<div class="table-responsive">
		<table class="table table-striped">
			<colgroup>
			<col width="20%" />
			<col width="30%" />
			<col width="15%" />
			<col width="10%" />
			<col width="15%" />
			<col width="10%" />
			</colgroup>
			<thead>
				<tr>
					<th scope="col">주문날짜<br />주문번호</th>
					<th scope="col">구매상품명</th>
					<th scope="col">주문 금액</th>
					<th scope="col">배송현황</th>
					<th scope="col">교환/환불/AS 현황</th>
					<th scope="col">신청</th>
				</tr>
			</thead>
			<form id="order_select">
			<tbody>
			<c:choose>
				<c:when test="${fn:length(my_order) > 0}">
					<c:forEach items="${my_order }" var="my_order">					
						<tr>
							<td>${my_order.ORDER_DATE }<br /> / ${my_order.ORDER_NO }</td>
							<td >
							<c:choose>
								<c:when test="${my_order.HAP_CNT eq '1' }">
								<a href="/my_detail.do?order_no=${my_order.ORDER_NO  }" name="title">${my_order.GOODS_NAME }</a>
								<input type="hidden" id="member_no" value="${my_order.MEMBER_NO }">
								</c:when>
								<c:otherwise>
								<a href="/my_detail.do?order_no=${my_order.ORDER_NO  }" name="title">${my_order.GOODS_NAME }</a>외 ${my_order.HAP_CNT -1 }건
								<input type="hidden" id="member_no" value="${my_order.MEMBER_NO }">
								</c:otherwise>
							</c:choose>
							</td>
							<td>
							<fmt:formatNumber type="number" maxFractionDigits="3" value="${my_order.ORDER_TOTAL_PAY_PRICE }" var="price" />
							&#8361;${price }원</td>
							<c:choose>
								<c:when test="${my_order.ORDER_STATE eq '0' }">
								<td>주문확인중</td>
								</c:when>
								<c:when test="${my_order.ORDER_STATE eq '1' }">
								<td>입금확인중</td>
								</c:when>
								<c:when test="${my_order.ORDER_STATE eq '2' }">
								<td>배송준비중</td>
								</c:when>
								<c:when test="${my_order.ORDER_STATE eq '3' }">
								<td>배송중</td>
								</c:when>
								<c:when test="${my_order.ORDER_STATE eq '4' }">
								<td><input type="button" onclick="order_ok(${my_order.MEMBER_NO }, ${my_order.ORDER_NO })" value="수취확인"></td>
								</c:when>
								<c:when test="${my_order.ORDER_STATE eq '5' }">
								<td>배송완료</td>
								</c:when>
								<c:when test="${my_order.ORDER_STATE eq '99' }">
								<td>환불완료</td>
								</c:when>
								<c:when test="${my_order.ORDER_STATE eq '98' }">
								<td>주문취소</td>
								</c:when>
								<c:when test="${my_order.ORDER_STATE eq '97' }">
								<td>교환요청</td>
								</c:when>
								<c:when test="${my_order.ORDER_STATE eq '96' }">
								<td>AS요청</td>
								</c:when>
							</c:choose>
                            <td>
                                <c:choose>
                                    <c:when test="${not empty my_order.CLAIM_REQUESTS}">
                                        <c:forEach items="${my_order.CLAIM_REQUESTS}" var="claim">
                                            <div style="margin-bottom: 10px;">
                                                <strong>
                                                    <c:choose>
                                                        <c:when test="${claim.AS_GUBUN == 1}">교환</c:when>
                                                        <c:when test="${claim.AS_GUBUN == 2}">환불</c:when>
                                                        <c:when test="${claim.AS_GUBUN == 3}">AS</c:when>
                                                        <c:otherwise>신청</c:otherwise>
                                                    </c:choose>
                                                </strong><br />
                                                <c:choose>
                                                    <c:when test="${claim.AS_STATE == 3 and claim.AS_CLOSE_KIND == 'CANCEL'}">잔여 신청 취소 (기처리 수량 유지)</c:when>
                                                    <c:when test="${claim.AS_STATE == 3 and claim.AS_CLOSE_KIND == 'REJECT'}">잔여 신청 거절 (기처리 수량 유지)</c:when>
                                                    <c:when test="${claim.AS_STATE == 3 and empty claim.AS_CLOSE_KIND}">기존 종결 요청 (처리 내역 확인 필요)</c:when>
                                                    <c:when test="${claim.AS_STATE == 1}">신청 확인중</c:when>
                                                    <c:when test="${claim.AS_STATE == 2}">처리중</c:when>
                                                    <c:when test="${claim.AS_STATE == 3 and claim.AS_GUBUN == 2}">내부 환불 반영 완료 (결제 취소 별도)</c:when>
                                                    <c:when test="${claim.AS_STATE == 3}">완료</c:when>
                                                    <c:otherwise>처리 상태 확인 필요</c:otherwise>
                                                </c:choose><br />
                                                <small>신청번호 <c:out value="${claim.AS_NO}"/><br />신청 <c:out value="${claim.AS_REQUEST_QTY}"/> / 처리 <c:out value="${claim.AS_PROCESSED_QTY}"/></small>
                                            </div>
                                        </c:forEach>
                                        <a href="<c:url value='/myAsList.do'/>">신청 내역 보기</a>
                                    </c:when>
                                    <c:otherwise>-</c:otherwise>
                                </c:choose>
                            </td>
							<c:choose>
								<c:when test="${my_order.ORDER_STATE < 2 }">
								<td><input type="button" onclick="order_cancle(${my_order.MEMBER_NO }, ${my_order.ORDER_NO })" value="주문취소"></td>
								</c:when>
								<c:when test="${my_order.ORDER_STATE eq '2' }">
								<td><input type="button" onclick="order_change(${my_order.MEMBER_NO }, ${my_order.ORDER_NO })" value="교환/환불"></td>
								</c:when>
								<c:when test="${my_order.ORDER_STATE eq '3' }">
								<td><input type="button" onclick="order_exp_num(${my_order.ORDER_STATE }, ${my_order.ORDER_NO })" value="송장확인"><br /><input type="button" onclick="order_change(${my_order.MEMBER_NO }, ${my_order.ORDER_NO })" value="교환/환불/AS요청"></td>
								</c:when>
								<c:when test="${my_order.ORDER_STATE eq '4' }">
								<td><input type="button" onclick="order_exp_num(${my_order.ORDER_STATE }, ${my_order.ORDER_NO })" value="송장확인">
								<br /><input type="button" onclick="order_change(${my_order.MEMBER_NO }, ${my_order.ORDER_NO })" value="교환/환불/AS요청"></td>
								</c:when>
								<c:when test="${my_order.ORDER_STATE eq '5' }"> <!-- 수취확인 후 교환-환불-AS는 상품문의 게시판으로 -->
								<td><input type="button" onclick="order_review(${my_order.ORDER_STATE }, ${my_order.GOODS_NO })" value="리뷰쓰기">
								<br /><input type="button" onclick="order_change(${my_order.MEMBER_NO }, ${my_order.ORDER_NO })" value="교환/환불/AS요청"></td>
								</c:when>
								<c:when test="${my_order.ORDER_STATE eq '99' }">
								<td>환불완료</td>
								</c:when>
								<c:when test="${my_order.ORDER_STATE eq '98' }">
								<td>주문취소</td>
								</c:when>
								<c:when test="${my_order.ORDER_STATE > 95 && my_order.ORDER_STATE < 98 }">
								<td>처리중</td>
								</c:when>
							</c:choose>
						</tr>
					</c:forEach>
				</c:when>
				<c:otherwise>
					<tr>
						<td colspan="6">조회된 결과가 없습니다.</td>
					</tr>
				</c:otherwise>
			</c:choose>
		</tbody>
		</form>
		</table>
		</div>
	</div>
</div>

	<!-- jQuery (부트스트랩의 자바스크립트 플러그인을 위해 필요합니다) -->
	<script
		src="https://ajax.googleapis.com/ajax/libs/jquery/1.11.2/jquery.min.js"></script>
	<!-- 모든 컴파일된 플러그인을 포함합니다 (아래), 원하지 않는다면 필요한 각각의 파일을 포함하세요 -->
	<script src="js/bootstrap.min.js"></script>
<form id="commonForm" name="commonForm"></form>
</body>
</html>
