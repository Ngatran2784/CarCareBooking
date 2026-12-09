package model.dao;

import common.DBContext;
import model.bean.Assignment;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Data Access Object: DispatchDAO
 * Điều phối khoang dịch vụ và kỹ thuật viên theo kỹ năng, ca làm việc, bảo trì và tránh trùng lịch.
 */
public class DispatchDAO extends DBContext {
    private static final Logger LOGGER = Logger.getLogger(DispatchDAO.class.getName());
    private final BookingDAO bookingDAO = new BookingDAO();

    public List<Map<String, Object>> getLiveBaysOverview() {
        // Phân công đang chạy (ưu tiên IN_PROGRESS rồi tới ASSIGNED sớm nhất) của từng khoang
        String active = " WHERE a.bay_id = sb.bay_id AND a.status IN ('IN_PROGRESS','ASSIGNED') "
                + " ORDER BY CASE a.status WHEN 'IN_PROGRESS' THEN 1 ELSE 2 END, a.start_time ASC OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY) ";
        String maintenanceNow = "m.bay_id = sb.bay_id AND m.status IN ('SCHEDULED','IN_PROGRESS') "
                + "AND m.start_time <= CURRENT_TIMESTAMP AND m.end_time > CURRENT_TIMESTAMP";
        String sql = "SELECT sb.bay_id, sb.bay_name, sb.bay_type, sb.status AS base_status, "
                + "CASE WHEN EXISTS (SELECT 1 FROM bay_maintenance_schedules m WHERE " + maintenanceNow + ") "
                + "       OR sb.status = 'MAINTENANCE' THEN 'MAINTENANCE' "
                + "  WHEN EXISTS (SELECT 1 FROM assignments a WHERE a.bay_id = sb.bay_id AND a.status = 'IN_PROGRESS') "
                + "       OR sb.status = 'OCCUPIED' THEN 'OCCUPIED' "
                + "  ELSE 'AVAILABLE' END AS effective_status, "
                + "(SELECT b.booking_code FROM assignments a JOIN bookings b ON b.booking_id = a.booking_id" + active + "AS active_booking_code, "
                + "(SELECT v.license_plate FROM assignments a JOIN bookings b ON b.booking_id = a.booking_id "
                + " JOIN vehicles v ON v.vehicle_id = b.vehicle_id" + active + "AS active_plate, "
                + "(SELECT u.full_name FROM assignments a JOIN staff s ON s.staff_id = a.technician_id "
                + " JOIN users u ON u.user_id = s.user_id" + active + "AS active_tech_name, "
                + "(SELECT a.estimated_end_time FROM assignments a" + active + "AS active_end_time, "
                + "(SELECT m.reason FROM bay_maintenance_schedules m WHERE " + maintenanceNow
                + " ORDER BY m.end_time ASC OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY) AS maintenance_reason "
                + "FROM service_bays sb ORDER BY sb.bay_type, sb.bay_name";
        return select(sql, rs -> map("bayId", rs.getInt("bay_id"), "bayName", rs.getString("bay_name"),
                "bayType", rs.getString("bay_type"), "baseStatus", rs.getString("base_status"),
                "effectiveStatus", rs.getString("effective_status"), "activeBookingCode", rs.getString("active_booking_code"),
                "activePlate", rs.getString("active_plate"), "activeTechName", rs.getString("active_tech_name"),
                "activeEndTime", dateTime(rs, "active_end_time"), "maintenanceReason", rs.getString("maintenance_reason")));
    }

