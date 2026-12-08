package com.carcare;

import com.carcare.dal.DBContext;
import com.carcare.dal.InvoiceDAO;
import com.carcare.dal.PaymentDAO;
import com.carcare.dal.ReportDAO;
import com.carcare.dal.ReviewDAO;
import com.carcare.model.Invoice;
import com.carcare.model.InvoiceItem;
import com.carcare.model.Review;
import com.carcare.model.enums.AdditionalServiceStatus;
import com.carcare.model.enums.BookingStatus;
import com.carcare.model.enums.InvoiceStatus;
import com.carcare.model.enums.JobCardStatus;
import com.carcare.model.enums.QualityCheckStatus;
import com.carcare.service.InvoiceService;
import com.carcare.util.BusinessRuleValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Kiểm thử phân hệ Hóa đơn, Thanh toán, Bàn giao xe, Đánh giá & Báo cáo")
public class InvoicePaymentReviewReportTest {

    private InvoiceService invoiceService;

    @BeforeEach
    void setUp() {
        invoiceService = new InvoiceService();
    }

    @Test
    @DisplayName("1. Tính toán hóa đơn bằng BigDecimal: Tổng chi tiết = subtotal, áp dụng chiết khấu GOLD 10% và VAT 8%")
    void testCalculateInvoiceAmountsWithGoldDiscountAndVat() {
        List<InvoiceItem> items = List.of(
                new InvoiceItem(0, "SERVICE", "Đánh bóng sơn & Phủ Ceramic", 1, new BigDecimal("2500000")),
                new InvoiceItem(0, "ADDITIONAL_SERVICE", "Khử mùi ozon (Phát sinh)", 1, new BigDecimal("300000"))
        );

        Invoice invoice = invoiceService.calculateInvoiceAmounts(items, "GOLD", new BigDecimal("0.08"));

        // Subtotal = 2.500.000 + 300.000 = 2.800.000
        assertEquals(0, new BigDecimal("2800000.00").compareTo(invoice.getSubtotal()));
        // GOLD discount 10% = 280.000
        assertEquals(0, new BigDecimal("280000.00").compareTo(invoice.getDiscountAmount()));
        // Taxable = 2.520.000 -> VAT 8% = 201.600
        assertEquals(0, new BigDecimal("201600.00").compareTo(invoice.getTaxAmount()));
        // Total = 2.520.000 + 201.600 = 2.721.600
        assertEquals(0, new BigDecimal("2721600.00").compareTo(invoice.getTotalAmount()));
        assertEquals(InvoiceStatus.UNPAID.name(), invoice.getStatus());

        // Tổng thành tiền các dòng chi tiết phải khớp tuyệt đối với subtotal
        BigDecimal sumItems = invoice.getItems().stream()
                .map(InvoiceItem::getTotalPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, invoice.getSubtotal().compareTo(sumItems));
    }

    @Test
    @DisplayName("2. Tỷ lệ chiết khấu theo hạng thành viên STANDARD/SILVER/GOLD/PLATINUM")
    void testMembershipDiscountRates() {
        assertEquals(0, BigDecimal.ZERO.compareTo(invoiceService.getMembershipDiscountRate("STANDARD")));
        assertEquals(0, new BigDecimal("0.05").compareTo(invoiceService.getMembershipDiscountRate("SILVER")));
        assertEquals(0, new BigDecimal("0.10").compareTo(invoiceService.getMembershipDiscountRate("GOLD")));
        assertEquals(0, new BigDecimal("0.15").compareTo(invoiceService.getMembershipDiscountRate("PLATINUM")));
        assertEquals(0, BigDecimal.ZERO.compareTo(invoiceService.getMembershipDiscountRate(null)));
    }

    @Test
    @DisplayName("3. Chặn lập hóa đơn khi chưa đạt QC (QC FAILED / PENDING hoặc Job chưa QC_PASSED)")
    void testBlockInvoiceBeforeQcPassed() {
        assertFalse(BusinessRuleValidator.canGenerateInvoice(JobCardStatus.CREATED, QualityCheckStatus.PASSED));
        assertFalse(BusinessRuleValidator.canGenerateInvoice(JobCardStatus.IN_SERVICE, QualityCheckStatus.PASSED));
        assertFalse(BusinessRuleValidator.canGenerateInvoice(JobCardStatus.QC_PENDING, QualityCheckStatus.FAILED));
        assertFalse(BusinessRuleValidator.canGenerateInvoice(JobCardStatus.QC_PASSED, QualityCheckStatus.REWORK_REQUIRED));
        assertFalse(BusinessRuleValidator.canGenerateInvoice(JobCardStatus.QC_PASSED, null));

        assertTrue(BusinessRuleValidator.canGenerateInvoice(JobCardStatus.QC_PASSED, QualityCheckStatus.PASSED));
        assertTrue(BusinessRuleValidator.canGenerateInvoice(JobCardStatus.DONE, QualityCheckStatus.PASSED));
    }

