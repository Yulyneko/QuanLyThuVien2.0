-- =====================================================================
-- DU LIEU MAU v4 - DO AN QUAN LY THU VIEN
-- Chay SAU schema.sql. Moc thoi gian quy uoc: 2026-11-22.
--
-- Tai khoan chi de test: reader1..reader5 (doc gia), librarian1, admin
-- Mat khau chung: 123456 (PBKDF2-SHA256, 210000 vong, salt rieng)
-- Hash dung dinh dang: pbkdf2_sha256$<iterations>$<saltB64>$<hashB64>
-- =====================================================================

USE thuvien;

-- ---------- TV1: The loai, tac gia, nha xuat ban ----------
INSERT INTO category (id, name, classification_code, parent_id, description) VALUES
('CAT001', 'Cong nghe thong tin', '004', NULL, 'Sach ve may tinh, cong nghe noi chung'),
('CAT002', 'Van hoc Viet Nam', '895.9', NULL, 'Van hoc trong nuoc'),
('CAT003', 'Khoa hoc tu nhien', '500', NULL, NULL),
('CAT004', 'Lap trinh', '005.1', 'CAT001', 'The loai con cua Cong nghe thong tin'),
('CAT005', 'Tieu thuyet', '813', 'CAT002', 'The loai con cua Van hoc Viet Nam'),
('CAT006', 'Kinh te', '330', NULL, 'Kinh te hoc, quan tri'),
('CAT007', 'Lich su - Nhan hoc', '900', NULL, NULL);

INSERT INTO author (id, full_name, birth_year, nationality, biography) VALUES
('AU001', 'Nguyen Nhat Anh', 1955, 'Viet Nam', 'Nha van noi tieng voi cac tac pham danh cho tuoi moi lon'),
('AU002', 'Robert C. Martin', 1952, 'My', 'Tac gia nhieu sach ve ky thuat lap trinh'),
('AU003', 'To Hoai', 1920, 'Viet Nam', 'Nha van, tac gia De Men phieu luu ky'),
('AU004', 'Joshua Bloch', 1961, 'My', 'Ky su phan mem, tac gia Effective Java'),
('AU005', 'Yuval Noah Harari', 1976, 'Israel', 'Su gia, tac gia Sapiens'),
('AU006', 'Martin Fowler', 1963, 'Anh', 'Chuyen gia kien truc phan mem'),
('AU007', 'Vu Trong Phung', 1912, 'Viet Nam', 'Nha van hien thuc phe phan'),
('AU008', 'Pham Huu Khang', 1960, 'Viet Nam', 'Tac gia nhieu giao trinh lap trinh Java'),
('AU009', 'Andrew Hunt', 1964, 'My', 'Dong tac gia The Pragmatic Programmer'),
('AU010', 'David Thomas', 1956, 'My', 'Dong tac gia The Pragmatic Programmer');

INSERT INTO publisher (id, name, address, phone, email) VALUES
('PUB001', 'NXB Tre', '161B Ly Chinh Thang, Q.3, TP.HCM', '02839316289', 'lienhe@nxbtre.com.vn'),
('PUB002', 'NXB Kim Dong', '55 Quang Trung, Hai Ba Trung, Ha Noi', '02439434730', 'lienhe@nxbkimdong.com.vn'),
('PUB003', 'OReilly Media', '1005 Gravenstein Hwy North, CA', NULL, 'contact@oreilly.com'),
('PUB004', 'NXB Giao duc Viet Nam', '81 Tran Hung Dao, Ha Noi', '02439422442', NULL),
('PUB005', 'NXB The gioi', '46 Tran Hung Dao, Ha Noi', '02438253841', 'info@thegioipublishers.vn');

-- ---------- TV1: Chinh sach muon, khu, ke, o ----------
INSERT INTO loan_policy (id, name, loan_days, max_renewals) VALUES
('SEMESTER', 'Giao trinh / hoc lieu bat buoc', 120, 2),
('RESEARCH', 'Sach chuyen khao, bao cao nghien cuu', 180, 2),
('SHORT',    'Sach giai tri, tap chi, truyen', 14, 1);

