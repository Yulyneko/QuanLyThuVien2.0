# Báo cáo đồ án — Hệ thống quản lý thư viện QuanLyThuVien

Sinh viên thực hiện: **[Họ tên] — [MSSV]**
Môn học: Lập trình hướng đối tượng với Java
Giảng viên hướng dẫn: **[Họ tên giảng viên]**
Thời điểm hoàn thành: 12/2026

## 1. Phát biểu và mô tả bài toán

### 1.1. Bối cảnh

Thư viện của một trường đại học đang quản lý khoảng vài nghìn bản sách, tạp chí, giáo trình điện tử và báo cáo nghiên cứu. Công việc hằng ngày gồm: ghi nhận bạn đọc mượn/trả sách, xử lý sách trả muộn hoặc hư hỏng, giữ chỗ trước cho bạn đọc, nhập sách mới từ nhà cung cấp và lập báo cáo thống kê cho ban giám hiệu.

Cách làm hiện tại là sổ theo dõi giấy kết hợp vài bảng tính Excel rời rạc. Cách làm này bộc lộ bốn vấn đề:

- **Không kiểm soát được tranh chấp**: hai thủ thư có thể cùng cho mượn một bản sao duy nhất, hoặc cùng thu một khoản phạt.
- **Không có ràng buộc nghiệp vụ**: hạn mức mượn, thời hạn giữ chỗ, mức phạt trần đều do người làm tự nhớ, dẫn tới áp dụng không thống nhất.
- **Không truy vết được**: khi cần biết ai đã miễn phạt cho ai, không có bản ghi đáng tin cậy.
- **Báo cáo chậm và sai lệch**: mỗi lần lập báo cáo phải đếm tay trên nhiều tệp.

Bài toán đặt ra là xây dựng một **ứng dụng web quản lý thư viện** thay thế quy trình giấy tờ, trong đó mọi ràng buộc nghiệp vụ quan trọng được kiểm tra ở tầng ứng dụng **và** được bảo vệ lần thứ hai bằng ràng buộc/trigger của cơ sở dữ liệu.

### 1.2. Phạm vi chức năng

Đồ án triển khai năm module nghiệp vụ, mỗi module có một luồng chính hoàn chỉnh từ giao diện tới cơ sở dữ liệu:

| Mã | Module | Nội dung chính |
|----|--------|----------------|
| TV1 | Danh mục và kho | Quản lý tài liệu (sách, tạp chí, ebook, báo cáo), tác giả, nhà xuất bản, khu kệ – kệ – ô kệ; tạo và theo dõi bản sao vật lý |
| TV2 | Mượn – trả – đặt trước | Lập phiếu mượn tại quầy, tự lấy sách bằng mã QR, trả sách, hậu kiểm tình trạng, giữ chỗ trước, xử lý hết hạn giữ |
| TV3 | Bạn đọc và tài khoản | Hồ sơ bạn đọc, phân quyền ba vai trò, đăng nhập/đăng xuất, đổi mật khẩu, khoá tài khoản |
| TV4 | Phạt và mua sắm | Tính phạt trễ/hư hỏng/mất, thu phạt, miễn phạt có lý do, lập đơn mua, duyệt đơn, nhận hàng và trừ ngân sách |
| TV5 | Báo cáo và nhật ký | Báo cáo tồn kho, lượt mượn, sách quá hạn, top tài liệu; xuất CSV; ghi nhật ký thao tác và thông báo |

### 1.3. Tác nhân và quyền hạn

| Tác nhân | Vai trò trong hệ thống | Quyền chính |
|----------|------------------------|-------------|
| Khách (chưa đăng nhập) | `visitor` | Xem trang chủ, tra cứu danh mục, xem chi tiết tài liệu |
| Bạn đọc | `READER` | Xem hồ sơ, phiếu mượn, phạt của mình; đặt trước; tự trả sách; đổi mật khẩu |
| Thủ thư | `LIBRARIAN` | Quản lý tài liệu, bạn đọc, mượn/trả/hậu kiểm, thu phạt, lập đơn mua, xem báo cáo |
| Quản trị | `ADMIN` | Toàn bộ quyền của thủ thư, thêm quyền miễn phạt, duyệt đơn mua, chạy tác vụ hết hạn giữ chỗ |

Quyền được kiểm tra ở hai lớp: `RoleFilter` chặn theo tiền tố đường dẫn (`/admin/*`, `/librarian/*`, `/reader/*`), và từng servlet kiểm tra lại vai trò khi thao tác nghiệp vụ nhạy cảm (ví dụ miễn phạt bắt buộc `ADMIN`).

### 1.4. Yêu cầu chức năng

| Nhóm | Yêu cầu |
|------|---------|
| Tra cứu | Tìm tài liệu theo từ khoá, lọc theo loại, xem tình trạng còn/hết bản sao, xem vị trí kệ |
| Mượn | Lập phiếu mượn theo mã bạn đọc + mã vạch bản sao; kiểm tra hạn mức, nợ phạt, thẻ hết hạn, tài liệu đang bị giữ cho người khác |
| Tự lấy sách | Sinh mã QR ngắn hạn cho bản sao đang giữ chỗ; bạn đọc quét mã để nhận sách mà không cần thủ thư |
| Trả | Ghi nhận trả, tính phạt trễ theo số ngày và phần trăm giá bìa, chuyển bản sao sang `PENDING_INSPECTION` |
| Hậu kiểm | Thủ thư đánh giá tình trạng: tốt (về `AVAILABLE`), hư hỏng nhẹ/nặng (tạo phạt hỏng), mất sách (bản sao sang `LOST`, tạo phạt 110% giá trị) |
| Đặt trước | Giữ chỗ cho bạn đọc khi hết bản sao; hàng đợi FIFO; hạn giữ 72 giờ; hết hạn thì nhường cho người kế tiếp |
| Phạt | Sinh phạt tự động khi trả trễ/hư hỏng/mất; thu phạt một lần; miễn phạt phải có lý do và ghi nhật ký |
| Mua sắm | Lập đơn nhiều dòng, duyệt đơn, nhận hàng sinh bản sao mới, trừ ngân sách, kiểm tra sức chứa ô kệ |
| Báo cáo | Bốn báo cáo tổng hợp, xuất CSV tải về, giới hạn số dòng và chống công thức độc hại |
| An toàn | Mật khẩu băm PBKDF2, chống CSRF trên mọi form POST, chống XSS bằng escape khi hiển thị, SQL tham số hoá |

