<%@page import="com.fasterxml.jackson.annotation.JsonInclude.Include"%>
<%@page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core"%>
<%@taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions"%>  

<!DOCTYPE html>
<html lang="ko">
<head>
<meta charset="utf-8">
<meta http-equiv="X-UA-Compatible" content="IE=edge">
<meta name="viewport" content="width=device-width, initial-scale=1">
<!-- 위 3개의 메타 태그는 *반드시* head 태그의 처음에 와야합니다; 어떤 다른 콘텐츠들은 반드시 이 태그들 *다음에* 와야 합니다 -->
<title>쿠폰관리</title>

<!-- 부트스트랩 -->
<link href="css/bootstrap.min.css" rel="stylesheet">
<!-- Custom styles for this template -->
<link href="css/dashboard.css" rel="stylesheet">
<!-- Custom styles for this template -->
<link href="css/justified-nav.css" rel="stylesheet">

<!-- 링크) jQuery 링크 -->
<script src='https://code.jquery.com/jquery-3.1.0.min.js'></script>
<!-- 링크) 커스텀 페이징 js -->
<script src="<c:url value='/js/common_dw.js'/>" charset="utf-8"></script>

<link href="<c:url value='/css/admin-ui.css'/>" rel="stylesheet">
</head>

<style>
.couponList_option {width: 100px; height: 34px; border: 1px solid gray; border-radius: 10px; font-size: 12px; text-align: center;}
.couponList_searchBtn {width: 50px; height: 34px; border-radius: 5px; font-size: 12px; text-align: center; background: #e5e5e5; border: none; color: darkblue;}
.couponList_searchBtn:hover {font-weight: bold; border: none;}
.coupon-copy-button {display: inline-flex; align-items: center; gap: 6px; padding: 7px 10px; border: 1px solid #cbd5e1; border-radius: 6px; background: #fff; color: #334155; font-size: 13px; white-space: nowrap; cursor: pointer;}
.coupon-copy-button:hover {background: #f1f5f9; border-color: #94a3b8;}
.coupon-copy-button:focus-visible {outline: 2px solid #2563eb; outline-offset: 3px;}
.coupon-copy-button:disabled {cursor: wait; opacity: .65;}
.coupon-copy-button.is-copied {color: #166534; border-color: #86c69a; background: #f0fdf4;}
.coupon-copy-status {position: fixed; bottom: 28px; left: 50%; transform: translateX(-50%); z-index: 1100; max-width: calc(100% - 32px); font-size: 14px;}
.coupon-copy-status:not(:empty) {padding: 12px 18px; border-radius: 8px; background: #1e293b; color: #fff; box-shadow: 0 4px 16px rgba(0, 0, 0, .18);}
.coupon-copy-help {margin: 12px 0; color: #64748b; font-size: 13px;}
.coupon-copy-manual {margin-bottom: 16px; padding: 12px; border: 1px solid #cbd5e1; border-radius: 6px;}
.coupon-copy-manual input {width: 100%; margin-top: 8px;}
</style>

<body class="admin-page">

<div class="container admin-content">
	
	<!-- include) 사이드바 -->	
	<%@include file="/WEB-INF/tiles/adminSide.jsp" %> 

	<!-- s 상단 탭 영역 -->
	<div class="masthead">
		<h3 class="text-muted">쿠폰 관리</h3>
        <p id="coupon-search-message" role="alert" aria-live="polite" style="color: #b91c1c;"></p>
		<nav>
			<ul class="nav nav-justified">
				<li class="active" id="all"><a href="#" name="all">전체</a></li>
				<li id="ing"><a href="#" name="ing">진행중</a></li>
				<li id="pre"><a href="#" name="pre">예정</a></li>
				<li id="end"><a href="#" name="end">종료</a></li>	
			</ul>
		</nav>
	</div>
	<!-- e 상단 탭 영역 -->

	<!-- s 하단 리스트 영역 -->
	<p class="coupon-copy-help">이벤트 등록 시 링크 주소에 사용할 쿠폰 경로를 복사합니다.</p>
	<div class="coupon-copy-manual" id="coupon-copy-manual" hidden>
		<label for="coupon-copy-path">자동 복사가 차단되었습니다. 아래 경로를 선택해 직접 복사해 주세요.</label>
		<input type="text" id="coupon-copy-path" class="form-control" readonly>
	</div>
	<div id="coupon-copy-status" class="coupon-copy-status" role="status" aria-live="polite" aria-atomic="true"></div>
	<div>
	<form>
	<input type="hidden" id="type" value="all">
		<div class="admin-table-scroll" role="region" aria-label="관리 목록" tabindex="0">
<table name="couponList" class="table table-striped">
			<colgroup>
				<col width="10%" />
				<col width="10%" />
				<col width="30%" />
				<col width="10%" />
				<col width="20%" />
				<col width="10%" />
				<col width="10%" />
			</colgroup>
			<thead>
				<tr>
					<th scope="col" style="text-align:center; padding: 20px 0px 20px 0px;">순번</th>
					<th scope="col" style="text-align:center; padding: 20px 0px 20px 0px;">쿠폰번호</th>
					<th scope="col" style="text-align:center; padding: 20px 0px 20px 0px;">쿠폰명</th>
					<th scope="col" style="text-align:center; padding: 20px 0px 20px 0px;">할인율(%)</th>
					<th scope="col" style="text-align:center; padding: 20px 0px 20px 0px;">쿠폰기간</th>
					<th scope="col" style="text-align:center; padding: 20px 0px 20px 0px;">쿠폰상태</th>
					<th scope="col" style="text-align:center; padding: 20px 0px 20px 0px;">쿠폰 링크</th>
				</tr>
			</thead>
			<tbody>
			
			</tbody>
		</table>
</div>
	</form>
	</div>
	
		<div style="width: 100%; text-align: center;" id="PAGE_NAVI"></div>
		<input type="hidden" id="PAGE_INDEX" name="PAGE_INDEX" />
	
	<div style="text-align: center; margin-top: 20px;">
	<form id="search" class="form-inline" method="post" onsubmit="fn_couponList(1); return false;">
		<div class="form-group">
			<div style="display: contents;">
				<select id="searchOption" size="1" class="couponList_option" style="width: 100px; height: 34px;">
					<option id="COUPON_NO" value="COUPON_NO" selected="selected">쿠폰번호</option>
					<option id="COUPON_ID" value="COUPON_ID">쿠폰명</option>
				</select>
			</div>
			<div style="display: contents; width: 100px; height: 34px;">
			<input type="text" name="keyword" value="${keyword}" placeholder="검색어 입력" class="form-control" id="exampleInputName2">
			</div>
		<input type="text" style="display: none;" />
		</div>
		<div style="display: contents;">
		<button type="submit" class="couponList_searchBtn">검색</button>
		</div>
	</form>
	</div>
	
	<form id="commonForm" name="commonForm"></form>
	
	<!-- e 하단 리스트 영역 -->
	
</div>

</body>

<script>
//최초 조회시 스크립트 호출
$(document).ready(function(){
	fn_couponList(1); //스크립트 호출
});

//상단 탭 (전체/진행중/예정/종료) 버튼 클릭시 스크립트 호출
$(function(){
	$("a[name='all']").on("click", function(e){ //전체 선택시
		e.preventDefault();
		$('#type').attr('value', 'all'); // type value 'all' 입력
		
		$('#all').addClass('active'); // all class 'active' 입력
		$('#ing').removeClass("active"); // ing class 제거
		$('#pre').removeClass("active"); // pre class 제거
		$('#end').removeClass("active"); // end class 제거
		
		$('#exampleInputName2').val(''); //검색값 초기화
		fn_couponList(1); //스크립트 호출
	});
	$("a[name='ing']").on("click", function(e){ //진행중 선택시
		e.preventDefault();
		$('#type').attr('value', 'ing'); // type value 'ing' 입력
		
		$('#all').removeClass("active"); // all class 제거
		$('#ing').addClass('active'); // ing class 'active' 입력
		$('#pre').removeClass("active"); // pre class 제거
		$('#end').removeClass("active"); // pre class 제거
		
		$('#exampleInputName2').val(''); //검색값 초기화
		fn_couponList(1); //스크립트 호출
	});
	$("a[name='pre']").on("click", function(e){ //예정 선택시
		e.preventDefault();
		$('#type').attr('value', 'pre'); // type value 'pre' 입력
		
		$('#all').removeClass("active"); // all class 제거
		$('#ing').removeClass("active"); // ing class 제거
		$('#pre').addClass('active'); // pre class 'active' 입력
		$('#end').removeClass("active"); // end class 제거
		
		$('#exampleInputName2').val(''); //검색값 초기화
		fn_couponList(1); //스크립트 호출
	});
	$("a[name='end']").on("click", function(e){ //종료 선택시
		e.preventDefault();
		$('#type').attr('value', 'end'); // type value 'end' 입력
		
		$('#all').removeClass("active"); // all class 제거
		$('#ing').removeClass("active"); // ing class 제거
		$('#pre').removeClass("active"); // pre class 제거
		$('#end').addClass('active'); // end class 'active' 입력
		
		$('#exampleInputName2').val(''); //검색값 초기화
		fn_couponList(1); //스크립트 호출
	});
});

/*페이징 함수*/
function fn_couponList(pageNo) {
    $("#coupon-search-message").text("");
    $.ajax({
        url: "<c:url value='/adminCouponList.do' />",
        type: "POST",
        dataType: "json",
        async: false,
        data: {
            PAGE_INDEX: pageNo,
            PAGE_ROW: 10,
            type: $("#type").val(),
            searchOption: $("#searchOption").val(),
            keyword: $("input[name='keyword']").val() || ""
        },
        success: fn_listCallBack,
        error: function(xhr) {
            if (window.LoginRequired && window.LoginRequired.handle(xhr)) return;
            $("table[name='couponList'] > tbody").empty();
            $("#PAGE_NAVI").empty();
            var error = xhr.responseJSON;
            $("#coupon-search-message").text(
                xhr.status === 400 && error && error.validationError
                    ? error.message : "쿠폰목록을 불러오지 못했습니다. 다시 시도해 주세요.");
        }
    });
}

function fn_listCallBack(data){
	var total = data.TOTAL;
	var body = $("table[name='couponList'] > tbody");

	body.empty();
	if(total == 0){
		var params = {
				divId : "PAGE_NAVI",
				pageIndex : "PAGE_INDEX",
				totalCount : total,
				eventName : "fn_couponList",
				recordCount : 10
			};
			gfn_renderPaging(params);
		var str = "<tr><td colspan='6'>조회된 결과가 없습니다.</td></tr>";
		body.append(str);
	}else{
		console.log(data);
		var params = {
			divId : "PAGE_NAVI",
			pageIndex : "PAGE_INDEX",
			totalCount : total,
			eventName : "fn_couponList",
			recordCount : 10
		};
		gfn_renderPaging(params);
		var str = "";
		$.each(data.list, function(key, value){
			str += "<tr>"
					+ "<td style='letter-spacing: 1px; text-align: center; vertical-align: middle;'>" + value.RNUM + "</td>"
					+ "<td style='letter-spacing: 1px; text-align: center; vertical-align: middle;'>" + value.COUPON_NO + "</td>"
					+ "<td style='letter-spacing: 1px; text-align: left; vertical-align: middle;'>"
						+ "<a href='#this'name='title'>" + value.COUPON_ID  + "</a>"
						+ "<input type='hidden' id='COUPON_NO' value='"+value.COUPON_NO+"'>"
					+ "</td>"
					+ "<td style='letter-spacing: 1px; text-align: center; vertical-align: middle;'>" + value.COUPON_VALUE  + "</td>"
					+ "<td style='letter-spacing: 1px; text-align: center; vertical-align: middle;'>" + value.COUPON_S_VALIDITY +"&nbsp;&nbsp;&nbsp;~&nbsp;&nbsp;&nbsp;"+ value.COUPON_E_VALIDITY + "</td>"
				    + "<td style='letter-spacing: 1px; text-align: center; vertical-align: middle;'>" + value.COUPON_STATE + "</td>"
				    + "<td style='letter-spacing: 1px; text-align: center; vertical-align: middle;'>"
						+ "<button type='button' name='copy' class='coupon-copy-button' title='이벤트용 쿠폰 경로 복사'>경로 복사</button>"
				    	+ "<input type='hidden' id='COUPON_NO' value='"+value.COUPON_NO+"'>"
				    + "</td>"
			    + "</tr>";
		});
		
	body.append(str);

		$(function(){
			$("a[name^='title']").on("click", function(e) {
				e.preventDefault();
				fn_detail($(this));
			});
		});
		
		$(function(){
			$("button[name='copy']").on("click", function(e) {
				e.preventDefault();
				fn_copy($(this));
			});
		});
	}
}
</script>

<script>
var couponCopyStatusTimer;

function fn_copyStatus(message) {
	clearTimeout(couponCopyStatusTimer);
	$("#coupon-copy-status").text(message);
	couponCopyStatusTimer = setTimeout(function() {
		$("#coupon-copy-status").text("");
	}, 3500);
}

// 이벤트 본문의 쿠폰 인식에 사용하는 기존 상대 경로 형식을 유지한다.
function fn_copy(obj) {
	var path = "/couponSave.do?COUPON_NO=" + obj.parent().find("#COUPON_NO").val();
	clearTimeout(obj.data("copyTimer"));
	obj.prop("disabled", true).removeClass("is-copied").text("복사 중…");
	$("#coupon-copy-manual").prop("hidden", true);

	function copied() {
		obj.prop("disabled", false).addClass("is-copied").text("복사됨");
		fn_copyStatus("쿠폰 경로를 복사했습니다.");
		obj.data("copyTimer", setTimeout(function() {
			obj.removeClass("is-copied").text("경로 복사");
		}, 2500));
	}

	function fallbackCopy() {
		var input = document.createElement("textarea");
		var activeElement = document.activeElement;
		var success = false;
		input.value = path;
		input.setAttribute("readonly", "");
		input.style.position = "fixed";
		input.style.left = "-9999px";
		document.body.appendChild(input);
		try {
			input.select();
			success = document.execCommand("copy");
		} catch (error) {
			success = false;
		} finally {
			document.body.removeChild(input);
			obj.prop("disabled", false);
			if (activeElement) activeElement.focus();
		}
		if (success) {
			copied();
		} else {
			obj.text("경로 복사");
			$("#coupon-copy-manual").prop("hidden", false);
			$("#coupon-copy-path").val(path).trigger("focus").trigger("select");
			fn_copyStatus("자동 복사에 실패했습니다. 표시된 경로를 직접 복사해 주세요.");
		}
	}

	if (navigator.clipboard && window.isSecureContext) {
		navigator.clipboard.writeText(path).then(copied, fallbackCopy);
	} else {
		fallbackCopy();
	}
}

function fn_detail(obj) {
	var comSubmit = new ComSubmit();
	var no = obj.parent().find("#COUPON_NO").val();
	comSubmit.setUrl("<c:url value='/adminCouponDetailForm.do' />");
	comSubmit.addParam("TYPE", "modify");
	comSubmit.addParam("COUPON_NO", no);
	if (no == null || no == "" || no == '0') {
		alert('error.key_empty');
		return false;
	}
	comSubmit.submit();
}
</script>

</html>
