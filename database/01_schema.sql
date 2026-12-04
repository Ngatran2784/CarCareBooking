-- =============================================================================
-- Hệ thống Quản lý Đặt lịch và Điều phối Dịch vụ Chăm sóc Xe (CarCareBooking)
-- Tệp 01_schema.sql: Khởi tạo cơ sở dữ liệu và toàn bộ 32 bảng nghiệp vụ
-- Chuẩn MySQL 8.x / MariaDB, bộ mã utf8mb4_unicode_ci
-- LƯU Ý: Tệp này CHỈ chứa cấu trúc DDL (không chứa dữ liệu INSERT).
-- =============================================================================

CREATE DATABASE IF NOT EXISTS `carcare_db`
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE `carcare_db`;

SET NAMES utf8mb4;
SET CHARACTER SET utf8mb4;

-- =============================================================================
-- NHÓM 1: PHÂN QUYỀN, TÀI KHOẢN & BẢO MẬT XÁC THỰC
-- =============================================================================

-- 1. Danh mục vai trò người dùng hệ thống (ADMIN, MANAGER, RECEPTIONIST, TECHNICIAN, CUSTOMER)
CREATE TABLE IF NOT EXISTS `roles` (
    `role_id` INT AUTO_INCREMENT PRIMARY KEY COMMENT 'Khóa chính vai trò',
    `role_name` VARCHAR(50) NOT NULL UNIQUE COMMENT 'Mã vai trò chuẩn hóa viết hoa',
    `description` VARCHAR(255) NULL COMMENT 'Mô tả quyền hạn vai trò',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Tài khoản đăng nhập hệ thống (băm mật khẩu BCrypt, kiểm soát trạng thái ACTIVE/LOCKED/INACTIVE)
CREATE TABLE IF NOT EXISTS `users` (
    `user_id` INT AUTO_INCREMENT PRIMARY KEY COMMENT 'Khóa chính người dùng',
    `username` VARCHAR(50) NOT NULL UNIQUE COMMENT 'Tên đăng nhập duy nhất',
    `password_hash` VARCHAR(255) NOT NULL COMMENT 'Chuỗi băm mật khẩu BCrypt',
    `full_name` VARCHAR(100) NOT NULL COMMENT 'Họ và tên hiển thị',
    `email` VARCHAR(100) NOT NULL UNIQUE COMMENT 'Email liên hệ duy nhất',
    `phone` VARCHAR(20) NOT NULL UNIQUE COMMENT 'Số điện thoại duy nhất (10-11 chữ số)',
    `role_id` INT NULL COMMENT 'Vai trò chính mặc định',
    `status` ENUM('ACTIVE', 'INACTIVE', 'LOCKED') NOT NULL DEFAULT 'ACTIVE' COMMENT 'Trạng thái tài khoản',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT `fk_users_role` FOREIGN KEY (`role_id`) REFERENCES `roles` (`role_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. Bảng liên kết Tài khoản - Vai trò (hỗ trợ quan hệ N-N)
CREATE TABLE IF NOT EXISTS `user_roles` (
    `user_id` INT NOT NULL,
    `role_id` INT NOT NULL,
    PRIMARY KEY (`user_id`, `role_id`),
    CONSTRAINT `fk_ur_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE,
    CONSTRAINT `fk_ur_role` FOREIGN KEY (`role_id`) REFERENCES `roles` (`role_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. Token đặt lại mật khẩu dùng một lần có thời hạn (chỉ lưu mã băm SHA-256)
CREATE TABLE IF NOT EXISTS `password_reset_tokens` (
    `token_id` INT AUTO_INCREMENT PRIMARY KEY,
    `user_id` INT NOT NULL,
    `token_hash` CHAR(64) NOT NULL UNIQUE COMMENT 'Băm SHA-256 của token đặt lại mật khẩu',
    `expires_at` DATETIME NOT NULL COMMENT 'Thời điểm hết hạn token',
    `used_at` DATETIME NULL COMMENT 'Thời điểm đã sử dụng (NULL nghĩa là chưa dùng)',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX `idx_prt_user` (`user_id`),
    CONSTRAINT `fk_prt_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =============================================================================
-- NHÓM 2: KHÁCH HÀNG, PHƯƠNG TIỆN & NHÂN SỰ XƯỞNG
-- =============================================================================

-- 5. Hồ sơ khách hàng (có thể liên kết tài khoản đăng nhập hoặc khách vãng lai do lễ tân tạo)
CREATE TABLE IF NOT EXISTS `customers` (
    `customer_id` INT AUTO_INCREMENT PRIMARY KEY,
    `user_id` INT NULL UNIQUE COMMENT 'Tài khoản đăng nhập tương ứng (NULL nếu khách vãng lai)',
    `customer_code` VARCHAR(20) NULL UNIQUE COMMENT 'Mã khách hàng nội bộ',
    `full_name` VARCHAR(100) NOT NULL,
    `phone` VARCHAR(20) NOT NULL UNIQUE,
    `email` VARCHAR(100) NULL,
    `address` VARCHAR(255) NULL,
    `membership_level` ENUM('STANDARD', 'SILVER', 'GOLD', 'PLATINUM') NOT NULL DEFAULT 'STANDARD' COMMENT 'Hạng thành viên quyết định chiết khấu hóa đơn',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT `fk_customers_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 6. Phương tiện của khách hàng (một khách hàng có thể sở hữu nhiều xe)
CREATE TABLE IF NOT EXISTS `vehicles` (
    `vehicle_id` INT AUTO_INCREMENT PRIMARY KEY,
    `customer_id` INT NOT NULL,
    `license_plate` VARCHAR(20) NOT NULL UNIQUE COMMENT 'Biển số xe duy nhất trên hệ thống',
    `brand` VARCHAR(50) NOT NULL COMMENT 'Hãng sản xuất (Toyota, Mazda, VinFast...)',
    `model` VARCHAR(50) NOT NULL COMMENT 'Dòng xe',
    `year` INT NULL COMMENT 'Năm sản xuất',
    `color` VARCHAR(30) NULL,
    `vehicle_type` ENUM('SEDAN', 'SUV', 'CUV', 'MPV', 'HATCHBACK', 'PICKUP', 'OTHER', 'TRUCK', 'VAN') NOT NULL DEFAULT 'SEDAN',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT `fk_vehicles_customer` FOREIGN KEY (`customer_id`) REFERENCES `customers` (`customer_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 7. Hồ sơ hành chính nhân viên nội bộ
CREATE TABLE IF NOT EXISTS `employees` (
    `employee_id` INT AUTO_INCREMENT PRIMARY KEY,
    `user_id` INT NULL UNIQUE,
    `employee_code` VARCHAR(20) NOT NULL UNIQUE COMMENT 'Mã nhân viên duy nhất (VD: EMP-MGR01)',
    `full_name` VARCHAR(100) NOT NULL,
    `phone` VARCHAR(20) NOT NULL UNIQUE,
    `email` VARCHAR(100) NULL,
    `position` VARCHAR(50) NOT NULL COMMENT 'Chức danh công việc',
    `status` ENUM('ACTIVE', 'INACTIVE', 'OFF_DUTY') NOT NULL DEFAULT 'ACTIVE',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT `fk_employees_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 8. Hồ sơ nhân sự vận hành & kỹ thuật xưởng (tham gia ca làm việc, điều phối, kiểm tra xe, QC)
CREATE TABLE IF NOT EXISTS `staff` (
    `staff_id` INT AUTO_INCREMENT PRIMARY KEY,
    `employee_id` INT NULL,
    `user_id` INT NOT NULL UNIQUE,
    `position` VARCHAR(50) NOT NULL,
    `experience_level` VARCHAR(50) NULL COMMENT 'Cấp bậc tay nghề / kinh nghiệm',
    `status` ENUM('AVAILABLE', 'BUSY', 'OFF_DUTY') NOT NULL DEFAULT 'AVAILABLE',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT `fk_staff_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE,
    CONSTRAINT `fk_staff_employee` FOREIGN KEY (`employee_id`) REFERENCES `employees` (`employee_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =============================================================================
-- NHÓM 3: DANH MỤC DỊCH VỤ, BẢNG GIÁ, KHOANG DỊCH VỤ & CẤU HÌNH VẬN HÀNH
-- =============================================================================

-- 9. Danh mục dịch vụ & bảng giá niêm yết hiện hành (gắn với loại khoang tương thích)
CREATE TABLE IF NOT EXISTS `services` (
    `service_id` INT AUTO_INCREMENT PRIMARY KEY,
    `service_name` VARCHAR(100) NOT NULL,
    `description` TEXT NULL,
    `base_price` DECIMAL(12,2) NOT NULL COMMENT 'Giá niêm yết hiện tại (VNĐ)',
    `estimated_duration_minutes` INT NOT NULL DEFAULT 60 COMMENT 'Thời lượng thực hiện dự kiến (phút)',
    `bay_type` ENUM('WASHING', 'DETAILING', 'MECHANICAL') NOT NULL DEFAULT 'WASHING' COMMENT 'Loại khoang bắt buộc tương thích để đặt lịch & điều phối',
    `status` ENUM('ACTIVE', 'INACTIVE') NOT NULL DEFAULT 'ACTIVE',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX `idx_srv_status` (`status`),
    INDEX `idx_srv_bay_type` (`bay_type`),
    CONSTRAINT `chk_srv_price` CHECK (`base_price` >= 0),
    CONSTRAINT `chk_srv_duration` CHECK (`estimated_duration_minutes` > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 10. Lịch sử thay đổi bảng giá dịch vụ (ghi nhận bởi tầng ứng dụng trong cùng transaction đổi giá)
CREATE TABLE IF NOT EXISTS `service_price_history` (
    `history_id` INT AUTO_INCREMENT PRIMARY KEY,
    `service_id` INT NOT NULL,
    `old_price` DECIMAL(12,2) NOT NULL,
    `new_price` DECIMAL(12,2) NOT NULL,
    `effective_date` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `changed_by` INT NULL COMMENT 'Người thực hiện thay đổi giá',
    CONSTRAINT `fk_price_service` FOREIGN KEY (`service_id`) REFERENCES `services` (`service_id`) ON DELETE CASCADE,
    CONSTRAINT `fk_price_changed_by` FOREIGN KEY (`changed_by`) REFERENCES `users` (`user_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 11. Ma trận kỹ năng kỹ thuật viên theo từng dịch vụ
CREATE TABLE IF NOT EXISTS `technician_skills` (
    `skill_id` INT AUTO_INCREMENT PRIMARY KEY,
    `staff_id` INT NOT NULL,
    `service_id` INT NOT NULL,
    `proficiency_level` ENUM('BEGINNER', 'INTERMEDIATE', 'ADVANCED', 'EXPERT') NOT NULL DEFAULT 'INTERMEDIATE',
    UNIQUE KEY `uk_staff_service` (`staff_id`, `service_id`),
    CONSTRAINT `fk_skill_staff` FOREIGN KEY (`staff_id`) REFERENCES `staff` (`staff_id`) ON DELETE CASCADE,
    CONSTRAINT `fk_skill_service` FOREIGN KEY (`service_id`) REFERENCES `services` (`service_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 12. Ca làm việc của nhân sự kỹ thuật theo ngày
CREATE TABLE IF NOT EXISTS `work_shifts` (
    `shift_id` INT AUTO_INCREMENT PRIMARY KEY,
    `staff_id` INT NOT NULL,
    `shift_date` DATE NOT NULL,
    `start_time` TIME NOT NULL,
    `end_time` TIME NOT NULL,
    `status` ENUM('SCHEDULED', 'ATTENDED', 'ABSENT') NOT NULL DEFAULT 'SCHEDULED',
    INDEX `idx_ws_staff_date` (`staff_id`, `shift_date`, `start_time`, `end_time`),
    CONSTRAINT `fk_shift_staff` FOREIGN KEY (`staff_id`) REFERENCES `staff` (`staff_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 13. Khoang / Cầu dịch vụ vật lý tại xưởng
CREATE TABLE IF NOT EXISTS `service_bays` (
    `bay_id` INT AUTO_INCREMENT PRIMARY KEY,
    `bay_name` VARCHAR(50) NOT NULL UNIQUE,
    `bay_type` VARCHAR(50) NOT NULL DEFAULT 'WASHING' COMMENT 'Nhóm khoang: WASHING, DETAILING, MECHANICAL',
    `status` ENUM('AVAILABLE', 'OCCUPIED', 'MAINTENANCE') NOT NULL DEFAULT 'AVAILABLE',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 14. Lịch bảo trì khoang dịch vụ (tự động trừ sức chứa khi đặt lịch & điều phối)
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

-- 15. Cấu hình tham số vận hành xưởng (giờ mở/đóng cửa, thời gian đệm, khoảng khung giờ)
CREATE TABLE IF NOT EXISTS `operating_settings` (
    `setting_id` INT AUTO_INCREMENT PRIMARY KEY,
    `setting_key` VARCHAR(50) NOT NULL UNIQUE,
    `setting_value` VARCHAR(255) NOT NULL,
    `description` VARCHAR(255) NULL,
    `updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 16. Lịch nghỉ lễ / ngày xưởng ngừng nhận lịch
CREATE TABLE IF NOT EXISTS `holiday_schedules` (
    `holiday_id` INT AUTO_INCREMENT PRIMARY KEY,
    `holiday_date` DATE NOT NULL UNIQUE,
    `holiday_name` VARCHAR(100) NOT NULL,
    `is_closed` BOOLEAN NOT NULL DEFAULT TRUE,
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =============================================================================
-- NHÓM 4: ĐẶT LỊCH HẸN & ĐIỀU PHỐI KHOANG - KỸ THUẬT VIÊN
-- =============================================================================

-- 17. Phiếu đặt lịch chăm sóc xe
CREATE TABLE IF NOT EXISTS `bookings` (
    `booking_id` INT AUTO_INCREMENT PRIMARY KEY,
    `booking_code` VARCHAR(20) NOT NULL UNIQUE COMMENT 'Mã lịch hẹn hiển thị (VD: BKC100001)',
    `customer_id` INT NOT NULL,
    `vehicle_id` INT NOT NULL,
    `booking_time` DATETIME NOT NULL COMMENT 'Thời điểm hẹn bắt đầu công đoạn đầu tiên',
    `status` ENUM('PENDING', 'CONFIRMED', 'CHECKED_IN', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED') NOT NULL DEFAULT 'PENDING',
    `notes` TEXT NULL,
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX `idx_bk_time_status` (`booking_time`, `status`),
    CONSTRAINT `fk_bookings_customer` FOREIGN KEY (`customer_id`) REFERENCES `customers` (`customer_id`),
    CONSTRAINT `fk_bookings_vehicle` FOREIGN KEY (`vehicle_id`) REFERENCES `vehicles` (`vehicle_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 18. Chi tiết dịch vụ thuộc lịch hẹn (lưu cứng đơn giá tại thời điểm đặt lịch)
CREATE TABLE IF NOT EXISTS `booking_services` (
    `booking_service_id` INT AUTO_INCREMENT PRIMARY KEY,
    `booking_id` INT NOT NULL,
    `service_id` INT NOT NULL,
    `price` DECIMAL(12,2) NOT NULL COMMENT 'Giá dịch vụ được chốt tại thời điểm đặt lịch',
    `notes` VARCHAR(255) NULL,
    UNIQUE KEY `uk_bs_booking_service` (`booking_id`, `service_id`),
    CONSTRAINT `fk_bs_booking` FOREIGN KEY (`booking_id`) REFERENCES `bookings` (`booking_id`) ON DELETE CASCADE,
    CONSTRAINT `fk_bs_service` FOREIGN KEY (`service_id`) REFERENCES `services` (`service_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 19. Lịch sử chuyển đổi trạng thái & đổi giờ của lịch hẹn
CREATE TABLE IF NOT EXISTS `booking_history` (
    `history_id` INT AUTO_INCREMENT PRIMARY KEY,
    `booking_id` INT NOT NULL,
    `previous_status` VARCHAR(50) NULL,
    `new_status` VARCHAR(50) NOT NULL,
    `changed_by` INT NULL,
    `change_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `comment` TEXT NULL,
    CONSTRAINT `fk_bh_booking` FOREIGN KEY (`booking_id`) REFERENCES `bookings` (`booking_id`) ON DELETE CASCADE,
    CONSTRAINT `fk_bh_changed_by` FOREIGN KEY (`changed_by`) REFERENCES `users` (`user_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 20. Phân công điều phối khoang và kỹ thuật viên theo từng công đoạn
CREATE TABLE IF NOT EXISTS `assignments` (
    `assignment_id` INT AUTO_INCREMENT PRIMARY KEY,
    `booking_id` INT NOT NULL,
    `bay_id` INT NOT NULL,
    `technician_id` INT NOT NULL COMMENT 'Tham chiếu staff_id của kỹ thuật viên phụ trách',
    `start_time` DATETIME NOT NULL,
    `estimated_end_time` DATETIME NOT NULL,
    `actual_end_time` DATETIME NULL,
    `status` ENUM('ASSIGNED', 'IN_PROGRESS', 'COMPLETED', 'REASSIGNED') NOT NULL DEFAULT 'ASSIGNED',
    INDEX `idx_as_bay_time` (`bay_id`, `start_time`, `estimated_end_time`, `status`),
    INDEX `idx_as_tech_time` (`technician_id`, `start_time`, `estimated_end_time`, `status`),
    CONSTRAINT `fk_as_booking` FOREIGN KEY (`booking_id`) REFERENCES `bookings` (`booking_id`),
    CONSTRAINT `fk_as_bay` FOREIGN KEY (`bay_id`) REFERENCES `service_bays` (`bay_id`),
    CONSTRAINT `fk_as_tech` FOREIGN KEY (`technician_id`) REFERENCES `staff` (`staff_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =============================================================================
-- NHÓM 5: TIẾP NHẬN XE, THẺ CÔNG VIỆC & KIỂM ĐỊNH CHẤT LƯỢNG (QC)
-- =============================================================================

-- 21. Thẻ công việc thực thi tại xưởng (Job Card - 1:1 với Booking đã check-in)
CREATE TABLE IF NOT EXISTS `job_cards` (
    `job_id` INT AUTO_INCREMENT PRIMARY KEY,
    `booking_id` INT NOT NULL UNIQUE,
    `assignment_id` INT NULL COMMENT 'Phân công đang hoạt động chính của thẻ công việc',
    `status` ENUM('CREATED', 'INSPECTING', 'IN_SERVICE', 'QC_PENDING', 'QC_PASSED', 'DONE') NOT NULL DEFAULT 'CREATED',
    `start_time` DATETIME NULL,
    `completed_time` DATETIME NULL,
    `notes` TEXT NULL,
    INDEX `idx_jc_status` (`status`),
    CONSTRAINT `fk_job_booking` FOREIGN KEY (`booking_id`) REFERENCES `bookings` (`booking_id`),
    CONSTRAINT `fk_job_assignment` FOREIGN KEY (`assignment_id`) REFERENCES `assignments` (`assignment_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 22. Biên bản kiểm tra hiện trạng xe khi tiếp nhận (check-in)
CREATE TABLE IF NOT EXISTS `vehicle_inspections` (
    `inspection_id` INT AUTO_INCREMENT PRIMARY KEY,
    `job_id` INT NOT NULL,
    `inspector_id` INT NOT NULL COMMENT 'Tham chiếu staff_id của người lập biên bản',
    `odometer_km` INT NULL,
    `fuel_level` VARCHAR(20) NULL,
    `exterior_condition` TEXT NULL,
    `belongings` TEXT NULL COMMENT 'Tư trang khách để lại trên xe',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT `fk_vi_job` FOREIGN KEY (`job_id`) REFERENCES `job_cards` (`job_id`),
    CONSTRAINT `fk_vi_inspector` FOREIGN KEY (`inspector_id`) REFERENCES `staff` (`staff_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 23. Hình ảnh hiện trạng xe kèm theo biên bản kiểm tra
CREATE TABLE IF NOT EXISTS `inspection_photos` (
    `photo_id` INT AUTO_INCREMENT PRIMARY KEY,
    `inspection_id` INT NOT NULL,
    `photo_url` VARCHAR(255) NOT NULL,
    `caption` VARCHAR(255) NULL,
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT `fk_photo_insp` FOREIGN KEY (`inspection_id`) REFERENCES `vehicle_inspections` (`inspection_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 24. Yêu cầu dịch vụ phát sinh cần khách hàng phê duyệt trước khi thi công & tính tiền
CREATE TABLE IF NOT EXISTS `additional_service_requests` (
    `request_id` INT AUTO_INCREMENT PRIMARY KEY,
    `job_id` INT NOT NULL,
    `service_id` INT NOT NULL,
    `reason` TEXT NOT NULL,
    `estimated_cost` DECIMAL(12,2) NOT NULL,
    `customer_approved` ENUM('PENDING', 'APPROVED', 'REJECTED') NOT NULL DEFAULT 'PENDING',
    `approval_time` DATETIME NULL,
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT `fk_asr_job` FOREIGN KEY (`job_id`) REFERENCES `job_cards` (`job_id`),
    CONSTRAINT `fk_asr_service` FOREIGN KEY (`service_id`) REFERENCES `services` (`service_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 25. Chi tiết từng hạng mục thực thi trong thẻ công việc (gồm dịch vụ đặt trước và phát sinh đã duyệt)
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

-- 26. Phiếu nghiệm thu chất lượng (QC - không cho phép kỹ thuật viên tự kiểm định bài làm của chính mình)
CREATE TABLE IF NOT EXISTS `quality_checks` (
    `qc_id` INT AUTO_INCREMENT PRIMARY KEY,
    `job_id` INT NOT NULL,
    `checker_id` INT NOT NULL COMMENT 'Tham chiếu staff_id của người kiểm định (phải khác thợ thi công)',
    `status` ENUM('PASSED', 'FAILED', 'REWORK_REQUIRED') NOT NULL DEFAULT 'PASSED',
    `checklist_result` TEXT NULL,
    `notes` TEXT NULL,
    `checked_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT `fk_qc_job` FOREIGN KEY (`job_id`) REFERENCES `job_cards` (`job_id`),
    CONSTRAINT `fk_qc_checker` FOREIGN KEY (`checker_id`) REFERENCES `staff` (`staff_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =============================================================================
-- NHÓM 6: HÓA ĐƠN, THANH TOÁN & ĐÁNH GIÁ KHÁCH HÀNG
-- =============================================================================

-- 27. Hóa đơn thanh toán quyết toán (1:1 với Booking đã đạt QC)
CREATE TABLE IF NOT EXISTS `invoices` (
    `invoice_id` INT AUTO_INCREMENT PRIMARY KEY,
    `booking_id` INT NOT NULL UNIQUE,
    `subtotal` DECIMAL(12,2) NOT NULL DEFAULT 0.00 COMMENT 'Tổng tiền dịch vụ trước giảm giá & VAT',
    `discount_amount` DECIMAL(12,2) NOT NULL DEFAULT 0.00 COMMENT 'Chiết khấu theo hạng thành viên',
    `tax_amount` DECIMAL(12,2) NOT NULL DEFAULT 0.00 COMMENT 'Thuế VAT sau chiết khấu',
    `total_amount` DECIMAL(12,2) NOT NULL DEFAULT 0.00 COMMENT 'Tổng tiền khách phải thanh toán',
    `status` ENUM('UNPAID', 'PARTIALLY_PAID', 'PAID', 'CANCELLED') NOT NULL DEFAULT 'UNPAID',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX `idx_inv_status` (`status`),
    CONSTRAINT `fk_inv_booking` FOREIGN KEY (`booking_id`) REFERENCES `bookings` (`booking_id`),
    CONSTRAINT `chk_inv_amounts` CHECK (`subtotal` >= 0 AND `discount_amount` >= 0 AND `tax_amount` >= 0 AND `total_amount` >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 28. Chi tiết từng dòng hạng mục trên hóa đơn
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

-- 29. Lịch sử giao dịch thu tiền theo hóa đơn (chống trùng mã giao dịch qua uk_pay_tx_ref)
CREATE TABLE IF NOT EXISTS `payments` (
    `payment_id` INT AUTO_INCREMENT PRIMARY KEY,
    `invoice_id` INT NOT NULL,
    `payment_method` ENUM('CASH', 'CREDIT_CARD', 'BANK_TRANSFER', 'E_WALLET') NOT NULL,
    `amount` DECIMAL(12,2) NOT NULL,
    `transaction_reference` VARCHAR(100) NULL COMMENT 'Mã tham chiếu ngân hàng / thẻ / ví điện tử (duy nhất nếu có)',
    `paid_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY `uk_pay_tx_ref` (`transaction_reference`),
    INDEX `idx_pay_inv_method` (`invoice_id`, `payment_method`),
    CONSTRAINT `fk_pay_invoice` FOREIGN KEY (`invoice_id`) REFERENCES `invoices` (`invoice_id`),
    CONSTRAINT `chk_pay_amount` CHECK (`amount` > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 30. Đánh giá của khách hàng sau khi bàn giao xe & thanh toán đầy đủ
CREATE TABLE IF NOT EXISTS `reviews` (
    `review_id` INT AUTO_INCREMENT PRIMARY KEY,
    `booking_id` INT NOT NULL UNIQUE,
    `customer_id` INT NOT NULL,
    `rating` TINYINT NOT NULL CHECK (`rating` BETWEEN 1 AND 5),
    `comment` TEXT NULL,
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT `fk_rev_booking` FOREIGN KEY (`booking_id`) REFERENCES `bookings` (`booking_id`),
    CONSTRAINT `fk_rev_customer` FOREIGN KEY (`customer_id`) REFERENCES `customers` (`customer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =============================================================================
-- NHÓM 7: THÔNG BÁO & NHẬT KÝ HOẠT ĐỘNG HỆ THỐNG (AUDIT LOG)
-- =============================================================================

-- 31. Thông báo tới người dùng trong hệ thống
CREATE TABLE IF NOT EXISTS `notifications` (
    `notification_id` INT AUTO_INCREMENT PRIMARY KEY,
    `user_id` INT NOT NULL,
    `title` VARCHAR(150) NOT NULL,
    `message` TEXT NOT NULL,
    `is_read` BOOLEAN NOT NULL DEFAULT FALSE,
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX `idx_notif_user_read` (`user_id`, `is_read`, `created_at` DESC),
    CONSTRAINT `fk_notif_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 32. Nhật ký hoạt động tập trung (Audit Log) cho cả 5 tác nhân (bất biến từ giao diện web)
CREATE TABLE IF NOT EXISTS `audit_logs` (
    `audit_id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `actor_user_id` INT NULL COMMENT 'Khóa ngoại tới người thực hiện (NULL nếu ẩn danh/đăng nhập sai)',
    `actor_username` VARCHAR(50) NULL,
    `actor_role` VARCHAR(30) NOT NULL DEFAULT 'ANONYMOUS',
    `module_name` VARCHAR(50) NOT NULL COMMENT 'Phân hệ: AUTH, USER, CUSTOMER, VEHICLE, SERVICE, BAY, OPERATIONS, BOOKING, DISPATCH, WORK_ORDER, BILLING, REVIEW',
    `action_name` VARCHAR(80) NOT NULL COMMENT 'Hành động cụ thể: LOGIN, LOGIN_FAILED, PRICE_CHANGE, HANDOVER...',
    `entity_type` VARCHAR(60) NULL,
    `entity_id` VARCHAR(64) NULL,
    `target_summary` VARCHAR(255) NULL,
    `old_value` LONGTEXT NULL COMMENT 'Ảnh chụp JSON giá trị trước thay đổi (đã lọc dữ liệu nhạy cảm)',
    `new_value` LONGTEXT NULL COMMENT 'Ảnh chụp JSON giá trị sau thay đổi (đã lọc dữ liệu nhạy cảm)',
    `status` ENUM('SUCCESS', 'FAILED') NOT NULL DEFAULT 'SUCCESS',
    `error_message` VARCHAR(500) NULL,
    `ip_address` VARCHAR(64) NULL,
    `user_agent` VARCHAR(255) NULL,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX `idx_al_created` (`created_at` DESC),
    INDEX `idx_al_actor_user` (`actor_user_id`, `created_at` DESC),
    INDEX `idx_al_actor_username` (`actor_username`, `created_at` DESC),
    INDEX `idx_al_role_module` (`actor_role`, `module_name`, `created_at` DESC),
    INDEX `idx_al_action_status` (`action_name`, `status`, `created_at` DESC),
    INDEX `idx_al_entity` (`entity_type`, `entity_id`),
    CONSTRAINT `fk_al_actor_user` FOREIGN KEY (`actor_user_id`) REFERENCES `users` (`user_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
