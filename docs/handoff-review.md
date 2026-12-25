# Bàn giao để đánh giá độc lập

> **Lưu ý lịch sử (snapshot 2026-12-18).** Tài liệu này giữ nguyên trạng thái tại ngày 2026-12-18 để đối chiếu quá trình phát triển; các con số và mô tả bên dưới **không phải trạng thái hiện tại**. Tại HEAD hiện hành: repo đã có remote `origin` (`github.com/Yulyneko/QuanLyThuVien2.0`); 18 servlet, 33 tệp JSP, 6 filter, 18 `Jdbc*Dao`; schema 27 bảng, 1 view (`v_copy_location`), 1 procedure (`sp_unlock_expired_accounts`), 12 trigger, 22 `CHECK`, 34 khoá ngoại; 604 unit test + 30 IT (MariaDB thật qua `DB_IT_URL`, không dùng Testcontainers), phủ 65,3 % dòng / 56,4 % nhánh (unit). Nguồn số liệu hiện hành: `README.md` và `docs/bao-cao.md`.

Tài liệu này dành cho một người/n model **chưa biết gì** về dự án và được giao nhiệm vụ đánh giá nó một cách công tâm. Mục tiêu là cung cấp đủ bối cảnh để bạn tự kiểm chứng, **không** phải thuyết phục bạn rằng dự án tốt.

- Ảnh chụp trạng thái: nhánh `main`, ngày 2026-12-18. Lịch sử đầy đủ (mọi commit kèm `--stat`) ở `docs/git-history.txt` trong working tree (bản zip v7 không kèm; xem mục 3).
- Repo **không có remote**; lịch sử chỉ tồn tại cục bộ. Không có `origin/main` để so sánh.
- Tài liệu này do agent hỗ trợ viết, nên có thể thiên vị. Mọi con số ở đây đều kèm lệnh để bạn đo lại. **Số bạn đo được là số đúng.**

---

## 0. Cách dùng tài liệu này

1. Đọc mục 1–5 để hiểu dự án và cách chạy (khoảng 15 phút).
2. Chạy mục 5 trên máy bạn. Nếu một lệnh không chạy được, ghi nhận là phát hiện, đừng bỏ qua.
3. Đọc mục 7 (điểm yếu đã biết) — mục này cố tình khai báo trước để bạn không mất thời gian phát hiện lại. **Không** có nghĩa là danh sách đầy đủ.
4. Soi mục 8 và 9. Đây là nơi tôi cho là rủi ro nhất, nhưng bạn nên kiểm tra cả những chỗ tôi không nhắc.
5. Trả lời theo định dạng ở mục 12.

Nguyên tắc: **không chấm điểm dựa trên báo cáo của chủ dự án.** Nếu báo cáo nói "X" mà mã nguồn nói "không X", đó là phát hiện có giá trị nhất.

---

## 1. Dự án là gì

### 1.1. Đề bài gốc

Đồ án môn Lập trình hướng đối tượng (Java), đề tài **Quản lý thư viện**. Nguồn: đề bài `Do-an-LTHDT2026.md` do giảng viên phát (nhóm đã xoá thư mục `File hướng dẫn/` khỏi repo ngày 16/12/2026 vì chứa thông tin nội bộ và một tệp token cũ), mục 11 và mục II–III. Yêu cầu nguyên văn (rút gọn, giữ ý):

- Quản lý đầu sách: sách, tạp chí, báo cáo nghiên cứu, ebook và tài liệu điện tử.
- Quản lý mượn/trả, **kiểm soát hạn trả và quản lý gia hạn mượn**.
- Quản lý độc giả: thông tin liên lạc, lịch sử mượn, quyền hạn mượn.
- Tìm kiếm và phân loại theo hệ thống phân loại (Dewey, Library of Congress…).
- Thống kê và báo cáo phục vụ quyết định mua sách.
- Quản lý mua sắm: đơn đặt hàng, ngân sách.
- Dịch vụ trực tuyến: tìm kiếm, đặt sách, gia hạn, truy cập tài liệu điện tử.
- Bài toán phải **phân tích và thiết kế hướng đối tượng**; **cộng điểm nếu dùng mẫu thiết kế** (MVC, N-Tier, Factory, Singleton, Bridge, Adapter…).
- Viết bằng **Java, trên NetBeans**; kiểm tra hợp lệ dữ liệu đầu vào + xử lý ngoại lệ; tuân theo chỉ dẫn phong cách lập trình.
- Nộp: source code, **bộ dữ liệu kiểm thử**, báo cáo.
- Báo cáo gồm: phát biểu bài toán; phân tích (UML: use case, class, activity, sequence); thiết kế (component, deployment); mô tả cài đặt + hướng dẫn sử dụng; mô tả kiểm thử với bộ dữ liệu; kết luận; tài liệu tham khảo.

