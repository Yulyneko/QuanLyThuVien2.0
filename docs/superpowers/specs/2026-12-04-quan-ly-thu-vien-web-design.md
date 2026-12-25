# Thiết kế: Quản lý thư viện — web JSP/Servlet, solo 2 tuần

> **Tài liệu lịch sử (04/12/2026).** Đây là thiết kế ban đầu, giữ lại làm hồ sơ quá trình; phần triển khai đã thay đổi so với bên dưới. Trạng thái hiện tại: xem `README.md` và `docs/bao-cao.md`. Tóm tắt khác biệt: schema 27 bảng, 1 view (`v_copy_location`), 1 procedure (`sp_unlock_expired_accounts`), 12 trigger, 22 `CHECK`, 34 khoá ngoại; đăng nhập bằng mã độc giả 8 ký tự thay cho QR token; integration test chạy trên MariaDB thật qua `DB_IT_URL` (profile `it`, không dùng Testcontainers); build dùng `.\mvnw.cmd`; hiện có 592 unit test + 29 IT, phủ 65,2 % dòng / 56,0 % nhánh (unit).

- Ngày: 04/12/2026
- Trạng thái: đã duyệt (04/12/2026) — người dùng chốt "thoả yêu cầu giảng viên + rules"; lịch 3 tuần, ưu tiên xong sớm
- Phạm vi: toàn bộ đồ án (thay phân công 5 người), hướng A — đủ 5 module
- Nguồn nghiệp vụ: `QuanLyThuVien/docs/phan-tich-nghiep-vu-v4.md` (v4.1)
- Nguồn schema: `QuanLyThuVien/database/schema.sql` (27 bảng, 2 view, 12 trigger, 3 procedure)

## 1. Mục tiêu và lý do

Nộp một đồ án chạy được trên Tomcat 9, demo trọn luồng mượn/trả tự phục vụ bằng QR, và vẫn giữ đủ 5 module để khớp rubric phân công. Người dùng còn 2 tuần, làm một mình, nên thiết kế ưu tiên **luồng demo chắc chắn chạy** hơn là độ phủ tính năng.

## 2. Mục tiêu / Không mục tiêu

**Mục tiêu**
- Web app `war` chạy trên Tomcat 9 (XAMPP sẵn có), CSDL MySQL 8 theo schema v4.1.
- Đăng nhập phân quyền 3 vai trò: độc giả, thủ thư, admin.
- Đủ 5 module, mỗi module có màn hình và nghiệp vụ thật, không phải CRUD rỗng.
- Gate Maven xanh: checkstyle, PMD, SpotBugs, test, coverage ≥ 45% line / 35% branch.

**Không làm**
- Không mobile app, không WebSocket, không REST API công khai, không tích hợp thanh toán.
- Không nhập kho chi tiết theo lô/khấu hao; nhập kho chỉ tạo `document_copy` và cộng tồn.
- Không OCR/scan ảnh bìa, không gửi email thật (notification chỉ ghi `notification_log`).
- Không làm lại biểu đồ; dùng bộ `docs/diagrams/*` đã có.

## 3. Ràng buộc

- Maven là nguồn sự thật (`pom.xml`), code mới trong `src/main/java/quanlythuvien/`. `QuanLyThuVien/src` chỉ tham khảo.
- Java 17, Tomcat 9 ⇒ `javax.servlet` (không phải `jakarta`).
- Không `System.out/err`, dùng SLF4J; không empty catch; không `import *`.
- Không tắt gate; sửa code hoặc sửa rule kèm ghi chú.
- Máy hiện **không có Docker** ⇒ test Testcontainers không chạy local.
- Ngân sách context mỗi phiên hữu hạn ⇒ chia đợt theo milestone, mỗi đợt để lại trạng thái trong `.context/handoff.md`.

## 3b. Đối chiếu đề bài giảng viên (`File hướng dẫn/Do-an-LTHDT2026.md`)

Đề bài là ràng buộc cao nhất; các mục dưới đây là điều kiện **bắt buộc**, không phải tính năng tuỳ chọn.

