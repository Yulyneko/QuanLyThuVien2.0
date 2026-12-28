# Bộ câu hỏi bảo vệ đồ án

Tài liệu dự phòng cho buổi bảo vệ. Mỗi câu gồm câu trả lời ngắn (nói trong 30–60 giây) và dẫn chứng để mở mã nguồn khi bị hỏi tiếp. Đường dẫn tính từ thư mục gốc dự án.

---

## Câu 1. Vì sao dùng khoá bi quan mà không dùng kiểm tra rồi mới ghi?

**Trả lời.** Vì kiểm tra rồi ghi là hai bước rời nhau: hai thủ thư có thể cùng đọc bản sao ở trạng thái `AVAILABLE` rồi cùng ghi. Khoá bi quan đọc và khoá dòng trong cùng một câu lệnh `SELECT ... FOR UPDATE`, nên giao dịch thứ hai phải chờ tới khi giao dịch thứ nhất commit hoặc rollback, và khi nó đọc được thì trạng thái đã là `ON_LOAN` nên bị từ chối. Đánh đổi là có thể phải chờ, nhưng nghiệp vụ thư viện tranh chấp ít nên chờ ngắn.

**Dẫn chứng.** `src/main/java/quanlythuvien/service/DeskService.java:122` (`handoverReserved`), `:259` (`handOver`); `dao/JdbcDeskDao.java` (`lockReservation`); `dao/JdbcLoanDao.java` (`inTransaction`).

**Hỏi sâu.** "Sao không dùng khoá lạc quan bằng cột `version`?" — Vì luồng mượn đã phải đọc nhiều bảng trong một transaction; thêm cột version cho ba bảng và xử lý retry phức tạp hơn, trong khi xung đột thực tế rất thấp.

---

## Câu 2. Khoá nhiều bảng thì làm sao tránh deadlock?

**Trả lời.** Các luồng thay đổi trạng thái đều khoá **tài liệu trước** (theo `document_id` tăng dần khi đụng nhiều tài liệu), rồi mới tới bạn đọc, đặt trước và bản sao: đặt trước khoá **tài liệu → bạn đọc**; giao sách đặt trước đọc trước `document_id` của từng đặt trước để khoá các **tài liệu** theo id tăng dần → **bạn đọc** → **đặt trước** → **bản sao**; cho mượn sách có bản sẵn khoá **tài liệu → bạn đọc → bản sao**; huỷ đặt trước khoá **tài liệu → đặt trước**; job quét hết hạn khoá mọi tài liệu đang có đặt trước `PENDING` hoặc bản `RESERVED` theo `id` tăng dần rồi mới cập nhật đặt trước/bản sao. Nhận trả là ngoại lệ có chủ đích: khoá **phiếu → tài liệu**, vì phiếu chỉ cạnh tranh với thao tác trả của chính phiếu đó và không luồng nào khác giữ phiếu rồi chờ tài liệu theo chiều ngược lại. Nhờ thứ tự chung này các luồng không tạo chu trình chờ; ngoài ra mọi transaction chạy qua `TransactionSupport` tự thử lại tối đa 3 lần khi MariaDB báo deadlock (SQLState `40001` hoặc error 1213), mỗi lần thử lại mở transaction mới và thông báo chỉ phát sau commit nên không bị trùng.

**Dẫn chứng.** `DeskService.handoverReserved`/`handOver`/`borrowAtDesk`/`returnAtDesk`; `ReservationService.place`/`cancel`/`expireHolds`; `JdbcReservationDao.lockDocumentsForSweep`; `TransactionSupport.inTransaction`; IT song song `DeskServiceIT.handoverCancelReturnSweep_ConcurrentOnOneDocument_StayConsistent`.

---

## Câu 3. Làm sao chứng minh hai yêu cầu đồng thời chỉ một thành công?

**Trả lời.** Có integration test chạy hai luồng thật với hai connection thật, dùng `CyclicBarrier` để cả hai cùng vào thời điểm, rồi khẳng định đúng một `Future` trả về mã phiếu, một `Future` ném `LibraryException`; sau đó đếm lại trong CSDL thấy đúng một dòng `loan` và bản sao ở `ON_LOAN`. Đây là bằng chứng ở mức hành vi, không phải suy luận từ mã.

