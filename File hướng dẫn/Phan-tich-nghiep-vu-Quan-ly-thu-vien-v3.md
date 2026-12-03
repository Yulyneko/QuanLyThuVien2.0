### **ĐỒ ÁN MÔN PHƯƠNG PHÁP LẬP TRÌNH HƯỚNG ĐỐI TƯỢNG** 

Khoa Công nghệ thông tin 

# **PHÂN TÍCH NGHIỆP VỤ** 

**Đề tài số 11: Quản lý thư viện**

> **BẢN CŨ — CHỈ LƯU TRỮ.** Đây là bản v3 (desktop, chỉ thủ thư). Bản dùng để nộp là `QuanLyThuVien/docs/phan-tich-nghiep-vu-v4.md` (nội dung 4.1, web JSP/Servlet).

## **1. Phát biểu bài toán**

Thư viện cần quản lý một kho tài liệu đa dạng gồm sách, tạp chí, tài liệu điện tử (ebook) và báo cáo nghiên cứu; phục vụ ba nhóm độc giả là sinh viên, giảng viên và nhân viên; đồng thời kiểm soát việc mượn, trả, đặt trước và thu phạt khi trả muộn. Thư viện còn phải mua bổ sung tài liệu từ các nhà cung cấp trong giới hạn ngân sách và cần số liệu thống kê để ra quyết định. 

Phần mềm Quản lý thư viện được xây dựng để tự động hóa các nghiệp vụ trên theo mô tả của đề tài số 11 trong đề bài môn học: quản lý đầu sách, quản lý mượn/trả, quản lý độc giả, tìm kiếm và phân loại, thống kê và báo cáo, quản lý mua sắm. Hệ thống được phân tích và thiết kế hướng đối tượng, cài đặt bằng Java trên NetBeans và lưu dữ liệu trong MySQL. 

## **2. Mục tiêu và phạm vi** 

#### **2.1. Mục tiêu** 

- Số hóa việc quản lý tài liệu và tồn kho: biết mỗi tài liệu có bao nhiêu bản và còn bao nhiêu bản. 

- Chuẩn hóa nghiệp vụ mượn trả: kiểm tra điều kiện, theo dõi hạn trả, tính phạt, đặt trước. 

- Quản lý độc giả và quyền mượn theo từng loại độc giả. 

- Hỗ trợ mua sắm có kiểm soát: đơn đặt mua, nhận hàng, ngân sách. 

- Cung cấp thông báo và báo cáo thống kê cho thủ thư và quản trị viên. 

#### **2.2. Phạm vi** 

**Trong phạm vi** gồm năm nhóm nghiệp vụ, tương ứng năm module của nhóm: (1) tài liệu và tra cứu; (2) mượn và trả; (3) độc giả và người dùng; (4) mua sắm và nhà cung cấp; (5) hạ tầng chung, thông báo và báo cáo. 

Phân tích nghiệp vụ – Quản lý thư viện – Trang 1 

## **3. Tác nhân** 

|**Tác nhân**|**Mô tả**|**Cơ sở**|
|---|---|---|
|Độc giả|Người mượn tài liệu. Có ba loại: sinh viên<br>(STUDENT), giảng viên (LECTURER), nhân<br>viên (STAFF). Loại độc giả quyết định hạn mức<br>mượn và số ngày mượn.|Bảng person, reader_detail|
|Thủ thư|Nhân viên thư viện, thực hiện các giao dịch<br>mượn, trả, thu phạt; tên người xử lý được ghi vào<br>phiếu mượn.|librarian_detail; loan.librarian_id|
|Quản trị viên|Người dùng có quyền quản trị (is_admin =<br>TRUE). Trong dữ liệu mẫu, quản trị viên cũng xử<br>lý được phiếu mượn.|librarian_detail; phiếu L004|
|Hệ thống thông báo|Thành phần nội bộ phát thông báo theo sự kiện<br>(Observer), không phải người dùng.|notification_log; bảng phân công<br>(module 5)|
|Nhà cung cấp|Đối tượng bên ngoài cung cấp tài liệu cho thư<br>viện, không thao tác trực tiếp trên hệ thống.|Bảng supplier|



## **4. Yêu cầu chức năng** 

