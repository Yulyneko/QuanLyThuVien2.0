# Design System Master File — "Bàn chỉ mục" (The Index Desk)

> **Nguồn sự thật:** `src/main/webapp/assets/css/theme.css` (biến CSS và thành phần đang chạy).
> `tokens.css` và `tokens.json` phản chiếu token của tệp đó; nếu lệch, sửa theo `theme.css`.
> Hướng thị giác và lý do: `DESIGN.md` ở gốc repo; product truth: `PRODUCT.md`.

**Project:** Quan Ly Thu Vien
**Category:** Công cụ vận hành thư viện — bàn chỉ mục hiện đại (thay theme "phòng đọc" mahogany/parchment cũ từ 27/12/2026)
**CSS variables:** `tokens.css` (`:root` custom properties)
**Token files:** `tokens.json` (W3C Design Tokens Community Group JSON)

---

## Global Rules

### Color Palette

| Role | Hex | CSS Variable |
|------|-----|--------------|
| Primary (Navy Ink) | `#1B2C63` | `--color-primary` |
| On Primary | `#FFFFFF` | `--color-on-primary` |
| Accent (Marigold) | `#FFC53D` | `--color-accent` |
| Background (Chalk) | `#F1F3EE` | `--color-background` |
| Card (Paper) | `#FFFFFF` | `--color-card` |
| Foreground (Slate Ink) | `#161D2F` | `--color-foreground` |
| Muted Foreground | `#566178` | `--color-muted-foreground` |
| Border (Mist) | `#D9DFE8` | `--color-border` |
| Destructive | `#B42318` | `--color-destructive` |
| Success | `#0F7A4F` | `--color-success` |

**Màu mở rộng:** `--navy-deep: #111D42` (topbar/sidebar/auth plate), `--tint: #E8EEF8`, `--surface-tint: #F5F7FA`, `--line-strong: #7F8DA6` (viền ô nhập, 3,35:1 trên nền trắng — đạt WCAG 1.4.11 ≥ 3:1; trước đây `#B9C3D3` chỉ đạt 1,78:1). Chữ trên nền navy dùng `#FFFFFF`, `#D7DEF2`, `#B9C5E8` (đều ≥ 4,5:1 trên `#111D42`).

### Typography

- **Display & body (`--font-display`, `--font-body`):** `"Be Vietnam Pro", "Segoe UI", Tahoma, Verdana, Arial, sans-serif`
- **Mono (`--font-mono`):** `Consolas, "Courier New", monospace` — chỉ cho mã độc giả/barcode/mã phân loại.
- **Tự host:** 12 tệp woff2 (400/500/600/700 × latin, latin-ext, vietnamese) tại `src/main/webapp/assets/fonts/`, giấy phép OFL trong `OFL.txt`; không gọi Google Fonts lúc chạy.
- **Cỡ chữ:** body 16 px / 1.6; `h1` `clamp(1.65rem, 1.35rem + 1.1vw, 2.1rem)` weight 700 tracking −0.03em; `h2` 1.2rem; `h3` 1.02rem; `.muted` 0.94rem.
- **Mood:** điềm tĩnh, sáng, có kỷ luật; cấu trúc thẻ mục lục/phiếu hẹn trả, không hoài cổ.

### Spacing, Radius, Shadow, Motion

| Token | Giá trị | Dùng cho |
|-------|---------|----------|
| `--space-3` / `--space-5` / `--space-6` | 12 / 24 / 32 px | Đệm trong panel, khoảng cách section, lề trang |
| `--radius-sm` / `--radius` / `--radius-lg` | 6 / 9 / 14 px | Badge nhỏ, nút & ô nhập, panel |
| `--ring` | `0 0 0 3px rgba(27,44,99,.16)` | Vòng focus của input |
| `--shadow-sm` / `--shadow` / `--shadow-lg` | navy nhạt | Chỉ nút chính, phiếu hẹn trả trang đăng nhập, ảnh bìa |
| `--ease-out` / `--ease-in-out` | `cubic-bezier(0.23, 1, 0.32, 1)` / `cubic-bezier(0.77, 0, 0.175, 1)` | Nhấn nút, chuyển trạng thái |

