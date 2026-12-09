# Rà soát quyền thao tác và trình tự nghiệp vụ — 08/12/2026

## Cập nhật luồng QC, danh sách và phân trang

Đối chiếu chỉ đọc trước khi thử lại: **JOB-93 đang QC_PASSED**, QC mới nhất **#84 / PASSED**, checker #11 / user #4 Nguyễn Văn Thuật, lúc **07:35:46 ngày 08/12/2026**. **JOB-101 đã DONE**, lịch COMPLETED, QC #82 / PASSED vẫn đứng tên Thuật. Không reset hoặc ghi thêm QC vào hai phiếu này. Kết quả đã tồn tại nên lỗi HTTP 400 quan sát sau lưu thuộc lần mở trang đích, không có nghĩa transaction lưu thất bại. Kiểm tra bằng service mới trên CSDL vận hành cũng chỉ đọc:

| Tài khoản | JOB-93 | JOB-101 |
|---|---|---|
| Thuật, user #4 | Xem được, tìm thấy trong QC; không thi công, không lưu lại QC | Xem được, tìm thấy trong QC dù DONE; không thi công, không lưu lại QC |
| Vy, user #22 | Bị từ chối: không được giao và không có bản ghi QC của mình | Xem được theo phân công; tìm thấy trong QC; không lưu QC |

Các điều kiện hoàn toàn theo role, user/staff ID, assignment và quality_checks; mã 93/101 chỉ dùng để đối chiếu. Không có nhánh xử lý riêng cho hai phiếu.

