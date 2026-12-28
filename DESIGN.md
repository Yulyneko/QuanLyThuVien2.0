# Design System — "Bàn chỉ mục" (The Index Desk)

Hướng thị giác mới thay thế hoàn toàn theme "phòng đọc cổ điển" (mahogany/parchment/Cambria/ảnh thư viện). Lý do: giao diện cũ rơi đúng vào bộ dấu hiệu slop (nền kem ấm, serif tương phản, accent terracotta, eyebrow in hoa giãn chữ, ảnh hero nặng, card bo tròn giống nhau, gradient trang trí).

## Ý tưởng

Một bàn chỉ mục thư viện hiện đại: gáy sách xanh mực đậm làm thanh điều hướng, mặt giấy lạnh sạch sẽ, một dải nhãn kệ vàng cúc làm điểm nhấn duy nhất. Cấu trúc lấy từ thẻ mục lục và phiếu hẹn trả (đường kẻ, mã phân loại, dấu trạng thái), không sao chép ảnh phòng đọc.

- **THESIS:** Công cụ vận hành thư viện như một bàn chỉ mục được sắp xếp gọn gàng; từ chối không khí "thư viện cổ điển" bằng ảnh stock, giấy ngà và serif.
- **OWN-WORLD:** Xanh mực `#1B2C63` + vàng cúc `#FFC53D` trên nền xanh xám lạnh `#F1F3EE`; panel viền mảnh, không shadow trang trí; chữ Be Vietnam Pro tự host.
- **STORY:** Nhân viên mở lên thấy ngay việc cần làm và kho tài liệu; độc giả gõ tìm trong một ô lớn duy nhất rồi quét danh sách mục lục.
- **FIRST VIEWPORT:** Sidebar xanh mực + topbar cùng màu; nội dung có tiêu đề trang, khối việc cần làm dạng danh sách bên trái và phiếu kho xanh mực bên phải.
- **FORM:** Trang vận hành (Operate) code-led; cấu trúc danh sách mục lục và phiếu hẹn trả; tương tác chữ ký là ô tìm kiếm lớn ở trang tra cứu.
- **FINISH:** "unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance".

## Palette

| Token | Hex | Vai trò |
|---|---|---|
| `--color-primary` | `#1B2C63` | Thanh điều hướng, nút chính, tiêu đề nhấn |
| `--color-accent` | `#FFC53D` | Nhãn kệ, badge thông báo, nút CTA trên nền xanh |
| `--color-background` | `#F1F3EE` | Mặt giấy lạnh toàn trang |
| `--color-card` | `#FFFFFF` | Panel, bảng, biểu mẫu |
| `--color-foreground` | `#161D2F` | Chữ chính |
| `--color-muted-foreground` | `#566178` | Chữ phụ, mô tả, nhãn bảng |
| `--color-border` | `#D9DFE8` | Đường kẻ, viền panel |
| `--color-destructive` | `#B42318` | Lỗi, trạng thái quá hạn |

Màu bổ trợ: `--navy-deep: #111D42`, `--tint: #E8EEF8`, `--line-strong: #B9C3D3`, thành công `#0F7A4F`.

## Typography

- Một họ chữ: **Be Vietnam Pro** (400/500/600/700), tự host tại `src/main/webapp/assets/fonts/` (latin, latin-ext, vietnamese), fallback `Segoe UI`, Tahoma, Verdana, Arial.
- `h1` 1.65–2.1 rem, 700, tracking -0.03em; `h2` 1.2rem; body 16px/1.6, đoạn văn tối đa 68ch.
- Monospace `Consolas` chỉ dùng cho mã độc giả/mã vạch/mã phân loại (dữ liệu đo lường), không dùng làm nhãn trang trí.
- Không dùng ALL-CAPS cho nhãn; chữ trong dấu "stamp" trên phiếu mượn trang đăng nhập là chi tiết minh hoạ.

## Layout

- App shell: topbar 64px xanh đậm; sidebar 252px dính bên trái; nội dung tối đa 1320px, canh trái, padding 36/44px.
- Trang chủ: `.overview` 2 cột (danh sách việc cần làm + phiếu kho xanh mực). Không dùng lưới card giống hệt nhau làm cấu trúc trang.
- Tra cứu: tiêu đề gọn + thanh tìm kiếm viền xanh nổi bật + một panel danh sách mục lục có đường kẻ ngang, mỗi dòng một cuốn.
- Chi tiết: bìa + khối giới thiệu + lưới dữ liệu 2 cột trong một panel.
- Đăng nhập: chia đôi màn hình; trái là panel xanh mực với phiếu hẹn trả minh hoạ, phải là biểu mẫu đơn giản.
- Mobile: sidebar thành dải tab cuộn ngang; các lưới về 1 cột; bảng cuộn ngang trong vùng nội dung.

## Motion

- Token: `--ease-out: cubic-bezier(0.23, 1, 0.32, 1)`, `--ease-in-out: cubic-bezier(0.77, 0, 0.175, 1)`.
- Phản hồi nhấn: `scale(0.97)` 140ms ease-out; hover/đổi màu 120–160ms `ease`; chỉ animate `transform`, `opacity`, màu/viền.
- Một khoảnh khắc duy nhất khi tải: thông báo `.flash` trượt nhẹ 6px + mờ dần 220ms; form đăng nhập vào 300ms. Không rải hiệu ứng cho từng card.
- Hover có chuyển động chỉ bật trong `@media (hover: hover) and (pointer: fine)`.
- `prefers-reduced-motion`: bỏ dịch chuyển, giữ thay đổi màu/opacity nhẹ.

## Components

- **Button:** 44px, bo 9px, chính xanh mực; `.btn-secondary` trắng viền; `.btn-accent` vàng cúc chữ mực; active nhấn nhẹ.
- **Panel:** nền trắng, viền 1px `--line`, bo 14px, không shadow; shadow chỉ dành cho phiếu hẹn trả ở trang đăng nhập.
- **Nav:** item 38px (44px trên cảm ứng), active nền trắng chữ xanh, không kẻ cạnh trái.
- **Input:** 44px, bo 9px, focus viền xanh + vòng 3px; nhãn chữ thường 600.
- **Badge:** pill nhỏ theo ngữ nghĩa (xanh lá, đỏ, vàng, xanh dương); không viền.
- **Flash/alert:** viền đầy đủ, nền nhạt, không kẻ một cạnh.
- **Empty:** panel viền nét đứt, không hoa văn sọc chéo.
- **Book cover:** ảnh bìa giữ tỉ lệ 2:3, hiệu ứng nhấc nhẹ khi hover (chỉ thiết bị trỏ chính xác).

## Copy

- Tiêu đề trang dùng tiếng Việt ("Tổng quan" thay "Dashboard" trong nội dung trang; giữ "Dashboard" ở nơi kiểm thử cũ yêu cầu nếu cần).
- Nút gọi đúng việc sẽ làm ("Tìm kiếm", "Đăng nhập", "Mở tra cứu tài liệu"). Không nối meta bằng dấu `·`.