Bạn nên tự đọc mục 11 và mục II–III trong tệp đó (khoảng 40 dòng) thay vì tin bản rút gọn này.

### 1.2. Ràng buộc do chủ dự án tự đặt thêm

`AGENTS.md` ở gốc repo quy định: Java 17, Maven là nguồn sự thật duy nhất; cấm `System.out/err`, `printStackTrace()`, `catch` rỗng, `import *`; SQL phải tham số hoá; không hạ ngưỡng Checkstyle/SpotBugs/PMD/JaCoCo để cho build xanh; cấu hình phải qua biến môi trường, không hard-code credential. Đây là **chuẩn tự nguyện**, không phải yêu cầu của môn học — nhưng nếu chủ dự án đã tuyên bố thì bạn có quyền chấm theo.

### 1.3. Quy mô

| Hạng mục | Số lượng | Đo bằng |
|---|---|---|
| Tệp Java trong `src/main/java` | 142 | `Get-ChildItem src\main\java -Recurse -Filter *.java` |
| Tệp nguồn test | 57 | `src\test\java` |
| Trang JSP | 31 | 30 trong `WEB-INF/views` + `index.jsp` |
| Servlet khai báo | 16 | `<servlet-class>` trong `web.xml` |
| Ánh xạ servlet | 30 | `<servlet-mapping>` |
| Filter | 4 | `web/filter` (Encoding → Auth → Role → Csrf) |
| Lớp `Jdbc*Dao` | 17 | `dao/` |
| Lớp service | 35 | 23 trong `service/` + 4 `service/policy` + 2 `service/fine` + 6 `service/doctype` |
| Bảng / view / procedure / trigger | 27 / 2 / 3 / 12 | `schema.sql` (855 dòng) |
| Ràng buộc `CHECK` / khoá ngoại | 22 / 35 | `schema.sql` |

---

## 2. Bản đồ kho mã

```
src/main/java/quanlythuvien/
  model/      30 tệp: record bất biến, enum trạng thái, form input
  dao/        17 lớp Jdbc*Dao trên 17 interface + TransactionSupport
  service/    nghiệp vụ; policy/ (luật mượn), fine/ (chiến lược tính phạt)
  util/       DatabaseConnection (HikariCP), Barcodes, Money, PasswordHasher…
  web/
    filter/   Encoding, Auth, Role, Csrf
    servlet/  16 servlet
    AppContextListener.java
src/main/webapp/
  WEB-INF/web.xml           khai báo 16 servlet, 30 mapping, 4 filter mapping
  WEB-INF/views/**.jsp      30 trang
  assets/css/theme.css      toàn bộ giao diện (không style nội tuyến)
src/main/resources/schema.sql   schema canonical
src/main/resources/logback.xml
src/test/java/quanlythuvien/    57 tệp test; 6 lớp *IT
docs/                            báo cáo, sơ đồ, ảnh UI, dữ liệu mẫu, câu hỏi bảo vệ
```

**Cảnh báo về hai thư mục dễ gây nhầm:**

- `QuanLyThuVien/` là cây NetBeans cũ, **không được track trong git, không được build**. Đừng đánh giá nó như mã nguồn chính.
- `target/`, `logs/`, `.preview/`, `.context/`, `.superpowers/`, `.archify/`, `dependency-reduced-pom.xml` đều bị gitignore và không có trong bản clone sạch.

Tổng số tệp được track còn trong working tree: 303 (đã xoá 5 tệp của luồng cũ: 3 tệp Java/test và 2 tệp sơ đồ). Trong đó `docs/` 46 tệp (21 tệp sơ đồ: 10 PNG + 10 nguồn (3 `.puml`, 7 `.html`) + README; 13 tệp UI: 12 ảnh + CREDITS; 3 tệp design-system; 2 tệp superpowers; 7 tệp gốc), `src/main/webapp/assets` 5 tệp. Bản zip v7 có 299 tệp: loại 4 tệp quy ước nội bộ (1 tệp ghi chú làm việc, `AGENTS.md`, `docs/superpowers/` 2 tệp) và không kèm `docs/git-history.txt` vì lịch sử cũ còn nhắc mã đã xoá và ghi chú nội bộ.