| Chức năng | Vấn đề xác nhận | Thay đổi chung | Kiểm thử |
|---|---|---|---|
| Sau lưu QC | Chuyển về Thẻ công việc, không giữ ngữ cảnh QC | Lưu/gửi QC trả 302 tới `/quality-checks?jobId=…&status=ALL&q=JOB-…#qcSection`; thông báo riêng “Đã lưu kết quả QC thành công.”, hiển thị một lần | HTTP: lưu Cần làm lại và Đạt, theo Location trả 200, thấy thông báo, mở lại không lặp thông báo |
| Quyền đọc / danh sách | Danh sách Thẻ công việc chỉ xét phân công, còn chi tiết cho phép người đã QC; tài khoản nhiều vai trò có thể bị nhánh CUSTOMER che quyền TECHNICIAN | Dùng cùng predicate đọc của technician ở DAO cho danh sách và chi tiết: đang QC_PENDING hoặc được giao hoặc có QC do chính user thực hiện. Nhánh quyền đọc áp dụng quyền technician trước khi kiểm quyền sở hữu customer | SQL/HTTP: người kiểm xem lại sau REWORK_REQUIRED/PASSED/DONE; người ngoài bị từ chối; HTTP còn chạy với checker đồng thời có vai trò CUSTOMER |
| Danh tính / form QC | Quyền lịch sử không được biến thành quyền sửa/thi công | Giữ actor từ session, tên readonly; form chỉ hiện khi QC_PENDING, người độc lập đang hoạt động, hạng mục đủ và không phát sinh chờ; xem lịch sử không đổi `requireAssigned`/điều kiện ghi | HTTP: giả checkerId vẫn ghi đúng session; worker tự QC/replay bị chặn; checker không cập nhật hạng mục |
| Bộ lọc | JSP không có Cần làm lại; Đạt và DONE có thể bị lẫn giữa trạng thái thẻ và kết quả kiểm định | Thêm PASSED/REWORK_REQUIRED/FAILED theo **QC mới nhất**, giữ QC_PENDING/QC_PASSED/DONE theo trạng thái thẻ; validate filter; thêm tìm JOB-ID chính xác, mã lịch/biển số/tên khách | SQL/HTTP: filter Đạt và Cần làm lại tách đúng; sau QC lại thì chỉ xuất hiện ở kết quả mới nhất; tìm JOB-ID được cả phiếu DONE |
| Phân trang | DAO cắt 200 dòng trước khi JS phân trang; lịch sử cũ biến mất, UI “Tất cả” không phản ánh đúng truy vấn mặc định | Đếm và OFFSET/FETCH tại SQL Server, 10 dòng/trang, không cắt 200; bỏ JS pagination trên bảng này; ALL được chuẩn hóa rõ ràng | SQL: 205 phiếu, 21 trang, trang cuối 5 phiếu, phiếu cũ nhất tìm được; HTTP: trang 1/2, next, chi tiết và quay lại đều giữ q/status/page; page/filter sai được báo lỗi |
| Nút Chi tiết / quay lại | Nút ở QC luôn sang `/jobs`, quay lại mất bộ lọc | Chi tiết ở menu nào giữ route menu đó; link giữ q/status/page, trang QC có “Danh sách QC”. Sau lưu, q=JOB-ID giúp tìm ngay phiếu vừa lưu mà không phụ thuộc thứ tự hàng đợi | HTTP: mở link Chi tiết do JSP sinh ra, theo link quay lại đúng trang 2 và bộ lọc |
| Thi công nhiều công đoạn / đổi người | Cần kiểm quyền theo mọi người thực sự tham gia, không chỉ KTV hiện tại | Giữ chặn dựa phân công gồm REASSIGNED và audit WORK_STARTED/ITEM_COMPLETED cùng các tên action lịch sử | SQL: một KTV nhiều công đoạn; nhiều KTV nối tiếp; reassign bằng DAO giữa lúc thi công; xóa assignment cũ của fixture vẫn bị chặn tự QC nhờ audit; fail→rework→pass, không có QC trùng |
| Điều phối | Danh sách “cần điều phối” còn nhận lịch IN_PROGRESS dù thẻ đã sang QC, trong khi DAO ghi từ chối; lịch sử công đoạn luôn gắn nhãn “Chuyển đổi” | Hàng đợi cần điều phối loại QC_PENDING/QC_PASSED/DONE; lịch sử ngày vẫn giữ phiếu và dùng nhãn Chi tiết; form sửa vẫn kiểm trạng thái | SQL: phiếu gửi QC không còn trong hàng đợi, vẫn ở lịch sử ngày; HTTP trang điều phối được biên dịch và mở theo quyền |
| Bàn giao | Điều kiện hiện nút còn rộng hơn DAO ở trạng thái lịch hoặc số tiền thực thu không khớp | Nút cần lịch IN_PROGRESS và paidAmount bằng totalAmount, cùng quy tắc QC/PAID có sẵn | HTTP: thu một phần không có nút; thu đủ hiện nút; bàn giao→GET chi tiết 200; phiếu/hóa đơn vẫn tìm được ở COMPLETED/PAID |
| Đặt lịch / hóa đơn / thanh toán / đánh giá | Rà kiểu lỗi “đổi trạng thái rồi không xem/tìm lại được” | Không thêm ngoại lệ theo phiếu. Giữ owner/role khi mở chi tiết; hàng đợi hành động và lịch sử được phân biệt rõ | HTTP bổ sung: tiền mặt replay chỉ một khoản, thu đủ→bàn giao→xem lại hóa đơn→tìm booking COMPLETED→gửi đánh giá→thấy trong lịch sử; replay review không thêm bản ghi. Booking confirm/cancel/reschedule và account/vehicle/profile còn đối chiếu code và các test nền hiện có |

Kiểm tra trực tiếp bằng trình duyệt ở các lượt trước chỉ bao phủ form QC readonly và không hiện form cho worker. Các kịch bản bổ sung trong bảng này được xác minh bằng **HTTP/JSP thật trên Tomcat và SQL Server**, không tuyên bố đã bấm chuột qua mọi tình huống. Các truy vấn vận hành chỉ đọc; các ca ghi/chuyển trạng thái chạy trên `carcare_audit_20261208` riêng.

