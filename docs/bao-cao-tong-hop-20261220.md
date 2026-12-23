# Báo cáo tổng hợp rà soát & chỉnh sửa — QuanLyThuVien

- **Ngày tổng hợp:** 20/12/2026
- **Nguồn 1:** `D:\Download\bao-cao-tong-hop-20-12-QuanLyThuVien.md` (bản đánh giá ngoài)
- **Nguồn 2:** mã nguồn hiện tại + `Do-An-Java-v7-20261220.zip`
- **Phạm vi:** rà soát lại từng kết luận của bản đánh giá ngoài trên bản mã hiện tại, bổ sung kết quả kiểm chứng thực tế, gộp thành một báo cáo duy nhất gồm: lỗi, mức độ, điểm cần chú ý, hướng sửa và kế hoạch hành động.
- **Lưu ý:** lượt này chỉ lập báo cáo, chưa sửa mã nguồn.

---

## 1. Kết luận nhanh

| Hạng mục | Trạng thái |
|---|---|
| Build, quality gate, unit test | **ĐẠT** — `mvnw -B clean verify`: BUILD SUCCESS, 497 unit test pass, Checkstyle/SpotBugs/PMD/JaCoCo đều đạt |
| Integration test | **ĐẠT** — `mvnw -B verify -Pit` với `DB_IT_URL`: 23 IT pass |
| Triển khai Tomcat | **ĐẠT** — WAR mới deploy được, `/quanlythuvien/catalog` trả 200, mô tả tiếng Việt hiển thị đúng; shutdown không còn cảnh báo rò thread MySQL/Logback |
| **Lỗi chặn điểm (P0)** | **CHƯA SỬA** — bản sao kẹt `RESERVED`, luồng đặt trước → trả sách → giao sách bị đứt |
| Hồ sơ nộp (P1) | **CHƯA XONG** — bìa báo cáo, Phụ lục C, `handoff-review.md`, `.editorconfig`, số liệu test trong tài liệu, rà soát token |
| Lỗi vừa (P2) | Còn nguyên F1–F7; trong đó F3, F4, F5, F6 nhỏ và rẻ, nên sửa trước |
| Việc cá nhân bắt buộc | Cung cấp thông tin bìa + Phụ lục C; thu hồi token GitHub nếu chưa; tập demo và trả lời bảo vệ |

**Ước lượng điểm (tham khảo từ bản đánh giá ngoài):** hiện tại khoảng **7,5/10**; sau khi sửa lỗi `RESERVED` + hồ sơ + chạy lại test thật khoảng **9/10**. Đây không phải điểm chính thức.

---

## 2. Đã kiểm chứng lại trên bản mã hiện tại

### 2.1 Kết quả chạy thật (20/12/2026)

| Lệnh / Kiểm tra | Kết quả |
|---|---|
| `.\mvnw.cmd -B clean verify` | BUILD SUCCESS, 497 unit test, 0 failures, 0 errors, 0 skipped; Checkstyle/SpotBugs/PMD: 0 lỗi; JaCoCo đạt ngưỡng |
| `DB_IT_URL=...; .\mvnw.cmd -B verify -Pit` | BUILD SUCCESS, 23 IT pass (6 lớp IT) |
| `src/test/java` | 59 tệp `.java`; 58 tệp có `@Test`/`@ParameterizedTest`; tổng 515 chú thích test |
| Surefire / Failsafe | 55 XML surefire (497 test), 6 XML failsafe (23 test) |
| Độ phủ sau `verify -Pit` | Dòng **64,3 %** (3.351/5.213); nhánh **52,7 %** (917/1.740) |
| Tomcat 8.5.96 + WAR | `/quanlythuvien/catalog` HTTP 200; mô tả tiếng Việt có dấu hiển thị đúng ở danh sách và chi tiết |
| Tomcat shutdown | Log có `MySQL abandoned-connection cleanup thread stopped`; không còn cảnh báo `mysql-cj-abandoned-connection-cleanup` hay `AsyncAppender-Worker-*` của ứng dụng |

### 2.2 Khác biệt so với bản đánh giá ngoài

