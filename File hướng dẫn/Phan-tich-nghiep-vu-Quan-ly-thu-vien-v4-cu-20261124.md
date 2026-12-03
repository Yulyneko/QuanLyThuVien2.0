# PHÂN TÍCH NGHIỆP VỤ — Hệ thống thư viện tự phục vụ

**Phiên bản 4.0** · Đồ án môn Phương pháp lập trình hướng đối tượng · Nhóm 5 thành viên
Cập nhật: 21/11/2026 · **Thay thế hoàn toàn v3** (bản desktop chỉ dành cho thủ thư)

> **BẢN CŨ — KHÔNG DÙNG ĐỂ NỘP.** File này còn `pickup_order`, phạt trần 50%/tối thiểu 2.000đ và giới hạn 5 quyển/lượt. Bản cuối là `QuanLyThuVien/docs/phan-tich-nghiep-vu-v4.md` (nội dung 4.1).

---

## 0. Vì sao có v4

Buổi trao đổi đầu tiên với giảng viên chốt lại: đồ án nên **hướng đến người dùng cuối**, không chỉ là phần mềm nội bộ cho thủ thư. Nhóm chuyển sang **ứng dụng web Java**, người đọc tự tra cứu, tự lấy sách, tự mượn/trả; thủ thư và quản trị viên làm hậu phương (soạn order, hậu kiểm, báo cáo).

| Khía cạnh | v3 (cũ) | v4 (hiện tại) |
|---|---|---|
| Nền tảng | Java Swing, chạy trên máy thủ thư | **Web**: Servlet + JSP + JDBC, Tomcat 9 |
| Người dùng chính | Thủ thư | **Độc giả** (web), thủ thư/admin là hậu phương |
| Đơn vị nghiệp vụ | Đầu sách + số bản còn (đếm) | **Từng bản sao vật lý** (barcode + vị trí + trạng thái) |
| Thời hạn mượn | Theo loại độc giả | **Theo đầu sách** (`LoanPolicy`), loại độc giả chỉ quyết định hạn mức |
| Phạt | 2.000đ/ngày, phẳng | **Theo giá sách** (%/ngày, đền mất/hỏng theo giá) |
| Vị trí sách | Không có | **Phân khu → kệ → dãy → ô**, người đọc tự tìm |
| Nhận sách | Tại quầy | **Pickup order** (đặt trước, thủ thư soạn sẵn) + tự lấy tại kệ |
| Đăng nhập | Không có | Bắt buộc, 3 vai trò: READER / LIBRARIAN / ADMIN |

**5 quyết định kỹ thuật đã chốt**: Tomcat 9.0.x (`javax.servlet`), Servlet + JSP + JDBC thuần, quản lý từng bản sao, tự phục vụ **mô phỏng trên web** (không phần cứng), thời hạn mượn gắn trên đầu sách.

---

## 1. Phát biểu bài toán

Thư viện hiện phục vụ ba nhóm độc giả (sinh viên, giảng viên, nhân viên) với kho tài liệu gồm sách, tạp chí, ebook và báo cáo nghiên cứu. Mọi giao dịch đang phụ thuộc vào thủ thư: người đọc phải đến quầy hỏi, thủ thư tra sổ, vào kho tìm sách, ghi phiếu bằng tay; không ai biết chắc một quyển cụ thể đang ở kệ nào hay đang trong tay ai.

Hệ thống mới đưa toàn bộ quy trình lên web: độc giả tự tra cứu, thấy **chính xác vị trí quyển sách**, tự đến kệ lấy và tự tạo phiếu mượn, hoặc đặt trước để thủ thư soạn sẵn tại quầy. Mỗi bản sao được theo dõi riêng, mỗi đầu sách có giá trị và thời hạn mượn riêng, phạt tính theo giá trị tài liệu. Thủ thư chuyển từ người làm thay sang người **hậu kiểm, soạn đơn và quản trị dữ liệu**; quản trị viên theo dõi ngân sách, mua sắm và báo cáo.

---

## 2. Mục tiêu và phạm vi

### 2.1. Mục tiêu
1. Số hóa toàn bộ vòng đời tài liệu: nhập → đặt kệ → mượn → trả → thanh lý.
2. Cho độc giả tự phục vụ phần lớn nghiệp vụ: tra cứu, xem vị trí, mượn, trả, gia hạn, đặt trước, xem phạt.
3. Quản lý **từng bản sao** để biết quyển nào ở đâu, ai đang giữ, quyển nào mất/hỏng.
4. Phân khu vật lý theo thời hạn mượn, phân kệ theo chủ đề — người đọc tìm được sách mà không cần hỏi.
5. Áp dụng giá trị tài liệu vào phạt trễ, đền mất, bồi thường hỏng.
6. Cung cấp báo cáo cho thủ thư và quản trị viên; thông báo tự động theo sự kiện.

### 2.2. Trong phạm vi
Đăng ký/đăng nhập, phân quyền 3 vai trò; danh mục tài liệu + bản sao + vị trí; tìm kiếm; tự mượn/trả (mô phỏng nhập mã); pickup order; đặt trước; gia hạn; phạt theo giá; mua sắm + ngân sách; thông báo in-app; báo cáo + xuất CSV.

### 2.3. Ngoài phạm vi (ghi rõ để không bị hỏi khi bảo vệ)
- Cổng thanh toán trực tuyến, ví điện tử (chỉ ghi nhận thanh toán tại quầy).
- Thiết bị phần cứng: tủ khoá, máy quét, RFID (mô phỏng bằng nhập mã).
- Ứng dụng mobile native (web responsive là đủ).
- Mượn liên thư viện, OCR, gợi ý bằng AI, chat trực tuyến.
- Gửi email/SMS thật (chỉ ghi `notification_log` và hiển thị trong web).

---

## 3. Tác nhân

