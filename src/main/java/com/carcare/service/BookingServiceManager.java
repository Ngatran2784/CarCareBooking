
package com.carcare.service;

import com.carcare.dal.BookingDAO;
import com.carcare.model.Booking;
import com.carcare.util.ScheduleConflictUtil;

import java.sql.SQLException;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Quản lý nghiệp vụ đặt lịch.
 */
public class BookingServiceManager {

    private static final Logger LOGGER = Logger.getLogger(BookingServiceManager.class.getName());

    private final BookingDAO bookingDAO;

    public BookingServiceManager() {
        this.bookingDAO = new BookingDAO();
    }

    public BookingServiceManager(BookingDAO bookingDAO) {
        this.bookingDAO = bookingDAO;
    }

    /**
     * Kiểm tra điều kiện trước khi tạo lịch hẹn.
     */
    public boolean createBooking(Booking booking) {
        return createBookingWithError(booking) == null;
    }

    /**
     * Kiểm tra đầy đủ quy tắc nghiệp vụ và sức chứa khoang trước khi tạo lịch hẹn.
     * Trả về null nếu thành công, ngược lại trả thông báo lỗi cụ thể.
     */
    public String createBookingWithError(Booking booking) {

        if (booking == null
                || booking.getCustomerId() <= 0
                || booking.getVehicleId() <= 0
                || booking.getBookingTime() == null
                || booking.getServices() == null
                || booking.getServices().isEmpty()) {
            return "Thông tin đặt lịch không đầy đủ.";
        }

        try {
            String timeErr = validateBookingTimeAndDuration(
                    booking.getBookingTime(), booking.getServices());
            if (timeErr != null) {
                return timeErr;
            }
            return bookingDAO.insertWithError(booking);
        } catch (SQLException | NumberFormatException | DateTimeException e) {
            LOGGER.log(Level.WARNING, "Invalid booking data or operating-time configuration", e);
            return "Cấu hình thời gian hoạt động hoặc dữ liệu đặt lịch không hợp lệ.";
        }
    }

    /**
     * Đổi lịch hẹn sang khung giờ mới sau khi kiểm tra quy tắc vận hành và sức chứa khoang.
     * Trả về null nếu thành công, ngược lại trả thông báo lỗi cụ thể.
     */
    public String rescheduleBooking(int bookingId, LocalDateTime newBookingTime,
                                    int changedByUserId, String reason) {
        if (bookingId <= 0 || newBookingTime == null) {
            return "Thông tin đổi lịch không hợp lệ.";
        }
        try {
            Booking existing = bookingDAO.findById(bookingId);
            if (existing == null) {
                return "Không tìm thấy lịch hẹn.";
            }
            if (!"PENDING".equalsIgnoreCase(existing.getStatus())
                    && !"CONFIRMED".equalsIgnoreCase(existing.getStatus())) {
                return "Chỉ được đổi lịch khi lịch hẹn đang Chờ xác nhận hoặc Đã xác nhận.";
            }
            String timeErr = validateBookingTimeAndDuration(newBookingTime, existing.getServices());
            if (timeErr != null) {
                return timeErr;
            }
            int bufferMinutes = Integer.parseInt(bookingDAO.getSettingValue("BUFFER_MINUTES"));
            return bookingDAO.rescheduleWithLock(bookingId, newBookingTime, bufferMinutes, changedByUserId, reason);
        } catch (SQLException | NumberFormatException | DateTimeException e) {
            LOGGER.log(Level.WARNING, "Reschedule booking failed", e);
            return "Không thể đổi lịch do lỗi cấu hình hoặc cơ sở dữ liệu.";
        }
    }

