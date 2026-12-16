# Bộ câu hỏi bảo vệ đồ án

Tài liệu dự phòng cho buổi bảo vệ. Mỗi câu gồm câu trả lời ngắn (nói trong 30–60 giây) và dẫn chứng để mở mã nguồn khi bị hỏi tiếp. Đường dẫn tính từ thư mục gốc dự án.

---

## Câu 1. Vì sao dùng khoá bi quan mà không dùng kiểm tra rồi mới ghi?

**Trả lời.** Vì kiểm tra rồi ghi là hai bước rời nhau: hai thủ thư có thể cùng đọc bản sao ở trạng thái `AVAILABLE` rồi cùng ghi. Khoá bi quan đọc và khoá dòng trong cùng một câu lệnh `SELECT ... FOR UPDATE`, nên giao dịch thứ hai phải chờ tới khi giao dịch thứ nhất commit hoặc rollback, và khi nó đọc được thì trạng thái đã là `ON_LOAN` nên bị từ chối. Đánh đổi là có thể phải chờ, nhưng nghiệp vụ thư viện tranh chấp ít nên chờ ngắn.

**Dẫn chứng.** `src/main/java/quanlythuvien/dao/JdbcLoanDao.java:38` (`LOCK_COPY`), `:134` (`lockCopy`), `:101` (`inTransaction`); `LoanService.java:96` (`checkout`).

**Hỏi sâu.** "Sao không dùng khoá lạc quan bằng cột `version`?" — Vì luồng mượn đã phải đọc nhiều bảng trong một transaction; thêm cột version cho ba bảng và xử lý retry phức tạp hơn, trong khi xung đột thực tế rất thấp.

---

## Câu 2. Khoá nhiều bảng thì làm sao tránh deadlock?

**Trả lời.** Cố định thứ tự khoá **bản sao trước, bạn đọc sau** ở mọi luồng có khoá cả hai: mượn tại quầy, tự lấy bằng QR, trả và hậu kiểm. Nếu luồng A khoá bản sao rồi tới bạn đọc còn luồng B làm ngược lại thì mới có chu trình chờ. Quy ước này ghi trong Javadoc của DAO để người viết luồng mới không phá.

**Dẫn chứng.** `JdbcLoanDao.java:38` và `:41`; thứ tự gọi trong `LoanService.checkout` là `lockCopy` rồi mới `lockReader`.

---

## Câu 3. Làm sao chứng minh hai yêu cầu đồng thời chỉ một thành công?

**Trả lời.** Có integration test chạy hai luồng thật với hai connection thật, dùng `CyclicBarrier` để cả hai cùng vào thời điểm, rồi khẳng định đúng một `Future` trả về mã phiếu, một `Future` ném `LibraryException`; sau đó đếm lại trong CSDL thấy đúng một dòng `loan` và bản sao ở `ON_LOAN`. Đây là bằng chứng ở mức hành vi, không phải suy luận từ mã.

**Dẫn chứng.** `src/test/java/quanlythuvien/dao/LoanDaoIT.java:147` (`concurrentCheckout_OneWinsAndOneIsRejected`), barrier ở `:34`.

---

## Câu 4. Đã kiểm tra trong service rồi, sao còn cần trigger?

**Trả lời.** Vì kiểm tra ở service chỉ đúng khi mọi thay đổi đều đi qua ứng dụng. Nếu ai đó dùng công cụ quản trị CSDL sửa trực tiếp thì logic Java bị bỏ qua. Trigger là lớp bảo vệ cuối, bảo đảm dữ liệu không thể sai kể cả khi ứng dụng có lỗi. Trigger không thay thông báo lỗi thân thiện của service, nên hai lớp cùng tồn tại.

**Dẫn chứng.** `src/main/resources/schema.sql:495` (`trg_qr_checkout`), `:765` (`trg_slot_capacity_ins`), `:739` (`trg_copy_state_guard`).

**Hỏi sâu.** "Cho một trigger không thể thay bằng `CHECK`." — `trg_slot_capacity_ins`: điều kiện phụ thuộc số dòng hiện có trong bảng khác (`document_copy` đếm theo `slot_id`), `CHECK` chỉ thấy dòng đang ghi nên không đếm được.

---

## Câu 5. Vì sao bắt buộc qua `PENDING_INSPECTION` thay vì trả thẳng về `AVAILABLE`?

**Trả lời.** Vì lúc bạn đọc gửi yêu cầu trả, hệ thống chưa biết sách còn tốt hay không. Nếu đưa thẳng về `AVAILABLE` thì cuốn sách hỏng có thể được mượn tiếp ngay cho người khác. Trạng thái trung gian buộc thủ thư chọn tình trạng, và chính bước đó mới sinh phạt hư hỏng hoặc mất.

**Dẫn chứng.** `LoanService.java:183` (`inspect`), `:350` (`requireCopyTransition`); `model/DamageLevel.java` (tỉ lệ 0,20 / 0,50 / 1,00 / 1,10).

