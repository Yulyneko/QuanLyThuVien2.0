-- =====================================================================
-- SCHEMA CSDL v4 - DO AN QUAN LY THU VIEN (web Java)
-- Thay the hoan toan schema v3 (cu), bam theo Phan-tich-nghiep-vu v4 muc 14:
--   + Bang moi: loan_policy, document_copy, zone, shelf, slot, audit_log,
--               qr_token (phien QR ngan han, dung 1 lan - BR-50..52)
--   + BO pickup_order / pickup_order_item: quet QR tu lay, tu tra tai ke
--   + Bang sua: document_item (price, loan_policy_id, bo cot dem),
--               loan (document_id -> copy_id), fine_record (+fine_type...),
--               person (+username, +password_hash, +role),
--               purchase_order_item (+document_id), budget (unique fiscal_year),
--               notification_log (+is_read)
--
-- Yeu cau: MySQL 8.0.16+ hoac MariaDB 10.2+ (CHECK duoc kiem tra that su).
-- CANH BAO: file nay RESET toan bo bang cua DB `thuvien` (dev). Chay 1 lan
-- tu dau den cuoi, sau do chay seed-data.sql.
-- =====================================================================

CREATE DATABASE IF NOT EXISTS thuvien
    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE thuvien;

SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS qr_token;
DROP TABLE IF EXISTS audit_log;
DROP TABLE IF EXISTS notification_log;
DROP TABLE IF EXISTS budget;
DROP TABLE IF EXISTS purchase_order_item;
DROP TABLE IF EXISTS purchase_order;
DROP TABLE IF EXISTS supplier;
DROP TABLE IF EXISTS fine_record;
-- Don dep bang pickup con sot lai tu ban cu (khong tao lai).
DROP TABLE IF EXISTS pickup_order_item;
DROP TABLE IF EXISTS pickup_order;
DROP TABLE IF EXISTS reservation;
DROP TABLE IF EXISTS loan;
DROP TABLE IF EXISTS document_copy;
DROP TABLE IF EXISTS slot;
DROP TABLE IF EXISTS shelf;
DROP TABLE IF EXISTS zone;
DROP TABLE IF EXISTS loan_policy;
DROP TABLE IF EXISTS librarian_detail;
DROP TABLE IF EXISTS reader_detail;
DROP TABLE IF EXISTS person;
DROP TABLE IF EXISTS research_report_detail;
DROP TABLE IF EXISTS ebook_detail;
DROP TABLE IF EXISTS magazine_detail;
DROP TABLE IF EXISTS book_detail;
DROP TABLE IF EXISTS document_author;
DROP TABLE IF EXISTS document_item;
DROP TABLE IF EXISTS publisher;
DROP TABLE IF EXISTS author;
DROP TABLE IF EXISTS category;
SET FOREIGN_KEY_CHECKS = 1;

-- =====================================================================
-- MODULE TV1 - TAI LIEU, DANH MUC, VI TRI
-- =====================================================================

CREATE TABLE category (
    id                  VARCHAR(20)  PRIMARY KEY,
    name                VARCHAR(100) NOT NULL,
    classification_code VARCHAR(50),                -- ma Dewey / LC
    parent_id           VARCHAR(20),                -- NULL = the loai goc
    description         VARCHAR(255),
    CONSTRAINT fk_category_parent FOREIGN KEY (parent_id) REFERENCES category(id)
);

CREATE TABLE author (
    id          VARCHAR(20)  PRIMARY KEY,
    full_name   VARCHAR(150) NOT NULL,
    birth_year  INT,
    nationality VARCHAR(50),
    biography   TEXT
);

CREATE TABLE publisher (
    id      VARCHAR(20)  PRIMARY KEY,
    name    VARCHAR(150) NOT NULL,
    address VARCHAR(255),
    phone   VARCHAR(20),
    email   VARCHAR(100)
);

-- Chinh sach muon: quyet dinh so ngay, so lan gia han va KHU vat ly (BR-08)
CREATE TABLE loan_policy (
    id           VARCHAR(20)  PRIMARY KEY,          -- SEMESTER / RESEARCH / SHORT
    name         VARCHAR(100) NOT NULL,
    loan_days    INT NOT NULL,
    max_renewals INT NOT NULL DEFAULT 0,
    CONSTRAINT ck_loan_policy_days  CHECK (loan_days > 0),
    CONSTRAINT ck_loan_policy_renew CHECK (max_renewals >= 0)
);

-- Khu: 1 policy -> 1 khu (UNIQUE cho phep nhieu NULL), Z0 la quay giu
CREATE TABLE zone (
    id             VARCHAR(10)  PRIMARY KEY,        -- Z0, Z1, Z2, Z3
    name           VARCHAR(100) NOT NULL,
    loan_policy_id VARCHAR(20)  UNIQUE,
    is_hold_area   BOOLEAN NOT NULL DEFAULT FALSE,
    description    VARCHAR(255),
    CONSTRAINT fk_zone_policy FOREIGN KEY (loan_policy_id) REFERENCES loan_policy(id),
    CONSTRAINT ck_zone_hold CHECK (
        (is_hold_area = TRUE  AND loan_policy_id IS NULL) OR
        (is_hold_area = FALSE AND loan_policy_id IS NOT NULL)
    )
);

-- Ke: sinh theo Category (chu de), nam trong 1 khu
CREATE TABLE shelf (
    id          VARCHAR(20)  PRIMARY KEY,           -- vd Z1-K01
    zone_id     VARCHAR(10)  NOT NULL,
    code        VARCHAR(10)  NOT NULL,              -- K01
    name        VARCHAR(100) NOT NULL,              -- "CNTT - Lap trinh"
    category_id VARCHAR(20),
    CONSTRAINT fk_shelf_zone     FOREIGN KEY (zone_id) REFERENCES zone(id),
    CONSTRAINT fk_shelf_category FOREIGN KEY (category_id) REFERENCES category(id),
    CONSTRAINT uq_shelf_code UNIQUE (zone_id, code)
);