| Tác nhân | Mô tả | Quyền chính |
|---|---|---|
| **Khách** (chưa đăng nhập) | Người mới truy cập | Xem danh mục, tìm kiếm, xem chi tiết + vị trí sách; đăng ký, đăng nhập |
| **Độc giả** (READER) | Sinh viên / giảng viên / nhân viên có thẻ | Tra cứu, tự mượn, tự trả, gia hạn, đặt trước, đặt pickup, xem phạt, nhận thông báo |
| **Thủ thư** (LIBRARIAN) | Nhân viên thư viện | Quản lý tài liệu/bản sao/vị trí, soạn pickup, hậu kiểm trả, lập phiếu tại quầy, thu phạt, nhập hàng, xem báo cáo |
| **Quản trị viên** (ADMIN) | Quản trị hệ thống | Toàn bộ quyền thủ thư + tài khoản, phân quyền, ngân sách, duyệt/hủy đơn mua, miễn giảm phạt, audit log |
| **Hệ thống thông báo** | Thành phần nội bộ (Observer) | Phát thông báo theo sự kiện, ghi nhật ký |
| **Nhà cung cấp** | Bên ngoài | Không thao tác trên hệ thống; chỉ là dữ liệu trong đơn mua |

Điểm khác v3: **Khách** trở thành tác nhân thật (tra cứu không cần đăng nhập) và **Độc giả** có quyền tự thao tác thay vì thủ thư làm hộ.

---

## 4. Mô hình phân khu vật lý và thời hạn mượn

### 4.1. Nguyên tắc hai trục
Phân loại sách theo **thời hạn mượn trước**, **chủ đề sau**:

```
KHU (Zone)  ← quyết định bởi LoanPolicy
 └── KỆ (Shelf)  ← quyết định bởi Category (chủ đề)
      └── DÃY (Aisle/Row)
           └── Ô (Slot)  ← chứa tối đa N bản sao
```

Lý do đảo thứ tự so với cách làm truyền thống (chủ đề trước): người đọc tự phục vụ tìm sách theo **mục đích mượn** (học cả kỳ, làm nghiên cứu, đọc giải trí) nhanh hơn tìm theo chủ đề; thủ thư soạn order cũng đi theo lộ trình khu → kệ, ít quãng đường hơn.

### 4.2. Chính sách mượn (`LoanPolicy`)

| Mã | Tên | Số ngày | Gia hạn tối đa | Khu |
|---|---|---|---|---|
| `SEMESTER` | Giáo trình / học liệu bắt buộc | 120 | 2 | Z1 — Khu Giáo trình |
| `RESEARCH` | Sách chuyên khảo, báo cáo nghiên cứu | 180 | 2 | Z2 — Khu Nghiên cứu |
| `SHORT` | Sách giải trí, tạp chí, truyện | 14 | 1 | Z3 — Khu Ngắn hạn |

> Số ngày là **đề xuất**, nhóm chốt lại trước khi tạo dữ liệu mẫu. Quy tắc bắt buộc: cùng một `LoanPolicy` thì cùng khu.

### 4.3. Quy ước mã vị trí
`Z1-K03-D02-O04` = Khu 1 · Kệ 03 · Dãy 02 · Ô 04.

- Khu cố định theo `LoanPolicy` (3 khu) + **Z0 — Quầy giữ** (sách đang chờ độc giả nhận, không để ở kệ công khai).
- Kệ sinh tự động theo `Category` lá; mỗi kệ có tên hiển thị ("CNTT – Lập trình").
- Ô có `capacity` (số bản sao tối đa). Gán vị trí phải kiểm tra sức chứa.
- Web hiển thị vị trí dạng chuỗi dễ đọc + mô tả: *"Khu Giáo trình › Kệ 03 · CNTT – Lập trình › Dãy 02 › Ô 04"*.

---

## 5. Thực thể nghiệp vụ

| Thực thể | Bảng dự kiến | Thuộc tính chính |
|---|---|---|
| Tài liệu (`DocumentItem`, abstract) | `document_item` | mã, `doc_type`, tiêu đề, thể loại, NXB, năm, **giá**, `loan_policy_id`, trạng thái |
| Sách / Tạp chí / Ebook / Báo cáo | `book_detail`, `magazine_detail`, `ebook_detail`, `research_report_detail` | ISBN, tái bản, số trang / số phát hành, tần suất / định dạng, dung lượng, link / đơn vị, lĩnh vực |
| Thể loại | `category` | mã, tên, mã phân loại, thể loại cha, mô tả |
| Tác giả, NXB | `author`, `publisher`, `document_author` | như v3 |
| **Chính sách mượn** | `loan_policy` | mã, tên, số ngày, số lần gia hạn, khu |
| **Bản sao** | `document_copy` | **barcode (duy nhất)**, `document_id`, `location_id`, tình trạng, **trạng thái** |
| **Vị trí** | `zone`, `shelf`, `slot` (hoặc `location` phẳng) | mã khu/kệ/dãy/ô, tên hiển thị, sức chứa |
| Người (`Person`, abstract) | `person` | mã, `person_type`, họ tên, SĐT, email, địa chỉ, **`username`, `password_hash`, `role`** |
| Độc giả | `reader_detail` | loại độc giả, ngày đăng ký, `active`, hạn mức, số ngày (dự phòng hiển thị) |
| Thủ thư / Admin | `librarian_detail` | mã nhân viên, chức vụ, `is_admin` |
| Phiếu mượn | `loan` | **`copy_id`**, độc giả, người xử lý, ngày mượn, hạn trả, ngày trả, số lần gia hạn, trạng thái |
| **Đơn nhận tại quầy** | `pickup_order` (+ `pickup_order_item`) | độc giả, thời điểm tạo, hạn giữ, trạng thái; dòng đơn trỏ `copy_id` |
| Đặt trước | `reservation` | độc giả, tài liệu, ngày đặt, trạng thái |
| Khoản phạt | `fine_record` | phiếu mượn, **loại phạt**, giá gốc, số ngày trễ, số tiền, đã trả, ngày trả, lý do miễn |
| Nhà cung cấp | `supplier` | như v3 |
| Đơn mua + dòng | `purchase_order`, `purchase_order_item` | NCC, ngày, trạng thái, tổng tiền; dòng có **`document_id` (nullable)** |
| Ngân sách | `budget` | năm (duy nhất), tổng, đã chi |
| Thông báo | `notification_log` | loại sự kiện, người nhận, nội dung, thời điểm, đã đọc |
| **Nhật ký thao tác** | `audit_log` | ai, hành động, đối tượng, thời điểm, dữ liệu cũ/mới (text) |

