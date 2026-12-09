package common;

import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * DBContext: Lớp quản trị kết nối JDBC dùng chung cho toàn bộ dự án CarCareBooking.
 * 
 * Tính năng chính:
 * 1. Mặc định cấu hình cổng 1433 (chuẩn mặc định SQL Server của dự án).
 * 2. Cho phép linh hoạt thay đổi cổng và thông tin kết nối qua db.properties hoặc biến môi trường:
 *    DB_HOST, DB_PORT, DB_NAME, DB_USER, DB_PASS / DB_PASSWORD, DB_URL.
 * 3. Tuyệt đối không hardcode mật khẩu trong mã nguồn.
 * 4. Không tự động chuyển cổng (không fallback ngầm), kết nối chính xác tới instance và database được cấu hình.
 * 5. Khi kết nối thất bại, trả về thông báo lỗi rõ ràng về host, port, database và nguyên nhân để dễ dàng xử lý.
 * 6. Tiện ích quản lý Database Transaction (beginTransaction, commit, rollback) an toàn, không nuốt ngoại lệ.
 * 7. Tiện ích đóng tài nguyên JDBC (try-with-resources hoặc close helper) chống rò rỉ kết nối.
 */
public class DBContext {
    private static final Logger LOGGER = Logger.getLogger(DBContext.class.getName());

    private static String dbDriver = "com.microsoft.sqlserver.jdbc.SQLServerDriver";
    private static String dbHost = "127.0.0.1";
    private static String dbPort = "1433"; // Mặc định cổng 1433
    private static String dbName = "carcare_db";
    private static String dbUsername = "";
    private static String dbPassword = "";
    private static String dbUrl = null;

    static {
        loadConfiguration();
    }

    /**
     * Tải cấu hình từ db.properties và các biến môi trường
     */
    public static synchronized void loadConfiguration() {
        String configuredUrl = null;
        // 1. Đọc từ file db.properties nếu tồn tại
        try (InputStream input = DBContext.class.getClassLoader().getResourceAsStream("db.properties")) {
            if (input != null) {
                Properties props = new Properties();
                props.load(input);
                if (props.getProperty("db.driver") != null) dbDriver = props.getProperty("db.driver").trim();
                if (props.getProperty("db.host") != null) dbHost = props.getProperty("db.host").trim();
                if (props.getProperty("db.port") != null) dbPort = props.getProperty("db.port").trim();
                if (props.getProperty("db.name") != null) dbName = props.getProperty("db.name").trim();
                if (props.getProperty("db.username") != null) dbUsername = props.getProperty("db.username").trim();
                if (props.getProperty("db.password") != null) dbPassword = props.getProperty("db.password").trim();
                if (props.getProperty("db.url") != null) configuredUrl = props.getProperty("db.url").trim();
            }
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "[DBContext] Khong the tai file db.properties: {0}", e.getMessage());
        }

        // 2. Ưu tiên biến môi trường nếu được thiết lập (Docker / CI-CD / Dev machine)
        String envDriver = System.getenv("DB_DRIVER");
        if (envDriver != null && !envDriver.isBlank()) dbDriver = envDriver.trim();

        String envHost = System.getenv("DB_HOST");
        if (envHost != null && !envHost.isBlank()) dbHost = envHost.trim();

        String envPort = System.getenv("DB_PORT");
        if (envPort != null && !envPort.isBlank()) dbPort = envPort.trim();

        String envName = System.getenv("DB_NAME");
        if (envName != null && !envName.isBlank()) dbName = envName.trim();

        String envUser = System.getenv("DB_USER");
        if (envUser != null) dbUsername = envUser.trim();

        String envPass = System.getenv("DB_PASS");
        if (envPass == null) envPass = System.getenv("DB_PASSWORD");
        if (envPass != null) dbPassword = envPass;

