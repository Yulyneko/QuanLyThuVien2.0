<!-- COVER-START -->
%TRƯỜNG ĐẠI HỌC XÂY DỰNG HÀ NỘI
%KHOA CÔNG NGHỆ THÔNG TIN
!LOGO cover/logo-dhxd.png
!BÁO CÁO ĐỒ ÁN
%HỆ THỐNG QUẢN LÝ THƯ VIỆN
%Xây dựng ứng dụng web Java với Servlet, JSP và MariaDB
!
%INFO | Môn học | Lập trình hướng đối tượng
%INFO | Giảng viên hướng dẫn | Trần Văn Thọ
%INFO | Lớp / Nhóm | ................................................
!
%TV1 | Nguyễn Thành Trung | 1127470 | Tài liệu, danh mục, vị trí kệ, tìm kiếm | cover/tv1.jpg
%TV2 | Nguyễn Quý Việt | 1018870 | Mượn, trả, gia hạn, đặt trước, mã quầy, tính phạt | cover/tv2.jpg
%TV3 | Lê Minh Tuyên | 1257570 | Độc giả và hạn mức mượn | cover/tv3.jpg
%TV4 | Trần Anh Tuấn | 1337270 | Mua sắm, nhà cung cấp, ngân sách, duyệt đơn; bảo mật, kiểm thử | cover/tv4.jpg
%TV5 | Đặng Văn Bách | 1212470 | Dashboard, báo cáo, thông báo | cover/tv5.jpg
!
%Tháng 12 năm 2026
<!-- COVER-END -->

<!-- SECTION:front -->

# LỜI CẢM ƠN

Trước hết, nhóm xin cảm ơn giảng viên hướng dẫn đã tận tình góp ý và định hướng trong suốt quá trình thực hiện đồ án. Những nhận xét về cách kiểm soát tranh chấp dữ liệu và cách trình bày kết quả kiểm thử đã giúp nhóm điều chỉnh thiết kế ở giai đoạn giữa kỳ.

Nhóm cũng cảm ơn các thầy cô trong khoa đã tạo điều kiện về phòng máy và tài liệu tham khảo, cảm ơn các bạn cùng lớp đã thử đăng nhập và báo lỗi giao diện trong những buổi chạy thử.

Đồ án chắc chắn còn thiếu sót. Nhóm mong nhận được góp ý để tiếp tục hoàn thiện.

# TÓM TẮT

Thư viện của một trường đại học hiện quản lý sổ mượn giấy và vài bảng tính rời, nên không kiểm soát được tranh chấp khi hai thủ thư cùng thao tác, không áp dụng thống nhất hạn mức và mức phạt, và mất nhiều thời gian khi lập báo cáo. Đồ án xây dựng một ứng dụng web quản lý thư viện bằng Java 17, Servlet 3.1, JSP/JSTL và MariaDB, tổ chức theo kiến trúc bốn tầng (trình bày – điều khiển – nghiệp vụ – dữ liệu) với năm module: danh mục và kho, mượn–trả–đặt trước, bạn đọc và tài khoản, phạt và mua sắm, báo cáo và nhật ký.

Module phạt và mua sắm có thêm màn hình quản lý nhà cung cấp (`/librarian/suppliers`), quản lý ngân sách theo năm (`/admin/budgets`) và liên kết tạo tài liệu mới ngay trong form lập đơn mua.

Điểm được đầu tư nhiều nhất là tính nhất quán dữ liệu: mọi luồng thay đổi trạng thái bản sao chạy trong một transaction có khoá bi quan theo thứ tự tài liệu-trước cố định (và tự thử lại tối đa 3 lần khi MariaDB báo deadlock), còn cơ sở dữ liệu giữ vai trò lớp bảo vệ thứ hai bằng 12 trigger và các ràng buộc `CHECK`. Kết quả kiểm chứng gồm 645 lượt unit test và 30 integration test trên MariaDB thật, độ phủ dòng 63,2 % trên bộ unit, không vi phạm Checkstyle, SpotBugs hay PMD; bài kiểm thử hai luồng mượn đồng thời chứng minh chỉ một yêu cầu thành công, và bài kiểm thử bốn luồng song song (giao sách, huỷ đặt trước, nhận trả, quét hết hạn) trên cùng tài liệu chứng minh không deadlock và bất biến `RESERVED ≤ PENDING` được giữ. Hệ thống còn thiếu gửi thông báo ra ngoài ứng dụng, biểu đồ thống kê và kiểm thử giao diện tự động.

# MỤC LỤC

<!-- TOC -->

# DANH MỤC HÌNH

- Hình 3.1. Bản đồ use case — 28 use case gom thành sáu chặng
- Hình 4.1. Biểu đồ lớp miền
- Hình 4.2. Biểu đồ lớp tầng nghiệp vụ
- Hình 4.3. Biểu đồ tuần tự của một lần giao sách đặt trước tại quầy
- Hình 4.4. Biểu đồ hoạt động của nghiệp vụ giao sách tại quầy
- Hình 4.5. Vòng đời bản sao tài liệu
- Hình 4.6. Vòng đời phiếu mượn
- Hình 4.7. Kiến trúc thành phần của hệ thống
- Hình 4.8. Biểu đồ triển khai
- Hình 4.9. Sơ đồ quan hệ thực thể
- Hình 5.1. Trang đăng nhập
- Hình 5.2. Bảng điều khiển của thủ thư
- Hình 5.3. Tra cứu tài liệu
- Hình 5.4. Quản lý mượn trả
- Hình 5.5. Quản lý phạt
- Hình 5.6. Trang từ chối truy cập
- Hình 5.7. Giao diện tra cứu ở bề rộng 390 px
- Hình 5.8. Quản lý tài liệu
- Hình 5.9. Quản lý độc giả
- Hình 5.10. Đơn mua và duyệt
- Hình 5.11. Báo cáo thống kê
- Hình 5.12. Chi tiết tài liệu

# DANH MỤC BẢNG

- Bảng 0.1. Từ viết tắt dùng trong báo cáo
- Bảng 1.1. Phạm vi chức năng của năm module
- Bảng 1.2. Đối tượng sử dụng và quyền hạn
- Bảng 2.1. Công nghệ sử dụng và lý do lựa chọn
- Bảng 3.1. Tác nhân của hệ thống
- Bảng 3.2. Yêu cầu chức năng theo nhóm
- Bảng 3.3. Yêu cầu phi chức năng
- Bảng 3.4. Danh sách use case theo chặng
- Bảng 3.5. Đặc tả UC-01 — Mượn sách tại quầy
- Bảng 3.6. Đặc tả UC-02 — Giao sách đặt trước tại quầy bằng mã độc giả
- Bảng 3.7. Đặc tả UC-03 — Trả sách và hậu kiểm
- Bảng 3.8. Đặc tả UC-04 — Đặt trước tài liệu
- Bảng 3.9. Đặc tả UC-05 — Thu phạt
- Bảng 3.10. Đặc tả UC-06 — Miễn phạt
- Bảng 3.11. Đặc tả UC-07 — Nhận hàng từ nhà cung cấp
- Bảng 4.1. Các bước của một lần giao sách đặt trước tại quầy
- Bảng 4.2. Trách nhiệm của bốn tầng
- Bảng 4.3. Nhóm bảng dữ liệu theo module
- Bảng 4.4. Mô tả bảng `loan`
- Bảng 4.5. Mô tả bảng `fine_record`
- Bảng 4.6. Mẫu thiết kế áp dụng trong mã nguồn
- Bảng 4.7. Quy ước thiết kế giao diện
- Bảng 5.1. Môi trường và công cụ
- Bảng 5.2. Tài khoản dùng thử
- Bảng 5.3. Đường dẫn chính theo vai trò
- Bảng 6.1. Ba lớp kiểm thử
- Bảng 6.2. Kết quả kiểm thử tự động
- Bảng 6.3. Sáu lớp integration test
- Bảng 6.4. Mười bảy ca kiểm thử nộp kèm
- Bảng 6.5. Kiểm thử thủ công trên Tomcat
- Bảng 6.6. Đối chiếu mục tiêu với kết quả
- Bảng C.1. Phân công công việc

# DANH MỤC TỪ VIẾT TẮT

**Bảng 0.1. Từ viết tắt dùng trong báo cáo**

| Từ viết tắt | Tiếng Anh | Nghĩa |
|---|---|---|
| CSDL | Database | Cơ sở dữ liệu |
| DAO | Data Access Object | Lớp truy cập dữ liệu |
| DTO | Data Transfer Object | Đối tượng mang dữ liệu giữa các tầng |
| ERD | Entity–Relationship Diagram | Sơ đồ quan hệ thực thể |
| JSP | JavaServer Pages | Trang giao diện sinh mã HTML phía máy chủ |
| MVC | Model–View–Controller | Mô hình – giao diện – điều khiển |
| SQL | Structured Query Language | Ngôn ngữ truy vấn dữ liệu |
| UC | Use Case | Ca sử dụng |
| WAR | Web Application Archive | Gói triển khai ứng dụng web Java |
| XSS | Cross-Site Scripting | Tấn công chèn mã kịch bản |
| CSRF | Cross-Site Request Forgery | Tấn công giả mạo yêu cầu |

<!-- SECTION:body -->

# Chương 1. Mở đầu

Chương này trình bày bối cảnh của bài toán quản lý thư viện, những hạn chế của cách làm hiện tại, mục tiêu và phạm vi của đồ án, từ đó xác định căn cứ để đánh giá kết quả ở Chương 6.

## 1.1. Bối cảnh

Thư viện của một trường đại học quản lý vài nghìn bản sách, tạp chí, giáo trình điện tử và báo cáo nghiên cứu. Công việc hằng ngày gồm năm nhóm: ghi nhận bạn đọc mượn và trả sách; xử lý sách trả muộn hoặc hư hỏng; giữ chỗ trước cho bạn đọc khi đầu sách đã hết; nhập sách mới từ nhà cung cấp; và lập báo cáo thống kê cho ban chủ nhiệm.

Cách làm hiện tại là sổ theo dõi giấy kết hợp vài bảng tính Excel rời nhau. Cách làm này tồn tại được khi số giao dịch còn ít, nhưng khi thư viện mở cửa cả ngày thì chi phí đối chiếu tăng nhanh hơn số bản ghi.

## 1.2. Khoảng trống của cách làm hiện tại

Bốn hạn chế dưới đây là lý do trực tiếp dẫn tới đồ án:

1. **Không kiểm soát được tranh chấp.** Khi hai thủ thư cùng phục vụ, cả hai có thể ghi mượn một bản sao duy nhất hoặc cùng thu một khoản phạt, vì sổ giấy không có cơ chế khoá.
2. **Không có ràng buộc nghiệp vụ.** Hạn mức số sách, thời hạn giữ chỗ, mức phạt trần do người làm tự nhớ, nên cùng một tình huống có thể được xử lý khác nhau ở hai ca làm việc.
3. **Không truy vết được.** Khi cần biết ai đã miễn phạt cho ai, người quản lý chỉ có chữ ký trên phiếu giấy, không có bản ghi có thời điểm.
4. **Báo cáo chậm và dễ sai.** Mỗi kỳ báo cáo phải đếm tay trên nhiều tệp, và không có cách kiểm tra lại kết quả đếm.

Khoảng trống chung của bốn điểm trên là **thiếu một nguồn dữ liệu duy nhất có ràng buộc**. Đồ án không chỉ số hoá biểu mẫu mà đặt trọng tâm vào việc biến các quy tắc nghiệp vụ thành ràng buộc thực thi được.

## 1.3. Mục tiêu

Đồ án đặt bốn mục tiêu có thể kiểm chứng:

- **M1.** Xây dựng ứng dụng web chạy được trên Tomcat với Java 17 và MariaDB, bao phủ trọn vẹn một vòng nghiệp vụ thư viện từ nhập sách đến báo cáo.
- **M2.** Bảo đảm tính nhất quán khi có thao tác đồng thời: hai yêu cầu mượn cùng một bản sao chỉ được một yêu cầu thành công.
- **M3.** Áp dụng ràng buộc nghiệp vụ ở cả tầng ứng dụng và tầng CSDL, để dữ liệu vẫn đúng khi có công cụ khác ghi trực tiếp.
- **M4.** Duy trì chất lượng mã có kiểm chứng: kiểm thử tự động, phân tích tĩnh và ngưỡng độ phủ đều chạy trong một lệnh build.

## 1.4. Phạm vi

Đồ án triển khai năm module, mỗi module có một luồng chính hoàn chỉnh từ giao diện tới CSDL (Bảng 1.1).

**Bảng 1.1. Phạm vi chức năng của năm module**

| Mã | Module | Nội dung chính |
|----|--------|----------------|
| TV1 | Danh mục và kho | Quản lý tài liệu (sách, tạp chí, ebook, báo cáo), nhà xuất bản, khu kệ – kệ – ô kệ; tạo và theo dõi bản sao vật lý. Tác giả nhập tự do (nhiều tên cách nhau dấu phẩy), tìm hoặc tự thêm vào bảng `author`, lưu vào `document_author` cùng transaction khi thêm/sửa tài liệu và hiển thị trên trang chi tiết |
| TV2 | Mượn – trả – đặt trước | Cho mượn sách có bản sẵn, giao sách đặt trước và nhận trả tại quầy bằng mã độc giả 8 ký tự, trả sách, hậu kiểm tình trạng và tính phạt ngay, giữ chỗ trước, xử lý hết hạn giữ |
| TV3 | Bạn đọc và tài khoản | Hồ sơ bạn đọc, phân quyền ba vai trò, đăng nhập/đăng xuất, đổi mật khẩu, khoá tài khoản |
| TV4 | Phạt và mua sắm | Tính phạt trễ, hư hỏng và mất sách; thu phạt; miễn phạt có lý do; quản lý nhà cung cấp; quản lý ngân sách theo năm; lập đơn mua (có lối tắt tạo tài liệu mới), duyệt đơn, nhận hàng và trừ ngân sách |
| TV5 | Báo cáo và nhật ký | Báo cáo tồn kho, lượt mượn, sách quá hạn, top tài liệu; xuất CSV; ghi nhật ký thao tác và thông báo |

Những phần **không** nằm trong phạm vi: gửi email hoặc tin nhắn ra ngoài ứng dụng, thanh toán trực tuyến, ứng dụng di động riêng, nhập dữ liệu từ hệ thống thư viện cũ và đồng bộ với dịch vụ thư viện liên trường.

## 1.5. Đối tượng sử dụng

Hệ thống phục vụ bốn nhóm người dùng (Bảng 1.2). Quyền được kiểm tra ở hai lớp: `RoleFilter` chặn theo tiền tố đường dẫn, và tầng service đọc lại vai trò từ bảng `person` khi thu phạt (thủ thư/quản trị), miễn phạt (quản trị), duyệt đơn mua (quản trị) hoặc yêu cầu trả phiếu (chủ phiếu hoặc thủ thư/quản trị).

**Bảng 1.2. Đối tượng sử dụng và quyền hạn**

