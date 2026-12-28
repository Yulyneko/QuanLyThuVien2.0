/* Cải tiến UX tăng cường (progressive enhancement), không cần khi thiếu JS. */
(function () {
    "use strict";

    // Sau khi máy chủ trả về lỗi, đưa tiêu điểm tới thông báo đầu trang để
    // người dùng bàn phím và trình đọc màn hình nhận biết ngay.
    var alertBox = document.querySelector('[role="alert"][tabindex="-1"]');
    if (alertBox && typeof alertBox.focus === "function") {
        alertBox.focus();
    }

    // Bọc bảng trong vùng cuộn ngang riêng: bảng rộng hơn nội dung sẽ cuộn tại chỗ
    // thay vì đẩy tiêu đề trang và thanh lọc ra ngoài màn hình.
    var tables = document.querySelectorAll("table");
    Array.prototype.forEach.call(tables, function (table) {
        if (table.parentElement && table.parentElement.classList.contains("table-scroll")) {
            return;
        }
        var wrapper = document.createElement("div");
        wrapper.className = "table-scroll";
        wrapper.setAttribute("role", "region");
        wrapper.setAttribute("aria-label", "Bảng dữ liệu, cuộn ngang nếu còn cột");
        wrapper.setAttribute("tabindex", "0");
        table.parentNode.insertBefore(wrapper, table);
        wrapper.appendChild(table);
    });

    // Chặn gửi trùng bằng một cờ trên form; không tắt nút submit để giá trị
    // của nút được gửi đi đầy đủ. Chỉ áp dụng cho biểu mẫu POST.
    // Trước khi gửi, hỏi lại các thao tác nguy hiểm gắn data-confirm trên
    // form hoặc nút submit (không dùng onclick để hợp lệ với CSP script-src 'self').
    // Chọn "Mất sách" ở form kiểm tra cũng hỏi lại vì khoản đền lên tới 200%.
    var LOST_CONFIRM = "Đánh dấu mất sách? Hệ thống sẽ ghi nhận khoản đền 200% giá bìa.";
    var forms = document.querySelectorAll("form");
    Array.prototype.forEach.call(forms, function (form) {
        if ((form.getAttribute("method") || "get").toLowerCase() !== "post") {
            return;
        }
        form.addEventListener("submit", function (event) {
            if (form.getAttribute("data-submitting") === "1") {
                event.preventDefault();
                return;
            }
            var submitter = event.submitter || null;
            var message = (submitter && submitter.getAttribute("data-confirm"))
                || form.getAttribute("data-confirm");
            if (!message) {
                var damage = form.querySelector('select[name="damageLevel"]');
                if (damage && damage.value === "LOST") {
                    message = LOST_CONFIRM;
                }
            }
            if (message && !window.confirm(message)) {
                event.preventDefault();
                return;
            }
            form.setAttribute("data-submitting", "1");
            form.classList.add("is-submitting");
            form.setAttribute("aria-busy", "true");
        });
    });

    // Quay lại trang bằng nút Back (bfcache) có thể giữ nguyên cờ đang gửi;
    // xoá cờ để biểu mẫu dùng lại được ngay.
    window.addEventListener("pageshow", function () {
        var busyForms = document.querySelectorAll("form[data-submitting]");
        Array.prototype.forEach.call(busyForms, function (form) {
            form.removeAttribute("data-submitting");
            form.classList.remove("is-submitting");
            form.removeAttribute("aria-busy");
        });
    });

    // Form tài liệu: chỉ hiện nhóm trường riêng của loại đang chọn.
    // Thiếu JS thì mọi trường vẫn hiện và máy chủ tự bỏ qua trường không khớp loại.
    var docTypeSelect = document.getElementById("docType");
    if (docTypeSelect) {
        var typeFields = document.querySelectorAll("[data-doc-type]");
        var syncDocType = function () {
            var current = docTypeSelect.value;
            Array.prototype.forEach.call(typeFields, function (field) {
                field.hidden = field.getAttribute("data-doc-type") !== current;
            });
        };
        docTypeSelect.addEventListener("change", syncDocType);
        syncDocType();
    }
})();