Không dùng shadow để trang trí panel/card (`.stat-strip`, `.detail`, `.form-page`, `.catalog-panel`, `.book-sheet` đều `box-shadow: none`).

---

## Component Specs

Mã nguồn đầy đủ ở `src/main/webapp/assets/css/theme.css`; các khối dưới đây tóm tắt quy ước.

- **App shell:** topbar 64 px nền `--navy-deep`; brand monogram `TL` vàng cúc + tên hệ thống + nhãn phụ; sidebar 252 px cùng nền, sticky dưới topbar; nav group chữ thường 0.72 rem; item active nền trắng chữ navy, không kẻ cạnh trái; nội dung nền `--paper`, rộng tối đa 1320 px, padding 36/44 px.
- **Page head (`.page-head`):** tiêu đề + mô tả ngắn (≤ 68ch) + hành động tuỳ chọn; không eyebrow, không rule trang trí. Dùng thống nhất ở mọi trang nội dung (kể cả form/biểu mẫu), không để `<h1>` trần.
- **Dashboard (`.overview`):** 2 cột — `.workbench` (danh sách `.queue` các hàng số lớn + tiêu đề + gợi ý + link hành động) và `.shelf-panel` nền navy với `.shelf-stats` 3 cột và CTA `.btn-accent`; hai cột kéo cao bằng nhau (`align-items: stretch`), `.queue-item` đệm 20 px. Role không có `workQueue` dùng `.overview--single`. Hàng có số lượng 0 mang `.is-done` (số và nhãn chuyển màu `--success`, nhãn "Đã xong"); "Chờ hậu kiểm" trỏ thẳng `/librarian/loans/inspect`. Dưới `.overview`, thư thư/quản trị thấy thêm `.quick-links` (lưới `.quick-link` lối tắt Quầy giao nhận, Thêm tài liệu, Báo cáo, Phạt).
- **Buttons & inputs:** `button`/`.btn` cao 44 px, bo 9 px, nền navy; `.btn-secondary` trắng viền; `.btn-accent` vàng cúc chữ mực; `.btn-danger` nền `--danger` chữ trắng cho thao tác không hoàn tác (xoá, khoá thẻ); nhấn `scale(.97)` 140 ms. Ô nhập cao 44 px, viền `--line-strong`, focus viền navy + `--ring`.
- **Xác nhận thao tác:** `data-confirm="…"` trên form hoặc nút submit; `app.js` gọi `confirm` ở sự kiện `submit` và `preventDefault()` nếu từ chối; form kiểm tra có `damageLevel = LOST` tự hỏi thêm. Không dùng `onclick` (CSP `script-src 'self'`). Cờ `data-submitting`/`is-submitting`/`aria-busy` được gỡ khi `pageshow` (trang lấy từ bfcache).
- **Bảng:** panel trắng viền mảnh bo 14 px; `th` 0.78 rem chữ thường trên nền `--surface-tint`; ô `white-space: nowrap` để mã phiếu/barcode/ngày không bị gãy dòng; `app.js` bọc mỗi `<table>` trong `.table-scroll` (`overflow-x: auto`, `role="region"`, `tabindex="0"`) để bảng rộng cuộn ngang tại chỗ, không kéo theo tiêu đề và bộ lọc; `.content` không tự đặt `overflow-x` để tránh khung cuộn lồng; form trong ô bảng được phép xuống dòng; dưới 760 px bảng giữ `min-width` và cuộn ngang, không đẩy vỡ trang.
- **Thống kê & báo cáo:** `.stat-strip` lưới các ô `.stat` (số lớn `.stat-num` + nhãn `.stat-label`, ngăn bằng đường kẻ 1 px) thay cho lưới card cũ; trang báo cáo dùng `.report-top` (ô quá hạn + `.report-nav-grid` 4 `.report-card` 2 cột) và `.report-tables` 2 cột bảng; cột lượt mượn dùng `.share-cell` (`.share-value` + `<progress class="share-meter" aria-hidden="true">`, `max` là giá trị lớn nhất trong bảng). `.report-grid` vẫn giữ cho trang báo cáo cũ.
- **Thanh lọc gọn (`.toolbar-row`):** hàng flex chứa `.filters.filters--compact` (ôm nội dung, `width: fit-content`) và `<p class="toolbar-meta">Tổng: <strong>N</strong> …</p>`; tách tổng số khỏi thân bảng, dùng ở màn hình mượn trả, phạt và mua sắm. Dưới 560 px thanh lọc về 100% bề ngang.
- **Nhãn trạng thái:** JSP không in mã enum thô; `CopyStatus.getStatusLabel()` (Sẵn sàng, Đã đặt trước, Đang mượn, Chờ kiểm tra, Hư hỏng, Mất, Bảo trì, Thanh lý), `CopyLocation.getStatusLabel()`, `DocumentTypes.labelOf(code)` và `docTypeLabel`/`statusLabel` trên các dòng báo cáo. CSV vẫn xuất mã gốc.
- **Ngân sách:** `.budget-meter` gồm `<progress max="100">` + `.budget-percent`; `.is-warn` (≥ 80%) màu hổ phách `#B45309`, `.is-full` (≥ 100%) màu `--danger`.
- **Trang tra cứu:** `.search-desk` viền navy nổi bật (input/select/nút ≥ 52 px) với bộ lọc đa chiều — thể loại, loại tài liệu, sắp xếp (`title`/`newest`/`available`) và checkbox `.filter-check` "Chỉ sách có sẵn" (ô chọn trong nhãn viền mảnh cao ≥ 44 px); các tham số được giữ khi phân trang — cộng `.catalog-panel` danh sách `.catalog-entry` (bìa 68×102, tiêu đề, tác giả, mô tả 2 dòng, tag thể loại, badge "Còn X/Y bản"/"Hết bản") + `.pager`. Thẻ là `<article>`, chỉ tên sách là link `.entry-link`; `::after` phủ toàn thẻ để vùng bấm rộng, focus hiện viền quanh thẻ.
- **Chi tiết tài liệu:** `.book-sheet` gồm `.book-hero` (bìa 190 px + tag, tiêu đề, tác giả, mô tả, badge trạng thái), `.book-facts` lưới 2 cột (`.fact--wide` chiếm cả dòng), form đặt trước ở chân phiếu.
- **Biểu mẫu:** `.form-page` panel trắng; `.form-page--grid` (form tài liệu, đơn mua) chia 2 cột từ 820 px, `.form-field--wide` (mô tả, liên kết tải) và nút chiếm cả dòng; nhóm trường riêng mang `data-doc-type` (`BOOK`: ISBN/lần xuất bản/số trang; `MAGAZINE`: số kỳ/tần suất; `EBOOK`: định dạng/dung lượng/liên kết; `RESEARCH_REPORT`: cơ quan/lĩnh vực), `app.js` ẩn nhóm không khớp ô `#docType` và thiếu JS thì mọi trường vẫn hiện (máy chủ tự chuẩn hoá).
- **Hồ sơ bạn đọc:** `p.reader-code` là thẻ nét đứt (`.reader-code-label` nhỏ + mã 8 ký tự mono giãn chữ 0.18em); lỗi đổi mật khẩu/mã là `.flash.flash--error[role="alert"][tabindex="-1"]` được `app.js` focus.
- **Trạng thái:** `.flash--success`/`.flash--error` viền đầy đủ nền nhạt, trượt vào 6 px/220 ms; `.error`/`.alert`; `.empty` viền nét đứt; `.badge` pill xanh lá/đỏ/vàng/xanh; `.tag` pill xanh nhạt.
- **Trang đăng nhập:** `.auth` chia đôi; `.auth-plate` navy với brand, headline và `.slip` (phiếu hẹn trả HTML/CSS, xoay −1.5°); `.auth-form` nền Chalk, form rộng 390 px, vào nhẹ 300 ms.
- **Lỗi 403/404/500:** `body.error-page` nền Chalk, `.denied` panel trắng viền mảnh, mã lỗi lớn màu navy, nút về tra cứu.

