package model.dao;

import common.DBContext;
import model.bean.Role;
import model.bean.User;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.mindrot.jbcrypt.BCrypt;

/**
 * Data Access Object: UserDAO
 * Quản lý truy xuất dữ liệu tài khoản và vai trò trong hệ thống SQL Server.
 */
public class UserDAO extends DBContext {

    /** Cột chung khi đọc tài khoản kèm vai trò chính (dùng với mapResultSetToUser). */
    private static final String USER_SELECT =
            "SELECT u.user_id, u.username, u.password_hash, u.full_name, u.email, u.phone, "
            + "u.role_id, u.status, u.created_at, u.updated_at, r.role_name, r.description AS role_desc "
            + "FROM users u LEFT JOIN roles r ON u.role_id = r.role_id ";

    private static String hash(String rawPassword) {
        return BCrypt.hashpw(rawPassword, BCrypt.gensalt(10));
    }

    /** Chỉ cho phép các cột này được ghép vào câu SQL (chống SQL injection qua tên cột). */
    private static void checkColumn(String column) {
        if (!List.of("username", "email", "phone").contains(column)) {
            throw new IllegalArgumentException("Cot khong hop le: " + column);
        }
    }

    private static String roleName(Connection conn, int roleId) throws SQLException {
        return selectOne(conn, null, "SELECT role_name FROM roles WHERE role_id = ?", rs -> rs.getString(1), roleId);
    }

    private static Role mapRole(ResultSet rs) throws SQLException {
        Role role = new Role();
        role.setRoleId(rs.getInt("role_id"));
        role.setRoleName(rs.getString("role_name"));
        role.setDescription(rs.getString("description"));
        return role;
    }

    /** Refresh authorization on every protected request; database errors must fail closed. */
    public User authorizationById(int userId) throws SQLException {
        try (Connection c = getConnection()) {
            List<java.util.Map<String, Object>> rows = rows(c,
                    "SELECT u.user_id,u.username,u.full_name,u.email,u.phone,u.role_id,u.status,r.role_name,pr.role_name primary_role "
                    + "FROM users u LEFT JOIN user_roles ur ON ur.user_id=u.user_id "
                    + "LEFT JOIN roles r ON r.role_id=ur.role_id LEFT JOIN roles pr ON pr.role_id=u.role_id WHERE u.user_id=?", userId);
            if (rows.isEmpty()) return null;
            User user = new User();
            user.setUserId(userId);
            user.setUsername((String) rows.get(0).get("username"));
            user.setFullName((String) rows.get(0).get("full_name"));
            user.setStatus((String) rows.get(0).get("status"));
            user.setEmail((String) rows.get(0).get("email"));
            user.setPhone((String) rows.get(0).get("phone"));
            if (rows.get(0).get("role_id") instanceof Number roleId) user.setRoleId(roleId.intValue());
            if (rows.get(0).get("primary_role") != null) {
                Role primary = new Role(); primary.setRoleName((String) rows.get(0).get("primary_role")); user.setRole(primary);
            }
            for (java.util.Map<String, Object> row : rows) {
                if (row.get("role_name") != null) {
                    Role role = new Role();
                    role.setRoleName((String) row.get("role_name"));
                    user.getRoles().add(role);
                }
            }
            return user;
        }
    }

    /**
     * Tìm kiếm người dùng bằng username hoặc email (dùng cho đăng nhập).
     */
    public User findByUsernameOrEmail(String identifier) {
        try {
            return findByUsernameOrEmailStrict(identifier);
        } catch (SQLException e) {
            System.err.println("[UserDAO] Loi khi tim nguoi dung boi identifier (" + identifier + "): " + e.getMessage());
            return null;
        }
    }

    /** Tìm kiếm người dùng bằng username hoặc email, ném SQLException nếu lỗi kết nối/truy vấn CSDL. */
    public User findByUsernameOrEmailStrict(String identifier) throws SQLException {
        if (identifier == null || identifier.isBlank()) {
            return null;
        }
        try (Connection conn = getConnection()) {
            User user = selectOne(conn, null, USER_SELECT + "WHERE u.username = ? OR u.email = ?",
                    this::mapResultSetToUser, identifier.trim(), identifier.trim());
            if (user != null) {
                user.setRoles(findRolesByUserId(user.getUserId()));
            }
            return user;
        }
    }