    public List<Map<String, Object>> getDispatchableBookings(LocalDate dateFilter) {
        String sql = "SELECT b.booking_id, b.booking_code, b.booking_time, b.status, b.notes, "
                + "c.full_name AS customer_name, c.phone AS customer_phone, "
                + "v.license_plate, v.brand, v.model, "
                + "(SELECT STRING_AGG(CAST(names.service_name AS nvarchar(max)), ', ') "
                + "WITHIN GROUP (ORDER BY names.first_service_id) FROM "
                + "(SELECT x.booking_id, sv.service_name, MIN(sv.service_id) AS first_service_id "
                + "FROM booking_services x JOIN services sv ON sv.service_id=x.service_id "
                + "GROUP BY x.booking_id, sv.service_name) names WHERE names.booking_id=b.booking_id) AS service_names, "
                + "(SELECT STRING_AGG(types.bay_type, ',') WITHIN GROUP "
                + "(ORDER BY CASE types.bay_type WHEN 'WASHING' THEN 1 WHEN 'DETAILING' THEN 2 ELSE 3 END) "
                + "FROM (SELECT DISTINCT x.booking_id, COALESCE(sv.bay_type,'WASHING') AS bay_type "
                + "FROM booking_services x JOIN services sv ON sv.service_id=x.service_id) types "
                + "WHERE types.booking_id=b.booking_id) AS bay_types, "
                + "COALESCE(SUM(s.estimated_duration_minutes), 60) AS total_duration, "
                + "(SELECT COUNT(*) FROM assignments a WHERE a.booking_id = b.booking_id AND a.status IN ('ASSIGNED','IN_PROGRESS')) AS active_assignment_count "
                + "FROM bookings b "
                + "JOIN customers c ON c.customer_id = b.customer_id "
                + "JOIN vehicles v ON v.vehicle_id = b.vehicle_id "
                + "LEFT JOIN booking_services bs ON bs.booking_id = b.booking_id "
                + "LEFT JOIN services s ON s.service_id = bs.service_id "
                + "WHERE b.status IN ('CONFIRMED','CHECKED_IN','IN_PROGRESS') "
                + "AND NOT EXISTS (SELECT 1 FROM job_cards jq WHERE jq.booking_id=b.booking_id AND jq.status IN ('QC_PENDING','QC_PASSED','DONE')) "
                + (dateFilter != null ? "AND CAST(b.booking_time AS date) = ? " : "")
                + "GROUP BY b.booking_id, b.booking_code, b.booking_time, b.status, b.notes, "
                + "c.full_name, c.phone, v.license_plate, v.brand, v.model "
                + "ORDER BY b.booking_time ASC, b.booking_id ASC";
        return select(sql, rs -> {
            String bayTypes = rs.getString("bay_types");
            return map("bookingId", rs.getInt("booking_id"), "bookingCode", rs.getString("booking_code"),
                    "bookingTime", dateTime(rs, "booking_time"), "status", rs.getString("status"), "notes", rs.getString("notes"),
                    "customerName", rs.getString("customer_name"), "customerPhone", rs.getString("customer_phone"),
                    "licensePlate", rs.getString("license_plate"), "vehicleLabel", rs.getString("brand") + " " + rs.getString("model"),
                    "serviceNames", rs.getString("service_names"), "bayTypes", bayTypes != null ? bayTypes : "WASHING",
                    "stageCount", bayTypes != null && !bayTypes.isBlank() ? bayTypes.split(",").length : 1,
                    "totalDuration", rs.getInt("total_duration"), "activeAssignmentCount", rs.getInt("active_assignment_count"));
        }, dateFilter != null ? new Object[]{java.sql.Date.valueOf(dateFilter)} : new Object[0]);
    }

    public List<Map<String, Object>> getAssignmentsByBooking(int bookingId) {
        String sql = "SELECT a.assignment_id, a.booking_id, a.bay_id, a.technician_id, "
                + "a.start_time, a.estimated_end_time, a.actual_end_time, a.status, "
                + "sb.bay_name, sb.bay_type, u.full_name AS tech_name "
                + "FROM assignments a JOIN service_bays sb ON sb.bay_id = a.bay_id "
                + "JOIN staff s ON s.staff_id = a.technician_id JOIN users u ON u.user_id = s.user_id "
                + "WHERE a.booking_id = ? ORDER BY a.start_time ASC, a.assignment_id ASC";
        return select(sql, rs -> map("assignmentId", rs.getInt("assignment_id"), "bookingId", rs.getInt("booking_id"),
                "bayId", rs.getInt("bay_id"), "technicianId", rs.getInt("technician_id"),
                "startTime", dateTime(rs, "start_time"), "estimatedEndTime", dateTime(rs, "estimated_end_time"),
                "status", rs.getString("status"), "bayName", rs.getString("bay_name"),
                "bayType", rs.getString("bay_type"), "techName", rs.getString("tech_name")), bookingId);
    }