---

## 3. Trạng thái git

Bản zip gửi kèm **không có thư mục `.git/`** (để vừa giới hạn 30 MB tải lên). Vì vậy:

- Không chạy được `git log`, `git diff`, `git show`. Đừng kết luận "repo không có lịch sử".
- Bản zip v7 **không kèm `docs/git-history.txt`** (tệp vẫn nằm trong working tree, bị gitignore; lịch sử cũ còn nhắc mã đã xoá và ghi chú nội bộ nên đã loại khỏi bản nộp).
- Mã nguồn trong zip là ảnh chụp working tree sau khi xoá phần mã chết và dọn nội bộ (chưa commit); nếu cần lịch sử, dùng repo làm việc có `.git/`.

Nếu bạn nhận được bản có `.git/` (bản đầy đủ 42 MB), các lệnh sau dùng được:

```powershell
git log --oneline -10
git show --stat HEAD
git remote -v          # rỗng: không có remote
```

- Repo không có remote nên không có PR, không có `origin/main` để đối chiếu.
- `docs/bao-cao.docx` (2 MB, tệp nhị phân) được track trong git, làm diff khó đọc.

---

## 4. Kiến trúc và luồng chính

Kiến trúc N-Tier bốn tầng, không dùng Spring, không dùng ORM:

```
Trình duyệt
  → EncodingFilter → AuthFilter → RoleFilter → CsrfFilter
  → Servlet (đọc form, gọi service, chọn view)
  → Service (luật nghiệp vụ, quyết định commit/rollback)
  → DAO (SQL, ánh xạ ResultSet, mở transaction)
  → MariaDB (27 bảng, trigger, CHECK, view)
```

Ba luồng đáng soi nhất:

1. **Cho mượn sách có bản sẵn tại quầy** — `DeskService.borrowAtDesk` (`DeskService.java:176`): tra mã độc giả 8 ký tự, mở transaction, khoá bạn đọc → bản sao, kiểm tra thẻ/hạn mức, chỉ nhận bản `AVAILABLE`, ghi phiếu; trigger chuyển bản sao sang `ON_LOAN`.
2. **Giao sách đặt trước tại quầy** — `DeskService.handoverReserved` (`DeskService.java:121`): tra mã độc giả 8 ký tự, mở transaction, khoá bạn đọc → đặt trước (theo id) → bản sao, kiểm tra thẻ/hạn mức/nợ phạt, chọn bản `RESERVED`/`AVAILABLE`, ghi phiếu và đóng đặt trước.
3. **Nhận trả tại quầy** — `DeskService.returnAtDesk` (`DeskService.java:215`): khoá phiếu → bản sao, đánh giá tình trạng ngay, đóng phiếu và sinh phạt trễ/hỏng/mất trong cùng transaction.
4. **Nhận hàng mua sắm** — `ProcurementService`: khoá ngân sách, sinh bản sao theo số lượng, trừ ngân sách, đổi trạng thái đơn.

Quy ước xuyên suốt: luồng cho mượn sách có bản sẵn khoá **bạn đọc → bản sao**, luồng giao sách khoá **bạn đọc → đặt trước → bản sao**, luồng nhận trả khoá **phiếu → bản sao**. Thông báo chỉ phát sau commit; thay đổi trạng thái đi qua POST có CSRF token; phiếu mượn có trang chi tiết riêng cho thủ thư và bạn đọc (bạn đọc chỉ xem phiếu của mình).

---

## 5. Cách chạy và cách đo (bắt buộc tự chạy)

### 5.1. Build và kiểm thử đơn vị

```powershell
.\mvnw.cmd -B clean verify
```

Kỳ vọng theo lời khai: 487 test, 0 lỗi, BUILD SUCCESS, Checkstyle/SpotBugs/PMD sạch, JaCoCo đạt ngưỡng. `mvn` không có trên PATH — phải dùng wrapper.

Lần chạy gần nhất ghi trong báo cáo là 2026-12-18: `.\mvnw.cmd -B verify -Pit` cho 487 unit test + 23 IT, BUILD SUCCESS, phủ 64,0 % dòng và 52,0 % nhánh. Nếu bạn chạy lại mà con số lệch, con số của bạn mới là đúng — báo cáo chỉ ghi lại một lần chạy.

### 5.2. Đo lại độ phủ

