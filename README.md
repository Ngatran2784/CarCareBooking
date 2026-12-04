# CarCareBooking

Ứng dụng web quản lý lịch hẹn chăm sóc xe, điều phối kỹ thuật viên và khoang, tiếp nhận xe, thi công, kiểm định chất lượng (QC), lập hóa đơn, thu tiền và bàn giao. Dự án dùng MVC với Java 17, Jakarta Servlet 6.0, JSP/JSTL, JDBC, Maven và JUnit 5.

## Cài đặt và chạy

Cần JDK 17, Maven 3.9+, Tomcat 10.1.x và MySQL 8.x hoặc MariaDB. Quy trình cài mới đã được kiểm tra với MariaDB 10.4.32. Đặt `JAVA_HOME` trỏ tới JDK, thêm thư mục `bin` của Java, Maven và trình khách MySQL vào `PATH`, rồi kiểm tra bằng `java -version`, `mvn -v` và `mysql --version`.

```sh
git clone https://github.com/Ngatran2784/CarCareBooking.git
cd CarCareBooking
```

1. Khởi động MySQL/MariaDB trên máy phát triển. Từ thư mục gốc dự án, chạy hai lệnh sau trong Command Prompt hoặc Bash. Bỏ `-p` nếu tài khoản quản trị cơ sở dữ liệu cục bộ dùng mật khẩu trống. Có thể thay cổng và tài khoản phù hợp với máy của bạn.

   ```sh
   mysql -h 127.0.0.1 -P 3306 -u root -p --default-character-set=utf8mb4 < database/01_schema.sql
   mysql -h 127.0.0.1 -P 3306 -u root -p --default-character-set=utf8mb4 < database/02_seed_data.sql
   ```

   Hai tệp trên đủ cho cài mới. Với CSDL cũ, xem thứ tự migration và hướng dẫn sao lưu trong [tài liệu cơ sở dữ liệu](database/README.md).

2. Đặt biến môi trường JDBC trong cùng terminal sẽ dùng để chạy Tomcat. Ví dụ dưới đây dùng PowerShell. Thay tài khoản và mật khẩu bằng giá trị trên máy của bạn.

   ```powershell
   $env:DB_HOST = '127.0.0.1'
   $env:DB_PORT = '3306'
   $env:DB_NAME = 'carcare_db'
   $env:DB_USER = 'root'
   $env:DB_PASS = '<mật khẩu MySQL cục bộ>'
   $env:CATALINA_HOME = Read-Host 'Nhập đường dẫn thư mục Tomcat 10.1'
   .\scripts\run-tomcat.bat
   ```

   `DB_URL` là tùy chọn ghi đè URL JDBC. `src/main/resources/db.properties.example` là mẫu cho `db.properties` khi chạy Maven từ mã nguồn. WAR loại trừ cấu hình cục bộ này, nên Tomcat cần nhận biến môi trường của chính tiến trình chạy Tomcat.

3. Mở [http://localhost:8080/carcare/](http://localhost:8080/carcare/). Script Windows build và chép WAR vào `CATALINA_BASE\webapps` rồi chạy Tomcat ở foreground. Khi dùng Connector HTTP khác 8080, đặt `CARCARE_HTTP_PORT` cùng giá trị để script kiểm tra đúng cổng. Cổng thực tế do `server.xml` của Tomcat quyết định.

   Để triển khai thủ công, chạy `mvn clean package`, chép `target/carcare.war` vào thư mục `webapps` của instance đã chọn, rồi chạy `bin/catalina.bat run` trên Windows hoặc `bin/catalina.sh run` trên Linux/macOS trong thư mục cài Tomcat.

## Tài khoản mẫu

Chỉ sử dụng các tài khoản seed sau trên CSDL phát triển hoặc demo.

| Vai trò | Tên đăng nhập | Mật khẩu mẫu | Chức năng chính |
|---|---|---|---|
| ADMIN | `admin` | `Admin@123` | Tài khoản, cấu hình, nhật ký hoạt động |
| MANAGER | `manager` | `Manager@123` | Dịch vụ, khoang, nhân sự, phân ca, điều phối, QC, báo cáo |
| RECEPTIONIST | `receptionist` | `Recept@123` | Lịch hẹn, tiếp nhận xe, hóa đơn, thanh toán, bàn giao |
| TECHNICIAN | `technician` | `Tech@123` | Phiếu công việc, hạng mục thi công, đề xuất phát sinh, gửi QC |
| CUSTOMER | `customer` | `Cust@123` | Xe cá nhân, đặt lịch, duyệt phát sinh, xem hóa đơn, đánh giá |

Ứng dụng hỗ trợ đăng ký khách hàng. Khôi phục mật khẩu qua email chưa được tích hợp.

## Đọc mã nguồn

| Thư mục | Nội dung |
|---|---|
| `src/main/java/com/carcare/controller` | Servlet tiếp nhận request, kiểm tra tham số và chọn JSP hoặc chuyển hướng |
| `src/main/java/com/carcare/service` | Quy tắc nghiệp vụ và điều phối các thao tác |
| `src/main/java/com/carcare/dal` | DAO, câu lệnh SQL, giao dịch và kết nối qua `DBContext` |
| `src/main/java/com/carcare/model` | Đối tượng dữ liệu và trạng thái nghiệp vụ |
| `src/main/java/com/carcare/filter` và `util` | Mã hóa UTF-8, phân quyền, tiện ích validation, CSRF và bảo mật |
| `src/main/webapp/WEB-INF/views` và `assets` | JSP, thành phần giao diện dùng chung, CSS, JavaScript, hình ảnh |
| `database`, `docs`, `scripts`, `src/test/java` | Schema và seed, tài liệu, công cụ chạy, kiểm thử |

Bắt đầu từ form hoặc liên kết trong JSP, tìm đường dẫn tương ứng trong Servlet. Request đi qua các Filter. Servlet gọi Service hoặc DAO tùy chức năng, DAO truy cập CSDL qua JDBC và Servlet đưa kết quả về JSP hoặc chuyển hướng.

| Chặng nghiệp vụ | Mã nguồn nên đọc |
|---|---|
| Đăng nhập và phân quyền | `AuthServlet`, `AuthFilter`, `UserDAO` |
| Chọn xe, dịch vụ, giờ và tạo lịch | `VehicleServlet`, `BookingServlet`, `BookingServiceManager`, `BookingDAO` |
| Ca làm việc, khoang và điều phối thủ công hoặc tự động | `ShiftServlet`, `OperationsDAO`, `OperatingRules`, `DispatchServlet`, `DispatchService.autoAssignBooking`, `DispatchDAO` |
| Check-in, thi công, phát sinh và QC | `WorkOrderController`, `WorkOrderService`, `JobDAO` |
| Hóa đơn, thanh toán và bàn giao | `InvoiceServlet`, `InvoiceService`, `InvoiceDAO`, `PaymentServlet`, `PaymentDAO`, `WorkOrderService` |

## Kiểm thử

Tạo CSDL **riêng** từ schema và seed ở trên. Đặt `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER` và `DB_PASS` trỏ tới CSDL kiểm thử. Nếu có `DB_URL`, cập nhật hoặc bỏ biến này để tránh kết nối nhầm. Một số test ghi dữ liệu và một số test có điều kiện `CARCARE_DB_TESTS`.

```powershell
$env:CARCARE_DB_TESTS = 'true'
mvn clean verify
```

Đọc kết quả trong `target/surefire-reports/`. Tham khảo [kịch bản kiểm thử](docs/test-cases.md), [thiết kế database](docs/database-design.md) và [đặc tả nghiệp vụ](docs/user-story.md).
