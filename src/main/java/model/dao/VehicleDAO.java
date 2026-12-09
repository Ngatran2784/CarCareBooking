package model.dao;

import common.DBContext;
import model.bean.Vehicle;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Data Access Object: VehicleDAO
 * Quản lý truy xuất dữ liệu phương tiện xe trong SQL Server (Bảng `vehicles`).
 */
public class VehicleDAO extends DBContext {

    private static final String SELECT_BASE =
            "SELECT v.*, c.full_name AS customer_name, c.phone AS customer_phone, c.customer_code "
          + "FROM vehicles v "
          + "JOIN customers c ON v.customer_id = c.customer_id ";

    /**
     * Tìm phương tiện theo ID
     */
    public Vehicle findById(int vehicleId) {
        String sql = SELECT_BASE + "WHERE v.vehicle_id = ?";
        return selectOne(null, sql, rs -> mapResultSetToVehicle(rs), vehicleId);
    }

    /**
     * Lấy danh sách phương tiện của một khách hàng cụ thể (dùng cho Customer view và màn hình chọn xe đặt lịch)
     */
    public List<Vehicle> findByCustomerId(int customerId) {
        String sql = SELECT_BASE + "WHERE v.customer_id = ? ORDER BY v.vehicle_id DESC";
        return select(sql, rs -> mapResultSetToVehicle(rs), customerId);
    }

    /**
     * Lấy toàn bộ danh sách phương tiện trong hệ thống (dành cho Admin / Lễ tân)
     */
    public List<Vehicle> findAll() {
        String sql = SELECT_BASE + "ORDER BY v.vehicle_id DESC";
        return select(sql, rs -> mapResultSetToVehicle(rs));
    }

    /**
     * Tìm kiếm phương tiện theo từ khóa (biển số, hãng, model, tên khách hàng, SĐT)
     */
    public List<Vehicle> search(String keyword) {
        if (keyword == null || keyword.trim().isEmpty()) {
            return findAll();
        }
        String sql = SELECT_BASE
                + "WHERE v.license_plate LIKE ? OR v.brand LIKE ? OR v.model LIKE ? "
                + "   OR c.full_name LIKE ? OR c.phone LIKE ? "
                + "ORDER BY v.vehicle_id DESC";
        String term = "%" + keyword.trim() + "%";
        return select(sql, rs -> mapResultSetToVehicle(rs), term, term, term, term, term);
    }

    /**
     * Thêm mới một phương tiện
     * @return ID của xe mới tạo (> 0) hoặc -1 nếu lỗi
     */
    public int insert(Vehicle vehicle) {
        if (vehicle == null) return -1;
        try (Connection conn = getConnection()) {
            Object[] values = values(vehicle);
            vehicle.setVehicleId(insertKey(conn, "INSERT INTO vehicles (customer_id, license_plate, brand, model, year, color, vehicle_type) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?)", values));
            return vehicle.getVehicleId();
        } catch (SQLException e) {
            System.err.println("[VehicleDAO] Loi them xe: " + e.getMessage());
            return -1;
        }
    }

    /** Giá trị các cột khi thêm/sửa: biển số viết hoa, năm không hợp lệ thành NULL, loại xe mặc định SEDAN. */
    private static Object[] values(Vehicle v) {
        return new Object[]{v.getCustomerId(), v.getLicensePlate() != null ? v.getLicensePlate().trim().toUpperCase() : "",
                v.getBrand(), v.getModel(), v.getYear() != null && v.getYear() > 0 ? v.getYear() : null, v.getColor(),
                v.getVehicleType() != null ? v.getVehicleType().toUpperCase() : "SEDAN"};
    }

    /**
     * Cập nhật thông tin phương tiện
     */
    public boolean update(Vehicle vehicle) {
        if (vehicle == null || vehicle.getVehicleId() <= 0) return false;
        List<Object> args = new ArrayList<>(Arrays.asList(values(vehicle)));
        args.add(vehicle.getVehicleId());
        return execute("UPDATE vehicles SET customer_id = ?, license_plate = ?, brand = ?, model = ?, year = ?, color = ?, vehicle_type = ? "
                + "WHERE vehicle_id = ?", args.toArray()) > 0;
    }

    /**
     * Xóa phương tiện
     */
    public boolean delete(int vehicleId) {
        return execute("DELETE FROM vehicles WHERE vehicle_id = ?", vehicleId) > 0;
    }

    /**
     * Kiểm tra quyền sở hữu xe phía máy chủ (Server-side ownership verification)
     * Đảm bảo khách hàng chỉ được xem, sửa, xóa xe thuộc hồ sơ của chính mình!
     */
    public boolean isOwner(int vehicleId, int customerId) {
        return selectOne(false, "SELECT 1 FROM vehicles WHERE vehicle_id = ? AND customer_id = ?", rs -> true, vehicleId, customerId);
    }

    /**
     * Kiểm tra biển số xe đã tồn tại trong hệ thống chưa (trừ xe hiện tại nếu đang sửa)
     */
    public boolean existsByLicensePlate(String licensePlate, Integer excludeVehicleId) {
        if (licensePlate == null || licensePlate.isBlank()) return false;
        // So sánh bỏ khoảng trắng, không phân biệt hoa thường
        String sql = "SELECT 1 FROM vehicles WHERE UPPER(REPLACE(license_plate, ' ', '')) = UPPER(REPLACE(?, ' ', ''))";
        return excludeVehicleId != null
                ? selectOne(false, sql + " AND vehicle_id <> ?", rs -> true, licensePlate.trim(), excludeVehicleId)
                : selectOne(false, sql, rs -> true, licensePlate.trim());
    }

    /**
     * Ánh xạ ResultSet sang Entity Vehicle
     */
    private Vehicle mapResultSetToVehicle(ResultSet rs) throws SQLException {
        Vehicle v = new Vehicle();
        v.setVehicleId(rs.getInt("vehicle_id"));
        v.setCustomerId(rs.getInt("customer_id"));
        v.setLicensePlate(rs.getString("license_plate"));
        v.setBrand(rs.getString("brand"));
        v.setModel(rs.getString("model"));
        v.setYear((Integer) rs.getObject("year"));
        v.setColor(rs.getString("color"));
        v.setVehicleType(rs.getString("vehicle_type"));
        v.setCreatedAt(dateTime(rs, "created_at"));
        // Thông tin chủ xe chỉ có khi câu truy vấn JOIN customers
        try {
            v.setCustomerName(rs.getString("customer_name"));
            v.setCustomerPhone(rs.getString("customer_phone"));
            v.setCustomerCode(rs.getString("customer_code"));
        } catch (SQLException ignored) {}
        return v;
    }
}
