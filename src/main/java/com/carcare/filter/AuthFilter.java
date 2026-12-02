package com.carcare.filter;

import com.carcare.model.User;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;

/**
 * AuthFilter: Bộ lọc kiểm tra xác thực danh tính và phân quyền vai trò người dùng (RBAC).
 * Đảm bảo chỉ người dùng đã đăng nhập và có vai trò phù hợp mới được truy cập các tài nguyên nghiệp vụ.
 */
@WebFilter(filterName = "AuthFilter", urlPatterns = {"/*"})
public class AuthFilter implements Filter {

    @Override
    public void init(FilterConfig filterConfig) throws ServletException {}

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;

        String uri = req.getRequestURI();
        String contextPath = req.getContextPath();
        String path = uri.substring(contextPath.length());

        // 1. Bỏ qua kiểm tra đối với các tài nguyên tĩnh công khai (CSS, JS, Fonts, Images)
        if (isStaticResource(path)) {
            chain.doFilter(request, response);
            return;
        }

        // 2. Bỏ qua kiểm tra đối với trang xác thực (Login, Logout, Register) và trang điều hướng gốc
        if (isPublicAuthPath(path)) {
            chain.doFilter(request, response);
            return;
        }

        // 3. Kiểm tra trạng thái phiên đăng nhập (Authentication)
        HttpSession session = req.getSession(false);
        User currentUser = (session != null) ? (User) session.getAttribute("currentUser") : null;

        if (currentUser == null) {
            // Chưa đăng nhập -> Lưu URL đang truy cập (nếu hợp lệ) và chuyển hướng về trang đăng nhập
            if (!"/".equals(path) && !"/index.jsp".equals(path)) {
                if (session == null) {
                    session = req.getSession(true);
                }
                session.setAttribute("targetUrl", path);
            }
            res.sendRedirect(contextPath + "/auth?action=login");
            return;
        }

        // Kiểm tra xem tài khoản có bị khóa trong khi phiên còn hoạt động không
        if (currentUser.isLocked()) {
            session.invalidate();
            res.sendRedirect(contextPath + "/auth?action=login&error=locked");
            return;
        }

        // Khởi tạo CSRF Token trong session nếu chưa có
        if (session != null) {
            com.carcare.util.CsrfUtil.getToken(session);
        }

        // 4. Kiểm tra phân quyền theo vai trò và hành động (Role & Action-Based Authorization)
        if (!hasPermission(currentUser, req, path)) {
            res.setStatus(HttpServletResponse.SC_FORBIDDEN);
            req.getRequestDispatcher("/WEB-INF/views/error/403.jsp").forward(req, res);
            return;
        }

        // Đủ thẩm quyền -> Tiếp tục xử lý request
        chain.doFilter(request, response);
    }

    /**
     * Xác định xem đường dẫn có thuộc tài nguyên tĩnh công khai không.
     */
    private boolean isStaticResource(String path) {
        if (path.startsWith("/assets/")) {
            return true;
        }
        String lower = path.toLowerCase();
        return lower.endsWith(".css") || lower.endsWith(".js")
                || lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg")
                || lower.endsWith(".gif") || lower.endsWith(".svg") || lower.endsWith(".ico")
                || lower.endsWith(".woff") || lower.endsWith(".woff2") || lower.endsWith(".ttf");
    }

    /**
     * Xác định xem đường dẫn có thuộc trang xác thực công khai không.
     */
    private boolean isPublicAuthPath(String path) {
        return path.equals("/") || path.equals("/index.jsp")
                || path.equals("/auth") || path.startsWith("/auth/")
                || path.equals("/login") || path.equals("/logout");
    }

    /**
     * Kiểm tra quyền truy cập của người dùng đối với từng cụm URL nghiệp vụ và hành động (Action-level RBAC).
     */
    private boolean hasPermission(User user, HttpServletRequest req, String path) {
        // Cụm quản trị và báo cáo hệ thống: Chỉ ADMIN và MANAGER
        if (path.startsWith("/users") || path.startsWith("/reports") || path.startsWith("/staff") || path.startsWith("/bays")
                || path.startsWith("/shifts") || path.startsWith("/settings")) {
            return user.hasRole("ADMIN") || user.hasRole("MANAGER");
        }

        // Cụm quản lý danh mục dịch vụ:
        // Khách hàng và nhân viên được xem danh mục để chọn dịch vụ khi đặt lịch (GET list/detail/view)
        // Thêm, sửa, xóa danh mục: Bắt buộc quyền quản trị (ADMIN, MANAGER)
        if (path.startsWith("/services")) {
            String action = req.getParameter("action");
            boolean isReadOnly = "GET".equalsIgnoreCase(req.getMethod())
                    && (action == null || "list".equals(action) || "detail".equals(action) || "view".equals(action));
            if (isReadOnly) {
                return true;
            }
            return user.hasRole("ADMIN") || user.hasRole("MANAGER");
        }

        // Cụm quản lý khách hàng và phương tiện: CUSTOMER (truy cập hồ sơ/xe của mình) hoặc nhân viên điều hành (ADMIN, MANAGER, RECEPTIONIST)
        if (path.startsWith("/customers") || path.startsWith("/vehicles")) {
            return user.hasRole("ADMIN") || user.hasRole("MANAGER") || user.hasRole("RECEPTIONIST") || user.hasRole("CUSTOMER");
        }

        // Cụm điều phối xưởng, tiếp nhận xe và ghi nhận thanh toán: Chỉ nhân sự điều hành (ADMIN, MANAGER, RECEPTIONIST)
        // Tuyệt đối không cho CUSTOMER tự xác nhận thanh toán (/payments)
        if (path.startsWith("/dispatch") || path.startsWith("/checkin") || path.startsWith("/payments")) {
            return user.hasRole("ADMIN") || user.hasRole("MANAGER") || user.hasRole("RECEPTIONIST");
        }

        // Cụm hóa đơn: Nhân sự quản lý, lễ tân và Khách hàng (khách hàng chỉ được xem hóa đơn xe của mình)
        if (path.startsWith("/invoices")) {
            return user.hasRole("ADMIN") || user.hasRole("MANAGER") || user.hasRole("RECEPTIONIST") || user.hasRole("CUSTOMER");
        }

        // Cụm công việc kỹ thuật xưởng: ADMIN, MANAGER, RECEPTIONIST, TECHNICIAN
        if (path.startsWith("/jobs") || path.startsWith("/inspections") || path.startsWith("/quality-checks")) {
            return user.hasRole("ADMIN") || user.hasRole("MANAGER")
                    || user.hasRole("RECEPTIONIST") || user.hasRole("TECHNICIAN");
        }

        // Cụm dịch vụ phát sinh: Nhân sự kỹ thuật tạo yêu cầu, Khách hàng phê duyệt/từ chối trên xe của mình
        if (path.startsWith("/additional-services")) {
            return user.hasRole("ADMIN") || user.hasRole("MANAGER")
                    || user.hasRole("RECEPTIONIST") || user.hasRole("TECHNICIAN") || user.hasRole("CUSTOMER");
        }

        // Các trang chung (Dashboard /home, Đặt lịch /bookings, Lịch sử /booking-history, Đánh giá /reviews, Thông báo /notifications):
        // Mọi người dùng đã đăng nhập hợp lệ đều được phép truy cập
        return true;
    }

    @Override
    public void destroy() {}
}