- Bản ngoài chỉ chạy được 397/398 unit test và 7 tệp test không biên dịch được do **thiếu driver/libraries trong môi trường của họ**. Trên máy hiện tại, toàn bộ 497 unit test và 23 IT đều chạy pass — không có lỗi biên dịch test.
- Cảnh báo Tomcat đã được xử lý và kiểm chứng lại (dừng pool, dừng thread cleanup MySQL, dừng Logback context khi `contextDestroyed`).
- Bản ngoài nêu số liệu README cũ (487 test / 57 tệp, coverage 60,6 % / 50,3 %, kèm IT 64,0 % / 52,0 %). Số thật hiện tại là **497 test / 59 tệp `.java`**, coverage kèm IT **64,3 % / 52,7 %**; tài liệu cần cập nhật (mục H5/H7).
- Các kết luận còn lại của bản ngoài đều đã được đối chiếu mã nguồn và xác nhận (xem mục 3 và mục 6).

---

## 3. Danh sách lỗi, mức độ và hướng xử lý

### 3.1 P0 — CHẶN ĐIỂM: Bản sao kẹt `RESERVED`, đặt trước không giao được

**Kịch bản lỗi** (seed hiện tại: DOC009 có CP023, CP024; R001 của P002 đang `PENDING`):

| Bước | Kết quả thực tế |
|---|---|
| Mượn hết CP023, CP024 của DOC009 | OK |
| Trả CP023 tại quầy | CP023 → `RESERVED`; R001 vẫn `PENDING`, `hold_expires_at = NULL` |
| Chạy quét hạn giữ `expireHolds()` | Trả 0, không cấp hạn giữ 72 giờ |
| Giao sách cho P002 (`handoverReserved`) | Lỗi "Chưa có bản sao sẵn sàng để giao" |
| Huỷ R001 | Huỷ thành công nhưng CP023 vẫn `RESERVED` mãi; quét lần 2 vẫn 0 |

**Nguyên nhân (đã đối chiếu mã nguồn):**

- `src/main/java/quanlythuvien/dao/JdbcReservationDao.java:72` — `OLDEST_OPEN_HOLD` chỉ chấp nhận bản `c.status = 'AVAILABLE'`.
- `src/main/resources/schema.sql:868-873` — cursor `cur_docs` trong `sp_expire_reservation_holds` cũng chỉ lấy `c.status = 'AVAILABLE'`. `src/test/resources/schema.sql:868-873` giống hệt.
- `src/main/java/quanlythuvien/service/DeskService.java:293` — trả sách khi còn đặt trước chờ sẽ chuyển bản sao sang `RESERVED`.
- `src/main/java/quanlythuvien/service/ReservationService.java:102-118` — `cancel` chỉ đổi trạng thái đặt trước, không nhả bản `RESERVED`.
- `src/main/java/quanlythuvien/dao/JdbcDeskDao.java:28-30, 69-73` — khi đã có hạn giữ mới tìm bản `RESERVED` để giao.
- Procedure `sp_expire_reservation_holds` (`schema.sql:860-907`) cũng không nhả bản `RESERVED` khi huỷ/hết hạn.

**Hướng sửa (ưu tiên 1, khoảng 1–1,5 giờ):**

1. **Cho bước cấp hạn giữ nhận cả bản `RESERVED`:**
   - `JdbcReservationDao.java:72`: đổi `c.status = 'AVAILABLE'` → `c.status IN ('AVAILABLE','RESERVED')`.
   - `src/main/resources/schema.sql:873` và `src/test/resources/schema.sql:873`: đổi giống vậy (bắt buộc sửa cả hai để `SchemaParityTest` không đỏ).
2. **Nhả bản `RESERVED` khi không còn đặt trước `PENDING`:**
   - Trong `ReservationService.cancel` và nhánh hết hạn (`expireDue`/procedure): sau khi huỷ/hết hạn, nếu đầu sách không còn `PENDING` nào thì cập nhật các bản `RESERVED` của đầu sách đó về `AVAILABLE`, cùng transaction.
   - Có thể thêm phương thức DAO kiểu `releaseReservedCopies(connection, documentId)`; tham khảo cách chuyển trạng thái hợp lệ ở `promoteToAvailable` (`JdbcDeskDao`/`DeskService.java:266-267`).