**Dẫn chứng.** `src/test/java/quanlythuvien/service/DeskServiceIT.java:344` (`borrowAtDesk_Concurrent_OneWinsAndOneIsRejected`), barrier ở `:348`.

---

## Câu 4. Đã kiểm tra trong service rồi, sao còn cần trigger?

**Trả lời.** Vì kiểm tra ở service chỉ đúng khi mọi thay đổi đều đi qua ứng dụng. Nếu ai đó dùng công cụ quản trị CSDL sửa trực tiếp thì logic Java bị bỏ qua. Trigger là lớp bảo vệ cuối, bảo đảm dữ liệu không thể sai kể cả khi ứng dụng có lỗi. Trigger không thay thông báo lỗi thân thiện của service, nên hai lớp cùng tồn tại. Riêng khi service miễn phạt, `FineService.waive` đặt biến phiên qua `AuditActor` để trigger `trg_audit_fine_waive` ghi đúng dòng `FINE_WAIVED` với người thao tác; nhờ vậy cả ứng dụng lẫn cập nhật trực tiếp đều đi qua một đường audit.

**Dẫn chứng.** `src/main/resources/schema.sql:479` (`trg_loan_guard`, kiểm tra điều kiện mượn khi `INSERT INTO loan`), `:644` (`trg_slot_capacity_ins`), `:616` (`trg_copy_state_guard`), `:708` (`trg_audit_fine_waive`); `FineService.java:215-217` (`AuditActor.set`).

**Hỏi sâu.** "Cho một trigger không thể thay bằng `CHECK`." — `trg_slot_capacity_ins`: điều kiện phụ thuộc số dòng hiện có trong bảng khác (`document_copy` đếm theo `slot_id`), `CHECK` chỉ thấy dòng đang ghi nên không đếm được.

---

## Câu 5. Vì sao bắt buộc qua `PENDING_INSPECTION` thay vì trả thẳng về `AVAILABLE`?

**Trả lời.** Vì lúc bạn đọc gửi yêu cầu trả, hệ thống chưa biết sách còn tốt hay không. Nếu đưa thẳng về `AVAILABLE` thì cuốn sách hỏng có thể được mượn tiếp ngay cho người khác. Trạng thái trung gian buộc thủ thư chọn tình trạng, và chính bước đó mới sinh phạt hư hỏng hoặc mất. Ngày gửi yêu cầu trả được giữ làm ngày trả tối đa 48 giờ; quá 48 giờ mà chưa giao sách thì tính theo ngày nhận thực tế để không thể giữ sách vô hạn mà không bị phạt.

**Dẫn chứng.** `LoanService.java:119` (`inspect`), `LoanRules.java:170` (`effectiveReturnDate`); `model/DamageLevel.java` (tỉ lệ 0,20 / 0,50 / 1,00 / 2,00); `DeskService.returnAtDesk` (`markPendingInspection` rồi `completeInspection`).

---

## Câu 6. Công thức phạt trễ và trần phạt?

**Trả lời.** 0,5 % giá bìa mỗi ngày trễ, làm tròn 2 chữ số, và lấy giá trị nhỏ hơn giữa tiền phạt tính được với giá bìa. Trần 100 % để một cuốn sách mượn quá lâu không bao giờ bị phạt vượt giá trị của nó — vượt mức đó thì về bản chất là mất sách, và mất sách dùng mức 200 % (không cộng thêm phạt trễ; trần tổng của một khoản phạt là 200 %). Vì sao 200 %: 100 % bù giá bìa để thay bản sao đã mất cộng 100 % răn đe, cũng đúng bằng trần tổng của phạt trễ (100 %) cộng phạt hư hỏng (100 %); không cộng thêm phạt trễ để người mượn không có động cơ giữ sách quá hạn rồi khai mất. Đề bài không ấn định con số cụ thể nên mức này được ghi rõ trong quy tắc nghiệp vụ và seed (`F003` = 170.000đ cho giá 85.000đ).

**Dẫn chứng.** `src/main/java/quanlythuvien/service/fine/PerDayFineStrategy.java:12` (`DAILY_RATE = 0.005`), `:28` (`min(priceCap)`).

---

## Câu 7. Vì sao mã độc giả lưu thẳng mà không băm, và vì sao chỉ đổi một lần mỗi ngày?

