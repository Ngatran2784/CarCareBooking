package com.carcare.dal;

import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * DBContext: Lớp quản trị kết nối JDBC dùng chung cho toàn bộ dự án CarCareBooking.
 * 
 * Tính năng chính:
 * 1. Mặc định cấu hình cổng 3306 (chuẩn mặc định MySQL / MariaDB của dự án).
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

    private static String dbDriver = "com.mysql.cj.jdbc.Driver";
    private static String dbHost = "127.0.0.1";
    private static String dbPort = "3306"; // Mặc định cổng 3306
    private static String dbName = "carcare_db";
    private static String dbUsername = "root";
    private static String dbPassword = "";
    private static String dbUrl = null;

    static {
        loadConfiguration();
    }

    /**
     * Tải cấu hình từ db.properties và các biến môi trường
     */
    public static synchronized void loadConfiguration() {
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
                if (props.getProperty("db.url") != null) dbUrl = props.getProperty("db.url").trim();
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
        if (envUser != null && !envUser.isBlank()) dbUsername = envUser.trim();

        String envPass = System.getenv("DB_PASS");
        if (envPass == null) envPass = System.getenv("DB_PASSWORD");
        if (envPass != null) dbPassword = envPass.trim();

        String envUrl = System.getenv("DB_URL");
        if (envUrl != null && !envUrl.isBlank()) {
            dbUrl = envUrl.trim();
        } else if (dbUrl == null || dbUrl.isBlank()) {
            dbUrl = buildDefaultUrl(dbHost, dbPort, dbName);
        }

        // Đồng bộ dbHost, dbPort, dbName từ dbUrl nếu dbUrl được chỉ định trực tiếp
        if (dbUrl != null && dbUrl.startsWith("jdbc:mysql://")) {
            try {
                String clean = dbUrl.substring("jdbc:mysql://".length());
                int slashIdx = clean.indexOf('/');
                if (slashIdx != -1) {
                    String hostPort = clean.substring(0, slashIdx);
                    if (hostPort.contains(":")) {
                        String[] parts = hostPort.split(":");
                        dbHost = parts[0];
                        dbPort = parts[1];
                    } else {
                        dbHost = hostPort;
                    }
                    String dbPart = clean.substring(slashIdx + 1);
                    int qIdx = dbPart.indexOf('?');
                    if (qIdx != -1) {
                        dbName = dbPart.substring(0, qIdx);
                    } else {
                        dbName = dbPart;
                    }
                }
            } catch (Exception ignored) {}
        }
    }

    /**
     * Khởi tạo URL kết nối MySQL chuẩn UTF-8
     */
    public static String buildDefaultUrl(String host, String port, String database) {
        return "jdbc:mysql://" + host + ":" + port + "/" + database
                + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Ho_Chi_Minh&useUnicode=true&characterEncoding=UTF-8";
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
            return DriverManager.getConnection(dbUrl, dbUsername, dbPassword);
        } catch (SQLException ex) {
            String errorMsg = String.format(
                "Ket noi MySQL that bai toi Host: %s, Port: %s, Database: %s. Nguyen nhan: %s",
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
     * Đóng tài nguyên JDBC an toàn
     */
    public static void close(Connection conn) {
        if (conn != null) {
            try { conn.close(); } catch (SQLException ignored) {}
        }
    }

    public static void close(Statement stmt) {
        if (stmt != null) {
            try { stmt.close(); } catch (SQLException ignored) {}
        }
    }

    public static void close(ResultSet rs) {
        if (rs != null) {
            try { rs.close(); } catch (SQLException ignored) {}
        }
    }

    public static void close(Connection conn, Statement stmt, ResultSet rs) {
        close(rs);
        close(stmt);
        close(conn);
    }

    // Getters phục vụ kiểm thử và giám sát
    public static String getDbUrl() { return dbUrl; }
    public static String getDbPort() { return dbPort; }
    public static String getDbHost() { return dbHost; }
    public static String getDbName() { return dbName; }
    public static String getDbUsername() { return dbUsername; }
}
