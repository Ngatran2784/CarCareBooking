package com.carcare.dal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Data Access Object: ReportDAO
 * Truy vấn số liệu thống kê vận hành thực tế cho Bảng điều khiển (Dashboard)
 * và Báo cáo quản trị (Doanh thu, Dịch vụ, Khoang bãi, Năng suất KTV, Hài lòng).
 */
public class ReportDAO extends DBContext {

    /**
     * Lấy các chỉ số thống kê vận hành thời gian thực từ cơ sở dữ liệu.
     * Nếu chưa có dữ liệu, các giá trị trả về đúng số thực tế là 0.
     */
    public Map<String, Object> getDashboardStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalBookings", 0);
        stats.put("todayBookings", 0);
        stats.put("inProgressVehicles", 0);
        stats.put("activeJobs", 0);
        stats.put("occupiedBays", 0);
        stats.put("totalBays", 0);

        try (Connection conn = getConnection()) {
            if (conn == null) {
                return stats;
            }
            stats.put("totalBookings", countQuery(conn, "SELECT COUNT(*) FROM bookings"));
            stats.put("todayBookings", countQuery(conn, "SELECT COUNT(*) FROM bookings WHERE CAST(booking_time AS date) = CAST(CURRENT_TIMESTAMP AS date)"));
            stats.put("inProgressVehicles", countQuery(conn, "SELECT COUNT(*) FROM bookings WHERE status = 'IN_PROGRESS'"));
            stats.put("activeJobs", countQuery(conn, "SELECT COUNT(*) FROM job_cards WHERE status IN ('IN_SERVICE', 'INSPECTING')"));
            stats.put("occupiedBays", countQuery(conn, "SELECT COUNT(*) FROM service_bays WHERE status = 'OCCUPIED'"));
            stats.put("totalBays", countQuery(conn, "SELECT COUNT(*) FROM service_bays"));
        } catch (SQLException e) {
            System.err.println("[ReportDAO] Loi truy van thong ke Dashboard: " + e.getMessage());
        }

