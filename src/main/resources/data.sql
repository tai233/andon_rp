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

INSERT IGNORE INTO andon_cause (cause_id, cause_name, sort_order) VALUES
  (1,'Machine',1),(2,'Leader',2),(3,'Material',3),(4,'Quality',4),(5,'Technical',5);

CREATE OR REPLACE VIEW v_repair AS
  SELECT r.id, r.qr_name, c.cause_name, r.start_time, r.finish_time,
         TIMESTAMPDIFF(MINUTE, r.start_time, r.finish_time) AS repair_minutes,
         r.worker_name, r.emp_code, r.note, r.asset_code
  FROM repair_record r JOIN andon_cause c ON c.cause_id = r.cause_id;
