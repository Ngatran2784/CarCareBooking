package com.carcare.service;

import com.carcare.dal.DBContext;
import com.carcare.dal.InvoiceDAO;
import com.carcare.dal.PaymentDAO;
import com.carcare.model.Invoice;
import com.carcare.model.InvoiceItem;
import com.carcare.model.enums.AdditionalServiceStatus;
import com.carcare.model.enums.InvoiceStatus;
import com.carcare.model.enums.JobCardStatus;
import com.carcare.model.enums.PaymentMethod;
import com.carcare.model.enums.QualityCheckStatus;
import com.carcare.util.BusinessRuleValidator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Service: InvoiceService
 * Xử lý nghiệp vụ lập hóa đơn sau QC, tính chiết khấu thành viên & thuế VAT bằng BigDecimal,
 * ghi nhận thanh toán an toàn đồng thời và xác nhận bàn giao xe.
 */
public class InvoiceService {

    public static final BigDecimal DEFAULT_VAT_RATE = new BigDecimal("0.08"); // VAT 8% mặc định

    private final InvoiceDAO invoiceDAO;
    private final PaymentDAO paymentDAO;

    public InvoiceService() {
        this.invoiceDAO = new InvoiceDAO();
        this.paymentDAO = new PaymentDAO();
    }

    public InvoiceService(InvoiceDAO invoiceDAO, PaymentDAO paymentDAO) {
        this.invoiceDAO = invoiceDAO;
        this.paymentDAO = paymentDAO;
    }

    /**
     * Kết quả thực thi nghiệp vụ (thành công hoặc thông báo lỗi cụ thể).
     */
    public static class ServiceResult {
        private final boolean success;
        private final String message;
        private final Invoice invoice;

        public ServiceResult(boolean success, String message, Invoice invoice) {
            this.success = success;
            this.message = message;
            this.invoice = invoice;
        }

        public static ServiceResult ok(String message, Invoice invoice) {
            return new ServiceResult(true, message, invoice);
        }

        public static ServiceResult fail(String message) {
            return new ServiceResult(false, message, null);
        }

        public boolean isSuccess() { return success; }
        public String getMessage() { return message; }
        public Invoice getInvoice() { return invoice; }
    }

    /**
     * Tỷ lệ chiết khấu theo hạng thành viên khách hàng.
     */
    public BigDecimal getMembershipDiscountRate(String membershipLevel) {
        if (membershipLevel == null) return BigDecimal.ZERO;
        switch (membershipLevel.trim().toUpperCase()) {
            case "SILVER":
                return new BigDecimal("0.05");
            case "GOLD":
                return new BigDecimal("0.10");
            case "PLATINUM":
                return new BigDecimal("0.15");
            default:
                return BigDecimal.ZERO;
        }
    }

    /**
     * Tính toán đầy đủ subtotal, discount, tax và totalAmount từ danh sách InvoiceItem bằng BigDecimal.
     */
    public Invoice calculateInvoiceAmounts(List<InvoiceItem> items, String membershipLevel, BigDecimal vatRate) {
        BigDecimal subtotal = BigDecimal.ZERO;
        if (items != null) {
            for (InvoiceItem item : items) {
                if (item != null && item.getTotalPrice() != null) {
                    subtotal = subtotal.add(item.getTotalPrice());
                }
            }
        }
        subtotal = subtotal.setScale(2, RoundingMode.HALF_UP);

        BigDecimal discountRate = getMembershipDiscountRate(membershipLevel);
        BigDecimal discountAmount = subtotal.multiply(discountRate).setScale(2, RoundingMode.HALF_UP);
        if (discountAmount.compareTo(subtotal) > 0) {
            discountAmount = subtotal;
        }

        BigDecimal taxableBase = subtotal.subtract(discountAmount);
        BigDecimal safeVatRate = (vatRate != null && vatRate.compareTo(BigDecimal.ZERO) >= 0) ? vatRate : DEFAULT_VAT_RATE;
        BigDecimal taxAmount = taxableBase.multiply(safeVatRate).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalAmount = taxableBase.add(taxAmount).setScale(2, RoundingMode.HALF_UP);

        Invoice invoice = new Invoice();
        invoice.setSubtotal(subtotal);
        invoice.setDiscountAmount(discountAmount);
        invoice.setTaxAmount(taxAmount);
        invoice.setTotalAmount(totalAmount);
        invoice.setStatus(InvoiceStatus.UNPAID.name());
        invoice.setItems(items != null ? items : new ArrayList<>());
        return invoice;
    }