    /**
     * Xác thực thông tin đăng nhập (ném SQLException nếu CSDL không khả dụng).
     */
    public User authenticateStrictly(String identifier, String rawPassword) throws SQLException {
        if (identifier == null || rawPassword == null) {
            return null;
        }

        User user = findByUsernameOrEmailStrict(identifier);
        if (user == null || user.getPasswordHash() == null) {
            return null;
        }

        try {
            boolean passwordMatches = BCrypt.checkpw(rawPassword, user.getPasswordHash());
            if (passwordMatches) {
                return user;
            }
        } catch (Exception e) {
            System.err.println("[UserDAO] Loi xac thuc BCrypt: " + e.getMessage());
        }

        return null;
    }

    /**
     * Xác thực thông tin đăng nhập:
     * Kiểm tra username/email và đối soát mật khẩu đã băm bằng BCrypt.
     * Trả về User nếu thông tin hợp lệ (bao gồm cả tài khoản LOCKED để Servlet xử lý thông báo),
     * trả về null nếu sai tên đăng nhập hoặc sai mật khẩu.
     */
    public User authenticate(String identifier, String rawPassword) {
        try {
            return authenticateStrictly(identifier, rawPassword);
        } catch (SQLException e) {
            System.err.println("[UserDAO] Loi ket noi CSDL khi xac thuc (" + identifier + "): " + e.getMessage());
            return null;
        }
    }

    /**
     * Tìm kiếm người dùng theo ID.
     */
    public User findById(int userId) {
        return selectOne(null, USER_SELECT + "WHERE u.user_id = ?", rs -> {
            User user = mapResultSetToUser(rs);
            user.setRoles(findRolesByUserId(userId));
            return user;
        }, userId);
    }

    /**
     * Lấy danh sách toàn bộ vai trò của một tài khoản thông qua bảng liên kết user_roles.
     */
    public List<Role> findRolesByUserId(int userId) {
        return select("SELECT r.role_id, r.role_name, r.description FROM roles r "
                + "JOIN user_roles ur ON r.role_id = ur.role_id WHERE ur.user_id = ?", UserDAO::mapRole, userId);
    }

    /**
     * Cập nhật mật khẩu mới đã băm cho người dùng.
     */
    public boolean updatePassword(int userId, String newRawPassword) {
        if (newRawPassword == null || newRawPassword.isBlank()) {
            return false;
        }
        return execute("UPDATE users SET password_hash = ?, updated_at = CURRENT_TIMESTAMP WHERE user_id = ?",
                hash(newRawPassword), userId) > 0;
    }

    /**
     * Cập nhật trạng thái người dùng (ACTIVE, INACTIVE, LOCKED).
     */
    public boolean updateStatus(int userId, String status) {
        try (Connection conn = beginTransaction()) {
            try {
                if (!retainsAdmin(conn, userId, null, status)) {
                    rollback(conn);
                    return false;
                }
                boolean updated = execute(conn, "UPDATE users SET status = ?, updated_at = CURRENT_TIMESTAMP WHERE user_id = ?",
                        status, userId) > 0;
                commit(conn);
                return updated;
            } catch (SQLException | RuntimeException e) {
                rollback(conn);
                throw e;
            }
        } catch (SQLException e) {
            System.err.println("[UserDAO] Loi cap nhat trang thai user (" + userId + "): " + e.getMessage());
            return false;
        }
    }

