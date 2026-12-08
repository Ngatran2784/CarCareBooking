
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
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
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

    /** Chuyển trạng thái lịch hẹn trong transaction (khóa bản ghi bằng UPDLOCK, HOLDLOCK) và ghi nhận vào booking_history. */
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
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                String currentStatus;
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT status FROM bookings WITH (UPDLOCK, HOLDLOCK) WHERE booking_id = ?")) {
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
                boolean staffActor = ActorDAO.frontDesk(conn, changedBy);
                if (("cancel".equals(action) && (staffActor || !ActorDAO.bookingOwner(conn, bookingId, changedBy)))
                        || (!"cancel".equals(action) && !staffActor)) {
                    conn.rollback(); return false;
                }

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
                if ("CANCELLED".equals(targetStatus)) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE assignments SET status = 'REASSIGNED' "
                                    + "WHERE booking_id = ? AND status IN ('ASSIGNED', 'IN_PROGRESS')")) {
                        ps.setInt(1, bookingId);
                        ps.executeUpdate();
                    }
                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE service_bays SET status = 'AVAILABLE' "
                                    + "WHERE service_bays.status = 'OCCUPIED' "
                                    + "AND service_bays.bay_id IN (SELECT DISTINCT bay_id FROM assignments WHERE booking_id = ? AND bay_id IS NOT NULL) "
                                    + "AND NOT EXISTS (SELECT 1 FROM assignments a2 WHERE a2.bay_id = service_bays.bay_id AND a2.status = 'IN_PROGRESS')")) {
                        ps.setInt(1, bookingId);
                        ps.executeUpdate();
                    }
                }
                conn.commit();
                return true;
            } catch (SQLException e) {
                rollback(conn);
                throw e;
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "[BookingDAO] transitionStatus error", e);
            return false;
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
           .append("ORDER BY bh.change_time DESC, bh.history_id DESC OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY) AS last_status_change, ")
           .append("(SELECT bh.comment FROM booking_history bh ")
           .append("WHERE bh.booking_id = b.booking_id ")
           .append("ORDER BY bh.change_time DESC, bh.history_id DESC OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY) AS last_status_comment, ")
           .append("(SELECT STRING_AGG(CAST(names.service_name AS nvarchar(max)), ', ') ")
           .append("WITHIN GROUP (ORDER BY names.service_name) FROM ")
           .append("(SELECT DISTINCT x.booking_id, sv.service_name FROM booking_services x ")
           .append("JOIN services sv ON sv.service_id = x.service_id) names ")
           .append("WHERE names.booking_id = b.booking_id) AS service_names, ")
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
            sql.append("AND CAST(b.booking_time AS date) = ? ");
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
     * Một công đoạn của lịch hẹn: loại khoang, giờ bắt đầu, giờ kết thúc,
     * giờ kết thúc cộng thời gian đệm (khoang còn bận để dọn dẹp) và các dịch vụ thuộc công đoạn.
     */
    public record StageWindow(
            String bayType,
            LocalDateTime start,
            LocalDateTime end,
            LocalDateTime endWithBuffer,
            int durationMinutes,
            List<Integer> serviceIds) {}

    /** Thứ tự xe đi qua các loại khoang: rửa -> chăm sóc chi tiết -> cơ khí. */
    private static final List<String> BAY_STAGE_ORDER = List.of("WASHING", "DETAILING", "MECHANICAL");

    private static int bayStageRank(String bayType) {
        int idx = BAY_STAGE_ORDER.indexOf(bayType == null ? "WASHING" : bayType.toUpperCase());
        return idx >= 0 ? idx : BAY_STAGE_ORDER.size();
    }

    /**
     * Phân tách danh sách dịch vụ của 1 lịch hẹn thành các công đoạn nối tiếp theo loại khoang tương thích.
     *
     * Cách làm:
     * 1. Nhóm dịch vụ theo loại khoang (bay_type) và cộng dồn thời lượng của mỗi nhóm.
     * 2. Sắp các nhóm theo BAY_STAGE_ORDER (WASHING -> DETAILING -> MECHANICAL).
     * 3. Xếp nối tiếp: công đoạn sau bắt đầu đúng lúc công đoạn trước kết thúc (con trỏ cursor).
     *    Thời gian đệm chỉ cộng vào endWithBuffer để tính khoang bận, không đẩy lùi công đoạn sau.
     * Ví dụ 09:00, rửa 30' + phủ bóng 60' + thay dầu 45', đệm 15':
     *    WASHING 09:00-09:30 (bận tới 09:45), DETAILING 09:30-10:30 (10:45), MECHANICAL 10:30-11:15 (11:30).
     * Trả về danh sách rỗng nếu có dịch vụ không tồn tại, đã ngừng hoặc thời lượng không hợp lệ.
     */
    public List<StageWindow> buildStages(Connection conn, LocalDateTime startTime,
                                         List<Integer> serviceIds, int bufferMinutes) throws SQLException {
        if (startTime == null || serviceIds == null || serviceIds.isEmpty()) {
            return List.of();
        }
        StringBuilder placeholders = new StringBuilder();
        for (int i = 0; i < serviceIds.size(); i++) {
            if (i > 0) placeholders.append(",");
            placeholders.append("?");
        }
        String sql = "SELECT service_id, COALESCE(bay_type, 'WASHING') AS bay_type, estimated_duration_minutes "
                + "FROM services WHERE service_id IN (" + placeholders + ") AND status = 'ACTIVE'";

        Map<String, List<Integer>> byBayType = new LinkedHashMap<>();
        Map<String, Integer> durationByBayType = new HashMap<>();
        int found = 0;

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < serviceIds.size(); i++) {
                ps.setInt(i + 1, serviceIds.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    found++;
                    String bt = rs.getString("bay_type").toUpperCase();
                    int dur = rs.getInt("estimated_duration_minutes");
                    if (dur <= 0) return List.of();
                    byBayType.computeIfAbsent(bt, k -> new ArrayList<>()).add(rs.getInt("service_id"));
                    durationByBayType.merge(bt, dur, Integer::sum);
                }
            }
        }
        if (found != serviceIds.size()) {
            return List.of();
        }

        List<String> orderedTypes = new ArrayList<>(byBayType.keySet());
        orderedTypes.sort(Comparator.comparingInt(BookingDAO::bayStageRank));

        List<StageWindow> stages = new ArrayList<>();
        LocalDateTime cursor = startTime;
        int safeBuffer = Math.max(0, bufferMinutes);
        for (String bt : orderedTypes) {
            int dur = durationByBayType.get(bt);
            LocalDateTime stageEnd = cursor.plusMinutes(dur);
            LocalDateTime stageEndBuf = stageEnd.plusMinutes(safeBuffer);
            stages.add(new StageWindow(bt, cursor, stageEnd, stageEndBuf, dur, byBayType.get(bt)));
            cursor = stageEnd;
        }
        return stages;
    }

    /**
     * Kiểm tra sức chứa khoang theo từng công đoạn, lịch bảo trì và trùng lịch của cùng xe.
     * Cần gọi bên trong transaction sau khi đã khóa SELECT ... FROM service_bays UPDLOCK, HOLDLOCK.
     * Trả về null nếu hợp lệ, ngược lại trả thông báo lỗi nghiệp vụ.
     *
     * Các bước:
     * 1. Cùng một xe không được có hai lịch chồng thời gian trong ngày.
     * 2. Dựng lại các công đoạn của mọi lịch hẹn khác trong ngày (cùng quy tắc với buildStages)
     *    để biết mỗi loại khoang đang bị chiếm trong những khoảng nào.
     * 3. Với từng công đoạn của lịch mới: đếm số khoang cùng loại dùng được (không bảo trì),
     *    rồi dùng thuật toán quét (sweep-line) tìm số lịch chiếm khoang đồng thời nhiều nhất (peak)
     *    trong khung giờ của công đoạn. Nếu peak >= số khoang thì thêm lịch mới sẽ vượt công suất.
     */
    public String checkCapacityAndVehicleConflict(Connection conn, int vehicleId,
                                                  List<StageWindow> stages,
                                                  int bufferMinutes,
                                                  Integer excludeBookingId) throws SQLException {
        if (stages == null || stages.isEmpty()) {
            return "Danh sách dịch vụ không hợp lệ hoặc đã ngừng cung cấp.";
        }
        LocalDateTime overallStart = stages.get(0).start();
        LocalDateTime overallEndWithBuf = stages.get(stages.size() - 1).endWithBuffer();
        LocalDate bookingDate = overallStart.toLocalDate();

        // 1. Kiểm tra trùng lịch của chính phương tiện đó
        if (vehicleId > 0) {
            String vehSql = "SELECT b.booking_id, b.booking_time, "
                    + "COALESCE(SUM(s.estimated_duration_minutes), 60) AS total_dur "
                    + "FROM bookings b "
                    + "LEFT JOIN booking_services bs ON bs.booking_id = b.booking_id "
                    + "LEFT JOIN services s ON s.service_id = bs.service_id "
                    + "WHERE b.vehicle_id = ? AND CAST(b.booking_time AS date) = ? "
                    + "AND b.status IN ('PENDING','CONFIRMED','CHECKED_IN','IN_PROGRESS') "
                    + (excludeBookingId != null ? "AND b.booking_id <> ? " : "")
                    + "GROUP BY b.booking_id, b.booking_time";
            try (PreparedStatement ps = conn.prepareStatement(vehSql)) {
                ps.setInt(1, vehicleId);
                ps.setDate(2, java.sql.Date.valueOf(bookingDate));
                if (excludeBookingId != null) ps.setInt(3, excludeBookingId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        LocalDateTime otherStart = rs.getTimestamp("booking_time").toLocalDateTime();
                        LocalDateTime otherEnd = otherStart.plusMinutes(rs.getInt("total_dur") + Math.max(0, bufferMinutes));
                        if (overallStart.isBefore(otherEnd) && otherStart.isBefore(overallEndWithBuf)) {
                            return "Phương tiện này đã có một lịch hẹn khác trùng khung giờ.";
                        }
                    }
                }
            }
        }

        // 2. Lấy toàn bộ lịch hẹn đang hoạt động trong ngày để tính mức sử dụng từng loại khoang
        Map<Integer, LocalDateTime> otherBookingStarts = new LinkedHashMap<>();
        Map<Integer, List<Integer>> otherBookingServices = new HashMap<>();
        String daySql = "SELECT b.booking_id, b.booking_time, bs.service_id "
                + "FROM bookings b "
                + "JOIN booking_services bs ON bs.booking_id = b.booking_id "
                + "WHERE CAST(b.booking_time AS date) = ? "
                + "AND b.status IN ('PENDING','CONFIRMED','CHECKED_IN','IN_PROGRESS') "
                + (excludeBookingId != null ? "AND b.booking_id <> ? " : "")
                + "ORDER BY b.booking_id";
        try (PreparedStatement ps = conn.prepareStatement(daySql)) {
            ps.setDate(1, java.sql.Date.valueOf(bookingDate));
            if (excludeBookingId != null) ps.setInt(2, excludeBookingId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int bid = rs.getInt("booking_id");
                    otherBookingStarts.putIfAbsent(bid, rs.getTimestamp("booking_time").toLocalDateTime());
                    otherBookingServices.computeIfAbsent(bid, k -> new ArrayList<>()).add(rs.getInt("service_id"));
                }
            }
        }

        // Cache thông tin service (bay_type, duration) 1 lần cho toàn bộ kiểm tra
        Map<Integer, String> svcBayType = new HashMap<>();
        Map<Integer, Integer> svcDuration = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement("SELECT service_id, COALESCE(bay_type,'WASHING') AS bay_type, estimated_duration_minutes FROM services");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                svcBayType.put(rs.getInt("service_id"), rs.getString("bay_type").toUpperCase());
                svcDuration.put(rs.getInt("service_id"), Math.max(1, rs.getInt("estimated_duration_minutes")));
            }
        }

        // Tính các khoảng chiếm dụng theo bay_type của các lịch hẹn hiện có
        Map<String, List<LocalDateTime[]>> demandByBayType = new HashMap<>();
        int safeBuf = Math.max(0, bufferMinutes);
        for (Map.Entry<Integer, LocalDateTime> entry : otherBookingStarts.entrySet()) {
            int bid = entry.getKey();
            LocalDateTime bStart = entry.getValue();
            List<Integer> sids = otherBookingServices.getOrDefault(bid, List.of());
            Map<String, Integer> durMap = new HashMap<>();
            for (int sid : sids) {
                String bt = svcBayType.getOrDefault(sid, "WASHING");
                durMap.merge(bt, svcDuration.getOrDefault(sid, 60), Integer::sum);
            }
            List<String> types = new ArrayList<>(durMap.keySet());
            types.sort(Comparator.comparingInt(BookingDAO::bayStageRank));
            LocalDateTime cursor = bStart;
            for (String bt : types) {
                int dur = durMap.get(bt);
                LocalDateTime stEnd = cursor.plusMinutes(dur);
                demandByBayType.computeIfAbsent(bt, k -> new ArrayList<>())
                        .add(new LocalDateTime[]{cursor, stEnd.plusMinutes(safeBuf)});
                cursor = stEnd;
            }
        }

        // 3. Kiểm tra từng công đoạn (stage) so với số khoang khả dụng (loại trừ khoang đang bảo trì / có lịch bảo trì trùng)
        String availBaySql = "SELECT COUNT(*) FROM service_bays sb "
                + "WHERE UPPER(sb.bay_type) = ? AND sb.status <> 'MAINTENANCE' "
                + "AND NOT EXISTS (SELECT 1 FROM bay_maintenance_schedules m "
                + "WHERE m.bay_id = sb.bay_id AND m.status IN ('SCHEDULED','IN_PROGRESS') "
                + "AND m.start_time < ? AND m.end_time > ?)";

        for (StageWindow stage : stages) {
            int availableBays = 0;
            try (PreparedStatement ps = conn.prepareStatement(availBaySql)) {
                ps.setString(1, stage.bayType());
                ps.setTimestamp(2, Timestamp.valueOf(stage.endWithBuffer()));
                ps.setTimestamp(3, Timestamp.valueOf(stage.start()));
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) availableBays = rs.getInt(1);
                }
            }
            if (availableBays <= 0) {
                return "Không còn khoang loại " + stage.bayType() + " khả dụng (đang bảo trì hoặc chưa thiết lập) trong khung giờ này.";
            }

            // Sweep-line tính đỉnh đồng thời trong khoảng [stage.start, stage.endWithBuffer):
            // mỗi khoảng chiếm dụng (đã cắt vào khung công đoạn) sinh sự kiện +1 lúc bắt đầu, -1 lúc kết thúc.
            // Duyệt sự kiện theo thời gian, cộng dồn để biết số lịch đang chiếm khoang tại mỗi thời điểm.
            List<LocalDateTime[]> intervals = demandByBayType.getOrDefault(stage.bayType(), List.of());
            List<Object[]> events = new ArrayList<>();
            for (LocalDateTime[] iv : intervals) {
                if (iv[0].isBefore(stage.endWithBuffer()) && stage.start().isBefore(iv[1])) {
                    LocalDateTime clippedStart = iv[0].isBefore(stage.start()) ? stage.start() : iv[0];
                    LocalDateTime clippedEnd = iv[1].isAfter(stage.endWithBuffer()) ? stage.endWithBuffer() : iv[1];
                    events.add(new Object[]{clippedStart, 1});
                    events.add(new Object[]{clippedEnd, -1});
                }
            }
            // Cùng thời điểm thì xử lý -1 trước +1: lịch kết thúc đúng lúc lịch khác bắt đầu không tính là trùng
            events.sort((a, b) -> {
                int cmp = ((LocalDateTime) a[0]).compareTo((LocalDateTime) b[0]);
                return cmp != 0 ? cmp : Integer.compare((Integer) a[1], (Integer) b[1]);
            });
            int current = 0, peak = 0;
            for (Object[] ev : events) {
                current += (Integer) ev[1];
                if (current > peak) peak = current;
            }
            if (peak >= availableBays) {
                return "Khung giờ này đã đầy công suất cho khoang " + stage.bayType()
                        + " (" + peak + "/" + availableBays + "). Vui lòng chọn khung giờ khác.";
            }
        }

        return null;
    }

    /**
     * Kiểm tra nhanh 1 khung giờ có còn sức chứa khoang tương thích cho danh sách dịch vụ không.
     */
    public boolean isSlotAvailable(LocalDateTime slotStart, List<Integer> serviceIds,
                                   int bufferMinutes, Integer excludeBookingId) throws SQLException {
        try (Connection conn = getConnection()) {
            List<StageWindow> stages = buildStages(conn, slotStart, serviceIds, bufferMinutes);
            if (stages.isEmpty()) return false;
            return checkCapacityAndVehicleConflict(conn, 0, stages, bufferMinutes, excludeBookingId) == null;
        }
    }

    /**
     * Đổi lịch hẹn với khóa transaction chống vượt công suất và ghi lịch sử thay đổi.
     * Trả về null nếu thành công, ngược lại trả thông báo lỗi.
     *
     * Khóa toàn bộ bảng service_bays trước (UPDLOCK, HOLDLOCK) để hai yêu cầu đặt/đổi lịch đồng thời
     * phải chờ nhau, tránh cả hai cùng thấy "còn chỗ" rồi cùng ghi vượt công suất.
     * Khi kiểm tra sức chứa bỏ qua chính lịch đang đổi (excludeBookingId); phân công cũ ở trạng thái
     * ASSIGNED được đánh dấu REASSIGNED để điều phối viên phân công lại theo giờ mới.
     */
    public String rescheduleWithLock(int bookingId, LocalDateTime newBookingTime,
                                     int bufferMinutes, int changedByUserId, String reason) {
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                // Khóa toàn bộ khoang để tuần tự hóa kiểm tra sức chứa
                try (PreparedStatement lockBays = conn.prepareStatement("SELECT bay_id FROM service_bays WITH (UPDLOCK, HOLDLOCK) ORDER BY bay_id");
                     ResultSet rs = lockBays.executeQuery()) {
                    while (rs.next()) { /* lock rows */ }
                }

                // Khóa bản ghi booking
                String oldStatus;
                int vehicleId;
                LocalDateTime oldTime;
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT status, vehicle_id, booking_time FROM bookings WITH (UPDLOCK, HOLDLOCK) WHERE booking_id = ?")) {
                    ps.setInt(1, bookingId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return "Không tìm thấy lịch hẹn.";
                        }
                        oldStatus = rs.getString("status");
                        vehicleId = rs.getInt("vehicle_id");
                        oldTime = rs.getTimestamp("booking_time").toLocalDateTime();
                    }
                }
                if (!"PENDING".equalsIgnoreCase(oldStatus) && !"CONFIRMED".equalsIgnoreCase(oldStatus)) {
                    conn.rollback();
                    return "Chỉ được đổi lịch khi lịch hẹn ở trạng thái Chờ xác nhận hoặc Đã xác nhận.";
                }
                if (!ActorDAO.frontDesk(conn, changedByUserId) && !ActorDAO.bookingOwner(conn, bookingId, changedByUserId)) {
                    conn.rollback();
                    return "Bạn không có quyền đổi lịch hẹn này.";
                }

                List<Integer> serviceIds = new ArrayList<>();
                try (PreparedStatement ps = conn.prepareStatement("SELECT service_id FROM booking_services WHERE booking_id = ?")) {
                    ps.setInt(1, bookingId);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) serviceIds.add(rs.getInt("service_id"));
                    }
                }
                if (serviceIds.isEmpty()) {
                    conn.rollback();
                    return "Lịch hẹn không có dịch vụ hợp lệ.";
                }

                List<StageWindow> stages = buildStages(conn, newBookingTime, serviceIds, bufferMinutes);
                String capErr = checkCapacityAndVehicleConflict(conn, vehicleId, stages, bufferMinutes, bookingId);
                if (capErr != null) {
                    conn.rollback();
                    return capErr;
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE bookings SET booking_time = ?, updated_at = CURRENT_TIMESTAMP WHERE booking_id = ?")) {
                    ps.setTimestamp(1, Timestamp.valueOf(newBookingTime));
                    ps.setInt(2, bookingId);
                    ps.executeUpdate();
                }

                // Hủy/đánh dấu REASSIGNED cho các phân công cũ ở trạng thái ASSIGNED (nếu có) để điều phối phân công lại
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE assignments SET status = 'REASSIGNED' WHERE booking_id = ? AND status = 'ASSIGNED'")) {
                    ps.setInt(1, bookingId);
                    ps.executeUpdate();
                }

                DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
                String note = "Đổi lịch từ " + oldTime.format(fmt) + " sang " + newBookingTime.format(fmt)
                        + (reason != null && !reason.isBlank() ? " (" + reason.trim() + ")" : "");
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO booking_history (booking_id, previous_status, new_status, changed_by, comment) VALUES (?, ?, ?, ?, ?)")) {
                    ps.setInt(1, bookingId);
                    ps.setString(2, oldStatus);
                    ps.setString(3, oldStatus);
                    if (changedByUserId > 0) ps.setInt(4, changedByUserId);
                    else ps.setNull(4, java.sql.Types.INTEGER);
                    ps.setString(5, note);
                    ps.executeUpdate();
                }

                conn.commit();
                return null;
            } catch (SQLException e) {
                rollback(conn);
                throw e;
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "[BookingDAO] rescheduleWithLock error", e);
            return "Không thể đổi lịch do lỗi cơ sở dữ liệu.";
        }
    }

    /**
     * Tạo lịch hẹn mới kèm kiểm tra sức chứa, bảo trì khoang và chống tranh chấp đồng thời.
     * Trả về null nếu thành công, ngược lại trả thông báo lỗi cụ thể.
     */
    public String insertWithError(Booking item) {

        if (item == null
                || item.getCustomerId() <= 0
                || item.getVehicleId() <= 0
                || item.getBookingTime() == null
                || item.getServices() == null
                || item.getServices().isEmpty()) {

            return "Thông tin đặt lịch không đầy đủ.";
        }

        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                // 0. Khóa toàn bộ khoang dịch vụ theo thứ tự cố định để chống đặt vượt sức chứa đồng thời
                try (PreparedStatement lockBays = conn.prepareStatement("SELECT bay_id FROM service_bays WITH (UPDLOCK, HOLDLOCK) ORDER BY bay_id");
                     ResultSet rs = lockBays.executeQuery()) {
                    while (rs.next()) { /* lock rows */ }
                }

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
                            return "Phương tiện không thuộc khách hàng đã chọn.";
                        }
                    }
                }

                // 1b. Kiểm tra dịch vụ hợp lệ + sức chứa từng công đoạn theo loại khoang + trùng lịch xe
                int bufferMinutes = 15;
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT setting_value FROM operating_settings WHERE setting_key = 'BUFFER_MINUTES'");
                     ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        bufferMinutes = Integer.parseInt(rs.getString(1));
                    }
                } catch (NumberFormatException ignored) {}

                List<Integer> requestedServiceIds = new ArrayList<>();
                Set<Integer> uniqueCheck = new HashSet<>();
                for (BookingService bs : item.getServices()) {
                    if (bs == null || bs.getServiceId() <= 0 || !uniqueCheck.add(bs.getServiceId())) {
                        conn.rollback();
                        return "Danh sách dịch vụ không hợp lệ hoặc bị trùng.";
                    }
                    requestedServiceIds.add(bs.getServiceId());
                }

                List<StageWindow> stages = buildStages(conn, item.getBookingTime(), requestedServiceIds, bufferMinutes);
                String capErr = checkCapacityAndVehicleConflict(conn, item.getVehicleId(), stages, bufferMinutes, null);
                if (capErr != null) {
                    conn.rollback();
                    return capErr;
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

                // 4. Thêm dịch vụ vào lịch hẹn (chốt giá tại thời điểm đặt lịch).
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

                return null;
            } catch (SQLException e) {
                rollback(conn);
                throw e;
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "[BookingDAO] insert error", e);

            return "Không thể tạo lịch hẹn do lỗi hệ thống. Vui lòng thử lại.";

        }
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

}