| Tác nhân | Vai trò trong hệ thống | Quyền chính |
|----------|------------------------|-------------|
| Khách | `visitor` | Xem trang chủ, tra cứu danh mục, xem chi tiết tài liệu |
| Bạn đọc | `READER` | Xem hồ sơ, phiếu mượn, phạt của mình; đặt trước; tự trả sách; đổi mật khẩu |
| Thủ thư | `LIBRARIAN` | Quản lý tài liệu, bạn đọc, nhà cung cấp, mượn/trả/hậu kiểm, thu phạt, lập đơn mua, xem báo cáo |
| Quản trị | `ADMIN` | Toàn bộ quyền của thủ thư, thêm quyền miễn phạt, duyệt đơn mua, quản lý ngân sách theo năm, chạy tác vụ hết hạn giữ chỗ |

## 1.6. Bố cục báo cáo

Báo cáo gồm bảy chương. Chương 1 nêu bối cảnh, khoảng trống, mục tiêu và phạm vi. Chương 2 trình bày cơ sở lý thuyết và lý do chọn từng công nghệ. Chương 3 phân tích yêu cầu, tác nhân và đặc tả các ca sử dụng chính. Chương 4 trình bày phần phân tích (biểu đồ lớp, hoạt động, tuần tự, trạng thái) rồi phần thiết kế (kiến trúc thành phần, triển khai, CSDL, giao diện). Chương 5 mô tả cài đặt, các đoạn mã tiêu biểu và kết quả giao diện. Chương 6 trình bày kế hoạch kiểm thử, kết quả và đánh giá đối chiếu với mục tiêu. Chương 7 kết luận và nêu hướng phát triển.

# Chương 2. Cơ sở lý thuyết và công nghệ

Chương này trình bày những kiến thức nền mà đồ án dựa vào: vòng đời servlet và mô hình MVC, giao dịch trong CSDL quan hệ, các cơ chế an toàn bắt buộc của một ứng dụng web, và cách dùng trigger như lớp bảo vệ dữ liệu. Phần cuối giải thích lý do chọn từng công nghệ.

## 2.1. Servlet, JSP và mô hình MVC

Servlet là thành phần chạy trong container (Tomcat) và được container quản lý vòng đời qua ba phương thức `init`, `service`, `destroy` [2]. Mỗi yêu cầu HTTP được container chuyển cho phương thức `doGet` hoặc `doPost` của servlet tương ứng với đường dẫn khai báo trong `web.xml`. Cách đặt toàn bộ cấu hình đường dẫn trong một tệp descriptor giúp đối chiếu nhanh danh sách chức năng với danh sách servlet, và không phụ thuộc vào cơ chế quét annotation của container.

JSP đảm nhận vai trò giao diện: tệp `.jsp` được biên dịch thành servlet, và ngôn ngữ biểu thức (EL) đọc dữ liệu do servlet đặt vào `request` hoặc `session`. Đồ án dùng JSTL cho vòng lặp và điều kiện, không dùng scriptlet, nên trang JSP chỉ còn nhiệm vụ hiển thị. Cặp servlet–JSP tạo thành mô hình MVC [6]: servlet là controller, JSP là view, các record bất biến trong gói `model` là model.

Một điểm kỹ thuật quan trọng là bộ lọc (filter). Filter chạy trước servlet và có thể chặn yêu cầu, nên các kiểm tra áp dụng cho mọi trang như mã hoá UTF-8, xác thực, phân quyền và kiểm tra CSRF được đặt ở đây thay vì lặp lại trong từng servlet.

## 2.2. Giao dịch và khoá trong CSDL quan hệ

Một giao dịch (transaction) phải thoả bốn tính chất ACID. Trong bài toán thư viện, tính cô lập là điểm khó nhất: hai thủ thư có thể đọc cùng một bản sao ở trạng thái `AVAILABLE` rồi cùng ghi phiếu mượn. Cách kiểm tra "đọc rồi mới ghi" không đủ, vì giữa hai bước đó dữ liệu có thể bị người khác sửa.

Đồ án dùng **khoá bi quan** bằng `SELECT ... FOR UPDATE` [3]: dòng bị khoá ngay khi đọc, giao dịch thứ hai phải chờ tới khi giao dịch thứ nhất commit hoặc rollback. Khi một luồng cần khoá nhiều bảng, thứ tự khoá phải cố định ở mọi luồng; nếu luồng A khoá bản sao rồi khoá bạn đọc còn luồng B làm ngược lại thì có thể xảy ra chờ vòng (deadlock). Đồ án chọn quy ước chung **tài liệu trước**: mọi luồng chạm tới tài liệu đều khoá dòng `document_item` trước (theo `id` tăng dần khi có nhiều tài liệu), rồi mới tới bạn đọc, đặt trước và bản sao; riêng luồng nhận trả khoá phiếu trước rồi mới khoá tài liệu. Các câu đọc dùng để ra quyết định ghi ngay sau đó — số đặt trước đang chờ (`LOCK IN SHARE MODE`) và bản sao sắp giao (`FOR UPDATE`) — cũng là đọc có khoá để không lấy ảnh chụp cũ trong mức cô lập REPEATABLE READ. Mỗi transaction còn đi qua `TransactionSupport` để tự thử lại khi MariaDB báo deadlock.

## 2.3. Ràng buộc và trigger như lớp bảo vệ thứ hai

Kiểm tra ở tầng ứng dụng có một điểm yếu: nó chỉ đúng khi mọi thay đổi đều đi qua ứng dụng. Nếu một công cụ quản trị CSDL hoặc một script nhập liệu ghi trực tiếp, logic kiểm tra bị bỏ qua. Vì vậy đồ án đặt thêm ba loại ràng buộc ở CSDL:

- **Khoá ngoại** bảo đảm không có bản ghi mồ côi.
- **Ràng buộc `CHECK`** (được MariaDB 10.2 trở lên thực thi thật) chặn số lượng đơn mua không dương, tiền phạt âm, ngân sách chi vượt tổng.
- **Trigger** kiểm tra điều kiện phụ thuộc nhiều bảng, ví dụ chặn mượn bản sao không sẵn sàng, chặn mượn trùng bản sao đang có phiếu mở, hoặc tự tính tiền phạt trễ khi phiếu chuyển sang trả muộn.

Trigger không thay thế kiểm tra ở service, vì thông báo lỗi từ trigger khó hiển thị thân thiện cho người dùng. Vai trò của nó là bảo đảm dữ liệu không thể sai, kể cả khi ứng dụng có lỗi.

## 2.4. An toàn ứng dụng web

Bốn nhóm rủi ro được xử lý ngay từ thiết kế:

- **Lưu mật khẩu.** Mật khẩu được băm bằng PBKDF2-HMAC-SHA256 với muối ngẫu nhiên và số vòng lặp lưu trong chính chuỗi hash, theo khuyến nghị của OWASP [4]. Cách này cho phép tăng số vòng lặp về sau mà không phá dữ liệu cũ; khi xác thực, số vòng lặp phải nằm trong khoảng 100.000–5.000.000, việc băm chạy ngoài kết nối CSDL, và tài khoản không tồn tại/đang khoá vẫn tốn một lần xác thực giả để giảm lộ thông tin qua thời gian phản hồi. Thời điểm hết khoá lấy từ `ClockProvider` nên kiểm thử được không cần chờ thật.
- **SQL injection.** Toàn bộ truy vấn dùng `PreparedStatement` với tham số, không nối chuỗi từ dữ liệu người dùng.
- **XSS.** Mọi giá trị hiển thị đều đi qua `<c:out>` hoặc escape tương đương, nên ký tự `<` và `>` không thể trở thành thẻ HTML.
- **CSRF.** Mọi form POST mang token sinh theo phiên và được kiểm tra ở `CsrfFilter` [5]; yêu cầu không có token bị từ chối trước khi tới servlet.
- **Header và cookie.** `SecurityHeadersFilter` thêm `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: strict-origin-when-cross-origin` cho mọi response; cookie phiên có `HttpOnly`, `SameSite=Lax` (cấu hình trong `META-INF/context.xml`), và bật `Secure` khi đặt `COOKIE_SECURE=true` trên HTTPS.

Ngoài ra, chức năng xuất CSV kiểm tra ký tự mở đầu ô để tránh công thức độc hại khi tệp được mở bằng Excel.

## 2.5. Công nghệ sử dụng

Bảng 2.1 liệt kê công nghệ kèm lý do chọn. Nguyên tắc chung là chỉ dùng thư viện giải quyết đúng vấn đề đang có, không thêm framework khi Servlet API đã đủ.

**Bảng 2.1. Công nghệ sử dụng và lý do lựa chọn**

| Thành phần | Công nghệ | Lý do lựa chọn |
|---|---|---|
| Ngôn ngữ | Java 17 (LTS) [1] | Record và pattern matching cho mô hình bất biến; bản LTS còn được hỗ trợ dài hạn |
| Web | Servlet 3.1, JSP 2.3, JSTL 1.2 [2] | Chương trình môn học đặt trọng tâm vào Servlet/JSP; không cần framework lớn cho quy mô đồ án |
| Truy cập dữ liệu | JDBC thuần | Thấy rõ câu SQL, transaction và khoá — đúng phần cần chứng minh trong báo cáo |
| Connection pool | HikariCP [11] | Nhẹ, khởi tạo nhanh, cấu hình tối thiểu; tránh mở connection cho mỗi yêu cầu |
| CSDL | MariaDB 10.x | Mã nguồn mở, hỗ trợ trigger, view và `CHECK`; tương thích cú pháp MySQL [3] |
| Build | Maven 3.9 qua Maven Wrapper | Khoá phiên bản công cụ, chạy được trên máy không cài Maven |
| Ghi log | SLF4J + Logback | Không dùng `System.out`; log có mức độ và có thể chuyển sang tệp |
| Kiểm thử | JUnit 5, Mockito, AssertJ [8] | Kiểm thử đơn vị và kiểm thử tích hợp trên cùng một bộ công cụ |
| Độ phủ | JaCoCo [9] | Sinh báo cáo độ phủ và chặn build khi dưới ngưỡng |
| Phân tích tĩnh | Checkstyle, SpotBugs, PMD | Chặn lỗi phong cách và lỗi tiềm ẩn ngay trong build |
| Máy chủ | Tomcat 8.5/9 [10] | Có sẵn trong gói XAMPP, hỗ trợ Servlet 3.1 |

Không dùng Spring hay ORM là quyết định có chủ ý: với 27 bảng và các truy vấn cần khoá bi quan, viết SQL trực tiếp giúp kiểm soát đúng câu lệnh và giải thích được từng bước trong báo cáo. Đánh đổi là phải tự viết phần ánh xạ `ResultSet`, và phần này được cô lập trong 19 lớp `Jdbc*Dao`.

## 2.6. Quy trình chất lượng

Mỗi lần chạy `.\mvnw.cmd verify`, Maven thực hiện tuần tự: biên dịch với `-Xlint`, chạy Checkstyle, chạy unit test, đo độ phủ bằng JaCoCo, phân tích SpotBugs và PMD, rồi đóng gói WAR. Ngưỡng độ phủ hiện đặt 45 % dòng và 35 % nhánh — mức khởi đầu có thể tăng dần vì mã giao diện JSP không được tính.

Chương này đã trình bày nền tảng kỹ thuật và lý do chọn công nghệ. Chương 3 chuyển sang phân tích yêu cầu, bắt đầu từ tác nhân và các ca sử dụng.

# Chương 3. Phân tích yêu cầu

Chương này xác định ai dùng hệ thống, họ cần làm gì, và mô tả chi tiết bảy ca sử dụng quan trọng nhất. Các ca sử dụng ở đây là căn cứ để thiết kế ở Chương 4 và để xây dựng ca kiểm thử ở Chương 6.

## 3.1. Tác nhân

**Bảng 3.1. Tác nhân của hệ thống**

| Tác nhân | Mô tả | Chức năng tiêu biểu |
|---|---|---|
| Khách | Người chưa đăng nhập | Tra cứu danh mục, xem chi tiết và tình trạng bản sao |
| Bạn đọc | Người có thẻ còn hiệu lực | Xem phiếu mượn, đặt trước, xem mã độc giả, gửi yêu cầu trả, xem phạt, đổi mật khẩu |
| Thủ thư | Nhân viên quầy | Quản lý tài liệu, bạn đọc và nhà cung cấp, mượn/trả/hậu kiểm, thu phạt, lập đơn mua, xem báo cáo |
| Quản trị | Thủ thư có quyền cao hơn | Duyệt đơn mua, quản lý ngân sách theo năm, miễn phạt, chạy tác vụ hết hạn giữ chỗ |
| Hệ thống | Tác nhân tự động | Đánh dấu phiếu quá hạn, hết hạn giữ chỗ, ghi nhật ký và thông báo |

## 3.2. Yêu cầu chức năng

**Bảng 3.2. Yêu cầu chức năng theo nhóm**

| Nhóm | Yêu cầu |
|------|---------|
| Tra cứu | Tìm tài liệu theo từ khoá, lọc theo loại, xem tình trạng còn/hết bản sao, xem vị trí kệ |
| Mượn | Lập phiếu mượn theo mã độc giả và mã bản sao; kiểm tra hạn mức, nợ phạt, thẻ hết hạn, tài liệu đang bị giữ cho người khác |
| Giao nhận tại quầy | Mỗi tài khoản có mã độc giả 8 ký tự cố định; thủ thư nhập mã để xem sách đặt trước và sách đang mượn, cho mượn sách có bản sẵn bằng mã bản sao, giao hoặc nhận trả trong một màn hình |
| Trả | Ghi nhận trả, tính phạt trễ theo số ngày và phần trăm giá bìa, chuyển bản sao sang `PENDING_INSPECTION` |
| Hậu kiểm | Thủ thư đánh giá tình trạng: tốt (về `AVAILABLE`), hư hỏng nhẹ/nặng (phạt 20 %/50 %), không dùng được (100 %), mất sách (bản sao `LOST`, phạt 200 %) |
| Đặt trước | Giữ chỗ khi hết bản sao; hàng đợi FIFO; hạn giữ 72 giờ; hết hạn thì nhường cho người kế tiếp |
| Phạt | Sinh phạt tự động khi trả trễ, hư hỏng hoặc mất; thu phạt một lần; miễn phạt phải có lý do và ghi nhật ký |
| Mua sắm | Quản lý nhà cung cấp (thêm/sửa/xoá, chặn xoá khi còn đơn); quản lý ngân sách theo năm (chặn trùng năm, không giảm dưới đã chi và đơn đã duyệt chưa nhận); lập đơn nhiều dòng (có lối tắt tạo tài liệu mới), duyệt đơn, nhận hàng sinh bản sao mới, trừ ngân sách, kiểm tra sức chứa ô kệ |
| Báo cáo | Bốn báo cáo tổng hợp, xuất CSV tải về, giới hạn số dòng và chống công thức độc hại |
| An toàn | Mật khẩu băm PBKDF2, chống CSRF trên mọi form POST, chống XSS khi hiển thị, SQL tham số hoá |

## 3.3. Yêu cầu phi chức năng

**Bảng 3.3. Yêu cầu phi chức năng**

