package model.dao;

import common.DBContext;
import model.bean.Notification;

import java.util.Collections;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Data Access Object: NotificationDAO
 * Quản lý thông báo hệ thống thực tế trong bảng notifications.
 */
public class NotificationDAO extends DBContext {
    private static final Logger LOGGER = Logger.getLogger(NotificationDAO.class.getName());

    public List<Notification> findByUserId(int userId) {
        String sql = "SELECT notification_id, user_id, title, message, is_read, created_at "
                + "FROM notifications WHERE user_id = ? ORDER BY created_at DESC, notification_id DESC OFFSET 0 ROWS FETCH NEXT 100 ROWS ONLY";
        return select(sql, rs -> {
            Notification n = new Notification();
            n.setNotificationId(rs.getInt("notification_id"));
            n.setUserId(rs.getInt("user_id"));
            n.setTitle(rs.getString("title"));
            n.setMessage(rs.getString("message"));
            n.setRead(rs.getBoolean("is_read"));
            n.setCreatedAt(dateTime(rs, "created_at"));
            return n;
        }, userId);
    }

    public int countUnread(int userId) {
        return selectOne(0, "SELECT COUNT(*) FROM notifications WHERE user_id = ? AND is_read = 0", rs -> rs.getInt(1), userId);
    }

    public boolean markRead(int notificationId, int userId) {
        return execute("UPDATE notifications SET is_read = 1 WHERE notification_id = ? AND user_id = ?", notificationId, userId) > 0;
    }

    public boolean markAllRead(int userId) {
        return execute("UPDATE notifications SET is_read = 1 WHERE user_id = ? AND is_read = 0", userId) >= 0;
    }

    public boolean create(int userId, String title, String message) {
        if (userId <= 0 || title == null || title.isBlank()) return false;
        String cleanTitle = title.trim();
        String cleanMessage = message == null ? "" : message.trim();
        // Bỏ qua thông báo trùng hệt được gửi trong 5 giây gần nhất (người dùng bấm lặp)
        boolean duplicate = selectOne(true, "SELECT CASE WHEN EXISTS (SELECT 1 FROM notifications WHERE user_id = ? AND title = ? "
                + "AND message = ? AND is_read = 0 AND created_at >= DATEADD(second, -5, CURRENT_TIMESTAMP)) THEN 1 ELSE 0 END",
                rs -> rs.getInt(1) == 1, userId, cleanTitle, cleanMessage);
        return !duplicate && execute("INSERT INTO notifications (user_id, title, message, is_read) VALUES (?, ?, ?, 0)",
                userId, cleanTitle, cleanMessage) > 0;
    }

    /** Tạo thông báo an toàn: không bao giờ ném ngoại lệ ra luồng nghiệp vụ chính. */
    public void notifySafe(int userId, String title, String message) {
        try {
            create(userId, title, message);
        } catch (RuntimeException e) {
            LOGGER.log(Level.WARNING, "[NotificationDAO] notifySafe skipped", e);
        }
    }

    public void notifyCustomerByCustomerId(int customerId, String title, String message) {
        if (customerId <= 0) return;
        notifyFromQuery("SELECT user_id FROM customers WHERE customer_id = ? AND user_id IS NOT NULL",
                title, message, customerId);
    }

    public void notifyCustomerByBookingId(int bookingId, String title, String message) {
        if (bookingId <= 0) return;
        notifyFromQuery("SELECT c.user_id FROM bookings b JOIN customers c ON c.customer_id = b.customer_id "
                + "WHERE b.booking_id = ? AND c.user_id IS NOT NULL", title, message, bookingId);
    }

    public void notifyCustomerByJobId(int jobId, String title, String message) {
        if (jobId <= 0) return;
        notifyFromQuery("SELECT c.user_id FROM job_cards j JOIN bookings b ON b.booking_id = j.booking_id "
                + "JOIN customers c ON c.customer_id = b.customer_id "
                + "WHERE j.job_id = ? AND c.user_id IS NOT NULL", title, message, jobId);
    }

    public void notifyStaffByStaffId(int staffId, String title, String message) {
        if (staffId <= 0) return;
        notifyFromQuery("SELECT s.user_id FROM staff s JOIN users u ON u.user_id = s.user_id "
                + "WHERE s.staff_id = ? AND u.status = 'ACTIVE'", title, message, staffId);
    }

    public void notifyAssignedTechniciansByBookingId(int bookingId, String title, String message) {
        if (bookingId <= 0) return;
        notifyFromQuery("SELECT DISTINCT s.user_id FROM assignments a "
                + "JOIN staff s ON s.staff_id = a.technician_id "
                + "JOIN users u ON u.user_id = s.user_id "
                + "WHERE a.booking_id = ? AND a.status <> 'REASSIGNED' AND u.status = 'ACTIVE'",
                title, message, bookingId);
    }

    public void notifyAssignedTechniciansByJobId(int jobId, String title, String message) {
        if (jobId <= 0) return;
        notifyFromQuery("SELECT DISTINCT s.user_id FROM job_cards j "
                + "JOIN assignments a ON a.booking_id = j.booking_id "
                + "JOIN staff s ON s.staff_id = a.technician_id "
                + "JOIN users u ON u.user_id = s.user_id "
                + "WHERE j.job_id = ? AND a.status <> 'REASSIGNED' AND u.status = 'ACTIVE'", title, message, jobId);
    }

    public void notifyAssignedTechniciansByRequestId(int requestId, String title, String message) {
        if (requestId <= 0) return;
        notifyFromQuery("SELECT DISTINCT s.user_id FROM additional_service_requests r "
                + "JOIN job_cards j ON j.job_id = r.job_id "
                + "JOIN assignments a ON a.booking_id = j.booking_id "
                + "JOIN staff s ON s.staff_id = a.technician_id "
                + "JOIN users u ON u.user_id = s.user_id "
                + "WHERE r.request_id = ? AND a.status <> 'REASSIGNED' AND u.status = 'ACTIVE'",
                title, message, requestId);
    }

    public void notifyRoles(String title, String message, String... roleNames) {
        if (roleNames == null || roleNames.length == 0) return;
        String placeholders = String.join(",", Collections.nCopies(roleNames.length, "?"));
        notifyFromQuery("SELECT DISTINCT u.user_id FROM users u JOIN user_roles ur ON ur.user_id = u.user_id "
                + "JOIN roles r ON r.role_id = ur.role_id "
                + "WHERE u.status = 'ACTIVE' AND r.role_name IN (" + placeholders + ")", title, message, (Object[]) roleNames);
    }

    /** Gửi thông báo cho mọi user_id do câu truy vấn trả về; lỗi chỉ được ghi log, không làm hỏng nghiệp vụ chính. */
    private void notifyFromQuery(String sql, String title, String message, Object... args) {
        for (int userId : select(sql, rs -> rs.getInt(1), args)) {
            notifySafe(userId, title, message);
        }
    }
}