Yêu cầu được nhóm theo năm module và đánh mã FR để tham chiếu trong biểu đồ Use case và báo cáo. 

|**Mã**|**Chức năng**|**Tác nhân chính**|
|---|---|---|
|FR-01|Thêm, sửa, xóa, xem tài liệu thuộc bốn loại: sách, tạp chí, ebook, báo cáo<br>nghiên cứu.|Thủ thư|
|FR-02|Quản lý thể loại phân cấp (kèm mã phân loại Dewey/Library of<br>Congress), tác giả, nhà xuất bản.|Thủ thư|
|FR-03|Tìm kiếm tài liệu theo tiêu đề, tác giả, thể loại, nhà xuất bản, loại tài liệu<br>và tình trạng còn bản (đề xuất).|Độc giả, Thủ thư|
|FR-04|Theo dõi số bản (tổng, còn lại) và trạng thái tài liệu (AVAILABLE,<br>UNAVAILABLE, DISCONTINUED).|Thủ thư|
|FR-05|Quản lý độc giả: thêm, sửa; khóa hoặc mở thẻ.|Thủ thư, Quản trị viên|
|FR-06|Quản lý người dùng hệ thống (thủ thư, quản trị viên).|Quản trị viên|
|FR-07|Kiểm tra quyền mượn của độc giả: thẻ còn hiệu lực, chưa đạt hạn mức<br>theo loại độc giả.|Hệ thống|
|FR-08|Lập phiếu mượn: kiểm tra điều kiện, xác định hạn trả, giảm số bản còn.|Thủ thư|
|FR-09|Ghi nhận trả: cập nhật phiếu, tăng số bản còn, tính phạt nếu trả muộn.|Thủ thư|
|FR-10|Gia hạn phiếu mượn và ghi nhận số lần gia hạn.|Thủ thư|
|FR-11|Đặt trước tài liệu và theo dõi trạng thái đặt trước.|Độc giả, Thủ thư|
|FR-12|Tính phạt cho phiếu quá hạn; ghi nhận thanh toán phạt.|Thủ thư|
|FR-13|Theo dõi phiếu quá hạn; ghi nhận phiếu mất sách.|Thủ thư|



Phân tích nghiệp vụ – Quản lý thư viện – Trang 2 

|**Mã**|**Chức năng**|**Tác nhân chính**|
|---|---|---|
|FR-14|Quản lý nhà cung cấp.|Thủ thư, Quản trị viên (đề<br>xuất)|
|FR-15|Lập đơn đặt mua và quản lý vòng đời đơn: nháp, gửi, duyệt, đã nhận, hủy.|Thủ thư lập và gửi; Quản trị<br>viên duyệt (đề xuất)|
|FR-16|Nhận hàng và cập nhật số bản tồn của tài liệu qua dịch vụ danh mục của<br>module 1.|Thủ thư, Quản trị viên (đề<br>xuất)|
|FR-17|Quản lý ngân sách theo năm: tổng ngân sách và số đã chi.|Quản trị viên (đề xuất)|
|FR-18|Phát và ghi nhận thông báo: tài liệu đặt trước đã có, phiếu quá hạn, tài liệu<br>sắp hết.|Hệ thống thông báo|
|FR-19|Thống kê và báo cáo: tài liệu mượn nhiều nhất, độc giả tích cực, danh<br>sách quá hạn.|Thủ thư, Quản trị viên|
|FR-20|Giao diện chính (menu, Dashboard) để mở các màn hình của từng<br>module.|Mọi người dùng|
|FR-21|Đăng nhập và phân quyền theo vai trò (độc giả, thủ thư, quản trị viên) (đề<br>xuất).|Thủ thư, Quản trị viên|



## **5. Thực thể nghiệp vụ** 

Các thực thể dưới đây tương ứng với các lớp miền (domain) và bảng dữ liệu của nhóm. 

