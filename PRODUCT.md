# Product

<!-- impeccable:product-schema 1 -->

## Platform

web

## Users

- Thủ thư và quản trị viên làm việc tại quầy thư viện: tra cứu kho, ghi mượn/trả, xử lý đặt trước, thu phạt, quản lý tài liệu, độc giả, mua sắm và báo cáo.
- Độc giả: tra cứu tài liệu công khai, xem hồ sơ, phiếu mượn, đặt trước, phạt và thông báo của mình.

## Product Purpose

Hệ thống quản lý thư viện cho đồ án Java: gom tra cứu, lưu thông và nghiệp vụ thư viện vào một ứng dụng web chạy trên Tomcat, dữ liệu MariaDB. Thành công là nhân viên xử lý nhanh công việc hằng ngày và độc giả tìm thấy tài liệu mà không phải hỏi.

## Positioning

Đồ án học tập mô phỏng nghiệp vụ thư viện thực tế, ưu tiên quy trình rõ ràng, trạng thái trung thực và khả năng dùng được bằng bàn phím; không phải sản phẩm thương mại.

## Operating Context

- Ứng dụng web server-rendered (JSP/Servlet, Maven), chạy trên trình duyệt tại quầy và máy cá nhân.
- Ngôn ngữ giao diện: tiếng Việt. Thuật ngữ nghiệp vụ giữ theo mã nguồn: phiếu mượn, bản sao, hậu kiểm, đặt trước, phạt.
- Có nhiều vai trò (ADMIN, LIBRARIAN, READER); một số trang công khai như tra cứu tài liệu.

## Capabilities and Constraints

- Luồng chính: đăng nhập, tra cứu tài liệu công khai, quản lý tài liệu/bản sao, độc giả, mượn/trả, đặt trước, phạt, mua sắm/nhà cung cấp/ngân sách, báo cáo, thông báo.
- CSRF token trên form POST; phân quyền theo vai trò; dữ liệu thật lưu MariaDB.
- Không có bước build frontend; CSS/JS tĩnh trong `src/main/webapp/assets`.
- Không dùng `mvn`/`docker`; dùng `.\mvnw.cmd`; MariaDB XAMPP cổng 3307.

## Evidence on Hand

- Mã nguồn JSP/Servlet, CSS tại `src/main/webapp/assets/css/theme.css`.
- Ảnh chụp giao diện cũ tại `docs/ui/` (chỉ là tham chiếu lịch sử, không còn là chuẩn thị giác).
- Tài khoản demo: `admin`, `librarian1`, `reader1`…`reader5`, mật khẩu `123456`.

## Product Principles

1. Việc cần làm hôm nay phải nổi bật hơn số liệu trang trí.
2. Mỗi trạng thái (thành công, lỗi, trống, đang gửi) phải đọc được ngay và có lối thoát.
3. Bảng và biểu mẫu ưu tiên tốc độ quét, nhãn rõ ràng và vùng bấm đủ lớn.
4. Giữ nguyên hành vi nghiệp vụ, thông điệp lỗi và quy ước bảo mật hiện có.

## Accessibility & Inclusion

- Mục tiêu WCAG AA cho chữ và điều khiển; focus bàn phím hiển thị rõ; vùng bấm tối thiểu 44px ngoài bảng.
- Tôn trọng `prefers-reduced-motion`; không phụ thuộc màu đơn thuần để truyền đạt trạng thái.