| Thuộc tính | Yêu cầu | Cách đáp ứng trong đồ án |
|---|---|---|
| Nhất quán | Nghiệp vụ mượn và nhận hàng chạy trong một transaction; lỗi ở bất kỳ bước nào không để lại bản ghi dở dang | `JdbcLoanDao.inTransaction`, `JdbcPurchaseOrderDao` commit/rollback tại một chỗ |
| Đồng thời | Hai yêu cầu mượn cùng bản sao chỉ một yêu cầu thành công | Khoá bi quan theo thứ tự tài liệu → bạn đọc → bản sao; `TransactionSupport` thử lại tối đa 3 lần khi deadlock |
| Hiệu năng | Trang danh sách phản hồi dưới 2 giây với dữ liệu mẫu | Phân trang phía CSDL, connection pool HikariCP |
| Bảo mật | Không lưu mật khẩu thô, không nối chuỗi SQL, mọi thay đổi trạng thái phải qua POST kèm CSRF | `PasswordHasher`, `PreparedStatement`, `CsrfFilter` |
| Chất lượng mã | Build phải qua Checkstyle, SpotBugs, PMD và ngưỡng JaCoCo | Gắn vào vòng đời Maven |
| Khả chuyển | Cùng một WAR chạy được ở nhiều môi trường | Cấu hình qua biến `DB_URL`, `DB_USER`, `DB_PASSWORD` |
| Khả dụng | Giao diện tiếng Việt, dùng được ở bề rộng 390 px | Bố cục app shell, breakpoint 960/760/560 px |

## 3.4. Use case tổng quát

Hệ thống có 28 use case, chia sáu chặng theo trình tự làm việc thực tế (Hình 3.1). Cách gom theo chặng giúp thấy ngay hai điểm có nhánh quyết định phức tạp nhất: chặng mượn có thể bị từ chối vì bảy lý do, và chặng trả bắt buộc đi qua hậu kiểm.

![Hình 3.1. Bản đồ use case — 28 use case gom thành sáu chặng](diagrams/usecase-workflow.png)

**Bảng 3.4. Danh sách use case theo chặng**

| Chặng | Use case | Tác nhân chính |
|---|---|---|
| Đăng nhập và tài khoản | Đăng nhập, đăng xuất, đổi mật khẩu, khoá tài khoản | Bạn đọc, thủ thư, quản trị |
| Danh mục | Xem danh mục, tìm kiếm, xem chi tiết, quản lý tài liệu, quản lý bản sao | Khách, thủ thư |
| Bạn đọc | Xem hồ sơ, xem lịch sử mượn, xem phạt | Bạn đọc, thủ thư |
| Mượn | Tra cứu tài khoản bằng mã độc giả, cho mượn sách có bản sẵn, giao sách đặt trước, nhận trả tại quầy | Thủ thư, bạn đọc |
| Trả và hậu kiểm | Gửi yêu cầu trả, ghi nhận trả, hậu kiểm, gia hạn | Bạn đọc, thủ thư |
| Phạt, mua sắm, báo cáo | Thu phạt, miễn phạt, lập đơn mua, duyệt đơn, nhận hàng, xem và tải báo cáo, chạy tác vụ hết hạn giữ chỗ | Thủ thư, quản trị |

Ngoài 28 use case chính trên Hình 3.1, chặng mua sắm có hai màn hình quản trị phụ trợ: quản lý nhà cung cấp (`/librarian/suppliers`, thủ thư và quản trị) và quản lý ngân sách theo năm (`/admin/budgets`, chỉ quản trị); form lập đơn mua có liên kết mở form thêm tài liệu mới ở tab khác để không mất dữ liệu đơn đang nhập.

## 3.5. Đặc tả các use case chính

Bảy ca dưới đây được chọn vì chúng chứa quyết định nghiệp vụ hoặc điểm tranh chấp, không chỉ là thao tác nhập liệu.

**Bảng 3.5. Đặc tả UC-01 — Mượn sách tại quầy**

| Mục | Nội dung |
|---|---|
| Mã, tên | UC-01 — Mượn sách tại quầy |
| Tác nhân | Thủ thư |
| Điều kiện trước | Thủ thư đã đăng nhập; bản sao đang `AVAILABLE`; bạn đọc có thẻ |
| Luồng chính | 1. Thủ thư mở màn hình quầy, nhập mã độc giả 8 ký tự và tra cứu. 2. Nhập mã bản sao (ví dụ `CP001`) và bấm "Cho mượn". 3. Hệ thống khoá tài liệu trước, rồi khoá bạn đọc và bản sao, kiểm tra thẻ, hạn mức theo loại thẻ, nợ phạt và trạng thái bản sao phải là `AVAILABLE`. 4. Tính hạn trả = ngày mượn + `loan_days` của **chính sách tài liệu** (`document_item.loan_policy_id` → `loan_policy.loan_days`), ghi phiếu mượn, trigger đổi bản sao sang `ON_LOAN`. 5. Hiển thị thông báo thành công và mã phiếu. |
| Luồng phụ | 3a. Bản sao đang `RESERVED` hoặc không `AVAILABLE`: từ chối và không ghi phiếu; sách đã đặt trước được giao theo UC-02. |
| Ngoại lệ | Thẻ hết hạn, tài khoản bị khoá, vượt hạn mức, còn nợ phạt, bản sao không tồn tại hoặc không sẵn sàng, bản sao đang giữ cho người khác, mã độc giả không tồn tại hoặc không còn hiệu lực — mỗi trường hợp có thông báo riêng và không ghi dữ liệu. |
| Điều kiện sau | Có đúng một phiếu mượn mới; bản sao `ON_LOAN`; nhật ký ghi thao tác; thông báo gửi sau khi commit. |

**Bảng 3.6. Đặc tả UC-02 — Giao sách đặt trước tại quầy bằng mã độc giả**

| Mục | Nội dung |
|---|---|
| Mã, tên | UC-02 — Giao sách đặt trước tại quầy bằng mã độc giả |
| Tác nhân | Bạn đọc (đưa mã), thủ thư (nhập mã và giao sách) |
| Điều kiện trước | Bạn đọc đã mở hồ sơ ít nhất một lần để hệ thống tạo mã; có ít nhất một đặt trước `PENDING` |
| Luồng chính | 1. Bạn đọc mở hồ sơ, đọc mã 8 ký tự. 2. Thủ thư mở màn hình quầy, nhập mã. 3. Hệ thống chuẩn hoá mã, tra tài khoản, hiển thị thẻ, sách đặt trước và sách đang mượn. 4. Thủ thư tick các đặt trước đã sẵn sàng và xác nhận giao. 5. Hệ thống đọc `document_id` của từng đặt trước rồi khoá các tài liệu theo id tăng dần, khoá bạn đọc, kiểm tra điều kiện mượn, khoá từng đặt trước, chọn bản sao, tạo phiếu và đánh dấu đặt trước `FULFILLED` trong cùng transaction. |
| Luồng phụ | 3a. Đặt trước chưa có bản sao hoặc đã hết hạn giữ: ô chọn bị vô hiệu hoá kèm nhãn lý do. 4a. Không tick đặt trước nào: từ chối, không ghi dữ liệu. |
| Ngoại lệ | Mã sai hoặc không tồn tại; thẻ hết hạn, tài khoản bị khoá, vượt hạn mức, còn nợ phạt; đặt trước của người khác hoặc không còn `PENDING` — từ chối toàn bộ, không tạo phiếu. |
| Điều kiện sau | Mỗi đặt trước được chọn có một phiếu mượn; đặt trước `FULFILLED`; bản sao `ON_LOAN`; thông báo phát sau commit. |

**Bảng 3.7. Đặc tả UC-03 — Trả sách và hậu kiểm**

| Mục | Nội dung |
|---|---|
| Mã, tên | UC-03 — Trả sách và hậu kiểm |
| Tác nhân | Bạn đọc (gửi trả), thủ thư (ghi nhận và hậu kiểm) |
| Điều kiện trước | Phiếu đang `BORROWED`, `OVERDUE` hoặc `PENDING_INSPECTION` |
| Luồng chính | 1. Bạn đọc gửi yêu cầu trả, phiếu sang `PENDING_INSPECTION`. 2. Thủ thư nhận sách, chọn tình trạng. 3. Hệ thống tính phạt trễ theo số ngày và phạt hư hỏng theo tỉ lệ giá bìa (nếu mất sách thì chỉ thu phạt mất 200 %, không cộng phạt trễ; trần tổng của một phiếu là 200 %: 100 % trễ cộng 100 % hỏng); nếu yêu cầu trả quá 48 giờ mà sách chưa được giao thì ngày nhận thực tế thay cho ngày yêu cầu. 4. Đóng phiếu, đổi trạng thái bản sao. 5. Hiển thị tổng tiền phạt vừa phát sinh. |
| Luồng phụ | 2a. Bản sao còn tốt: về `AVAILABLE`, không tạo phạt hư hỏng. 2b. Bản sao mất: phiếu `LOST`, bản sao `LOST`, phạt 200 % giá trị (100 % bù giá bìa để thay bản sao cộng 100 % răn đe, bằng trần tổng của phạt trễ 100 % cộng phạt hư hỏng 100 %) và bỏ qua phạt trễ để không thu trùng. |
| Ngoại lệ | Phiếu không ở trạng thái chờ hậu kiểm; phiếu không tồn tại. |
| Điều kiện sau | Phiếu `RETURNED` hoặc `LOST`; bản sao `AVAILABLE`, `DAMAGED` hoặc `LOST`; phạt trễ (không áp dụng khi mất sách) và phạt hư hỏng/mất (nếu có) đã ghi, mỗi loại tối đa một dòng. |

**Bảng 3.8. Đặc tả UC-04 — Đặt trước tài liệu**

| Mục | Nội dung |
|---|---|
| Mã, tên | UC-04 — Đặt trước tài liệu |
| Tác nhân | Bạn đọc |
| Điều kiện trước | Đã đăng nhập; tài liệu là bản in, không phải tài liệu điện tử |
| Luồng chính | 1. Bạn đọc chọn đặt trước khi hết bản sao. 2. Hệ thống kiểm tra loại tài liệu và đặt trước trùng. 3. Ghi đặt trước trạng thái `PENDING`, xếp theo thời điểm. 4. Khi có bản sao trả về, người đầu hàng đợi được cấp hạn giữ 72 giờ; bản trả về chỉ chuyển `RESERVED` khi số `PENDING` lớn hơn số bản đang `RESERVED`. |
| Luồng phụ | 4a. Người giữ chỗ không đến nhận: hết hạn, hệ thống nhường cho người kế tiếp và ghi thông báo; khi huỷ, hết hạn hoặc giao xong, số bản `RESERVED` vượt quá số `PENDING` được thả bớt về `AVAILABLE`. |
| Ngoại lệ | Tài liệu điện tử; đặt trước trùng; tài khoản bị khoá. |
| Điều kiện sau | Có bản ghi `reservation`; thứ tự hàng đợi không đổi; thông báo hết hạn được ghi vào `notification_log`. |

**Bảng 3.9. Đặc tả UC-05 — Thu phạt**

| Mục | Nội dung |
|---|---|
| Mã, tên | UC-05 — Thu phạt |
| Tác nhân | Thủ thư |
| Điều kiện trước | Khoản phạt tồn tại và chưa thanh toán |
| Luồng chính | 1. Thủ thư mở danh sách phạt, chọn khoản cần thu. 2. Xác nhận thu. 3. Hệ thống ghi người thu và ngày thu trong một câu lệnh có điều kiện "chưa thanh toán". 4. Hiển thị số tiền đã thu. |
| Luồng phụ | 3a. Bản ghi đã được người khác thu trước: câu lệnh cập nhật không ảnh hưởng dòng nào, hệ thống báo khoản phạt đã được thu. |
| Ngoại lệ | Khoản phạt không tồn tại; phiên đăng nhập hết hạn. |
| Điều kiện sau | `paid = TRUE`, có `payment_date` và `collected_by`; không thể thu lần hai. |

**Bảng 3.10. Đặc tả UC-06 — Miễn phạt**

| Mục | Nội dung |
|---|---|
| Mã, tên | UC-06 — Miễn phạt |
| Tác nhân | Quản trị |
| Điều kiện trước | Khoản phạt chưa thanh toán; người thao tác có vai trò `ADMIN` |
| Luồng chính | 1. Quản trị chọn khoản phạt, nhập lý do. 2. Hệ thống kiểm tra vai trò và lý do không rỗng. 3. Ghi người miễn, thời điểm, lý do. 4. Ghi một dòng nhật ký cho lần miễn. |
| Luồng phụ | Không có. |
| Ngoại lệ | Lý do rỗng; người thao tác là thủ thư thường; khoản phạt đã thu. |
| Điều kiện sau | Khoản phạt được đánh dấu miễn; có đúng một bản ghi nhật ký; không thể miễn lần hai. |

**Bảng 3.11. Đặc tả UC-07 — Nhận hàng từ nhà cung cấp**

| Mục | Nội dung |
|---|---|
| Mã, tên | UC-07 — Nhận hàng từ nhà cung cấp |
| Tác nhân | Thủ thư (nhận), quản trị (duyệt) |
| Điều kiện trước | Đơn ở trạng thái `SUBMITTED` để duyệt, hoặc `APPROVED` để nhận hàng; ngân sách năm còn đủ sau khi cộng số đã chi và số **đã cam kết** của các đơn đã duyệt nhưng chưa nhận |
| Luồng chính | 1. Quản trị mở đơn `SUBMITTED` và bấm duyệt: hệ thống khoá ngân sách năm, cộng `spent_amount` với tổng `total_cost` của mọi đơn `APPROVED` chưa nhận trong cùng năm (trừ chính đơn đang duyệt) và với tiền đơn này. 2. Nếu còn đủ, đơn sang `APPROVED`. 3. Thủ thư mở đơn đã duyệt, xác nhận nhận hàng: hệ thống khoá ngân sách, kiểm tra số dư lần nữa. 4. Sinh bản sao cho từng cuốn, cấp mã vạch duy nhất, xếp vào ô kệ **thuộc khu có cùng `loan_policy_id` với tài liệu**. 5. Cộng tiền vào ngân sách đã chi, đơn sang `RECEIVED`. 6. Hiển thị danh sách bản sao mới. |
| Luồng phụ | 2a. Tổng sau khi cộng vượt ngân sách (kể cả phần cam kết): từ chối, đơn giữ nguyên `SUBMITTED`. 4a. Ngân sách không đủ lúc nhận: từ chối, đơn giữ nguyên `APPROVED`. |
| Ngoại lệ | Ô kệ đầy hoặc không còn ô kệ đúng khu chính sách; đơn sai trạng thái (duyệt `DRAFT`, nhận đơn chưa duyệt); đơn đã nhận trước đó; tài liệu là `EBOOK` nên không có bản sao vật lý. |
| Điều kiện sau | Bản sao mới ở trạng thái `AVAILABLE`; ngân sách tăng đúng số tiền; không có bản ghi dở dang nếu một bước thất bại. |

Các đặc tả trên cho thấy phần lớn độ phức tạp nằm ở điều kiện trước và ngoại lệ, không ở giao diện. Chương này gồm hai nửa: **phân tích** (use case, biểu đồ lớp, biểu đồ hoạt động và tuần tự, biểu đồ trạng thái) rồi **thiết kế** (kiến trúc thành phần, triển khai, CSDL, mẫu thiết kế, giao diện), và với mỗi quyết định đều nêu lý do.

# Chương 4. Phân tích và thiết kế

Chương này gồm hai phần rõ rệt, theo đúng yêu cầu của đề (Y6). **Phần phân tích** gồm biểu đồ use case (mục 3.4), biểu đồ lớp (4.1), biểu đồ tuần tự và biểu đồ hoạt động của luồng mượn/giao sách (4.2), biểu đồ trạng thái (4.3) — các sơ đồ UML phân tích đều đứng trước phần thiết kế. **Phần thiết kế** gồm kiến trúc thành phần (4.4), biểu đồ triển khai (4.5), thiết kế CSDL (4.6), mẫu thiết kế (4.7), transaction và khoá (4.8) và quy ước giao diện (4.9). Với mỗi quyết định, báo cáo nêu lý do thay vì chỉ liệt kê thành phần.

