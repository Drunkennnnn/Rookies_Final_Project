/*
 * [CF 조치] CSRF 토큰 자동 첨부 (주통기 CF 조치 1: 요청에 토큰 포함)
 *  - 토큰은 layout.jsp 의 <meta name="csrf-token"> 에서 읽음 (서버 CsrfFilter 가 세션별 발급)
 *  - Ajax(XMLHttpRequest): 같은 사이트로 보내는 POST 에 X-CSRF-TOKEN 헤더 추가
 *    → 페이지마다 jQuery 가 여러 개 로드돼도(mySide.jsp 등) 모두 적용됨
 *  - 일반 폼 전송(ComSubmit 의 frm.submit(), submit 버튼): 같은 사이트 POST 폼에 hidden _csrf 추가
 *    multipart 폼은 서버 필터가 본문을 읽지 못하므로 action 주소에 _csrf 를 붙임
 *  - 서버가 1회용 토큰을 새로 내려주면(X-CSRF-TOKEN 응답 헤더) meta 값을 갱신
 */
(function () {
    var meta = document.querySelector('meta[name="csrf-token"]');
    if (!meta) return;

    function token() { return meta.getAttribute('content') || ''; }

    function sameSite(url) {
        var a = document.createElement('a');
        a.href = url || location.href;
        return !a.host || a.host === location.host;
    }

    // 1) Ajax
    var open = XMLHttpRequest.prototype.open;
    var send = XMLHttpRequest.prototype.send;
    XMLHttpRequest.prototype.open = function (method, url) {
        this.__csrf = String(method).toUpperCase() !== 'GET' && sameSite(url);
        return open.apply(this, arguments);
    };
    XMLHttpRequest.prototype.send = function () {
        var xhr = this;
        if (xhr.__csrf && token()) {
            xhr.setRequestHeader('X-CSRF-TOKEN', token());
            xhr.addEventListener('load', function () {
                var fresh = xhr.getResponseHeader('X-CSRF-TOKEN');
                if (fresh) meta.setAttribute('content', fresh);
            });
        }
        return send.apply(this, arguments);
    };

    // 2) 폼 전송
    function attach(form) {
        if (!form || String(form.method).toLowerCase() !== 'post' || !token()) return;
        var action = form.getAttribute('action') || location.href;
        if (!sameSite(action)) return;
        if (String(form.enctype).toLowerCase() === 'multipart/form-data') {
            action = action.replace(/([?&])_csrf=[^&]*&?/, '$1').replace(/[?&]$/, '');
            form.setAttribute('action', action + (action.indexOf('?') >= 0 ? '&' : '?')
                + '_csrf=' + encodeURIComponent(token()));
            return;
        }
        var input = form.querySelector('input[name="_csrf"]');
        if (!input) {
            input = document.createElement('input');
            input.type = 'hidden';
            input.name = '_csrf';
            form.appendChild(input);
        }
        input.value = token();
    }

    var submit = HTMLFormElement.prototype.submit;
    HTMLFormElement.prototype.submit = function () {   // frm.submit() 호출(이벤트 없음)
        attach(this);
        return submit.apply(this, arguments);
    };
    document.addEventListener('submit', function (e) { // 버튼으로 제출
        attach(e.target);
    }, true);
})();
