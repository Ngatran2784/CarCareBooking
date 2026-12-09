package controller;

import common.CsrfUtil;
import common.ValidationUtil;
import model.bean.User;
import model.bo.AuditLogService;
import model.dao.PasswordResetDAO;
import model.dao.UserDAO;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller: AuthServlet
 * Xử lý xác thực người dùng: Đăng nhập, Đăng xuất và điều hướng phân quyền.
 * URL Patterns: /auth, /login, /logout
 */
@WebServlet(name = "AuthServlet", urlPatterns = {"/auth", "/login", "/logout"})
public class AuthServlet extends BaseServlet {
    private static final Logger LOGGER = Logger.getLogger(AuthServlet.class.getName());

    private final UserDAO userDAO = new UserDAO();
    private final PasswordResetDAO passwordResetDAO = new PasswordResetDAO();
    private final AuditLogService auditLogService = new AuditLogService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        String path = request.getServletPath();
        String action = request.getParameter("action");

        CsrfUtil.getToken(request.getSession(true));

        // 1. Không cho phép đăng xuất qua GET (chống CSRF logout)
        if ("/logout".equals(path) || "logout".equalsIgnoreCase(action)) {
            response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED, "Vui lòng đăng xuất qua POST với CSRF token hợp lệ.");
            return;
        }

        // 2. Nếu đã đăng nhập thì tự động chuyển hướng vào Trang chủ
        HttpSession session = request.getSession(false);
        if (session != null && session.getAttribute("currentUser") != null) {
            redirect(request, response, "/home");
            return;
        }

        // 3. Xử lý mở giao diện Đăng ký (Register)
        if ("register".equalsIgnoreCase(action)) {
            view(request, response, "auth/register.jsp");
            return;
        }

        // 3b. Quên mật khẩu: mở biểu mẫu yêu cầu đặt lại
        if ("forgot".equalsIgnoreCase(action)) {
            view(request, response, "auth/forgot-password.jsp");
            return;
        }

        // 3c. Mở biểu mẫu đặt mật khẩu mới từ liên kết có token
        if ("reset".equalsIgnoreCase(action)) {
            String token = request.getParameter("token");
            if (!passwordResetDAO.isTokenValid(token)) {
                request.setAttribute("tokenInvalid", true);
            } else {
                request.setAttribute("token", token);
            }
            view(request, response, "auth/reset-password.jsp");
            return;
        }

        // 4. Mặc định mở giao diện Đăng nhập (Login)
        if ("locked".equalsIgnoreCase(request.getParameter("error"))) {
            request.setAttribute("errorMessage", "Tài khoản của bạn đã bị khóa. Vui lòng liên hệ quản trị viên.");
        }
        view(request, response, "auth/login.jsp");
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        String path = request.getServletPath();
        String action = request.getParameter("action");

        if ("/logout".equals(path) || "logout".equalsIgnoreCase(action)) {
            handleLogout(request, response);
            return;
        }

        if ("register".equalsIgnoreCase(action)) {
            handleRegister(request, response);
            return;
        }
        if ("forgot".equalsIgnoreCase(action)) {
            handleForgotPassword(request, response);
            return;
        }
        if ("reset".equalsIgnoreCase(action)) {
            handleResetPassword(request, response);
            return;
        }

        // Xử lý xác thực thông tin đăng nhập
        handleLogin(request, response);
    }

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }

    /**
     * Đăng ký tài khoản khách hàng: kiểm tra dữ liệu, kiểm tra trùng, tạo users + customers.
     */
    private void handleRegister(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String fullName = trim(request.getParameter("fullName")).replaceAll("\\s+", " ");
        String username = trim(request.getParameter("username"));
        String phone = trim(request.getParameter("phone"));
        String email = trim(request.getParameter("email"));
        String password = request.getParameter("password");
        String confirm = request.getParameter("confirmPassword");

        java.util.Map<String, String> errors = new java.util.LinkedHashMap<>();
        if (fullName.length() < 2 || fullName.length() > 100) {
            errors.put("fullName", "Họ và tên phải từ 2 đến 100 ký tự.");
        }
        if (!ValidationUtil.isValidUsername(username)) {
            errors.put("username", "Tên đăng nhập 4-30 ký tự, chỉ gồm chữ, số, dấu chấm hoặc gạch dưới.");
        }
        if (!ValidationUtil.isValidPhone(phone)) {
            errors.put("phone", "Số điện thoại không hợp lệ (bắt đầu bằng 0, gồm 10-11 chữ số).");
        }
        if (!ValidationUtil.isValidEmail(email)) {
            errors.put("email", "Địa chỉ email không hợp lệ.");
        }
        if (!ValidationUtil.isValidPassword(password)) {
            errors.put("password", "Mật khẩu tối thiểu 8 ký tự, gồm ít nhất một chữ cái và một chữ số.");
        } else if (!password.equals(confirm)) {
            errors.put("confirmPassword", "Mật khẩu xác nhận không khớp.");
        }

        if (errors.isEmpty()) {
            if (userDAO.exists("username", username)) errors.put("username", "Tên đăng nhập đã được sử dụng.");
            if (userDAO.exists("email", email)) errors.put("email", "Email đã được đăng ký.");
            if (userDAO.exists("phone", phone)) errors.put("phone", "Số điện thoại đã được đăng ký.");
        }

        if (errors.isEmpty()) {
            int result = userDAO.registerCustomer(username, password, fullName, email, phone, null);
            if (result > 0) {
                User newActor = AuditLogService.actorOf(result, username, "CUSTOMER");
                auditLogService.recordSuccess(request, newActor, "AUTH", "REGISTER", "USER", result,
                        "Đăng ký tài khoản khách hàng: " + username,
                        null,
                        AuditLogService.mapOf("username", username, "fullName", fullName, "email", email, "phone", phone, "role", "CUSTOMER"));
                redirect(request, response, "/auth?action=login&registered=success");
                return;
            }
            if (result == UserDAO.REGISTER_DUPLICATE) {
                errors.put("phone", "Thông tin đã tồn tại trong hệ thống. Vui lòng liên hệ cửa hàng nếu bạn từng sử dụng dịch vụ.");
            } else {
                request.setAttribute("errorMessage", "Không thể tạo tài khoản lúc này. Vui lòng thử lại sau.");
            }
        }

        String regErr = !errors.isEmpty() ? String.join(" ", errors.values()) : "Không thể tạo tài khoản lúc này.";
        auditLogService.recordFailure(request, null, username, "AUTH", "REGISTER", "USER", null,
                "Đăng ký thất bại: " + username, regErr);

        attrs(request, "errors", errors, "fullName", fullName, "username", username, "phone", phone, "email", email);
        view(request, response, "auth/register.jsp");
    }

    /**
     * Yêu cầu đặt lại mật khẩu. Luôn trả về cùng một thông báo để không lộ email có tồn tại hay không.
     * Hệ thống chưa cấu hình gửi email: liên kết được ghi vào log máy chủ, và chỉ hiển thị
     * trực tiếp trên trang khi yêu cầu đến từ chính máy chủ (localhost - môi trường phát triển).
     */
    private void handleForgotPassword(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String email = trim(request.getParameter("email"));
        if (!ValidationUtil.isValidEmail(email)) {
            auditLogService.recordFailure(request, null, email, "AUTH", "PASSWORD_RESET_REQUEST", "USER", null,
                    "Yêu cầu đặt lại mật khẩu", "Email không hợp lệ.");
            request.setAttribute("errorMessage", "Vui lòng nhập địa chỉ email hợp lệ.");
            request.setAttribute("email", email);
            view(request, response, "auth/forgot-password.jsp");
            return;
        }

        // Chỉ bật liên kết trực tiếp trên máy kiểm thử đã được cấu hình.
        if (!Boolean.getBoolean("carcare.localPasswordReset")
                || !java.net.InetAddress.getByName(request.getRemoteAddr()).isLoopbackAddress()) {
            request.setAttribute("errorMessage", "Vui lòng liên hệ quản trị viên để được hỗ trợ đặt lại mật khẩu.");
            view(request, response, "auth/forgot-password.jsp");
            return;
        }

        User user = userDAO.findActiveByEmail(email);
        if (user != null) {
            String token = passwordResetDAO.createToken(user.getUserId());
            if (token != null) {
                auditLogService.recordSuccess(request, user, "AUTH", "PASSWORD_RESET_REQUEST", "USER",
                        user.getUserId(), "Tạo yêu cầu đặt lại mật khẩu",
                        null, AuditLogService.mapOf("tokenIssued", true));
                response.setHeader("Cache-Control", "no-store");
                request.setAttribute("resetLink", request.getContextPath() + "/auth?action=reset&token=" + token);
            }
        }
        request.setAttribute("sent", true);
        request.setAttribute("ttlMinutes", PasswordResetDAO.TOKEN_TTL_MINUTES);
        view(request, response, "auth/forgot-password.jsp");
    }

    /**
     * Đặt mật khẩu mới bằng token dùng một lần.
     */
    private void handleResetPassword(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String token = request.getParameter("token");
        String password = request.getParameter("password");
        String confirm = request.getParameter("confirmPassword");

        if (!passwordResetDAO.isTokenValid(token)) {
            auditLogService.recordFailure(request, null, null, "AUTH", "PASSWORD_RESET", "USER", null,
                    "Đặt lại mật khẩu bằng liên kết", "Token đặt lại mật khẩu không hợp lệ hoặc đã hết hạn.");
            request.setAttribute("tokenInvalid", true);
            view(request, response, "auth/reset-password.jsp");
            return;
        }
        if (!ValidationUtil.isValidPassword(password)) {
            request.setAttribute("errorMessage", "Mật khẩu tối thiểu 8 ký tự, gồm ít nhất một chữ cái và một chữ số.");
        } else if (!password.equals(confirm)) {
            request.setAttribute("errorMessage", "Mật khẩu xác nhận không khớp.");
        } else if (passwordResetDAO.resetPassword(token, password)) {
            auditLogService.recordSuccess(request, null, "AUTH", "PASSWORD_RESET", "USER", null,
                    "Đặt lại mật khẩu mới thành công", null, AuditLogService.mapOf("resetViaToken", true));
            redirect(request, response, "/auth?action=login&reset=success");
            return;
        } else {
            auditLogService.recordFailure(request, null, null, "AUTH", "PASSWORD_RESET", "USER", null,
                    "Đặt lại mật khẩu bằng liên kết", "Token không hợp lệ hoặc đã được sử dụng.");
            request.setAttribute("tokenInvalid", true);
            view(request, response, "auth/reset-password.jsp");
            return;
        }
        request.setAttribute("token", token);
        view(request, response, "auth/reset-password.jsp");
    }

    /**
     * Quy trình xác thực đăng nhập an toàn:
     * - Kiểm tra dữ liệu đầu vào
     * - Xác thực mật khẩu qua BCrypt
     * - Kiểm tra trạng thái khóa (LOCKED) / kích hoạt (ACTIVE)
     * - Chống session fixation (làm mới session ID)
     * - Lưu thông tin định danh vào session và chuyển hướng đúng vai trò
     */
    /** Hiển thị lại trang đăng nhập kèm lỗi, giữ tên đăng nhập đã nhập. */
    private void loginError(HttpServletRequest request, HttpServletResponse response, String message, String username)
            throws ServletException, IOException {
        request.setAttribute("errorMessage", message);
        request.setAttribute("username", username);
        view(request, response, "auth/login.jsp");
    }

    private void handleLogin(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        String usernameOrEmail = request.getParameter("username");
        String password = request.getParameter("password");

        // Validate đầu vào
        if (usernameOrEmail == null || usernameOrEmail.trim().isEmpty() || password == null || password.isEmpty()) {
            auditLogService.recordFailure(request, null, usernameOrEmail != null ? usernameOrEmail.trim() : null,
                    "AUTH", "LOGIN_FAILED", "USER", null, "Đăng nhập thiếu thông tin", "Thiếu tên đăng nhập hoặc mật khẩu.");
            loginError(request, response, "Vui lòng nhập đầy đủ tên đăng nhập và mật khẩu.", usernameOrEmail != null ? usernameOrEmail.trim() : "");
            return;
        }

        usernameOrEmail = usernameOrEmail.trim();

        // Kiểm tra từ cơ sở dữ liệu qua UserDAO (phân biệt lỗi kết nối CSDL với sai thông tin đăng nhập)
        User user;
        try {
            user = userDAO.authenticateStrictly(usernameOrEmail, password);
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "[AuthServlet] Database error during login", e);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            loginError(request, response, "Hệ thống đang gặp sự cố kết nối cơ sở dữ liệu. Vui lòng thử lại sau.", usernameOrEmail);
            return;
        }

        if (user == null) {
            auditLogService.recordFailure(request, null, usernameOrEmail, "AUTH", "LOGIN_FAILED", "USER", null,
                    "Đăng nhập thất bại: " + usernameOrEmail, "Tên đăng nhập hoặc mật khẩu không chính xác.");
            // Thông báo lỗi chung, bảo mật danh tính (không tiết lộ tên đăng nhập tồn tại hay không)
            loginError(request, response, "Tên đăng nhập hoặc mật khẩu không chính xác.", usernameOrEmail);
            return;
        }

        // Kiểm tra trạng thái tài khoản
        if (user.isLocked()) {
            auditLogService.recordFailure(request, user, user.getUsername(), "AUTH", "LOGIN_FAILED", "USER", user.getUserId(),
                    "Tài khoản đang bị khóa: " + user.getUsername(), "Tài khoản đang ở trạng thái LOCKED.");
            loginError(request, response, "Tài khoản của bạn đã bị khóa. Vui lòng liên hệ quản trị viên.", usernameOrEmail);
            return;
        }

        if (!user.isActive()) {
            auditLogService.recordFailure(request, user, user.getUsername(), "AUTH", "LOGIN_FAILED", "USER", user.getUserId(),
                    "Tài khoản chưa kích hoạt: " + user.getUsername(), "Tài khoản có trạng thái " + user.getStatus());
            loginError(request, response, "Tài khoản chưa được kích hoạt hoặc đã tạm ngưng hoạt động.", usernameOrEmail);
            return;
        }

        // Chống Session Fixation: Hủy session cũ và tạo session mới
        HttpSession oldSession = request.getSession(false);
        String targetUrl = null;
        if (oldSession != null) {
            targetUrl = (String) oldSession.getAttribute("targetUrl");
            oldSession.invalidate();
        }

        HttpSession newSession = request.getSession(true);
        newSession.setAttribute("currentUser", user);
        newSession.setAttribute("userId", user.getUserId());
        newSession.setAttribute("username", user.getUsername());
        newSession.setAttribute("fullName", user.getFullName());
        newSession.setAttribute("userRole", user.getPrimaryRoleName());

        auditLogService.recordSuccess(request, user, "AUTH", "LOGIN", "USER", user.getUserId(),
                user.getUsername() + " (" + user.getPrimaryRoleName() + ")",
                null, AuditLogService.mapOf("username", user.getUsername(), "role", user.getPrimaryRoleName()));

        // Điều hướng người dùng tới trang trước đó nếu có, hoặc vào trang chủ Dashboard
        if (targetUrl != null && !targetUrl.isBlank() && !targetUrl.contains("login") && !targetUrl.contains("auth")) {
            redirect(request, response, targetUrl);
        } else {
            redirect(request, response, "/home");
        }
    }

    /**
     * Quy trình đăng xuất an toàn: Hủy session và chuyển về trang đăng nhập
     */
    private void handleLogout(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        HttpSession session = request.getSession(false);
        User logoutUser = session != null ? (User) session.getAttribute("currentUser") : null;
        if (logoutUser != null) {
            auditLogService.recordSuccess(request, logoutUser, "AUTH", "LOGOUT", "USER",
                    logoutUser.getUserId(), logoutUser.getUsername() + " đăng xuất", null, null);
        }
        if (session != null) {
            session.invalidate();
        }
        redirect(request, response, "/auth?action=login&logout=success");
    }
}