INSERT INTO zone (id, name, loan_policy_id, is_hold_area, description) VALUES
('Z0', 'Quay giu sach', NULL, TRUE, 'Sach giu cho nguoi dat truoc, quet QR tai quay'),
('Z1', 'Khu Giao trinh', 'SEMESTER', FALSE, 'Hoc lieu bat buoc, muon ca ky'),
('Z2', 'Khu Nghien cuu', 'RESEARCH', FALSE, 'Sach chuyen khao, bao cao nghien cuu'),
('Z3', 'Khu Ngan han', 'SHORT', FALSE, 'Sach giai tri, tap chi, truyen');

INSERT INTO shelf (id, zone_id, code, name, category_id) VALUES
('Z0-K00', 'Z0', 'K00', 'Quay giu sach', NULL),
('Z1-K01', 'Z1', 'K01', 'CNTT - Lap trinh', 'CAT004'),
('Z1-K02', 'Z1', 'K02', 'Kinh te', 'CAT006'),
('Z2-K01', 'Z2', 'K01', 'Khoa hoc tu nhien', 'CAT003'),
('Z2-K02', 'Z2', 'K02', 'Lich su - Nhan hoc', 'CAT007'),
('Z3-K01', 'Z3', 'K01', 'Tap chi', 'CAT001'),
('Z3-K02', 'Z3', 'K02', 'Van hoc - Tieu thuyet', 'CAT005');

INSERT INTO slot (id, shelf_id, row_code, code, capacity) VALUES
('Z0-K00-D00-O01', 'Z0-K00', 'D00', 'O01', 100),
('Z1-K01-D01-O01', 'Z1-K01', 'D01', 'O01', 40),
('Z1-K01-D01-O02', 'Z1-K01', 'D01', 'O02', 40),
('Z1-K01-D01-O03', 'Z1-K01', 'D01', 'O03', 40),
('Z1-K01-D02-O01', 'Z1-K01', 'D02', 'O01', 40),
('Z1-K01-D02-O02', 'Z1-K01', 'D02', 'O02', 40),
('Z1-K01-D03-O01', 'Z1-K01', 'D03', 'O01', 40),
('Z1-K01-D03-O02', 'Z1-K01', 'D03', 'O02', 40),
('Z1-K01-D03-O03', 'Z1-K01', 'D03', 'O03', 40),
('Z1-K01-D03-O04', 'Z1-K01', 'D03', 'O04', 40),
('Z1-K02-D01-O01', 'Z1-K02', 'D01', 'O01', 40),
('Z2-K01-D01-O01', 'Z2-K01', 'D01', 'O01', 30),
('Z2-K01-D01-O02', 'Z2-K01', 'D01', 'O02', 30),
('Z2-K02-D01-O01', 'Z2-K02', 'D01', 'O01', 30),
('Z3-K01-D01-O01', 'Z3-K01', 'D01', 'O01', 50),
('Z3-K01-D01-O02', 'Z3-K01', 'D01', 'O02', 50),
('Z3-K01-D01-O03', 'Z3-K01', 'D01', 'O03', 50),
('Z3-K02-D01-O01', 'Z3-K02', 'D01', 'O01', 50),
('Z3-K02-D01-O02', 'Z3-K02', 'D01', 'O02', 50),
('Z3-K02-D01-O03', 'Z3-K02', 'D01', 'O03', 50),
('Z3-K02-D01-O04', 'Z3-K02', 'D01', 'O04', 50),
('Z3-K02-D01-O05', 'Z3-K02', 'D01', 'O05', 50),
('Z3-K02-D01-O06', 'Z3-K02', 'D01', 'O06', 50),
('Z3-K02-D02-O01', 'Z3-K02', 'D02', 'O01', 50),
('Z3-K02-D02-O02', 'Z3-K02', 'D02', 'O02', 50),
('Z3-K02-D02-O03', 'Z3-K02', 'D02', 'O03', 50),
('Z3-K02-D02-O04', 'Z3-K02', 'D02', 'O04', 50),
('Z3-K02-D02-O05', 'Z3-K02', 'D02', 'O05', 50);