|**Thực thể**|**Bảng**|**Thuộc tính chính**|
|---|---|---|
|Tài liệu<br>(DocumentItem)|document_item + bảng<br>chi tiết|Mã, loại (BOOK, MAGAZINE, EBOOK,<br>RESEARCH_REPORT), tiêu đề, thể loại, nhà xuất bản, năm,<br>tổng số bản, số bản còn, trạng thái.|
|Sách, Tạp chí,<br>Ebook, Báo cáo<br>nghiên cứu|book_detail,<br>magazine_detail,<br>ebook_detail,<br>research_report_detail|Thuộc tính riêng: ISBN, lần tái bản, số trang; số phát hành,<br>tần suất; định dạng, dung lượng, liên kết tải; đơn vị, lĩnh vực.|
|Thể loại|category|Mã, tên, mã phân loại, thể loại cha (phân cấp), mô tả.|
|Tác giả, Nhà xuất<br>bản|author, publisher,<br>document_author|Một tài liệu có nhiều tác giả; một tác giả có nhiều tài liệu.|
|Con người (Person)|person + bảng chi tiết|Mã, loại (READER, LIBRARIAN, ADMIN), họ tên, điện<br>thoại, email (duy nhất), địa chỉ.|
|Độc giả (Reader)|reader_detail|Loại độc giả, ngày đăng ký, hiệu lực thẻ, số cuốn tối đa, số<br>ngày mượn.|
|Thủ thư, Quản trị<br>viên|librarian_detail|Mã nhân viên, chức vụ, cờ quản trị.|
|Phiếu mượn (Loan)|loan|Độc giả, tài liệu, người xử lý, ngày mượn, hạn trả, ngày trả,<br>số lần gia hạn, trạng thái. Mỗi phiếu gắn với một tài liệu.|
|Đặt trước<br>(Reservation)|reservation|Độc giả, tài liệu, ngày đặt, trạng thái.|



Phân tích nghiệp vụ – Quản lý thư viện – Trang 3 

|**Thực thể**|**Bảng**|**Thuộc tính chính**|
|---|---|---|
|Khoản phạt<br>(FineRecord)|fine_record|Phiếu mượn, số tiền, lý do, đã thanh toán, ngày thanh toán.|
|Nhà cung cấp|supplier|Tên, liên hệ, địa chỉ, email.|
|Đơn đặt mua và<br>dòng đơn|purchase_order,<br>purchase_order_item|Nhà cung cấp, ngày đặt, trạng thái, tổng tiền; dòng đơn gồm<br>tiêu đề tài liệu, số lượng, đơn giá.|
|Ngân sách|budget|Năm tài chính, tổng ngân sách, số đã chi.|
|Nhật ký thông báo|notification_log|Loại sự kiện, người nhận, nội dung, thời điểm.|



## **6. Quy tắc nghiệp vụ** 