---

## 6. Yêu cầu chức năng

### A. Tài khoản và phân quyền
| Mã | Chức năng | Tác nhân |
|---|---|---|
| FR-01 | Đăng ký tài khoản độc giả (username, email, mật khẩu, họ tên, SĐT) | Khách |
| FR-02 | Đăng nhập / đăng xuất; điều hướng theo vai trò | Mọi người dùng |
| FR-03 | Xem và sửa hồ sơ cá nhân, đổi mật khẩu | Mọi người dùng |
| FR-04 | Tạo, khoá, mở khoá tài khoản thủ thư/admin | Quản trị viên |
| FR-05 | Khoá/mở thẻ độc giả (`reader_detail.active`) | Thủ thư, Admin |

### B. Danh mục, bản sao và tra cứu
| Mã | Chức năng | Tác nhân |
|---|---|---|
| FR-06 | Thêm/sửa/xoá tài liệu 4 loại kèm giá và `LoanPolicy` | Thủ thư |
| FR-07 | Quản lý thể loại phân cấp, tác giả, nhà xuất bản | Thủ thư |
| FR-08 | Thêm bản sao (barcode), gán vị trí, đổi trạng thái bản sao | Thủ thư |
| FR-09 | Quản lý khu/kệ/dãy/ô và sức chứa | Thủ thư |
| FR-10 | Tìm kiếm theo tiêu đề, tác giả, thể loại, NXB, loại tài liệu, còn bản; sắp xếp, phân trang | Khách, Độc giả, Thủ thư |
| FR-11 | Xem chi tiết: mô tả, giá, thời hạn mượn, số bản khả dụng, **vị trí từng bản** | Khách, Độc giả |
| FR-12 | Xem danh sách/ sơ đồ kệ của từng khu | Khách, Độc giả |

### C. Mượn và trả tự phục vụ
| Mã | Chức năng | Tác nhân |
|---|---|---|
| FR-13 | Kiểm tra điều kiện mượn và trả về lý do cụ thể nếu từ chối | Hệ thống |
| FR-14 | Tạo phiếu mượn bằng mã thẻ + barcode bản sao (mô phỏng quét) | Độc giả |
| FR-15 | Mượn nhiều quyển trong một lượt (giỏ sách, tối đa 5) | Độc giả |
| FR-16 | Gửi yêu cầu trả sách (chuyển phiếu sang chờ hậu kiểm) | Độc giả |
| FR-17 | Hậu kiểm: xác nhận trả / ghi nhận hỏng / ghi nhận mất | Thủ thư |
| FR-18 | Gia hạn phiếu mượn | Độc giả, Thủ thư |
| FR-19 | Xem phiếu đang giữ, hạn trả, phạt tạm tính, lịch sử mượn | Độc giả |
| FR-20 | Lập phiếu mượn tại quầy thay độc giả (khi cần) | Thủ thư |

### D. Đặt trước và nhận tại quầy (pickup)
| Mã | Chức năng | Tác nhân |
|---|---|---|
| FR-21 | Đặt trước khi tài liệu hết bản, theo hàng đợi FIFO | Độc giả |
| FR-22 | Tạo pickup order khi còn bản (chọn nhiều quyển) | Độc giả |
| FR-23 | Xác nhận soạn sách: chuyển `PICKING` → `READY`, hệ thống chỉ ô cần lấy | Thủ thư |
| FR-24 | Xác nhận độc giả nhận sách tại quầy, sinh phiếu mượn | Thủ thư |
| FR-25 | Huỷ / hết hạn pickup order, nhả bản sao về kệ | Độc giả, Thủ thư, Hệ thống |
| FR-26 | Huỷ đặt trước | Độc giả |

### E. Phạt và thanh toán
| Mã | Chức năng | Tác nhân |
|---|---|---|
| FR-27 | Hiển thị phạt tạm tính theo ngày trễ và giá sách | Độc giả, Thủ thư |
| FR-28 | Tạo khoản phạt khi trả trễ / hỏng / mất | Hệ thống |
| FR-29 | Ghi nhận thanh toán phạt tại quầy | Thủ thư |
| FR-30 | Miễn/giảm phạt kèm lý do | Quản trị viên |
| FR-31 | Chặn mượn khi còn nợ phạt hoặc có phiếu quá hạn | Hệ thống |

### F. Báo cáo và thông báo
| Mã | Chức năng | Tác nhân |
|---|---|---|
| FR-32 | Dashboard: quá hạn, pickup chờ soạn, sắp hết, tổng phạt chưa thu | Thủ thư, Admin |
| FR-33 | Báo cáo: top tài liệu mượn nhiều, độc giả tích cực, tồn kho theo khu, doanh thu phạt | Thủ thư, Admin |
| FR-34 | Xuất báo cáo CSV | Thủ thư, Admin |
| FR-35 | Phát thông báo theo sự kiện và ghi nhật ký | Hệ thống |
| FR-36 | Xem danh sách thông báo, đánh dấu đã đọc | Độc giả, Thủ thư |

### G. Mua sắm và ngân sách
| Mã | Chức năng | Tác nhân |
|---|---|---|
| FR-37 | Quản lý nhà cung cấp | Thủ thư, Admin |
| FR-38 | Lập, gửi, duyệt, huỷ đơn mua; tính tổng tiền | Thủ thư (lập/gửi), Admin (duyệt) |
| FR-39 | Nhận hàng: tạo bản sao mới + gán vị trí + tăng tồn | Thủ thư |
| FR-40 | Quản lý ngân sách năm, kiểm tra khi duyệt đơn | Quản trị viên |

---

## 7. Quy tắc nghiệp vụ

