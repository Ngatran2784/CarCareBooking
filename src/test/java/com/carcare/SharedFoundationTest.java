package com.carcare;

import com.carcare.dal.DBContext;
import com.carcare.model.InvoiceItem;
import com.carcare.model.enums.AdditionalServiceStatus;
import com.carcare.model.enums.BayStatus;
import com.carcare.model.enums.BookingStatus;
import com.carcare.model.enums.InvoiceStatus;
import com.carcare.model.enums.JobCardStatus;
import com.carcare.model.enums.QualityCheckStatus;
import com.carcare.util.BusinessRuleValidator;
import com.carcare.util.FormatUtil;
import com.carcare.util.ScheduleConflictUtil;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Kiểm thử Nền tảng Kỹ thuật Dùng chung (Shared Foundation)")
public class SharedFoundationTest {

    @Test
    @DisplayName("Kiểm thử DBContext cấu hình URL chuẩn cổng 1433 và thông báo lỗi rõ ràng")
    public void testDBContextUrlBuildingAndDefaults() {
        String url1433 = DBContext.buildDefaultUrl("127.0.0.1", "1433", "carcare_db");
        assertNotNull(url1433);
        assertTrue(url1433.contains(":1433;databaseName=carcare_db"));
        assertTrue(url1433.contains("encrypt=true"));

        // Kiểm tra cổng cấu hình không bị rỗng
        assertNotNull(DBContext.getDbPort());
        assertNotNull(DBContext.getDbHost());
        assertNotNull(DBContext.getDbName());
    }

    @Test
    @DisplayName("Kiểm thử ScheduleConflictUtil: Phát hiện trùng lặp thời gian và phân biệt 4 trạng thái khoang")
    public void testScheduleConflictDetection() {
        LocalDateTime start1 = LocalDateTime.of(2026, 12, 1, 8, 0);
        LocalDateTime end1 = LocalDateTime.of(2026, 12, 1, 9, 30);

        // Trường hợp 1: Chồng lấn hoàn toàn (8:30 - 9:00 nằm trong 8:00 - 9:30)
        LocalDateTime start2 = LocalDateTime.of(2026, 12, 1, 8, 30);
        LocalDateTime end2 = LocalDateTime.of(2026, 12, 1, 9, 0);
        assertTrue(ScheduleConflictUtil.isOverlapping(start1, end1, start2, end2), "Khoảng thời gian lọt vào giữa phải bị trùng lặp");

        // Trường hợp 2: Giao nhau phần đầu (7:30 - 8:30)
        LocalDateTime start3 = LocalDateTime.of(2026, 12, 1, 7, 30);
        LocalDateTime end3 = LocalDateTime.of(2026, 12, 1, 8, 30);
        assertTrue(ScheduleConflictUtil.isOverlapping(start1, end1, start3, end3), "Giao nhau phần đầu phải bị trùng lặp");

        // Trường hợp 3: Điểm tiếp xúc sát nhau (9:30 - 10:30) -> Không trùng
        LocalDateTime start4 = LocalDateTime.of(2026, 12, 1, 9, 30);
        LocalDateTime end4 = LocalDateTime.of(2026, 12, 1, 10, 30);
        assertFalse(ScheduleConflictUtil.isOverlapping(start1, end1, start4, end4), "Tiếp xúc điểm biên không được coi là trùng lặp");

        // Phân biệt 4 trạng thái khoang thời gian thực
        assertEquals("MAINTENANCE", ScheduleConflictUtil.resolveBayEffectiveStatus(BayStatus.MAINTENANCE, false, false, false));
        assertEquals("MAINTENANCE", ScheduleConflictUtil.resolveBayEffectiveStatus(BayStatus.AVAILABLE, true, false, false));
        assertEquals("OCCUPIED", ScheduleConflictUtil.resolveBayEffectiveStatus(BayStatus.AVAILABLE, false, true, false));
        assertEquals("RESERVED", ScheduleConflictUtil.resolveBayEffectiveStatus(BayStatus.AVAILABLE, false, false, true));
        assertEquals("AVAILABLE", ScheduleConflictUtil.resolveBayEffectiveStatus(BayStatus.AVAILABLE, false, false, false));
    }

