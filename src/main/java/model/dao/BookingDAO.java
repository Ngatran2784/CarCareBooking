
package model.dao;

import common.DBContext;
import model.bean.Booking;
import model.bean.BookingService;
import model.bean.Service;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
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

    private static final Logger LOGGER = Logger.getLogger(BookingDAO.class.getName());

    /**
     * Tìm lịch hẹn theo ID.
     * Đồng thời lấy danh sách dịch vụ của lịch hẹn.
     */
    public Booking findById(int bookingId) {
        try (Connection conn = getConnection()) {
            Booking booking = selectOne(conn, null, "SELECT * FROM bookings WHERE booking_id = ?", this::mapBooking, bookingId);
            if (booking != null) {
                booking.setServices(findServicesByBookingId(conn, bookingId));
            }
            return booking;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "[BookingDAO] findById error", e);
            return null;
        }
    }

    /** Chuyển trạng thái lịch hẹn trong transaction (khóa bản ghi bằng UPDLOCK, HOLDLOCK) và ghi nhận vào booking_history. */
    public boolean transitionStatus(int bookingId, String action, int changedBy, String comment) {
        if (bookingId <= 0 || changedBy <= 0 || action == null) {
            return false;
        }
        String targetStatus = switch (action) {
            case "confirm" -> "CONFIRMED";
            case "reject", "cancel" -> "CANCELLED";
            default -> null;
        };
        if (targetStatus == null) return false;
        try (Connection conn = beginTransaction()) {
            try {
                String currentStatus = selectOne(conn, null,
                        "SELECT status FROM bookings WITH (UPDLOCK, HOLDLOCK) WHERE booking_id = ?", rs -> rs.getString(1), bookingId);
                boolean allowed = switch (action) {
                    case "confirm", "reject" -> "PENDING".equals(currentStatus);
                    case "cancel" -> "PENDING".equals(currentStatus) || "CONFIRMED".equals(currentStatus);
                    default -> false;
                };
                // Lễ tân/quản lý được duyệt hoặc từ chối; chỉ chính khách hàng được hủy lịch của mình
                boolean staffActor = allowed && ActorDAO.frontDesk(conn, changedBy);
                boolean permitted = allowed && ("cancel".equals(action)
                        ? !staffActor && ActorDAO.bookingOwner(conn, bookingId, changedBy)
                        : staffActor);
                if (!permitted || execute(conn, "UPDATE bookings SET status = ? WHERE booking_id = ? AND status = ?",
                        targetStatus, bookingId, currentStatus) != 1) {
                    rollback(conn);
                    return false;
                }
                execute(conn, "INSERT INTO booking_history (booking_id, previous_status, new_status, changed_by, comment) "
                        + "VALUES (?, ?, ?, ?, ?)", bookingId, currentStatus, targetStatus, changedBy, comment);
                if ("CANCELLED".equals(targetStatus)) {
                    execute(conn, "UPDATE assignments SET status = 'REASSIGNED' "
                            + "WHERE booking_id = ? AND status IN ('ASSIGNED', 'IN_PROGRESS')", bookingId);
                    execute(conn, "UPDATE service_bays SET status = 'AVAILABLE' "
                            + "WHERE service_bays.status = 'OCCUPIED' "
                            + "AND service_bays.bay_id IN (SELECT DISTINCT bay_id FROM assignments WHERE booking_id = ? AND bay_id IS NOT NULL) "
                            + "AND NOT EXISTS (SELECT 1 FROM assignments a2 WHERE a2.bay_id = service_bays.bay_id AND a2.status = 'IN_PROGRESS')", bookingId);
                }
                commit(conn);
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
        try (Connection conn = getConnection()) {
            List<Booking> list = select(conn, "SELECT * FROM bookings ORDER BY booking_time DESC", this::mapBooking);
            for (Booking booking : list) {
                booking.setServices(findServicesByBookingId(conn, booking.getBookingId()));
            }
            return list;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "[BookingDAO] findAll error", e);
            return new ArrayList<>();
        }
    }

    /**
     * Lấy danh sách lịch hẹn phục vụ giao diện.
     *
     * customerId = null: lấy toàn bộ lịch hẹn.
     * customerId khác null: chỉ lấy lịch của khách hàng đó.
     *
     * Hỗ trợ lọc theo từ khóa, ngày và trạng thái.
     */
    public List<Map<String, Object>> findForList(Integer customerId, String keyword, String date, String status) {
        // Lịch sử trạng thái mới nhất và danh sách tên dịch vụ được lấy bằng truy vấn con cho từng lịch hẹn
        String lastHistory = "FROM booking_history bh WHERE bh.booking_id = b.booking_id "
                + "ORDER BY bh.change_time DESC, bh.history_id DESC OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY";
        StringBuilder sql = new StringBuilder("SELECT b.booking_id, b.booking_code, b.booking_time, b.status, "
                + "c.full_name AS customer_name, c.phone AS customer_phone, v.license_plate, "
                + "(SELECT bh.change_time " + lastHistory + ") AS last_status_change, "
                + "(SELECT bh.comment " + lastHistory + ") AS last_status_comment, "
                + "(SELECT STRING_AGG(CAST(names.service_name AS nvarchar(max)), ', ') "
                + "WITHIN GROUP (ORDER BY names.service_name) FROM "
                + "(SELECT DISTINCT x.booking_id, sv.service_name FROM booking_services x "
                + "JOIN services sv ON sv.service_id = x.service_id) names "
                + "WHERE names.booking_id = b.booking_id) AS service_names, "
                + "COALESCE(SUM(bs.price), 0) AS total_amount "
                + "FROM bookings b JOIN customers c ON b.customer_id = c.customer_id "
                + "JOIN vehicles v ON b.vehicle_id = v.vehicle_id "
                + "LEFT JOIN booking_services bs ON b.booking_id = bs.booking_id "
                + "LEFT JOIN services s ON bs.service_id = s.service_id WHERE 1 = 1 ");
        List<Object> params = new ArrayList<>();
        if (customerId != null) {
            sql.append("AND b.customer_id = ? ");
            params.add(customerId);
        }
        if (keyword != null && !keyword.trim().isEmpty()) {
            String search = "%" + keyword.trim() + "%";
            sql.append("AND (b.booking_code LIKE ? OR v.license_plate LIKE ? OR c.phone LIKE ?) ");
            params.addAll(List.of(search, search, search));
        }
        if (date != null && !date.trim().isEmpty()) {
            sql.append("AND CAST(b.booking_time AS date) = ? ");
            params.add(date);
        }
        if (status != null && !status.trim().isEmpty()) {
            sql.append("AND b.status = ? ");
            params.add(status);
        }
        sql.append("GROUP BY b.booking_id, b.booking_code, b.booking_time, b.status, c.full_name, c.phone, v.license_plate "
                + "ORDER BY b.booking_time DESC");

        return select(sql.toString(), rs -> {
            Map<String, Object> item = new HashMap<>();
            item.put("booking_id", rs.getInt("booking_id"));
            item.put("booking_code", rs.getString("booking_code"));
            item.put("booking_time", rs.getTimestamp("booking_time"));
            item.put("status", rs.getString("status"));
            item.put("customer_name", rs.getString("customer_name"));
            item.put("customer_phone", rs.getString("customer_phone"));
            item.put("license_plate", rs.getString("license_plate"));
            item.put("last_status_change", rs.getTimestamp("last_status_change"));
            item.put("last_status_comment", rs.getString("last_status_comment"));
            item.put("service_names", rs.getString("service_names"));
            item.put("total_amount", rs.getBigDecimal("total_amount"));
            return item;
        }, params.toArray());
    }

    /**
     * Lấy danh sách dịch vụ thuộc một lịch hẹn.
     */
    private List<BookingService> findServicesByBookingId(
            Connection conn, int bookingId) throws SQLException {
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

        List<BookingService> list = select(conn, sql, rs -> {
            BookingService bookingService = new BookingService();
            bookingService.setBookingServiceId(rs.getInt("booking_service_id"));
            bookingService.setBookingId(rs.getInt("booking_id"));
            bookingService.setServiceId(rs.getInt("service_id"));
            bookingService.setPrice(rs.getBigDecimal("price"));
            bookingService.setNotes(rs.getString("notes"));
            Service service = new Service();
            service.setServiceId(rs.getInt("service_id"));
            service.setServiceName(rs.getString("service_name"));
            service.setDescription(rs.getString("description"));
            service.setBasePrice(rs.getBigDecimal("base_price"));
            service.setEstimatedDurationMinutes(rs.getInt("estimated_duration_minutes"));
            service.setStatus(rs.getString("status"));
            service.setCreatedAt(dateTime(rs, "created_at"));
            bookingService.setService(service);
            return bookingService;
        }, bookingId);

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

        booking.setBookingTime(dateTime(rs, "booking_time"));
        booking.setStatus(rs.getString("status"));
        booking.setNotes(rs.getString("notes"));

        booking.setCreatedAt(dateTime(rs, "created_at"));
        booking.setUpdatedAt(dateTime(rs, "updated_at"));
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
        String placeholders = String.join(",", Collections.nCopies(serviceIds.size(), "?"));
        List<Object[]> services = select(conn, "SELECT service_id, COALESCE(bay_type, 'WASHING') AS bay_type, estimated_duration_minutes "
                + "FROM services WHERE service_id IN (" + placeholders + ") AND status = 'ACTIVE'",
                rs -> new Object[]{rs.getInt(1), rs.getString(2).toUpperCase(), rs.getInt(3)}, serviceIds.toArray());
        // Mọi dịch vụ phải tồn tại, đang hoạt động và có thời lượng dương
        if (services.size() != serviceIds.size() || services.stream().anyMatch(s -> (int) s[2] <= 0)) {
            return List.of();
        }
        Map<String, List<Integer>> byBayType = new LinkedHashMap<>();
        Map<String, Integer> durationByBayType = new LinkedHashMap<>();
        for (Object[] s : services) {
            byBayType.computeIfAbsent((String) s[1], k -> new ArrayList<>()).add((int) s[0]);
            durationByBayType.merge((String) s[1], (int) s[2], Integer::sum);
        }
        return toStages(startTime, durationByBayType, byBayType, bufferMinutes);
    }

    /** Chia lịch hẹn thành các công đoạn nối tiếp nhau theo thứ tự loại khoang (rửa -> chăm sóc -> cơ khí). */
    private static List<StageWindow> toStages(LocalDateTime start, Map<String, Integer> durationByBayType,
                                              Map<String, List<Integer>> servicesByBayType, int bufferMinutes) {
        List<String> types = new ArrayList<>(durationByBayType.keySet());
        types.sort(Comparator.comparingInt(BookingDAO::bayStageRank));
        List<StageWindow> stages = new ArrayList<>();
        LocalDateTime cursor = start;
        for (String bayType : types) {
            int duration = durationByBayType.get(bayType);
            LocalDateTime end = cursor.plusMinutes(duration);
            stages.add(new StageWindow(bayType, cursor, end, end.plusMinutes(Math.max(0, bufferMinutes)), duration,
                    servicesByBayType.getOrDefault(bayType, List.of())));
            cursor = end;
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
        java.sql.Date bookingDate = java.sql.Date.valueOf(overallStart.toLocalDate());
        String active = "AND b.status IN ('PENDING','CONFIRMED','CHECKED_IN','IN_PROGRESS') "
                + (excludeBookingId != null ? "AND b.booking_id <> ? " : "");
        List<Object> dayArgs = new ArrayList<>(List.of(bookingDate));
        if (excludeBookingId != null) dayArgs.add(excludeBookingId);

        // 1. Chính phương tiện đó không được có lịch hẹn khác chồng giờ
        if (vehicleId > 0) {
            List<Object> args = new ArrayList<>(List.of(vehicleId));
            args.addAll(dayArgs);
            List<LocalDateTime[]> others = select(conn, "SELECT b.booking_time, COALESCE(SUM(s.estimated_duration_minutes), 60) AS total_dur "
                    + "FROM bookings b LEFT JOIN booking_services bs ON bs.booking_id = b.booking_id "
                    + "LEFT JOIN services s ON s.service_id = bs.service_id "
                    + "WHERE b.vehicle_id = ? AND CAST(b.booking_time AS date) = ? " + active
                    + "GROUP BY b.booking_id, b.booking_time", rs -> {
                LocalDateTime start = dateTime(rs, "booking_time");
                return new LocalDateTime[]{start, start.plusMinutes(rs.getInt("total_dur") + Math.max(0, bufferMinutes))};
            }, args.toArray());
            for (LocalDateTime[] other : others) {
                if (overallStart.isBefore(other[1]) && other[0].isBefore(overallEndWithBuf)) {
                    return "Phương tiện này đã có một lịch hẹn khác trùng khung giờ.";
                }
            }
        }

        // 2. Các khoảng chiếm dụng theo loại khoang của mọi lịch hẹn đang hoạt động trong ngày
        Map<Integer, Object[]> services = new HashMap<>();
        select(conn, "SELECT service_id, COALESCE(bay_type,'WASHING') AS bay_type, estimated_duration_minutes FROM services",
                rs -> services.put(rs.getInt(1), new Object[]{rs.getString(2).toUpperCase(), Math.max(1, rs.getInt(3))}));
        Map<Integer, LocalDateTime> otherStarts = new LinkedHashMap<>();
        Map<Integer, Map<String, Integer>> otherDurations = new HashMap<>();
        select(conn, "SELECT b.booking_id, b.booking_time, bs.service_id FROM bookings b "
                + "JOIN booking_services bs ON bs.booking_id = b.booking_id "
                + "WHERE CAST(b.booking_time AS date) = ? " + active + "ORDER BY b.booking_id", rs -> {
            int bookingId = rs.getInt("booking_id");
            Object[] service = services.getOrDefault(rs.getInt("service_id"), new Object[]{"WASHING", 60});
            otherStarts.putIfAbsent(bookingId, dateTime(rs, "booking_time"));
            otherDurations.computeIfAbsent(bookingId, k -> new HashMap<>()).merge((String) service[0], (int) service[1], Integer::sum);
            return null;
        }, dayArgs.toArray());
        Map<String, List<StageWindow>> demandByBayType = new HashMap<>();
        otherStarts.forEach((bookingId, start) -> {
            for (StageWindow s : toStages(start, otherDurations.get(bookingId), Map.of(), bufferMinutes)) {
                demandByBayType.computeIfAbsent(s.bayType(), k -> new ArrayList<>()).add(s);
            }
        });

        // 3. Mỗi công đoạn: số lịch chồng nhau lúc cao điểm phải nhỏ hơn số khoang khả dụng (không bảo trì)
        for (StageWindow stage : stages) {
            int availableBays = selectOne(conn, 0, "SELECT COUNT(*) FROM service_bays sb "
                    + "WHERE UPPER(sb.bay_type) = ? AND sb.status <> 'MAINTENANCE' "
                    + "AND NOT EXISTS (SELECT 1 FROM bay_maintenance_schedules m "
                    + "WHERE m.bay_id = sb.bay_id AND m.status IN ('SCHEDULED','IN_PROGRESS') "
                    + "AND m.start_time < ? AND m.end_time > ?)", rs -> rs.getInt(1),
                    stage.bayType(), Timestamp.valueOf(stage.endWithBuffer()), Timestamp.valueOf(stage.start()));
            if (availableBays <= 0) {
                return "Không còn khoang loại " + stage.bayType() + " khả dụng (đang bảo trì hoặc chưa thiết lập) trong khung giờ này.";
            }
            int peak = peakOverlap(stage, demandByBayType.getOrDefault(stage.bayType(), List.of()));
            if (peak >= availableBays) {
                return "Khung giờ này đã đầy công suất cho khoang " + stage.bayType()
                        + " (" + peak + "/" + availableBays + "). Vui lòng chọn khung giờ khác.";
            }
        }
        return null;
    }

    /**
     * Sweep-line: số khoảng chiếm dụng chồng nhau nhiều nhất trong khung [stage.start, stage.endWithBuffer).
     * Mỗi khoảng (đã cắt vào khung) sinh sự kiện +1 lúc bắt đầu, -1 lúc kết thúc; cộng dồn theo thời gian.
     */
    private static int peakOverlap(StageWindow stage, List<StageWindow> demand) {
        List<Map.Entry<LocalDateTime, Integer>> events = new ArrayList<>();
        for (StageWindow other : demand) {
            if (other.start().isBefore(stage.endWithBuffer()) && stage.start().isBefore(other.endWithBuffer())) {
                events.add(Map.entry(other.start().isBefore(stage.start()) ? stage.start() : other.start(), 1));
                events.add(Map.entry(other.endWithBuffer().isAfter(stage.endWithBuffer()) ? stage.endWithBuffer() : other.endWithBuffer(), -1));
            }
        }
        // Cùng thời điểm thì xử lý -1 trước +1: lịch kết thúc đúng lúc lịch khác bắt đầu không tính là trùng
        events.sort(Map.Entry.<LocalDateTime, Integer>comparingByKey().thenComparing(Map.Entry.comparingByValue()));
        int current = 0, peak = 0;
        for (Map.Entry<LocalDateTime, Integer> event : events) {
            current += event.getValue();
            peak = Math.max(peak, current);
        }
        return peak;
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
        try (Connection conn = beginTransaction()) {
            try {
                // Khóa toàn bộ khoang để tuần tự hóa kiểm tra sức chứa, rồi khóa bản ghi lịch hẹn
                select(conn, "SELECT bay_id FROM service_bays WITH (UPDLOCK, HOLDLOCK) ORDER BY bay_id", rs -> rs.getInt(1));
                Booking old = selectOne(conn, null, "SELECT * FROM bookings WITH (UPDLOCK, HOLDLOCK) WHERE booking_id = ?",
                        this::mapBooking, bookingId);
                String error = null;
                List<Integer> serviceIds = List.of();
                if (old == null) {
                    error = "Không tìm thấy lịch hẹn.";
                } else if (!"PENDING".equalsIgnoreCase(old.getStatus()) && !"CONFIRMED".equalsIgnoreCase(old.getStatus())) {
                    error = "Chỉ được đổi lịch khi lịch hẹn ở trạng thái Chờ xác nhận hoặc Đã xác nhận.";
                } else if (!ActorDAO.frontDesk(conn, changedByUserId) && !ActorDAO.bookingOwner(conn, bookingId, changedByUserId)) {
                    error = "Bạn không có quyền đổi lịch hẹn này.";
                } else {
                    serviceIds = select(conn, "SELECT service_id FROM booking_services WHERE booking_id = ?", rs -> rs.getInt(1), bookingId);
                    if (serviceIds.isEmpty()) error = "Lịch hẹn không có dịch vụ hợp lệ.";
                }
                if (error == null) {
                    List<StageWindow> stages = buildStages(conn, newBookingTime, serviceIds, bufferMinutes);
                    error = checkCapacityAndVehicleConflict(conn, old.getVehicleId(), stages, bufferMinutes, bookingId);
                }
                if (error != null) {
                    rollback(conn);
                    return error;
                }

                execute(conn, "UPDATE bookings SET booking_time = ?, updated_at = CURRENT_TIMESTAMP WHERE booking_id = ?",
                        Timestamp.valueOf(newBookingTime), bookingId);
                // Phân công cũ chưa bắt đầu được đánh dấu REASSIGNED để điều phối phân công lại
                execute(conn, "UPDATE assignments SET status = 'REASSIGNED' WHERE booking_id = ? AND status = 'ASSIGNED'", bookingId);
                DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
                String note = "Đổi lịch từ " + old.getBookingTime().format(fmt) + " sang " + newBookingTime.format(fmt)
                        + (reason != null && !reason.isBlank() ? " (" + reason.trim() + ")" : "");
                execute(conn, "INSERT INTO booking_history (booking_id, previous_status, new_status, changed_by, comment) "
                        + "VALUES (?, ?, ?, ?, ?)", bookingId, old.getStatus(), old.getStatus(),
                        changedByUserId > 0 ? changedByUserId : null, note);
                commit(conn);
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
        if (item == null || item.getCustomerId() <= 0 || item.getVehicleId() <= 0 || item.getBookingTime() == null
                || item.getServices() == null || item.getServices().isEmpty()) {
            return "Thông tin đặt lịch không đầy đủ.";
        }
        try (Connection conn = beginTransaction()) {
            try {
                // 0. Khóa toàn bộ khoang dịch vụ theo thứ tự cố định để chống đặt vượt sức chứa đồng thời
                select(conn, "SELECT bay_id FROM service_bays WITH (UPDLOCK, HOLDLOCK) ORDER BY bay_id", rs -> rs.getInt(1));

                // 1. Xe phải thuộc khách hàng
                if (!selectOne(conn, false, "SELECT vehicle_id FROM vehicles WHERE vehicle_id = ? AND customer_id = ?",
                        rs -> true, item.getVehicleId(), item.getCustomerId())) {
                    rollback(conn);
                    return "Phương tiện không thuộc khách hàng đã chọn.";
                }

                // 2. Dịch vụ hợp lệ, không trùng; kiểm tra sức chứa từng công đoạn và trùng lịch của xe
                int bufferMinutes = 15;
                try {
                    String buffer = selectOne(conn, null, "SELECT setting_value FROM operating_settings "
                            + "WHERE setting_key = 'BUFFER_MINUTES'", rs -> rs.getString(1));
                    if (buffer != null) bufferMinutes = Integer.parseInt(buffer);
                } catch (NumberFormatException ignored) {}
                List<Integer> requestedServiceIds = new ArrayList<>();
                for (BookingService bs : item.getServices()) {
                    if (bs == null || bs.getServiceId() <= 0 || requestedServiceIds.contains(bs.getServiceId())) {
                        rollback(conn);
                        return "Danh sách dịch vụ không hợp lệ hoặc bị trùng.";
                    }
                    requestedServiceIds.add(bs.getServiceId());
                }
                List<StageWindow> stages = buildStages(conn, item.getBookingTime(), requestedServiceIds, bufferMinutes);
                String capErr = checkCapacityAndVehicleConflict(conn, item.getVehicleId(), stages, bufferMinutes, null);
                if (capErr != null) {
                    rollback(conn);
                    return capErr;
                }

                // 3. Tạo lịch hẹn
                String bookingCode = item.getBookingCode();
                if (bookingCode == null || bookingCode.trim().isEmpty()) {
                    bookingCode = "BK" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
                    item.setBookingCode(bookingCode);
                }
                int bookingId = insertKey(conn, "INSERT INTO bookings (booking_code, customer_id, vehicle_id, booking_time, status, notes) "
                        + "VALUES (?, ?, ?, ?, 'PENDING', ?)", bookingCode, item.getCustomerId(), item.getVehicleId(),
                        Timestamp.valueOf(item.getBookingTime()), item.getNotes());

                // 4. Thêm dịch vụ, chốt giá tại thời điểm đặt lịch
                for (BookingService bookingService : item.getServices()) {
                    BigDecimal currentPrice = selectOne(conn, null, "SELECT base_price FROM services "
                            + "WHERE service_id = ? AND status = 'ACTIVE'", rs -> rs.getBigDecimal(1), bookingService.getServiceId());
                    if (currentPrice == null || currentPrice.signum() < 0) {
                        throw new SQLException("Dịch vụ không tồn tại, đã ngừng hoạt động hoặc có giá không hợp lệ.");
                    }
                    execute(conn, "INSERT INTO booking_services (booking_id, service_id, price, notes) VALUES (?, ?, ?, ?)",
                            bookingId, bookingService.getServiceId(), currentPrice, bookingService.getNotes());
                }

                // 5. Ghi nhận trạng thái ban đầu
                execute(conn, "INSERT INTO booking_history (booking_id, previous_status, new_status, comment) "
                        + "VALUES (?, NULL, 'PENDING', ?)", bookingId, "Tạo lịch hẹn mới");
                commit(conn);
                item.setBookingId(bookingId);
                item.setStatus("PENDING");
                return null;
            } catch (SQLException e) {
                rollback(conn);
                throw e;
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "[BookingDAO] insert error", e);
            return "Không thể tạo lịch hẹn do lỗi hệ thống. Vui lòng thử lại.";
        }
    }

    /**
     * Lấy giá trị cấu hình theo tên.
     */
    public String getSettingValue(String settingKey) throws SQLException {
        try (Connection conn = getConnection()) {
            return selectOne(conn, null, "SELECT setting_value FROM operating_settings WHERE setting_key = ?",
                    rs -> rs.getString(1), settingKey);
        }
    }

    /**
     * Kiểm tra ngày có phải ngày nghỉ đóng cửa hay không.
     */
    public boolean isClosedHoliday(LocalDate date) throws SQLException {
        try (Connection conn = getConnection()) {
            return selectOne(conn, 0, "SELECT COUNT(*) FROM holiday_schedules WHERE holiday_date = ? AND is_closed = 1",
                    rs -> rs.getInt(1), java.sql.Date.valueOf(date)) > 0;
        }
    }

    /**
     * Tính tổng thời lượng của các dịch vụ được chọn.
     *
     * Trả về -1 nếu danh sách rỗng hoặc có dịch vụ
     * không tồn tại/đã ngừng hoạt động.
     */
    public int getTotalServiceDuration(List<BookingService> services) throws SQLException {
        if (services == null || services.isEmpty()) {
            return -1;
        }
        long totalDuration = 0;
        Set<Integer> usedServiceIds = new HashSet<>();
        try (Connection conn = getConnection()) {
            for (BookingService bookingService : services) {
                // Dịch vụ rỗng, trùng lặp, không tồn tại hoặc đã ngừng đều làm cả yêu cầu không hợp lệ
                if (bookingService == null || bookingService.getServiceId() <= 0
                        || !usedServiceIds.add(bookingService.getServiceId())) {
                    return -1;
                }
                int duration = selectOne(conn, 0, "SELECT estimated_duration_minutes FROM services "
                        + "WHERE service_id = ? AND status = 'ACTIVE'", rs -> rs.getInt(1), bookingService.getServiceId());
                if (duration <= 0) return -1;
                totalDuration += duration;
                if (totalDuration > Integer.MAX_VALUE) return -1;
            }
        }
        return (int) totalDuration;
    }

}
