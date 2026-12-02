# Bàn giao US-14
Giữ nguyên schema hiện tại, layout, AuthFilter và các phân hệ khác. Dùng employees cho hồ sơ, staff cho kỹ thuật viên, technician_skills liên kết trực tiếp services.

## Chạy
Import bản SQL được cung cấp vào MySQL 3306 (sao lưu trước). Cấu hình db.properties theo README. Java 17, Maven, Tomcat 10.1. Chạy `mvn clean verify`, deploy WAR. Đăng nhập ADMIN hoặc MANAGER, mở /services, /staff, /shifts. Khách chỉ xem dịch vụ ACTIVE.

## Kiểm thử
- Biên dịch CatalogAdminDAO với javac --release 17: PASS.
- Maven verify, JSP/Tomcat, MySQL, quyền thực tế, thay đổi giá, trùng tên, ca trùng đồng thời: NOT RUN (môi trường chưa có Maven/Tomcat/MySQL).
- Giá theo loại xe và phân loại dịch vụ: chưa triển khai, schema hiện tại thiếu cột/bảng. SQL trong database/proposals chỉ là đề xuất cần duyệt, không chạy mặc định. Cần thống nhất API lấy giá theo loại xe với phân hệ đặt lịch.
- Kỹ năng: gán/cập nhật theo danh mục dịch vụ hiện có, chưa có danh mục kỹ năng độc lập hoặc chức năng xóa gán. Dịch vụ ngừng sử dụng bằng INACTIVE, không xóa vật lý. Ca hỗ trợ thêm/sửa và lọc ngày/tuần, chưa xóa ca.
- Chưa có ảnh giao diện chạy thật hoặc PR. Không ghi nhận PASS cho nghiệp vụ chưa chạy.