**Phần phân tích — UML: Use case, Class, Activity, Sequence.**

## 4.1. Phân tích lớp (class diagram)

Gói `quanlythuvien.model` có 33 tệp: 23 record bất biến, 8 enum và 2 lớp biểu mẫu cho form JSP; không có lớp trừu tượng hay interface nào trong gói này. Hình 4.1 vẽ 30 kiểu (20 record miền, 8 enum, 2 lớp biểu mẫu), bỏ ba record phục vụ màn hình quầy là `DeskReservation`, `DeskView` và record `NotificationItem` cho hộp thư thông báo. Interface của tầng DAO và service nằm ngoài biểu đồ miền.

![Hình 4.1. Biểu đồ lớp miền](diagrams/class-diagram.png)

Bốn quyết định thiết kế đáng chú ý:

1. **Record bất biến cho dữ liệu đi qua tầng.** `Document`, `LoanSummary`, `FineSummary`, `ReaderProfile`, `Page<T>`… đều là record: DAO dựng một lần từ `ResultSet`, tầng trên chỉ đọc nên không có trạng thái nửa cập nhật. Chỉ `DocumentForm` và `ReaderForm` có setter, vì JSP cần binding thuộc tính. Hai record mới `Supplier` và `Budget` có thêm getter JavaBean (và các nhãn tiền tệ của `Budget`) để JSP đọc thuộc tính.
2. **Tách bản sao khỏi nhan đề.** Bảng `document_copy` giữ mã vạch và vòng đời riêng, tách khỏi `document_item`. Phía Java chỉ có `Document` (nhan đề, số đếm khả dụng) và `CopyLocation` (bản sao kèm vị trí kệ đọc từ `v_copy_location`). Mượn và trả là thao tác trên bản sao, không phải trên nhan đề.
3. **Loại tài liệu: lưu bằng bảng chi tiết, hành vi bằng kế thừa.** `document_item.doc_type` là enum `BOOK | MAGAZINE | EBOOK | RESEARCH_REPORT`; thuộc tính riêng nằm ở bốn bảng một-một `book_detail` (ISBN, số trang), `magazine_detail`, `ebook_detail` (link tải) và `research_report_detail`, nên bảng chính không có cột rỗng. Phần **hành vi** của từng loại được mô hình hoá bằng cây kế thừa `DocumentType` (`service.doctype`) với bốn lớp con `BookType`, `MagazineType`, `EbookType`, `ResearchReportType` và factory `DocumentTypes.of(code)`. Nhờ vậy `CatalogAdminService` hỏi `allowsPhysicalCopies()`, `ReservationService` hỏi `isReservable()`, `DocumentFormValidator` hỏi `storesBookDetails()`, còn trang chi tiết gọi `describe(document)`; không còn chỗ nào so sánh chuỗi `"EBOOK"` rải rác. Mã lạ ném `LibraryException` ngay tại factory, và `DocumentTypes.all()` sinh danh sách cho ô chọn của form.
4. **Enum thay cho chuỗi trạng thái.** `CopyStatus`, `LoanStatus`, `PurchaseState`, `FineType`, `DamageLevel`, `ReservationStatus`, `ReaderType` và `Role` đều là enum, nên lỗi chính tả trạng thái bị chặn ngay khi biên dịch; `CopyStatus`, `LoanStatus` và `PurchaseState` còn mang `canTransitionTo()` nên luật chuyển trạng thái nằm cùng dữ liệu, không rải trong servlet.

Các quan hệ nhiều-nhiều được chuẩn hoá thành bảng trung gian có ngữ nghĩa: `document_author` (form tài liệu ghi và trang chi tiết đọc tên tác giả) và `purchase_order_item`.

### 4.1.1. Tầng nghiệp vụ

Gói `quanlythuvien.service` gồm 30 lớp trực tiếp (17 lớp nghiệp vụ và 13 lớp/interface hỗ trợ như validator, luật mượn, observer, dịch lỗi SQL) cùng 13 lớp trong các gói con (5 lớp `policy`, 2 lớp `fine`, 6 lớp `doctype`, Hình 4.2). Bốn điểm đáng chú ý:

- **Chính sách mượn là đa hình thật, không phải chuỗi `if`.** `BorrowPolicy` có ba cài đặt `StudentPolicy`, `LecturerPolicy`, `StaffPolicy`; mỗi lớp trả `maxBooks()`, `loanDays()`, `maxRenewals()`. `ReaderService.quotaOf` lấy hạn mức từ đây, còn thời hạn mượn lấy theo chính sách của **tài liệu** (`document_item.loan_policy_id` → `loan_policy.loan_days`); trần gia hạn là `min` của hai chính sách.
- **Cách tính phạt tách khỏi `FineService`.** `FineService` chỉ biết `FineStrategy`; cài đặt duy nhất hiện tại là `PerDayFineStrategy` (0,5 %/ngày, trần 100 % giá bìa). Đổi công thức chỉ cần thêm một lớp cài đặt.
- **Thông báo đi qua observer.** `NotificationCenter` giữ danh sách `LibraryObserver`; `NotificationLogObserver` ghi `notification_log` kèm `target_person_id` của người nhận, còn trang **Thông báo của tôi** (`/notifications`) đọc 50 bản ghi mới nhất của tài khoản đang đăng nhập, mỗi dòng có cột **Trạng thái** với badge `Đã đọc`/`Chưa đọc` theo cờ `read` (dòng chưa đọc in đậm), và nút **Đánh dấu tất cả đã đọc** gửi form POST kèm CSRF. Một observer hỏng không làm rollback giao dịch nghiệp vụ.
- **Loại tài liệu là cây kế thừa + factory.** Lớp trừu tượng `DocumentType` giữ `code`/`label` và ba câu hỏi nghiệp vụ: `allowsPhysicalCopies()`, `storesBookDetails()`, `isReservable()`. Bốn lớp con chỉ trả lời khác nhau, còn `describe(document)` là phương thức `final` dùng chung. `DocumentTypes.of(code)` là điểm duy nhất ánh xạ chuỗi trong CSDL sang đối tượng, nên thêm loại mới chỉ cần thêm lớp con và một nhánh `case`, không phải sửa mọi caller; **Giới hạn của cây `DocumentType` (khai báo rõ):** đa hình ở đây là đa hình về *khả năng và mô tả loại tài liệu*, không phải bốn thuật toán khác nhau. `MagazineType` và `ResearchReportType` hiện có cùng luật vật lý (có bản sao, không dùng `book_detail`) nên chỉ khác mã, nhãn, mô tả và bảng chi tiết; gộp chúng sẽ phải thêm cờ phân biệt và làm mất tên loại trong factory. `EbookType` trả `false` cho `allowsPhysicalCopies()` và `storesBookDetails()`, đồng thời kế thừa `isReservable()` mặc định (`= allowsPhysicalCopies()`), nên không còn override thừa. Đa hình thật về hành vi tính toán nằm ở `BorrowPolicy`, `FineStrategy` và `LibraryObserver`; cây `DocumentType` giữ vai trò tách luật theo loại khỏi caller và là điểm mở rộng khi thêm loại tài liệu mới.

Mỗi lớp service nhận **interface DAO** qua constructor (`LoanDao`, `FineDao`, `PurchaseOrderDao`…), không nhận lớp `Jdbc*Dao` cụ thể; đó là điều kiện để 645 lượt kiểm thử đơn vị chạy được mà không cần MariaDB.

![Hình 4.2. Biểu đồ lớp tầng nghiệp vụ](diagrams/class-diagram-service.png)

**Tác giả trong form và trang chi tiết:** form thêm/sửa tài liệu có ô nhập tên tác giả tự do (nhiều tác giả cách nhau bằng dấu phẩy, chuẩn hoá trùng tên và giới hạn 20 tác giả); `JdbcDocumentWriteDao` tìm `author` theo `full_name`, thêm bản ghi mới nếu chưa có rồi ghi `document_author` trong cùng transaction với `document_item`/`book_detail`; `JdbcDocumentDao` gộp tên tác giả bằng `GROUP_CONCAT(DISTINCT ...)` nên danh sách và trang chi tiết vẫn một dòng cho mỗi tài liệu. Hạn chế còn lại là chưa có màn hình sửa/xoá thông tin tác giả (ngày sinh, quốc tịch, tiểu sử) (xem mục 7.2).

**Nhà cung cấp và ngân sách:** `SupplierService` kiểm tra tên bắt buộc, email hợp lệ và độ dài các trường; khi xoá, service đếm `purchase_order` liên kết trước và bắt `DataAccessException` chứa `fk_po_supplier` để đổi thành `LibraryException` thay vì để lỗi khoá ngoại lộ ra. `BudgetService` chặn trùng năm (kể cả khi hai yêu cầu tạo cùng lúc qua ràng buộc `uq_budget_year`), chỉ cho sửa `total_amount` và yêu cầu tổng mới không nhỏ hơn `spent_amount` cộng tổng chi phí của các đơn `APPROVED` chưa nhận trong năm; `spent_amount` chỉ thay đổi qua luồng nhận hàng.

## 4.2. Phân tích động: biểu đồ tuần tự và biểu đồ hoạt động của luồng giao sách

Luồng giao sách đặt trước tại quầy là luồng duy nhất cần transaction ghi trên ba bảng, nên được mô tả bằng cả biểu đồ tuần tự và biểu đồ hoạt động.

![Hình 4.3. Biểu đồ tuần tự của một lần giao sách đặt trước tại quầy](diagrams/sequence-checkout.png)

**Bảng 4.1. Các bước của một lần giao sách tại quầy**

| Bước | Thông điệp | Ghi chú |
|------|-----------|---------|
| 1 | `CheckoutServlet.doPost` → `DeskService.handoverReserved` | Servlet chỉ đọc form, không chứa nghiệp vụ |
| 2 | `ReaderCodeService.resolve` → `DeskService` | Chuẩn hoá mã 8 ký tự và tra tài khoản |
| 3 | `DeskService` → `DeskDao.inTransaction` | Toàn bộ phần còn lại chạy trên một `Connection` |
| 4 | `documentOfReservation(id)` → `lockDocument(documentId)` theo id tăng dần | Khoá tài liệu trước theo thứ tự chung của mọi luồng |
| 5 | `lockReader(readerId)` | `SELECT ... FOR UPDATE` trên `person` |
| 6 | `lockReservation(id)` → `findCopyForHandover(documentId, hasHold)` | Khoá từng đặt trước được chọn, ưu tiên bản `RESERVED`, nếu không có thì lấy bản `AVAILABLE` |
| 7 | `promoteToAvailable`, `insert`, `fulfillReservation`, `releaseReservedCopies` | Đổi trạng thái bản sao, ghi phiếu, đóng đặt trước, thả bản dự phòng |
| 8 | commit, phát thông báo | Thông báo phát sau commit để không báo tin cho giao dịch đã huỷ |

![Hình 4.4. Biểu đồ hoạt động của nghiệp vụ giao sách tại quầy](diagrams/activity-checkout.png)

Hoạt động gồm tám bước. Nhánh từ chối nằm ở bước tra mã, kiểm tra tình trạng đặt trước và điều kiện mượn của bạn đọc; mọi nhánh từ chối đều thoát khỏi transaction bằng rollback, nên không có trường hợp bản sao bị đổi trạng thái mà phiếu mượn không được tạo.

Thứ tự khoá theo quy ước chung **tài liệu trước**: đặt trước khoá **tài liệu → bạn đọc**; giao sách đặt trước đọc `document_id` của từng đặt trước rồi khoá các **tài liệu (theo id tăng dần) → bạn đọc → đặt trước (theo id) → bản sao**; cho mượn sách có bản sẵn khoá **tài liệu → bạn đọc → bản sao**; huỷ đặt trước khoá **tài liệu → đặt trước**; job quét hết hạn giữ chỗ khoá mọi tài liệu đang có đặt trước `PENDING` hoặc bản `RESERVED` theo `id` tăng dần rồi mới cập nhật đặt trước và bản sao. Nhận trả là ngoại lệ có chủ đích: khoá **phiếu → tài liệu** (bản sao được cập nhật trong cùng transaction), vì phiếu chỉ cạnh tranh với thao tác trả của chính phiếu đó và không luồng nào khác giữ phiếu rồi chờ tài liệu. Mọi transaction còn được `TransactionSupport` tự thử lại tối đa 3 lần khi MariaDB báo deadlock (SQLState `40001` hoặc error 1213), mỗi lần thử lại mở transaction mới.

Luồng **cho mượn sách có bản sẵn** (`DeskService.borrowAtDesk`, form "Cho mượn sách có bản sẵn" trên cùng màn hình quầy) dùng khuôn tương tự nhưng không có đặt trước cụ thể: `CheckoutServlet` lấy mã độc giả đã tra trong phiên và mã bản sao, `ReaderCodeService.resolve` tra bạn đọc, rồi trong một transaction khoá **tài liệu → bạn đọc → bản sao**, kiểm tra thẻ, hạn mức và trạng thái bản sao `AVAILABLE` (bản `RESERVED` bị từ chối), gọi `LoanRules.requireWalkInAvailable` để từ chối nếu số bản sẵn có trên kệ không còn sau khi trừ số đặt trước đang chờ (chặn người mượn trực tiếp chen hàng), sau đó gọi `LoanDao.insert`; trigger chuyển bản sao sang `ON_LOAN`. Nhờ vậy sách còn trên kệ vẫn mượn được trực tiếp tại quầy mà không lấy mất bản dành cho hàng chờ.

## 4.3. Phân tích trạng thái (state diagram)

Hai thực thể có vòng đời phức tạp được mô tả bằng biểu đồ trạng thái.

![Hình 4.5. Vòng đời bản sao tài liệu](diagrams/lifecycle-document-copy.png)

Bản sao đi qua tám trạng thái. Hai điểm cần lưu ý: bản sao `RESERVED` chỉ chuyển sang `ON_LOAN` khi đúng người đang giữ chỗ nhận sách; và `PENDING_INSPECTION` là trạng thái bắt buộc sau khi trả, không được nhảy thẳng về `AVAILABLE` — chính bước này tạo cơ hội ghi nhận hư hỏng.

![Hình 4.6. Vòng đời phiếu mượn](diagrams/lifecycle-loan.png)

Phiếu mượn đi từ `BORROWED` sang `OVERDUE` khi quá hạn — trạng thái được làm mới bởi nhịp quét của `AppContextListener` — rồi `PENDING_INSPECTION`, cuối cùng là `RETURNED`, hoặc `LOST` khi mất sách. Bản sao của phiếu đó về `AVAILABLE`, `DAMAGED` hoặc `LOST`. Mất sách tạo phạt `LOST` bằng 200 % giá trị — bằng trần tổng của phạt trễ (100 %) cộng phạt hư hỏng (100 %) — và không cộng thêm phạt trễ, để không có động cơ giữ sách quá hạn thay vì khai mất; mức 0,5 % giá bìa mỗi ngày với trần 100 % giá trị tài liệu chỉ áp dụng khi trả muộn mà sách không bị mất.

**Phần thiết kế — Component, Deployment, CSDL và triển khai.**

