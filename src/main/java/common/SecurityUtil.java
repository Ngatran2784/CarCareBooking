package common;

import model.bean.User;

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
     * Lấy thông tin tài khoản đang đăng nhập từ phiên làm việc.
     * Với mọi trang nghiệp vụ, AuthFilter đã chặn người chưa đăng nhập trước khi tới Servlet,
     * nên Servlet không cần tự kiểm tra lại kết quả null.
     */
    public static User getCurrentUser(HttpServletRequest request) {
        if (request == null) return null;
        HttpSession session = request.getSession(false);
        if (session == null) return null;
        Object userObj = session.getAttribute("currentUser");
        return (userObj instanceof User) ? (User) userObj : null;
    }

    /** Kiểm tra nhân sự tuyến trước / điều hành (Quản trị, Quản lý hoặc Lễ tân). */
    public static boolean isFrontDesk(User user) {
        return user != null && (user.hasRole("ADMIN") || user.hasRole("MANAGER") || user.hasRole("RECEPTIONIST"));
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
