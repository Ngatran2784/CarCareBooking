package com.carcare.dal;

import com.carcare.model.Staff;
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
 * Data Access Object: StaffDAO
 * Quản lý danh sách nhân sự & kỹ thuật viên
 */
public class StaffDAO extends DBContext {
    private static final Logger LOGGER = Logger.getLogger(StaffDAO.class.getName());

    public Staff findById(int staffId) {
        String sql = "SELECT employee_id, user_id, employee_code, full_name, phone, email, position, status, created_at "
                   + "FROM employees WHERE employee_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, staffId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "[StaffDAO] findById error: " + e.getMessage(), e);
        }
        return null;
    }

    public List<Staff> findAll() {
        List<Staff> list = new ArrayList<>();
        String sql = "SELECT employee_id, user_id, employee_code, full_name, phone, email, position, status, created_at "
                   + "FROM employees ORDER BY employee_id ASC";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "[StaffDAO] findAll error: " + e.getMessage(), e);
        }
        return list;
    }

    private Staff mapRow(ResultSet rs) throws SQLException {
        Staff s = new Staff();
        s.setStaffId(rs.getInt("employee_id"));
        int uid = rs.getInt("user_id");
        if (!rs.wasNull()) {
            s.setUserId(uid);
        }
        s.setEmployeeCode(rs.getString("employee_code"));
        s.setFullName(rs.getString("full_name"));
        s.setPhone(rs.getString("phone"));
        s.setEmail(rs.getString("email"));
        s.setPosition(rs.getString("position"));
        s.setStatus(rs.getString("status"));
        Timestamp ts = rs.getTimestamp("created_at");
        if (ts != null) {
            s.setCreatedAt(ts.toLocalDateTime());
        }
        return s;
    }

    public boolean insert(Staff item) {
        return false;
    }

    public boolean update(Staff item) {
        return false;
    }

    public boolean delete(int staffId) {
        return false;
    }
}