### 1.5. Yêu cầu phi chức năng

- **Nền tảng**: Java 17 (source/target 17), Servlet 3.1 (`javax.servlet`), đóng gói WAR, chạy trên Tomcat 8.5 hoặc 9, cơ sở dữ liệu MariaDB/MySQL 10.x.
- **Nhất quán dữ liệu**: nghiệp vụ mượn và nhận hàng phải chạy trong **một transaction**; lỗi ở bất kỳ bước nào thì không để lại bản ghi dở dang.
- **Đồng thời**: hai yêu cầu mượn cùng một bản sao chỉ được một yêu cầu thành công; dùng khoá bi quan (`SELECT ... FOR UPDATE`) thay vì kiểm tra rồi mới ghi.
- **Bảo mật**: không lưu mật khẩu thô, không nối chuỗi SQL, không tin dữ liệu từ form, mọi thay đổi trạng thái phải qua POST kèm CSRF token.
- **Chất lượng mã**: build phải qua Checkstyle, SpotBugs, PMD và ngưỡng phủ kiểm thử JaCoCo; không có `System.out`, không `catch` rỗng, không `import *`.
- **Khả năng kiểm chứng**: có bộ kiểm thử tự động chạy trong CI với MariaDB thật, và bộ dữ liệu kiểm thử thủ công cho báo cáo.

## 2. Phân tích

Phần phân tích dùng bốn loại biểu đồ UML: use case, lớp, hoạt động và tuần tự; kèm ba biểu đồ trạng thái cho các thực thể có vòng đời phức tạp.

### 2.1. Biểu đồ use case

![Hình 1. Bản đồ use case — 28 use case gom thành 6 chặng](diagrams/usecase-workflow.png)

Hệ thống có 28 use case, chia sáu chặng theo trình tự làm việc thực tế: đăng nhập, tài khoản và danh mục, tra cứu, mượn/tự lấy bằng QR, trả và hậu kiểm, cuối cùng là phạt – mua sắm – báo cáo. Cách gom theo chặng giúp thấy ngay hai điểm có nhánh quyết định phức tạp nhất:

- **Chặng mượn**: một yêu cầu mượn có thể bị từ chối vì bảy lý do khác nhau (thẻ hết hạn, vượt hạn mức, còn nợ phạt, bản sao không sẵn sàng, tài liệu đang giữ cho người khác, mã QR sai hoặc hết hạn, tài khoản bị khoá).
- **Chặng trả**: sau khi trả, bản sao chưa về ngay trạng thái sẵn sàng mà đi qua bước hậu kiểm, nơi phát sinh phạt hư hỏng hoặc mất.

Ba tác nhân có mặt ở các chặng khác nhau; chỉ thủ thư và quản trị mới đi tới nhánh mua sắm, còn bạn đọc dừng ở nhóm use case tự phục vụ (tra cứu, đặt trước, tự trả, xem phạt).

### 2.2. Biểu đồ lớp

![Hình 2. Biểu đồ lớp miền — 42 kiểu, chia theo tầng và theo loại tài liệu](diagrams/class-diagram.png)

Biểu đồ lớp gồm 42 kiểu: 32 lớp cụ thể, 2 lớp trừu tượng, 3 interface và 5 enum. Ba quyết định thiết kế đáng chú ý:

1. **Kế thừa cho loại tài liệu, không dùng cột rỗng.** `DocumentItem` là lớp cơ sở giữ các thuộc tính chung (nhan đề, năm, ngôn ngữ, giá bìa). Bốn lớp con `BookDetail`, `MagazineDetail`, `EbookDetail`, `ResearchReportDetail` giữ thuộc tính riêng (số trang, kỳ phát hành, định dạng tệp, mã đề tài). Nhờ vậy không có tình trạng nửa số cột luôn rỗng như khi dồn mọi loại vào một bảng.
2. **Tách bản sao khỏi tài liệu.** `DocumentItem` mô tả *nhan đề*; `DocumentCopy` mô tả *bản sao vật lý* với mã vạch riêng và vòng đời riêng. Mượn sách là thao tác trên bản sao, không phải trên nhan đề — đây là điểm mà thiết kế kiểu "mỗi sách một dòng" thường làm sai.
3. **Enum thay cho chuỗi trạng thái.** `CopyStatus`, `LoanStatus`, `FineType`, `ReservationStatus`, `QrPurpose` đều là enum, nên trình biên dịch chặn được lỗi chính tả trạng thái và các chuyển trạng thái được kiểm tra tập trung.

Các quan hệ nhiều-nhiều được chuẩn hoá thành bảng trung gian có ngữ nghĩa: `document_author` (tài liệu – tác giả) và `purchase_order_item` (đơn mua – tài liệu).

### 2.3. Biểu đồ hoạt động — luồng mượn sách tại quầy

![Hình 3. Luồng hoạt động của nghiệp vụ mượn sách tại quầy](diagrams/activity-checkout.png)

Luồng mượn gồm tám bước và là luồng duy nhất trong đồ án cần transaction ghi trên ba bảng:

