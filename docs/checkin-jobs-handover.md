# Bàn giao phân hệ tiếp nhận xe và công việc

Ngày kiểm tra: 29/11/2026, múi giờ Asia/Saigon. Nhánh giao mã: `Bii`.

## Chức năng hoàn thành

- Tra cứu lịch theo mã hoặc biển số, chỉ check-in lịch CONFIRMED; ghi ODO, nhiên liệu, ngoại quan, hư hại, tài sản và nhân sự kiểm tra.
- Tạo thẻ công việc, biên bản và danh sách hạng mục trong một transaction. Khóa booking và unique key ngăn check-in/thẻ trùng, kể cả hai yêu cầu đồng thời.
- Lưu/hiển thị ảnh JPEG/PNG thực; kiểm tra MIME và giải mã ảnh, tối đa 5 MB/tệp, 10 tệp/lần và 20 triệu pixel/ảnh. Ảnh đặt ngoài webroot, truy cập qua servlet đã kiểm tra quyền. Ghi dữ liệu thất bại sẽ dọn tệp mới.
- Nhận phân công mới nhất từ bảng assignments theo booking. Không tạo hoặc thay phân công khoang/kỹ thuật viên của phân hệ điều phối.
- Kỹ thuật viên chỉ xem và sửa công việc mình được giao; quản lý có quyền điều hành. Bắt đầu thi công, cập nhật kết quả từng hạng mục và gửi QC sau khi hoàn tất.
- Đề xuất phát sinh có lý do và chi phí; chỉ đúng khách hàng của booking được đồng ý/từ chối. Đồng ý mới tạo hạng mục thực hiện và chốt giá. Chờ duyệt hoặc bị từ chối không được thực hiện/tính tiền.
- QC yêu cầu xác nhận từng hạng mục. Hạng mục không đạt trở về PENDING, thẻ về IN_SERVICE để làm lại; giữ kết quả các hạng mục đạt và lịch sử QC. Tất cả đạt mới chuyển QC_PASSED.
- JSP dùng dữ liệu JDBC thật, nhãn tiếng Việt, layout chung, phản hồi lỗi/thành công, kiểm tra đầu vào trình duyệt/server và CSRF.

## Database và lưu ảnh

Migration bổ sung: `database/migrations/006_checkin_job_services.sql`, đã được người yêu cầu xác nhận cho phép áp dụng cục bộ. Đã chạy trên MySQL/MariaDB cổng 3306, database `carcare_db`.

Migration chỉ thêm bảng `job_card_services` còn thiếu trong baseline, liên kết các bảng hiện có bằng foreign keys, lưu trạng thái, kết quả và final_price. Không sửa schema.sql hoặc đổi cột các bảng dùng chung. Khi triển khai nơi khác, chạy migration sau các migration nền tảng; tạo bảng dùng IF NOT EXISTS.

Ảnh mặc định đặt tại `${catalina.base}/carcare-inspections`. Có thể cấu hình servlet context-param `inspectionPhotoDirectory` tới thư mục bền vững ngoài webroot. Cần sao lưu thư mục này cùng database khi triển khai.

## Điểm phối hợp

- Nguồn lịch là bảng bookings và booking_services của phân hệ đặt lịch. Lịch chưa có hạng mục sẽ không được tiếp nhận.
- Nguồn điều phối là bản ghi assignments mới nhất chưa REASSIGNED theo booking_id; job_cards.assignment_id được đồng bộ khi thao tác nghiệp vụ.
- Phân hệ hóa đơn gọi `WorkOrderService.handoverForInvoice(bookingId)`. Hàm khóa thẻ, kiểm tra trạng thái thẻ, QC mới nhất và hạng mục đã hoàn thành; chỉ trả các hạng mục hợp lệ cùng final_price. Kiểm thử JDBC đã xác nhận chặn khi chưa QC, QC không đạt, trạng thái thẻ chưa đạt hoặc còn hạng mục chưa hoàn thành.
- Phân hệ này cung cấp kết quả bàn giao cho hóa đơn; không triển khai thay màn hình lập hóa đơn, thanh toán hoặc điều phối vốn thuộc phạm vi khác.
- Các DAO đọc audit record đã thay TODO bằng JDBC. Không cho ghi/xóa audit record qua CRUD tổng quát; thay đổi đi qua WorkOrderService để kiểm tra quyền và trạng thái.

## Kiểm thử

| Kiểm tra | Kết quả |
| --- | --- |
| Maven clean verify, JDK 17.0.21.1, Java release 17 | PASS, 49 tests, 0 failures/errors/skipped |
| Nghiệm thu HTTP/MySQL và form trình duyệt | PASS, 40 checks |
| Check-in đồng thời, chống thẻ trùng | PASS |
| Lịch chưa xác nhận, CSRF thiếu, giả ảnh, ảnh quá cỡ | PASS |
| Người không được giao không xem/sửa thẻ, ảnh, tiến độ hoặc QC | PASS |
| Khách khác/lễ tân không duyệt thay khách hàng | PASS |
| Giá chốt, từ chối phát sinh, chặn thực hiện chưa duyệt | PASS |
| QC thiếu hạng mục, làm lại, nghiệm thu lại và bàn giao giá | PASS |
| Giao diện desktop/mobile, 9 ảnh phân hệ | PASS |
| Hồi quy danh mục, nhân sự, chọn xe, xe, khoang; bộ UI sẵn có | PASS, 11 ảnh nội bộ, không lỗi JavaScript |
| Hồi quy quyền chọn xe admin/customer/receptionist và chặn technician | PASS |
| git diff --check | PASS |
| Lập hóa đơn và thanh toán xuyên suốt trên UI của phân hệ khác | NOT RUN, ngoài phạm vi |

Dữ liệu nghiệm thu là fixture tạm trong database thật, tạo riêng theo UUID và dọn theo ID sau chạy; không sửa lịch hẹn có sẵn. Ảnh xe trong fixture là hình minh họa tạo phục vụ kiểm tra upload, không phải ảnh xe khách hàng. Ảnh minh chứng là ảnh chụp trực tiếp ứng dụng Tomcat đang chạy.

## Chạy lại

Ứng dụng giữ Maven, Java 17, Servlet/JSP, JDBC, Tomcat 10.1 và Bootstrap 5; không thêm dependency runtime Maven.

```powershell
$env:CARCARE_DB_TESTS='true'
mvn clean verify
python scripts/verify_work_orders.py --output C:/path/to/evidence
```

Kiểm thử JDBC tùy chọn yêu cầu database cục bộ đã seed và migration 006. Kiểm thử HTTP cần ứng dụng đang chạy, mysql CLI, Python requests/Pillow/Playwright và Chrome; có tham số --base, --mysql, --database, --output. Không lưu mật khẩu cá nhân trong repository.

## Ghi chú cập nhật nhánh

Đã lấy origin mới nhất và merge nền tảng vào Bii, giữ lịch sử cũ. Khi xử lý xung đột, giữ các controller và màn hình danh mục, nhân sự, chọn xe, quản lý xe đã hoạt động trên Bii; ghép stylesheet workspace và quyền Settings với nền tảng mới. Kiểm thử hồi quy đã xác nhận các màn hình tương ứng hoạt động. Không merge vào main hoặc develop.