-- O (sau khi chia day): suc chua toi da, vi tri hien thi Z1-K03-D02-O04
CREATE TABLE slot (
    id       VARCHAR(30) PRIMARY KEY,               -- vd Z1-K01-D02-O04
    shelf_id VARCHAR(20) NOT NULL,
    row_code VARCHAR(10) NOT NULL,                  -- D02
    code     VARCHAR(10) NOT NULL,                  -- O04
    capacity INT NOT NULL DEFAULT 50,
    CONSTRAINT fk_slot_shelf FOREIGN KEY (shelf_id) REFERENCES shelf(id) ON DELETE CASCADE,
    CONSTRAINT uq_slot_code UNIQUE (shelf_id, row_code, code),
    CONSTRAINT ck_slot_capacity CHECK (capacity > 0)
);

-- Bang goc: MOI loai tai lieu deu co dung 1 dong o day
-- BR-04: KHONG luu total_copies/available_copies -> dem tu document_copy
-- (xem view v_document_availability cuoi file)
CREATE TABLE document_item (
    id             VARCHAR(20)  PRIMARY KEY,
    doc_type       ENUM('BOOK','MAGAZINE','EBOOK','RESEARCH_REPORT') NOT NULL,
    title          VARCHAR(255) NOT NULL,
    category_id    VARCHAR(20),
    publisher_id   VARCHAR(20),
    publish_year   INT,
    price          DECIMAL(12,2) NOT NULL,          -- BR-25: price > 0 (VND)
    loan_policy_id VARCHAR(20) NOT NULL,
    status         ENUM('AVAILABLE','UNAVAILABLE','DISCONTINUED') NOT NULL DEFAULT 'AVAILABLE',
    description    TEXT,
    created_at     TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_document_category FOREIGN KEY (category_id) REFERENCES category(id),
    CONSTRAINT fk_document_publisher FOREIGN KEY (publisher_id) REFERENCES publisher(id),
    CONSTRAINT fk_document_policy FOREIGN KEY (loan_policy_id) REFERENCES loan_policy(id),
    CONSTRAINT ck_document_price CHECK (price > 0),
    INDEX idx_document_title (title),
    INDEX idx_document_category (category_id)
);

CREATE TABLE document_author (
    document_id VARCHAR(20) NOT NULL,
    author_id   VARCHAR(20) NOT NULL,
    PRIMARY KEY (document_id, author_id),
    CONSTRAINT fk_da_document FOREIGN KEY (document_id) REFERENCES document_item(id) ON DELETE CASCADE,
    CONSTRAINT fk_da_author   FOREIGN KEY (author_id)   REFERENCES author(id) ON DELETE CASCADE
);

CREATE TABLE book_detail (
    document_id VARCHAR(20) PRIMARY KEY,
    isbn        VARCHAR(20) UNIQUE,
    edition     VARCHAR(50),
    page_count  INT,
    CONSTRAINT fk_book_document FOREIGN KEY (document_id) REFERENCES document_item(id) ON DELETE CASCADE
);

CREATE TABLE magazine_detail (
    document_id  VARCHAR(20) PRIMARY KEY,
    issue_number VARCHAR(30),
    frequency    VARCHAR(30),
    CONSTRAINT fk_magazine_document FOREIGN KEY (document_id) REFERENCES document_item(id) ON DELETE CASCADE
);

CREATE TABLE ebook_detail (
    document_id   VARCHAR(20) PRIMARY KEY,
    file_format   VARCHAR(20),
    file_size_mb  DECIMAL(6,2),
    download_link VARCHAR(255),
    CONSTRAINT fk_ebook_document FOREIGN KEY (document_id) REFERENCES document_item(id) ON DELETE CASCADE
);

CREATE TABLE research_report_detail (
    document_id VARCHAR(20) PRIMARY KEY,
    institution VARCHAR(150),
    field       VARCHAR(100),
    CONSTRAINT fk_report_document FOREIGN KEY (document_id) REFERENCES document_item(id) ON DELETE CASCADE
);

-- =====================================================================
-- MODULE TV3 - NGUOI DUNG, XAC THUC, CHINH SACH
-- =====================================================================

-- person_type: anh xa ke thua Reader/Librarian/Admin ben Java
-- role: phan quyen URL (BR-47); CHECK giu 2 cot luon khop
CREATE TABLE person (
    id                 VARCHAR(20)  PRIMARY KEY,
    person_type        ENUM('READER','LIBRARIAN','ADMIN') NOT NULL,
    `role`             ENUM('READER','LIBRARIAN','ADMIN') NOT NULL,
    username           VARCHAR(50)  NOT NULL,
    password_hash      VARCHAR(255) NOT NULL,       -- BR-45: PBKDF2; '' = tai khoan dev khong mat khau
    full_name          VARCHAR(100) NOT NULL,
    phone              VARCHAR(20),
    email              VARCHAR(100),
    address            VARCHAR(255),
    failed_login_count INT NOT NULL DEFAULT 0,
    locked_until       DATETIME,                    -- khoa 15 phut sau 5 lan sai
    created_at         TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_person_username UNIQUE (username),
    CONSTRAINT uq_person_email    UNIQUE (email),
    CONSTRAINT ck_person_role     CHECK (`role` = person_type),
    CONSTRAINT ck_person_failed   CHECK (failed_login_count >= 0)
);

-- card_number: ma the doc gia dung khi tu muon (FR-14)
CREATE TABLE reader_detail (
    person_id         VARCHAR(20) PRIMARY KEY,
    card_number       VARCHAR(20) NOT NULL,
    reader_type       ENUM('STUDENT','LECTURER','STAFF') NOT NULL,
    membership_date   DATE NOT NULL,
    active            BOOLEAN NOT NULL DEFAULT TRUE,
    max_books_allowed INT NOT NULL,                 -- da chot: STUDENT 3 / LECTURER 10 / STAFF 5; khong gioi han chung 5
    CONSTRAINT uq_reader_card UNIQUE (card_number),
    CONSTRAINT fk_reader_person FOREIGN KEY (person_id) REFERENCES person(id) ON DELETE CASCADE,
    CONSTRAINT ck_reader_quota CHECK (max_books_allowed > 0)
);

