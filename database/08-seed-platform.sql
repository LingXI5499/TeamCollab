-- 08-seed-platform.sql
-- 平台管理员与套餐
USE teamtask;
SET NAMES utf8mb4;

INSERT INTO platform_user (id, username, password_hash, nickname, status)
VALUES (1, 'admin', '$2b$10$utfzAL15MjNM2i/B9wAOqe8XEoJFEaiA9ddlA02AkpDHy8ZuZG/2C', '平台管理员', 1)
ON DUPLICATE KEY UPDATE password_hash = VALUES(password_hash), nickname = VALUES(nickname), status = 1;

INSERT INTO tenant_package (id, code, name, price_month, price_year, seat_limit, project_limit, storage_limit_mb, description, status, sort)
VALUES
    (1, 'TRIAL',     '试用版',   0.00,   0.00,    5,  3,   1024,  '7 天全功能试用，适合快速体验', 1, 1),
    (2, 'STARTER',   'Starter', 99.00,  999.00,  10, 5,   5120,  '小团队起步套餐', 1, 2),
    (3, 'TEAM',      'Team',    199.00, 1999.00, 20, 15,  10240, '成长型团队套餐', 1, 3),
    (4, 'BUSINESS',  'Business',299.00, 2999.00, 25, 30,  51200, '中大型团队套餐，含完整协作能力', 1, 4),
    (5, 'ENTERPRISE','Enterprise', 599.00, 5999.00, 100, 100, 204800, '企业版，适合多部门协作', 1, 5)
ON DUPLICATE KEY UPDATE
    name = VALUES(name), price_month = VALUES(price_month), price_year = VALUES(price_year),
    seat_limit = VALUES(seat_limit), project_limit = VALUES(project_limit),
    storage_limit_mb = VALUES(storage_limit_mb), description = VALUES(description), status = 1;
