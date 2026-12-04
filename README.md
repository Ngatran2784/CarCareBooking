# CarCareBooking - Hệ thống Quản lý Đặt lịch & Điều phối Dịch vụ Chăm sóc Xe

Dự án Java Web xây dựng theo kiến trúc MVC chuẩn thực hành Jakarta Servlet 6.0, JSP, JSTL và JDBC trên Apache Tomcat 10.1, sử dụng MySQL hoặc MariaDB.

**Chức năng chính**

- Quản lý tài khoản, xác thực, phân quyền, khách hàng và phương tiện.
- Quản lý danh mục dịch vụ, lịch sử giá, nhân viên, kỹ năng và ca làm việc.
- Đặt lịch chăm sóc xe, quản lý khoang và lịch bảo trì, điều phối kỹ thuật viên và khoang.
- Tiếp nhận xe, quản lý phiếu công việc, dịch vụ phát sinh, hình ảnh trước và sau chăm sóc, kiểm tra chất lượng (QC).
- Lập hóa đơn, thanh toán, bàn giao xe và đánh giá dịch vụ.
- Thông báo, thống kê, báo cáo và cấu hình hệ thống.

---

## 1. Công nghệ sử dụng
- **Ngôn ngữ**: Java 17 (OpenJDK / Eclipse Temurin LTS)
- **Quản lý dự án & Build**: Apache Maven 3.9+ (đóng gói WAR, đã kiểm thử với Maven 3.10.0)
- **Web Standard**: Jakarta Servlet API 6.0, Jakarta Pages (JSP) 3.1 và JSTL 3.0 (Jakarta EE 10)
- **Cơ sở dữ liệu**: MySQL 8.x / MariaDB, mặc định cổng `3306`. Đã kiểm thử với MariaDB 10.4.32. Chưa kiểm thử riêng trên MySQL 8.x.
- **Kết nối CSDL**: MySQL Connector/J 8.3.0 qua `DBContext` tập trung
- **Máy chủ Web**: Apache Tomcat 10.1.x (đã kiểm thử với 10.1.61)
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
│   ├── 01_schema.sql                     # DDL khởi tạo 32 bảng, khóa và index
│   ├── 02_seed_data.sql                  # Dữ liệu khởi tạo và tài khoản mẫu
│   ├── README.md                         # Hướng dẫn cài mới và nâng cấp CSDL
│   └── migrations/                       # Migration cho CSDL đã tồn tại
│       ├── 001_upgrade_legacy_schema.sql
│       ├── 002_add_audit_logs.sql
│       └── 003_normalize_sample_codes.sql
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
│   │   │   └── util/                     (SecurityUtil, ValidationUtil, FormatUtil, CsrfUtil)
│   │   ├── resources/
│   │   │   └── db.properties.example     (File mẫu cấu hình kết nối CSDL - cổng 3306)
│   │   └── webapp/
│   │       ├── index.jsp                 (Trang chủ điều hướng)
│   │       ├── assets/                   (CSS, JavaScript, hình ảnh)
│   │       └── WEB-INF/
│   │           ├── web.xml               (Cấu hình Filter, Servlet & Session)
│   │           └── views/                (Giao diện JSP theo từng phân hệ)
│   └── test/java/com/carcare/            (Bộ kiểm thử tự động JUnit 5 - 68 ca kiểm thử)
```

---

## 3. Hướng dẫn Cài đặt Môi trường (Yêu cầu Tiên quyết)

Clone repository và mở thư mục dự án trong CMD hoặc PowerShell.

```cmd
git clone https://github.com/Ngatran2784/CarCareBooking.git
cd CarCareBooking
```

### 3.1. Cài đặt Java 17
1. Cài đặt **JDK 17 LTS** (ví dụ: [Eclipse Adoptium Temurin 17](https://adoptium.net/temurin/releases/?version=17)).
2. Thiết lập biến môi trường hệ thống:
   - `JAVA_HOME`: Trỏ tới thư mục cài đặt JDK 17.
   - Bổ sung `%JAVA_HOME%\bin` vào biến `PATH`.
3. Kiểm tra bằng lệnh: `java -version` (yêu cầu hiển thị `openjdk version "17.x.x"`).

### 3.2. Cài đặt Apache Maven
1. Cài đặt **Apache Maven 3.9+** từ [Maven Download](https://maven.apache.org/download.cgi).
2. Bổ sung đường dẫn thư mục `bin` của Maven vào biến `PATH`.
3. Kiểm tra bằng lệnh: `mvn -v`.

### 3.3. Cài đặt Apache Tomcat 10.1
1. Tải và giải nén **Apache Tomcat 10.1.x**.
2. Đặt biến môi trường `CATALINA_HOME` trỏ tới thư mục giải nén. Script Windows ưu tiên `TOMCAT_HOME` nếu biến này đã được đặt, sau đó mới dùng `CATALINA_HOME`.
3. Cổng HTTP mặc định của Tomcat là `8080`.

### 3.4. Cấu hình Cơ sở dữ liệu MySQL / MariaDB (Mặc định Cổng 3306)
1. Khởi động MySQL hoặc MariaDB trên cổng `3306`. Thêm thư mục chứa chương trình `mysql` vào `PATH` và kiểm tra bằng `mysql --version`.
2. **Cài đặt mới:** Chạy hai lệnh sau từ thư mục gốc dự án bằng **CMD**. Bỏ `-p` nếu tài khoản cục bộ dùng mật khẩu trống. Sau khi nạp schema và seed, có thể chuyển sang mục 3.5.

   ```cmd
   mysql -h 127.0.0.1 -P 3306 -u root -p --default-character-set=utf8mb4 < database/01_schema.sql
   mysql -h 127.0.0.1 -P 3306 -u root -p --default-character-set=utf8mb4 < database/02_seed_data.sql
   ```

   Trong **PowerShell**, dùng cú pháp `source` của trình khách MySQL để nạp tệp.

   ```powershell
   mysql -h 127.0.0.1 -P 3306 -u root -p --default-character-set=utf8mb4 -e "source database/01_schema.sql"
   mysql -h 127.0.0.1 -P 3306 -u root -p --default-character-set=utf8mb4 -e "source database/02_seed_data.sql"
   ```

3. **Nâng cấp CSDL hiện có:** Sao lưu trước khi chạy `001_upgrade_legacy_schema.sql` và `002_add_audit_logs.sql` theo thứ tự. Chỉ chạy tiếp `003_normalize_sample_codes.sql` nếu cần chuẩn hóa mã dữ liệu mẫu cũ. Dùng cú pháp CMD hoặc PowerShell ở trên với đường dẫn tương ứng dưới `database/migrations/`. Bỏ qua seed khi nâng cấp. Xem [database/README.md](database/README.md) để biết phạm vi của từng migration.

### 3.5. Cấu hình Kết nối JDBC (`db.properties`)
1. Khi chạy Maven từ mã nguồn, có thể sao chép `src/main/resources/db.properties.example` thành `src/main/resources/db.properties` và điền thông tin kết nối cục bộ. Git bỏ qua tệp này.
2. WAR loại trừ `db.properties`. Đặt các biến sau cho tiến trình chạy Tomcat.
   - `DB_HOST`, `DB_PORT` và `DB_NAME` mặc định lần lượt là `127.0.0.1`, `3306` và `carcare_db`.
   - `DB_USER` mặc định là `root`. Đặt `DB_PASS` hoặc `DB_PASSWORD` theo tài khoản MySQL/MariaDB cục bộ.
   - `DB_DRIVER` mặc định là `com.mysql.cj.jdbc.Driver`. `DB_URL` có thể chỉ định toàn bộ chuỗi JDBC và được ưu tiên khi kết nối.

   Ví dụ trong **CMD**. Thay tài khoản, mật khẩu và đường dẫn trong ví dụ bằng giá trị trên máy của bạn.

   ```cmd
   set "DB_USER=root"
   set "DB_PASS=your_mysql_password"
   set "CATALINA_HOME=tomcat_installation_path"
   ```

   Ví dụ tương đương trong **PowerShell**.

   ```powershell
   $env:DB_USER = 'root'
   $env:DB_PASS = 'your_mysql_password'
   $env:CATALINA_HOME = 'tomcat_installation_path'
   ```

   Nếu dùng cổng CSDL khác, cập nhật cả `-P` trong lệnh SQL và `DB_PORT` cho ứng dụng.

---

## 4. Hướng dẫn Đóng gói WAR và Triển khai Tomcat

### 4.1. Đóng gói WAR bằng Maven
Chạy lệnh đóng gói:
```cmd
mvn clean package
```
Tệp WAR thành phẩm được tạo tại: `target/carcare.war`.

### 4.2. Triển khai lên Tomcat
1. Sao chép `target/carcare.war` vào `webapps` bên dưới `CATALINA_BASE`. Nếu không đặt `CATALINA_BASE`, dùng `webapps` bên dưới `CATALINA_HOME`.
2. Khởi động Tomcat trong cùng terminal đã đặt biến môi trường JDBC.

   **CMD**

   ```cmd
   "%CATALINA_HOME%\bin\catalina.bat" run
   ```

   **PowerShell**

   ```powershell
   & "$env:CATALINA_HOME\bin\catalina.bat" run
   ```

3. Mở trình duyệt và truy cập **http://localhost:8080/carcare/**.

### 4.3. Chạy bằng script trên Windows
Script đóng gói WAR, triển khai và khởi động Tomcat. Dùng các biến môi trường đã đặt ở mục 3.5.

```cmd
scripts\run-tomcat.bat
```

Trong PowerShell, chạy `.\scripts\run-tomcat.bat`. Nếu instance đã cấu hình Connector HTTP khác `8080`, đặt `CARCARE_HTTP_PORT` cùng giá trị để script kiểm tra đúng cổng. Biến này chỉ phục vụ script. Cổng lắng nghe do Tomcat cấu hình.

---

## 5. Hướng dẫn Chạy Kiểm thử (Testing)

Khởi tạo CSDL kiểm thử riêng bằng schema và seed ở mục 3.4. Đặt thông tin JDBC trỏ tới CSDL kiểm thử theo mục 3.5. Kiểm tra `DB_URL` nếu đã đặt vì biến này có thể ghi đè đích kết nối.

**Không chạy kiểm thử có thao tác ghi trên CSDL chính.** Một số test tích hợp chỉ chạy khi bật `CARCARE_DB_TESTS=true`.

**CMD**

```cmd
set "CARCARE_DB_TESTS=true"
mvn clean verify
```

**PowerShell**

```powershell
$env:CARCARE_DB_TESTS = 'true'
mvn clean verify
```

- Lượt chạy với MariaDB kiểm thử đạt **68/68 ca JUnit**, 0 ca bỏ qua.
- Kết quả kiểm thử Surefire được lưu tại `target/surefire-reports/`.
- Tài liệu kịch bản kiểm thử chi tiết nằm tại [docs/test-cases.md](docs/test-cases.md).

---

## 6. Danh sách Tài khoản Mẫu và Phân quyền Vai trò

Các tài khoản dưới đây đến từ seed và dùng cho môi trường phát triển hoặc trình diễn cục bộ.

| Vai trò | Tên đăng nhập | Mật khẩu mẫu | Quyền hạn chính |
|---|---|---|---|
| **Quản trị viên** | `admin` | `Admin@123` | Quản trị hệ thống, quản lý người dùng (`/users`), cấu hình và nhật ký hoạt động |
| **Quản lý cơ sở** | `manager` | `Manager@123` | Bảng điều phối, quản lý dịch vụ, khoang, nhân sự, ca trực, QC và báo cáo doanh thu |
| **Nhân viên lễ tân** | `receptionist` | `Recept@123` | Tiếp nhận xe, check-in, quản lý lịch hẹn, xuất hóa đơn & thanh toán |
| **Kỹ thuật viên** | `technician` | `Tech@123` | Thực hiện thẻ công việc (Job Card), kiểm tra hiện trạng xe, thi công và gửi yêu cầu QC |
| **Khách hàng** | `customer` | `Cust@123` | Đặt lịch dịch vụ, xem xe của mình, duyệt dịch vụ phát sinh, xem hóa đơn |
| **Tài khoản khóa** | `locked_user` | `Locked@123` | Kiểm thử từ chối truy cập (Tài khoản bị khóa bởi quản trị viên) |

### Chức năng Đăng ký & Quên mật khẩu
- **Đăng ký khách hàng mới**: Truy cập `/auth?action=register`. Dữ liệu đăng ký tự động tạo tài khoản `users`, phân vai trò `CUSTOMER` và sinh hồ sơ khách hàng `customers`.
- **Yêu cầu đặt lại mật khẩu**: Truy cập `/auth?action=forgot`. Mặc định ứng dụng hướng dẫn liên hệ quản trị viên. Tính năng gửi email chưa được tích hợp.
- **Kiểm thử khôi phục cục bộ**: Thêm `-Dcarcare.localPasswordReset=true` vào `CATALINA_OPTS` trước khi khởi động Tomcat, sau đó mở ứng dụng qua `localhost` và nhập email của tài khoản đang hoạt động. Liên kết chỉ được hiển thị khi chế độ này bật và yêu cầu đến từ địa chỉ loopback. Token ngẫu nhiên dùng một lần, hết hạn sau 30 phút và chỉ lưu giá trị băm SHA-256 trong CSDL.

  **CMD**

  ```cmd
  set "CATALINA_OPTS=%CATALINA_OPTS% -Dcarcare.localPasswordReset=true"
  ```

  **PowerShell**

  ```powershell
  $env:CATALINA_OPTS = "$env:CATALINA_OPTS -Dcarcare.localPasswordReset=true"
  ```

---

## 7. Khắc phục Sự cố Thường gặp (Troubleshooting)

1. **Cổng 8080 bị chiếm dụng (Address already in use):**
   - Kiểm tra tiến trình đang chiếm cổng: `netstat -ano | findstr :8080`.
   - Đối chiếu PID với instance Tomcat của dự án. Nếu đúng instance đang chạy, mở ứng dụng trên instance đó. Nếu cổng thuộc dịch vụ khác, kiểm tra cấu hình của instance Tomcat dành cho dự án trước khi triển khai.
2. **Lỗi kết nối CSDL (Access denied / Communications link failure):**
   - Kiểm tra MySQL/MariaDB đang lắng nghe trên cổng đã cấu hình (mặc định `3306`).
   - Kiểm tra biến môi trường JDBC của tiến trình Tomcat, đặc biệt `DB_PORT`, `DB_USER`, `DB_PASS` và `DB_URL` nếu có.
   - DBContext sẽ thông báo chính xác Host, Port và Database gặp lỗi để hỗ trợ chẩn đoán.
3. **Lỗi hiển thị ký tự tiếng Việt (Lỗi font / Mojibake):**
   - Đảm bảo cơ sở dữ liệu sử dụng bảng mã `utf8mb4` và collation `utf8mb4_unicode_ci`.
   - `EncodingFilter` tự động thiết lập UTF-8 cho toàn bộ Request và Response.