| Yêu cầu đề bài | Cách đáp ứng |
|---|---|
| Java, NetBeans (d.343) | Maven war mở trực tiếp bằng NetBeans 17+ (File → Open Project); JDK 17; thêm Tomcat 9 trong NetBeans và Run on Server |
| Phân tích & thiết kế OOP; điểm cộng pattern (d.341) | MVC + N-Tier (Servlet/Service/DAO) + Factory, Singleton, Strategy, State, Observer; nêu ở báo cáo |
| Kiểm tra dữ liệu vào + xử lý ngoại lệ (d.345) | `Validator` dùng chung, `LibraryException`, thông báo lỗi theo trường, không empty catch |
| Phong cách lập trình (d.347) | Checkstyle 0 lỗi, PMD, SpotBugs là gate |
| Nộp: source + **bộ dữ liệu kiểm thử** + báo cáo (d.349–355) | Repo + `database/seed-data.sql` + `docs/test-data.md` (bộ ca kiểm thử) + báo cáo |
| Báo cáo: phát biểu, phân tích (UC/Class/Activity/Sequence), thiết kế (Component/Deployment), cài đặt & hướng dẫn dùng, kiểm thử, kết luận, tài liệu (d.357–371) | `docs/bao-cao.md` xuất Word/PDF; bổ sung 4 biểu đồ còn thiếu (Activity, Sequence, Component, Deployment) |
| 8 nhóm chức năng thư viện (d.205–217) | Đủ 5 module; riêng **phân loại Dewey/LoC** và **truy cập ebook trực tuyến** phải thấy trên UI, không chỉ có cột DB |

Checklist 8 nhóm chức năng đề bài → nơi thể hiện:
1. Quản lý đầu sách (sách/tạp chí/báo cáo/ebook) → TV1 danh mục + chi tiết theo `doc_type`.
2. Mượn/trả, hạn trả, gia hạn → TV2.
3. Độc giả, lịch sử mượn, quyền hạn mượn → TV3 + trang lịch sử.
4. Tìm kiếm, phân loại Dewey/LoC → TV1 tìm kiếm + hiển thị `classification_code`.
5. Thống kê báo cáo → TV5.
6. Mua sắm, đơn đặt, ngân sách → TV4.
7. Dịch vụ trực tuyến: đặt trước, gia hạn, truy cập ebook → TV2 + TV1 (link/định dạng ebook).
8. Chức năng khác: thông báo, audit → TV5.

Hai điểm đề bài **không** quy định, lấy theo tài liệu v4.1: độc giả tự phục vụ khi mượn (BR-35), và QR 120 giây.

## 4. Phương án đã cân nhắc

| PA | Nội dung | Đánh đổi |
|----|----------|----------|
| A (chọn) | Đủ 5 module, web JSP/Servlet | Rủi ro tiến độ cao nhất; bù bằng việc cắt chiều sâu từng module và test theo luồng |
| B | Lõi 3 module + mua sắm tối thiểu | An toàn hơn nhưng lệch rubric "đủ 5 module" |
| C | CLI/desktop | Nhanh nhất nhưng trái hướng đã chốt, tài liệu/README/diagram đã theo web |

Chọn A theo yêu cầu người dùng. Giảm rủi ro bằng: mỗi module có **một luồng chính** hoàn chỉnh thay vì nhiều màn hình nửa vời; mọi thứ khác là danh sách + form cơ bản.

## 5. Kiến trúc

