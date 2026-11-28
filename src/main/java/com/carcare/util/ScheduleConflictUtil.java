package com.carcare.util;

import com.carcare.model.enums.BayStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collection;

/**
 * ScheduleConflictUtil: Động cơ tính toán xung đột lịch và công suất khả dụng dùng chung.
 * 
 * Được sử dụng đồng thời bởi:
 * 1. Module Đặt lịch (TV2): Tính toán Time Slots còn trống của xưởng.
 * 2. Module Điều phối xưởng (TV1): Kiểm tra xung đột khoang và kỹ thuật viên khi gán việc.
 */
public final class ScheduleConflictUtil {

    private ScheduleConflictUtil() {}

    /**
     * Kiểm tra xem 2 khoảng thời gian [startA, endA] và [startB, endB] có bị chồng lấn (trùng lặp) nhau không.
     * Quy tắc chuẩn: Khoảng A và B trùng nhau khi và chỉ khi: startA < endB AND endA > startB.
     * Điểm tiếp xúc (startA == endB hoặc endA == startB) KHÔNG tính là trùng lặp.
     */
    public static boolean isOverlapping(LocalDateTime startA, LocalDateTime endA,
                                       LocalDateTime startB, LocalDateTime endB) {
        if (startA == null || endA == null || startB == null || endB == null) {
            return false;
        }
        return startA.isBefore(endB) && endA.isAfter(startB);
    }

    /**
     * Phân biệt trạng thái thời gian thực của Khoang chăm sóc xe:
     * - Khoang bảo trì (MAINTENANCE)
     * - Khoang đang phục vụ xe thực tế (OCCUPIED)
     * - Khoang đã được đặt trước / phân công theo khung giờ (RESERVED)
     * - Khoang trống hoàn toàn, sẵn sàng tiếp nhận (AVAILABLE)
     */
    public static String resolveBayEffectiveStatus(BayStatus baseStatus,
                                                  boolean hasMaintenance,
                                                  boolean hasActiveService,
                                                  boolean hasReservation) {
        if (baseStatus == BayStatus.MAINTENANCE || hasMaintenance) {
            return "MAINTENANCE";
        }
        if (hasActiveService) {
            return "OCCUPIED";
        }
        if (hasReservation) {
            return "RESERVED";
        }
        return "AVAILABLE";
    }

    /**
     * Kiểm tra dịch vụ có nằm hoàn toàn trong khung giờ mở cửa của trung tâm không
     */
    public static boolean isWithinOperatingHours(LocalTime serviceStart, int durationMinutes,
                                                LocalTime openingTime, LocalTime closingTime) {
        if (serviceStart == null || openingTime == null || closingTime == null || durationMinutes <= 0) {
            return false;
        }
        LocalTime serviceEnd = serviceStart.plusMinutes(durationMinutes);
        if (serviceEnd.isBefore(serviceStart)) {
            // Vượt qua nửa đêm -> ngoài giờ làm việc
            return false;
        }
        return !serviceStart.isBefore(openingTime) && !serviceEnd.isAfter(closingTime);
    }

    /**
     * Kiểm tra ngày đặt lịch có rơi vào ngày nghỉ lễ / ngày đóng cửa xưởng không
     */
    public static boolean isHoliday(LocalDate date, Collection<LocalDate> holidays) {
        if (date == null || holidays == null) return false;
        return holidays.contains(date);
    }

    /**
     * Tính toán thời gian kết thúc dự kiến bao gồm thời gian phục vụ và thời gian đệm dọn vệ sinh khoang
     */
    public static LocalDateTime calculateEstimatedEndTime(LocalDateTime startTime, int totalDurationMinutes, int bufferMinutes) {
        if (startTime == null) return null;
        int safeBuffer = Math.max(0, bufferMinutes);
        int safeDuration = Math.max(0, totalDurationMinutes);
        return startTime.plusMinutes(safeDuration + safeBuffer);
    }
}