-- Ma doc gia 8 ky tu gan voi tai khoan (thay QR dung mot lan).
-- Doc gia xem trong ho so, doi toi da 1 lan/ngay (changed_on).
CREATE TABLE reader_code (
    person_id   VARCHAR(20) PRIMARY KEY,
    code        CHAR(8)     NOT NULL,
    changed_on  DATE        NULL,
    created_at  TIMESTAMP   DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_reader_code UNIQUE (code),
    CONSTRAINT fk_reader_code_person FOREIGN KEY (person_id) REFERENCES person(id) ON DELETE CASCADE
);

CREATE TABLE librarian_detail (
    person_id VARCHAR(20) PRIMARY KEY,
    staff_id  VARCHAR(20) UNIQUE,
    position  VARCHAR(100),
    is_admin  BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_librarian_person FOREIGN KEY (person_id) REFERENCES person(id) ON DELETE CASCADE
);

-- =====================================================================
-- MODULE TV2 - BAN SAO, MUON, TRA, PHAT (QUET QR TU PHUC VU)
-- =====================================================================

-- BR-02 barcode duy nhat; BR-05 moi ban sao dung 1 vi tri (slot)
-- BR-06 ebook khong co ban sao (kiem tra o service, DB khong chan duoc)
CREATE TABLE document_copy (
    id             VARCHAR(20) PRIMARY KEY,
    barcode        VARCHAR(50) NOT NULL,
    document_id    VARCHAR(20) NOT NULL,
    slot_id        VARCHAR(30) NOT NULL,
    status         ENUM('AVAILABLE','RESERVED','ON_LOAN','PENDING_INSPECTION',
                        'DAMAGED','LOST','MAINTENANCE','DISCARDED')
                   NOT NULL DEFAULT 'AVAILABLE',
    acquired_date  DATE,
    condition_note VARCHAR(255),
    created_at     TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_copy_barcode UNIQUE (barcode),
    CONSTRAINT fk_copy_document FOREIGN KEY (document_id) REFERENCES document_item(id),
    CONSTRAINT fk_copy_slot     FOREIGN KEY (slot_id) REFERENCES slot(id),
    INDEX idx_copy_document_status (document_id, status)
);

-- =====================================================================
-- QR token (BR-50..52): phien ngan han, dung 1 lan.
-- Dat sau document_copy vi co FK toi ca person lan document_copy.
-- Chi luu HASH sha256 cua token; khong luu token that, khong ghi log.
-- purpose: LOGIN = quet the de dang nhap; CHECKOUT = quet the + QR ban sao.
-- =====================================================================
CREATE TABLE qr_token (
    id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    token_hash  CHAR(64)     NOT NULL,              -- SHA-256 cua chuoi 8 ky tu
    person_id   VARCHAR(20)  NOT NULL,
    purpose     ENUM('LOGIN','CHECKOUT') NOT NULL DEFAULT 'CHECKOUT',
    copy_id     VARCHAR(20)  NULL,                  -- QR ban sao (copy_id khi CHECKOUT)
    expires_at  DATETIME     NOT NULL,
    used_at     DATETIME     NULL,
    created_at  TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_qr_token_person FOREIGN KEY (person_id) REFERENCES person(id),
    CONSTRAINT fk_qr_token_copy   FOREIGN KEY (copy_id)   REFERENCES document_copy(id),
    INDEX idx_qr_token_hash (token_hash),
    INDEX idx_qr_token_expiry (expires_at)
);

-- loan tro toi BAN SAO (copy_id), khong phai dau sach
-- return_requested_at: thoi diem doc gia gui tra -> dung tinh phat (BR-20)
CREATE TABLE loan (
    id                  VARCHAR(20) PRIMARY KEY,
    copy_id             VARCHAR(20) NOT NULL,
    reader_id           VARCHAR(20) NOT NULL,
    borrow_date         DATE NOT NULL,
    due_date            DATE NOT NULL,
    return_requested_at DATETIME,
    return_date         DATE,
    renew_count         INT NOT NULL DEFAULT 0,
    status              ENUM('BORROWED','OVERDUE','PENDING_INSPECTION','RETURNED','LOST')
                        NOT NULL DEFAULT 'BORROWED',
    inspected_by        VARCHAR(20),
    inspected_at        DATETIME,
    CONSTRAINT fk_loan_copy      FOREIGN KEY (copy_id) REFERENCES document_copy(id),
    CONSTRAINT fk_loan_reader    FOREIGN KEY (reader_id) REFERENCES person(id),
    CONSTRAINT fk_loan_inspector FOREIGN KEY (inspected_by) REFERENCES person(id),
    CONSTRAINT ck_loan_dates CHECK (due_date >= borrow_date),
    CONSTRAINT ck_loan_return CHECK (return_date IS NULL OR return_date >= borrow_date),
    CONSTRAINT ck_loan_renew CHECK (renew_count >= 0),
    INDEX idx_loan_copy_reader_status (copy_id, reader_id, status),
    INDEX idx_loan_reader (reader_id),
    INDEX idx_loan_status_due (status, due_date)
);

CREATE TABLE reservation (
    id               VARCHAR(20) PRIMARY KEY,
    reader_id        VARCHAR(20) NOT NULL,
    document_id      VARCHAR(20) NOT NULL,
    reservation_date DATETIME NOT NULL,
    hold_expires_at  DATETIME,                      -- BR-34: giu cho 72 gio
    status           ENUM('PENDING','FULFILLED','CANCELLED','EXPIRED')
                     NOT NULL DEFAULT 'PENDING',
    CONSTRAINT fk_reservation_reader   FOREIGN KEY (reader_id) REFERENCES person(id),
    CONSTRAINT fk_reservation_document FOREIGN KEY (document_id) REFERENCES document_item(id),
    INDEX idx_reservation_document_status (document_id, status),
    INDEX idx_reservation_reader_status (reader_id, status)
);

