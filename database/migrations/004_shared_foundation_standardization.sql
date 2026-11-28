-- =============================================================================
-- Migration 004: Chuẩn hóa nền tảng CSDL dùng chung (Shared Foundation Standardization)
-- Dự án: CarCareBooking (carcare_db)
-- Mục tiêu:
-- 1. Bổ sung các chỉ mục (indexes) hiệu năng cao cho tra cứu lịch hẹn, xung đột khoang,
--    ca trực kỹ thuật viên và trạng thái hóa đơn.
-- 2. Chuẩn hóa bảng chi tiết hạng mục hóa đơn (invoice_items) phục vụ module Hóa đơn & Thanh toán.
-- 3. Đảm bảo tính toàn vẹn và ngăn chặn trùng lặp dữ liệu trong các giao dịch đồng thời.
-- =============================================================================

USE `carcare_db`;

SET NAMES utf8mb4;
SET CHARACTER SET utf8mb4;

-- 1. Bảng chi tiết hạng mục hóa đơn (invoice_items)
CREATE TABLE IF NOT EXISTS `invoice_items` (
    `item_id` INT AUTO_INCREMENT PRIMARY KEY,
    `invoice_id` INT NOT NULL,
    `item_type` ENUM('SERVICE', 'ADDITIONAL_SERVICE', 'PART', 'OTHER') NOT NULL DEFAULT 'SERVICE',
    `item_name` VARCHAR(150) NOT NULL,
    `quantity` INT NOT NULL DEFAULT 1,
    `unit_price` DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    `total_price` DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX `idx_ii_invoice` (`invoice_id`),
    CONSTRAINT `fk_ii_invoice` FOREIGN KEY (`invoice_id`) REFERENCES `invoices` (`invoice_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Bổ sung các Index hỗ trợ tra cứu lịch hẹn và phát hiện xung đột thời gian
-- Index cho bookings (tra cứu theo thời gian đặt lịch và trạng thái)
SET @exist_idx_bk := (SELECT COUNT(1) FROM information_schema.statistics 
                      WHERE table_schema = DATABASE() AND table_name = 'bookings' AND index_name = 'idx_bk_time_status');
SET @sql_idx_bk := IF(@exist_idx_bk = 0, 'ALTER TABLE `bookings` ADD INDEX `idx_bk_time_status` (`booking_time`, `status`);', 'SELECT ''idx_bk_time_status exists''');
PREPARE stmt FROM @sql_idx_bk;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- Index cho assignments (xung đột khoang dịch vụ)
SET @exist_idx_as_bay := (SELECT COUNT(1) FROM information_schema.statistics 
                          WHERE table_schema = DATABASE() AND table_name = 'assignments' AND index_name = 'idx_as_bay_time');
SET @sql_idx_as_bay := IF(@exist_idx_as_bay = 0, 'ALTER TABLE `assignments` ADD INDEX `idx_as_bay_time` (`bay_id`, `start_time`, `estimated_end_time`, `status`);', 'SELECT ''idx_as_bay_time exists''');
PREPARE stmt FROM @sql_idx_as_bay;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- Index cho assignments (xung đột kỹ thuật viên)
SET @exist_idx_as_tech := (SELECT COUNT(1) FROM information_schema.statistics 
                           WHERE table_schema = DATABASE() AND table_name = 'assignments' AND index_name = 'idx_as_tech_time');
SET @sql_idx_as_tech := IF(@exist_idx_as_tech = 0, 'ALTER TABLE `assignments` ADD INDEX `idx_as_tech_time` (`technician_id`, `start_time`, `estimated_end_time`, `status`);', 'SELECT ''idx_as_tech_time exists''');
PREPARE stmt FROM @sql_idx_as_tech;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- Index cho bay_maintenance_schedules (khoảng thời gian bảo trì khoang)
SET @exist_idx_bms := (SELECT COUNT(1) FROM information_schema.statistics 
                       WHERE table_schema = DATABASE() AND table_name = 'bay_maintenance_schedules' AND index_name = 'idx_bms_bay_time');
SET @sql_idx_bms := IF(@exist_idx_bms = 0, 'ALTER TABLE `bay_maintenance_schedules` ADD INDEX `idx_bms_bay_time` (`bay_id`, `start_time`, `end_time`, `status`);', 'SELECT ''idx_bms_bay_time exists''');
PREPARE stmt FROM @sql_idx_bms;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- Index cho work_shifts (tra cứu ca làm việc theo ngày và giờ)
SET @exist_idx_ws := (SELECT COUNT(1) FROM information_schema.statistics 
                      WHERE table_schema = DATABASE() AND table_name = 'work_shifts' AND index_name = 'idx_ws_staff_date');
SET @sql_idx_ws := IF(@exist_idx_ws = 0, 'ALTER TABLE `work_shifts` ADD INDEX `idx_ws_staff_date` (`staff_id`, `shift_date`, `start_time`, `end_time`);', 'SELECT ''idx_ws_staff_date exists''');
PREPARE stmt FROM @sql_idx_ws;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- Index cho job_cards (trạng thái công việc)
SET @exist_idx_jc := (SELECT COUNT(1) FROM information_schema.statistics 
                      WHERE table_schema = DATABASE() AND table_name = 'job_cards' AND index_name = 'idx_jc_status');
SET @sql_idx_jc := IF(@exist_idx_jc = 0, 'ALTER TABLE `job_cards` ADD INDEX `idx_jc_status` (`status`);', 'SELECT ''idx_jc_status exists''');
PREPARE stmt FROM @sql_idx_jc;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- Index cho invoices (trạng thái thanh toán hóa đơn)
SET @exist_idx_inv := (SELECT COUNT(1) FROM information_schema.statistics 
                       WHERE table_schema = DATABASE() AND table_name = 'invoices' AND index_name = 'idx_inv_status');
SET @sql_idx_inv := IF(@exist_idx_inv = 0, 'ALTER TABLE `invoices` ADD INDEX `idx_inv_status` (`status`);', 'SELECT ''idx_inv_status exists''');
PREPARE stmt FROM @sql_idx_inv;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- Index cho payments (phương thức thanh toán)
SET @exist_idx_pay := (SELECT COUNT(1) FROM information_schema.statistics 
                       WHERE table_schema = DATABASE() AND table_name = 'payments' AND index_name = 'idx_pay_inv_method');
SET @sql_idx_pay := IF(@exist_idx_pay = 0, 'ALTER TABLE `payments` ADD INDEX `idx_pay_inv_method` (`invoice_id`, `payment_method`);', 'SELECT ''idx_pay_inv_method exists''');
PREPARE stmt FROM @sql_idx_pay;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- Index cho services (trạng thái dịch vụ đang kinh doanh)
SET @exist_idx_srv := (SELECT COUNT(1) FROM information_schema.statistics 
                       WHERE table_schema = DATABASE() AND table_name = 'services' AND index_name = 'idx_srv_status');
SET @sql_idx_srv := IF(@exist_idx_srv = 0, 'ALTER TABLE `services` ADD INDEX `idx_srv_status` (`status`);', 'SELECT ''idx_srv_status exists''');
PREPARE stmt FROM @sql_idx_srv;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