3. **Phương án thay thế (chọn một trong hai):** cấp hạn giữ ngay lúc trả sách ở `DeskService.returnAtDesk` thay vì chờ quét; dù vậy vẫn phải làm bước 2 cho trường hợp huỷ.
4. **Test hồi quy bắt buộc (3 kịch bản):**
   - Trả sách → quét hạn → giao sách: đặt trước `FULFILLED`, bản sao `ON_LOAN`.
   - Trả sách → huỷ đặt trước: bản sao về `AVAILABLE`.
   - Hai người đặt trước, người đầu hết hạn: hạn giữ chuyển người sau, bản vẫn `RESERVED`.
5. **Dữ liệu mẫu:** R001 đang `PENDING` trong khi CP023/CP024 đều `AVAILABLE` — trạng thái mà `ReservationService.place` sẽ từ chối tạo mới. Trước demo, hoặc chạy quét một lần, hoặc dựng sẵn CP023/CP024 ở `ON_LOAN` cho kịch bản đặt trước và ghi rõ trong `demo-script.md`.

**Điều kiện hoàn thành:** 3 kịch bản trên pass bằng IT; `mvnw verify -Pit` xanh; lỗi không còn trong luồng thực tế.

---

### 3.2 P1 — Cần sửa trước khi nộp (hồ sơ, tài liệu, bàn giao)

| # | Vấn đề | Kiểm chứng trên bản hiện tại | Hướng làm |
|---|---|---|---|
| H1 | Bìa báo cáo còn dấu chấm | `docs/bao-cao.md:2-13` còn `TRƯỜNG ĐẠI HỌC ....`, `Sinh viên thực hiện: ....`; `docs/bao-cao.docx` cũng còn | Điền trường, khoa, môn học, giảng viên, họ tên + MSSV + lớp; sửa cả `.md` và `.docx` (không bịa thông tin) |
| H2 | Phụ lục C chưa đủ 5 người, cột tỷ lệ trống, còn câu hướng dẫn | `docs/bao-cao.md:981-987`: 3 dòng "Thành viên 1/2/3", tỷ lệ `—`, còn câu "Nhóm điền họ tên…"; `.docx` cũng vậy | Điền 5 dòng TV1–TV5, họ tên + MSSV, tỷ lệ cộng 100 %, xoá câu ghi chú |
| H3 | `docs/handoff-review.md` còn trong gói nộp | Có trong danh sách zip | Xoá khỏi bản nộp (hoặc chuyển ra ngoài thư mục nộp) |
| H4 | Tiêu đề `.editorconfig` còn "Anti-Slop Java Factory / Rule #7" | `.editorconfig:1-2` | Viết lại tiêu đề trung tính, giữ nguyên cấu hình |
| H5 | README/báo cáo ghi số liệu test cũ, chưa khớp lần chạy thật | `README.md:140-142`, `docs/bao-cao.md:804,818-828`, `docs/demo-script.md:96` ghi 487 test / 57 tệp, coverage 60,6/50,3 và 64,0/52,0; thực tế **497 test, 23 IT, 59 tệp `.java`**, coverage kèm IT **64,3/52,7** | Chạy lại `clean verify` + `verify -Pit` sau khi sửa P0, lấy số thật từ báo cáo Surefire/Failsafe/JaCoCo rồi cập nhật đồng bộ README, `bao-cao.md`, `bao-cao.docx`, `demo-script.md` |
| H6 | Token GitHub từng nằm trong `Passcodetokens.txt` ở bản cũ | Zip hiện tại không có file này và không thấy chuỗi `ghp_`; không kiểm chứng được lịch sử cũ | Nếu chưa, thu hồi token trên GitHub (việc phía người dùng) |
| H7 | Số liệu dữ liệu/báo cáo phải khớp bản cuối | README/test-data đã ghi 73 tài liệu, 70 đầu sách, 152 bản sao; `docs/bao-cao.md` cần rà lại cho khớp | Đối chiếu lần cuối toàn bộ con số trước khi nộp |

---

### 3.3 P2 — Lỗi/thiếu chức năng vừa, nên sửa nếu còn thời gian