-- ---------- TV1: Tai lieu ----------
INSERT INTO document_item (id, doc_type, title, category_id, publisher_id, publish_year, price, loan_policy_id, status, description) VALUES
('DOC001', 'BOOK', 'Clean Code', 'CAT004', 'PUB003', 2008, 450000, 'SEMESTER', 'AVAILABLE', 'Ky thuat viet code sach, de doc'),
('DOC002', 'BOOK', 'Mat biec', 'CAT005', 'PUB001', 1990, 120000, 'SHORT', 'AVAILABLE', 'Tieu thuyet noi tieng cua Nguyen Nhat Anh'),
('DOC003', 'BOOK', 'De Men phieu luu ky', 'CAT005', 'PUB002', 1941, 85000, 'SHORT', 'AVAILABLE', 'Tac pham thieu nhi kinh dien'),
('DOC004', 'BOOK', 'Effective Java', 'CAT004', 'PUB003', 2018, 520000, 'SEMESTER', 'AVAILABLE', 'Best practice cho Java hien dai'),
('DOC005', 'MAGAZINE', 'Tap chi Tin hoc va Doi song', 'CAT001', NULL, 2026, 35000, 'SHORT', 'AVAILABLE', 'So thang 11/2026'),
('DOC006', 'EBOOK', 'Design Patterns (ban dien tu)', 'CAT004', NULL, 1994, 300000, 'RESEARCH', 'AVAILABLE', 'Ebook doc tren web, khong muon/khong phat'),
('DOC007', 'RESEARCH_REPORT', 'Nghien cuu ung dung AI trong giao duc', 'CAT003', NULL, 2025, 150000, 'RESEARCH', 'AVAILABLE', 'Bao cao nghien cuu cap truong'),
('DOC008', 'BOOK', 'The Pragmatic Programmer', 'CAT004', 'PUB003', 2019, 480000, 'SEMESTER', 'AVAILABLE', 'Sach kinh dien ve nghe lap trinh'),
('DOC009', 'BOOK', 'Giao trinh Lap trinh Java', 'CAT004', 'PUB004', 2024, 180000, 'SEMESTER', 'AVAILABLE', 'Giao trinh cho sinh vien CNTT'),
('DOC010', 'BOOK', 'Sapiens: Luoc su loai nguoi', 'CAT007', 'PUB005', 2015, 320000, 'RESEARCH', 'AVAILABLE', 'Lich su nhan loai'),
('DOC011', 'MAGAZINE', 'Tap chi Cong nghe (so cu)', 'CAT001', NULL, 2015, 20000, 'SHORT', 'DISCONTINUED', 'Ngung phuc vu, giu lich su');

INSERT INTO book_detail (document_id, isbn, edition, page_count) VALUES
('DOC001', '978-0132350884', '1', 464),
('DOC002', '978-6041012345', '5', 236),
('DOC003', '978-6042098765', '10', 190),
('DOC004', '978-0134685991', '3', 412),
('DOC008', '978-0135957059', '2', 352),
('DOC009', '978-6040123456', '2', 380),
('DOC010', '978-6049876543', '1', 512);

INSERT INTO magazine_detail (document_id, issue_number, frequency) VALUES
('DOC005', 'So 245 - Thang 11/2026', 'Hang thang'),
('DOC011', 'So 120 - Thang 6/2015', 'Hang thang');

INSERT INTO ebook_detail (document_id, file_format, file_size_mb, download_link) VALUES
('DOC006', 'PDF', 8.4, 'https://thuvien.noibo/ebooks/design-patterns.pdf');

INSERT INTO research_report_detail (document_id, institution, field) VALUES
('DOC007', 'Truong Dai hoc Cong nghe', 'Giao duc hoc & AI');

INSERT INTO document_author (document_id, author_id) VALUES
('DOC001', 'AU002'),
('DOC002', 'AU001'),
('DOC003', 'AU003'),
('DOC004', 'AU004'),
('DOC008', 'AU009'),
('DOC008', 'AU010'),
('DOC009', 'AU008'),
('DOC010', 'AU005');

