package com.carcare.dal;

import com.carcare.model.Role;
import com.carcare.model.User;
import org.mindrot.jbcrypt.BCrypt;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * Data Access Object: UserDAO
 * Quản lý truy xuất dữ liệu tài khoản và vai trò trong hệ thống SQL Server.
 */
public class UserDAO extends DBContext {

    /** Refresh authorization on every protected request; database errors must fail closed. */
    public User authorizationById(int userId) throws SQLException {
        try (Connection c = getConnection()) {
            List<java.util.Map<String, Object>> rows = JobDAO.rows(c,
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
        if (identifier == null || identifier.trim().isEmpty()) {
            return null;
        }

        String sql = "SELECT u.user_id, u.username, u.password_hash, u.full_name, u.email, u.phone, "
                   + "       u.role_id, u.status, u.created_at, u.updated_at, "
                   + "       r.role_name, r.description AS role_desc "
                   + "FROM users u "
                   + "LEFT JOIN roles r ON u.role_id = r.role_id "
                   + "WHERE u.username = ? OR u.email = ?";

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, identifier.trim());
            stmt.setString(2, identifier.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    User user = mapResultSetToUser(rs);
                    user.setRoles(findRolesByUserId(user.getUserId()));
                    return user;
                }
            }
        }

        return null;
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
        String sql = "SELECT u.user_id, u.username, u.password_hash, u.full_name, u.email, u.phone, "
                   + "       u.role_id, u.status, u.created_at, u.updated_at, "
                   + "       r.role_name, r.description AS role_desc "
                   + "FROM users u "
                   + "LEFT JOIN roles r ON u.role_id = r.role_id "
                   + "WHERE u.user_id = ?";

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {

                if (rs.next()) {
                    User user = mapResultSetToUser(rs);
                    user.setRoles(findRolesByUserId(userId));
                    return user;
                }
            }
        } catch (SQLException e) {
            System.err.println("[UserDAO] Loi tim nguoi dung theo ID (" + userId + "): " + e.getMessage());
        }

        return null;
    }

    /**
     * Lấy danh sách toàn bộ vai trò của một tài khoản thông qua bảng liên kết user_roles.
     */
    public List<Role> findRolesByUserId(int userId) {
        List<Role> roles = new ArrayList<>();
        String sql = "SELECT r.role_id, r.role_name, r.description, r.created_at "
                   + "FROM roles r "
                   + "INNER JOIN user_roles ur ON r.role_id = ur.role_id "
                   + "WHERE ur.user_id = ?";

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {

                while (rs.next()) {
                    Role role = new Role();
                    role.setRoleId(rs.getInt("role_id"));
                    role.setRoleName(rs.getString("role_name"));
                    role.setDescription(rs.getString("description"));
                    Timestamp ts = rs.getTimestamp("created_at");
                    if (ts != null) {
                        role.setCreatedAt(ts.toLocalDateTime());
                    }
                    roles.add(role);
                }
            }
        } catch (SQLException e) {
            System.err.println("[UserDAO] Loi lay danh sach vai tro cua user (" + userId + "): " + e.getMessage());
        }

        return roles;
    }

    /**
     * Cập nhật mật khẩu mới đã băm cho người dùng.
     */
    public boolean updatePassword(int userId, String newRawPassword) {
        if (newRawPassword == null || newRawPassword.trim().isEmpty()) {
            return false;
        }

        String hashedPassword = BCrypt.hashpw(newRawPassword, BCrypt.gensalt(10));
        String sql = "UPDATE users SET password_hash = ?, updated_at = CURRENT_TIMESTAMP WHERE user_id = ?";

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, hashedPassword);
            stmt.setInt(2, userId);
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("[UserDAO] Loi cap nhat mat khau cho user (" + userId + "): " + e.getMessage());
            return false;
        }
    }

    /**
     * Cập nhật trạng thái người dùng (ACTIVE, INACTIVE, LOCKED).
     */
    public boolean updateStatus(int userId, String status) {
        String sql = "UPDATE users SET status = ?, updated_at = CURRENT_TIMESTAMP WHERE user_id = ?";

        try (Connection conn = beginTransaction()) {
            try {
                if (!retainsAdmin(conn, userId, null, status)) { rollback(conn); return false; }
                try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setString(1, status);
                    stmt.setInt(2, userId);
                    boolean updated = stmt.executeUpdate() > 0;
                    commit(conn); return updated;
                }
            } catch (SQLException | RuntimeException e) { rollback(conn); throw e; }
        } catch (SQLException e) {
            System.err.println("[UserDAO] Loi cap nhat trang thai user (" + userId + "): " + e.getMessage());
            return false;
        }
    }

    /** Serialize changes to administrators, including simultaneous demotions/locks. */
    private boolean retainsAdmin(Connection c, int targetId, String nextRole, String nextStatus) throws SQLException {
        List<java.util.Map<String, Object>> admins = JobDAO.rows(c,
                "SELECT u.user_id FROM users u WITH (UPDLOCK,HOLDLOCK) WHERE u.status='ACTIVE' "
                + "AND EXISTS (SELECT 1 FROM roles r WHERE r.role_name='ADMIN' AND (r.role_id=u.role_id "
                + "OR EXISTS (SELECT 1 FROM user_roles ur WITH (HOLDLOCK) WHERE ur.user_id=u.user_id AND ur.role_id=r.role_id)))");
        boolean targetIsAdmin = admins.stream().anyMatch(row -> JobDAO.number(row,"user_id") == targetId);
        boolean remainsAdmin = "ACTIVE".equals(nextStatus) && (nextRole == null || "ADMIN".equals(nextRole));
        return !targetIsAdmin || remainsAdmin || admins.size() > 1;
    }

    /** Kiểm tra trạng thái khóa/ngừng hoạt động trực tiếp từ CSDL cho AuthFilter. */
    public boolean isLockedOrInactive(int userId) {
        String sql = "SELECT status FROM users WHERE user_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return !"ACTIVE".equalsIgnoreCase(rs.getString("status"));
                }
                return true;
            }
        } catch (SQLException e) {
            return false;
        }
    }

    /** Lấy danh sách tất cả vai trò hệ thống. */
    public List<Role> findAllRoles() {
        List<Role> roles = new ArrayList<>();
        String sql = "SELECT role_id, role_name, description FROM roles ORDER BY role_id ASC";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Role r = new Role();
                r.setRoleId(rs.getInt("role_id"));
                r.setRoleName(rs.getString("role_name"));
                r.setDescription(rs.getString("description"));
                roles.add(r);
            }
        } catch (SQLException e) {
            System.err.println("[UserDAO] Loi findAllRoles: " + e.getMessage());
        }
        return roles;
    }

    /** Tìm kiếm và lọc người dùng theo từ khóa, vai trò và trạng thái. */
    public List<User> findFiltered(String keyword, String roleFilter, String statusFilter) {
        List<User> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
                "SELECT u.user_id, u.username, u.password_hash, u.full_name, u.email, u.phone, "
                + "u.role_id, u.status, u.created_at, u.updated_at, "
                + "r.role_name, r.description AS role_desc "
                + "FROM users u LEFT JOIN roles r ON u.role_id = r.role_id WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (keyword != null && !keyword.trim().isEmpty()) {
            String kw = "%" + keyword.trim() + "%";
            sql.append("AND (u.username LIKE ? OR u.full_name LIKE ? OR u.email LIKE ? OR u.phone LIKE ?) ");
            params.add(kw);
            params.add(kw);
            params.add(kw);
            params.add(kw);
        }
        if (roleFilter != null && !roleFilter.trim().isEmpty()) {
            sql.append("AND UPPER(r.role_name) = ? ");
            params.add(roleFilter.trim().toUpperCase());
        }
        if (statusFilter != null && !statusFilter.trim().isEmpty()) {
            sql.append("AND UPPER(u.status) = ? ");
            params.add(statusFilter.trim().toUpperCase());
        }
        sql.append("ORDER BY u.user_id ASC");

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapResultSetToUser(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("[UserDAO] Loi findFiltered: " + e.getMessage());
        }
        return list;
    }

    /** Kiểm tra trùng cột (username, email, phone) có loại trừ 1 userId. */
    public boolean existsExcluding(String column, String value, Integer excludeUserId) {
        if (!("username".equals(column) || "email".equals(column) || "phone".equals(column))) {
            throw new IllegalArgumentException("Cot khong hop le: " + column);
        }
        if (value == null || value.trim().isEmpty()) return false;
        String sql = "SELECT 1 FROM users WHERE " + column + " = ?"
                + (excludeUserId != null ? " AND user_id <> ?" : "");
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, value.trim());
            if (excludeUserId != null) ps.setInt(2, excludeUserId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            return false;
        }
    }

    /** Đếm số tài khoản ADMIN đang hoạt động (trừ 1 userId tùy chọn). */
    public int countActiveAdminsExcluding(Integer excludeUserId) {
        String sql = "SELECT COUNT(*) FROM users u JOIN roles r ON u.role_id = r.role_id "
                + "WHERE r.role_name = 'ADMIN' AND u.status = 'ACTIVE'"
                + (excludeUserId != null ? " AND u.user_id <> ?" : "");
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (excludeUserId != null) ps.setInt(1, excludeUserId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt(1);
            }
        } catch (SQLException ignored) {}
        return 0;
    }

    /** Tạo tài khoản mới kèm vai trò và tự động đồng bộ hồ sơ customers hoặc employees+staff. */
    public String createUserByAdmin(String username, String rawPassword, String fullName,
                                    String email, String phone, int roleId, String status) {
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                String roleName = null;
                try (PreparedStatement ps = conn.prepareStatement("SELECT role_name FROM roles WHERE role_id = ?")) {
                    ps.setInt(1, roleId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) roleName = rs.getString("role_name");
                    }
                }
                if (roleName == null) {
                    conn.rollback();
                    return "Vai trò được chọn không tồn tại.";
                }


                String hash = BCrypt.hashpw(rawPassword, BCrypt.gensalt(10));
                int newUserId;
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO users (username, password_hash, full_name, email, phone, role_id, status) VALUES (?, ?, ?, ?, ?, ?, ?)",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, username.trim());
                    ps.setString(2, hash);
                    ps.setString(3, fullName.trim());
                    ps.setString(4, email.trim());
                    ps.setString(5, phone.trim());
                    ps.setInt(6, roleId);
                    ps.setString(7, status);
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        if (!rs.next()) throw new SQLException("Khong lay duoc user_id.");
                        newUserId = rs.getInt(1);
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement("INSERT INTO user_roles (user_id, role_id) VALUES (?, ?)")) {
                    ps.setInt(1, newUserId);
                    ps.setInt(2, roleId);
                    ps.executeUpdate();
                }

                syncRoleProfile(conn, newUserId, roleName, fullName.trim(), phone.trim(), email.trim());

                conn.commit();
                return null;
            } catch (SQLException e) {
                rollback(conn);
                throw e;
            }
        } catch (SQLException e) {
            if (isDuplicateKey(e)) {
                return "Tên đăng nhập, email hoặc số điện thoại đã tồn tại trong hệ thống.";
            }
            return "Không thể tạo tài khoản do lỗi dữ liệu.";
        }
    }

    /** Cập nhật thông tin, vai trò, trạng thái và mật khẩu tùy chọn của tài khoản bởi ADMIN. */
    public String updateUserByAdmin(int userId, String fullName, String email, String phone,
                                    int roleId, String status, String newRawPassword) {
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                String roleName = null;
                try (PreparedStatement ps = conn.prepareStatement("SELECT role_name FROM roles WHERE role_id = ?")) {
                    ps.setInt(1, roleId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) roleName = rs.getString("role_name");
                    }
                }
                if (roleName == null) {
                    conn.rollback();
                    return "Vai trò được chọn không tồn tại.";
                }

                if (!retainsAdmin(conn, userId, roleName, status)) {
                    conn.rollback(); return "Hệ thống phải giữ tối thiểu 1 ADMIN đang hoạt động.";
                }

                if (newRawPassword != null && !newRawPassword.isBlank()) {
                    String hash = BCrypt.hashpw(newRawPassword, BCrypt.gensalt(10));
                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE users SET full_name=?, email=?, phone=?, role_id=?, status=?, password_hash=?, updated_at=CURRENT_TIMESTAMP WHERE user_id=?")) {
                        ps.setString(1, fullName.trim());
                        ps.setString(2, email.trim());
                        ps.setString(3, phone.trim());
                        ps.setInt(4, roleId);
                        ps.setString(5, status);
                        ps.setString(6, hash);
                        ps.setInt(7, userId);
                        if (ps.executeUpdate() == 0) {
                            conn.rollback();
                            return "Không tìm thấy tài khoản cần cập nhật.";
                        }
                    }
                } else {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE users SET full_name=?, email=?, phone=?, role_id=?, status=?, updated_at=CURRENT_TIMESTAMP WHERE user_id=?")) {
                        ps.setString(1, fullName.trim());
                        ps.setString(2, email.trim());
                        ps.setString(3, phone.trim());
                        ps.setInt(4, roleId);
                        ps.setString(5, status);
                        ps.setInt(6, userId);
                        if (ps.executeUpdate() == 0) {
                            conn.rollback();
                            return "Không tìm thấy tài khoản cần cập nhật.";
                        }
                    }
                }

                try (PreparedStatement del = conn.prepareStatement("DELETE FROM user_roles WHERE user_id = ?")) {
                    del.setInt(1, userId);
                    del.executeUpdate();
                }
                try (PreparedStatement ins = conn.prepareStatement("INSERT INTO user_roles (user_id, role_id) VALUES (?, ?)")) {
                    ins.setInt(1, userId);
                    ins.setInt(2, roleId);
                    ins.executeUpdate();
                }

                syncRoleProfile(conn, userId, roleName, fullName.trim(), phone.trim(), email.trim());

                conn.commit();
                return null;
            } catch (SQLException e) {
                rollback(conn);
                throw e;
            }
        } catch (SQLException e) {
            if (isDuplicateKey(e)) {
                return "Email hoặc số điện thoại đã thuộc về tài khoản khác.";
            }
            return "Không thể cập nhật tài khoản do lỗi dữ liệu.";
        }
    }

    /** Cập nhật hồ sơ cá nhân của chính người dùng (đồng bộ users + customers/employees). */
    public String updateSelfProfile(int userId, String fullName, String email, String phone) {
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE users SET full_name=?, email=?, phone=?, updated_at=CURRENT_TIMESTAMP WHERE user_id=?")) {
                    ps.setString(1, fullName.trim());
                    ps.setString(2, email.trim());
                    ps.setString(3, phone.trim());
                    ps.setInt(4, userId);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE customers SET full_name=?, email=?, phone=? WHERE user_id=?")) {
                    ps.setString(1, fullName.trim());
                    ps.setString(2, email.trim());
                    ps.setString(3, phone.trim());
                    ps.setInt(4, userId);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE employees SET full_name=?, email=?, phone=?, updated_at=CURRENT_TIMESTAMP WHERE user_id=?")) {
                    ps.setString(1, fullName.trim());
                    ps.setString(2, email.trim());
                    ps.setString(3, phone.trim());
                    ps.setInt(4, userId);
                    ps.executeUpdate();
                }

                conn.commit();
                return null;
            } catch (SQLException e) {
                rollback(conn);
                throw e;
            }
        } catch (SQLException e) {
            if (isDuplicateKey(e)) {
                return "Email hoặc số điện thoại đã được tài khoản khác sử dụng.";
            }
            return "Không thể cập nhật hồ sơ cá nhân.";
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
            boolean hasCust = false;
            try (PreparedStatement ps = conn.prepareStatement("SELECT customer_id FROM customers WHERE user_id = ?")) {
                ps.setInt(1, userId);
                try (ResultSet rs = ps.executeQuery()) { hasCust = rs.next(); }
            }
            if (hasCust) {
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE customers SET full_name=?, phone=?, email=? WHERE user_id=?")) {
                    ps.setString(1, fullName);
                    ps.setString(2, phone);
                    ps.setString(3, email);
                    ps.setInt(4, userId);
                    ps.executeUpdate();
                }
            } else {
                int linked = 0;
                if (phone != null && !phone.isBlank()) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE customers SET user_id = ?, full_name = ?, email = COALESCE(NULLIF(?, ''), email) "
                            + "WHERE phone = ? AND user_id IS NULL")) {
                        ps.setInt(1, userId);
                        ps.setString(2, fullName);
                        ps.setString(3, email);
                        ps.setString(4, phone);
                        linked = ps.executeUpdate();
                    }
                }
                if (linked == 0) {
                    String code = String.format("CUST-%04d", userId);
                    try (PreparedStatement ps = conn.prepareStatement(
                            "INSERT INTO customers (user_id, customer_code, full_name, phone, email, membership_level) "
                            + "SELECT source.user_id, source.customer_code, source.full_name, source.phone, source.email, 'STANDARD' "
                            + "FROM (VALUES (CAST(? AS int), ?, ?, ?, ?)) source(user_id, customer_code, full_name, phone, email) "
                            + "WHERE NOT EXISTS (SELECT 1 FROM customers WITH (UPDLOCK, HOLDLOCK) "
                            + "WHERE user_id = source.user_id OR customer_code = source.customer_code OR phone = source.phone)")) {
                        ps.setInt(1, userId);
                        ps.setString(2, code);
                        ps.setString(3, fullName);
                        ps.setString(4, phone);
                        ps.setString(5, email);
                        ps.executeUpdate();
                    }
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE staff SET status = 'OFF_DUTY' WHERE user_id = ?")) {
                ps.setInt(1, userId);
                ps.executeUpdate();
            }
        } else {
            String position = switch (roleName.toUpperCase()) {
                case "ADMIN" -> "Quản trị hệ thống";
                case "MANAGER" -> "Quản lý cơ sở";
                case "RECEPTIONIST" -> "Nhân viên lễ tân";
                default -> "Kỹ thuật viên chăm sóc xe";
            };
            Integer empId = null;
            try (PreparedStatement ps = conn.prepareStatement("SELECT employee_id FROM employees WHERE user_id = ?")) {
                ps.setInt(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) empId = rs.getInt(1);
                }
            }
            if (empId != null) {
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE employees SET full_name=?, phone=?, email=?, position=?, updated_at=CURRENT_TIMESTAMP WHERE employee_id=?")) {
                    ps.setString(1, fullName);
                    ps.setString(2, phone);
                    ps.setString(3, email);
                    ps.setString(4, position);
                    ps.setInt(5, empId);
                    ps.executeUpdate();
                }
            } else {
                String empCode = String.format("EMP-%04d", userId);
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO employees (user_id, employee_code, full_name, phone, email, position, status) VALUES (?, ?, ?, ?, ?, ?, 'ACTIVE')",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, userId);
                    ps.setString(2, empCode);
                    ps.setString(3, fullName);
                    ps.setString(4, phone);
                    ps.setString(5, email);
                    ps.setString(6, position);
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        if (rs.next()) empId = rs.getInt(1);
                    }
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "MERGE staff WITH (HOLDLOCK) AS target "
                    + "USING (VALUES (CAST(? AS int), CAST(? AS int), ?)) AS source(employee_id, user_id, position) "
                    + "ON target.user_id = source.user_id "
                    + "WHEN MATCHED THEN UPDATE SET employee_id = source.employee_id, position = source.position "
                    + "WHEN NOT MATCHED THEN INSERT (employee_id, user_id, position, experience_level, status) "
                    + "VALUES (source.employee_id, source.user_id, source.position, N'Nhân sự chính thức', 'AVAILABLE');")) {
                if (empId != null) ps.setInt(1, empId);
                else ps.setNull(1, java.sql.Types.INTEGER);
                ps.setInt(2, userId);
                ps.setString(3, position);
                ps.executeUpdate();
            }
        }
    }

    /** Kiểm tra giá trị đã tồn tại trong users ở cột cho trước (username, email, phone). */
    public boolean exists(String column, String value) {
        if (!("username".equals(column) || "email".equals(column) || "phone".equals(column))) {
            throw new IllegalArgumentException("Cot khong hop le: " + column);
        }
        String sql = "SELECT 1 FROM users WHERE " + column + " = ?";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, value);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            System.err.println("[UserDAO] Loi kiem tra ton tai " + column + ": " + e.getMessage());
            return true; // an toàn: coi như đã tồn tại để không tạo trùng khi lỗi
        }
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
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                int roleId;
                try (PreparedStatement ps = conn.prepareStatement("SELECT role_id FROM roles WHERE role_name = 'CUSTOMER'");
                     ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        conn.rollback();
                        return REGISTER_ERROR;
                    }
                    roleId = rs.getInt(1);
                }

                int userId;
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO users (username, password_hash, full_name, email, phone, role_id, status) "
                      + "VALUES (?, ?, ?, ?, ?, ?, 'ACTIVE')", java.sql.Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, username);
                    ps.setString(2, BCrypt.hashpw(rawPassword, BCrypt.gensalt(10)));
                    ps.setString(3, fullName);
                    ps.setString(4, email);
                    ps.setString(5, phone);
                    ps.setInt(6, roleId);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (!keys.next()) {
                            conn.rollback();
                            return REGISTER_ERROR;
                        }
                        userId = keys.getInt(1);
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO user_roles (user_id, role_id) VALUES (?, ?)")) {
                    ps.setInt(1, userId);
                    ps.setInt(2, roleId);
                    ps.executeUpdate();
                }

                // Liên kết với hồ sơ khách hàng có sẵn (cùng SĐT và email, chưa gắn tài khoản) hoặc tạo mới
                int linked;
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE customers SET user_id = ?, full_name = ? "
                      + "WHERE phone = ? AND user_id IS NULL AND LOWER(email) = LOWER(?)")) {
                    ps.setInt(1, userId);
                    ps.setString(2, fullName);
                    ps.setString(3, phone);
                    ps.setString(4, email);
                    linked = ps.executeUpdate();
                }
                if (linked == 0) {
                    int customerId;
                    try (PreparedStatement ps = conn.prepareStatement(
                            "INSERT INTO customers (user_id, full_name, phone, email, address) VALUES (?, ?, ?, ?, ?)",
                            java.sql.Statement.RETURN_GENERATED_KEYS)) {
                        ps.setInt(1, userId);
                        ps.setString(2, fullName);
                        ps.setString(3, phone);
                        ps.setString(4, email);
                        ps.setString(5, address);
                        ps.executeUpdate();
                        try (ResultSet keys = ps.getGeneratedKeys()) {
                            keys.next();
                            customerId = keys.getInt(1);
                        }
                    }
                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE customers SET customer_code = ? WHERE customer_id = ?")) {
                        ps.setString(1, String.format("CUST-%04d", customerId));
                        ps.setInt(2, customerId);
                        ps.executeUpdate();
                    }
                }

                conn.commit();
                return userId;
            } catch (SQLException e) {
                rollback(conn);
                throw e;
            }
        } catch (java.sql.SQLIntegrityConstraintViolationException e) {
            return REGISTER_DUPLICATE;
        } catch (SQLException e) {
            if (isDuplicateKey(e)) return REGISTER_DUPLICATE;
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

        Timestamp createdAt = rs.getTimestamp("created_at");
        if (createdAt != null) user.setCreatedAt(createdAt.toLocalDateTime());

        Timestamp updatedAt = rs.getTimestamp("updated_at");
        if (updatedAt != null) user.setUpdatedAt(updatedAt.toLocalDateTime());

        String roleName = rs.getString("role_name");
        if (roleName != null) {
            Role role = new Role(user.getRoleId(), roleName, rs.getString("role_desc"));
            user.setRole(role);
        }

        return user;
    }
}
