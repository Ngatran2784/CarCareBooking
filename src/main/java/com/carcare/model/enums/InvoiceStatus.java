package com.carcare.model.enums;

/**
 * Trạng thái thanh toán của Hóa đơn dịch vụ
 */
public enum InvoiceStatus {
    UNPAID("Chưa thanh toán"),
    PARTIALLY_PAID("Thanh toán một phần"),
    PAID("Đã thanh toán"),
    CANCELLED("Đã hủy");

    private final String displayName;

    InvoiceStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
