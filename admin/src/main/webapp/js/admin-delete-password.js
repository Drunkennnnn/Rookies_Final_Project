(function () {
    'use strict';
    var forms = document.querySelectorAll('form[data-admin-delete]');
    if (!forms.length) return;
    var overlay = document.createElement('div');
    overlay.style.cssText = 'position:fixed;inset:0;background:rgba(0,0,0,.45);z-index:10000;display:none;align-items:center;justify-content:center;';
    overlay.innerHTML = '<section role="dialog" aria-modal="true" aria-labelledby="admin-delete-title" style="background:#fff;color:#222;padding:24px;border-radius:8px;width:420px;max-width:92vw;">' +
        '<h2 id="admin-delete-title">삭제 전 비밀번호 재확인</h2>' +
        '<p>삭제 후 복구할 수 없습니다. 현재 관리자 비밀번호를 입력해 주세요.</p>' +
        '<p id="admin-delete-target"></p>' +
        '<form id="admin-delete-check"><label for="admin-delete-password">관리자 비밀번호</label>' +
        '<input class="form-control" id="admin-delete-password" type="password" autocomplete="current-password" maxlength="100" required>' +
        '<div id="admin-delete-error" role="alert" class="alert alert-danger" tabindex="-1" hidden></div>' +
        '<div style="margin-top:16px"><button class="btn btn-danger" type="submit">인증 후 삭제</button> ' +
        '<button class="btn btn-default" type="button" id="admin-delete-cancel">취소</button></div></form></section>';
    document.body.appendChild(overlay);
    var selected = null, opener = null, busy = false;
    var check = overlay.querySelector('form');
    var password = overlay.querySelector('input');
    var error = overlay.querySelector('[role="alert"]');
    var buttons = overlay.querySelectorAll('button');
    function close() {
        if (busy) return;
        password.value = '';
        selected = null;
        overlay.style.display = 'none';
        if (opener) opener.focus();
    }
    function fail(message) {
        error.textContent = message;
        error.hidden = false;
        error.focus();
    }
    Array.prototype.forEach.call(forms, function (form) {
        form.addEventListener('submit', function (event) {
            event.preventDefault();
            if (busy) return;
            selected = form;
            opener = document.activeElement;
            password.value = '';
            error.hidden = true;
            var target = form.querySelector('[name="postNo"],[name="EVENT_NO"],[name="NOTICE_NO"],[name="IDX"]');
            overlay.querySelector('#admin-delete-target').textContent = target ? '삭제 대상 번호: ' + target.value : '';
            overlay.style.display = 'flex';
            password.focus();
        });
    });
    overlay.querySelector('#admin-delete-cancel').addEventListener('click', close);
    overlay.addEventListener('keydown', function (event) {
        if (event.key === 'Escape') { event.preventDefault(); close(); }
        if (event.key === 'Tab') {
            var first = password, last = buttons[1];
            if (event.shiftKey && (document.activeElement === first || document.activeElement === error)) {
                event.preventDefault(); last.focus();
            } else if (!event.shiftKey && document.activeElement === last) {
                event.preventDefault(); first.focus();
            }
        }
    });
    check.addEventListener('submit', function (event) {
        event.preventDefault();
        if (busy || !selected || !check.reportValidity()) return;
        busy = true;
        Array.prototype.forEach.call(buttons, function (button) { button.disabled = true; });
        var data = new FormData(selected);
        data.set('adminDeletePassword', password.value);
        password.value = '';
        error.hidden = true;
        fetch(selected.action, {
            method: 'POST', credentials: 'same-origin',
            headers: {'X-Requested-With': 'XMLHttpRequest'}, body: data
        }).then(function (response) {
            if (response.redirected && response.ok) {
                window.location.assign(response.url);
                return;
            }
            return response.json().then(function (body) {
                if (response.ok && body.redirectUrl) {
                    window.location.assign(body.redirectUrl);
                    return;
                }
                fail(body.message || '인증에  실패하였습니다. 관리자 비밀번호를 확인해 주세요.');
            });
        }).catch(function () {
            fail('요청 결과를 확인할 수 없습니다. 목록을 새로고침해 삭제 여부를 확인해 주세요.');
        }).then(function () {
            busy = false;
            Array.prototype.forEach.call(buttons, function (button) { button.disabled = false; });
        });
    });
}());
