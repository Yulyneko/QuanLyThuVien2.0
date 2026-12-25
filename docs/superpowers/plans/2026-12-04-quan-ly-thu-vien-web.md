# Quản lý thư viện — Kế hoạch triển khai web JSP/Servlet

> **Tài liệu lịch sử (04/12/2026).** Kế hoạch triển khai ban đầu, giữ lại làm hồ sơ; các bước bên dưới đã được thực hiện và nhiều chi tiết đã đổi. Trạng thái hiện tại: xem `README.md` và `docs/bao-cao.md`. Khác biệt chính: test DB dùng MariaDB thật qua `DB_IT_URL` (profile `it`, không Testcontainers); đăng nhập bằng mã độc giả 8 ký tự thay QR; schema hiện có 1 view (`v_copy_location`) và 1 procedure (`sp_unlock_expired_accounts`); build dùng `.\mvnw.cmd`; hiện có 592 unit test + 29 IT, phủ 65,2 % dòng / 56,0 % nhánh (unit).

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Dựng web app JSP/Servlet chạy trên Tomcat 9, đủ 5 module theo đề bài giảng viên và tài liệu v4.1, qua toàn bộ gate Maven.

**Architecture:** Servlet (controller) → Service (nghiệp vụ, transaction, pattern) → DAO (JDBC + HikariCP) → MySQL. JSP chỉ render trong `WEB-INF/views`; filter lo session/role/CSRF. DB giữ trigger/procedure làm lớp bảo vệ thứ hai.

**Tech Stack:** Java 17, Maven (war), `javax.servlet-api` 4.0.1, JSTL 1.2, HikariCP, MySQL 8, SLF4J/logback, JUnit 5 + Mockito + Testcontainers.

**Spec:** `docs/superpowers/specs/2026-12-04-quan-ly-thu-vien-web-design.md`

## Global Constraints

- Java 17, Tomcat 9 ⇒ chỉ dùng `javax.servlet`; không `jakarta.*`. Descriptor để **3.1** để chạy được cả XAMPP Tomcat 8.5 trên máy demo.
- Không `System.out/err`, không `printStackTrace()`, không empty catch, không `import *`.
- Mọi SQL dùng `PreparedStatement`; không nối chuỗi SQL.
- Credential chỉ từ `DB_URL`, `DB_USER`, `DB_PASSWORD`.
- Gate phải xanh: `mvn -B validate`, `mvn -B -DskipTests compile`, `mvn -B test`, `mvn -B verify` (line ≥ 45%, branch ≥ 35%).
- Mọi thay đổi schema phải đồng bộ 3 bản: `QuanLyThuVien/database/schema.sql`, `src/main/resources/schema.sql`, `src/test/resources/schema.sql`.
- Nghiệp vụ cố định: hạn mức 3/10/5; phạt 0,5%/ngày, trần 100% giá; giữ chỗ 72 giờ; QR 120 giây dùng một lần.
- Không commit/push khi người dùng chưa yêu cầu.
- Một phiên chỉ làm **một task**; xong task thì cập nhật `.context/handoff.md`.

## Review Focus

1. Hai độc giả checkout cùng một bản sao → phải có đúng một `loan`, người sau nhận lỗi nghiệp vụ (khoá dòng `FOR UPDATE`).
2. Token QR dùng lại hoặc của người khác → bị từ chối, không tạo `loan`, không lộ token trong log.
3. Bản `RESERVED` của người khác bị mượn → chặn; đúng chủ thì hạ `AVAILABLE` rồi mượn được.
4. Gia hạn/trả khi đồng hồ lệch (trễ 1 ngày, đúng hạn, quá hạn 40 ngày) → tiền phạt đúng công thức và trần 100%.
5. Tiêu đề sách chứa `<script>` → JSP escape, không thực thi.

---

### Task 1: Build web chạy được (war + wrapper + Tomcat)

**Files:**
- Create: `mvnw`, `mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties`
- Modify: `pom.xml:10` (`jar` → `war`), dependencies servlet/JSTL
- Create: `src/main/webapp/WEB-INF/web.xml`, `src/main/webapp/index.jsp`
- Test: `src/test/java/quanlythuvien/BuildWiringTest.java`

**Interfaces:**
- Produces: artifact `target/quanlythuvien-1.0.0-SNAPSHOT.war`; context path `/quanlythuvien`.

