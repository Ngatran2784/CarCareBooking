package model.dao;

import common.DBContext;
import model.bean.Customer;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Data Access Object: CustomerDAO
 * Quản lý truy xuất dữ liệu hồ sơ khách hàng trong SQL Server (Bảng `customers`).
 */
public class CustomerDAO extends DBContext {

    /**
     * Tìm khách hàng theo ID
     */
    public Customer findById(int customerId) {
        return selectOne(null, SELECT_SQL + "WHERE c.customer_id = ?", this::mapResultSetToCustomer, customerId);
    }

    /** Cột chung khi đọc khách hàng, kèm số xe đang sở hữu. */
    private static final String SELECT_SQL = "SELECT c.*, (SELECT COUNT(*) FROM vehicles v WHERE v.customer_id = c.customer_id) "
            + "AS vehicle_count FROM customers c ";

    /**
     * Tìm khách hàng theo User ID (dùng cho phiên đăng nhập của Customer)
     */
    public Customer findByUserId(int userId) {
        return selectOne(null, SELECT_SQL + "WHERE c.user_id = ?", this::mapResultSetToCustomer, userId);
    }

    /**
     * Tìm khách hàng theo số điện thoại
     */
    public Customer findByPhone(String phone) {
        if (phone == null || phone.isBlank()) return null;
        return selectOne(null, SELECT_SQL + "WHERE c.phone = ?", this::mapResultSetToCustomer, phone.trim());
    }

    /**
     * Lấy toàn bộ danh sách khách hàng (kèm số lượng xe)
     */
    public List<Customer> findAll() {
        return select(SELECT_SQL + "ORDER BY c.customer_id DESC", this::mapResultSetToCustomer);
    }

    /**
     * Tìm kiếm khách hàng theo từ khóa (họ tên, SĐT, email, mã KH)
     */
    public List<Customer> search(String keyword) {
        if (keyword == null || keyword.trim().isEmpty()) {
            return findAll();
        }
        String term = "%" + keyword.trim() + "%";
        return select(SELECT_SQL + "WHERE c.full_name LIKE ? OR c.phone LIKE ? OR c.email LIKE ? OR c.customer_code LIKE ? "
                + "ORDER BY c.customer_id DESC", this::mapResultSetToCustomer, term, term, term, term);
    }

    /**
     * Thêm mới một khách hàng
     * @return ID của khách hàng mới tạo (> 0) hoặc -1 nếu lỗi
     */
    public int insert(Customer item) {
        if (item == null) return -1;
        try (Connection conn = getConnection()) {
            int genId = insertKey(conn, "INSERT INTO customers (user_id, customer_code, full_name, phone, email, address, membership_level) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?)", item.getUserId() != null && item.getUserId() > 0 ? item.getUserId() : null,
                    item.getCustomerCode(), item.getFullName(), item.getPhone(), item.getEmail(), item.getAddress(),
                    item.getMembershipLevel() != null ? item.getMembershipLevel() : "STANDARD");
            item.setCustomerId(genId);
            // Chưa có mã khách hàng thì tự sinh CUST-XXXX theo ID
            if (item.getCustomerCode() == null || item.getCustomerCode().isBlank()) {
                item.setCustomerCode(String.format("CUST-%04d", genId));
                execute(conn, "UPDATE customers SET customer_code = ? WHERE customer_id = ?", item.getCustomerCode(), genId);
            }
            return genId;
        } catch (SQLException e) {
            System.err.println("[CustomerDAO] Loi them khach hang: " + e.getMessage());
            return -1;
        }
    }

    /**
     * Cập nhật thông tin khách hàng (Dành cho Quản trị viên / Lễ tân)
     */
    public boolean update(Customer item) {
        if (item == null || item.getCustomerId() <= 0) return false;
        return execute("UPDATE customers SET full_name = ?, phone = ?, email = ?, address = ?, membership_level = ? WHERE customer_id = ?",
                item.getFullName(), item.getPhone(), item.getEmail(), item.getAddress(), item.getMembershipLevel(), item.getCustomerId()) > 0;
    }