Test mới `QcHistoryDatabaseTest`; mở rộng `WorkflowHttpTest` để kiểm toàn chuỗi thông báo, lịch sử, bộ lọc và trang. Lần chạy cuối `mvn -B verify` với SQL Server riêng và Tomcat sạch cổng 18094: **79 test, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS**. Log: `target/audit-env/qc-flow-release-verify.log`; đối chiếu vận hành chỉ đọc: `target/audit-env/qc-live-readonly.log`. WAR đã build lại ở `target/carcare.war`. Không có migration mới.

## Kết luận về JOB-101

Đã truy vấn **chỉ đọc** `carcare_db` trên SQL Server `127.0.0.1:1433`. JOB-101 thuộc lịch BKAC90B7FE, thẻ `QC_PENDING`, lịch `IN_PROGRESS`, phân công #101 `COMPLETED` cho Bùi Quang Vy (`user_id=22`, `staff_id=20`). Nguyễn Văn Thuật có vai trò TECHNICIAN, tài khoản #4, nhân sự #11, AVAILABLE. Phiếu chưa có bản ghi QC lúc kiểm tra. Không thay đổi JOB-101 hoặc dữ liệu vận hành.

Mã cũ đã chặn KTV đang được phân công tự lưu QC và yêu cầu checkerId trùng staffId của KTV đăng nhập. Tuy nhiên JSP dùng `canWork` để mở form QC cho mọi KTV; quản lý/admin còn được chọn checkerId của người khác. Vì vậy ảnh giao diện chứng minh form hiển thị sai, không chứng minh KTV đã lưu QC thành công.

Mã mới tách `canWork`, `canQc`, `canSubmitQc`, `canUpload` và quyền hoàn thành từng hạng mục. Người đang đăng nhập quyết định nhân sự tiếp nhận/kiểm định; request không còn được chọn hai ID này. Service vẫn đối chiếu ID với phiên ở trong transaction, kể cả ADMIN/MANAGER. Không có bảng hoặc cột phân công người QC theo phiếu trong schema hiện tại; không tạo một luồng phân công QC mới.

### Bổ sung: HTTP 400 sau khi Thuật lưu QC

Lần kiểm tra tiếp theo ngày 08/12/2026 cho thấy JOB-101 đã là **QC_PASSED**, `completed_time=2026-12-08 06:10:47`; QC **#82**, `checker_id=11` / `user_id=4` Nguyễn Văn Thuật, **PASSED**, `checked_at=2026-12-08 06:10:47`. Audit có `QC_RESULT SUCCESS` lúc 06:10:47 và `QC_REVIEW SUCCESS` lúc 06:10:48. Phân công thi công vẫn là Vy, staff #20, COMPLETED. Đây là dữ liệu quan sát chỉ đọc; không reset phiếu về QC_PENDING hoặc lưu QC thêm lần nữa.

Thông báo `Bạn không được phân công công việc này.` là hằng `NOT_ASSIGNED` trong WorkOrderService. Nó được dùng ở cả `requireAssigned()` (quyền thi công) và `requireVisible()` (quyền đọc). Với ca Thuật này, lỗi đến từ **requireVisible sau commit**, theo chuỗi:

1. POST `/quality-checks` → `handleQualityReview()` → `qc()` lưu kết quả và commit.
2. Servlet trả 302 tới `/jobs?jobId=101`.
3. GET trang đích → `showJobDetail()` → `detail()` → `requireVisible()`.
4. Quy tắc cũ chỉ cho KTV độc lập đọc khi thẻ còn QC_PENDING. Thẻ đã QC_PASSED và Thuật không có phân công thi công nên ném IllegalArgumentException; `doGet()` chuyển thành HTTP 400.

