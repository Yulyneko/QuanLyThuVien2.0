-- =====================================================================
-- MIGRATION 2026-12-23 - DONG BO TRIGGER/PROCEDURE CHO DB DA TON TAI
-- Chay file nay cho DB `thuvien` cu da tao tu schema truoc day (khong
-- can tao lai bang / khong mat du lieu). Idempotent: DROP ... IF EXISTS
-- roi CREATE lai dung dinh nghia hien hanh trong schema.sql.
--   mysql -h 127.0.0.1 -P 3307 -u root thuvien < docs\migrations\2026-12-23-schema-fixes.sql
-- Luu y: cac dinh nghia duoc chep nguyen van tu schema.sql hien hanh
-- (trg_overdue_fine_amount lam tron ve dong: ROUND(..., 0)).
-- =====================================================================

USE thuvien;

DELIMITER //

-- Trigger: chan chuyen trang thai ban sao khong hop le (AVAILABLE->DISCARDED hop le)
DROP TRIGGER IF EXISTS trg_copy_state_guard//
CREATE TRIGGER trg_copy_state_guard
BEFORE UPDATE ON document_copy
FOR EACH ROW
BEGIN
    IF COALESCE(@skip_loan_triggers, 0) = 0 AND OLD.status <> NEW.status THEN
        IF CONCAT(OLD.status, '->', NEW.status) NOT IN (
            'AVAILABLE->ON_LOAN', 'AVAILABLE->RESERVED',
            'AVAILABLE->MAINTENANCE', 'AVAILABLE->DISCARDED',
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

-- Trigger: audit khi mien phat (waived_by / waived_reason thay doi)
DROP TRIGGER IF EXISTS trg_audit_fine_waive//
CREATE TRIGGER trg_audit_fine_waive
AFTER UPDATE ON fine_record
FOR EACH ROW
BEGIN
    IF COALESCE(@skip_loan_triggers, 0) = 0
       AND (NOT (OLD.waived_by <=> NEW.waived_by)
            OR COALESCE(OLD.waived_reason, '') <> COALESCE(NEW.waived_reason, '')) THEN
        INSERT INTO audit_log (actor_id, action, entity_type, entity_id, old_value, new_value)
        VALUES (@audit_actor, 'FINE_WAIVED', 'FINE_RECORD', NEW.id,
                CONCAT('paid:', OLD.paid, '|reason:', COALESCE(OLD.waived_reason, '')),
                CONCAT('paid:', NEW.paid, '|reason:', COALESCE(NEW.waived_reason, ''),
                       '|by:', COALESCE(NEW.waived_by, '')));
    END IF;
END//

-- Procedure: het han giu dat truoc 72h
DROP PROCEDURE IF EXISTS sp_expire_reservation_holds//
CREATE PROCEDURE sp_expire_reservation_holds(IN p_now DATETIME)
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
           AND c.status IN ('AVAILABLE', 'RESERVED')
           AND NOT EXISTS (SELECT 1 FROM reservation h
                            WHERE h.document_id = r.document_id
                              AND h.status = 'PENDING'
                              AND h.hold_expires_at IS NOT NULL);
    DECLARE CONTINUE HANDLER FOR NOT FOUND SET v_done = 1;

    INSERT INTO notification_log (event_type, target_person_id, title, message, created_at)
    SELECT 'RESERVATION_EXPIRED', reader_id, 'Dat truoc het han',
           CONCAT('Dat truoc ', id, ' da het han giu 72 gio'), p_now
      FROM reservation
     WHERE status = 'PENDING' AND hold_expires_at IS NOT NULL
       AND hold_expires_at <= p_now;

    UPDATE reservation SET status = 'EXPIRED'
     WHERE status = 'PENDING' AND hold_expires_at IS NOT NULL
       AND hold_expires_at <= p_now;

    UPDATE document_copy c SET c.status = 'AVAILABLE'
     WHERE c.status = 'RESERVED'
       AND NOT EXISTS (SELECT 1 FROM reservation r
                        WHERE r.document_id = c.document_id AND r.status = 'PENDING');

    OPEN cur_docs;
    loop_docs: LOOP
        FETCH cur_docs INTO v_doc;
        IF v_done = 1 THEN LEAVE loop_docs; END IF;

        SET v_res = NULL;
        SET v_reader = NULL;
        BEGIN
            DECLARE v_missing INT DEFAULT 0;
            DECLARE CONTINUE HANDLER FOR NOT FOUND SET v_missing = 1;
            SELECT id, reader_id INTO v_res, v_reader
              FROM reservation
             WHERE document_id = v_doc AND status = 'PENDING' AND hold_expires_at IS NULL
             ORDER BY reservation_date, id
             LIMIT 1;
        END;

        IF v_res IS NOT NULL THEN
            UPDATE reservation SET hold_expires_at = DATE_ADD(p_now, INTERVAL 72 HOUR)
             WHERE id = v_res;
            UPDATE document_copy
               SET status = 'RESERVED'
             WHERE document_id = v_doc AND status = 'AVAILABLE'
             ORDER BY id
             LIMIT 1;
            INSERT INTO notification_log (event_type, target_person_id, title, message, created_at)
            VALUES ('RESERVATION_READY', v_reader, 'Dat truoc san sang',
                    CONCAT('Dat truoc ', v_res, ' duoc giu 72 gio, co the nhan tai quay'), p_now);
        END IF;
    END LOOP;
    CLOSE cur_docs;
END//

-- Trigger: tu tinh tien phat tre (0,5%/ngay, tran 100%)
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
        SET NEW.amount = ROUND(LEAST(NEW.base_price * 0.005 * v_days, NEW.base_price), 0);
    END IF;
END//

DELIMITER ;