## 4.4. Thiết kế kiến trúc tổng thể

Ứng dụng theo kiến trúc N-Tier gồm bốn tầng và một chuỗi sáu filter đứng trước tất cả (Hình 4.7). Tầng trên chỉ gọi tầng dưới liền kề, không có lời gọi tắt từ servlet xuống DAO.

![Hình 4.7. Kiến trúc thành phần của hệ thống](diagrams/component.png)

**Bảng 4.2. Trách nhiệm của bốn tầng**

| Tầng | Thành phần | Trách nhiệm | Không được làm |
|------|-----------|-------------|----------------|
| Trình bày | 37 tệp JSP: 33 trang trong `WEB-INF/views`, 3 layout, `index.jsp` | Hiển thị, định dạng, escape dữ liệu | Không gọi DAO, không chứa nghiệp vụ |
| Điều khiển | 20 servlet khai báo trong `web.xml` (cùng 5 lớp helper web) | Đọc và kiểm tra dữ liệu form, gọi service, chọn view, đặt thông báo | Không viết SQL, không tự quyết định luật nghiệp vụ |
| Nghiệp vụ | 30 lớp trực tiếp trong gói `service` (chưa kể 13 lớp trong các gói con `policy`, `fine`, `doctype`) | Kiểm tra luật, phối hợp nhiều DAO, quyết định commit/rollback | Không biết gì về `HttpServletRequest` |
| Dữ liệu | 19 lớp `Jdbc*Dao` + 19 interface DAO | SQL, ánh xạ `ResultSet` sang record, quản lý transaction | Không ném ngoại lệ servlet, không định dạng hiển thị |

Chuỗi filter gồm `EncodingFilter` (UTF-8 cho request và response), `SecurityHeadersFilter` (thêm header bảo vệ trình duyệt), `AuthFilter` (chặn người chưa đăng nhập), `NotificationBadgeFilter` (đặt số thông báo chưa đọc cho sidebar; lỗi CSDL thì hiển thị 0), `RoleFilter` (chặn theo vai trò và tiền tố đường dẫn) và `CsrfFilter` (kiểm tra token trên mọi POST). Đặt ở filter giúp các bước này không thể bị một servlet mới quên.

Lý do chọn kiến trúc này: đồ án có năm module nhưng chỉ một số ít luồng cần transaction phức tạp. Tách tầng cho phép viết kiểm thử đơn vị cho nghiệp vụ mà không cần Tomcat, đồng thời giữ SQL tập trung ở 19 lớp DAO để dễ soát.

## 4.5. Thiết kế triển khai (biểu đồ thành phần và triển khai)

![Hình 4.8. Biểu đồ triển khai](diagrams/deployment.png)

Hệ thống chạy trên ba nút: máy khách là trình duyệt; máy chủ ứng dụng là Tomcat 8.5/9 với JDK 17 chứa `quanlythuvien.war`; máy chủ CSDL là MariaDB 10.x. Thông tin kết nối lấy từ biến môi trường nên cùng một WAR chạy được ở nhiều môi trường. Ngoài môi trường chạy thật, biểu đồ còn ghi nhánh CI: GitHub Actions dựng container MariaDB rồi chạy `.\mvnw.cmd verify -Pit` trên CSDL thật.

## 4.6. Thiết kế cơ sở dữ liệu

Schema gồm 27 bảng, 1 view, 1 procedure (khoá tài khoản hết hạn) và 12 trigger (Hình 4.9). Hết hạn giữ đặt trước chạy hoàn toàn trong Java bằng `ReservationService.expireHolds` theo `ClockProvider`. Các bảng được chia theo module (Bảng 4.3).

![Hình 4.9. Sơ đồ quan hệ thực thể](diagrams/erd.png)

**Bảng 4.3. Nhóm bảng dữ liệu theo module**

| Nhóm | Bảng |
|------|------|
| Danh mục (TV1) | `category`, `author`, `publisher`, `document_item`, `document_author`, `book_detail`, `magazine_detail`, `ebook_detail`, `research_report_detail` |
| Kho (TV1) | `zone`, `shelf`, `slot`, `document_copy`, `loan_policy` |
| Mượn – trả (TV2) | `loan`, `reservation`, `reader_code` |
| Bạn đọc (TV3) | `person`, `reader_detail`, `librarian_detail` |
| Phạt – mua sắm (TV4) | `fine_record`, `supplier`, `purchase_order`, `purchase_order_item`, `budget` |
| Nhật ký (TV5) | `notification_log`, `audit_log` |

Bảng `reader_code` giữ mã 8 ký tự của từng tài khoản bạn đọc: `person_id` là khoá chính, `code` là `CHAR(8)` duy nhất, `changed_on` ghi ngày đổi gần nhất để giới hạn một lượt mỗi ngày, `created_at` là thời điểm tạo. Mã được tạo lười khi bạn đọc mở hồ sơ lần đầu; khi đổi, dòng cũ bị ghi đè nên mã trước mất hiệu lực ngay.

Hai bảng dưới đây là nơi tập trung nhiều ràng buộc nghiệp vụ nhất, nên được mô tả chi tiết làm mẫu; các bảng còn lại theo cùng cách.

**Bảng 4.4. Mô tả bảng `loan`**

| Cột | Kiểu | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| `id` | VARCHAR(20) | Khoá chính | Mã phiếu mượn |
| `copy_id` | VARCHAR(20) | Khoá ngoại → `document_copy` | Bản sao được mượn |
| `reader_id` | VARCHAR(20) | Khoá ngoại → `person` | Bạn đọc mượn |
| `borrow_date` | DATE | Bắt buộc | Ngày mượn |
| `due_date` | DATE | Bắt buộc, `>= borrow_date` | Hạn trả |
| `return_requested_at` | DATETIME | Cho phép rỗng | Thời điểm bạn đọc gửi yêu cầu trả; dùng làm ngày trả khi tính phạt nếu sách được giao trong vòng 48 giờ, quá 48 giờ thì dùng ngày nhận thực tế |
| `return_date` | DATE | Cho phép rỗng | Ngày trả thực tế |
| `renew_count` | INT | Mặc định 0 | Số lần đã gia hạn |
| `status` | ENUM | `BORROWED`, `OVERDUE`, `PENDING_INSPECTION`, `RETURNED`, `LOST` | Trạng thái phiếu |
| `inspected_by` | VARCHAR(20) | Khoá ngoại → `person`, cho phép rỗng | Thủ thư hậu kiểm |
| `inspected_at` | DATETIME | Cho phép rỗng | Thời điểm hậu kiểm |

**Bảng 4.5. Mô tả bảng `fine_record`**

| Cột | Kiểu | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| `id` | VARCHAR(20) | Khoá chính | Mã khoản phạt |
| `loan_id` | VARCHAR(20) | Khoá ngoại → `loan` | Phiếu phát sinh phạt |
| `fine_type` | ENUM | `OVERDUE`, `DAMAGE`, `LOST` | Loại phạt |
| `damage_level` | ENUM | `LIGHT`, `HEAVY`, `UNUSABLE`; bắt buộc khi `DAMAGE`, rỗng khi loại khác | Mức hư hỏng |
| `base_price` | DECIMAL(12,2) | `> 0` | Giá bìa dùng làm căn cứ tính |
| `days_late` | INT | `>= 0` | Số ngày trễ |
| `amount` | DECIMAL(12,2) | `>= 0` | Số tiền phạt |
| `paid` | BOOLEAN | Mặc định `FALSE` | Đã thu hay chưa |
| `payment_date` | DATE | Cho phép rỗng | Ngày thu |
| `collected_by` | VARCHAR(20) | Khoá ngoại → `person`, cho phép rỗng | Người thu |
| `waived_reason` | VARCHAR(255) | Cho phép rỗng | Lý do miễn |
| `waived_by`, `waived_at` | VARCHAR(20), DATETIME | Cho phép rỗng | Người miễn và thời điểm |

Ba quyết định ở mức CSDL:

1. **Ràng buộc `CHECK` được kiểm tra thật**: số lượng đơn mua dương, `days_late >= 0`, `amount >= 0`, `budget.spent_amount <= total_amount`, `hold_expires_at > reservation_date`.
2. **Trigger là lớp bảo vệ cuối**: 12 trigger kiểm tra sức chứa ô kệ, chặn mượn bản sao không sẵn sàng, chặn mượn trùng bản sao đang có phiếu mở, tính phạt trễ, và ghi `audit_log` cho thao tác nhạy cảm.
3. **View cho truy vấn đọc**: `v_copy_location` ghép bản sao với ô kệ để tra vị trí; các câu SQL trong mã nguồn tự kiểm soát câu lệnh đếm bản sẵn sàng trên `document_copy` và dùng chung mệnh đề lọc.

## 4.7. Mẫu thiết kế áp dụng

**Bảng 4.6. Mẫu thiết kế áp dụng trong mã nguồn**

| Mẫu | Vị trí trong mã nguồn | Lý do áp dụng |
|-----|------------------------|----------------|
| MVC [6] | Servlet – JSP – record model | Tách hiển thị khỏi nghiệp vụ; sửa giao diện không đụng luật |
| N-Tier [6] | `web` → `service` → `dao` → CSDL | Thay cách lưu trữ chỉ cần thay lớp DAO |
| DAO [6] | 19 lớp `Jdbc*Dao` cài đặt interface tương ứng | Cô lập SQL vào một chỗ, service không thấy JDBC |
| Singleton (mức tiến trình) [7] | `DatabaseConnection` giữ một `HikariDataSource`, tạo trong `AppContextListener` | Một pool cho cả ứng dụng; đóng đúng lúc khi context bị huỷ |
| Observer [7] | `LibraryObserver` + `NotificationCenter` | Thêm kênh thông báo mà không sửa `LoanService` |
| Strategy [7] | `PerDayFineStrategy`, `ClockProvider` tiêm vào service | Đổi cách tính phạt và kiểm thử theo thời gian mà không chờ đồng hồ thật |
| Factory Method + Template Method [7] | `DocumentTypes.of(code)` tạo `BookType`/`MagazineType`/`EbookType`/`ResearchReportType`; `DocumentType.describe()` là khung dùng chung | Thêm loại tài liệu mới chỉ cần thêm lớp con và một nhánh `case`; caller không phải so sánh chuỗi |
| Template Method [7] | `JdbcLoanDao.inTransaction(Work<T>)` | Transaction mở/commit/rollback ở một chỗ, phần biến thiên nằm trong callback |
| DTO bất biến [6] | Record trong gói `model` | Không thể sửa dữ liệu giữa các tầng; an toàn khi truyền cho JSP |

## 4.8. Transaction và khoá

Điểm khó nhất của đồ án không phải giao diện mà là tính nhất quán khi có hai người thao tác cùng lúc. Thiết kế chọn khoá bi quan thay vì kiểm tra rồi mới ghi:

- Mọi luồng thay đổi trạng thái bản sao mở transaction ở tầng DAO. Quy ước chung là khoá **tài liệu trước**: luồng đặt trước khoá **tài liệu → bạn đọc**; luồng giao sách đặt trước đọc `document_id` rồi khoá **các tài liệu (theo id tăng dần) → bạn đọc → đặt trước (theo id) → bản sao**; luồng cho mượn sách có bản sẵn khoá **tài liệu → bạn đọc → bản sao**; luồng huỷ đặt trước khoá **tài liệu → đặt trước**; luồng quét hết hạn giữ chỗ khoá mọi tài liệu liên quan theo `id` tăng dần rồi mới cập nhật; luồng nhận trả là ngoại lệ khoá **phiếu → tài liệu**; sau đó mới đọc dữ liệu phụ (nợ phạt, đặt trước).
- Thứ tự khoá được cố định ở mọi luồng và ghi ở Javadoc của DAO; nhờ vậy các luồng không tạo chu trình chờ. Ngoài ra `TransactionSupport.inTransaction` dùng chung cho mọi DAO tự phát hiện deadlock (SQLState `40001` hoặc error 1213, kể cả nested cause) và thử lại tối đa 3 lần, mỗi lần một connection/transaction mới; thông báo vẫn phát sau commit nên không bị trùng khi thử lại. Integration test song song `DeskServiceIT.handoverCancelReturnSweep_ConcurrentOnOneDocument_StayConsistent` chạy đồng thời giao sách, huỷ đặt trước, nhận trả và quét hết hạn trên cùng một tài liệu để chứng minh.
- Mã độc giả được chuẩn hoá trước khi mở transaction; đổi mã chỉ ghi đè một dòng `reader_code`, còn mã cũ mất hiệu lực ngay vì mọi tra cứu luôn so với giá trị hiện tại.
- Thông báo chỉ phát sau khi commit, tránh trường hợp người dùng nhận tin "mượn thành công" trong khi giao dịch đã rollback.

## 4.9. Thiết kế giao diện

Giao diện theo hướng **Bàn chỉ mục thư viện hiện đại**: nền Chalk `#F1F3EE`, thanh trên và điều hướng trái navy `#111D42`, màu nhấn navy ink `#1B2C63` và vàng cúc `#FFC53D`; chữ Be Vietnam Pro tự host (12 tệp woff2, giấy phép OFL), mono Consolas chỉ dùng cho mã. Toàn bộ 37 tệp JSP chỉ dùng một tệp `assets/css/theme.css` với biến CSS dùng chung, không có style nội tuyến và không có JavaScript nội tuyến (CSP `script-src 'self'`).

Không dùng ảnh nền thư viện; logo là monogram `TL` dựng bằng HTML/CSS, favicon giữ `favicon.png`. Ảnh bìa tài liệu tải từ Open Library hoặc tự sinh, ghi nguồn ở `docs/ui/CREDITS.md`. Các thao tác nguy hiểm (xoá nhà cung cấp, khoá thẻ, gửi trả, đánh dấu mất sách) hỏi xác nhận qua thuộc tính `data-confirm` xử lý tập trung trong `app.js`.

**Bảng 4.7. Quy ước thiết kế giao diện**

| Hạng mục | Giá trị | Ghi chú |
|----------|---------|---------|
| Bố cục | App shell: topbar navy 64 px + sidebar navy 252 px + vùng nội dung Chalk rộng tối đa 1320 px | Điều hướng đổi thành thanh ngang cuộn được ở màn hình ≤ 960 px |
| Màu nhấn | `#1B2C63` (navy ink), `#111D42` (navy deep), `#FFC53D` (vàng cúc), `#F1F3EE` (Chalk) | Chữ/nền đạt WCAG AA ≥ 4,5:1; viền ô nhập `#7F8DA6` đạt ≥ 3:1 trên nền trắng (WCAG 1.4.11) |
| Chữ | Be Vietnam Pro 400/500/600/700 tự host (12 tệp woff2), dự phòng Segoe UI/Tahoma/Verdana/Arial; mono Consolas cho mã | Không tải Google Fonts CDN; đủ glyph tiếng Việt |
| Hình ảnh | Không ảnh nền; monogram `TL`; `favicon.png`; bìa sách `covers/<documentId>.jpg` | Bốn ảnh phòng đọc cũ và `logo.png` đã xoá khỏi kho |
| Thành phần | `.page-head`, `.stat-strip`, bảng cuộn trong `.table-scroll`, nhãn `.badge`/`.tag`, thanh tiến độ ngân sách `<progress>`, `.report-top`/`.report-tables` với `.share-meter`, `.toolbar-row`/`.filters--compact`, `.quick-links`, `.btn-danger` | Nút và ô nhập cao 44 px ngoài bảng, ≥ 34 px trong bảng; bảng rộng cuộn ngang tại chỗ; nhãn trạng thái tiếng Việt thay mã enum thô |
| Tiền tệ | Không hiển thị phần thập phân, nhóm ba chữ số bằng khoảng trắng: `1 200 000 đ` | `util/Money` dùng khoảng trắng không ngắt để số không bị xuống dòng |
| Tiếp cận | Skip link, focus-visible rõ ràng, `aria-current="page"`, `aria-hidden` cho icon SVG, `prefers-reduced-motion` | Icon vẽ bằng SVG nội tuyến, không dùng emoji |