    @Test
    @DisplayName("4. Chi phí phát sinh chỉ được tính khi khách hàng đã APPROVED và đã thực hiện")
    void testAdditionalServiceBillingRule() {
        assertFalse(BusinessRuleValidator.canBillAdditionalService(AdditionalServiceStatus.PENDING, true));
        assertFalse(BusinessRuleValidator.canBillAdditionalService(AdditionalServiceStatus.REJECTED, true));
        assertFalse(BusinessRuleValidator.canBillAdditionalService(AdditionalServiceStatus.APPROVED, false));
        assertTrue(BusinessRuleValidator.canBillAdditionalService(AdditionalServiceStatus.APPROVED, true));
    }

    @Test
    @DisplayName("5. Thanh toán: chặn số tiền <= 0, vượt số dư, hóa đơn PAID/CANCELLED và thiếu mã giao dịch chuyển khoản")
    void testPaymentValidationRules() {
        BigDecimal total = new BigDecimal("1500000.00");
        BigDecimal paid = new BigDecimal("500000.00");

        // Số tiền âm hoặc bằng 0 -> chặn
        assertFalse(BusinessRuleValidator.canRecordPayment(InvoiceStatus.PARTIALLY_PAID, total, paid, BigDecimal.ZERO));
        assertFalse(BusinessRuleValidator.canRecordPayment(InvoiceStatus.PARTIALLY_PAID, total, paid, new BigDecimal("-100000")));

        // Vượt số dư còn lại (1.000.000) -> chặn
        assertFalse(BusinessRuleValidator.canRecordPayment(InvoiceStatus.PARTIALLY_PAID, total, paid, new BigDecimal("1000000.01")));

        // Đúng số dư còn lại -> cho phép
        assertTrue(BusinessRuleValidator.canRecordPayment(InvoiceStatus.PARTIALLY_PAID, total, paid, new BigDecimal("1000000.00")));

        // Hóa đơn đã PAID hoặc CANCELLED -> chặn
        assertFalse(BusinessRuleValidator.canRecordPayment(InvoiceStatus.PAID, total, total, new BigDecimal("1000")));
        assertFalse(BusinessRuleValidator.canRecordPayment(InvoiceStatus.CANCELLED, total, BigDecimal.ZERO, new BigDecimal("1000")));

        // Chuyển khoản thiếu mã tham chiếu -> chặn ở InvoiceService
        InvoiceService.ServiceResult missingRef = invoiceService.recordPayment(1, "BANK_TRANSFER", new BigDecimal("100000"), "   ", 3);
        assertFalse(missingRef.isSuccess());
        assertTrue(missingRef.getMessage().contains("mã giao dịch"));

        // Phương thức không hợp lệ -> chặn
        InvoiceService.ServiceResult invalidMethod = invoiceService.recordPayment(1, "CRYPTO", new BigDecimal("100000"), "REF1", 3);
        assertFalse(invalidMethod.isSuccess());
    }

    @Test
    @DisplayName("6. Bàn giao xe: chặn khi hóa đơn chưa PAID hoặc Job chưa đạt QC_PASSED/DONE")
    void testVehicleHandoverRules() {
        assertFalse(BusinessRuleValidator.canCompleteBooking(JobCardStatus.QC_PASSED, InvoiceStatus.UNPAID));
        assertFalse(BusinessRuleValidator.canCompleteBooking(JobCardStatus.QC_PASSED, InvoiceStatus.PARTIALLY_PAID));
        assertFalse(BusinessRuleValidator.canCompleteBooking(JobCardStatus.IN_SERVICE, InvoiceStatus.PAID));
        assertTrue(BusinessRuleValidator.canCompleteBooking(JobCardStatus.QC_PASSED, InvoiceStatus.PAID));
        assertTrue(BusinessRuleValidator.canCompleteBooking(JobCardStatus.DONE, InvoiceStatus.PAID));
    }