```
src/main/java/quanlythuvien/
├── QuanLyThuVien.java           # health check CLI (giữ nguyên)
├── config/AppConfig.java        # đọc env DB_*, hằng số nghiệp vụ
├── model/                       # POJO + enum (CopyStatus, LoanStatus, Role...)
├── dao/                         # JDBC + HikariCP, 1 DAO / bảng chính
├── service/                     # nghiệp vụ, transaction, Observer
├── web/
│   ├── filter/  AuthFilter, RoleFilter, CsrfFilter, EncodingFilter
│   └── servlet/ Login, Logout, Dashboard, Catalog, Document, Loan, Return,
│                Reservation, Reader, Fine, Purchase, Report, Qr
└── util/                        # DatabaseConnection, PasswordHasher, Validator, Paging

src/main/webapp/
├── WEB-INF/views/               # JSP, không truy cập trực tiếp
│   ├── layout/{header,footer,sidebar}.jsp
│   └── <module>/*.jsp
└── WEB-INF/web.xml              # hoặc @WebServlet annotation
```

- Luồng: Servlet → Service → DAO → MySQL. JSP chỉ render, không SQL, không xử lý nghiệp vụ.
- Transaction đặt ở service (mượn, trả, đặt trước, nhập kho).
- DB là lớp bảo vệ thứ hai: trigger `trg_qr_checkout`, `sp_inspect_return`, `sp_expire_reservation_holds` vẫn giữ.

## 6. Quyết định kỹ thuật

1. **`packaging=war`**, thêm `javax.servlet-api:3.1.0` (provided), `jstl:1.2`, `taglibs-standard-*` (impl). Giữ class `QuanLyThuVien` cho health check nhưng không đóng gói `jar` nữa; README cập nhật cách deploy `target/*.war` vào `C:\xampp\tomcat\webapps`. Descriptor 3.1 để chạy được cả Tomcat 8.5 (XAMPP) lẫn Tomcat 9.
2. **QR = token 120 giây, không phải mã thẻ tĩnh.** `QrTokenService` đã sinh chuỗi 8 ký tự (bỏ `I,O,0,1`), TTL 120s, lưu SHA-256, tiêu huỷ bằng `UPDATE ... WHERE used_at IS NULL`. Demo hiển thị token trên màn hình rồi nhập tay 8 ký tự; ảnh QR chỉ để minh hoạ. Không thêm ZXing ở bản nộp (`lib/` không có, webcam là rủi ro demo); hợp đồng service không đổi nên sau này gắn ZXing chỉ là thêm nguồn token.
3. **Một `schema.sql` canonical**: copy `QuanLyThuVien/database/schema.sql` sang `src/main/resources/schema.sql` và `src/test/resources/schema.sql`; thêm test so khớp 3 bản (đếm bảng/view/trigger + hash chuẩn hoá) để không trôi.
4. **Test 2 tầng**: unit (Mockito, chạy mọi nơi) + integration (Testcontainers, tag `integration`). Local không có Docker ⇒ `mvn test` mặc định loại tag `integration`; CI chạy đủ. Ghi rõ trong README, không hạ gate coverage.
5. **Bảo mật**: PBKDF2 sẵn có, session timeout 30 phút, `HttpOnly` + `SameSite=Lax`, CSRF token cho mọi POST, escape bằng `<c:out>`, mọi SQL dùng `PreparedStatement`, kiểm tra quyền ở `RoleFilter` **và** trong service (không tin request).
6. **Cấu hình**: `DB_URL/DB_USER/DB_PASSWORD` qua env (đã có), thêm `LIBRARY_HOLD_HOURS=72`, `QR_TTL_SECONDS=120`, `FINE_RATE=0.005`, `FINE_CAP=1.0`.
7. **Logging**: SLF4J + logback có sẵn; log nghiệp vụ ở mức INFO kèm `actorId`, không log mật khẩu/token.
8. **Đồng hồ tiêm được**: mọi service nhận `java.time.Clock` (mặc định `Clock.systemDefaultZone()`), test dùng `Clock.fixed`. Cần cho demo quá hạn/giữ chỗ 72h mà không chờ thật; làm từ milestone 1, không retrofit.
9. **Mượn bản đang `RESERVED`**: `trg_qr_checkout` chỉ cho `AVAILABLE`, nên trong cùng transaction service sẽ `SELECT ... FOR UPDATE` bản sao `RESERVED`, xác nhận `reservation` `PENDING` còn hạn đúng `reader_id` + `document_id`, hạ `RESERVED → AVAILABLE`, rồi INSERT `loan`. Không sửa trigger/schema canonical; tranh chấp chặn bằng khoá dòng.
10. **Hết hạn giữ chỗ**: `ServletContextListener` + `ScheduledExecutorService` gọi `sp_expire_reservation_holds()` mỗi 5 phút, thêm nút "Chạy hết hạn" cho admin và seed dữ liệu ngày cũ để demo tức thì.
11. **Phạt và gia hạn có màn hình**: thủ thư xem danh sách phạt, đánh `paid` hoặc `waived` + `waived_reason`; độc giả bấm gia hạn (giới hạn `max_renewals` của `loan_policy`, chặn khi còn nợ phạt hoặc có đặt trước đang chờ). Không có 2 màn hình này thì demo kẹt sau bước trả trễ.
12. **NetBeans là IDE chính**: giữ Maven (mở trực tiếp, không cần `nbproject`), thêm Maven Wrapper `mvnw.cmd` để máy nào cũng build được dù chưa cài Maven. README ghi 3 bước: mở project → chọn Tomcat 9 → Run.
13. **Báo cáo `.docx`**: viết nội dung trong `docs/bao-cao.md`, render HTML rồi dùng Word COM (`WINWORD.EXE` có sẵn trên máy) lưu thành `.docx`; giữ luôn bản PDF để dự phòng.
14. **Demo có mạng**: không cần chế độ offline; vẫn xuất kèm `war` + script tạo DB để chạy trên máy khác.