- [ ] **Step 1:** Viết `BuildWiringTest` khẳng định `Class.forName("javax.servlet.http.HttpServlet")` và `jakarta.servlet.http.HttpServlet` **không** nạp được (đúng phía `javax`).
- [ ] **Step 2:** Chạy `mvnw.cmd -B test -Dtest=BuildWiringTest` → FAIL vì chưa có dependency servlet.
- [ ] **Step 3:** Đổi `packaging` sang `war`, thêm `javax.servlet-api:3.1.0` (provided), `jstl:1.2`, `taglibs-standard-impl`; thêm plugin `maven-war-plugin` với `failOnMissingWebXml=false`; tạo `web.xml` descriptor 3.1 và `index.jsp` redirect `/login`. Máy chưa có `mvn`: tải `apache-maven-3.9.9-bin.zip` vào `C:\Users\Lenovo\Tools\maven`, chạy `mvn -N wrapper:wrapper` để sinh `mvnw.cmd`, không sửa PATH hệ thống.
- [ ] **Step 4:** Chạy `mvnw.cmd -B test -Dtest=BuildWiringTest` và `mvnw.cmd -B -DskipTests package`; kiểm tra file `.war` tồn tại và chứa `WEB-INF/web.xml`.
- [ ] **Step 5:** Deploy tay: copy `.war` vào `C:\xampp\tomcat\webapps`, mở `http://localhost:8080/quanlythuvien/` thấy trang login tạm; ghi lại vào `README.md`.
- [ ] **Step 6:** Commit `build: chuyen sang war va them servlet api`.

### Task 2: Hết 7 lỗi Checkstyle

**Files:**
- Modify: `src/main/java/quanlythuvien/service/AuthService.java:227,234`, `src/main/java/quanlythuvien/service/QrTokenService.java:76-82,176`

**Interfaces:**
- Produces: `mvn -B validate` 0 lỗi.

- [ ] **Step 1:** Chạy `mvnw.cmd -B validate` → ghi nhận 7 lỗi MagicNumber.
- [ ] **Step 2:** Đặt hằng `private static final int PBKDF2_ITERATIONS_INDEX = 3;`… thay từng literal bằng hằng có tên đúng nghĩa (số vòng lặp, độ dài salt, mask `0xFF`).
- [ ] **Step 3:** Chạy lại `mvnw.cmd -B validate` → 0 lỗi; `mvnw.cmd -B test` vẫn xanh.
- [ ] **Step 4:** Commit `style: thay magic number bang hang so`.

### Task 3: Chốt một schema canonical

**Files:**
- Modify: `src/main/resources/schema.sql`, `src/test/resources/schema.sql`
- Test: `src/test/java/quanlythuvien/db/SchemaParityTest.java`

**Interfaces:**
- Produces: 2 file schema trong repo (main + test) giống nhau về cấu trúc; hằng đường dẫn trong test.
- Ghi chú (R1): bản canonical `QuanLyThuVien/database/schema.sql` nằm ngoài repo nên **không** đưa vào test so sánh; test chỉ so hai bản trong `src/`.

- [ ] **Step 1:** Viết test đọc `src/main/resources/schema.sql` và `src/test/resources/schema.sql`, so `CREATE TABLE`=27, `CREATE VIEW`=2, `CREATE TRIGGER`=12, `CREATE PROCEDURE`=3 và so hash sau khi bỏ dòng comment.
- [ ] **Step 2:** Chạy test → FAIL (2 bản đang lệch).
- [ ] **Step 3:** Copy bản canonical `QuanLyThuVien/database/schema.sql` đè 2 bản còn lại.
- [ ] **Step 4:** Chạy lại test → PASS; chạy `mvnw.cmd -B test`.
- [ ] **Step 5:** Commit `chore: dong bo schema 3 ban`.

### Task 4: Domain model, policy, công thức phạt

**Files:**
- Create: `model/{Role,CopyStatus,LoanStatus,FineType,PurchaseState,QrPurpose,SessionUser,Page}.java`
- Create: `service/{LibraryException,ClockProvider}.java`
- Create: `service/policy/{BorrowPolicy,StudentPolicy,LecturerPolicy,StaffPolicy}.java`
- Create: `service/fine/{FineStrategy,PerDayFineStrategy}.java`
- Test: `src/test/java/quanlythuvien/model/StatusTransitionTest.java`, `.../fine/PerDayFineStrategyTest.java`

