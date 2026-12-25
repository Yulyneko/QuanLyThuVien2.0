# Design System Master File

> **Nguồn sự thật:** `src/main/webapp/assets/css/theme.css` (biến CSS và thành phần đang chạy).
> `tokens.css` và `tokens.json` phản chiếu các token của tệp đó; nếu lệch, sửa theo `theme.css`.

**Project:** Quan Ly Thu Vien
**Category:** Thư viện — phòng đọc (reading-room theme)
**CSS variables:** `tokens.css` (`:root` custom properties)
**Token files:** `tokens.json` (W3C Design Tokens Community Group JSON)

---

## Global Rules

### Color Palette

| Role | Hex | CSS Variable |
|------|-----|--------------|
| Primary (mahogany) | `#9A3412` | `--color-primary` |
| On Primary | `#FFFFFF` | `--color-on-primary` |
| Accent (xanh thư viện) | `#1E4F3C` | `--color-accent` |
| Background (giấy ngà) | `#FFFBEB` | `--color-background` |
| Card | `#FFFFFF` | `--color-card` |
| Foreground (mực) | `#1F1A14` | `--color-foreground` |
| Muted Foreground | `#5A4E3F` | `--color-muted-foreground` |
| Border | `#E7DBC4` | `--color-border` |
| Destructive | `#991B1B` | `--color-destructive` |
| On Destructive | `#FFFFFF` | `--color-on-destructive` |
| Ring | `#9A3412` | `--color-ring` |

**Màu mở rộng của giao diện:** `--mahogany-deep: #7C2D12`, `--brass: #8A6A1F`, `--brass-light: #C9A227`, `--surface-tint: #FDF6E7`, `--line-strong: #D8C6A4`. Mọi cặp chữ/nền đạt WCAG AA ≥ 4,5:1.

### Typography

- **Display font (`--font-display`):** `Cambria, "Times New Roman", "Segoe UI", Arial, serif`
- **Body font (`--font-body`):** `"Segoe UI", Tahoma, Verdana, Arial, sans-serif`
- **Cỡ gốc:** 16 px, `line-height: 1.55`; `h1` 1.7–2.15 rem, `h2` 1.4 rem, `h3` 1.15 rem
- **Giấy phép / tải font:** chỉ dùng font cục bộ có đủ glyph tiếng Việt, **không tải Google Fonts CDN**, không dùng Georgia (thiếu glyph tiếng Việt ở một số nền tảng).
- **Mood:** academia, library, mahogany, parchment, brass, scholarly.

### Spacing Variables

| Token | Value | Usage |
|-------|-------|-------|
| `--space-1` | `4px` | Khoảng cách hẹp |
| `--space-2` | `8px` | Khe icon, khoảng cách trong dòng |
| `--space-3` | `12px` | Đệm tiêu chuẩn |
| `--space-4` | `16px` | Đệm thành phần |
| `--space-5` | `24px` | Đệm section |
| `--space-6` | `32px` | Khoảng cách lớn |
| `--space-7` | `48px` | Lề section |
| `--space-8` | `64px` | Padding hero |

### Radius và Shadow

| Token | Value | Usage |
|-------|-------|-------|
| `--radius-sm` | `3px` | Ô nhập, nhãn nhỏ |
| `--radius` | `6px` | Nút, thẻ |
| `--radius-lg` | `10px` | Khối lớn |
| `--shadow-sm` | `0 1px 2px rgba(63,43,20,.08)` | Nâng nhẹ |
| `--shadow` | `0 2px 10px rgba(63,43,20,.08)` | Thẻ, nút nổi |
| `--shadow-lg` | `0 12px 32px rgba(63,43,20,.14)` | Modal, dropdown |
| `--ring` | `0 0 0 3px rgba(154,52,18,.28)` | Focus ring (kèm `outline: 2px solid var(--mahogany)`) |

---

## Component Specs

Mã nguồn đầy đủ ở `src/main/webapp/assets/css/theme.css`; các khối dưới đây tóm tắt quy ước, không thay thế tệp đó.

### Buttons