### 7.1. Tài liệu và bản sao
| Mã | Quy tắc |
|---|---|
| BR-01 | Mỗi tài liệu thuộc đúng một trong bốn loại; thuộc tính riêng lưu ở bảng chi tiết tương ứng |
| BR-02 | Mỗi bản sao thuộc đúng một tài liệu, có barcode duy nhất toàn hệ thống |
| BR-03 | Bản sao luôn ở đúng một trạng thái; chỉ `AVAILABLE` mới được mượn hoặc giữ cho pickup |
| BR-04 | "Số bản khả dụng" là dữ liệu **dẫn xuất** (đếm bản sao `AVAILABLE`), không lưu cột đếm độc lập để tránh lệch |
| BR-05 | Mỗi bản sao có đúng một vị trí; gán vị trí phải kiểm tra ô chưa vượt sức chứa |
| BR-06 | Ebook không có bản sao, không mượn/trả, không phạt; chỉ đọc trên web |
| BR-07 | Chỉ xoá tài liệu khi chưa từng có bản sao và chưa từng có phiếu/đặt trước; nếu đã có lịch sử thì chuyển `DISCONTINUED` |
| BR-08 | Mỗi tài liệu gắn đúng một `LoanPolicy`; policy quyết định khu vật lý |

### 7.2. Thời hạn, hạn mức, gia hạn
| Mã | Quy tắc |
|---|---|
| BR-09 | Hạn trả = ngày mượn + số ngày của `LoanPolicy` |
| BR-10 | Hạn mức đồng thời theo loại độc giả: sinh viên 3, giảng viên 10, nhân viên 5 — tính cả phiếu chưa trả và sách đang giữ trong pickup |
| BR-11 | Gia hạn tối đa theo policy (SEMESTER 2, RESEARCH 2, SHORT 1); mỗi lần cộng đúng số ngày của policy |
| BR-12 | Không gia hạn khi: phiếu đã quá hạn, tài liệu đang có đặt trước chờ, độc giả còn nợ phạt |
| BR-13 | Thẻ còn hiệu lực khi `reader_detail.active = TRUE` |

### 7.3. Mượn
| Mã | Quy tắc |
|---|---|
| BR-14 | Từ chối mượn khi: thẻ bị khoá, đạt hạn mức, còn nợ phạt, đang có phiếu quá hạn, đang mượn cùng tài liệu, hoặc bản sao không `AVAILABLE` |
| BR-15 | Thông báo lý do từ chối cụ thể, không chỉ "không hợp lệ" |
| BR-16 | Mượn = một transaction: tạo `loan` + đổi bản sao sang `ON_LOAN`; lỗi bất kỳ bước nào thì rollback toàn bộ |
| BR-17 | Mỗi lượt mượn tối đa 5 quyển và không vượt hạn mức còn lại của độc giả |
| BR-18 | Phiếu đang giữ quá hạn trả được hệ thống cập nhật `OVERDUE` khi khởi động và mỗi lần mở màn hình quản lý phiếu |

### 7.4. Trả và hậu kiểm
| Mã | Quy tắc |
|---|---|
| BR-19 | Độc giả tự trả chỉ tạo **yêu cầu**; phiếu chuyển `PENDING_INSPECTION` và chưa được đóng |
| BR-20 | Phạt trễ **dừng tính tại thời điểm độc giả gửi trả**, không tính đến lúc hậu kiểm |
| BR-21 | Hậu kiểm trong 24 giờ; quá hạn hậu kiểm thì phiếu vẫn ở `PENDING_INSPECTION` và được đưa vào cảnh báo của thủ thư |
| BR-22 | Kết quả hậu kiểm: tốt → `RETURNED` + bản sao `AVAILABLE`; hỏng → bản sao `DAMAGED` + phạt hỏng; mất → bản sao `LOST` + phạt mất |
| BR-23 | Khi trả mà tài liệu có đặt trước đang chờ: bản sao chuyển `RESERVED`, giữ cho người đầu hàng đợi, phát thông báo |
| BR-24 | Bản sao `DAMAGED`/`LOST` không được dùng để mượn cho đến khi thủ thư xử lý lại |

### 7.5. Giá và phạt
| Mã | Quy tắc |
|---|---|
| BR-25 | Mọi tài liệu có `price > 0` (VNĐ); giá là cơ sở tính phạt, không phải giá bán |
| BR-26 | Phạt trễ = **0,5% × giá × số ngày trễ**, tối thiểu 2.000đ/ngày, tối đa **50% giá** |
| BR-27 | Mất sách: đền **100% giá + 10% phí xử lý** |
| BR-28 | Hỏng: nhẹ 20%, nặng 50%, không còn dùng được 100% giá |
| BR-29 | Phạt trễ chỉ trở thành khoản phạt chính thức khi hậu kiểm; trước đó chỉ là tạm tính |
| BR-30 | Miễn/giảm phạt chỉ ADMIN, bắt buộc ghi lý do và vào `audit_log` |
| BR-31 | Còn bất kỳ khoản phạt chưa thanh toán → chặn tạo phiếu mượn mới và chặn pickup |

### 7.6. Đặt trước và pickup
| Mã | Quy tắc |
|---|---|
| BR-32 | Chỉ đặt trước khi **tất cả** bản sao của tài liệu không `AVAILABLE` |
| BR-33 | Mỗi độc giả tối đa 3 đặt trước `PENDING`; hàng đợi FIFO theo thời điểm đặt |
| BR-34 | Khi bản sao về kệ và có người đặt trước: bản sao → `RESERVED`, giữ **72 giờ**; hết hạn → `EXPIRED` và chuyển lượt cho người kế tiếp |
| BR-35 | Pickup order chỉ tạo được khi còn bản `AVAILABLE`; giữ **48 giờ** kể từ lúc `READY`; mỗi lượt tối đa 5 quyển |
| BR-36 | Sách ở trạng thái `READY` được đặt tại **Z0 — Quầy giữ**, không để ở kệ công khai |
| BR-37 | Hết hạn pickup: bản sao trả về vị trí kệ gốc, đơn chuyển `EXPIRED`, phát thông báo |
| BR-38 | Không tạo pickup/đặt trước cho ebook |
| BR-39 | Độc giả đang có pickup `READY` chưa nhận vẫn bị tính vào hạn mức |

