package model.dao;

import common.DBContext;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.Date;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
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
        Map<String, Object> stats = defaults("totalBookings", "todayBookings", "inProgressVehicles", "activeJobs", "occupiedBays", "totalBays");
        try (Connection conn = getConnection()) {
            stats.put("totalBookings", countInt(conn, "SELECT COUNT(*) FROM bookings"));
            stats.put("todayBookings", countInt(conn, "SELECT COUNT(*) FROM bookings WHERE CAST(booking_time AS date) = CAST(CURRENT_TIMESTAMP AS date)"));
            stats.put("inProgressVehicles", countInt(conn, "SELECT COUNT(*) FROM bookings WHERE status = 'IN_PROGRESS'"));
            stats.put("activeJobs", countInt(conn, "SELECT COUNT(*) FROM job_cards WHERE status IN ('IN_SERVICE', 'INSPECTING')"));
            stats.put("occupiedBays", countInt(conn, "SELECT COUNT(*) FROM service_bays WHERE status = 'OCCUPIED'"));
            stats.put("totalBays", countInt(conn, "SELECT COUNT(*) FROM service_bays"));
        } catch (SQLException e) {
            System.err.println("[ReportDAO] Loi truy van thong ke Dashboard: " + e.getMessage());
        }
        return stats;
    }

    /**
     * Lấy danh sách trạng thái hiệu lực các khoang dịch vụ (tính cả lịch bảo trì & phân công đang chạy).
     */
    public List<Map<String, String>> getServiceBaysOverview() {
        String sql = "SELECT sb.bay_id, sb.bay_name, sb.bay_type, "
                + "CASE "
                + "  WHEN sb.status = 'MAINTENANCE' OR EXISTS (SELECT 1 FROM bay_maintenance_schedules m "
                + "       WHERE m.bay_id = sb.bay_id AND m.status IN ('SCHEDULED','IN_PROGRESS') "
                + "       AND m.start_time <= CURRENT_TIMESTAMP AND m.end_time > CURRENT_TIMESTAMP) THEN 'MAINTENANCE' "
                + "  WHEN sb.status = 'OCCUPIED' OR EXISTS (SELECT 1 FROM assignments a "
                + "       WHERE a.bay_id = sb.bay_id AND a.status = 'IN_PROGRESS') THEN 'OCCUPIED' "
                + "  ELSE 'AVAILABLE' END AS effective_status "
                + "FROM service_bays sb ORDER BY sb.bay_id ASC";
        return select(sql, rs -> {
            Map<String, String> bay = new HashMap<>();
            bay.put("bayId", String.valueOf(rs.getInt("bay_id")));
            bay.put("bayName", rs.getString("bay_name"));
            bay.put("bayType", rs.getString("bay_type"));
            bay.put("status", rs.getString("effective_status"));
            return bay;
        });
    }

    /**
     * Thống kê riêng cho ADMIN: tài khoản, phân bố vai trò, hoạt động hệ thống & tổng quan.
     */
    public Map<String, Object> getAdminDashboardStatistics() {
        Map<String, Object> stats = defaults("totalUsers", "activeUsers", "lockedUsers", "inactiveUsers", "totalServices", "totalBays", "totalBookings");
        stats.put("monthRevenue", BigDecimal.ZERO);
        stats.put("roleDistribution", new ArrayList<Map<String, Object>>());
        stats.put("recentActivities", new ArrayList<Map<String, Object>>());
        try (Connection conn = getConnection()) {
            stats.put("totalUsers", countInt(conn, "SELECT COUNT(*) FROM users"));
            stats.put("activeUsers", countInt(conn, "SELECT COUNT(*) FROM users WHERE status = 'ACTIVE'"));
            stats.put("lockedUsers", countInt(conn, "SELECT COUNT(*) FROM users WHERE status = 'LOCKED'"));
            stats.put("inactiveUsers", countInt(conn, "SELECT COUNT(*) FROM users WHERE status = 'INACTIVE'"));
            stats.put("totalServices", countInt(conn, "SELECT COUNT(*) FROM services WHERE status = 'ACTIVE'"));
            stats.put("totalBays", countInt(conn, "SELECT COUNT(*) FROM service_bays"));
            stats.put("totalBookings", countInt(conn, "SELECT COUNT(*) FROM bookings"));
            stats.put("monthRevenue", sum(conn, MONTH_REVENUE));
            stats.put("roleDistribution", select(conn, "SELECT r.role_name, COUNT(u.user_id) AS cnt FROM roles r "
                    + "LEFT JOIN users u ON u.role_id = r.role_id GROUP BY r.role_id, r.role_name ORDER BY r.role_id",
                    rs -> map("roleName", rs.getString("role_name"), "count", rs.getInt("cnt"))));
            stats.put("auditEventCount", countInt(conn, "SELECT COUNT(*) FROM audit_logs"));
            String actSql = "SELECT a.created_at AS event_time, "
                    + "COALESCE(NULLIF(a.target_summary, ''), CONCAT(COALESCE(a.entity_type, a.module_name), CASE WHEN a.entity_id IS NULL THEN '' ELSE CONCAT(' #', a.entity_id) END)) AS target, "
                    + "COALESCE(u.full_name, NULLIF(a.actor_username, ''), 'Khách / Hệ thống') AS actor, "
                    + "CONCAT(a.module_name, N' · ', a.action_name, ' (', a.status, ')') AS detail "
                    + "FROM audit_logs a LEFT JOIN users u ON u.user_id = a.actor_user_id "
                    + "ORDER BY a.created_at DESC, a.audit_id DESC OFFSET 0 ROWS FETCH NEXT 8 ROWS ONLY";
            stats.put("recentActivities", select(conn, actSql, rs -> map("eventTime", rs.getTimestamp("event_time"),
                    "target", rs.getString("target"), "actor", rs.getString("actor"), "detail", rs.getString("detail"))));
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
        stats.putAll(defaults("staffWorkingToday", "jobsCreated", "jobsInService", "jobsQcPending", "jobsQcPassed"));
        stats.put("todayRevenue", BigDecimal.ZERO);
        stats.put("monthRevenue", BigDecimal.ZERO);
        // Đếm khoang theo trạng thái hiệu lực (đã tính lịch bảo trì và phân công đang chạy)
        for (String status : List.of("AVAILABLE", "OCCUPIED", "MAINTENANCE")) {
            long count = bays.stream().filter(bay -> status.equals(bay.get("status"))).count();
            stats.put(status.toLowerCase() + "Bays", (int) count);
        }
        stats.put("totalBays", bays.size());
        try (Connection conn = getConnection()) {
            stats.put("staffWorkingToday", countInt(conn, "SELECT COUNT(DISTINCT staff_id) FROM work_shifts "
                    + "WHERE shift_date = CAST(CURRENT_TIMESTAMP AS date) AND status IN ('SCHEDULED','ATTENDED')"));
            stats.put("jobsCreated", countInt(conn, "SELECT COUNT(*) FROM job_cards WHERE status IN ('CREATED','INSPECTING')"));
            stats.put("jobsInService", countInt(conn, "SELECT COUNT(*) FROM job_cards WHERE status = 'IN_SERVICE'"));
            stats.put("jobsQcPending", countInt(conn, "SELECT COUNT(*) FROM job_cards WHERE status = 'QC_PENDING'"));
            stats.put("jobsQcPassed", countInt(conn, "SELECT COUNT(*) FROM job_cards WHERE status IN ('QC_PASSED','DONE')"));
            stats.put("todayRevenue", sum(conn, "SELECT COALESCE(SUM(amount),0) FROM payments "
                    + "WHERE CAST(paid_at AS date)=CAST(CURRENT_TIMESTAMP AS date)"));
            stats.put("monthRevenue", sum(conn, MONTH_REVENUE));
        } catch (SQLException e) {
            System.err.println("[ReportDAO] Loi getManagerDashboardStatistics: " + e.getMessage());
        }
        return stats;
    }

    /**
     * Thống kê riêng cho RECEPTIONIST: lịch cần xác nhận, khách hàng, chờ check-in, chờ thanh toán & chờ bàn giao.
     */
    public Map<String, Object> getReceptionistDashboardStatistics() {
        Map<String, Object> stats = defaults("pendingBookings", "totalCustomers", "waitingCheckIn", "unpaidInvoices", "waitingHandover");
        stats.put("actionableBookings", new ArrayList<Map<String, Object>>());
        try (Connection conn = getConnection()) {
            stats.put("pendingBookings", countInt(conn, "SELECT COUNT(*) FROM bookings WHERE status = 'PENDING'"));
            stats.put("totalCustomers", countInt(conn, "SELECT COUNT(*) FROM customers"));
            stats.put("waitingCheckIn", countInt(conn, "SELECT COUNT(*) FROM bookings WHERE status = 'CONFIRMED'"));
            stats.put("unpaidInvoices", countInt(conn, "SELECT COUNT(*) FROM invoices WHERE status IN ('UNPAID','PARTIALLY_PAID')"));
            stats.put("waitingHandover", countInt(conn, "SELECT COUNT(*) FROM invoices i JOIN bookings b ON b.booking_id = i.booking_id "
                    + "WHERE i.status = 'PAID' AND b.status <> 'COMPLETED'"));
            String sql = "SELECT b.booking_id, b.booking_code, b.booking_time, b.status, c.full_name, v.license_plate "
                    + "FROM bookings b JOIN customers c ON c.customer_id = b.customer_id JOIN vehicles v ON v.vehicle_id = b.vehicle_id "
                    + "WHERE b.status IN ('PENDING','CONFIRMED') ORDER BY b.booking_time ASC OFFSET 0 ROWS FETCH NEXT 6 ROWS ONLY";
            stats.put("actionableBookings", select(conn, sql, rs -> map("bookingId", rs.getInt("booking_id"),
                    "bookingCode", rs.getString("booking_code"), "bookingTime", rs.getTimestamp("booking_time"),
                    "status", rs.getString("status"), "customerName", rs.getString("full_name"),
                    "licensePlate", rs.getString("license_plate"))));
        } catch (SQLException e) {
            System.err.println("[ReportDAO] Loi getReceptionistDashboardStatistics: " + e.getMessage());
        }
        return stats;
    }

    /**
     * Thống kê riêng cho KHÁCH HÀNG: chỉ đếm dữ liệu của chính tài khoản đang đăng nhập.
     */
    public Map<String, Object> getCustomerStatistics(int userId) {
        Map<String, Object> stats = defaults("myTotal", "myUpcoming", "myInProgress", "myCompleted", "myVehicles",
                "myPendingAdditional", "myUnpaidInvoices");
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
            try {
                stats.putAll(selectOne(conn, Map.of(), bookingCounts, rs -> map("myTotal", rs.getInt("total"),
                        "myUpcoming", rs.getInt("upcoming"), "myInProgress", rs.getInt("in_progress"),
                        "myCompleted", rs.getInt("completed")), userId));
            } catch (SQLException ignored) {
                // Giữ số đếm bằng 0 và vẫn tải phần còn lại của dashboard
            }
            stats.put("myVehicles", countInt(conn, "SELECT COUNT(*) FROM vehicles v JOIN customers c ON c.customer_id = v.customer_id WHERE c.user_id = ?", userId));
            stats.put("myPendingAdditional", countInt(conn,
                    "SELECT COUNT(*) FROM additional_service_requests r JOIN job_cards j ON j.job_id = r.job_id "
                    + "JOIN bookings b ON b.booking_id = j.booking_id JOIN customers c ON c.customer_id = b.customer_id "
                    + "WHERE c.user_id = ? AND r.customer_approved = 'PENDING'", userId));
            stats.put("myUnpaidInvoices", countInt(conn,
                    "SELECT COUNT(*) FROM invoices i JOIN bookings b ON b.booking_id = i.booking_id JOIN customers c ON c.customer_id = b.customer_id "
                    + "WHERE c.user_id = ? AND i.status IN ('UNPAID','PARTIALLY_PAID')", userId));

            String sql = "SELECT b.booking_id, b.booking_code, b.booking_time, b.status, v.license_plate, j.status AS job_status "
                    + "FROM bookings b JOIN customers c ON c.customer_id = b.customer_id JOIN vehicles v ON v.vehicle_id = b.vehicle_id "
                    + "LEFT JOIN job_cards j ON j.booking_id = b.booking_id "
                    + "WHERE c.user_id = ? ORDER BY b.booking_time DESC OFFSET 0 ROWS FETCH NEXT 5 ROWS ONLY";
            stats.put("myRecentBookings", select(conn, sql, rs -> map("bookingId", rs.getInt("booking_id"),
                    "bookingCode", rs.getString("booking_code"), "bookingTime", rs.getTimestamp("booking_time"),
                    "status", rs.getString("status"), "licensePlate", rs.getString("license_plate"),
                    "jobStatus", rs.getString("job_status")), userId));

            String level = selectOne(conn, null, "SELECT TOP (1) membership_level FROM customers WHERE user_id = ?",
                    rs -> rs.getString(1), userId);
            if (level != null) stats.put("myMembershipLevel", level);

            String vehSql = "SELECT v.vehicle_id, v.license_plate, v.brand, v.model, v.year, v.color, v.vehicle_type "
                    + "FROM vehicles v JOIN customers c ON c.customer_id = v.customer_id "
                    + "WHERE c.user_id = ? ORDER BY v.vehicle_id DESC OFFSET 0 ROWS FETCH NEXT 4 ROWS ONLY";
            stats.put("myVehicleList", select(conn, vehSql, rs -> map("vehicleId", rs.getInt("vehicle_id"),
                    "licensePlate", rs.getString("license_plate"), "brand", rs.getString("brand"), "model", rs.getString("model"),
                    "year", rs.getObject("year"), "color", rs.getString("color"), "vehicleType", rs.getString("vehicle_type")), userId));

            String srvSql = "SELECT service_id, service_name, description, base_price, estimated_duration_minutes, bay_type "
                    + "FROM services WHERE status = 'ACTIVE' ORDER BY service_id ASC OFFSET 0 ROWS FETCH NEXT 6 ROWS ONLY";
            stats.put("featuredServices", select(conn, srvSql, rs -> map("serviceId", rs.getInt("service_id"),
                    "serviceName", rs.getString("service_name"), "description", rs.getString("description"),
                    "basePrice", rs.getBigDecimal("base_price"), "durationMinutes", rs.getInt("estimated_duration_minutes"),
                    "bayType", rs.getString("bay_type"))));
        } catch (SQLException e) {
            System.err.println("[ReportDAO] Loi thong ke khach hang: " + e.getMessage());
        }
        return stats;
    }

    /**
     * Thống kê riêng cho KỸ THUẬT VIÊN: công việc được giao, ca làm cá nhân, tiến độ & yêu cầu làm lại.
     */
    public Map<String, Object> getTechnicianStatistics(int userId) {
        Map<String, Object> stats = defaults("myAssigned", "myInProgress", "myCompletedToday", "myReworkCount");
        stats.put("myJobs", new ArrayList<Map<String, Object>>());
        stats.put("myShifts", new ArrayList<Map<String, Object>>());
        String base = "SELECT COUNT(*) FROM assignments a JOIN staff s ON s.staff_id = a.technician_id WHERE s.user_id = ? ";
        try (Connection conn = getConnection()) {
            stats.put("myAssigned", countInt(conn, base + "AND a.status = 'ASSIGNED'", userId));
            stats.put("myInProgress", countInt(conn, base + "AND a.status = 'IN_PROGRESS'", userId));
            stats.put("myCompletedToday", countInt(conn, base + "AND a.status = 'COMPLETED' AND CAST(a.actual_end_time AS date) = CAST(CURRENT_TIMESTAMP AS date)", userId));
            stats.put("myReworkCount", countInt(conn,
                    "SELECT COUNT(DISTINCT j.job_id) FROM job_cards j JOIN assignments a ON a.assignment_id = j.assignment_id "
                    + "JOIN staff s ON s.staff_id = a.technician_id "
                    + "WHERE s.user_id = ? AND j.status = 'IN_SERVICE' "
                    + "AND EXISTS (SELECT 1 FROM quality_checks q WHERE q.job_id = j.job_id AND q.status = 'REWORK_REQUIRED')", userId));

            String jobSql = "SELECT j.job_id, j.status AS job_status, b.booking_code, v.license_plate, sb.bay_name, a.start_time "
                    + "FROM job_cards j JOIN bookings b ON b.booking_id = j.booking_id "
                    + "JOIN vehicles v ON v.vehicle_id = b.vehicle_id "
                    + "JOIN assignments a ON a.booking_id = b.booking_id AND a.status IN ('ASSIGNED','IN_PROGRESS') "
                    + "JOIN service_bays sb ON sb.bay_id = a.bay_id "
                    + "JOIN staff s ON s.staff_id = a.technician_id "
                    + "WHERE s.user_id = ? AND j.status <> 'DONE' ORDER BY a.start_time ASC OFFSET 0 ROWS FETCH NEXT 6 ROWS ONLY";
            stats.put("myJobs", select(conn, jobSql, rs -> map("jobId", rs.getInt("job_id"), "jobStatus", rs.getString("job_status"),
                    "bookingCode", rs.getString("booking_code"), "licensePlate", rs.getString("license_plate"),
                    "bayName", rs.getString("bay_name"), "startTime", rs.getTimestamp("start_time")), userId));

            String shiftSql = "SELECT ws.shift_date, ws.start_time, ws.end_time, ws.status "
                    + "FROM work_shifts ws JOIN staff s ON s.staff_id = ws.staff_id "
                    + "WHERE s.user_id = ? AND ws.shift_date >= CAST(CURRENT_TIMESTAMP AS date) ORDER BY ws.shift_date ASC, ws.start_time ASC OFFSET 0 ROWS FETCH NEXT 5 ROWS ONLY";
            stats.put("myShifts", select(conn, shiftSql, rs -> map("shiftDate", rs.getDate("shift_date"),
                    "startTime", rs.getTime("start_time"), "endTime", rs.getTime("end_time"), "status", rs.getString("status")), userId));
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
        Map<String, Object> summary = defaults("totalInvoices", "paidInvoices", "paymentTransactions", "completedBookings", "totalBookingsInRange");
        summary.put("actualRevenue", BigDecimal.ZERO);
        summary.put("invoicedAmount", BigDecimal.ZERO);
        summary.put("avgInvoiceValue", BigDecimal.ZERO);
        Date from = Date.valueOf(fromDate), to = Date.valueOf(toDate);
        try (Connection conn = getConnection()) {
            // 1. Doanh thu thực thu từ bảng payments
            summary.putAll(selectOne(conn, Map.of(), "SELECT COALESCE(SUM(p.amount), 0.00) AS total_rev, COUNT(*) AS tx_cnt "
                    + "FROM payments p JOIN invoices i ON i.invoice_id = p.invoice_id "
                    + "WHERE i.status <> 'CANCELLED' AND CAST(p.paid_at AS date) BETWEEN ? AND ?",
                    rs -> map("actualRevenue", orZero(rs.getBigDecimal("total_rev")), "paymentTransactions", rs.getInt("tx_cnt")), from, to));

            // 2. Tổng giá trị hóa đơn lập trong khoảng thời gian
            summary.putAll(selectOne(conn, Map.of(), "SELECT COUNT(*) AS total_inv, "
                    + "SUM(CASE WHEN status = 'PAID' THEN 1 ELSE 0 END) AS paid_inv, "
                    + "COALESCE(SUM(CASE WHEN status <> 'CANCELLED' THEN total_amount ELSE 0 END), 0.00) AS inv_sum "
                    + "FROM invoices WHERE CAST(created_at AS date) BETWEEN ? AND ?", rs -> {
                int totalInv = rs.getInt("total_inv");
                BigDecimal invSum = orZero(rs.getBigDecimal("inv_sum"));
                return map("totalInvoices", totalInv, "paidInvoices", rs.getInt("paid_inv"), "invoicedAmount", invSum,
                        "avgInvoiceValue", totalInv > 0 ? invSum.divide(BigDecimal.valueOf(totalInv), 0, RoundingMode.HALF_UP) : BigDecimal.ZERO);
            }, from, to));

            // 3. Lượt xe đặt lịch và hoàn tất trong khoảng thời gian
            summary.putAll(selectOne(conn, Map.of(), "SELECT COUNT(*) AS total_bk, "
                    + "SUM(CASE WHEN status = 'COMPLETED' THEN 1 ELSE 0 END) AS completed_bk "
                    + "FROM bookings WHERE CAST(booking_time AS date) BETWEEN ? AND ?",
                    rs -> map("totalBookingsInRange", rs.getInt("total_bk"), "completedBookings", rs.getInt("completed_bk")), from, to));
        } catch (SQLException e) {
            System.err.println("[ReportDAO] Loi getRevenueOverview: " + e.getMessage());
        }
        return summary;
    }

    /**
     * Doanh thu thực thu theo từng ngày trong khoảng [fromDate, toDate] để vẽ biểu đồ đường/cột.
     */
    public List<Map<String, Object>> getRevenueByDate(LocalDate fromDate, LocalDate toDate) {
        String sql = "SELECT CAST(p.paid_at AS date) AS pay_date, COALESCE(SUM(p.amount), 0.00) AS daily_revenue, COUNT(*) AS tx_count "
                + "FROM payments p JOIN invoices i ON i.invoice_id = p.invoice_id "
                + "WHERE i.status <> 'CANCELLED' AND CAST(p.paid_at AS date) BETWEEN ? AND ? "
                + "GROUP BY CAST(p.paid_at AS date) ORDER BY pay_date ASC";
        return select(sql, rs -> {
            Date d = rs.getDate("pay_date");
            return map("date", d != null ? d.toLocalDate() : null, "dateLabel", d != null ? d.toLocalDate().toString() : "",
                    "revenue", rs.getBigDecimal("daily_revenue"), "txCount", rs.getInt("tx_count"));
        }, Date.valueOf(fromDate), Date.valueOf(toDate));
    }

    /**
     * Phân bổ doanh thu theo phương thức thanh toán (Tiền mặt, Chuyển khoản, Thẻ, Ví).
     */
    public List<Map<String, Object>> getRevenueByPaymentMethod(LocalDate fromDate, LocalDate toDate) {
        String sql = "SELECT p.payment_method, COALESCE(SUM(p.amount), 0.00) AS total_amount, COUNT(*) AS tx_count "
                + "FROM payments p JOIN invoices i ON i.invoice_id = p.invoice_id "
                + "WHERE i.status <> 'CANCELLED' AND CAST(p.paid_at AS date) BETWEEN ? AND ? "
                + "GROUP BY p.payment_method ORDER BY total_amount DESC";
        return select(sql, rs -> map("method", rs.getString("payment_method"), "totalAmount", rs.getBigDecimal("total_amount"),
                "txCount", rs.getInt("tx_count")), Date.valueOf(fromDate), Date.valueOf(toDate));
    }

    /**
     * Thống kê số lượt dịch vụ và cơ cấu doanh thu theo hạng mục từ invoice_items (không tính hóa đơn CANCELLED).
     */
    public List<Map<String, Object>> getServiceBreakdown(LocalDate fromDate, LocalDate toDate) {
        String sql = "SELECT ii.item_name, ii.item_type, SUM(ii.quantity) AS usage_count, "
                + "COALESCE(SUM(ii.total_price), 0.00) AS total_revenue "
                + "FROM invoice_items ii JOIN invoices i ON i.invoice_id = ii.invoice_id "
                + "WHERE i.status <> 'CANCELLED' AND CAST(i.created_at AS date) BETWEEN ? AND ? "
                + "GROUP BY ii.item_name, ii.item_type ORDER BY total_revenue DESC, usage_count DESC";
        List<Map<String, Object>> list = select(sql, rs -> map("itemName", rs.getString("item_name"),
                "itemType", rs.getString("item_type"), "usageCount", rs.getInt("usage_count"),
                "totalRevenue", orZero(rs.getBigDecimal("total_revenue"))), Date.valueOf(fromDate), Date.valueOf(toDate));
        // Tỷ trọng doanh thu của từng hạng mục trên tổng doanh thu
        BigDecimal grandTotal = list.stream().map(row -> (BigDecimal) row.get("totalRevenue")).reduce(BigDecimal.ZERO, BigDecimal::add);
        for (Map<String, Object> row : list) {
            BigDecimal rev = (BigDecimal) row.get("totalRevenue");
            row.put("percentage", grandTotal.signum() > 0
                    ? rev.multiply(BigDecimal.valueOf(100)).divide(grandTotal, 1, RoundingMode.HALF_UP).doubleValue() : 0.0);
        }
        return list;
    }

    /**
     * Thống kê công suất sử dụng khoang dịch vụ (service_bays + assignments) trong khoảng [fromDate, toDate].
     * Giả định 11 giờ vận hành chuẩn/ngày (07:30 - 18:30 = 660 phút/ngày/khoang).
     */
    public List<Map<String, Object>> getBayUtilization(LocalDate fromDate, LocalDate toDate) {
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
        return select(sql, rs -> {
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
            return row;
        }, Date.valueOf(fromDate), Date.valueOf(toDate));
    }

    /**
     * Thống kê năng suất kỹ thuật viên (staff + users + assignments) trong khoảng [fromDate, toDate].
     */
    public List<Map<String, Object>> getTechnicianProductivity(LocalDate fromDate, LocalDate toDate) {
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
        return select(sql, rs -> {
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
            return row;
        }, Date.valueOf(fromDate), Date.valueOf(toDate));
    }

    /**
     * Mức độ hài lòng khách hàng từ bảng reviews trong khoảng [fromDate, toDate].
     */
    public Map<String, Object> getSatisfactionSummary(LocalDate fromDate, LocalDate toDate) {
        Map<String, Object> summary = defaults("totalReviews", "star1", "star2", "star3", "star4", "star5");
        int total = 0, sum = 0;
        for (int[] rc : select("SELECT rating, COUNT(*) AS cnt FROM reviews WHERE CAST(created_at AS date) BETWEEN ? AND ? GROUP BY rating",
                rs -> new int[]{rs.getInt("rating"), rs.getInt("cnt")}, Date.valueOf(fromDate), Date.valueOf(toDate))) {
            if (rc[0] >= 1 && rc[0] <= 5) summary.put("star" + rc[0], rc[1]);
            total += rc[1];
            sum += rc[0] * rc[1];
        }
        summary.put("totalReviews", total);
        summary.put("averageRating", total > 0 ? Math.round((sum * 10.0) / total) / 10.0 : 0.0);
        return summary;
    }

    /** Thực thi câu lệnh SELECT COUNT(*) có tham số tùy chọn, trả về 0 nếu bảng rỗng. */
    private int countInt(Connection conn, String sql, Object... params) {
        try {
            return selectOne(conn, 0, sql, rs -> rs.getInt(1), params);
        } catch (SQLException ignored) {
            return 0; // Bảng chưa tồn tại hoặc chưa có dữ liệu
        }
    }

    private static final String MONTH_REVENUE = "SELECT COALESCE(SUM(amount),0) FROM payments "
            + "WHERE YEAR(paid_at)=YEAR(CAST(CURRENT_TIMESTAMP AS date)) AND MONTH(paid_at)=MONTH(CAST(CURRENT_TIMESTAMP AS date))";

    private static BigDecimal sum(Connection conn, String sql) throws SQLException {
        return selectOne(conn, BigDecimal.ZERO, sql, rs -> rs.getBigDecimal(1));
    }

    private static BigDecimal orZero(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    /** Map kết quả có các khóa cho trước, giá trị mặc định 0 (để trang hiển thị 0 khi chưa có dữ liệu). */
    private static Map<String, Object> defaults(String... keys) {
        Map<String, Object> map = new HashMap<>();
        for (String key : keys) map.put(key, 0);
        return map;
    }

    private double resolveDailyOperatingMinutes() {
        Map<String, String> hours = new HashMap<>();
        select("SELECT setting_key, setting_value FROM operating_settings WHERE setting_key IN ('OPENING_TIME','CLOSING_TIME')",
                rs -> hours.put(rs.getString(1), rs.getString(2)));
        try {
            long mins = Duration.between(LocalTime.parse(hours.get("OPENING_TIME").trim()),
                    LocalTime.parse(hours.get("CLOSING_TIME").trim())).toMinutes();
            if (mins > 0) return mins;
        } catch (RuntimeException ignored) {
            // Thiếu cấu hình hoặc sai định dạng giờ: dùng mặc định 11 giờ/ngày
        }
        return 660.0;
    }
}
