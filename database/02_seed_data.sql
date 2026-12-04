-- Dữ liệu trình diễn. Chạy sau 01_schema.sql và sao lưu trước khi nạp vào CSDL đang dùng.
-- Chạy mặc định vào carcare_db. Khi kiểm thử, thay riêng dòng USE bằng tên CSDL thử.
-- Mã CCB-LH nhận diện đợt nạp. Bộ lọc nhận diện cả mã mẫu từ phiên bản trước.
USE `carcare_db`;
SET NAMES utf8mb4 COLLATE utf8mb4_unicode_ci;

SELECT GET_LOCK(CONCAT(DATABASE(), ':ccb-seed'), 30) INTO @seed_lock;
SET @seed_day = CURDATE(), @seed_now = NOW();
START TRANSACTION;

-- Vai trò và tài khoản đăng nhập mẫu hiện hành.
INSERT IGNORE INTO `roles` (`role_id`, `role_name`, `description`) VALUES
(1, 'ADMIN', 'Quản trị viên toàn hệ thống'),
(2, 'MANAGER', 'Quản lý cơ sở dịch vụ'),
(3, 'RECEPTIONIST', 'Nhân viên lễ tân tiếp nhận & điều phối'),
(4, 'TECHNICIAN', 'Kỹ thuật viên chăm sóc xe'),
(5, 'CUSTOMER', 'Khách hàng sử dụng dịch vụ');

INSERT IGNORE INTO `users` (`user_id`, `username`, `password_hash`, `full_name`, `email`, `phone`, `role_id`, `status`) VALUES
(1, 'admin', '$2a$10$K2grv.2r4rV2pohar2TNbufNw31wvYgEAAclQuPNw7JFu1WLLpFB.', 'Quản Trị Viên Hệ Thống', 'admin@carcare.vn', '0901000001', 1, 'ACTIVE'),
(2, 'manager', '$2a$10$apsGz3x/C0woAHxzDeFyZO9MIUVuGwN9sxaTs8lNSY.tnkh2Hdm1S', 'Trần Văn Quản Lý', 'manager@carcare.vn', '0901000002', 2, 'ACTIVE'),
(3, 'receptionist', '$2a$10$gB2flRNqK1LSPT3gmGuDUe0Qz2kV3k8h2j6OZvzmoFi1htGYLP/Z2', 'Lê Thị Lễ Tân', 'receptionist@carcare.vn', '0901000003', 3, 'ACTIVE'),
(4, 'technician', '$2a$10$Zym113f0y7IK7x/VxNRCpuaa1KgxbybzNpAFkUWA3RIHwCqOOFeJG', 'Nguyễn Văn Kỹ Thuật', 'technician@carcare.vn', '0901000004', 4, 'ACTIVE'),
(5, 'customer', '$2a$10$rOUzqky5sraXgnFTQ2/dr.CaSbcBAy2BgOq7onOZc3UnZEz326kTm', 'Phạm Minh Khách', 'customer@gmail.com', '0901000005', 5, 'ACTIVE'),
(6, 'locked_user', '$2a$10$5GF5IOMfVeLN0At.8ohCceOYtAjWNhE5SkzYJrELFsOlHcKVlgHnq', 'Tài Khoản Bị Khóa', 'locked@gmail.com', '0901000006', 5, 'LOCKED');

-- Thiết lập mặc định và năm khoang của xưởng.
INSERT IGNORE INTO `operating_settings` (`setting_key`, `setting_value`, `description`) VALUES
('OPENING_TIME', '07:30:00', 'Giờ mở cửa đón tiếp nhận xe hàng ngày'),
('CLOSING_TIME', '18:30:00', 'Giờ đóng cửa trung tâm chăm sóc xe'),
('BUFFER_MINUTES', '15', 'Thời gian đệm dọn vệ sinh khoang giữa 2 lượt dịch vụ (phút)'),
('SLOT_INTERVAL_MINUTES', '30', 'Khoảng cách giữa các khung giờ đặt hẹn (phút)'),
('MAX_ADVANCE_BOOKING_DAYS', '30', 'Số ngày tối đa cho phép khách đặt hẹn trước');

INSERT IGNORE INTO `service_bays` (`bay_id`, `bay_name`, `bay_type`, `status`) VALUES
(1, 'Khoang Rửa Xe 01 (Bay 1)', 'WASHING', 'AVAILABLE'),
(2, 'Khoang Rửa Xe 02 (Bay 2)', 'WASHING', 'AVAILABLE'),
(3, 'Khoang Detailing 01 (Bay 3)', 'DETAILING', 'AVAILABLE'),
(4, 'Khoang Detailing 02 (Bay 4)', 'DETAILING', 'AVAILABLE'),
(5, 'Cầu Nâng Kỹ Thuật 01 (Bay 5)', 'MECHANICAL', 'AVAILABLE');

-- Danh mục cơ bản. Tên được dùng để nhận diện dịch vụ đã tồn tại.
INSERT INTO services (service_name, description, base_price, estimated_duration_minutes, bay_type, status)
SELECT d.* FROM (
SELECT 'Rửa xe chi tiết & Hút bụi nội thất' AS service_name,
       'Rửa bọt tuyết và vệ sinh khoang lái' AS description,
       150000.00 AS base_price, 45 AS duration, 'WASHING' AS bay_type, 'ACTIVE' AS status
UNION ALL
SELECT 'Đánh bóng sơn & Phủ Ceramic cao cấp', 'Xóa xước xoáy, đánh bóng 3 bước và phủ bảo vệ bề mặt sơn', 2500000.00, 180, 'DETAILING', 'ACTIVE'
UNION ALL
SELECT 'Vệ sinh khoang máy chuyên sâu', 'Dọn khoang động cơ bằng hơi nước nóng, dưỡng phục hồi chi tiết nhựa', 600000.00, 60, 'DETAILING', 'ACTIVE'
UNION ALL
SELECT 'Khử mùi ozon & Diệt khuẩn nội thất', 'Khử mùi ẩm mốc, lọc sạch không khí điều hòa', 300000.00, 30, 'DETAILING', 'ACTIVE'
UNION ALL
SELECT 'Thay dầu nhớt & Bảo dưỡng định kỳ', 'Thay dầu nhớt tổng hợp cao cấp và kiểm tra 20 hạng mục an toàn', 950000.00, 60, 'MECHANICAL', 'ACTIVE'
) d WHERE NOT EXISTS (SELECT 1 FROM services s WHERE s.service_name = d.service_name);