---

## Style Guidelines

**Phong cách:** Bàn chỉ mục thư viện hiện đại — xanh mực + vàng cúc trên giấy lạnh, chữ sans tự host, đường kẻ mảnh, không ảnh stock.

**Đặc trưng:** phân cấp bằng cỡ chữ và khoảng trắng; điểm nhấn vàng cúc chỉ ở monogram, nav badge, CTA trên nền navy và selection; chuyển động có chủ đích, ít và ngắn (120–220 ms).

### Page Pattern

**Pattern Name:** App Shell (topbar navy + sidebar navy + vùng nội dung Chalk)

- **CTA Placement:** hành động chính trong `.page-head`, CTA kho ở `.shelf-panel`, nút tìm kiếm trong `.search-desk`.
- **Breakpoint:** 1020 px (overview về 1 cột), 960 px (sidebar thành dải tab cuộn ngang), 860 px (auth 1 cột, ẩn phiếu minh hoạ), 760 px (bảng cuộn ngang, chi tiết 1 cột), 640/560/480 px (topbar gọn, ẩn chữ brand dưới 480 px, form 1 cột).
- **Vùng chạm:** 44 px cho nút, ô nhập, pager, nav trên thiết bị cảm ứng (`pointer: coarse`).

---

## Motion

- Hover có chuyển động chỉ trong `@media (hover: hover) and (pointer: fine)` (bìa sách nhấc 2 px trong danh sách).
- `transition` nêu tên thuộc tính; không dùng `transition: all`.
- `prefers-reduced-motion: reduce`: `.flash`/`.auth-form-inner` chỉ mờ dần (`fade-in`), bỏ mọi `transform` khi nhấn/hover.

