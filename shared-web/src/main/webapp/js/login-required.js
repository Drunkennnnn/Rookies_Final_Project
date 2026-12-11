(function (window) {
    "use strict";
    if (window.LoginRequired) {
        window.LoginRequired.install(window.jQuery);
        return;
    }
    var navigating = false;

    function handle(xhr) {
        var loginUrl = xhr && xhr.getResponseHeader("X-Login-Required");
        if (!loginUrl || xhr.status !== 401) return false;
        if (!navigating) {
            navigating = true;
            window.alert("로그인 후 이용해 주세요.");
            window.location.replace(loginUrl);
        }
        return true;
    }

    window.LoginRequired = {
        handle: handle,
        install: function ($) {
            if (!$ || !$.ajaxPrefilter || $.loginRequiredInstalled) return;
            $.loginRequiredInstalled = true;
            $.ajaxPrefilter(function (options, original, xhr) {
                // Run before the page's error handler so it cannot replace the login message.
                xhr.fail(handle);
                var error = options.error;
                options.error = function () {
                    if (handle(arguments[0])) return;
                    if (typeof error === "function") error.apply(this, arguments);
                    else if (Array.isArray(error)) {
                        var context = this, args = arguments;
                        error.forEach(function (callback) { callback.apply(context, args); });
                    }
                };
            });
        }
    };
    window.LoginRequired.install(window.jQuery);
}(window));
