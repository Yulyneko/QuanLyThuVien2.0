# Bộ biểu đồ — Hệ thống thư viện v4.1

Nguồn nội dung: `QuanLyThuVien/docs/phan-tich-nghiep-vu-v4.md` (trong repo: `docs/phan-tich-nghiep-vu-v4.md`; mục 3, 5, 7, 8, 10) và `QuanLyThuVien/database/schema.sql`. Bản v4.1 bỏ luồng `pickup_order`, dùng đặt trước + giữ 72h + QR tự lấy.

| Tệp | Nội dung | Kích thước PNG |
|---|---|---|
| `class-diagram.html` / `.png` | 42 kiểu miền (32 lớp + 2 abstract + 3 interface + 5 enum); bỏ `PickupOrder`/`PickupItem`, thêm `QrToken`, `QrPurpose`, `ReservationService`; phạt trần 100% giá | 2659×4475 |
| `usecase-workflow.html` / `.png` | 28 use case, 5 lane, 6 chặng; UC-16 tự lấy bằng QR, UC-18 hết hạn giữ, UC-19 huỷ đặt trước | 2691×2561 |
| `activity-checkout.html` / `.png` | Luồng hoạt động mượn sách tại quầy: 4 lane (quầy, web+nghiệp vụ, CSDL, nhánh từ chối), 8 bước, khoá bản sao → khoá độc giả | 2600×2000 |
| `sequence-checkout.html` / `.png` | Tuần tự `CheckoutServlet` → `LoanService` → `LoanDao.inTransaction` → `lockCopy`/`lockReader` → `promoteToAvailable` → commit | 2800×2320 |
| `component.html` / `.png` | Thành phần N-Tier: trình duyệt, filter chain (Encoding→Auth→Role→Csrf), JSP, 21 servlet, 19 service, 14 `Jdbc*Dao`, MariaDB | 3000×1480 |
| `deployment.html` / `.png` | Triển khai: máy khách → Tomcat 8.5 (JDK 17, WAR, HikariCP) → MariaDB; nhánh CI dùng MariaDB service container | 2600×1720 |
| `lifecycle-document-copy.html` / `.png` | `DocumentCopy.status`: 8 trạng thái, bản `RESERVED` tự lấy bằng QR | 2463×1121 |
| `lifecycle-loan.html` / `.png` | `Loan.status`: BORROWED → OVERDUE → PENDING_INSPECTION → RETURNED, nhánh LOST; phạt 0,5%/ngày, trần 100% | 2507×847 |
| `lifecycle-qr-token.html` / `.png` | `qr_token`: ISSUED → USED / EXPIRED, REVOKED là trạng thái dự kiến | 2373×1051 |

`*.finalize.json`, `*.browser-check.json`, `*.delivery.json`, `*.finalize-summary.json` là biên bản kiểm tra của archify (validate + deliver + strict check + real-browser check).

## Tái tạo

```powershell
$node = "C:\Users\Lenovo\AppData\Roaming\fnm\node-versions\v26.13.1\installation\node.exe"
$arch = "C:\Users\Lenovo\.agents\skills\archify\bin\archify.mjs"
& $node $arch finalize class ".archify\class-domain-v41-20261124-110257\candidate.json" ".archify\class-domain-v41-20261124-110257\class-diagram-v41.html" --quality standard --json
```

Candidate nằm trong `.archify/<type>-v41-20261124-110257/` **trên máy TV5** (thư mục làm việc `Do_An_Java`, không nằm trong repo). Sau finalize, mở HTML với `?embed=1&theme=light` trong Chrome headless để chụp PNG rồi cắt viền thừa. `?embed=1` ẩn toolbar và cards; PNG không có tiêu đề, chèn caption trong Word.

## Lưu ý

- Class và workflow dùng chất lượng `standard` vì sơ đồ nhiều quan hệ chéo; QR lifecycle dùng `showcase`.
- `meta.locale = vi` không có catalog của archify nên chrome của trình xem hiển thị tiếng Anh — không ảnh hưởng nội dung biểu đồ.
- Bộ cũ (đã xoá): `lifecycle-pickup.*` — không còn khớp v4.1.
- Bản sao đã đưa vào `QuanLyThuVien/docs/diagrams/` để đồng bộ lên GitHub.