---

## Câu 6. Công thức phạt trễ và trần phạt?

**Trả lời.** 0,5 % giá bìa mỗi ngày trễ, làm tròn 2 chữ số, và lấy giá trị nhỏ hơn giữa tiền phạt tính được với giá bìa. Trần 100 % để một cuốn sách mượn quá lâu không bao giờ bị phạt vượt giá trị của nó — vượt mức đó thì về bản chất là mất sách, và mất sách dùng mức 110 %.

**Dẫn chứng.** `src/main/java/quanlythuvien/service/fine/PerDayFineStrategy.java:12` (`DAILY_RATE = 0.005`), `:28` (`min(priceCap)`).

---

## Câu 7. Vì sao lưu hash mã QR chứ không lưu mã?

**Trả lời.** Mã QR là thứ có quyền mượn sách, giống mật khẩu dùng một lần. Nếu lưu mã thô, bất kỳ ai đọc được bảng `qr_token` đều dùng được mã còn hạn. Hệ thống chỉ lưu SHA-256, so sánh trên hash, và mã chỉ sống 120 giây để giảm cửa sổ tấn công.

**Dẫn chứng.** `src/main/java/quanlythuvien/service/QrTokenService.java:37` (`TTL_SECONDS = 120`), `:201` (`MessageDigest` SHA-256); `schema.sql:495` (`trg_qr_checkout`).

**Hỏi sâu.** "SHA-256 không muối có bị dò ngược không?" — Mã sinh từ `SecureRandom` với không gian đủ lớn và chỉ sống 120 giây, nên dò ngược không thực tế; muối chỉ cần cho mật khẩu do người dùng chọn.

---

## Câu 8. Vì sao tiền dùng `BigDecimal` mà không dùng `double`?

**Trả lời.** `double` biểu diễn nhị phân nên không biểu diễn chính xác số thập phân; cộng nhiều khoản phạt sẽ lệch vài đồng và không đối chiếu được với sổ. Toàn bộ tiền dùng `BigDecimal` với `scale = 2` và `RoundingMode.HALF_UP`, còn hiển thị đi qua `Money` để bỏ phần thập phân và nhóm ba chữ số bằng khoảng trắng.

**Dẫn chứng.** `service/FineService.java:40` (`MONEY_SCALE = 2`); `util/Money.java:24` (`format`).

---

## Câu 9. Phân quyền kiểm tra ở đâu, và vì sao kiểm tra hai lần?

**Trả lời.** `RoleFilter` chặn theo tiền tố đường dẫn nên không servlet mới nào có thể vô tình bỏ sót; servlet và service kiểm tra lại khi thao tác nhạy cảm vì quyền có thể phụ thuộc dữ liệu chứ không chỉ đường dẫn — ví dụ miễn phạt phải là `ADMIN`, và điều đó được kiểm tra ở `FineService.waive` chứ không chỉ ở URL `/admin/fines/waive`. Token CSRF kiểm tra ở `CsrfFilter` cho mọi POST.

**Dẫn chứng.** `web/filter/RoleFilter.java:53`, `web/filter/CsrfFilter.java:54`, `FineService.java:190` (`waive`).

---

## Câu 10. Độ phủ chỉ 57,3 %, sao coi là đạt chất lượng?

**Trả lời.** Ngưỡng trong build là 45 % dòng và 35 % nhánh, đặt ở mức khởi đầu có thể tăng dần; phần không được tính là JSP, mà JSP chiếm phần lớn mã giao diện. Điều quan trọng hơn con số là cách chặn hạ gate: ngưỡng nằm trong `pom.xml` và CI chạy cùng lệnh `verify`, nên muốn hạ phải sửa cấu hình và việc đó hiện trong diff. Phần chưa phủ chủ yếu là servlet và nhánh lỗi hiếm.

**Dẫn chứng.** `pom.xml` (cấu hình JaCoCo `check`); `.github/workflows/ci.yml`; kết quả `mvn verify`: 418 test, phủ 2.718/4.743 dòng (57,3 %), 725/1.553 nhánh (46,7 %); chạy kèm IT (`verify -Pit`): 58,5 % dòng, 47,3 % nhánh.

**Hỏi sâu.** "Vậy làm sao biết servlet chạy đúng?" — Bằng 11 bước smoke test thủ công trên Tomcat (Bảng 6.5 trong báo cáo) và 10 integration test trên CSDL thật; phần giao diện tự động là việc còn thiếu, đã ghi ở mục 6.6.

---

## Câu 11. Vì sao không dùng Spring hay ORM?

**Trả lời.** Quy mô đồ án là 27 bảng và các truy vấn cần khoá bi quan và thứ tự khoá tường minh. Viết JDBC thuần giúp thấy đúng câu SQL, đúng thời điểm commit, và giải thích được từng bước khi bảo vệ. Đánh đổi là phải tự viết ánh xạ `ResultSet`, và phần đó được cô lập trong 15 lớp `Jdbc*Dao`.