```powershell
$rows = Import-Csv target\site\jacoco\jacoco.csv
$lc = ($rows | Measure-Object LINE_COVERED   -Sum).Sum
$lm = ($rows | Measure-Object LINE_MISSED    -Sum).Sum
$bc = ($rows | Measure-Object BRANCH_COVERED -Sum).Sum
$bm = ($rows | Measure-Object BRANCH_MISSED  -Sum).Sum
"line {0:N1}%  branch {1:N1}%" -f (100*$lc/($lc+$lm)), (100*$bc/($bc+$bm))
```

Hoặc mở `target/site/jacoco/index.html`. Đếm test:

```powershell
$t = 0
Get-ChildItem target\surefire-reports -Filter TEST-*.xml | ForEach-Object {
  $t += [int]([xml](Get-Content $_.FullName)).testsuite.tests
}
$t
```

### 5.3. Integration test (cần MariaDB thật)

Máy này không có Docker, nên IT chạy trên MariaDB cục bộ cổng 3307:

```powershell
$env:DB_IT_URL      = "jdbc:mysql://127.0.0.1:3307/thuvien_it?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Ho_Chi_Minh"
$env:DB_IT_USER     = "root"
$env:DB_IT_PASSWORD = ""
.\mvnw.cmd -B verify -Pit
```

Dùng một CSDL riêng (`thuvien_it`) để không lẫn dữ liệu demo; mỗi lớp IT tự tạo và xoá dữ liệu tiền tố `IT*`, nên chạy lại nhiều lần vẫn được. Nếu trỏ vào `thuvien` thì IT vẫn chạy nhưng dữ liệu demo bị thêm bớt trong lúc test.

Nếu không đặt `DB_IT_URL`, sáu lớp IT **tự bỏ qua** và build vẫn xanh. Đây là điểm bạn phải kiểm tra: một build xanh không chứng minh IT đã chạy. Hãy đếm số test trong `target/failsafe-reports`.

### 5.4. Nạp lại CSDL

```powershell
mysql -h 127.0.0.1 -P 3307 -u root -e "DROP DATABASE IF EXISTS thuvien; CREATE DATABASE thuvien CHARACTER SET utf8mb4"
mysql -h 127.0.0.1 -P 3307 -u root thuvien < src\main\resources\schema.sql
mysql -h 127.0.0.1 -P 3307 -u root thuvien < docs\seed-data.sql
```

### 5.5. Chạy ứng dụng

```powershell
.\mvnw.cmd -B -DskipTests package
Copy-Item target\quanlythuvien.war C:\xampp\tomcat\webapps\quanlythuvien.war
C:\xampp\tomcat\bin\startup.bat
# http://localhost:8080/quanlythuvien/
```

Tài khoản dùng thử và mật khẩu: `docs/test-data.md`. Kịch bản demo 8 bước: `docs/demo-script.md`.

### 5.6. Kiểm tra riêng từng cổng chất lượng

```powershell
.\mvnw.cmd -B validate          # Checkstyle
.\mvnw.cmd -B spotbugs:check    # SpotBugs, effort Max
.\mvnw.cmd -B pmd:check         # PMD
```

Ngưỡng phủ nằm trong `pom.xml`: dòng ≥ 0,45, nhánh ≥ 0,35 (plugin `jacoco-maven-plugin`, execution `check`).

---

## 6. Số liệu tự khai và cách kiểm lại

| Tuyên bố | Giá trị | Cách kiểm | Ghi chú |
|---|---|---|---|
| Unit test | 487, 0 lỗi, 0 bỏ qua | `target/surefire-reports` | 53 tệp báo cáo XML cho 51 tệp test đơn vị |
| Integration test | 23 trong 6 lớp | `verify -Pit` + `DB_IT_URL` | Bị bỏ qua im lặng nếu thiếu biến |
| Phủ dòng | 3.135/5.170 = 60,6 % | `jacoco.csv` | Ngưỡng 45 % |
| Phủ nhánh | 867/1.724 = 50,3 % | `jacoco.csv` | Ngưỡng 35 % |
| Phủ khi có IT | 3.308/5.170 = 64,0 % dòng, 896/1.724 = 52,0 % nhánh | `jacoco.csv` sau `verify -Pit` | IT chạm thêm nhánh lỗi CSDL |
| Servlet | 16 | `web.xml` | 30 mapping |
| Trang JSP | 31 | `WEB-INF/views` (30 trang) + `index.jsp` | 3 mảnh layout dùng chung không tính |
| Bảng CSDL | 27 | `schema.sql` | 2 view, 3 procedure, 12 trigger |
| Use case | 28 | `docs/bao-cao.md` Bảng 3.4 | Đếm thủ công, không có công cụ |
| Kiểu trong biểu đồ | 28 (miền) + 27 (tầng service) | `class-diagram.png`, `class-diagram-service.png` | Không đối chiếu tự động với mã |
| CI | 6 job | `.github/workflows/ci.yml` | **Chưa từng chạy trên GitHub thật** |

