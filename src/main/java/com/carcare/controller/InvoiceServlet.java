package com.carcare.controller;

import com.carcare.dal.InvoiceDAO;
import com.carcare.model.Invoice;
import com.carcare.model.User;
import com.carcare.model.enums.BookingStatus;
import com.carcare.model.enums.InvoiceStatus;
import com.carcare.model.enums.JobCardStatus;
import com.carcare.service.InvoiceService;
import com.carcare.util.BusinessRuleValidator;
import com.carcare.util.CsrfUtil;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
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

    @Override
    public void init() throws ServletException {
        this.invoiceDAO = new InvoiceDAO();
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
        User currentUser = getCurrentUser(request);
        if (currentUser == null) {
            response.sendRedirect(request.getContextPath() + "/auth?action=login");
            return;
        }

        // Chỉ lễ tân, quản lý và quản trị viên được thực hiện hành động thay đổi hóa đơn / bàn giao xe
        if (!isFrontDesk(currentUser)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            request.getRequestDispatcher("/WEB-INF/views/error/403.jsp").forward(request, response);
            return;
        }

        if (!CsrfUtil.validateToken(request)) {
            setFlash(request, "errorMessage", "Phiên làm việc không hợp lệ hoặc mã bảo mật CSRF đã hết hạn. Vui lòng thử lại.");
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
        consumeFlash(request);

        String keyword = request.getParameter("keyword");
        String status = request.getParameter("status");
        boolean frontDesk = isFrontDesk(currentUser);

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
        consumeFlash(request);

        int invoiceId = parseInt(request.getParameter("id"), 0);
        int bookingId = parseInt(request.getParameter("bookingId"), 0);

        Invoice invoice = null;
        if (invoiceId > 0) {
            invoice = invoiceDAO.findById(invoiceId);
        } else if (bookingId > 0) {
            invoice = invoiceDAO.findByBookingId(bookingId);
        }

        if (invoice == null) {
            setFlash(request, "errorMessage", "Không tìm thấy hóa đơn yêu cầu.");
            response.sendRedirect(request.getContextPath() + "/invoices");
            return;
        }

        boolean frontDesk = isFrontDesk(currentUser);
        // Khách hàng chỉ được xem/in hóa đơn thuộc về tài khoản của chính mình
        if (!frontDesk && invoice.getCustomerUserId() != currentUser.getUserId()) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            request.getRequestDispatcher("/WEB-INF/views/error/403.jsp").forward(request, response);
            return;
        }

        InvoiceStatus invStatus = parseInvoiceStatus(invoice.getStatus());
        JobCardStatus jobStatus = parseJobCardStatus(invoice.getJobStatus());
        BookingStatus bkStatus = parseBookingStatus(invoice.getBookingStatus());

        boolean canRecordPayment = frontDesk
                && invStatus != InvoiceStatus.PAID
                && invStatus != InvoiceStatus.CANCELLED
                && invoice.getRemainingBalance().compareTo(BigDecimal.ZERO) > 0;

        boolean canHandover = frontDesk
                && bkStatus != BookingStatus.COMPLETED
                && bkStatus != BookingStatus.CANCELLED
                && BusinessRuleValidator.canCompleteBooking(jobStatus, invStatus);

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
        int bookingId = parseInt(request.getParameter("bookingId"), 0);
        BigDecimal vatRate = parseVatRate(request.getParameter("vatRate"));

        InvoiceService.ServiceResult result = invoiceService.createInvoiceForBooking(bookingId, vatRate);
        if (result.isSuccess() && result.getInvoice() != null) {
            setFlash(request, "successMessage", result.getMessage());
            response.sendRedirect(request.getContextPath() + "/invoices?action=detail&id=" + result.getInvoice().getInvoiceId());
        } else {
            setFlash(request, "errorMessage", result.getMessage());
            response.sendRedirect(request.getContextPath() + "/invoices");
        }
    }

    private void handleVehicleHandover(HttpServletRequest request, HttpServletResponse response, User currentUser)
            throws IOException {
        int invoiceId = parseInt(request.getParameter("invoiceId"), 0);
        String handoverNote = request.getParameter("handoverNote");

        InvoiceService.ServiceResult result = invoiceService.confirmVehicleHandover(invoiceId, currentUser.getUserId(), handoverNote);
        if (result.isSuccess()) {
            setFlash(request, "successMessage", result.getMessage());
        } else {
            setFlash(request, "errorMessage", result.getMessage());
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

    private int parseInt(String val, int fallback) {
        if (val == null || val.isBlank()) return fallback;
        try {
            return Integer.parseInt(val.trim());
        } catch (NumberFormatException e) {
            return fallback;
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
