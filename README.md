# QuanLyThuVien — Hệ thống quản lý thư viện

Ứng dụng web quản lý thư viện viết bằng Java Servlet/JSP, đóng gói WAR, chạy trên Tomcat 8.5/9 với MariaDB. Đồ án môn Lập trình hướng đối tượng (2026).

## Chức năng

| Module | Nội dung |
|--------|----------|
| TV1 — Danh mục và kho | Tài liệu (sách/tạp chí/ebook/báo cáo) kèm tác giả nhiều-nhiều qua `document_author`, nhà xuất bản, khu–kệ–ô, bản sao vật lý; form thêm/sửa cho nhập tên tác giả tự do (nhiều tên cách nhau dấu phẩy, tự thêm `author` mới), trang chi tiết hiển thị tên tác giả |
| TV2 — Mượn trả | Cho mượn sách có bản sẵn, giao sách đặt trước và nhận trả tại quầy bằng mã độc giả 8 ký tự (cố định theo tài khoản, đổi tối đa 1 lần/ngày), hậu kiểm và tính phạt ngay, đặt trước FIFO giữ 72 h; số bản `RESERVED` luôn ≤ số đặt trước `PENDING` |
| TV3 — Bạn đọc | Đăng nhập PBKDF2, ba vai trò, hồ sơ, đổi mật khẩu, khoá tài khoản |
| TV4 — Phạt và mua sắm | Phạt trễ (trần 100 %), hư hỏng 20/50/100 %, mất 200 % (không cộng phạt trễ; trần tổng 200 %); thu phạt, miễn phạt có lý do, đơn mua, duyệt, nhận hàng, ngân sách |
| TV5 — Báo cáo | Bốn báo cáo tổng hợp, xuất CSV (giới hạn 100 dòng, chống formula injection), nhật ký và thông báo |

## Kiến trúc

N-Tier: `web/filter` (Encoding → SecurityHeaders → Auth → NotificationBadge → Role → Csrf) → `web/servlet` (20 servlet, 5 helper web) → `service` (30 lớp trực tiếp) → `dao` (19 lớp `Jdbc*Dao` trên 19 interface DAO) → MariaDB.

```
src/main/java/quanlythuvien/
├── model/     record bất biến dùng chung
├── dao/       Jdbc*Dao + interface + TransactionSupport
├── service/   AuthService, LoanService, FineService, ReservationService, ...
├── util/      DatabaseConnection (HikariCP), Barcodes, Money
└── web/       filter/, servlet/, AppContextListener
src/main/webapp/index.jsp        trang chuyển hướng vào ứng dụng
src/main/webapp/WEB-INF/views/   36 tệp JSP (33 trang, 3 layout), không truy cập trực tiếp được
src/main/resources/schema.sql    27 bảng, 1 view, 1 procedure, 12 trigger
docs/seed-data.sql               dữ liệu mẫu cho demo
docs/diagrams/                   10 sơ đồ UML/ERD (PNG + nguồn .puml/.html)
```

## Giao diện

Một tệp `src/main/webapp/assets/css/theme.css` cho toàn bộ 37 tệp JSP (33 trang, 3 layout, 1 trang chuyển hướng) theo hướng **Bàn chỉ mục**: nền Chalk `#F1F3EE`, topbar và sidebar navy `#111D42`, màu nhấn navy ink `#1B2C63` và vàng cúc `#FFC53D`; chữ Be Vietnam Pro tự host (12 tệp woff2 trong `assets/fonts/`, giấy phép OFL trong `OFL.txt`), mono `Consolas` chỉ dùng cho mã. Không dùng ảnh nền; logo là monogram `TL` dựng bằng HTML/CSS. Bảng màu đạt WCAG AA cho chữ trên nền, viền ô nhập `#7F8DA6` đạt ≥ 3:1 trên nền trắng (WCAG 1.4.11); có `focus-visible`, skip link, `aria-current` cho mục điều hướng đang mở, `prefers-reduced-motion` và breakpoint 1020/960/760/560px (dưới 960px điều hướng thành thanh ngang; bảng rộng cuộn ngang trong khung `.table-scroll` thay vì đẩy vỡ trang); giao diện được kiểm tra ở 1440/768/390px. Trang tra cứu lọc theo thể loại, loại tài liệu, chỉ sách có sẵn và sắp xếp; form tài liệu chia hai cột và chỉ hiện nhóm trường hợp với loại đang chọn (vẫn dùng được khi tắt JavaScript); bảng điều khiển thủ thư có dải lối tắt; báo cáo có thanh tỷ lệ `<progress>`; nhãn trạng thái và loại tài liệu hiển thị bằng tiếng Việt qua `CopyStatus.getStatusLabel()`/`DocumentTypes.labelOf()`.

