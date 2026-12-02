package com.carcare.controller;

import com.carcare.dal.PaymentDAO;
import com.carcare.model.Payment;
import com.carcare.model.User;
import com.carcare.service.InvoiceService;
import com.carcare.util.CsrfUtil;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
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
    private InvoiceService invoiceService;

    @Override
    public void init() throws ServletException {
        this.paymentDAO = new PaymentDAO();
        this.invoiceService = new InvoiceService();
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User currentUser = getCurrentUser(request);
        if (currentUser == null) {
            response.sendRedirect(request.getContextPath() + "/auth?action=login");
            return;
        }

        // Tuyệt đối không cho CUSTOMER truy cập trang thu tiền / tra cứu giao dịch toàn xưởng
        if (!isFrontDesk(currentUser)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            request.getRequestDispatcher("/WEB-INF/views/error/403.jsp").forward(request, response);
            return;
        }

        consumeFlash(request);

        String keyword = request.getParameter("keyword");
        String method = request.getParameter("method");
        LocalDate fromDate = parseDate(request.getParameter("fromDate"));
        LocalDate toDate = parseDate(request.getParameter("toDate"));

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
        User currentUser = getCurrentUser(request);
        if (currentUser == null) {
            response.sendRedirect(request.getContextPath() + "/auth?action=login");
            return;
        }

        if (!isFrontDesk(currentUser)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            request.getRequestDispatcher("/WEB-INF/views/error/403.jsp").forward(request, response);
            return;
        }

        int invoiceId = parseInt(request.getParameter("invoiceId"), 0);
        String redirectUrl = invoiceId > 0
                ? request.getContextPath() + "/invoices?action=detail&id=" + invoiceId
                : request.getContextPath() + "/invoices";

        if (!CsrfUtil.validateToken(request)) {
            setFlash(request, "errorMessage", "Mã bảo mật CSRF không hợp lệ. Vui lòng tải lại trang và thử lại.");
            response.sendRedirect(redirectUrl);
            return;
        }

        String paymentMethod = request.getParameter("paymentMethod");
        String amountStr = request.getParameter("amount");
        String transactionRef = request.getParameter("transactionReference");

        BigDecimal amount = parseAmount(amountStr);
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            setFlash(request, "errorMessage", "Số tiền thanh toán không hợp lệ (phải là số dương).");
            response.sendRedirect(redirectUrl);
            return;
        }

        InvoiceService.ServiceResult result = invoiceService.recordPayment(invoiceId, paymentMethod, amount, transactionRef);
        if (result.isSuccess()) {
            setFlash(request, "successMessage", result.getMessage());
        } else {
            setFlash(request, "errorMessage", result.getMessage());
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

    private LocalDate parseDate(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return LocalDate.parse(raw.trim());
        } catch (Exception e) {
            return null;
        }
    }

    private int parseInt(String val, int fallback) {
        if (val == null || val.isBlank()) return fallback;
        try {
            return Integer.parseInt(val.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private boolean isFrontDesk(User user) {
        return user.hasRole("ADMIN") || user.hasRole("MANAGER") || user.hasRole("RECEPTIONIST");
    }

    private User getCurrentUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session != null ? (User) session.getAttribute("currentUser") : null;
    }

    private void setFlash(HttpServletRequest request, String key, String message) {
        HttpSession session = request.getSession(true);
        session.setAttribute(key, message);
    }

    private void consumeFlash(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) return;
        for (String key : new String[]{"successMessage", "errorMessage"}) {
            Object val = session.getAttribute(key);
            if (val != null) {
                request.setAttribute(key, val);
                session.removeAttribute(key);
            }
        }
    }
}
