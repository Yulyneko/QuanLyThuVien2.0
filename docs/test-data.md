# Bộ dữ liệu kiểm thử

Tài liệu này liệt kê 17 ca kiểm thử chính của đồ án (trích chọn từ 645 unit
test và 30 integration test), dữ liệu đầu vào, kết quả kỳ vọng và kết quả thực
tế. Các ca `TC-IT-*` chạy trên MariaDB thật qua `DB_IT_URL`; năm ca `TC-UT-*`
cuối là unit test thuần.

## Cách chạy

```powershell
# Chỉ unit test (không cần DB)
.\mvnw.cmd -B clean verify

# Unit + integration test trên MariaDB XAMPP 3307
$env:DB_IT_URL='jdbc:mysql://127.0.0.1:3307/thuvien?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Ho_Chi_Minh'
.\mvnw.cmd -B verify -Pit
```

IT tự bỏ qua khi thiếu `DB_IT_URL`. Mỗi lớp IT tự tạo và xoá dữ liệu `IT*`;
không đụng `LIB1`, `DOC1`, `CP1`, `CP2`.

## Danh sách ca

| Mã | Test | Dữ liệu vào | Kết quả kỳ vọng | Kết quả thực tế |
|----|------|-------------|-----------------|-----------------|
| TC-IT-01 | `PurchaseReceiveIT.receive_CreatesCopiesAndDebitsBudget` | Đơn 2 cuốn `ITDOC1`, giá 50.000đ, ô kệ còn chỗ | Tạo 2 bản sao, barcode duy nhất, `budget.spent_amount` +100.000đ, đơn `RECEIVED`, audit đúng người nhận | PASS |
| TC-IT-02 | `PurchaseReceiveIT.receive_WhenSlotIsFull_RollsBackEverything` | Đơn thứ hai vượt sức chứa ô kệ | Ném `LibraryException`, không tạo bản sao, ngân sách không đổi, đơn vẫn `APPROVED` | PASS |
| TC-IT-03 | `DeskServiceIT.readerCode_CreatedPersistedAndChangedOncePerDay` | Tài khoản bạn đọc `ITD*`; đổi mã lần đầu và lần hai trong cùng ngày | Mã 8 ký tự được tạo; đổi lần đầu thay mã cũ, mã cũ hết hiệu lực; đổi lần hai bị từ chối; đúng 1 mã/tài khoản | PASS |
| TC-IT-04 | `DeskServiceIT.handoverReserved_SecondLineRejected_RollsBackAll` | Hai đặt trước `PENDING`, một đặt trước của người khác | `LibraryException` "không thuộc độc giả này"; không tạo phiếu nào; hai đặt trước vẫn `PENDING`; bản sao vẫn `AVAILABLE` | PASS |
| TC-IT-05 | `LoanDaoIT.lateReturn_CreatesOverdueFineFromClock` | Phiếu mượn hạn 07/12, clock trả 12/12 (trễ 5 ngày), giá 200.000đ | `fine_record` loại `OVERDUE`, `days_late=5`, `amount=5.000đ`; phiếu `RETURNED`, bản sao `AVAILABLE` | PASS |
| TC-IT-06 | `FineDaoIT.assess_Twice_IsIdempotent` | Gọi `assess` hai lần cho cùng phiếu trễ 3 ngày, giá 100.000đ | Chỉ 1 dòng phạt, `amount=1.500đ`, `days_late=3` | PASS |
| TC-IT-07 | `FineDaoIT.pay_SetsCollectionFieldsAndRejectsSecondPayment` | Thu phạt bởi `ITFLIB1` với clock 12/12 | `paid=TRUE`, `payment_date=2026-12-12`, `collected_by=ITFLIB1`; thu lần hai bị từ chối | PASS |
| TC-IT-08 | `FineDaoIT.waive_RequiresAdminAndReason` | Miễn phạt với lý do rỗng, với LIBRARIAN, rồi ADMIN có lý do | Hai lần đầu bị từ chối; lần ADMIN ghi `waived_by/waived_at/waived_reason` và đúng 1 dòng audit `FINE_WAIVED` | PASS |
| TC-IT-09 | `ReservationDaoIT.place_OnEbook_IsRejected` | Đặt trước tài liệu `ITREDOC1` loại `EBOOK` | `LibraryException` chứa "điện tử"; không có dòng `reservation` nào | PASS |
| TC-IT-10 | `ReservationDaoIT.expiredHold_ExpiresAndNextReaderGetsTheCopy` | Hold của độc giả 1 hết hạn, độc giả 2 chờ sau; chạy `expireHolds()` rồi checkout độc giả 2 | Hold 1 `EXPIRED`, hold 2 được cấp hạn mới, checkout thành công, đặt trước 2 `FULFILLED`, bản sao `ON_LOAN` | PASS |
| TC-IT-11 | `DeskServiceIT.handoverReserved_CreatesLoanAndFulfilsReservation` và `returnAtDesk_HeavilyDamaged_RecordsDamageFine` | Đặt trước `PENDING`, bản sao `RESERVED`; sau đó trả với hỏng nặng | Tạo phiếu, đặt trước `FULFILLED`, bản sao `ON_LOAN`; trả sinh phạt 50 % | PASS |
| TC-IT-12 | `DeskServiceIT.borrowAtDesk_AvailableCopy_CreatesLoan` và `borrowAtDesk_UnavailableCopy_IsRejected` | Bản sao `AVAILABLE`; sau đó mượn lại chính bản sao đã cho mượn | Tạo phiếu, bản sao `ON_LOAN`; lần hai bị từ chối "không sẵn sàng", vẫn 1 phiếu | PASS |
| TC-UT-01 | `ProcurementServiceTest.createDraft_PriceAboveCap_Rejected` và `createDraft_QuantityAboveCap_Rejected` | Đơn giá 100.000.000đ; số lượng 10.000 | Cả hai bị `LibraryException`; không gọi `insertOrder` | PASS |
| TC-UT-02 | `PurchaseWebTest.readItems_AtCap_IsAccepted` và `readItems_OverCap_IsRejected` | Form 50 dòng và 51 dòng | 50 dòng được nhận; 51 dòng bị `LibraryException` chứa "50" | PASS |
| TC-UT-03 | `SupplierServiceTest.delete_WithOrders_Rejected` | Nhà cung cấp `SUP1` còn 2 đơn mua | `LibraryException` chứa "đang có đơn mua"; không gọi `delete` | PASS |
| TC-UT-04 | `BudgetServiceTest.create_DuplicateYear_Rejected` | Đã có ngân sách năm 2026 (50.000.000đ) | `LibraryException` chứa "đã tồn tại"; không gọi `insert` | PASS |
| TC-UT-05 | `BudgetServiceTest.updateTotal_BelowSpentPlusCommitted_Rejected` | Năm 2026: tổng 50.000.000đ, đã chi 10.000.000đ, đơn `APPROVED` chưa nhận 20.000.000đ | `LibraryException` chứa "chưa nhận"; không gọi `updateTotal` | PASS |