Tài nguyên hình ảnh trong `src/main/webapp/assets/img/` chỉ còn `favicon.png` và bìa sách `covers/<documentId>.jpg` (tải từ Open Library hoặc tự sinh cho tài liệu không có bìa). Nguồn và giấy phép ghi ở `docs/ui/CREDITS.md`. Số tiền hiển thị theo kiểu Việt Nam: không thập phân, nhóm ba chữ số bằng khoảng trắng (`1 200 000 đ`) qua `util/Money`.

Bộ quyết định thiết kế nằm ở `docs/design-system/quan-ly-thu-vien/` (MASTER.md, tokens.css, tokens.json), ảnh chụp thực tế ở `docs/ui/`.

## Yêu cầu

- JDK 17 trở lên (build với `source/target 17`)
- MariaDB 10.x hoặc MySQL 8.0.16+ (cần `CHECK` constraint thật)
- Tomcat 8.5 hoặc 9 (WAR dùng `javax.servlet`; **không** chạy trên Tomcat 10+)
- Không cần cài Maven: dùng `mvnw.cmd` (Maven Wrapper 3.9.9)

## Cài đặt

```powershell
# 1. Tạo schema và dữ liệu mẫu (dùng cmd /c để không làm mất dấu tiếng Việt khi pipe trong PowerShell 5.1)
cmd /c "mysql -h 127.0.0.1 -P 3307 -u root --default-character-set=utf8mb4 < src\main\resources\schema.sql"
cmd /c "mysql -h 127.0.0.1 -P 3307 -u root --default-character-set=utf8mb4 < docs\seed-data.sql"
# DB cũ đã tạo từ schema trước đây (giữ nguyên dữ liệu): chạy migration đồng bộ trigger, bỏ procedure cũ
cmd /c "mysql -h 127.0.0.1 -P 3307 -u root --default-character-set=utf8mb4 thuvien < docs\migrations\2026-12-23-schema-fixes.sql"

# 2. Build kèm toàn bộ quality gate
.\mvnw.cmd -B clean verify

# 3. Đóng gói và triển khai
.\mvnw.cmd -B -DskipTests package
Copy-Item target\quanlythuvien.war C:\xampp\tomcat\webapps\quanlythuvien.war
C:\xampp\tomcat\bin\startup.bat
```

Mở `http://localhost:8080/quanlythuvien/` — trang chủ chuyển tới `/login`.

### Chạy bằng Docker

`Dockerfile` dựng hai tầng: Maven 3.9 + JDK 17 để build WAR (chạy test và quality gate), rồi Tomcat 9 (`tomcat:9-jdk17-temurin`) chạy WAR đó ở `webapps/ROOT.war` bằng user không phải root, kèm `HEALTHCHECK`. Ứng dụng dùng `javax.servlet` nên **không** chạy trên Tomcat 10+.

```powershell
docker build -t quanlythuvien .
docker run --rm -p 8080:8080 `
  -e DB_URL='jdbc:mysql://host.docker.internal:3307/thuvien?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Ho_Chi_Minh' `
  -e DB_USER=root -e DB_PASSWORD='' `
  quanlythuvien
```


### Mở và chạy bằng NetBeans

Đồ án là **project Maven**, NetBeans đọc trực tiếp `pom.xml` (không cần tạo project Ant). `pom.xml` đặt `<finalName>quanlythuvien</finalName>` nên chạy trong IDE cũng vào đúng `/quanlythuvien`.

Chuẩn bị một lần:

1. `File` → `Open Project` → chọn thư mục `Do_An_Java` (biểu tượng Maven).
2. `Services` (Ctrl+5) → chuột phải `Servers` → `Add Server` → `Apache Tomcat or TomcatEE` → `Next`.
3. `Catalina Home` = `C:\xampp\tomcat`; `Catalina Base` để trống (dùng luôn thư mục trên); `Platform` chọn JDK 17 trở lên; `Username/Password` = `admin` / `admin` (đã khai trong `conf/tomcat-users.xml`).
4. Chuột phải project → `Properties` → `Run`:
   - `Server` = Apache Tomcat vừa thêm
   - `Context Path` = `/quanlythuvien`
   - `VM Options` để trống, `Server Port` 8080
5. Trước khi Run: dừng Tomcat nền nếu đang chạy, kẻo chiếm cổng 8080:
   `C:\xampp\tomcat\bin\shutdown.bat` → kiểm tra `netstat -ano | findstr :8080` không còn dòng LISTENING.
6. MariaDB phải đang chạy ở cổng 3307 (XAMPP Control Panel → MySQL Start).

Khi trình bày:

- `Run` → `Clean and Build` (Shift+F11): NetBeans gọi Maven (nên dùng wrapper `.\mvnw.cmd -B clean install`) kèm Checkstyle/SpotBugs/PMD; Output hiện `BUILD SUCCESS`.
- `Run Project` (F6): NetBeans đóng gói WAR rồi deploy lên Tomcat, tự mở trình duyệt ở `http://localhost:8080/quanlythuvien/login`.
- Output của NetBeans có dòng `Deployment of web application archive ... quanlythuvien.war has finished` là deploy xong; log ứng dụng ở cửa sổ `Output → Tomcat`.
- Sửa JSP/CSS xong chỉ cần `Run` lại (hoặc bật `Deploy on Save` trong `Properties → Run`); sửa Java thì phải `Build` lại.

