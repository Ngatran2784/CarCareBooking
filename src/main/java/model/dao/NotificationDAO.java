package model.dao;

import common.DBContext;
import model.bean.Notification;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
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
        List<Notification> list = new ArrayList<>();
        String sql = "SELECT notification_id, user_id, title, message, is_read, created_at "
                + "FROM notifications WHERE user_id = ? ORDER BY created_at DESC, notification_id DESC OFFSET 0 ROWS FETCH NEXT 100 ROWS ONLY";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Notification n = new Notification();
                    n.setNotificationId(rs.getInt("notification_id"));
                    n.setUserId(rs.getInt("user_id"));
                    n.setTitle(rs.getString("title"));
                    n.setMessage(rs.getString("message"));
                    n.setRead(rs.getBoolean("is_read"));
                    Timestamp ts = rs.getTimestamp("created_at");
                    if (ts != null) n.setCreatedAt(ts.toLocalDateTime());
                    list.add(n);
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "[NotificationDAO] findByUserId error", e);
        }
        return list;
    }

    public int countUnread(int userId) {
        String sql = "SELECT COUNT(*) FROM notifications WHERE user_id = ? AND is_read = 0";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt(1);
            }
        } catch (SQLException ignored) {}
        return 0;
    }

    public boolean markRead(int notificationId, int userId) {
        String sql = "UPDATE notifications SET is_read = 1 WHERE notification_id = ? AND user_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, notificationId);
            ps.setInt(2, userId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "[NotificationDAO] markRead error", e);
            return false;
        }
    }

    public boolean markAllRead(int userId) {
        String sql = "UPDATE notifications SET is_read = 1 WHERE user_id = ? AND is_read = 0";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            return ps.executeUpdate() >= 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "[NotificationDAO] markAllRead error", e);
            return false;
        }
    }

    public boolean create(int userId, String title, String message) {
        if (userId <= 0 || title == null || title.isBlank()) return false;
        String cleanTitle = title.trim();
        String cleanMessage = message == null ? "" : message.trim();
        String dedupSql = "SELECT TOP (1) 1 FROM notifications WHERE user_id = ? AND title = ? AND message = ? "
                + "AND is_read = 0 AND created_at >= DATEADD(second, -5, CURRENT_TIMESTAMP)";
        String sql = "INSERT INTO notifications (user_id, title, message, is_read) VALUES (?, ?, ?, 0)";
        try (Connection conn = getConnection()) {
            try (PreparedStatement check = conn.prepareStatement(dedupSql)) {
                check.setInt(1, userId);
                check.setString(2, cleanTitle);
                check.setString(3, cleanMessage);
                try (ResultSet rs = check.executeQuery()) {
                    if (rs.next()) return false;
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, userId);
                ps.setString(2, cleanTitle);
                ps.setString(3, cleanMessage);
                return ps.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "[NotificationDAO] create error", e);
            return false;
        }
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
                + "WHERE j.job_id = ? AND a.status <> 'REASSIGNED' AND u.status = 'ACTIVE'",
                title, message, jobId);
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
        String placeholders = String.join(",", java.util.Collections.nCopies(roleNames.length, "?"));
        String sql = "SELECT DISTINCT u.user_id FROM users u "
                + "JOIN user_roles ur ON ur.user_id = u.user_id "
                + "JOIN roles r ON r.role_id = ur.role_id "
                + "WHERE u.status = 'ACTIVE' AND r.role_name IN (" + placeholders + ")";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < roleNames.length; i++) {
                ps.setString(i + 1, roleNames[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    notifySafe(rs.getInt(1), title, message);
                }
            }
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "[NotificationDAO] notifyRoles skipped", e);
        }
    }

    private void notifyFromQuery(String sql, String title, String message, int id) {
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    notifySafe(rs.getInt(1), title, message);
                }
            }
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "[NotificationDAO] notifyFromQuery skipped", e);
        }
    }
}
