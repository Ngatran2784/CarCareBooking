package com.carcare.dal;

import com.carcare.util.FormatUtil;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Truy cập dữ liệu cho Thẻ công việc (Job Card): tiếp nhận xe, thi công, dịch vụ phát sinh, QC.
 *
 * Các hàm nhận tham số {@link Connection} chạy bên trong transaction do WorkOrderService mở,
 * để nhiều câu lệnh cùng commit hoặc cùng rollback. Các câu SELECT có "WITH (UPDLOCK, HOLDLOCK)"
 * khóa dòng dữ liệu tới hết transaction để hai người không cập nhật cùng một công việc cùng lúc.
 * Các hàm không nhận Connection tự mở và đóng kết nối riêng (chỉ đọc).
 */
public class JobDAO extends DBContext {

    // =====================================================================
    // Hàm tiện ích JDBC dùng chung (cũng được các DAO khác và JUnit sử dụng)
    // =====================================================================

    /** Chạy câu SELECT, trả về danh sách dòng dạng Map (tên cột -> giá trị). Cột ngày giờ có thêm khóa "_display". */
    public static List<Map<String, Object>> rows(Connection c, String sql, Object... args) throws SQLException {
        List<Map<String, Object>> result = queryForList(c, sql, args);
        for (Map<String, Object> row : result) {
            // Duyệt trên bản sao danh sách cột vì vòng lặp thêm khóa mới vào chính Map đó
            for (String label : new ArrayList<>(row.keySet())) {
                Object value = row.get(label);
                if (value instanceof LocalDateTime dateTime) {
                    row.put(label + "_display", FormatUtil.formatDateTime(dateTime));
                } else if (value instanceof Timestamp timestamp) {
                    row.put(label + "_display", FormatUtil.formatDateTime(timestamp.toLocalDateTime()));
                }
            }
        }
        return result;
    }

    /** Như {@link #rows} nhưng bắt buộc có ít nhất một dòng; không có thì báo lỗi nghiệp vụ. */
    public static Map<String, Object> one(Connection c, String sql, Object... args) throws SQLException {
        List<Map<String, Object>> list = rows(c, sql, args);
        if (list.isEmpty()) {
            throw new IllegalArgumentException("Không tìm thấy dữ liệu phù hợp.");
        }
        return list.get(0);
    }

