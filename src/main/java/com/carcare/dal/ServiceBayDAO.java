package com.carcare.dal;

import com.carcare.model.ServiceBay;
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
 * Data Access Object: ServiceBayDAO
 * Quản lý khoang & cầu dịch vụ
 */
public class ServiceBayDAO extends DBContext {
    private static final Logger LOGGER = Logger.getLogger(ServiceBayDAO.class.getName());

    public ServiceBay findById(int bayId) {
        String sql = "SELECT bay_id, bay_name, bay_type, status, created_at FROM service_bays WHERE bay_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, bayId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "[ServiceBayDAO] findById error: " + e.getMessage(), e);
        }
        return null;
    }

    public List<ServiceBay> findAll() {
        List<ServiceBay> list = new ArrayList<>();
        String sql = "SELECT bay_id, bay_name, bay_type, status, created_at FROM service_bays ORDER BY bay_id ASC";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "[ServiceBayDAO] findAll error: " + e.getMessage(), e);
        }
        return list;
    }

    private ServiceBay mapRow(ResultSet rs) throws SQLException {
        ServiceBay b = new ServiceBay();
        b.setBayId(rs.getInt("bay_id"));
        b.setBayName(rs.getString("bay_name"));
        b.setBayType(rs.getString("bay_type"));
        b.setStatus(rs.getString("status"));
        Timestamp ts = rs.getTimestamp("created_at");
        if (ts != null) {
            b.setCreatedAt(ts.toLocalDateTime());
        }
        return b;
    }

    public boolean insert(ServiceBay item) {
        return false;
    }

    public boolean update(ServiceBay item) {
        return false;
    }

    public boolean delete(int bayId) {
        return false;
    }
}