# Chương 5. Cài đặt và kết quả

Chương này mô tả môi trường, cấu trúc mã nguồn, ba đoạn mã tiêu biểu và kết quả giao diện. Các số liệu về quy mô mã nguồn được đếm trực tiếp trên thư mục dự án tại thời điểm viết báo cáo.

## 5.1. Môi trường và công cụ

**Bảng 5.1. Môi trường và công cụ**

| Hạng mục | Giá trị |
|----------|---------|
| Ngôn ngữ / nền tảng | Java 17, Servlet 3.1 (`javax.servlet`) |
| Build | Maven 3.9.9 qua Maven Wrapper (`mvnw.cmd`), đóng gói WAR |
| Máy chủ | Tomcat 8.5.96 (XAMPP) hoặc Tomcat 9 |
| CSDL | MariaDB 10.x / MySQL 8.0.16+, HikariCP làm pool |
| Thư viện | SLF4J + Logback, JUnit 5 + Mockito + AssertJ; không dùng framework web ngoài Servlet API |
| Tệp Java | 171 tệp trong `src/main/java`, 74 tệp test (67 lớp test đơn vị + 6 lớp IT + 1 helper) |
| Trang JSP | 37 tệp JSP: 33 trang trong `WEB-INF/views`, 3 mảnh layout và `index.jsp` chuyển hướng ở gốc |
| Servlet / Service / DAO | 20 servlet (25 tệp trong `web/servlet` gồm 5 helper web) / 30 lớp trực tiếp trong gói `service` / 19 lớp `Jdbc*Dao` |

Toàn bộ ứng dụng không dùng annotation servlet mà khai báo trong `web.xml` (descriptor 3.1). Cách này giữ cấu hình đường dẫn ở một chỗ, dễ đối chiếu với danh sách chức năng, và không phụ thuộc cơ chế quét annotation của container.

## 5.2. Cấu trúc mã nguồn

```
src/main/java/quanlythuvien/
├── model/        record bất biến: Document, CopyLocation, LoanSummary, FineSummary, ...
├── dao/          19 lớp Jdbc*Dao + 19 interface DAO + TransactionSupport
├── service/      AuthService, LoanService, DeskService, ReaderCodeService,
│                 FineService, ReservationService, ProcurementService, ...
├── util/         DatabaseConnection (HikariCP), Barcodes, Money
└── web/
    ├── filter/   Encoding → SecurityHeaders → Auth → NotificationBadge → Role → Csrf
    ├── servlet/  20 servlet điều khiển + 5 helper web
    └── AppContextListener.java   dựng pool, đóng pool khi tắt
src/main/webapp/
├── WEB-INF/web.xml, WEB-INF/views/**.jsp
└── assets/       theme.css; font Be Vietnam Pro tự host (12 woff2), không tải CDN
src/main/resources/schema.sql     schema canonical (27 bảng, 1 view, 1 procedure, 12 trigger)
docs/seed-data.sql                dữ liệu mẫu cho demo
```

## 5.3. Các đoạn mã tiêu biểu

Ba đoạn dưới đây được chọn vì chúng thể hiện nghiệp vụ chứ không phải hạ tầng: khoá và transaction khi giao sách, cách tính phạt trễ, và nhánh hậu kiểm mất sách.

Đoạn thứ nhất là phần lõi của `DeskService.handOver`: khoá đặt trước, kiểm tra trạng thái, chọn bản sao, đổi trạng thái và ghi phiếu trong cùng transaction. Điểm cần chú ý là kiểm tra `PENDING` và hạn giữ diễn ra **sau** khi khoá dòng, không phải trước.

```java
DeskDao.ReservedReservation reservation = loanDao.lockReservation(connection, reservationId)
        .orElseThrow(() -> new LibraryException("Không tìm thấy đặt trước " + reservationId));
if (reservation.status() != ReservationStatus.PENDING) {
    throw new LibraryException("Đặt trước không còn ở trạng thái chờ giao");
}
String copyId = loanDao.findCopyForHandover(connection, reservation.documentId(), hasHold)
        .orElseThrow(() -> new LibraryException("Chưa có bản sao sẵn sàng để giao"));
LoanDao.CopySnapshot copy = loanDao.lockCopy(connection, copyId)
        .orElseThrow(() -> new LibraryException("Không tìm thấy bản sao"));
requireBorrowableCopy(copy.status(), hasHold);
if (copy.status() == CopyStatus.RESERVED) {
    loanDao.promoteToAvailable(connection, copy.copyId());
}
String loanId = loanDao.insert(connection, readerId, copy.copyId(), today,
        today.plusDays(loanTerm(copy)));
loanDao.fulfillReservation(connection, reservationId);
```

Đoạn thứ hai là `FineService.assessDamage`, nơi tỉ lệ phạt lấy từ enum thay vì từ CSDL. Nhờ vậy cùng một quy tắc chỉ nằm ở một chỗ, và nhánh mất sách dùng chung đường tính với hư hỏng nhưng ghi loại phạt khác.

```java
boolean lost = level == DamageLevel.LOST;
BigDecimal amount = loan.price().multiply(level.priceShare())
        .setScale(MONEY_SCALE, RoundingMode.HALF_UP);
insertOnce(connection, new FineInsert(loan.loanId(),
        lost ? FineType.LOST : FineType.DAMAGE,
        lost ? null : level, loan.price(), 0, amount));
```

Đoạn thứ ba là `LoanService.inspect`: chọn trạng thái đích cho bản sao, kiểm tra chuyển trạng thái hợp lệ, rồi đóng phiếu và tính phạt trong cùng transaction.

```java
CopyStatus target = inspectedCopyStatus(damageLevel);
requireCopyTransition(target);
LocalDate returnDate = clock.today();
loanDao.completeInspection(connection, new LoanDao.Inspection(id, loan.copyId(),
        target, inspector, returnDate, clock.localDateTime()));
fineService.assess(connection, id, returnDate, damageLevel);
```

## 5.4. Kết quả giao diện

Mười hai ảnh dưới đây chụp ứng dụng đang chạy trên Tomcat với dữ liệu mẫu.

![Hình 5.1. Trang đăng nhập — tấm navy bên trái với phiếu hẹn trả minh hoạ, form đăng nhập bên phải](ui/login.jpg)

Trang đăng nhập không hiển thị thông tin hệ thống nội bộ; lỗi đăng nhập chỉ nêu "sai tên đăng nhập hoặc mật khẩu", không cho biết tài khoản có tồn tại hay không. Phiếu hẹn trả bên trái là minh hoạ giao diện (`aria-hidden`), có ghi chú rõ không phải dữ liệu thật.

![Hình 5.2. Bảng điều khiển của thủ thư](ui/dashboard.jpg)

Bảng điều khiển gom bốn chỉ số đầu việc trong ngày: phiếu đang mượn, phiếu chờ hậu kiểm, khoản phạt chưa thu và đặt trước đang chờ. Bốn số này đọc bằng một câu lệnh duy nhất trong `JdbcDashboardDao` (bốn truy vấn con trên cùng một round trip), tách khỏi `ReportService` để trang báo cáo giữ bộ lọc riêng; định nghĩa "chưa thu" là `paid = FALSE AND waived_at IS NULL` nên khoản đã miễn không bị tính là nợ. Mỗi hàng dẫn tới đúng trang xử lý ("Chờ hậu kiểm" mở `/librarian/loans/inspect`) và đổi sang trạng thái "Đã xong" khi số lượng bằng 0. Hai panel trong `.overview` kéo cao bằng nhau; dưới đó là dải lối tắt `.quick-links` tới Quầy giao nhận, Thêm tài liệu, Báo cáo và Phạt cho thủ thư/quản trị.

![Hình 5.3. Tra cứu tài liệu](ui/catalog.jpg)

Trang tra cứu cho phép tìm theo từ khoá và lọc đa chiều: thể loại, loại tài liệu, sắp xếp (tên, năm xuất bản mới nhất, sẵn có nhiều nhất) và "Chỉ sách có sẵn"; các tham số được giữ khi chuyển trang, còn thứ tự sắp xếp chọn từ danh sách trắng cố định trong `JdbcDocumentDao` nên không ghép chuỗi SQL tuỳ ý. Cột khả dụng đếm bằng `COUNT(CASE WHEN cp.status = 'AVAILABLE' …)` trong cùng câu truy vấn phân trang, nên danh sách và số lượng luôn khớp nhau. Mỗi thẻ hiển thị nhãn "Còn X/Y bản" hoặc "Hết bản"; chỉ tên tài liệu là liên kết (vùng bấm phủ cả thẻ bằng CSS) để trình đọc màn hình không phải đọc cả mô tả khi duyệt danh sách.

![Hình 5.4. Quản lý mượn trả](ui/loans.jpg)

Danh sách phiếu mượn lọc theo trạng thái và có thao tác trả, gia hạn, hậu kiểm ngay trên từng dòng; gửi trả hỏi xác nhận trước khi đổi trạng thái phiếu. Trạng thái quá hạn do nhịp quét của `AppContextListener` cập nhật (chạy ngay khi khởi động rồi lặp mỗi 5 phút), nên mở danh sách không còn ghi dữ liệu: các trang đọc chỉ đọc.

Mã phiếu trong danh sách là liên kết tới trang chi tiết: thủ thư thấy người mượn, bản sao, hạn trả, các khoản phạt và thao tác trả/gia hạn; bạn đọc chỉ mở được phiếu của mình, phiếu người khác trả 403. Màn hình quầy `/librarian/loans/checkout` nhận mã độc giả 8 ký tự, hiển thị sách đã đặt trước và sách đang mượn; thủ thư cho mượn sách có bản sẵn bằng mã bản sao, tick sách đặt trước rồi xác nhận giao, hoặc chọn tình trạng và xác nhận nhận trả, tiền phạt trễ/hỏng/mất được tính ngay. Mã độc giả hiển thị trong hồ sơ bạn đọc và đổi được một lần mỗi ngày.

![Hình 5.5. Quản lý phạt](ui/fines.jpg)

Số tiền đã bỏ phần thập phân và nhóm ba chữ số bằng khoảng trắng, ví dụ `1 200 000 đ`. Cách hiển thị này áp dụng cho mọi màn hình qua lớp `Money`, không chỉ trang phạt.

![Hình 5.6. Trang từ chối truy cập](ui/forbidden.jpg)

Trang 403 dùng chung cho mọi trường hợp thiếu quyền, có liên kết về trang chủ phù hợp vai trò, tránh để người dùng rơi vào trang trắng. Hai trang lỗi còn lại khai trong `web.xml`: 404 cho đường dẫn không tồn tại và 500 cho lỗi máy chủ, cùng một `error-page` bắt `java.lang.Throwable` để không lộ stack trace ra trình duyệt. Đăng xuất là form POST có CSRF token; gọi `GET /logout` trả 405 thay vì đăng xuất ngầm, nên một liên kết hay ảnh từ trang khác không thể đẩy người dùng ra khỏi phiên.

![Hình 5.7. Giao diện tra cứu ở bề rộng 390 px](ui/mobile-catalog.jpg)

Ở bề rộng 390 px, điều hướng chuyển thành thanh ngang cuộn được và bảng dữ liệu cuộn trong khung `.table-scroll` riêng thay vì đẩy cả trang rộng ra.

![Hình 5.8. Quản lý tài liệu — form thêm tài liệu, form thêm bản sao vào ô kệ và danh sách tài liệu](ui/documents.jpg)

Ô chọn **Loại tài liệu** sinh từ `DocumentTypes.all()`, nên nhãn hiển thị luôn khớp với cây `DocumentType` thay vì một danh sách viết tay trong JSP: thêm một lớp con là form có thêm lựa chọn. Form tài liệu dùng `.form-page--grid` 2 cột; `app.js` chỉ hiện nhóm trường riêng của loại đang chọn (`data-doc-type`), còn khi thiếu JavaScript mọi trường vẫn hiện và máy chủ tự bỏ qua trường không khớp loại. Danh sách dưới cùng đếm bản sao khả dụng trên tổng số bản, cùng nguồn dữ liệu với trang tra cứu.

![Hình 5.9. Quản lý độc giả](ui/readers.jpg)

Mỗi dòng có loại bạn đọc (sinh viên, giảng viên, cán bộ); loại này quyết định hạn mức mượn qua `BorrowPolicy`, còn thời hạn mượn lấy theo chính sách gắn với tài liệu. Nút **Khoá thẻ** dùng kiểu nguy hiểm (`.btn-danger`) và hỏi xác nhận trước khi thực hiện.

![Hình 5.10. Đơn mua và duyệt](ui/purchases.jpg)

Cột cam kết chi tính tổng `total_cost` của các đơn đã duyệt nhưng chưa nhận trong năm, trừ chính đơn đang xét — nhờ vậy duyệt một đơn không thể vượt ngân sách dù hai thủ thư duyệt gần như cùng lúc.

Màn hình **Nhà cung cấp** (`/librarian/suppliers`, thủ thư và quản trị) liệt kê nhà cung cấp kèm form thêm/sửa dùng `.page-head` và `.form-field`; xoá nhà cung cấp hỏi xác nhận và bị chặn ở tầng service (và bởi khoá ngoại `fk_po_supplier`) khi còn đơn mua, với thông báo lỗi thay vì để lỗi CSDL lộ ra. Màn hình **Quản lý ngân sách** (`/admin/budgets`, chỉ quản trị) hiển thị năm, tổng ngân sách, đã chi, còn lại và cột **Mức sử dụng** dạng thanh tiến độ kèm phần trăm (chuyển màu cảnh báo từ 80%, đỏ khi đã chi hết); khi sửa tổng, hệ thống từ chối giá trị nhỏ hơn số đã chi hoặc nhỏ hơn tổng đã chi cộng tiền các đơn `APPROVED` chưa nhận trong năm, nên không thể thu hẹp hạn mức dưới các cam kết đã duyệt. Form lập đơn mua có liên kết **Tạo tài liệu mới** mở `/librarian/documents` ở tab mới; sau khi lưu tài liệu, thủ thư tải lại form đơn mua để chọn tài liệu vừa tạo.

![Hình 5.11. Báo cáo thống kê](ui/reports.jpg)

Bốn báo cáo (sách mượn nhiều, bạn đọc tích cực, quá hạn, kiểm kê kho) dùng chung một khung lọc; mỗi báo cáo xuất được CSV với cùng cột đang thấy trên màn hình. Trang tổng hợp đặt ô quá hạn cạnh lưới bốn thẻ báo cáo và hai bảng nằm cạnh nhau từ 1020 px; cột lượt mượn có thanh `<progress class="share-meter" aria-hidden="true">` tỷ lệ với giá trị lớn nhất trong bảng, còn số và nhãn loại tài liệu/trạng thái vẫn đọc được bằng chữ.

