package model.dao;

import common.DBContext;
import model.bean.Service;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.logging.Logger;

public class ServiceDAO extends DBContext {
    private static final String SELECT_SERVICES = """
            SELECT service_id, service_name, description, base_price,
                   estimated_duration_minutes, bay_type, status, created_at
            FROM services""";

    private static final Logger LOGGER = Logger.getLogger(ServiceDAO.class.getName());

    public List<Service> findAll() {
        String sql = SELECT_SERVICES + " ORDER BY service_id ASC";
        return select(sql, rs -> mapRow(rs));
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
        s.setCreatedAt(dateTime(rs, "created_at"));
        return s;
    }
}
