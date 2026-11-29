# CarCareBooking - Hệ thống Quản lý Đặt lịch & Điều phối Dịch vụ Chăm sóc Xe

Dự án Java Web xây dựng theo kiến trúc MVC chuẩn thực hành Jakarta Servlet 6.0, JSP/JSTL 3.0, JDBC và MySQL 8.x trên máy chủ ứng dụng Apache Tomcat 10.1.

---

## 1. Công nghệ sử dụng
- **Ngôn ngữ**: Java 17 (OpenJDK / Eclipse Temurin LTS)
- **Quản lý dự án & Build**: Apache Maven 3.9+ (WAR packaging)
- **Web Standard**: Jakarta Servlet API 6.0, JSP / JSTL 3.0 (Jakarta EE 10)
- **Cơ sở dữ liệu**: MySQL 8.x / MariaDB (mặc định cổng `3306`, cho phép đổi cổng qua cấu hình)
- **Kết nối CSDL**: MySQL Connector/J 8.3.0 qua `DBContext` tập trung
- **Máy chủ Web**: Apache Tomcat 10.1.x
- **Bảo mật**: Mật khẩu băm an toàn với BCrypt (work factor 10), Token SHA-256 dùng một lần có thời hạn, chống Session Fixation, CSRF Token và RBAC Filter phân quyền theo hành động
- **Unit Testing**: JUnit 5 (Jupiter 5.10.2)
- **Giao diện**: HTML5, CSS3, JavaScript, Bootstrap 5 CDN, Bootstrap Icons

---

## 2. Cấu trúc thư mục dự án
```text
CarCareBooking/
├── pom.xml                               # Cấu hình Maven dependencies & WAR packaging
├── README.md                             # Hướng dẫn cài đặt & vận hành hệ thống
├── .gitignore                            # Loại trừ file nhạy cảm và target/
├── .vscode/
│   └── extensions.json                   # Danh sách extension Java khuyến nghị
├── database/
│   ├── schema.sql                        # DDL khởi tạo cấu trúc 30 bảng CSDL và indexes
│   ├── seed.sql                          # Dữ liệu mẫu ban đầu (tài khoản, khoang bãi, dịch vụ)
│   └── migrations/                       # Các migration chuẩn hóa an toàn
│       ├── 001_add_password_reset_tokens.sql
│       ├── 002_add_admin_employee_profile.sql
│       ├── 003_operations_and_vehicle_baseline.sql
│       └── 004_shared_foundation_standardization.sql
├── docs/
│   ├── database-design.md                # Thiết kế chi tiết CSDL
│   ├── user-story.md                     # Đặc tả Product Backlog (US-01 đến US-15)
│   ├── test-cases.md                     # Kịch bản kiểm thử chi tiết
│   ├── test-execution-report.md          # Báo cáo thực thi kiểm thử
│   └── defect-log.md                     # Nhật ký xử lý lỗi
├── scripts/
│   └── run-tomcat.bat                    # Script tự động build, deploy và chạy Tomcat
├── src/
│   ├── main/
│   │   ├── java/com/carcare/
│   │   │   ├── controller/               (Các Servlet điều hướng MVC)
│   │   │   ├── dal/                      (Lớp DAO & DBContext kết nối CSDL)
│   │   │   ├── filter/                   (EncodingFilter UTF-8, AuthFilter phân quyền)
│   │   │   ├── model/                    (Các thực thể dữ liệu JavaBean, DTO & Enums)
│   │   │   ├── service/                  (Lớp xử lý nghiệp vụ)
│   │   │   └── util/                     (SecurityUtil, Validation, DateTime, FormatUtil, CsrfUtil)
│   │   ├── resources/
│   │   │   ├── db.properties.example     (File mẫu cấu hình kết nối CSDL - cổng 3306)
│   │   │   └── db.properties             (File cấu hình cục bộ - được .gitignore bảo vệ)
│   │   └── webapp/
│   │       ├── index.jsp                 (Trang chủ điều hướng)
│   │       ├── assets/                   (CSS chuẩn sáng #F8FAFC, JS, hình ảnh)
│   │       └── WEB-INF/
│   │           ├── web.xml               (Cấu hình Filter, Servlet & Session)
│   │           └── views/                (Giao diện JSP theo từng phân hệ)
│   └── test/java/com/carcare/            (Bộ kiểm thử tự động JUnit 5 - 33 test cases)
```

