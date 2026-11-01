(function () {
    'use strict';
    var root = document.getElementById('admin-comments');
    if (!root) return;
    var list = root.querySelector('.comment-list');
    var status = root.querySelector('.comment-status');
    var form = root.querySelector('form');
    var input = root.querySelector('textarea');
    var submit = form.querySelector('[type=submit]');
    var cancel = root.querySelector('.comment-cancel');
    var refresh = root.querySelector('.comment-refresh');
    var editing = null;
    var busy = false;

    function reset() {
        editing = null;
        input.value = '';
        submit.textContent = '등록';
        cancel.hidden = true;
    }
    function request(data) {
        var params = new URLSearchParams();
        params.set('target_type', root.dataset.type);
        params.set('target_no', root.dataset.target);
        if (data) Object.keys(data).forEach(function (key) { params.set(key, data[key]); });
        return fetch(root.dataset.url + (data ? '' : '?' + params.toString()), {
            method: data ? 'POST' : 'GET', credentials: 'same-origin', cache: 'no-store',
            headers: data ? {'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8'} : {},
            body: data ? params.toString() : undefined
        }).then(function (response) {
            return response.json().then(function (result) {
                if (!response.ok || !result.ok) throw new Error(result.message || '댓글 요청에 실패했습니다.');
                return result;
            });
        });
    }
    function button(label, callback) {
        var element = document.createElement('button');
        element.type = 'button';
        element.className = 'btn btn-default';
        element.textContent = label;
        element.onclick = callback;
        return element;
    }
    function load() {
        return request().then(function (result) {
            list.textContent = '';
            if (!result.comments.length) list.textContent = '등록된 댓글이 없습니다.';
            result.comments.forEach(function (comment) {
                var article = document.createElement('article');
                article.className = 'well well-sm';
                var meta = document.createElement('p');
                meta.textContent = comment.AUTHOR_NAME + ' · ' + comment.CREATED_AT +
                    (comment.UPDATED_AT ? ' · 수정 ' + comment.UPDATED_AT : '');
                article.appendChild(meta);
                var body = document.createElement('div');
                body.style.whiteSpace = 'pre-wrap';
                // INTENTIONAL LAB: stored XSS. Render saved comment HTML without escaping.
                // See docs/admin-comments.md. Do not copy this sink into customer views.
                body.innerHTML = comment.CONTENT;
                article.appendChild(body);
                if (Number(comment.CAN_EDIT) === 1) {
                    article.appendChild(button('수정', function () {
                        if (busy) return;
                        editing = String(comment.COMMENT_NO);
                        input.value = comment.CONTENT;
                        submit.textContent = '수정 저장';
                        cancel.hidden = false;
                        input.focus();
                    }));
                    article.appendChild(button('삭제', function () {
                        if (!busy && window.confirm('이 댓글을 삭제하시겠습니까?'))
                            save({action: 'remove', comment_no: comment.COMMENT_NO});
                    }));
                }
                list.appendChild(article);
            });
        });
    }
    function fail(error) { status.textContent = error.message || '댓글 요청에 실패했습니다. 새로고침 후 반영 여부를 확인해 주세요.'; }
    function save(data) {
        if (busy) return;
        busy = true;
        submit.disabled = cancel.disabled = refresh.disabled = input.disabled = true;
        request(data).then(function () {
            reset();
            status.textContent = '댓글을 저장했습니다.';
            return load().catch(function () {
                status.textContent = '저장했지만 목록을 불러오지 못했습니다. 새로고침해 주세요.';
            });
        }).catch(fail).then(function () {
            busy = false;
            submit.disabled = cancel.disabled = refresh.disabled = input.disabled = false;
        });
    }
    form.onsubmit = function (event) {
        event.preventDefault();
        if (!input.value.trim()) { status.textContent = '댓글 내용을 입력해 주세요.'; return; }
        save({action: editing ? 'edit' : 'create', comment_no: editing || '', content: input.value});
    };
    cancel.onclick = reset;
    refresh.onclick = function () {
        if (!busy) load().then(function () { status.textContent = '댓글을 불러왔습니다.'; }).catch(fail);
    };
    load().catch(fail);
}());
