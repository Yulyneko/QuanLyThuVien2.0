# Nguồn ảnh giao diện

Ảnh nền dùng trong `src/main/webapp/assets/img/` đều là ảnh chụp thật, giấy phép
cho phép dùng lại (public domain hoặc Creative Commons). Ảnh đã được thu nhỏ về
chiều rộng 1600 px và nén JPEG (quality 80) để giữ WAR nhẹ.

| Tệp | Ảnh | Tác giả | Giấy phép | Trang gốc |
|-----|-----|---------|-----------|-----------|
| `reading-room-dome.jpg` | Phòng đọc chính, Thư viện Quốc hội Hoa Kỳ | Carol M. Highsmith | Public domain | <https://commons.wikimedia.org/wiki/File:LOC_Main_Reading_Room_Highsmith.jpg> |
| `hall-strahov.jpg` | Sảnh Triết học, Tu viện Strahov (Praha) | Bjørn Erik Pedersen | CC BY 3.0 | <https://commons.wikimedia.org/wiki/File:Philosophical_Hall_(Strahov_Monastery).jpg> |
| `reading-room-yale.jpg` | Phòng đọc Thư viện Luật Yale | PENG Yanan (Neo-Jay) | CC BY-SA 3.0 | <https://commons.wikimedia.org/wiki/File:Yale_Law_School_Library_Reading_Room_(L3).jpg> |
| `reading-room-graz.jpg` | Phòng đọc Thư viện Đại học Graz | Dr. Marcus Gossler | CC BY-SA 3.0 | <https://commons.wikimedia.org/wiki/File:Graz_University-Library_reading-room.jpg> |

Ghi công hiển thị ngay trên trang đăng nhập và trong chú thích ảnh ở dashboard.
Nếu chuyển đồ án sang mục đích thương mại, cần kiểm tra lại điều kiện của hai ảnh
CC BY-SA (giữ nguyên giấy phép cho tác phẩm phái sinh từ chính bức ảnh).

## Logo và bìa sách

- `logo.png` và `favicon.png`: dựng từ ảnh logo do thành viên nhóm cung cấp (nền
  đã tách trong suốt), dùng ở thanh điều hướng và trang đăng nhập.
- `covers/<documentId>.jpg` của 70 đầu sách: 55 ảnh tải từ Open Library
  (`covers.openlibrary.org`, theo kết quả tìm kiếm khớp tiêu đề/tác giả, tải ngày
  20/12/2026 trong đợt hoàn thiện đồ án) và 18 ảnh tự sinh bằng GDI+ cho 15 sách
  tiếng Việt không có bìa phù hợp hoặc sai lệch cùng 3 tài liệu không phải sách
  (`DOC005` tạp chí, `DOC006` ebook, `DOC007` báo cáo). Ảnh bìa Open Library có
  bản quyền thuộc nhà xuất bản/tác giả, chỉ dùng minh họa cho bài tập học tập.
