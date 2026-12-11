(function (window) {
    "use strict";
    var entities = {
        "&": "&amp;",
        "<": "&lt;",
        ">": "&gt;",
        '"': "&quot;",
        "'": "&#39;"
    };
    // For HTML text and quoted HTML attributes, not JavaScript or URL contexts.
    function escapeHtml(value) {
        return value == null ? "" : String(value).replace(/[&<>"']/g, function (character) {
            return entities[character];
        });
    }
    window.AdminHtml = { escape: escapeHtml };
}(window));