|**Mã**|**Quy tắc**|
|---|---|
|BR-01|Mỗi tài liệu thuộc đúng một trong bốn loại; thuộc tính riêng của loại được lưu ở bảng chi tiết tương<br>ứng.|
|BR-02|Số bản còn không được vượt quá tổng số bản.|
|BR-03|Lập phiếu mượn thì số bản còn giảm 1; ghi nhận trả thì tăng 1.|
|BR-04|Hạn mức theo loại độc giả: sinh viên tối đa 3 cuốn, mượn 14 ngày; giảng viên tối đa 10 cuốn, 30<br>ngày; nhân viên tối đa 5 cuốn, 21 ngày.|
|BR-05|Hạn trả bằng ngày mượn cộng số ngày mượn của loại độc giả. Dữ liệu mẫu nhất quán với quy tắc này<br>ở cả 7 phiếu.|
|BR-06|Từ chối cho mượn khi tài liệu hết bản (số bản còn bằng 0).|
|BR-07|Từ chối cho mượn khi độc giả đã đạt hạn mức. Các phiếu chưa trả (đang mượn và quá hạn) được tính<br>vào hạn mức.|
|BR-08|Từ chối cho mượn khi thẻ độc giả bị khóa.|
|BR-09|Phiếu chưa có ngày trả mà đã quá hạn trả thì chuyển trạng thái quá hạn. Việc xác định quá hạn tính<br>theo ngày hiện tại của hệ thống; hệ thống cập nhật trạng thái này khi khởi động và mỗi lần mở màn<br>hình quản lý phiếu (đề xuất).|
|BR-10|Phiếu trả sau hạn trả có khoản phạt gắn với phiếu, tính theo số ngày trễ; khoản phạt được tạo khi ghi<br>nhận trả (mục 8.2). Với phiếu chưa trả, số tiền chỉ là tạm tính đến ngày hiện tại. Đơn giá đề xuất:<br>2.000 đồng mỗi ngày trễ cho mọi tài liệu có phiếu; tổng phạt không vượt giá tài liệu (dữ liệu mẫu: 22<br>ngày là 44.000 đồng, 13 ngày là 26.000 đồng).|
|BR-11|Khoản phạt có trạng thái đã thanh toán hoặc chưa, kèm ngày thanh toán.|
|BR-12|Phiếu mượn ghi số lần gia hạn. Mỗi phiếu gia hạn tối đa 2 lần; mỗi lần cộng thêm số ngày mượn của<br>loại độc giả vào hạn trả. Không gia hạn phiếu đã quá hạn hoặc tài liệu đang có đặt trước chờ (đề xuất).|
|BR-13|Đặt trước có bốn trạng thái: đang chờ, đã đáp ứng, đã hủy, hết hạn. Khi tài liệu có sẵn, độc giả được<br>giữ chỗ 3 ngày kể từ lúc thông báo; quá hạn giữ chỗ thì chuyển hết hạn và lượt chuyển cho người kế<br>tiếp (đề xuất).|
|BR-14|Phiếu có thể ở trạng thái mất sách (LOST). Khi mất sách, số bản còn không tăng và tổng số bản giảm<br>1; độc giả đền theo giá tài liệu; phiếu mất không tính vào hạn mức nhưng độc giả chưa đền thì không<br>được mượn thêm (đề xuất).|
|BR-15|Đơn đặt mua đi qua các trạng thái: nháp, đã gửi, đã duyệt, đã nhận; có thể bị hủy.|



Phân tích nghiệp vụ – Quản lý thư viện – Trang 4 

|**Mã**|**Quy tắc**|
|---|---|
|BR-16|Tổng tiền đơn bằng tổng của số lượng nhân đơn giá các dòng. Ví dụ đơn PO001: 5 × 250.000 + 10 ×<br>85.000 = 2.100.000 đồng.|
|BR-17|Ngân sách năm lưu tổng ngân sách và số đã chi. Trong dữ liệu mẫu, số đã chi 2.100.000 đồng bằng<br>tổng đơn đã duyệt PO001.|
|BR-18|Khi hàng về, số bản tồn của tài liệu được tăng thông qua dịch vụ danh mục của module 1. Mỗi dòng<br>đơn gắn với một tài liệu: nếu tài liệu đã có thì tăng tổng số bản và số bản còn, nếu chưa có thì tạo tài<br>liệu mới.|
|BR-19|Các sự kiện được thông báo gồm phiếu quá hạn, tài liệu sắp hết và tài liệu đặt trước đã có; mọi thông<br>báo được ghi vào nhật ký.|
|BR-20|Email người dùng và ISBN sách là duy nhất; hạn trả không sớm hơn ngày mượn; họ tên và tiêu đề là<br>bắt buộc.|
|BR-21|Chỉ tài liệu ở trạng thái AVAILABLE mới được lập phiếu mượn. Ebook không giới hạn số bản và<br>không lập phiếu mượn|
|BR-22|Từ chối cho mượn khi độc giả còn khoản phạt chưa thanh toán hoặc đang có phiếu quá hạn|
|BR-23|Một độc giả không mượn đồng thời hai phiếu chưa trả cho cùng một tài liệu.|
|BR-24|Chỉ được đặt trước khi số bản còn bằng 0 và độc giả không đang mượn chính tài liệu đó; mỗi độc giả<br>tối đa 3 đặt trước đang chờ; hàng chờ theo thứ tự ngày đặt .|
|BR-25|Tài liệu sắp hết khi số bản còn từ 1 trở xuống .|
|BR-26|Chỉ duyệt đơn đặt mua khi số đã chi cộng tổng tiền đơn không vượt tổng ngân sách năm; hủy đơn đã<br>duyệt thì hoàn lại số đã chi. Quản trị viên là người duyệt .|
|BR-27|Thẻ độc giả còn hiệu lực khi cờ hoạt động bằng TRUE; thẻ không có ngày hết hạn .|
|BR-28|Tài liệu đã có phiếu mượn thì không xóa; chuyển sang DISCONTINUED .|
|BR-29|Người dùng hệ thống đăng nhập bằng tên đăng nhập và mật khẩu lưu dưới dạng băm; chức năng hiển<br>thị theo vai trò.|



