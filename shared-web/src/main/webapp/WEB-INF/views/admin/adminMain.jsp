<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html lang="ko">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>관리자 홈</title>
<link href="<c:url value='/css/bootstrap.min.css'/>" rel="stylesheet">
<link href="<c:url value='/css/admin-ui.css'/>" rel="stylesheet">
<script src="<c:url value='/js/jquery-3.0.0.min.js'/>"></script>
</head>
<body class="admin-page">
<div class="container admin-content">
    <%@ include file="/WEB-INF/tiles/adminSide.jsp" %>
    <main>
        <div class="masthead">
            <h3 class="text-muted">관리자 홈</h3>
            <p>회원과 주문 현황을 확인하고 관리할 항목을 선택하세요.</p>
        </div>
        <h4>운영 현황</h4>
        <div class="admin-table-scroll" role="region" aria-label="운영 현황" tabindex="0">
            <table class="table table-striped">
                <thead><tr><th scope="col">항목</th><th scope="col">현황</th></tr></thead>
                <tbody>
                <c:forEach items="${dashList}" var="dashboard">
                    <tr><th scope="row">총회원수</th><td><c:out value="${dashboard.M_CNT}" default="0"/>명</td></tr>
                    <tr><th scope="row">신규주문</th><td><c:out value="${dashboard.O_CNT_A}" default="0"/>건</td></tr>
                    <tr><th scope="row">입금확인</th><td><c:out value="${dashboard.O_CNT_B}" default="0"/>건</td></tr>
                    <tr><th scope="row">배송진행</th><td><c:out value="${dashboard.O_CNT_C}" default="0"/>건</td></tr>
                    <tr><th scope="row">수취확인</th><td><c:out value="${dashboard.O_CNT_D}" default="0"/>건</td></tr>
                    <tr><th scope="row">거래완료</th><td><c:out value="${dashboard.O_CNT_E}" default="0"/>건</td></tr>
                    <tr><th scope="row">AS신청</th><td><c:out value="${dashboard.AS_CNT}" default="0"/>건</td></tr>
                    <tr><th scope="row">상품 Q&amp;A</th><td><c:out value="${dashboard.G_CNT}" default="0"/>건</td></tr>
                    <tr><th scope="row">일반 Q&amp;A</th><td><c:out value="${dashboard.Q_CNT}" default="0"/>건</td></tr>
                </c:forEach>
                <c:if test="${empty dashList}">
                    <tr><td colspan="2">조회된 운영 현황이 없습니다.</td></tr>
                </c:if>
                </tbody>
            </table>
        </div>
        <h4>상품 판매·문의 관리</h4>
        <form method="get" action="<c:url value='/shop/goodsModifyForm.do'/>">
            <label for="managedGoodsNo">상품번호</label>
            <input id="managedGoodsNo" name="IDX" type="number" min="1" step="1" required>
            <button type="submit" class="btn btn-default">상품 수정·판매·문의 관리</button>
        </form>
        <h4>주요 관리 메뉴</h4>
        <p>
            <a class="btn btn-default" href="<c:url value='/member_admin.do'/>">회원관리</a>
            <a class="btn btn-default" href="<c:url value='/order_admin_a.do'/>">주문배송관리</a>
            <a class="btn btn-default" href="<c:url value='/as_admin.do'/>">교환·환불·AS</a>
            <a class="btn btn-default" href="<c:url value='/adminCouponList.do'/>">쿠폰관리</a>
            <a class="btn btn-default" href="<c:url value='/adminEventList.do'/>">이벤트관리</a>
        </p>
    </main>
</div>
</body>
</html>
