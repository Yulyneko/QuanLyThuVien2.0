# Kịch bản demo — Hệ thống quản lý thư viện

Mục tiêu: trong 7–10 phút, chứng minh đủ năm module chạy thật, có cả một nhánh bị từ chối và một nhánh sinh dữ liệu (phạt, bản sao mới).

## Chuẩn bị (làm trước, không tính vào thời gian demo)

```powershell
# 1. Nạp lại CSDL sạch + dữ liệu mẫu (dùng cmd /c để giữ đúng UTF-8 trong PowerShell 5.1)
cmd /c "mysql -h 127.0.0.1 -P 3307 -u root --default-character-set=utf8mb4 < src\main\resources\schema.sql"
cmd /c "mysql -h 127.0.0.1 -P 3307 -u root --default-character-set=utf8mb4 < docs\seed-data.sql"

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
3. Chọn loại tài liệu **Sách**, tick **Chỉ sách có sẵn** và đổi ô sắp xếp để thấy danh sách lọc lại, giữ nguyên tiêu chí khi bấm sang trang khác.
4. Mở chi tiết một tài liệu.

**Nói:** "Khách chưa đăng nhập vẫn tra cứu được, lọc theo thể loại, loại tài liệu, chỉ sách còn bản và sắp xếp theo tên, năm xuất bản hoặc số bản sẵn có. Trang chi tiết hiển thị số bản sao sẵn sàng đếm trực tiếp trên `document_copy`, còn vị trí kệ và ô kệ lấy từ view `v_copy_location`."

## Bước 2 — Đăng nhập và xem dữ liệu cá nhân (TV3 + TV2)

1. Đăng nhập `reader1 / 123456` ở cửa sổ thứ hai.
2. Xem `/reader/loans` (phiếu đang mượn), `/reader/fines` (các khoản phạt), `/reader/profile` — ghi lại mã độc giả 8 ký tự hiển thị ở khối "Mã độc giả tại quầy" (đổi được một lần mỗi ngày). Mở thêm **Thông báo của tôi** (`/notifications`) để xem thông báo gửi riêng cho tài khoản đang đăng nhập: cột **Trạng thái** hiển thị badge `Chưa đọc` (vàng) hoặc `Đã đọc`, dòng chưa đọc in đậm; bấm **Đánh dấu tất cả đã đọc** để chuyển toàn bộ sang `Đã đọc`.
3. Thử đổi mật khẩu sang mật khẩu ngắn 3 ký tự.

**Nói:** "Đổi mật khẩu bị từ chối kèm lý do, form giữ nguyên dữ liệu đã nhập. Mật khẩu lưu dạng PBKDF2, không lưu thô."

## Bước 3 — Giao sách đặt trước tại quầy bằng mã độc giả (TV2)

1. Cửa sổ bạn đọc: đăng nhập `reader2 / 123456`, mở `/reader/profile`, đọc **mã độc giả 8 ký tự** (tài khoản này có đặt trước `R001` cho `DOC009` đang chờ giao).
2. Cửa sổ thủ thư: đăng nhập `librarian1 / 123456`, mở `/librarian/loans/checkout`.
3. Nhập mã vừa đọc, gửi form. Màn hình hiện thẻ độc giả, khối **Sách đã đặt trước** và khối **Sách đang mượn**.
4. Tick đặt trước đang sẵn sàng, bấm **Xác nhận giao sách**.

**Nói:** "Mã gắn tài khoản và dùng lại được nhiều lần; mỗi ngày bạn đọc đổi được một lần, mã cũ mất hiệu lực ngay. Hệ thống khoá tài liệu trước, rồi khoá bạn đọc và từng đặt trước trong một transaction, nên hai quầy không thể giao cùng một bản."

**Ghi chú dữ liệu `R001`.** `R001` được dựng sẵn trong `docs/seed-data.sql` (`P002`/`DOC009`, trạng thái `PENDING`, `hold_expires_at = NULL`) ở trạng thái hợp lệ sau khi một bản vừa được trả: `DOC009` có `CP023` đang `RESERVED` cho hàng chờ và `CP024` `AVAILABLE` (`RESERVED` = 1 ≤ `PENDING` = 1). Vì `R001` chưa có hạn giữ, khi giao ở Bước 3 hệ thống lấy bản `AVAILABLE` là `CP024`, rồi thả bản dự phòng `CP023` về `AVAILABLE`; sau Bước 3, `DOC009` còn đúng một bản sẵn là `CP023` để mượn trực tiếp ở Bước 4. Đây là dữ liệu dựng sẵn cho demo, không phải luồng đặt trước thật.

## Bước 4 — Cho mượn sách có bản sẵn tại quầy (TV2)

1. Vẫn ở màn hình quầy của `reader2` (mã đang lưu trong phiên sau Bước 3), nhập mã bản sao `CP023` vào ô **Mã bản sao** (sách *Giáo trình Lập trình Java*, đang `AVAILABLE` sau khi giao `R001`) và bấm **Cho mượn**.
2. Màn hình báo đã tạo phiếu mượn; khối **Sách đang mượn** có thêm phiếu cho `DOC009`, bản sao `CP023`.

**Nói:** "Sách còn trên kệ được cho mượn trực tiếp bằng mã độc giả và mã bản sao. Hệ thống khoá tài liệu rồi khoá bạn đọc rồi khoá bản sao, kiểm tra thẻ, hạn mức và trạng thái `AVAILABLE`, kiểm tra thêm hàng chờ đặt trước để không lấy mất bản dành cho người chờ, rồi ghi phiếu; bản sao đang giữ cho người khác (`RESERVED`) hoặc đang cho mượn bị từ chối."

## Bước 5 — Nhánh bị từ chối (TV2)

1. Ở màn hình quầy, nhập một mã sai, ví dụ `ZZZZZZZZ`.
2. Gửi form.
3. Tra lại mã độc giả và thử cho mượn lại `CP023` (đã `ON_LOAN`) → bị từ chối, không tạo phiếu.

**Nói:** "Mã không tồn tại bị chặn ngay, không lộ thông tin tài khoản. Bản sao không `AVAILABLE` bị từ chối kể cả khi gọi thẳng service. Nếu đặt trước đã hết hạn giữ hoặc chưa có bản sao, ô chọn bị vô hiệu hoá kèm lý do; gửi lại một đặt trước vừa giao cũng bị từ chối vì trạng thái không còn `PENDING`."

## Bước 6 — Nhận trả tại quầy và tính phạt ngay (TV2 + TV4)

1. Vẫn ở màn hình quầy, tra lại mã độc giả; khối **Sách đang mượn** hiện các phiếu.
2. Chọn tình trạng **Hỏng nặng (50 %)** cho một phiếu quá hạn, bấm **Xác nhận nhận trả**.
3. Màn hình hiện số tiền phạt vừa tính; mở `/librarian/fines` để đối chiếu.
4. Mở `/librarian/loans`, bấm mã một phiếu để xem trang chi tiết (bạn đọc mở `/reader/loans/detail?loanId=...`, phiếu người khác trả 403).

**Nói:** "Trả sách đi qua `PENDING_INSPECTION` rồi hoàn tất ngay tại quầy: phạt trễ 0,5 %/ngày có trần 100 %, phạt hỏng theo mức 20/50/100 %, mất 200 % (không cộng phạt trễ; trần tổng 200 %). Bản sao về `DAMAGED` hoặc `AVAILABLE` tuỳ tình trạng và hàng đợi đặt trước.

## Bước 7 — Miễn phạt và mua sắm (TV4)

1. Đăng nhập `admin / 123456`, mở `/admin/fines/waive`, miễn một khoản phạt **không** nhập lý do → bị từ chối.
2. Nhập lý do → thành công; mở nhật ký để thấy dòng `FINE_WAIVED`.
3. Mở `/admin/purchases`, duyệt đơn `PO004` (đang `SUBMITTED`; đơn `DRAFT` không duyệt được), rồi nhận hàng ở `/librarian/purchases`.

**Nói:** "Miễn phạt bắt buộc quyền ADMIN và bắt buộc có lý do; hành động được ghi audit. Duyệt đơn cũng kiểm tra lại quyền ADMIN ở tầng service và phải tính cả tiền các đơn đã duyệt mà chưa nhận, nên hai đơn duyệt liên tiếp không thể vượt ngân sách. Nhận hàng sinh bản sao mới đúng chính sách của tài liệu, trừ ngân sách, và rollback toàn bộ nếu ô kệ không đủ chỗ."

## Bước 8 — Báo cáo và xuất CSV (TV5)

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
| Muốn chứng minh kiểm thử thay vì bấm tay | `.\mvnw.cmd -B clean verify` (645 unit test) rồi `$env:DB_IT_URL=...; .\mvnw.cmd -B verify -Pit` (thêm 30 IT) |