### 7.7. Mua sắm và ngân sách
| Mã | Quy tắc |
|---|---|
| BR-40 | Tổng tiền đơn = Σ(số lượng × đơn giá); lưu lại trên đơn |
| BR-41 | Chỉ duyệt đơn khi `spent_amount + total_cost ≤ total_amount` của ngân sách năm |
| BR-42 | Huỷ đơn đã duyệt thì hoàn lại `spent_amount` |
| BR-43 | Nhận hàng: mỗi dòng đơn tạo đủ số bản sao, sinh barcode tự động, gán vị trí theo `LoanPolicy` của tài liệu; đơn chuyển `RECEIVED` |
| BR-44 | Dòng đơn trỏ `document_id` nếu tài liệu đã có; nếu chưa có thì tạo tài liệu mới (tối thiểu tiêu đề + loại) |

### 7.8. Tài khoản và bảo mật
| Mã | Quy tắc |
|---|---|
| BR-45 | Mật khẩu tối thiểu 8 ký tự; lưu bằng PBKDF2 (salt riêng mỗi người), không bao giờ ghi log hay trả về client |
| BR-46 | `username` và `email` là duy nhất |
| BR-47 | Phân quyền ở tầng URL: READER không vào `/librarian/*`, `/admin/*`; kiểm tra ở filter, không chỉ ẩn menu |
| BR-48 | Mọi thao tác quản trị (duyệt đơn, miễn phạt, xoá tài liệu, đổi quyền) ghi `audit_log` |
| BR-49 | Người dùng chỉ xem được dữ liệu của chính mình (phiếu, phạt, thông báo) |

---

## 8. Vòng đời trạng thái

### 8.1. Bản sao (`document_copy.status`)
| Trạng thái | Ý nghĩa | Chuyển sang |
|---|---|---|
| `AVAILABLE` | Trên kệ, sẵn sàng | `ON_LOAN`, `RESERVED`, `MAINTENANCE`, `DISCARDED` |
| `RESERVED` | Giữ cho người đặt trước/pickup | `AVAILABLE` (hết hạn), `ON_LOAN` (nhận sách) |
| `ON_LOAN` | Đang trong tay độc giả | `PENDING_INSPECTION`, `LOST` |
| `PENDING_INSPECTION` | Đã gửi trả, chờ hậu kiểm | `AVAILABLE`, `DAMAGED`, `LOST` |
| `DAMAGED` | Hỏng, chờ xử lý | `AVAILABLE` (sửa xong), `DISCARDED` |
| `LOST` | Mất | `DISCARDED` (đền xong) |
| `MAINTENANCE` | Bảo trì/đóng gói lại | `AVAILABLE` |
| `DISCARDED` | Thanh lý | — |

### 8.2. Phiếu mượn (`loan.status`)
`BORROWED` → `OVERDUE` (khi quá hạn) → `PENDING_INSPECTION` (độc giả gửi trả) → `RETURNED`
`BORROWED`/`OVERDUE` → `LOST` (báo mất)

### 8.3. Pickup order
`REQUESTED` → `PICKING` → `READY` → `PICKED_UP`
`REQUESTED`/`PICKING`/`READY` → `CANCELLED` (người dùng/thủ thư huỷ)
`READY` → `EXPIRED` (quá 48 giờ)

### 8.4. Đặt trước
`PENDING` → `FULFILLED` (đã mượn được) | `CANCELLED` | `EXPIRED` (quá 72 giờ giữ chỗ)

### 8.5. Tài liệu
`AVAILABLE` | `UNAVAILABLE` (tạm ngừng) | `DISCONTINUED` (ngừng phục vụ, giữ lịch sử)

### 8.6. Đơn mua
`DRAFT` → `SUBMITTED` → `APPROVED` → `RECEIVED`
`DRAFT`/`SUBMITTED`/`APPROVED` → `CANCELLED`

---

## 9. Luồng nghiệp vụ chính

### 9.1. Đăng ký và đăng nhập
1. Khách mở trang chủ → xem danh mục không cần đăng nhập.
2. Đăng ký: username, email, mật khẩu, họ tên, SĐT → hệ thống tạo `person` (READER) + `reader_detail` (`active = TRUE`).
3. Đăng nhập → tạo session, điều hướng theo vai trò.
4. **Thay thế**: sai mật khẩu 5 lần liên tiếp → tạm khoá 15 phút (đề xuất); email/username trùng → báo lỗi tại trường nhập.

### 9.2. Tra cứu và xem vị trí
1. Người dùng nhập từ khoá hoặc chọn thể loại.
2. Hệ thống trả danh sách: tiêu đề, tác giả, số bản khả dụng, thời hạn mượn, khu.
3. Mở chi tiết → thấy từng bản sao kèm vị trí `Z1-K03-D02-O04` và trạng thái.
4. Nếu bản sao `AVAILABLE` → nút "Mượn ngay" / "Đặt nhận tại quầy"; nếu hết bản → nút "Đặt trước".

### 9.3. Tự mượn tại kệ (self-checkout, mô phỏng)
1. Độc giả đăng nhập, mở giỏ sách và thêm barcode (hoặc bấm "Mượn" từ trang chi tiết).
2. Hệ thống kiểm tra BR-14 cho từng quyển và BR-17 cho cả giỏ.
3. Hệ thống hiển thị trước: hạn trả từng quyển, tổng số quyển sau khi mượn/hạn mức.
4. Xác nhận → transaction: tạo `loan` cho từng bản sao + đổi bản sao `ON_LOAN`.
5. Hiển thị phiếu mượn + nhắc hạn trả; ghi thông báo.
6. **Thay thế**: một quyển không hợp lệ → từ chối **toàn bộ giỏ**, liệt kê lý do từng quyển.