-- Bộ đếm và danh mục ngắn dùng chung cho các nhóm dữ liệu.
CREATE TEMPORARY TABLE seed_numbers (n INT PRIMARY KEY);
INSERT INTO seed_numbers
WITH RECURSIVE seq AS (SELECT 1 AS n UNION ALL SELECT n+1 FROM seq WHERE n < 500)
SELECT n FROM seq;

SET @seed = @seed_lock = 1
    AND NOT EXISTS (SELECT 1 FROM bookings WHERE booking_code LIKE 'CCB-LH-%' OR booking_code LIKE 'DEMO-CCB-%')
    AND NOT EXISTS (SELECT 1 FROM audit_logs WHERE user_agent IN ('CarCareBooking Seed','CarCareBooking Demo Seed'));
SET @admin = (SELECT user_id FROM users WHERE username='admin'),
    @manager = (SELECT user_id FROM users WHERE username='manager'),
    @desk = (SELECT user_id FROM users WHERE username='receptionist'),
    @customer = (SELECT user_id FROM users WHERE username='customer'),
    @buffer = COALESCE((SELECT CAST(setting_value AS UNSIGNED) FROM operating_settings WHERE setting_key='BUFFER_MINUTES'), 15);

-- Bổ sung nhân sự theo số còn thiếu. Tên, email và số điện thoại là dữ liệu giả lập.
CREATE TEMPORARY TABLE seed_people AS
SELECT n, CONCAT(ELT(1+MOD(n,9),'Nguyễn','Trần','Lê','Phạm','Võ','Đặng','Bùi','Đỗ','Hồ'),
    ' ', ELT(1+MOD(n DIV 3,7),'Minh','Thanh','Quang','An','Gia','Khánh','Tuệ'),
    ' ', ELT(1+MOD(n DIV 7+n,11),'Khang','Vy','Hải','Linh','Thảo','Sơn','Hân','Nhi','Phúc','Huy','Chi')) AS full_name
FROM seed_numbers WHERE n <= 120;

CREATE TEMPORARY TABLE seed_staff_targets AS
SELECT r.role_id, r.role_name, u.password_hash,
    FIELD(r.role_name,'ADMIN','MANAGER','RECEPTIONIST','TECHNICIAN') AS group_no,
    GREATEST(0, ELT(FIELD(r.role_name,'ADMIN','MANAGER','RECEPTIONIST','TECHNICIAN'),2,3,5,20)
        - (SELECT COUNT(*) FROM users x WHERE x.role_id=r.role_id)) AS deficit
FROM roles r JOIN users u ON u.username=LOWER(r.role_name)
WHERE r.role_name IN ('ADMIN','MANAGER','RECEPTIONIST','TECHNICIAN');

INSERT INTO users (username,password_hash,full_name,email,phone,role_id,status,created_at,updated_at)
SELECT CONCAT('ccb_nv_',LOWER(t.role_name),'_',LPAD(n.n,2,'0')),t.password_hash,p.full_name,
    CONCAT('ccb-',t.group_no,'-',n.n,'@example.test'),CONCAT('0998',LPAD(t.group_no*100+n.n,6,'0')),
    t.role_id,'ACTIVE',@seed_day-INTERVAL 6 MONTH,@seed_day-INTERVAL 6 MONTH
FROM seed_staff_targets t JOIN seed_numbers n ON n.n<=t.deficit
JOIN seed_people p ON p.n=20*(t.group_no-1)+n.n WHERE @seed;

INSERT IGNORE INTO user_roles (user_id,role_id)
SELECT user_id,role_id FROM users WHERE @seed AND
    (username IN ('admin','manager','receptionist','technician','customer','locked_user') OR username LIKE 'ccb!_nv!_%' ESCAPE '!');

INSERT INTO employees (user_id,employee_code,full_name,phone,email,position,created_at,updated_at)
SELECT u.user_id,CONCAT('CCB-NV-',u.user_id),u.full_name,u.phone,u.email,
    ELT(r.role_id,'Quản trị hệ thống','Quản lý cơ sở','Nhân viên tiếp nhận','Kỹ thuật viên'),u.created_at,u.created_at
FROM users u JOIN roles r USING (role_id)
WHERE @seed AND r.role_name IN ('ADMIN','MANAGER','RECEPTIONIST','TECHNICIAN')
  AND (u.username IN ('admin','manager','receptionist','technician') OR u.username LIKE 'ccb!_nv!_%' ESCAPE '!')
  AND NOT EXISTS (SELECT 1 FROM employees e WHERE e.user_id=u.user_id OR e.phone=u.phone);

INSERT INTO staff (employee_id,user_id,position,experience_level,created_at)
SELECT e.employee_id,u.user_id,e.position,IF(u.role_id=4,'Kỹ thuật viên bậc 2',NULL),e.created_at
FROM employees e JOIN users u USING (user_id)
WHERE @seed AND (u.username IN ('admin','manager','receptionist','technician') OR u.username LIKE 'ccb!_nv!_%' ESCAPE '!')
  AND NOT EXISTS (SELECT 1 FROM staff s WHERE s.user_id=u.user_id);

INSERT INTO customers (user_id,customer_code,full_name,phone,email,membership_level,created_at,updated_at)
SELECT u.user_id,CONCAT('CCB-KH-',u.user_id),u.full_name,u.phone,u.email,
    IF(u.username='customer','GOLD','STANDARD'),@seed_day-INTERVAL 6 MONTH,@seed_day-INTERVAL 6 MONTH
FROM users u WHERE @seed AND u.username IN ('customer','locked_user')
  AND NOT EXISTS (SELECT 1 FROM customers c WHERE c.user_id=u.user_id OR c.phone=u.phone);

SET @customer_deficit = GREATEST(0,50-(SELECT COUNT(*) FROM customers));
INSERT INTO customers (customer_code,full_name,phone,email,address,membership_level,created_at,updated_at)
SELECT CONCAT('CCB-KH-',LPAD(n,3,'0')),full_name,CONCAT('0997',LPAD(n,6,'0')),
    CONCAT('ccb-kh-',n,'@example.test'),ELT(1+MOD(n,4),'Thủ Đức, TP. Hồ Chí Minh','Biên Hòa, Đồng Nai',
    'Dĩ An, Bình Dương','Bến Lức, Long An'),ELT(1+MOD(n,7),'STANDARD','STANDARD','STANDARD','SILVER','SILVER','GOLD','PLATINUM'),
    DATE_SUB(@seed_day, INTERVAL (200-MOD(n,5)*3) DAY),DATE_SUB(@seed_day, INTERVAL (200-MOD(n,5)*3) DAY)