    /** Chạy INSERT/UPDATE/DELETE, trả về số dòng bị ảnh hưởng. */
    public static int execute(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps = prepare(c, sql, args)) {
            return ps.executeUpdate();
        }
    }

    /** Chạy INSERT và trả về khóa chính tự tăng vừa được tạo. */
    public static int insertKey(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, args);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
            throw new SQLException("Missing generated key");
        }
    }

    /** Đọc một cột số nguyên từ dòng dạng Map. */
    public static int number(Map<String, Object> row, String key) {
        return ((Number) row.get(key)).intValue();
    }

    private static PreparedStatement prepare(Connection c, String sql, Object[] args) throws SQLException {
        PreparedStatement ps = c.prepareStatement(sql);
        try {
            bind(ps, args);
            return ps;
        } catch (SQLException e) {
            ps.close();
            throw e;
        }
    }

    private static void bind(PreparedStatement ps, Object[] args) throws SQLException {
        for (int i = 0; i < args.length; i++) {
            ps.setObject(i + 1, args[i]);
        }
    }

    // =====================================================================
    // Danh mục dùng trên màn hình (chỉ đọc, tự mở kết nối)
    // =====================================================================

    public List<Map<String, Object>> findActiveStaff() throws SQLException {
        try (Connection c = getConnection()) {
            return rows(c, "SELECT s.staff_id,s.user_id,u.full_name FROM staff s JOIN users u ON u.user_id=s.user_id "
                    + "WHERE s.status<>'OFF_DUTY' AND u.status='ACTIVE' ORDER BY u.full_name");
        }
    }

    public List<Map<String, Object>> findActiveServices() throws SQLException {
        try (Connection c = getConnection()) {
            return rows(c, "SELECT service_id,service_name FROM services WHERE status='ACTIVE' ORDER BY service_name");
        }
    }

    /** Tìm lịch hẹn đang chờ/đang làm theo mã lịch hoặc biển số (màn hình Check-in). */
    public List<Map<String, Object>> searchOpenBookings(String term) throws SQLException {
        String pattern = "%" + term + "%";
        try (Connection c = getConnection()) {
            return rows(c, "SELECT b.*,v.license_plate,c.full_name,j.job_id FROM bookings b "
                    + "JOIN vehicles v ON v.vehicle_id=b.vehicle_id JOIN customers c ON c.customer_id=b.customer_id "
                    + "LEFT JOIN job_cards j ON j.booking_id=b.booking_id "
                    + "WHERE b.status IN ('CONFIRMED','CHECKED_IN','IN_PROGRESS') AND (b.booking_code LIKE ? OR v.license_plate LIKE ?) "
                    + "ORDER BY b.booking_time DESC OFFSET 0 ROWS FETCH NEXT 100 ROWS ONLY", pattern, pattern);
        }
    }

    // =====================================================================
    // Danh sách và chi tiết Job Card
    // =====================================================================

    /** Thông tin Job Card kèm biển số, khách hàng, công đoạn hiện tại và các bộ đếm hiển thị. */
    private static final String JOB_SELECT = "SELECT j.*,b.booking_code,b.status booking_status,b.customer_id,b.vehicle_id,"
            + "v.license_plate,c.full_name,a.technician_id,a.bay_id,ba.bay_name,u.full_name technician_name,"
            + "(SELECT COUNT(*) FROM assignments ax WHERE ax.booking_id=j.booking_id AND ax.status<>'REASSIGNED') stage_count,"
            + "(SELECT COUNT(*) FROM vehicle_inspections vi WHERE vi.job_id=j.job_id) inspection_count,"
            + "(SELECT COUNT(*) FROM inspection_photos ip JOIN vehicle_inspections vi2 ON vi2.inspection_id=ip.inspection_id "
            + "WHERE vi2.job_id=j.job_id AND (ip.caption IS NULL OR ip.caption NOT LIKE '[AFTER]%')) before_photo_count,"
            + "(SELECT COUNT(*) FROM inspection_photos ip2 JOIN vehicle_inspections vi3 ON vi3.inspection_id=ip2.inspection_id "
            + "WHERE vi3.job_id=j.job_id AND ip2.caption LIKE '[AFTER]%') after_photo_count,"
            + "(SELECT COUNT(*) FROM additional_service_requests ar WHERE ar.job_id=j.job_id AND ar.customer_approved='PENDING') pending_additional_count,"
            + "(SELECT COUNT(*) FROM additional_service_requests ar2 WHERE ar2.job_id=j.job_id) total_additional_count,"
            + "(SELECT qc.status FROM quality_checks qc WHERE qc.job_id=j.job_id ORDER BY qc.qc_id DESC OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY) latest_qc_status "
            + "FROM job_cards j JOIN bookings b ON b.booking_id=j.booking_id JOIN vehicles v ON v.vehicle_id=b.vehicle_id "
            + "JOIN customers c ON c.customer_id=b.customer_id "
            // Công đoạn hiển thị: ưu tiên đang làm, rồi đã phân công, rồi theo giờ bắt đầu
            + "LEFT JOIN assignments a ON a.assignment_id=(SELECT al.assignment_id FROM assignments al "
            + "WHERE al.booking_id=j.booking_id AND al.status<>'REASSIGNED' "
            + "ORDER BY CASE WHEN al.status='IN_PROGRESS' THEN 0 WHEN al.status='ASSIGNED' THEN 1 ELSE 2 END, al.start_time ASC, al.assignment_id ASC "
            + "OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY) "
            + "LEFT JOIN service_bays ba ON ba.bay_id=a.bay_id LEFT JOIN staff s ON s.staff_id=a.technician_id "
            + "LEFT JOIN users u ON u.user_id=s.user_id ";

    /** Điều kiện "kỹ thuật viên (theo user_id) có công đoạn còn hiệu lực trong lịch này". */
    private static final String ASSIGNED_TO_USER = "EXISTS (SELECT 1 FROM assignments ax JOIN staff sx ON sx.staff_id=ax.technician_id "
            + "WHERE ax.booking_id=j.booking_id AND sx.user_id=? AND ax.status<>'REASSIGNED')";

    private static final String CHECKED_BY_USER = "EXISTS (SELECT 1 FROM quality_checks qv JOIN staff sv ON sv.staff_id=qv.checker_id "
            + "WHERE qv.job_id=j.job_id AND sv.user_id=?)";
    private static final String VISIBLE_TO_TECHNICIAN = "(j.status='QC_PENDING' OR " + ASSIGNED_TO_USER + " OR " + CHECKED_BY_USER + ")";
    public static final int JOB_PAGE_SIZE = 10;

    public record JobPage(List<Map<String, Object>> jobs, int page, int pageCount, int total) {}

    /** Lists and details share exactly the same technician read scope. Work/QC write rights remain separate. */
    public boolean visibleToTechnician(Connection c, Object jobId, int userId) throws SQLException {
        return !rows(c, "SELECT j.job_id FROM job_cards j WHERE j.job_id=? AND " + VISIBLE_TO_TECHNICIAN,
                jobId, userId, userId).isEmpty();
    }

    public List<Map<String, Object>> findJobs(Integer technicianUserId, String routePath, String statusFilter) throws SQLException {
        return queryJobPage(technicianUserId, routePath, statusFilter, "", null).jobs();
    }

    public JobPage findJobPage(Integer technicianUserId, String routePath, String statusFilter, String query, int page) throws SQLException {
        return queryJobPage(technicianUserId, routePath, statusFilter, query, page);
    }

    private JobPage queryJobPage(Integer technicianUserId, String routePath, String statusFilter, String query, Integer requestedPage) throws SQLException {
        boolean qualityMenu = "/quality-checks".equals(routePath);
        boolean additionalMenu = "/additional-services".equals(routePath);
        boolean noFilter = statusFilter == null || statusFilter.isBlank() || "ALL".equals(statusFilter);
        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (technicianUserId != null) {
            where.append(" AND ").append(VISIBLE_TO_TECHNICIAN);
            params.add(technicianUserId); params.add(technicianUserId);
        }
        if (qualityMenu) {
            where.append(" AND (j.status='QC_PENDING' OR EXISTS (SELECT 1 FROM quality_checks qscope WHERE qscope.job_id=j.job_id)) ");
        } else if (additionalMenu && noFilter) {
            where.append(" AND (EXISTS (SELECT 1 FROM additional_service_requests arx WHERE arx.job_id=j.job_id) "
                    + "OR j.status IN ('CREATED','INSPECTING','IN_SERVICE')) ");
        }
        if (!noFilter) {
            if (Set.of("PASSED", "FAILED", "REWORK_REQUIRED").contains(statusFilter)) {
                where.append(" AND EXISTS (SELECT 1 FROM quality_checks qcr WHERE qcr.job_id=j.job_id "
                        + "AND qcr.qc_id=(SELECT MAX(qc2.qc_id) FROM quality_checks qc2 WHERE qc2.job_id=j.job_id) AND qcr.status=?) ");
            } else {
                where.append(" AND j.status=? ");
            }
            params.add(statusFilter);
        }
        if (query != null && !query.isBlank()) {
            if (query.matches("(?i)JOB-[1-9][0-9]*")) {
                where.append(" AND CONCAT('JOB-',j.job_id)=? "); params.add(query.toUpperCase(Locale.ROOT));
            } else {
                where.append(" AND EXISTS (SELECT 1 FROM bookings bq JOIN vehicles vq ON vq.vehicle_id=bq.vehicle_id "
                        + "JOIN customers cq ON cq.customer_id=bq.customer_id WHERE bq.booking_id=j.booking_id "
                        + "AND (bq.booking_code LIKE ? OR vq.license_plate LIKE ? OR cq.full_name LIKE ?)) ");
                for (int i=0;i<3;i++) params.add("%"+query+"%");
            }
        }
        String orderBy = qualityMenu ? " ORDER BY CASE WHEN j.status='QC_PENDING' THEN 0 ELSE 1 END, j.job_id DESC "
                : additionalMenu ? " ORDER BY pending_additional_count DESC,j.job_id DESC " : " ORDER BY j.job_id DESC ";
        try (Connection c = getConnection()) {
            int total = number(one(c, "SELECT COUNT(*) total FROM job_cards j" + where, params.toArray()), "total");
            int pageCount = Math.max(1,(total + JOB_PAGE_SIZE - 1)/JOB_PAGE_SIZE);
            int page = requestedPage == null ? 1 : Math.max(1,Math.min(requestedPage,pageCount));
            String sql = JOB_SELECT + where + orderBy;
            if (requestedPage != null) {
                sql += " OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";
                params.add((page-1)*JOB_PAGE_SIZE); params.add(JOB_PAGE_SIZE);
            }
            return new JobPage(rows(c, sql, params.toArray()), page, pageCount, total);
        }
    }

    public Map<String, Object> findJobDetail(Connection c, int jobId) throws SQLException {
        return one(c, JOB_SELECT + " WHERE j.job_id=?", jobId);
    }

    public List<Map<String, Object>> findAssignments(int bookingId) throws SQLException {
        try (Connection c = getConnection()) {
            return rows(c, "SELECT a.*,sb.bay_name,sb.bay_type,u.full_name technician_name FROM assignments a "
                    + "JOIN service_bays sb ON sb.bay_id=a.bay_id JOIN staff s ON s.staff_id=a.technician_id "
                    + "JOIN users u ON u.user_id=s.user_id "
                    + "WHERE a.booking_id=? AND a.status<>'REASSIGNED' ORDER BY a.start_time ASC, a.assignment_id ASC", bookingId);
        }
    }

    public List<Map<String, Object>> findItems(int jobId) throws SQLException {
        try (Connection c = getConnection()) {
            return rows(c, "SELECT x.*,s.service_name,UPPER(COALESCE(s.bay_type,'WASHING')) bay_type FROM job_card_services x JOIN services s ON s.service_id=x.service_id "
                    + "WHERE x.job_id=? ORDER BY x.job_service_id", jobId);
        }
    }

    public List<Map<String, Object>> findInspections(int jobId) throws SQLException {
        try (Connection c = getConnection()) {
            return rows(c, "SELECT i.*,u.full_name inspector_name FROM vehicle_inspections i "
                    + "JOIN staff s ON s.staff_id=i.inspector_id JOIN users u ON u.user_id=s.user_id "
                    + "WHERE i.job_id=? ORDER BY i.inspection_id", jobId);
        }
    }

    public List<Map<String, Object>> findPhotos(int jobId) throws SQLException {
        try (Connection c = getConnection()) {
            return rows(c, "SELECT p.* FROM inspection_photos p JOIN vehicle_inspections i ON i.inspection_id=p.inspection_id "
                    + "WHERE i.job_id=? ORDER BY p.photo_id", jobId);
        }
    }

    public List<Map<String, Object>> findAdditionalRequests(int jobId) throws SQLException {
        try (Connection c = getConnection()) {
            return rows(c, "SELECT r.*,s.service_name FROM additional_service_requests r JOIN services s ON s.service_id=r.service_id "
                    + "WHERE r.job_id=? ORDER BY r.request_id DESC", jobId);
        }
    }

    /** Các yêu cầu dịch vụ phát sinh thuộc xe của khách hàng (theo user_id đăng nhập). */
    public List<Map<String, Object>> findCustomerRequests(int customerUserId) throws SQLException {
        try (Connection c = getConnection()) {
            return rows(c, "SELECT r.*,s.service_name,b.booking_code,v.license_plate FROM additional_service_requests r "
                    + "JOIN services s ON s.service_id=r.service_id JOIN job_cards j ON j.job_id=r.job_id "
                    + "JOIN bookings b ON b.booking_id=j.booking_id JOIN customers cu ON cu.customer_id=b.customer_id "
                    + "JOIN vehicles v ON v.vehicle_id=b.vehicle_id WHERE cu.user_id=? ORDER BY r.request_id DESC", customerUserId);
        }
    }

    public List<Map<String, Object>> findQualityChecks(int jobId) throws SQLException {
        try (Connection c = getConnection()) {
            return rows(c, "SELECT q.*,u.full_name checker_name FROM quality_checks q "
                    + "JOIN staff s ON s.staff_id=q.checker_id JOIN users u ON u.user_id=s.user_id "
                    + "WHERE q.job_id=? ORDER BY q.qc_id DESC", jobId);
        }
    }

    public Map<String, Object> findPhoto(Connection c, int photoId) throws SQLException {
        return one(c, "SELECT p.*,i.job_id FROM inspection_photos p JOIN vehicle_inspections i ON i.inspection_id=p.inspection_id "
                + "WHERE p.photo_id=?", photoId);
    }

    /** Job Card kèm customer_id của lịch hẹn (không khóa), dùng để kiểm tra quyền xem ảnh. */
    public Map<String, Object> findJobWithCustomer(Connection c, Object jobId) throws SQLException {
        return one(c, "SELECT j.*,b.customer_id FROM job_cards j JOIN bookings b ON b.booking_id=j.booking_id WHERE j.job_id=?", jobId);
    }

    // =====================================================================
    // Nhân sự và quyền truy cập (trong transaction)
    // =====================================================================

    /** staff_id của người dùng đang làm việc; báo lỗi nếu không phải nhân viên đang hoạt động. */
    public int findActiveStaffIdByUser(Connection c, int userId) throws SQLException {
        return number(one(c, "SELECT s.staff_id FROM staff s JOIN users u ON u.user_id=s.user_id "
                + "WHERE s.user_id=? AND s.status<>'OFF_DUTY' AND u.status='ACTIVE'", userId), "staff_id");
    }

    public int activeStaffIdOrZero(Connection c, int userId) throws SQLException {
        List<Map<String, Object>> staff = rows(c, "SELECT s.staff_id FROM staff s JOIN users u ON u.user_id=s.user_id "
                + "WHERE s.user_id=? AND s.status<>'OFF_DUTY' AND u.status='ACTIVE'", userId);
        return staff.isEmpty() ? 0 : number(staff.get(0), "staff_id");
    }

    /** Include replaced assignments: changing the assignee must never enable self-QC. */
    public boolean participated(Connection c, Object bookingId, int staffId) throws SQLException {
        return !rows(c, "SELECT assignment_id FROM assignments WITH (UPDLOCK,HOLDLOCK) "
                + "WHERE booking_id=? AND technician_id=?", bookingId, staffId).isEmpty()
                || !rows(c, "SELECT al.audit_id FROM audit_logs al JOIN staff s ON s.user_id=al.actor_user_id "
                + "JOIN job_cards j ON CONVERT(varchar(64),j.job_id)=al.entity_id "
                + "WHERE j.booking_id=? AND s.staff_id=? AND al.entity_type='JOB_CARD' "
                + "AND al.action_name IN ('WORK_STARTED','ITEM_COMPLETED','JOB_START','JOB_ITEM_COMPLETE') AND al.status='SUCCESS'",
                bookingId, staffId).isEmpty();
    }

    /** Báo lỗi nếu staff_id không phải nhân viên đang hoạt động. */
    public void requireActiveStaff(Connection c, int staffId) throws SQLException {
        one(c, "SELECT s.staff_id FROM staff s JOIN users u ON u.user_id=s.user_id "
                + "WHERE s.staff_id=? AND s.status<>'OFF_DUTY' AND u.status='ACTIVE'", staffId);
    }

    /** Báo lỗi nếu khách hàng không thuộc tài khoản đăng nhập. */
    public void requireCustomerOwner(Connection c, Object customerId, int userId) throws SQLException {
        one(c, "SELECT customer_id FROM customers WHERE customer_id=? AND user_id=?", customerId, userId);
    }

    /** technician_id của các công đoạn còn hiệu lực trong lịch (không khóa). */
    public List<Map<String, Object>> findAssignedTechnicians(Connection c, Object bookingId) throws SQLException {
        return rows(c, "SELECT a.technician_id FROM assignments a WHERE a.booking_id=? AND a.status<>'REASSIGNED'", bookingId);
    }

    /** Read access survives QC completion; this grants no permission to perform work. */
    public boolean hasQualityCheckByUser(Connection c, Object jobId, int userId) throws SQLException {
        return !rows(c, "SELECT q.qc_id FROM quality_checks q JOIN staff s ON s.staff_id=q.checker_id "
                + "WHERE q.job_id=? AND s.user_id=?", jobId, userId).isEmpty();
    }

    // =====================================================================
    // Khóa dữ liệu trong transaction
    // =====================================================================

    /** Khóa Job Card và lịch hẹn của nó tới hết transaction. */
    public Map<String, Object> lockJob(Connection c, int jobId) throws SQLException {
        return one(c, "SELECT j.*,b.status booking_status,b.customer_id FROM job_cards j WITH (UPDLOCK, HOLDLOCK) "
                + "JOIN bookings b WITH (UPDLOCK, HOLDLOCK) ON b.booking_id=j.booking_id WHERE j.job_id=?", jobId);
    }

    /** Khóa Job Card theo lịch hẹn (dùng khi bàn giao lập hóa đơn). */
    public Map<String, Object> lockJobByBooking(Connection c, int bookingId) throws SQLException {
        return one(c, "SELECT * FROM job_cards WITH (UPDLOCK, HOLDLOCK) WHERE booking_id=?", bookingId);
    }

    /** Khóa các công đoạn còn hiệu lực cùng khoang và kỹ thuật viên, theo thứ tự thời gian. */
    public List<Map<String, Object>> lockActiveAssignments(Connection c, Object bookingId) throws SQLException {
        return rows(c, "SELECT a.*,sb.bay_type,sb.bay_name,u.full_name technician_name FROM assignments a WITH (UPDLOCK, HOLDLOCK) "
                + "JOIN service_bays sb WITH (UPDLOCK, HOLDLOCK) ON sb.bay_id=a.bay_id "
                + "JOIN staff s WITH (UPDLOCK, HOLDLOCK) ON s.staff_id=a.technician_id "
                + "JOIN users u WITH (UPDLOCK, HOLDLOCK) ON u.user_id=s.user_id "
                + "WHERE a.booking_id=? AND a.status<>'REASSIGNED' ORDER BY a.start_time ASC, a.assignment_id ASC", bookingId);
    }

    public Map<String, Object> lockBooking(Connection c, int bookingId) throws SQLException {
        return one(c, "SELECT * FROM bookings WITH (UPDLOCK, HOLDLOCK) WHERE booking_id=?", bookingId);
    }

    /** Khóa một hạng mục của Job Card, kèm trạng thái duyệt phát sinh và loại khoang (mặc định WASHING). */
    public Map<String, Object> lockItem(Connection c, int itemId, int jobId) throws SQLException {
        return one(c, "SELECT x.*,r.customer_approved,UPPER(COALESCE(s.bay_type,'WASHING')) bay_type "
                + "FROM job_card_services x WITH (UPDLOCK, HOLDLOCK) JOIN services s WITH (UPDLOCK, HOLDLOCK) ON s.service_id=x.service_id "
                + "LEFT JOIN additional_service_requests r WITH (UPDLOCK, HOLDLOCK) ON r.request_id=x.additional_request_id "
                + "WHERE x.job_service_id=? AND x.job_id=?", itemId, jobId);
    }

    /** Khóa toàn bộ hạng mục của Job Card, kèm tên dịch vụ và loại khoang (dùng khi QC). */
    public List<Map<String, Object>> lockItems(Connection c, int jobId) throws SQLException {
        return rows(c, "SELECT x.*,s.service_name,UPPER(COALESCE(s.bay_type,'WASHING')) bay_type "
                + "FROM job_card_services x WITH (UPDLOCK, HOLDLOCK) JOIN services s WITH (UPDLOCK, HOLDLOCK) ON s.service_id=x.service_id "
                + "WHERE x.job_id=?", jobId);
    }

    public Map<String, Object> lockAdditionalRequest(Connection c, int requestId) throws SQLException {
        return one(c, "SELECT * FROM additional_service_requests WITH (UPDLOCK, HOLDLOCK) WHERE request_id=?", requestId);
    }

    // =====================================================================
    // Tiếp nhận xe (Check-in) và ảnh hiện trạng
    // =====================================================================

    public boolean hasJobCard(Connection c, int bookingId) throws SQLException {
        return !rows(c, "SELECT job_id FROM job_cards WHERE booking_id=?", bookingId).isEmpty();
    }

    public boolean hasBookingServices(Connection c, int bookingId) throws SQLException {
        return !rows(c, "SELECT booking_service_id FROM booking_services WHERE booking_id=?", bookingId).isEmpty();
    }

    public int insertJobCard(Connection c, int bookingId) throws SQLException {
        return insertKey(c, "INSERT INTO job_cards(booking_id,status) VALUES (?,'CREATED')", bookingId);
    }

    /** Công đoạn đầu tiên (theo giờ bắt đầu) của lịch; null nếu chưa phân công. */
    public Object findFirstAssignmentId(Connection c, int bookingId) throws SQLException {
        List<Map<String, Object>> list = rows(c, "SELECT assignment_id FROM assignments WHERE booking_id=? AND status<>'REASSIGNED' "
                + "ORDER BY start_time ASC, assignment_id ASC OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY", bookingId);
        return list.isEmpty() ? null : list.get(0).get("assignment_id");
    }

    /** Gắn Job Card với công đoạn đang hiển thị. */
    public void linkAssignment(Connection c, Object jobId, Object assignmentId) throws SQLException {
        execute(c, "UPDATE job_cards SET assignment_id=? WHERE job_id=?", assignmentId, jobId);
    }

    public int insertInspection(Connection c, int jobId, int inspectorId, int odometer, String fuel,
                                String exterior, String belongings) throws SQLException {
        return insertKey(c, "INSERT INTO vehicle_inspections(job_id,inspector_id,odometer_km,fuel_level,exterior_condition,belongings) "
                + "VALUES (?,?,?,?,?,?)", jobId, inspectorId, odometer, fuel, exterior, belongings);
    }

    public Object findLatestInspectionId(Connection c, int jobId) throws SQLException {
        return one(c, "SELECT inspection_id FROM vehicle_inspections WHERE job_id=? "
                + "ORDER BY inspection_id DESC OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY", jobId).get("inspection_id");
    }

    public boolean hasInspection(Connection c, int jobId) throws SQLException {
        return !rows(c, "SELECT inspection_id FROM vehicle_inspections WHERE job_id=?", jobId).isEmpty();
    }

    public void insertPhoto(Connection c, Object inspectionId, String path, String caption) throws SQLException {
        execute(c, "INSERT INTO inspection_photos(inspection_id,photo_url,caption) VALUES (?,?,?)", inspectionId, path, caption);
    }

    /** Chép các dịch vụ đã đặt (kèm giá lúc đặt) thành hạng mục của Job Card. */
    public void copyBookingServicesToJob(Connection c, int jobId, int bookingId) throws SQLException {
        execute(c, "INSERT INTO job_card_services(job_id,service_id,booking_service_id,final_price) "
                + "SELECT ?,service_id,booking_service_id,price FROM booking_services WHERE booking_id=?", jobId, bookingId);
    }

    // =====================================================================
    // Trạng thái lịch hẹn, Job Card, công đoạn và khoang
    // =====================================================================

    public void updateBookingStatus(Connection c, Object bookingId, String status) throws SQLException {
        execute(c, "UPDATE bookings SET status=? WHERE booking_id=?", status, bookingId);
    }

    public void insertBookingHistory(Connection c, Object bookingId, Object previousStatus, String newStatus,
                                     int changedBy, String comment) throws SQLException {
        execute(c, "INSERT INTO booking_history(booking_id,previous_status,new_status,changed_by,comment) VALUES (?,?,?,?,?)",
                bookingId, previousStatus, newStatus, changedBy, comment);
    }

    /** Chuyển Job Card sang IN_SERVICE; giữ nguyên giờ bắt đầu nếu đã có. */
    public void startJob(Connection c, int jobId) throws SQLException {
        execute(c, "UPDATE job_cards SET status='IN_SERVICE',start_time=COALESCE(start_time,CURRENT_TIMESTAMP) WHERE job_id=?", jobId);
    }

    public void updateJobStatus(Connection c, int jobId, String status) throws SQLException {
        execute(c, "UPDATE job_cards SET status=? WHERE job_id=?", status, jobId);
    }

    /** Ghi kết quả QC lên Job Card: trạng thái mới và giờ hoàn thành (null nếu phải làm lại). */
    public void updateJobAfterQc(Connection c, int jobId, String status, Timestamp completedTime) throws SQLException {
        execute(c, "UPDATE job_cards SET status=?,completed_time=? WHERE job_id=?", status, completedTime, jobId);
    }

    /** ASSIGNED -> IN_PROGRESS (không làm gì nếu công đoạn đã ở trạng thái khác). */
    public void startAssignment(Connection c, Object assignmentId) throws SQLException {
        execute(c, "UPDATE assignments SET status='IN_PROGRESS' WHERE assignment_id=? AND status='ASSIGNED'", assignmentId);
    }

    /** IN_PROGRESS -> COMPLETED, ghi giờ kết thúc thực tế nếu chưa có. */
    public void completeInProgressAssignment(Connection c, Object assignmentId) throws SQLException {
        execute(c, "UPDATE assignments SET status='COMPLETED',actual_end_time=COALESCE(actual_end_time,CURRENT_TIMESTAMP) "
                + "WHERE assignment_id=? AND status='IN_PROGRESS'", assignmentId);
    }

    /** Đóng công đoạn (từ ASSIGNED hoặc IN_PROGRESS) khi QC đạt. */
    public void completeAssignment(Connection c, Object assignmentId) throws SQLException {
        execute(c, "UPDATE assignments SET status='COMPLETED',actual_end_time=COALESCE(actual_end_time,CURRENT_TIMESTAMP) "
                + "WHERE assignment_id=?", assignmentId);
    }

    /** Mở lại công đoạn đã hoàn tất khi QC yêu cầu làm lại. */
    public void reopenAssignment(Connection c, Object assignmentId) throws SQLException {
        execute(c, "UPDATE assignments SET status='ASSIGNED',actual_end_time=NULL WHERE assignment_id=?", assignmentId);
    }

    public void requireStageAvailable(Connection c, Map<String, Object> stage) throws SQLException {
        one(c, "SELECT bay_id FROM service_bays WITH (UPDLOCK,HOLDLOCK) WHERE bay_id=? AND status<>'MAINTENANCE'", stage.get("bay_id"));
        if (!rows(c, "SELECT assignment_id FROM assignments WITH (UPDLOCK,HOLDLOCK) "
                + "WHERE assignment_id<>? AND status='IN_PROGRESS' AND (bay_id=? OR technician_id=?)",
                stage.get("assignment_id"), stage.get("bay_id"), stage.get("technician_id")).isEmpty()
                || !rows(c, "SELECT maintenance_id FROM bay_maintenance_schedules WITH (HOLDLOCK) WHERE bay_id=? "
                + "AND status IN ('SCHEDULED','IN_PROGRESS') AND start_time<=CURRENT_TIMESTAMP AND end_time>CURRENT_TIMESTAMP", stage.get("bay_id")).isEmpty()) {
            throw new IllegalArgumentException("Khoang hoặc kỹ thuật viên đang bận; cần điều phối lại trước khi thi công.");
        }
    }

    /** Đánh dấu khoang đang dùng (chỉ khi đang trống). */
    public void occupyBay(Connection c, Object bayId) throws SQLException {
        execute(c, "UPDATE service_bays SET status='OCCUPIED' WHERE bay_id=? AND status='AVAILABLE'", bayId);
    }

    /** Trả khoang về AVAILABLE nếu không còn công đoạn nào đang làm trong khoang đó. */
    public void releaseBay(Connection c, Object bayId) throws SQLException {
        execute(c, "UPDATE service_bays SET status='AVAILABLE' WHERE service_bays.bay_id=? AND service_bays.status='OCCUPIED' "
                + "AND NOT EXISTS (SELECT 1 FROM assignments a2 WHERE a2.bay_id=service_bays.bay_id AND a2.status='IN_PROGRESS')", bayId);
    }

    // =====================================================================
    // Hạng mục Job Card
    // =====================================================================

    public void completeItem(Connection c, int itemId, String result) throws SQLException {
        execute(c, "UPDATE job_card_services SET status='COMPLETED',result=?,completed_at=CURRENT_TIMESTAMP WHERE job_service_id=?", result, itemId);
    }

    /** Đưa hạng mục về PENDING khi QC không đạt. */
    public void resetItemForRework(Connection c, int itemId) throws SQLException {
        execute(c, "UPDATE job_card_services SET status='PENDING',completed_at=NULL WHERE job_service_id=?", itemId);
    }

    public boolean hasItems(Connection c, int jobId) throws SQLException {
        return !rows(c, "SELECT job_service_id FROM job_card_services WHERE job_id=?", jobId).isEmpty();
    }

    public boolean hasUnfinishedItems(Connection c, Object jobId) throws SQLException {
        return !rows(c, "SELECT job_service_id FROM job_card_services WHERE job_id=? AND status<>'COMPLETED'", jobId).isEmpty();
    }

    /** Còn hạng mục chưa xong thuộc loại khoang này? */
    public boolean hasUnfinishedItemsForBayType(Connection c, int jobId, String bayType) throws SQLException {
        return !rows(c, "SELECT x.job_service_id FROM job_card_services x JOIN services s ON s.service_id=x.service_id "
                + "WHERE x.job_id=? AND UPPER(COALESCE(s.bay_type,'WASHING'))=? AND x.status<>'COMPLETED'", jobId, bayType).isEmpty();
    }

    /** Hạng mục đã hoàn thành và (nếu là phát sinh) đã được khách duyệt, dùng để lập hóa đơn. */
    public List<Map<String, Object>> findBillableItems(Connection c, Object jobId) throws SQLException {
        return rows(c, "SELECT x.*,s.service_name,UPPER(COALESCE(s.bay_type,'WASHING')) bay_type FROM job_card_services x JOIN services s ON s.service_id=x.service_id "
                + "LEFT JOIN additional_service_requests r ON r.request_id=x.additional_request_id "
                + "WHERE x.job_id=? AND x.status='COMPLETED' AND (x.additional_request_id IS NULL OR r.customer_approved='APPROVED') "
                + "ORDER BY x.job_service_id", jobId);
    }

    // =====================================================================
    // Dịch vụ phát sinh
    // =====================================================================

    public void requireActiveService(Connection c, int serviceId) throws SQLException {
        one(c, "SELECT service_id FROM services WHERE service_id=? AND status='ACTIVE'", serviceId);
    }

    /** Dịch vụ này đã được đề xuất (chờ duyệt hoặc đã duyệt) cho Job Card chưa? */
    public boolean hasOpenRequest(Connection c, int jobId, int serviceId) throws SQLException {
        return !rows(c, "SELECT request_id FROM additional_service_requests WHERE job_id=? AND service_id=? "
                + "AND customer_approved<>'REJECTED'", jobId, serviceId).isEmpty();
    }

    public boolean hasPendingRequests(Connection c, int jobId) throws SQLException {
        return !rows(c, "SELECT request_id FROM additional_service_requests WHERE job_id=? AND customer_approved='PENDING'", jobId).isEmpty();
    }

    /** Còn phát sinh chờ khách duyệt thuộc loại khoang này? */
    public boolean hasPendingRequestsForBayType(Connection c, int jobId, String bayType) throws SQLException {
        return !rows(c, "SELECT r.request_id FROM additional_service_requests r JOIN services s ON s.service_id=r.service_id "
                + "WHERE r.job_id=? AND UPPER(COALESCE(s.bay_type,'WASHING'))=? AND r.customer_approved='PENDING'", jobId, bayType).isEmpty();
    }

    public int findRequestJobId(Connection c, int requestId) throws SQLException {
        return number(one(c, "SELECT job_id FROM additional_service_requests WHERE request_id=?", requestId), "job_id");
    }

    public void insertAdditionalRequest(Connection c, int jobId, int serviceId, String reason, Object cost) throws SQLException {
        execute(c, "INSERT INTO additional_service_requests(job_id,service_id,reason,estimated_cost) VALUES (?,?,?,?)",
                jobId, serviceId, reason, cost);
    }

    /** Ghi quyết định của khách: APPROVED hoặc REJECTED. */
    public void updateRequestDecision(Connection c, int requestId, String decision) throws SQLException {
        execute(c, "UPDATE additional_service_requests SET customer_approved=?,approval_time=CURRENT_TIMESTAMP WHERE request_id=?",
                decision, requestId);
    }

    /** Thêm dịch vụ phát sinh đã duyệt vào hạng mục Job Card với giá đã báo. */
    public void insertApprovedItem(Connection c, Object jobId, Object serviceId, int requestId, Object price) throws SQLException {
        execute(c, "INSERT INTO job_card_services(job_id,service_id,additional_request_id,final_price) VALUES (?,?,?,?)",
                jobId, serviceId, requestId, price);
    }

    // =====================================================================
    // Kiểm định chất lượng (QC)
    // =====================================================================

    public void insertQualityCheck(Connection c, int jobId, int checkerId, String status, String checklist, String notes) throws SQLException {
        execute(c, "INSERT INTO quality_checks(job_id,checker_id,status,checklist_result,notes) VALUES (?,?,?,?,?)",
                jobId, checkerId, status, checklist, notes);
    }

    /** Trạng thái của lần QC mới nhất; báo lỗi nếu chưa có lần QC nào. */
    public String findLatestQcStatus(Connection c, Object jobId) throws SQLException {
        return (String) one(c, "SELECT status FROM quality_checks WHERE job_id=? "
                + "ORDER BY qc_id DESC OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY", jobId).get("status");
    }
}