**Interfaces:**
- Produces: `record SessionUser(String personId, String fullName, Role role)`; `int BorrowPolicy.maxBooks()`; `BigDecimal FineStrategy.calculate(BigDecimal price, long daysLate)`; `FineType` = `{OVERDUE, DAMAGE, LOST}`.
- Consumes: không.

- [ ] **Step 1:** Test chuyển trạng thái hợp lệ/không hợp lệ (`BORROWED→PENDING_INSPECTION` hợp lệ, `RETURNED→BORROWED` ném lỗi) và phạt: 10.000đ trễ 1 ngày = 50đ; trễ 400 ngày = 10.000đ (trần 100%); trễ 0 ngày = 0.
- [ ] **Step 2:** Chạy → FAIL (class chưa có).
- [ ] **Step 3:** Viết enum + `BorrowPolicy` (3/10/5) + `PerDayFineStrategy` dùng `BigDecimal`, hằng `0.005`, trần `price`.
- [ ] **Step 4:** Chạy test → PASS; `mvnw.cmd -B validate`.
- [ ] **Step 5:** Commit `feat: domain model va chinh sach muon`.

### Task 5: Đăng nhập, session, filter, CSRF

**Files:**
- Create: `web/filter/{EncodingFilter,AuthFilter,RoleFilter,CsrfFilter}.java`
- Create: `web/servlet/{LoginServlet,LogoutServlet}.java`, `web/SessionKeys.java`
- Create: `src/main/webapp/WEB-INF/views/login.jsp`, `WEB-INF/views/error/403.jsp`
- Test: `src/test/java/quanlythuvien/web/filter/{AuthFilterTest,RoleFilterTest,CsrfFilterTest}.java`

**Interfaces:**
- Consumes: `AuthService.login(username, password)`, `SessionUser`.
- Produces: session attribute `SessionKeys.USER`; `CsrfFilter` sinh attribute `csrfToken`; `RoleFilter` nhận danh sách role qua `@WebFilter` init-param hoặc annotation trên servlet.

- [ ] **Step 1:** Test `AuthFilter` chặn request chưa login (redirect `/login`, mã 302), cho qua khi có session; `RoleFilter` trả 403 khi sai role; `CsrfFilter` chặn POST thiếu token (403) và cho qua khi khớp.
- [ ] **Step 2:** Chạy → FAIL.
- [ ] **Step 3:** Viết 4 filter + 2 servlet; mật khẩu sai trả lại form kèm lỗi, không tiết lộ user tồn tại; session timeout 30 phút trong `web.xml`.
- [ ] **Step 4:** Chạy test filter → PASS; `mvnw.cmd -B validate`.
- [ ] **Step 5:** Commit `feat: dang nhap va phan quyen web`.

### Task 6: Layout, dashboard, tra cứu tài liệu (TV1 read)

**Files:**
- Create: `dao/{DocumentDao,JdbcDocumentDao}.java`, `service/CatalogService.java`
- Create: `web/servlet/{DashboardServlet,CatalogServlet,DocumentDetailServlet}.java`
- Create: `WEB-INF/views/layout/{header,footer,sidebar}.jsp`, `views/catalog/{list,detail}.jsp`, `views/dashboard.jsp`
- Test: `src/test/java/quanlythuvien/service/CatalogServiceTest.java`

**Interfaces:**
- Produces: `List<Document> search(String keyword, String categoryId, int page, int size)`; `Optional<Document> find(String id)`; `int availableCopies(String documentId)`; `Page<Document> page(...)`.
- Consumes: `DatabaseConnection.getConnection()`.

- [ ] **Step 1:** Test service với DAO giả: từ khoá rỗng trả trang 1; `availableCopies` gọi đúng documentId; tiêu đề chứa `<script>` được giữ nguyên ở service (escape là việc JSP).
- [ ] **Step 2:** Chạy → FAIL.
- [ ] **Step 3:** Viết DAO (LIKE có `ESCAPE`, phân trang `LIMIT/OFFSET`), service, 3 servlet, JSP dùng `<c:out>` cho mọi chuỗi người dùng nhập; sidebar đổi theo role; trang chi tiết hiện `classification_code` (Dewey/LoC) và link `ebook_detail` để đáp ứng mục "phân loại" + "truy cập ebook" của đề bài.
- [ ] **Step 4:** Chạy test → PASS; deploy, mở `/catalog?q=sach` thấy danh sách.
- [ ] **Step 5:** Commit `feat: layout va tra cuu tai lieu`.

