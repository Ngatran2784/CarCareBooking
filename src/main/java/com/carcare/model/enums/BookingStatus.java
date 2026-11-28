package com.carcare.model.enums;

/**
 * Trạng thái vòng đời của Lịch hẹn chăm sóc xe (Booking)
 */
public enum BookingStatus {
    PENDING("Chờ tiếp nhận"),
    CONFIRMED("Đã xác nhận"),
    CHECKED_IN("Đã tiếp nhận xe"),
    IN_PROGRESS("Đang thực hiện"),
    COMPLETED("Hoàn thành"),
    CANCELLED("Đã hủy");

    private final String displayName;

    BookingStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static boolean isValid(String status) {
        if (status == null) return false;
        for (BookingStatus s : values()) {
            if (s.name().equalsIgnoreCase(status)) return true;
        }
        return false;
    }
}
