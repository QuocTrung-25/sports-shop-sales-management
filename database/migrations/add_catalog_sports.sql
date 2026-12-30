-- Bổ sung các môn cho cơ sở dữ liệu sport_store hiện có.
SET NAMES utf8mb4;

INSERT INTO sports (name) VALUES
    ('Bóng đá'), ('Bóng rổ'), ('Bóng chuyền'), ('Cầu lông'), ('Tennis'), ('Pickleball')
ON DUPLICATE KEY UPDATE id = sports.id;
