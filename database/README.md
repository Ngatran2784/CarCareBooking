# Cơ sở dữ liệu SQL Server 2022

Dự án dùng SQL Server 2022 (cổng `1433`) và quản trị bằng SSMS.

```text
database/
├── README.md
└── sqlserver/
    ├── 01_schema.sql      # Tạo CSDL carcare_db, 32 bảng, khóa ngoại, index, ràng buộc
    └── 02_seed_data.sql   # Dữ liệu mẫu cho 5 vai trò (chỉ nạp vào CSDL mới)
```

## Cài đặt mới

1. Mở SSMS, kết nối `127.0.0.1,1433` bằng **Windows Authentication** (bật **Trust server certificate** nếu SSMS báo lỗi chứng chỉ cục bộ).
2. Mở và chạy lần lượt `sqlserver/01_schema.sql`, sau đó `sqlserver/02_seed_data.sql`.
3. Có thể chạy bằng dòng lệnh:

   ```powershell
   sqlcmd -S 127.0.0.1,1433 -E -C -b -f 65001 -i database\sqlserver\01_schema.sql
   sqlcmd -S 127.0.0.1,1433 -E -C -b -f 65001 -i database\sqlserver\02_seed_data.sql
   ```

`02_seed_data.sql` chỉ nạp vào CSDL mới (script dừng nếu bảng `users` hoặc `bookings` đã có dữ liệu). Ngày của dữ liệu mẫu được tính tương đối theo ngày chạy script.

## Tạo CSDL kiểm thử riêng

Để kiểm thử mà không ảnh hưởng dữ liệu đang dùng, sao chép hai script, thay mọi chỗ `carcare_db` bằng tên khác (ví dụ `carcare_test`) rồi chạy như trên. Trỏ ứng dụng hoặc JUnit tới CSDL đó bằng biến môi trường `DB_URL` (xem README dự án).

## Tài khoản mẫu

| Vai trò | Tên đăng nhập | Mật khẩu phát triển | Trạng thái |
|---|---|---|---|
| Quản trị viên (`ADMIN`) | `admin` | `Admin@123` | `ACTIVE` |
| Quản lý cơ sở (`MANAGER`) | `manager` | `Manager@123` | `ACTIVE` |
| Lễ tân tiếp nhận (`RECEPTIONIST`) | `receptionist` | `Recept@123` | `ACTIVE` |
| Kỹ thuật viên (`TECHNICIAN`) | `technician` | `Tech@123` | `ACTIVE` |
| Khách hàng (`CUSTOMER`) | `customer` | `Cust@123` | `ACTIVE` |
| Tài khoản bị khóa (`CUSTOMER`) | `locked_user` | `Locked@123` | `LOCKED` |