**Vì sao con số phủ thay đổi giữa các lần.** Con số phụ thuộc mã nguồn và bộ test tại thời điểm chạy; `target/` tích luỹ qua nhiều lần build có thể cho kết quả khác `clean verify`. Sau khi thêm luồng quầy, cho mượn trực tiếp và trang chi tiết phiếu, `clean verify` cho **60,6 %** (3.135/5.170 dòng) và `verify -Pit` cho **64,0 %** dòng (3.308/5.170). Số đúng là số của lần chạy mới nhất; tự kiểm bằng `clean verify` rồi đọc `target/site/jacoco/jacoco.csv` như mục 5.2.

**Vì sao 505 chú thích mà chỉ 487 test.** 505 là số chú thích `@Test`/`@ParameterizedTest` trong toàn bộ `src/test/java`, gồm 23 chú thích của sáu lớp `*IT` (chỉ chạy khi bật profile `it`); 482 chú thích còn lại thuộc test đơn vị và các phương thức tham số hoá sinh thêm 5 lượt chạy, thành 487 lượt chạy thật ghi trong `target/surefire-reports` của lần `clean verify` gần nhất.

---

## 7. Điểm yếu đã biết (khai báo trước)

Danh sách này do chủ dự án tự khai, ghi trong báo cáo mục 6.6 và 7.2. Bạn nên xác nhận từng mục và tìm thêm.

1. **Không có kiểm thử giao diện tự động.** JSP không được test; một thay đổi hiển thị có thể hỏng mà toàn bộ test vẫn xanh.
2. **Không có kiểm thử hiệu năng.** Yêu cầu "trang danh sách dưới 2 giây" chỉ được quan sát bằng mắt trên dữ liệu mẫu.
3. **CI chưa chạy thật.** Workflow viết xong nhưng repo không có remote; chưa có lần chạy nào trên GitHub Actions.
4. **Thông báo không rời khỏi ứng dụng.** Chỉ ghi bảng `notification_log`; không gửi email/SMS.
5. **Báo cáo không có biểu đồ, không lọc theo khoảng ngày.** Chỉ bảng số và xuất CSV.
6. **Không có màn hình cấu hình `loan_policy`.** Đổi số ngày mượn hoặc số lần gia hạn phải sửa CSDL trực tiếp.
7. **Hậu kiểm không lưu ảnh minh chứng** tình trạng sách; chỉ có mức hư hỏng do thủ thư chọn.
8. **Độ phủ 60,6 % là mức khởi đầu.** Phần chưa phủ chủ yếu là servlet và nhánh lỗi hiếm.
9. **Tác giả chỉ chọn được từ danh sách có sẵn.** Form tài liệu đã ghi `document_author` trong cùng transaction và trang chi tiết hiển thị tên tác giả, nhưng chưa có màn hình CRUD cho bảng `author`: muốn thêm tác giả mới phải sửa CSDL/seed.
10. **JSP vẫn chỉ được kiểm bằng tay.** Lượt rà soát cuối phát hiện hai record thiếu getter (`DashboardDao.WorkQueue`, `model.CopyLocation`) khiến EL ném `PropertyNotFoundException`: dashboard và trang chi tiết tài liệu trả 500 dù 487 unit test vẫn xanh. Đã sửa và kiểm lại bằng trình duyệt, nhưng lỗi cùng loại vẫn có thể lọt.
11. **Hai chỗ đã dọn trong vòng này, ghi lại để đối chiếu.** (a) `CatalogServletTest.dashboard_SetsStats` từng mở kết nối CSDL thật vì stub không ghi đè `dashboardService()`; nay stub trả `DashboardService` bọc `DashboardDao` mock, và có thêm test ca lỗi (`dashboard_WhenWorkQueueFails_SendsError`) — test chạy được khi không có MariaDB. (b) `DatabaseConnectionTest` (Testcontainers, `@Tag("integration")`) không bao giờ chạy trong `verify` lẫn `-Pit`, lại mâu thuẫn với câu "IT không dùng Testcontainers" trong báo cáo, nên đã xoá; nhờ đó số test khớp đúng số lượt chạy.
12. **Danh mục phụ không có màn hình quản trị.** Thể loại, nhà xuất bản, nhà cung cấp, ngân sách năm, khu–kệ–ô và đổi trạng thái bản sao thủ công đều không có trang CRUD; chúng chỉ có trong dữ liệu mẫu hoặc do luồng nghiệp vụ cập nhật. Báo cáo mục 7.2 đã ghi rõ.
13. **Cây `DocumentType` đa hình mỏng.** Bốn lớp con mới khác nhau ở mã/nhãn/mô tả và cờ khả năng (`allowsPhysicalCopies()`, `storesBookDetails()`), chưa có thuật toán riêng; `MagazineType` và `ResearchReportType` hiện cùng luật vật lý. Đã bỏ override `isReservable()` thừa ở `EbookType` và ghi rõ giới hạn ở báo cáo mục 4.1.1, 7.2 và câu hỏi 19. Đa hình tính toán thật nằm ở `BorrowPolicy`, `FineStrategy`, `LibraryObserver`.