-- BR-26 (da chot): phat tre = 0,5% x price x days_late, TOI DA 100% price.
-- Bo muc toi thieu 2.000d/ngay va tran 50% cua ban v4.
CREATE TABLE fine_record (
    id            VARCHAR(20) PRIMARY KEY,
    loan_id       VARCHAR(20) NOT NULL,
    fine_type     ENUM('OVERDUE','LOST','DAMAGE') NOT NULL,
    damage_level  ENUM('LIGHT','HEAVY','UNUSABLE'),  -- chi dung cho DAMAGE (BR-28)
    base_price    DECIMAL(12,2) NOT NULL,            -- gia tai lieu luc tinh phat
    days_late     INT NOT NULL DEFAULT 0,
    amount        DECIMAL(12,2) NOT NULL,
    paid          BOOLEAN NOT NULL DEFAULT FALSE,
    payment_date  DATE,
    collected_by  VARCHAR(20),
    waived_reason VARCHAR(255),                      -- BR-30: bat buoc ly do khi mien
    waived_by     VARCHAR(20),
    waived_at     DATETIME,
    created_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_fine_loan      FOREIGN KEY (loan_id) REFERENCES loan(id) ON DELETE CASCADE,
    CONSTRAINT fk_fine_collector FOREIGN KEY (collected_by) REFERENCES person(id),
    CONSTRAINT fk_fine_waiver    FOREIGN KEY (waived_by) REFERENCES person(id),
    CONSTRAINT ck_fine_base   CHECK (base_price > 0),
    CONSTRAINT ck_fine_days   CHECK (days_late >= 0),
    CONSTRAINT ck_fine_amount CHECK (amount >= 0),
    CONSTRAINT ck_fine_damage CHECK (
        (fine_type = 'DAMAGE' AND damage_level IS NOT NULL) OR
        (fine_type <> 'DAMAGE' AND damage_level IS NULL)
    ),
    CONSTRAINT ck_fine_waive  CHECK (waived_reason IS NULL OR waived_by IS NOT NULL),
    INDEX idx_fine_paid (paid),
    INDEX idx_fine_loan (loan_id)
);

-- =====================================================================
-- MODULE TV4 - MUA SAM, NGAN SACH
-- =====================================================================

CREATE TABLE supplier (
    id      VARCHAR(20)  PRIMARY KEY,
    name    VARCHAR(150) NOT NULL,
    contact VARCHAR(100),
    address VARCHAR(255),
    email   VARCHAR(100)
);

CREATE TABLE purchase_order (
    id           VARCHAR(20) PRIMARY KEY,
    supplier_id  VARCHAR(20) NOT NULL,
    order_date   DATE NOT NULL,
    status       ENUM('DRAFT','SUBMITTED','APPROVED','RECEIVED','CANCELLED')
                 NOT NULL DEFAULT 'DRAFT',
    total_cost   DECIMAL(12,2) NOT NULL DEFAULT 0,
    created_by   VARCHAR(20),
    approved_by  VARCHAR(20),
    approved_at  DATETIME,
    received_at  DATETIME,
    cancel_reason VARCHAR(255),
    CONSTRAINT fk_po_supplier FOREIGN KEY (supplier_id) REFERENCES supplier(id),
    CONSTRAINT fk_po_creator  FOREIGN KEY (created_by) REFERENCES person(id),
    CONSTRAINT fk_po_approver FOREIGN KEY (approved_by) REFERENCES person(id),
    CONSTRAINT ck_po_total CHECK (total_cost >= 0),
    CONSTRAINT ck_po_approval CHECK (
        status NOT IN ('APPROVED','RECEIVED') OR approved_by IS NOT NULL
    ),
    INDEX idx_po_status (status)
);

-- document_id NULL = tieu de moi, se tao document_item khi nhan hang (BR-44)
CREATE TABLE purchase_order_item (
    id                VARCHAR(20) PRIMARY KEY,
    purchase_order_id VARCHAR(20) NOT NULL,
    document_id       VARCHAR(20),
    document_title    VARCHAR(255) NOT NULL,
    quantity          INT NOT NULL,
    unit_price        DECIMAL(10,2) NOT NULL,
    CONSTRAINT fk_poi_po       FOREIGN KEY (purchase_order_id) REFERENCES purchase_order(id) ON DELETE CASCADE,
    CONSTRAINT fk_poi_document FOREIGN KEY (document_id) REFERENCES document_item(id),
    CONSTRAINT ck_poi_quantity CHECK (quantity > 0),
    CONSTRAINT ck_poi_price    CHECK (unit_price > 0)
);

CREATE TABLE budget (
    id           VARCHAR(20) PRIMARY KEY,
    fiscal_year  INT NOT NULL,
    total_amount DECIMAL(12,2) NOT NULL,
    spent_amount DECIMAL(12,2) NOT NULL DEFAULT 0,
    CONSTRAINT uq_budget_year UNIQUE (fiscal_year),
    CONSTRAINT ck_budget_total CHECK (total_amount > 0),
    CONSTRAINT ck_budget_spent CHECK (spent_amount >= 0 AND spent_amount <= total_amount)
);

-- =====================================================================
-- MODULE TV5 - THONG BAO, NHAT KY
-- =====================================================================

CREATE TABLE notification_log (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    event_type       VARCHAR(50) NOT NULL,  -- INSPECTION_PENDING, RETURN_INSPECTED, OVERDUE...
    target_person_id VARCHAR(20),
    title            VARCHAR(150),
    message          VARCHAR(500),
    is_read          BOOLEAN NOT NULL DEFAULT FALSE,
    read_at          DATETIME,
    created_at       TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notification_person FOREIGN KEY (target_person_id) REFERENCES person(id),
    INDEX idx_notification_target_read (target_person_id, is_read)
);

