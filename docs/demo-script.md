# Kịch bản demo — Hệ thống quản lý thư viện

Mục tiêu: trong 7–10 phút, chứng minh đủ năm module chạy thật, có cả một nhánh bị từ chối và một nhánh sinh dữ liệu (phạt, bản sao mới).

## Chuẩn bị (làm trước, không tính vào thời gian demo)

```powershell
# 1. Nạp lại CSDL sạch + dữ liệu mẫu
mysql -h 127.0.0.1 -P 3307 -u root < src\main\resources\schema.sql
mysql -h 127.0.0.1 -P 3307 -u root < docs\seed-data.sql

# 2. Build và triển khai
.\mvnw.cmd -B -DskipTests package
Copy-Item target\quanlythuvien.war C:\xampp\tomcat\webapps\quanlythuvien.war
C:\xampp\tomcat\bin\startup.bat
```

Mở sẵn hai cửa sổ trình duyệt (một dùng để đăng nhập thủ thư, một để đăng nhập bạn đọc) và một cửa sổ terminal đã `cd` vào thư mục đồ án.

Tài khoản: `admin` / `librarian1` / `reader1` — mật khẩu chung `123456`.

## Bước 1 — Tra cứu công khai (module TV1)

1. Mở `http://localhost:8080/quanlythuvien/catalog` khi **chưa** đăng nhập.
2. Gõ một phần nhan đề vào ô tìm kiếm, ví dụ `Java`.
3. Mở chi tiết một tài liệu.

**Nói:** "Khách chưa đăng nhập vẫn tra cứu được. Trang chi tiết hiển thị số bản sao sẵn sàng, vị trí kệ và ô kệ — lấy từ view `v_document_availability` và `v_copy_location`, không đếm ở tầng Java."

## Bước 2 — Đăng nhập và xem dữ liệu cá nhân (TV3 + TV2)

1. Đăng nhập `reader1 / 123456` ở cửa sổ thứ hai.
2. Xem `/reader/loans` (phiếu đang mượn), `/reader/fines` (các khoản phạt), `/reader/profile`.
3. Thử đổi mật khẩu sang mật khẩu ngắn 3 ký tự.

**Nói:** "Đổi mật khẩu bị từ chối kèm lý do, form giữ nguyên dữ liệu đã nhập. Mật khẩu lưu dạng PBKDF2, không lưu thô."

## Bước 3 — Mượn sách tại quầy: nhánh thành công (TV2)

1. Cửa sổ thủ thư: đăng nhập `librarian1 / 123456`, mở `/librarian/loans/checkout`.
2. Nhập mã bạn đọc `P001` và mã bản sao `CP002` (bản sao đang `AVAILABLE` trong dữ liệu mẫu).
3. Gửi form.

**Nói:** "Hệ thống khoá bản sao rồi khoá bạn đọc trong cùng một transaction, nên hai thủ thư bấm cùng lúc chỉ một người thành công — điều này có bài kiểm thử hai luồng chứng minh."

## Bước 4 — Mượn sách: nhánh bị từ chối (TV2 + TV4)

1. Vẫn ở form mượn, nhập **cùng** bản sao `CP002` vừa mượn ở bước 3.
2. Gửi form.

**Nói:** "Bản sao đã `ON_LOAN` nên bị từ chối ngay ở bước kiểm tra trạng thái, không tạo phiếu dở. Thông báo nêu đúng lý do, không phải lỗi 500."

Tuỳ chọn: mượn tiếp cho `P001` cho tới khi vượt hạn mức để thấy thông báo hạn mức; hoặc dùng `P007` (`reader5`) — tài khoản đang bị vô hiệu hoá — để thấy nhánh từ chối thẻ.

## Bước 5 — Trả sách và hậu kiểm: sinh phạt (TV2 + TV4)

1. Mở `/librarian/loans`, chọn một phiếu quá hạn và bấm trả (hoặc dùng form `/librarian/loans/return`).
2. Mở `/librarian/loans/inspect`, đánh giá bản sao vừa trả là **hư hỏng nhẹ** (chọn **Mất sách** ở lượt khác để thấy phạt đền 110%).

**Nói:** "Trả sách chưa đưa bản sao về ngay trạng thái sẵn sàng; nó sang `PENDING_INSPECTION` để thủ thư đánh giá. Phạt trễ tính theo số ngày và phần trăm giá bìa, có trần 100 % giá trị."

3. Mở `/librarian/fines` để thấy khoản phạt vừa sinh.

## Bước 6 — Miễn phạt và mua sắm (TV4)

1. Đăng nhập `admin / 123456`, mở `/admin/fines/waive`, miễn một khoản phạt **không** nhập lý do → bị từ chối.
2. Nhập lý do → thành công; mở nhật ký để thấy dòng `FINE_WAIVED`.
3. Mở `/admin/purchases`, duyệt đơn `PO004` (đang `SUBMITTED`; đơn `DRAFT` không duyệt được), rồi nhận hàng ở `/librarian/purchases`.

**Nói:** "Miễn phạt bắt buộc quyền ADMIN và bắt buộc có lý do; hành động được ghi audit. Duyệt đơn phải tính cả tiền các đơn đã duyệt mà chưa nhận, nên hai đơn duyệt liên tiếp không thể vượt ngân sách. Nhận hàng sinh bản sao mới đúng chính sách của tài liệu, trừ ngân sách, và rollback toàn bộ nếu ô kệ không đủ chỗ."

## Bước 7 — Báo cáo và xuất CSV (TV5)

1. Mở `/librarian/reports`.
2. Bấm tải CSV của báo cáo sách quá hạn.
3. Mở file CSV bằng Excel/Notepad.

**Nói:** "Bốn báo cáo lấy số liệu thật từ CSDL. CSV giới hạn 100 dòng, chặn công thức độc hại kiểu `=cmd`, đặt `Cache-Control: no-store`. Đường dẫn `/librarian/reports/` trả 404 chứ không trả file rỗng."

## Dự phòng khi có sự cố

| Tình huống | Cách xử lý |
|-----------|------------|
| Tomcat chưa lên | `C:\xampp\tomcat\bin\startup.bat`, đợi 10–15 giây, kiểm tra `logs\catalina.*.log` |
| Sai mật khẩu liên tục | Tài khoản bị khoá tạm sau vài lần; dùng tài khoản khác hoặc nạp lại seed |
| Dữ liệu demo bị lệch do đã thao tác nhiều | Nạp lại `schema.sql` + `seed-data.sql` (mất khoảng 5 giây) |
| Muốn chứng minh kiểm thử thay vì bấm tay | `.\mvnw.cmd -B clean verify` (426 unit test) rồi `$env:DB_IT_URL=...; .\mvnw.cmd -B verify -Pit` (thêm 14 IT) |
