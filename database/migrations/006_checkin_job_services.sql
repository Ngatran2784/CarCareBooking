-- Apply after the shared foundation migrations. Additive; no existing data is changed.
USE carcare_db;
CREATE TABLE IF NOT EXISTS job_card_services (
 job_service_id INT AUTO_INCREMENT PRIMARY KEY,
 job_id INT NOT NULL,
 service_id INT NOT NULL,
 booking_service_id INT NULL,
 additional_request_id INT NULL,
 final_price DECIMAL(12,2) NOT NULL,
 status ENUM('PENDING','IN_PROGRESS','COMPLETED') NOT NULL DEFAULT 'PENDING',
 result TEXT NULL,
 completed_at DATETIME NULL,
 UNIQUE KEY uq_job_booking_service (booking_service_id),
 UNIQUE KEY uq_job_additional_request (additional_request_id),
 CONSTRAINT fk_jcs_job FOREIGN KEY (job_id) REFERENCES job_cards(job_id),
 CONSTRAINT fk_jcs_service FOREIGN KEY (service_id) REFERENCES services(service_id),
 CONSTRAINT fk_jcs_booking FOREIGN KEY (booking_service_id) REFERENCES booking_services(booking_service_id),
 CONSTRAINT fk_jcs_additional FOREIGN KEY (additional_request_id) REFERENCES additional_service_requests(request_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;