package com.carcare.controller;

import com.carcare.dal.InvoiceDAO;
import com.carcare.dal.PaymentDAO;
import com.carcare.model.Invoice;
import com.carcare.model.Payment;
import com.carcare.model.User;
import com.carcare.service.AuditLogService;
import com.carcare.service.InvoiceService;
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
import java.time.LocalDate;
import java.util.List;

/**
 * Controller: PaymentServlet
 * Ghi nhận giao dịch thanh toán và tra cứu lịch sử thu tiền.
 * Chỉ dành cho nhân sự điều hành (ADMIN, MANAGER, RECEPTIONIST).
 * Mapping: /payments
 */
@WebServlet(name = "PaymentServlet", urlPatterns = {"/payments"})
public class PaymentServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    private PaymentDAO paymentDAO;
    private InvoiceDAO invoiceDAO;
    private InvoiceService invoiceService;
    private AuditLogService auditLogService;

    @Override
    public void init() throws ServletException {
        this.paymentDAO = new PaymentDAO();
        this.invoiceDAO = new InvoiceDAO();
        this.invoiceService = new InvoiceService();
        this.auditLogService = new AuditLogService();
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User currentUser = SecurityUtil.getCurrentUser(request);
        if (currentUser == null) {
            response.sendRedirect(request.getContextPath() + "/auth?action=login");
            return;
        }

        // Tuyệt đối không cho CUSTOMER truy cập trang thu tiền / tra cứu giao dịch toàn xưởng
        if (!SecurityUtil.isFrontDesk(currentUser)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            request.getRequestDispatcher("/WEB-INF/views/error/403.jsp").forward(request, response);
            return;
        }

        SecurityUtil.consumeFlash(request, "successMessage", "errorMessage");

        String keyword = request.getParameter("keyword");
        String method = request.getParameter("method");
        LocalDate fromDate = ValidationUtil.parseDate(request.getParameter("fromDate"));
        LocalDate toDate = ValidationUtil.parseDate(request.getParameter("toDate"));

        List<Payment> payments = paymentDAO.findFiltered(keyword, method, fromDate, toDate);
        BigDecimal totalAmount = BigDecimal.ZERO;
        BigDecimal cashTotal = BigDecimal.ZERO;
        BigDecimal transferTotal = BigDecimal.ZERO;
        for (Payment p : payments) {
            totalAmount = totalAmount.add(p.getAmount());
            if ("CASH".equalsIgnoreCase(p.getPaymentMethod())) {
                cashTotal = cashTotal.add(p.getAmount());
            } else {
                transferTotal = transferTotal.add(p.getAmount());
            }
        }

        request.setAttribute("payments", payments);
        request.setAttribute("keyword", keyword != null ? keyword : "");
        request.setAttribute("selectedMethod", method != null ? method : "ALL");
        request.setAttribute("fromDate", fromDate != null ? fromDate.toString() : "");
        request.setAttribute("toDate", toDate != null ? toDate.toString() : "");
        request.setAttribute("totalAmount", totalAmount);
        request.setAttribute("cashTotal", cashTotal);
        request.setAttribute("transferTotal", transferTotal);

        request.getRequestDispatcher("/WEB-INF/views/invoice/payments.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User currentUser = SecurityUtil.getCurrentUser(request);
        if (currentUser == null) {
            response.sendRedirect(request.getContextPath() + "/auth?action=login");
            return;
        }

        if (!SecurityUtil.isFrontDesk(currentUser)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            request.getRequestDispatcher("/WEB-INF/views/error/403.jsp").forward(request, response);
            return;
        }

        int invoiceId = ValidationUtil.parseInt(request.getParameter("invoiceId"), 0);
        String redirectUrl = invoiceId > 0
                ? request.getContextPath() + "/invoices?action=detail&id=" + invoiceId
                : request.getContextPath() + "/invoices";

        if (!CsrfUtil.validateToken(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Mã bảo mật CSRF không hợp lệ.");
            return;
        }

        String paymentMethod = request.getParameter("paymentMethod");
        String amountStr = request.getParameter("amount");
        String transactionRef = request.getParameter("transactionReference");

        if ("CASH".equalsIgnoreCase(paymentMethod)) {
            String requestId = request.getParameter("paymentRequestId");
            if (requestId == null || !requestId.matches("[a-f0-9-]{36}")) {
                response.sendError(400, "Vui lòng tải lại biểu mẫu thanh toán.");
                return;
            }
            transactionRef = "CASH-" + requestId;
        }
        BigDecimal amount = parseAmount(amountStr);
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            auditLogService.recordFailure(request, currentUser, currentUser.getUsername(),
                    "BILLING", "PAYMENT_RECORD", "INVOICE", invoiceId,
                    "Thanh toán hóa đơn #" + invoiceId, "Số tiền thanh toán không hợp lệ.");
            SecurityUtil.setFlash(request, "errorMessage", "Số tiền thanh toán không hợp lệ (phải là số dương).");
            response.sendRedirect(redirectUrl);
            return;
        }

        Invoice before = invoiceId > 0 ? invoiceDAO.findById(invoiceId) : null;
        InvoiceService.ServiceResult result = invoiceService.recordPayment(invoiceId, paymentMethod, amount, transactionRef, currentUser.getUserId());
        if (result.isSuccess()) {
            Invoice after = result.getInvoice();
            auditLogService.recordSuccess(request, currentUser, "BILLING", "PAYMENT_RECORD", "INVOICE",
                    invoiceId,
                    (after != null ? after.getInvoiceCode() : "Invoice #" + invoiceId) + " (" + paymentMethod + ")",
                    before != null ? AuditLogService.mapOf("paidAmount", before.getPaidAmount(),
                            "remainingBalance", before.getRemainingBalance(), "status", before.getStatus()) : null,
                    AuditLogService.mapOf("paymentMethod", paymentMethod, "amount", amount,
                            "transactionReference", transactionRef,
                            "paidAmount", after != null ? after.getPaidAmount() : null,
                            "remainingBalance", after != null ? after.getRemainingBalance() : null,
                            "status", after != null ? after.getStatus() : null));
            SecurityUtil.setFlash(request, "successMessage", result.getMessage());
        } else {
            auditLogService.recordFailure(request, currentUser, currentUser.getUsername(),
                    "BILLING", "PAYMENT_RECORD", "INVOICE", invoiceId,
                    "Thanh toán hóa đơn #" + invoiceId, result.getMessage());
            SecurityUtil.setFlash(request, "errorMessage", result.getMessage());
        }
        response.sendRedirect(redirectUrl);
    }

    private BigDecimal parseAmount(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            // Loại bỏ khoảng trắng và dấu phẩy phân cách nếu có
            String cleaned = raw.trim().replace(",", "").replace(" ", "");
            return new BigDecimal(cleaned);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
