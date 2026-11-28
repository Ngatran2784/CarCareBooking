package com.carcare.model.enums;

/**
 * Trạng thái vận hành của Khoang chăm sóc xe (Service Bay)
 */
public enum BayStatus {
    AVAILABLE("Sẵn sàng"),
    OCCUPIED("Đang phục vụ"),
    MAINTENANCE("Bảo trì / Sửa chữa");

    private final String displayName;

    BayStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
