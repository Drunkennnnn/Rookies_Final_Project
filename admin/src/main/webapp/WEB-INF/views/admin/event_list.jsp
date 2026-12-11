<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ include file="form_top.jspf" %>
<p><a class="btn btn-default" href="<c:url value='/adminEventWriteForm.do'/>">이벤트 등록</a></p>
<form method="get" action="<c:url value='/adminEventList.do'/>">
<label>공개 상태<select name="view_type"><option value="all">전체</option><option value="open" ${query.view_type eq 'open' ? 'selected' : ''}>공개</option><option value="hide" ${query.view_type eq 'hide' ? 'selected' : ''}>비공개</option></select></label>
<label>검색<select name="searchOption"><option value="EVENT_NO" ${query.searchOption ne 'EVENT_TITLE' ? 'selected' : ''}>이벤트번호</option><option value="EVENT_TITLE" ${query.searchOption eq 'EVENT_TITLE' ? 'selected' : ''}>이벤트명</option></select></label>
<input name="keyword" value="<c:out value='${query.keyword}'/>"><button type="submit">검색</button></form>
<table class="table"><thead><tr><th>번호</th><th>이미지</th><th>제목</th><th>공개 상태</th><th>날짜</th><th>관리</th></tr></thead><tbody>
<c:forEach var="event" items="${events}"><c:url var="editUrl" value="/adminEventDetailForm.do"><c:param name="EVENT_NO" value="${event.EVENT_NO}"/></c:url>
<c:url var="eventImage" value="/file/${event.EVENT_THUMBNAIL}"/><c:url var="eventDefault" value="/img/event-default.svg"/>
<tr><td><c:out value="${event.EVENT_NO}"/></td><td><img width="160" src="<c:out value='${empty event.EVENT_THUMBNAIL ? eventDefault : eventImage}'/>" data-default-src="<c:out value='${eventDefault}'/>" onerror="this.onerror=null;this.src=this.getAttribute('data-default-src');" alt="이벤트 이미지"></td><td><a href="<c:out value='${editUrl}'/>"><c:out value="${event.EVENT_TITLE}"/></a></td><td><c:out value="${event.EVENT_STATE}"/></td><td><c:out value="${event.EVENT_DATE}"/></td><td>
<form method="post" action="<c:url value='/adminEventDelete.do'/>" data-admin-delete>
<input type="hidden" name="_csrf" value="<c:out value='${adminCsrfToken}'/>">
<input type="hidden" name="EVENT_NO" value="<c:out value='${event.EVENT_NO}'/>">
<input type="hidden" name="PAGE_INDEX" value="<c:out value='${page}'/>">
<input type="hidden" name="view_type" value="<c:out value='${query.view_type}'/>">
<input type="hidden" name="searchOption" value="<c:out value='${query.searchOption}'/>">
<input type="hidden" name="keyword" value="<c:out value='${query.keyword}'/>">
<button type="submit" class="btn btn-danger">삭제</button></form>
</td></tr></c:forEach>
<c:if test="${empty events}"><tr><td colspan="6">조회된 결과가 없습니다.</td></tr></c:if>
</tbody></table>
<nav><c:if test="${page gt 1}"><c:url var="prevUrl" value="/adminEventList.do"><c:param name="PAGE_INDEX" value="${page-1}"/><c:param name="view_type" value="${query.view_type}"/><c:param name="searchOption" value="${query.searchOption}"/><c:param name="keyword" value="${query.keyword}"/></c:url><a href="<c:out value='${prevUrl}'/>">이전</a></c:if>
<span>${page} 페이지</span>
<c:if test="${hasNext}"><c:url var="nextUrl" value="/adminEventList.do"><c:param name="PAGE_INDEX" value="${page+1}"/><c:param name="view_type" value="${query.view_type}"/><c:param name="searchOption" value="${query.searchOption}"/><c:param name="keyword" value="${query.keyword}"/></c:url><a href="<c:out value='${nextUrl}'/>">다음</a></c:if></nav>
<script src="<c:url value='/js/admin-delete-password.js'/>"></script>
<%@ include file="form_bottom.jspf" %>