| # | Vấn đề | Kiểm chứng | Hướng làm | Ước công |
|---|---|---|---|---|
| F1 | Form tài liệu chỉ lưu `book_detail` | `JdbcDocumentWriteDao.java:107-111`: chỉ xử lý `book_detail`; chưa có field link ebook, số kỳ tạp chí, cơ quan báo cáo | Bổ sung field theo loại vào `catalog/form.jsp`, `DocumentForm`, ghi thêm `ebook_detail`/`magazine_detail`/`report_detail`; hoặc ghi rõ giới hạn khi bảo vệ | 2–3 h |
| F2 | Không có giao diện xem thông báo | `notification_log` chỉ được ghi (`NotificationLogObserver.java`); không JSP/servlet nào đọc | Trang "Thông báo của tôi" đơn giản theo `target_person_id` | 1–2 h |
| F3 | Trigger audit đơn mua ghi cứng một hành động | `schema.sql:802-811`: mọi thay đổi trạng thái đơn đều ghi `APPROVE_PURCHASE_ORDER` | `CASE NEW.status WHEN 'APPROVED' … WHEN 'REJECTED' … ELSE 'UPDATE_PURCHASE_ORDER'`; sửa cả 2 schema | 20 phút |
| F4 | Hai tên audit cho cùng hành vi miễn phạt | Trigger ghi `WAIVE_FINE` (`schema.sql:821`), Java ghi `FINE_WAIVED` (`FineService.java:42`) | Thống nhất một tên duy nhất | 15 phút |
| F5 | Procedure `sp_inspect_return` và view `v_document_availability` không được Java gọi | `schema.sql:624` và `schema.sql:439`; chỉ có javadoc `JdbcDocumentDao.java:30` nhắc view | Xoá, hoặc gọi thật, hoặc ghi chú rõ "phục vụ báo cáo SQL" | 15 phút |
| F6 | `expireHolds()` dùng hai nguồn thời gian | `ReservationService.java:126-135`: gọi procedure DB dùng `NOW()` rồi lại dùng `ClockProvider` Java | Chọn một nguồn (ưu tiên `ClockProvider` để test được); nếu giữ cả hai phải ghi chú lý do | 30 phút |
| F7 | Chưa có màn hình quản trị ngân sách, nhà cung cấp, kệ/ô | Danh sách JSP chỉ có catalog, reader, loan, fine, purchase, reservation, report | Chấp nhận nếu đề không yêu cầu; chuẩn bị câu trả lời phạm vi | — |

---

### 3.4 P3 — Nhỏ / thẩm mỹ / kiến trúc

- `AuthService.java:94,112` gọi trực tiếp `DatabaseConnection.getInstance().getConnection()` thay vì qua DAO → lệch kiến trúc N-tầng; nếu có thời gian bọc qua một DAO/provider.
- `index.jsp:2` còn scriptlet `response.sendRedirect` → thay bằng `<c:redirect>` hoặc cấu hình welcome-file.
- `theme.css:507` và `profile.jsp:90` còn class `qr-token` (di tích QR cũ dù đã chuyển sang mã độc giả 8 ký tự) → đổi tên class trung tính.
- `docs/ui/CREDITS.md` không ghi ngày tải ảnh Open Library → bổ sung ngày; ghi rõ chỉ dùng minh hoạ học tập.
- Model toàn `record`/POJO mỏng (anemic) → không phải lỗi cứng nhưng cần chuẩn bị câu trả lời bảo vệ (logic nằm ở service/strategy để test độc lập; record bất biến).

---

### 3.5 Điểm vận hành/seed cần chú ý khi demo

- **Seed hiện tại:** R001 `PENDING` với `hold_expires_at = NULL` trong khi DOC009 có CP023, CP024 `AVAILABLE` — không nhất quán với quy tắc đặt trước. Trước demo nên chạy quét hoặc dựng trạng thái mẫu nhất quán như mục 3.1 bước 5.
- **Tomcat XAMPP:** `C:\xampp\tomcat\conf\Catalina\localhost\ROOT.xml` đang trỏ `docBase` về `target\quanlythuvien`, nên app chạy song song hai context (`/` và `/quanlythuvien`). Hai bản cùng chạy sweep/DB; khi demo nên chốt một context (ví dụ dùng `/quanlythuvien` và tạm bỏ/đổi tên `ROOT.xml`) để tránh kết quả sweep bất ngờ và log trộn.
- **Khi nộp zip:** báo cáo này nằm ngoài danh sách entry cũ của zip; nếu muốn kèm báo cáo vào gói nộp cần dựng lại zip sau khi chốt nội dung.

---

## 4. Chuẩn bị bảo vệ — câu hỏi trọng tâm