## **7. Vòng đời trạng thái** 

|**Đối tượng**|**Trạng thái**|**Ý nghĩa**|
|---|---|---|
|Phiếu mượn|BORROWED|Đang mượn, chưa đến hạn hoặc chưa bị đánh dấu quá<br>hạn.|
||OVERDUE|Đã quá hạn trả mà chưa trả.|
||RETURNED|Đã trả; có ngày trả.|
||LOST|Báo mất sách.|
|Đặt trước|PENDING|Đang chờ tài liệu.|
||FULFILLED|Đã đáp ứng.|
||CANCELLED|Đã hủy.|
||EXPIRED|Hết hạn.|
|Đơn đặt mua|DRAFT|Nháp, đang soạn.|



Phân tích nghiệp vụ – Quản lý thư viện – Trang 5 

|**Đối tượng**|**Trạng thái**|**Ý nghĩa**|
|---|---|---|
||SUBMITTED|Đã gửi để duyệt.|
||APPROVED|Đã duyệt.|
||RECEIVED|Đã nhận hàng.|
||CANCELLED|Đã hủy.|
|Tài liệu|AVAILABLE,<br>UNAVAILABLE,<br>DISCONTINUED|Sẵn sàng, tạm không phục vụ, ngừng phục vụ.|



_Thứ tự chuyển trạng thái của đơn đặt mua (nháp, đã gửi, đã duyệt, đã nhận) lấy từ bảng phân công. Hướng chuyển hiển nhiên là: lập phiếu thành BORROWED; ghi nhận trả thành RETURNED; quá hạn thành OVERDUE; báo mất thành LOST; đặt trước bắt đầu ở PENDING rồi sang một trong ba trạng thái còn lại._ 

## **8. Luồng nghiệp vụ chính** 

#### **8.1. Lập phiếu mượn** 

1. Thủ thư chọn độc giả và tài liệu cần mượn. 

2. Hệ thống kiểm tra thẻ độc giả còn hiệu lực (module 3). 

3. Hệ thống kiểm tra số phiếu chưa trả của độc giả nhỏ hơn hạn mức (module 3). 

4. Hệ thống kiểm tra tài liệu còn bản (module 1). 

5. Hệ thống tạo phiếu: ngày mượn là ngày hiện tại, hạn trả theo số ngày mượn của loại độc giả, trạng thái BORROWED, ghi người xử lý. 

6. Hệ thống giảm số bản còn của tài liệu đi 1. 

**Luồng thay thế:** nếu thẻ bị khóa, độc giả đạt hạn mức hoặc tài liệu hết bản thì hệ thống từ chối và báo rõ lý do; không tạo phiếu và không đổi số bản. 

#### **8.2. Ghi nhận trả** 

1. Thủ thư chọn phiếu mượn cần trả. 

2. Hệ thống ghi ngày trả và chuyển phiếu sang RETURNED. 

3. Hệ thống tăng số bản còn của tài liệu lên 1. 

4. Nếu ngày trả sau hạn trả, hệ thống tính phạt theo số ngày trễ và tạo khoản phạt gắn với phiếu. 

5. Nếu có đặt trước đang chờ cho tài liệu này, hệ thống phát sự kiện thông báo cho độc giả đặt trước. 

#### **8.3. Gia hạn** 

1. Thủ thư chọn phiếu chưa trả cần gia hạn. 

2. Hệ thống kiểm tra điều kiện gia hạn (chưa chốt: giới hạn số lần, trường hợp có người đặt trước). 

Phân tích nghiệp vụ – Quản lý thư viện – Trang 6 

3. Hệ thống tăng số lần gia hạn và cập nhật hạn trả mới. 

#### **8.4. Đặt trước** 

1. Độc giả hoặc thủ thư chọn tài liệu cần đặt trước. 

