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
            // Trước khi gửi, hỏi lại các thao tác nguy hiểm gắn data-confirm trên
            // form hoặc nút submit (không dùng onclick để hợp lệ với CSP script-src 'self').
            // Chọn "Mất sách" ở form kiểm tra cũng hỏi lại vì khoản đền lên tới 200%.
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

    // Dải điều hướng ngang trên di động: thêm dấu mờ ở mép còn nội dung
    // để người dùng biết còn mục phải cuộn sang.
    var sidebar = document.querySelector(".sidebar");
    if (sidebar) {
        var syncNavFade = function () {
            var maxScroll = sidebar.scrollWidth - sidebar.clientWidth;
            sidebar.classList.toggle("nav-fade-left", maxScroll > 1 && sidebar.scrollLeft > 1);
            sidebar.classList.toggle("nav-fade-right",
                maxScroll > 1 && sidebar.scrollLeft < maxScroll - 1);
        };
        sidebar.addEventListener("scroll", syncNavFade, { passive: true });
        window.addEventListener("resize", syncNavFade);
        syncNavFade();
    }

    // Form lập đơn mua: trước khi mở tab tạo tài liệu mới, lưu nháp các dòng
    // đã nhập vào sessionStorage; tải lại trang thì khôi phục rồi xoá nháp.
    var purchaseForm = document.querySelector("form[data-purchase-draft]");
    if (purchaseForm) {
        var draftKey = "purchase-draft:" + (window.location.pathname || "");
        var newDocLink = document.querySelector("[data-purchase-new-doc]");
        if (newDocLink) {
            newDocLink.addEventListener("click", function () {
                var draft = { supplierId: "", rows: [] };
                var supplierField = purchaseForm.querySelector('[name="supplierId"]');
                draft.supplierId = supplierField ? supplierField.value : "";
                var selects = purchaseForm.querySelectorAll('select[name="documentId"]');
                Array.prototype.forEach.call(selects, function (select) {
                    var row = select.closest("tr");
                    var qty = row && row.querySelector('[name="quantity"]');
                    var price = row && row.querySelector('[name="unitPrice"]');
                    draft.rows.push({
                        documentId: select.value,
                        quantity: qty ? qty.value : "",
                        unitPrice: price ? price.value : ""
                    });
                });
                try {
                    window.sessionStorage.setItem(draftKey, JSON.stringify(draft));
                } catch (e) {
                    // Trình duyệt chặn sessionStorage: bỏ qua, form vẫn dùng bình thường.
                }
            });
        }
        try {
            var savedDraft = window.sessionStorage.getItem(draftKey);
            if (savedDraft) {
                window.sessionStorage.removeItem(draftKey);
                var draft = JSON.parse(savedDraft);
                var supplierField = purchaseForm.querySelector('[name="supplierId"]');
                if (supplierField && draft.supplierId) {
                    supplierField.value = draft.supplierId;
                }
                var selects = purchaseForm.querySelectorAll('select[name="documentId"]');
                if (Array.isArray(draft.rows)) {
                    Array.prototype.forEach.call(selects, function (select, index) {
                        var row = draft.rows[index];
                        if (!row) {
                            return;
                        }
                        if (row.documentId) {
                            select.value = row.documentId;
                        }
                        var tr = select.closest("tr");
                        var qty = tr && tr.querySelector('[name="quantity"]');
                        var price = tr && tr.querySelector('[name="unitPrice"]');
                        if (qty && row.quantity !== "") {
                            qty.value = row.quantity;
                        }
                        if (price && row.unitPrice !== "") {
                            price.value = row.unitPrice;
                        }
                    });
                }
            }
        } catch (e) {
            // Nháp hỏng hoặc sessionStorage bị chặn: bỏ qua, form vẫn dùng bình thường.
        }
    }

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