Đã sửa **quyền đọc**, không nới quyền thi công: KTV có bản ghi QC của chính tài khoản mình được tiếp tục xem phiếu/kết quả sau PASSED, REWORK_REQUIRED hoặc hoàn tất; lịch sử ở menu QC cũng giữ những phiếu đó. `requireAssigned()` và điều kiện `canQc` không bị bỏ qua. Phiếu chưa từng kiểm định và không được giao vẫn không được xem ngoài cửa sổ QC_PENDING. Form lưu QC vẫn chỉ hiện khi người đó đủ quyền và thẻ QC_PENDING.

Ca HTTP mới `independentTechnicianCanFollowSuccessfulQcRedirectWithoutWorkAssignment` kiểm tra đủ POST **và GET Location**, không chỉ kiểm tra mã 302 hoặc dữ liệu đã lưu. KTV được giao hoàn thành và gửi QC thành công, không thấy form QC, giả POST QC bị từ chối mà thẻ/kết quả không đổi. KTV độc lập lưu dưới chính staffId của mình, GET sau lưu phải 200; không có form lưu lại, không được cập nhật hạng mục thi công. Ca SQL bổ sung kiểm tra quyền đọc của người kiểm định sau cả yêu cầu làm lại lẫn PASSED.

Kiểm thử trước đó đã theo redirect sau lưu bằng MANAGER (vốn có quyền đọc mọi phiếu), chưa theo redirect bằng TECHNICIAN độc lập. Ca hồi quy mới khắc phục khoảng trống đó.

Chạy lại toàn bộ với SQL Server và Tomcat sạch, gồm hai ca HTTP: **74 test, 0 failed, 0 error, 0 skipped**, `BUILD SUCCESS`. Log: `target/audit-env/qc-redirect-verify.log`. Ca thực hiện trên fixture trong CSDL kiểm thử riêng, không lưu lại hoặc reset QC #82 của JOB-101 vận hành.

## Phạm vi và kết quả

Đã lần theo route/form → AuthFilter/Servlet → Service → DAO/JDBC của toàn bộ controller trong repo. Ký hiệu: **SQL** = kiểm thử với SQL Server thật; **HTTP/JSP** = request thật tới Tomcat, kiểm tra HTML trả về và dữ liệu; **UI** = quan sát bằng trình duyệt; **Code** = rà soát điều kiện trong mã. HTTP/JSP không đồng nghĩa với việc đã bấm thử mọi màn hình bằng chuột.

