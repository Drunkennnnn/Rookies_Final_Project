<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>상품 목록/수정</title>
    <link rel="stylesheet" href="<c:url value='/css/bootstrap.min.css'/>">
    <link rel="stylesheet" href="<c:url value='/css/admin-ui.css'/>">
    <script src="<c:url value='/js/jquery-3.0.0.min.js'/>"></script>
</head>
<body class="admin-page">
<div id="wrapper">
    <jsp:include page="/WEB-INF/tiles/adminSide.jsp"/>
    <main id="page-wrapper" class="admin-content">
        <h1 class="page-header">상품 목록/수정</h1>
        <c:if test="${not empty message}"><p role="status" class="alert alert-info"><c:out value="${message}"/></p></c:if>
        <form method="get" action="<c:url value='/adminGoodsList.do'/>">
            <label for="goods-keyword">상품명</label>
            <input id="goods-keyword" name="keyword" value="<c:out value='${keyword}'/>">
            <button type="submit">검색</button>
            <a href="<c:url value='/shop/openGoodsWrite.do'/>">상품등록</a>
        </form>
        <p>총 <c:out value="${total}"/>건 · 연결 기록이 없는 상품만 실제 삭제할 수 있습니다.</p>
        <table class="table board_list">
            <thead><tr><th>상품번호</th><th>상품명</th><th>카테고리</th><th>판매가</th><th>상태</th><th>관리</th></tr></thead>
            <tbody>
            <c:forEach var="goods" items="${goodsList}">
                <c:url var="editUrl" value="/shop/goodsModifyForm.do"><c:param name="IDX" value="${goods.GOODS_NO}"/></c:url>
                <tr>
                    <td><c:out value="${goods.GOODS_NO}"/></td>
                    <td><a href="${editUrl}"><c:out value="${goods.GOODS_NAME}"/></a></td>
                    <td><c:out value="${goods.GOODS_CATEGORY}"/></td>
                    <td><fmt:formatNumber value="${goods.GOODS_SELL_PRICE}"/>원</td>
                    <td><c:choose><c:when test="${goods.GUBUN eq '0'}">판매중</c:when><c:otherwise>판매 제외</c:otherwise></c:choose></td>
                    <td><a href="${editUrl}">수정</a>
<form method="post" action="<c:url value='/adminGoodsDelete.do'/>" onsubmit="return confirm('상품·옵션·이미지 DB 기록을 실제 삭제합니다. 연결된 주문·리뷰·문의·회원 기록이 있으면 삭제할 수 없습니다. 삭제하시겠습니까?');">
<input type="hidden" name="IDX" value="${goods.GOODS_NO}"><input type="hidden" name="page" value="${page}">
<input type="hidden" name="keyword" value="<c:out value='${keyword}'/>"><button type="submit">삭제</button></form></td>
                </tr>
            </c:forEach>
            <c:if test="${empty goodsList}"><tr><td colspan="6">조회된 결과가 없습니다.</td></tr></c:if>
            </tbody>
        </table>
        <nav aria-label="상품 목록 페이지">
            <c:if test="${page gt 1}">
                <c:url var="prevUrl" value="/adminGoodsList.do"><c:param name="page" value="${page - 1}"/><c:param name="keyword" value="${keyword}"/></c:url>
                <a href="<c:out value='${prevUrl}'/>">이전</a>
            </c:if>
            <span><c:out value="${page}"/> 페이지</span>
            <c:if test="${hasNext}">
                <c:url var="nextUrl" value="/adminGoodsList.do"><c:param name="page" value="${page + 1}"/><c:param name="keyword" value="${keyword}"/></c:url>
                <a href="<c:out value='${nextUrl}'/>">다음</a>
            </c:if>
        </nav>
    </main>
</div>
</body>
</html>
