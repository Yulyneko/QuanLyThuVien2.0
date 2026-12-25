# Bộ biểu đồ — Hệ thống thư viện v4.1

Nguồn nội dung: đặc tả nghiệp vụ bản v4.1 (mục 3, 5, 7, 8, 10) và `src/main/resources/schema.sql`. Bản v4.1 bỏ luồng `pickup_order`, dùng đặt trước + giữ 72h + mã độc giả tại quầy.

| Tệp | Nội dung | Kích thước PNG |
|---|---|---|
| `class-diagram.puml` / `.png` | 28 kiểu được vẽ: 18 record miền, 8 enum, 2 lớp biểu mẫu; gói `quanlythuvien.model` hiện có 31 tệp (21 record, 8 enum, 2 lớp biểu mẫu), ba record (`DeskReservation`, `DeskView` của màn hình quầy và `NotificationItem` thêm sau) không vẽ trong hình. Hai quan hệ thật: `PurchaseOrder` → `PurchaseItem`, `ReaderType` → `BorrowPolicy` | 1089×1576 |
| `class-diagram-service.puml` / `.png` | Tầng nghiệp vụ: 13 lớp `service`, `BorrowPolicy` + 3 chính sách độc giả, `FineStrategy` + `PerDayFineStrategy`, `LibraryObserver` + `NotificationLogObserver`; quan hệ dùng/implement thật, không vẽ DAO | 1598×536 |
| `usecase-workflow.html` / `.png` | 28 use case, 5 lane, 6 chặng; UC-16 nhận sách đặt trước tại quầy, UC-18 hết hạn giữ, UC-19 huỷ đặt trước | 2480×2509 |
| `activity-checkout.html` / `.png` | Luồng hoạt động giao sách đặt trước tại quầy: 4 lane (quầy, web+nghiệp vụ, CSDL, nhánh từ chối), 8 bước, khoá độc giả → khoá đặt trước/bản sao | 2480×1792 |
| `sequence-checkout.html` / `.png` | Tuần tự `CheckoutServlet` → `DeskService.handoverReserved` → `JdbcDeskDao`/`JdbcLoanDao` → khoá độc giả → đặt trước → bản sao → commit | 2480×1799 |
| `component.html` / `.png` | Thành phần N-Tier: trình duyệt, filter chain (Encoding→SecurityHeaders→Auth→NotificationBadge→Role→Csrf), JSP, servlet, lớp `service`, `Jdbc*Dao`, MariaDB (hình vẽ trước khi thêm `NotificationServlet`/`JdbcNotificationDao`/`SecurityHeadersFilter`/`NotificationBadgeFilter`; mã hiện tại: 18 servlet, 28 lớp trực tiếp trong `service`, 18 `Jdbc*Dao`, 6 filter) | 3000×1333 |
| `deployment.html` / `.png` | Triển khai: máy khách → Tomcat 8.5 (JDK 17, WAR, HikariCP) → MariaDB; nhánh CI dùng MariaDB service container | 2600×1720 |
| `lifecycle-document-copy.html` / `.png` | `CopyStatus`: 8 trạng thái, bản `RESERVED` giao tại quầy cho đúng chủ | 2480×1182 |
| `lifecycle-loan.html` / `.png` | `LoanStatus`: BORROWED → OVERDUE → PENDING_INSPECTION → RETURNED, nhánh LOST; phạt 0,5%/ngày, trần 100% | 2507×847 |
| `erd.puml` / `erd.png` | Sơ đồ quan hệ thực thể của 27 bảng | 1795×1389 |

`class-diagram.puml` và `erd.puml` là nguồn duy nhất của hai hình đó; các hình còn lại giữ `.html` (nguồn archify) và `.png` để chèn vào Word. Biên bản archify (`*.finalize.json`, `*.browser-check.json`, `*.delivery.json`, `*.finalize-summary.json`) và `class-diagram.html` cũ đã xoá ngày 16/12/2026 — hình lớp vẽ lại từ mã nguồn, không còn dùng archify.

## Tái tạo

Biểu đồ lớp (PlantUML 1.2024.7, có sẵn JDK 17+):

```powershell
java -Djava.awt.headless=true -jar $env:TEMP\plantuml.jar -charset UTF-8 -tpng docs\diagrams\class-diagram.puml
java -Djava.awt.headless=true -jar $env:TEMP\plantuml.jar -charset UTF-8 -tpng docs\diagrams\class-diagram-service.puml
java -Djava.awt.headless=true -jar $env:TEMP\plantuml.jar -charset UTF-8 -tpng docs\diagrams\erd.puml
```

Nội dung `.puml` chép từ `src/main/java/quanlythuvien/model/*.java` (biểu đồ miền) và từ constructor của các lớp trong `src/main/java/quanlythuvien/service/**` (biểu đồ tầng nghiệp vụ). Khi thêm/bớt trường trong gói `model` hoặc đổi phụ thuộc của service, sửa `.puml` rồi render lại; không sửa PNG trực tiếp. Máy không có Graphviz nên cả ba tệp dùng `!pragma layout smetana`.

Các hình còn lại (`usecase-workflow`, `activity-checkout`, `sequence-checkout`, `component`, `deployment`, `lifecycle-*`) sinh bằng archify 3.3.5 từ candidate trong `.archify/` trên máy tác giả; nếu cần sửa, mở `.html` tương ứng rồi chụp lại PNG ở `?embed=1&theme=light` (Chrome headless) và cắt viền thừa.

## Lưu ý

- `meta.locale = vi` không có catalog của archify nên chrome của trình xem hiển thị tiếng Anh — không ảnh hưởng nội dung biểu đồ.
- Bộ cũ (đã xoá): `lifecycle-pickup.*` — không còn khớp v4.1.
- Thư mục `docs/diagrams/` trong repo này là bản chính thức duy nhất; cây `QuanLyThuVien/docs/diagrams/` của dự án NetBeans cũ đã xoá.