| Nghiệp vụ | Lỗi phát hiện hoặc điều kiện đã rà soát | Cách sửa / quy tắc giữ lại | Xác minh |
|---|---|---|---|
| Filter và quyền phiên | Quyền cũ còn trong session sau đổi vai trò; hậu tố `;anything.css` có thể khiến route nghiệp vụ bị coi là tài nguyên công khai | Nạp lại trạng thái/vai trò từ CSDL, lỗi DB từ chối truy cập; dùng servletPath đã được Tomcat phân giải; chỉ miễn kiểm tra `/css/`, `/js/`, `/img/` và favicon | HTTP/JSP: phiên manager bị hạ thành technician mất quyền `/staff` ngay; customer bị 403 ở URL có path parameter |
| Đăng nhập/đăng ký/khôi phục mật khẩu | POST công khai chưa có CSRF | Token trong cả 4 form auth và kiểm tra mọi POST; giữ kiểm tra mật khẩu/token dùng một lần, đăng xuất bằng POST | Bộ test auth/registration/reset hiện có; HTTP đăng nhập hợp lệ và từ chối token thiếu ở thao tác xưởng |
| Quản trị tài khoản, khóa, phân quyền | Kiểm tra ADMIN cuối cùng nằm ngoài transaction, hai request có thể cùng loại bỏ hai ADMIN | Khóa tập ADMIN đang hoạt động, kiểm tra lại trong transaction cho đổi role/status và khóa tài khoản | SQL: hai luồng khóa đồng thời chỉ một thành công; ADMIN cuối cùng không bị hạ quyền |
| Hồ sơ tài khoản, khách hàng và xe | Đã có tự cập nhật theo tài khoản phiên; khách không được chọn userId/customerId của người khác; nhân viên có quyền quản lý khách/xe | Giữ kiểm tra sở hữu ở controller, kiểm tra xe thuộc khách khi đặt lịch; giữ đặt lịch hộ hợp lệ; không cho khách tự sửa hạng thành viên | Code + bộ test CustomerVehicle/Foundation; HTTP/JSP mở các trang theo vai trò, chặn route quản trị |
| Tạo lịch | Xe phải thuộc khách đã chọn, dịch vụ hợp lệ, giờ/sức chứa/bảo trì không xung đột; giá lấy từ CSDL | Giữ kiểm tra có sẵn và transaction tạo lịch + dịch vụ | SQL: tạo lịch thật trong ca toàn trình; bộ test booking hiện có |
| Xác nhận/từ chối/hủy | DAO trước đây chỉ kiểm tra trạng thái; quyền/ownership chỉ ở Servlet | Kiểm lại actor ở DAO trong transaction: front desk xác nhận/từ chối; CUSTOMER sở hữu lịch tự hủy PENDING/CONFIRMED; lịch sử lấy user phiên | SQL: đúng quyền thành công; khách không xác nhận được; gửi lại xác nhận không đổi dữ liệu; hủy giải phóng phân công |
| Đổi lịch | DAO thiếu kiểm tra người có quyền trên lịch | Kiểm tra front desk hoặc khách sở hữu lịch ngay trong giao dịch; giữ giới hạn PENDING/CONFIRMED và sức chứa | Code + bộ test booking; HTTP/JSP trang lịch. Không có ca mới chạy đủ mọi tổ hợp đổi giờ qua UI |
| Điều phối/chuyển khoang/KTV | Có thể đổi điều phối khi thẻ đã chờ/đạt QC vì lịch vẫn IN_PROGRESS | DAO kiểm lại actor front desk và chặn QC_PENDING/QC_PASSED/DONE; JSP dùng cùng phạm vi trạng thái để hiện form | SQL điều phối đúng quyền, sai actor; test auto điều phối rollback toàn bộ khi công đoạn sau thất bại; HTTP/JSP trang điều phối |
| Ca làm việc | Có thể sửa nhân sự/ngày/giờ ca đã có phân công, chỉ đánh ABSENT mới bị chặn | Mọi thay đổi ảnh hưởng ca có phân công phải xử lý phân công trước | SQL: sửa giờ ca có phân công bị từ chối, giờ ca giữ nguyên |
| Danh mục khoang/dịch vụ | Đổi loại khoang khi có phân công hoặc đổi cấu trúc dịch vụ đang dùng có thể làm hạng mục mất công đoạn phù hợp | Chặn đổi loại khoang có công đoạn mở; chặn đổi loại/thời lượng/ngừng dịch vụ còn lịch hoặc phát sinh đang mở; giữ đổi giá cho lần đặt mới | SQL: đổi loại khoang bị chặn và dữ liệu giữ nguyên; Code đối với các nhánh cấu trúc dịch vụ; bộ test CatalogRules |
| Check-in | Chọn inspectorId bất kỳ; form còn hiện cho lịch đã có thẻ | Nhân sự từ tài khoản phiên; form chỉ hiện khi lịch CONFIRMED, có dịch vụ, chưa có thẻ; kiểm lại trong transaction; ảnh tiếp nhận là BEFORE | SQL: sai người bị chặn, không tạo thẻ; đúng người tạo thẻ/biên bản/hạng mục/lịch sử. HTTP/JSP không hiện form nhận lại lịch đã có thẻ |
| Bắt đầu/hoàn thành hạng mục | KTV có thể cập nhật hạng mục không có công đoạn cùng loại khoang; form hiện cho KTV chỉ đến kiểm QC | Yêu cầu có công đoạn đúng loại, đúng KTV; hiển thị quyền theo từng hạng mục; kiểm tra khoang/KTV không đang thi công việc khác trước khi mở công đoạn | SQL: sai người/sai loại khoang bị từ chối, item vẫn PENDING; đúng người hoàn thành. HTTP/JSP không hiện form thi công cho người kiểm định độc lập |
| Ảnh xe | Người chỉ có quyền xem QC cũng thấy form upload | Tách quyền upload; chỉ front desk hoặc người được giao, khi thẻ còn thi công và lịch còn mở; giữ kiểm tra ownership khi đọc ảnh, MIME/nội dung thật và dọn tệp nếu transaction thất bại | SQL: người chỉ kiểm QC không upload được; bộ test ảnh hiện có; HTTP/JSP không hiện form upload trong QC_PENDING. Không thao tác chọn/tải file bằng UI trong lượt này |
| Phát sinh | Luồng sẵn có đã buộc CUSTOMER sở hữu lịch quyết định, không dùng ID khách gửi từ form | Giữ đề xuất của người được giao/quản lý; kiểm trạng thái lịch/thẻ và PENDING trong transaction; duyệt mới tạo item; thêm sự kiện actor trong transaction | SQL: KTV/lễ tân/khách khác không duyệt được; khách đúng duyệt được; gửi lại không tạo item lần hai |
| Gửi QC | Cần tách khỏi lưu QC, chỉ hiện khi đủ điều kiện | Người thi công được giao/quản lý gửi khi IN_SERVICE, đủ hạng mục hoàn thành, hết phát sinh chờ duyệt | SQL: gửi sớm bị chặn; gửi hợp lệ thành công. JSP dùng `canSubmitQc` |
| Lưu QC | Sai form, giả tên người kiểm; lịch sử phân công đã thay thế không được xét; quản lý làm thay có thể tự kiểm | ID lấy từ phiên; chỉ ADMIN/MANAGER/TECHNICIAN có staff hoạt động, không có phân công hiện tại/lịch sử hoặc sự kiện đã thi công phiếu; lịch IN_PROGRESS, thẻ QC_PENDING, checklist đủ | SQL + HTTP/JSP: self-QC, checker giả, receptionist, checklist thiếu, replay bị chặn; manager gửi checkerId khác vẫn lưu tên chính manager. UI: form của người kiểm định độc lập có tên chỉ đọc, không ô chọn nhân sự |
| QC không đạt / làm lại | Mở công đoạn tiếp bị từ chối vì lịch đã IN_PROGRESS; mở lại công đoạn có thể chiếm khoang đã giải phóng | Cho bắt đầu công đoạn tiếp/làm lại khi IN_PROGRESS và có check-in; item lỗi về PENDING; công đoạn về ASSIGNED, kiểm lại khoang/KTV khi bắt đầu | SQL toàn trình: fail QC → chưa lập hóa đơn → làm lại → gửi lại → đạt. Gây lỗi SQL lúc insert QC: các item đã reset, QC và thẻ đều rollback đúng |
| Lập hóa đơn | Chỉ dựa cờ QC có thể lập khi còn phát sinh chờ/hạng mục chưa xong; phát sinh APPROVED chưa có item hoàn thành có thể được tính | Kiểm actor, lịch IN_PROGRESS, có item và tất cả hoàn thành, hết pending, QC mới nhất PASSED; phát sinh phải có item hoàn thành; ghi sự kiện actor cùng giao dịch | SQL: chặn trước QC, pending, sai role, hóa đơn trùng; giá chốt/chiết khấu/VAT đúng; SQL toàn trình |
| Thu tiền | Chưa truyền actor đến nơi ghi; tiền mặt gửi lại có thể thu thêm | Truyền user phiên, kiểm vai trò và bối cảnh QC/lịch ở transaction; sự kiện PAYMENT_RECEIVED lưu actor cùng khoản thu; tiền mặt dùng khóa form làm mã tham chiếu duy nhất | SQL: sai actor/thu vượt/trùng reference bị chặn; một phần → PARTIALLY_PAID, đủ → PAID. HTTP/JSP: kiểm thêm replay cùng form tiền mặt và actor lễ tân |
| Bàn giao | Chỉ kiểm cờ PAID và trạng thái thẻ, chưa kiểm QC cuối cùng/tiền thực thu | Trong transaction kiểm actor, IN_PROGRESS, QC mới nhất PASSED, có item/không pending/không item dở, tổng payments bằng total; cùng cập nhật DONE/COMPLETED/lịch sử actor | SQL: partial/sai actor/replay bị chặn; đủ tiền + QC đạt thành công, đúng người trong booking_history |
| Đánh giá | Kiểm trạng thái/ownership trước insert ở transaction khác | Thêm insertForUser: khóa lịch, kiểm ownership CUSTOMER, COMPLETED/PAID và chưa đánh giá, insert + sự kiện trong cùng giao dịch | SQL: đúng khách thành công, người khác/replay không thêm bản ghi; bộ test hóa đơn/đánh giá |
| Thông báo/nhật ký | Đã có markRead/markAllRead theo user phiên, ADMIN xem audit | Giữ ràng buộc notificationId + userId và CSRF. Các sự kiện xưởng, tạo hóa đơn, thu tiền, đánh giá nay có bản ghi cốt lõi cùng transaction; bản ghi chi tiết tại Servlet vẫn là thông tin bổ sung | Code + test AuditLog/notification hiện có; HTTP/JSP theo vai trò |