---

## 8. Vùng rủi ro cao nên soi

Đây là những chỗ tôi biết là chưa chắc chắn. Mỗi dòng kèm vị trí để bạn kiểm tra nhanh. Nếu bạn chỉ có thời gian cho 5 việc, hãy chọn từ danh sách này — nhưng đừng giới hạn ở đây.

1. **Hai nguồn sự thật cho công thức phạt trễ.** Java: `service/fine/PerDayFineStrategy.java:12` (0,005/ngày, trần = giá bìa). SQL: `schema.sql:617` `trg_overdue_fine_amount` lặp lại đúng công thức đó. Nếu một bên đổi, bên kia lệch mà không có test nào phát hiện.
2. **Procedure trùng lặp và không dùng.** `sp_inspect_return` (`schema.sql:645`) cài lại toàn bộ luồng hậu kiểm bằng SQL nhưng **không được gọi từ Java**. Rủi ro: drift, và người đọc tưởng nó đang chạy.
3. **View không dùng.** `v_document_availability` và `v_copy_location` (`schema.sql:460`, `:470`) không xuất hiện trong câu SQL nào của DAO; `JdbcDocumentDao` tự đếm bằng `COUNT(CASE WHEN …)` (`JdbcDocumentDao.java:32`). Xác nhận và cân nhắc xem đây là nợ kỹ thuật hay chấp nhận được.
4. **Ghi trên đường đọc — đã sửa, cần kiểm lại.** Trước đây `MARK_OVERDUE` chạy trước mỗi lần mở danh sách. Nay `LoanDao.markOverdue()` chỉ được gọi từ nhịp quét của `AppContextListener.java:102`; `page()` và `activeByReader()` chỉ đọc. Hãy xác nhận không còn `UPDATE` nào trong đường GET (`JdbcLoanDao.java:350`).
5. **Thứ tự khoá chỉ là quy ước.** Luồng cho mượn sách có bản sẵn khoá bạn đọc → bản sao, luồng giao sách khoá bạn đọc → đặt trước → bản sao, luồng nhận trả khoá phiếu → bản sao; quy ước ghi trong Javadoc, không được kiểm bằng kiểu dữ liệu hay test. Một luồng mới có thể vi phạm mà build vẫn xanh.
6. **Bắt ngoại lệ quá rộng.** `catch (Exception e)` ở `AuthService.java:213`, `:245`. Kiểm xem có nuốt lỗi thật không (ví dụ `NoSuchAlgorithmException` bị biến thành "sai mật khẩu").
7. **Scriptlet trong JSP.** `index.jsp:2` dùng `<% response.sendRedirect(...) %>` trong khi báo cáo tuyên bố "không dùng scriptlet". Mức độ nhỏ, nhưng là mâu thuẫn giữa lời khai và mã.
8. **Độ dư của ngưỡng phủ.** Thực tế 60,6 % so với ngưỡng 45 %: có 15,6 điểm dư, nghĩa là thêm một module mới gần như không thể làm build đỏ vì độ phủ. Cân nhắc ngưỡng có còn tác dụng chặn không.
9. **IT bỏ qua im lặng.** Sáu lớp IT dùng điều kiện bỏ qua khi thiếu biến môi trường. CI có bước đếm để chống, nhưng trên máy cá nhân thì build xanh không có nghĩa là IT đã chạy.
10. **Không tái lập được quy trình sinh `.docx`.** Script chuyển Markdown → Word chạy bằng Word COM và nằm ngoài repo (`%TEMP%`). Người nhận bản clone không thể sinh lại đúng tệp. Nếu bạn coi "tái lập được" là tiêu chí, đây là điểm trừ.
11. **Tệp nhị phân trong git.** `docs/bao-cao.docx` 2 MB, mỗi lần sinh lại tạo một diff nhị phân mới.
12. **Hash mật khẩu mẫu yếu hơn.** `docs/seed-data.sql` dùng 210.000 vòng PBKDF2; tài khoản tạo mới dùng 600.000 (`AuthService.java:34`). Chấp nhận được cho dữ liệu demo, nhưng nên biết.