1. Thủ thư mở form mượn; form hiển thị sẵn danh sách bản sao đang sẵn sàng.
2. Thủ thư nhập mã bạn đọc và mã vạch bản sao.
3. `CheckoutServlet` kiểm tra dữ liệu form (bắt buộc, định dạng, độ dài) và CSRF token, sau đó gọi `LoanService.checkout`.
4. Service mở transaction, **khoá bản sao** bằng `SELECT ... FOR UPDATE` và kiểm tra trạng thái `AVAILABLE`.
5. **Khoá bản ghi bạn đọc** cùng cách, rồi kiểm tra thẻ còn hiệu lực, tài khoản không bị khoá, số sách đang mượn chưa vượt hạn mức, không còn nợ phạt.
6. Nếu bạn đọc có đặt trước đang chờ đúng tài liệu này, đánh dấu đặt trước là `FULFILLED`; nếu bản sao đang bị giữ cho người khác thì từ chối.
7. Ghi phiếu mượn, đổi bản sao sang `ON_LOAN`, ghi nhật ký, commit.
8. Servlet đặt thông báo thành công và chuyển hướng về danh sách phiếu mượn (POST–Redirect–GET để tránh gửi lại form khi tải lại trang).

Nhánh từ chối nằm ở bước 4–6. Điểm quan trọng: **mọi nhánh từ chối đều thoát khỏi transaction bằng rollback**, nên không có trường hợp bản sao bị đổi trạng thái mà phiếu mượn không được tạo.

### 2.4. Biểu đồ tuần tự — mượn sách

![Hình 4. Biểu đồ tuần tự của một lần mượn sách thành công](diagrams/sequence-checkout.png)

Biểu đồ tuần tự làm rõ ranh giới transaction và thứ tự khoá:

| Bước | Thông điệp | Ghi chú |
|------|-----------|---------|
| 1 | `CheckoutServlet.doPost` → `LoanService.checkout` | Servlet chỉ lo đọc form, không chứa nghiệp vụ |
| 2 | `LoanService` → `LoanDao.inTransaction` | Toàn bộ phần còn lại chạy trên một `Connection` |
| 3 | `lockCopy(documentCopyId)` | `SELECT ... FOR UPDATE` trên `document_copy` |
| 4 | `lockReader(personId)` | `SELECT ... FOR UPDATE` trên `person` |
| 5 | `findPendingReservation(documentId)` | Xác định người đang giữ chỗ hợp lệ |
| 6 | `promoteToAvailable` / cập nhật đặt trước | Chỉ chạy khi có đặt trước khớp |
| 7 | `insertLoan`, `updateCopyStatus` | Ghi phiếu và đổi trạng thái bản sao |
| 8 | commit, phát sự kiện thông báo | Sự kiện phát sau commit để không báo tin cho giao dịch đã huỷ |

Thứ tự khoá **bản sao trước, bạn đọc sau** được giữ nhất quán ở mọi luồng (mượn, trả, tự lấy QR) để tránh deadlock chéo.

### 2.5. Biểu đồ trạng thái

![Hình 5. Vòng đời bản sao tài liệu](diagrams/lifecycle-document-copy.png)

Bản sao đi qua tám trạng thái. Hai điểm cần lưu ý: bản sao `RESERVED` chỉ chuyển sang `ON_LOAN` khi đúng người đang giữ chỗ nhận sách; và `PENDING_INSPECTION` là trạng thái bắt buộc sau khi trả, không được nhảy thẳng về `AVAILABLE` — chính bước này tạo cơ hội ghi nhận hư hỏng.

![Hình 6. Vòng đời phiếu mượn](diagrams/lifecycle-loan.png)

Phiếu mượn đi từ `BORROWED` sang `OVERDUE` khi quá hạn — trạng thái được làm mới mỗi lần mở danh sách phiếu mượn hoặc báo cáo — rồi `PENDING_INSPECTION`, cuối cùng là `RETURNED` — hoặc `LOST` khi mất sách. Bản sao của phiếu đó về `AVAILABLE`, `DAMAGED` hoặc `LOST`; mất sách tạo phạt `LOST` bằng 110% giá trị, còn phạt trễ là 0,5% giá bìa mỗi ngày, trần 100% giá trị tài liệu để tránh khoản phạt vô lý.

![Hình 7. Vòng đời mã QR tự lấy sách](diagrams/lifecycle-qr-token.png)

Mã QR chỉ tồn tại 120 giây, dùng một lần, và chỉ lưu **hash SHA-256** trong cơ sở dữ liệu. Trạng thái `REVOKED` dự phòng cho trường hợp thủ thư huỷ yêu cầu giữ chỗ trước khi mã được dùng.

## 3. Thiết kế

### 3.1. Kiến trúc tổng thể

![Hình 8. Biểu đồ thành phần — kiến trúc N-Tier của hệ thống](diagrams/component.png)

Ứng dụng theo kiến trúc **N-Tier** với bốn tầng và một chuỗi filter đứng trước tất cả:

| Tầng | Thành phần | Trách nhiệm | Không được làm |
|------|-----------|-------------|----------------|
| Trình bày | 27 trang JSP trong `WEB-INF/views` | Hiển thị, định dạng, escape dữ liệu | Không gọi DAO, không chứa nghiệp vụ |
| Điều khiển | 16 servlet | Đọc và kiểm tra dữ liệu form, gọi service, chọn view, đặt flash message | Không viết SQL, không tự quyết định luật nghiệp vụ |
| Nghiệp vụ | 19 lớp trong gói `service` | Kiểm tra luật nghiệp vụ, phối hợp nhiều DAO, quyết định commit/rollback | Không biết gì về `HttpServletRequest` |
| Dữ liệu | 14 lớp `Jdbc*Dao` + interface | SQL, ánh xạ `ResultSet` sang record, quản lý transaction | Không ném ngoại lệ servlet, không định dạng hiển thị |