**Dẫn chứng.** `src/main/java/quanlythuvien/dao/` (15 lớp `Jdbc*Dao` trên 16 interface); `pom.xml` chỉ có Servlet API, JSTL, HikariCP, SLF4J.

---

## Câu 12. Nếu ghi nhật ký thất bại sau khi đã đóng phiếu thì sao?

**Trả lời.** Không xảy ra trạng thái nửa vời, vì việc đóng phiếu, tính phạt và ghi `audit_log` nằm trong cùng một transaction trên cùng một `Connection`. Nếu bước ghi nhật ký ném lỗi thì toàn bộ rollback, phiếu vẫn ở trạng thái cũ. Riêng việc phát thông báo được đẩy ra **sau** commit để không báo "mượn thành công" cho một giao dịch đã huỷ.

**Dẫn chứng.** `JdbcLoanDao.java:101` (`inTransaction`), `LoanService.java:96`; `schema.sql:821` (`trg_audit_fine_waive`).

---

## Câu 13. Hệ thống còn thiếu gì?

**Trả lời.** Sáu điểm, đã ghi ở mục 7.2 của báo cáo: chưa gửi email thật (chỉ ghi `notification_log`), báo cáo chưa có biểu đồ và chưa lọc theo khoảng ngày tuỳ ý, chưa có kiểm thử giao diện và kiểm thử hiệu năng, chưa có màn hình cấu hình `loan_policy` (đổi hạn mức phải sửa CSDL trực tiếp), hậu kiểm chưa lưu ảnh minh chứng tình trạng sách, và bảng `document_author` có dữ liệu mẫu nhưng chưa có form nhập tác giả. Nêu rõ phần thiếu là để thấy giới hạn của kết quả, không phải để giảm nhẹ.

---

## Câu 14. Nếu có thêm hai tuần thì làm gì trước?

**Trả lời.** Thêm Playwright cho ba luồng chính trước, vì đó là lỗ hổng lớn nhất về độ tin cậy — hiện một thay đổi JSP có thể làm hỏng giao diện mà toàn bộ test vẫn xanh. Sau đó tới màn hình cấu hình `loan_policy`, rồi mới tới biểu đồ thống kê. Lý do chọn thứ tự này: hai việc đầu tăng độ tin cậy và khả năng vận hành của thứ đã có, việc thứ ba chỉ tăng tiện ích.

---

## Câu 15. Hạn trả tính theo loại thẻ hay theo tài liệu?

**Trả lời.** Theo **tài liệu**. Mỗi nhan đề trỏ tới một `loan_policy` qua `document_item.loan_policy_id`, và `loan_days` của chính sách đó quyết định hạn trả. Loại thẻ chỉ quyết định **hạn mức số cuốn** (`BorrowPolicy.maxBooks()`) và **trần gia hạn** (`maxRenewals()`). Lý do: cùng một bạn đọc có thể mượn giáo trình 14 ngày và sách tham khảo 30 ngày; gắn thời hạn vào loại thẻ sẽ buộc mọi tài liệu có cùng thời hạn. Gia hạn lấy `min(trần của thẻ, trần của tài liệu)` để không có trường hợp nào vượt quá giới hạn chặt hơn.

**Dẫn chứng.** `LoanService.loanTerm()`, `LoanRules.requireRenewalsLeft(int, int)`; bảng `loan_policy`, `document_item` trong `schema.sql`; `LoanServiceTest` và `RenewTest`.

**Hỏi sâu.** "Nếu tài liệu chưa gán chính sách thì sao?" — Không đoán: khi `loan_days` không dương, `loanTerm()` ném `LibraryException` với thông báo "Chính sách mượn của tài liệu không hợp lệ", và giao dịch không ghi gì.

---

## Câu 16. Vì sao duyệt đơn mua cũng kiểm tra ngân sách, khi nhận hàng đã kiểm tra?

**Trả lời.** Vì tiền chỉ bị trừ ở bước nhận hàng, nên nếu chỉ kiểm tra lúc nhận thì nhiều đơn có thể được duyệt cùng lúc và ngân sách vượt trần ngay khi nhận đơn đầu tiên. Bước duyệt vì vậy tính **cam kết chi**: `spent_amount` cộng tổng `total_cost` của mọi đơn `APPROVED` chưa nhận trong cùng năm (trừ chính đơn đang duyệt). Nhận hàng vẫn kiểm tra lại số dư thật trước khi ghi `spent_amount`. Hai lần kiểm tra, hai mục đích: lần đầu chặn từ sớm, lần sau bảo vệ con số cuối cùng.

**Dẫn chứng.** `ProcurementService` (bước duyệt và bước nhận), `JdbcPurchaseOrderDao` với truy vấn `COMMITTED_COST`; `ProcurementServiceTest`; `PurchaseReceiveIT` chứng minh rollback khi ngân sách hoặc ô kệ không đủ.