-- ---------- TV3: Nguoi dung he thong (mat khau: 12345678) ----------
INSERT INTO person (id, person_type, `role`, username, password_hash, full_name, phone, email, address, failed_login_count, locked_until) VALUES
('P001', 'READER', 'READER', 'reader1', 'pbkdf2_sha256$210000$YQmMI8PYAfTFuTq/ZoQswg==$cgWnCtEi296eJmejiD79b05hTGxSn8Mi0GFjiJl/gjc=', 'Doc gia 1', NULL, NULL, NULL, 0, NULL),
('P002', 'READER', 'READER', 'reader2', 'pbkdf2_sha256$210000$QjATE0jznYuTCIEs+PwgOQ==$vml6zovATTvip+zR7t+jtPHSV8cqNwb5sfhIQ/eK+po=', 'Doc gia 2', NULL, NULL, NULL, 0, NULL),
('P003', 'READER', 'READER', 'reader3', 'pbkdf2_sha256$210000$qcwWEOFHWkIhXch4/RZZpQ==$bfE9nT92bFRcsu2suL6+tM7oLGzf3Pnd7yihQkAtAso=', 'Doc gia 3', NULL, NULL, NULL, 0, NULL),
('P004', 'READER', 'READER', 'reader4', 'pbkdf2_sha256$210000$cuBcvzEYxjoUczscpYE1CA==$X3bididLUdlIBqMlaTmY1tcJkp797LOJKkF30AjjbwY=', 'Doc gia 4', NULL, NULL, NULL, 0, NULL),
('P005', 'LIBRARIAN', 'LIBRARIAN', 'librarian1', 'pbkdf2_sha256$210000$LDrRWpS/u6uFMdqSt7bg9A==$ToVG7PGUfoZ/fOl061YPRqAw7ANaDe8bTMPW5BF9j4Y=', 'Thu thu 1', NULL, NULL, NULL, 0, NULL),
('P006', 'ADMIN', 'ADMIN', 'admin', 'pbkdf2_sha256$210000$nSg1q2AKXgPFGdW2bLQWcw==$cmseZY9NShel67NrKBrtqQwFeRlw0qaklxvdSYPYUqo=', 'Quan tri vien', NULL, NULL, NULL, 0, NULL),
('P007', 'READER', 'READER', 'reader5', 'pbkdf2_sha256$210000$2QviXyRkADzel+og9/a1sw==$eIlGiwBU4mzeo2AdxU1zSqB+YunpZlNku/IopQ0sfuI=', 'Doc gia 5', NULL, NULL, NULL, 5, '2026-11-22 10:15:00');

INSERT INTO reader_detail (person_id, card_number, reader_type, membership_date, active, max_books_allowed) VALUES
('P001', 'R2025001', 'STUDENT',  '2025-09-01', TRUE,  3),
('P002', 'R2024002', 'LECTURER', '2024-01-15', TRUE, 10),
('P003', 'R2023003', 'STAFF',    '2023-06-10', TRUE,  5),
('P004', 'R2025004', 'STUDENT',  '2025-09-01', TRUE,  3),
('P007', 'R2025007', 'STUDENT',  '2025-09-01', FALSE, 3);  -- the bi khoa (BR-13)

INSERT INTO librarian_detail (person_id, staff_id, position, is_admin) VALUES
('P005', 'NV001', 'Thu thu', FALSE),
('P006', 'NV002', 'Quan tri vien', TRUE);