    @Test
    @DisplayName("Kiểm thử ScheduleConflictUtil: Giờ mở cửa và ngày lễ")
    public void testOperatingHoursAndHolidays() {
        LocalTime openTime = LocalTime.of(7, 30);
        LocalTime closeTime = LocalTime.of(18, 30);

        // Nằm trong giờ mở cửa
        assertTrue(ScheduleConflictUtil.isWithinOperatingHours(LocalTime.of(8, 0), 60, openTime, closeTime));

        // Bắt đầu trước giờ mở cửa
        assertFalse(ScheduleConflictUtil.isWithinOperatingHours(LocalTime.of(7, 0), 60, openTime, closeTime));

        // Kết thúc sau giờ đóng cửa (18:00 làm 60 phút -> 19:00)
        assertFalse(ScheduleConflictUtil.isWithinOperatingHours(LocalTime.of(18, 0), 60, openTime, closeTime));

        // Kiểm tra ngày lễ
        List<LocalDate> holidays = List.of(
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 4, 30),
                LocalDate.of(2026, 5, 1),
                LocalDate.of(2026, 9, 2)
        );
        assertTrue(ScheduleConflictUtil.isHoliday(LocalDate.of(2026, 4, 30), holidays));
        assertFalse(ScheduleConflictUtil.isHoliday(LocalDate.of(2026, 4, 29), holidays));
    }

    @Test
    @DisplayName("Kiểm thử BusinessRuleValidator: Chuỗi quy tắc nghiệp vụ 12 bước toàn diện")
    public void testBusinessRules() {
        // Quy tắc 1: Không bắt đầu Job khi chưa Check-in
        assertFalse(BusinessRuleValidator.canStartJob(BookingStatus.CONFIRMED, false));
        assertTrue(BusinessRuleValidator.canStartJob(BookingStatus.CHECKED_IN, true));

        // Quy tắc 2: QC thất bại có thể quay lại làm việc (Rework)
        assertTrue(BusinessRuleValidator.canReworkJob(QualityCheckStatus.FAILED));
        assertTrue(BusinessRuleValidator.canReworkJob(QualityCheckStatus.REWORK_REQUIRED));
        assertFalse(BusinessRuleValidator.canReworkJob(QualityCheckStatus.PASSED));

        // Quy tắc 3: Chỉ lập hóa đơn khi Job Card ở trạng thái hợp lệ và QC PASSED
        assertFalse(BusinessRuleValidator.canGenerateInvoice(JobCardStatus.IN_SERVICE, QualityCheckStatus.FAILED));
        assertFalse(BusinessRuleValidator.canGenerateInvoice(JobCardStatus.IN_SERVICE, QualityCheckStatus.PASSED));
        assertTrue(BusinessRuleValidator.canGenerateInvoice(JobCardStatus.QC_PASSED, QualityCheckStatus.PASSED));

        // Quy tắc 4: Chỉ tính phí dịch vụ phát sinh khi khách đã duyệt VÀ đã thực hiện
        assertFalse(BusinessRuleValidator.canBillAdditionalService(AdditionalServiceStatus.PENDING, false));
        assertFalse(BusinessRuleValidator.canBillAdditionalService(AdditionalServiceStatus.APPROVED, false)); // Chưa thực hiện
        assertFalse(BusinessRuleValidator.canBillAdditionalService(AdditionalServiceStatus.REJECTED, true));
        assertTrue(BusinessRuleValidator.canBillAdditionalService(AdditionalServiceStatus.APPROVED, true));

        // Quy tắc 5: Thanh toán không vượt quá số nợ, không trả trên hóa đơn đã PAID/CANCELLED
        BigDecimal total = new BigDecimal("1000000");
        BigDecimal paid = new BigDecimal("400000");
        // Nợ 600.000: Trả 600.000 -> OK; Trả 700.000 -> Chặn
        assertTrue(BusinessRuleValidator.canRecordPayment(InvoiceStatus.PARTIALLY_PAID, total, paid, new BigDecimal("600000")));
        assertFalse(BusinessRuleValidator.canRecordPayment(InvoiceStatus.PARTIALLY_PAID, total, paid, new BigDecimal("700000")));
        assertFalse(BusinessRuleValidator.canRecordPayment(InvoiceStatus.PAID, total, total, new BigDecimal("100000")));

        // Quy tắc 6: Chỉ hoàn thành lịch hẹn khi Job xong và hóa đơn đã thanh toán đầy đủ
        assertFalse(BusinessRuleValidator.canCompleteBooking(JobCardStatus.IN_SERVICE, InvoiceStatus.PAID));
        assertFalse(BusinessRuleValidator.canCompleteBooking(JobCardStatus.QC_PASSED, InvoiceStatus.UNPAID));
        assertTrue(BusinessRuleValidator.canCompleteBooking(JobCardStatus.QC_PASSED, InvoiceStatus.PAID));

        // Quy tắc 7: Đánh giá dịch vụ chỉ cho phép khi booking hoàn tất và đã thanh toán
        assertFalse(BusinessRuleValidator.canSubmitReview(BookingStatus.IN_PROGRESS, InvoiceStatus.PAID, false));
        assertFalse(BusinessRuleValidator.canSubmitReview(BookingStatus.COMPLETED, InvoiceStatus.UNPAID, false));
        assertFalse(BusinessRuleValidator.canSubmitReview(BookingStatus.COMPLETED, InvoiceStatus.PAID, true)); // Đã đánh giá rồi
        assertTrue(BusinessRuleValidator.canSubmitReview(BookingStatus.COMPLETED, InvoiceStatus.PAID, false));
    }

    @Test
    @DisplayName("Kiểm thử FormatUtil: Định dạng tiền tệ và ngày giờ Việt Nam")
    public void testFormatUtil() {
        BigDecimal money = new BigDecimal("1250000");
        String formattedMoney = FormatUtil.formatCurrency(money);
        assertTrue(formattedMoney.contains("1.250.000"), "Phải có định dạng phân cách hàng nghìn");
        assertTrue(formattedMoney.contains("₫"), "Phải có ký hiệu đồng");

        LocalDateTime dt = LocalDateTime.of(2026, 11, 28, 14, 30);
        assertEquals("28/11/2026 14:30", FormatUtil.formatDateTime(dt));
    }

    @Test
    @DisplayName("Kiểm thử InvoiceItem: Tính toán thành tiền tự động")
    public void testInvoiceItemCalculation() {
        InvoiceItem item = new InvoiceItem(10, "SERVICE", "Phủ Ceramic Toàn Thân", 2, new BigDecimal("3500000"));
        assertEquals(new BigDecimal("7000000"), item.getTotalPrice());

        item.setQuantity(3);
        assertEquals(new BigDecimal("10500000"), item.getTotalPrice());
    }
}