---

## 3. Hướng dẫn Cài đặt Môi trường (Yêu cầu Tiên quyết)

### 3.1. Cài đặt Java 17
1. Cài đặt **JDK 17 LTS** (ví dụ: [Eclipse Adoptium Temurin 17](https://adoptium.net/temurin/releases/?version=17)).
2. Thiết lập biến môi trường hệ thống:
   - `JAVA_HOME`: Trỏ tới thư mục cài đặt JDK 17 (ví dụ: `C:\Program Files\Eclipse Adoptium\jdk-17.0.21.9-hotspot`).
   - Bổ sung `%JAVA_HOME%\bin` vào biến `PATH`.
3. Kiểm tra bằng lệnh: `java -version` (yêu cầu hiển thị `openjdk version "17.x.x"`).

### 3.2. Cài đặt Apache Maven
1. Cài đặt **Apache Maven 3.9+** từ [Maven Download](https://maven.apache.org/download.cgi).
2. Bổ sung đường dẫn thư mục `bin` của Maven vào biến `PATH`.
3. Kiểm tra bằng lệnh: `mvn -v`.

### 3.3. Cài đặt Apache Tomcat 10.1
1. Tải và giải nén **Apache Tomcat 10.1.x** (ví dụ: `C:\apache-tomcat-10.1.61`).
2. Đặt biến môi trường `CATALINA_HOME` trỏ tới thư mục giải nén.

### 3.4. Cấu hình Cơ sở dữ liệu MySQL (Mặc định Cổng 3306)
1. Khởi động MySQL / MariaDB trên cổng `3306` (ví dụ bật MySQL trên XAMPP hoặc MySQL Service).
2. Tạo cơ sở dữ liệu và nạp dữ liệu khởi tạo theo thứ tự chuẩn:
   ```bash
   mysql -h 127.0.0.1 -P 3306 -u root -p < database/schema.sql
   mysql -h 127.0.0.1 -P 3306 -u root -p < database/seed.sql
   ```
3. Chạy các tệp migration bổ sung trong thư mục `database/migrations/`:
   ```bash
   mysql -h 127.0.0.1 -P 3306 -u root -p < database/migrations/001_add_password_reset_tokens.sql
   mysql -h 127.0.0.1 -P 3306 -u root -p < database/migrations/002_add_admin_employee_profile.sql
   mysql -h 127.0.0.1 -P 3306 -u root -p < database/migrations/003_operations_and_vehicle_baseline.sql
   mysql -h 127.0.0.1 -P 3306 -u root -p < database/migrations/004_shared_foundation_standardization.sql
   ```
   *(Nếu máy bạn sử dụng MySQL cổng khác như 3307, chỉ cần thay `-P 3306` thành `-P 3307`)*.

### 3.5. Cấu hình Kết nối JDBC (`db.properties`)
1. Sao chép tệp `src/main/resources/db.properties.example` thành `src/main/resources/db.properties`.
2. Điền thông tin kết nối MySQL của máy bạn (mặc định cổng 3306):
   ```properties
   db.driver=com.mysql.cj.jdbc.Driver
   db.host=127.0.0.1
   db.port=3306
   db.name=carcare_db
   db.username=root
   db.password=your_mysql_password
   ```
   *(Lưu ý: Không commit tệp `db.properties` có chứa mật khẩu lên Git repository; tệp này đã được khai báo trong `.gitignore`)*.
3. **Cấu hình qua Biến Môi Trường (Khuyến nghị cho CI/CD hoặc Docker):**
   Hệ thống hỗ trợ tự động các biến môi trường:
   - `DB_HOST`: Địa chỉ máy chủ CSDL (mặc định: `127.0.0.1`)
   - `DB_PORT`: Cổng MySQL (mặc định: `3306`)
   - `DB_NAME`: Tên database (mặc định: `carcare_db`)
   - `DB_USER`: Tên tài khoản kết nối (mặc định: `root`)
   - `DB_PASS` hoặc `DB_PASSWORD`: Mật khẩu tài khoản
   - `DB_URL`: Chuỗi kết nối JDBC hoàn chỉnh nếu muốn ghi đè toàn bộ

---

## 4. Hướng dẫn Đóng gói WAR và Triển khai Tomcat

### 4.1. Đóng gói WAR bằng Maven
Chạy lệnh đóng gói:
```bash
mvn clean package
```
Tệp WAR thành phẩm được tạo tại: `target/carcare.war`.

### 4.2. Triển khai lên Tomcat
1. Sao chép tệp `target/carcare.war` vào thư mục `%CATALINA_HOME%\webapps\`.
2. Khởi động Tomcat:
   ```cmd
   %CATALINA_HOME%\bin\catalina.bat run
   ```
3. Mở trình duyệt và truy cập: **`http://localhost:8080/carcare/`** (hoặc `/carcare/home`).

---

## 5. Hướng dẫn Chạy Kiểm thử (Testing)

Chạy toàn bộ bộ kiểm thử tự động JUnit 5:
```bash
mvn clean verify
```
- Kết quả kiểm thử Surefire được lưu tại: `target/surefire-reports/`.
- Tài liệu kịch bản kiểm thử chi tiết: [docs/test-cases.md](file:///d:/DAJAVA/CarCareBooking/docs/test-cases.md).
- Nhật ký ghi nhận lỗi: [docs/defect-log.md](file:///d:/DAJAVA/CarCareBooking/docs/defect-log.md).

---

## 6. Danh sách Tài khoản Mẫu và Phân quyền Vai trò

| Vai trò | Tên đăng nhập | Mật khẩu mẫu | Quyền hạn chính |
|---|---|---|---|
| **Quản trị viên** | `admin` | `Admin@123` | Quản trị hệ thống, quản lý người dùng (`/users`), danh mục dịch vụ, khoang bãi |
| **Quản lý cơ sở** | `manager` | `Manager@123` | Bảng điều phối, quản lý nhân sự, ca trực, báo cáo doanh thu |
| **Nhân viên lễ tân** | `receptionist` | `Recept@123` | Tiếp nhận xe, check-in, quản lý lịch hẹn, xuất hóa đơn & thanh toán |
| **Kỹ thuật viên** | `technician` | `Tech@123` | Thực hiện thẻ công việc (Job Card), kiểm tra hiện trạng xe, kiểm định QC |
| **Khách hàng** | `customer` | `Cust@123` | Đặt lịch dịch vụ, xem xe của mình, duyệt dịch vụ phát sinh, xem hóa đơn |
| **Tài khoản khóa** | `locked_user` | `Locked@123` | Kiểm thử từ chối truy cập (Tài khoản bị khóa bởi quản trị viên) |

### Chức năng Đăng ký & Quên mật khẩu
- **Đăng ký khách hàng mới**: Truy cập `/auth?action=register`. Dữ liệu đăng ký tự động tạo tài khoản `users`, phân vai trò `CUSTOMER` và sinh hồ sơ khách hàng `customers`.
- **Yêu cầu đặt lại mật khẩu**: Truy cập `/auth?action=forgot`. Nhập email đã đăng ký. Hệ thống sinh token ngẫu nhiên an toàn (chỉ lưu hash SHA-256) hết hạn sau 30 phút. Trên môi trường `localhost`, liên kết đổi mật khẩu được hiển thị trực tiếp để tiện thử nghiệm.

---

## 7. Khắc phục Sự cố Thường gặp (Troubleshooting)

1. **Cổng 8080 bị chiếm dụng (Address already in use):**
   - Kiểm tra tiến trình đang chiếm cổng: `netstat -ano | findstr :8080`.
   - Dừng tiến trình cũ hoặc đổi cổng sang 8081 trong `%CATALINA_HOME%\conf\server.xml`.
2. **Lỗi kết nối CSDL (Access denied / Communications link failure):**
   - Kiểm tra dịch vụ MySQL đang chạy đúng cổng cấu hình (3307 hoặc 3306).
   - Kiểm tra `db.port`, `db.username`, `db.password` trong `src/main/resources/db.properties`.
   - DBContext sẽ thông báo chính xác Host, Port và Database gặp lỗi để hỗ trợ chẩn đoán.
3. **Lỗi hiển thị ký tự tiếng Việt (Lỗi font / Mojibake):**
   - Đảm bảo cơ sở dữ liệu sử dụng bảng mã `utf8mb4` và collation `utf8mb4_unicode_ci`.
   - `EncodingFilter` tự động thiết lập UTF-8 cho toàn bộ Request và Response.