    @Test
    @DisplayName("7. Đánh giá dịch vụ: chỉ cho phép khi COMPLETED + PAID và mỗi lịch chỉ đánh giá một lần")
    void testReviewEligibilityRules() {
        assertFalse(BusinessRuleValidator.canSubmitReview(BookingStatus.IN_PROGRESS, InvoiceStatus.PAID, false));
        assertFalse(BusinessRuleValidator.canSubmitReview(BookingStatus.COMPLETED, InvoiceStatus.PARTIALLY_PAID, false));
        assertFalse(BusinessRuleValidator.canSubmitReview(BookingStatus.COMPLETED, InvoiceStatus.PAID, true));
        assertTrue(BusinessRuleValidator.canSubmitReview(BookingStatus.COMPLETED, InvoiceStatus.PAID, false));
    }

    @Test
    @DisplayName("8. Tích hợp CSDL toàn trình: Chặn trước QC -> Lập HĐ dùng giá chốt & chỉ tính phát sinh APPROVED -> Thanh toán chống vượt/trùng -> Bàn giao -> Đánh giá 1 lần -> Báo cáo khớp số liệu thực")
    void testFullLifecycleIntegrationInDatabase() throws Exception {
        if (!DBContext.isDatabaseConnected()) {
            return;
        }

        InvoiceDAO invoiceDAO = new InvoiceDAO();
        PaymentDAO paymentDAO = new PaymentDAO();
        ReviewDAO reviewDAO = new ReviewDAO();
        ReportDAO reportDAO = new ReportDAO();

        int bookingId = 0;
        int assignmentId = 0;
        int jobId = 0;
        int invoiceId = 0;
        String uniqueCode = "BK-TEST-" + (System.currentTimeMillis() % 1000000);
        String uniqueRef = "REF-TEST-" + (System.currentTimeMillis() % 1000000);

        try (Connection conn = DBContext.getConnection()) {
            Map<String, Object> bookingCountsBefore = reportDAO.getCustomerStatistics(5);
            // Tạo booking mẫu cho customer_id=1 (GOLD, user_id=5), vehicle_id=1
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO bookings (booking_code, customer_id, vehicle_id, booking_time, status, notes) VALUES (?, 1, 1, CURRENT_TIMESTAMP, 'IN_PROGRESS', 'JUnit test')",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, uniqueCode);
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    assertTrue(rs.next());
                    bookingId = rs.getInt(1);
                }
            }

            Map<String, Object> bookingCountsAfter = reportDAO.getCustomerStatistics(5);
            assertEquals((int) bookingCountsBefore.get("myTotal") + 1, bookingCountsAfter.get("myTotal"));
            assertEquals((int) bookingCountsBefore.get("myInProgress") + 1, bookingCountsAfter.get("myInProgress"));
            assertEquals(bookingCountsBefore.get("myUpcoming"), bookingCountsAfter.get("myUpcoming"));
            assertEquals(bookingCountsBefore.get("myCompleted"), bookingCountsAfter.get("myCompleted"));