-- BR-48: moi thao tac quan tri ghi audit_log
CREATE TABLE audit_log (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    actor_id    VARCHAR(20),
    action      VARCHAR(50) NOT NULL,
    entity_type VARCHAR(50) NOT NULL,
    entity_id   VARCHAR(50),
    old_value   TEXT,
    new_value   TEXT,
    created_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_audit_actor FOREIGN KEY (actor_id) REFERENCES person(id),
    INDEX idx_audit_entity (entity_type, entity_id),
    INDEX idx_audit_created (created_at)
);

-- =====================================================================
-- VIEW - du lieu dan xuat (BR-04) va vi tri doc duoc
-- =====================================================================

CREATE OR REPLACE VIEW v_document_availability AS
SELECT d.id AS document_id,
       d.title,
       d.doc_type,
       COUNT(c.id) AS total_copies,
       COUNT(CASE WHEN c.status = 'AVAILABLE' THEN 1 END) AS available_copies
FROM document_item d
LEFT JOIN document_copy c ON c.document_id = d.id
GROUP BY d.id, d.title, d.doc_type;

CREATE OR REPLACE VIEW v_copy_location AS
SELECT c.id AS copy_id,
       c.barcode,
       c.document_id,
       c.status,
       CONCAT(z.id, '-', s.code, '-', sl.row_code, '-', sl.code) AS location_code,
       CONCAT(z.name, ' > ', s.name, ' > ', sl.row_code, ' > ', sl.code) AS location_label
FROM document_copy c
JOIN slot  sl ON sl.id = c.slot_id
JOIN shelf s  ON s.id = sl.shelf_id
JOIN zone  z  ON z.id = s.zone_id;

-- =====================================================================
-- PROCEDURE #1 (da duyet) - mo khoa tai khoan het han locked_until
-- Goi tu AuthService.login() truoc khi kiem tra mat khau.
-- =====================================================================
DELIMITER //
DROP PROCEDURE IF EXISTS sp_unlock_expired_accounts//
CREATE PROCEDURE sp_unlock_expired_accounts()
BEGIN
    UPDATE person
       SET failed_login_count = 0,
           locked_until = NULL
     WHERE locked_until IS NOT NULL
       AND locked_until <= NOW();
END//
DELIMITER ;

-- =====================================================================
-- TRIGGER #2 (da duyet) - QR checkout
-- BEFORE: kiem tra ban sao, the, han muc theo loai doc gia, con no phat.
-- AFTER: chuyen ban sao sang ON_LOAN.
-- Dat @skip_loan_triggers = 1 khi nap du lieu lich su (xem seed-data.sql).
-- =====================================================================
DELIMITER //
DROP TRIGGER IF EXISTS trg_qr_checkout//
CREATE TRIGGER trg_qr_checkout
BEFORE INSERT ON loan
FOR EACH ROW
BEGIN
    DECLARE v_status VARCHAR(30);
    DECLARE v_document VARCHAR(20);
    DECLARE v_active BOOLEAN;
    DECLARE v_quota INT;
    DECLARE v_held INT;
    DECLARE v_dup INT;
    DECLARE v_debt INT;
    DECLARE v_due DATE;

    IF COALESCE(@skip_loan_triggers, 0) = 0 THEN
        SELECT c.status, c.document_id INTO v_status, v_document
          FROM document_copy c WHERE c.id = NEW.copy_id;

        IF v_status IS NULL THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Khong tim thay ban sao';
        END IF;
        IF v_status <> 'AVAILABLE' THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Ban sao khong AVAILABLE, khong the muon';
        END IF;

        SELECT rd.active, rd.max_books_allowed INTO v_active, v_quota
          FROM reader_detail rd WHERE rd.person_id = NEW.reader_id;
        IF v_active IS NULL OR v_active = FALSE THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'The doc gia khong hop le hoac bi khoa';
        END IF;

        SELECT COUNT(*) INTO v_held
          FROM loan l WHERE l.reader_id = NEW.reader_id
          AND l.status IN ('BORROWED','OVERDUE','PENDING_INSPECTION');
        IF v_held >= v_quota THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Vuot han muc muon cua loai doc gia';
        END IF;

        SELECT COUNT(*) INTO v_dup
          FROM loan l JOIN document_copy c ON c.id = l.copy_id
         WHERE l.reader_id = NEW.reader_id AND c.document_id = v_document
           AND l.status IN ('BORROWED','OVERDUE','PENDING_INSPECTION');
        IF v_dup > 0 THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Doc gia dang muon tai lieu nay';
        END IF;

        SELECT COUNT(*) INTO v_debt
          FROM fine_record f JOIN loan l ON l.id = f.loan_id
         WHERE l.reader_id = NEW.reader_id AND f.paid = FALSE
           AND f.waived_by IS NULL;
        IF v_debt > 0 THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Con phat chua tra, khong duoc muon';
        END IF;

        IF NEW.due_date IS NULL THEN
            SELECT DATE_ADD(NEW.borrow_date, INTERVAL lp.loan_days DAY) INTO v_due
              FROM document_item d
              JOIN loan_policy lp ON lp.id = d.loan_policy_id
              JOIN document_copy c ON c.document_id = d.id
             WHERE c.id = NEW.copy_id;
            SET NEW.due_date = v_due;
        END IF;
    END IF;
END//
DROP TRIGGER IF EXISTS trg_qr_checkout_sync//
CREATE TRIGGER trg_qr_checkout_sync
AFTER INSERT ON loan
FOR EACH ROW
BEGIN
    IF COALESCE(@skip_loan_triggers, 0) = 0 THEN
        UPDATE document_copy SET status = 'ON_LOAN' WHERE id = NEW.copy_id;
    END IF;
END//

