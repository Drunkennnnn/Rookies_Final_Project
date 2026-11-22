<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ include file="form_top.jspf" %>
<c:set var="saveUrl" value="${modify ? '/notice/updateNotice.do' : '/notice/insertNotice.do'}"/>
<form method="post" action="<c:url value='${saveUrl}'/>">
<input type="hidden" name="_csrf" value="<c:out value='${adminCsrfToken}'/>">
<input type="hidden" name="NOTICE_NO" value="${form.NOTICE_NO}">
<label>제목<input name="NOTICE_TITLE" value="${form.NOTICE_TITLE}" class="form-control"></label>
<label for="notice-content">내용</label>
<textarea id="notice-content" name="NOTICE_CONTENT" rows="15" class="form-control">${form.NOTICE_CONTENT}</textarea>
<c:if test='${not empty sessionScope.ADMIN_SESSION_NO and sessionScope.ADMIN_SESSION_ROLE eq "ADMIN"}'><button type="submit" class="btn btn-primary">저장</button></c:if>
<a href="<c:url value='/adminPosts.do'><c:param name='kind' value='NOTICE'/></c:url>" class="btn btn-default">목록 / 취소</a>
</form>
<c:if test='${modify and not empty sessionScope.ADMIN_SESSION_NO and sessionScope.ADMIN_SESSION_ROLE eq "ADMIN"}'><form method="post" action="<c:url value='/notice/deleteNotice.do'/>" data-admin-delete>
<input type="hidden" name="_csrf" value="<c:out value='${adminCsrfToken}'/>">
<input type="hidden" name="NOTICE_NO" value="${form.NOTICE_NO}"><button type="submit" class="btn btn-warning">삭제</button></form></c:if>
<script src="<c:url value='/js/admin-delete-password.js'/>"></script>
<%@ include file="form_bottom.jspf" %>
