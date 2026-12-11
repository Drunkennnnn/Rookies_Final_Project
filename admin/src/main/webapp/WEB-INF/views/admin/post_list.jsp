<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>글 조회·삭제</title>
    <link rel="stylesheet" href="<c:url value='/css/bootstrap.min.css'/>">
    <link rel="stylesheet" href="<c:url value='/css/admin-ui.css'/>">
    <script src="<c:url value='/js/jquery-3.0.0.min.js'/>"></script>
</head>
<body class="admin-page">
<div id="wrapper">
    <jsp:include page="/WEB-INF/tiles/adminSide.jsp"/>
    <main id="page-wrapper" class="admin-content">
        <h1 class="page-header">글 조회·삭제</h1>
<c:if test="${kind.code eq 'NOTICE'}"><p><a class="btn btn-default" href="<c:url value='/notice/openNoticeWrite.do'/>">공지 등록</a></p></c:if>
        <c:if test="${not empty answerError}"><p role="alert" class="alert alert-danger"><c:out value="${answerError}"/></p></c:if>
        <c:if test="${not empty message}"><p role="status" class="alert alert-info"><c:out value="${message}"/></p></c:if>
        <form method="get" action="<c:url value='/adminPosts.do'/>">
            <label for="post-kind">게시판</label>
            <select id="post-kind" name="kind">
                <c:forEach var="option" items="${kinds}">
                    <option value="${option.code}" ${option eq kind ? 'selected' : ''}><c:out value="${option.label}"/></option>
                </c:forEach>
            </select>
            <label for="post-keyword">제목</label>
            <input id="post-keyword" name="keyword" value="<c:out value='${keyword}'/>">
            <button type="submit" class="btn btn-default">조회</button>
        </form>
        <c:if test="${not empty loadError}"><p role="alert" class="alert alert-danger"><c:out value="${loadError}"/></p></c:if>
        <c:if test="${empty loadError}">
        <p><c:out value="${kind.label}"/> · 총 <c:out value="${total}"/>건</p>
        <p>삭제한 글은 복구할 수 없습니다. 문의를 삭제하면 등록된 답변도 함께 삭제됩니다.</p>
        <table class="table board_list">
            <thead><tr><th>글번호</th><th>제목</th><th>상품번호</th><th>작성일</th><th>관리</th></tr></thead>
            <tbody>
            <c:forEach var="post" items="${posts}">
                <c:url var="detailUrl" value="/adminPosts.do">
                    <c:param name="kind" value="${kind.code}"/><c:param name="keyword" value="${keyword}"/>
                    <c:param name="page" value="${page}"/><c:param name="postNo" value="${post.POST_NO}"/>
                </c:url>
                <tr>
                    <td><c:out value="${post.POST_NO}"/></td>
                    <td><a href="<c:out value='${detailUrl}'/>"><c:out value="${post.POST_TITLE}"/></a></td>
                    <td><c:out value="${post.GOODS_NO}" default="-"/></td>
                    <td><c:out value="${post.POST_DATE}"/></td>
                    <td>
                        <c:if test="${kind.code eq 'NOTICE'}"><c:url var="noticeEditUrl" value="/notice/openNoticeUpdate.do"><c:param name="NOTICE_NO" value="${post.POST_NO}"/></c:url><a href="${noticeEditUrl}">수정</a></c:if>
                        <form method="post" action="<c:url value='/adminPostDelete.do'/>" data-admin-delete>
                            <input type="hidden" name="_csrf" value="<c:out value='${adminCsrfToken}'/>">
                            <input type="hidden" name="kind" value="${kind.code}">
                            <input type="hidden" name="postNo" value="${post.POST_NO}">
                            <input type="hidden" name="keyword" value="<c:out value='${keyword}'/>">
                            <input type="hidden" name="page" value="${page}">
                            <button type="submit" class="btn btn-danger">삭제</button>
                        </form>
                    </td>
                </tr>
            </c:forEach>
            <c:if test="${empty posts}"><tr><td colspan="5">조회된 글이 없습니다.</td></tr></c:if>
            </tbody>
        </table>
        <nav aria-label="글 목록 페이지">
            <c:if test="${page gt 1}">
                <c:url var="prevUrl" value="/adminPosts.do"><c:param name="kind" value="${kind.code}"/><c:param name="keyword" value="${keyword}"/><c:param name="page" value="${page - 1}"/></c:url>
                <a href="<c:out value='${prevUrl}'/>">이전</a>
            </c:if>
            <span><c:out value="${page}"/> / <c:out value="${pages}"/></span>
            <c:if test="${page lt pages}">
                <c:url var="nextUrl" value="/adminPosts.do"><c:param name="kind" value="${kind.code}"/><c:param name="keyword" value="${keyword}"/><c:param name="page" value="${page + 1}"/></c:url>
                <a href="<c:out value='${nextUrl}'/>">다음</a>
            </c:if>
        </nav>
        </c:if>
        <c:if test="${answerSubmitted and empty selectedPost}">
            <label for="unsaved-qna-answer">입력한 답변 (저장되지 않음)</label>
            <textarea id="unsaved-qna-answer" rows="6" class="form-control" readonly><c:out value="${answerValue}"/></textarea>
        </c:if>
        <c:if test="${detailRequested}">
            <section aria-label="글 상세">
                <c:choose>
                    <c:when test="${not empty selectedPost}">
                        <h2><c:out value="${selectedPost.POST_TITLE}"/></h2>
                        <div class="well" style="white-space:pre-wrap;overflow-wrap:anywhere;"><c:out value="${selectedPost.POST_CONTENT}"/></div>
                        <c:if test="${not empty selectedPost.POST_ANSWER}"><h3>답변</h3><div class="well" style="white-space:pre-wrap;"><c:out value="${selectedPost.POST_ANSWER}"/></div></c:if>
                        <c:if test="${kind.code eq 'QNA'}">
                            <h3>관리자 답변 등록·수정</h3>
                            <form method="post" action="<c:url value='/adminQnaAnswer.do'/>">
                                <input type="hidden" name="postNo" value="${selectedPost.POST_NO}">
                                <input type="hidden" name="keyword" value="<c:out value='${keyword}'/>">
                                <input type="hidden" name="page" value="${page}">
                                <label for="qna-answer">답변</label>
                                <textarea id="qna-answer" name="QNA_AN" rows="6" class="form-control"><c:out value="${answerSubmitted ? answerValue : selectedPost.POST_ANSWER}"/></textarea>
                                <p>문의당 답변 한 개를 저장하며, 다시 저장하면 기존 답변을 수정합니다.</p>
                                <button type="submit" class="btn btn-primary">답변 저장</button>
                            </form>
                        </c:if>
                    </c:when>
                    <c:otherwise><p role="status">이미 삭제되었거나 존재하지 않는 글입니다.</p></c:otherwise>
                </c:choose>
            </section>
        </c:if>
    </main>
</div>
<script src="<c:url value='/js/admin-delete-password.js'/>"></script>
</body>
</html>
