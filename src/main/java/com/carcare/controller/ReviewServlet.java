package com.carcare.controller;

import com.carcare.dal.ReviewDAO;
import com.carcare.model.Review;
import com.carcare.model.User;
import com.carcare.model.enums.BookingStatus;
import com.carcare.model.enums.InvoiceStatus;
import com.carcare.util.BusinessRuleValidator;
import com.carcare.util.CsrfUtil;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Controller: ReviewServlet
 * Khách hàng đánh giá 1-5 sao sau khi hoàn tất và thanh toán; Quản lý tra cứu phản hồi.
 * Mapping: /reviews
 */
@WebServlet(name = "ReviewServlet", urlPatterns = {"/reviews"})
public class ReviewServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    private ReviewDAO reviewDAO;

    @Override
    public void init() throws ServletException {
        this.reviewDAO = new ReviewDAO();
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

        if ("create".equalsIgnoreCase(action) || "form".equalsIgnoreCase(action)) {
            handleCreateForm(request, response, currentUser);
        } else {
            handleList(request, response, currentUser);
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

        if (!currentUser.hasRole("CUSTOMER")) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            request.getRequestDispatcher("/WEB-INF/views/error/403.jsp").forward(request, response);
            return;
        }

        if (!CsrfUtil.validateToken(request)) {
            setFlash(request, "errorMessage", "Mã bảo mật CSRF không hợp lệ. Vui lòng thử lại.");
            response.sendRedirect(request.getContextPath() + "/reviews");
            return;
        }

        int bookingId = parseInt(request.getParameter("bookingId"), 0);
        int rating = parseInt(request.getParameter("rating"), 0);
        String comment = request.getParameter("comment");

        if (rating < 1 || rating > 5) {
            setFlash(request, "errorMessage", "Vui lòng chọn số sao đánh giá hợp lệ từ 1 đến 5.");
            response.sendRedirect(request.getContextPath() + "/reviews?action=create&bookingId=" + bookingId);
            return;
        }

        if (comment != null) {
            comment = comment.trim();
            if (comment.length() > 1000) {
                setFlash(request, "errorMessage", "Nội dung nhận xét không được vượt quá 1.000 ký tự.");
                response.sendRedirect(request.getContextPath() + "/reviews?action=create&bookingId=" + bookingId);
                return;
            }
        }

        Map<String, Object> ctx = reviewDAO.getBookingReviewContext(bookingId);
        if (ctx == null) {
            setFlash(request, "errorMessage", "Không tìm thấy lịch hẹn cần đánh giá.");
            response.sendRedirect(request.getContextPath() + "/reviews");
            return;
        }

        int ownerUserId = (int) ctx.get("customerUserId");
        if (ownerUserId != currentUser.getUserId()) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            request.getRequestDispatcher("/WEB-INF/views/error/403.jsp").forward(request, response);
            return;
        }

        BookingStatus bookingStatus = parseBookingStatus((String) ctx.get("bookingStatus"));
        InvoiceStatus invoiceStatus = parseInvoiceStatus((String) ctx.get("invoiceStatus"));
        boolean alreadyReviewed = (boolean) ctx.get("alreadyReviewed");

        if (!BusinessRuleValidator.canSubmitReview(bookingStatus, invoiceStatus, alreadyReviewed)) {
            if (alreadyReviewed) {
                setFlash(request, "errorMessage", "Lịch hẹn này đã được đánh giá trước đó. Mỗi lịch hẹn chỉ được đánh giá một lần.");
            } else {
                setFlash(request, "errorMessage", "Chỉ được đánh giá sau khi lịch hẹn đã hoàn tất bàn giao xe và hóa đơn đã thanh toán đầy đủ.");
            }
            response.sendRedirect(request.getContextPath() + "/reviews");
            return;
        }

        Review review = new Review();
        review.setBookingId(bookingId);
        review.setCustomerId((int) ctx.get("customerId"));
        review.setRating(rating);
        review.setComment(comment != null ? comment : "");

        if (reviewDAO.insert(review)) {
            setFlash(request, "successMessage", "Cảm ơn quý khách đã gửi đánh giá " + rating + " sao cho dịch vụ!");
        } else {
            setFlash(request, "errorMessage", "Không thể lưu đánh giá. Lịch hẹn có thể đã được đánh giá trước đó.");
        }
        response.sendRedirect(request.getContextPath() + "/reviews");
    }

    private void handleList(HttpServletRequest request, HttpServletResponse response, User currentUser)
            throws ServletException, IOException {
        consumeFlash(request);

        String keyword = request.getParameter("keyword");
        String ratingParam = request.getParameter("rating");
        Integer ratingFilter = null;
        if (ratingParam != null && !ratingParam.isBlank() && !"ALL".equalsIgnoreCase(ratingParam)) {
            int r = parseInt(ratingParam, 0);
            if (r >= 1 && r <= 5) ratingFilter = r;
        }

        boolean isCustomer = currentUser.hasRole("CUSTOMER") && !isStaff(currentUser);
        if (isCustomer) {
            List<Map<String, Object>> eligibleBookings = reviewDAO.findEligibleBookingsForReview(currentUser.getUserId());
            List<Review> myReviews = reviewDAO.findByCustomerUserId(currentUser.getUserId());
            request.setAttribute("eligibleBookings", eligibleBookings);
            request.setAttribute("myReviews", myReviews);
        }

        List<Review> reviews = reviewDAO.findFiltered(ratingFilter, keyword);
        Map<String, Object> summary = reviewDAO.getReviewSummary();

        request.setAttribute("reviews", reviews);
        request.setAttribute("summary", summary);
        request.setAttribute("keyword", keyword != null ? keyword : "");
        request.setAttribute("selectedRating", ratingFilter != null ? String.valueOf(ratingFilter) : "ALL");
        request.setAttribute("isCustomerView", isCustomer);

        request.getRequestDispatcher("/WEB-INF/views/review/list.jsp").forward(request, response);
    }

    private void handleCreateForm(HttpServletRequest request, HttpServletResponse response, User currentUser)
            throws ServletException, IOException {
        consumeFlash(request);

        if (!currentUser.hasRole("CUSTOMER")) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            request.getRequestDispatcher("/WEB-INF/views/error/403.jsp").forward(request, response);
            return;
        }

        int bookingId = parseInt(request.getParameter("bookingId"), 0);
        Map<String, Object> ctx = reviewDAO.getBookingReviewContext(bookingId);
        if (ctx == null) {
            setFlash(request, "errorMessage", "Không tìm thấy lịch hẹn cần đánh giá.");
            response.sendRedirect(request.getContextPath() + "/reviews");
            return;
        }

        int ownerUserId = (int) ctx.get("customerUserId");
        if (ownerUserId != currentUser.getUserId()) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            request.getRequestDispatcher("/WEB-INF/views/error/403.jsp").forward(request, response);
            return;
        }

        BookingStatus bookingStatus = parseBookingStatus((String) ctx.get("bookingStatus"));
        InvoiceStatus invoiceStatus = parseInvoiceStatus((String) ctx.get("invoiceStatus"));
        boolean alreadyReviewed = (boolean) ctx.get("alreadyReviewed");

        if (!BusinessRuleValidator.canSubmitReview(bookingStatus, invoiceStatus, alreadyReviewed)) {
            if (alreadyReviewed) {
                setFlash(request, "errorMessage", "Lịch hẹn này đã được đánh giá. Mỗi lịch hẹn chỉ đánh giá một lần.");
            } else {
                setFlash(request, "errorMessage", "Chưa đủ điều kiện đánh giá: lịch hẹn phải hoàn tất và hóa đơn đã thanh toán.");
            }
            response.sendRedirect(request.getContextPath() + "/reviews");
            return;
        }

        request.setAttribute("bookingContext", ctx);
        request.getRequestDispatcher("/WEB-INF/views/review/form.jsp").forward(request, response);
    }

    private boolean isStaff(User user) {
        return user.hasRole("ADMIN") || user.hasRole("MANAGER") || user.hasRole("RECEPTIONIST") || user.hasRole("TECHNICIAN");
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
        try { return Integer.parseInt(val.trim()); } catch (NumberFormatException e) { return fallback; }
    }

    private BookingStatus parseBookingStatus(String s) {
        if (s == null) return null;
        try { return BookingStatus.valueOf(s.trim().toUpperCase()); } catch (Exception e) { return null; }
    }

    private InvoiceStatus parseInvoiceStatus(String s) {
        if (s == null) return null;
        try { return InvoiceStatus.valueOf(s.trim().toUpperCase()); } catch (Exception e) { return null; }
    }
}
