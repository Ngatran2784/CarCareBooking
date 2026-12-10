# CarCareBooking

Ứng dụng web quản lý lịch hẹn chăm sóc xe, điều phối kỹ thuật viên và khoang, tiếp nhận xe, thi công, kiểm định chất lượng (QC), lập hóa đơn, thu tiền và bàn giao. Dự án dùng MVC với Java 17, Jakarta Servlet 6.0, JSP/JSTL, JDBC, Maven và JUnit 5.

## Chạy bằng SSMS và Eclipse

Yêu cầu SQL Server 2022, SSMS, Eclipse IDE for Enterprise Java and Web Developers (m2e/WTP), JDK 17, Maven và Tomcat 10.1. Ứng dụng dùng Jakarta Servlet 6.0. Trên Windows, kiểm tra bằng `java -version` và `mvn -v`. Maven cần dùng JDK 17 và có thể tải phụ thuộc ở lần build đầu.

Lấy mã nguồn (nhánh `main` là phiên bản chính thức):

```powershell
git clone <địa chỉ repository trên GitHub> CarCareBooking
cd CarCareBooking
mvn -B clean package -DskipTests
```

Nếu đã clone trước đó, cập nhật bằng `git checkout main` rồi `git pull`, sau đó trong Eclipse chọn **Project → Clean** và **Servers → Clean...** để xóa lớp cũ đã bị gộp hoặc xóa.

### 1. Chuẩn bị cơ sở dữ liệu trong SSMS

1. Trong **SQL Server Configuration Manager**, bật TCP/IP cho instance dùng với dự án và kiểm tra cổng 1433. Nếu thay đổi cấu hình TCP/IP, khởi động lại dịch vụ SQL Server của instance đó. Mở SSMS bằng tài khoản Windows có quyền tạo CSDL nếu cài mới và kết nối đến `127.0.0.1,1433` bằng **Windows Authentication**. Nếu SSMS báo lỗi chứng chỉ khi kết nối cục bộ, bật **Trust server certificate** trong hộp thoại kết nối.
2. Nếu `carcare_db` đã có schema và dữ liệu, dùng bản hiện hữu. Khi cài mới, mở [01_schema.sql](database/sqlserver/01_schema.sql) trong SSMS và nhấn **F5**, sau đó làm tương tự với [02_seed_data.sql](database/sqlserver/02_seed_data.sql). Hai tệp dùng UTF-8 và có các batch `GO`. Nếu dùng `sqlcmd` thay cho SSMS, thêm `-b -f 65001` để dừng khi có lỗi và đọc đúng tiếng Việt.
3. Trong **Object Explorer**, refresh **Databases → carcare_db → Tables**. Có thể kiểm tra dữ liệu bằng truy vấn sau.

   ```sql
   USE [carcare_db];
   SELECT COUNT(*) AS bookings FROM dbo.bookings;
   SELECT username, status FROM dbo.users
   WHERE username IN ('admin','manager','receptionist','technician','customer');
   ```

### 2. Import dự án và chọn JDK 17

1. Trong Eclipse, chọn **File → Import → Maven → Existing Maven Projects**. Chọn thư mục gốc chứa `pom.xml`, tích dự án và chọn **Finish**.
2. Vào **Window → Preferences → Java → Installed JREs**. Thêm **Standard VM** trỏ đến thư mục JDK 17 đã cài và chọn JDK 17 cho dự án. Nếu đã mở bản web cũ trong workspace, cập nhật đúng dự án tại đường dẫn trên.
3. Nhấp phải dự án, chọn **Maven → Update Project**. Trong **Properties → Targeted Runtimes**, chọn **Apache Tomcat v10.1**. Trong **Project Facets**, kiểm tra **Java 17** và **Dynamic Web Module 6.0**. Trong **Properties → Web Project Settings**, đặt **Context root** là `carcare`.

### 3. Cấu hình Tomcat trong Eclipse

