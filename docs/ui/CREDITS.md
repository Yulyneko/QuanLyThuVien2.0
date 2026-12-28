# Nguồn ảnh giao diện

## Ảnh trong ứng dụng (`src/main/webapp/assets/img/`)

Từ bản redesign "Bàn chỉ mục" (27/12/2026) và đợt dọn gói nộp, giao diện **không dùng
ảnh nền**. Bốn ảnh phòng đọc cũ (Thư viện Quốc hội Hoa Kỳ — Carol M. Highsmith,
public domain; Sảnh Tu viện Strahov — Bjørn Erik Pedersen, CC BY 3.0; Phòng đọc
Luật Yale — PENG Yanan, CC BY-SA 3.0; Phòng đọc Đại học Graz — Dr. Marcus Gossler,
CC BY-SA 3.0) và `logo.png` đã bị xoá khỏi kho vì không còn tệp nào tham chiếu.
Ghi công ở đây để lưu lịch sử; nếu dùng lại các ảnh đó cần tải lại từ Wikimedia
Commons và giữ đúng giấy phép (hai ảnh CC BY-SA phải giữ nguyên giấy phép cho
tác phẩm phái sinh).

- `favicon.png`: dựng từ ảnh logo do thành viên nhóm cung cấp (nền đã tách trong
  suốt), dùng làm favicon. Thanh điều hướng và trang đăng nhập dùng monogram `TL`
  dựng bằng HTML/CSS.
- `covers/<documentId>.jpg` của 70 đầu sách: 55 ảnh tải từ Open Library
  (`covers.openlibrary.org`, theo kết quả tìm kiếm khớp tiêu đề/tác giả, tải ngày
  20/12/2026 trong đợt hoàn thiện đồ án) và 18 ảnh tự sinh bằng GDI+ cho 15 sách
  tiếng Việt không có bìa phù hợp hoặc sai lệch cùng 3 tài liệu không phải sách
  (`DOC005` tạp chí, `DOC006` ebook, `DOC007` báo cáo). Ảnh bìa Open Library có
  bản quyền thuộc nhà xuất bản/tác giả, chỉ dùng minh họa cho bài tập học tập.

## Ảnh chụp trong `docs/ui/`

Các tệp `*.jpg` trong thư mục này do nhóm tự chụp ứng dụng đang chạy trên Tomcat
với dữ liệu mẫu (`docs/seed-data.sql`) sau bản redesign "Bàn chỉ mục".