        String envUrl = System.getenv("DB_URL");
        if (envUrl != null && !envUrl.isBlank()) {
            dbUrl = envUrl.trim();
        } else if (configuredUrl == null || configuredUrl.isBlank()) {
            dbUrl = buildDefaultUrl(dbHost, dbPort, dbName);
        } else {
            dbUrl = configuredUrl;
        }

    }

    /**
     * Khởi tạo URL kết nối SQL Server chuẩn UTF-8
     */
    public static String buildDefaultUrl(String host, String port, String database) {
        return "jdbc:sqlserver://" + host + ":" + port + ";databaseName=" + database
                + ";encrypt=true;sendTimeAsDatetime=false";
    }

    /**
     * Lấy kết nối JDBC tới cơ sở dữ liệu.
     * Kết nối chính xác tới host, port, database được cấu hình; không tự động chuyển cổng.
     */
    public static Connection getConnection() throws SQLException {
        try {
            Class.forName(dbDriver);
        } catch (ClassNotFoundException e) {
            throw new SQLException("Khong tim thay JDBC Driver: " + dbDriver, e);
        }

        try {
            Properties properties = new Properties();
            properties.setProperty("sendTimeAsDatetime", "false");
            if (!dbUsername.isEmpty()) {
                properties.setProperty("user", dbUsername);
                properties.setProperty("password", dbPassword);
            }
            return DriverManager.getConnection(dbUrl, properties);
        } catch (SQLException ex) {
            String errorMsg = String.format(
                "Ket noi SQL Server that bai toi Host: %s, Port: %s, Database: %s. Nguyen nhan: %s",
                dbHost, dbPort, dbName, ex.getMessage()
            );
            LOGGER.log(Level.SEVERE, "[DBContext] {0}", errorMsg);
            throw new SQLException(errorMsg, ex.getSQLState(), ex.getErrorCode(), ex);
        }
    }

    /**
     * Bắt đầu một Database Transaction (autoCommit = false)
     */
    public static Connection beginTransaction() throws SQLException {
        Connection conn = getConnection();
        conn.setAutoCommit(false);
        return conn;
    }

    /**
     * Commit Database Transaction an toàn, không nuốt ngoại lệ
     */
    public static void commit(Connection conn) throws SQLException {
        if (conn != null) {
            try {
                conn.commit();
            } finally {
                try {
                    conn.setAutoCommit(true);
                } catch (SQLException ignored) {}
            }
        }
    }

    /**
     * Rollback Database Transaction an toàn
     */
    /** Công việc chạy trong một transaction, nhận kết nối đã tắt autoCommit. */
    @FunctionalInterface
    public interface TxWork<T> {
        T run(Connection conn) throws SQLException;
    }

    /** Chạy work trong transaction: thành công thì commit, lỗi (SQL hoặc vi phạm quy tắc) thì rollback rồi ném lại. */
    public static <T> T inTransaction(TxWork<T> work) throws SQLException {
        try (Connection conn = beginTransaction()) {
            try {
                T result = work.run(conn);
                commit(conn);
                return result;
            } catch (SQLException | RuntimeException e) {
                rollback(conn);
                throw e;
            }
        }
    }

    public static void rollback(Connection conn) {
        if (conn != null) {
            try {
                conn.rollback();
            } catch (SQLException e) {
                LOGGER.log(Level.SEVERE, "[DBContext] Loi khi thuc hien rollback: {0}", e.getMessage());
            } finally {
                try {
                    conn.setAutoCommit(true);
                } catch (SQLException ignored) {}
            }
        }
    }

    /**
     * Kiểm tra trạng thái hoạt động của cơ sở dữ liệu
     */
    public static boolean isDatabaseConnected() {
        try (Connection conn = getConnection()) {
            return conn != null && !conn.isClosed();
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Chạy câu SELECT có tham số (?) và trả về mỗi dòng dưới dạng Map: nhãn cột -> giá trị.
     * Dùng cho các màn hình hiển thị bảng mà không cần lớp Model riêng.
     */
    protected static List<Map<String, Object>> queryForList(Connection conn, String sql, Object... args) throws SQLException {
        List<Map<String, Object>> result = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) {
                ps.setObject(i + 1, args[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                ResultSetMetaData meta = rs.getMetaData();
                int columnCount = meta.getColumnCount();
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int i = 1; i <= columnCount; i++) {
                        row.put(meta.getColumnLabel(i), rs.getObject(i));
                    }
                    result.add(row);
                }
            }
        }
        return result;
    }

    /** Chuyển một dòng kết quả thành đối tượng (dùng cho select/selectOne). */
    @FunctionalInterface
    protected interface RowMapper<T> {
        T map(ResultSet rs) throws SQLException;
    }

    private static PreparedStatement prepare(Connection conn, String sql, Object... args) throws SQLException {
        PreparedStatement ps = conn.prepareStatement(sql);
        for (int i = 0; i < args.length; i++) {
            ps.setObject(i + 1, args[i]);
        }
        return ps;
    }

    /** SELECT nhiều dòng. Lỗi CSDL được ghi log và trả về danh sách rỗng. */
    protected static <T> List<T> select(String sql, RowMapper<T> mapper, Object... args) {
        List<T> list = new ArrayList<>();
        try (Connection conn = getConnection();
             PreparedStatement ps = prepare(conn, sql, args);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapper.map(rs));
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Truy vấn thất bại: " + sql, e);
        }
        return list;
    }

    /** SELECT một dòng. Trả về fallback nếu không có dòng nào hoặc lỗi CSDL. */
    protected static <T> T selectOne(T fallback, String sql, RowMapper<T> mapper, Object... args) {
        try (Connection conn = getConnection();
             PreparedStatement ps = prepare(conn, sql, args);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return mapper.map(rs);
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Truy vấn thất bại: " + sql, e);
        }
        return fallback;
    }

    /** SELECT nhiều dòng trên kết nối đang mở (dùng trong transaction); lỗi được ném ra cho nơi gọi. */
    protected static <T> List<T> select(Connection conn, String sql, RowMapper<T> mapper, Object... args)
            throws SQLException {
        List<T> list = new ArrayList<>();
        try (PreparedStatement ps = prepare(conn, sql, args);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapper.map(rs));
            }
        }
        return list;
    }

    /** SELECT một dòng trên kết nối đang mở; trả fallback nếu không có dòng nào. */
    protected static <T> T selectOne(Connection conn, T fallback, String sql, RowMapper<T> mapper, Object... args)
            throws SQLException {
        try (PreparedStatement ps = prepare(conn, sql, args);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? mapper.map(rs) : fallback;
        }
    }

    /** INSERT/UPDATE/DELETE. Trả về số dòng bị ảnh hưởng, hoặc -1 nếu lỗi CSDL. */
    protected static int execute(String sql, Object... args) {
        try (Connection conn = getConnection();
             PreparedStatement ps = prepare(conn, sql, args)) {
            return ps.executeUpdate();
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Cập nhật thất bại: " + sql, e);
            return -1;
        }
    }

    // =====================================================================
    // Hàm JDBC dùng trong transaction (nhận Connection đang mở)
    // =====================================================================

    /** Chạy câu SELECT, trả về danh sách dòng dạng Map (tên cột -> giá trị). Cột ngày giờ có thêm khóa "_display". */
    public static List<Map<String, Object>> rows(Connection c, String sql, Object... args) throws SQLException {
        List<Map<String, Object>> result = queryForList(c, sql, args);
        for (Map<String, Object> row : result) {
            // Duyệt trên bản sao danh sách cột vì vòng lặp thêm khóa mới vào chính Map đó
            for (String label : new ArrayList<>(row.keySet())) {
                Object value = row.get(label);
                if (value instanceof LocalDateTime dateTime) {
                    row.put(label + "_display", FormatUtil.formatDateTime(dateTime));
                } else if (value instanceof Timestamp timestamp) {
                    row.put(label + "_display", FormatUtil.formatDateTime(timestamp.toLocalDateTime()));
                }
            }
        }
        return result;
    }

    /** Như {@link #rows(Connection, String, Object...)} nhưng tự mở và đóng kết nối (chỉ đọc). */
    public static List<Map<String, Object>> rows(String sql, Object... args) throws SQLException {
        try (Connection c = getConnection()) {
            return rows(c, sql, args);
        }
    }

    /** Như {@link #rows} nhưng bắt buộc có ít nhất một dòng; không có thì báo lỗi nghiệp vụ. */
    public static Map<String, Object> one(Connection c, String sql, Object... args) throws SQLException {
        List<Map<String, Object>> list = rows(c, sql, args);
        if (list.isEmpty()) {
            throw new IllegalArgumentException("Không tìm thấy dữ liệu phù hợp.");
        }
        return list.get(0);
    }

    /** Chạy INSERT/UPDATE/DELETE, trả về số dòng bị ảnh hưởng. */
    public static int execute(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps = prepare(c, sql, args)) {
            return ps.executeUpdate();
        }
    }

    /** Chạy INSERT và trả về khóa chính tự tăng vừa được tạo. */
    public static int insertKey(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < args.length; i++) {
                ps.setObject(i + 1, args[i]);
            }
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
            throw new SQLException("Missing generated key");
        }
    }

    /** Đọc một cột số nguyên từ dòng dạng Map. */
    public static int number(Map<String, Object> row, String key) {
        return ((Number) row.get(key)).intValue();
    }

    /** UPDATE/DELETE bắt buộc trúng ít nhất một dòng; nếu không, dữ liệu đã bị xóa hoặc đổi bởi người khác. */
    protected static void updateExisting(Connection c, String sql, Object... args) throws SQLException {
        if (execute(c, sql, args) == 0) {
            throw new IllegalArgumentException("Dữ liệu không tồn tại hoặc đã được thay đổi. Vui lòng tải lại trang.");
        }
    }

    /** Đọc cột ngày giờ thành LocalDateTime (null nếu cột rỗng). */
    protected static LocalDateTime dateTime(ResultSet rs, String column) throws SQLException {
        Timestamp value = rs.getTimestamp(column);
        return value != null ? value.toLocalDateTime() : null;
    }

    /** Tạo Map giữ thứ tự từ các cặp khóa, giá trị (cho phép giá trị null, khác Map.of). */
    protected static Map<String, Object> map(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            map.put((String) keyValues[i], keyValues[i + 1]);
        }
        return map;
    }

    protected static boolean isDuplicateKey(SQLException error) {
        return error.getErrorCode() == 2601 || error.getErrorCode() == 2627;
    }

    public static String getDbPort() { return dbPort; }
    public static String getDbHost() { return dbHost; }
    public static String getDbName() { return dbName; }
}
