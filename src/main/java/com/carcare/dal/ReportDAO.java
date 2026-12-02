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

        Connection conn = null;

        try {
            conn = getConnection();
            if (conn == null) {
                return stats;
            }

            stats.put("totalBookings", countQuery(conn, "SELECT COUNT(*) FROM bookings"));
            stats.put("todayBookings", countQuery(conn, "SELECT COUNT(*) FROM bookings WHERE DATE(booking_time) = CURDATE()"));
            stats.put("inProgressVehicles", countQuery(conn, "SELECT COUNT(*) FROM bookings WHERE status = 'IN_PROGRESS'"));
            stats.put("activeJobs", countQuery(conn, "SELECT COUNT(*) FROM job_cards WHERE status IN ('IN_SERVICE', 'INSPECTING')"));
            stats.put("occupiedBays", countQuery(conn, "SELECT COUNT(*) FROM service_bays WHERE status = 'OCCUPIED'"));
            stats.put("totalBays", countQuery(conn, "SELECT COUNT(*) FROM service_bays"));

        } catch (SQLException e) {
            System.err.println("[ReportDAO] Loi truy van thong ke Dashboard: " + e.getMessage());
        } finally {
            close(conn, null, null);
        }

        return stats;
    }

    /**
     * Lấy danh sách trạng thái các khoang dịch vụ hiện tại.
     */
    public List<Map<String, String>> getServiceBaysOverview() {
        List<Map<String, String>> bays = new ArrayList<>();
        String sql = "SELECT bay_id, bay_name, bay_type, status FROM service_bays ORDER BY bay_id ASC";

        Connection conn = null;
        PreparedStatement stmt = null;
        ResultSet rs = null;

        try {
            conn = getConnection();
            if (conn != null) {
                stmt = conn.prepareStatement(sql);
                rs = stmt.executeQuery();
                while (rs.next()) {
                    Map<String, String> bay = new HashMap<>();
                    bay.put("bayId", String.valueOf(rs.getInt("bay_id")));
                    bay.put("bayName", rs.getString("bay_name"));
                    bay.put("bayType", rs.getString("bay_type"));
                    bay.put("status", rs.getString("status"));
                    bays.add(bay);
                }
            }
        } catch (SQLException e) {
            System.err.println("[ReportDAO] Loi truy van danh sach khoang: " + e.getMessage());
        } finally {
            close(conn, stmt, rs);
        }

        return bays;
    }

    /**
     * Thống kê riêng cho KHÁCH HÀNG: chỉ đếm lịch hẹn của chính tài khoản đang đăng nhập.
     */
    public Map<String, Object> getCustomerStatistics(int userId) {
        Map<String, Object> stats = new HashMap<>();
        stats.put("myTotal", 0);
        stats.put("myUpcoming", 0);
        stats.put("myInProgress", 0);
        stats.put("myCompleted", 0);
        String base = "SELECT COUNT(*) FROM bookings b JOIN customers c ON c.customer_id = b.customer_id WHERE c.user_id = ? ";
        try (Connection conn = getConnection()) {
            if (conn == null) return stats;
            stats.put("myTotal", countByUser(conn, base, userId));
            stats.put("myUpcoming", countByUser(conn, base + "AND b.status IN ('PENDING','CONFIRMED') AND b.booking_time >= NOW()", userId));
            stats.put("myInProgress", countByUser(conn, base + "AND b.status IN ('CHECKED_IN','IN_PROGRESS')", userId));
            stats.put("myCompleted", countByUser(conn, base + "AND b.status = 'COMPLETED'", userId));
        } catch (SQLException e) {
            System.err.println("[ReportDAO] Loi thong ke khach hang: " + e.getMessage());
        }
        return stats;
    }

    /**
     * Thống kê riêng cho KỸ THUẬT VIÊN: chỉ đếm công việc được giao cho chính họ.
     */
    public Map<String, Object> getTechnicianStatistics(int userId) {
        Map<String, Object> stats = new HashMap<>();
        stats.put("myAssigned", 0);
        stats.put("myInProgress", 0);
        stats.put("myCompletedToday", 0);
        String base = "SELECT COUNT(*) FROM assignments a JOIN staff s ON s.staff_id = a.technician_id WHERE s.user_id = ? ";
        try (Connection conn = getConnection()) {
            if (conn == null) return stats;
            stats.put("myAssigned", countByUser(conn, base + "AND a.status = 'ASSIGNED'", userId));
            stats.put("myInProgress", countByUser(conn, base + "AND a.status = 'IN_PROGRESS'", userId));
            stats.put("myCompletedToday", countByUser(conn, base + "AND a.status = 'COMPLETED' AND DATE(a.actual_end_time) = CURDATE()", userId));
        } catch (SQLException e) {
            System.err.println("[ReportDAO] Loi thong ke ky thuat vien: " + e.getMessage());
        }
        return stats;
    }

    // =========================================================================
    // CÁC TRUY VẤN BÁO CÁO QUẢN TRỊ DỮ LIỆU THỰC (US-11 / US-15)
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
                            "WHERE i.status <> 'CANCELLED' AND DATE(p.paid_at) BETWEEN ? AND ?";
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
                            "FROM invoices WHERE DATE(created_at) BETWEEN ? AND ?";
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
                           "FROM bookings WHERE DATE(booking_time) BETWEEN ? AND ?";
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
                "SELECT DATE(p.paid_at) AS pay_date, COALESCE(SUM(p.amount), 0.00) AS daily_revenue, COUNT(*) AS tx_count " +
                "FROM payments p " +
                "JOIN invoices i ON i.invoice_id = p.invoice_id " +
                "WHERE i.status <> 'CANCELLED' AND DATE(p.paid_at) BETWEEN ? AND ? " +
                "GROUP BY DATE(p.paid_at) " +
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
                "WHERE i.status <> 'CANCELLED' AND DATE(p.paid_at) BETWEEN ? AND ? " +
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
                "WHERE i.status <> 'CANCELLED' AND DATE(i.created_at) BETWEEN ? AND ? " +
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
        double capacityMinutes = days * 660.0;

        String sql =
                "SELECT sb.bay_id, sb.bay_name, sb.bay_type, sb.status, " +
                "       COUNT(a.assignment_id) AS assignment_count, " +
                "       SUM(CASE WHEN a.status = 'COMPLETED' THEN 1 ELSE 0 END) AS completed_count, " +
                "       COALESCE(SUM(CASE WHEN a.assignment_id IS NOT NULL " +
                "            THEN GREATEST(15, TIMESTAMPDIFF(MINUTE, a.start_time, COALESCE(a.actual_end_time, a.estimated_end_time))) " +
                "            ELSE 0 END), 0) AS total_minutes " +
                "FROM service_bays sb " +
                "LEFT JOIN assignments a ON a.bay_id = sb.bay_id " +
                "     AND a.status <> 'REASSIGNED' " +
                "     AND DATE(a.start_time) BETWEEN ? AND ? " +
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
                "            THEN GREATEST(1, TIMESTAMPDIFF(MINUTE, a.start_time, a.actual_end_time)) END), 0), 0) AS avg_minutes " +
                "FROM staff s " +
                "JOIN users u ON u.user_id = s.user_id " +
                "LEFT JOIN assignments a ON a.technician_id = s.staff_id " +
                "     AND a.status <> 'REASSIGNED' " +
                "     AND DATE(a.start_time) BETWEEN ? AND ? " +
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

        String sql = "SELECT rating, COUNT(*) AS cnt FROM reviews WHERE DATE(created_at) BETWEEN ? AND ? GROUP BY rating";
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
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) return rs.getInt(1);
            }
        } catch (SQLException e) {
            // Bang chua ton tai hoac rong
        }
        return 0;
    }

    private int countQuery(Connection conn, String sql) {
        try (PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            if (rs.next()) {
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            // Bang chua ton tai hoac rong
        }
        return 0;
    }
}