Chuỗi filter gồm bốn bước cố định: `EncodingFilter` (UTF-8 cho cả request và response) → `AuthFilter` (chặn người chưa đăng nhập) → `RoleFilter` (chặn theo vai trò và tiền tố đường dẫn) → `CsrfFilter` (kiểm tra token trên mọi POST). Nhờ đặt ở filter, ba kiểm tra an toàn này không thể bị một servlet mới quên.

### 3.2. Biểu đồ triển khai

![Hình 9. Biểu đồ triển khai — máy khách, máy chủ ứng dụng và máy chủ CSDL](diagrams/deployment.png)

Hệ thống chạy trên ba nút:

- **Máy khách**: trình duyệt, không cài đặt gì thêm, giao tiếp HTTP với context `/quanlythuvien`.
- **Máy chủ ứng dụng**: Tomcat 8.5/9 với JDK 17, chứa `quanlythuvien.war`; WAR mang theo driver JDBC và HikariCP. Cấu hình kết nối lấy từ biến môi trường `DB_URL`, `DB_USER`, `DB_PASSWORD` nên cùng một WAR chạy được ở nhiều môi trường.
- **Máy chủ CSDL**: MariaDB 10.x tại `127.0.0.1:3307`, schema `thuvien`.

Ngoài môi trường chạy thật, biểu đồ còn ghi nhánh **CI**: GitHub Actions dựng một container MariaDB (`:3306`) rồi chạy `mvn verify -Pit` để kiểm thử tích hợp trên CSDL thật, không phụ thuộc máy cá nhân.

### 3.3. Thiết kế cơ sở dữ liệu

Schema gồm **27 bảng, 2 view, 3 procedure và 12 trigger**, chia theo module:

| Nhóm | Bảng |
|------|------|
| Danh mục (TV1) | `category`, `author`, `publisher`, `document_item`, `document_author`, bốn bảng chi tiết `book_detail`, `magazine_detail`, `ebook_detail`, `research_report_detail` |
| Kho (TV1) | `zone`, `shelf`, `slot`, `document_copy`, `loan_policy` |
| Mượn – trả (TV2) | `loan`, `reservation`, `qr_token` |
| Bạn đọc (TV3) | `person`, `reader_detail`, `librarian_detail` |
| Phạt – mua sắm (TV4) | `fine_record`, `supplier`, `purchase_order`, `purchase_order_item`, `budget` |
| Nhật ký (TV5) | `notification_log`, `audit_log` |

Ba quyết định ở mức CSDL đáng nêu:

1. **Ràng buộc `CHECK` được kiểm tra thật** (MySQL 8.0.16+/MariaDB 10.2+): số lượng đơn mua `> 0`, `days_late >= 0`, `amount >= 0`, `budget.spent_amount <= total_amount`, `hold_expires_at > reservation_date`.
2. **Trigger là lớp bảo vệ cuối**: 12 trigger kiểm tra sức chứa ô kệ, chặn mượn bản sao không sẵn sàng, chặn dùng lại QR token, tính phạt trễ, và ghi `audit_log` cho các thao tác nhạy cảm. Trigger không thay thế kiểm tra ở service — nó chỉ bảo đảm dữ liệu không thể sai kể cả khi có công cụ khác ghi trực tiếp.
3. **View cho truy vấn đọc**: `v_document_availability` tổng hợp số bản sao sẵn sàng theo tài liệu; `v_copy_location` ghép bản sao với ô kệ để hiển thị "kệ nào, ô nào" mà không lặp join ở tầng Java.

### 3.4. Mẫu thiết kế áp dụng

| Mẫu | Vị trí trong mã nguồn | Lý do áp dụng |
|-----|------------------------|----------------|
| MVC | Servlet (Controller) – JSP (View) – record model (Model) | Tách hiển thị khỏi nghiệp vụ; sửa giao diện không đụng luật |
| N-Tier | `web` → `service` → `dao` → CSDL | Thay cách lưu trữ chỉ cần thay lớp DAO |
| DAO | 14 lớp `Jdbc*Dao` cài đặt interface tương ứng | Cô lập toàn bộ SQL vào một chỗ, service không thấy JDBC |
| Singleton (mức tiến trình) | `DatabaseConnection` giữ một `HikariDataSource` duy nhất, tạo trong `AppContextListener` | Một pool cho cả ứng dụng; đóng đúng lúc khi context bị huỷ |
| Observer | `LibraryObserver` + `NotificationCenter` | Thêm kênh thông báo (email, log, màn hình) mà không sửa `LoanService` |
| Strategy | `ClockProvider` được tiêm vào service | Kiểm thử được nghiệp vụ phạt theo thời gian mà không chờ đồng hồ thật |
| Template Method | `JdbcLoanDao.inTransaction(Work<T>)` | Transaction mở/commit/rollback ở một chỗ, phần biến thiên nằm trong callback |
| DTO bất biến | Record trong gói `model` | Không thể sửa dữ liệu giữa các tầng; an toàn khi truyền cho JSP |

### 3.5. Cơ chế transaction và khoá

Điểm khó nhất của đồ án không phải giao diện mà là **tính nhất quán khi có hai người thao tác cùng lúc**. Thiết kế chọn khoá bi quan thay vì kiểm tra rồi mới ghi:

- Mọi luồng thay đổi trạng thái bản sao đều mở transaction ở tầng DAO, khoá bản sao trước (`SELECT ... FOR UPDATE` trên `document_copy`), rồi mới khoá bạn đọc (`person`), sau đó mới đọc các dữ liệu phụ (phiếu đang mở, đặt trước, nợ phạt).
- Thứ tự khoá cố định **bản sao → bạn đọc** ở cả ba luồng mượn, trả và tự lấy QR, nên không xảy ra chu trình chờ nhau.
- Token QR được tiêu thụ trên **cùng connection** với phiếu mượn: nếu ghi phiếu thất bại thì token vẫn còn hiệu lực cho lần sau, còn nếu thành công thì token chuyển `USED` ngay trong transaction đó.
- Thông báo chỉ phát **sau khi commit**, tránh trường hợp người dùng nhận tin "mượn thành công" trong khi giao dịch đã rollback.

## 4. Mô tả cài đặt và hướng dẫn sử dụng

### 4.1. Công nghệ và quy mô mã nguồn

| Hạng mục | Giá trị |
|----------|---------|
| Ngôn ngữ / nền tảng | Java 17, Servlet 3.1 (`javax.servlet`) |
| Build | Maven 3.9.9 qua Maven Wrapper (`mvnw.cmd`), đóng gói WAR |
| Máy chủ | Tomcat 8.5.96 (XAMPP) hoặc Tomcat 9 |
| CSDL | MariaDB 10.x / MySQL 8.0.16+, HikariCP làm pool |
| Thư viện | SLF4J + Logback (log), JUnit 5 + Mockito (test), không dùng framework web ngoài Servlet API |
| Tệp Java | 122 tệp trong `src/main/java`, 48 tệp test |
| Trang JSP | 27 trang trong `WEB-INF/views` (không truy cập trực tiếp được) + `index.jsp` chuyển hướng ở gốc |
| Servlet / Service / DAO | 16 servlet / 19 lớp trong `service` / 14 lớp `Jdbc*Dao` |

Toàn bộ ứng dụng **không dùng annotation servlet** mà khai báo trong `web.xml` (descriptor 3.1). Cách này giữ cho cấu hình đường dẫn nằm một chỗ, dễ đối chiếu với danh sách servlet, và không phụ thuộc vào annotation scanning của container.

### 4.2. Cấu trúc mã nguồn

```
src/main/java/quanlythuvien/
├── model/        record bất biến: DocumentItem, DocumentCopy, Loan, FineRow, ...
├── dao/          14 lớp Jdbc*Dao + interface + TransactionSupport
├── service/      AuthService, LoanService, FineService, ReservationService,
│                 ProcurementService, ReportService, QrTokenService, ...
├── util/         DatabaseConnection (HikariCP), Barcodes, PasswordHasher
└── web/
    ├── filter/   Encoding → Auth → Role → Csrf
    ├── servlet/  16 servlet điều khiển
    └── AppContextListener.java   dựng pool, đóng pool khi tắt
src/main/webapp/
├── WEB-INF/web.xml, WEB-INF/views/**.jsp
└── assets/       CSS dùng chung (theme.css); font tải từ Google Fonts, có font dự phòng
src/main/resources/schema.sql     schema canonical (27 bảng)
docs/seed-data.sql                dữ liệu mẫu cho demo
```

### 4.3. Cài đặt từ đầu

```powershell
# 1. Nạp schema và dữ liệu mẫu (MariaDB XAMPP ở cổng 3307)
mysql -h 127.0.0.1 -P 3307 -u root < src\main\resources\schema.sql
mysql -h 127.0.0.1 -P 3307 -u root < docs\seed-data.sql

# 2. Kiểm tra chất lượng và kiểm thử
.\mvnw.cmd -B clean verify

# 3. Đóng gói WAR
.\mvnw.cmd -B -DskipTests package

# 4. Triển khai lên Tomcat
Copy-Item target\quanlythuvien.war C:\xampp\tomcat\webapps\quanlythuvien.war
C:\xampp\tomcat\bin\startup.bat

# 5. Mở http://localhost:8080/quanlythuvien/
```

Biến môi trường tuỳ chọn: `DB_URL`, `DB_USER`, `DB_PASSWORD` (mặc định `jdbc:mysql://localhost:3307/thuvien`, `root`, rỗng). Không có thông tin đăng nhập nào bị viết cứng trong mã nguồn.

Đồ án dùng Maven làm hệ thống build duy nhất nhưng vẫn mở và chạy trực tiếp trong NetBeans: `File → Open Project` trỏ vào thư mục gốc (NetBeans nhận `pom.xml`), gắn Tomcat 8.5/9 trong `Services → Servers`, đặt context path `/quanlythuvien` rồi bấm `Run`. NetBeans gọi `mvn package` và deploy WAR, không cần tạo project Ant riêng; toàn bộ cấu hình biên dịch (Java 17, `-Xlint`, Checkstyle/SpotBugs/PMD/JaCoCo) nằm trong `pom.xml` nên IDE và dòng lệnh cho cùng kết quả.

### 4.4. Tài khoản dùng thử

| Tài khoản | Mật khẩu | Vai trò |
|-----------|----------|---------|
| `admin` | `123456` | Quản trị (duyệt đơn mua, miễn phạt) |
| `librarian1` | `123456` | Thủ thư |
| `reader1` … `reader5` | `123456` | Bạn đọc |

Mật khẩu được lưu dưới dạng `pbkdf2_sha256$<iterations>$<saltB64>$<hashB64>` với 600.000 vòng lặp cho tài khoản tạo mới trong ứng dụng; các hash mẫu dùng 210.000 vòng nhưng vẫn xác thực được vì số vòng lặp được đọc từ chính hash.

### 4.5. Giao diện và hệ thống thiết kế

Bộ giao diện được làm lại theo hướng **phòng đọc thư viện**: nền giấy ngà, mảng gỗ mahogany ở thanh trên và nhãn đồng thau cho tiêu đề, chữ tiêu đề dùng serif Cormorant Garamond, chữ nội dung dùng Crimson Pro. Toàn bộ 27 trang giao diện chỉ dùng một tệp `assets/css/theme.css` với biến CSS dùng chung, không có style nội tuyến.

