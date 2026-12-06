# Nhật ký Ghi nhận và Xử lý Sự cố Kỹ thuật (Defect Log): CarCareBooking

Tài liệu này ghi nhận các sự cố kỹ thuật phát hiện trong quá trình kiểm thử, rà soát mã nguồn và chuẩn hóa cơ sở dữ liệu của hệ thống CarCareBooking, kèm theo phân tích nguyên nhân gốc rễ (Root Cause), giải pháp khắc phục và kết quả kiểm tra xác minh.

Tên tệp và migration trong các mục lịch sử tương ứng với phiên bản lúc phát hiện. Dùng [hướng dẫn cơ sở dữ liệu hiện tại](../database/README.md) để cài đặt hoặc nâng cấp.

---

## Bảng Tổng hợp Danh sách Sự cố (Defect Tracking Matrix)

| Mã Lỗi | Module / Vị trí | Mô tả sự cố | Mức độ nghiêm trọng | Trạng thái | Ngày phát hiện | Ngày đóng |
|---|---|---|---|---|---|---|
| **DEF-01** | Database & UI | Lỗi mã hóa ký tự tiếng Việt (Mojibake) trong CSDL `carcare_db` | **HIGH** | **CLOSED / VERIFIED** | 2026-11-10 | 2026-11-10 |
| **DEF-02** | Database / Auth | Thiếu bảng `password_reset_tokens` trong CSDL MySQL môi trường chạy | **HIGH** | **CLOSED / VERIFIED** | 2026-11-14 | 2026-11-14 |
| **DEF-03** | Database / Employee | Tài khoản `admin` thiếu hồ sơ trong bảng `employees` | **MEDIUM** | **CLOSED / VERIFIED** | 2026-11-14 | 2026-11-14 |
| **DEF-04** | Git / Workflow | Nhánh tính năng cũ chưa đồng bộ với nhánh chính `main` | **LOW** | **RESOLVED** | 2026-11-14 | 2026-11-28 |

---

## Chi tiết Từng Sự cố và Phương án Xử lý

### DEF-01: Lỗi hiển thị sai ký tự tiếng Việt (Mojibake)
- **Vị trí ảnh hưởng:** Bảng `users`, `service_bays`, `roles`, `customers`, `services` và hiển thị trên Dashboard/Header.
- **Triệu chứng:**
  - Tên người dùng hiển thị thành `Quß║ún Trß╗ï Vi├¬n Hß╗ç Thß╗æng`.
  - Tên khoang dịch vụ hiển thị thành `Khoang Rß╗¡a Xe 01 (Bay 1)`.
- **Nguyên nhân gốc rễ (Root Cause):**
  - File `seed.sql` lưu định dạng UTF-8 nhưng ban đầu thiếu chỉ thị kết nối `SET NAMES utf8mb4;`. Khi nạp bằng console Windows, tiến trình sử dụng bảng mã mặc định gửi byte lên MySQL, dẫn đến chuyển đổi ký tự kép (double encoding) trong CSDL.
- **Biện pháp khắc phục (Fix):**
  1. Sử dụng kết nối JDBC với tham số UTF-8 chuẩn để cập nhật lại toàn bộ các bản ghi trong MySQL.
  2. Bổ sung `SET NAMES utf8mb4; SET CHARACTER SET utf8mb4;` ngay sau lệnh `USE carcare_db;` trong cả 2 tệp `schema.sql` và `seed.sql`.
  3. Chuẩn hóa tham số `useUnicode=true&characterEncoding=UTF-8` trong `db.properties.example` và `DBContext.java`.
- **Kết quả xác minh (Verification):**
  - Đã truy vấn kiểm tra dữ liệu trong MySQL và giao diện web: 0 chuỗi ký tự lỗi, 100% tiếng Việt hiển thị chính xác.

---

