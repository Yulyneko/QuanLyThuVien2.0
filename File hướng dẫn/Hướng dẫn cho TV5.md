# Hướng dẫn công việc — Thành viên 5 (Hạ tầng chung)

> **Cập nhật 24/11/2026:** bản gốc này hướng desktop/Swing. Hướng đã chốt là **web JSP/Servlet (Tomcat 9, `javax.servlet`) + bỏ pickup**. Xem `QuanLyThuVien/README.md` để có môi trường, thứ tự chạy SQL và trạng thái code hiện tại.

## 1. Cài đặt cơ sở dữ liệu

Cài XAMPP (có sẵn MySQL + phpMyAdmin để xem dữ liệu trực quan). Đa số đồ án OOP dùng MySQL nên đây là lựa chọn an toàn nhất, thầy cô cũng quen chấm kiểu này.

## 2. Tạo schema và các bảng dùng chung

Chạy file SQL để tạo database và các bảng cốt lõi mà cả 5 module đều đụng tới — làm bước này trước, đừng để ai code DAO mà chưa có bảng.

> File SQL thực tế nằm ở `QuanLyThuVien/database/schema.sql` (chạy trước) và `QuanLyThuVien/database/seed-data.sql` (chạy sau).

## 3. Thêm JDBC Driver vào project NetBeans

Chuột phải project → **Properties → Libraries → Add Library** (nếu có sẵn MySQL JDBC Driver) hoặc **Add JAR/Folder** rồi trỏ tới file `mysql-connector-j-x.x.x.jar` tải từ trang chủ MySQL.

## 4. Viết class `DatabaseConnection` (Singleton)

Class quan trọng nhất của TV5 — đảm bảo cả chương trình chỉ mở một kết nối CSDL duy nhất, 4 người còn lại đều gọi vào đây thay vì tự mở kết nối riêng.

## 5. Xây dựng cơ chế Observer (thông báo)

Một interface để module khác "đăng ký" nhận tin — báo độc giả khi sách đặt trước có sẵn, báo thủ thư khi có phiếu quá hạn.

## 6. Viết `ReportService` (thống kê, báo cáo)

Gộp dữ liệu từ bảng `loan`, `document_item`, `person` để ra báo cáo: sách mượn nhiều nhất, độc giả tích cực, danh sách quá hạn...

## 7. Dựng khung giao diện web (`layout.jsp`)

Dùng một JSP layout chung (header, menu theo vai trò, footer) để các trang con kế thừa; Servlet điều hướng, không dựng `MainFrame` Swing. Xem `QuanLyThuVien/README.md` mục 2 bước 5.