    /** Serialize changes to administrators, including simultaneous demotions/locks. */
    private boolean retainsAdmin(Connection c, int targetId, String nextRole, String nextStatus) throws SQLException {
        List<java.util.Map<String, Object>> admins = rows(c,
                "SELECT u.user_id FROM users u WITH (UPDLOCK,HOLDLOCK) WHERE u.status='ACTIVE' "
                + "AND EXISTS (SELECT 1 FROM roles r WHERE r.role_name='ADMIN' AND (r.role_id=u.role_id "
                + "OR EXISTS (SELECT 1 FROM user_roles ur WITH (HOLDLOCK) WHERE ur.user_id=u.user_id AND ur.role_id=r.role_id)))");
        boolean targetIsAdmin = admins.stream().anyMatch(row -> number(row,"user_id") == targetId);
        boolean remainsAdmin = "ACTIVE".equals(nextStatus) && (nextRole == null || "ADMIN".equals(nextRole));
        return !targetIsAdmin || remainsAdmin || admins.size() > 1;
    }

    /** Lấy danh sách tất cả vai trò hệ thống. */
    public List<Role> findAllRoles() {
        return select("SELECT role_id, role_name, description FROM roles ORDER BY role_id", UserDAO::mapRole);
    }

    /** Tìm kiếm và lọc người dùng theo từ khóa, vai trò và trạng thái. */
    public List<User> findFiltered(String keyword, String roleFilter, String statusFilter) {
        StringBuilder sql = new StringBuilder(USER_SELECT + "WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            String kw = "%" + keyword.trim() + "%";
            sql.append("AND (u.username LIKE ? OR u.full_name LIKE ? OR u.email LIKE ? OR u.phone LIKE ?) ");
            params.addAll(List.of(kw, kw, kw, kw));
        }
        if (roleFilter != null && !roleFilter.isBlank()) {
            sql.append("AND UPPER(r.role_name) = ? ");
            params.add(roleFilter.trim().toUpperCase());
        }
        if (statusFilter != null && !statusFilter.isBlank()) {
            sql.append("AND UPPER(u.status) = ? ");
            params.add(statusFilter.trim().toUpperCase());
        }
        sql.append("ORDER BY u.user_id ASC");
        return select(sql.toString(), this::mapResultSetToUser, params.toArray());
    }

    /** Kiểm tra trùng cột (username, email, phone) có loại trừ 1 userId. */
    public boolean existsExcluding(String column, String value, Integer excludeUserId) {
        checkColumn(column);
        if (value == null || value.isBlank()) return false;
        String sql = "SELECT 1 FROM users WHERE " + column + " = ?";
        return excludeUserId == null
                ? selectOne(false, sql, rs -> true, value.trim())
                : selectOne(false, sql + " AND user_id <> ?", rs -> true, value.trim(), excludeUserId);
    }

    /** Đếm số tài khoản ADMIN đang hoạt động (trừ 1 userId tùy chọn). */
    public int countActiveAdminsExcluding(Integer excludeUserId) {
        String sql = "SELECT COUNT(*) FROM users u JOIN roles r ON u.role_id = r.role_id "
                + "WHERE r.role_name = 'ADMIN' AND u.status = 'ACTIVE'";
        return excludeUserId == null
                ? selectOne(0, sql, rs -> rs.getInt(1))
                : selectOne(0, sql + " AND u.user_id <> ?", rs -> rs.getInt(1), excludeUserId);
    }

    /** Tạo tài khoản mới kèm vai trò và tự động đồng bộ hồ sơ customers hoặc employees+staff. */
    public String createUserByAdmin(String username, String rawPassword, String fullName,
                                    String email, String phone, int roleId, String status) {
        try (Connection conn = beginTransaction()) {
            try {
                String roleName = roleName(conn, roleId);
                if (roleName == null) {
                    rollback(conn);
                    return "Vai trò được chọn không tồn tại.";
                }
                int newUserId = insertKey(conn, "INSERT INTO users (username, password_hash, full_name, email, phone, role_id, status) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)", username.trim(), hash(rawPassword), fullName.trim(),
                        email.trim(), phone.trim(), roleId, status);
                execute(conn, "INSERT INTO user_roles (user_id, role_id) VALUES (?, ?)", newUserId, roleId);
                syncRoleProfile(conn, newUserId, roleName, fullName.trim(), phone.trim(), email.trim());
                commit(conn);
                return null;
            } catch (SQLException e) {
                rollback(conn);
                throw e;
            }
        } catch (SQLException e) {
            return isDuplicateKey(e) ? "Tên đăng nhập, email hoặc số điện thoại đã tồn tại trong hệ thống."
                    : "Không thể tạo tài khoản do lỗi dữ liệu.";
        }
    }