| Câu hỏi | Câu trả lời ngắn cần nắm |
|---|---|
| Q1. Luồng đặt trước hoạt động ra sao? Trả sách khi có người đặt thì sao? | Sau khi sửa P0: trả → bản `RESERVED` → cấp hạn giữ 72 giờ → thủ thư giao (`handoverReserved`) → `FULFILLED`; hết hạn thì người kế tiếp nhận hoặc nhả bản về `AVAILABLE`. Phải chạy được demo/test hồi quy. |
| Q2. Vì sao phạt theo ngày trễ, không theo ngày hậu kiểm? | Đã sửa từ v2: tính theo ngày trả thực. |
| Q3. Pattern nào, ở đâu? | Singleton (`DatabaseConnection`), Strategy (`FineStrategy`, `BorrowPolicy`), Observer (`LibraryObserver`/`NotificationLogObserver`), Factory + lớp trừu tượng (`DocumentType`/`DocumentTypes.of`). Nói rõ chỗ dùng thật. |
| Q4. Vì sao dùng mã độc giả 8 ký tự thay QR? | QR một lần phải sinh lại mỗi lần, không có UI cấp; mã bền tra cứu tại quầy, đổi được trong `ProfileServlet`. |
| Q5. Chống mượn trùng/đua dữ liệu thế nào? | `SELECT … FOR UPDATE` + trigger `trg_loan_guard*`; đã có test đồng thời. |
| Q6. Sao model toàn `record`, không có hành vi? | Logic nghiệp vụ ở service/strategy để test độc lập; `record` bất biến tránh trạng thái hỏng. Thừa nhận đánh đổi anemic. |
| Q7. Sao không nhập được ebook/tạp chí? | Nếu chưa làm F1: nói rõ hạ tầng đa hình `DocumentType` đã có, form nhập hiện đầy đủ cho sách, loại khác seed sẵn; hoặc đã làm F1 thì demo. |
| Q8. Số test và độ phủ? | Chỉ trích số sau lần chạy cuối: hiện checklist là 497 unit + 23 IT, coverage kèm IT 64,3 % dòng / 52,7 % nhánh; cập nhật lại sau khi sửa P0. |
| Q9. Chạy trên NetBeans được không? | Dự án Maven mở trực tiếp; deploy WAR lên Tomcat; URL `http://localhost:8080/quanlythuvien/`; nếu Run không mở browser: Project Properties → Run → Display Browser on Run, Relative URL `/login`. |
| Q10. Ảnh bìa lấy ở đâu? | Open Library + ảnh tự sinh cho sách thiếu bìa; chỉ minh hoạ học tập, ghi trong `CREDITS.md`. |

---

## 5. Kế hoạch hành động theo thứ tự

| Thứ tự | Việc | Ước thời gian | Bằng chứng hoàn thành |
|---|---|---|---|
| 1 | Sửa lỗi `RESERVED` (mục 3.1 bước 1–2, cả 2 schema) | 1–1,5 h | Code sửa + `SchemaParityTest` xanh |
| 2 | Viết IT hồi quy cho 3 kịch bản đặt trước | 45 phút | 3 test mới pass khi `verify -Pit` |
| 3 | Sửa F3, F4, F5, F6 (nhỏ, rủi ro thấp) | 30–45 phút | Không đổi hành vi ngoài mong muốn; test pass |
| 4 | Chạy lại `clean verify` + `verify -Pit`; lấy số thật | 30–60 phút | BUILD SUCCESS; ghi 497+ số mới, coverage thật |
| 5 | Hoàn thiện hồ sơ H1, H2, H3, H4, H7; cập nhật số liệu vào README/`bao-cao.md`/`bao-cao.docx`/`demo-script.md` | 1 h | Bìa + Phụ lục C đủ; không còn `handoff-review.md`/Anti-Slop; số liệu khớp |
| 6 | (Nếu còn thời gian) F1 và/hoặc F2; ưu tiên F2 nếu đề có "thông báo" | 2–4 h | Chức năng chạy được + test nếu kịp |
| 7 | Thu hồi token GitHub (H6) | 5 phút | Token cũ không còn hiệu lực |
| 8 | Dựng DB trống bằng `schema.sql` + `docs/seed-data.sql`, chạy `demo-script.md` từ đầu; thử 3 vai độc giả/thủ thư/quản trị | 1 h | Demo trơn, không lỗi 403/500 ngoài dự kiến |
| 9 | Dựng lại zip nộp cuối; kiểm entry/hash | 15 phút | Zip sạch, không chứa file bàn giao nội bộ |
| 10 | Tập trả lời 10 câu ở mục 4 | 1 h | Mỗi thành viên nắm module của mình |