### 9.4. Đặt nhận tại quầy (pickup — mô phỏng Edenbox)
1. Độc giả chọn tài liệu còn bản → "Đặt nhận tại quầy" → chọn các bản sao (tối đa 5) → `REQUESTED`.
2. Hệ thống giữ bản sao (`RESERVED`) và gửi thông báo cho thủ thư kèm **danh sách vị trí cần lấy**.
3. Thủ thư bấm "Bắt đầu soạn" → `PICKING`; đi theo lộ trình khu → kệ → dãy → ô.
4. Thủ thư xác nhận đủ sách → hệ thống chuyển bản sao tới **Z0 — Quầy giữ**, đơn → `READY`, phát thông báo cho độc giả kèm hạn nhận 48 giờ.
5. Độc giả đến quầy, đưa mã đơn/mã thẻ → thủ thư xác nhận → sinh phiếu mượn, bản sao `ON_LOAN`, đơn `PICKED_UP`.
6. **Thay thế**: quá 48 giờ → `EXPIRED`, bản sao về vị trí cũ, thông báo; độc giả huỷ trước `READY` → `CANCELLED`.

### 9.5. Tự trả và hậu kiểm
1. Độc giả mở "Sách đang mượn" → chọn phiếu → "Trả sách".
2. Hệ thống ghi nhận thời điểm trả, phiếu `PENDING_INSPECTION`, bản sao `PENDING_INSPECTION`, **dừng tính phạt**.
3. Thủ thư nhận sách tại quầy, mở hàng đợi hậu kiểm, chọn kết quả:
   - Tốt → `RETURNED` + bản sao `AVAILABLE` (hoặc `RESERVED` nếu có người chờ).
   - Hỏng → `DAMAGED` + phạt hỏng theo BR-28.
   - Mất → `LOST` + phạt mất theo BR-27.
4. Hệ thống tạo khoản phạt (nếu có), cập nhật hạn mức, phát thông báo.
5. **Thay thế**: thủ thư không hậu kiểm trong 24 giờ → phiếu vẫn `PENDING_INSPECTION` và xuất hiện trong cảnh báo dashboard.

### 9.6. Gia hạn
1. Độc giả chọn phiếu chưa trả → "Gia hạn".
2. Kiểm tra BR-11, BR-12 → nếu hợp lệ, cộng số ngày policy vào hạn trả, tăng `renew_count`.
3. **Thay thế**: quá hạn / có người đặt trước / còn nợ phạt → từ chối kèm lý do.

### 9.7. Đặt trước khi hết bản
1. Độc giả bấm "Đặt trước" trên tài liệu hết bản.
2. Hệ thống kiểm tra BR-32, BR-33 → tạo `reservation` `PENDING`, xếp cuối hàng FIFO.
3. Khi có bản sao `AVAILABLE`: bản sao → `RESERVED`, thông báo cho người đầu hàng, hạn giữ 72 giờ.
4. Người đó mượn được → `FULFILLED`; hết hạn → `EXPIRED`, chuyển lượt.
5. Độc giả có thể huỷ → `CANCELLED`.

### 9.8. Phạt và thanh toán
1. Hệ thống tính tạm tính mỗi khi mở trang phiếu: `0,5% × giá × ngày trễ`, chặn trên 50% giá.
2. Khi hậu kiểm trả trễ → tạo `fine_record` chính thức (`OVERDUE`).
3. Thủ thư thu tiền → ghi nhận thanh toán (ngày, người thu) → hết nợ.
4. **Thay thế**: ADMIN miễn/giảm → ghi lý do + audit log.
5. Còn nợ → chặn mượn/pickup (BR-31).

### 9.9. Mua sắm và nhập kho
1. Thủ thư lập đơn `DRAFT`, thêm dòng (tài liệu có sẵn hoặc tiêu đề mới), số lượng, đơn giá.
2. Gửi `SUBMITTED` → ADMIN duyệt `APPROVED` (kiểm tra ngân sách BR-41), cộng `spent_amount`.
3. Hàng về → thủ thư nhận: hệ thống sinh barcode cho từng bản, gán vị trí theo policy, đơn `RECEIVED`.
4. **Thay thế**: huỷ đơn đã duyệt → hoàn `spent_amount`; huỷ sau khi nhận không được phép.

### 9.10. Thông báo
Sự kiện phát thông báo: `PICKUP_READY`, `PICKUP_EXPIRED`, `RESERVATION_AVAILABLE`, `DUE_SOON` (trước 3 ngày), `LOAN_OVERDUE`, `FINE_CREATED`, `STOCK_LOW` (khả dụng ≤ 1), `INSPECTION_PENDING` (quá 24 giờ).
Mỗi sự kiện: ghi `notification_log` + hiển thị chuông thông báo; người nhận chỉ thấy thông báo của mình.

---

## 10. Danh sách Use case

| Mã | Use case | Tác nhân | FR |
|---|---|---|---|
| UC-01 | Đăng ký tài khoản | Khách | FR-01 |
| UC-02 | Đăng nhập / đăng xuất | Mọi người dùng | FR-02 |
| UC-03 | Quản lý hồ sơ, đổi mật khẩu | Mọi người dùng | FR-03 |
| UC-04 | Quản lý tài khoản và thẻ độc giả | Admin, Thủ thư | FR-04, FR-05 |
| UC-05 | Quản lý tài liệu | Thủ thư | FR-06 |
| UC-06 | Quản lý thể loại, tác giả, NXB | Thủ thư | FR-07 |
| UC-07 | Quản lý bản sao và vị trí | Thủ thư | FR-08 |
| UC-08 | Quản lý khu/kệ/dãy/ô | Thủ thư | FR-09 |
| UC-09 | Tìm kiếm và xem chi tiết + vị trí | Khách, Độc giả | FR-10, FR-11, FR-12 |
| UC-10 | Tự mượn (giỏ sách) | Độc giả | FR-13, FR-14, FR-15 |
| UC-11 | Gửi yêu cầu trả | Độc giả | FR-16 |
| UC-12 | Hậu kiểm trả sách | Thủ thư | FR-17 |
| UC-13 | Gia hạn phiếu | Độc giả, Thủ thư | FR-18 |
| UC-14 | Lập phiếu tại quầy | Thủ thư | FR-20 |
| UC-15 | Đặt trước tài liệu | Độc giả | FR-21, FR-26 |
| UC-16 | Tạo pickup order | Độc giả | FR-22 |
| UC-17 | Soạn sách và xác nhận READY | Thủ thư | FR-23 |
| UC-18 | Nhận sách tại quầy | Thủ thư | FR-24 |
| UC-19 | Huỷ / hết hạn pickup | Độc giả, Thủ thư, Hệ thống | FR-25 |
| UC-20 | Xem phạt và thanh toán | Độc giả, Thủ thư | FR-27, FR-29 |
| UC-21 | Miễn/giảm phạt | Admin | FR-30 |
| UC-22 | Xem dashboard | Thủ thư, Admin | FR-32 |
| UC-23 | Xem và xuất báo cáo | Thủ thư, Admin | FR-33, FR-34 |
| UC-24 | Nhận thông báo | Độc giả, Thủ thư | FR-35, FR-36 |
| UC-25 | Quản lý nhà cung cấp | Thủ thư, Admin | FR-37 |
| UC-26 | Lập, gửi, duyệt, huỷ đơn mua | Thủ thư, Admin | FR-38 |
| UC-27 | Nhận hàng và nhập kho | Thủ thư | FR-39 |
| UC-28 | Quản lý ngân sách | Admin | FR-40 |