    /**
     * Cập nhật thông tin hồ sơ của chính khách hàng và đồng bộ bảng users liên kết.
     */
    public boolean updateProfile(int customerId, String fullName, String phone, String email, String address) {
        try (Connection conn = beginTransaction()) {
            try {
                // Khóa hồ sơ; Optional rỗng nghĩa là hồ sơ không tồn tại, có giá trị null nghĩa là chưa gắn tài khoản
                Optional<Integer> linkedUserId = selectOne(conn, null, "SELECT user_id FROM customers WITH (UPDLOCK, HOLDLOCK) WHERE customer_id = ?",
                        rs -> Optional.ofNullable((Integer) rs.getObject("user_id")), customerId);
                if (linkedUserId == null) {
                    rollback(conn);
                    return false;
                }
                execute(conn, "UPDATE customers SET full_name = ?, phone = ?, email = ?, address = ? WHERE customer_id = ?",
                        fullName, phone, email, address, customerId);
                if (linkedUserId.isPresent()) {
                    execute(conn, "UPDATE users SET full_name = ?, phone = ?, email = ?, updated_at = CURRENT_TIMESTAMP WHERE user_id = ?",
                            fullName, phone, email, linkedUserId.get());
                }
                commit(conn);
                return true;
            } catch (SQLException e) {
                rollback(conn);
                throw e;
            }
        } catch (SQLException e) {
            System.err.println("[CustomerDAO] Loi updateProfile: " + e.getMessage());
            return false;
        }
    }

    /**
     * Kiểm tra trùng email trong bảng customers (và users nếu khác tài khoản liên kết).
     */
    public boolean existsByEmail(String email, Integer excludeCustomerId) {
        if (email == null || email.trim().isEmpty()) return false;
        return exists("LOWER(email) = LOWER(?)", email.trim(), excludeCustomerId);
    }

    /** Có khách hàng khác (trừ excludeCustomerId) thỏa điều kiện; lỗi CSDL coi như không trùng. */
    private boolean exists(String condition, String value, Integer excludeCustomerId) {
        String sql = "SELECT 1 FROM customers WHERE " + condition;
        return excludeCustomerId != null
                ? selectOne(false, sql + " AND customer_id <> ?", rs -> true, value, excludeCustomerId)
                : selectOne(false, sql, rs -> true, value);
    }

    /**
     * Xóa khách hàng
     */
    public boolean delete(int customerId) {
        // Chỉ xóa được khách hàng chưa có xe
        return execute("DELETE FROM customers WHERE customer_id = ? "
                + "AND NOT EXISTS (SELECT 1 FROM vehicles WHERE vehicles.customer_id = customers.customer_id)", customerId) > 0;
    }

    /**
     * Kiểm tra số điện thoại đã tồn tại cho khách hàng khác chưa
     */
    public boolean existsByPhone(String phone, Integer excludeCustomerId) {
        if (phone == null || phone.isBlank()) return false;
        return exists("phone = ?", phone.trim(), excludeCustomerId);
    }

    /**
     * Ánh xạ ResultSet sang Entity Customer
     */
    private Customer mapResultSetToCustomer(ResultSet rs) throws SQLException {
        Customer c = new Customer();
        c.setCustomerId(rs.getInt("customer_id"));
        c.setUserId((Integer) rs.getObject("user_id"));
        c.setCustomerCode(rs.getString("customer_code"));
        c.setFullName(rs.getString("full_name"));
        c.setPhone(rs.getString("phone"));
        c.setEmail(rs.getString("email"));
        c.setAddress(rs.getString("address"));
        c.setMembershipLevel(rs.getString("membership_level"));
        c.setCreatedAt(dateTime(rs, "created_at"));
        c.setUpdatedAt(dateTime(rs, "updated_at"));
        c.setVehicleCount(rs.getInt("vehicle_count"));
        return c;
    }

    /** Lấy hồ sơ khách hàng theo tài khoản, tự động khởi tạo ở hạng STANDARD nếu chưa tồn tại. */
    public Customer findOrCreateByUser(model.bean.User user) {
        if (user == null) return null;
        Customer existing = findByUserId(user.getUserId());
        if (existing != null) return existing;
        Customer created = new Customer();
        created.setUserId(user.getUserId());
        created.setFullName(user.getFullName());
        created.setPhone(user.getPhone());
        created.setEmail(user.getEmail());
        created.setMembershipLevel("STANDARD");
        int genId = insert(created);
        return genId > 0 ? findById(genId) : null;
    }
}