2. Hệ thống tạo bản ghi đặt trước ở trạng thái PENDING. 

3. Khi tài liệu có sẵn, hệ thống thông báo cho độc giả; bản ghi chuyển sang FULFILLED khi độc giả mượn được. 

4. Bản ghi chuyển sang CANCELLED nếu hủy, hoặc EXPIRED nếu quá thời hạn giữ chỗ (chưa chốt thời hạn). 

#### **8.5. Mua sắm và nhập kho** 

1. Người phụ trách lập đơn đặt mua ở trạng thái DRAFT, thêm các dòng đơn (tiêu đề, số lượng, đơn giá). 

2. Gửi đơn (SUBMITTED), sau đó duyệt đơn (APPROVED); số đã chi của ngân sách năm được cập nhật theo tổng tiền đơn. 

3. Khi hàng về, ghi nhận nhận hàng; module 4 gọi dịch vụ danh mục của module 1 để tăng số bản tồn. 

4. Đơn chuyển sang RECEIVED. Đơn có thể bị hủy (CANCELLED) trước khi nhận. 

#### **8.6. Thông báo và báo cáo** 

1. Các module phát sự kiện khi có thay đổi đáng chú ý (phiếu quá hạn, tài liệu sắp hết, tài liệu đặt trước đã có). 

2. Trung tâm thông báo gửi tin đến những bên đã đăng ký và ghi vào nhật ký thông báo. Kênh hiển thị tin đến độc giả sẽ chốt khi thiết kế giao diện. 

3. Dịch vụ báo cáo đọc dữ liệu từ phiếu mượn, tài liệu và người dùng để lập báo cáo: tài liệu mượn nhiều nhất, độc giả tích cực, danh sách quá hạn. 

## **9. Danh sách Use case** 

|**Mã**|**Use case**|**Tác nhân**|
|---|---|---|
|UC-01|Quản lý tài liệu (thêm, sửa, xóa, xem)|Thủ thư|
|UC-02|Quản lý thể loại, tác giả, nhà xuất bản|Thủ thư|
|UC-03|Tìm kiếm tài liệu|Độc giả, Thủ thư|
|UC-04|Quản lý độc giả|Thủ thư, Quản trị viên|
|UC-05|Khóa hoặc mở khóa thẻ độc giả|Thủ thư, Quản trị viên|
|UC-06|Quản lý người dùng hệ thống|Quản trị viên|
|UC-07|Lập phiếu mượn|Thủ thư|
|UC-08|Ghi nhận trả|Thủ thư|
|UC-09|Gia hạn phiếu mượn|Thủ thư|



Phân tích nghiệp vụ – Quản lý thư viện – Trang 7 

|**Mã**|**Use case**|**Tác nhân**|
|---|---|---|
|UC-10|Đặt trước tài liệu|Độc giả, Thủ thư|
|UC-11|Thu phạt|Thủ thư|
|UC-12|Xử lý phiếu quá hạn và mất sách|Thủ thư|
|UC-13|Quản lý nhà cung cấp|Thủ thư, Quản trị viên (đề xuất)|
|UC-14|Lập, gửi, duyệt và hủy đơn đặt mua|Thủ thư (lập, gửi); Quản trị viên (duyệt) (đề xuất)|
|UC-15|Nhận hàng và nhập kho|Thủ thư, Quản trị viên (đề xuất)|
|UC-16|Quản lý ngân sách|Quản trị viên (đề xuất)|
|UC-17|Nhận thông báo|Độc giả, Thủ thư|
|UC-18|Xem báo cáo thống kê|Thủ thư, Quản trị viên|
|UC-19|Đăng nhập và phân quyền (đề xuất)|Thủ thư, Quản trị viên|



#### **Quan hệ giữa các use case:** 

UC-07 bao hàm (include) việc kiểm tra quyền mượn và kiểm tra tồn kho (mục 8.1). 

UC-08 được mở rộng (extend) bởi việc tính phạt, chỉ xảy ra khi trả sau hạn (mục 8.2), và bởi việc phát thông báo khi có đặt trước (UC-17). 

UC-15 bao hàm việc cập nhật số bản tồn của tài liệu (BR-18). 

