
package com.carcare.dal;

import com.carcare.model.Booking;
import com.carcare.model.BookingService;
import com.carcare.model.Service;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Data Access Object: BookingDAO
 * Truy vấn và thao tác dữ liệu lịch hẹn.
 */
public class BookingDAO extends DBContext {

    private static final Logger LOGGER =
            Logger.getLogger(BookingDAO.class.getName());

    /**
     * Tìm lịch hẹn theo ID.
     * Đồng thời lấy danh sách dịch vụ của lịch hẹn.
     */
    public Booking findById(int bookingId) {

        String sql = "SELECT * FROM bookings WHERE booking_id = ?";

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, bookingId);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    Booking booking = mapBooking(rs);

                    booking.setServices(
                            findServicesByBookingId(conn, bookingId)
                    );

                    return booking;
                }
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "[BookingDAO] findById error", e);
        }

        return null;
    }

    /** Applies an action-specific transition and writes its audit row atomically. */
    public boolean transitionStatus(int bookingId, String action,
                                    int changedBy, String comment) {
        if (bookingId <= 0 || changedBy <= 0 || action == null) {
            return false;
        }
        String targetStatus = switch (action) {
            case "confirm" -> "CONFIRMED";
            case "reject", "cancel" -> "CANCELLED";
            default -> null;
        };
        if (targetStatus == null) return false;
        Connection conn = null;
        try {
            conn = getConnection();
            conn.setAutoCommit(false);
            String currentStatus;
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT status FROM bookings WHERE booking_id = ? FOR UPDATE")) {
                ps.setInt(1, bookingId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) { conn.rollback(); return false; }
                    currentStatus = rs.getString("status");
                }
            }
            boolean allowed = switch (action) {
                case "confirm", "reject" -> "PENDING".equals(currentStatus);
                case "cancel" -> "PENDING".equals(currentStatus)
                        || "CONFIRMED".equals(currentStatus);
                default -> false;
            };
            if (!allowed) { conn.rollback(); return false; }

            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE bookings SET status = ? WHERE booking_id = ? AND status = ?")) {
                ps.setString(1, targetStatus);
                ps.setInt(2, bookingId);
                ps.setString(3, currentStatus);
                if (ps.executeUpdate() != 1) { conn.rollback(); return false; }
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO booking_history (booking_id, previous_status, new_status, changed_by, comment) "
                            + "VALUES (?, ?, ?, ?, ?)")) {
                ps.setInt(1, bookingId);
                ps.setString(2, currentStatus);
                ps.setString(3, targetStatus);
                ps.setInt(4, changedBy);
                ps.setString(5, comment);
                ps.executeUpdate();
            }
            conn.commit();
            return true;
        } catch (SQLException e) {
            if (conn != null) try { conn.rollback(); } catch (SQLException rollbackError) {
                LOGGER.log(Level.SEVERE, "[BookingDAO] status rollback error", rollbackError);
            }
            LOGGER.log(Level.SEVERE, "[BookingDAO] transitionStatus error", e);
            return false;
        } finally {
            if (conn != null) try { conn.setAutoCommit(true); conn.close(); }
            catch (SQLException e) { LOGGER.log(Level.WARNING, "[BookingDAO] connection close error", e); }
        }
    }

    /**
     * Lấy toàn bộ lịch hẹn.
     * Mỗi lịch hẹn đi kèm danh sách dịch vụ.
     */
    public List<Booking> findAll() {

        List<Booking> list = new ArrayList<>();

        String sql =
                "SELECT * FROM bookings ORDER BY booking_time DESC";

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {

                Booking booking = mapBooking(rs);

                booking.setServices(
                        findServicesByBookingId(
                                conn, booking.getBookingId()
                        )
                );

                list.add(booking);
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "[BookingDAO] findAll error", e);
        }

        return list;
    }

    /**
     * Lấy danh sách lịch hẹn phục vụ giao diện.
     *
     * customerId = null: lấy toàn bộ lịch hẹn.
     * customerId khác null: chỉ lấy lịch của khách hàng đó.
     *
     * Hỗ trợ lọc theo từ khóa, ngày và trạng thái.
     */
    public List<Map<String, Object>> findForList(
            Integer customerId,
            String keyword,
            String date,
            String status) {

        List<Map<String, Object>> list = new ArrayList<>();

        StringBuilder sql = new StringBuilder();

        sql.append("SELECT ")
           .append("b.booking_id, ")
           .append("b.booking_code, ")
           .append("b.booking_time, ")
           .append("b.status, ")
           .append("c.full_name AS customer_name, ")
           .append("c.phone AS customer_phone, ")
           .append("v.license_plate, ")
           .append("(SELECT bh.change_time FROM booking_history bh ")
           .append("WHERE bh.booking_id = b.booking_id ")
           .append("ORDER BY bh.change_time DESC, bh.history_id DESC LIMIT 1) AS last_status_change, ")
           .append("(SELECT bh.comment FROM booking_history bh ")
           .append("WHERE bh.booking_id = b.booking_id ")
           .append("ORDER BY bh.change_time DESC, bh.history_id DESC LIMIT 1) AS last_status_comment, ")
           .append("GROUP_CONCAT(DISTINCT s.service_name ")
           .append("ORDER BY s.service_name SEPARATOR ', ') AS service_names, ")
           .append("COALESCE(SUM(bs.price), 0) AS total_amount ")
           .append("FROM bookings b ")
           .append("JOIN customers c ON b.customer_id = c.customer_id ")
           .append("JOIN vehicles v ON b.vehicle_id = v.vehicle_id ")
           .append("LEFT JOIN booking_services bs ")
           .append("ON b.booking_id = bs.booking_id ")
           .append("LEFT JOIN services s ")
           .append("ON bs.service_id = s.service_id ")
           .append("WHERE 1 = 1 ");

        if (customerId != null) {
            sql.append("AND b.customer_id = ? ");
        }

        if (keyword != null && !keyword.trim().isEmpty()) {
            sql.append("AND (b.booking_code LIKE ? ")
               .append("OR v.license_plate LIKE ? ")
               .append("OR c.phone LIKE ?) ");
        }

        if (date != null && !date.trim().isEmpty()) {
            sql.append("AND DATE(b.booking_time) = ? ");
        }

        if (status != null && !status.trim().isEmpty()) {
            sql.append("AND b.status = ? ");
        }

        sql.append("GROUP BY ")
           .append("b.booking_id, ")
           .append("b.booking_code, ")
           .append("b.booking_time, ")
           .append("b.status, ")
           .append("c.full_name, ")
           .append("c.phone, ")
           .append("v.license_plate ")
           .append("ORDER BY b.booking_time DESC");

        try (Connection conn = getConnection();
             PreparedStatement ps =
                     conn.prepareStatement(sql.toString())) {

            int index = 1;

            if (customerId != null) {
                ps.setInt(index++, customerId);
            }

            if (keyword != null && !keyword.trim().isEmpty()) {
                String search = "%" + keyword.trim() + "%";

                ps.setString(index++, search);
                ps.setString(index++, search);
                ps.setString(index++, search);
            }

            if (date != null && !date.trim().isEmpty()) {
                ps.setString(index++, date);
            }

            if (status != null && !status.trim().isEmpty()) {
                ps.setString(index++, status);
            }

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    Map<String, Object> item = new HashMap<>();

                    item.put("booking_id",
                            rs.getInt("booking_id"));

                    item.put("booking_code",
                            rs.getString("booking_code"));

                    item.put("booking_time",
                            rs.getTimestamp("booking_time"));

                    item.put("status",
                            rs.getString("status"));

                    item.put("customer_name",
                            rs.getString("customer_name"));

                    item.put("customer_phone",
                            rs.getString("customer_phone"));

                    item.put("license_plate",
                            rs.getString("license_plate"));

                    item.put("last_status_change",
                            rs.getTimestamp("last_status_change"));

                    item.put("last_status_comment",
                            rs.getString("last_status_comment"));

                    item.put("service_names",
                            rs.getString("service_names"));

                    item.put("total_amount",
                            rs.getBigDecimal("total_amount"));

                    list.add(item);
                }
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "[BookingDAO] findForList error", e);
        }

        return list;
    }

    /**
     * Lấy danh sách dịch vụ thuộc một lịch hẹn.
     */
    private List<BookingService> findServicesByBookingId(
            Connection conn, int bookingId) throws SQLException {

        List<BookingService> list = new ArrayList<>();

        String sql =
                "SELECT bs.booking_service_id, bs.booking_id, "
                + "bs.service_id, bs.price, bs.notes, "
                + "s.service_name, s.description, "
                + "s.base_price, s.estimated_duration_minutes, "
                + "s.status, s.created_at "
                + "FROM booking_services bs "
                + "LEFT JOIN services s "
                + "ON bs.service_id = s.service_id "
                + "WHERE bs.booking_id = ? "
                + "ORDER BY bs.booking_service_id ASC";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, bookingId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    BookingService bookingService =
                            new BookingService();

                    bookingService.setBookingServiceId(
                            rs.getInt("booking_service_id")
                    );

                    bookingService.setBookingId(
                            rs.getInt("booking_id")
                    );

                    bookingService.setServiceId(
                            rs.getInt("service_id")
                    );

                    bookingService.setPrice(
                            rs.getBigDecimal("price")
                    );

                    bookingService.setNotes(
                            rs.getString("notes")
                    );

                    Service service = new Service();

                    service.setServiceId(
                            rs.getInt("service_id")
                    );

                    service.setServiceName(
                            rs.getString("service_name")
                    );

                    service.setDescription(
                            rs.getString("description")
                    );

                    service.setBasePrice(
                            rs.getBigDecimal("base_price")
                    );

                    service.setEstimatedDurationMinutes(
                            rs.getInt("estimated_duration_minutes")
                    );

                    service.setStatus(
                            rs.getString("status")
                    );

                    Timestamp createdAt =
                            rs.getTimestamp("created_at");

                    if (createdAt != null) {
                        service.setCreatedAt(
                                createdAt.toLocalDateTime()
                        );
                    }

                    bookingService.setService(service);

                    list.add(bookingService);
                }
            }
        }

        return list;
    }

    /**
     * Chuyển một dòng dữ liệu thành đối tượng Booking.
     */
    private Booking mapBooking(ResultSet rs) throws SQLException {

        Booking booking = new Booking();

        booking.setBookingId(rs.getInt("booking_id"));
        booking.setBookingCode(rs.getString("booking_code"));
        booking.setCustomerId(rs.getInt("customer_id"));
        booking.setVehicleId(rs.getInt("vehicle_id"));

        Timestamp bookingTime =
                rs.getTimestamp("booking_time");

        if (bookingTime != null) {
            booking.setBookingTime(
                    bookingTime.toLocalDateTime()
            );
        }

        booking.setStatus(rs.getString("status"));
        booking.setNotes(rs.getString("notes"));

        Timestamp createdAt =
                rs.getTimestamp("created_at");

        if (createdAt != null) {
            booking.setCreatedAt(
                    createdAt.toLocalDateTime()
            );
        }

        Timestamp updatedAt =
                rs.getTimestamp("updated_at");

        if (updatedAt != null) {
            booking.setUpdatedAt(
                    updatedAt.toLocalDateTime()
            );
        }

        return booking;
    }

    /**
     * Tạo lịch hẹn mới.
     *
     * Giá dịch vụ được lấy trực tiếp từ database,
     * không sử dụng giá gửi lên từ trình duyệt.
     */
    public boolean insert(Booking item) {

        if (item == null
                || item.getCustomerId() <= 0
                || item.getVehicleId() <= 0
                || item.getBookingTime() == null
                || item.getServices() == null
                || item.getServices().isEmpty()) {

            return false;
        }

        Connection conn = null;

        try {
            conn = getConnection();
            conn.setAutoCommit(false);

            // 1. Kiểm tra xe có thuộc khách hàng không.
            String checkVehicleSQL =
                    "SELECT vehicle_id FROM vehicles "
                    + "WHERE vehicle_id = ? AND customer_id = ?";

            try (PreparedStatement ps =
                         conn.prepareStatement(checkVehicleSQL)) {

                ps.setInt(1, item.getVehicleId());
                ps.setInt(2, item.getCustomerId());

                try (ResultSet rs = ps.executeQuery()) {

                    if (!rs.next()) {
                        conn.rollback();
                        return false;
                    }
                }
            }

            // 2. Tạo mã lịch hẹn.
            String bookingCode = item.getBookingCode();

            if (bookingCode == null
                    || bookingCode.trim().isEmpty()) {

                bookingCode = "BK"
                        + UUID.randomUUID()
                                .toString()
                                .replace("-", "")
                                .substring(0, 8)
                                .toUpperCase();

                item.setBookingCode(bookingCode);
            }

            // 3. Thêm lịch hẹn.
            String insertBookingSQL =
                    "INSERT INTO bookings "
                    + "(booking_code, customer_id, vehicle_id, "
                    + "booking_time, status, notes) "
                    + "VALUES (?, ?, ?, ?, 'PENDING', ?)";

            int bookingId;

            try (PreparedStatement ps =
                         conn.prepareStatement(
                                 insertBookingSQL,
                                 Statement.RETURN_GENERATED_KEYS)) {

                ps.setString(1, bookingCode);
                ps.setInt(2, item.getCustomerId());
                ps.setInt(3, item.getVehicleId());

                ps.setTimestamp(
                        4,
                        Timestamp.valueOf(item.getBookingTime())
                );

                ps.setString(5, item.getNotes());

                ps.executeUpdate();

                try (ResultSet rs = ps.getGeneratedKeys()) {

                    if (!rs.next()) {
                        throw new SQLException(
                                "Không lấy được booking_id."
                        );
                    }

                    bookingId = rs.getInt(1);
                }
            }

            // 4. Thêm dịch vụ vào lịch hẹn.
            String insertServiceSQL =
                    "INSERT INTO booking_services "
                    + "(booking_id, service_id, price, notes) "
                    + "VALUES (?, ?, ?, ?)";

            String checkServiceSQL =
                    "SELECT base_price FROM services "
                    + "WHERE service_id = ? AND status = 'ACTIVE'";

            Set<Integer> usedServiceIds = new HashSet<>();

            try (PreparedStatement checkPs =
                         conn.prepareStatement(checkServiceSQL);
                 PreparedStatement insertPs =
                         conn.prepareStatement(insertServiceSQL)) {

                for (BookingService bookingService :
                        item.getServices()) {

                    if (bookingService == null
                            || bookingService.getServiceId() <= 0
                            || !usedServiceIds.add(
                                    bookingService.getServiceId())) {

                        throw new SQLException(
                                "Dịch vụ không hợp lệ hoặc bị trùng."
                        );
                    }

                    checkPs.setInt(
                            1,
                            bookingService.getServiceId()
                    );

                    BigDecimal currentPrice;

                    try (ResultSet rs = checkPs.executeQuery()) {

                        if (!rs.next()) {
                            throw new SQLException(
                                    "Dịch vụ không tồn tại "
                                    + "hoặc đã ngừng hoạt động."
                            );
                        }

                        currentPrice = rs.getBigDecimal("base_price");
                    }

                    if (currentPrice == null
                            || currentPrice.signum() < 0) {
                        throw new SQLException("Giá dịch vụ không hợp lệ.");
                    }

                    insertPs.setInt(1, bookingId);

                    insertPs.setInt(
                            2,
                            bookingService.getServiceId()
                    );

                    insertPs.setBigDecimal(3, currentPrice);
                    insertPs.setString(
                            4,
                            bookingService.getNotes()
                    );

                    insertPs.executeUpdate();
                }
            }

            // 5. Ghi nhận trạng thái ban đầu.
            String historySQL =
                    "INSERT INTO booking_history "
                    + "(booking_id, previous_status, "
                    + "new_status, comment) "
                    + "VALUES (?, NULL, 'PENDING', ?)";

            try (PreparedStatement ps =
                         conn.prepareStatement(historySQL)) {

                ps.setInt(1, bookingId);
                ps.setString(2, "Tạo lịch hẹn mới");

                ps.executeUpdate();
            }

            // 6. Hoàn tất transaction.
            conn.commit();

            item.setBookingId(bookingId);
            item.setStatus("PENDING");

            return true;

        } catch (SQLException e) {

            if (conn != null) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackError) {
                    LOGGER.log(Level.SEVERE,
                            "[BookingDAO] Rollback error",
                            rollbackError);
                }
            }

            LOGGER.log(Level.SEVERE,
                    "[BookingDAO] insert error", e);

            return false;

        } finally {

            if (conn != null) {
                try {
                    conn.setAutoCommit(true);
                    conn.close();
                } catch (SQLException e) {
                    LOGGER.log(Level.SEVERE,
                            "[BookingDAO] Close connection error", e);
                }
            }
        }
    }

    /**
     * Cập nhật lịch hẹn.
     * Sẽ triển khai khi hoàn thiện chức năng quản lý trạng thái.
     */
    public boolean update(Booking item) {
        return false;
    }

    /**
     * Lấy giá trị cấu hình theo tên.
     */
    public String getSettingValue(String settingKey)
            throws SQLException {

        String sql =
                "SELECT setting_value FROM operating_settings "
                + "WHERE setting_key = ?";

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, settingKey);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return rs.getString("setting_value");
                }
            }
        }

        return null;
    }

    /**
     * Kiểm tra ngày có phải ngày nghỉ đóng cửa hay không.
     */
    public boolean isClosedHoliday(LocalDate date)
            throws SQLException {

        String sql =
                "SELECT COUNT(*) FROM holiday_schedules "
                + "WHERE holiday_date = ? AND is_closed = 1";

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setDate(
                    1,
                    java.sql.Date.valueOf(date)
            );

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return rs.getInt(1) > 0;
                }
            }
        }

        return false;
    }

    /**
     * Tính tổng thời lượng của các dịch vụ được chọn.
     *
     * Trả về -1 nếu danh sách rỗng hoặc có dịch vụ
     * không tồn tại/đã ngừng hoạt động.
     */
    public int getTotalServiceDuration(
            List<BookingService> services) throws SQLException {

        if (services == null || services.isEmpty()) {
            return -1;
        }

        String sql =
                "SELECT estimated_duration_minutes FROM services "
                + "WHERE service_id = ? AND status = 'ACTIVE'";

        long totalDuration = 0;

        Set<Integer> usedServiceIds = new HashSet<>();

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            for (BookingService bookingService : services) {

                if (bookingService == null
                        || bookingService.getServiceId() <= 0
                        || !usedServiceIds.add(
                                bookingService.getServiceId())) {

                    return -1;
                }

                ps.setInt(
                        1,
                        bookingService.getServiceId()
                );

                try (ResultSet rs = ps.executeQuery()) {

                    if (!rs.next()) {
                        return -1;
                    }

                    int duration = rs.getInt("estimated_duration_minutes");
                    if (duration <= 0) return -1;
                    totalDuration += duration;
                    if (totalDuration > Integer.MAX_VALUE) return -1;
                }
            }
        }

        return (int) totalDuration;
    }

    /**
     * Không xóa lịch hẹn trực tiếp.
     * Hủy lịch cần cập nhật trạng thái và ghi lịch sử.
     */
    public boolean delete(int bookingId) {
        return false;
    }
}
