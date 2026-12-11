<%@ page language="java" contentType="text/html; charset=UTF-8"
    pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c" %>
<%@ taglib prefix="tiles" uri="http://tiles.apache.org/tags-tiles" %>
<!DOCTYPE html PUBLIC "-//W3C//DTD HTML 4.01 Transitional//EN" "http://www.w3.org/TR/html4/loose.dtd">

<html>
<head>
<meta http-equiv="Content-Type" content="text/html; charset=UTF-8">
<title>JM COLLECTION</title>
<!-- [CF 조치] 세션별 CSRF 토큰(CsrfFilter 발급)과 자동 첨부 스크립트 -->
<meta name="csrf-token" content="<c:out value='${requestScope.csrfToken}'/>">
<script src="<c:url value='/js/csrf.js'/>"></script>
<script src="<c:url value='/js/login-required.js'/>"></script>
</head>

<body>


	<div id="header">
		<tiles:insertAttribute name="header" ignore="true"/><!-- // header -->
	</div>
	<div id="content">
		<tiles:insertAttribute name="content" ignore="true" />
	</div>	
<br>
<br>
	<div id="footer">
		<tiles:insertAttribute name="footer" ignore="true"/>	
	</div>


<script>window.LoginRequired.install(window.jQuery);</script>
</body>
</html>
