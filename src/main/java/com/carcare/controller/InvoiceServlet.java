package com.carcare.controller;

import com.carcare.dal.InvoiceDAO;
import com.carcare.dal.NotificationDAO;
import com.carcare.model.Invoice;
import com.carcare.model.User;
import com.carcare.model.enums.BookingStatus;
import com.carcare.model.enums.InvoiceStatus;
import com.carcare.model.enums.JobCardStatus;
import com.carcare.service.AuditLogService;
import com.carcare.service.InvoiceService;
import com.carcare.util.BusinessRuleValidator;
import com.carcare.util.CsrfUtil;
import com.carcare.util.SecurityUtil;
import com.carcare.util.ValidationUtil;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Controller: InvoiceServlet
 * Quản lý lập hóa đơn, xem chi tiết, in phiếu thanh toán và xác nhận bàn giao xe.
 * Mapping: /invoices
 */
@WebServlet(name = "InvoiceServlet", urlPatterns = {"/invoices"})
public class InvoiceServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    private InvoiceDAO invoiceDAO;
    private InvoiceService invoiceService;
    private AuditLogService auditLogService;
    private NotificationDAO notificationDAO;

    @Override
    public void init() throws ServletException {
        this.invoiceDAO = new InvoiceDAO();
        this.invoiceService = new InvoiceService();
        this.auditLogService = new AuditLogService();
        this.notificationDAO = new NotificationDAO();
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User currentUser = SecurityUtil.getCurrentUser(request);
        if (currentUser == null) {
            response.sendRedirect(request.getContextPath() + "/auth?action=login");
            return;
        }

        String action = request.getParameter("action");
        if (action == null || action.isBlank()) {
            action = "list";
        }

        switch (action.toLowerCase()) {
            case "detail":
            case "view":
                handleDetail(request, response, currentUser, false);
                break;
            case "print":
                handleDetail(request, response, currentUser, true);
                break;
            case "list":
            default:
                handleList(request, response, currentUser);
                break;
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User currentUser = SecurityUtil.getCurrentUser(request);
        if (currentUser == null) {
            response.sendRedirect(request.getContextPath() + "/auth?action=login");
            return;
        }

        // Chỉ lễ tân, quản lý và quản trị viên được thực hiện hành động thay đổi hóa đơn / bàn giao xe
        if (!SecurityUtil.isFrontDesk(currentUser)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            request.getRequestDispatcher("/WEB-INF/views/error/403.jsp").forward(request, response);
            return;
        }

        if (!CsrfUtil.validateToken(request)) {
            SecurityUtil.setFlash(request, "errorMessage", "Phiên làm việc không hợp lệ hoặc mã bảo mật CSRF đã hết hạn. Vui lòng thử lại.");
            response.sendRedirect(request.getContextPath() + "/invoices");
            return;
        }

        String action = request.getParameter("action");
        if ("create".equalsIgnoreCase(action) || "generate".equalsIgnoreCase(action)) {
            handleCreateInvoice(request, response);
        } else if ("handover".equalsIgnoreCase(action)) {
            handleVehicleHandover(request, response, currentUser);
        } else {
            response.sendRedirect(request.getContextPath() + "/invoices");
        }
    }

    private void handleList(HttpServletRequest request, HttpServletResponse response, User currentUser)
            throws ServletException, IOException {
        SecurityUtil.consumeFlash(request, "successMessage", "errorMessage");

        String keyword = request.getParameter("keyword");
        String status = request.getParameter("status");
        boolean frontDesk = SecurityUtil.isFrontDesk(currentUser);

        List<Invoice> invoices;
        if (frontDesk) {
            invoices = invoiceDAO.findAll(keyword, status);
            List<Map<String, Object>> eligibleBookings = invoiceDAO.findEligibleBookingsForInvoicing();
            request.setAttribute("eligibleBookings", eligibleBookings);
        } else {
            // Khách hàng chỉ được xem hóa đơn của chính mình
            invoices = invoiceDAO.findByCustomerUserId(currentUser.getUserId(), status);
        }

        BigDecimal totalBilled = BigDecimal.ZERO;
        BigDecimal totalCollected = BigDecimal.ZERO;
        int unpaidCount = 0;
        int paidCount = 0;
        for (Invoice inv : invoices) {
            if (!"CANCELLED".equalsIgnoreCase(inv.getStatus())) {
                totalBilled = totalBilled.add(inv.getTotalAmount());
                totalCollected = totalCollected.add(inv.getPaidAmount());
            }
            if ("PAID".equalsIgnoreCase(inv.getStatus())) {
                paidCount++;
            } else if ("UNPAID".equalsIgnoreCase(inv.getStatus()) || "PARTIALLY_PAID".equalsIgnoreCase(inv.getStatus())) {
                unpaidCount++;
            }
        }

        request.setAttribute("invoices", invoices);
        request.setAttribute("keyword", keyword != null ? keyword : "");
        request.setAttribute("selectedStatus", status != null ? status : "ALL");
        request.setAttribute("totalBilled", totalBilled);
        request.setAttribute("totalCollected", totalCollected);
        request.setAttribute("unpaidCount", unpaidCount);
        request.setAttribute("paidCount", paidCount);
        request.setAttribute("canManageInvoices", frontDesk);

        request.getRequestDispatcher("/WEB-INF/views/invoice/list.jsp").forward(request, response);
    }

    private void handleDetail(HttpServletRequest request, HttpServletResponse response, User currentUser, boolean printMode)
            throws ServletException, IOException {
        SecurityUtil.consumeFlash(request, "successMessage", "errorMessage");

        int invoiceId = ValidationUtil.parseInt(request.getParameter("id"), 0);
        int bookingId = ValidationUtil.parseInt(request.getParameter("bookingId"), 0);

        Invoice invoice = null;
        if (invoiceId > 0) {
            invoice = invoiceDAO.findById(invoiceId);
        } else if (bookingId > 0) {
            invoice = invoiceDAO.findByBookingId(bookingId);
        }

        if (invoice == null) {
            SecurityUtil.setFlash(request, "errorMessage", "Không tìm thấy hóa đơn yêu cầu.");
            response.sendRedirect(request.getContextPath() + "/invoices");
            return;
        }

        boolean frontDesk = SecurityUtil.isFrontDesk(currentUser);
        // Khách hàng chỉ được xem/in hóa đơn thuộc về tài khoản của chính mình
        if (!frontDesk && invoice.getCustomerUserId() != currentUser.getUserId()) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            request.getRequestDispatcher("/WEB-INF/views/error/403.jsp").forward(request, response);
            return;
        }

        InvoiceStatus invStatus = parseInvoiceStatus(invoice.getStatus());
        JobCardStatus jobStatus = parseJobCardStatus(invoice.getJobStatus());
        BookingStatus bkStatus = parseBookingStatus(invoice.getBookingStatus());

        request.setAttribute("paymentRequestId", java.util.UUID.randomUUID().toString());
        boolean canRecordPayment = frontDesk
                && bkStatus == BookingStatus.IN_PROGRESS && jobStatus == JobCardStatus.QC_PASSED
                && "PASSED".equals(invoice.getQcStatus())
                && invStatus != InvoiceStatus.PAID
                && invStatus != InvoiceStatus.CANCELLED
                && invoice.getRemainingBalance().compareTo(BigDecimal.ZERO) > 0;

        boolean canHandover = frontDesk
                && bkStatus == BookingStatus.IN_PROGRESS
                && BusinessRuleValidator.canCompleteBooking(jobStatus, invStatus)
                && "PASSED".equals(invoice.getQcStatus())
                && invoice.getPaidAmount().compareTo(invoice.getTotalAmount()) == 0;

        boolean canCustomerReview = !frontDesk
                && invoice.getCustomerUserId() == currentUser.getUserId()
                && BusinessRuleValidator.canSubmitReview(bkStatus, invStatus, invoice.isHasReview());

        request.setAttribute("invoice", invoice);
        request.setAttribute("canManageInvoices", frontDesk);
        request.setAttribute("canRecordPayment", canRecordPayment);
        request.setAttribute("canHandover", canHandover);
        request.setAttribute("canCustomerReview", canCustomerReview);

        String view = printMode ? "/WEB-INF/views/invoice/print.jsp" : "/WEB-INF/views/invoice/detail.jsp";
        request.getRequestDispatcher(view).forward(request, response);
    }

    private void handleCreateInvoice(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        User currentUser = SecurityUtil.getCurrentUser(request);
        int bookingId = ValidationUtil.parseInt(request.getParameter("bookingId"), 0);
        BigDecimal vatRate = parseVatRate(request.getParameter("vatRate"));

        InvoiceService.ServiceResult result = invoiceService.createInvoiceForBooking(bookingId, vatRate, SecurityUtil.getCurrentUser(request).getUserId());
        if (result.isSuccess() && result.getInvoice() != null) {
            Invoice created = result.getInvoice();
            auditLogService.recordSuccess(request, currentUser, "BILLING", "INVOICE_CREATE", "INVOICE",
                    created.getInvoiceId(), created.getInvoiceCode() + " (Booking #" + bookingId + ")", null,
                    AuditLogService.mapOf("bookingId", bookingId, "invoiceCode", created.getInvoiceCode(),
                            "totalAmount", created.getTotalAmount(), "vatRate", vatRate, "status", created.getStatus()));
            notificationDAO.notifyCustomerByBookingId(bookingId,
                    "Đã lập hóa đơn " + created.getInvoiceCode(),
                    "Hóa đơn " + created.getInvoiceCode() + " cho lịch hẹn #" + bookingId + " với tổng tiền " + created.getTotalAmount() + " đ đã sẵn sàng.");
            SecurityUtil.setFlash(request, "successMessage", result.getMessage());
            response.sendRedirect(request.getContextPath() + "/invoices?action=detail&id=" + created.getInvoiceId());
        } else {
            auditLogService.recordFailure(request, currentUser, currentUser != null ? currentUser.getUsername() : null,
                    "BILLING", "INVOICE_CREATE", "BOOKING", bookingId, "Lập hóa đơn Booking #" + bookingId, result.getMessage());
            SecurityUtil.setFlash(request, "errorMessage", result.getMessage());
            response.sendRedirect(request.getContextPath() + "/invoices");
        }
    }

    private void handleVehicleHandover(HttpServletRequest request, HttpServletResponse response, User currentUser)
            throws IOException {
        int invoiceId = ValidationUtil.parseInt(request.getParameter("invoiceId"), 0);
        String handoverNote = request.getParameter("handoverNote");
        Invoice before = invoiceId > 0 ? invoiceDAO.findById(invoiceId) : null;

        InvoiceService.ServiceResult result = invoiceService.confirmVehicleHandover(invoiceId, currentUser.getUserId(), handoverNote);
        if (result.isSuccess()) {
            Invoice after = result.getInvoice();
            auditLogService.recordSuccess(request, currentUser, "BILLING", "HANDOVER", "INVOICE",
                    invoiceId,
                    (after != null ? after.getInvoiceCode() : "Invoice #" + invoiceId) + " - Bàn giao xe",
                    before != null ? AuditLogService.mapOf("bookingStatus", before.getBookingStatus(), "invoiceStatus", before.getStatus()) : null,
                    AuditLogService.mapOf("bookingStatus", "COMPLETED", "handoverNote", handoverNote,
                            "invoiceStatus", after != null ? after.getStatus() : null));
            if (after != null) {
                notificationDAO.notifyCustomerByBookingId(after.getBookingId(),
                        "Đã bàn giao xe và hoàn tất lịch hẹn",
                        "Hóa đơn " + after.getInvoiceCode() + " đã thanh toán đủ và xe của bạn đã được bàn giao hoàn tất. Cảm ơn quý khách!");
            }
            SecurityUtil.setFlash(request, "successMessage", result.getMessage());
        } else {
            auditLogService.recordFailure(request, currentUser, currentUser.getUsername(),
                    "BILLING", "HANDOVER", "INVOICE", invoiceId, "Bàn giao xe hóa đơn #" + invoiceId, result.getMessage());
            SecurityUtil.setFlash(request, "errorMessage", result.getMessage());
        }
        response.sendRedirect(request.getContextPath() + "/invoices?action=detail&id=" + invoiceId);
    }

    private BigDecimal parseVatRate(String raw) {
        if (raw == null || raw.isBlank()) {
            return InvoiceService.DEFAULT_VAT_RATE;
        }
        try {
            BigDecimal val = new BigDecimal(raw.trim());
            // Hỗ trợ cả dạng phần trăm (0, 8, 10) hoặc hệ số (0.08, 0.10)
            if (val.compareTo(BigDecimal.ONE) > 0) {
                val = val.divide(new BigDecimal("100"));
            }
            if (val.compareTo(BigDecimal.ZERO) < 0 || val.compareTo(new BigDecimal("0.20")) > 0) {
                return InvoiceService.DEFAULT_VAT_RATE;
            }
            return val;
        } catch (NumberFormatException e) {
            return InvoiceService.DEFAULT_VAT_RATE;
        }
    }

    private InvoiceStatus parseInvoiceStatus(String s) {
        if (s == null) return null;
        try { return InvoiceStatus.valueOf(s.trim().toUpperCase()); } catch (Exception e) { return null; }
    }

    private JobCardStatus parseJobCardStatus(String s) {
        if (s == null) return null;
        try { return JobCardStatus.valueOf(s.trim().toUpperCase()); } catch (Exception e) { return null; }
    }

    private BookingStatus parseBookingStatus(String s) {
        if (s == null) return null;
        try { return BookingStatus.valueOf(s.trim().toUpperCase()); } catch (Exception e) { return null; }
    }
}