FROM seed_people WHERE @seed AND n<=@customer_deficit;

CREATE TEMPORARY TABLE seed_customers AS
SELECT customer_id,ROW_NUMBER() OVER (ORDER BY user_id=@customer DESC,customer_id) AS n
FROM customers WHERE user_id=@customer OR customer_code LIKE 'CCB-KH-%';
SET @customer_pool = (SELECT COUNT(*) FROM seed_customers),
    @car_offset = (SELECT COALESCE(MAX(vehicle_id),0) FROM vehicles),
    @car_deficit = GREATEST(0,80-(SELECT COUNT(*) FROM vehicles));
CREATE TEMPORARY TABLE seed_models (
    n INT PRIMARY KEY, brand VARCHAR(30), model VARCHAR(40), vehicle_type VARCHAR(10)
);
INSERT INTO seed_models VALUES
(1,'Toyota','Vios','SEDAN'),(2,'Hyundai','Tucson','CUV'),(3,'Kia','Carnival','MPV'),
(4,'Mazda','CX-5','CUV'),(5,'Ford','Ranger','PICKUP'),(6,'VinFast','VF 8','SUV'),
(7,'Honda','City','SEDAN'),(8,'Suzuki','Swift','HATCHBACK'),(9,'Mitsubishi','Xpander','MPV'),
(10,'Nissan','Navara','PICKUP'),(11,'Mercedes-Benz','GLC 300','SUV'),(12,'Peugeot','2008','CUV');

INSERT INTO vehicles (vehicle_id,customer_id,license_plate,brand,model,year,color,vehicle_type,created_at)
SELECT @car_offset+k.n,c.customer_id,CONCAT(ELT(1+MOD(k.n,5),'51K','60K','61K','62A','50H'),'-',
    LPAD(870+k.n,3,'0'),'.',LPAD(MOD(17*k.n,100),2,'0')),m.brand,m.model,YEAR(@seed_day)-MOD(k.n,9),
    ELT(1+MOD(k.n,6),'Trắng','Đen','Bạc','Xám','Xanh lam','Đỏ'),m.vehicle_type,@seed_day-INTERVAL 6 MONTH
FROM seed_numbers k JOIN seed_customers c ON c.n=1+MOD(k.n-1,@customer_pool)
JOIN seed_models m ON m.n=1+MOD(k.n-1,12) WHERE @seed AND k.n<=@car_deficit;

-- Danh mục dịch vụ bổ sung, giá theo từng lần điều chỉnh.
CREATE TEMPORARY TABLE seed_catalog (
    n INT PRIMARY KEY, name VARCHAR(100), description VARCHAR(150), price DECIMAL(12,2),
    duration INT, bay_type VARCHAR(15), status VARCHAR(10)
);
INSERT INTO seed_catalog VALUES
(1,'Rửa thân xe tiêu chuẩn','Rửa bọt tuyết và lau khô bề mặt sơn.',90000,20,'WASHING','ACTIVE'),
(2,'Vệ sinh mâm và lốp','Làm sạch bụi phanh và dưỡng hông lốp.',80000,15,'WASHING','ACTIVE'),
(3,'Rửa gầm áp lực thấp','Rửa bùn đất ở gầm và hốc bánh.',120000,20,'WASHING','ACTIVE'),
(4,'Hút bụi cabin','Hút bụi sàn, ghế và các khe nội thất.',70000,15,'WASHING','ACTIVE'),
(5,'Vệ sinh thảm sàn','Giặt thảm rời và sấy khô.',110000,25,'WASHING','ACTIVE'),
(6,'Tẩy côn trùng trên sơn','Làm mềm và lau sạch vết côn trùng.',75000,15,'WASHING','ACTIVE'),
(7,'Dưỡng nhựa ngoại thất','Phục hồi độ đậm và bảo vệ nhựa nhám.',150000,25,'WASHING','ACTIVE'),
(8,'Rửa xe gói cuối tuần','Gói rửa xe theo chương trình cũ.',125000,30,'WASHING','INACTIVE'),
(9,'Dưỡng bề mặt ghế da','Dưỡng da ghế và lau phần tiếp xúc.',260000,35,'DETAILING','ACTIVE'),
(10,'Vệ sinh cửa gió điều hòa','Vệ sinh cửa gió và vùng bảng táp-lô.',170000,25,'DETAILING','ACTIVE'),
(11,'Tẩy ố kính lái','Xử lý đốm nước cứng trên kính.',230000,30,'DETAILING','ACTIVE'),
(12,'Đánh bóng chóa đèn','Làm sạch vệt mờ trên đèn trước.',320000,40,'DETAILING','ACTIVE'),
(13,'Vệ sinh trần nỉ','Làm sạch vết bẩn bề mặt trần.',290000,35,'DETAILING','ACTIVE'),
(14,'Phủ bảo vệ kính chiếu hậu','Phủ lớp hạn chế đọng nước lên gương.',125000,20,'DETAILING','ACTIVE'),
(15,'Phủ sáp sơn nhanh','Phủ sáp bảo vệ độ bóng bề mặt.',340000,40,'DETAILING','ACTIVE'),
(16,'Kiểm tra độ mòn lốp','Đo độ sâu gai và kiểm tra mặt lốp.',100000,20,'MECHANICAL','ACTIVE'),
(17,'Kiểm tra ắc quy','Đo điện áp và khả năng khởi động.',120000,20,'MECHANICAL','ACTIVE'),
(18,'Thay lọc gió cabin','Tháo lọc cũ, vệ sinh và lắp lọc mới.',350000,30,'MECHANICAL','ACTIVE'),
(19,'Kiểm tra dầu phanh','Đo độ ẩm và kiểm tra mức dầu phanh.',140000,20,'MECHANICAL','ACTIVE'),
(20,'Đảo lốp bốn bánh','Đảo vị trí bánh theo hướng dẫn hãng.',250000,35,'MECHANICAL','ACTIVE');

SET @service_deficit=GREATEST(0,25-(SELECT COUNT(*) FROM services));
INSERT INTO services (service_name,description,base_price,estimated_duration_minutes,bay_type,status,created_at)
SELECT name,description,price,duration,bay_type,status,@seed_day-INTERVAL 6 MONTH
FROM seed_catalog d WHERE @seed AND n<=@service_deficit
  AND NOT EXISTS (SELECT 1 FROM services s WHERE s.service_name=d.name);