## 7. Phạm vi từng module (một luồng chính + phần phụ tối thiểu)

| Module | Luồng chính | Phần phụ |
|---|---|---|
| TV1 Tài liệu | Danh sách + tìm kiếm + chi tiết tài liệu (kèm `classification_code` Dewey/LoC, link ebook), thêm/sửa tài liệu & bản sao, gán `slot` | Thể loại, tác giả, NXB: CRUD cơ bản |
| TV2 Mượn/trả | Độc giả tự phát token 120s → nhập token + mã bản sao → tạo `loan` (trigger kiểm), trả → `PENDING_INSPECTION` → thủ thư hậu kiểm | Đặt trước + giữ 72h, gia hạn, phạt 0,5%/ngày trần 100% + thu/miễn phạt, danh sách quá hạn |
| TV3 Người dùng | Đăng nhập, hồ sơ độc giả, hạn mức 3/10/5, khoá/mở thẻ | CRUD thủ thư, đổi mật khẩu |
| TV4 Mua sắm | Nhà cung cấp → đơn mua (DRAFT→SUBMITTED→APPROVED→RECEIVED) → nhận hàng sinh bản sao | Kiểm tra ngân sách theo `fiscal_year` |
| TV5 Hạ tầng | Dashboard + 4 báo cáo (mượn nhiều, quá hạn, độc giả tích cực, tồn kho), thông báo Observer | Audit log, cấu hình hệ thống |

Mỗi module có tối thiểu 1 servlet list + 1 form + 1 service + 1 DAO + test service.

## 8. Kiểm thử và tiêu chí nghiệm thu

- Unit test cho mọi service (Mockito cho DAO), thuật toán phạt, hạn mức, chuyển trạng thái.
- Integration test cho DAO + trigger trên Testcontainers (CI).
- Gate: `mvn validate`, `mvn -DskipTests compile`, `mvn test`, `mvn verify` (coverage 45/35), `spotbugs:check`, `pmd:check`.
- Nghiệm thu demo (14 bước, xem `docs/demo-script.md` sẽ viết ở milestone 5):
  1. Đăng nhập độc giả → tìm sách → xem còn 2 bản.
  2. Độc giả tự phát token 120s (hoặc thủ thư phát hộ) → nhập 8 ký tự + mã bản sao → tạo phiếu mượn.
  3. Bản sao chuyển `ON_LOAN`, hạn mức giảm.
  4. Trả sách → `PENDING_INSPECTION` → hậu kiểm → `AVAILABLE` + phạt nếu trễ; thu hoặc miễn phạt.
  5. Đặt trước khi hết bản → giữ 72h → hết hạn tự nhả (nút admin/dữ liệu cũ).
  6. Tạo đơn mua → duyệt → nhận hàng → xuất hiện bản sao mới.
  7. Dashboard và 4 báo cáo có số liệu.