-- ---------- TV2: Ban sao (27 ban; ebook khong co ban sao) ----------
INSERT INTO document_copy (id, barcode, document_id, slot_id, status, acquired_date, condition_note) VALUES
('CP001', 'BC-000001', 'DOC001', 'Z1-K01-D01-O01', 'ON_LOAN',             '2025-01-10', NULL),
('CP002', 'BC-000002', 'DOC001', 'Z1-K01-D01-O02', 'AVAILABLE',           '2025-01-10', NULL),
('CP003', 'BC-000003', 'DOC001', 'Z1-K01-D01-O03', 'AVAILABLE',           '2025-01-10', NULL),
('CP004', 'BC-000004', 'DOC001', 'Z1-K01-D01-O03', 'AVAILABLE',           '2025-01-10', NULL),
('CP005', 'BC-000005', 'DOC002', 'Z3-K02-D01-O01', 'AVAILABLE',           '2024-05-20', NULL),
('CP006', 'BC-000006', 'DOC002', 'Z3-K02-D01-O02', 'ON_LOAN',             '2024-05-20', NULL),
('CP007', 'BC-000007', 'DOC002', 'Z3-K02-D01-O03', 'AVAILABLE',           '2024-05-20', NULL),
('CP008', 'BC-000008', 'DOC002', 'Z3-K02-D01-O04', 'AVAILABLE',           '2024-05-20', NULL),
('CP009', 'BC-000009', 'DOC002', 'Z3-K02-D01-O05', 'AVAILABLE',           '2024-05-20', NULL),
('CP010', 'BC-000010', 'DOC002', 'Z3-K02-D01-O06', 'AVAILABLE',           '2024-05-20', NULL),
('CP011', 'BC-000011', 'DOC003', 'Z3-K02-D02-O01', 'ON_LOAN',             '2023-08-01', NULL),
('CP012', 'BC-000012', 'DOC003', 'Z3-K02-D02-O02', 'LOST',                '2023-08-01', 'Mat sach, da den bu'),
('CP013', 'BC-000013', 'DOC003', 'Z3-K02-D02-O03', 'PENDING_INSPECTION',  '2023-08-01', 'Da gui tra, cho huu kiem'),
('CP014', 'BC-000014', 'DOC003', 'Z3-K02-D02-O04', 'AVAILABLE',           '2023-08-01', NULL),
('CP015', 'BC-000015', 'DOC003', 'Z3-K02-D02-O05', 'AVAILABLE',           '2023-08-01', NULL),
('CP016', 'BC-000016', 'DOC004', 'Z1-K01-D02-O01', 'AVAILABLE',           '2024-02-15', NULL),
('CP017', 'BC-000017', 'DOC004', 'Z1-K01-D02-O02', 'AVAILABLE',           '2024-02-15', NULL),
('CP018', 'BC-000018', 'DOC004', 'Z1-K01-D02-O02', 'AVAILABLE',           '2024-02-15', NULL),
('CP019', 'BC-000019', 'DOC005', 'Z3-K01-D01-O01', 'ON_LOAN',             '2026-11-01', NULL),
('CP020', 'BC-000020', 'DOC005', 'Z3-K01-D01-O02', 'AVAILABLE',           '2026-11-01', NULL),
('CP021', 'BC-000021', 'DOC008', 'Z1-K01-D03-O01', 'ON_LOAN',             '2025-03-01', NULL),
('CP022', 'BC-000022', 'DOC008', 'Z1-K01-D03-O02', 'ON_LOAN',             '2025-03-01', NULL),
('CP023', 'BC-000023', 'DOC009', 'Z1-K01-D03-O03', 'AVAILABLE',           '2025-09-01', NULL),
('CP024', 'BC-000024', 'DOC009', 'Z1-K01-D03-O04', 'AVAILABLE',           '2025-09-01', NULL),
('CP025', 'BC-000025', 'DOC010', 'Z2-K02-D01-O01', 'AVAILABLE',           '2025-06-01', NULL),
('CP026', 'BC-000026', 'DOC011', 'Z3-K01-D01-O03', 'DISCARDED',           '2015-06-01', 'Thanh ly'),
('CP027', 'BC-000027', 'DOC007', 'Z2-K01-D01-O01', 'AVAILABLE',           '2025-10-01', NULL);