SET @price_deficit=GREATEST(0,50-(SELECT COUNT(*) FROM service_price_history));
INSERT INTO service_price_history (service_id,old_price,new_price,effective_date,changed_by)
SELECT p.service_id,p.old_price,p.new_price,p.effective_date,@manager FROM (
    SELECT s.service_id,
        GREATEST(0,s.base_price-IF(k.n=1,20000,10000)) AS old_price,
        GREATEST(0,s.base_price-IF(k.n=1,10000,0)) AS new_price,
        DATE_SUB(@seed_day,INTERVAL IF(k.n=1,150,70) DAY) AS effective_date,
        ROW_NUMBER() OVER (ORDER BY k.n,s.service_id) AS row_no
    FROM services s CROSS JOIN seed_numbers k WHERE k.n<=2
      AND NOT EXISTS (SELECT 1 FROM service_price_history h WHERE h.service_id=s.service_id)
) p WHERE @seed AND p.row_no<=@price_deficit;

-- Chọn ngày trống cho bộ lịch mẫu. Mỗi ngày chỉ dùng một suất mẫu trong từng khung giờ.
CREATE TEMPORARY TABLE seed_dates AS
SELECT x.day,ROW_NUMBER() OVER (ORDER BY x.day DESC) AS n FROM (
    SELECT DATE_SUB(@seed_day,INTERVAL n DAY) AS day FROM seed_numbers WHERE n<=183
) x WHERE NOT EXISTS (SELECT 1 FROM holiday_schedules h WHERE h.holiday_date=x.day AND h.is_closed)
    AND NOT EXISTS (SELECT 1 FROM bookings b WHERE b.booking_time>=x.day AND b.booking_time<x.day+INTERVAL 1 DAY)
    AND NOT EXISTS (SELECT 1 FROM assignments a WHERE a.start_time<x.day+INTERVAL 1 DAY AND a.estimated_end_time>x.day)
    AND NOT EXISTS (SELECT 1 FROM bay_maintenance_schedules m WHERE m.status<>'CANCELLED'
        AND m.start_time<x.day+INTERVAL 1 DAY AND m.end_time>x.day)
    AND NOT EXISTS (SELECT 1 FROM work_shifts w WHERE w.shift_date=x.day);

CREATE TEMPORARY TABLE seed_future AS
SELECT x.day,ROW_NUMBER() OVER (ORDER BY x.day) AS n FROM (
    SELECT DATE_ADD(@seed_day,INTERVAL n DAY) AS day FROM seed_numbers WHERE n<=30
) x WHERE NOT EXISTS (SELECT 1 FROM holiday_schedules h WHERE h.holiday_date=x.day AND h.is_closed)
    AND NOT EXISTS (SELECT 1 FROM bookings b WHERE b.booking_time>=x.day AND b.booking_time<x.day+INTERVAL 1 DAY)
    AND NOT EXISTS (SELECT 1 FROM bay_maintenance_schedules m WHERE m.status<>'CANCELLED'
        AND m.start_time<x.day+INTERVAL 1 DAY AND m.end_time>x.day);

SET @today_free = NOT EXISTS (SELECT 1 FROM holiday_schedules WHERE holiday_date=@seed_day AND is_closed)
    AND NOT EXISTS (SELECT 1 FROM bookings WHERE booking_time>=@seed_day AND booking_time<@seed_day+INTERVAL 1 DAY)
    AND NOT EXISTS (SELECT 1 FROM assignments WHERE start_time<@seed_day+INTERVAL 1 DAY AND estimated_end_time>@seed_day)
    AND NOT EXISTS (SELECT 1 FROM bay_maintenance_schedules WHERE status<>'CANCELLED'
        AND start_time<@seed_day+INTERVAL 1 DAY AND end_time>@seed_day)
    AND NOT EXISTS (SELECT 1 FROM work_shifts WHERE shift_date=@seed_day);
SET @today_job = @today_free AND TIME(@seed_now)>='11:30:00',
    @today_active = @today_free AND TIME(@seed_now) BETWEEN '13:10:00' AND '17:00:00';
SET @booking_limit = GREATEST(0,150-(SELECT COUNT(*) FROM bookings));
SET @job_limit = GREATEST(0, LEAST(100-(SELECT COUNT(*) FROM job_cards),
    100-(SELECT COUNT(*) FROM assignments),100-(SELECT COUNT(*) FROM vehicle_inspections),@booking_limit));
SET @ref=GREATEST((SELECT COALESCE(MAX(booking_id),0) FROM bookings),
    (SELECT COALESCE(MAX(job_id),0) FROM job_cards),(SELECT COALESCE(MAX(assignment_id),0) FROM assignments),
    (SELECT COALESCE(MAX(invoice_id),0) FROM invoices),(SELECT COALESCE(MAX(request_id),0) FROM additional_service_requests));

CREATE TEMPORARY TABLE seed_techs AS
SELECT s.staff_id,u.user_id,ROW_NUMBER() OVER (ORDER BY u.username='technician' DESC,s.staff_id) AS n
FROM staff s JOIN users u USING (user_id) JOIN roles r USING (role_id)
WHERE r.role_name='TECHNICIAN' AND u.status='ACTIVE' AND s.status<>'OFF_DUTY'
  AND (u.username='technician' OR u.username LIKE 'ccb!_nv!_%' ESCAPE '!');
SET @tech_count=(SELECT COUNT(*) FROM seed_techs),
    @inspector=(SELECT staff_id FROM staff WHERE user_id=@desk),
    @checker=(SELECT staff_id FROM staff WHERE user_id=@manager);

CREATE TEMPORARY TABLE seed_fleet AS
SELECT v.vehicle_id,v.customer_id,ROW_NUMBER() OVER (ORDER BY v.vehicle_id) AS n
FROM vehicles v JOIN customers c USING (customer_id)
WHERE c.user_id=@customer OR c.customer_code LIKE 'CCB-KH-%';
SET @fleet_count=(SELECT COUNT(*) FROM seed_fleet),
    @sample_car=(SELECT v.vehicle_id FROM vehicles v JOIN customers c USING (customer_id)
        WHERE c.user_id=@customer ORDER BY v.vehicle_id LIMIT 1);