---

## 9. Những tuyên bố trong báo cáo cần kiểm chứng

Báo cáo (`docs/bao-cao.md`) là tài liệu tự thuật. Các tuyên bố dưới đây nên được đối chiếu độc lập vì chúng dễ sai và sai thì ảnh hưởng lớn tới điểm:

| Tuyên bố | Đối chiếu ở đâu |
|---|---|
| "Không dùng `System.out/err`, không `printStackTrace`, không `catch` rỗng" | grep trên `src/main` — hiện có 0, 0, và 4 `catch (Exception)` |
| "Mọi truy vấn dùng `PreparedStatement`" | đọc 17 lớp `Jdbc*Dao`; tìm nối chuỗi SQL |
| "Cột khả dụng lấy từ view" | **đã sửa**: hiện báo cáo nói DAO đếm trực tiếp. Xác nhận lại |
| "12 trigger kiểm tra …" | `schema.sql`; kiểm xem trigger nào thực sự có thể kích hoạt từ ứng dụng |
| "Thứ tự khoá cố định trong từng luồng" | `DeskService`, `ReturnServlet`; đọc thứ tự gọi thật |
| "Hai luồng mượn chỉ một thành công" | `DeskServiceIT.borrowAtDesk_Concurrent_OneWinsAndOneIsRejected` (`:321`) — chạy lại, và đọc xem test có thực sự song song hay chỉ tuần tự |
| "Chỉ một dòng phạt dù tính hai lần" | `FineDaoIT`; kiểm tra ràng buộc UNIQUE/`insertOnce` tương ứng |
| Số liệu 487/23/60,6 %/50,3 % | mục 5 và 6 ở trên |
| "28 use case" | đếm trong Bảng 3.4; không có công cụ kiểm |
| "28 kiểu lớp (18 record, 8 enum, 2 lớp biểu mẫu)" | đối chiếu `class-diagram.png` với mã; không đối chiếu tự động |

---

## 10. Câu hỏi dành cho người đánh giá

Bạn không cần trả lời hết; đây là khung để đánh giá có cấu trúc.

**Về yêu cầu (quan trọng nhất):**
1. Bảy nhóm chức năng trong đề bài (đầu sách, mượn/trả **kể cả gia hạn**, độc giả, tìm kiếm + phân loại Dewey/LoC, thống kê, mua sắm, dịch vụ trực tuyến) — nhóm nào thiếu hoặc chỉ có một nửa?
2. Yêu cầu "phân tích và thiết kế hướng đối tượng" và "cộng điểm nếu dùng mẫu thiết kế" — mã nguồn có thực sự hướng đối tượng, hay chỉ là thủ tục chia tầng? Mẫu thiết kế nào có thật trong mã, mẫu nào chỉ được kể trong báo cáo?
3. Bộ dữ liệu kiểm thử có đủ để chứng minh các luồng chính không, hay chỉ là vài ca may mắn?

**Về kỹ thuật:**
4. Nếu hai thủ thư thao tác đồng thời, hệ thống có thực sự an toàn? Chỉ ra một kịch bản cụ thể có thể sai.
5. Ràng buộc nghiệp vụ nằm ở đâu, và có chỗ nào chỉ nằm ở một tầng (nên có hai)?
6. Có lỗ hổng bảo mật nào thực tế khai thác được không (SQLi, XSS, CSRF, phân quyền, lộ thông tin qua thông báo lỗi)?
7. Chất lượng test: test có kiểm hành vi thật hay chỉ kiểm mock? Có test nào luôn xanh dù mã sai?

**Về báo cáo:**
8. Báo cáo có mô tả đúng mã nguồn không? Chỉ ra chỗ lệch.
9. Biểu đồ UML có khớp với mã (tên lớp, quan hệ, trạng thái) hay chỉ là hình minh hoạ?
10. Phần kiểm thử có trình bày đúng kết quả thật, hay chỉ liệt kê kỳ vọng?