### DEF-02: Thiếu bảng `password_reset_tokens` trong CSDL MySQL môi trường chạy
- **Vị trí ảnh hưởng:** `PasswordResetDAO.java`, chức năng Quên mật khẩu (`/auth?action=forgot`), bài kiểm thử `RegistrationPasswordResetTest`.
- **Triệu chứng:**
  - Nhật ký log máy chủ báo lỗi: `Table 'carcare_db.password_reset_tokens' doesn't exist`.
  - Các bài kiểm thử `tokenIsSingleUse` và `tokenExpiresAndSuperseded` bị FAIL.
- **Nguyên nhân gốc rễ (Root Cause):**
  - Chức năng quên mật khẩu được bổ sung câu lệnh CREATE TABLE vào `database/sqlserver/01_schema.sql`, nhưng CSDL `carcare_db` trên một số môi trường chạy thử nghiệm được khởi tạo từ trước đó chưa được cập nhật cấu trúc mới.
- **Biện pháp khắc phục (Fix):**
  1. Tạo migration `database/migrations/001_add_password_reset_tokens.sql` lấy chính xác DDL chuẩn từ `schema.sql` (có khóa ngoại FK `users(user_id)` ON DELETE CASCADE và index `idx_prt_user`).
  2. Thực thi migration trên CSDL `carcare_db`.
- **Kết quả xác minh (Verification):**
  - Bảng `password_reset_tokens` đã được tạo hoàn chỉnh.
  - Chức năng Quên mật khẩu hoạt động ổn định, sinh token an toàn.
  - Các bài kiểm thử liên quan chuyển sang **PASS 100%**.

---

### DEF-03: Tài khoản `admin` thiếu hồ sơ trong bảng `employees`
- **Vị trí ảnh hưởng:** Bài kiểm thử `RegistrationPasswordResetTest.staffAccountsLinkedToEmployees`.
- **Triệu chứng:**
  - Assert thất bại: `Mọi tài khoản nhân viên phải có hồ sơ employees ==> expected: <0> but was: <1>`.
  - Truy vấn CSDL cho thấy `user_id = 1` (`admin`, vai trò `ADMIN`) có `employee_id = NULL`.
- **Nguyên nhân gốc rễ (Root Cause):**
  - File `database/02_seed_data.sql` có chỉ định chèn hồ sơ nhân viên `EMP-ADM01` cho admin, nhưng CSDL MySQL đang chạy trước đó chưa được nạp bản ghi này.
- **Biện pháp khắc phục (Fix):**
  1. Tạo migration `database/migrations/002_add_admin_employee_profile.sql` chèn bản ghi `employees` cho `user_id = 1` với mã `EMP-ADM01`, chức vụ `Quản trị hệ thống` và cơ chế `ON DUPLICATE KEY UPDATE` an toàn.
  2. Thực thi migration trên `carcare_db`.
- **Kết quả xác minh (Verification):**
  - Bản ghi nhân viên của tài khoản `admin` đã tồn tại đầy đủ trong CSDL.
  - Bài kiểm thử `staffAccountsLinkedToEmployees` chuyển sang **PASS 100%**.

---

### DEF-04: Đồng bộ kiến trúc xác thực trên các nhánh tính năng
- **Vị trí ảnh hưởng:** Lớp truy cập dữ liệu `UserDAO.java`, kiến trúc phân quyền `AuthFilter`.
- **Triệu chứng:**
  - Nhánh tính năng ban đầu sử dụng phương thức cũ ném checked exception và trả về boolean, khác với chuẩn MVC của nhánh chính trả về đối tượng `User` và lưu session đồng bộ.
- **Nguyên nhân gốc rễ (Root Cause):**
  - Quá trình phát triển module độc lập chưa kịp đồng bộ với kiến trúc Session và Filter dùng chung.
- **Biện pháp khắc phục (Fix):**
  1. Chuẩn hóa `UserDAO.authenticate(username, password)` trả về đối tượng `User` hoàn chỉnh kèm vai trò.
  2. Tích hợp thư viện mã hóa mật khẩu BCrypt vào `SecurityUtil` cho toàn hệ thống.
  3. Toàn bộ mã nguồn thống nhất quy chuẩn kiến trúc MVC chung.
- **Kết quả xác minh (Verification):**
  - 100% các bài kiểm thử xác thực và phân quyền chuyển sang **PASS**.
