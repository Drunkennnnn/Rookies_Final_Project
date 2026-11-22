(function (window, document, $) {
    "use strict";
    var pending = false;

    function showError(message) {
        var alert = document.getElementById("coupon-form-error");
        alert.textContent = message;
        alert.hidden = false;
        alert.focus();
    }

    function submit(values) {
        if (pending) return false;
        var alert = document.getElementById("coupon-form-error");
        alert.textContent = "";
        alert.hidden = true;
        pending = true;
        $.ajax({
            type: "POST",
            url: alert.getAttribute("data-save-url"),
            data: values,
            dataType: "json",
            headers: { "X-CSRF-TOKEN": alert.getAttribute("data-csrf-token") },
            success: function (data) {
                if (data && data.success === true) {
                    window.location.assign(alert.getAttribute("data-list-url"));
                } else {
                    showError("\uc800\uc7a5 \uacb0\uacfc\ub97c \ud655\uc778\ud560 \uc218 \uc5c6\uc2b5\ub2c8\ub2e4. \ubaa9\ub85d\uc5d0\uc11c \ubc18\uc601 \uc5ec\ubd80\ub97c \ud655\uc778\ud574 \uc8fc\uc138\uc694.");
                }
            },
            error: function (xhr) {
                var data = xhr.responseJSON;
                if (!data && xhr.responseText) {
                    try { data = JSON.parse(xhr.responseText); } catch (ignored) { }
                }
                var message = data && typeof data.message === "string" ? data.message : "";
                if (!message) {
                    message = xhr.status === 0
                        ? "\uc11c\ubc84\uc5d0 \uc5f0\uacb0\ud560 \uc218 \uc5c6\uc2b5\ub2c8\ub2e4. \uc785\ub825 \ub0b4\uc6a9\uc744 \uc720\uc9c0\ud55c \uc0c1\ud0dc\ub85c \ub2e4\uc2dc \uc2dc\ub3c4\ud574 \uc8fc\uc138\uc694."
                        : "\uc800\uc7a5 \uc694\uccad\uc744 \ucc98\ub9ac\ud558\uc9c0 \ubabb\ud588\uc2b5\ub2c8\ub2e4. \ubaa9\ub85d\uc5d0\uc11c \ubc18\uc601 \uc5ec\ubd80\ub97c \ud655\uc778\ud574 \uc8fc\uc138\uc694.";
                }
                showError(message);
            },
            complete: function () { pending = false; }
        });
        return false;
    }

    window.AdminCouponForm = { submit: submit, showError: showError };
}(window, document, jQuery));