CREATE TEMPORARY TABLE seed_bays AS
SELECT bay_id,bay_type,ROW_NUMBER() OVER (PARTITION BY bay_type ORDER BY bay_id) AS n
FROM service_bays WHERE status='AVAILABLE';

CREATE TEMPORARY TABLE seed_slots AS
SELECT k.n,@ref+k.n AS booking_id,
    CASE WHEN k.n=1 AND @today_job THEN TIMESTAMP(@seed_day,'08:00:00')
         WHEN k.n=100 AND @today_active THEN TIMESTAMP(@seed_day,'13:00:00')
         WHEN k.n<=100 THEN TIMESTAMP(d.day,'08:00:00')
         WHEN k.n<=130 THEN TIMESTAMP(d.day,'16:00:00')
         ELSE TIMESTAMP(f.day,'09:00:00') END AS slot_time,
    CASE WHEN k.n=1 OR k.n>=99 THEN 'WASHING'
         ELSE ELT(1+MOD(k.n,3),'WASHING','DETAILING','MECHANICAL') END AS bay_type,
    IF(k.n IN (1,71,81,99,100,131,132),@sample_car,v.vehicle_id) AS vehicle_id,
    t.staff_id,t.user_id AS tech_user_id,
    CASE WHEN k.n<=70 THEN 'COMPLETED' WHEN k.n<=94 THEN 'IN_PROGRESS'
         WHEN k.n<=98 THEN 'CHECKED_IN' WHEN k.n<=100 THEN 'IN_PROGRESS'
         WHEN k.n<=130 THEN 'CANCELLED' WHEN MOD(k.n,2)=0 THEN 'CONFIRMED' ELSE 'PENDING' END AS booking_status
FROM seed_numbers k
JOIN seed_fleet v ON v.n=1+MOD(k.n*7,@fleet_count)
JOIN seed_techs t ON t.n=IF(k.n IN (1,99,100),1,1+MOD(k.n,@tech_count))
LEFT JOIN seed_dates d ON d.n=1+FLOOR((IF(k.n<=100,k.n,k.n-100)-1)*1.60)
LEFT JOIN seed_future f ON f.n=k.n-130
WHERE @seed AND k.n<=150
    AND (k.n<=@job_limit OR k.n>100 AND k.n<=100+GREATEST(0,@booking_limit-@job_limit));

CREATE TEMPORARY TABLE seed_bookings AS
SELECT s.*,v.customer_id,c.user_id AS customer_user_id,b.bay_id,
    LEAST(@seed_now,s.slot_time-INTERVAL 3 DAY) AS booked_at
FROM seed_slots s JOIN vehicles v USING (vehicle_id) JOIN customers c USING (customer_id)
JOIN seed_bays b ON b.bay_type=s.bay_type AND b.n=1
WHERE s.slot_time IS NOT NULL;

INSERT INTO bookings (booking_id,booking_code,customer_id,vehicle_id,booking_time,status,notes,created_at,updated_at)
SELECT booking_id,CONCAT('CCB-LH-',LPAD(n,3,'0')),customer_id,vehicle_id,slot_time,booking_status,
    ELT(1+MOD(n,4),'Dữ liệu mẫu · Ưu tiên vệ sinh nội thất.','Dữ liệu mẫu · Liên hệ trước khi giao xe.',
        'Dữ liệu mẫu · Kiểm tra bề mặt sơn.','Dữ liệu mẫu · Khách chờ tại quầy.'),
    booked_at,LEAST(slot_time,@seed_now)
FROM seed_bookings;

-- Chọn nhiều dịch vụ cùng loại khoang và lưu giá có hiệu lực khi tạo lịch.
CREATE TEMPORARY TABLE seed_options AS
SELECT s.service_id,s.bay_type,s.estimated_duration_minutes,s.base_price,
    ROW_NUMBER() OVER (PARTITION BY s.bay_type ORDER BY s.service_id) AS n,
    COUNT(*) OVER (PARTITION BY s.bay_type) AS option_count
FROM services s WHERE s.status='ACTIVE' AND s.estimated_duration_minutes<=60;
CREATE TEMPORARY TABLE seed_lines AS
SELECT b.n,b.booking_id,k.n AS line_no,s.service_id,s.estimated_duration_minutes AS duration,
    COALESCE(
        (SELECT h.new_price FROM service_price_history h WHERE h.service_id=s.service_id AND h.effective_date<=b.booked_at
            ORDER BY h.effective_date DESC,h.history_id DESC LIMIT 1),
        (SELECT h.old_price FROM service_price_history h WHERE h.service_id=s.service_id
            ORDER BY h.effective_date,h.history_id LIMIT 1),s.base_price
    ) AS price
FROM seed_bookings b JOIN seed_numbers k ON k.n<=CASE WHEN b.n<=80 THEN 3 WHEN b.n<=100 THEN 1 WHEN b.n<=140 THEN 2 ELSE 1 END
JOIN seed_options s ON s.bay_type=b.bay_type AND s.n=1+MOD(b.n+k.n-2,s.option_count);

INSERT INTO booking_services (booking_id,service_id,price,notes)
SELECT booking_id,service_id,price,'Giá áp dụng tại thời điểm đặt lịch mẫu' FROM seed_lines ORDER BY booking_id,line_no;

CREATE TEMPORARY TABLE seed_jobs AS
SELECT b.*,
    TIMESTAMPADD(MINUTE,SUM(l.duration)+IF(b.n<=10,30,0),b.slot_time) AS finished_at
FROM seed_bookings b JOIN seed_lines l USING (booking_id)
WHERE b.n<=100
GROUP BY b.n,b.booking_id,b.slot_time,b.bay_type,b.vehicle_id,b.staff_id,b.tech_user_id,b.booking_status,
    b.customer_id,b.customer_user_id,b.bay_id,b.booked_at;

INSERT INTO work_shifts (staff_id,shift_date,start_time,end_time,status)
SELECT DISTINCT staff_id,DATE(slot_time),'08:00','18:00','ATTENDED' FROM seed_jobs;

SET @shift_deficit=GREATEST(0,200-(SELECT COUNT(*) FROM work_shifts));
INSERT INTO work_shifts (staff_id,shift_date,start_time,end_time,status)
SELECT s.staff_id,s.day,'08:00','18:00','SCHEDULED' FROM (
    SELECT t.staff_id,f.day,ROW_NUMBER() OVER (ORDER BY f.n,t.n) AS row_no
    FROM seed_future f CROSS JOIN seed_techs t
    WHERE NOT EXISTS (SELECT 1 FROM work_shifts w WHERE w.staff_id=t.staff_id AND w.shift_date=f.day)
) s WHERE @seed AND s.row_no<=@shift_deficit;

