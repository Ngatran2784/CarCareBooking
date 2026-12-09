package common;

import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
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

    protected static boolean isDuplicateKey(SQLException error) {
        return error.getErrorCode() == 2601 || error.getErrorCode() == 2627;
    }

    public static String getDbPort() { return dbPort; }
    public static String getDbHost() { return dbHost; }
    public static String getDbName() { return dbName; }
}