**Quan hệ**: UC-10 includes UC-09 (xem vị trí) và kiểm tra điều kiện (FR-13). UC-12 extends UC-11 (chỉ chạy sau khi độc giả gửi trả) và có thể sinh UC-20. UC-18 includes tạo phiếu mượn (UC-10). UC-27 includes UC-07 (tạo bản sao + gán vị trí).

---

## 11. Yêu cầu phi chức năng và ràng buộc kỹ thuật

| Nhóm | Yêu cầu |
|---|---|
| **Nền tảng** | Java 25 (đang cấu hình `javac.source=25`), NetBeans, **Apache Tomcat 9.0.x** (`javax.servlet` 4.0, JSP 2.3, JSTL 1.2), MySQL trên cổng **3307**, `utf8mb4` |
| **Kiến trúc** | 3 lớp: `view` (JSP + Servlet) → `service` (nghiệp vụ, pattern) → `dao` (JDBC). Không viết SQL trong JSP |
| **Kết nối** | Một `DatabaseConnection` (Singleton) dùng chung; không đóng `Connection` trong DAO; đóng `PreparedStatement`/`ResultSet` bằng try-with-resources |
| **Bảo mật** | Session-based auth; `AuthFilter` + `RoleFilter`; mật khẩu PBKDF2WithHmacSHA256 (JDK có sẵn, không cần thư viện ngoài); escape output trong JSP (JSTL `c:out`); chống SQL injection bằng `PreparedStatement` |
| **Toàn vẹn** | Mượn, trả, pickup, nhập kho đều là transaction; kiểm tra ở tầng service trước, ràng buộc DB là lớp bảo vệ thứ hai |
| **Hiệu năng** | Chỉ mục cho: `loan(copy_id, reader_id, status)`, `reservation(document_id, status)`, `document_copy(document_id, status)`, `document_item(title)`, `notification_log(target_person_id, is_read)`; phân trang mọi danh sách |
| **Kiểm tra dữ liệu** | Validate ở cả client và server; lỗi trả về đúng trường, thông báo tiếng Việt; mọi exception nghiệp vụ dùng lớp `LibraryException` riêng thay vì `RuntimeException` trần |
| **Giao diện** | JSP + JSTL + Bootstrap; responsive (điện thoại đọc được); mọi form POST theo nguyên tắc **POST → redirect → GET** |
| **Ngôn ngữ** | Toàn bộ UI tiếng Việt; tên class/biến tiếng Anh theo quy ước Java |
| **Kiểm thử** | Mỗi BR trọng yếu có ít nhất một ca kiểm thử trên bộ dữ liệu mẫu; ghi rõ trong báo cáo |

---

## 12. Phân công 5 thành viên

| TV | Module | Class chính | Pattern | Màn hình phụ trách |
|---|---|---|---|---|
| **1** | Tài liệu, danh mục, vị trí | `DocumentItem` → `Book`, `Magazine`, `EBook`, `ResearchReport`; `Category`, `Author`, `Publisher`, `LoanPolicy`, `Zone`, `Shelf`, `Slot`; `DocumentFactory`; `CatalogService`, `SearchService` | Factory | Danh mục, chi tiết tài liệu + vị trí, sơ đồ kệ |
| **2** | Mượn, trả, phạt, pickup | `DocumentCopy`, `CopyStatus`, `Loan`, `LoanStatus`, `PickupOrder`, `Reservation`, `FineRecord`, `FineStrategy` (+ `OverdueFine`, `LostFine`, `DamageFine`); `LoanService`, `PickupService`, `FineService` | Strategy + State | Giỏ sách, phiếu mượn, trả sách, hàng đợi hậu kiểm, pickup |
| **3** | Người dùng, xác thực, chính sách | `Person` → `Reader`, `Librarian`, `Admin`; `BorrowPolicy` (+ `StudentPolicy`, `LecturerPolicy`, `StaffPolicy`); `AuthService`, `ReaderService` | Strategy (hạn mức) | Đăng ký/đăng nhập, hồ sơ, quản lý độc giả, phân quyền |
| **4** | Mua sắm | `Supplier`, `PurchaseOrder`, `PurchaseOrderItem`, `PurchaseOrderState`, `Budget`; `ProcurementService` | State | Nhà cung cấp, đơn mua, nhận hàng, ngân sách |
| **5** | Hạ tầng, thông báo, báo cáo | `DatabaseConnection`, `AuthFilter`/`RoleFilter`, `LibraryObserver` + `NotificationCenter`, `ReportService`, `MainFrame`→`layout.jsp`, dashboard | Singleton + Observer | Layout, dashboard, báo cáo, thông báo |

**Luồng gọi**: TV2 gọi `CatalogService` (TV1) để kiểm tra/đổi trạng thái bản sao và `ReaderService` (TV3) để kiểm tra hạn mức; TV4 gọi `CatalogService` khi nhập kho; tất cả dùng `DatabaseConnection` (TV5); `ReportService` đọc từ TV1/TV2/TV3.

---

## 13. Ánh xạ mẫu thiết kế

