package com.carcare.dal;

import com.carcare.model.Service;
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
 * Data Access Object: ServiceDAO
 * Quản lý danh mục dịch vụ chăm sóc xe
 */
public class ServiceDAO extends DBContext {
    private static final Logger LOGGER = Logger.getLogger(ServiceDAO.class.getName());

    public Service findById(int serviceId) {
        String sql = "SELECT service_id, service_name, description, base_price, estimated_duration_minutes, bay_type, status, created_at "
                   + "FROM services WHERE service_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, serviceId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "[ServiceDAO] findById error: " + e.getMessage(), e);
        }
        return null;
    }

    public List<Service> findAll() {
        List<Service> list = new ArrayList<>();
        String sql = "SELECT service_id, service_name, description, base_price, estimated_duration_minutes, bay_type, status, created_at "
                   + "FROM services ORDER BY service_id ASC";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "[ServiceDAO] findAll error: " + e.getMessage(), e);
        }
        return list;
    }

    private Service mapRow(ResultSet rs) throws SQLException {
        Service s = new Service();
        s.setServiceId(rs.getInt("service_id"));
        s.setServiceName(rs.getString("service_name"));
        s.setDescription(rs.getString("description"));
        s.setBasePrice(rs.getBigDecimal("base_price"));
        s.setEstimatedDurationMinutes(rs.getInt("estimated_duration_minutes"));
        s.setBayType(rs.getString("bay_type"));
        s.setStatus(rs.getString("status"));
        Timestamp ts = rs.getTimestamp("created_at");
        if (ts != null) {
            s.setCreatedAt(ts.toLocalDateTime());
        }
        return s;
    }

    public boolean insert(Service item) {
        return false;
    }

    public boolean update(Service item) {
        return false;
    }

    public boolean delete(int serviceId) {
        return false;
    }
}
