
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

        if (booking == null
                || booking.getCustomerId() <= 0
                || booking.getVehicleId() <= 0
                || booking.getBookingTime() == null
                || booking.getServices() == null
                || booking.getServices().isEmpty()) {
            return false;
        }

        try {
            LocalDateTime bookingTime = booking.getBookingTime();
            LocalDate bookingDate = bookingTime.toLocalDate();
            LocalTime startTime = bookingTime.toLocalTime();

            // 1. Không nhận lịch trong quá khứ
            if (!bookingTime.isAfter(LocalDateTime.now())) {
                return false;
            }

            // 2. Đọc cấu hình hoạt động
            String openingValue =
                    bookingDAO.getSettingValue("OPENING_TIME");

            String closingValue =
                    bookingDAO.getSettingValue("CLOSING_TIME");

            String bufferValue =
                    bookingDAO.getSettingValue("BUFFER_MINUTES");

            String intervalValue =
                    bookingDAO.getSettingValue("SLOT_INTERVAL_MINUTES");

            String advanceValue =
                    bookingDAO.getSettingValue("MAX_ADVANCE_BOOKING_DAYS");

            if (openingValue == null || closingValue == null
                    || bufferValue == null || intervalValue == null
                    || advanceValue == null) {
                return false;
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
                return false;
            }

            // 3. Kiểm tra giới hạn ngày đặt trước
            LocalDate today = LocalDate.now();

            long daysAhead = ChronoUnit.DAYS.between(today, bookingDate);

            if (daysAhead < 0 || daysAhead > maxAdvanceDays) {
                return false;
            }

            // 4. Kiểm tra ngày nghỉ
            if (bookingDAO.isClosedHoliday(bookingDate)) {
                return false;
            }

            // 5. Kiểm tra giờ bắt đầu
            if (startTime.isBefore(openingTime)
                    || !startTime.isBefore(closingTime)) {
                return false;
            }

            // 6. Kiểm tra khung giờ theo khoảng cách cấu hình
            long minutesFromOpening =
                    ChronoUnit.MINUTES.between(openingTime, startTime);

            if (minutesFromOpening % slotInterval != 0
                    || startTime.getSecond() != 0
                    || startTime.getNano() != 0) {
                return false;
            }

            // 7. Lấy tổng thời lượng dịch vụ từ database
            int totalDuration =
                    bookingDAO.getTotalServiceDuration(booking.getServices());

            if (totalDuration <= 0) {
                return false;
            }

            long availableMinutes = ChronoUnit.MINUTES.between(
                    startTime, closingTime);
            if ((long) totalDuration + bufferMinutes > availableMinutes) {
                return false;
            }

            // 8. Tính thời gian kết thúc dự kiến, bao gồm thời gian đệm
            LocalDateTime estimatedEndTime =
                    ScheduleConflictUtil.calculateEstimatedEndTime(
                            bookingTime,
                            totalDuration,
                            bufferMinutes
                    );

            // Không cho phép dịch vụ vượt quá giờ đóng cửa
            LocalDateTime closingDateTime =
                    bookingDate.atTime(closingTime);

            if (estimatedEndTime == null
                    || estimatedEndTime.isAfter(closingDateTime)) {
                return false;
            }

            // 9. Lưu lịch hẹn
            return bookingDAO.insert(booking);

        } catch (SQLException | NumberFormatException | DateTimeException e) {
            LOGGER.log(Level.WARNING, "Invalid booking data or operating-time configuration", e);
            return false;
        }
    }

    public List<Booking> getActiveBookings() {
        return bookingDAO.findAll();
    }
}
