-- Chuẩn hóa mã của dữ liệu mẫu cũ. Các liên kết vẫn dùng khóa chính số.
-- Chạy bằng mysql ở chế độ mặc định (dừng khi lỗi), sau khi sao lưu.
USE `carcare_db`;
SET NAMES utf8mb4 COLLATE utf8mb4_unicode_ci;
START TRANSACTION;

UPDATE customers
SET customer_code = CONCAT('CCB-KH-', SUBSTRING(customer_code, 9)),
    updated_at = updated_at
WHERE customer_code REGEXP '^DEMO-KH-[0-9]{3}$';

-- Đồng bộ thông báo mẫu đã phát hành. Nhật ký lịch sử giữ nguyên giá trị gốc.
UPDATE notifications n
JOIN bookings b ON n.message LIKE CONCAT('%', b.booking_code, '%')
SET n.message = REPLACE(n.message, b.booking_code, CONCAT('CCB-LH-', SUBSTRING(b.booking_code, 10)))
WHERE b.booking_code REGEXP '^DEMO-CCB-[0-9]{3}$'
  AND n.title IN ('Lịch hẹn mẫu', 'Điều phối xưởng', 'Theo dõi bàn giao', 'Phân công công việc');

UPDATE bookings
SET booking_code = CONCAT('CCB-LH-', SUBSTRING(booking_code, 10)),
    updated_at = updated_at
WHERE booking_code REGEXP '^DEMO-CCB-[0-9]{3}$';

UPDATE payments
SET transaction_reference = CONCAT('CCB-TT-', SUBSTRING(transaction_reference, 13))
WHERE transaction_reference REGEXP '^DEMO-CCB-TT-[0-9]{3}-[12]$';

COMMIT;