## Thực thi kiểm thử và giới hạn

- Java 17, Maven, SQL Server 2022, Tomcat 10.1.61. CSDL kiểm thử riêng: `carcare_audit_20261208` ở TCP 1433, nạp hai script schema/seed của repo. Không dùng `carcare_db` để chạy test ghi dữ liệu.
- Lần đầu `mvn -B verify` với `CARCARE_DB_TESTS=true` và `CARCARE_HTTP_BASE=http://localhost:18090/carcare`: **73 test, 0 failed, 0 error, 0 skipped**. Sau sửa quyền đọc sau redirect, chạy lại với Tomcat sạch ở cổng 18091: **74 test, 0 failed, 0 error, 0 skipped**. Các test HTTP chứa nhiều request và assertion, không phải mỗi test chỉ một request.
- Test mới: `AccountAuthorizationDatabaseTest`, `WorkflowAccessTest`, `WorkflowAuthorizationDatabaseTest`, `WorkflowHttpTest`. Test cũ được cập nhật fixture để dùng đúng người thực hiện và dữ liệu phát sinh/item phù hợp, không bỏ assertion để né lỗi.
- Quan sát UI bằng browser ở Tomcat riêng: đăng nhập KTV, mở danh sách QC, mở phiếu chờ QC của người khác, thấy tên kiểm định chỉ đọc và nút lưu, không thấy form thi công/upload. Trên server sạch, đăng nhập và mở fixture QC_PENDING do chính KTV đó thi công: không có form/nút lưu QC. Đã đăng xuất và đóng trang tạm. Các nhánh còn lại xác minh HTTP/JSP, SQL hoặc code như ghi ở bảng, không tuyên bố đã bấm đủ toàn bộ giao diện.
- Sau lần chạy đầy đủ, chạy lại riêng `WorkflowHttpTest` đã bổ sung ca gửi lại form tiền mặt: **pass**, chỉ có một khoản thu và actor là lễ tân đăng nhập, dù POST có collectorId của người khác.
- Không có branch_id/facility_id trên tài khoản, lịch hoặc phiếu: repo hiện mô hình một cơ sở. Chưa thể kiểm thử phân quyền liên cơ sở; không tự thêm một mô hình nhiều cơ sở không có căn cứ.
- Chính sách hiện có cho phép ADMIN/MANAGER làm thay KTV và front desk gồm ADMIN/MANAGER/RECEPTIONIST tiếp nhận, điều phối, lập hóa đơn, thu tiền, bàn giao. Giữ chính sách này, nhưng người làm thay vẫn không được tự QC. Lễ tân không duyệt phát sinh thay khách. Nếu muốn chỉ RECEPTIONIST thu tiền hoặc chỉ MANAGER QC thì cần thay đổi quy tắc sản phẩm riêng.
- Chống Self-QC xét cả phân công REASSIGNED, theo cách bảo thủ: nhân sự từng được giao phiếu cũng không kiểm phiếu đó, kể cả đổi người trước khi bắt đầu. Bản ghi thi công mới có audit trong giao dịch; dữ liệu cũ không thể truy dựng chắc chắn thao tác quản lý làm thay nếu nhật ký lịch sử đã bị mất.
- Ban đầu `mvn test` lỗi chứng chỉ/kết nối và có test CSDL chưa opt-in; đã giải quyết bằng DB riêng và cấu hình JDBC kiểm thử, không thay cấu hình kết nối mặc định hoặc dữ liệu người dùng. JSP có thể dùng class cache cũ khi WAR có timestamp tái lập; xác minh cuối dùng Tomcat base mới.
- Đã rà soát rollback và gửi lại các lệnh trọng yếu; không thực hiện load test bao phủ mọi lịch khóa/deadlock hoặc mô phỏng mất điện. Thông báo sau commit có thể thất bại độc lập và không hoàn tác nghiệp vụ đã hoàn tất; tệp ảnh đã commit không bị dọn nhầm trong trường hợp này.