        return stats;
    }

    /**
     * Lấy danh sách trạng thái hiệu lực các khoang dịch vụ (tính cả lịch bảo trì & phân công đang chạy).
     */
    public List<Map<String, String>> getServiceBaysOverview() {
        List<Map<String, String>> bays = new ArrayList<>();
        String sql = "SELECT sb.bay_id, sb.bay_name, sb.bay_type, "
                + "CASE "
                + "  WHEN sb.status = 'MAINTENANCE' OR EXISTS (SELECT 1 FROM bay_maintenance_schedules m "
                + "       WHERE m.bay_id = sb.bay_id AND m.status IN ('SCHEDULED','IN_PROGRESS') "
                + "       AND m.start_time <= CURRENT_TIMESTAMP AND m.end_time > CURRENT_TIMESTAMP) THEN 'MAINTENANCE' "
                + "  WHEN sb.status = 'OCCUPIED' OR EXISTS (SELECT 1 FROM assignments a "
                + "       WHERE a.bay_id = sb.bay_id AND a.status = 'IN_PROGRESS') THEN 'OCCUPIED' "
                + "  ELSE 'AVAILABLE' END AS effective_status "
                + "FROM service_bays sb ORDER BY sb.bay_id ASC";

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                Map<String, String> bay = new HashMap<>();
                bay.put("bayId", String.valueOf(rs.getInt("bay_id")));
                bay.put("bayName", rs.getString("bay_name"));
                bay.put("bayType", rs.getString("bay_type"));
                bay.put("status", rs.getString("effective_status"));
                bays.add(bay);
            }
        } catch (SQLException e) {
            System.err.println("[ReportDAO] Loi truy van danh sach khoang: " + e.getMessage());
        }
        return bays;
    }

    /**
     * Thống kê riêng cho ADMIN: tài khoản, phân bố vai trò, hoạt động hệ thống & tổng quan.
     */
    public Map<String, Object> getAdminDashboardStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalUsers", 0);
        stats.put("activeUsers", 0);
        stats.put("lockedUsers", 0);
        stats.put("inactiveUsers", 0);
        stats.put("totalServices", 0);
        stats.put("totalBays", 0);
        stats.put("totalBookings", 0);
        stats.put("monthRevenue", BigDecimal.ZERO);
        stats.put("roleDistribution", new ArrayList<Map<String, Object>>());
        stats.put("recentActivities", new ArrayList<Map<String, Object>>());

        try (Connection conn = getConnection()) {
            if (conn == null) return stats;
            stats.put("totalUsers", countQuery(conn, "SELECT COUNT(*) FROM users"));
            stats.put("activeUsers", countQuery(conn, "SELECT COUNT(*) FROM users WHERE status = 'ACTIVE'"));
            stats.put("lockedUsers", countQuery(conn, "SELECT COUNT(*) FROM users WHERE status = 'LOCKED'"));
            stats.put("inactiveUsers", countQuery(conn, "SELECT COUNT(*) FROM users WHERE status = 'INACTIVE'"));
            stats.put("totalServices", countQuery(conn, "SELECT COUNT(*) FROM services WHERE status = 'ACTIVE'"));
            stats.put("totalBays", countQuery(conn, "SELECT COUNT(*) FROM service_bays"));
            stats.put("totalBookings", countQuery(conn, "SELECT COUNT(*) FROM bookings"));

            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT COALESCE(SUM(amount), 0) FROM payments WHERE YEAR(paid_at)=YEAR(CAST(CURRENT_TIMESTAMP AS date)) AND MONTH(paid_at)=MONTH(CAST(CURRENT_TIMESTAMP AS date))");
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) stats.put("monthRevenue", rs.getBigDecimal(1));
            }

            List<Map<String, Object>> roleDist = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT r.role_name, COUNT(u.user_id) AS cnt FROM roles r LEFT JOIN users u ON u.role_id = r.role_id GROUP BY r.role_id, r.role_name ORDER BY r.role_id");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new HashMap<>();
                    m.put("roleName", rs.getString("role_name"));
                    m.put("count", rs.getInt("cnt"));
                    roleDist.add(m);
                }
            }
            stats.put("roleDistribution", roleDist);

            stats.put("auditEventCount", countQuery(conn, "SELECT COUNT(*) FROM audit_logs"));
            List<Map<String, Object>> activities = new ArrayList<>();
            String actSql = "SELECT a.created_at AS event_time, "
                    + "COALESCE(NULLIF(a.target_summary, ''), CONCAT(COALESCE(a.entity_type, a.module_name), CASE WHEN a.entity_id IS NULL THEN '' ELSE CONCAT(' #', a.entity_id) END)) AS target, "
                    + "COALESCE(u.full_name, NULLIF(a.actor_username, ''), 'Khách / Hệ thống') AS actor, "
                    + "CONCAT(a.module_name, N' · ', a.action_name, ' (', a.status, ')') AS detail "
                    + "FROM audit_logs a LEFT JOIN users u ON u.user_id = a.actor_user_id "
                    + "ORDER BY a.created_at DESC, a.audit_id DESC OFFSET 0 ROWS FETCH NEXT 8 ROWS ONLY";
            try (PreparedStatement ps = conn.prepareStatement(actSql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> a = new HashMap<>();
                    a.put("eventTime", rs.getTimestamp("event_time"));
                    a.put("target", rs.getString("target"));
                    a.put("actor", rs.getString("actor"));
                    a.put("detail", rs.getString("detail"));
                    activities.add(a);
                }
            }
            stats.put("recentActivities", activities);
        } catch (SQLException e) {
            System.err.println("[ReportDAO] Loi getAdminDashboardStatistics: " + e.getMessage());
        }
        return stats;
    }

    /**
     * Thống kê riêng cho MANAGER: vận hành xưởng, công suất khoang, nhân sự ca trực, tiến độ công việc & doanh thu.
     */
    public Map<String, Object> getManagerDashboardStatistics(List<Map<String, String>> bays) {
        Map<String, Object> stats = getDashboardStatistics();
        stats.put("availableBays", 0);
        stats.put("maintenanceBays", 0);
        stats.put("staffWorkingToday", 0);
        stats.put("jobsCreated", 0);
        stats.put("jobsInService", 0);
        stats.put("jobsQcPending", 0);
        stats.put("jobsQcPassed", 0);
        stats.put("todayRevenue", BigDecimal.ZERO);
        stats.put("monthRevenue", BigDecimal.ZERO);

        try (Connection conn = getConnection()) {
            if (conn == null) return stats;
            long avail = bays.stream().filter(b -> "AVAILABLE".equals(b.get("status"))).count();
            long occ = bays.stream().filter(b -> "OCCUPIED".equals(b.get("status"))).count();
            long maint = bays.stream().filter(b -> "MAINTENANCE".equals(b.get("status"))).count();
            stats.put("availableBays", (int) avail);
            stats.put("occupiedBays", (int) occ);
            stats.put("maintenanceBays", (int) maint);
            stats.put("totalBays", bays.size());

            stats.put("staffWorkingToday", countQuery(conn,
                    "SELECT COUNT(DISTINCT staff_id) FROM work_shifts WHERE shift_date = CAST(CURRENT_TIMESTAMP AS date) AND status IN ('SCHEDULED','ATTENDED')"));
            stats.put("jobsCreated", countQuery(conn, "SELECT COUNT(*) FROM job_cards WHERE status IN ('CREATED','INSPECTING')"));
            stats.put("jobsInService", countQuery(conn, "SELECT COUNT(*) FROM job_cards WHERE status = 'IN_SERVICE'"));
            stats.put("jobsQcPending", countQuery(conn, "SELECT COUNT(*) FROM job_cards WHERE status = 'QC_PENDING'"));
            stats.put("jobsQcPassed", countQuery(conn, "SELECT COUNT(*) FROM job_cards WHERE status IN ('QC_PASSED','DONE')"));

            try (PreparedStatement ps = conn.prepareStatement("SELECT COALESCE(SUM(amount),0) FROM payments WHERE CAST(paid_at AS date)=CAST(CURRENT_TIMESTAMP AS date)");
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) stats.put("todayRevenue", rs.getBigDecimal(1));
            }
            try (PreparedStatement ps = conn.prepareStatement("SELECT COALESCE(SUM(amount),0) FROM payments WHERE YEAR(paid_at)=YEAR(CAST(CURRENT_TIMESTAMP AS date)) AND MONTH(paid_at)=MONTH(CAST(CURRENT_TIMESTAMP AS date))");
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) stats.put("monthRevenue", rs.getBigDecimal(1));
            }
        } catch (SQLException e) {
            System.err.println("[ReportDAO] Loi getManagerDashboardStatistics: " + e.getMessage());
        }
        return stats;
    }

    /**
     * Thống kê riêng cho RECEPTIONIST: lịch cần xác nhận, khách hàng, chờ check-in, chờ thanh toán & chờ bàn giao.
     */
    public Map<String, Object> getReceptionistDashboardStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("pendingBookings", 0);
        stats.put("totalCustomers", 0);
        stats.put("waitingCheckIn", 0);
        stats.put("unpaidInvoices", 0);
        stats.put("waitingHandover", 0);
        stats.put("actionableBookings", new ArrayList<Map<String, Object>>());

        try (Connection conn = getConnection()) {
            if (conn == null) return stats;
            stats.put("pendingBookings", countQuery(conn, "SELECT COUNT(*) FROM bookings WHERE status = 'PENDING'"));
            stats.put("totalCustomers", countQuery(conn, "SELECT COUNT(*) FROM customers"));
            stats.put("waitingCheckIn", countQuery(conn, "SELECT COUNT(*) FROM bookings WHERE status = 'CONFIRMED'"));
            stats.put("unpaidInvoices", countQuery(conn, "SELECT COUNT(*) FROM invoices WHERE status IN ('UNPAID','PARTIALLY_PAID')"));
            stats.put("waitingHandover", countQuery(conn,
                    "SELECT COUNT(*) FROM invoices i JOIN bookings b ON b.booking_id = i.booking_id WHERE i.status = 'PAID' AND b.status <> 'COMPLETED'"));

            List<Map<String, Object>> rows = new ArrayList<>();
            String sql = "SELECT b.booking_id, b.booking_code, b.booking_time, b.status, c.full_name, v.license_plate "
                    + "FROM bookings b JOIN customers c ON c.customer_id = b.customer_id JOIN vehicles v ON v.vehicle_id = b.vehicle_id "
                    + "WHERE b.status IN ('PENDING','CONFIRMED') ORDER BY b.booking_time ASC OFFSET 0 ROWS FETCH NEXT 6 ROWS ONLY";
            try (PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new HashMap<>();
                    m.put("bookingId", rs.getInt("booking_id"));
                    m.put("bookingCode", rs.getString("booking_code"));
                    m.put("bookingTime", rs.getTimestamp("booking_time"));
                    m.put("status", rs.getString("status"));
                    m.put("customerName", rs.getString("full_name"));
                    m.put("licensePlate", rs.getString("license_plate"));
                    rows.add(m);
                }
            }
            stats.put("actionableBookings", rows);
        } catch (SQLException e) {
            System.err.println("[ReportDAO] Loi getReceptionistDashboardStatistics: " + e.getMessage());
        }
        return stats;
    }

    /**
     * Thống kê riêng cho KHÁCH HÀNG: chỉ đếm dữ liệu của chính tài khoản đang đăng nhập.
     */
    public Map<String, Object> getCustomerStatistics(int userId) {
        Map<String, Object> stats = new HashMap<>();
        stats.put("myTotal", 0);
        stats.put("myUpcoming", 0);
        stats.put("myInProgress", 0);
        stats.put("myCompleted", 0);
        stats.put("myVehicles", 0);
        stats.put("myPendingAdditional", 0);
        stats.put("myUnpaidInvoices", 0);
        stats.put("myMembershipLevel", "STANDARD");
        stats.put("myRecentBookings", new ArrayList<Map<String, Object>>());
        stats.put("featuredServices", new ArrayList<Map<String, Object>>());
        stats.put("myVehicleList", new ArrayList<Map<String, Object>>());
        String bookingCounts = """
                SELECT COUNT(*) AS total,
                       COUNT(CASE WHEN b.status IN ('PENDING','CONFIRMED')
                                  AND b.booking_time >= CURRENT_TIMESTAMP THEN 1 END) AS upcoming,
                       COUNT(CASE WHEN b.status IN ('CHECKED_IN','IN_PROGRESS') THEN 1 END) AS in_progress,
                       COUNT(CASE WHEN b.status = 'COMPLETED' THEN 1 END) AS completed
                FROM bookings b JOIN customers c ON c.customer_id = b.customer_id
                WHERE c.user_id = ?
                """;
        try (Connection conn = getConnection()) {
            if (conn == null) return stats;
            try (PreparedStatement ps = conn.prepareStatement(bookingCounts)) {
                ps.setInt(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        stats.put("myTotal", rs.getInt("total"));
                        stats.put("myUpcoming", rs.getInt("upcoming"));
                        stats.put("myInProgress", rs.getInt("in_progress"));
                        stats.put("myCompleted", rs.getInt("completed"));
                    }
                }
            } catch (SQLException ignored) {
                // Keep the booking counts at zero and load the remaining dashboard data.
            }
            stats.put("myVehicles", countByUser(conn, "SELECT COUNT(*) FROM vehicles v JOIN customers c ON c.customer_id = v.customer_id WHERE c.user_id = ?", userId));
            stats.put("myPendingAdditional", countByUser(conn,
                    "SELECT COUNT(*) FROM additional_service_requests r JOIN job_cards j ON j.job_id = r.job_id "
                    + "JOIN bookings b ON b.booking_id = j.booking_id JOIN customers c ON c.customer_id = b.customer_id "
                    + "WHERE c.user_id = ? AND r.customer_approved = 'PENDING'", userId));
            stats.put("myUnpaidInvoices", countByUser(conn,
                    "SELECT COUNT(*) FROM invoices i JOIN bookings b ON b.booking_id = i.booking_id JOIN customers c ON c.customer_id = b.customer_id "
                    + "WHERE c.user_id = ? AND i.status IN ('UNPAID','PARTIALLY_PAID')", userId));

            List<Map<String, Object>> recent = new ArrayList<>();
            String sql = "SELECT b.booking_id, b.booking_code, b.booking_time, b.status, v.license_plate, j.status AS job_status "
                    + "FROM bookings b JOIN customers c ON c.customer_id = b.customer_id JOIN vehicles v ON v.vehicle_id = b.vehicle_id "
                    + "LEFT JOIN job_cards j ON j.booking_id = b.booking_id "
                    + "WHERE c.user_id = ? ORDER BY b.booking_time DESC OFFSET 0 ROWS FETCH NEXT 5 ROWS ONLY";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Map<String, Object> m = new HashMap<>();
                        m.put("bookingId", rs.getInt("booking_id"));
                        m.put("bookingCode", rs.getString("booking_code"));
                        m.put("bookingTime", rs.getTimestamp("booking_time"));
                        m.put("status", rs.getString("status"));
                        m.put("licensePlate", rs.getString("license_plate"));
                        m.put("jobStatus", rs.getString("job_status"));
                        recent.add(m);
                    }
                }
            }
            stats.put("myRecentBookings", recent);

            try (PreparedStatement ps = conn.prepareStatement("SELECT TOP (1) membership_level FROM customers WHERE user_id = ?")) {
                ps.setInt(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next() && rs.getString("membership_level") != null) {
                        stats.put("myMembershipLevel", rs.getString("membership_level"));
                    }
                }
            }

            List<Map<String, Object>> myVehicles = new ArrayList<>();
            String vehSql = "SELECT v.vehicle_id, v.license_plate, v.brand, v.model, v.year, v.color, v.vehicle_type "
                    + "FROM vehicles v JOIN customers c ON c.customer_id = v.customer_id "
                    + "WHERE c.user_id = ? ORDER BY v.vehicle_id DESC OFFSET 0 ROWS FETCH NEXT 4 ROWS ONLY";
            try (PreparedStatement ps = conn.prepareStatement(vehSql)) {
                ps.setInt(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Map<String, Object> vm = new HashMap<>();
                        vm.put("vehicleId", rs.getInt("vehicle_id"));
                        vm.put("licensePlate", rs.getString("license_plate"));
                        vm.put("brand", rs.getString("brand"));
                        vm.put("model", rs.getString("model"));
                        vm.put("year", rs.getObject("year"));
                        vm.put("color", rs.getString("color"));
                        vm.put("vehicleType", rs.getString("vehicle_type"));
                        myVehicles.add(vm);
                    }
                }
            }
            stats.put("myVehicleList", myVehicles);

            List<Map<String, Object>> featuredServices = new ArrayList<>();
            String srvSql = "SELECT service_id, service_name, description, base_price, estimated_duration_minutes, bay_type "
                    + "FROM services WHERE status = 'ACTIVE' ORDER BY service_id ASC OFFSET 0 ROWS FETCH NEXT 6 ROWS ONLY";
            try (PreparedStatement ps = conn.prepareStatement(srvSql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> sm = new HashMap<>();
                    sm.put("serviceId", rs.getInt("service_id"));
                    sm.put("serviceName", rs.getString("service_name"));
                    sm.put("description", rs.getString("description"));
                    sm.put("basePrice", rs.getBigDecimal("base_price"));
                    sm.put("durationMinutes", rs.getInt("estimated_duration_minutes"));
                    sm.put("bayType", rs.getString("bay_type"));
                    featuredServices.add(sm);
                }
            }
            stats.put("featuredServices", featuredServices);
        } catch (SQLException e) {
            System.err.println("[ReportDAO] Loi thong ke khach hang: " + e.getMessage());
        }
        return stats;
    }

    /**
     * Thống kê riêng cho KỸ THUẬT VIÊN: công việc được giao, ca làm cá nhân, tiến độ & yêu cầu làm lại.
     */
    public Map<String, Object> getTechnicianStatistics(int userId) {
        Map<String, Object> stats = new HashMap<>();
        stats.put("myAssigned", 0);
        stats.put("myInProgress", 0);
        stats.put("myCompletedToday", 0);
        stats.put("myReworkCount", 0);
        stats.put("myJobs", new ArrayList<Map<String, Object>>());
        stats.put("myShifts", new ArrayList<Map<String, Object>>());
        String base = "SELECT COUNT(*) FROM assignments a JOIN staff s ON s.staff_id = a.technician_id WHERE s.user_id = ? ";
        try (Connection conn = getConnection()) {
            if (conn == null) return stats;
            stats.put("myAssigned", countByUser(conn, base + "AND a.status = 'ASSIGNED'", userId));
            stats.put("myInProgress", countByUser(conn, base + "AND a.status = 'IN_PROGRESS'", userId));
            stats.put("myCompletedToday", countByUser(conn, base + "AND a.status = 'COMPLETED' AND CAST(a.actual_end_time AS date) = CAST(CURRENT_TIMESTAMP AS date)", userId));
            stats.put("myReworkCount", countByUser(conn,
                    "SELECT COUNT(DISTINCT j.job_id) FROM job_cards j JOIN assignments a ON a.assignment_id = j.assignment_id "
                    + "JOIN staff s ON s.staff_id = a.technician_id "
                    + "WHERE s.user_id = ? AND j.status = 'IN_SERVICE' "
                    + "AND EXISTS (SELECT 1 FROM quality_checks q WHERE q.job_id = j.job_id AND q.status = 'REWORK_REQUIRED')", userId));

            List<Map<String, Object>> jobs = new ArrayList<>();
            String jobSql = "SELECT j.job_id, j.status AS job_status, b.booking_code, v.license_plate, sb.bay_name, a.start_time "
                    + "FROM job_cards j JOIN bookings b ON b.booking_id = j.booking_id "
                    + "JOIN vehicles v ON v.vehicle_id = b.vehicle_id "
                    + "JOIN assignments a ON a.booking_id = b.booking_id AND a.status IN ('ASSIGNED','IN_PROGRESS') "
                    + "JOIN service_bays sb ON sb.bay_id = a.bay_id "
                    + "JOIN staff s ON s.staff_id = a.technician_id "
                    + "WHERE s.user_id = ? AND j.status <> 'DONE' ORDER BY a.start_time ASC OFFSET 0 ROWS FETCH NEXT 6 ROWS ONLY";
            try (PreparedStatement ps = conn.prepareStatement(jobSql)) {
                ps.setInt(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Map<String, Object> m = new HashMap<>();
                        m.put("jobId", rs.getInt("job_id"));
                        m.put("jobStatus", rs.getString("job_status"));
                        m.put("bookingCode", rs.getString("booking_code"));
                        m.put("licensePlate", rs.getString("license_plate"));
                        m.put("bayName", rs.getString("bay_name"));
                        m.put("startTime", rs.getTimestamp("start_time"));
                        jobs.add(m);
                    }
                }
            }
            stats.put("myJobs", jobs);

            List<Map<String, Object>> shifts = new ArrayList<>();
            String shiftSql = "SELECT ws.shift_date, ws.start_time, ws.end_time, ws.status "
                    + "FROM work_shifts ws JOIN staff s ON s.staff_id = ws.staff_id "
                    + "WHERE s.user_id = ? AND ws.shift_date >= CAST(CURRENT_TIMESTAMP AS date) ORDER BY ws.shift_date ASC, ws.start_time ASC OFFSET 0 ROWS FETCH NEXT 5 ROWS ONLY";
            try (PreparedStatement ps = conn.prepareStatement(shiftSql)) {
                ps.setInt(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Map<String, Object> m = new HashMap<>();
                        m.put("shiftDate", rs.getDate("shift_date"));
                        m.put("startTime", rs.getTime("start_time"));
                        m.put("endTime", rs.getTime("end_time"));
                        m.put("status", rs.getString("status"));
                        shifts.add(m);
                    }
                }
            }
            stats.put("myShifts", shifts);
        } catch (SQLException e) {
            System.err.println("[ReportDAO] Loi thong ke ky thuat vien: " + e.getMessage());
        }
        return stats;
    }

    // =========================================================================
    // CÁC TRUY VẤN BÁO CÁO QUẢN TRỊ DỮ LIỆU THỰC
    // =========================================================================

    /**
     * Tổng quan doanh thu và sản lượng dịch vụ trong khoảng thời gian [fromDate, toDate].
     */
    public Map<String, Object> getRevenueOverview(LocalDate fromDate, LocalDate toDate) {
        Map<String, Object> summary = new HashMap<>();
        summary.put("actualRevenue", BigDecimal.ZERO);
        summary.put("invoicedAmount", BigDecimal.ZERO);
        summary.put("totalInvoices", 0);
        summary.put("paidInvoices", 0);
        summary.put("paymentTransactions", 0);
        summary.put("completedBookings", 0);
        summary.put("totalBookingsInRange", 0);
        summary.put("avgInvoiceValue", BigDecimal.ZERO);

        try (Connection conn = getConnection()) {
            if (conn == null) return summary;

            // 1. Doanh thu thực thu từ bảng payments
            String paySql = "SELECT COALESCE(SUM(p.amount), 0.00) AS total_rev, COUNT(*) AS tx_cnt " +
                            "FROM payments p " +
                            "JOIN invoices i ON i.invoice_id = p.invoice_id " +
                            "WHERE i.status <> 'CANCELLED' AND CAST(p.paid_at AS date) BETWEEN ? AND ?";
            try (PreparedStatement stmt = conn.prepareStatement(paySql)) {
                stmt.setDate(1, Date.valueOf(fromDate));
                stmt.setDate(2, Date.valueOf(toDate));
                try (ResultSet rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        BigDecimal rev = rs.getBigDecimal("total_rev");
                        summary.put("actualRevenue", rev != null ? rev : BigDecimal.ZERO);
                        summary.put("paymentTransactions", rs.getInt("tx_cnt"));
                    }
                }
            }

            // 2. Tổng giá trị hóa đơn lập trong khoảng thời gian
            String invSql = "SELECT COUNT(*) AS total_inv, " +
                            "       SUM(CASE WHEN status = 'PAID' THEN 1 ELSE 0 END) AS paid_inv, " +
                            "       COALESCE(SUM(CASE WHEN status <> 'CANCELLED' THEN total_amount ELSE 0 END), 0.00) AS inv_sum " +
                            "FROM invoices WHERE CAST(created_at AS date) BETWEEN ? AND ?";
            try (PreparedStatement stmt = conn.prepareStatement(invSql)) {
                stmt.setDate(1, Date.valueOf(fromDate));
                stmt.setDate(2, Date.valueOf(toDate));
                try (ResultSet rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        int totalInv = rs.getInt("total_inv");
                        int paidInv = rs.getInt("paid_inv");
                        BigDecimal invSum = rs.getBigDecimal("inv_sum");
                        if (invSum == null) invSum = BigDecimal.ZERO;
                        summary.put("totalInvoices", totalInv);
                        summary.put("paidInvoices", paidInv);
                        summary.put("invoicedAmount", invSum);
                        if (totalInv > 0) {
                            summary.put("avgInvoiceValue", invSum.divide(BigDecimal.valueOf(totalInv), 0, RoundingMode.HALF_UP));
                        }
                    }
                }
            }

            // 3. Lượt xe đặt lịch và hoàn tất trong khoảng thời gian
            String bkSql = "SELECT COUNT(*) AS total_bk, " +
                           "       SUM(CASE WHEN status = 'COMPLETED' THEN 1 ELSE 0 END) AS completed_bk " +
                           "FROM bookings WHERE CAST(booking_time AS date) BETWEEN ? AND ?";
            try (PreparedStatement stmt = conn.prepareStatement(bkSql)) {
                stmt.setDate(1, Date.valueOf(fromDate));
                stmt.setDate(2, Date.valueOf(toDate));
                try (ResultSet rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        summary.put("totalBookingsInRange", rs.getInt("total_bk"));
                        summary.put("completedBookings", rs.getInt("completed_bk"));
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("[ReportDAO] Loi getRevenueOverview: " + e.getMessage());
        }
        return summary;
    }

    /**
     * Doanh thu thực thu theo từng ngày trong khoảng [fromDate, toDate] để vẽ biểu đồ đường/cột.
     */
    public List<Map<String, Object>> getRevenueByDate(LocalDate fromDate, LocalDate toDate) {
        List<Map<String, Object>> list = new ArrayList<>();
        String sql =
                "SELECT CAST(p.paid_at AS date) AS pay_date, COALESCE(SUM(p.amount), 0.00) AS daily_revenue, COUNT(*) AS tx_count " +
                "FROM payments p " +
                "JOIN invoices i ON i.invoice_id = p.invoice_id " +
                "WHERE i.status <> 'CANCELLED' AND CAST(p.paid_at AS date) BETWEEN ? AND ? " +
                "GROUP BY CAST(p.paid_at AS date) " +
                "ORDER BY pay_date ASC";

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setDate(1, Date.valueOf(fromDate));
            stmt.setDate(2, Date.valueOf(toDate));
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new HashMap<>();
                    Date d = rs.getDate("pay_date");
                    row.put("date", d != null ? d.toLocalDate() : null);
                    row.put("dateLabel", d != null ? d.toLocalDate().toString() : "");
                    row.put("revenue", rs.getBigDecimal("daily_revenue"));
                    row.put("txCount", rs.getInt("tx_count"));
                    list.add(row);
                }
            }
        } catch (SQLException e) {
            System.err.println("[ReportDAO] Loi getRevenueByDate: " + e.getMessage());
        }
        return list;
    }

    /**
     * Phân bổ doanh thu theo phương thức thanh toán (Tiền mặt, Chuyển khoản, Thẻ, Ví).
     */
    public List<Map<String, Object>> getRevenueByPaymentMethod(LocalDate fromDate, LocalDate toDate) {
        List<Map<String, Object>> list = new ArrayList<>();
        String sql =
                "SELECT p.payment_method, COALESCE(SUM(p.amount), 0.00) AS total_amount, COUNT(*) AS tx_count " +
                "FROM payments p " +
                "JOIN invoices i ON i.invoice_id = p.invoice_id " +
                "WHERE i.status <> 'CANCELLED' AND CAST(p.paid_at AS date) BETWEEN ? AND ? " +
                "GROUP BY p.payment_method " +
                "ORDER BY total_amount DESC";

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setDate(1, Date.valueOf(fromDate));
            stmt.setDate(2, Date.valueOf(toDate));
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new HashMap<>();
                    row.put("method", rs.getString("payment_method"));
                    row.put("totalAmount", rs.getBigDecimal("total_amount"));
                    row.put("txCount", rs.getInt("tx_count"));
                    list.add(row);
                }
            }
        } catch (SQLException e) {
            System.err.println("[ReportDAO] Loi getRevenueByPaymentMethod: " + e.getMessage());
        }
        return list;
    }

    /**
     * Thống kê số lượt dịch vụ và cơ cấu doanh thu theo hạng mục từ invoice_items (không tính hóa đơn CANCELLED).
     */
    public List<Map<String, Object>> getServiceBreakdown(LocalDate fromDate, LocalDate toDate) {
        List<Map<String, Object>> list = new ArrayList<>();
        String sql =
                "SELECT ii.item_name, ii.item_type, SUM(ii.quantity) AS usage_count, " +
                "       COALESCE(SUM(ii.total_price), 0.00) AS total_revenue " +
                "FROM invoice_items ii " +
                "JOIN invoices i ON i.invoice_id = ii.invoice_id " +
                "WHERE i.status <> 'CANCELLED' AND CAST(i.created_at AS date) BETWEEN ? AND ? " +
                "GROUP BY ii.item_name, ii.item_type " +
                "ORDER BY total_revenue DESC, usage_count DESC";

        BigDecimal grandTotal = BigDecimal.ZERO;
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setDate(1, Date.valueOf(fromDate));
            stmt.setDate(2, Date.valueOf(toDate));
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new HashMap<>();
                    BigDecimal rev = rs.getBigDecimal("total_revenue");
                    if (rev == null) rev = BigDecimal.ZERO;
                    grandTotal = grandTotal.add(rev);
                    row.put("itemName", rs.getString("item_name"));
                    row.put("itemType", rs.getString("item_type"));
                    row.put("usageCount", rs.getInt("usage_count"));
                    row.put("totalRevenue", rev);
                    list.add(row);
                }
            }
        } catch (SQLException e) {
            System.err.println("[ReportDAO] Loi getServiceBreakdown: " + e.getMessage());
        }

        for (Map<String, Object> row : list) {
            BigDecimal rev = (BigDecimal) row.get("totalRevenue");
            double pct = 0.0;
            if (grandTotal.compareTo(BigDecimal.ZERO) > 0) {
                pct = rev.multiply(BigDecimal.valueOf(100))
                         .divide(grandTotal, 1, RoundingMode.HALF_UP)
                         .doubleValue();
            }
            row.put("percentage", pct);
        }
        return list;
    }

    /**
     * Thống kê công suất sử dụng khoang dịch vụ (service_bays + assignments) trong khoảng [fromDate, toDate].
     * Giả định 11 giờ vận hành chuẩn/ngày (07:30 - 18:30 = 660 phút/ngày/khoang).
     */
    public List<Map<String, Object>> getBayUtilization(LocalDate fromDate, LocalDate toDate) {
        List<Map<String, Object>> list = new ArrayList<>();
        long days = Math.max(1, ChronoUnit.DAYS.between(fromDate, toDate) + 1);
        double dailyMinutes = resolveDailyOperatingMinutes();
        double capacityMinutes = days * dailyMinutes;

        String sql =
                "SELECT sb.bay_id, sb.bay_name, sb.bay_type, sb.status, " +
                "       COUNT(a.assignment_id) AS assignment_count, " +
                "       SUM(CASE WHEN a.status = 'COMPLETED' THEN 1 ELSE 0 END) AS completed_count, " +
                "       COALESCE(SUM(CASE WHEN a.assignment_id IS NOT NULL " +
                "            THEN GREATEST(15, DATEDIFF_BIG(second, a.start_time, COALESCE(a.actual_end_time, a.estimated_end_time)) / 60) " +
                "            ELSE 0 END), 0) AS total_minutes " +
                "FROM service_bays sb " +
                "LEFT JOIN assignments a ON a.bay_id = sb.bay_id " +
                "     AND a.status <> 'REASSIGNED' " +
                "     AND CAST(a.start_time AS date) BETWEEN ? AND ? " +
                "GROUP BY sb.bay_id, sb.bay_name, sb.bay_type, sb.status " +
                "ORDER BY sb.bay_id ASC";

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setDate(1, Date.valueOf(fromDate));
            stmt.setDate(2, Date.valueOf(toDate));
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new HashMap<>();
                    int totalMinutes = rs.getInt("total_minutes");
                    double pct = Math.min(100.0, Math.round((totalMinutes * 1000.0) / capacityMinutes) / 10.0);
                    row.put("bayId", rs.getInt("bay_id"));
                    row.put("bayName", rs.getString("bay_name"));
                    row.put("bayType", rs.getString("bay_type"));
                    row.put("status", rs.getString("status"));
                    row.put("assignmentCount", rs.getInt("assignment_count"));
                    row.put("completedCount", rs.getInt("completed_count"));
                    row.put("totalMinutes", totalMinutes);
                    row.put("totalHours", Math.round((totalMinutes / 60.0) * 10.0) / 10.0);
                    row.put("utilizationPct", pct);
                    list.add(row);
                }
            }
        } catch (SQLException e) {
            System.err.println("[ReportDAO] Loi getBayUtilization: " + e.getMessage());
        }
        return list;
    }

    /**
     * Thống kê năng suất kỹ thuật viên (staff + users + assignments) trong khoảng [fromDate, toDate].
     */
    public List<Map<String, Object>> getTechnicianProductivity(LocalDate fromDate, LocalDate toDate) {
        List<Map<String, Object>> list = new ArrayList<>();
        String sql =
                "SELECT s.staff_id, u.full_name, s.position, s.status AS staff_status, " +
                "       COUNT(a.assignment_id) AS assigned_count, " +
                "       SUM(CASE WHEN a.status = 'COMPLETED' THEN 1 ELSE 0 END) AS completed_count, " +
                "       SUM(CASE WHEN a.status = 'IN_PROGRESS' THEN 1 ELSE 0 END) AS in_progress_count, " +
                "       COALESCE(ROUND(AVG(CASE WHEN a.status = 'COMPLETED' AND a.actual_end_time IS NOT NULL " +
                "            THEN CAST(GREATEST(1, DATEDIFF_BIG(second, a.start_time, a.actual_end_time) / 60) AS decimal(18,2)) END), 0), 0) AS avg_minutes " +
                "FROM staff s " +
                "JOIN users u ON u.user_id = s.user_id " +
                "LEFT JOIN assignments a ON a.technician_id = s.staff_id " +
                "     AND a.status <> 'REASSIGNED' " +
                "     AND CAST(a.start_time AS date) BETWEEN ? AND ? " +
                "GROUP BY s.staff_id, u.full_name, s.position, s.status " +
                "ORDER BY completed_count DESC, assigned_count DESC, s.staff_id ASC";

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setDate(1, Date.valueOf(fromDate));
            stmt.setDate(2, Date.valueOf(toDate));
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new HashMap<>();
                    int assigned = rs.getInt("assigned_count");
                    int completed = rs.getInt("completed_count");
                    double rate = assigned > 0 ? Math.round((completed * 1000.0) / assigned) / 10.0 : 0.0;
                    row.put("staffId", rs.getInt("staff_id"));
                    row.put("fullName", rs.getString("full_name"));
                    row.put("position", rs.getString("position"));
                    row.put("staffStatus", rs.getString("staff_status"));
                    row.put("assignedCount", assigned);
                    row.put("completedCount", completed);
                    row.put("inProgressCount", rs.getInt("in_progress_count"));
                    row.put("completionRate", rate);
                    row.put("avgMinutes", rs.getInt("avg_minutes"));
                    list.add(row);
                }
            }
        } catch (SQLException e) {
            System.err.println("[ReportDAO] Loi getTechnicianProductivity: " + e.getMessage());
        }
        return list;
    }

    /**
     * Mức độ hài lòng khách hàng từ bảng reviews trong khoảng [fromDate, toDate].
     */
    public Map<String, Object> getSatisfactionSummary(LocalDate fromDate, LocalDate toDate) {
        Map<String, Object> summary = new HashMap<>();
        summary.put("totalReviews", 0);
        summary.put("averageRating", 0.0);
        for (int i = 1; i <= 5; i++) {
            summary.put("star" + i, 0);
        }

        String sql = "SELECT rating, COUNT(*) AS cnt FROM reviews WHERE CAST(created_at AS date) BETWEEN ? AND ? GROUP BY rating";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setDate(1, Date.valueOf(fromDate));
            stmt.setDate(2, Date.valueOf(toDate));
            try (ResultSet rs = stmt.executeQuery()) {
                int total = 0;
                int sum = 0;
                while (rs.next()) {
                    int r = rs.getInt("rating");
                    int c = rs.getInt("cnt");
                    if (r >= 1 && r <= 5) {
                        summary.put("star" + r, c);
                    }
                    total += c;
                    sum += r * c;
                }
                summary.put("totalReviews", total);
                summary.put("averageRating", total > 0 ? Math.round((sum * 10.0) / total) / 10.0 : 0.0);
            }
        } catch (SQLException e) {
            System.err.println("[ReportDAO] Loi getSatisfactionSummary: " + e.getMessage());
        }
        return summary;
    }

    private int countByUser(Connection conn, String sql, int userId) {
        return countInt(conn, sql, userId);
    }

    private int countQuery(Connection conn, String sql) {
        return countInt(conn, sql);
    }

    /** Thực thi câu lệnh SELECT COUNT(*) có tham số tùy chọn, trả về 0 nếu bảng rỗng. */
    private int countInt(Connection conn, String sql, Object... params) {
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                stmt.setObject(i + 1, params[i]);
            }
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) return rs.getInt(1);
            }
        } catch (SQLException ignored) {
            // Bảng chưa tồn tại hoặc chưa có dữ liệu
        }
        return 0;
    }

    private double resolveDailyOperatingMinutes() {
        String openStr = null, closeStr = null;
        String sql = "SELECT setting_key, setting_value FROM operating_settings WHERE setting_key IN ('OPENING_TIME','CLOSING_TIME')";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                if ("OPENING_TIME".equals(rs.getString(1))) openStr = rs.getString(2);
                else if ("CLOSING_TIME".equals(rs.getString(1))) closeStr = rs.getString(2);
            }
            if (openStr != null && closeStr != null) {
                java.time.LocalTime open = java.time.LocalTime.parse(openStr.trim());
                java.time.LocalTime close = java.time.LocalTime.parse(closeStr.trim());
                long mins = java.time.Duration.between(open, close).toMinutes();
                if (mins > 0) return (double) mins;
            }
        } catch (Exception ignored) {}
        return 660.0;
    }
}
