package com.carcare.util;

import com.carcare.model.enums.AdditionalServiceStatus;
import com.carcare.model.enums.BookingStatus;
import com.carcare.model.enums.InvoiceStatus;
import com.carcare.model.enums.JobCardStatus;
import com.carcare.model.enums.QualityCheckStatus;
import java.math.BigDecimal;

/**
 * BusinessRuleValidator: Lớp kiểm soát và thực thi các quy tắc nghiệp vụ dùng chung.
 * Đảm bảo tính nhất quán của chuỗi trạng thái 12 bước trong quy trình vận hành trung tâm.
 */
public final class BusinessRuleValidator {

    private BusinessRuleValidator() {}

    /**
     * Quy tắc 1: Không được bắt đầu thi công (Job Card) khi xe chưa qua bước Tiếp nhận (Check-in).
     */
    public static boolean canStartJob(BookingStatus bookingStatus, boolean isCheckInCompleted) {
        if (!isCheckInCompleted) return false;
        return bookingStatus == BookingStatus.CONFIRMED || bookingStatus == BookingStatus.CHECKED_IN;
    }

    /**
     * Quy tắc 2: Luồng kiểm định chất lượng (QC) không đạt -> có thể quay lại thi công khắc phục (Rework).
     */
    public static boolean canReworkJob(QualityCheckStatus qcStatus) {
        return qcStatus == QualityCheckStatus.FAILED || qcStatus == QualityCheckStatus.REWORK_REQUIRED;
    }

    /**
     * Quy tắc 3: Chỉ được phép lập Hóa đơn quyết toán khi Job Card ở trạng thái hợp lệ và đạt chuẩn chất lượng (QC PASSED).
     */
    public static boolean canGenerateInvoice(JobCardStatus jobStatus, QualityCheckStatus qcStatus) {
        if (qcStatus != QualityCheckStatus.PASSED) return false;
        return jobStatus == JobCardStatus.QC_PASSED || jobStatus == JobCardStatus.DONE;
    }

    /**
     * Quy tắc 4: Dịch vụ phát sinh chỉ được phép tính tiền vào hóa đơn khi Khách hàng đã phê duyệt (APPROVED) và KTV đã thực hiện.
     */
    public static boolean canBillAdditionalService(AdditionalServiceStatus status, boolean isExecuted) {
        return status == AdditionalServiceStatus.APPROVED && isExecuted;
    }

    /**
     * Quy tắc 5: Không cho phép thanh toán trùng hoặc thanh toán vượt quá số tiền còn lại phải trả.
     */
    public static boolean canRecordPayment(InvoiceStatus currentInvoiceStatus,
                                           BigDecimal totalAmount,
                                           BigDecimal alreadyPaidAmount,
                                           BigDecimal paymentAmount) {
        if (currentInvoiceStatus == InvoiceStatus.PAID || currentInvoiceStatus == InvoiceStatus.CANCELLED) {
            return false;
        }
        if (paymentAmount == null || paymentAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return false;
        }
        BigDecimal safeTotal = (totalAmount != null) ? totalAmount : BigDecimal.ZERO;
        BigDecimal safePaid = (alreadyPaidAmount != null) ? alreadyPaidAmount : BigDecimal.ZERO;
        BigDecimal remainingBalance = safeTotal.subtract(safePaid);

        // Số tiền thanh toán không được vượt quá số tiền còn nợ
        return paymentAmount.compareTo(remainingBalance) <= 0;
    }

    /**
     * Quy tắc 6: Chỉ hoàn tất lịch hẹn (COMPLETED) khi công việc đã đạt chuẩn QC và hóa đơn đã được thanh toán đầy đủ (PAID).
     */
    public static boolean canCompleteBooking(JobCardStatus jobStatus, InvoiceStatus invoiceStatus) {
        boolean isJobDone = (jobStatus == JobCardStatus.QC_PASSED || jobStatus == JobCardStatus.DONE);
        boolean isPaid = (invoiceStatus == InvoiceStatus.PAID);
        return isJobDone && isPaid;
    }

    /**
     * Quy tắc 7: Khách hàng chỉ được phép gửi đánh giá (Review) khi Lịch hẹn đã hoàn thành và Hóa đơn đã thanh toán.
     */
    public static boolean canSubmitReview(BookingStatus bookingStatus, InvoiceStatus invoiceStatus, boolean alreadyReviewed) {
        if (alreadyReviewed) return false;
        return bookingStatus == BookingStatus.COMPLETED && invoiceStatus == InvoiceStatus.PAID;
    }

    /**
     * Quy tắc 8: Cho phép hủy lịch hẹn trực tuyến khi lịch hẹn còn ở trạng thái Chờ tiếp nhận (PENDING) hoặc Đã xác nhận (CONFIRMED).
     */
    public static boolean canCancelBooking(BookingStatus bookingStatus) {
        return bookingStatus == BookingStatus.PENDING || bookingStatus == BookingStatus.CONFIRMED;
    }
}
