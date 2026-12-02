package com.carcare.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class BookingHistory implements Serializable {
    private static final long serialVersionUID = 1L;

    private int historyId;
    private int bookingId;
    private String previousStatus;
    private String newStatus;
    private Integer changedBy;
    private String changedByName;
    private LocalDateTime changeTime;
    private String comment;

    public BookingHistory() {}

    public int getHistoryId() { return historyId; }
    public void setHistoryId(int historyId) { this.historyId = historyId; }

    public int getBookingId() { return bookingId; }
    public void setBookingId(int bookingId) { this.bookingId = bookingId; }

    public String getPreviousStatus() { return previousStatus; }
    public void setPreviousStatus(String previousStatus) { this.previousStatus = previousStatus; }

    public String getPreviousStatusLabel() {
        return previousStatus == null ? "Tạo lịch" : statusLabel(previousStatus);
    }

    public String getNewStatus() { return newStatus; }
    public void setNewStatus(String newStatus) { this.newStatus = newStatus; }

    public String getNewStatusLabel() { return statusLabel(newStatus); }

    public Integer getChangedBy() { return changedBy; }
    public void setChangedBy(Integer changedBy) { this.changedBy = changedBy; }

    public String getChangedByName() { return changedByName; }
    public void setChangedByName(String changedByName) { this.changedByName = changedByName; }

    public LocalDateTime getChangeTime() { return changeTime; }
    public void setChangeTime(LocalDateTime changeTime) { this.changeTime = changeTime; }

    public String getFormattedChangeTime() {
        return changeTime == null ? "" : changeTime.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
    }

    private String statusLabel(String status) {
        if (status == null) return "";
        return switch (status) {
            case "PENDING" -> "Chờ xác nhận";
            case "CONFIRMED" -> "Đã xác nhận";
            case "CHECKED_IN" -> "Đã tiếp nhận";
            case "IN_PROGRESS" -> "Đang thực hiện";
            case "COMPLETED" -> "Đã hoàn thành";
            case "CANCELLED" -> "Đã hủy";
            default -> status;
        };
    }

    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
}
