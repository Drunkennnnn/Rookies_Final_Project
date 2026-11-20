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
                    <input class="form-control" id="loginId" name="loginId" maxlength="50" autocomplete="username" value="<c:out value='${loginId}'/>" required>
                </div>
                <div class="form-group">
                    <label for="password">비밀번호</label>
                    <input class="form-control" type="password" id="password" name="password" maxlength="100" autocomplete="current-password" required>
                </div>
                <c:if test="${captchaRequired}">
                    <c:url var="captchaImageUrl" value="/adminLoginCaptcha.do">
                        <c:param name="challenge" value="${captchaId}"/>
                    </c:url>
                    <div class="form-group">
                        <label for="captchaAnswer">자동입력방지 문자</label>
                        <input type="hidden" name="captchaId" value="<c:out value='${captchaId}'/>">
                        <div style="margin-bottom:8px;">
                            <img id="adminCaptchaImage" src="<c:out value='${captchaImageUrl}'/>"
                                 data-source="<c:out value='${captchaImageUrl}'/>"
                                 width="220" height="64" alt="자동입력방지 문자 이미지">
                            <button id="captchaRefresh" type="button" class="btn btn-default btn-sm">새 문자</button>
                        </div>
                        <input class="form-control" id="captchaAnswer" name="captchaAnswer"
                               maxlength="6" autocomplete="off" spellcheck="false"
                               autocapitalize="characters" aria-describedby="captchaHelp" required>
                        <p id="captchaHelp" class="help-block">이미지의 문자 6자리를 입력해 주세요. 대소문자는 구분하지 않으며, 2분 동안 한 번만 제출할 수 있습니다.</p>
                    </div>
                </c:if>
                <button class="btn btn-primary btn-block" type="submit">로그인</button>
            </form>
        </div>
    </div>
</main>
<script>
(function () {
    var button = document.getElementById('captchaRefresh');
    if (!button) return;
    button.addEventListener('click', function () {
        var image = document.getElementById('adminCaptchaImage');
        image.src = image.getAttribute('data-source') + '&refresh=' + new Date().getTime();
        document.getElementById('captchaAnswer').value = '';
        document.getElementById('captchaAnswer').focus();
    });
}());
</script>
</body>
</html>