---

## Anti-Patterns (Do NOT Use)

- ❌ Nền kem ấm + serif tương phản + accent terracotta; ảnh hero/ảnh nền thư viện
- ❌ Eyebrow ALL-CAPS giãn chữ, meta nối bằng dấu `·`, nhãn mono trang trí
- ❌ Lưới card bo tròn giống hệt nhau với cùng shadow làm bố cục chính
- ❌ Gradient wash trang trí, ánh sáng thần thoại, hiệu ứng 3D
- ❌ Emoji làm icon — dùng SVG nội tuyến
- ❌ Focus state vô hình; chữ/nền dưới 4,5:1
- ❌ Hover làm dịch bố cục hoặc chạy cả trên thiết bị cảm ứng

---

## Pre-Delivery Checklist

- [ ] Không dùng emoji làm icon (dùng SVG nội tuyến)
- [ ] `cursor: pointer` trên mọi phần tử bấm được
- [ ] Focus state nhìn thấy rõ khi điều hướng bàn phím (viền navy, `--color-accent` trên nền navy)
- [ ] Chữ/nền đạt tương phản 4,5:1
- [ ] `prefers-reduced-motion` được tôn trọng
- [ ] Responsive ở 1440/768/390 px; không cuộn ngang ở cấp trang
- [ ] Font tải từ `assets/fonts/`, không gọi Google Fonts lúc chạy
- [ ] `.\\mvnw.cmd -B verify` xanh; nạp lại CSS bằng query `?v=` mới

---

## Ghi chú lịch sử