**Trả lời.** Mã độc giả chỉ dùng để thủ thư tra đúng tài khoản tại quầy, không phải mật khẩu và không cấp quyền tự mượn. Hệ thống phải tra theo giá trị mã, nên lưu thẳng `CHAR(8)` có ràng buộc `UNIQUE` là đủ và tra được bằng index; băm sẽ buộc quét toàn bảng. Giới hạn đổi một lần mỗi ngày qua cột `changed_on` đủ để người dùng xử lý khi lộ mã mà không biến việc đổi mã thành thao tác liên tục. Khi đổi, dòng bị ghi đè nên mã cũ mất hiệu lực ngay; mã không ghi vào log.

**Dẫn chứng.** `src/main/java/quanlythuvien/service/ReaderCodeService.java` (`getOrCreate`, `change`, `resolve`), `dao/JdbcReaderCodeDao.java` (câu `UPDATE ... WHERE person_id = ? AND (changed_on IS NULL OR changed_on < ?)`), `schema.sql` bảng `reader_code`.

**Hỏi sâu.** "Mã có đoán được không?" — Mã sinh 8 ký tự từ bảng chữ cố định, không chứa thông tin cá nhân; tra cứu theo ràng buộc `UNIQUE`, mã sai trả cùng một thông báo "không hợp lệ" và không ghi giá trị mã vào log.

---

## Câu 8. Vì sao tiền dùng `BigDecimal` mà không dùng `double`?

**Trả lời.** `double` biểu diễn nhị phân nên không biểu diễn chính xác số thập phân; cộng nhiều khoản phạt sẽ lệch vài đồng và không đối chiếu được với sổ. Toàn bộ tiền dùng `BigDecimal` với `scale = 2` và `RoundingMode.HALF_UP`, còn hiển thị đi qua `Money` để bỏ phần thập phân và nhóm ba chữ số bằng khoảng trắng.

**Dẫn chứng.** `service/FineService.java:43` (`MONEY_SCALE = 2`); `util/Money.java:24` (`format`).

---

## Câu 9. Phân quyền kiểm tra ở đâu, và vì sao kiểm tra hai lần?

**Trả lời.** `RoleFilter` chặn theo tiền tố đường dẫn nên không servlet mới nào có thể vô tình bỏ sót, nhưng quyền còn phụ thuộc dữ liệu nên tầng service đọc lại vai trò từ bảng `person`: thu phạt (thủ thư/quản trị), miễn phạt (quản trị), duyệt đơn mua (quản trị), yêu cầu trả phiếu (chủ phiếu hoặc thủ thư/quản trị). Token CSRF kiểm tra ở `CsrfFilter` cho mọi POST.

**Dẫn chứng.** `web/filter/RoleFilter.java:53`, `web/filter/CsrfFilter.java:55`; `FineService.java:174` (`pay`), `:204` (`waive`); `ProcurementRules.java:23` (`requireAdmin`); `LoanRules.java:62` (`requireReturnAuthority`).

---

## Câu 10. Độ phủ chỉ 65,6 %, sao coi là đạt chất lượng?

**Trả lời.** Ngưỡng trong build là 45 % dòng và 35 % nhánh, đặt ở mức khởi đầu có thể tăng dần; phần không được tính là JSP, mà JSP chiếm phần lớn mã giao diện. Điều quan trọng hơn con số là cách chặn hạ gate: ngưỡng nằm trong `pom.xml` và CI chạy cùng lệnh `verify`, nên muốn hạ phải sửa cấu hình và việc đó hiện trong diff. Phần chưa phủ chủ yếu là servlet và nhánh lỗi hiếm.

**Dẫn chứng.** `pom.xml` (cấu hình JaCoCo `check`); `.github/workflows/ci.yml`; kết quả `.\mvnw.cmd verify` (unit): 645 test, phủ 4.218/6.431 dòng (65,6 %), 1.286/2.278 nhánh (56,5 %); 30 IT chạy thêm khi có `DB_IT_URL` (`.\mvnw.cmd verify -Pit`).

**Hỏi sâu.** "Vậy làm sao biết servlet chạy đúng?" — Bằng 11 bước smoke test thủ công trên Tomcat (Bảng 6.5 trong báo cáo) và 30 integration test trên CSDL thật; phần giao diện tự động là việc còn thiếu, đã ghi ở mục 6.6.

---

## Câu 11. Vì sao không dùng Spring hay ORM?