    /** Cập nhật thông tin, vai trò, trạng thái và mật khẩu tùy chọn của tài khoản bởi ADMIN. */
    public String updateUserByAdmin(int userId, String fullName, String email, String phone,
                                    int roleId, String status, String newRawPassword) {
        try (Connection conn = beginTransaction()) {
            try {
                String roleName = roleName(conn, roleId);
                if (roleName == null) {
                    rollback(conn);
                    return "Vai trò được chọn không tồn tại.";
                }
                if (!retainsAdmin(conn, userId, roleName, status)) {
                    rollback(conn);
                    return "Hệ thống phải giữ tối thiểu 1 ADMIN đang hoạt động.";
                }
                // Để trống mật khẩu mới nghĩa là giữ nguyên mật khẩu cũ
                boolean newPassword = newRawPassword != null && !newRawPassword.isBlank();
                int updated = execute(conn, "UPDATE users SET full_name=?, email=?, phone=?, role_id=?, status=?, "
                                + (newPassword ? "password_hash=?, " : "") + "updated_at=CURRENT_TIMESTAMP WHERE user_id=?",
                        newPassword
                                ? new Object[]{fullName.trim(), email.trim(), phone.trim(), roleId, status, hash(newRawPassword), userId}
                                : new Object[]{fullName.trim(), email.trim(), phone.trim(), roleId, status, userId});
                if (updated == 0) {
                    rollback(conn);
                    return "Không tìm thấy tài khoản cần cập nhật.";
                }
                execute(conn, "DELETE FROM user_roles WHERE user_id = ?", userId);
                execute(conn, "INSERT INTO user_roles (user_id, role_id) VALUES (?, ?)", userId, roleId);
                syncRoleProfile(conn, userId, roleName, fullName.trim(), phone.trim(), email.trim());
                commit(conn);
                return null;
            } catch (SQLException e) {
                rollback(conn);
                throw e;
            }
        } catch (SQLException e) {
            return isDuplicateKey(e) ? "Email hoặc số điện thoại đã thuộc về tài khoản khác."
                    : "Không thể cập nhật tài khoản do lỗi dữ liệu.";
        }
    }

    /** Cập nhật hồ sơ cá nhân của chính người dùng (đồng bộ users + customers/employees). */
    public String updateSelfProfile(int userId, String fullName, String email, String phone) {
        Object[] args = {fullName.trim(), email.trim(), phone.trim(), userId};
        try (Connection conn = beginTransaction()) {
            try {
                // Đồng bộ cả hồ sơ khách hàng / nhân viên gắn với tài khoản
                execute(conn, "UPDATE users SET full_name=?, email=?, phone=?, updated_at=CURRENT_TIMESTAMP WHERE user_id=?", args);
                execute(conn, "UPDATE customers SET full_name=?, email=?, phone=? WHERE user_id=?", args);
                execute(conn, "UPDATE employees SET full_name=?, email=?, phone=?, updated_at=CURRENT_TIMESTAMP WHERE user_id=?", args);
                commit(conn);
                return null;
            } catch (SQLException e) {
                rollback(conn);
                throw e;
            }
        } catch (SQLException e) {
            return isDuplicateKey(e) ? "Email hoặc số điện thoại đã được tài khoản khác sử dụng."
                    : "Không thể cập nhật hồ sơ cá nhân.";
        }
    }

    /** Đổi mật khẩu sau khi xác thực mật khẩu hiện tại. */
    public String changePasswordWithVerify(int userId, String currentPassword, String newPassword) {
        User u = findById(userId);
        if (u == null) return "Tài khoản không tồn tại.";
        if (currentPassword == null || !BCrypt.checkpw(currentPassword, u.getPasswordHash())) {
            return "Mật khẩu hiện tại không chính xác.";
        }
        return updatePassword(userId, newPassword) ? null : "Không thể cập nhật mật khẩu.";
    }