- 2026-12-27 (trước redesign): áp dụng gợi ý `ui-ux-pro-max` — focus alert `role="alert" tabindex="-1"`, `app.js` chuyển focus tới lỗi đầu trang và chặn gửi trùng biểu mẫu POST; `.form-page` ô nhập 44 px; vùng chạm 44 px trên cảm ứng. Các hành vi này được giữ nguyên trong theme mới.
- 2026-12-27 (redesign "Bàn chỉ mục"): thay toàn bộ palette/typography/layout; loại bỏ ảnh phòng đọc khỏi dashboard/login/trang lỗi.
- 2026-12-27 (rà soát sau redesign): `--line-strong` `#B9C3D3` → `#7F8DA6` (3,35:1 trên trắng); thêm `.btn-danger`, `data-confirm` + xác nhận `LOST` trong `app.js`, gỡ cờ gửi khi `pageshow`; thống nhất `.page-head` toàn bộ trang; `.cards` → `.stat-strip`/`.report-grid`; badge còn/hết bản và stretched link ở danh sách tra cứu; thanh tiến độ ngân sách; "Chờ hậu kiểm" trỏ `/librarian/loans/inspect`, trạng thái "Đã xong"; bỏ `overflow-x` ở `.content`; ghi chú phiếu minh hoạ ở đăng nhập; xoá 4 ảnh phòng đọc + `logo.png` không còn dùng; chụp lại toàn bộ `docs/ui/*.jpg`.
- 2026-12-28 (đợt nâng cấp theo báo cáo đánh giá 20261227b): thêm `.quick-links` dưới dashboard; `.report-top`/`.report-nav-grid`/`.report-tables` và thanh `.share-meter` cho bảng báo cáo; `.toolbar-row`/`.filters--compact`/`.toolbar-meta` cho mượn trả, phạt, mua sắm; bỏ form kiểm tra inline ở hàng `PENDING_INSPECTION` (thay bằng link "Kiểm tra" tới hàng chờ); `.row-actions` gom thao tác trong bảng; nhãn tiếng Việt cho enum qua `CopyStatus.getStatusLabel()`, `CopyLocation.getStatusLabel()`, `DocumentTypes.labelOf()`; thẻ mã độc giả nét đứt ở hồ sơ; form tài liệu sang `.form-page--grid` + ẩn/hiện trường theo `data-doc-type`; tra cứu thêm lọc loại tài liệu, sắp xếp, "Chỉ sách có sẵn"; tăng cache-bust CSS/JS lên `v=20261228-1`.
- 2026-12-28 (đợt sửa theo báo cáo giao diện 28/12): thêm `data-confirm` + `.btn-danger` cho "Huỷ đặt trước"/"Huỷ đơn", thêm `data-confirm` cho "Duyệt đơn"/"Nhận hàng", bỏ xác nhận ở "Gửi yêu cầu trả" (chỉ giữ ở "Gửi trả" của thư thư); badge trạng thái phiếu mượn trong `loan/list.jsp` (`OVERDUE`/`LOST` → `.badge.out`, `BORROWED` → `.badge.info`, `PENDING_INSPECTION` → `.badge.warn`, còn lại `.badge`); `docs/seed-data.sql` viết lại tên tiếng Việt có dấu; form đơn mua sang `.form-page--grid` + `.form-field`; "Hồ sơ"/"Sửa" ở bảng độc giả thành `.btn.btn-secondary`; rút placeholder tìm kiếm còn "Tên, ISBN hoặc mã phân loại"; tách comment `app.js`; chụp lại `docs/ui/*.jpg` và sinh lại `docs/bao-cao.docx`.
- 2026-12-28 (đợt sửa theo báo cáo kỹ thuật 28/12): thêm `LOCK IN SHARE MODE` cho câu đếm đặt trước đang chờ trong `ReservedCopyRelease` và `FOR UPDATE` cho ba câu chọn ở `JdbcDeskDao` (giao sách đặt trước không còn đọc bản sao cũ); form đơn mua lưu nháp các dòng đang nhập vào `sessionStorage` trước khi mở tab tạo tài liệu mới và khôi phục khi tải lại; bỏ lưới thẻ trùng ở trang báo cáo, thêm `.share-meter` cho báo cáo quá hạn và tồn kho; dải điều hướng ngang trên di động có dấu mờ ở mép còn cuộn; cập nhật `docs/bao-cao.md`, ảnh `reports.jpg` và `docs/bao-cao.docx`.