INSERT IGNORE INTO technician_skills (staff_id,service_id,proficiency_level)
SELECT DISTINCT j.staff_id,l.service_id,ELT(1+MOD(j.staff_id,3),'INTERMEDIATE','ADVANCED','EXPERT')
FROM seed_jobs j JOIN seed_lines l USING (booking_id);

INSERT INTO assignments (assignment_id,booking_id,bay_id,technician_id,start_time,estimated_end_time,actual_end_time,status)
SELECT booking_id,booking_id,bay_id,staff_id,slot_time,TIMESTAMPADD(MINUTE,@buffer,finished_at),
    IF(n<=94,finished_at,NULL),CASE WHEN n<=94 THEN 'COMPLETED' WHEN n<=98 THEN 'ASSIGNED' ELSE 'IN_PROGRESS' END
FROM seed_jobs;

INSERT INTO job_cards (job_id,booking_id,assignment_id,status,start_time,completed_time,notes)
SELECT booking_id,booking_id,booking_id,CASE WHEN n<=70 THEN 'DONE' WHEN n<=80 THEN 'QC_PASSED'
    WHEN n<=94 THEN 'QC_PENDING' WHEN n<=98 THEN 'INSPECTING' ELSE 'IN_SERVICE' END,
    IF(n<=94 OR n>=99,slot_time,NULL),IF(n<=80,finished_at+INTERVAL 10 MINUTE,NULL),
    'Hồ sơ chăm sóc xe mẫu có liên kết với lịch hẹn và phân công.'
FROM seed_jobs;

INSERT INTO vehicle_inspections (job_id,inspector_id,odometer_km,fuel_level,exterior_condition,belongings,created_at)
SELECT booking_id,@inspector,1200+MOD(n*763,135000),ELT(1+MOD(n,4),'QUARTER','HALF','THREE_QUARTERS','FULL'),
    ELT(1+MOD(n,3),'Sơn còn tốt, không thấy vết móp.','Xước nhẹ ở cản sau, ghi nhận lúc tiếp nhận.','Có bụi bẩn ở hốc bánh.'),
    IF(MOD(n,3)=0,'Có thảm lót và bộ dụng cụ theo xe.','Không ghi nhận tư trang.'),slot_time-INTERVAL 10 MINUTE
FROM seed_jobs;

-- Bảo trì mẫu vào cuối ngày, sau giờ dự kiến hoàn thành các suất đặt trước.
INSERT INTO bay_maintenance_schedules (bay_id,start_time,end_time,reason,status)
SELECT sb.bay_id,TIMESTAMP(f.day,'16:00:00'),TIMESTAMP(f.day,'17:30:00'),
    ELT(sb.bay_id,'Vệ sinh lưới lọc và béc phun','Đo áp suất đường cấp nước','Kiểm tra đèn soi bề mặt sơn',
        'Kiểm tra bộ hút bụi và dây nguồn','Bảo dưỡng cầu nâng định kỳ'),'SCHEDULED'
FROM service_bays sb JOIN seed_future f ON f.n=sb.bay_id+10
WHERE @seed AND sb.bay_id BETWEEN 1 AND 5;

-- Phát sinh, hạng mục thực hiện và kết quả nghiệm thu.
INSERT INTO additional_service_requests (request_id,job_id,service_id,reason,estimated_cost,customer_approved,approval_time,created_at)
SELECT j.booking_id,j.booking_id,s.service_id,
    'Kiểm tra thực tế phát hiện hạng mục cần chăm sóc thêm; đã gửi khách xem giá.',
    COALESCE((SELECT h.new_price FROM service_price_history h WHERE h.service_id=s.service_id
        AND h.effective_date<=j.slot_time ORDER BY h.effective_date DESC,h.history_id DESC LIMIT 1),
        (SELECT h.old_price FROM service_price_history h WHERE h.service_id=s.service_id
            ORDER BY h.effective_date,h.history_id LIMIT 1),s.base_price),
    CASE WHEN j.n<=10 THEN 'APPROVED' WHEN j.n<=36 THEN 'REJECTED' ELSE 'PENDING' END,
    IF(j.n<=36,j.slot_time+INTERVAL 8 MINUTE,NULL),j.slot_time+INTERVAL 3 MINUTE
FROM seed_jobs j JOIN services s ON s.service_id=(
    SELECT x.service_id FROM services x
    WHERE x.bay_type=j.bay_type AND x.status='ACTIVE' AND x.estimated_duration_minutes<=30
      AND NOT EXISTS (SELECT 1 FROM booking_services bs WHERE bs.booking_id=j.booking_id AND bs.service_id=x.service_id)
    ORDER BY x.service_id LIMIT 1
) WHERE j.n<=36 OR j.n IN (95,96,99,100);

INSERT IGNORE INTO technician_skills (staff_id,service_id,proficiency_level)
SELECT DISTINCT j.staff_id,a.service_id,'INTERMEDIATE'
FROM seed_jobs j JOIN additional_service_requests a ON a.job_id=j.booking_id;

INSERT INTO job_card_services (job_id,service_id,booking_service_id,final_price,status,result,completed_at)
SELECT j.booking_id,bs.service_id,bs.booking_service_id,bs.price,
    CASE WHEN j.n<=94 THEN 'COMPLETED' WHEN j.n<=98 THEN 'PENDING' ELSE 'IN_PROGRESS' END,
    IF(j.n<=94,'Hoàn thành theo yêu cầu trên phiếu.',IF(j.n=99,'Đang làm lại theo ghi chú nghiệm thu.',NULL)),
    IF(j.n<=94,j.finished_at,NULL)
FROM seed_jobs j JOIN booking_services bs USING (booking_id);

INSERT INTO job_card_services (job_id,service_id,additional_request_id,final_price,status,result,completed_at)
SELECT a.job_id,a.service_id,a.request_id,a.estimated_cost,'COMPLETED','Đã thực hiện sau khi khách duyệt.',j.finished_at
FROM seed_jobs j JOIN additional_service_requests a ON a.job_id=j.booking_id
WHERE a.customer_approved='APPROVED';