**Về quy trình:**
11. Với một đồ án môn học, mức độ kỹ nghệ ở đây là vượt, đúng, hay thừa so với yêu cầu?
12. Nếu phải chấm điểm 10, bạn cho bao nhiêu và vì sao?

---

## 11. Giới hạn môi trường (đừng trừ điểm vì những điều này)

- **Windows + PowerShell 5.1.** Một số script phụ dùng Word COM và `System.Drawing`; không chạy trên Linux/macOS. Mã Java thì độc lập nền tảng.
- **Không có Docker trên máy phát triển**, nên IT dùng MariaDB cục bộ cổng 3307 thay vì Testcontainers. CI thì dùng service container `mariadb:10.11`.
- **`mvn` không có trên PATH**; dùng `.\mvnw.cmd`.
- **Không có `dot`/`graphviz`/`mmdc`**; sơ đồ PlantUML được render bằng jar tải riêng với `!pragma layout smetana`.
- **JDK trên máy là 25**, project biên dịch với `--release 17`; không phải lỗi.
- **Bản clone sạch không có** `target/`, `logs/`, `QuanLyThuVien/` (cây cũ), `.context/`, `.superpowers/`.
- Đề bài yêu cầu NetBeans. Project là Maven và mở được trong NetBeans, nhưng bằng chứng "chạy trong NetBeans" không có trong repo — nếu bạn coi đây là yêu cầu cứng thì ghi nhận là chưa chứng minh được.

---

## 12. Định dạng báo cáo đánh giá mong muốn

Trả về theo cấu trúc sau, bằng tiếng Việt, ngắn nhưng cụ thể:

```
### Tóm tắt
[3–5 câu: dự án làm được gì, mức độ hoàn thành so với đề bài, kết luận tổng]

### Điểm mạnh
[Liệt kê, mỗi mục kèm file:line hoặc lệnh đã chạy để chứng minh]

### Vấn đề

#### Nghiêm trọng (phải sửa)
[Bug, lỗ hổng, sai nghiệp vụ, dữ liệu có thể sai. Kèm file:line, vì sao quan trọng, cách sửa]

#### Quan trọng (nên sửa)
[Thiếu chức năng so với đề bài, kiến trúc, xử lý lỗi, lỗ hổng test]

#### Nhỏ (tuỳ chọn)
[Phong cách, tối ưu, tài liệu]

### Đối chiếu với đề bài
[Bảng: nhóm yêu cầu | có/thiếu/một nửa | bằng chứng]

### Những gì tôi đã cân nhắc nhưng không chấm
[Liệt kê từng mục và lý do loại ra. Danh sách rỗng nghĩa là bạn không loại gì.]

### Kết luận
Đạt mức: [Yếu / Trung bình / Khá / Tốt / Xuất sắc] — kèm 1–2 câu lý do.
Điểm đề xuất (thang 10): [x/10]
```

Yêu cầu thêm:

- **Chỉ kết luận sau khi đã chạy ít nhất** `.\mvnw.cmd -B clean verify`. Nếu không chạy được, nói rõ là bạn chưa chạy.
- **Không khen chung chung.** Mỗi nhận xét phải chỉ được vào một dòng mã, một bảng trong báo cáo, hoặc một con số bạn tự đo.
- **Không chấm theo số dòng code.** Nhiều mã không phải là tốt.
- **Nêu rõ chỗ bạn không chắc.** "Tôi đoán" là câu trả lời hợp lệ; "chắc chắn" khi chưa đọc là không.

---

## 13. Ngoài phạm vi (đừng trừ điểm)

- Giao diện thẩm mỹ. Đây là đồ án môn học, không phải sản phẩm thương mại. Có ảnh chụp thật và ghi nguồn ảnh (`docs/ui/CREDITS.md`) là đủ.
- Số lượng tính năng vượt yêu cầu. Không cần đòi thêm module.
- Tên biến tiếng Anh, chú thích tiếng Anh trong mã. Đây là lựa chọn nhất quán toàn repo, không phải lỗi.
- Hiệu năng ở quy mô triệu bản ghi. Dữ liệu mẫu là vài chục dòng.
- Việc dùng JDBC thuần thay vì ORM. Đây là quyết định có chủ ý, có lý do ghi trong báo cáo mục 2.5; chỉ trừ điểm nếu bạn thấy lý do đó không đứng vững.