    public List<Map<String, Object>> getAssignmentsForDate(LocalDate date) {
        String sql = "SELECT a.assignment_id, a.booking_id, a.bay_id, a.technician_id, "
                + "a.start_time, a.estimated_end_time, a.status, "
                + "b.booking_code, v.license_plate, c.full_name AS customer_name, "
                + "sb.bay_name, sb.bay_type, u.full_name AS tech_name "
                + "FROM assignments a JOIN bookings b ON b.booking_id = a.booking_id "
                + "JOIN vehicles v ON v.vehicle_id = b.vehicle_id JOIN customers c ON c.customer_id = b.customer_id "
                + "JOIN service_bays sb ON sb.bay_id = a.bay_id "
                + "JOIN staff s ON s.staff_id = a.technician_id JOIN users u ON u.user_id = s.user_id "
                + "WHERE CAST(a.start_time AS date) = ? AND a.status <> 'REASSIGNED' "
                + "ORDER BY a.start_time ASC, sb.bay_name ASC";
        return select(sql, rs -> map("assignmentId", rs.getInt("assignment_id"), "bookingId", rs.getInt("booking_id"),
                "bookingCode", rs.getString("booking_code"), "licensePlate", rs.getString("license_plate"),
                "customerName", rs.getString("customer_name"), "bayName", rs.getString("bay_name"),
                "bayType", rs.getString("bay_type"), "techName", rs.getString("tech_name"),
                "startTime", dateTime(rs, "start_time"), "estimatedEndTime", dateTime(rs, "estimated_end_time"),
                "status", rs.getString("status")), java.sql.Date.valueOf(date));
    }

    public List<Map<String, Object>> getActiveTechnicians() {
        String sql = "SELECT s.staff_id, u.full_name, s.position, s.experience_level, s.status, "
                + "(SELECT STRING_AGG(CAST(names.service_name AS nvarchar(max)), ', ') "
                + "WITHIN GROUP (ORDER BY names.service_name) FROM "
                + "(SELECT DISTINCT ts.staff_id, svc.service_name FROM technician_skills ts "
                + "JOIN services svc ON svc.service_id=ts.service_id) names WHERE names.staff_id=s.staff_id) AS skills "
                + "FROM staff s JOIN users u ON u.user_id = s.user_id "
                + "JOIN user_roles ur ON ur.user_id = u.user_id JOIN roles r ON r.role_id = ur.role_id "
                + "LEFT JOIN technician_skills ts ON ts.staff_id = s.staff_id "
                + "LEFT JOIN services sv ON sv.service_id = ts.service_id "
                + "WHERE r.role_name = 'TECHNICIAN' AND u.status = 'ACTIVE' AND s.status <> 'OFF_DUTY' "
                + "GROUP BY s.staff_id, u.full_name, s.position, s.experience_level, s.status "
                + "ORDER BY u.full_name";
        return select(sql, rs -> map("staffId", rs.getInt("staff_id"), "fullName", rs.getString("full_name"),
                "position", rs.getString("position"), "experienceLevel", rs.getString("experience_level"),
                "status", rs.getString("status"), "skills", rs.getString("skills")));
    }

