package com.carcare.model.enums;

/**
 * Trạng thái yêu cầu dịch vụ / phụ tùng phát sinh
 */
public enum AdditionalServiceStatus {
    PENDING("Chờ khách duyệt"),
    APPROVED("Khách đã đồng ý"),
    REJECTED("Khách từ chối");

    private final String displayName;

    AdditionalServiceStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
