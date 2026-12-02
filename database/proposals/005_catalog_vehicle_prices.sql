-- Chỉ chạy sau khi nhóm thống nhất migration. Không thay đổi giá booking đã chốt.
ALTER TABLE services ADD COLUMN category VARCHAR(100) NOT NULL DEFAULT 'Chăm sóc xe';
ALTER TABLE service_price_history ADD COLUMN vehicle_type VARCHAR(20) NULL;
CREATE TABLE service_vehicle_prices (
 service_id INT NOT NULL, vehicle_type VARCHAR(20) NOT NULL, price DECIMAL(12,2) NOT NULL,
 PRIMARY KEY(service_id,vehicle_type), FOREIGN KEY(service_id) REFERENCES services(service_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
