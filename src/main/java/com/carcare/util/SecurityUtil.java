package com.carcare.util;

import com.carcare.model.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * SecurityUtil: Tiện ích bảo mật và quản lý phiên làm việc dùng chung cho các Servlet.
 * 
 * Giúp trích xuất an toàn thông tin người dùng, kiểm tra vai trò (RBAC),
 * xác thực quyền sở hữu dữ liệu (Ownership Check) và xử lý Flash Message.
 */
public final class SecurityUtil {

    private SecurityUtil() {}

    /**
     * Lấy thông tin tài khoản đang đăng nhập từ phiên làm việc
     */
    public static User getCurrentUser(HttpServletRequest request) {
        if (request == null) return null;
        HttpSession session = request.getSession(false);
        if (session == null) return null;
        Object userObj = session.getAttribute("currentUser");
        return (userObj instanceof User) ? (User) userObj : null;
    }

    /**
     * Lấy mã khách hàng (customer_id) liên kết với tài khoản đang đăng nhập
     */
    public static Integer getCurrentCustomerId(HttpServletRequest request) {
        if (request == null) return null;
        HttpSession session = request.getSession(false);
        if (session == null) return null;
        Object custObj = session.getAttribute("currentCustomerId");
        if (custObj instanceof Integer) {
            return (Integer) custObj;
        }
        User user = getCurrentUser(request);
        if (user != null) {
            try {
                com.carcare.dal.CustomerDAO customerDAO = new com.carcare.dal.CustomerDAO();
                com.carcare.model.Customer c = customerDAO.findByUserId(user.getUserId());
                if (c != null) {
                    session.setAttribute("currentCustomerId", c.getCustomerId());
                    return c.getCustomerId();
                }
            } catch (Exception ignored) {}
        }
        return null;
    }

    /**
     * Kiểm tra người dùng có sở hữu tài nguyên được yêu cầu không (Server-Side Ownership Check)
     * Ngăn chặn việc thay đổi tham số ID trên URL để xem/sửa trái phép dữ liệu của khách hàng khác.
     */
    public static boolean isOwner(HttpServletRequest request, int resourceOwnerCustomerId) {
        User currentUser = getCurrentUser(request);
        if (currentUser == null) return false;

        // Nếu là quản trị viên hoặc lễ tân điều phối, có quyền thao tác thay mặt
        if (currentUser.hasRole("ADMIN") || currentUser.hasRole("MANAGER") || currentUser.hasRole("RECEPTIONIST")) {
            return true;
        }

        Integer customerId = getCurrentCustomerId(request);
        return customerId != null && customerId == resourceOwnerCustomerId;
    }

    /** Kiểm tra nhân sự tuyến trước / điều hành (Quản trị, Quản lý hoặc Lễ tân). */
    public static boolean isFrontDesk(User user) {
        return user != null && (user.hasRole("ADMIN") || user.hasRole("MANAGER") || user.hasRole("RECEPTIONIST"));
    }

    /** Kiểm tra người dùng hiện tại có ít nhất một trong các vai trò được chỉ định không. */
    public static boolean hasRole(HttpServletRequest request, String... roles) {
        User user = getCurrentUser(request);
        if (user == null || roles == null) return false;
        for (String role : roles) {
            if (user.hasRole(role)) return true;
        }
        return false;
    }

    /** Lưu một thông báo flash theo khóa bất kỳ vào session để đọc lại sau redirect. */
    public static void setFlash(HttpServletRequest request, String key, String message) {
        if (request == null || key == null) return;
        request.getSession(true).setAttribute(key, message);
    }

    /** Chuyển các khóa flash từ session sang request attribute rồi xóa khỏi session. */
    public static void consumeFlash(HttpServletRequest request, String... keys) {
        if (request == null || keys == null) return;
        HttpSession session = request.getSession(false);
        if (session == null) return;
        for (String key : keys) {
            Object val = session.getAttribute(key);
            if (val != null) {
                request.setAttribute(key, val);
                session.removeAttribute(key);
            }
        }
    }

    /**
     * Thiết lập thông báo phản hồi (Flash Message) hiển thị một lần cho người dùng
     * @param type: "success", "danger", "warning", "info"
     */
    public static void setFlashMessage(HttpServletRequest request, String type, String message) {
        if (request == null) return;
        HttpSession session = request.getSession(true);
        session.setAttribute("flashType", type);
        session.setAttribute("flashMessage", message);
    }

}
