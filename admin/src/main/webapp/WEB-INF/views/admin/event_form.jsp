<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ include file="form_top.jspf" %>
<form method="post" action="<c:url value='/adminEventInU.do'/>">
<input type="hidden" name="TYPE" value="${form.TYPE}"><input type="hidden" name="EVENT_NO" value="${form.EVENT_NO}">
<p>이벤트 번호: ${form.EVENT_NO}</p>
<label>제목<input name="EVENT_TITLE" value="<c:out value="${form.EVENT_TITLE}"/>" class="form-control"></label>
<label>공개 여부<select name="EVENT_GUBUN" class="form-control"><option value="">선택해 주세요</option>
<option value="1" ${form.EVENT_GUBUN eq '1' ? 'selected' : ''}>공개</option><option value="0" ${form.EVENT_GUBUN eq '0' ? 'selected' : ''}>비공개</option></select></label>
<label>날짜<input name="EVENT_DATE" value="<c:out value="${form.EVENT_DATE}"/>" class="form-control" placeholder="YYYY-MM-DD"></label>
<label for="event-content">내용</label><textarea id="event-content" name="EVENT_CONTENT" rows="15" class="form-control" data-admin-editor><c:out value="${form.EVENT_CONTENT}"/></textarea>
<button type="submit" class="btn btn-primary">저장</button><a class="btn btn-default" href="<c:url value='/adminEventList.do'/>">목록 / 취소</a>
</form>
<c:if test="${modify}"><section><h2>첨부파일</h2>
<c:if test="${not empty eventFileMessage}"><p role="status"><c:out value="${eventFileMessage}"/></p></c:if>
<ul><c:forEach var="file" items="${eventFiles}"><c:url var="download" value="/adminEventAttachmentDownload.do"><c:param name="EVENT_NO" value="${form.EVENT_NO}"/><c:param name="FILE_NO" value="${file.FILE_NO}"/></c:url><li><a href="${download}"><c:out value="${file.ORIGINAL_NAME}"/></a></li></c:forEach></ul>
<form method="post" enctype="multipart/form-data" action="<c:url value='/adminEventAttachmentUpload.do'/>"><input type="hidden" name="EVENT_NO" value="${form.EVENT_NO}"><input type="file" name="eventFile"><button type="submit">첨부파일 등록</button></form>
</section></c:if>
<%@ include file="form_bottom.jspf" %>
