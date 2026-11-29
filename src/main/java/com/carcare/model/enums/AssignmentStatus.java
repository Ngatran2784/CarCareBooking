package com.carcare.model.enums;

/**
 * Trạng thái phân công kỹ thuật viên và khoang
 */
public enum AssignmentStatus {
    ASSIGNED("Đã phân công"),
    IN_PROGRESS("Đang thực hiện"),
    COMPLETED("Đã hoàn thành"),
    REASSIGNED("Đã điều chuyển");

    private final String displayName;

    AssignmentStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
