package controller;

import common.BusinessRuleValidator;
import common.SecurityUtil;
import common.ValidationUtil;
import model.bean.Review;
import model.bean.User;
import model.bean.enums.BookingStatus;
import model.bean.enums.InvoiceStatus;
import model.bo.AuditLogService;
import model.dao.ReviewDAO;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Controller: ReviewServlet
 * Khách hàng đánh giá 1-5 sao sau khi hoàn tất và thanh toán; Quản lý tra cứu phản hồi.
 * Mapping: /reviews
 */
@WebServlet(name = "ReviewServlet", urlPatterns = {"/reviews"})
public class ReviewServlet extends BaseServlet {

    private final ReviewDAO reviewDAO = new ReviewDAO();
    private final AuditLogService auditLogService = new AuditLogService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User currentUser = currentUser(request);

        String action = action(request, "list");

        if ("create".equalsIgnoreCase(action) || "form".equalsIgnoreCase(action)) {
            handleCreateForm(request, response, currentUser);
        } else {
            handleList(request, response, currentUser);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User currentUser = currentUser(request);

        if (!currentUser.hasRole("CUSTOMER")) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            view(request, response, "error/403.jsp");
            return;
        }

        int bookingId = intParam(request, "bookingId");
        int rating = intParam(request, "rating");
        String comment = request.getParameter("comment");

        if (rating < 1 || rating > 5) {
            SecurityUtil.setFlash(request, "errorMessage", "Vui lòng chọn số sao đánh giá hợp lệ từ 1 đến 5.");
            redirect(request, response, "/reviews?action=create&bookingId=" + bookingId);
            return;
        }

        if (comment != null) {
            comment = comment.trim();
            if (comment.length() > 1000) {
                SecurityUtil.setFlash(request, "errorMessage", "Nội dung nhận xét không được vượt quá 1.000 ký tự.");
                redirect(request, response, "/reviews?action=create&bookingId=" + bookingId);
                return;
            }
        }

        Map<String, Object> ctx = reviewDAO.getBookingReviewContext(bookingId);
        if (ctx == null) {
            SecurityUtil.setFlash(request, "errorMessage", "Không tìm thấy lịch hẹn cần đánh giá.");
            redirect(request, response, "/reviews");
            return;
        }

        int ownerUserId = (int) ctx.get("customerUserId");
        if (ownerUserId != currentUser.getUserId()) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            view(request, response, "error/403.jsp");
            return;
        }

        BookingStatus bookingStatus = parseBookingStatus((String) ctx.get("bookingStatus"));
        InvoiceStatus invoiceStatus = parseInvoiceStatus((String) ctx.get("invoiceStatus"));
        boolean alreadyReviewed = (boolean) ctx.get("alreadyReviewed");

        if (!BusinessRuleValidator.canSubmitReview(bookingStatus, invoiceStatus, alreadyReviewed)) {
            if (alreadyReviewed) {
                SecurityUtil.setFlash(request, "errorMessage", "Lịch hẹn này đã được đánh giá trước đó. Mỗi lịch hẹn chỉ được đánh giá một lần.");
            } else {
                SecurityUtil.setFlash(request, "errorMessage", "Chỉ được đánh giá sau khi lịch hẹn đã hoàn tất bàn giao xe và hóa đơn đã thanh toán đầy đủ.");
            }
            redirect(request, response, "/reviews");
            return;
        }

        Review review = new Review();
        review.setBookingId(bookingId);
        review.setCustomerId((int) ctx.get("customerId"));
        review.setRating(rating);
        review.setComment(comment != null ? comment : "");

        if (reviewDAO.insertForUser(review, currentUser.getUserId())) {
            auditLogService.recordSuccess(request, currentUser, "REVIEW", "REVIEW_CREATE", "BOOKING",
                    bookingId, "Đánh giá Booking #" + bookingId + " (" + rating + " sao)", null,
                    AuditLogService.mapOf("bookingId", bookingId, "rating", rating, "comment", review.getComment()));
            SecurityUtil.setFlash(request, "successMessage", "Cảm ơn quý khách đã gửi đánh giá " + rating + " sao cho dịch vụ!");
        } else {
            auditLogService.recordFailure(request, currentUser, currentUser.getUsername(),
                    "REVIEW", "REVIEW_CREATE", "BOOKING", bookingId, "Đánh giá Booking #" + bookingId,
                    "Không thể lưu đánh giá.");
            SecurityUtil.setFlash(request, "errorMessage", "Không thể lưu đánh giá. Lịch hẹn có thể đã được đánh giá trước đó.");
        }
        redirect(request, response, "/reviews");
    }

    private void handleList(HttpServletRequest request, HttpServletResponse response, User currentUser)
            throws ServletException, IOException {
        SecurityUtil.consumeFlash(request, "successMessage", "errorMessage");

        String keyword = request.getParameter("keyword");
        String ratingParam = request.getParameter("rating");
        Integer ratingFilter = null;
        if (ratingParam != null && !ratingParam.isBlank() && !"ALL".equalsIgnoreCase(ratingParam)) {
            int r = ValidationUtil.parseInt(ratingParam, 0);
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

        attrs(request, "reviews", reviews, "summary", summary, "keyword", keyword != null ? keyword : "",
                "selectedRating", ratingFilter != null ? String.valueOf(ratingFilter) : "ALL", "isCustomerView", isCustomer);

        view(request, response, "review/list.jsp");
    }

    private void handleCreateForm(HttpServletRequest request, HttpServletResponse response, User currentUser)
            throws ServletException, IOException {
        SecurityUtil.consumeFlash(request, "successMessage", "errorMessage");

        if (!currentUser.hasRole("CUSTOMER")) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            view(request, response, "error/403.jsp");
            return;
        }

        int bookingId = intParam(request, "bookingId");
        Map<String, Object> ctx = reviewDAO.getBookingReviewContext(bookingId);
        if (ctx == null) {
            SecurityUtil.setFlash(request, "errorMessage", "Không tìm thấy lịch hẹn cần đánh giá.");
            redirect(request, response, "/reviews");
            return;
        }

        int ownerUserId = (int) ctx.get("customerUserId");
        if (ownerUserId != currentUser.getUserId()) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            view(request, response, "error/403.jsp");
            return;
        }

        BookingStatus bookingStatus = parseBookingStatus((String) ctx.get("bookingStatus"));
        InvoiceStatus invoiceStatus = parseInvoiceStatus((String) ctx.get("invoiceStatus"));
        boolean alreadyReviewed = (boolean) ctx.get("alreadyReviewed");

        if (!BusinessRuleValidator.canSubmitReview(bookingStatus, invoiceStatus, alreadyReviewed)) {
            if (alreadyReviewed) {
                SecurityUtil.setFlash(request, "errorMessage", "Lịch hẹn này đã được đánh giá. Mỗi lịch hẹn chỉ đánh giá một lần.");
            } else {
                SecurityUtil.setFlash(request, "errorMessage", "Chưa đủ điều kiện đánh giá: lịch hẹn phải hoàn tất và hóa đơn đã thanh toán.");
            }
            redirect(request, response, "/reviews");
            return;
        }

        request.setAttribute("bookingContext", ctx);
        view(request, response, "review/form.jsp");
    }

    private boolean isStaff(User user) {
        return SecurityUtil.isFrontDesk(user) || user.hasRole("TECHNICIAN");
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