**Trả lời.** Quy mô đồ án là 27 bảng và các truy vấn cần khoá bi quan và thứ tự khoá tường minh. Viết JDBC thuần giúp thấy đúng câu SQL, đúng thời điểm commit, và giải thích được từng bước khi bảo vệ. Đánh đổi là phải tự viết ánh xạ `ResultSet`, và phần đó được cô lập trong 19 lớp `Jdbc*Dao`.

**Dẫn chứng.** `src/main/java/quanlythuvien/dao/` (19 lớp `Jdbc*Dao` trên 19 interface DAO); `pom.xml` chỉ có Servlet API, JSTL, HikariCP, SLF4J.

---

## Câu 12. Nếu ghi nhật ký thất bại sau khi đã đóng phiếu thì sao?

**Trả lời.** Không xảy ra trạng thái nửa vời, vì việc đóng phiếu, tính phạt và ghi `audit_log` nằm trong cùng một transaction trên cùng một `Connection`. Nếu bước ghi nhật ký ném lỗi thì toàn bộ rollback, phiếu vẫn ở trạng thái cũ. Riêng việc phát thông báo được đẩy ra **sau** commit để không báo "mượn thành công" cho một giao dịch đã huỷ.

**Dẫn chứng.** `DeskService.java:122` (`handoverReserved` — phát thông báo sau khi `run` trả về), `DeskService.returnAtDesk` (`:222`); `FineService.waive`; `schema.sql:708` (`trg_audit_fine_waive`).

---

## Câu 13. Hệ thống còn thiếu gì?

**Trả lời.** Sáu điểm, đã ghi ở mục 7.2 của báo cáo: chưa gửi email thật (chỉ ghi `notification_log`), báo cáo chưa có biểu đồ và chưa lọc theo khoảng ngày tuỳ ý, chưa có kiểm thử giao diện và kiểm thử hiệu năng, chưa có màn hình cấu hình `loan_policy` (đổi hạn mức phải sửa CSDL trực tiếp), hậu kiểm chưa lưu ảnh minh chứng tình trạng sách, và chưa có màn hình sửa/xoá thông tin tác giả (form tài liệu cho nhập tên tự do và tự thêm `author` mới khi lưu). Nêu rõ phần thiếu là để thấy giới hạn của kết quả, không phải để giảm nhẹ.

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

---

## Câu 17. Sao phải có cây lớp `DocumentType` khi CSDL đã có cột `doc_type` và bốn bảng chi tiết?

**Trả lời.** Hai câu hỏi khác nhau. Cột `doc_type` và bốn bảng `book_detail`/`magazine_detail`/`ebook_detail`/`research_report_detail` trả lời **lưu cái gì**: thuộc tính nào thuộc loại nào, không để cột rỗng ở bảng chính. Cây `DocumentType` trả lời **được làm gì**: ebook không có bản sao vật lý nên không mượn tại quầy, không đặt trước; chỉ sách in mới lưu ISBN và số trang. Trước khi tách lớp, ba câu trả lời đó nằm rải rác dưới dạng so sánh chuỗi `"EBOOK"` trong `CatalogAdminService`, `ReservationService` và JSP, nên thêm một loại tài liệu phải sửa từng chỗ và dễ sót. Nay mỗi câu hỏi là một phương thức của `DocumentType`, còn `DocumentTypes.of(code)` là nơi duy nhất đổi chuỗi thành đối tượng.

**Dẫn chứng.** `service/doctype/DocumentType.java` (ba phương thức trừu tượng), bốn lớp con, `DocumentTypes.of` ném `LibraryException` với mã lạ; `DocumentTypesTest` (8 test) phủ ánh xạ mã, quyền tạo bản sao, câu mô tả và nhãn hiển thị `labelOf`; `DocumentDetailServlet` đặt `documentType`/`typeDescription` cho JSP.

**Hỏi sâu.** "Thêm loại 'luận văn' thì sửa bao nhiêu chỗ?" — Một lớp con mới, một nhánh `case` trong `DocumentTypes`, và (nếu cần cột riêng) một bảng chi tiết; form JSP tự có thêm lựa chọn vì đọc từ `DocumentTypes.all()`. Ngược lại, mã lạ trong CSDL không làm ứng dụng trả trang trắng: `of()` ném lỗi có thông báo hiển thị được.

---

## Câu 18. Ô tìm kiếm tra cứu theo gì, và làm sao chống SQL injection?

