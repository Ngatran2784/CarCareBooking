package controller.filter;

import common.CsrfUtil;
import model.bean.User;
import model.dao.NotificationDAO;
import model.dao.UserDAO;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.sql.SQLException;

/**
 * AuthFilter: Bộ lọc kiểm tra xác thực danh tính và phân quyền vai trò người dùng (RBAC).
 * Được khai báo thứ tự chạy ngay sau EncodingFilter trong WEB-INF/web.xml.
 */
public class AuthFilter implements Filter {

    private final UserDAO userDAO = new UserDAO();
    private final NotificationDAO notificationDAO = new NotificationDAO();

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;

        String uri = req.getRequestURI();
        String contextPath = req.getContextPath();
        // Tomcat strips path parameters when resolving the servlet. Authorize that same path;
        // /staff;anything.css must not inherit the public-resource exemption.
        String path = req.getServletPath();
        if (path == null || path.isEmpty()) path = uri.substring(contextPath.length());

        // 1. Bỏ qua kiểm tra đối với các tài nguyên tĩnh công khai (CSS, JS, Fonts, Images)
        if (isStaticResource(path)) {
            chain.doFilter(request, response);
            return;
        }

        // Mọi form POST (kể cả đăng nhập/đăng ký) phải mang CSRF token hợp lệ.
        // Form tải ảnh (multipart) do WorkOrderServlet tự kiểm tra sau khi đọc tệp.
        String contentType = req.getContentType();
        boolean multipart = contentType != null && contentType.toLowerCase().startsWith("multipart/");
        if ("POST".equalsIgnoreCase(req.getMethod()) && !multipart && !CsrfUtil.validateToken(req)) {
            res.sendError(HttpServletResponse.SC_FORBIDDEN, "Mã bảo mật CSRF không hợp lệ.");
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
            // Chưa đăng nhập -> Lưu URL đang truy cập (chống open redirect) và chuyển hướng về trang đăng nhập
            if (!"/".equals(path) && !"/index.jsp".equals(path) && path.startsWith("/") && !path.startsWith("//")) {
                if (session == null) {
                    session = req.getSession(true);
                }
                session.setAttribute("targetUrl", path);
            }
            res.sendRedirect(contextPath + "/auth?action=login");
            return;
        }

        // Kiểm tra trực tiếp từ CSDL xem tài khoản có bị khóa/ngừng hoạt động trong lúc phiên còn sống không
        try {
            currentUser = userDAO.authorizationById(currentUser.getUserId());
        } catch (SQLException e) {
            res.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE, "Không thể xác minh quyền truy cập.");
            return;
        }
        if (currentUser == null || !currentUser.isActive()) {
            session.invalidate();
            res.sendRedirect(contextPath + "/auth?action=login&error=locked");
            return;
        }
        session.setAttribute("currentUser", currentUser);

        // Khởi tạo CSRF Token trong session nếu chưa có
        CsrfUtil.getToken(session);

        // Số thông báo chưa đọc hiển thị trên chuông ở topbar (chỉ cần khi tải trang)
        if ("GET".equalsIgnoreCase(req.getMethod())) {
            req.setAttribute("unreadNotifications", notificationDAO.countUnread(currentUser.getUserId()));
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
     * Xác định xem đường dẫn có thuộc tài nguyên tĩnh công khai (css, js, img) không.
     * Dùng chung cho EncodingFilter.
     */
    static boolean isStaticResource(String path) {
        return path.startsWith("/css/") || path.startsWith("/js/") || path.startsWith("/img/")
                || path.equals("/favicon.ico");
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
        // Cụm quản trị tài khoản (/users):
        // Hồ sơ cá nhân & đổi mật khẩu (profile / updateSelfProfile / changePassword): mọi người dùng đã đăng nhập
        // Quản trị danh sách, tạo, sửa, khóa, phân quyền: CHỈ ADMIN
        if (path.startsWith("/users")) {
            String action = req.getParameter("action");
            if ("profile".equalsIgnoreCase(action)
                    || "updateSelfProfile".equalsIgnoreCase(action)
                    || "changePassword".equalsIgnoreCase(action)) {
                return true;
            }
            return user.hasRole("ADMIN");
        }

        // Cụm vận hành, cấu hình và báo cáo hệ thống: Chỉ ADMIN và MANAGER
        if (path.startsWith("/reports") || path.startsWith("/staff") || path.startsWith("/bays")
                || path.startsWith("/settings")) {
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

        // Cụm đặt lịch & lịch sử đặt lịch: ADMIN, MANAGER, RECEPTIONIST, CUSTOMER (không cho TECHNICIAN)
        if (path.startsWith("/bookings") || path.startsWith("/booking-history")) {
            return user.hasRole("ADMIN") || user.hasRole("MANAGER")
                    || user.hasRole("RECEPTIONIST") || user.hasRole("CUSTOMER");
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

        // Ảnh hiện trạng xe: nhân sự xưởng và khách hàng xem ảnh xe của chính mình (kiểm tra sở hữu trong WorkOrderService)
        if (path.startsWith("/inspections")) {
            if ("GET".equalsIgnoreCase(req.getMethod()) && "photo".equalsIgnoreCase(req.getParameter("action")) && user.hasRole("CUSTOMER")) {
                return true;
            }
            return user.hasRole("ADMIN") || user.hasRole("MANAGER")
                    || user.hasRole("RECEPTIONIST") || user.hasRole("TECHNICIAN");
        }

        // Cụm công việc kỹ thuật xưởng: ADMIN, MANAGER, RECEPTIONIST, TECHNICIAN
        if (path.startsWith("/jobs") || path.startsWith("/quality-checks")) {
            return user.hasRole("ADMIN") || user.hasRole("MANAGER")
                    || user.hasRole("RECEPTIONIST") || user.hasRole("TECHNICIAN");
        }

        // Cụm dịch vụ phát sinh: Nhân sự kỹ thuật tạo yêu cầu, Khách hàng phê duyệt/từ chối trên xe của mình
        if (path.startsWith("/additional-services")) {
            return user.hasRole("ADMIN") || user.hasRole("MANAGER")
                    || user.hasRole("RECEPTIONIST") || user.hasRole("TECHNICIAN") || user.hasRole("CUSTOMER");
        }

        // Nhật ký hoạt động hệ thống: CHỈ ADMIN
        if (path.startsWith("/audit-logs")) {
            return user.hasRole("ADMIN");
        }

        // Các trang chung (/home, /reviews, /notifications)
        return true;
    }
}
