# Phân công module & class — Đồ án Quản lý thư viện

Nhóm 5 thành viên · Môn Phương pháp lập trình hướng đối tượng

> **Cập nhật 24/11/2026:** bảng dưới là bản gốc hướng desktop (`MainFrame`, tối đa 5 bản/đơn, phạt 50% giá). Hướng đã chốt là **web JSP/Servlet + bỏ pickup**. Nguồn đúng là `QuanLyThuVien/README.md` mục 1 và `QuanLyThuVien/docs/phan-tich-nghiep-vu-v4.md` (v4.1). Bảng giữ nguyên để nhớ phân công TV1–TV5, không dùng để tra luật nghiệp vụ.

## Bảng phân công

| TV | Vai trò | Class chính | Pattern sở hữu | Liên kết chính |
|----|---------|-------------|----------------|----------------|
| **1** | Tài liệu & tra cứu | `DocumentItem` (abstract) → `Book`, `Magazine`, `EBook`, `ResearchReport`; `Category`; `DocumentFactory`; `CatalogService`; `SearchService` | Factory (tạo đúng loại tài liệu) | Được TV2 gọi để kiểm tra/trừ số lượng còn; được TV4 gọi để cộng số lượng khi nhập hàng |
| **2** | Mượn & trả | `Loan`, `LoanStatus`, `Reservation`, `FineRecord`, `FineStrategy` (+ `BookFineStrategy`, `EBookFineStrategy`...); `LoanService` | Strategy (tính phạt theo loại tài liệu) + State (trạng thái phiếu mượn) | Gọi TV1 (còn sách không, trừ/tăng tồn), gọi TV3 (còn quyền mượn không) |
| **3** | Độc giả & người dùng | `Person` (abstract) → `Reader`, `Librarian`, `Admin`; `BorrowPolicy` (+ `StudentPolicy`, `LecturerPolicy`, `StaffPolicy`); `ReaderService` | Strategy (hạn mức mượn theo loại độc giả) | Được TV2 gọi mỗi lần tạo phiếu mượn mới |
| **4** | Mua sắm & nhà cung cấp | `Supplier`, `PurchaseOrder`, `PurchaseOrderItem`, `GoodsReceipt`, `Budget`; `ProcurementService` | State (vòng đời đơn đặt: DRAFT → SUBMITTED → APPROVED → RECEIVED) | Khi hàng về, `GoodsReceipt` gọi `CatalogService` của TV1 để tăng số lượng tồn |
| **5** | Hạ tầng chung & báo cáo | `DatabaseConnection`; `LibraryObserver` (interface) + `NotificationCenter`; `ReportService`; `layout.jsp`/Dashboard (thay `MainFrame`) | Singleton (kết nối CSDL) + Observer (thông báo) | Cả 4 nhóm trên đều gọi `DatabaseConnection`; `ReportService` đọc dữ liệu tổng hợp từ TV1/TV2/TV3 |

## Ghi chú

TV = Thành viên. Đường liền (trong sơ đồ kèm theo) là gọi trực tiếp nghiệp vụ; đường đứt là dùng chung hạ tầng (Singleton/Observer của TV5).
