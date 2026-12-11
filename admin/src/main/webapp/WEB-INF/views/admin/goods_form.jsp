<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ include file="form_top.jspf" %>
<c:set var="saveUrl" value="${modify ? '/adminGoodsUpdate.do' : '/shop/goodsWrite.do'}"/>
<form method="post" action="<c:url value='${saveUrl}'/>">
<input type="hidden" name="IDX" value="${form.IDX}">
<input type="hidden" name="CHECKBOX_FIELDS" value="1">
<table class="table"><tbody>
<tr><th>상품명</th><td><input name="GOODS_NAME" value="${form.GOODS_NAME}" class="form-control"></td></tr>
<tr><th>상품 내용</th><td><textarea id="goods-content" name="GOODS_CONTENT" rows="15" class="form-control" data-admin-editor data-product-image-upload="true">${form.GOODS_CONTENT}</textarea></td></tr>
<tr><th>카테고리</th><td><select name="GOODS_CATEGORY" class="form-control"><option value="">선택해 주세요</option>
<c:forTokens var="category" items="outer,top,one-piece,bottom,acc" delims=","><option value="${category}" ${form.GOODS_CATEGORY eq category ? 'selected' : ''}>${category}</option></c:forTokens>
</select></td></tr>
<tr><th>원가</th><td><input name="GOODS_ORIGIN_PRICE" value="${form.GOODS_ORIGIN_PRICE}" class="form-control"></td></tr>
<tr><th>할인가</th><td><input name="GOODS_SALE_PRICE" value="${form.GOODS_SALE_PRICE}" class="form-control"></td></tr>
<tr><th>판매가</th><td><input name="GOODS_SELL_PRICE" value="${form.GOODS_SELL_PRICE}" class="form-control"></td></tr>
<tr><th>키워드</th><td><input name="GOODS_KEYWORD" value="${form.GOODS_KEYWORD}" class="form-control"></td></tr>
<tr><th>PICK</th><td><c:forEach var="pick" items="${pickChoices}">
<label class="checkbox-inline"><input type="checkbox" name="PICK" value="<c:out value='${pick}'/>" ${selectedPicks[pick] ? 'checked' : ''}><c:out value="${pick eq ' ' ? '공백' : pick}"/></label>
</c:forEach><p>선택하지 않으면 PICK을 표시하지 않습니다.</p></td></tr>
<c:if test="${modify}"><tr><th>옵션 처리</th><td><select name="OPTIONS_MODE" class="form-control">
<option value="keep" ${form.OPTIONS_MODE ne 'edit' ? 'selected' : ''}>기존 옵션·수량 유지</option>
<option value="edit" ${form.OPTIONS_MODE eq 'edit' ? 'selected' : ''}>입력한 조합 추가·수량 변경</option>
</select><p>선택하지 않은 기존 옵션은 유지됩니다.</p></td></tr></c:if>
<tr><th>사이즈</th><td><c:forEach var="size" items="${sizeChoices}">
<label class="checkbox-inline"><input type="checkbox" name="SIZE" value="<c:out value='${size}'/>" ${selectedSizes[size] ? 'checked' : ''}><c:out value="${size}"/></label>
</c:forEach><p>기존 사용자 정의 사이즈도 선택 항목에 유지됩니다.</p></td></tr>
<tr><th>색상</th><td><input name="GOODS_ATT_COLOR" value="${form.GOODS_ATT_COLOR}" class="form-control" placeholder="BLACK,WHITE"></td></tr>
<tr><th>조합별 수량</th><td><input name="GOODS_ATT_AMOUNT" value="${form.GOODS_ATT_AMOUNT}" class="form-control"></td></tr>
</tbody></table>
<button type="submit" class="btn btn-primary">저장</button>
<a href="<c:url value='/adminGoodsList.do'/>" class="btn btn-default">목록 / 취소</a>
</form>
<c:if test="${modify}">
<h2>판매 상태</h2><p>${saleState eq '0' ? '판매 중' : '판매 제외'}</p>
<form method="post" action="<c:url value='/adminGoodsDelete.do'/>" data-admin-delete>
<input type="hidden" name="_csrf" value="<c:out value='${adminCsrfToken}'/>">
<input type="hidden" name="IDX" value="${form.IDX}"><button class="btn btn-danger" type="submit">삭제</button></form>
<h2>기존 옵션</h2><table class="table"><thead><tr><th>옵션번호</th><th>사이즈</th><th>색상</th><th>수량</th></tr></thead><tbody>
<c:forEach var="option" items="${options}"><tr><td>${option.GOODS_ATT_NO}</td><td><c:out value="${option.GOODS_ATT_SIZE}"/></td><td><c:out value="${option.GOODS_ATT_COLOR}"/></td><td>${option.GOODS_ATT_AMOUNT}</td></tr></c:forEach>
</tbody></table><h2>상품 문의</h2>
<c:forEach var="qna" items="${qnaList}"><section><h3><c:out value="${qna.GOODS_QNA_TITLE}"/></h3><div><c:out value="${qna.GOODS_QNA_CONTENT}"/></div>
<form method="post" action="<c:url value='/adminGoodsQnaAnswer.do'/>">
<input type="hidden" name="GOODS_QNA_NO" value="${qna.GOODS_QNA_NO}">
<label>답변<textarea name="GOODS_QNA_AN" rows="4" class="form-control"><c:out value="${answerForm.GOODS_QNA_NO eq qna.GOODS_QNA_NO ? answerForm.GOODS_QNA_AN : qna.GOODS_QNA_AN}"/></textarea></label>
<button type="submit" class="btn btn-default">답변 저장</button></form></section></c:forEach>
</c:if>
<script src="<c:url value='/js/admin-delete-password.js'/>"></script>
<%@ include file="form_bottom.jspf" %>
