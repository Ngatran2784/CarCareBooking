package com.carcare.model.enums;

/**
 * Kết quả kiểm định chất lượng xuất xưởng (QC)
 */
public enum QualityCheckStatus {
    PASSED("Đạt tiêu chuẩn"),
    FAILED("Không đạt"),
    REWORK_REQUIRED("Yêu cầu xử lý lại");

    private final String displayName;

    QualityCheckStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