## Chạy lại trên Eclipse

1. Giữ JDK 17, Tomcat 10.1, Jakarta Servlet/JSP/JSTL và cấu hình SQL Server theo README. **Không có migration schema mới** trong đợt sửa này.
2. Stop Tomcat; Maven → Update Project; Project → Clean; Servers → Clean / Clean Tomcat Work Directory; publish lại rồi Restart. Bước clean work cần thiết để loại class JSP cũ. Đăng xuất/đăng nhập lại sau deploy.
3. Đăng nhập Vy: JOB-101 vẫn được xem, không có form lưu QC. Đăng nhập Thuật: khi phiếu vẫn QC_PENDING, thấy tên Thuật chỉ đọc. Trên dữ liệu vận hành không cần lưu kết quả chỉ để thử quyền; hãy dùng bản sao CSDL để thử các bước làm thay đổi trạng thái.
4. Khi kiểm thử, tạo CSDL riêng có chữ `test` hoặc `audit` trong tên bằng bản sao `01_schema.sql` và `02_seed_data.sql`, đổi **mọi** tên carcare_db trong cả hai bản sao. Cấu hình Tomcat kiểm thử trỏ đúng CSDL đó.
5. Dừng Eclipse auto-build/clean trong lúc Maven đang chạy, vì hai công cụ ghi chung `target`.

```powershell
# Test SQL/unit; chưa chạy test HTTP nếu không truyền HttpBase.
.\scripts\test-authorization.ps1 -DatabaseName carcare_test -JdbcAuthDirectory C:\dev\jdbc-auth

# Build/publish bản code hiện tại vào Tomcat kiểm thử trước.
# Tomcat phải trỏ cùng CSDL carcare_test; dùng server sạch hoặc clean work.
.\scripts\test-authorization.ps1 -DatabaseName carcare_test -JdbcAuthDirectory C:\dev\jdbc-auth `
    -HttpBase http://localhost:18090/carcare
```

WAR: `target/carcare.war`. Báo cáo JUnit XML/TXT: `target/surefire-reports/`. Log lần kiểm thử tại máy thực hiện: `target/audit-env/verify-final.log`, `target/audit-env/http-final.log`; thư mục target không commit. Script không tạo/xóa CSDL và không lưu mật khẩu/cấu hình vào repo.