1. Mở **Window → Show View → Other → Server → Servers**. Chọn **New → Server → Apache → Tomcat v10.1 Server**. Chọn thư mục Tomcat 10.1 đã giải nén và JDK 17, sau đó thêm dự án vào server. Trong **Properties → Deployment Assembly**, kiểm tra `src/main/webapp` đi vào `/` và **Maven Dependencies** đi vào `/WEB-INF/lib`.
2. Mở server bằng cách nhấp đúp. Trong **Ports**, kiểm tra **HTTP/1.1** là `8080`. Kiểm tra cả cổng shutdown nếu Eclipse báo trùng. Trong **Modules**, xác nhận đường dẫn `/carcare`.
3. Trong trang server, chọn **Open launch configuration → Arguments**. Thêm dòng sau vào **VM arguments**, thay đường dẫn bằng thư mục chứa DLL xác thực của bạn.

   ```text
   -Djava.library.path=C:\Users\<tên-người-dùng>\AppData\Local\CarCareBooking\jdbc
   ```

   Thư mục này cần chứa `mssql-jdbc_auth-12.10.2.x64.dll`. Nên dùng đúng thư mục `%LOCALAPPDATA%\CarCareBooking\jdbc` vì `pom.xml` (khi chạy test) và `scripts/run-tomcat.bat` mặc định tìm DLL tại đó; thư mục khác thì truyền `-Djdbc.auth.dir=...` cho Maven hoặc đặt `JDBC_AUTH_DIR` cho script. Tải gói JDBC 12.10.2 của Microsoft, lấy DLL x64 từ thư mục `auth/x64` và dùng đường dẫn tương ứng. [Tài liệu xác thực JDBC của Microsoft](https://learn.microsoft.com/en-us/sql/connect/jdbc/setting-the-connection-properties)

4. Trong **Open launch configuration → Environment**, thêm biến `DB_URL` với giá trị sau. Lưu cấu hình và khởi động lại server sau mỗi thay đổi biến môi trường.

   ```text
   jdbc:sqlserver://127.0.0.1:1433;databaseName=carcare_db;encrypt=true;trustServerCertificate=true;integratedSecurity=true
   ```

   Với Windows Authentication phải đặt `DB_URL` như trên; khi không có `DB_URL`, ứng dụng tự ghép URL tới `127.0.0.1:1433`, CSDL `carcare_db` và chỉ đăng nhập được bằng `DB_USER`/`DB_PASS`. Có thể thay biến môi trường bằng tệp `src/main/resources/db.properties` sao chép từ `db.properties.example`; tệp này đã nằm trong `.gitignore`, không commit. Windows Authentication dùng tài khoản Windows đang chạy Eclipse. Với SQL Server Authentication, dùng URL bỏ `integratedSecurity=true` và đặt thêm `DB_USER`, `DB_PASS` cho login của ứng dụng. `trustServerCertificate=true` dùng cho máy phát triển với chứng chỉ cục bộ. Môi trường dùng chứng chỉ tin cậy có thể dùng mặc định `encrypt=true`.

5. Chọn **Project → Clean**, chọn riêng dự án CarCareBooking rồi nhấp phải dự án → **Run As → Run on Server**. Chọn server Tomcat 10.1 đã cấu hình. Mở [http://localhost:8080/carcare/](http://localhost:8080/carcare/) và đăng nhập bằng tài khoản mẫu bên dưới. Nếu Eclipse dùng cổng khác, đổi cổng trong địa chỉ.

### Chẩn đoán trong Eclipse

- Nếu Problems báo thiếu `jakarta.servlet.jsp.JspException`, chạy **Maven → Update Project** rồi kiểm tra Maven Dependencies có Jakarta Pages 3.1 và Targeted Runtimes đã chọn Tomcat 10.1. Servlet và Pages API dùng scope `provided` vì Tomcat cung cấp chúng lúc chạy.
- Nếu các tệp JavaScript hợp lệ chứa `?.` bị báo lỗi cú pháp, mở **Properties → Project Facets** và bỏ facet **JavaScript** của JSDT cũ nếu IDE đã thêm. Eclipse Enterprise dùng Wild Web Developer để mở JavaScript. Có thể kiểm tra cú pháp độc lập bằng `node --check <đường-dẫn-tệp.js>`. Giữ các validator Java, JSP và XML đang hoạt động.
- Sau khi Eclipse publish lại lớp Java, nếu Windows Authentication trả về HTTP 503 và Console báo DLL đã được nạp bởi classloader khác, chọn **Servers → Tomcat v10.1 → Restart**. Restart tạo JVM mới cho DLL xác thực.
- Nếu chạy test Maven từ terminal, tránh để Eclipse Clean hoặc build lại dự án cùng lúc vì hai công cụ cùng ghi vào `target`.

### Chạy WAR từ PowerShell

Đặt `DB_URL` bằng URL ở trên, thêm thư mục chứa DLL vào `PATH` cho phiên PowerShell, đặt `CATALINA_HOME` thành thư mục Tomcat 10.1 rồi chạy `.\scripts\run-tomcat.bat`. Script kiểm tra cổng theo `CARCARE_HTTP_PORT` (mặc định 8080). Đặt cổng thực tế trong `server.xml` của Tomcat trước khi dùng script. WAR được build tại `target/carcare.war`. Khi deploy WAR, cấu hình JDBC đi theo biến môi trường của tiến trình Tomcat.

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
| `src/main/java/controller` | Servlet tiếp nhận request, kiểm tra tham số và chọn JSP hoặc chuyển hướng; `BaseServlet` gom các hàm dùng chung (`view`, `redirect`, `intParam`) |
| `src/main/java/controller/filter` | Filter mã hóa UTF-8, kiểm tra đăng nhập, CSRF cho mọi form POST và phân quyền |
| `src/main/java/model/bean` | Đối tượng dữ liệu (bean) và các enum trạng thái nghiệp vụ |
| `src/main/java/model/bo` | Xử lý nghiệp vụ (business object): quy tắc và điều phối thao tác |
| `src/main/java/model/dao` | DAO: câu lệnh SQL và giao dịch với SQL Server |
| `src/main/java/common` | Dùng chung: kết nối CSDL `DBContext`, validation, CSRF, bảo mật, định dạng |
| `src/main/webapp/WEB-INF/views`, `css`, `js`, `img` | JSP, thành phần giao diện dùng chung, CSS, JavaScript, hình ảnh |
| `database`, `docs`, `scripts`, `src/test/java` | Schema và seed, tài liệu, công cụ chạy, kiểm thử |

Bắt đầu từ URL trong form JSP. Filter thiết lập UTF-8 và kiểm tra phiên đăng nhập, quyền truy cập. Servlet đọc tham số và gọi DAO hoặc Service. DAO lấy kết nối từ DBContext, dùng PreparedStatement để truyền tham số và đóng tài nguyên JDBC bằng try-with-resources; thao tác nhiều bước chạy trong transaction (commit khi thành công, rollback khi lỗi). Servlet đặt dữ liệu bằng request.setAttribute() và forward đến JSP cho lần hiển thị đó. Sau thao tác ghi thành công, sendRedirect() đưa trình duyệt tới URL đích. JSP dùng EL và JSTL để hiển thị, còn HttpSession lưu thông tin đăng nhập giữa các request.

| Chặng nghiệp vụ | Mã nguồn nên đọc |
|---|---|
| Đăng nhập và phân quyền | `AuthServlet`, `AuthFilter`, `UserDAO` |
| Chọn xe, dịch vụ, giờ và tạo lịch | `VehicleServlet`, `BookingServlet`, `BookingServiceManager`, `BookingDAO` |
| Ca làm việc, khoang và điều phối thủ công hoặc tự động | `OperationsServlet`, `OperationsDAO`, `OperatingRules`, `CatalogServlet`, `CatalogDAO`, `DispatchServlet`, `DispatchService.autoAssignBooking`, `DispatchDAO` |
| Check-in, thi công, phát sinh và QC | `WorkOrderServlet`, `WorkOrderService`, `JobDAO` |
| Hóa đơn, thanh toán và bàn giao | `InvoiceServlet`, `InvoiceService`, `InvoiceDAO`, `PaymentServlet`, `PaymentDAO`, `WorkOrderService` |

## Kiểm thử

Kết quả rà soát quyền thao tác, QC, làm lại, thu tiền và bàn giao cùng hướng dẫn chạy lại trên Eclipse: [Báo cáo quyền và luồng nghiệp vụ](docs/authorization-workflow-audit.md). Có thể dùng `scripts/test-authorization.ps1` để chạy trên CSDL kiểm thử riêng; thêm `-HttpBase` khi đã deploy Tomcat kiểm thử trỏ cùng CSDL.

Các test có ghi dữ liệu nên **không chạy trên `carcare_db`**. Tạo CSDL riêng `carcare_test` bằng bản sao hai script SQL Server (thay mọi tên `carcare_db` bằng `carcare_test`), rồi sao chép `src/main/resources/db.properties.example` thành `src/test/resources/db.properties` và đổi `databaseName=carcare_test` (tệp này nằm trong `.gitignore`). Khi chạy JUnit, `target/test-classes` đứng trước `target/classes` nên tệp này thay cho cấu hình của ứng dụng; `mvn clean test` khi đó chạy được ngay. 14 test tích hợp chỉ chạy khi đặt `CARCARE_DB_TESTS=true` (và `CARCARE_HTTP_BASE` cho 3 test HTTP với một Tomcat kiểm thử riêng trỏ cùng CSDL):

```powershell
$env:DB_URL = 'jdbc:sqlserver://127.0.0.1:1433;databaseName=carcare_test;encrypt=true;trustServerCertificate=true;integratedSecurity=true'
$env:CARCARE_DB_TESTS = 'true'
mvn clean verify
```

Đọc kết quả trong `target/surefire-reports/`. Tham khảo [kịch bản kiểm thử](docs/test-cases.md), [thiết kế database](docs/database-design.md) và [đặc tả nghiệp vụ](docs/user-story.md).
