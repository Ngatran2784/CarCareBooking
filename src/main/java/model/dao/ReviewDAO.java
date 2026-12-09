package model.dao;

import common.DBContext;
import model.bean.Review;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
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

    public boolean existsByBookingId(int bookingId) {
        return selectOne(false, "SELECT TOP (1) 1 FROM reviews WHERE booking_id = ?", rs -> true, bookingId);
    }

    public List<Review> findFiltered(Integer rating, String keyword) {
        StringBuilder sql = new StringBuilder(BASE_SELECT_SQL + "WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (rating != null && rating >= 1 && rating <= 5) {
            sql.append("AND r.rating = ? ");
            params.add(rating);
        }
        if (keyword != null && !keyword.isBlank()) {
            String kw = "%" + keyword.trim() + "%";
            sql.append("AND (c.full_name LIKE ? OR b.booking_code LIKE ? OR v.license_plate LIKE ? OR r.comment LIKE ?) ");
            params.addAll(List.of(kw, kw, kw, kw));
        }
        sql.append("ORDER BY r.created_at DESC, r.review_id DESC");
        return select(sql.toString(), this::mapReview, params.toArray());
    }

    public List<Review> findByCustomerUserId(int userId) {
        return select(BASE_SELECT_SQL + "WHERE c.user_id = ? ORDER BY r.created_at DESC, r.review_id DESC", this::mapReview, userId);
    }

    /**
     * Danh sách lịch hẹn của khách hàng đã hoàn tất (COMPLETED), đã thanh toán (PAID) và chưa đánh giá.
     */
    public List<Map<String, Object>> findEligibleBookingsForReview(int userId) {
        String sql = "SELECT b.booking_id, b.booking_code, b.booking_time, "
                + "v.license_plate, CONCAT(v.brand, ' ', v.model) AS vehicle_info, i.invoice_id, i.total_amount, " + SERVICE_SUMMARY
                + "FROM bookings b JOIN customers c ON c.customer_id = b.customer_id "
                + "JOIN vehicles v ON v.vehicle_id = b.vehicle_id JOIN invoices i ON i.booking_id = b.booking_id "
                + "LEFT JOIN reviews r ON r.booking_id = b.booking_id "
                + "WHERE c.user_id = ? AND b.status = 'COMPLETED' AND i.status = 'PAID' AND r.review_id IS NULL "
                + "ORDER BY b.booking_time DESC, b.booking_id DESC";
        return select(sql, rs -> map("bookingId", rs.getInt("booking_id"), "bookingCode", rs.getString("booking_code"),
                "bookingTime", dateTime(rs, "booking_time"), "licensePlate", rs.getString("license_plate"),
                "vehicleInfo", rs.getString("vehicle_info"), "invoiceId", rs.getInt("invoice_id"),
                "totalAmount", rs.getBigDecimal("total_amount"), "serviceSummary", rs.getString("service_summary")), userId);
    }

    /** Danh sách tên dịch vụ của lịch hẹn b (cột service_summary). */
    private static final String SERVICE_SUMMARY = "COALESCE((SELECT STRING_AGG(CAST(s.service_name AS nvarchar(max)), ', ') "
            + "FROM booking_services bs JOIN services s ON s.service_id = bs.service_id "
            + "WHERE bs.booking_id = b.booking_id), 'Dịch vụ chăm sóc xe') AS service_summary ";

    /**
     * Lấy thông tin điều kiện đánh giá cho một booking cụ thể.
     */
    public Map<String, Object> getBookingReviewContext(int bookingId) {
        String sql = "SELECT b.booking_id, b.booking_code, b.booking_time, b.status AS booking_status, "
                + "c.customer_id, COALESCE(c.user_id, 0) AS customer_user_id, c.full_name AS customer_name, "
                + "v.license_plate, CONCAT(v.brand, ' ', v.model) AS vehicle_info, "
                + "i.invoice_id, i.status AS invoice_status, i.total_amount, "
                + "CASE WHEN EXISTS(SELECT 1 FROM reviews r WHERE r.booking_id = b.booking_id) THEN 1 ELSE 0 END AS already_reviewed, "
                + SERVICE_SUMMARY + "FROM bookings b JOIN customers c ON c.customer_id = b.customer_id "
                + "JOIN vehicles v ON v.vehicle_id = b.vehicle_id LEFT JOIN invoices i ON i.booking_id = b.booking_id "
                + "WHERE b.booking_id = ?";
        return selectOne(null, sql, rs -> map("bookingId", rs.getInt("booking_id"), "bookingCode", rs.getString("booking_code"),
                "bookingTime", dateTime(rs, "booking_time"), "bookingStatus", rs.getString("booking_status"),
                "customerId", rs.getInt("customer_id"), "customerUserId", rs.getInt("customer_user_id"),
                "customerName", rs.getString("customer_name"), "licensePlate", rs.getString("license_plate"),
                "vehicleInfo", rs.getString("vehicle_info"), "invoiceId", rs.getInt("invoice_id"),
                "invoiceStatus", rs.getString("invoice_status"), "totalAmount", rs.getBigDecimal("total_amount"),
                "alreadyReviewed", rs.getBoolean("already_reviewed"), "serviceSummary", rs.getString("service_summary")), bookingId);
    }

    /**
     * Thống kê tổng quan đánh giá (điểm trung bình, tổng số lượt, phân bổ 5 -> 1 sao).
     */
    public Map<String, Object> getReviewSummary() {
        Map<Integer, Integer> starCounts = new LinkedHashMap<>();
        for (int s = 5; s >= 1; s--) {
            starCounts.put(s, 0);
        }
        int total = 0, weightedSum = 0;
        for (int[] rc : select("SELECT rating, COUNT(*) AS cnt FROM reviews GROUP BY rating",
                rs -> new int[]{rs.getInt("rating"), rs.getInt("cnt")})) {
            if (starCounts.containsKey(rc[0])) starCounts.put(rc[0], rc[1]);
            total += rc[1];
            weightedSum += rc[0] * rc[1];
        }
        return map("totalReviews", total, "averageRating", total > 0 ? Math.round((weightedSum * 10.0) / total) / 10.0 : 0.0,
                "starCounts", starCounts);
    }

    public boolean insert(Review item) {
        if (item == null) return false;
        try (Connection conn = getConnection()) {
            item.setReviewId(insertKey(conn, "INSERT INTO reviews (booking_id, customer_id, rating, comment) VALUES (?, ?, ?, ?)",
                    item.getBookingId(), item.getCustomerId(), item.getRating(), item.getComment()));
            return true;
        } catch (SQLException e) {
            System.err.println("[ReviewDAO] Loi insert: " + e.getMessage());
            return false;
        }
    }

    public boolean insertForUser(Review item, int userId) {
        if (item == null || item.getRating() < 1 || item.getRating() > 5) return false;
        try (Connection c = beginTransaction()) {
            try {
                java.util.Map<String, Object> booking = one(c,
                        "SELECT b.status,b.customer_id FROM bookings b WITH (UPDLOCK,HOLDLOCK) WHERE b.booking_id=?", item.getBookingId());
                if (!ActorDAO.bookingOwner(c, item.getBookingId(), userId)
                        || !"COMPLETED".equals(booking.get("status"))
                        || !rows(c, "SELECT review_id FROM reviews WITH (UPDLOCK,HOLDLOCK) WHERE booking_id=?", item.getBookingId()).isEmpty()
                        || rows(c, "SELECT invoice_id FROM invoices WITH (HOLDLOCK) WHERE booking_id=? AND status='PAID'", item.getBookingId()).isEmpty()) {
                    rollback(c); return false;
                }
                int id = insertKey(c, "INSERT INTO reviews(booking_id,customer_id,rating,comment) VALUES (?,?,?,?)",
                        item.getBookingId(), booking.get("customer_id"), item.getRating(), item.getComment());
                ActorDAO.audit(c, userId, "REVIEW_SUBMITTED", "REVIEW", id, java.util.Map.of("bookingId", item.getBookingId()));
                commit(c); item.setReviewId(id); return true;
            } catch (SQLException | RuntimeException e) { rollback(c); throw e; }
        } catch (SQLException | IllegalArgumentException e) { return false; }
    }

    private Review mapReview(ResultSet rs) throws SQLException {
        Review r = new Review();
        r.setReviewId(rs.getInt("review_id"));
        r.setBookingId(rs.getInt("booking_id"));
        r.setCustomerId(rs.getInt("customer_id"));
        r.setRating(rs.getInt("rating"));
        r.setComment(rs.getString("comment"));
        r.setCreatedAt(dateTime(rs, "created_at"));
        r.setBookingCode(rs.getString("booking_code"));
        r.setCustomerName(rs.getString("customer_name"));
        r.setLicensePlate(rs.getString("license_plate"));
        r.setVehicleInfo(rs.getString("vehicle_info"));
        r.setServiceSummary(rs.getString("service_summary"));
        return r;
    }
}