    public List<BookingDAO.StageWindow> getStagesForBooking(int bookingId) {
        try (Connection conn = getConnection()) {
            return getStagesForBooking(conn, bookingId);
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "[DispatchDAO] getStagesForBooking error", e);
            return List.of();
        }
    }

    private List<BookingDAO.StageWindow> getStagesForBooking(Connection conn, int bookingId) throws SQLException {
        LocalDateTime bookingTime = selectOne(conn, null, "SELECT booking_time FROM bookings WHERE booking_id = ?",
                rs -> dateTime(rs, "booking_time"), bookingId);
        if (bookingTime == null) return List.of();
        List<Integer> serviceIds = select(conn, "SELECT service_id FROM booking_services WHERE booking_id = ?", rs -> rs.getInt(1), bookingId);
        int buffer = 15;
        try {
            String value = selectOne(conn, null, "SELECT setting_value FROM operating_settings WHERE setting_key='BUFFER_MINUTES'",
                    rs -> rs.getString(1));
            if (value != null) buffer = Integer.parseInt(value);
        } catch (NumberFormatException ignored) {}
        return bookingDAO.buildStages(conn, bookingTime, serviceIds, buffer);
    }

    /**
     * Phân công hoặc chuyển đổi khoang & kỹ thuật viên trong 1 transaction có khóa UPDLOCK, HOLDLOCK.
     * Kiểm tra đủ: tương thích loại khoang, trạng thái/bảo trì khoang, trùng lịch khoang,
     * kỹ năng KTV, trạng thái làm việc KTV (không OFF_DUTY), ca làm việc KTV và trùng lịch KTV.
     * Trả về null nếu thành công, ngược lại trả thông báo lỗi.
     */
    public String assignOrReassignStage(int bookingId, Integer existingAssignmentId,
                                        int bayId, int technicianId,
                                        LocalDateTime startTime, LocalDateTime endTime,
                                        String requiredBayType, List<Integer> stageServiceIds, int actorUserId) {
        if (bookingId <= 0 || bayId <= 0 || technicianId <= 0
                || startTime == null || endTime == null || !endTime.isAfter(startTime)) {
            return "Thông tin phân công khoang, kỹ thuật viên hoặc khung giờ không hợp lệ.";
        }
        try (Connection conn = beginTransaction()) {
            try {
                String err = assignOrReassignStageInTx(conn, bookingId, existingAssignmentId, bayId, technicianId,
                        startTime, endTime, requiredBayType, stageServiceIds, actorUserId);
                if (err != null) {
                    rollback(conn);
                    return err;
                }
                commit(conn);
                return null;
            } catch (SQLException e) {
                rollback(conn);
                throw e;
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "[DispatchDAO] assignOrReassignStage error", e);
            return "Không thể lưu phân công do lỗi cơ sở dữ liệu.";
        }
    }

    /**
     * Thực thi kiểm tra và phân công 1 công đoạn trên transaction hiện có (không tự commit/rollback).
     * Mọi điều kiện được kiểm tra trước, chỉ khi tất cả đạt mới ghi dữ liệu (đánh dấu REASSIGNED,
     * thêm phân công, gắn Job Card, ghi lịch sử). Vì vậy khi trả về lỗi thì chưa có gì bị ghi,
     * nơi gọi có thể thử cặp khoang/kỹ thuật viên khác trong cùng transaction.
     */
    private String assignOrReassignStageInTx(Connection conn, int bookingId, Integer existingAssignmentId,
                                             int bayId, int technicianId,
                                             LocalDateTime startTime, LocalDateTime endTime,
                                             String requiredBayType, List<Integer> stageServiceIds,
                                             int actorUserId) throws SQLException {
        String error = checkBookingDispatchable(conn, bookingId, actorUserId);
        if (error != null) return error;
        boolean reassign = existingAssignmentId != null && existingAssignmentId > 0;
        Timestamp start = Timestamp.valueOf(startTime), end = Timestamp.valueOf(endTime);

        // Khóa khoang và KTV theo thứ tự ổn định tránh deadlock
        String[] bay = selectOne(conn, null, "SELECT bay_type, status FROM service_bays WITH (UPDLOCK, HOLDLOCK) WHERE bay_id = ?",
                rs -> new String[]{rs.getString("bay_type"), rs.getString("status")}, bayId);
        if (bay == null) return "Khoang dịch vụ không tồn tại.";
        String bayType = bay[0], bayStatus = bay[1];
        if ("MAINTENANCE".equalsIgnoreCase(bayStatus)) {
            return "Khoang đang ở trạng thái Bảo trì, không thể phân công.";
        }
        if ("OCCUPIED".equalsIgnoreCase(bayStatus) && !reassign && !startTime.isAfter(LocalDateTime.now())) {
            return "Khoang đang có xe sử dụng (OCCUPIED), không thể phân công vào khung giờ hiện tại.";
        }
        if (requiredBayType != null && !requiredBayType.isBlank() && !requiredBayType.equalsIgnoreCase(bayType)) {
            return "Khoang đã chọn (" + bayType + ") không tương thích với công đoạn yêu cầu (" + requiredBayType + ").";
        }

        // Kỹ thuật viên phải đang hoạt động và không ở trạng thái nghỉ
        String staffStatus = selectOne(conn, null, "SELECT s.status FROM staff s WITH (UPDLOCK, HOLDLOCK) "
                + "JOIN users u ON u.user_id = s.user_id JOIN user_roles ur ON ur.user_id = u.user_id "
                + "JOIN roles r ON r.role_id = ur.role_id "
                + "WHERE s.staff_id = ? AND r.role_name = 'TECHNICIAN' AND u.status = 'ACTIVE'", rs -> rs.getString(1), technicianId);
        if (staffStatus == null) return "Kỹ thuật viên không hợp lệ hoặc tài khoản không hoạt động.";
        if ("OFF_DUTY".equalsIgnoreCase(staffStatus)) {
            return "Kỹ thuật viên đang ở trạng thái Nghỉ (OFF_DUTY), không thể phân công.";
        }
        String bookingStatus = selectOne(conn, null, "SELECT status FROM bookings WHERE booking_id = ?", rs -> rs.getString(1), bookingId);

        // Tái phân công: kiểm tra phân công cũ; phân công mới: chống trùng công đoạn của cùng lịch hẹn
        if (reassign) {
            String oldStatus = selectOne(conn, null, "SELECT status FROM assignments WITH (UPDLOCK, HOLDLOCK) "
                    + "WHERE assignment_id = ? AND booking_id = ?", rs -> rs.getString(1), existingAssignmentId, bookingId);
            if (oldStatus == null) return "Phân công cần chuyển đổi không tồn tại.";
            if ("COMPLETED".equalsIgnoreCase(oldStatus) || "REASSIGNED".equalsIgnoreCase(oldStatus)) {
                return "Không thể chuyển đổi phân công đã hoàn thành hoặc đã thay thế.";
            }
        } else if (exists(conn, "SELECT TOP (1) assignment_id FROM assignments WHERE booking_id = ? "
                + "AND status IN ('ASSIGNED','IN_PROGRESS') AND start_time < ? AND estimated_end_time > ?", bookingId, end, start)) {
            return "Công đoạn trong khung giờ này của lịch hẹn đã có phân công, vui lòng dùng Chuyển đổi.";
        }

        if (exists(conn, "SELECT maintenance_id FROM bay_maintenance_schedules WHERE bay_id = ? "
                + "AND status IN ('SCHEDULED','IN_PROGRESS') AND start_time < ? AND end_time > ?", bayId, end, start)) {
            return "Khoang có lịch bảo trì trùng khung giờ đã chọn.";
        }
        if (hasConflict(conn, "bay_id", bayId, start, end, existingAssignmentId)) {
            return "Khoang đã có lịch phân công khác trùng khung giờ.";
        }

        // Kỹ thuật viên phải có kỹ năng cho mọi dịch vụ thuộc công đoạn này
        List<Integer> requiredServices = stageServiceIds != null && !stageServiceIds.isEmpty() ? stageServiceIds
                : select(conn, "SELECT bs.service_id FROM booking_services bs JOIN services s ON s.service_id = bs.service_id "
                        + "WHERE bs.booking_id = ? AND UPPER(COALESCE(s.bay_type,'WASHING')) = ?",
                        rs -> rs.getInt(1), bookingId, bayType.toUpperCase());
        List<Integer> techSkills = select(conn, "SELECT service_id FROM technician_skills WHERE staff_id = ?", rs -> rs.getInt(1), technicianId);
        if (!techSkills.containsAll(requiredServices)) {
            return "Kỹ thuật viên chưa có kỹ năng cho toàn bộ dịch vụ của công đoạn này.";
        }

        // Ca làm việc của KTV phải phủ kín khung giờ [startTime, endTime]
        LocalTime reqStart = startTime.toLocalTime(), reqEnd = endTime.toLocalTime();
        if (!exists(conn, "SELECT shift_id FROM work_shifts WHERE staff_id = ? AND shift_date = ? "
                + "AND status IN ('SCHEDULED','ATTENDED') AND start_time <= ? AND end_time >= ?", technicianId,
                java.sql.Date.valueOf(startTime.toLocalDate()), java.sql.Time.valueOf(reqStart), java.sql.Time.valueOf(reqEnd))) {
            return "Kỹ thuật viên không có ca làm việc phủ khung giờ " + reqStart.toString().substring(0, 5) + "–"
                    + reqEnd.toString().substring(0, 5) + " ngày " + startTime.toLocalDate() + ".";
        }
        if (hasConflict(conn, "technician_id", technicianId, start, end, existingAssignmentId)) {
            return "Kỹ thuật viên đã bận ở một phân công khác trùng khung giờ.";
        }

        // Mọi điều kiện đã đạt: ghi phân công, gắn Job Card và lịch sử
        if (reassign) {
            execute(conn, "UPDATE assignments SET status = 'REASSIGNED' WHERE assignment_id = ?", existingAssignmentId);
        }
        int newAssignmentId = insertKey(conn, "INSERT INTO assignments (booking_id, bay_id, technician_id, start_time, "
                + "estimated_end_time, status) VALUES (?, ?, ?, ?, ?, 'ASSIGNED')", bookingId, bayId, technicianId, start, end);
        if (reassign) {
            execute(conn, "UPDATE job_cards SET assignment_id = ? WHERE booking_id = ? AND (assignment_id = ? OR assignment_id IS NULL)",
                    newAssignmentId, bookingId, existingAssignmentId);
        } else {
            execute(conn, "UPDATE job_cards SET assignment_id = ? WHERE booking_id = ? AND assignment_id IS NULL", newAssignmentId, bookingId);
        }
        String stageVi = "WASHING".equalsIgnoreCase(bayType) ? "Rửa xe"
                : "DETAILING".equalsIgnoreCase(bayType) ? "Chăm sóc sơn" : "Cầu nâng kỹ thuật";
        String actionLabel = (reassign ? "Chuyển đổi điều phối" : "Điều phối") + " khoang #" + bayId
                + " & KTV #" + technicianId + " (công đoạn " + stageVi + ")";
        execute(conn, "INSERT INTO booking_history (booking_id, previous_status, new_status, changed_by, comment) VALUES (?, ?, ?, ?, ?)",
                bookingId, bookingStatus, bookingStatus, actorUserId > 0 ? actorUserId : null, actionLabel);
        return null;
    }

    /** Quyền điều phối, chưa gửi QC và trạng thái lịch hẹn cho phép điều phối (khóa bản ghi lịch hẹn). */
    private String checkBookingDispatchable(Connection conn, int bookingId, int actorUserId) throws SQLException {
        if (!ActorDAO.frontDesk(conn, actorUserId)) return "Bạn không có quyền điều phối.";
        if (exists(conn, "SELECT job_id FROM job_cards WITH (UPDLOCK,HOLDLOCK) "
                + "WHERE booking_id=? AND status IN ('QC_PENDING','QC_PASSED','DONE')", bookingId)) {
            return "Không được đổi điều phối sau khi gửi QC.";
        }
        String status = selectOne(conn, null, "SELECT status FROM bookings WITH (UPDLOCK, HOLDLOCK) WHERE booking_id = ?",
                rs -> rs.getString(1), bookingId);
        if (status == null) return "Lịch hẹn không tồn tại.";
        if (!Set.of("CONFIRMED", "CHECKED_IN", "IN_PROGRESS").contains(status)) {
            return "Chỉ được điều phối cho lịch hẹn Đã xác nhận, Đã tiếp nhận hoặc Đang thực hiện.";
        }
        return null;
    }

    private static boolean exists(Connection conn, String sql, Object... args) throws SQLException {
        return selectOne(conn, false, sql, rs -> true, args);
    }

    /** Khoang hoặc KTV (cột column) đã có phân công còn hiệu lực trùng khung giờ, bỏ qua phân công đang được chuyển đổi. */
    private static boolean hasConflict(Connection conn, String column, int id, Timestamp start, Timestamp end,
                                       Integer excludeAssignmentId) throws SQLException {
        String sql = "SELECT TOP (1) assignment_id FROM assignments WHERE " + column + " = ? "
                + "AND status IN ('ASSIGNED','IN_PROGRESS') AND start_time < ? AND estimated_end_time > ?";
        return excludeAssignmentId != null && excludeAssignmentId > 0
                ? exists(conn, sql + " AND assignment_id <> ?", id, end, start, excludeAssignmentId)
                : exists(conn, sql, id, end, start);
    }

    /**
     * Tự động điều phối toàn bộ các công đoạn (kể cả đa loại khoang) cho 1 lịch hẹn trong 1 transaction duy nhất.
     * Nếu bất kỳ công đoạn nào không tìm được khoang/KTV phù hợp, rollback toàn bộ không để lại phân công dở dang.
     * Trả về null nếu thành công, ngược lại trả lý do cụ thể.
     *
     * Thuật toán tham lam (chọn cặp hợp lệ đầu tiên):
     *   với mỗi công đoạn chưa có phân công còn hiệu lực,
     *     duyệt các khoang cùng loại, với mỗi khoang duyệt các kỹ thuật viên đang làm việc,
     *     thử assignOrReassignStageInTx; cặp đầu tiên vượt qua mọi kiểm tra được chọn.
     * Công đoạn đã phân công thì bỏ qua; nếu mọi công đoạn đều đã có phân công thì báo không cần điều phối.
     */
    public String autoAssignBooking(int bookingId, int actorUserId) {
        if (bookingId <= 0) {
            return "Lịch hẹn không hợp lệ.";
        }
        List<Map<String, Object>> bays = getLiveBaysOverview();
        List<Map<String, Object>> techs = getActiveTechnicians();
        try (Connection conn = beginTransaction()) {
            try {
                String error = checkBookingDispatchable(conn, bookingId, actorUserId);
                List<BookingDAO.StageWindow> stages = error == null ? getStagesForBooking(conn, bookingId) : List.of();
                if (error == null && stages.isEmpty()) error = "Không tìm thấy dịch vụ hợp lệ của lịch hẹn để điều phối.";
                int alreadyAssignedCount = 0;
                for (int i = 0; error == null && i < stages.size(); i++) {
                    BookingDAO.StageWindow stage = stages.get(i);
                    if (exists(conn, "SELECT TOP (1) assignment_id FROM assignments WITH (UPDLOCK, HOLDLOCK) "
                            + "WHERE booking_id = ? AND status IN ('ASSIGNED','IN_PROGRESS') AND start_time < ? AND estimated_end_time > ?",
                            bookingId, Timestamp.valueOf(stage.end()), Timestamp.valueOf(stage.start()))) {
                        alreadyAssignedCount++;
                        continue;
                    }
                    // Chọn cặp khoang cùng loại + KTV hợp lệ đầu tiên
                    String lastErr = "Không tìm được cặp khoang và kỹ thuật viên phù hợp cho công đoạn " + stage.bayType() + ".";
                    boolean assigned = false;
                    for (int b = 0; !assigned && b < bays.size(); b++) {
                        Map<String, Object> bay = bays.get(b);
                        if (!stage.bayType().equalsIgnoreCase(String.valueOf(bay.get("bayType")))) continue;
                        for (int t = 0; !assigned && t < techs.size(); t++) {
                            String err = assignOrReassignStageInTx(conn, bookingId, null, number(bay, "bayId"),
                                    number(techs.get(t), "staffId"), stage.start(), stage.end(), stage.bayType(),
                                    stage.serviceIds(), actorUserId);
                            assigned = err == null;
                            if (err != null) lastErr = err;
                        }
                    }
                    if (!assigned) error = "Công đoạn " + stage.bayType() + ": " + lastErr;
                }
                if (error == null && alreadyAssignedCount == stages.size()) {
                    error = "Lịch hẹn đã được điều phối đầy đủ các công đoạn.";
                }
                if (error != null) {
                    rollback(conn);
                    return error;
                }
                commit(conn);
                return null;
            } catch (SQLException e) {
                rollback(conn);
                throw e;
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "[DispatchDAO] autoAssignBooking error", e);
            return "Không thể tự động điều phối do lỗi cơ sở dữ liệu.";
        }
    }

    public boolean insert(Assignment item) {
        if (item == null) return false;
        String err = assignOrReassignStage(
                item.getBookingId(), null,
                item.getBayId(), item.getTechnicianId(),
                item.getStartTime(), item.getEstimatedEndTime(), null, Collections.emptyList(), 0);
        return err == null;
    }
}