Lưu ý:

- Mã nguồn nằm ở `src/main/java` + `src/main/webapp`; NetBeans tự nhận đúng nhờ `pom.xml` (`packaging=war`).
- Nếu buổi demo không kịp cấu hình server trong IDE: mở Terminal của NetBeans và chạy `.\mvnw.cmd -B -DskipTests package` rồi copy WAR như mục trên; IDE vẫn dùng để trình bày mã nguồn.

### Cấu hình

| Biến môi trường | Mặc định | Ý nghĩa |
|-----------------|----------|---------|
| `DB_URL` | `jdbc:mysql://localhost:3307/thuvien` | Chuỗi kết nối |
| `DB_USER` | `root` | Tài khoản CSDL |
| `DB_PASSWORD` | (rỗng) | Mật khẩu CSDL |
| `LOG_DIR` | `logs/` | Nơi ghi log |
| `COOKIE_SECURE` | (tắt) | Đặt `true` khi chạy HTTPS để gắn cờ `Secure` cho cookie phiên |

Không có thông tin đăng nhập nào bị viết cứng trong mã nguồn.

### Tài khoản demo

| Tài khoản | Mật khẩu | Vai trò |
|-----------|----------|---------|
| `admin` | `123456` | Quản trị |
| `librarian1` | `123456` | Thủ thư |
| `reader1` … `reader5` | `123456` | Bạn đọc |

## Kiểm thử

```powershell
# Unit test + quality gate (không cần CSDL)
.\mvnw.cmd -B clean verify

# Thêm integration test trên MariaDB thật
$env:DB_IT_URL='jdbc:mysql://127.0.0.1:3307/thuvien?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Ho_Chi_Minh'
.\mvnw.cmd -B verify -Pit
```

| Hạng mục | Kết quả hiện tại |
|----------|------------------|
| Unit test | 645 lượt chạy / 72 tệp XML (67 lớp test + 5 lớp lồng) — 0 lỗi |
| Integration test | 30 test / 6 lớp (`PurchaseReceiveIT`, `LoanDaoIT`, `FineDaoIT`, `ReservationDaoIT`, `DocumentSearchIT`, `DeskServiceIT`) |
| Phủ dòng / nhánh | 63,2 % / 55,1 % (unit: 4.068/6.432 dòng · 1.256/2.278 nhánh; ngưỡng 45 % / 35 %) |
| Checkstyle · SpotBugs · PMD | 0 vi phạm |

IT tự bỏ qua khi thiếu `DB_IT_URL`; mỗi lớp IT tự tạo và xoá dữ liệu tiền tố `IT*`. CI (`.github/workflows/ci.yml`) chạy 6 job, có MariaDB service container và bước kiểm tra IT thật sự chạy (fail nếu báo cáo `tests="0"`).

## Tài liệu

| Tệp | Nội dung |
|-----|----------|
| `docs/bao-cao.docx` / `.md` | Báo cáo đồ án đủ 7 mục theo yêu cầu |
| `docs/test-data.md` | 17 ca kiểm thử và cách chạy |
| `docs/demo-script.md` | Kịch bản demo 8 bước |
| `docs/cau-hoi-bao-ve.md` | 21 câu hỏi bảo vệ kèm câu trả lời và dẫn chứng `file:line` |
| `docs/handoff-review.md` | Ghi chú rà soát nội bộ: bối cảnh, đề bài, lệnh kiểm chứng, điểm yếu đã biết (không đưa vào gói nộp) |
| `docs/diagrams/` | 10 biểu đồ UML/ERD: use case, lớp, hoạt động, tuần tự, 2 vòng đời, thành phần, triển khai, ERD |
| `docs/seed-data.sql` | Dữ liệu mẫu 7 tài khoản, 73 tài liệu (70 đầu sách BOOK, 1 tạp chí, 1 ebook, 1 báo cáo nghiên cứu), 173 tác giả, 20 nhà xuất bản, 152 bản sao, 10 phiếu mượn |

## Ghi chú

- Project Ant cũ `QuanLyThuVien/` đã được xoá; mã nguồn chính thức nằm trong `src/`.
- Kiểm thử không dùng Testcontainers (máy phát triển không có Docker); IT kết nối MariaDB qua `DB_IT_URL` hoặc dùng service container trong CI.