### Task 7: Quản lý tài liệu, bản sao, vị trí (TV1 write)

**Files:**
- Create: `dao/{CopyDao,JdbcCopyDao,CategoryDao,JdbcCategoryDao}.java`
- Create: `service/CatalogAdminService.java`, `web/servlet/DocumentFormServlet.java`
- Create: `WEB-INF/views/catalog/form.jsp`
- Test: `src/test/java/quanlythuvien/service/CatalogAdminServiceTest.java`

**Interfaces:**
- Consumes: `CatalogService`.
- Produces: `String createDocument(DocumentForm form)`; `void updateDocument(String id, DocumentForm form)`; `String addCopy(String documentId, String barcode, String slotId)`; lỗi qua `LibraryException`.

- [ ] **Step 1:** Test: giá ≤ 0 bị từ chối; barcode trùng bị từ chối (DAO ném `DuplicateKeyException` → service đổi thành `LibraryException` có message tiếng Việt); slot vượt sức chứa trả lỗi.
- [ ] **Step 2:** Chạy → FAIL.
- [ ] **Step 3:** Viết DAO/service/servlet/JSP form; kiểm tra quyền `LIBRARIAN|ADMIN`.
- [ ] **Step 4:** Chạy test → PASS; thêm 1 tài liệu + 1 bản sao trên UI.
- [ ] **Step 5:** Commit `feat: quan ly tai lieu va ban sao`.

### Task 8: Độc giả, hồ sơ, hạn mức (TV3)

**Files:**
- Create: `dao/{PersonDao,JdbcPersonDao,ReaderDao,JdbcReaderDao}.java`
- Create: `service/ReaderService.java`, `web/servlet/{ReaderServlet,ProfileServlet}.java`
- Create: `WEB-INF/views/reader/{list,form,profile,history}.jsp`
- Test: `src/test/java/quanlythuvien/service/ReaderServiceTest.java`

**Interfaces:**
- Consumes: `BorrowPolicy`.
- Produces: `int currentLoans(String readerId)`; `int remainingQuota(String readerId)`; `boolean canBorrow(String readerId)`; `void lock(String personId, boolean locked)`.

- [ ] **Step 1:** Test: sinh viên có 3 phiếu → `remainingQuota=0`, `canBorrow=false`; thẻ khoá → `canBorrow=false` bất kể hạn mức; giảng viên 10.
- [ ] **Step 2:** Chạy → FAIL.
- [ ] **Step 3:** Viết DAO/service/servlet/JSP; lịch sử mượn đọc từ `loan` theo `reader_id`, phân trang.
- [ ] **Step 4:** Chạy test → PASS; mở hồ sơ thấy hạn mức đúng.
- [ ] **Step 5:** Commit `feat: quan ly doc gia va han muc`.

### Task 9: Mượn sách bằng QR (TV2)

**Files:**
- Create: `dao/{LoanDao,JdbcLoanDao,ReservationDao,JdbcReservationDao}.java`
- Create: `service/LoanService.java`, `web/servlet/{CheckoutServlet,ReturnServlet,InspectionServlet}.java`
- Create: `WEB-INF/views/loan/{checkout,return,inspect,list}.jsp`
- Test: `src/test/java/quanlythuvien/service/LoanServiceTest.java`

**Interfaces:**
- Consumes: `QrTokenService.consume(token, personId)`, `ReaderService.canBorrow`, `CatalogService.availableCopies`, `Clock`.
- Produces: `String checkout(String readerId, String copyId, String rawToken, String actorId)`; `void requestReturn(String loanId, String actorId)`; `void inspect(String loanId, boolean damaged, String actorId)`.

