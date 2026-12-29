DROP TRIGGER IF EXISTS orders_require_payment_before_insert;
DROP TRIGGER IF EXISTS orders_require_payment_before_update;

DELIMITER $$

CREATE TRIGGER orders_require_payment_before_insert
BEFORE INSERT ON orders FOR EACH ROW
BEGIN
    IF NEW.channel = 'ONLINE' AND NEW.status = 'COMPLETED' AND NEW.payment_status <> 'PAID' THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Online orders must be paid before completion';
    END IF;
END$$

CREATE TRIGGER orders_require_payment_before_update
BEFORE UPDATE ON orders FOR EACH ROW
BEGIN
    IF NEW.channel = 'ONLINE' AND NEW.status = 'COMPLETED' AND NEW.payment_status <> 'PAID'
        AND (OLD.channel <> NEW.channel OR OLD.status <> NEW.status OR OLD.payment_status <> NEW.payment_status) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Online orders must be paid before completion';
    END IF;
END$$

DELIMITER ;
