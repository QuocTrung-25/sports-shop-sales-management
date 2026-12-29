CREATE TABLE IF NOT EXISTS sepay_checkout_sessions (
    invoice VARCHAR(32) PRIMARY KEY,
    buyer_id VARCHAR(36) NOT NULL,
    total_amount DECIMAL(15, 2) NOT NULL,
    snapshot MEDIUMTEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