Ảnh nền là ảnh chụp thật của bốn thư viện (Thư viện Quốc hội Hoa Kỳ, tu viện Strahov, Đại học Yale, Đại học Graz), giấy phép public domain hoặc CC, ghi nguồn ở `docs/ui/CREDITS.md` và ngay dưới trang đăng nhập. Mỗi ảnh được phủ một lớp gradient mahogany để chữ trắng vẫn đạt tương phản AA, kể cả trên vùng ảnh sáng nhất.

| Hạng mục | Giá trị | Ghi chú |
|----------|---------|---------|
| Bố cục | App shell: thanh trên + điều hướng trái + vùng nội dung | Điều hướng đổi thành thanh ngang cuộn được ở màn hình ≤ 960px |
| Màu nhấn | `#7C2D12` (mahogany), `#8A6A1F` (đồng thau), `#1E4F3C` (xanh thư viện) | Mọi cặp chữ/nền đạt WCAG AA ≥ 4,5:1 (đo bằng công thức độ tương phản) |
| Chữ | Cormorant Garamond (tiêu đề), Crimson Pro (nội dung), cỡ gốc 16px, line-height 1,55 | Tải qua Google Fonts, có font dự phòng serif khi offline |
| Ảnh nền | 4 ảnh thư viện 1600px, nén JPEG q80 (355–454 KB/ảnh) | Hero trang chủ, hero tra cứu, nền đăng nhập, nền trang 403 và dải ảnh dashboard |
| Thành phần | Thẻ số liệu, bảng dữ liệu, nhãn trạng thái, phân trang, trạng thái rỗng, biểu mẫu | Nút và ô nhập cao ≥ 34px trong bảng, ≥ 44px ngoài bảng |
| Tiền tệ | Không hiển thị phần thập phân, nhóm ba chữ số bằng khoảng trắng: `1 200 000 đ` | `util/Money` dùng khoảng trắng không ngắt để số không bị xuống dòng |
| Tiếp cận | Skip link, focus-visible rõ ràng, `aria-current="page"` cho mục đang mở, `aria-hidden` cho icon SVG | Icon vẽ bằng SVG nội tuyến, không dùng emoji |

![Hình 10. Trang đăng nhập — ảnh phòng đọc chính của Thư viện Quốc hội Hoa Kỳ làm nền, panen Strahov bên trái](ui/login.jpg)

![Hình 11. Dashboard — hero ảnh, thẻ số liệu và dải ảnh phòng đọc Graz](ui/dashboard.jpg)

![Hình 12. Tra cứu tài liệu — hero ảnh, bảng dữ liệu, nhãn khả dụng và phân trang](ui/catalog.jpg)

![Hình 13. Quản lý mượn trả — lọc theo trạng thái, thao tác trả và gia hạn tại từng dòng](ui/loans.jpg)

![Hình 14. Quản lý phạt — số tiền đã bỏ phần thập phân, nhóm ba chữ số bằng khoảng trắng](ui/fines.jpg)

![Hình 15. Trang 403 — nền phòng đọc Graz, thẻ thông báo không có quyền truy cập](ui/forbidden.jpg)

![Hình 16. Giao diện 390px — điều hướng chuyển thành thanh ngang, bảng cuộn trong vùng nội dung](ui/mobile-catalog.jpg)

### 4.6. Hướng dẫn sử dụng theo vai trò

| Vai trò | Đường dẫn | Việc cần làm |
|---------|-----------|--------------|
| Khách | `/catalog`, `/catalog/detail?id=...` | Tra cứu theo từ khoá, xem tình trạng và vị trí kệ |
| Bạn đọc | `/reader/dashboard`, `/reader/loans`, `/reader/reservations`, `/reader/fines`, `/reader/profile` | Xem phiếu đang mượn, đặt trước khi hết sách, xem phạt, đổi mật khẩu |
| Thủ thư | `/librarian/dashboard`, `/librarian/documents`, `/librarian/readers` | Quản lý tài liệu và bạn đọc |
| Thủ thư | `/librarian/loans/checkout`, `/librarian/loans/return`, `/librarian/loans/inspect` | Mượn, trả, hậu kiểm |
| Thủ thư | `/librarian/fines`, `/librarian/purchases`, `/librarian/reports` | Thu phạt, lập đơn mua, xem và tải báo cáo |
| Quản trị | `/admin/dashboard`, `/admin/fines/waive`, `/admin/purchases`, `/admin/reservations/expire` | Miễn phạt, duyệt đơn, chạy tác vụ hết hạn giữ chỗ |

Nguyên tắc chung khi dùng: mọi thao tác thay đổi dữ liệu đều là form POST có CSRF token; sau khi xử lý, ứng dụng chuyển hướng về trang danh sách kèm thông báo màu xanh (thành công) hoặc đỏ (bị từ chối, kèm lý do cụ thể bằng tiếng Việt). Dữ liệu đã nhập được giữ lại trên form khi có lỗi để người dùng không phải nhập lại.

## 5. Mô tả kiểm thử

### 5.1. Chiến lược kiểm thử

Đồ án dùng ba lớp kiểm thử, mỗi lớp trả lời một câu hỏi khác nhau:

| Lớp | Công cụ | Câu hỏi trả lời | Số lượng |
|-----|---------|-----------------|----------|
| Unit test | JUnit 5 + Mockito | Luật nghiệp vụ đúng chưa, khi không có CSDL? | 396 test trong 48 tệp test |
| Integration test | JUnit 5 + MariaDB thật qua `DB_IT_URL` | SQL, trigger, transaction có đúng trên CSDL thật? | 10 test trong 4 lớp |
| Kiểm thử thủ công | Trình duyệt + Tomcat | Người dùng thật có đi hết được luồng không? | 12 ca + smoke 5 trang |