### Checklist trước khi nộp

- [ ] Lỗi `RESERVED` đã sửa + IT hồi quy xanh
- [ ] `mvnw clean verify` xanh, số liệu thật (497+ test, IT, coverage) đã ghi vào README và báo cáo
- [ ] Bìa báo cáo và Phụ lục C đủ 5 người, tỷ lệ cộng 100 %, sửa cả `.md` và `.docx`
- [ ] Không còn `docs/handoff-review.md`, tiêu đề Anti-Slop trong `.editorconfig`, `Passcodetokens.txt`
- [ ] Token GitHub cũ đã thu hồi
- [ ] Dựng DB mới + seed + demo thành công trên máy sẽ dùng để bảo vệ
- [ ] WAR deploy được lên Tomcat; đăng nhập 3 vai OK; trang phạt/chi tiết phạt mở được
- [ ] Zip nộp cuối đã dựng lại sau mọi thay đổi

---

## 6. Đối chiếu các kết luận của bản đánh giá ngoài

| Kết luận bản ngoài | Kết quả đối chiếu trên bản hiện tại |
|---|---|
| Bản `RESERVED` kẹt, đặt trước không giao được | **Đúng, nghiêm trọng** — xác nhận bằng mã nguồn (`JdbcReservationDao.java:72`, `schema.sql:873`, `ReservationService.java:102-118`) và bản trước đã tái hiện trên DB thật |
| Trigger duyệt đơn mua ghi cứng `APPROVE_PURCHASE_ORDER` | **Đúng** — `schema.sql:808` |
| `trg_audit_fine_waive` "không bao giờ chạy" | **Nói quá** — điều kiện `OR` vẫn kích hoạt khi có `waived_reason`; chỉ có vấn đề tên audit kép `WAIVE_FINE`/`FINE_WAIVED` (F4) |
| Hai nguồn đồng hồ ở `expireHolds` | **Đúng, mức nhẹ** — `ReservationService.java:126-135` (F6) |
| `sp_inspect_return`, view không dùng | **Đúng** — `schema.sql:624,439` (F5) |
| `AuthService` gọi thẳng Singleton | **Đúng, nhỏ** — `AuthService.java:94,112` |
| Form tài liệu chỉ lưu sách | **Đúng** — `JdbcDocumentWriteDao.java:107-111` (F1) |
| Không có UI thông báo | **Đúng** — `notification_log` chỉ ghi (F2) |
| Thiếu màn hình quản trị ngân sách/NCC/kệ | **Đúng** — F7 (chấp nhận nếu ngoài phạm vi đề) |
| Domain `record` anemic | **Đúng nhưng là đánh đổi có chủ đích** — mục 3.4 |
| 17 interface DAO + 17 lớp cài đặt | **Đúng số lượng, không phải lỗi** — tách để mock khi test |
| "4 chỗ `catch (Exception`" | **Sai** — bản hiện tại không có |
| NetBeans "Không đạt" | **Nói quá** — dự án Maven mở trực tiếp; cần chuẩn bị giải thích |
| "CI chưa từng chạy, không có remote" | **Chưa kiểm chứng được** từ zip |
| `handoff-review.md` trong gói nộp | **Đúng** — H3 |

---

## 7. Phạm vi chưa kiểm chứng

- Chưa chạy lại GitHub Actions/CI, Docker build, NetBeans trên môi trường khác (chỉ xác nhận Maven + Tomcat trên máy hiện tại).
- Chưa có kiểm thử giao diện tự động (JSP/Selenium); giao diện mới chỉ kiểm tra qua HTTP và ảnh chụp thủ công.
- Chưa đo lại coverage **chỉ unit** sau lần chạy gần nhất; số coverage ghi trong báo cáo này là kết quả sau `verify -Pit` (unit + IT).
- Các thông tin bìa báo cáo và Phụ lục C (trường, khoa, giảng viên, họ tên, MSSV, lớp, tỷ lệ đóng góp) phải do nhóm cung cấp; báo cáo không tự bịa.
