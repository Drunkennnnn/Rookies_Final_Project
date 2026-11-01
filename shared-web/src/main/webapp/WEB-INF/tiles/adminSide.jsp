<%@ page language="java" contentType="text/html; charset=UTF-8"
		 pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<script src="<c:url value='/js/login-required.js'/>"></script>


<!-- /.navbar-header -->
<div class="navbar-default sidebar admin-sidebar" role="navigation" aria-label="관리자 메뉴">
	<div style="width: 180px;height: 130px;background-color: #a4a4b0;text-align: center;">
		<br />
		<h2><img src="<c:url value='/img/ad.png'/>" alt="JM COLLECTION ADMIN" style="width : 100%"></h2>
		<%--		<h2>관리자</h2>--%>
		<%--		<p>Admin</p>--%>
	</div>
	<div style="width: 180px; height: 80px; background-color: #F8F8F8;">
		<br />
		<c:choose>
			<c:when test="${not empty sessionScope.ADMIN_SESSION_NO}">
				<p style="text-align:center;"><c:out value="${sessionScope.ADMIN_SESSION_NAME}"/>님</p>
				<form method="post" action="<c:url value='/adminLogout.do'/>" style="text-align:center;">
					<button type="submit" class="btn btn-link">로그아웃</button>
				</form>
			</c:when>
			<c:otherwise><p style="text-align:center;"><a href="<c:url value='/adminLoginForm.do'/>">관리자 로그인</a></p></c:otherwise>
		</c:choose>
	</div>
	<div class="sidebar-nav navbar-collapse" style="width:180px;">
		<ul class="nav" id="side-menu">
			<%--				<li><a href="javascript:pingTest()"--%>
			<%--					   style="background: #e7e7e7; border-bottom: 1px solid #F8F8F8;">--%>
			<%--					<b class="fa fa-dashboard fa-fw">서버관리</b> --%>
			<%--				</a></li>--%>

			<li><a href="/checkPing.do" style="background: #e7e7e7; border-bottom: 1px solid #F8F8F8;">
				<b class="fa fa-dashboard fa-fw">서버관리</b> ⚙️
			</a></li>

			<li><c:choose>
				<c:when test="${not empty initParam.webBaseUrl}">
					<a href="<c:out value='${initParam.webBaseUrl}/main.do'/>" style="background: #e7e7e7; border-bottom: 1px solid #F8F8F8;">
						<b class="fa fa-dashboard fa-fw">쇼핑몰로 이동</b>
					</a>
				</c:when>
				<c:otherwise><span aria-disabled="true" style="display: block; padding: 10px 15px; color: #777;">쇼핑몰 주소 미설정</span></c:otherwise>
			</c:choose></li>

			<li><a href="/order_admin_a.do"
				   style="background: #e7e7e7; border-bottom: 1px solid #F8F8F8;">
				<b class="fa fa-dashboard fa-fw">주문배송관리</b>
			</a></li>

			<li><a href="/as_admin.do" style="background: #e7e7e7; border-bottom: 1px solid #F8F8F8;">
				<b class="fa fa-dashboard fa-fw">교환/환불/AS</b>
			</a></li>

			<!-- <li class="active"> 포지션 -->

			<li><a href="#" style="background: #e7e7e7;">
				<b class="fa fa-bar-chart-o fa-fw">상품관리</b> <span class="fa arrow">▼</span>
			</a>
				<ul class="nav nav-second-level">
					<li><a href="<c:url value='/adminGoodsList.do'/>">- 상품목록/수정</a></li>
					<li><a href="<c:url value='/shop/openGoodsWrite.do'/>">- 상품등록</a></li>
					<!-- <li><a href="">- 할인 적용</a></li> -->
				</ul></li>


			<li><a href="/member_admin.do"
				   style="background: #e7e7e7; border-bottom: 1px solid #F8F8F8;">
				<b class="fa fa-dashboard fa-fw">회원관리</b>
			</a></li>

			<li class="active"><a href="#" style="background: #e7e7e7;">
				<b class="fa fa-bar-chart-o fa-fw">게시판관리</b> <span class="fa arrow">▼</span>
			</a>
				<ul class="nav nav-second-level">
					<li><a href="<c:url value='/adminPosts.do'><c:param name='kind' value='NOTICE'/></c:url>">- 공지사항</a></li>
					<li><a href="<c:url value='/adminPosts.do'/>">- 글 조회·삭제</a></li>
					<li><a href="<c:url value='/adminPosts.do'><c:param name='kind' value='FAQ'/></c:url>">- FAQ</a></li>
					<li><a href="<c:url value='/adminPosts.do'><c:param name='kind' value='GOODS_QNA'/></c:url>">- 상품Q&A</a></li>
				</ul></li>

			<!-- s 쿠폰 추가 2020.06.25 -->
			<li class="active">
				<a href="#" style="background: #e7e7e7;">
					<b class="fa fa-bar-chart-o fa-fw">쿠폰관리</b> <span class="fa arrow">▼</span>
				</a>
				<ul class="nav nav-second-level">
					<li><a href="/adminCouponList.do">- 쿠폰목록/수정</a></li>
					<li><a href="/adminCouponWriteForm.do">- 쿠폰등록</a></li>
				</ul>
			</li>
			<!-- e 쿠폰 추가 2020.06.25 -->

			<!-- s 이벤트 추가 2020.06.30 -->
			<li class="active">
				<a href="#" style="background: #e7e7e7;">
					<b class="fa fa-bar-chart-o fa-fw">이벤트관리</b> <span class="fa arrow">▼</span>
				</a>
				<ul class="nav nav-second-level">
					<li><a href="<c:url value='/adminEventList.do'/>">- 이벤트목록/수정</a></li>
					<li><a href="<c:url value='/adminEventWriteForm.do'/>">- 이벤트등록</a></li>
				</ul>
			</li>
			<!-- e 이벤트 추가 2020.06.30 -->
			<%--				<li><a href="/serverCheck.do"--%>
			<%--					   style="background: #e7e7e7; border-bottom: 1px solid #F8F8F8;">--%>
			<%--					<b class="fa fa-dashboard fa-fw">서버관리</b> --%>
			<%--				</a></li>--%>



		</ul>
	</div>
	<!-- /.sidebar-collapse -->
</div>
<!-- /.navbar-static-side -->


<!-- jQuery (부트스트랩의 자바스크립트 플러그인을 위해 필요합니다) -->

<!-- 모든 컴파일된 플러그인을 포함합니다 (아래), 원하지 않는다면 필요한 각각의 파일을 포함하세요 -->
<script src="js/bootstrap.min.js"></script>
<script>
	function pingTest() {
		var url = "/checkPing.do";
		var name = "ping test";
		var option = "width=400, height=600, top=100, left=200, location=no"
		window.open(url, name, option);
	}
</script>