Điểm đáng chú ý: integration test **không** dùng Testcontainers mà kết nối tới MariaDB có thật, bật bằng profile `it` và biến `DB_IT_URL`; nếu thiếu biến này, bốn lớp IT tự bỏ qua để `mvn verify` vẫn chạy được trên máy không có CSDL. CI thì bắt buộc phải chạy IT: một bước shell kiểm tra số tệp báo cáo và nội dung `tests="0"`, nếu bốn lớp IT không thật sự chạy thì pipeline đỏ. Đây là bài học từ một lần CI xanh giả.

Mọi IT tự tạo dữ liệu với tiền tố riêng (`ITL*`, `ITF*`, `ITR*`) và tự xoá sau khi chạy, nên không làm hỏng dữ liệu demo. Riêng bài kiểm thử quét hết hạn giữ chỗ có tác dụng toàn CSDL, nên nó **tự bỏ qua** nếu phát hiện có đặt trước không phải của mình — thà mất một bài kiểm thử còn hơn sửa dữ liệu của người khác.

### 5.2. Kết quả kiểm thử tự động

| Hạng mục | Kết quả |
|----------|---------|
| `mvn clean verify` (unit) | 396 test, 0 lỗi, 0 bỏ qua — BUILD SUCCESS |
| `mvn verify -Pit` (unit + IT) | 396 test + 10 IT, 0 lỗi — BUILD SUCCESS |
| Phủ dòng (JaCoCo) | 56,3 % (2.540/4.508 dòng) — ngưỡng yêu cầu 45 % |
| Phủ nhánh | 46,0 % (682/1.484 nhánh) — ngưỡng yêu cầu 35 % |
| Checkstyle | 0 vi phạm |
| SpotBugs (effort Max) | 0 cảnh báo |
| PMD | 0 vi phạm |
| CI | 5 job: validate, static-analysis, test (kèm MariaDB service), build, gate |

Bốn lớp integration test và điều chúng chứng minh:

| Lớp IT | Số test | Chứng minh điều gì |
|--------|---------|---------------------|
| `PurchaseReceiveIT` | 2 | Nhận hàng sinh bản sao, trừ ngân sách, và rollback toàn bộ khi ô kệ đầy |
| `LoanDaoIT` | 3 | Hai luồng mượn đồng thời chỉ một thắng; QR không dùng lại được; phạt trễ tính đúng theo đồng hồ |
| `FineDaoIT` | 3 | Tính phạt hai lần vẫn idempotent; thu phạt ghi đúng người thu; miễn phạt cần quyền ADMIN và lý do |
| `ReservationDaoIT` | 2 | Không đặt trước được tài liệu điện tử; hết hạn giữ chỗ thì người kế tiếp nhận được sách |

### 5.3. Bộ dữ liệu kiểm thử

Mười hai ca dưới đây là bộ dữ liệu kiểm thử nộp kèm; cột cuối là kết quả thực tế của lần chạy gần nhất.

| Mã | Kịch bản | Dữ liệu vào | Kết quả kỳ vọng | TT |
|----|----------|-------------|-----------------|----|
| TC-IT-01 | Nhận hàng bình thường | Đơn 2 cuốn `ITDOC1`, giá 50.000đ, ô kệ còn chỗ | Tạo 2 bản sao, barcode duy nhất, ngân sách +100.000đ, đơn `RECEIVED`, ghi audit | PASS |
| TC-IT-02 | Nhận hàng vượt sức chứa | Đơn thứ hai vượt sức chứa ô kệ | Ném `LibraryException`, không tạo bản sao, ngân sách không đổi, đơn vẫn `APPROVED` | PASS |
| TC-IT-03 | Hai thủ thư mượn cùng bản sao | 2 thread, 2 connection, cùng `ITLCP1`, 2 QR hợp lệ | Đúng 1 thành công, 1 bị từ chối, bản sao `ON_LOAN`, đúng 1 dòng `loan` | PASS |
| TC-IT-04 | Dùng lại mã QR | Dùng lại `ITLTOKEN1` cho bản sao thứ hai | `LibraryException` chứa "QR", bản sao 2 vẫn `AVAILABLE`, token đã có `used_at` | PASS |
| TC-IT-05 | Trả trễ 5 ngày | Hạn 07/12, trả 12/12, giá 200.000đ | Phạt `OVERDUE`, `days_late=5`, `amount=5.000đ`; phiếu `RETURNED` | PASS |
| TC-IT-06 | Tính phạt hai lần | Gọi `assess` hai lần, trễ 3 ngày, giá 100.000đ | Chỉ 1 dòng phạt, `amount=1.500đ` | PASS |
| TC-IT-07 | Thu phạt và thu lần hai | Thu bởi `ITFLIB1`, clock 12/12 | `paid=TRUE`, `payment_date=2026-12-12`; lần hai bị từ chối | PASS |
| TC-IT-08 | Miễn phạt sai quyền | Lý do rỗng; LIBRARIAN; ADMIN có lý do | Hai lần đầu bị từ chối; lần ba ghi đủ người/thời điểm/lý do + 1 audit | PASS |
| TC-IT-09 | Đặt trước ebook | Tài liệu `ITREDOC1` loại `EBOOK` | `LibraryException` chứa "điện tử"; không có dòng `reservation` | PASS |
| TC-IT-10 | Hết hạn giữ chỗ | Hold 1 hết hạn, độc giả 2 chờ sau | Hold 1 `EXPIRED`, hold 2 được cấp hạn mới, checkout 2 thành công | PASS |
| TC-UT-11 | Vượt trần đơn mua | Đơn giá 100.000.000đ; số lượng 10.000 | Cả hai bị từ chối, không gọi `insertOrder` | PASS |
| TC-UT-12 | Vượt số dòng đơn | Form 50 dòng và 51 dòng | 50 dòng nhận, 51 dòng bị từ chối với thông báo nêu giới hạn | PASS |