INSERT INTO quality_checks (job_id,checker_id,status,checklist_result,notes,checked_at)
SELECT booking_id,@checker,IF(n=99,'REWORK_REQUIRED','PASSED'),
    IF(n=99,'Vùng mép cửa còn vệt bẩn; cần làm lại.','Đã kiểm tra từng hạng mục theo phiếu và đạt yêu cầu.'),
    IF(n=99,'Vệ sinh lại mép cửa phía sau và gửi nghiệm thu lại.','Đủ điều kiện xuất hóa đơn.'),
    finished_at+INTERVAL 10 MINUTE
FROM seed_jobs WHERE n<=80 OR n=99;

-- Hóa đơn chỉ gồm hạng mục hoàn thành, giảm theo hạng thành viên và VAT 8%.
CREATE TEMPORARY TABLE seed_invoice_totals AS
SELECT j.n,j.booking_id AS invoice_id,j.finished_at+INTERVAL 15 MINUTE AS issued_at,SUM(l.final_price) AS subtotal,
    ROUND(SUM(l.final_price)*CASE c.membership_level WHEN 'SILVER' THEN 0.05 WHEN 'GOLD' THEN 0.10
        WHEN 'PLATINUM' THEN 0.15 ELSE 0 END,2) AS discount
FROM seed_jobs j JOIN job_card_services l ON l.job_id=j.booking_id
JOIN customers c USING (customer_id)
WHERE j.n<=80 AND l.status='COMPLETED' GROUP BY j.n,j.booking_id,j.finished_at,c.membership_level;

INSERT INTO invoices (invoice_id,booking_id,subtotal,discount_amount,tax_amount,total_amount,status,created_at)
SELECT invoice_id,invoice_id,subtotal,discount,ROUND((subtotal-discount)*0.08,2),
    subtotal-discount+ROUND((subtotal-discount)*0.08,2),
    CASE WHEN n<=74 THEN 'PAID' WHEN n<=78 THEN 'PARTIALLY_PAID' ELSE 'UNPAID' END,issued_at
FROM seed_invoice_totals;

INSERT INTO invoice_items (invoice_id,item_type,item_name,quantity,unit_price,total_price,created_at)
SELECT i.invoice_id,IF(l.additional_request_id IS NULL,'SERVICE','ADDITIONAL_SERVICE'),
    s.service_name,1,l.final_price,l.final_price,i.issued_at
FROM seed_invoice_totals i JOIN job_card_services l ON l.job_id=i.invoice_id JOIN services s USING (service_id)
WHERE l.status='COMPLETED';

INSERT INTO payments (invoice_id,payment_method,amount,transaction_reference,paid_at)
SELECT d.invoice_id,ELT(1+MOD(d.n+k.n,4),'CASH','CREDIT_CARD','BANK_TRANSFER','E_WALLET'),
    CASE WHEN d.n<=22 AND k.n=2 THEN i.total_amount-ROUND(i.total_amount*0.4,2)
         WHEN d.n<=22 OR d.n>=75 THEN ROUND(i.total_amount*0.4,2) ELSE i.total_amount END,
    CONCAT('CCB-TT-',LPAD(d.n,3,'0'),'-',k.n),TIMESTAMPADD(MINUTE,k.n*5,d.issued_at)
FROM seed_invoice_totals d JOIN invoices i USING (invoice_id)
JOIN seed_numbers k ON k.n<=IF(d.n<=22,2,1) WHERE d.n<=78;

-- Chuỗi trạng thái, xác nhận bàn giao và đánh giá sau thanh toán.
INSERT INTO booking_history (booking_id,previous_status,new_status,changed_by,change_time,comment)
SELECT b.booking_id,
    CASE k.n WHEN 1 THEN NULL WHEN 2 THEN 'PENDING' WHEN 3 THEN 'CONFIRMED'
        WHEN 4 THEN 'CHECKED_IN' WHEN 5 THEN 'IN_PROGRESS' WHEN 6 THEN 'PENDING' END,
    ELT(k.n,'PENDING','CONFIRMED','CHECKED_IN','IN_PROGRESS','COMPLETED','CANCELLED'),
    CASE k.n WHEN 1 THEN COALESCE(b.customer_user_id,@desk) WHEN 4 THEN b.tech_user_id ELSE @desk END,
    CASE k.n WHEN 1 THEN b.booked_at WHEN 2 THEN LEAST(b.slot_time-INTERVAL 1 DAY,@seed_now)
        WHEN 3 THEN b.slot_time-INTERVAL 10 MINUTE WHEN 4 THEN b.slot_time
        WHEN 5 THEN TIMESTAMPADD(MINUTE,35,i.issued_at) WHEN 6 THEN b.booked_at+INTERVAL 1 DAY END,
    ELT(k.n,'Tạo lịch hẹn mẫu','Xác nhận lịch hẹn','Tiếp nhận xe và lập biên bản',
        'Bắt đầu chăm sóc xe','Xác nhận bàn giao xe: khách đã nhận xe và hóa đơn.','Khách yêu cầu hủy lịch')
FROM seed_bookings b LEFT JOIN seed_invoice_totals i ON i.invoice_id=b.booking_id
JOIN seed_numbers k ON k.n=1 OR k.n=2 AND b.booking_status NOT IN ('PENDING','CANCELLED')
    OR k.n=3 AND b.n<=100 OR k.n=4 AND b.n<=100 AND b.booking_status<>'CHECKED_IN'
    OR k.n=5 AND b.n<=70 OR k.n=6 AND b.booking_status='CANCELLED';

INSERT INTO reviews (booking_id,customer_id,rating,comment,created_at)
SELECT j.booking_id,j.customer_id,ELT(1+MOD(j.n,6),5,5,4,5,3,4),
    ELT(1+MOD(j.n,6),'Xe sạch và giao đúng hẹn.','Nhân viên giải thích rõ từng hạng mục.',
        'Dịch vụ tốt, khu vực chờ có thể cải thiện.','Bề mặt sơn sạch, giao nhận nhanh.',
        'Kết quả đạt yêu cầu, thời gian chờ hơi lâu.','Chi phí rõ ràng, sẽ quay lại bảo dưỡng.'),
    i.issued_at+INTERVAL 50 MINUTE
FROM seed_jobs j JOIN seed_invoice_totals i ON i.invoice_id=j.booking_id WHERE j.n<=60;

