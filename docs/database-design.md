# Tài liệu Thiết kế Cơ sở dữ liệu: CarCareBooking

## 1. Giới thiệu tổng quan
Cơ sở dữ liệu `carcare_db` của hệ thống **CarCareBooking** gồm **32 bảng** chuẩn hóa theo 3NF (SQL Server 2022, kiểu chuỗi `NVARCHAR` hỗ trợ Unicode), hỗ trợ trọn vẹn quy trình đặt lịch đa công đoạn, tiếp nhận phương tiện, điều phối khoang và kỹ thuật viên, thẻ công việc xưởng, kiểm định chất lượng (QC), hóa đơn – thanh toán, phản hồi khách hàng, thông báo và nhật ký hoạt động hệ thống.

Toàn bộ cấu trúc DDL được hợp nhất tại [01_schema.sql](../database/sqlserver/01_schema.sql) và dữ liệu mẫu chuẩn hóa tại [02_seed_data.sql](../database/sqlserver/02_seed_data.sql).

## 2. Phân nhóm Thực thể - Quan hệ (7 nhóm · 32 bảng)
1. **Phân quyền, Tài khoản & Xác thực**: `roles`, `users`, `user_roles`, `password_reset_tokens`
2. **Khách hàng, Phương tiện & Nhân sự**: `customers`, `vehicles`, `employees`, `staff`
3. **Dịch vụ, Bảng giá, Khoang & Vận hành**: `services`, `service_price_history`, `technician_skills`, `work_shifts`, `service_bays`, `bay_maintenance_schedules`, `operating_settings`, `holiday_schedules`
4. **Đặt lịch & Điều phối**: `bookings`, `booking_services`, `booking_history`, `assignments`
5. **Tiếp nhận, Thẻ công việc & Nghiệm thu (QC)**: `job_cards`, `vehicle_inspections`, `inspection_photos`, `additional_service_requests`, `job_card_services`, `quality_checks`
6. **Hóa đơn, Thanh toán & Đánh giá**: `invoices`, `invoice_items`, `payments`, `reviews`
7. **Thông báo & Giám sát hệ thống**: `notifications`, `audit_logs`

## 3. Chi tiết các bảng trọng tâm
| Tên bảng | Ý nghĩa | Khóa chính | Khóa ngoại / Ràng buộc chính |
|---|---|---|---|
| `roles` | Phân quyền 5 vai trò | `role_id` | `role_name` (UNIQUE) |
| `users` | Tài khoản đăng nhập | `user_id` | `role_id` -> `roles` |
| `password_reset_tokens` | Token đặt lại mật khẩu (SHA-256) | `token_id` | `user_id` -> `users`, `token_hash` (UNIQUE) |
| `customers` | Hồ sơ khách hàng (online & vãng lai) | `customer_id` | `user_id` -> `users` (NULLABLE, UNIQUE) |
| `vehicles` | Thông tin phương tiện khách hàng | `vehicle_id` | `customer_id` -> `customers`, `license_plate` (UNIQUE) |
| `services` | Danh mục dịch vụ, bảng giá & loại khoang | `service_id` | `bay_type` (`WASHING`, `DETAILING`, `MECHANICAL`) |
| `service_bays` | Khoang / Cầu dịch vụ vật lý | `bay_id` | `bay_name` (UNIQUE) |
| `bay_maintenance_schedules` | Lịch bảo trì khoang | `maintenance_id` | `bay_id` -> `service_bays` |
| `bookings` | Phiếu đặt lịch chăm sóc xe | `booking_id` | `customer_id`, `vehicle_id`, `booking_code` (UNIQUE) |
| `assignments` | Điều phối khoang & kỹ thuật viên | `assignment_id` | `booking_id`, `bay_id`, `technician_id` -> `staff` |
| `job_cards` | Thẻ theo dõi thi công xưởng | `job_id` | `booking_id` (UNIQUE), `assignment_id` |
| `job_card_services` | Từng hạng mục dịch vụ trong Job Card | `job_service_id` | `job_id`, `service_id`, `booking_service_id`, `additional_request_id` |
| `quality_checks` | Phiếu nghiệm thu chất lượng (QC) | `qc_id` | `job_id`, `checker_id` -> `staff` |
| `invoices` | Hóa đơn quyết toán | `invoice_id` | `booking_id` (UNIQUE) |
| `payments` | Giao dịch thu tiền hóa đơn | `payment_id` | `invoice_id`, `transaction_reference` (UNIQUE) |
| `audit_logs` | Nhật ký hoạt động tập trung 5 tác nhân | `audit_id` | `actor_user_id` -> `users`, lưu `old_value`/`new_value` |
