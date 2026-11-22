<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ include file="form_top.jspf" %>
<form method="post" enctype="multipart/form-data" action="<c:url value='/adminEventInU.do'/>">
<input type="hidden" name="_csrf" value="<c:out value='${adminCsrfToken}'/>">
<input type="hidden" name="TYPE" value="<c:out value='${form.TYPE}'/>"><input type="hidden" name="EVENT_NO" value="<c:out value='${form.EVENT_NO}'/>">
<p>이벤트 번호: <c:out value="${form.EVENT_NO}"/></p>
<label>제목<input name="EVENT_TITLE" value="<c:out value="${form.EVENT_TITLE}"/>" class="form-control"></label>
<label>공개 여부<select name="EVENT_GUBUN" class="form-control"><option value="">선택해 주세요</option>
<option value="1" ${form.EVENT_GUBUN eq '1' ? 'selected' : ''}>공개</option><option value="0" ${form.EVENT_GUBUN eq '0' ? 'selected' : ''}>비공개</option></select></label>
<label>날짜<input name="EVENT_DATE" value="<c:out value="${form.EVENT_DATE}"/>" class="form-control" placeholder="YYYY-MM-DD"></label>
<label for="event-content">내용</label><textarea id="event-content" name="EVENT_CONTENT" rows="15" class="form-control" data-admin-editor><c:out value="${form.EVENT_CONTENT}"/></textarea>
<label for="event-file">첨부파일 (선택, 최대 10MiB)</label>
<input id="event-file" type="file" name="eventFile">
<p>이벤트와 함께 저장됩니다. 오류가 발생하면 파일을 다시 선택해 주세요. 기존 첨부는 유지됩니다.</p>
<button type="submit" class="btn btn-primary">저장</button><a class="btn btn-default" href="<c:url value='/adminEventList.do'/>">목록 / 취소</a>
</form>
<c:if test="${modify}"><section><h2>첨부파일</h2>
<c:if test="${not empty eventFileMessage}"><p role="status"><c:out value="${eventFileMessage}"/></p></c:if>
<ul><c:forEach var="file" items="${eventFiles}"><c:url var="download" value="/adminEventAttachmentDownload.do"><c:param name="EVENT_NO" value="${form.EVENT_NO}"/><c:param name="FILE_NO" value="${file.FILE_NO}"/><c:if test="${not empty file.DOWNLOAD_PATH}"><c:param name="file" value="${file.DOWNLOAD_PATH}"/></c:if></c:url><li><a href="<c:out value='${download}'/>"><c:out value="${file.ORIGINAL_NAME}"/></a></li></c:forEach></ul>

</section>
<form method="post" action="<c:url value='/adminEventDelete.do'/>" onsubmit="return confirm('이벤트와 첨부정보를 실제 삭제하고 해당 첨부 원본을 정리합니다. 삭제하시겠습니까?');">
<input type="hidden" name="EVENT_NO" value="<c:out value='${form.EVENT_NO}'/>">
<button type="submit" class="btn btn-danger">이벤트 삭제</button></form></c:if>
<%@ include file="form_bottom.jspf" %>
