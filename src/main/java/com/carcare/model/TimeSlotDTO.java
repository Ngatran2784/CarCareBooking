package com.carcare.model;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Data Transfer Object đại diện cho một khung giờ đặt hẹn (Time Slot)
 * Phục vụ cả module Đặt lịch (Khách hàng) và module Điều phối xưởng (Dispatcher)
 */
public class TimeSlotDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private boolean available;
    private String reason; // Lý do không khả dụng (nếu available == false)

    public TimeSlotDTO() {}

    public TimeSlotDTO(LocalDateTime startTime, LocalDateTime endTime, boolean available, String reason) {
        this.startTime = startTime;
        this.endTime = endTime;
        this.available = available;
        this.reason = reason;
    }

    public LocalDateTime getStartTime() { return startTime; }
    public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }

    public LocalDateTime getEndTime() { return endTime; }
    public void setEndTime(LocalDateTime endTime) { this.endTime = endTime; }

    public boolean isAvailable() { return available; }
    public void setAvailable(boolean available) { this.available = available; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