    /**
     * Lập hóa đơn quyết toán cho một lịch hẹn sau khi đã đạt QC (QC_PASSED/DONE + QualityCheck PASSED).
     * Toàn bộ thao tác chạy trong Transaction có khóa dòng booking để chống lập hóa đơn trùng.
     */
    public ServiceResult createInvoiceForBooking(int bookingId, BigDecimal vatRate, int actorUserId) {
        if (bookingId <= 0) {
            return ServiceResult.fail("Mã lịch hẹn không hợp lệ.");
        }

        try (Connection conn = DBContext.beginTransaction()) {
            try {
                if (!com.carcare.dal.ActorDAO.frontDesk(conn, actorUserId)) {
                    DBContext.rollback(conn); return ServiceResult.fail("Bạn không có quyền lập hóa đơn.");
                }
                // 1. Khóa dòng booking và lấy bối cảnh QC + JobCard + hóa đơn hiện có
                Map<String, Object> ctx = invoiceDAO.getBookingContextForUpdate(conn, bookingId);
                if (ctx == null) {
                    DBContext.rollback(conn);
                    return ServiceResult.fail("Không tìm thấy lịch hẹn mã #" + bookingId + ".");
                }

                int existingInvoiceId = (int) ctx.get("existingInvoiceId");
                if (existingInvoiceId > 0) {
                    DBContext.rollback(conn);
                    return ServiceResult.fail("Lịch hẹn này đã được lập hóa đơn (#INV-" + String.format("%05d", existingInvoiceId) + "). Không cho phép lập trùng.");
                }

                String bookingStatusStr = (String) ctx.get("bookingStatus");
                if ("CANCELLED".equalsIgnoreCase(bookingStatusStr)) {
                    DBContext.rollback(conn);
                    return ServiceResult.fail("Không thể lập hóa đơn cho lịch hẹn đã hủy.");
                }

                int jobId = (int) ctx.get("jobId");
                JobCardStatus jobStatus = parseJobCardStatus((String) ctx.get("jobStatus"));
                QualityCheckStatus qcStatus = parseQualityCheckStatus((String) ctx.get("qcStatus"));

                // 2. Kiểm tra quy tắc bắt buộc: Job Card và QC phải đạt chuẩn
                if (!BusinessRuleValidator.canGenerateInvoice(jobStatus, qcStatus)) {
                    DBContext.rollback(conn);
                    return ServiceResult.fail("Chưa thể lập hóa đơn: Xe chưa hoàn tất kiểm định chất lượng (QC PASSED).");
                }

                // 3. Tổng hợp các dịch vụ chính theo GIÁ ĐÃ CHỐT (booking_services.price)
                com.carcare.dal.JobDAO jobs = new com.carcare.dal.JobDAO();
                if (!jobs.hasItems(conn, jobId) || jobs.hasUnfinishedItems(conn, jobId) || jobs.hasPendingRequests(conn, jobId)
                        || !"IN_PROGRESS".equals(bookingStatusStr)) {
                    DBContext.rollback(conn); return ServiceResult.fail("Còn hạng mục hoặc phát sinh chưa hoàn tất.");
                }
                List<InvoiceItem> items = new ArrayList<>();
                items.addAll(invoiceDAO.findLockedBookingServices(conn, bookingId));

                // 4. Chỉ tổng hợp dịch vụ phát sinh đã được khách duyệt (APPROVED) và hoàn thành (job đã QC_PASSED/DONE)
                boolean additionalExecuted = (jobStatus == JobCardStatus.QC_PASSED || jobStatus == JobCardStatus.DONE);
                if (BusinessRuleValidator.canBillAdditionalService(AdditionalServiceStatus.APPROVED, additionalExecuted)) {
                    items.addAll(invoiceDAO.findApprovedAdditionalServices(conn, jobId));
                }

                if (items.isEmpty()) {
                    DBContext.rollback(conn);
                    return ServiceResult.fail("Không có hạng mục dịch vụ nào được thực hiện để lập hóa đơn.");
                }

                // 5. Tính toán số tiền chuẩn xác bằng BigDecimal
                String membershipLevel = (String) ctx.get("membershipLevel");
                Invoice invoice = calculateInvoiceAmounts(items, membershipLevel, vatRate);
                invoice.setBookingId(bookingId);

                // 6. Lưu hóa đơn và chi tiết hạng mục trong Transaction
                int invoiceId = invoiceDAO.insertWithItems(conn, invoice, items);
                if (invoiceId <= 0) {
                    DBContext.rollback(conn);
                    return ServiceResult.fail("Không thể lưu hóa đơn vào cơ sở dữ liệu.");
                }

                com.carcare.dal.ActorDAO.audit(conn, actorUserId, "INVOICE_CREATE", "INVOICE", invoiceId, Map.of("bookingId", bookingId));
                DBContext.commit(conn);
                Invoice created = invoiceDAO.findById(invoiceId);
                return ServiceResult.ok("Đã lập hóa đơn " + created.getInvoiceCode() + " thành công.", created);
            } catch (SQLException e) {
                DBContext.rollback(conn);
                throw e;
            }
        } catch (SQLException e) {
            System.err.println("[InvoiceService] Loi createInvoiceForBooking: " + e.getMessage());
            return ServiceResult.fail("Không thể lập hóa đơn do lỗi hệ thống. Vui lòng thử lại sau.");
        }
    }