-- Thông báo gửi theo vai trò; nhật ký chỉ mô tả sự kiện do bộ seed tạo.
CREATE TEMPORARY TABLE seed_messages (
    recipient INT, title VARCHAR(150), message TEXT, sent_at DATETIME, read_flag BOOLEAN
);
INSERT INTO seed_messages
SELECT COALESCE(customer_user_id,@desk),'Lịch hẹn mẫu',
    CONCAT('Đã ghi nhận lịch ',b.booking_code,' cho xe ',v.license_plate,'.'),d.booked_at,MOD(d.n,4)<>0
FROM seed_bookings d JOIN bookings b USING (booking_id) JOIN vehicles v ON v.vehicle_id=d.vehicle_id;

INSERT INTO seed_messages
SELECT CASE MOD(j.n,5) WHEN 0 THEN @admin WHEN 1 THEN @customer WHEN 2 THEN @manager
    WHEN 3 THEN @desk ELSE j.tech_user_id END,
    ELT(1+MOD(j.n,5),'Nhật ký dữ liệu mẫu','Hóa đơn của bạn','Điều phối xưởng','Theo dõi bàn giao','Phân công công việc'),
    CASE MOD(j.n,5) WHEN 0 THEN 'Có sự kiện mẫu mới trong nhật ký.'
        WHEN 1 THEN 'Hóa đơn của lịch hẹn mẫu đã được lập và có thể tra cứu.'
        WHEN 2 THEN CONCAT('Đã điều phối lịch mẫu ',b.booking_code,'.')
        WHEN 3 THEN CONCAT('Kiểm tra tình trạng bàn giao lịch ',b.booking_code,'.')
        ELSE CONCAT('Bạn được phân công xử lý lịch mẫu ',b.booking_code,'.') END,
    IF(MOD(j.n,5)=1,i.issued_at,j.slot_time-INTERVAL 15 MINUTE),MOD(j.n,3)=0
FROM seed_jobs j JOIN bookings b USING (booking_id)
LEFT JOIN seed_invoice_totals i ON i.invoice_id=j.booking_id
WHERE MOD(j.n,5)<>1 OR j.customer_user_id=@customer AND i.invoice_id IS NOT NULL;

SET @notification_deficit=GREATEST(0,200-(SELECT COUNT(*) FROM notifications));
INSERT INTO notifications (user_id,title,message,is_read,created_at)
SELECT recipient,title,message,read_flag,sent_at FROM (
    SELECT m.*,ROW_NUMBER() OVER (ORDER BY MOD(DAYOFYEAR(sent_at)*17+recipient,197),sent_at,recipient,title,message) AS row_no
    FROM seed_messages m WHERE recipient IS NOT NULL AND sent_at<=@seed_now
) m WHERE m.row_no<=@notification_deficit;

CREATE TEMPORARY TABLE seed_events (
    actor INT, module_name VARCHAR(50), action_name VARCHAR(80), entity_type VARCHAR(60),
    entity_id INT, summary VARCHAR(200), snapshot TEXT, happened_at DATETIME
);
INSERT INTO seed_events
SELECT h.changed_by,
    CASE h.new_status WHEN 'CHECKED_IN' THEN 'WORK_ORDER' WHEN 'IN_PROGRESS' THEN 'WORK_ORDER'
        WHEN 'COMPLETED' THEN 'BILLING' ELSE 'BOOKING' END,
    CASE h.new_status WHEN 'PENDING' THEN 'BOOKING_CREATE' WHEN 'CONFIRMED' THEN 'BOOKING_STATUS_CHANGE'
        WHEN 'CHECKED_IN' THEN 'VEHICLE_CHECKIN' WHEN 'IN_PROGRESS' THEN 'JOB_START'
        WHEN 'COMPLETED' THEN 'HANDOVER' ELSE 'BOOKING_STATUS_CHANGE' END,
    IF(h.new_status='COMPLETED','INVOICE','BOOKING'),d.booking_id,h.comment,
    JSON_OBJECT('trangThai',h.new_status,'maLich',b.booking_code),h.change_time
FROM seed_bookings d JOIN bookings b USING (booking_id) JOIN booking_history h USING (booking_id);

INSERT INTO seed_events
SELECT @manager,'DISPATCH','ASSIGN','ASSIGNMENT',j.booking_id,'Phân công khoang và kỹ thuật viên',
    JSON_OBJECT('khoang',j.bay_id,'kyThuatVien',j.staff_id),j.slot_time-INTERVAL 20 MINUTE FROM seed_jobs j;

INSERT INTO seed_events
SELECT @manager,'WORK_ORDER','QUALITY_CHECK','JOB_CARD',q.job_id,'Ghi nhận kết quả nghiệm thu',
    JSON_OBJECT('ketQua',q.status),q.checked_at
FROM seed_jobs j JOIN quality_checks q ON q.job_id=j.booking_id;

INSERT INTO seed_events
SELECT @desk,'BILLING','PAYMENT_RECORD','INVOICE',p.invoice_id,'Ghi nhận khoản thanh toán',
    JSON_OBJECT('soTien',p.amount,'phuongThuc',p.payment_method),p.paid_at
FROM seed_invoice_totals i JOIN payments p USING (invoice_id);

INSERT INTO seed_events
SELECT @admin,'USER','USER_CREATE','USER',u.user_id,'Khởi tạo tài khoản trình diễn',
    JSON_OBJECT('vaiTro',r.role_name,'trangThai',u.status),u.created_at
FROM users u JOIN roles r USING (role_id) WHERE @seed AND u.username LIKE 'ccb!_nv!_%' ESCAPE '!';

SET @audit_deficit=GREATEST(0,500-(SELECT COUNT(*) FROM audit_logs));
INSERT INTO audit_logs (actor_user_id,actor_username,actor_role,module_name,action_name,entity_type,entity_id,
    target_summary,new_value,status,user_agent,created_at)
SELECT u.user_id,u.username,r.role_name,e.module_name,e.action_name,e.entity_type,e.entity_id,
    CONCAT('[Dữ liệu mẫu] ',e.summary),e.snapshot,'SUCCESS','CarCareBooking Seed',e.happened_at
FROM (
    SELECT d.*,ROW_NUMBER() OVER (ORDER BY MOD(entity_id*29+DAYOFYEAR(happened_at)*7,307),
        happened_at,entity_id,module_name,action_name) AS row_no
    FROM seed_events d WHERE happened_at<=@seed_now
) e JOIN users u ON u.user_id=e.actor JOIN roles r USING (role_id)
WHERE e.row_no<=@audit_deficit;

COMMIT;
DO RELEASE_LOCK(CONCAT(DATABASE(), ':ccb-seed'));
