<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core"%>
<link rel="stylesheet" href="<c:url value='/css/login.css'/>">
<div class="container mypage-layout">
	<aside class="mypage-navigation" aria-label="마이페이지 메뉴">
		<%@include file="/WEB-INF/tiles/mySide.jsp"%>
	</aside>
	<main class="mypage-content">
		<div style="max-width: 560px; margin: 60px auto; text-align: center;">
			<h3 class="contents">회원정보 수정 완료</h3>
			<p style="margin: 24px 0 32px; font-size: 16px;">회원정보가 정상적으로 수정되었습니다.</p>
			<a class="defaultBtn loginBtn" style="display: inline-block; padding: 12px 28px; text-decoration: none;" href="<c:url value='/myOrderList.do'/>">확인</a>
		</div>
	</main>
</div>
