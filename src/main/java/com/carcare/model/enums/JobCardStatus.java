package com.carcare.model.enums;

/**
 * Trạng thái của Thẻ công việc (Job Card) xưởng
 */
public enum JobCardStatus {
    CREATED("Khởi tạo"),
    INSPECTING("Đang kiểm định"),
    IN_SERVICE("Đang thi công"),
    QC_PENDING("Chờ nghiệm thu"),
    QC_PASSED("Đạt chất lượng"),
    DONE("Đã hoàn tất");

    private final String displayName;

    JobCardStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
