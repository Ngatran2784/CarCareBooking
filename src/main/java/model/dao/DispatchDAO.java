package model.dao;

import common.DBContext;
import model.bean.Assignment;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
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
        List<Map<String, Object>> result = new ArrayList<>();
        String sql = "SELECT sb.bay_id, sb.bay_name, sb.bay_type, sb.status AS base_status, "
                + "CASE "
                + "  WHEN EXISTS (SELECT 1 FROM bay_maintenance_schedules m WHERE m.bay_id = sb.bay_id "
                + "       AND m.status IN ('SCHEDULED','IN_PROGRESS') AND m.start_time <= CURRENT_TIMESTAMP AND m.end_time > CURRENT_TIMESTAMP) "
                + "       OR sb.status = 'MAINTENANCE' THEN 'MAINTENANCE' "
                + "  WHEN EXISTS (SELECT 1 FROM assignments a WHERE a.bay_id = sb.bay_id "
                + "       AND a.status = 'IN_PROGRESS') OR sb.status = 'OCCUPIED' THEN 'OCCUPIED' "
                + "  ELSE 'AVAILABLE' END AS effective_status, "
                + "(SELECT b.booking_code FROM assignments a JOIN bookings b ON b.booking_id = a.booking_id "
                + " WHERE a.bay_id = sb.bay_id AND a.status IN ('IN_PROGRESS','ASSIGNED') "
                + " ORDER BY CASE a.status WHEN 'IN_PROGRESS' THEN 1 ELSE 2 END, a.start_time ASC OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY) AS active_booking_code, "
                + "(SELECT v.license_plate FROM assignments a JOIN bookings b ON b.booking_id = a.booking_id "
                + " JOIN vehicles v ON v.vehicle_id = b.vehicle_id "
                + " WHERE a.bay_id = sb.bay_id AND a.status IN ('IN_PROGRESS','ASSIGNED') "
                + " ORDER BY CASE a.status WHEN 'IN_PROGRESS' THEN 1 ELSE 2 END, a.start_time ASC OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY) AS active_plate, "
                + "(SELECT u.full_name FROM assignments a JOIN staff s ON s.staff_id = a.technician_id "
                + " JOIN users u ON u.user_id = s.user_id "
                + " WHERE a.bay_id = sb.bay_id AND a.status IN ('IN_PROGRESS','ASSIGNED') "
                + " ORDER BY CASE a.status WHEN 'IN_PROGRESS' THEN 1 ELSE 2 END, a.start_time ASC OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY) AS active_tech_name, "
                + "(SELECT a.estimated_end_time FROM assignments a "
                + " WHERE a.bay_id = sb.bay_id AND a.status IN ('IN_PROGRESS','ASSIGNED') "
                + " ORDER BY CASE a.status WHEN 'IN_PROGRESS' THEN 1 ELSE 2 END, a.start_time ASC OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY) AS active_end_time, "
                + "(SELECT m.reason FROM bay_maintenance_schedules m WHERE m.bay_id = sb.bay_id "
                + " AND m.status IN ('SCHEDULED','IN_PROGRESS') AND m.start_time <= CURRENT_TIMESTAMP AND m.end_time > CURRENT_TIMESTAMP "
                + " ORDER BY m.end_time ASC OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY) AS maintenance_reason "
                + "FROM service_bays sb ORDER BY sb.bay_type, sb.bay_name";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("bayId", rs.getInt("bay_id"));
                row.put("bayName", rs.getString("bay_name"));
                row.put("bayType", rs.getString("bay_type"));
                row.put("baseStatus", rs.getString("base_status"));
                row.put("effectiveStatus", rs.getString("effective_status"));
                row.put("activeBookingCode", rs.getString("active_booking_code"));
                row.put("activePlate", rs.getString("active_plate"));
                row.put("activeTechName", rs.getString("active_tech_name"));
                Timestamp endTs = rs.getTimestamp("active_end_time");
                row.put("activeEndTime", endTs != null ? endTs.toLocalDateTime() : null);
                row.put("maintenanceReason", rs.getString("maintenance_reason"));
                result.add(row);
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "[DispatchDAO] getLiveBaysOverview error", e);
        }
        return result;
    }

    public List<Map<String, Object>> getDispatchableBookings(LocalDate dateFilter) {
        List<Map<String, Object>> result = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
                "SELECT b.booking_id, b.booking_code, b.booking_time, b.status, b.notes, "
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
                + "AND NOT EXISTS (SELECT 1 FROM job_cards jq WHERE jq.booking_id=b.booking_id AND jq.status IN ('QC_PENDING','QC_PASSED','DONE')) ");
        if (dateFilter != null) {
            sql.append("AND CAST(b.booking_time AS date) = ? ");
        }
        sql.append("GROUP BY b.booking_id, b.booking_code, b.booking_time, b.status, b.notes, "
                + "c.full_name, c.phone, v.license_plate, v.brand, v.model "
                + "ORDER BY b.booking_time ASC, b.booking_id ASC");

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            if (dateFilter != null) {
                ps.setDate(1, java.sql.Date.valueOf(dateFilter));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("bookingId", rs.getInt("booking_id"));
                    row.put("bookingCode", rs.getString("booking_code"));
                    Timestamp bt = rs.getTimestamp("booking_time");
                    row.put("bookingTime", bt != null ? bt.toLocalDateTime() : null);
                    row.put("status", rs.getString("status"));
                    row.put("notes", rs.getString("notes"));
                    row.put("customerName", rs.getString("customer_name"));
                    row.put("customerPhone", rs.getString("customer_phone"));
                    row.put("licensePlate", rs.getString("license_plate"));
                    row.put("vehicleLabel", rs.getString("brand") + " " + rs.getString("model"));
                    row.put("serviceNames", rs.getString("service_names"));
                    String bayTypes = rs.getString("bay_types");
                    row.put("bayTypes", bayTypes != null ? bayTypes : "WASHING");
                    row.put("stageCount", bayTypes != null && !bayTypes.isBlank() ? bayTypes.split(",").length : 1);
                    row.put("totalDuration", rs.getInt("total_duration"));
                    row.put("activeAssignmentCount", rs.getInt("active_assignment_count"));
                    result.add(row);
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "[DispatchDAO] getDispatchableBookings error", e);
        }
        return result;
    }

    public List<Map<String, Object>> getAssignmentsByBooking(int bookingId) {
        List<Map<String, Object>> list = new ArrayList<>();
        String sql = "SELECT a.assignment_id, a.booking_id, a.bay_id, a.technician_id, "
                + "a.start_time, a.estimated_end_time, a.actual_end_time, a.status, "
                + "sb.bay_name, sb.bay_type, u.full_name AS tech_name "
                + "FROM assignments a "
                + "JOIN service_bays sb ON sb.bay_id = a.bay_id "
                + "JOIN staff s ON s.staff_id = a.technician_id "
                + "JOIN users u ON u.user_id = s.user_id "
                + "WHERE a.booking_id = ? "
                + "ORDER BY a.start_time ASC, a.assignment_id ASC";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, bookingId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("assignmentId", rs.getInt("assignment_id"));
                    row.put("bookingId", rs.getInt("booking_id"));
                    row.put("bayId", rs.getInt("bay_id"));
                    row.put("technicianId", rs.getInt("technician_id"));
                    row.put("startTime", rs.getTimestamp("start_time").toLocalDateTime());
                    row.put("estimatedEndTime", rs.getTimestamp("estimated_end_time").toLocalDateTime());
                    row.put("status", rs.getString("status"));
                    row.put("bayName", rs.getString("bay_name"));
                    row.put("bayType", rs.getString("bay_type"));
                    row.put("techName", rs.getString("tech_name"));
                    list.add(row);
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "[DispatchDAO] getAssignmentsByBooking error", e);
        }
        return list;
    }

    public List<Map<String, Object>> getAssignmentsForDate(LocalDate date) {
        List<Map<String, Object>> list = new ArrayList<>();
        String sql = "SELECT a.assignment_id, a.booking_id, a.bay_id, a.technician_id, "
                + "a.start_time, a.estimated_end_time, a.status, "
                + "b.booking_code, v.license_plate, c.full_name AS customer_name, "
                + "sb.bay_name, sb.bay_type, u.full_name AS tech_name "
                + "FROM assignments a "
                + "JOIN bookings b ON b.booking_id = a.booking_id "
                + "JOIN vehicles v ON v.vehicle_id = b.vehicle_id "
                + "JOIN customers c ON c.customer_id = b.customer_id "
                + "JOIN service_bays sb ON sb.bay_id = a.bay_id "
                + "JOIN staff s ON s.staff_id = a.technician_id "
                + "JOIN users u ON u.user_id = s.user_id "
                + "WHERE CAST(a.start_time AS date) = ? AND a.status <> 'REASSIGNED' "
                + "ORDER BY a.start_time ASC, sb.bay_name ASC";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, java.sql.Date.valueOf(date));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("assignmentId", rs.getInt("assignment_id"));
                    row.put("bookingId", rs.getInt("booking_id"));
                    row.put("bookingCode", rs.getString("booking_code"));
                    row.put("licensePlate", rs.getString("license_plate"));
                    row.put("customerName", rs.getString("customer_name"));
                    row.put("bayName", rs.getString("bay_name"));
                    row.put("bayType", rs.getString("bay_type"));
                    row.put("techName", rs.getString("tech_name"));
                    row.put("startTime", rs.getTimestamp("start_time").toLocalDateTime());
                    row.put("estimatedEndTime", rs.getTimestamp("estimated_end_time").toLocalDateTime());
                    row.put("status", rs.getString("status"));
                    list.add(row);
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "[DispatchDAO] getAssignmentsForDate error", e);
        }
        return list;
    }

    public List<Map<String, Object>> getActiveTechnicians() {
        List<Map<String, Object>> list = new ArrayList<>();
        String sql = "SELECT s.staff_id, u.full_name, s.position, s.experience_level, s.status, "
                + "(SELECT STRING_AGG(CAST(names.service_name AS nvarchar(max)), ', ') "
                + "WITHIN GROUP (ORDER BY names.service_name) FROM "
                + "(SELECT DISTINCT ts.staff_id, svc.service_name FROM technician_skills ts "
                + "JOIN services svc ON svc.service_id=ts.service_id) names WHERE names.staff_id=s.staff_id) AS skills "
                + "FROM staff s "
                + "JOIN users u ON u.user_id = s.user_id "
                + "JOIN user_roles ur ON ur.user_id = u.user_id "
                + "JOIN roles r ON r.role_id = ur.role_id "
                + "LEFT JOIN technician_skills ts ON ts.staff_id = s.staff_id "
                + "LEFT JOIN services sv ON sv.service_id = ts.service_id "
                + "WHERE r.role_name = 'TECHNICIAN' AND u.status = 'ACTIVE' AND s.status <> 'OFF_DUTY' "
                + "GROUP BY s.staff_id, u.full_name, s.position, s.experience_level, s.status "
                + "ORDER BY u.full_name";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("staffId", rs.getInt("staff_id"));
                row.put("fullName", rs.getString("full_name"));
                row.put("position", rs.getString("position"));
                row.put("experienceLevel", rs.getString("experience_level"));
                row.put("status", rs.getString("status"));
                row.put("skills", rs.getString("skills"));
                list.add(row);
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "[DispatchDAO] getActiveTechnicians error", e);
        }
        return list;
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
        LocalDateTime bookingTime = null;
        try (PreparedStatement ps = conn.prepareStatement("SELECT booking_time FROM bookings WHERE booking_id = ?")) {
            ps.setInt(1, bookingId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    bookingTime = rs.getTimestamp("booking_time").toLocalDateTime();
                }
            }
        }
        if (bookingTime == null) return List.of();

        List<Integer> serviceIds = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement("SELECT service_id FROM booking_services WHERE booking_id = ?")) {
            ps.setInt(1, bookingId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) serviceIds.add(rs.getInt("service_id"));
            }
        }
        int buffer = 15;
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT setting_value FROM operating_settings WHERE setting_key='BUFFER_MINUTES'");
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) buffer = Integer.parseInt(rs.getString(1));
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
                                        String requiredBayType, List<Integer> stageServiceIds,
                                        int actorUserId) {
        if (bookingId <= 0 || bayId <= 0 || technicianId <= 0
                || startTime == null || endTime == null || !endTime.isAfter(startTime)) {
            return "Thông tin phân công khoang, kỹ thuật viên hoặc khung giờ không hợp lệ.";
        }

        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                String err = assignOrReassignStageInTx(
                        conn, bookingId, existingAssignmentId, bayId, technicianId,
                        startTime, endTime, requiredBayType, stageServiceIds, actorUserId);
                if (err != null) {
                    conn.rollback();
                    return err;
                }
                conn.commit();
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
        if (!ActorDAO.frontDesk(conn, actorUserId)) return "Bạn không có quyền điều phối.";
        if (!JobDAO.rows(conn, "SELECT job_id FROM job_cards WITH (UPDLOCK,HOLDLOCK) "
                + "WHERE booking_id=? AND status IN ('QC_PENDING','QC_PASSED','DONE')", bookingId).isEmpty()) {
            return "Không được đổi điều phối sau khi gửi QC.";
        }
        // Khóa khoang và KTV theo thứ tự ổn định tránh deadlock
        String bayType;
        String bayStatus;
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT bay_type, status FROM service_bays WITH (UPDLOCK, HOLDLOCK) WHERE bay_id = ?")) {
            ps.setInt(1, bayId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return "Khoang dịch vụ không tồn tại.";
                }
                bayType = rs.getString("bay_type");
                bayStatus = rs.getString("status");
            }
        }

        if ("MAINTENANCE".equalsIgnoreCase(bayStatus)) {
            return "Khoang đang ở trạng thái Bảo trì, không thể phân công.";
        }
        if ("OCCUPIED".equalsIgnoreCase(bayStatus)
                && (existingAssignmentId == null || existingAssignmentId <= 0)
                && !startTime.isAfter(LocalDateTime.now())) {
            return "Khoang đang có xe sử dụng (OCCUPIED), không thể phân công vào khung giờ hiện tại.";
        }
        if (requiredBayType != null && !requiredBayType.isBlank()
                && !requiredBayType.equalsIgnoreCase(bayType)) {
            return "Khoang đã chọn (" + bayType + ") không tương thích với công đoạn yêu cầu (" + requiredBayType + ").";
        }

        // Khóa bản ghi kỹ thuật viên và kiểm tra đang làm việc (không OFF_DUTY)
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT s.staff_id, s.status AS staff_status FROM staff s WITH (UPDLOCK, HOLDLOCK) "
                + "JOIN users u ON u.user_id = s.user_id "
                + "JOIN user_roles ur ON ur.user_id = u.user_id "
                + "JOIN roles r ON r.role_id = ur.role_id "
                + "WHERE s.staff_id = ? AND r.role_name = 'TECHNICIAN' AND u.status = 'ACTIVE'")) {
            ps.setInt(1, technicianId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return "Kỹ thuật viên không hợp lệ hoặc tài khoản không hoạt động.";
                }
                if ("OFF_DUTY".equalsIgnoreCase(rs.getString("staff_status"))) {
                    return "Kỹ thuật viên đang ở trạng thái Nghỉ (OFF_DUTY), không thể phân công.";
                }
            }
        }

        // Kiểm tra trạng thái lịch hẹn
        String bookingStatus;
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT status FROM bookings WITH (UPDLOCK, HOLDLOCK) WHERE booking_id = ?")) {
            ps.setInt(1, bookingId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return "Lịch hẹn không tồn tại.";
                }
                bookingStatus = rs.getString("status");
            }
        }
        if (!Set.of("CONFIRMED", "CHECKED_IN", "IN_PROGRESS").contains(bookingStatus)) {
            return "Chỉ được điều phối cho lịch hẹn Đã xác nhận, Đã tiếp nhận hoặc Đang thực hiện.";
        }

        // Nếu là tái phân công (reassign), kiểm tra phân công cũ; nếu phân công mới, chống trùng công đoạn cùng lịch hẹn
        if (existingAssignmentId != null && existingAssignmentId > 0) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT booking_id, status FROM assignments WITH (UPDLOCK, HOLDLOCK) WHERE assignment_id = ?")) {
                ps.setInt(1, existingAssignmentId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next() || rs.getInt("booking_id") != bookingId) {
                        return "Phân công cần chuyển đổi không tồn tại.";
                    }
                    String oldSt = rs.getString("status");
                    if ("COMPLETED".equalsIgnoreCase(oldSt) || "REASSIGNED".equalsIgnoreCase(oldSt)) {
                        return "Không thể chuyển đổi phân công đã hoàn thành hoặc đã thay thế.";
                    }
                }
            }
        } else {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT TOP (1) assignment_id FROM assignments "
                    + "WHERE booking_id = ? AND status IN ('ASSIGNED','IN_PROGRESS') "
                    + "AND start_time < ? AND estimated_end_time > ?")) {
                ps.setInt(1, bookingId);
                ps.setTimestamp(2, Timestamp.valueOf(endTime));
                ps.setTimestamp(3, Timestamp.valueOf(startTime));
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return "Công đoạn trong khung giờ này của lịch hẹn đã có phân công, vui lòng dùng Chuyển đổi.";
                    }
                }
            }
        }

        // Kiểm tra bảo trì khoang trùng khung giờ
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT maintenance_id FROM bay_maintenance_schedules "
                + "WHERE bay_id = ? AND status IN ('SCHEDULED','IN_PROGRESS') "
                + "AND start_time < ? AND end_time > ?")) {
            ps.setInt(1, bayId);
            ps.setTimestamp(2, Timestamp.valueOf(endTime));
            ps.setTimestamp(3, Timestamp.valueOf(startTime));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return "Khoang có lịch bảo trì trùng khung giờ đã chọn.";
                }
            }
        }

        // Kiểm tra trùng lịch khoang
        String bayConflictSql = "SELECT TOP (1) assignment_id FROM assignments "
                + "WHERE bay_id = ? AND status IN ('ASSIGNED','IN_PROGRESS') "
                + "AND start_time < ? AND estimated_end_time > ? "
                + (existingAssignmentId != null && existingAssignmentId > 0 ? "AND assignment_id <> ? " : "");
        try (PreparedStatement ps = conn.prepareStatement(bayConflictSql)) {
            ps.setInt(1, bayId);
            ps.setTimestamp(2, Timestamp.valueOf(endTime));
            ps.setTimestamp(3, Timestamp.valueOf(startTime));
            if (existingAssignmentId != null && existingAssignmentId > 0) ps.setInt(4, existingAssignmentId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return "Khoang đã có lịch phân công khác trùng khung giờ.";
                }
            }
        }

        // Kiểm tra kỹ năng kỹ thuật viên cho các dịch vụ thuộc công đoạn này
        List<Integer> requiredServices = (stageServiceIds != null && !stageServiceIds.isEmpty())
                ? stageServiceIds
                : getBookingServiceIdsForBayType(conn, bookingId, bayType);
        if (!requiredServices.isEmpty()) {
            Set<Integer> techSkills = new HashSet<>();
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT service_id FROM technician_skills WHERE staff_id = ?")) {
                ps.setInt(1, technicianId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) techSkills.add(rs.getInt("service_id"));
                }
            }
            for (int sid : requiredServices) {
                if (!techSkills.contains(sid)) {
                    return "Kỹ thuật viên chưa có kỹ năng cho toàn bộ dịch vụ của công đoạn này.";
                }
            }
        }

        // Kiểm tra ca làm việc của KTV phủ kín khung giờ [startTime, endTime]
        LocalDate workDate = startTime.toLocalDate();
        LocalTime reqStart = startTime.toLocalTime();
        LocalTime reqEnd = endTime.toLocalTime();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT shift_id FROM work_shifts "
                + "WHERE staff_id = ? AND shift_date = ? AND status IN ('SCHEDULED','ATTENDED') "
                + "AND start_time <= ? AND end_time >= ?")) {
            ps.setInt(1, technicianId);
            ps.setDate(2, java.sql.Date.valueOf(workDate));
            ps.setTime(3, java.sql.Time.valueOf(reqStart));
            ps.setTime(4, java.sql.Time.valueOf(reqEnd));
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return "Kỹ thuật viên không có ca làm việc phủ khung giờ "
                            + reqStart.toString().substring(0, 5) + "–" + reqEnd.toString().substring(0, 5)
                            + " ngày " + workDate + ".";
                }
            }
        }

        // Kiểm tra trùng lịch của KTV
        String techConflictSql = "SELECT TOP (1) assignment_id FROM assignments "
                + "WHERE technician_id = ? AND status IN ('ASSIGNED','IN_PROGRESS') "
                + "AND start_time < ? AND estimated_end_time > ? "
                + (existingAssignmentId != null && existingAssignmentId > 0 ? "AND assignment_id <> ? " : "");
        try (PreparedStatement ps = conn.prepareStatement(techConflictSql)) {
            ps.setInt(1, technicianId);
            ps.setTimestamp(2, Timestamp.valueOf(endTime));
            ps.setTimestamp(3, Timestamp.valueOf(startTime));
            if (existingAssignmentId != null && existingAssignmentId > 0) ps.setInt(4, existingAssignmentId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return "Kỹ thuật viên đã bận ở một phân công khác trùng khung giờ.";
                }
            }
        }

        // Nếu chuyển đổi: đánh dấu phân công cũ là REASSIGNED
        if (existingAssignmentId != null && existingAssignmentId > 0) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE assignments SET status = 'REASSIGNED' WHERE assignment_id = ?")) {
                ps.setInt(1, existingAssignmentId);
                ps.executeUpdate();
            }
        }

        // Chèn phân công mới
        int newAssignmentId;
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO assignments (booking_id, bay_id, technician_id, start_time, estimated_end_time, status) "
                + "VALUES (?, ?, ?, ?, ?, 'ASSIGNED')",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, bookingId);
            ps.setInt(2, bayId);
            ps.setInt(3, technicianId);
            ps.setTimestamp(4, Timestamp.valueOf(startTime));
            ps.setTimestamp(5, Timestamp.valueOf(endTime));
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                newAssignmentId = rs.getInt(1);
            }
        }

        // Liên kết hoặc cập nhật job_cards.assignment_id nếu đã check-in
        if (existingAssignmentId != null && existingAssignmentId > 0) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE job_cards SET assignment_id = ? WHERE booking_id = ? AND (assignment_id = ? OR assignment_id IS NULL)")) {
                ps.setInt(1, newAssignmentId);
                ps.setInt(2, bookingId);
                ps.setInt(3, existingAssignmentId);
                ps.executeUpdate();
            }
        } else {
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE job_cards SET assignment_id = ? WHERE booking_id = ? AND assignment_id IS NULL")) {
                ps.setInt(1, newAssignmentId);
                ps.setInt(2, bookingId);
                ps.executeUpdate();
            }
        }

        // Ghi lịch sử điều phối vào booking_history
        String stageVi = "WASHING".equalsIgnoreCase(bayType) ? "Rửa xe"
                : ("DETAILING".equalsIgnoreCase(bayType) ? "Chăm sóc sơn" : "Cầu nâng kỹ thuật");
        String actionLabel = (existingAssignmentId != null && existingAssignmentId > 0)
                ? "Chuyển đổi điều phối khoang #" + bayId + " & KTV #" + technicianId + " (công đoạn " + stageVi + ")"
                : "Điều phối khoang #" + bayId + " & KTV #" + technicianId + " (công đoạn " + stageVi + ")";
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO booking_history (booking_id, previous_status, new_status, changed_by, comment) "
                + "VALUES (?, ?, ?, ?, ?)")) {
            ps.setInt(1, bookingId);
            ps.setString(2, bookingStatus);
            ps.setString(3, bookingStatus);
            if (actorUserId > 0) ps.setInt(4, actorUserId);
            else ps.setNull(4, java.sql.Types.INTEGER);
            ps.setString(5, actionLabel);
            ps.executeUpdate();
        }
        return null;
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

        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                String bookingStatus;
                if (!ActorDAO.frontDesk(conn, actorUserId)) {
                    conn.rollback(); return "Bạn không có quyền điều phối.";
                }
                if (!JobDAO.rows(conn, "SELECT job_id FROM job_cards WITH (UPDLOCK,HOLDLOCK) "
                        + "WHERE booking_id=? AND status IN ('QC_PENDING','QC_PASSED','DONE')", bookingId).isEmpty()) {
                    conn.rollback(); return "Không được điều phối sau khi gửi QC.";
                }
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT status FROM bookings WITH (UPDLOCK, HOLDLOCK) WHERE booking_id = ?")) {
                    ps.setInt(1, bookingId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return "Lịch hẹn không tồn tại.";
                        }
                        bookingStatus = rs.getString("status");
                    }
                }
                if (!Set.of("CONFIRMED", "CHECKED_IN", "IN_PROGRESS").contains(bookingStatus)) {
                    conn.rollback();
                    return "Chỉ được điều phối cho lịch hẹn Đã xác nhận, Đã tiếp nhận hoặc Đang thực hiện.";
                }

                List<BookingDAO.StageWindow> stages = getStagesForBooking(conn, bookingId);
                if (stages.isEmpty()) {
                    conn.rollback();
                    return "Không tìm thấy dịch vụ hợp lệ của lịch hẹn để điều phối.";
                }

                int alreadyAssignedCount = 0;
                for (BookingDAO.StageWindow stage : stages) {
                    boolean hasActiveStage = false;
                    try (PreparedStatement ps = conn.prepareStatement(
                            "SELECT TOP (1) assignment_id FROM assignments WITH (UPDLOCK, HOLDLOCK) "
                            + "WHERE booking_id = ? AND status IN ('ASSIGNED','IN_PROGRESS') "
                            + "AND start_time < ? AND estimated_end_time > ?")) {
                        ps.setInt(1, bookingId);
                        ps.setTimestamp(2, Timestamp.valueOf(stage.end()));
                        ps.setTimestamp(3, Timestamp.valueOf(stage.start()));
                        try (ResultSet rs = ps.executeQuery()) {
                            hasActiveStage = rs.next();
                        }
                    }
                    if (hasActiveStage) {
                        alreadyAssignedCount++;
                        continue;
                    }

                    boolean assigned = false;
                    String lastErr = "Không tìm được cặp khoang và kỹ thuật viên phù hợp cho công đoạn " + stage.bayType() + ".";
                    for (Map<String, Object> bay : bays) {
                        if (!stage.bayType().equalsIgnoreCase(String.valueOf(bay.get("bayType")))) continue;
                        int bayId = ((Number) bay.get("bayId")).intValue();
                        for (Map<String, Object> tech : techs) {
                            int techId = ((Number) tech.get("staffId")).intValue();
                            String err = assignOrReassignStageInTx(
                                    conn, bookingId, null, bayId, techId,
                                    stage.start(), stage.end(),
                                    stage.bayType(), stage.serviceIds(), actorUserId);
                            if (err == null) {
                                assigned = true;
                                break;
                            } else {
                                lastErr = err;
                            }
                        }
                        if (assigned) break;
                    }
                    if (!assigned) {
                        conn.rollback();
                        return "Công đoạn " + stage.bayType() + ": " + lastErr;
                    }
                }

                if (alreadyAssignedCount == stages.size()) {
                    conn.rollback();
                    return "Lịch hẹn đã được điều phối đầy đủ các công đoạn.";
                }

                conn.commit();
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

    private List<Integer> getBookingServiceIdsForBayType(Connection conn, int bookingId, String bayType) throws SQLException {
        List<Integer> ids = new ArrayList<>();
        String sql = "SELECT bs.service_id FROM booking_services bs "
                + "JOIN services s ON s.service_id = bs.service_id "
                + "WHERE bs.booking_id = ? AND UPPER(COALESCE(s.bay_type,'WASHING')) = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, bookingId);
            ps.setString(2, bayType.toUpperCase());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) ids.add(rs.getInt("service_id"));
            }
        }
        return ids;
    }

    public boolean insert(Assignment item) {
        if (item == null) return false;
        String err = assignOrReassignStage(
                item.getBookingId(), null,
                item.getBayId(), item.getTechnicianId(),
                item.getStartTime(), item.getEstimatedEndTime(),
                null, Collections.emptyList(), 0);
        return err == null;
    }
}
