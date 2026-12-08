CREATE DATABASE IF NOT EXISTS repairad DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE repairad;

CREATE TABLE IF NOT EXISTS users (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  username      VARCHAR(50)  NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  role          VARCHAR(10)  NOT NULL COMMENT 'ADMIN | USER | VIEWER'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
ALTER TABLE users MODIFY role VARCHAR(10) NOT NULL COMMENT 'ADMIN | USER | VIEWER';

CREATE TABLE IF NOT EXISTS andon_cause (
  cause_id   INT PRIMARY KEY,
  cause_name VARCHAR(50) NOT NULL,
  sort_order INT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS andon_device (
  qr_name   VARCHAR(50) PRIMARY KEY,
  note      VARCHAR(200) NULL,
  is_active BIT(1) NOT NULL DEFAULT b'1'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS andon_asset (
  asset_code VARCHAR(50)  NOT NULL PRIMARY KEY,
  qr_name    VARCHAR(50)  NOT NULL,
  note       VARCHAR(200) NULL,
  is_active  BIT(1)       NOT NULL DEFAULT b'1',
  INDEX idx_asset_qr (qr_name),
  CONSTRAINT fk_asset_device FOREIGN KEY (qr_name) REFERENCES andon_device(qr_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS technician (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  emp_code   VARCHAR(30)  NOT NULL,
  full_name  VARCHAR(100) NOT NULL,
  department VARCHAR(100) NULL,
  job_title  VARCHAR(100) NULL,
  UNIQUE KEY uk_technician_emp_code (emp_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

SET @has = (SELECT COUNT(*) FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'technician' AND COLUMN_NAME = 'department');
SET @ddl = IF(@has = 0, 'ALTER TABLE technician ADD COLUMN department VARCHAR(100) NULL, ADD COLUMN job_title VARCHAR(100) NULL', 'SELECT 1');
PREPARE st FROM @ddl;
EXECUTE st;
DEALLOCATE PREPARE st;

CREATE TABLE IF NOT EXISTS repair_record (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  qr_name     VARCHAR(50)  NOT NULL,
  asset_code  VARCHAR(50)  NULL,
  cause_id    INT          NOT NULL,
  start_time  DATETIME(6)  NOT NULL,
  finish_time DATETIME(6)  NOT NULL,
  worker_name VARCHAR(100) NOT NULL,
  emp_code    VARCHAR(30)  NOT NULL,
  note        VARCHAR(500) NULL,
  created_at  DATETIME(6)  NULL,
  updated_at  DATETIME(6)  NULL,
  INDEX idx_rr_start (start_time),
  INDEX idx_rr_asset (asset_code),
  CONSTRAINT fk_rr_device FOREIGN KEY (qr_name)  REFERENCES andon_device(qr_name),
  CONSTRAINT fk_rr_asset  FOREIGN KEY (asset_code) REFERENCES andon_asset(asset_code),
  CONSTRAINT fk_rr_cause  FOREIGN KEY (cause_id) REFERENCES andon_cause(cause_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

SET @has = (SELECT COUNT(*) FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'repair_record' AND COLUMN_NAME = 'created_by');
SET @ddl = IF(@has > 0, 'ALTER TABLE repair_record DROP COLUMN created_by', 'SELECT 1');
PREPARE st FROM @ddl;
EXECUTE st;
DEALLOCATE PREPARE st;

INSERT IGNORE INTO andon_cause (cause_id, cause_name, sort_order) VALUES
  (1,'Machine',1),(2,'Leader',2),(3,'Material',3),(4,'Quality',4),(5,'Technical',5);

CREATE OR REPLACE VIEW v_repair AS
  SELECT r.id, r.qr_name, c.cause_name, r.start_time, r.finish_time,
         TIMESTAMPDIFF(MINUTE, r.start_time, r.finish_time) AS repair_minutes,
         r.worker_name, r.emp_code, r.note, r.asset_code
  FROM repair_record r JOIN andon_cause c ON c.cause_id = r.cause_id;

SET @seed = (SELECT COUNT(*) = 0 FROM repair_record);

INSERT IGNORE INTO andon_device (qr_name, note) VALUES
  ('a1m1', 'Thử nghiệm - 3 mã tài sản'),
  ('a1m2', 'Thử nghiệm - 1 mã tài sản'),
  ('a2m1', 'Thử nghiệm - không có mã tài sản'),
  ('b1m1', 'Thử nghiệm - 2 mã tài sản'),
  ('may1', 'Thử nghiệm - nhiều máy');

INSERT IGNORE INTO andon_asset (asset_code, qr_name, note) VALUES
  ('A1-001', 'a1m1', 'Máy may 1 kim'),
  ('A1-002', 'a1m1', 'Máy may 1 kim'),
  ('A1-003', 'a1m1', 'Máy vắt sổ'),
  ('A1-101', 'a1m2', 'Máy cắt'),
  ('B1-001', 'b1m1', 'Máy ép keo'),
  ('B1-002', 'b1m1', 'Máy dán đế'),
  ('S1-01', 'may1', 'Máy may 1 kim'),
  ('S1-02', 'may1', 'Máy may 1 kim'),
  ('S1-03', 'may1', 'Máy may 2 kim'),
  ('S1-04', 'may1', 'Máy vắt sổ');

SET @seed_tech = (SELECT COUNT(*) = 0 FROM technician);
INSERT INTO technician (emp_code, full_name, department, job_title)
SELECT t.* FROM (
  SELECT 'NV0101' AS emp_code, 'Nguyễn Văn Hùng' AS full_name, 'Bảo trì' AS department, 'Tổ trưởng' AS job_title
  UNION ALL SELECT 'NV0102', 'Trần Quốc Bảo', 'Bảo trì', 'Kỹ thuật viên'
  UNION ALL SELECT 'NV0103', 'Lê Minh Tuấn', 'Cơ khí', 'Kỹ thuật viên'
  UNION ALL SELECT 'NV0104', 'Phạm Đức Anh', 'Kỹ thuật', 'Kỹ sư'
  UNION ALL SELECT 'NV0105', 'Hoàng Văn Nam', 'Bảo trì', 'Thợ sửa chữa'
  UNION ALL SELECT 'NV0106', 'Vũ Thị Lan', 'Chất lượng', NULL
  UNION ALL SELECT 'NV0107', 'Đặng Văn Long', 'Cơ khí', 'Thợ sửa chữa'
  UNION ALL SELECT 'NV0108', 'Bùi Quang Huy', NULL, NULL
) t
WHERE @seed_tech = 1;

INSERT INTO repair_record (qr_name, asset_code, cause_id, start_time, finish_time, worker_name, emp_code, note, created_at, updated_at)
SELECT t.* FROM (
  SELECT 'a1m1' AS qr_name, 'A1-001' AS asset_code, 1 AS cause_id, '2026-11-02 08:15:00' AS start_time, '2026-11-02 08:45:00' AS finish_time, 'Nguyễn Văn Hùng' AS worker_name, 'NV0101' AS emp_code, 'Thay dây curoa' AS note, '2026-11-02 08:45:00' AS created_at, '2026-11-02 08:45:00' AS updated_at
  UNION ALL
  SELECT 'a1m1' AS qr_name, 'A1-002' AS asset_code, 3 AS cause_id, '2026-11-03 09:10:00' AS start_time, '2026-11-03 09:25:00' AS finish_time, 'Vũ Thị Lan' AS worker_name, 'NV0106' AS emp_code, 'Đổi lô nguyên liệu' AS note, '2026-11-03 09:25:00' AS created_at, '2026-11-03 09:25:00' AS updated_at
  UNION ALL
  SELECT 'a1m1' AS qr_name, 'A1-003' AS asset_code, 4 AS cause_id, '2026-11-04 14:05:00' AS start_time, '2026-11-04 14:35:00' AS finish_time, 'Bùi Quang Huy' AS worker_name, 'NV0108' AS emp_code, 'Kiểm tra lại mẫu' AS note, '2026-11-04 14:35:00' AS created_at, '2026-11-04 14:35:00' AS updated_at
  UNION ALL
  SELECT 'a1m2' AS qr_name, 'A1-101' AS asset_code, 1 AS cause_id, '2026-11-05 07:40:00' AS start_time, '2026-11-05 08:20:00' AS finish_time, 'Trần Quốc Bảo' AS worker_name, 'NV0102' AS emp_code, 'Thay cảm biến' AS note, '2026-11-05 08:20:00' AS created_at, '2026-11-05 08:20:00' AS updated_at
  UNION ALL
  SELECT 'a1m2' AS qr_name, 'A1-101' AS asset_code, 5 AS cause_id, '2026-11-05 13:30:00' AS start_time, '2026-11-05 13:40:00' AS finish_time, 'Phạm Đức Anh' AS worker_name, 'NV0104' AS emp_code, 'Cập nhật phần mềm' AS note, '2026-11-05 13:40:00' AS created_at, '2026-11-05 13:40:00' AS updated_at
  UNION ALL
  SELECT 'a2m1' AS qr_name, NULL AS asset_code, 2 AS cause_id, '2026-11-06 10:00:00' AS start_time, '2026-11-06 10:18:00' AS finish_time, 'Lê Minh Tuấn' AS worker_name, 'NV0103' AS emp_code, 'Điều chỉnh nhân sự' AS note, '2026-11-06 10:18:00' AS created_at, '2026-11-06 10:18:00' AS updated_at
  UNION ALL
  SELECT 'a2m1' AS qr_name, NULL AS asset_code, 3 AS cause_id, '2026-11-06 15:22:00' AS start_time, '2026-11-06 16:07:00' AS finish_time, 'Đặng Văn Long' AS worker_name, 'NV0107' AS emp_code, 'Thiếu nguyên liệu' AS note, '2026-11-06 16:07:00' AS created_at, '2026-11-06 16:07:00' AS updated_at
  UNION ALL
  SELECT 'b1m1' AS qr_name, 'B1-001' AS asset_code, 1 AS cause_id, '2026-11-09 08:02:00' AS start_time, '2026-11-09 08:32:00' AS finish_time, 'Hoàng Văn Nam' AS worker_name, 'NV0105' AS emp_code, 'Máy báo lỗi quá tải' AS note, '2026-11-09 08:32:00' AS created_at, '2026-11-09 08:32:00' AS updated_at
  UNION ALL
  SELECT 'b1m1' AS qr_name, 'B1-002' AS asset_code, 1 AS cause_id, '2026-11-09 11:15:00' AS start_time, '2026-11-09 12:15:00' AS finish_time, 'Nguyễn Văn Hùng' AS worker_name, 'NV0101' AS emp_code, NULL AS note, '2026-11-09 12:15:00' AS created_at, '2026-11-09 12:15:00' AS updated_at
  UNION ALL
  SELECT 'b1m1' AS qr_name, 'B1-001' AS asset_code, 4 AS cause_id, '2026-11-10 09:48:00' AS start_time, '2026-11-10 10:03:00' AS finish_time, 'Vũ Thị Lan' AS worker_name, 'NV0106' AS emp_code, 'Sản phẩm lỗi kích thước' AS note, '2026-11-10 10:03:00' AS created_at, '2026-11-10 10:03:00' AS updated_at
  UNION ALL
  SELECT 'b1m1' AS qr_name, 'B1-002' AS asset_code, 5 AS cause_id, '2026-11-10 16:10:00' AS start_time, '2026-11-10 16:55:00' AS finish_time, 'Phạm Đức Anh' AS worker_name, 'NV0104' AS emp_code, 'Hiệu chỉnh thông số' AS note, '2026-11-10 16:55:00' AS created_at, '2026-11-10 16:55:00' AS updated_at
  UNION ALL
  SELECT 'may1' AS qr_name, 'S1-02' AS asset_code, 1 AS cause_id, '2026-11-11 08:30:00' AS start_time, '2026-11-11 08:50:00' AS finish_time, 'Lê Minh Tuấn' AS worker_name, 'NV0103' AS emp_code, 'Chỉnh lại sức căng chỉ' AS note, '2026-11-11 08:50:00' AS created_at, '2026-11-11 08:50:00' AS updated_at
  UNION ALL
  SELECT 'may1' AS qr_name, 'S1-04' AS asset_code, 1 AS cause_id, '2026-11-11 13:45:00' AS start_time, '2026-11-11 14:30:00' AS finish_time, 'Đặng Văn Long' AS worker_name, 'NV0107' AS emp_code, 'Thay kim' AS note, '2026-11-11 14:30:00' AS created_at, '2026-11-11 14:30:00' AS updated_at
  UNION ALL
  SELECT 'may1' AS qr_name, 'S1-03' AS asset_code, 3 AS cause_id, '2026-11-12 09:05:00' AS start_time, '2026-11-12 09:20:00' AS finish_time, 'Bùi Quang Huy' AS worker_name, 'NV0108' AS emp_code, 'Chờ cấp vật tư' AS note, '2026-11-12 09:20:00' AS created_at, '2026-11-12 09:20:00' AS updated_at
  UNION ALL
  SELECT 'may1' AS qr_name, 'S1-01' AS asset_code, 2 AS cause_id, '2026-11-12 15:28:00' AS start_time, '2026-11-12 16:28:00' AS finish_time, 'Trần Quốc Bảo' AS worker_name, 'NV0102' AS emp_code, NULL AS note, '2026-11-12 16:28:00' AS created_at, '2026-11-12 16:28:00' AS updated_at
) t
WHERE @seed = 1;