            // Chốt giá booking_services = 200.000 (khác với base_price 150.000 của service 1 để kiểm chứng dùng GIÁ ĐÃ CHỐT)
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO booking_services (booking_id, service_id, price) VALUES (?, 1, 200000.00)")) {
                ps.setInt(1, bookingId);
                ps.executeUpdate();
            }

            // Tạo assignment và job_card ở trạng thái IN_SERVICE (chưa QC)
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO assignments (booking_id, bay_id, technician_id, start_time, estimated_end_time, status) VALUES (?, 1, 1, CURRENT_TIMESTAMP, DATEADD(minute, 60, CURRENT_TIMESTAMP), 'IN_PROGRESS')",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, bookingId);
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    assertTrue(rs.next());
                    assignmentId = rs.getInt(1);
                }
            }

            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO job_cards (booking_id, assignment_id, status, start_time) VALUES (?, ?, 'IN_SERVICE', CURRENT_TIMESTAMP)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, bookingId);
                ps.setInt(2, assignmentId);
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    assertTrue(rs.next());
                    jobId = rs.getInt(1);
                }
            }

            // Thêm 3 phát sinh: 1 APPROVED (300.000), 1 PENDING (500.000), 1 REJECTED (700.000)
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO additional_service_requests (job_id, service_id, reason, estimated_cost, customer_approved) VALUES " +
                    "(?, 4, 'Khử mùi', 300000.00, 'APPROVED'), " +
                    "(?, 3, 'Chờ duyệt', 500000.00, 'PENDING'), " +
                    "(?, 5, 'Từ chối', 700000.00, 'REJECTED')")) {
                ps.setInt(1, jobId);
                ps.setInt(2, jobId);
                ps.setInt(3, jobId);
                ps.executeUpdate();
            }

            // A. Phải CHẶN lập hóa đơn khi chưa đạt QC
            InvoiceService.ServiceResult beforeQc = invoiceService.createInvoiceForBooking(bookingId, new BigDecimal("0.08"), 3);
            assertFalse(beforeQc.isSuccess(), "Phải chặn lập hóa đơn khi chưa đạt QC");

            // Cập nhật Job Card -> QC_PASSED và thêm QualityCheck -> PASSED
            try (PreparedStatement ps = conn.prepareStatement("UPDATE job_cards SET status = 'QC_PASSED' WHERE job_id = ?")) {
                ps.setInt(1, jobId);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO quality_checks (job_id, checker_id, status, notes) VALUES (?, 1, 'PASSED', 'OK')")) {
                ps.setInt(1, jobId);
                ps.executeUpdate();
            }

            assertFalse(invoiceService.createInvoiceForBooking(bookingId, new BigDecimal("0.08"), 3).isSuccess(), "Pending extras must block billing even with stale PASSED flags");
            com.carcare.dal.JobDAO.execute(conn, "UPDATE additional_service_requests SET customer_approved='REJECTED' WHERE job_id=? AND customer_approved='PENDING'", jobId);

            com.carcare.dal.JobDAO.execute(conn, "INSERT INTO job_card_services(job_id,service_id,final_price,status) VALUES (?,1,200000,'COMPLETED')",jobId);
            com.carcare.dal.JobDAO.execute(conn, "INSERT INTO job_card_services(job_id,service_id,additional_request_id,final_price,status) SELECT job_id,service_id,request_id,estimated_cost,'COMPLETED' FROM additional_service_requests WHERE job_id=? AND customer_approved='APPROVED'",jobId);
            // B. Lập hóa đơn thành công sau QC
            InvoiceService.ServiceResult created = invoiceService.createInvoiceForBooking(bookingId, new BigDecimal("0.08"), 3);
            assertTrue(created.isSuccess(), "Lập hóa đơn sau QC phải thành công: " + created.getMessage());
            Invoice inv = created.getInvoice();
            assertNotNull(inv);
            invoiceId = inv.getInvoiceId();

            // Kiểm tra chỉ có 2 hạng mục: dịch vụ chính giá chốt 200.000 + phát sinh APPROVED 300.000 = subtotal 500.000
            assertEquals(2, inv.getItems().size(), "Chỉ được tính dịch vụ chính + phát sinh APPROVED");
            assertEquals(0, new BigDecimal("500000.00").compareTo(inv.getSubtotal()));
            // GOLD discount 10% = 50.000 -> taxable 450.000 -> VAT 8% = 36.000 -> total = 486.000
            assertEquals(0, new BigDecimal("486000.00").compareTo(inv.getTotalAmount()));

            // C. Chặn lập trùng hóa đơn cho cùng booking
            InvoiceService.ServiceResult duplicateInv = invoiceService.createInvoiceForBooking(bookingId, new BigDecimal("0.08"), 3);
            assertFalse(duplicateInv.isSuccess(), "Không được phép lập trùng hóa đơn");

            // D. Chặn bàn giao xe khi hóa đơn chưa thanh toán
            InvoiceService.ServiceResult earlyHandover = invoiceService.confirmVehicleHandover(invoiceId, 3, "Thử bàn giao sớm");
            assertFalse(earlyHandover.isSuccess(), "Phải chặn bàn giao khi chưa thanh toán đủ");

            // E. Thanh toán 1 phần (200.000 tiền mặt) -> PARTIALLY_PAID
            InvoiceService.ServiceResult pay1 = invoiceService.recordPayment(invoiceId, "CASH", new BigDecimal("200000.00"), null, 3);
            assertTrue(pay1.isSuccess(), pay1.getMessage());
            assertEquals("PARTIALLY_PAID", pay1.getInvoice().getStatus());
            assertEquals(0, new BigDecimal("286000.00").compareTo(pay1.getInvoice().getRemainingBalance()));

            // F. Chặn thanh toán vượt số dư (300.000 > 286.000)
            InvoiceService.ServiceResult overPay = invoiceService.recordPayment(invoiceId, "CASH", new BigDecimal("300000.00"), null, 3);
            assertFalse(overPay.isSuccess(), "Phải chặn thanh toán vượt số dư");

            // G. Thanh toán phần còn lại (286.000 chuyển khoản) -> PAID
            InvoiceService.ServiceResult pay2 = invoiceService.recordPayment(invoiceId, "BANK_TRANSFER", new BigDecimal("286000.00"), uniqueRef, 3);
            assertTrue(pay2.isSuccess(), pay2.getMessage());
            assertEquals("PAID", pay2.getInvoice().getStatus());
            assertEquals(0, BigDecimal.ZERO.compareTo(pay2.getInvoice().getRemainingBalance()));

            // H. Chặn thanh toán trùng khi đã PAID
            InvoiceService.ServiceResult dupPay = invoiceService.recordPayment(invoiceId, "BANK_TRANSFER", new BigDecimal("10000.00"), uniqueRef, 3);
            assertFalse(dupPay.isSuccess(), "Phải chặn thanh toán khi hóa đơn đã PAID / trùng mã giao dịch");

            // I. Xác nhận bàn giao xe -> booking COMPLETED, job DONE
            InvoiceService.ServiceResult handover = invoiceService.confirmVehicleHandover(invoiceId, 3, "Bàn giao đủ điều kiện");
            assertTrue(handover.isSuccess(), handover.getMessage());
            Invoice afterHandover = invoiceDAO.findById(invoiceId);
            assertEquals("COMPLETED", afterHandover.getBookingStatus());
            assertEquals("DONE", afterHandover.getJobStatus());

            // J. Khách hàng gửi đánh giá 5 sao -> thành công lần 1, chặn lần 2
            Review rev = new Review();
            rev.setBookingId(bookingId);
            rev.setCustomerId(1);
            rev.setRating(5);
            rev.setComment("Dịch vụ rất chuyên nghiệp!");
            assertTrue(reviewDAO.insert(rev));
            assertTrue(reviewDAO.existsByBookingId(bookingId));
            assertFalse(reviewDAO.insert(rev), "Mỗi lịch hẹn chỉ được đánh giá một lần");

            // K. Báo cáo doanh thu trong ngày hôm nay phải >= 486.000 và khớp dữ liệu thực
            LocalDate today = LocalDate.now();
            Map<String, Object> overview = reportDAO.getRevenueOverview(today, today);
            BigDecimal actualRevenue = (BigDecimal) overview.get("actualRevenue");
            assertTrue(actualRevenue.compareTo(new BigDecimal("486000.00")) >= 0, "Doanh thu báo cáo phải phản ánh dữ liệu thực");
            assertFalse(paymentDAO.findByInvoiceId(invoiceId).isEmpty());
        } finally {
            // Dọn sạch dữ liệu test để không ảnh hưởng CSDL
            try (Connection conn = DBContext.getConnection()) {
                if (bookingId > 0) {
                    try (PreparedStatement ps = conn.prepareStatement("DELETE FROM reviews WHERE booking_id = ?")) {
                        ps.setInt(1, bookingId);
                        ps.executeUpdate();
                    }
                    if (invoiceId > 0) {
                        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM payments WHERE invoice_id = ?")) {
                            ps.setInt(1, invoiceId);
                            ps.executeUpdate();
                        }
                        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM invoices WHERE invoice_id = ?")) {
                            ps.setInt(1, invoiceId);
                            ps.executeUpdate();
                        }
                    }
                    if (jobId > 0) {
                        com.carcare.dal.JobDAO.execute(conn,"DELETE FROM job_card_services WHERE job_id=?",jobId);
                        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM quality_checks WHERE job_id = ?")) {
                            ps.setInt(1, jobId);
                            ps.executeUpdate();
                        }
                        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM additional_service_requests WHERE job_id = ?")) {
                            ps.setInt(1, jobId);
                            ps.executeUpdate();
                        }
                        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM job_cards WHERE job_id = ?")) {
                            ps.setInt(1, jobId);
                            ps.executeUpdate();
                        }
                    }
                    if (assignmentId > 0) {
                        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM assignments WHERE assignment_id = ?")) {
                            ps.setInt(1, assignmentId);
                            ps.executeUpdate();
                        }
                    }
                    try (PreparedStatement ps = conn.prepareStatement("DELETE FROM bookings WHERE booking_id = ?")) {
                        ps.setInt(1, bookingId);
                        ps.executeUpdate();
                    }
                }
            } catch (Exception ignored) {}
        }
    }
}