- [ ] **Step 1:** Test (Mockito + `Clock.fixed`): token sai → `LibraryException("Mã QR không hợp lệ")`, không insert; hết hạn mức → lỗi; bản sao `RESERVED` của người khác → lỗi; của đúng chủ → gọi `promoteToAvailable` rồi insert; checkout thành công trả `loanId`.
- [ ] **Step 2:** Chạy → FAIL.
- [ ] **Step 3:** Viết service theo transaction: `SELECT ... FOR UPDATE` bản sao → kiểm reservation → cập nhật trạng thái → insert `loan`; trigger DB là chốt cuối. Servlet checkout nhận `copyId` + `token`, hiển thị lỗi tại chỗ. Ở task này `inspect` chỉ đổi trạng thái sang `RETURNED`/`DAMAGED`; việc tính phạt nối vào ở Task 11.
- [ ] **Step 4:** Chạy test → PASS; `mvnw.cmd -B verify`.
- [ ] **Step 5:** Commit `feat: muon sach bang QR`.

### Task 10: Đặt trước và hết hạn 72 giờ

**Files:**
- Modify: `service/LoanService.java` (dùng `Clock` chung)
- Create: `service/ReservationService.java`, `web/servlet/ReservationServlet.java`, `web/AppContextListener.java`
- Create: `WEB-INF/views/reservation/list.jsp`
- Test: `src/test/java/quanlythuvien/service/ReservationServiceTest.java`

**Interfaces:**
- Produces: `void place(String readerId, String documentId)`; `void cancel(String reservationId, String actorId)`; `int expireHolds()` (gọi `sp_expire_reservation_holds()`); `holdExpiresAt = now + 72h`.

- [ ] **Step 1:** Test: đặt khi còn bản → lỗi "Còn bản, không cần đặt"; đặt khi hết bản → `PENDING`, `hold_expires_at = clock+72h`; quá 72h → `EXPIRED`.
- [ ] **Step 2:** Chạy → FAIL.
- [ ] **Step 3:** Viết service + servlet + listener chạy `expireHolds()` mỗi 5 phút bằng `ScheduledExecutorService` (daemon, shutdown trong `contextDestroyed`); thêm nút admin gọi tay.
- [ ] **Step 4:** Chạy test → PASS.
- [ ] **Step 5:** Commit `feat: dat truoc va het han giu cho`.

### Task 11: Phạt, thu/miễn phạt, gia hạn

**Files:**
- Create: `dao/{FineDao,JdbcFineDao}.java`, `service/{FineService,AuditService}.java`, `web/servlet/FineServlet.java`
- Modify: `service/LoanService.java` (`inspect` gọi `FineService.assess`, thêm `renew`), `src/main/webapp/WEB-INF/views/loan/list.jsp`
- Test: `src/test/java/quanlythuvien/service/{FineServiceTest,RenewTest}.java`

**Interfaces:**
- Consumes: `FineStrategy`, `Clock`, `LoanDao`.
- Produces: `void assess(String loanId, LocalDate returnedOn)`; `void pay(String fineId, String actorId)`; `void waive(String fineId, String reason, String actorId)`; `void renew(String loanId, String actorId)`.

- [ ] **Step 1:** Test: trễ 1 ngày → 50đ trên giá 10.000đ; trễ 400 ngày → 10.000đ; `renew` quá `max_renewals` → lỗi; còn phạt chưa trả → lỗi; có reservation `PENDING` → lỗi.
- [ ] **Step 2:** Chạy → FAIL.
- [ ] **Step 3:** Viết service/DAO/servlet/JSP; `waive` bắt buộc lý do, ghi `audit_log` qua `AuditService`.
- [ ] **Step 4:** Chạy test → PASS.
- [ ] **Step 5:** Commit `feat: phat va gia han`.

### Task 12: Mua sắm (TV4)

**Files:**
- Create: `dao/{SupplierDao,JdbcSupplierDao,PurchaseOrderDao,JdbcPurchaseOrderDao}.java`
- Create: `service/ProcurementService.java`, `web/servlet/PurchaseServlet.java`
- Create: `WEB-INF/views/purchase/{list,form,detail}.jsp`
- Test: `src/test/java/quanlythuvien/service/ProcurementServiceTest.java`

**Interfaces:**
- Produces: `String createDraft(String supplierId, List<Item> items)`; `void submit(String id)`; `void approve(String id)`; `void receive(String id, String actorId)`; `void cancel(String id)`; `PurchaseState` chuyển trạng thái hợp lệ.

