package com.carcare.dal;

import com.carcare.model.BookingHistory;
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
 * Data Access Object: BookingHistoryDAO
 */
public class BookingHistoryDAO extends DBContext {

    private static final Logger LOGGER = Logger.getLogger(BookingHistoryDAO.class.getName());

    /** Returns a booking's status changes, newest first. */
    public List<BookingHistory> findByBookingId(int bookingId) {
        List<BookingHistory> history = new ArrayList<>();
        if (bookingId <= 0) return history;

        String sql = historySelect() + " WHERE bh.booking_id = ? "
                + "ORDER BY bh.change_time DESC, bh.history_id DESC";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, bookingId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) history.add(mapRow(rs));
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "[BookingHistoryDAO] findByBookingId error", e);
        }
        return history;
    }

    public BookingHistory findById(int historyId) {
        if (historyId <= 0) return null;
        String sql = historySelect() + " WHERE bh.history_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, historyId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return mapRow(rs);
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "[BookingHistoryDAO] findById error", e);
        }
        return null;
    }

    public List<BookingHistory> findAll() {
        List<BookingHistory> history = new ArrayList<>();
        String sql = historySelect() + " ORDER BY bh.change_time DESC, bh.history_id DESC";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) history.add(mapRow(rs));
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "[BookingHistoryDAO] findAll error", e);
        }
        return history;
    }

    private String historySelect() {
        return "SELECT bh.history_id, bh.booking_id, bh.previous_status, bh.new_status, "
                + "bh.changed_by, u.full_name AS changed_by_name, bh.change_time, bh.comment "
                + "FROM booking_history bh LEFT JOIN users u ON u.user_id = bh.changed_by";
    }

    private BookingHistory mapRow(ResultSet rs) throws SQLException {
        BookingHistory item = new BookingHistory();
        item.setHistoryId(rs.getInt("history_id"));
        item.setBookingId(rs.getInt("booking_id"));
        item.setPreviousStatus(rs.getString("previous_status"));
        item.setNewStatus(rs.getString("new_status"));
        int changedBy = rs.getInt("changed_by");
        item.setChangedBy(rs.wasNull() ? null : changedBy);
        item.setChangedByName(rs.getString("changed_by_name"));
        Timestamp changedAt = rs.getTimestamp("change_time");
        if (changedAt != null) item.setChangeTime(changedAt.toLocalDateTime());
        item.setComment(rs.getString("comment"));
        return item;
    }

    /** History entries are created inside BookingDAO booking/status transactions. */
    public boolean insert(BookingHistory item) {
        return false;
    }

    public boolean update(BookingHistory item) {
        return false;
    }

    public boolean delete(int historyId) {
        return false;
    }
}