    /**
     * Ghi nhận thanh toán cho hóa đơn (chống vượt số dư, chống ghi nhận trùng và an toàn đồng thời).
     */
    public ServiceResult recordPayment(int invoiceId, String paymentMethodStr, BigDecimal amount, String transactionRef, int actorUserId) {
        if (invoiceId <= 0) {
            return ServiceResult.fail("Mã hóa đơn không hợp lệ.");
        }
        PaymentMethod method;
        try {
            method = PaymentMethod.valueOf(paymentMethodStr != null ? paymentMethodStr.trim().toUpperCase() : "");
        } catch (IllegalArgumentException e) {
            return ServiceResult.fail("Phương thức thanh toán không hợp lệ.");
        }

        if (amount == null || amount.setScale(2, RoundingMode.HALF_UP).compareTo(BigDecimal.ZERO) <= 0) {
            return ServiceResult.fail("Số tiền thanh toán phải lớn hơn 0.");
        }

        // Chuyển khoản / Thẻ / Ví điện tử nên có mã tham chiếu để đối soát
        if ((method == PaymentMethod.BANK_TRANSFER || method == PaymentMethod.CREDIT_CARD || method == PaymentMethod.E_WALLET)
                && (transactionRef == null || transactionRef.isBlank())) {
            return ServiceResult.fail("Vui lòng nhập mã giao dịch / mã tham chiếu cho hình thức " + getPaymentMethodLabel(method) + ".");
        }

        String error = paymentDAO.recordPaymentTransaction(invoiceId, method, amount.setScale(2, RoundingMode.HALF_UP), transactionRef, actorUserId);
        if (error != null) {
            return ServiceResult.fail(error);
        }

        Invoice updated = invoiceDAO.findById(invoiceId);
        return ServiceResult.ok("Đã ghi nhận thanh toán thành công.", updated);
    }

    /**
     * Xác nhận bàn giao xe và hoàn tất lịch hẹn (COMPLETED) khi đủ điều kiện.
     */
    public ServiceResult confirmVehicleHandover(int invoiceId, int actorUserId, String handoverNote) {
        if (invoiceId <= 0) {
            return ServiceResult.fail("Mã hóa đơn không hợp lệ.");
        }
        String error = invoiceDAO.completeHandoverTransaction(invoiceId, actorUserId, handoverNote);
        if (error != null) {
            return ServiceResult.fail(error);
        }
        Invoice updated = invoiceDAO.findById(invoiceId);
        return ServiceResult.ok("Đã xác nhận bàn giao xe và hoàn tất lịch hẹn thành công.", updated);
    }

    public static String getPaymentMethodLabel(PaymentMethod method) {
        if (method == null) return "";
        switch (method) {
            case CASH: return "Tiền mặt";
            case BANK_TRANSFER: return "Chuyển khoản";
            case CREDIT_CARD: return "Thẻ ngân hàng";
            case E_WALLET: return "Ví điện tử";
            default: return method.name();
        }
    }

    private JobCardStatus parseJobCardStatus(String s) {
        if (s == null) return null;
        try {
            return JobCardStatus.valueOf(s.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private QualityCheckStatus parseQualityCheckStatus(String s) {
        if (s == null) return null;
        try {
            return QualityCheckStatus.valueOf(s.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