- [ ] **Step 1:** Test: `DRAFT→APPROVED` trực tiếp bị chặn; `RECEIVED` sinh đúng số `document_copy`; vượt ngân sách năm → lỗi; huỷ sau `RECEIVED` bị chặn.
- [ ] **Step 2:** Chạy → FAIL.
- [ ] **Step 3:** Viết DAO/service/servlet/JSP; `receive` là transaction: cập nhật đơn → insert bản sao → cộng `budget.spent`.
- [ ] **Step 4:** Chạy test → PASS.
- [ ] **Step 5:** Commit `feat: mua sam va nhap hang`.

### Task 13: Báo cáo, dashboard, thông báo (TV5)

**Files:**
- Create: `dao/{ReportDao,JdbcReportDao}.java`, `service/ReportService.java`, `service/NotificationCenter.java`
- Create: `web/servlet/ReportServlet.java`, `WEB-INF/views/report/{index,top-books,overdue,active-readers,inventory}.jsp`
- Test: `src/test/java/quanlythuvien/service/{ReportServiceTest,NotificationCenterTest}.java`

**Interfaces:**
- Produces: `List<TopBook> topBooks(int limit)`; `List<OverdueLoan> overdue()`; `List<ActiveReader> activeReaders(int limit)`; `List<InventoryRow> inventory()`; `NotificationCenter.subscribe(LibraryObserver)`/`publish(Notification)`.

- [ ] **Step 1:** Test: `publish` gọi mọi observer đã đăng ký; một observer ném lỗi không chặn observer khác; `overdue()` tính cả `BORROWED` quá hạn theo `Clock`.
- [ ] **Step 2:** Chạy → FAIL.
- [ ] **Step 3:** Viết DAO/service/servlet/JSP; báo cáo có phân trang và xuất CSV đơn giản.
- [ ] **Step 4:** Chạy test → PASS.
- [ ] **Step 5:** Commit `feat: bao cao va thong bao`.

### Task 14: Integration test, seed, CI

**Files:**
- Create: `src/test/java/quanlythuvien/dao/LoanDaoIT.java`, `.../FineDaoIT.java`, `.../ReservationDaoIT.java`
- Modify: `pom.xml` (Failsafe cho `*IT`), `.github/workflows/ci.yml`
- Create: `docs/test-data.md`
- Test: chính các IT trên.

**Interfaces:**
- Consumes: schema canonical, `DB_*` env.
- Produces: `mvn verify` chạy unit; `mvn verify -Pit` chạy integration trên Testcontainers.

- [ ] **Step 1:** Viết IT: checkout đồng thời 2 thread cùng bản sao → 1 thành công; token dùng lại → thất bại; trả trễ sinh `fine_record` đúng số ngày; hết hạn giữ chỗ đổi `EXPIRED`.
- [ ] **Step 2:** Chạy `mvnw.cmd -B verify` local (không Docker) → IT bị loại, unit xanh.
- [ ] **Step 3:** Thêm profile `it` + Failsafe; cập nhật CI chạy `mvn -B verify -Pit`.
- [ ] **Step 4:** Viết `docs/test-data.md`: 12 ca kiểm thử (mã, dữ liệu vào, kỳ vọng, kết quả).
- [ ] **Step 5:** Commit `test: integration test va bo du lieu kiem thu`.

### Task 15: Báo cáo, biểu đồ, demo, README

**Files:**
- Create: `docs/bao-cao.md`, `docs/demo-script.md`
- Create: `docs/diagrams/{activity-checkout,sequence-checkout,component,deployment}.html` (+ `.png`)
- Modify: `README.md`
- Tool: Word COM để xuất `docs/bao-cao.docx`.

**Interfaces:**
- Consumes: mọi task trước.
- Produces: bộ nộp đủ theo đề bài (source, test data, báo cáo).

- [ ] **Step 1:** Vẽ 4 biểu đồ còn thiếu bằng archify, xuất PNG, cập nhật `docs/diagrams/README.md`.
- [ ] **Step 2:** Viết `docs/bao-cao.md` đủ 7 mục đề bài, chèn ảnh biểu đồ, bảng ca kiểm thử.
- [ ] **Step 3:** Xuất `.docx` bằng Word COM; mở kiểm tra ảnh và bảng không vỡ.
- [ ] **Step 4:** Viết `demo-script.md` 7 bước + README hướng dẫn NetBeans/Tomcat và tài khoản demo.
- [ ] **Step 5:** Chạy `mvnw.cmd -B verify` lần cuối, chụp log, commit `docs: bao cao va demo`.