Độc giả là tác nhân nghiệp vụ. Tại quầy, thủ thư có thể thao tác thay độc giả (ví dụ đặt trước); cách độc giả tự tra cứu sẽ được làm rõ khi thiết kế giao diện. 

Truy vết: FR-04 thuộc UC-01; FR-07 là bước bao hàm của UC-07; FR-20 là giao diện chính, không có use case riêng. 

## **10. Yêu cầu phi chức năng và ràng buộc kỹ thuật** 

- **Công nghệ:** Java trên NetBeans; cơ sở dữ liệu MySQL 8.0.16 trở lên hoặc MariaDB 10.2 trở lên để ràng buộc CHECK có hiệu lực; bộ ký tự utf8mb4; cổng dùng chung của nhóm là 3307. 

- **Kết nối dùng chung:** toàn chương trình dùng một kết nối cơ sở dữ liệu (Singleton); các module không tự mở kết nối và không đóng kết nối dùng chung. 

- **Kiểm tra dữ liệu và ngoại lệ:** theo yêu cầu bắt buộc của đề bài, dữ liệu đầu vào phải được kiểm tra hợp lệ và lỗi phải được xử lý bằng ngoại lệ, thông báo thân thiện cho người dùng. 

- **Mẫu thiết kế:** Factory, Strategy, State, Singleton, Observer theo bảng phân công; đề bài cộng điểm cho việc dùng các mẫu thiết kế chuẩn. 

- **Hiệu năng truy vấn:** lược đồ có chỉ mục cho các truy vấn thường dùng: phiếu mượn theo độc giả, tài liệu và trạng thái; tài liệu theo thể loại và tiêu đề; đặt trước theo trạng thái. 

Phân tích nghiệp vụ – Quản lý thư viện – Trang 8 

- **Kiến trúc:** tách lớp giao diện, nghiệp vụ và truy cập dữ liệu (DAO); giao diện bằng Java Swing (đề xuất). 

- **Giao dịch và toàn vẹn:** lập phiếu mượn và trả là một giao dịch cơ sở dữ liệu; số bản không âm; kiểm tra điều kiện ở tầng nghiệp vụ trước, ràng buộc cơ sở dữ liệu là lớp bảo vệ thứ hai (đề xuất). 

- **Bảo mật:** mật khẩu lưu dạng băm, không ghi mật khẩu hay thông tin kết nối trong mã nguồn đưa lên kho chung (đề xuất). 

- **Kiểm thử:** mỗi quy tắc BR có ít nhất một ca kiểm thử chạy trên bộ dữ liệu mẫu; chức năng hoàn thành khi qua ca kiểm thử và không còn lỗi ngoại lệ chưa xử lý (đề xuất). 

- **Sản phẩm nộp:** mã nguồn, bộ dữ liệu kiểm thử (chính là dữ liệu mẫu) và báo cáo; chương trình tuân theo chỉ dẫn về phong cách lập trình. 

## **11. Nội dung đề xuất chờ nhóm duyệt** 

Các mục ghi (đề xuất) ở trên do người soạn đề xuất để lấp chỗ chưa chốt. Nhóm cần duyệt hoặc đổi giá trị trước khi dùng làm cơ sở cho biểu đồ và mã nguồn: 

- **Gia hạn:** tối đa 2 lần, mỗi lần cộng số ngày mượn của loại độc giả (BR-12). 

- **Giữ chỗ:** 3 ngày kể từ lúc thông báo (BR-13). 

- **Mất sách:** giảm tổng số bản, đền theo giá tài liệu; cần thêm thuộc tính giá cho tài liệu (BR-14). 

- **Người duyệt đơn mua:** quản trị viên; thủ thư lập và gửi (FR-15, UC-14). 

- **Chặn mượn khi nợ phạt hoặc quá hạn:** BR-22. 

- **Đăng nhập và phân quyền:** FR-21, UC-19, BR-29; cần thêm tên đăng nhập và mật khẩu băm vào bảng người dùng. 

- **Thay đổi lược đồ kèm theo:** giá tài liệu, mã tài liệu trong dòng đơn mua, ràng buộc số bản không âm. 

Phân tích nghiệp vụ – Quản lý thư viện – Trang 9 

