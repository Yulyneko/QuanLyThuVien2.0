# Bộ dữ liệu kiểm thử

Tài liệu này liệt kê 13 ca kiểm thử chính của đồ án, dữ liệu đầu vào, kết quả
kỳ vọng và kết quả thực tế. Các ca `TC-IT-*` chạy trên MariaDB thật qua
`DB_IT_URL`; hai ca cuối là unit test thuần.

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
| TC-IT-03 | `LoanDaoIT.concurrentCheckout_OneWinsAndOneIsRejected` | 2 thread, 2 connection riêng, cùng `ITLCP1`, 2 QR token hợp lệ, barrier đồng bộ | Đúng 1 checkout thành công, 1 bị từ chối; bản sao `ON_LOAN`; đúng 1 dòng `loan` | PASS |
| TC-IT-04 | `LoanDaoIT.qrToken_CannotBeReused` | Dùng lại `ITLTOKEN1` cho bản sao thứ hai | `LibraryException` chứa "QR"; bản sao 2 vẫn `AVAILABLE`; token đã có `used_at` | PASS |
| TC-IT-05 | `LoanDaoIT.lateReturn_CreatesOverdueFineFromClock` | Phiếu mượn hạn 07/12, clock trả 12/12 (trễ 5 ngày), giá 200.000đ | `fine_record` loại `OVERDUE`, `days_late=5`, `amount=5.000đ`; phiếu `RETURNED`, bản sao `AVAILABLE` | PASS |
| TC-IT-06 | `FineDaoIT.assess_Twice_IsIdempotent` | Gọi `assess` hai lần cho cùng phiếu trễ 3 ngày, giá 100.000đ | Chỉ 1 dòng phạt, `amount=1.500đ`, `days_late=3` | PASS |
| TC-IT-07 | `FineDaoIT.pay_SetsCollectionFieldsAndRejectsSecondPayment` | Thu phạt bởi `ITFLIB1` với clock 12/12 | `paid=TRUE`, `payment_date=2026-12-12`, `collected_by=ITFLIB1`; thu lần hai bị từ chối | PASS |
| TC-IT-08 | `FineDaoIT.waive_RequiresAdminAndReason` | Miễn phạt với lý do rỗng, với LIBRARIAN, rồi ADMIN có lý do | Hai lần đầu bị từ chối; lần ADMIN ghi `waived_by/waived_at/waived_reason` và đúng 1 dòng audit `FINE_WAIVED` | PASS |
| TC-IT-09 | `ReservationDaoIT.place_OnEbook_IsRejected` | Đặt trước tài liệu `ITREDOC1` loại `EBOOK` | `LibraryException` chứa "điện tử"; không có dòng `reservation` nào | PASS |
| TC-IT-10 | `ReservationDaoIT.expiredHold_ExpiresAndNextReaderGetsTheCopy` | Hold của độc giả 1 hết hạn, độc giả 2 chờ sau; chạy `expireHolds()` rồi checkout độc giả 2 | Hold 1 `EXPIRED`, hold 2 được cấp hạn mới, checkout thành công, đặt trước 2 `FULFILLED`, bản sao `ON_LOAN` | PASS |
| TC-IT-13 | `DeskServiceIT.handoverReserved_CreatesLoanAndFulfilsReservation` và `returnAtDesk_HeavilyDamaged_RecordsDamageFine` | Đặt trước `PENDING`, bản sao `RESERVED`; sau đó trả với hỏng nặng | Tạo phiếu, đặt trước `FULFILLED`, bản sao `ON_LOAN`; trả sinh phạt 50 % | PASS |
| TC-UT-11 | `ProcurementServiceTest.createDraft_PriceAboveCap_Rejected` và `createDraft_QuantityAboveCap_Rejected` | Đơn giá 100.000.000đ; số lượng 10.000 | Cả hai bị `LibraryException`; không gọi `insertOrder` | PASS |
| TC-UT-12 | `PurchaseWebTest.readItems_AtCap_IsAccepted` và `readItems_OverCap_IsRejected` | Form 50 dòng và 51 dòng | 50 dòng được nhận; 51 dòng bị `LibraryException` chứa "50" | PASS |

## Ghi chú dữ liệu

- Dữ liệu IT dùng tiền tố riêng: `ITL*` (LoanDaoIT), `ITF*` (FineDaoIT),
  `ITR*` (ReservationDaoIT), `IT*` (PurchaseReceiveIT).
- Sau mỗi lần chạy, kiểm tra lại bằng:
  `SELECT COUNT(*) FROM thuvien.person WHERE id LIKE 'IT%';` (kỳ vọng 0) và
  `SELECT id, barcode, status FROM thuvien.document_copy;` (kỳ vọng không có bản
  sao nào mang tiền tố `IT`).
- Bộ dữ liệu demo (`docs/seed-data.sql`) có 7 tài khoản, 27 bản sao (`CP001`…),
  10 phiếu mượn, 2 đặt trước, 4 khoản phạt, 3 nhà cung cấp, 4 đơn mua và 2 ngân
  sách — đủ để đi hết kịch bản trong `docs/demo-script.md`.
- `acquired_date` của bản sao nhận hàng qua giao diện vẫn để trống, cần đổi chữ ký
  `CopyDao` ở 3 tầng — hạn chế đã ghi ở mục 7 của báo cáo.