![Hình 5.12. Chi tiết tài liệu — loại tài liệu, đặc điểm loại, mã Dewey và ISBN](ui/detail.jpg)

Trang chi tiết in cả ba lớp thông tin phân loại: loại tài liệu (`Sách in`), câu mô tả do `DocumentType.describe()` sinh, mã Dewey của thể loại và ISBN đọc từ `book_detail`. Với tài liệu điện tử, cùng trang hiện `Tài liệu điện tử` và không có nút đặt trước vì `isReservable()` trả `false`.

## 5.5. Cài đặt và chạy

```powershell
# Nạp schema và dữ liệu mẫu (MariaDB ở cổng 3307); dùng cmd /c để giữ đúng UTF-8
cmd /c "mysql -h 127.0.0.1 -P 3307 -u root --default-character-set=utf8mb4 < src\main\resources\schema.sql"
cmd /c "mysql -h 127.0.0.1 -P 3307 -u root --default-character-set=utf8mb4 < docs\seed-data.sql"

# Kiểm tra chất lượng và kiểm thử
.\mvnw.cmd -B clean verify

# Đóng gói và triển khai
.\mvnw.cmd -B -DskipTests package
Copy-Item target\quanlythuvien.war C:\xampp\tomcat\webapps\quanlythuvien.war
C:\xampp\tomcat\bin\startup.bat
```

Thông tin kết nối đọc từ biến môi trường `DB_URL`, `DB_USER`, `DB_PASSWORD`; giá trị mặc định chỉ dành cho máy phát triển và không có mật khẩu nào bị viết cứng trong mã nguồn. Đồ án dùng Maven làm hệ thống build duy nhất nhưng vẫn mở và chạy trực tiếp trong NetBeans: mở thư mục gốc, gắn Tomcat, đặt context path `/quanlythuvien` rồi bấm Run. Khi nạp `seed-data.sql` bằng Windows PowerShell 5.1, không pipe `Get-Content` vào `mysql` vì `$OutputEncoding` mặc định là ASCII sẽ biến chữ có dấu thành `?`; dùng hai lệnh `cmd /c` ở trên.

Ngoài cách chép WAR thủ công, `Dockerfile` dựng ảnh hai tầng: Maven 3.9 + JDK 17 để build (chạy cả test và quality gate, không bỏ qua test), rồi `tomcat:9-jdk17-temurin` chạy `webapps/ROOT.war` bằng tài khoản không phải root (`appuser`) và có `HEALTHCHECK` gọi `/login`; cấu hình CSDL truyền vào bằng `-e DB_URL=... -e DB_USER=... -e DB_PASSWORD=...`. Ứng dụng dùng `javax.servlet` nên ảnh Tomcat 10 trở lên không dùng được — đây là ràng buộc của servlet API, không phải lựa chọn tuỳ ý.

**Bảng 5.2. Tài khoản dùng thử**

| Tài khoản | Vai trò | Dùng để |
|-----------|---------|---------|
| `admin` | Quản trị | Duyệt đơn mua, quản lý ngân sách theo năm, miễn phạt, chạy tác vụ hết hạn giữ chỗ |
| `librarian1` | Thủ thư | Mượn, trả, hậu kiểm, thu phạt, quản lý nhà cung cấp, lập đơn mua |
| `reader1` … `reader5` | Bạn đọc | Đặt trước, tự trả, xem phạt |

Mật khẩu của bảy tài khoản mẫu được ghi trong `docs/test-data.md`, không đưa vào báo cáo. Hash mẫu dùng 210.000 vòng lặp, tài khoản tạo mới dùng 600.000 vòng; số vòng lặp đọc từ chính chuỗi hash nên cả hai đều xác thực được.

**Bảng 5.3. Đường dẫn chính theo vai trò**

| Vai trò | Đường dẫn | Việc cần làm |
|---------|-----------|--------------|
| Khách | `/catalog`, `/catalog/detail?id=...` | Tra cứu theo từ khoá, xem tình trạng và vị trí kệ |
| Bạn đọc | `/reader/dashboard`, `/reader/loans`, `/reader/reservations`, `/reader/fines`, `/reader/profile` | Xem phiếu đang mượn, đặt trước, xem phạt, đổi mật khẩu |
| Thủ thư | `/librarian/dashboard`, `/librarian/documents`, `/librarian/readers` | Quản lý tài liệu và bạn đọc |
| Thủ thư | `/librarian/loans/checkout`, `/librarian/loans/return`, `/librarian/loans/inspect` | Mượn, trả, hậu kiểm |
| Thủ thư | `/librarian/fines`, `/librarian/purchases`, `/librarian/reports` | Thu phạt, lập đơn mua, xem và tải báo cáo |
| Thủ thư | `/librarian/suppliers` | Quản lý nhà cung cấp: thêm, sửa, xoá (chặn xoá khi còn đơn mua) |
| Quản trị | `/admin/dashboard`, `/admin/fines/waive`, `/admin/purchases`, `/admin/reservations/expire` | Miễn phạt, duyệt đơn, chạy tác vụ hết hạn giữ chỗ |
| Quản trị | `/admin/budgets` | Quản lý ngân sách theo năm: xem năm, tổng, đã chi, còn lại; thêm năm mới; sửa tổng |

Nguyên tắc chung khi dùng: mọi thao tác thay đổi dữ liệu là form POST có CSRF token; sau khi xử lý, ứng dụng chuyển hướng về trang danh sách kèm thông báo xanh (thành công) hoặc đỏ (bị từ chối, kèm lý do cụ thể bằng tiếng Việt). Dữ liệu đã nhập được giữ lại khi có lỗi.

# Chương 6. Kiểm thử và đánh giá

Chương này trình bày kế hoạch kiểm thử, kết quả thực tế và đối chiếu với bốn mục tiêu ở Chương 1. Các con số dưới đây lấy từ lần chạy `.\mvnw.cmd verify` gần nhất trên máy phát triển.

## 6.1. Chiến lược kiểm thử

Đồ án dùng ba lớp kiểm thử, mỗi lớp trả lời một câu hỏi khác nhau (Bảng 6.1). Cách chia này tránh việc dùng integration test cho những thứ có thể kiểm tra bằng unit test, và tránh tin vào unit test cho những hành vi chỉ đúng khi có CSDL thật.

**Bảng 6.1. Ba lớp kiểm thử**

| Lớp | Công cụ | Câu hỏi trả lời | Số lượng |
|-----|---------|-----------------|----------|
| Unit test | JUnit 5 + Mockito | Luật nghiệp vụ đúng chưa, khi không có CSDL? | 645 lượt chạy trên 72 tệp XML (67 lớp + 5 lớp lồng) |
| Integration test | JUnit 5 + MariaDB thật qua `DB_IT_URL` | SQL, trigger, transaction có đúng trên CSDL thật? | 30 test trong 6 lớp |
| Kiểm thử thủ công | Trình duyệt + Tomcat | Người dùng thật có đi hết được luồng không? | 17 ca + 11 bước smoke |

Integration test không dùng Testcontainers mà kết nối tới MariaDB có thật, bật bằng profile `it` và biến `DB_IT_URL`; nếu thiếu biến này, sáu lớp IT tự bỏ qua để `.\mvnw.cmd verify` vẫn chạy được trên máy không có CSDL. CI thì bắt buộc chạy IT: một bước kiểm tra số tệp báo cáo và nội dung `tests="0"`, nếu sáu lớp IT không thật sự chạy thì pipeline đỏ — đây là bài học từ một lần CI xanh giả.

Mọi IT tự tạo dữ liệu với tiền tố riêng (`ITL*`, `ITF*`, `ITR*`) và tự xoá sau khi chạy, nên không làm hỏng dữ liệu demo. Riêng bài kiểm thử quét hết hạn giữ chỗ có tác dụng toàn CSDL, nên nó tự bỏ qua nếu phát hiện có đặt trước không phải của mình — thà mất một bài kiểm thử còn hơn sửa dữ liệu của người khác.

## 6.2. Kết quả kiểm thử tự động

**Bảng 6.2. Kết quả kiểm thử tự động**

| Hạng mục | Kết quả |
|----------|---------|
| `.\mvnw.cmd clean verify` (unit) | 645 test, 0 lỗi, 0 bỏ qua — BUILD SUCCESS |
| `.\mvnw.cmd verify -Pit` (unit + IT) | 645 unit + 30 IT — cần MariaDB thật (`DB_IT_URL`) |
| Phủ dòng (JaCoCo, unit) | 63,2 % (4.068/6.432 dòng) — ngưỡng yêu cầu 45 % |
| Phủ nhánh (JaCoCo, unit) | 55,1 % (1.256/2.278 nhánh) — ngưỡng yêu cầu 35 % |
| Checkstyle | 0 vi phạm |
| SpotBugs (effort Max) | 0 cảnh báo |
| PMD | 0 vi phạm |
| CI | 6 job: validate, static-analysis, test (kèm MariaDB service), build, dependency-check, pr-gate |

**Cách đếm, để người phản biện đối chiếu được:** `src/test/java` có 664 chú thích `@Test`/`@ParameterizedTest` (659 `@Test` + 5 `@ParameterizedTest`) trên 74 tệp `.java` gồm 67 lớp test đơn vị, 6 lớp `*IT` và 1 helper `FakeJdbc.java`. Trong đó 30 chú thích nằm trong sáu lớp `*IT` chỉ chạy với profile `it`; các phương thức tham số hoá sinh nhiều lượt chạy nên Surefire ghi **645 lượt chạy** trên 72 tệp XML (gồm các lớp lồng) và Failsafe ghi **30 lượt IT** trên 6 tệp XML khi có `DB_IT_URL`. Con số trích dẫn lấy trực tiếp từ báo cáo Surefire/Failsafe.

**Bảng 6.3. Sáu lớp integration test**

| Lớp IT | Số test | Chứng minh điều gì |
|--------|---------|---------------------|
| `PurchaseReceiveIT` | 3 | Nhận hàng sinh bản sao, trừ ngân sách; rollback toàn bộ khi ô kệ đầy; audit ghi đúng action cho từng bước submit/approve/receive/cancel |
| `LoanDaoIT` | 1 | Phạt trễ tính đúng theo đồng hồ khi trả trễ (5 ngày, giá 200.000đ → 5.000đ) |
| `FineDaoIT` | 3 | Tính phạt hai lần vẫn idempotent; thu phạt ghi đúng người thu; miễn phạt cần quyền ADMIN, lý do và ghi audit `FINE_WAIVED` |
| `ReservationDaoIT` | 5 | Không đặt trước được tài liệu điện tử; luồng trả sách → quét hạn giữ → giao sách; huỷ đặt trước nhả bản `RESERVED`; hết hạn chuyển người kế tiếp |
| `DocumentSearchIT` | 5 | Tìm theo Dewey, ISBN, tiêu đề, lọc thể loại; gộp nhiều tác giả vẫn một dòng |
| `DeskServiceIT` | 13 | Tạo/đổi mã độc giả một lần mỗi ngày; mượn trực tiếp bản sao `AVAILABLE`, từ chối bản đã cho mượn và bản còn hàng chờ chưa có bản `RESERVED`, hai luồng mượn đồng thời chỉ một thắng; giao sách đặt trước; rollback khi một dòng sai; nhận trả và tính phạt ngay; hai luồng nhận trả đồng thời giữ đúng một bản `RESERVED`; bốn luồng song song giao sách, huỷ đặt trước, nhận trả và quét hết hạn trên cùng một tài liệu không deadlock và giữ bất biến `RESERVED ≤ PENDING` |

## 6.3. Ca kiểm thử nộp kèm

Mười bảy ca dưới đây là bộ dữ liệu kiểm thử nộp kèm, trích chọn từ 645 unit test và 30 integration test, gồm cả trường hợp hợp lệ, không hợp lệ, biên và phân quyền. Cột "Thực tế" chỉ ghi kết quả đã chạy.

**Bảng 6.4. Mười bảy ca kiểm thử nộp kèm**

| Mã | Chức năng | Điều kiện | Dữ liệu vào | Kỳ vọng | Thực tế | Đạt |
|----|-----------|-----------|-------------|---------|---------|-----|
| TC-IT-01 | Nhận hàng | Đơn đã duyệt, ô kệ còn chỗ | 2 cuốn `ITDOC1`, giá 50.000đ | Tạo 2 bản sao, mã vạch duy nhất, ngân sách +100.000đ, đơn `RECEIVED`, có audit | Đúng như kỳ vọng | Có |
| TC-IT-02 | Nhận hàng vượt sức chứa | Đơn thứ hai vượt sức chứa ô kệ | Như trên, ô kệ đầy | `LibraryException`; không tạo bản sao; ngân sách không đổi; đơn vẫn `APPROVED` | Đúng như kỳ vọng | Có |
| TC-IT-03 | Tạo và đổi mã độc giả | Chưa có mã; đổi lần đầu; đổi lần hai trong ngày | Tài khoản bạn đọc `ITD*` | Mã 8 ký tự được tạo; đổi lần đầu thay mã cũ; đổi lần hai bị từ chối; mỗi tài khoản đúng 1 mã | Đúng như kỳ vọng | Có |
| TC-IT-04 | Rollback khi một đặt trước sai | Hai đặt trước `PENDING`, một đặt trước của người khác | Mã độc giả, hai mã đặt trước | `LibraryException`; không tạo phiếu nào; hai đặt trước vẫn `PENDING`; bản sao không đổi trạng thái | Đúng như kỳ vọng | Có |
| TC-IT-05 | Trả trễ 5 ngày | Hạn 07/12, trả 12/12 | Giá 200.000đ | Phạt `OVERDUE`, `days_late=5`, `amount=5.000đ`; phiếu `RETURNED` | Đúng như kỳ vọng | Có |
| TC-IT-06 | Tính phạt hai lần | Gọi `assess` hai lần | Trễ 3 ngày, giá 100.000đ | Chỉ 1 dòng phạt, `amount=1.500đ` | Đúng như kỳ vọng | Có |
| TC-IT-07 | Thu phạt hai lần | Khoản phạt chưa thu | Thu bởi `ITFLIB1`, ngày 12/12 | Lần đầu `paid=TRUE`, có ngày thu; lần hai bị từ chối | Đúng như kỳ vọng | Có |
| TC-IT-08 | Miễn phạt sai quyền | Ba lần thử | Lý do rỗng; thủ thư; quản trị có lý do | Hai lần đầu bị từ chối; lần ba ghi đủ người, thời điểm, lý do + 1 audit | Đúng như kỳ vọng | Có |
| TC-IT-09 | Đặt trước ebook | Tài liệu loại `EBOOK` | `ITREDOC1` | `LibraryException` chứa "điện tử"; không có dòng `reservation` | Đúng như kỳ vọng | Có |
| TC-IT-10 | Hết hạn giữ chỗ | Hold 1 hết hạn, độc giả 2 chờ sau | Dữ liệu IT | Hold 1 `EXPIRED`; hold 2 được cấp hạn mới; checkout 2 thành công | Đúng như kỳ vọng | Có |
| TC-IT-11 | Giao sách tại quầy | Đặt trước `PENDING`, bản sao `RESERVED` | Mã độc giả của bạn đọc, một đặt trước | Tạo phiếu, đặt trước `FULFILLED`, bản sao `ON_LOAN`; nhận trả hỏng nặng sinh phạt 50 % | Đúng như kỳ vọng | Có |
| TC-IT-12 | Mượn trực tiếp tại quầy | Bản sao `AVAILABLE`, bạn đọc có mã | Mã độc giả của bạn đọc, bản sao `CP...` | Tạo phiếu, bản sao `ON_LOAN`; mượn lại chính bản sao đó bị từ chối, không thêm phiếu | Đúng như kỳ vọng | Có |
| TC-UT-01 | Vượt trần đơn mua | Biên trên | Đơn giá 100.000.000đ; số lượng 10.000 | Cả hai bị từ chối; không gọi `insertOrder` | Đúng như kỳ vọng | Có |
| TC-UT-02 | Vượt số dòng đơn | Biên 50/51 dòng | Form 50 dòng và 51 dòng | 50 dòng nhận; 51 dòng bị từ chối với thông báo nêu giới hạn | Đúng như kỳ vọng | Có |
| TC-UT-03 | Chặn xoá nhà cung cấp còn đơn | `SUP1` còn 2 đơn mua | `SupplierService.delete("SUP1")` | `LibraryException` chứa "đang có đơn mua"; không gọi `delete` | Đúng như kỳ vọng | Có |
| TC-UT-04 | Ngân sách trùng năm | Đã có ngân sách năm 2026 (50.000.000đ) | `BudgetService.create(2026, 40.000.000đ)` | `LibraryException` chứa "đã tồn tại"; không gọi `insert` | Đúng như kỳ vọng | Có |
| TC-UT-05 | Giảm hạn mức dưới đã chi và cam kết | Năm 2026: tổng 50.000.000đ, đã chi 10.000.000đ, đơn `APPROVED` chưa nhận 20.000.000đ | `BudgetService.updateTotal("B001", 25.000.000đ)` | `LibraryException` chứa "chưa nhận"; không gọi `updateTotal` | Đúng như kỳ vọng | Có |