-- Du lieu lich su: bo qua kiem tra QR (trg_qr_checkout) de giu nguyen trang thai ban sao
SET @skip_loan_triggers = 1;
-- ---------- TV2: Phieu muon (tu dong sinh khi quet QR, khong can thu thu lap) ----------
-- L001 due 2026-11-25 (con 3 ngay -> DUE_SOON); L003/L004 qua han
INSERT INTO loan (id, copy_id, reader_id, borrow_date, due_date, return_requested_at, return_date, renew_count, status, inspected_by, inspected_at) VALUES
('L001', 'CP001', 'P001', '2026-07-28', '2026-11-25', NULL, NULL, 0, 'BORROWED', NULL, NULL),
('L002', 'CP016', 'P002', '2026-06-01', '2026-09-29', '2026-09-18 16:00:00', '2026-09-20', 0, 'RETURNED', 'P005', '2026-09-20 09:00:00'),
('L003', 'CP006', 'P001', '2026-11-01', '2026-11-15', NULL, NULL, 0, 'OVERDUE', NULL, NULL),
('L004', 'CP011', 'P004', '2026-11-05', '2026-11-19', NULL, NULL, 1, 'OVERDUE', NULL, NULL),
('L005', 'CP019', 'P003', '2026-11-10', '2026-11-24', NULL, NULL, 0, 'BORROWED', NULL, NULL),
('L006', 'CP021', 'P002', '2026-08-01', '2026-11-29', NULL, NULL, 0, 'BORROWED', NULL, NULL),
('L007', 'CP012', 'P002', '2026-06-01', '2026-06-15', NULL, NULL, 0, 'LOST', 'P005', '2026-06-20 10:00:00'),
('L008', 'CP022', 'P003', '2026-08-05', '2026-12-03', NULL, NULL, 0, 'BORROWED', NULL, NULL),
('L009', 'CP020', 'P002', '2026-10-01', '2026-10-15', '2026-10-18 16:00:00', '2026-10-19', 0, 'RETURNED', 'P005', '2026-10-19 09:00:00'),
('L010', 'CP013', 'P003', '2026-11-01', '2026-11-15', '2026-11-22 09:00:00', NULL, 0, 'PENDING_INSPECTION', NULL, NULL);
SET @skip_loan_triggers = 0;

INSERT INTO reservation (id, reader_id, document_id, reservation_date, hold_expires_at, status) VALUES
('R001', 'P004', 'DOC008', '2026-11-20 14:00:00', NULL, 'PENDING'),
('R002', 'P003', 'DOC002', '2026-10-01 09:00:00', NULL, 'EXPIRED');

-- Phát trễ = 0,5% x giá x ngày trễ, trần 100% giá (không có min)
INSERT INTO fine_record (id, loan_id, fine_type, damage_level, base_price, days_late, amount, paid, payment_date, collected_by, waived_reason, waived_by, waived_at) VALUES
('F001', 'L003', 'OVERDUE', NULL, 120000, 7,  4200, FALSE, NULL, NULL, NULL, NULL, NULL),
('F002', 'L004', 'OVERDUE', NULL, 85000,  3,  1275, FALSE, NULL, NULL, NULL, NULL, NULL),
('F003', 'L007', 'LOST',    NULL, 85000,  0, 93500, TRUE, '2026-07-01', 'P005', NULL, NULL, NULL),
('F004', 'L009', 'OVERDUE', NULL, 35000,  3,   525, TRUE, '2026-10-19', 'P005', NULL, NULL, NULL);

-- ---------- TV4: Nha cung cap, don mua, ngan sach ----------
INSERT INTO supplier (id, name, contact, address, email) VALUES
('SUP001', 'Cong ty Fahasa', '0281234567', 'TP.HCM', 'lienhe@fahasa.com'),
('SUP002', 'NXB Tre - Kenh phat hanh', '0287654321', 'TP.HCM', 'phathanh@nxbtre.com.vn'),
('SUP003', 'OReilly Distribution', '+1-707-827-7000', 'Sebastopol, CA', 'sales@oreilly.com');

INSERT INTO purchase_order (id, supplier_id, order_date, status, total_cost, created_by, approved_by, approved_at, received_at, cancel_reason) VALUES
('PO001', 'SUP001', '2026-08-20', 'APPROVED',  2100000, 'P005', 'P006', '2026-08-21 10:00:00', NULL, NULL),
('PO002', 'SUP002', '2026-11-18', 'DRAFT',     1800000, 'P005', NULL, NULL, NULL, NULL),
('PO003', 'SUP003', '2026-07-01', 'CANCELLED',  900000, 'P005', 'P006', '2026-07-03 09:00:00', NULL, 'Nha cung cap het hang'),
('PO004', 'SUP002', '2026-11-10', 'SUBMITTED', 1600000, 'P005', NULL, NULL, NULL, NULL);