    private void syncRoleProfile(Connection conn, int userId, String roleName,
                                 String fullName, String phone, String email) throws SQLException {
        if ("CUSTOMER".equalsIgnoreCase(roleName)) {
            boolean hasProfile = selectOne(conn, false, "SELECT customer_id FROM customers WHERE user_id = ?", rs -> true, userId);
            if (hasProfile) {
                execute(conn, "UPDATE customers SET full_name=?, phone=?, email=? WHERE user_id=?", fullName, phone, email, userId);
            } else {
                // Gắn với hồ sơ khách do lễ tân tạo trước (cùng SĐT, chưa có tài khoản), nếu không thì tạo mới
                int linked = phone == null || phone.isBlank() ? 0 : execute(conn,
                        "UPDATE customers SET user_id = ?, full_name = ?, email = COALESCE(NULLIF(?, ''), email) "
                        + "WHERE phone = ? AND user_id IS NULL", userId, fullName, email, phone);
                if (linked == 0) {
                    execute(conn, "INSERT INTO customers (user_id, customer_code, full_name, phone, email, membership_level) "
                            + "SELECT source.user_id, source.customer_code, source.full_name, source.phone, source.email, 'STANDARD' "
                            + "FROM (VALUES (CAST(? AS int), ?, ?, ?, ?)) source(user_id, customer_code, full_name, phone, email) "
                            + "WHERE NOT EXISTS (SELECT 1 FROM customers WITH (UPDLOCK, HOLDLOCK) "
                            + "WHERE user_id = source.user_id OR customer_code = source.customer_code OR phone = source.phone)",
                            userId, String.format("CUST-%04d", userId), fullName, phone, email);
                }
            }
            execute(conn, "UPDATE staff SET status = 'OFF_DUTY' WHERE user_id = ?", userId);
            return;
        }

        String position = switch (roleName.toUpperCase()) {
            case "ADMIN" -> "Quản trị hệ thống";
            case "MANAGER" -> "Quản lý cơ sở";
            case "RECEPTIONIST" -> "Nhân viên lễ tân";
            default -> "Kỹ thuật viên chăm sóc xe";
        };
        Integer employeeId = selectOne(conn, null, "SELECT employee_id FROM employees WHERE user_id = ?", rs -> rs.getInt(1), userId);
        if (employeeId != null) {
            execute(conn, "UPDATE employees SET full_name=?, phone=?, email=?, position=?, updated_at=CURRENT_TIMESTAMP "
                    + "WHERE employee_id=?", fullName, phone, email, position, employeeId);
        } else {
            employeeId = insertKey(conn, "INSERT INTO employees (user_id, employee_code, full_name, phone, email, position, status) "
                    + "VALUES (?, ?, ?, ?, ?, ?, 'ACTIVE')", userId, String.format("EMP-%04d", userId), fullName, phone, email, position);
        }
        execute(conn, "MERGE staff WITH (HOLDLOCK) AS target "
                + "USING (VALUES (CAST(? AS int), CAST(? AS int), ?)) AS source(employee_id, user_id, position) "
                + "ON target.user_id = source.user_id "
                + "WHEN MATCHED THEN UPDATE SET employee_id = source.employee_id, position = source.position "
                + "WHEN NOT MATCHED THEN INSERT (employee_id, user_id, position, experience_level, status) "
                + "VALUES (source.employee_id, source.user_id, source.position, N'Nhân sự chính thức', 'AVAILABLE');",
                employeeId, userId, position);
    }

    /** Kiểm tra giá trị đã tồn tại trong users ở cột cho trước (username, email, phone). */
    public boolean exists(String column, String value) {
        checkColumn(column);
        // Lỗi CSDL thì coi như đã tồn tại để không tạo trùng
        return selectOne(true, "SELECT CASE WHEN EXISTS (SELECT 1 FROM users WHERE " + column + " = ?) THEN 1 ELSE 0 END",
                rs -> rs.getInt(1) == 1, value);
    }