## Ghi chú dữ liệu

- Dữ liệu IT dùng tiền tố riêng: `ITL*` (LoanDaoIT), `ITF*` (FineDaoIT),
  `ITR*` (ReservationDaoIT), `IT*` (PurchaseReceiveIT), `ITD*` (DeskServiceIT).
- Sau mỗi lần chạy, kiểm tra lại bằng:
  `SELECT COUNT(*) FROM thuvien.person WHERE id LIKE 'IT%';` (kỳ vọng 0) và
  `SELECT id, barcode, status FROM thuvien.document_copy;` (kỳ vọng không có bản
  sao nào mang tiền tố `IT`).
- Bộ dữ liệu demo (`docs/seed-data.sql`) có 7 tài khoản, 73 tài liệu (70 đầu sách
  `BOOK`, 10 đầu sách cho mỗi thể loại trong 7 thể loại), 173 tác giả, 20 nhà xuất
  bản, 152 bản sao, 10 phiếu mượn, 2 đặt trước, 4 khoản phạt, 3 nhà
  cung cấp, 4 đơn mua và 3 ngân sách — đủ để đi hết kịch bản trong `docs/demo-script.md`.
  Kiểm tra nhanh số đầu sách theo thể loại:
  `SELECT c.id, COUNT(DISTINCT d.id) FROM thuvien.category c LEFT JOIN thuvien.document_item d ON d.category_id = c.id AND d.doc_type = 'BOOK' GROUP BY c.id;` (kỳ vọng 10 mỗi thể loại).
- Mô tả 73 tài liệu trong `document_item.description` là câu giới thiệu ngắn
  bằng tiếng Việt có dấu, biên soạn dựa trên nguồn giới thiệu sách (Tiki,
  Open Library, Wikipedia) chứ không chép nguyên văn.
- `R001` (`P002`/`DOC009`, `PENDING`, `hold_expires_at = NULL`) được dựng sẵn
  trong seed ở trạng thái hợp lệ sau một lần trả: `DOC009` có `CP023` là
  `RESERVED` cho hàng chờ và `CP024` là `AVAILABLE`, nên `RESERVED` (1) ≤
  `PENDING` (1). Demo giao `R001` ở Bước 3: vì chưa có hạn giữ, hệ thống chọn
  bản `AVAILABLE` là `CP024` rồi thả `CP023` về `AVAILABLE`; Bước 4 mượn trực
  tiếp `CP023`, và `LoanRules.requireWalkInAvailable` vẫn chặn mượn chen hàng
  khi tài liệu còn đặt trước chưa có bản `RESERVED`.
- `acquired_date` của bản sao nhận hàng qua giao diện vẫn để trống, cần đổi chữ ký
  `CopyDao` ở 3 tầng — hạn chế đã ghi ở mục 7 của báo cáo.
