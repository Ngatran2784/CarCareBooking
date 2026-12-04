# SQL Server 2022

Mở `sqlserver/01_schema.sql` và `sqlserver/02_seed_data.sql` theo thứ tự trong SSMS. Seed dành cho CSDL mới và nạp dữ liệu demo với các ngày tương đối theo ngày chạy. Hai script cũng dùng được với `sqlcmd -b -f 65001`. Đổi tên CSDL ở cả hai script khi tạo bản kiểm thử. Hướng dẫn chạy ứng dụng nằm trong [README dự án](../README.md).

Các tệp trong thư mục gốc `database` và `database/migrations` bên dưới phục vụ lưu trữ và tra cứu phiên bản MySQL/MariaDB. CSDL SQL Server demo được cài mới. Nếu cần chuyển dữ liệu nghiệp vụ hiện hữu, cần dùng bản sao CSDL MySQL làm nguồn và đối soát dữ liệu sau khi nhập.

## Tài liệu MySQL/MariaDB

Thư mục `database/` được tổ chức tinh gọn cho cả người cài đặt mới lẫn nâng cấp cơ sở dữ liệu cũ đang vận hành trên MySQL 8.x / MariaDB (cổng mặc định `3306`, bộ mã `utf8mb4_unicode_ci`).

---

## 1. Cấu trúc thư mục

```text
database/
├── 01_schema.sql                       # Tạo CSDL carcare_db và toàn bộ 32 bảng, khóa ngoại, index, ràng buộc (chỉ DDL)
├── 02_seed_data.sql                    # Dữ liệu khởi tạo và dữ liệu mẫu đầy đủ cho 5 tác nhân (chạy lại an toàn)
├── README.md                           # Tài liệu hướng dẫn cấu trúc và thực thi SQL
└── migrations/                         # Các bản nâng cấp dành riêng cho CSDL cũ đã tồn tại
    ├── 001_upgrade_legacy_schema.sql   # Đồng bộ các bảng/cột/index thiếu từ các phiên bản trước
    ├── 002_add_audit_logs.sql           # Bổ sung bảng audit_logs phục vụ Nhật ký hoạt động
    └── 003_normalize_sample_codes.sql  # Chuẩn hóa mã dữ liệu mẫu đã nạp ở phiên bản cũ
```

---

## 2. Hướng dẫn Cài đặt mới (Khuyến nghị)

Người cài đặt mới **không cần** chạy các tệp trong `migrations/` — toàn bộ cấu trúc mới nhất đã được tổng hợp đầy đủ trong `01_schema.sql`.

1. Khởi động MySQL / MariaDB trên cổng `3306`.
2. Thực thi lần lượt 2 tệp sau (thêm `-p` nếu tài khoản `root` có mật khẩu):
   ```bash
   mysql -h 127.0.0.1 -P 3306 -u root --default-character-set=utf8mb4 < database/01_schema.sql
   mysql -h 127.0.0.1 -P 3306 -u root --default-character-set=utf8mb4 < database/02_seed_data.sql
   ```
3. Đặt biến môi trường JDBC cho Tomcat theo README dự án. Mặc định dùng cổng `3306` và CSDL `carcare_db`.
4. Khởi chạy ứng dụng bằng `scripts/run-tomcat.bat` hoặc triển khai `target/carcare.war` lên Tomcat 10.1.

> `02_seed_data.sql` bổ sung dữ liệu trong một giao dịch, giữ nguyên bản ghi đã có. Mã lịch `CCB-LH-…` và nhật ký có nhãn `[Dữ liệu mẫu]` nhận diện đợt nạp. Chạy lại tệp không tạo thêm đợt mẫu hoặc dịch ngày của các bản ghi đã tạo.

Nếu đã nạp dữ liệu mẫu phiên bản cũ, chạy `migrations/003_normalize_sample_codes.sql` sau khi sao lưu để chuẩn hóa mã khách, lịch hẹn và giao dịch. Mã hóa đơn hiện được sinh từ ID hóa đơn. Bản ghi nhật ký giữ giá trị lịch sử đã ghi nhận.

---

## 3. Hướng dẫn Nâng cấp Cơ sở dữ liệu Đã Tồn Tại

Nếu máy bạn đã có sẵn CSDL `carcare_db` từ phiên bản trước và muốn giữ nguyên toàn bộ dữ liệu cũ:

1. Sao lưu dự phòng trước khi nâng cấp (tệp backup không lưu lên Git):
   ```bash
   mysqldump -h 127.0.0.1 -P 3306 -u root --default-character-set=utf8mb4 carcare_db > backup_before_upgrade.sql
   ```
2. Chạy lần lượt 2 bản migration nâng cấp:
   ```bash
   mysql -h 127.0.0.1 -P 3306 -u root --default-character-set=utf8mb4 < database/migrations/001_upgrade_legacy_schema.sql
   mysql -h 127.0.0.1 -P 3306 -u root --default-character-set=utf8mb4 < database/migrations/002_add_audit_logs.sql
   ```
   Cả hai tệp đều an toàn **idempotent** (`CREATE TABLE IF NOT EXISTS`, kiểm tra `information_schema` trước khi thêm cột/index, dùng `INSERT IGNORE` cho cấu hình mặc định).

---

## 4. Tài khoản mẫu mặc định (`02_seed_data.sql`)

| Vai trò | Tên đăng nhập | Mật khẩu phát triển | Trạng thái |
|---|---|---|---|
| Quản trị viên (`ADMIN`) | `admin` | `Admin@123` | `ACTIVE` |
| Quản lý cơ sở (`MANAGER`) | `manager` | `Manager@123` | `ACTIVE` |
| Lễ tân tiếp nhận (`RECEPTIONIST`) | `receptionist` | `Recept@123` | `ACTIVE` |
| Kỹ thuật viên (`TECHNICIAN`) | `technician` | `Tech@123` | `ACTIVE` |
| Khách hàng (`CUSTOMER`) | `customer` | `Cust@123` | `ACTIVE` |
| Tài khoản bị khóa (`CUSTOMER`) | `locked_user` | `Locked@123` | `LOCKED` |
