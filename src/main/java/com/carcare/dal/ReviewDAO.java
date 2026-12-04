package com.carcare.dal;

import com.carcare.model.Review;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Data Access Object: ReviewDAO
 * Quản lý đánh giá dịch vụ 1-5 sao và phản hồi khách hàng.
 */
public class ReviewDAO extends DBContext {

    private static final String BASE_SELECT_SQL =
            "SELECT r.review_id, r.booking_id, r.customer_id, r.rating, r.comment, r.created_at, " +
            "       b.booking_code, c.full_name AS customer_name, " +
            "       v.license_plate, CONCAT(v.brand, ' ', v.model) AS vehicle_info, " +
            "       COALESCE((SELECT STRING_AGG(CAST(s.service_name AS nvarchar(max)), ', ') " +
            "                 FROM booking_services bs JOIN services s ON s.service_id = bs.service_id " +
            "                 WHERE bs.booking_id = r.booking_id), 'Dịch vụ chăm sóc xe') AS service_summary " +
            "FROM reviews r " +
            "JOIN bookings b ON b.booking_id = r.booking_id " +
            "JOIN customers c ON c.customer_id = r.customer_id " +
            "JOIN vehicles v ON v.vehicle_id = b.vehicle_id ";

    public Review findById(int reviewId) {
        String sql = BASE_SELECT_SQL + "WHERE r.review_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, reviewId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapReview(rs);
                }
            }
        } catch (SQLException e) {
            System.err.println("[ReviewDAO] Loi findById: " + e.getMessage());
        }
        return null;
    }

    public Review findByBookingId(int bookingId) {
        String sql = BASE_SELECT_SQL + "WHERE r.booking_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, bookingId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapReview(rs);
                }
            }
        } catch (SQLException e) {
            System.err.println("[ReviewDAO] Loi findByBookingId: " + e.getMessage());
        }
        return null;
    }

    public boolean existsByBookingId(int bookingId) {
        String sql = "SELECT TOP (1) 1 FROM reviews WHERE booking_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, bookingId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            System.err.println("[ReviewDAO] Loi existsByBookingId: " + e.getMessage());
        }
        return false;
    }

    public List<Review> findAll() {
        return findFiltered(null, null);
    }

    public List<Review> findFiltered(Integer rating, String keyword) {
        List<Review> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder(BASE_SELECT_SQL);
        sql.append("WHERE 1=1 ");
        List<Object> params = new ArrayList<>();

        if (rating != null && rating >= 1 && rating <= 5) {
            sql.append("AND r.rating = ? ");
            params.add(rating);
        }
        if (keyword != null && !keyword.isBlank()) {
            String kw = "%" + keyword.trim() + "%";
            sql.append("AND (c.full_name LIKE ? OR b.booking_code LIKE ? OR v.license_plate LIKE ? OR r.comment LIKE ?) ");
            params.add(kw);
            params.add(kw);
            params.add(kw);
            params.add(kw);
        }

        sql.append("ORDER BY r.created_at DESC, r.review_id DESC");

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                stmt.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    list.add(mapReview(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("[ReviewDAO] Loi findFiltered: " + e.getMessage());
        }
        return list;
    }

    public List<Review> findByCustomerUserId(int userId) {
        List<Review> list = new ArrayList<>();
        String sql = BASE_SELECT_SQL + "WHERE c.user_id = ? ORDER BY r.created_at DESC, r.review_id DESC";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    list.add(mapReview(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("[ReviewDAO] Loi findByCustomerUserId: " + e.getMessage());
        }
        return list;
    }

    /**
     * Danh sách lịch hẹn của khách hàng đã hoàn tất (COMPLETED), đã thanh toán (PAID) và chưa đánh giá.
     */
    public List<Map<String, Object>> findEligibleBookingsForReview(int userId) {
        List<Map<String, Object>> list = new ArrayList<>();
        String sql =
                "SELECT b.booking_id, b.booking_code, b.booking_time, " +
                "       v.license_plate, CONCAT(v.brand, ' ', v.model) AS vehicle_info, " +
                "       i.invoice_id, i.total_amount, " +
                "       COALESCE((SELECT STRING_AGG(CAST(s.service_name AS nvarchar(max)), ', ') " +
                "                 FROM booking_services bs JOIN services s ON s.service_id = bs.service_id " +
                "                 WHERE bs.booking_id = b.booking_id), 'Dịch vụ chăm sóc xe') AS service_summary " +
                "FROM bookings b " +
                "JOIN customers c ON c.customer_id = b.customer_id " +
                "JOIN vehicles v ON v.vehicle_id = b.vehicle_id " +
                "JOIN invoices i ON i.booking_id = b.booking_id " +
                "LEFT JOIN reviews r ON r.booking_id = b.booking_id " +
                "WHERE c.user_id = ? " +
                "  AND b.status = 'COMPLETED' " +
                "  AND i.status = 'PAID' " +
                "  AND r.review_id IS NULL " +
                "ORDER BY b.booking_time DESC, b.booking_id DESC";

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new HashMap<>();
                    row.put("bookingId", rs.getInt("booking_id"));
                    row.put("bookingCode", rs.getString("booking_code"));
                    Timestamp ts = rs.getTimestamp("booking_time");
                    row.put("bookingTime", ts != null ? ts.toLocalDateTime() : null);
                    row.put("licensePlate", rs.getString("license_plate"));
                    row.put("vehicleInfo", rs.getString("vehicle_info"));
                    row.put("invoiceId", rs.getInt("invoice_id"));
                    row.put("totalAmount", rs.getBigDecimal("total_amount"));
                    row.put("serviceSummary", rs.getString("service_summary"));
                    list.add(row);
                }
            }
        } catch (SQLException e) {
            System.err.println("[ReviewDAO] Loi findEligibleBookingsForReview: " + e.getMessage());
        }
        return list;
    }

    /**
     * Lấy thông tin điều kiện đánh giá cho một booking cụ thể.
     */
    public Map<String, Object> getBookingReviewContext(int bookingId) {
        String sql =
                "SELECT b.booking_id, b.booking_code, b.booking_time, b.status AS booking_status, " +
                "       c.customer_id, COALESCE(c.user_id, 0) AS customer_user_id, c.full_name AS customer_name, " +
                "       v.license_plate, CONCAT(v.brand, ' ', v.model) AS vehicle_info, " +
                "       i.invoice_id, i.status AS invoice_status, i.total_amount, " +
                "       CASE WHEN EXISTS(SELECT 1 FROM reviews r WHERE r.booking_id = b.booking_id) THEN 1 ELSE 0 END AS already_reviewed, " +
                "       COALESCE((SELECT STRING_AGG(CAST(s.service_name AS nvarchar(max)), ', ') " +
                "                 FROM booking_services bs JOIN services s ON s.service_id = bs.service_id " +
                "                 WHERE bs.booking_id = b.booking_id), 'Dịch vụ chăm sóc xe') AS service_summary " +
                "FROM bookings b " +
                "JOIN customers c ON c.customer_id = b.customer_id " +
                "JOIN vehicles v ON v.vehicle_id = b.vehicle_id " +
                "LEFT JOIN invoices i ON i.booking_id = b.booking_id " +
                "WHERE b.booking_id = ?";

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, bookingId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    Map<String, Object> ctx = new HashMap<>();
                    ctx.put("bookingId", rs.getInt("booking_id"));
                    ctx.put("bookingCode", rs.getString("booking_code"));
                    Timestamp ts = rs.getTimestamp("booking_time");
                    ctx.put("bookingTime", ts != null ? ts.toLocalDateTime() : null);
                    ctx.put("bookingStatus", rs.getString("booking_status"));
                    ctx.put("customerId", rs.getInt("customer_id"));
                    ctx.put("customerUserId", rs.getInt("customer_user_id"));
                    ctx.put("customerName", rs.getString("customer_name"));
                    ctx.put("licensePlate", rs.getString("license_plate"));
                    ctx.put("vehicleInfo", rs.getString("vehicle_info"));
                    ctx.put("invoiceId", rs.getObject("invoice_id") != null ? rs.getInt("invoice_id") : 0);
                    ctx.put("invoiceStatus", rs.getString("invoice_status"));
                    ctx.put("totalAmount", rs.getBigDecimal("total_amount"));
                    ctx.put("alreadyReviewed", rs.getBoolean("already_reviewed"));
                    ctx.put("serviceSummary", rs.getString("service_summary"));
                    return ctx;
                }
            }
        } catch (SQLException e) {
            System.err.println("[ReviewDAO] Loi getBookingReviewContext: " + e.getMessage());
        }
        return null;
    }

    /**
     * Thống kê tổng quan đánh giá (điểm trung bình, tổng số lượt, phân bổ 5 -> 1 sao).
     */
    public Map<String, Object> getReviewSummary() {
        Map<String, Object> summary = new HashMap<>();
        summary.put("totalReviews", 0);
        summary.put("averageRating", 0.0);
        Map<Integer, Integer> starCounts = new LinkedHashMap<>();
        for (int s = 5; s >= 1; s--) {
            starCounts.put(s, 0);
        }
        summary.put("starCounts", starCounts);

        String sql = "SELECT rating, COUNT(*) AS cnt FROM reviews GROUP BY rating";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            int total = 0;
            int weightedSum = 0;
            while (rs.next()) {
                int r = rs.getInt("rating");
                int c = rs.getInt("cnt");
                if (starCounts.containsKey(r)) {
                    starCounts.put(r, c);
                }
                total += c;
                weightedSum += r * c;
            }
            summary.put("totalReviews", total);
            summary.put("averageRating", total > 0 ? Math.round((weightedSum * 10.0) / total) / 10.0 : 0.0);
        } catch (SQLException e) {
            System.err.println("[ReviewDAO] Loi getReviewSummary: " + e.getMessage());
        }
        return summary;
    }

    public boolean insert(Review item) {
        if (item == null) return false;
        String sql = "INSERT INTO reviews (booking_id, customer_id, rating, comment) VALUES (?, ?, ?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setInt(1, item.getBookingId());
            stmt.setInt(2, item.getCustomerId());
            stmt.setInt(3, item.getRating());
            stmt.setString(4, item.getComment());
            int affected = stmt.executeUpdate();
            if (affected > 0) {
                try (ResultSet keys = stmt.getGeneratedKeys()) {
                    if (keys.next()) {
                        item.setReviewId(keys.getInt(1));
                    }
                }
                return true;
            }
        } catch (SQLException e) {
            System.err.println("[ReviewDAO] Loi insert: " + e.getMessage());
        }
        return false;
    }

    public boolean update(Review item) {
        if (item == null || item.getReviewId() <= 0) return false;
        String sql = "UPDATE reviews SET rating = ?, comment = ? WHERE review_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, item.getRating());
            stmt.setString(2, item.getComment());
            stmt.setInt(3, item.getReviewId());
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("[ReviewDAO] Loi update: " + e.getMessage());
        }
        return false;
    }

    public boolean delete(int reviewId) {
        String sql = "DELETE FROM reviews WHERE review_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, reviewId);
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("[ReviewDAO] Loi delete: " + e.getMessage());
        }
        return false;
    }

    private Review mapReview(ResultSet rs) throws SQLException {
        Review r = new Review();
        r.setReviewId(rs.getInt("review_id"));
        r.setBookingId(rs.getInt("booking_id"));
        r.setCustomerId(rs.getInt("customer_id"));
        r.setRating(rs.getInt("rating"));
        r.setComment(rs.getString("comment"));
        Timestamp ts = rs.getTimestamp("created_at");
        if (ts != null) {
            r.setCreatedAt(ts.toLocalDateTime());
        }
        r.setBookingCode(rs.getString("booking_code"));
        r.setCustomerName(rs.getString("customer_name"));
        r.setLicensePlate(rs.getString("license_plate"));
        r.setVehicleInfo(rs.getString("vehicle_info"));
        r.setServiceSummary(rs.getString("service_summary"));
        return r;
    }
}