### 5.4. Kiểm thử thủ công trên môi trường thật

Ngoài kiểm thử tự động, đồ án có một lượt smoke test trên Tomcat 8.5 với MariaDB XAMPP:

| Bước | Kỳ vọng | Kết quả |
|------|---------|---------|
| Mở `/login` | Trang đăng nhập hiển thị tiếng Việt đúng dấu | 200 OK |
| Đăng nhập `librarian1` | Chuyển tới `/librarian/dashboard`, menu theo vai trò | 200 OK |
| Mở `/catalog` khi chưa đăng nhập | Xem được danh mục công khai | 200 OK |
| Mở `/librarian/reports` | Bốn báo cáo hiển thị số liệu thật | 200 OK |
| Tải CSV báo cáo | `Content-Type: text/csv`, có `Content-Disposition`, `Cache-Control: no-store` | Đúng |
| Truy cập `/librarian/reports/` (index) | 404 thay vì CSV rỗng | Đúng |
| Gửi form không có CSRF token | Bị chặn 403, không có thay đổi dữ liệu | Đúng |

### 5.5. Hạn chế của phần kiểm thử

- Chưa đo được độ trễ và tải thực tế; chưa có kiểm thử hiệu năng.
- Giao diện chưa có kiểm thử tự động (chỉ kiểm thử thủ công), nên một thay đổi JSP có thể làm hỏng hiển thị mà test vẫn xanh.
- CI chưa chạy trên repository thật (đồ án nộp offline), nên cấu hình CI mới được kiểm chứng bằng cách chạy lặp lại các lệnh tương đương ở máy cục bộ.

## 6. Kết luận

### 6.1. Kết quả đạt được

- Hoàn thành **năm module** với luồng chính chạy được từ giao diện tới cơ sở dữ liệu, không có chức năng nào chỉ là giao diện rỗng.
- Cài đặt đầy đủ **bốn loại biểu đồ phân tích** (use case, lớp, hoạt động, tuần tự), **hai biểu đồ thiết kế** (thành phần, triển khai) và **ba biểu đồ trạng thái**; tất cả đều được kiểm tra tự động về bố cục trước khi đưa vào báo cáo.
- Kiểm soát được tranh chấp dữ liệu: bài kiểm thử hai luồng mượn đồng thời chứng minh chỉ một yêu cầu thành công.
- Duy trì được kỷ luật chất lượng: 396 unit test, 10 integration test, độ phủ dòng 56,3 %, không vi phạm Checkstyle/SpotBugs/PMD.
- Các ràng buộc nghiệp vụ quan trọng được bảo vệ hai lớp (service + CSDL), nên dữ liệu vẫn đúng kể cả khi có công cụ khác ghi trực tiếp.

### 6.2. Hạn chế

- Chưa có chức năng gửi email thật; thông báo mới dừng ở bảng `notification_log` và hiển thị trong ứng dụng.
- Báo cáo chưa có biểu đồ trực quan (chỉ bảng số và CSV) và chưa hỗ trợ chọn khoảng thời gian tuỳ ý.
- Giao diện mới chỉ được kiểm tra bằng ảnh chụp tự động ở các bề rộng 390px, 768px và 1440px, chưa thử trên Safari/Firefox thật; bảng nhiều cột phải cuộn ngang bên trong vùng nội dung trên điện thoại.
- Chưa hỗ trợ gia hạn phiếu mượn qua giao diện dù schema đã có trường `renew_count`.
- Quy trình hậu kiểm chưa có ảnh minh chứng tình trạng sách.

### 6.3. Hướng phát triển

1. Bổ sung hàng đợi công việc cho thông báo (email, Zalo, Telegram) bằng Observer hiện có.
2. Thêm biểu đồ thống kê trên trang báo cáo và bộ lọc theo khoảng ngày.
3. Làm giao diện responsive và bổ sung kiểm thử giao diện bằng Playwright.
4. Đóng gói Docker Compose (Tomcat + MariaDB) để triển khai một lệnh.
5. Bổ sung chức năng gia hạn và đặt trước theo lịch (đặt trước bản sao sẽ về trong tương lai).

## 7. Tài liệu tham khảo

1. Oracle. *Java Platform, Standard Edition 17 API Specification*. https://docs.oracle.com/en/java/javase/17/docs/api/
2. Eclipse Foundation. *Jakarta Servlet Specification 3.1* (bản `javax.servlet` dùng trong đồ án).
3. MariaDB Foundation. *MariaDB Documentation — Transactions, Locking, Triggers, CHECK constraints*. https://mariadb.com/kb/en/documentation/
4. OWASP Foundation. *Password Storage Cheat Sheet*. https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html
5. OWASP Foundation. *Cross-Site Request Forgery Prevention Cheat Sheet*.
6. Martin Fowler. *Patterns of Enterprise Application Architecture*. Addison-Wesley, 2002 (DAO, Data Transfer Object, Layer).
7. Erich Gamma và cộng sự. *Design Patterns: Elements of Reusable Object-Oriented Software*. Addison-Wesley, 1994 (Observer, Strategy, Template Method, Singleton).
8. JUnit Team. *JUnit 5 User Guide*. https://junit.org/junit5/docs/current/user-guide/
9. JaCoCo. *JaCoCo Java Code Coverage Library — Documentation*. https://www.jacoco.org/jacoco/trunk/doc/
10. Apache Software Foundation. *Apache Tomcat 8.5 Documentation*. https://tomcat.apache.org/tomcat-8.5-doc/