- Nộp kèm theo đề bài: source, `docs/test-data.md` (bộ dữ liệu kiểm thử + ca kiểm thử), báo cáo `docs/bao-cao.md` xuất Word/PDF đủ 7 mục, và bộ biểu đồ UML (thêm Activity, Sequence, Component, Deployment).
- Không đạt nếu: có màn hình trắng, lỗi 500 khi đi luồng chính, hoặc gate đỏ.

## 9. Mốc 3 tuần (21 ngày, có đệm)

| Ngày | Việc | Kết quả kiểm chứng |
|---|---|---|
| 1–3 | Sửa 7 magic number; wrapper `mvnw`; `war` + servlet/JSTL; layout, login, filter; schema sync + test hash | `mvn verify` xanh, login chạy trên Tomcat |
| 4–7 | DAO + service TV1 + TV3 (tài liệu, bản sao, người dùng, hạn mức) | Unit test service, màn hình danh sách chạy |
| 8–12 | TV2: mượn/trả QR, đặt trước, gia hạn, phạt, hậu kiểm | Demo luồng 1–5 |
| 13–15 | TV4 mua sắm + TV5 báo cáo, dashboard, notification | Demo luồng 6–7 |
| 16–17 | Integration test (CI), seed demo + **bộ dữ liệu kiểm thử**, sửa lỗi biên | `mvn verify` + CI xanh; `docs/test-data.md` |
| 18–19 | **Báo cáo + 4 biểu đồ còn thiếu** (Activity, Sequence, Component, Deployment) | `docs/bao-cao.md` xuất `.docx` đủ 7 mục đề bài |
| 20–21 | `demo-script.md`, README deploy, slide/ảnh chụp, đệm sửa lỗi | Chạy thử toàn bộ 1 lần trên máy sạch |

## 10. Rủi ro và cách xử lý

| Rủi ro | Xác suất | Xử lý |
|---|---|---|
| Không có Docker ⇒ test DB không chạy local | Chắc chắn | Tách tag `integration`, chạy trên CI; local dùng unit + smoke test MySQL 3307 có kiểm soát |
| Tomcat 9 + JSP EL/JSTL cấu hình sai | Trung bình | Dựng khung login ở ngày 1–2, coi là gate cứng trước khi làm module |
| 2 tuần không đủ cho 5 module | Cao | Cắt phần phụ trước (mục 7), giữ nguyên luồng chính; không thêm tính năng ngoài bảng |
| Context phiên bị đầy giữa chừng | Cao | Chia đợt theo mốc, cập nhật handoff sau mỗi mốc, không đọc lại lịch sử |
| Schema 3 bản trôi nhau | Trung bình | Test so khớp ở milestone 1 |
| Máy hiện **không có `mvn` trên PATH** và chưa thấy NetBeans cài đặt | Chắc chắn | Thêm Maven Wrapper `mvnw.cmd` ở milestone 1; nếu cần thì tải Maven 3.9 zip vào thư mục tools, không đụng PATH hệ thống |

## 11. Việc để người dùng quyết

1. **Repo đích**: code Maven hiện ở `Do_An_Java` (chưa phải git repo), còn repo GitHub là `QuanLyThuVien` (cây NetBeans cũ). Mặc định mình sẽ push Maven lên repo `QuanLyThuVien` và giữ cây cũ trong nhánh/tag `legacy` — nói nếu bạn muốn khác.

Đã chốt: NetBeans mở project Maven trực tiếp; báo cáo xuất `.docx`; demo có mạng; Docker chỉ dùng trên CI; TV4 dừng ở đơn mua + nhận hàng; mượn theo hướng độc giả tự phục vụ (BR-35); QR là token 120 giây.