**Trả lời.** Từ khoá khớp **một trong ba** trường: tên tài liệu, mã phân loại Dewey/LoC của thể loại, hoặc ISBN của sách — nhờ vậy tra cứu được theo cách thư viện thật dùng (nhập "005.133" ra các sách cùng chủ đề). Cả ba so sánh dùng `LIKE ? ESCAPE '\'` với tham số, không nối chuỗi; ký tự `%`, `_` và `\` trong từ khoá người dùng được escape trước khi đưa vào tham số, nên nhập `%` không thành ký tự đại diện. `COUNT(*)` dùng đúng mệnh đề lọc đó nên số trang và danh sách không lệch nhau.

**Dẫn chứng.** `JdbcDocumentDao` (`SEARCH_FILTER`, `COUNT_SQL`, `bindSearchFilters` — 9 tham số theo đúng thứ tự); `DocumentSearchIT` (5 test trên MariaDB thật: theo Dewey, theo ISBN, theo tiêu đề, chỉ lọc thể loại, và gộp nhiều tác giả mà vẫn một dòng); form tài liệu ghi `document_author` trong cùng transaction, trang chi tiết in ISBN, mã Dewey và tên tác giả để người đọc đối chiếu.

**Hỏi sâu.** "`LIKE '%kw%'` có dùng được index không?" — Không, và đây là đánh đổi có ý thức: dữ liệu mẫu nhỏ, tìm chuỗi con là yêu cầu thật của người dùng. Nếu kho lớn, hướng đúng là full-text index của MariaDB hoặc cột `title_normalized` có index, không phải bỏ `LIKE`.

**Hỏi sâu.** "Ngoài từ khoá, người dùng lọc và sắp xếp được gì?" — Trang tra cứu nhận thêm thể loại, loại tài liệu (`doc_type`), cờ "Chỉ sách có sẵn" (`EXISTS` bản sao `AVAILABLE`) và khoá sắp xếp (`title`/`newest`/`available`). Các tiêu chí gom vào record `DocumentSearch` để `CatalogService` chuẩn hoá một lần; thứ tự `ORDER BY` chọn từ ba hằng câu SQL cố định trong `prepareSearch`, còn giá trị sắp xếp lạ rơi về mặc định — không có chuỗi nào của người dùng ghép vào câu SQL. `COUNT(*)` và câu phân trang dùng chung `SEARCH_FILTER` nên số trang luôn khớp danh sách; các tham số được giữ khi chuyển trang.

---

## Câu 19. Cây `DocumentType` có "đa hình mỏng" không? `MagazineType` và `ResearchReportType` khác gì nhau?

**Trả lời.** Có, nếu chỉ nhìn riêng cây `DocumentType`: bốn lớp con chủ yếu trả cờ boolean và một câu mô tả, chưa có bốn thuật toán khác nhau. Nhóm phân loại loại tài liệu này nhận một giới hạn có chủ đích: đa hình **về khả năng và mô tả** (ebook không có bản sao, chỉ sách in dùng `book_detail`), còn đa hình **về hành vi tính toán** nằm ở `BorrowPolicy` (ba chính sách khác số sách/thời hạn), `FineStrategy` (công thức phạt) và `LibraryObserver` (kênh thông báo). `MagazineType` và `ResearchReportType` hiện cùng luật vật lý nên hành vi giống nhau; chúng khác mã CSDL, nhãn hiển thị, mô tả và bảng chi tiết (`magazine_detail` so với `research_report_detail`). Nếu gộp hai lớp sẽ phải đưa cờ phân biệt vào một lớp, tức quay lại `if` theo loại và mất tên lớp trong factory; khi tạp chí có số/kỳ hay báo cáo có mã dự án, mỗi lớp sẽ có thêm hành vi riêng. `EbookType` trả `false` cho `allowsPhysicalCopies()`/`storesBookDetails()` và kế thừa `isReservable()` mặc định (`= allowsPhysicalCopies()`), nên đã bỏ override `isReservable()` thừa.

**Dẫn chứng.** `service/doctype/DocumentType.java:58` (`allowsPhysicalCopies`), `:65` (`storesBookDetails`), `:73` (`isReservable` mặc định), `:84` (`describe` final); `service/doctype/DocumentTypes.java:34` (`of`); `service/doctype/EbookType.java` (không còn override `isReservable`); `service/policy/*Policy.java`; `service/fine/PerDayFineStrategy.java`; `service/NotificationCenter.java`; `web/servlet/DocumentDetailServlet.java:74`.

**Hỏi sâu.** "Thêm loại tài liệu thứ năm thì được gì?" — Lớp con mới khai báo `code`, `label`, `usageNote` và các khả năng; `DocumentTypes.of` thêm một nhánh, form tự có lựa chọn vì đọc `DocumentTypes.all()`, caller không phải sửa. Còn nếu nghiệp vụ cần thuật toán riêng theo loại (ví dụ tạp chí chỉ cho mượn số mới nhất), lớp đó override thêm phương thức hành vi thay vì thêm cờ vào lớp khác.

---

## Câu 20. Vì sao tách `DeskService` khỏi `LoanService`?

**Trả lời.** `LoanService` đã gần chạm giới hạn 500 dòng của Checkstyle và gánh phần trả/hậu kiểm, gia hạn cùng các thao tác dùng chung. Luồng quầy mới có thêm tra mã độc giả, cho mượn sách có bản sẵn, chọn bản sao cho đặt trước và nhận trả kèm tính phạt ngay, nên tách thành `DeskService` giữ một trách nhiệm. Hai service dùng chung `LoanDao`/`DeskDao` và `FineService`, không nhân đôi SQL.

**Dẫn chứng.** `service/DeskService.java` (`deskLookup`, `borrowAtDesk`, `handoverReserved`, `returnAtDesk`), `dao/DeskDao.java` + `JdbcDeskDao.java`, `web/servlet/CheckoutServlet.java`; `LoanService.java` giữ phần trả/hậu kiểm và gia hạn.

---

## Câu 21. Mượn một cuốn đang còn trên kệ thì làm thế nào?

**Trả lời.** Thủ thư tra mã độc giả ở quầy, rồi nhập mã bản sao (ví dụ `CP001`) vào form "Cho mượn sách có bản sẵn" và bấm "Cho mượn". `DeskService.borrowAtDesk` chuẩn hoá và tra mã, rồi trong một transaction khoá tài liệu → bạn đọc → bản sao, kiểm tra thẻ, hạn mức và trạng thái bản sao phải là `AVAILABLE`, gọi `LoanRules.requireWalkInAvailable` để không lấy mất bản còn dành cho hàng chờ đặt trước, rồi ghi phiếu mượn; trigger chuyển bản sao sang `ON_LOAN`. Bản `RESERVED` hoặc đang cho mượn bị từ chối, nên sách đặt trước vẫn phải giao theo luồng đặt trước.

**Dẫn chứng.** `service/DeskService.java:179` (`borrowAtDesk`), `service/LoanRules.java:150` (`requireWalkInAvailable`), `web/servlet/CheckoutServlet.java:128` (`borrow`), khối "Cho mượn sách có bản sẵn" trong `WEB-INF/views/loan/checkout.jsp`, `test/java/quanlythuvien/service/DeskServiceTest.java:502` (10 ca) và `DeskServiceIT.java:296` (4 ca).

---

## Câu 22. Ngoài CSRF, lớp bảo mật web được gia cố thế nào?

**Trả lời.** Mọi response có `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: strict-origin-when-cross-origin`, `Content-Security-Policy` chỉ cho phép nguồn cùng origin và `Permissions-Policy` tắt geolocation/microphone/camera/payment qua `SecurityHeadersFilter`; response không phải asset tĩnh có `Cache-Control: no-store`, và khi request đi qua HTTPS thì thêm `Strict-Transport-Security`. Cookie phiên có `HttpOnly`, `SameSite=Lax` (bật thêm `Secure` khi đặt `COOKIE_SECURE=true` trên HTTPS). Mật khẩu PBKDF2 chỉ nhận 100.000–5.000.000 vòng lặp, băm ngoài connection, tài khoản không tồn tại/đang khoá vẫn tốn một lần xác thực giả; thời điểm khoá lấy từ `ClockProvider`.

**Dẫn chứng.** `web/filter/SecurityHeadersFilter.java:76` (`applyHeaders`), `:64` (`doFilter`), `web.xml`, `META-INF/context.xml`, `AppContextListener.java`; `PasswordHasher.java:86`, `AuthService.java:57` (`DUMMY_HASH`), `:105` (`login`), `:188` (`locked_until`).
