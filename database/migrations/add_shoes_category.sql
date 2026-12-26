-- Run against an existing sport_store database.
ALTER TABLE products
    MODIFY COLUMN category ENUM('CLOTHING', 'BALL', 'EQUIPMENT', 'ACCESSORY', 'SHOES') NOT NULL;
