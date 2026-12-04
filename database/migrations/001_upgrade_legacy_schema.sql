-- =============================================================================
-- Migration 001: Nâng cấp CSDL CarCareBooking từ phiên bản cũ lên cấu trúc chuẩn
-- Dành riêng cho cơ sở dữ liệu ĐÃ TỒN TẠI (không mất dữ liệu, chạy lại an toàn).
-- Nếu cài đặt mới hoàn toàn, CHỈ cần chạy 01_schema.sql và 02_seed_data.sql.
-- =============================================================================

USE `carcare_db`;

SET NAMES utf8mb4;
SET CHARACTER SET utf8mb4;

-- 1. Bổ sung bảng token đặt lại mật khẩu nếu chưa có
CREATE TABLE IF NOT EXISTS `password_reset_tokens` (
    `token_id` INT AUTO_INCREMENT PRIMARY KEY,
    `user_id` INT NOT NULL,
    `token_hash` CHAR(64) NOT NULL UNIQUE,
    `expires_at` DATETIME NOT NULL,
    `used_at` DATETIME NULL,
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX `idx_prt_user` (`user_id`),
    CONSTRAINT `fk_prt_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Bổ sung bảng cấu hình vận hành xưởng và bảo toàn giá trị đã cấu hình
CREATE TABLE IF NOT EXISTS `operating_settings` (
    `setting_id` INT AUTO_INCREMENT PRIMARY KEY,
    `setting_key` VARCHAR(50) NOT NULL UNIQUE,
    `setting_value` VARCHAR(255) NOT NULL,
    `description` VARCHAR(255) NULL,
    `updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT IGNORE INTO `operating_settings` (`setting_key`, `setting_value`, `description`) VALUES
('OPENING_TIME', '07:30:00', 'Giờ mở cửa đón tiếp nhận xe hàng ngày'),
('CLOSING_TIME', '18:30:00', 'Giờ đóng cửa trung tâm chăm sóc xe'),
('BUFFER_MINUTES', '15', 'Thời gian đệm dọn vệ sinh khoang giữa 2 lượt dịch vụ (phút)'),
('SLOT_INTERVAL_MINUTES', '30', 'Khoảng cách giữa các khung giờ đặt hẹn (phút)'),
('MAX_ADVANCE_BOOKING_DAYS', '30', 'Số ngày tối đa cho phép khách đặt hẹn trước');

-- 3. Bổ sung bảng lịch nghỉ lễ / ngừng nhận xe
CREATE TABLE IF NOT EXISTS `holiday_schedules` (
    `holiday_id` INT AUTO_INCREMENT PRIMARY KEY,
    `holiday_date` DATE NOT NULL UNIQUE,
    `holiday_name` VARCHAR(100) NOT NULL,
    `is_closed` BOOLEAN NOT NULL DEFAULT TRUE,
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. Bổ sung bảng lịch bảo trì khoang dịch vụ
CREATE TABLE IF NOT EXISTS `bay_maintenance_schedules` (
    `maintenance_id` INT AUTO_INCREMENT PRIMARY KEY,
    `bay_id` INT NOT NULL,
    `start_time` DATETIME NOT NULL,
    `end_time` DATETIME NOT NULL,
    `reason` VARCHAR(255) NULL,
    `status` ENUM('SCHEDULED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED') NOT NULL DEFAULT 'SCHEDULED',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX `idx_bms_bay` (`bay_id`),
    INDEX `idx_bms_bay_time` (`bay_id`, `start_time`, `end_time`, `status`),
    CONSTRAINT `fk_bms_bay` FOREIGN KEY (`bay_id`) REFERENCES `service_bays` (`bay_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5. Bổ sung bảng chi tiết hạng mục hóa đơn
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

-- 6. Bổ sung bảng chi tiết hạng mục thẻ công việc (check-in / thi công / QC)
CREATE TABLE IF NOT EXISTS `job_card_services` (
    `job_service_id` INT AUTO_INCREMENT PRIMARY KEY,
    `job_id` INT NOT NULL,
    `service_id` INT NOT NULL,
    `booking_service_id` INT NULL,
    `additional_request_id` INT NULL,
    `final_price` DECIMAL(12,2) NOT NULL,
    `status` ENUM('PENDING', 'IN_PROGRESS', 'COMPLETED') NOT NULL DEFAULT 'PENDING',
    `result` TEXT NULL,
    `completed_at` DATETIME NULL,
    UNIQUE KEY `uq_job_booking_service` (`booking_service_id`),
    UNIQUE KEY `uq_job_additional_request` (`additional_request_id`),
    CONSTRAINT `fk_jcs_job` FOREIGN KEY (`job_id`) REFERENCES `job_cards` (`job_id`),
    CONSTRAINT `fk_jcs_service` FOREIGN KEY (`service_id`) REFERENCES `services` (`service_id`),
    CONSTRAINT `fk_jcs_booking` FOREIGN KEY (`booking_service_id`) REFERENCES `booking_services` (`booking_service_id`),
    CONSTRAINT `fk_jcs_additional` FOREIGN KEY (`additional_request_id`) REFERENCES `additional_service_requests` (`request_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 7. Chuẩn hóa danh mục loại phương tiện trên bảng vehicles
ALTER TABLE `vehicles`
    MODIFY COLUMN `vehicle_type` ENUM('SEDAN', 'SUV', 'CUV', 'MPV', 'HATCHBACK', 'PICKUP', 'OTHER', 'TRUCK', 'VAN') NOT NULL DEFAULT 'SEDAN';

-- 8. Bổ sung cột bay_type cho bảng services nếu chưa có
SET @has_bay_type := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'services' AND COLUMN_NAME = 'bay_type'
);
SET @sql_bay_type := IF(
    @has_bay_type = 0,
    'ALTER TABLE `services` ADD COLUMN `bay_type` ENUM(''WASHING'', ''DETAILING'', ''MECHANICAL'') NOT NULL DEFAULT ''WASHING'' AFTER `estimated_duration_minutes`, ADD INDEX `idx_srv_bay_type` (`bay_type`)',
    'SELECT ''services.bay_type exists'' AS info'
);
PREPARE stmt_bt FROM @sql_bay_type;
EXECUTE stmt_bt;
DEALLOCATE PREPARE stmt_bt;

-- Chỉ phân loại mặc định các dịch vụ mẫu 2..5 nếu vừa nâng cấp cột bay_type
UPDATE `services` SET `bay_type` = 'DETAILING' WHERE @has_bay_type = 0 AND `service_id` IN (2, 3, 4);
UPDATE `services` SET `bay_type` = 'MECHANICAL' WHERE @has_bay_type = 0 AND `service_id` = 5;

-- 9. Bổ sung các Index & Unique Key còn thiếu (an toàn idempotent)
SET @has_idx := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'bookings' AND INDEX_NAME = 'idx_bk_time_status');
SET @s := IF(@has_idx = 0, 'ALTER TABLE `bookings` ADD INDEX `idx_bk_time_status` (`booking_time`, `status`)', 'SELECT ''idx_bk_time_status exists'' AS info');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @has_idx := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'assignments' AND INDEX_NAME = 'idx_as_bay_time');
SET @s := IF(@has_idx = 0, 'ALTER TABLE `assignments` ADD INDEX `idx_as_bay_time` (`bay_id`, `start_time`, `estimated_end_time`, `status`)', 'SELECT ''idx_as_bay_time exists'' AS info');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @has_idx := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'assignments' AND INDEX_NAME = 'idx_as_tech_time');
SET @s := IF(@has_idx = 0, 'ALTER TABLE `assignments` ADD INDEX `idx_as_tech_time` (`technician_id`, `start_time`, `estimated_end_time`, `status`)', 'SELECT ''idx_as_tech_time exists'' AS info');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @has_idx := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'bay_maintenance_schedules' AND INDEX_NAME = 'idx_bms_bay_time');
SET @s := IF(@has_idx = 0, 'ALTER TABLE `bay_maintenance_schedules` ADD INDEX `idx_bms_bay_time` (`bay_id`, `start_time`, `end_time`, `status`)', 'SELECT ''idx_bms_bay_time exists'' AS info');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @has_idx := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'work_shifts' AND INDEX_NAME = 'idx_ws_staff_date');
SET @s := IF(@has_idx = 0, 'ALTER TABLE `work_shifts` ADD INDEX `idx_ws_staff_date` (`staff_id`, `shift_date`, `start_time`, `end_time`)', 'SELECT ''idx_ws_staff_date exists'' AS info');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @has_idx := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'job_cards' AND INDEX_NAME = 'idx_jc_status');
SET @s := IF(@has_idx = 0, 'ALTER TABLE `job_cards` ADD INDEX `idx_jc_status` (`status`)', 'SELECT ''idx_jc_status exists'' AS info');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @has_idx := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'invoices' AND INDEX_NAME = 'idx_inv_status');
SET @s := IF(@has_idx = 0, 'ALTER TABLE `invoices` ADD INDEX `idx_inv_status` (`status`)', 'SELECT ''idx_inv_status exists'' AS info');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @has_idx := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'payments' AND INDEX_NAME = 'idx_pay_inv_method');
SET @s := IF(@has_idx = 0, 'ALTER TABLE `payments` ADD INDEX `idx_pay_inv_method` (`invoice_id`, `payment_method`)', 'SELECT ''idx_pay_inv_method exists'' AS info');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @has_idx := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'payments' AND INDEX_NAME = 'uk_pay_tx_ref');
SET @s := IF(@has_idx = 0, 'ALTER TABLE `payments` ADD UNIQUE KEY `uk_pay_tx_ref` (`transaction_reference`)', 'SELECT ''uk_pay_tx_ref exists'' AS info');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @has_idx := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'booking_services' AND INDEX_NAME = 'uk_bs_booking_service');
SET @s := IF(@has_idx = 0, 'ALTER TABLE `booking_services` ADD UNIQUE KEY `uk_bs_booking_service` (`booking_id`, `service_id`)', 'SELECT ''uk_bs_booking_service exists'' AS info');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @has_idx := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'services' AND INDEX_NAME = 'idx_srv_status');
SET @s := IF(@has_idx = 0, 'ALTER TABLE `services` ADD INDEX `idx_srv_status` (`status`)', 'SELECT ''idx_srv_status exists'' AS info');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @has_idx := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'notifications' AND INDEX_NAME = 'idx_notif_user_read');
SET @s := IF(@has_idx = 0, 'ALTER TABLE `notifications` ADD INDEX `idx_notif_user_read` (`user_id`, `is_read`, `created_at`)', 'SELECT ''idx_notif_user_read exists'' AS info');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 10. Đồng bộ hồ sơ nhân sự (employees/staff) còn thiếu cho các tài khoản nội bộ
INSERT IGNORE INTO `staff` (`employee_id`, `user_id`, `position`, `experience_level`, `status`)
SELECT e.employee_id, u.user_id, COALESCE(e.position, 'Nhân sự xưởng'), 'Nhân sự chính thức', 'AVAILABLE'
FROM `users` u
JOIN `user_roles` ur ON ur.user_id = u.user_id
JOIN `roles` r ON r.role_id = ur.role_id
LEFT JOIN `employees` e ON e.user_id = u.user_id
WHERE r.role_name IN ('ADMIN', 'MANAGER', 'RECEPTIONIST', 'TECHNICIAN')
  AND NOT EXISTS (SELECT 1 FROM `staff` s WHERE s.user_id = u.user_id);
