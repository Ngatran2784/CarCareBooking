-- =============================================================================
-- Migration 002: Bổ sung bảng Nhật ký hoạt động hệ thống (audit_logs)
-- Dành cho cơ sở dữ liệu đã tồn tại từ trước khi tích hợp module Audit Log.
-- An toàn, idempotent, không làm mất dữ liệu hiện có.
-- =============================================================================

USE `carcare_db`;

SET NAMES utf8mb4;
SET CHARACTER SET utf8mb4;

CREATE TABLE IF NOT EXISTS `audit_logs` (
    `audit_id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `actor_user_id` INT NULL,
    `actor_username` VARCHAR(50) NULL,
    `actor_role` VARCHAR(30) NOT NULL DEFAULT 'ANONYMOUS',
    `module_name` VARCHAR(50) NOT NULL,
    `action_name` VARCHAR(80) NOT NULL,
    `entity_type` VARCHAR(60) NULL,
    `entity_id` VARCHAR(64) NULL,
    `target_summary` VARCHAR(255) NULL,
    `old_value` LONGTEXT NULL,
    `new_value` LONGTEXT NULL,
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
