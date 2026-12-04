package com.carcare.controller;

import com.carcare.dal.UserDAO;
import com.carcare.model.Role;
import com.carcare.model.User;
import com.carcare.service.AuditLogService;
import com.carcare.util.CsrfUtil;
import com.carcare.util.SecurityUtil;
import com.carcare.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Controller: UserServlet
 * - Quản trị tài khoản người dùng (tìm kiếm, lọc, tạo, sửa, khóa/mở khóa, phân quyền): CHỈ ADMIN.
 * - Hồ sơ cá nhân & đổi mật khẩu (?action=profile, POST updateSelfProfile / changePassword): Mọi người dùng đã đăng nhập.
 */
@WebServlet(name = "UserServlet", urlPatterns = {"/users"})
public class UserServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private static final Set<String> ALLOWED_STATUSES = Set.of("ACTIVE", "INACTIVE", "LOCKED");

    private UserDAO userDAO;
    private AuditLogService auditLogService;

    @Override
    public void init() throws ServletException {
        super.init();
        this.userDAO = new UserDAO();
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
        SecurityUtil.consumeFlash(request, "userFlashSuccess", "userFlashError");
        if (request.getAttribute("userFlashSuccess") != null) {
            request.setAttribute("successMessage", request.getAttribute("userFlashSuccess"));
        }
        if (request.getAttribute("userFlashError") != null) {
            request.setAttribute("errorMessage", request.getAttribute("userFlashError"));
        }

        String action = request.getParameter("action");
        if ("profile".equalsIgnoreCase(action)) {
            User fresh = userDAO.findById(currentUser.getUserId());
            request.setAttribute("profileUser", fresh != null ? fresh : currentUser);
            request.setAttribute("pageTitle", "Hồ sơ cá nhân & Đổi mật khẩu - CarCareBooking");
            request.getRequestDispatcher("/WEB-INF/views/user/profile.jsp").forward(request, response);
            return;
        }

        // Các thao tác quản trị tài khoản chỉ dành riêng cho ADMIN
        if (!currentUser.hasRole("ADMIN")) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        if ("form".equalsIgnoreCase(action) || "create".equalsIgnoreCase(action) || "edit".equalsIgnoreCase(action)) {
            List<Role> roles = userDAO.findAllRoles();
            request.setAttribute("roles", roles);
            String idStr = request.getParameter("id");
            if (idStr != null && !idStr.isBlank()) {
                try {
                    int id = Integer.parseInt(idStr.trim());
                    User target = userDAO.findById(id);
                    if (target == null) {
                        response.sendError(HttpServletResponse.SC_NOT_FOUND);
                        return;
                    }
                    request.setAttribute("editUser", target);
                    request.setAttribute("isEdit", true);
                } catch (NumberFormatException e) {
                    response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                    return;
                }
            } else {
                request.setAttribute("isEdit", false);
            }
            request.setAttribute("pageTitle", "Quản lý tài khoản - CarCareBooking");
            request.getRequestDispatcher("/WEB-INF/views/user/form.jsp").forward(request, response);
            return;
        }

        String keyword = request.getParameter("keyword");
        String roleFilter = request.getParameter("role");
        String statusFilter = request.getParameter("status");

        List<User> userList = userDAO.findFiltered(keyword, roleFilter, statusFilter);
        request.setAttribute("users", userList);
        request.setAttribute("roles", userDAO.findAllRoles());
        request.setAttribute("keyword", keyword);
        request.setAttribute("selectedRole", roleFilter);
        request.setAttribute("selectedStatus", statusFilter);
        request.setAttribute("pageTitle", "Quản lý tài khoản người dùng - CarCareBooking");
        request.getRequestDispatcher("/WEB-INF/views/user/list.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        User currentUser = session != null ? (User) session.getAttribute("currentUser") : null;
        if (currentUser == null) {
            response.sendRedirect(request.getContextPath() + "/auth?action=login");
            return;
        }
        if (!CsrfUtil.validateToken(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        String action = request.getParameter("action");
        if ("updateSelfProfile".equalsIgnoreCase(action)) {
            handleUpdateSelfProfile(request, response, session, currentUser);
            return;
        }
        if ("changePassword".equalsIgnoreCase(action)) {
            handleChangePassword(request, response, session, currentUser);
            return;
        }

        // Quản trị tài khoản: CHỈ ADMIN
        if (!currentUser.hasRole("ADMIN")) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        if ("create".equalsIgnoreCase(action)) {
            handleCreateUser(request, response, session, currentUser);
            return;
        }
        if ("update".equalsIgnoreCase(action)) {
            handleUpdateUser(request, response, session, currentUser);
            return;
        }
        if ("toggleStatus".equalsIgnoreCase(action)) {
            handleToggleStatus(request, response, session, currentUser);
            return;
        }

        response.sendError(HttpServletResponse.SC_BAD_REQUEST);
    }

    private void handleCreateUser(HttpServletRequest request, HttpServletResponse response,
                                  HttpSession session, User currentUser)
            throws ServletException, IOException {
        String username = ValidationUtil.trim(request.getParameter("username"));
        String fullName = ValidationUtil.trim(request.getParameter("fullName"));
        String email = ValidationUtil.trim(request.getParameter("email"));
        String phone = ValidationUtil.trim(request.getParameter("phone"));
        String password = request.getParameter("password");
        String confirmPassword = request.getParameter("confirmPassword");
        String status = ValidationUtil.trim(request.getParameter("status")).toUpperCase();
        if (status.isEmpty()) status = "ACTIVE";

        int roleId = ValidationUtil.parseInt(request.getParameter("roleId"), 0);
        String roleName = resolveRoleName(roleId);
        String error = validateUserFields(username, fullName, email, phone, password, confirmPassword, roleId, status, null);

        if (error != null) {
            auditLogService.recordFailure(request, currentUser, currentUser.getUsername(),
                    "USER", "USER_CREATE", "USER", null, "Tạo tài khoản: " + username, error);
            request.setAttribute("errorMessage", error);
            request.setAttribute("roles", userDAO.findAllRoles());
            request.setAttribute("isEdit", false);
            request.setAttribute("formUsername", username);
            request.setAttribute("formFullName", fullName);
            request.setAttribute("formEmail", email);
            request.setAttribute("formPhone", phone);
            request.setAttribute("formRoleId", roleId);
            request.setAttribute("formStatus", status);
            request.getRequestDispatcher("/WEB-INF/views/user/form.jsp").forward(request, response);
            return;
        }

        String dbErr = userDAO.createUserByAdmin(username, password, fullName, email, phone, roleId, status);
        if (dbErr != null) {
            auditLogService.recordFailure(request, currentUser, currentUser.getUsername(),
                    "USER", "USER_CREATE", "USER", null, "Tạo tài khoản: " + username, dbErr);
            request.setAttribute("errorMessage", dbErr);
            request.setAttribute("roles", userDAO.findAllRoles());
            request.setAttribute("isEdit", false);
            request.setAttribute("formUsername", username);
            request.setAttribute("formFullName", fullName);
            request.setAttribute("formEmail", email);
            request.setAttribute("formPhone", phone);
            request.setAttribute("formRoleId", roleId);
            request.setAttribute("formStatus", status);
            request.getRequestDispatcher("/WEB-INF/views/user/form.jsp").forward(request, response);
            return;
        }

        auditLogService.recordSuccess(request, currentUser, "USER", "USER_CREATE", "USER", null,
                username + " (" + roleName + ")", null,
                AuditLogService.mapOf("username", username, "fullName", fullName, "email", email,
                        "phone", phone, "role", roleName, "status", status));
        session.setAttribute("userFlashSuccess", "Đã tạo tài khoản [" + username + "] thành công!");
        response.sendRedirect(request.getContextPath() + "/users");
    }

    private void handleUpdateUser(HttpServletRequest request, HttpServletResponse response,
                                  HttpSession session, User currentUser)
            throws ServletException, IOException {
        int targetUserId = ValidationUtil.parseInt(request.getParameter("userId"), 0);
        User target = userDAO.findById(targetUserId);
        if (target == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        String fullName = ValidationUtil.trim(request.getParameter("fullName"));
        String email = ValidationUtil.trim(request.getParameter("email"));
        String phone = ValidationUtil.trim(request.getParameter("phone"));
        String newPassword = request.getParameter("password");
        String confirmPassword = request.getParameter("confirmPassword");
        String status = ValidationUtil.trim(request.getParameter("status")).toUpperCase();
        int roleId = ValidationUtil.parseInt(request.getParameter("roleId"), 0);

        // Không cho ADMIN tự khóa hoặc tự hạ quyền chính mình, hoặc xóa ADMIN hoạt động cuối cùng
        String targetNewRoleName = resolveRoleName(roleId);
        String error = validateUserFields(target.getUsername(), fullName, email, phone, newPassword, confirmPassword, roleId, status, targetUserId);
        if (error == null && targetUserId == currentUser.getUserId()) {
            if (!"ACTIVE".equals(status)) {
                error = "Không thể tự khóa hoặc vô hiệu hóa tài khoản quản trị đang đăng nhập.";
            } else if (!"ADMIN".equalsIgnoreCase(targetNewRoleName)) {
                error = "Không thể tự hạ vai trò của tài khoản quản trị đang đăng nhập.";
            }
        }
        if (error == null && target.hasRole("ADMIN")
                && (!"ADMIN".equalsIgnoreCase(targetNewRoleName) || !"ACTIVE".equals(status))
                && userDAO.countActiveAdminsExcluding(targetUserId) == 0) {
            error = "Hệ thống phải giữ tối thiểu 1 tài khoản ADMIN đang hoạt động.";
        }

        String oldRole = target.getPrimaryRoleName();
        Map<String, Object> oldSnapshot = AuditLogService.mapOf(
                "fullName", target.getFullName(),
                "email", target.getEmail(),
                "phone", target.getPhone(),
                "role", oldRole,
                "status", target.getStatus()
        );
        String actionName = !Objects.equals(oldRole, targetNewRoleName) ? "USER_ROLE_CHANGE" : "USER_UPDATE";

        if (error != null) {
            auditLogService.recordFailure(request, currentUser, currentUser.getUsername(),
                    "USER", actionName, "USER", targetUserId, target.getUsername(), error);
            request.setAttribute("errorMessage", error);
            request.setAttribute("roles", userDAO.findAllRoles());
            request.setAttribute("editUser", target);
            request.setAttribute("isEdit", true);
            request.getRequestDispatcher("/WEB-INF/views/user/form.jsp").forward(request, response);
            return;
        }

        String dbErr = userDAO.updateUserByAdmin(targetUserId, fullName, email, phone, roleId, status, newPassword);
        if (dbErr != null) {
            auditLogService.recordFailure(request, currentUser, currentUser.getUsername(),
                    "USER", actionName, "USER", targetUserId, target.getUsername(), dbErr);
            request.setAttribute("errorMessage", dbErr);
            request.setAttribute("roles", userDAO.findAllRoles());
            request.setAttribute("editUser", target);
            request.setAttribute("isEdit", true);
            request.getRequestDispatcher("/WEB-INF/views/user/form.jsp").forward(request, response);
            return;
        }

        auditLogService.recordSuccess(request, currentUser, "USER", actionName, "USER", targetUserId,
                target.getUsername() + " (" + targetNewRoleName + ")", oldSnapshot,
                AuditLogService.mapOf("fullName", fullName, "email", email, "phone", phone,
                        "role", targetNewRoleName, "status", status,
                        "passwordUpdatedByAdmin", (newPassword != null && !newPassword.isEmpty())));

        if (targetUserId == currentUser.getUserId()) {
            User refreshed = userDAO.findById(targetUserId);
            if (refreshed != null) session.setAttribute("currentUser", refreshed);
        }

        session.setAttribute("userFlashSuccess", "Cập nhật tài khoản [" + target.getUsername() + "] thành công!");
        response.sendRedirect(request.getContextPath() + "/users");
    }

    private void handleToggleStatus(HttpServletRequest request, HttpServletResponse response,
                                    HttpSession session, User currentUser) throws IOException {
        int targetUserId = ValidationUtil.parseInt(request.getParameter("userId"), 0);
        String newStatus = ValidationUtil.trim(request.getParameter("newStatus")).toUpperCase();
        if (targetUserId <= 0 || !ALLOWED_STATUSES.contains(newStatus)) {
            session.setAttribute("userFlashError", "Yêu cầu thay đổi trạng thái không hợp lệ.");
            response.sendRedirect(request.getContextPath() + "/users");
            return;
        }
        if (targetUserId == currentUser.getUserId()) {
            session.setAttribute("userFlashError", "Không thể tự khóa tài khoản đang đăng nhập.");
            response.sendRedirect(request.getContextPath() + "/users");
            return;
        }
        User target = userDAO.findById(targetUserId);
        if (target == null) {
            session.setAttribute("userFlashError", "Tài khoản không tồn tại.");
            response.sendRedirect(request.getContextPath() + "/users");
            return;
        }
        if (target.hasRole("ADMIN") && !"ACTIVE".equals(newStatus)
                && userDAO.countActiveAdminsExcluding(targetUserId) == 0) {
            String errMsg = "Không thể khóa tài khoản ADMIN hoạt động cuối cùng.";
            auditLogService.recordFailure(request, currentUser, currentUser.getUsername(),
                    "USER", "USER_STATUS_CHANGE", "USER", targetUserId, target.getUsername(), errMsg);
            session.setAttribute("userFlashError", errMsg);
            response.sendRedirect(request.getContextPath() + "/users");
            return;
        }

        String oldStatus = target.getStatus();
        if (userDAO.updateStatus(targetUserId, newStatus)) {
            auditLogService.recordSuccess(request, currentUser, "USER", "USER_STATUS_CHANGE", "USER", targetUserId,
                    target.getUsername() + " (" + oldStatus + " -> " + newStatus + ")",
                    AuditLogService.mapOf("status", oldStatus),
                    AuditLogService.mapOf("status", newStatus));
            session.setAttribute("userFlashSuccess", "Đã cập nhật trạng thái tài khoản [" + target.getUsername() + "] sang " + newStatus + ".");
        } else {
            auditLogService.recordFailure(request, currentUser, currentUser.getUsername(),
                    "USER", "USER_STATUS_CHANGE", "USER", targetUserId, target.getUsername(), "Không thể cập nhật trạng thái tài khoản.");
            session.setAttribute("userFlashError", "Không thể cập nhật trạng thái tài khoản.");
        }
        response.sendRedirect(request.getContextPath() + "/users");
    }

    private void handleUpdateSelfProfile(HttpServletRequest request, HttpServletResponse response,
                                         HttpSession session, User currentUser) throws IOException {
        String fullName = ValidationUtil.trim(request.getParameter("fullName"));
        String email = ValidationUtil.trim(request.getParameter("email"));
        String phone = ValidationUtil.trim(request.getParameter("phone"));

        if (fullName.length() < 2 || fullName.length() > 100) {
            session.setAttribute("userFlashError", "Họ và tên phải từ 2 đến 100 ký tự.");
        } else if (!ValidationUtil.isValidEmail(email)) {
            session.setAttribute("userFlashError", "Email không đúng định dạng.");
        } else if (!ValidationUtil.isValidPhone(phone)) {
            session.setAttribute("userFlashError", "Số điện thoại phải gồm 10–11 chữ số và bắt đầu bằng số 0.");
        } else if (userDAO.existsExcluding("email", email, currentUser.getUserId())) {
            session.setAttribute("userFlashError", "Email này đã được sử dụng bởi tài khoản khác.");
        } else if (userDAO.existsExcluding("phone", phone, currentUser.getUserId())) {
            session.setAttribute("userFlashError", "Số điện thoại này đã được sử dụng bởi tài khoản khác.");
        } else {
            Map<String, Object> oldProfile = AuditLogService.mapOf(
                    "fullName", currentUser.getFullName(),
                    "email", currentUser.getEmail(),
                    "phone", currentUser.getPhone()
            );
            String err = userDAO.updateSelfProfile(currentUser.getUserId(), fullName, email, phone);
            if (err != null) {
                auditLogService.recordFailure(request, currentUser, currentUser.getUsername(),
                        "USER", "SELF_PROFILE_UPDATE", "USER", currentUser.getUserId(), currentUser.getUsername(), err);
                session.setAttribute("userFlashError", err);
            } else {
                auditLogService.recordSuccess(request, currentUser, "USER", "SELF_PROFILE_UPDATE", "USER",
                        currentUser.getUserId(), currentUser.getUsername(), oldProfile,
                        AuditLogService.mapOf("fullName", fullName, "email", email, "phone", phone));
                User refreshed = userDAO.findById(currentUser.getUserId());
                if (refreshed != null) session.setAttribute("currentUser", refreshed);
                session.setAttribute("userFlashSuccess", "Cập nhật hồ sơ cá nhân thành công!");
            }
        }
        response.sendRedirect(request.getContextPath() + "/users?action=profile");
    }

    private void handleChangePassword(HttpServletRequest request, HttpServletResponse response,
                                      HttpSession session, User currentUser) throws IOException {
        String currentPassword = request.getParameter("currentPassword");
        String newPassword = request.getParameter("newPassword");
        String confirmPassword = request.getParameter("confirmPassword");

        if (currentPassword == null || currentPassword.isEmpty()) {
            session.setAttribute("userFlashError", "Vui lòng nhập mật khẩu hiện tại.");
        } else if (!ValidationUtil.isValidPassword(newPassword)) {
            session.setAttribute("userFlashError", "Mật khẩu mới tối thiểu 8 ký tự, gồm cả chữ cái và chữ số.");
        } else if (!newPassword.equals(confirmPassword)) {
            session.setAttribute("userFlashError", "Mật khẩu xác nhận không khớp.");
        } else {
            String err = userDAO.changePasswordWithVerify(currentUser.getUserId(), currentPassword, newPassword);
            if (err != null) {
                auditLogService.recordFailure(request, currentUser, currentUser.getUsername(),
                        "AUTH", "PASSWORD_CHANGE", "USER", currentUser.getUserId(), currentUser.getUsername(), err);
                session.setAttribute("userFlashError", err);
            } else {
                auditLogService.recordSuccess(request, currentUser, "AUTH", "PASSWORD_CHANGE", "USER",
                        currentUser.getUserId(), currentUser.getUsername(), null,
                        AuditLogService.mapOf("passwordChanged", true));
                session.setAttribute("userFlashSuccess", "Đổi mật khẩu thành công!");
            }
        }
        response.sendRedirect(request.getContextPath() + "/users?action=profile");
    }

    private String validateUserFields(String username, String fullName, String email, String phone,
                                      String password, String confirmPassword, int roleId,
                                      String status, Integer excludeUserId) {
        if (excludeUserId == null) {
            if (!ValidationUtil.isValidUsername(username)) {
                return "Tên đăng nhập phải từ 4–30 ký tự (chữ cái, chữ số, dấu gạch dưới).";
            }
            if (userDAO.existsExcluding("username", username, null)) {
                return "Tên đăng nhập đã tồn tại.";
            }
            if (!ValidationUtil.isValidPassword(password)) {
                return "Mật khẩu tối thiểu 8 ký tự, gồm ít nhất 1 chữ cái và 1 chữ số.";
            }
            if (confirmPassword == null || !password.equals(confirmPassword)) {
                return "Mật khẩu xác nhận không khớp.";
            }
        } else if (password != null && !password.isEmpty()) {
            if (!ValidationUtil.isValidPassword(password)) {
                return "Mật khẩu mới tối thiểu 8 ký tự, gồm ít nhất 1 chữ cái và 1 chữ số.";
            }
            if (confirmPassword == null || !password.equals(confirmPassword)) {
                return "Mật khẩu xác nhận không khớp.";
            }
        }
        if (fullName.length() < 2 || fullName.length() > 100) {
            return "Họ và tên phải từ 2 đến 100 ký tự.";
        }
        if (!ValidationUtil.isValidEmail(email)) {
            return "Địa chỉ email không hợp lệ.";
        }
        if (userDAO.existsExcluding("email", email, excludeUserId)) {
            return "Email đã được sử dụng bởi tài khoản khác.";
        }
        if (!ValidationUtil.isValidPhone(phone)) {
            return "Số điện thoại không hợp lệ (10–11 chữ số, bắt đầu bằng 0).";
        }
        if (userDAO.existsExcluding("phone", phone, excludeUserId)) {
            return "Số điện thoại đã được sử dụng bởi tài khoản khác.";
        }
        if (resolveRoleName(roleId) == null) {
            return "Vui lòng chọn vai trò hợp lệ.";
        }
        if (!ALLOWED_STATUSES.contains(status)) {
            return "Trạng thái tài khoản không hợp lệ.";
        }
        return null;
    }

    private String resolveRoleName(int roleId) {
        for (Role r : userDAO.findAllRoles()) {
            if (r.getRoleId() == roleId) return r.getRoleName();
        }
        return null;
    }
}