    /** Mã trả về của registerCustomer khi username/email/phone bị trùng. */
    public static final int REGISTER_DUPLICATE = -1;
    /** Mã trả về của registerCustomer khi gặp lỗi khác. */
    public static final int REGISTER_ERROR = 0;

    /**
     * Đăng ký tài khoản khách hàng trong một giao dịch duy nhất:
     * users (vai trò CUSTOMER) + user_roles + customers (liên kết 1-1 qua customers.user_id).
     * Nếu số điện thoại đã có hồ sơ khách hàng do lễ tân tạo trước đó (chưa gắn tài khoản)
     * và cùng email thì hồ sơ đó được liên kết với tài khoản mới thay vì tạo bản sao.
     *
     * @return user_id mới (&gt; 0), {@link #REGISTER_DUPLICATE} hoặc {@link #REGISTER_ERROR}
     */
    public int registerCustomer(String username, String rawPassword, String fullName,
                                String email, String phone, String address) {
        try (Connection conn = beginTransaction()) {
            try {
                Integer roleId = selectOne(conn, null, "SELECT role_id FROM roles WHERE role_name = 'CUSTOMER'", rs -> rs.getInt(1));
                if (roleId == null) {
                    rollback(conn);
                    return REGISTER_ERROR;
                }
                int userId = insertKey(conn, "INSERT INTO users (username, password_hash, full_name, email, phone, role_id, status) "
                        + "VALUES (?, ?, ?, ?, ?, ?, 'ACTIVE')", username, hash(rawPassword), fullName, email, phone, roleId);
                execute(conn, "INSERT INTO user_roles (user_id, role_id) VALUES (?, ?)", userId, roleId);

                // Liên kết với hồ sơ khách hàng có sẵn (cùng SĐT và email, chưa gắn tài khoản) hoặc tạo mới
                int linked = execute(conn, "UPDATE customers SET user_id = ?, full_name = ? "
                        + "WHERE phone = ? AND user_id IS NULL AND LOWER(email) = LOWER(?)", userId, fullName, phone, email);
                if (linked == 0) {
                    int customerId = insertKey(conn, "INSERT INTO customers (user_id, full_name, phone, email, address) "
                            + "VALUES (?, ?, ?, ?, ?)", userId, fullName, phone, email, address);
                    execute(conn, "UPDATE customers SET customer_code = ? WHERE customer_id = ?",
                            String.format("CUST-%04d", customerId), customerId);
                }
                commit(conn);
                return userId;
            } catch (SQLException e) {
                rollback(conn);
                throw e;
            }
        } catch (SQLException e) {
            if (isDuplicateKey(e) || e instanceof java.sql.SQLIntegrityConstraintViolationException) {
                return REGISTER_DUPLICATE;
            }
            System.err.println("[UserDAO] Loi dang ky khach hang: " + e.getMessage());
            return REGISTER_ERROR;
        }
    }

    /** Tìm tài khoản ACTIVE theo email (dùng cho quên mật khẩu). */
    public User findActiveByEmail(String email) {
        User user = findByUsernameOrEmail(email);
        if (user != null && user.getEmail() != null
                && user.getEmail().equalsIgnoreCase(email.trim()) && user.isActive() && !user.isLocked()) {
            return user;
        }
        return null;
    }

    /**
     * Ánh xạ từ dòng ResultSet sang đối tượng User.
     */
    private User mapResultSetToUser(ResultSet rs) throws SQLException {
        User user = new User();
        user.setUserId(rs.getInt("user_id"));
        user.setUsername(rs.getString("username"));
        user.setPasswordHash(rs.getString("password_hash"));
        user.setFullName(rs.getString("full_name"));
        user.setEmail(rs.getString("email"));
        user.setPhone(rs.getString("phone"));
        user.setRoleId(rs.getInt("role_id"));
        user.setStatus(rs.getString("status"));

        user.setCreatedAt(dateTime(rs, "created_at"));
        user.setUpdatedAt(dateTime(rs, "updated_at"));
        String roleName = rs.getString("role_name");
        if (roleName != null) {
            Role role = new Role(user.getRoleId(), roleName, rs.getString("role_desc"));
            user.setRole(role);
        }

        return user;
    }
}