    private String validateBookingTimeAndDuration(LocalDateTime bookingTime,
                                                  List<com.carcare.model.BookingService> services)
            throws SQLException {
        LocalDate bookingDate = bookingTime.toLocalDate();
        LocalTime startTime = bookingTime.toLocalTime();

        // 1. Không nhận lịch trong quá khứ
        if (!bookingTime.isAfter(LocalDateTime.now())) {
            return "Không thể đặt lịch trong quá khứ.";
        }

        // 2. Đọc cấu hình hoạt động
        String openingValue = bookingDAO.getSettingValue("OPENING_TIME");
        String closingValue = bookingDAO.getSettingValue("CLOSING_TIME");
        String bufferValue = bookingDAO.getSettingValue("BUFFER_MINUTES");
        String intervalValue = bookingDAO.getSettingValue("SLOT_INTERVAL_MINUTES");
        String advanceValue = bookingDAO.getSettingValue("MAX_ADVANCE_BOOKING_DAYS");

        if (openingValue == null || closingValue == null
                || bufferValue == null || intervalValue == null
                || advanceValue == null) {
            return "Chưa cấu hình thời gian hoạt động của trung tâm.";
        }

        LocalTime openingTime = LocalTime.parse(openingValue);
        LocalTime closingTime = LocalTime.parse(closingValue);

        int bufferMinutes = Integer.parseInt(bufferValue);
        int slotInterval = Integer.parseInt(intervalValue);
        int maxAdvanceDays = Integer.parseInt(advanceValue);

        if (bufferMinutes < 0 || slotInterval <= 0
                || maxAdvanceDays < 0
                || !openingTime.isBefore(closingTime)
                || openingTime.getSecond() != 0 || openingTime.getNano() != 0
                || closingTime.getSecond() != 0 || closingTime.getNano() != 0) {
            return "Cấu hình thời gian hoạt động không hợp lệ.";
        }

        // 3. Kiểm tra giới hạn ngày đặt trước
        LocalDate today = LocalDate.now();
        long daysAhead = ChronoUnit.DAYS.between(today, bookingDate);
        if (daysAhead < 0) {
            return "Không thể đặt lịch trong quá khứ.";
        }
        if (daysAhead > maxAdvanceDays) {
            return "Ngày đặt lịch vượt quá giới hạn cho phép (" + maxAdvanceDays + " ngày).";
        }

        // 4. Kiểm tra ngày nghỉ
        if (bookingDAO.isClosedHoliday(bookingDate)) {
            return "Trung tâm nghỉ vào ngày này. Vui lòng chọn ngày khác.";
        }

        // 5. Kiểm tra giờ bắt đầu
        if (startTime.isBefore(openingTime) || !startTime.isBefore(closingTime)) {
            return "Giờ đặt lịch nằm ngoài khung giờ hoạt động (" + openingValue.substring(0, 5) + " - " + closingValue.substring(0, 5) + ").";
        }

        // 6. Kiểm tra khung giờ theo khoảng cách cấu hình
        long minutesFromOpening = ChronoUnit.MINUTES.between(openingTime, startTime);
        if (minutesFromOpening % slotInterval != 0
                || startTime.getSecond() != 0
                || startTime.getNano() != 0) {
            return "Giờ bắt đầu phải khớp bước nhảy khung giờ (" + slotInterval + " phút).";
        }

        // 7. Lấy tổng thời lượng dịch vụ từ database
        int totalDuration = bookingDAO.getTotalServiceDuration(services);
        if (totalDuration <= 0) {
            return "Danh sách dịch vụ không hợp lệ hoặc đã ngừng cung cấp.";
        }

        long availableMinutes = ChronoUnit.MINUTES.between(startTime, closingTime);
        if ((long) totalDuration + bufferMinutes > availableMinutes) {
            return "Tổng thời lượng dịch vụ vượt quá giờ đóng cửa của trung tâm.";
        }

        // 8. Tính thời gian kết thúc dự kiến, bao gồm thời gian đệm
        LocalDateTime estimatedEndTime = ScheduleConflictUtil.calculateEstimatedEndTime(
                bookingTime, totalDuration, bufferMinutes);
        LocalDateTime closingDateTime = bookingDate.atTime(closingTime);
        if (estimatedEndTime == null || estimatedEndTime.isAfter(closingDateTime)) {
            return "Thời gian hoàn thành dự kiến vượt quá giờ đóng cửa.";
        }

        return null;
    }

    public List<Booking> getActiveBookings() {
        return bookingDAO.findAll();
    }
}