INSERT INTO purchase_order_item (id, purchase_order_id, document_id, document_title, quantity, unit_price) VALUES
('POI001', 'PO001', NULL,     'Refactoring - Martin Fowler', 5, 250000),
('POI002', 'PO001', NULL,     'So do - Vu Trong Phung', 10, 85000),
('POI003', 'PO002', 'DOC009', 'Giao trinh Lap trinh Java', 10, 180000),
('POI004', 'PO003', NULL,     'Design Patterns (ban giay)', 2, 450000),
('POI005', 'PO004', 'DOC010', 'Sapiens: Luoc su loai nguoi', 5, 320000);

INSERT INTO budget (id, fiscal_year, total_amount, spent_amount) VALUES
('B001', 2026, 50000000, 2100000),
('B002', 2025, 30000000, 30000000);

-- ---------- TV5: Thong bao ----------
INSERT INTO notification_log (event_type, target_person_id, title, message, is_read, read_at, created_at) VALUES
('INSPECTION_PENDING', 'P005', 'Sach cho hau kiem', 'Phieu L010 (De Men phieu luu ky) da gui tra luc 2026-11-22 09:00, cho huu kiem', FALSE, NULL, '2026-11-22 09:00:00'),
('INSPECTION_PENDING', 'P003', 'Da nhan yeu cau tra', 'Phieu L010 da duoc ghi nhan, dang cho huu kiem', FALSE, NULL, '2026-11-22 09:00:00'),
('RETURN_INSPECTED',  'P002', 'Tra dung han', 'Phieu L002 (Effective Java) tra dung han 2026-09-20, khong co phat', TRUE, '2026-09-20 10:00:00', '2026-09-20 09:00:00'),
('RETURN_INSPECTED',  'P002', 'Tra tre 3 ngay', 'Phieu L009 (Tap chi Tin hoc va Doi song) tra tre 3 ngay, phat 525 d', TRUE, '2026-10-19 10:00:00', '2026-10-19 09:00:00'),
('DUE_SOON',          'P003', 'Sap den han tra', 'Phieu L005 (Tap chi Tin hoc va Doi song) den han 2026-11-24', FALSE, NULL, '2026-11-21 07:00:00'),
('LOAN_OVERDUE',      'P001', 'Phieu muon qua han', 'Phieu L003 (Mat biec) qua han 7 ngay', FALSE, NULL, '2026-11-22 07:00:00'),
('FINE_CREATED',      'P001', 'Khoan phat moi', 'Phat tre 4.200 d cho phieu L003', FALSE, NULL, '2026-11-22 07:00:00'),
('STOCK_LOW',         NULL,   'Sap het ban', 'Tai lieu DOC008 chi con 0 ban kha dung', TRUE, '2026-11-21 08:00:00', '2026-11-21 07:30:00');

-- ---------- TV5: Nhat ky thao tac quan tri ----------
INSERT INTO audit_log (actor_id, action, entity_type, entity_id, old_value, new_value, created_at) VALUES
('P006', 'APPROVE_PURCHASE_ORDER', 'PURCHASE_ORDER', 'PO001', 'status=SUBMITTED', 'status=APPROVED', '2026-08-21 10:00:00'),
('P005', 'CANCEL_PURCHASE_ORDER',  'PURCHASE_ORDER', 'PO003', 'status=APPROVED', 'status=CANCELLED; reason=Nha cung cap het hang', '2026-07-05 14:00:00'),
('P005', 'CREATE_DOCUMENT',        'DOCUMENT', 'DOC009', NULL, 'title=Giao trinh Lap trinh Java; price=180000', '2025-09-01 09:00:00'),
('P006', 'LOCK_READER_CARD',       'READER', 'P007', 'active=TRUE', 'active=FALSE', '2026-10-10 11:00:00'),
('P006', 'UPDATE_BUDGET',          'BUDGET', 'B001', 'spent_amount=0', 'spent_amount=2100000', '2026-08-21 10:05:00');

-- =====================================================================
-- KIEM TRA NHANH (chay tay neu can)
-- SELECT * FROM v_document_availability ORDER BY document_id;
-- SELECT * FROM v_copy_location WHERE status = 'AVAILABLE';
-- =====================================================================