## 6.4. Kiểm thử thủ công

Ngoài kiểm thử tự động, đồ án có một lượt smoke test trên Tomcat 8.5 với MariaDB XAMPP (Bảng 6.5).

**Bảng 6.5. Kiểm thử thủ công trên Tomcat**

| Bước | Kỳ vọng | Kết quả |
|------|---------|---------|
| Mở `/login` | Trang đăng nhập hiển thị tiếng Việt đúng dấu | 200 OK |
| Đăng nhập `librarian1` | Chuyển tới `/librarian/dashboard`, menu theo vai trò | 200 OK |
| Mở `/catalog` khi chưa đăng nhập | Xem được danh mục công khai | 200 OK |
| Mở `/librarian/reports` | Bốn báo cáo hiển thị số liệu thật | 200 OK |
| Tải CSV báo cáo | `Content-Type: text/csv`, có `Content-Disposition`, `Cache-Control: no-store` | Đúng |
| Truy cập `/librarian/reports/` (index) | 404 thay vì CSV rỗng | Đúng |
| Gửi form không có CSRF token | Bị chặn 403, không có thay đổi dữ liệu | Đúng |
| Mở `/librarian/dashboard` | Bốn số đầu việc đọc từ CSDL: 6 phiếu đang mượn, 1 chờ hậu kiểm, 2 khoản phạt chưa thu, 1 đặt trước | 200 OK, số khớp dữ liệu |
| Mở `/catalog/detail?id=DOC001` | Hiện nhan đề, tình trạng và vị trí kệ của từng bản sao | 200 OK |
| Mở `/khong-ton-tai` | Trang 404 tiếng Việt, không phải trang trắng của Tomcat | 404, có nội dung |
| `GET /logout`, rồi `POST /logout` có token, rồi POST thiếu token | GET bị từ chối; POST xoá phiên và về `/login`; thiếu token thì 403 | 405 / 302 / 403 |

## 6.5. Đối chiếu với mục tiêu

**Bảng 6.6. Đối chiếu mục tiêu với kết quả**

| Mục tiêu | Bằng chứng | Đạt |
|---|---|---|
| M1. Ứng dụng chạy được, bao phủ một vòng nghiệp vụ | 5 module, 20 servlet, 37 tệp JSP, smoke test 11 bước trên Tomcat | Đạt |
| M2. Nhất quán khi thao tác đồng thời | `DeskServiceIT.borrowAtDesk_Concurrent_OneWinsAndOneIsRejected` hai luồng mượn chỉ một thành công; `handoverCancelReturnSweep_ConcurrentOnOneDocument_StayConsistent` bốn thao tác song song không deadlock và giữ bất biến `RESERVED ≤ PENDING`; khoá bi quan tài liệu-trước + retry trong `TransactionSupport` | Đạt |
| M3. Ràng buộc hai lớp | 12 trigger, 22 ràng buộc `CHECK`, 34 khoá ngoại; `TC-IT-02` rollback khi ô kệ đầy | Đạt |
| M4. Chất lượng mã có kiểm chứng | 645 lượt unit test, 30 IT, phủ 63,2 % dòng (unit), 0 vi phạm Checkstyle/SpotBugs/PMD | Đạt |

## 6.6. Hạn chế của phần kiểm thử

- Chưa đo độ trễ và tải thực tế; chưa có kiểm thử hiệu năng, nên yêu cầu "dưới 2 giây" ở Bảng 3.3 mới chỉ quan sát trên dữ liệu mẫu.
- Giao diện chưa có kiểm thử tự động, nên một thay đổi JSP có thể làm hỏng hiển thị mà test vẫn xanh. Lượt rà soát cuối là ví dụ thật: hai record thiếu getter khiến biểu thức EL ném `PropertyNotFoundException`, dashboard và trang chi tiết trả 500 trong khi 592 unit test vẫn xanh; lỗi chỉ lộ khi mở trang thật. Tương tự, `NotificationItem` thiếu getter JavaBean khiến `/notifications` trả 500 khi tài khoản có ít nhất một thông báo; đã bổ sung getter và thêm `NotificationItemTest` chặn hồi quy ở mức bean property.
- CI chưa chạy trên repository thật (đồ án nộp offline), nên cấu hình CI mới được kiểm chứng bằng cách chạy lặp lại các lệnh tương đương ở máy cục bộ.
- Độ phủ 63,2 % dòng (đo trên bộ unit) là mức khởi đầu; phần chưa phủ chủ yếu là các servlet và nhánh xử lý lỗi hiếm gặp.

# Chương 7. Kết luận

## 7.1. Kết quả đạt được

- Hoàn thành năm module với luồng chính chạy được từ giao diện tới CSDL, không có chức năng nào chỉ là giao diện rỗng.
- Cài đặt đầy đủ bốn loại biểu đồ phân tích (use case, lớp, hoạt động, tuần tự), hai biểu đồ thiết kế (thành phần, triển khai), ba biểu đồ trạng thái và một ERD; tên lớp, tên bảng trong sơ đồ đối chiếu được với mã nguồn.
- Kiểm soát được tranh chấp dữ liệu: bài kiểm thử hai luồng mượn đồng thời chứng minh chỉ một yêu cầu thành công.
- Duy trì kỷ luật chất lượng: 645 lượt unit test, 30 integration test, độ phủ dòng 63,2 % (unit), không vi phạm Checkstyle, SpotBugs, PMD.
- Các ràng buộc nghiệp vụ quan trọng được bảo vệ hai lớp (service và CSDL), nên dữ liệu vẫn đúng khi có công cụ khác ghi trực tiếp.

## 7.2. Hạn chế

- Chưa gửi email thật; thông báo mới dừng ở bảng `notification_log` và hiển thị trong ứng dụng.
- Báo cáo chưa có biểu đồ trực quan (chỉ bảng số và CSV) và chưa hỗ trợ chọn khoảng thời gian tuỳ ý.
- Giao diện mới được kiểm tra bằng ảnh chụp ở 390 px, 768 px và 1440 px, chưa thử trên Safari/Firefox thật; bảng nhiều cột phải cuộn ngang trong vùng nội dung trên điện thoại.
- Bảng `author` chưa có màn hình CRUD riêng: form tài liệu cho nhập tên tác giả tự do và tự thêm `author` mới khi lưu, nhưng chưa sửa/xoá được thông tin tác giả (ngày sinh, quốc tịch, tiểu sử).
- Ngoài tài liệu và bản sao, một số danh mục phụ **không có màn hình quản trị**: thể loại, nhà xuất bản, khu–kệ–ô và việc đổi trạng thái bản sao thủ công đều chỉ đọc từ dữ liệu mẫu hoặc do luồng nghiệp vụ tự cập nhật; nhà cung cấp và ngân sách năm đã có màn hình quản trị riêng (`/librarian/suppliers`, `/admin/budgets`). Báo cáo ghi rõ điều này để không ai kỳ vọng một trang CRUD không tồn tại.
- Thao tác thêm/sửa/xoá nhà cung cấp và cập nhật ngân sách chưa ghi vào `audit_log`; nhật ký thao tác hiện phủ các luồng mượn/trả/phạt/mua sắm đã có.
- Luật gia hạn đọc hạn mức từ bảng `loan_policy`, nhưng chưa có màn hình cấu hình chính sách; muốn đổi hạn mức phải sửa dữ liệu trực tiếp.
- Quy trình hậu kiểm chưa lưu ảnh minh chứng tình trạng sách; chỉ có mức hư hỏng do thủ thư chọn.
- Cây `DocumentType` hiện mới đa hình về khả năng và mô tả loại tài liệu (`allowsPhysicalCopies()`, `storesBookDetails()`, `describe()`), chưa có thuật toán riêng khác nhau cho từng lớp con; phần đa hình tính toán tập trung ở `BorrowPolicy`, `FineStrategy` và `LibraryObserver`.

## 7.3. Hướng phát triển

1. Bổ sung hàng đợi công việc cho thông báo (email, Zalo, Telegram) dựa trên `LibraryObserver` hiện có.
2. Thêm biểu đồ thống kê trên trang báo cáo và bộ lọc theo khoảng ngày.
3. Bổ sung kiểm thử giao diện bằng Playwright và kiểm thử hiệu năng bằng một công cụ đo tải.
4. Đóng gói Docker Compose (Tomcat + MariaDB) để triển khai bằng một lệnh.
5. Thêm màn hình cấu hình `loan_policy` (số ngày mượn, số lần gia hạn) để thay đổi chính sách không cần sửa CSDL trực tiếp, và bổ sung đặt trước theo lịch (đặt trước bản sao sẽ về trong tương lai).

# Tài liệu tham khảo

1. Oracle, *Java Platform, Standard Edition 17 API Specification*, 2021. [Trực tuyến]. Có tại: https://docs.oracle.com/en/java/javase/17/docs/api/
2. Eclipse Foundation, *Jakarta Servlet Specification, Version 3.1*, 2013.
3. MariaDB Foundation, *MariaDB Documentation: Transactions, Locking, Triggers, CHECK Constraints*. [Trực tuyến]. Có tại: https://mariadb.com/kb/en/documentation/
4. OWASP Foundation, *Password Storage Cheat Sheet*. [Trực tuyến]. Có tại: https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html
5. OWASP Foundation, *Cross-Site Request Forgery Prevention Cheat Sheet*. [Trực tuyến]. Có tại: https://cheatsheetseries.owasp.org/cheatsheets/Cross-Site_Request_Forgery_Prevention_Cheat_Sheet.html
6. M. Fowler, *Patterns of Enterprise Application Architecture*. Boston: Addison-Wesley, 2002.
7. E. Gamma, R. Helm, R. Johnson và J. Vlissides, *Design Patterns: Elements of Reusable Object-Oriented Software*. Reading: Addison-Wesley, 1994.
8. JUnit Team, *JUnit 5 User Guide*. [Trực tuyến]. Có tại: https://junit.org/junit5/docs/current/user-guide/
9. JaCoCo, *JaCoCo Java Code Coverage Library — Documentation*. [Trực tuyến]. Có tại: https://www.jacoco.org/jacoco/trunk/doc/
10. Apache Software Foundation, *Apache Tomcat 8.5 Documentation*. [Trực tuyến]. Có tại: https://tomcat.apache.org/tomcat-8.5-doc/
11. B. Wooldridge, *HikariCP — Fast, simple, reliable JDBC connection pool*. [Trực tuyến]. Có tại: https://github.com/brettwooldridge/HikariCP

# Phụ lục A. Hướng dẫn cài đặt

1. Cài JDK 17 và MariaDB 10.x. Tạo CSDL `thuvien` với bảng mã `utf8mb4`.
2. Nạp `src/main/resources/schema.sql` rồi `docs/seed-data.sql` bằng dòng lệnh trong mục 5.5.
3. Đặt biến môi trường nếu dùng cổng hoặc tài khoản khác: `DB_URL`, `DB_USER`, `DB_PASSWORD`.
4. Chạy `.\mvnw.cmd -B clean verify` để kiểm tra chất lượng; kết quả mong đợi là BUILD SUCCESS với 645 test.
5. Đóng gói WAR, chép vào `webapps` của Tomcat, đặt tên `quanlythuvien.war` để context là `/quanlythuvien`.
6. Mở `http://localhost:8080/quanlythuvien/` và đăng nhập bằng tài khoản trong Bảng 5.2.

# Phụ lục B. Trích đoạn script CSDL

Đoạn dưới đây là phần ràng buộc của bảng `fine_record` và trigger tính phạt trễ, trích từ `src/main/resources/schema.sql`.

```sql
CREATE TABLE fine_record (
    id             VARCHAR(20) PRIMARY KEY,
    loan_id        VARCHAR(20) NOT NULL,
    fine_type      ENUM('OVERDUE','DAMAGE','LOST') NOT NULL,
    damage_level   ENUM('LIGHT','HEAVY','UNUSABLE') NULL,
    base_price     DECIMAL(12,2) NOT NULL,
    days_late      INT NOT NULL DEFAULT 0,
    amount         DECIMAL(12,2) NOT NULL,
    paid           BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_fine_loan FOREIGN KEY (loan_id) REFERENCES loan(id),
    CONSTRAINT ck_fine_amount CHECK (amount >= 0),
    CONSTRAINT ck_fine_days CHECK (days_late >= 0),
    CONSTRAINT ck_fine_damage CHECK (
        (fine_type = 'DAMAGE' AND damage_level IS NOT NULL)
        OR (fine_type <> 'DAMAGE' AND damage_level IS NULL))
);
```

# Phụ lục C. Phân công công việc

**Bảng C.1. Phân công công việc**

| Thành viên | Công việc | Tỷ lệ |
|---|---|---|
| TV1 — Nguyễn Thành Trung (1127470) | Tài liệu, danh mục, vị trí kệ, tìm kiếm theo Dewey/ISBN | — |
| TV2 — Nguyễn Quý Việt (1018870) | Mượn, trả, gia hạn, hậu kiểm, đặt trước, mã độc giả tại quầy, tính phạt | — |
| TV3 — Lê Minh Tuyên (1257570) | Độc giả và hạn mức mượn | — |
| TV4 — Trần Anh Tuấn (1337270) | Mua sắm, nhà cung cấp, ngân sách, duyệt đơn; bảo mật và kiểm thử | — |
| TV5 — Đặng Văn Bách (1212470) | Dashboard, báo cáo, thông báo | — |

Bảng phân công ghi họ tên và mã số sinh viên của năm thành viên theo nhóm TV1–TV5; cột **Tỷ lệ** để trống chờ nhóm chốt con số đóng góp cuối cùng.
