<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>관리자 로그인 | JM Collection</title>
    <link href="<c:url value='/css/bootstrap.min.css'/>" rel="stylesheet">
    <link href="<c:url value='/css/admin-ui.css'/>" rel="stylesheet">
</head>
<body>
<main class="container" style="max-width:420px; margin:80px auto;">
    <h1 style="font-size:24px;">JM COLLECTION</h1>
    <div class="panel panel-default">
        <div class="panel-heading"><h2 class="panel-title">관리자 로그인</h2></div>
        <div class="panel-body">
            <c:if test="${not empty loginError}">
                <p class="alert alert-danger" role="alert"><c:out value="${loginError}"/></p>
            </c:if>
            <form method="post" action="<c:url value='/adminLoginAction.do'/>">
                <div class="form-group">
                    <label for="loginId">아이디</label>
                    <input class="form-control" id="loginId" name="loginId" maxlength="50" autocomplete="username" required>
                </div>
                <div class="form-group">
                    <label for="password">비밀번호</label>
                    <input class="form-control" type="password" id="password" name="password" maxlength="100" autocomplete="current-password" required>
                </div>
                <button class="btn btn-primary btn-block" type="submit">로그인</button>
            </form>
        </div>
    </div>
</main>
</body>
</html>