```css
/* Nút chính: mahogany, chữ trắng, bo 6px */
.btn-primary {
  background: var(--color-primary);
  color: var(--color-on-primary);
  padding: var(--space-2) var(--space-4);
  border-radius: var(--radius);
  font-weight: 600;
  transition: background-color .18s var(--ease);
}

/* Nút phụ: nền trong, viền mahogany */
.btn-secondary {
  background: transparent;
  color: var(--ink);
  border: 1px solid var(--mahogany);
  padding: var(--space-2) var(--space-4);
  border-radius: var(--radius);
  font-weight: 600;
}
```

Chiều cao nút và ô nhập ≥ 34 px trong bảng, ≥ 44 px ngoài bảng.

### Cards

```css
.card {
  background: var(--surface);
  border: 1px solid var(--line);
  border-radius: var(--radius-lg);
  padding: var(--space-5);
  box-shadow: var(--shadow);
  transition: box-shadow .18s var(--ease);
}
```

### Inputs

```css
.input {
  padding: var(--space-2) var(--space-3);
  border: 1px solid var(--line-strong);
  border-radius: var(--radius);
  font-size: 16px;
  background: var(--surface);
  color: var(--ink);
}

.input:focus-visible {
  outline: 2px solid var(--mahogany);
  outline-offset: 2px;
  box-shadow: var(--ring);
}
```

### Modals

```css
.modal-overlay {
  background: rgba(63, 43, 20, 0.5);
}

.modal {
  background: var(--surface);
  border: 1px solid var(--line);
  border-radius: var(--radius-lg);
  padding: var(--space-6);
  box-shadow: var(--shadow-lg);
  max-width: 520px;
  width: 90%;
}
```

---

## Style Guidelines

**Phong cách:** Phòng đọc thư viện cổ điển, nền giấy ngà, thanh trên gỗ mahogany, nhãn đồng thau, tiêu đề serif (Cambria), nội dung sans-serif (Segoe UI).

**Đặc trưng:** tương phản cao, phân cấp chữ rõ, hình học giấy/đường kẻ mảnh, chuyển trạng thái nhẹ 150–250 ms, bảng dữ liệu dày vừa phải, điều hướng bàn phím đầy đủ.

### Page Pattern

**Pattern Name:** App Shell (thanh trên + điều hướng trái + vùng nội dung)

- **Conversion Strategy:** Ứng dụng nội bộ — tối ưu tốc độ quét thông tin, điều hướng bàn phím và mật độ dữ liệu.
- **CTA Placement:** Nút hành động trên thanh công cụ (không có hero marketing).
- **Section Order:** Topbar > Sidebar > Tiêu đề trang (eyebrow + rule) > Bộ lọc / tìm kiếm > KPI / trạng thái > Bảng dữ liệu > Chi tiết.
- **Breakpoint:** 960 / 760 / 560 px; dưới 960 px điều hướng thành thanh ngang, bảng cuộn trong vùng nội dung.

---

## Anti-Patterns (Do NOT Use)

- ❌ Trang trí thừa
- ❌ Đổ bóng phức tạp
- ❌ Hiệu ứng 3D
- ❌ Emoji làm icon — dùng SVG nội tuyến
- ❌ Thiếu `cursor: pointer` trên phần tử bấm được
- ❌ Hover làm dịch bố cục (scale/transform đổi kích thước)
- ❌ Chữ tương phản dưới 4,5:1
- ❌ Đổi trạng thái tức thời không có transition
- ❌ Focus state vô hình

---

## Pre-Delivery Checklist

- [ ] Không dùng emoji làm icon (dùng SVG nội tuyến)
- [ ] `cursor: pointer` trên mọi phần tử bấm được
- [ ] Hover có transition 150–300 ms
- [ ] Chữ/nền đạt tương phản 4,5:1
- [ ] Focus state nhìn thấy rõ khi điều hướng bàn phím
- [ ] `prefers-reduced-motion` được tôn trọng
- [ ] Responsive ở 1440/768/390 px
- [ ] Không có nội dung bị che bởi thanh cố định
- [ ] Không cuộn ngang trên màn hình hẹp
- [ ] Chỉ dùng font cục bộ hỗ trợ đủ tiếng Việt, không tải Google Fonts