-- =====================================================================
-- TRIGGER #3 (da duyet) - GUI TRA QUA QR
-- BEFORE: ghi return_requested_at = NOW() (dung tinh phat BR-20),
--         chan trả lại phieu da dong.
-- AFTER: chuyen ban sao sang PENDING_INSPECTION.
-- =====================================================================
DROP TRIGGER IF EXISTS trg_return_request//
CREATE TRIGGER trg_return_request
BEFORE UPDATE ON loan
FOR EACH ROW
BEGIN
    IF COALESCE(@skip_loan_triggers, 0) = 0 THEN
        IF OLD.status IN ('RETURNED', 'LOST') THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Phieu da dong, khong the gui tra';
        END IF;
        IF NEW.status = 'PENDING_INSPECTION' AND OLD.status <> 'PENDING_INSPECTION' THEN
            SET NEW.return_requested_at = COALESCE(NEW.return_requested_at, NOW());
        END IF;
    END IF;
END//
DROP TRIGGER IF EXISTS trg_return_request_sync//
CREATE TRIGGER trg_return_request_sync
AFTER UPDATE ON loan
FOR EACH ROW
BEGIN
    IF COALESCE(@skip_loan_triggers, 0) = 0
       AND NEW.status = 'PENDING_INSPECTION'
       AND OLD.status <> 'PENDING_INSPECTION' THEN
        UPDATE document_copy SET status = 'PENDING_INSPECTION' WHERE id = NEW.copy_id;
    END IF;
END//

-- =====================================================================
-- TRIGGER #4 (da duyet) - tu tinh tien phat tre (BR-26 da chot)
-- Công thc: LEAST(0,5% x base_price x days_late, 100% x base_price).
-- Goi voi amount = 0 de trigger tinh; amount > 0 giu nguyen (seed lich su).
-- =====================================================================
DROP TRIGGER IF EXISTS trg_overdue_fine_amount//
CREATE TRIGGER trg_overdue_fine_amount
BEFORE INSERT ON fine_record
FOR EACH ROW
BEGIN
    DECLARE v_due DATE;
    DECLARE v_end DATE;
    DECLARE v_days INT;

    IF NEW.fine_type = 'OVERDUE' AND COALESCE(NEW.amount, 0) = 0 THEN
        SELECT l.due_date,
               COALESCE(DATE(l.return_requested_at), l.return_date, CURDATE())
          INTO v_due, v_end
          FROM loan l WHERE l.id = NEW.loan_id;

        SET v_days = GREATEST(0, DATEDIFF(v_end, v_due));
        SET NEW.days_late = v_days;
        SET NEW.amount = ROUND(LEAST(NEW.base_price * 0.005 * v_days, NEW.base_price), 2);
    END IF;
END//