| Pattern | Cài đặt | Vì sao cần |
|---|---|---|
| **Factory** | `DocumentFactory.create(docType, ...)` | Tạo đúng lớp con khi đọc từ DB, tránh `switch` rải rác |
| **Strategy** | `FineStrategy` (trễ/mất/hỏng), `BorrowPolicy` (hạn mức theo loại độc giả), `LoanPolicy` (số ngày) | Quy tắc thay đổi độc lập với luồng mượn |
| **State** | `LoanState`, `PurchaseOrderState`, `PickupState` | Chặn chuyển trạng thái sai (ví dụ không trả một phiếu đã `RETURNED`) |
| **Singleton** | `DatabaseConnection`, `NotificationCenter` | Một kết nối, một trung tâm thông báo |
| **Observer** | `LibraryObserver` ← `NotificationCenter` | Module không phụ thuộc trực tiếp vào nhau khi phát sự kiện |

---

## 14. Thay đổi CSDL dự kiến (chưa viết SQL ở bước này)

**Bảng mới**: `loan_policy`, `document_copy`, `zone`, `shelf`/`slot`, `pickup_order`, `pickup_order_item`, `audit_log`.
**Bảng sửa**: `document_item` (+`price`, +`loan_policy_id`, bỏ cột đếm nếu chuyển sang view), `loan` (`document_id` → `copy_id`), `fine_record` (+`fine_type`, +`base_price`, +`days_late`, +`waived_reason`), `person` (+`username`, +`password_hash`, +`role`), `purchase_order_item` (+`document_id`), `budget` (unique `fiscal_year`), `notification_log` (+`is_read`).
**Ràng buộc thêm**: giá > 0, `available_copies >= 0` (nếu còn giữ cột), barcode unique, ô không vượt sức chứa.

---

## 15. Điểm chờ nhóm chốt (đề xuất đang dùng trong tài liệu)

| # | Nội dung | Đang dùng |
|---|---|---|
| 1 | Số ngày mượn mỗi policy | 120 / 180 / 14 |
| 2 | Hạn giữ pickup | 48 giờ |
| 3 | Hạn giữ đặt trước | 72 giờ |
| 4 | Tỷ lệ phạt trễ | 0,5%/ngày, tối thiểu 2.000đ/ngày, tối đa 50% giá |
| 5 | Mức đền mất | 100% giá + 10% phí xử lý |
| 6 | Số quyển tối đa mỗi lượt mượn/pickup | 5 |
| 7 | Có cho tự mượn ebook không | Không |
| 8 | Thời gian hậu kiểm | 24 giờ |
| 9 | Khoá đăng nhập sau 5 lần sai | Có, 15 phút |
| 10 | Có gửi email thật không | Không, chỉ in-app |

---

## 16. Lộ trình và tiêu chí demo

| Mốc | Phạm vi | Demo phải chạy được |
|---|---|---|
| **Buổi 3** (UC + Class + có giao diện) | UC-01→UC-09, UC-24 (khung) | Đăng nhập 3 vai trò; xem danh mục; tìm sách; chi tiết hiện vị trí `Z1-K03-D02-O04`; sơ đồ kệ |
| **Buổi 4** (chức năng chính) | UC-10→UC-21 | Tự mượn giỏ 2 quyển; pickup 1 đơn; tự trả → hậu kiểm → phạt; gia hạn; đặt trước; dashboard quá hạn |
| **Bảo vệ** | UC-22→UC-28 + báo cáo | Đơn mua duyệt → nhận hàng sinh bản sao + vị trí; báo cáo top sách + CSV; bộ dữ liệu kiểm thử |

---

## 17. Truy vết (rút gọn)

| Nhóm chức năng | Use case | Quy tắc |
|---|---|---|
| Tài khoản, phân quyền | UC-01→UC-04 | BR-45→BR-49 |
| Danh mục, bản sao, vị trí | UC-05→UC-09 | BR-01→BR-08 |
| Mượn | UC-10, UC-14 | BR-09→BR-18 |
| Trả, hậu kiểm | UC-11, UC-12 | BR-19→BR-24 |
| Phạt | UC-20, UC-21 | BR-25→BR-31 |
| Đặt trước, pickup | UC-15→UC-19 | BR-32→BR-39 |
| Mua sắm, ngân sách | UC-25→UC-28 | BR-40→BR-44 |
| Báo cáo, thông báo | UC-22→UC-24 | — |

---

## 18. Học từ Edenbox — và khác đi ở đâu

**Học**: định danh bằng mã (SĐT/QR) thay vì giấy tờ; mỗi ngăn/ô có mã riêng và trạng thái riêng; thông báo ở **mọi** bước chuyển trạng thái; phí tính theo thời gian lưu; nhân viên soạn đồ từ tủ và trả lại — chính là mô hình pickup order.

**Khác có chủ đích**:
1. Không có khoá vật lý → **bắt buộc hậu kiểm** khi trả (Edenbox không cần vì tủ đóng kín).
2. Hiển thị phạt **trước** khi xác nhận, có bảng tính rõ ràng (Edenbox bị phàn nàn vì phí sai/không hiện).
3. Cho **nhập mã tay** song song quét mã (QR của Edenbox quét kém).
4. Cho **mượn cả giỏ trong một lượt** (Edenbox phải mở từng ngăn, phải quét lại).
5. Không dùng ví/thanh toán online — giảm phạm vi, phù hợp đồ án.

---

## 19. Thuật ngữ

| Thuật ngữ | Nghĩa trong tài liệu |
|---|---|
| Đầu sách (`DocumentItem`) | Thông tin chung của một tựa sách/tạp chí/ebook/báo cáo |
| Bản sao (`DocumentCopy`) | Một quyển vật lý cụ thể, có barcode riêng |
| Vị trí (`Slot`) | Ô cụ thể trên kệ chứa bản sao |
| `LoanPolicy` | Chính sách thời hạn mượn gắn với đầu sách |
| Pickup order | Đơn đặt nhận sách tại quầy (khác đặt trước) |
| Hậu kiểm | Thủ thư kiểm tra tình trạng sách sau khi độc giả trả |
| Giỏ sách | Tập bản sao mượn trong cùng một lượt |