-- =====================================================================
-- PROCEDURE #5 (da duyet) - HAU KIEM TRA SACH
-- Goi: CALL sp_inspect_return('L010','P005','GOOD',NULL);
-- p_condition: GOOD / DAMAGED / LOST ; p_damage_level: LIGHT/HEAVY/UNUSABLE
-- Tu tao phat tre (trigger #4), phat hong BR-28, phat mat 110% gia.
-- Gui RETURN_INSPECTED cho khach; qua 24h gui canh bao cho thu thu + admin.
-- =====================================================================
DROP PROCEDURE IF EXISTS sp_inspect_return//
CREATE PROCEDURE sp_inspect_return(
    IN p_loan_id     VARCHAR(20),
    IN p_inspector_id VARCHAR(20),
    IN p_condition    VARCHAR(20),
    IN p_damage_level VARCHAR(10)
)
BEGIN
    DECLARE v_status   VARCHAR(30);
    DECLARE v_copy     VARCHAR(20);
    DECLARE v_reader   VARCHAR(20);
    DECLARE v_due      DATE;
    DECLARE v_req      DATETIME;
    DECLARE v_price    DECIMAL(12,2);
    DECLARE v_days     INT;
    DECLARE v_fine     DECIMAL(12,2) DEFAULT 0;
    DECLARE v_copy_new VARCHAR(30);
    DECLARE v_msg      VARCHAR(500);

    SELECT l.status, l.copy_id, l.reader_id, l.due_date, l.return_requested_at, d.price
      INTO v_status, v_copy, v_reader, v_due, v_req, v_price
      FROM loan l
      JOIN document_copy c ON c.id = l.copy_id
      JOIN document_item d ON d.id = c.document_id
     WHERE l.id = p_loan_id;

    IF v_status IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Khong tim thay phieu muon';
    END IF;
    IF v_status <> 'PENDING_INSPECTION' THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Phieu khong o trang thai cho hau kiem';
    END IF;
    IF p_condition NOT IN ('GOOD','DAMAGED','LOST') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Tinh trang ban sao khong hop le';
    END IF;

    SET v_days = GREATEST(0, DATEDIFF(DATE(COALESCE(v_req, NOW())), v_due));

    IF v_days > 0 THEN
        INSERT INTO fine_record (id, loan_id, fine_type, base_price, days_late, amount)
        VALUES (CONCAT('F', SUBSTRING(p_loan_id, 2)), p_loan_id, 'OVERDUE', v_price, v_days, 0);
        SET v_fine = v_fine + ROUND(LEAST(v_price * 0.005 * v_days, v_price), 2);
    END IF;

    IF p_condition = 'DAMAGED' THEN
        IF p_damage_level NOT IN ('LIGHT','HEAVY','UNUSABLE') THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Thieu muc do hong (LIGHT/HEAVY/UNUSABLE)';
        END IF;
        INSERT INTO fine_record (id, loan_id, fine_type, damage_level, base_price, days_late, amount)
        VALUES (CONCAT('FD', SUBSTRING(p_loan_id, 2)), p_loan_id, 'DAMAGE', p_damage_level,
                v_price, 0,
                CASE p_damage_level WHEN 'LIGHT' THEN ROUND(v_price * 0.20, 2)
                                    WHEN 'HEAVY' THEN ROUND(v_price * 0.50, 2)
                                    ELSE v_price END);
        SET v_fine = v_fine + CASE p_damage_level WHEN 'LIGHT' THEN ROUND(v_price * 0.20, 2)
                                                 WHEN 'HEAVY' THEN ROUND(v_price * 0.50, 2)
                                                 ELSE v_price END;
        SET v_copy_new = 'DAMAGED';
    ELSEIF p_condition = 'LOST' THEN
        INSERT INTO fine_record (id, loan_id, fine_type, base_price, days_late, amount)
        VALUES (CONCAT('FL', SUBSTRING(p_loan_id, 2)), p_loan_id, 'LOST', v_price, 0,
                ROUND(v_price * 1.10, 2));
        SET v_fine = v_fine + ROUND(v_price * 1.10, 2);
        SET v_copy_new = 'LOST';
    ELSE
        SET v_copy_new = 'AVAILABLE';
    END IF;

    UPDATE loan
       SET status = 'RETURNED', return_date = CURDATE(),
           inspected_by = p_inspector_id, inspected_at = NOW()
     WHERE id = p_loan_id;

    UPDATE document_copy
       SET status = v_copy_new,
           condition_note = CASE WHEN p_condition = 'GOOD' THEN NULL ELSE p_condition END
     WHERE id = v_copy;

    SET v_msg = CONCAT('Phieu ', p_loan_id, ' ');
    IF v_days = 0 THEN
        SET v_msg = CONCAT(v_msg, 'tra dung han');
    ELSE
        SET v_msg = CONCAT(v_msg, 'tra tre ', v_days, ' ngay');
    END IF;
    IF v_fine > 0 THEN
        SET v_msg = CONCAT(v_msg, ', phat ', FORMAT(v_fine, 0), ' d');
    ELSE
        SET v_msg = CONCAT(v_msg, ', khong co phat');
    END IF;

    INSERT INTO notification_log (event_type, target_person_id, title, message, created_at)
    VALUES ('RETURN_INSPECTED', v_reader, 'Ket qua hau kiem tra sach', v_msg, NOW());

    IF TIMESTAMPDIFF(HOUR, v_req, NOW()) > 24 THEN
        INSERT INTO notification_log (event_type, target_person_id, title, message, created_at)
        SELECT 'INSPECTION_OVERDUE', p.id, 'Hau kiem qua 24 gio',
               CONCAT('Phieu ', p_loan_id, ' gui tra luc ', v_req, ' chua duoc hau kiem'), NOW()
          FROM person p
         WHERE p.`role` IN ('LIBRARIAN','ADMIN');
    END IF;
END//

-- =====================================================================
-- TRIGGER #6 (da duyet) - Canh tranh tray thai ban sao (lifecycle)
-- Cho phep cac chuyen hop le giua cac trigger #2/#3/#5 va thao tac thu cong.
-- =====================================================================
DROP TRIGGER IF EXISTS trg_copy_state_guard//
CREATE TRIGGER trg_copy_state_guard
BEFORE UPDATE ON document_copy
FOR EACH ROW
BEGIN
    IF COALESCE(@skip_loan_triggers, 0) = 0 AND OLD.status <> NEW.status THEN
        IF CONCAT(OLD.status, '->', NEW.status) NOT IN (
            'AVAILABLE->ON_LOAN', 'AVAILABLE->RESERVED',
            'ON_LOAN->PENDING_INSPECTION', 'ON_LOAN->LOST', 'ON_LOAN->DAMAGED',
            'PENDING_INSPECTION->AVAILABLE', 'PENDING_INSPECTION->RESERVED',
            'PENDING_INSPECTION->DAMAGED',
            'PENDING_INSPECTION->LOST', 'PENDING_INSPECTION->MAINTENANCE',
            'RESERVED->AVAILABLE', 'RESERVED->ON_LOAN',
            'DAMAGED->AVAILABLE', 'DAMAGED->MAINTENANCE', 'DAMAGED->DISCARDED',
            'MAINTENANCE->AVAILABLE', 'MAINTENANCE->DISCARDED',
            'LOST->AVAILABLE', 'LOST->DISCARDED'
        ) THEN
            SIGNAL SQLSTATE '45000'
              SET MESSAGE_TEXT = 'Chuyen trang thai ban sao khong hop le';
        END IF;
    END IF;
END//

-- =====================================================================
-- TRIGGER #7 (da duyet) - Suc chua o ke (BR-05)
-- Khong tinh ban DISCARDED. Bo qua khi @skip_loan_triggers = 1.
-- =====================================================================
DROP TRIGGER IF EXISTS trg_slot_capacity_ins//
CREATE TRIGGER trg_slot_capacity_ins
BEFORE INSERT ON document_copy
FOR EACH ROW
BEGIN
    DECLARE v_cap INT;
    DECLARE v_used INT;

    IF COALESCE(@skip_loan_triggers, 0) = 0 THEN
        SELECT capacity INTO v_cap FROM slot WHERE id = NEW.slot_id;
        IF v_cap IS NULL THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Khong tim thay o ke';
        END IF;
        SELECT COUNT(*) INTO v_used FROM document_copy
         WHERE slot_id = NEW.slot_id AND status <> 'DISCARDED';
        IF v_used >= v_cap THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'O ke da day';
        END IF;
    END IF;
END//
DROP TRIGGER IF EXISTS trg_slot_capacity_upd//
CREATE TRIGGER trg_slot_capacity_upd
BEFORE UPDATE ON document_copy
FOR EACH ROW
BEGIN
    DECLARE v_cap INT;
    DECLARE v_used INT;

    IF COALESCE(@skip_loan_triggers, 0) = 0 AND OLD.slot_id <> NEW.slot_id THEN
        SELECT capacity INTO v_cap FROM slot WHERE id = NEW.slot_id;
        IF v_cap IS NULL THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Khong tim thay o ke';
        END IF;
        SELECT COUNT(*) INTO v_used FROM document_copy
         WHERE slot_id = NEW.slot_id AND status <> 'DISCARDED' AND id <> NEW.id;
        IF v_used >= v_cap THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'O ke da day';
        END IF;
    END IF;
END//

-- =====================================================================
-- TRIGGER #8 (da duyet) - Audit cac thao tac nhay cam (BR-48)
-- Java can SET @audit_actor = 'P006' truoc khi UPDATE.
-- =====================================================================
DROP TRIGGER IF EXISTS trg_audit_purchase_order//
CREATE TRIGGER trg_audit_purchase_order
AFTER UPDATE ON purchase_order
FOR EACH ROW
BEGIN
    IF COALESCE(@skip_loan_triggers, 0) = 0 AND OLD.status <> NEW.status THEN
        INSERT INTO audit_log (actor_id, action, entity_type, entity_id, old_value, new_value)
        VALUES (@audit_actor, 'APPROVE_PURCHASE_ORDER', 'PURCHASE_ORDER', NEW.id,
                OLD.status, CONCAT(NEW.status, '|approved_by:', COALESCE(NEW.approved_by, '')));
    END IF;
END//
DROP TRIGGER IF EXISTS trg_audit_fine_waive//
CREATE TRIGGER trg_audit_fine_waive
AFTER UPDATE ON fine_record
FOR EACH ROW
BEGIN
    IF COALESCE(@skip_loan_triggers, 0) = 0
       AND (OLD.waived_by <> NEW.waived_by
            OR COALESCE(OLD.waived_reason, '') <> COALESCE(NEW.waived_reason, '')) THEN
        INSERT INTO audit_log (actor_id, action, entity_type, entity_id, old_value, new_value)
        VALUES (@audit_actor, 'WAIVE_FINE', 'FINE_RECORD', NEW.id,
                CONCAT('paid:', OLD.paid, '|reason:', COALESCE(OLD.waived_reason, '')),
                CONCAT('paid:', NEW.paid, '|reason:', COALESCE(NEW.waived_reason, ''),
                       '|by:', COALESCE(NEW.waived_by, '')));
    END IF;
END//
DROP TRIGGER IF EXISTS trg_audit_person//
CREATE TRIGGER trg_audit_person
AFTER UPDATE ON person
FOR EACH ROW
BEGIN
    IF COALESCE(@skip_loan_triggers, 0) = 0
       AND (OLD.username <> NEW.username OR OLD.`role` <> NEW.`role`
            OR OLD.password_hash <> NEW.password_hash
            OR COALESCE(OLD.locked_until, '1000-01-01') <> COALESCE(NEW.locked_until, '1000-01-01')) THEN
        INSERT INTO audit_log (actor_id, action, entity_type, entity_id, old_value, new_value)
        VALUES (@audit_actor, 'UPDATE_ACCOUNT', 'PERSON', NEW.id,
                CONCAT(OLD.username, '|', OLD.`role`, '|locked:', COALESCE(OLD.locked_until, '')),
                CONCAT(NEW.username, '|', NEW.`role`, '|locked:', COALESCE(NEW.locked_until, '')));
    END IF;
END//
DROP TRIGGER IF EXISTS trg_audit_reader_detail//
CREATE TRIGGER trg_audit_reader_detail
AFTER UPDATE ON reader_detail
FOR EACH ROW
BEGIN
    IF COALESCE(@skip_loan_triggers, 0) = 0
       AND (OLD.active <> NEW.active OR OLD.max_books_allowed <> NEW.max_books_allowed) THEN
        INSERT INTO audit_log (actor_id, action, entity_type, entity_id, old_value, new_value)
        VALUES (@audit_actor, 'UPDATE_ACCOUNT', 'READER_DETAIL', NEW.person_id,
                CONCAT('active:', OLD.active, '|quota:', OLD.max_books_allowed),
                CONCAT('active:', NEW.active, '|quota:', NEW.max_books_allowed));
    END IF;
END//

-- =====================================================================
-- PROCEDURE #9 (da duyet) - HET HAN GIU DAT TRUOC 72h (BR-34)
-- Goi dinh ky hoac truoc luong quet QR muon.
-- =====================================================================
DROP PROCEDURE IF EXISTS sp_expire_reservation_holds//
CREATE PROCEDURE sp_expire_reservation_holds()
BEGIN
    DECLARE v_done   INT DEFAULT 0;
    DECLARE v_doc    VARCHAR(20);
    DECLARE v_res    VARCHAR(20);
    DECLARE v_reader VARCHAR(20);

    DECLARE cur_docs CURSOR FOR
        SELECT DISTINCT r.document_id
          FROM reservation r
          JOIN document_copy c ON c.document_id = r.document_id
         WHERE r.status = 'PENDING' AND r.hold_expires_at IS NULL
           AND c.status = 'AVAILABLE';
    DECLARE CONTINUE HANDLER FOR NOT FOUND SET v_done = 1;

    INSERT INTO notification_log (event_type, target_person_id, title, message, created_at)
    SELECT 'RESERVATION_EXPIRED', reader_id, 'Dat truoc het han',
           CONCAT('Dat truoc ', id, ' da het han giu 72 gio'), NOW()
      FROM reservation
     WHERE status = 'PENDING' AND hold_expires_at IS NOT NULL
       AND hold_expires_at <= NOW();

    UPDATE reservation SET status = 'EXPIRED'
     WHERE status = 'PENDING' AND hold_expires_at IS NOT NULL
       AND hold_expires_at <= NOW();

    OPEN cur_docs;
    loop_docs: LOOP
        FETCH cur_docs INTO v_doc;
        IF v_done = 1 THEN LEAVE loop_docs; END IF;

        SELECT id, reader_id INTO v_res, v_reader
          FROM reservation
         WHERE document_id = v_doc AND status = 'PENDING' AND hold_expires_at IS NULL
         ORDER BY reservation_date
         LIMIT 1;

        IF v_res IS NOT NULL THEN
            UPDATE reservation SET hold_expires_at = DATE_ADD(NOW(), INTERVAL 72 HOUR)
             WHERE id = v_res;
            INSERT INTO notification_log (event_type, target_person_id, title, message, created_at)
            VALUES ('RESERVATION_READY', v_reader, 'Dat truoc san sang',
                    CONCAT('Dat truoc ', v_res, ' duoc giu 72 gio, co the quet QR lay sach'), NOW());
        END IF;
    END LOOP;
    CLOSE cur_docs;
END//
DELIMITER ;
