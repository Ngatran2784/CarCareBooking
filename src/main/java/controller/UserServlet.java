package controller;

import common.SecurityUtil;
import common.ValidationUtil;
import model.bean.Role;
import model.bean.User;
import model.bo.AuditLogService;
import model.dao.UserDAO;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Objects;
import java.util.Set;

/**
 * Tài khoản người dùng.
 * - Hồ sơ cá nhân và đổi mật khẩu (?action=profile): mọi người dùng đã đăng nhập.
 * - Quản trị tài khoản (tìm kiếm, tạo, sửa, khóa/mở khóa, phân quyền): chỉ ADMIN.
 */
@WebServlet(name = "UserServlet", urlPatterns = {"/users"})
public class UserServlet extends BaseServlet {
    private static final Set<String> ALLOWED_STATUSES = Set.of("ACTIVE", "INACTIVE", "LOCKED");

    private final UserDAO userDAO = new UserDAO();
    private final AuditLogService auditLogService = new AuditLogService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User user = currentUser(request);
        SecurityUtil.consumeFlash(request, "successMessage", "errorMessage");
        String action = action(request, "list");

        if (action.equals("profile")) {
            User fresh = userDAO.findById(user.getUserId());
            request.setAttribute("profileUser", fresh != null ? fresh : user);
            request.setAttribute("pageTitle", "Hồ sơ cá nhân & Đổi mật khẩu - CarCareBooking");
            view(request, response, "user/profile.jsp");
            return;
        }
        if (!user.hasRole("ADMIN")) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        if (action.equals("form") || action.equals("create") || action.equals("edit")) {
            User target = null;
            if (!ValidationUtil.trim(request.getParameter("id")).isEmpty()) {
                target = userDAO.findById(intParam(request, "id"));
                if (target == null) {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND);
                    return;
                }
            }
            showForm(request, response, target, null);
            return;
        }

        String keyword = request.getParameter("keyword");
        String role = request.getParameter("role");
        String status = request.getParameter("status");
        attrs(request, "users", userDAO.findFiltered(keyword, role, status), "roles", userDAO.findAllRoles(),
                "keyword", keyword, "selectedRole", role, "selectedStatus", status,
                "pageTitle", "Quản lý tài khoản người dùng - CarCareBooking");
        view(request, response, "user/list.jsp");
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User user = currentUser(request);
        String action = action(request, "");

        if (action.equals("updateselfprofile")) {
            updateOwnProfile(request, response, user);
        } else if (action.equals("changepassword")) {
            changePassword(request, response, user);
        } else if (!user.hasRole("ADMIN")) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
        } else if (action.equals("create")) {
            create(request, response, user);
        } else if (action.equals("update")) {
            update(request, response, user);
        } else if (action.equals("togglestatus")) {
            toggleStatus(request, response, user);
        } else {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
        }
    }

    // ==================== Quản trị tài khoản (ADMIN) ====================

    private void create(HttpServletRequest request, HttpServletResponse response, User admin)
            throws ServletException, IOException {
        String username = ValidationUtil.trim(request.getParameter("username"));
        String fullName = ValidationUtil.trim(request.getParameter("fullName"));
        String email = ValidationUtil.trim(request.getParameter("email"));
        String phone = ValidationUtil.trim(request.getParameter("phone"));
        String password = request.getParameter("password");
        String status = ValidationUtil.trim(request.getParameter("status")).toUpperCase();
        if (status.isEmpty()) status = "ACTIVE";
        int roleId = intParam(request, "roleId");
        String roleName = roleName(roleId);

        String error = validate(username, fullName, email, phone, password,
                request.getParameter("confirmPassword"), roleId, status, null);
        if (error == null) {
            error = userDAO.createUserByAdmin(username, password, fullName, email, phone, roleId, status);
        }
        if (error != null) {
            auditLogService.recordFailure(request, admin, admin.getUsername(),
                    "USER", "USER_CREATE", "USER", null, "Tạo tài khoản: " + username, error);
            // Giữ lại dữ liệu đã nhập để người dùng sửa tiếp
            attrs(request, "formUsername", username, "formFullName", fullName, "formEmail", email, "formPhone", phone,
                    "formRoleId", roleId, "formStatus", status);
            showForm(request, response, null, error);
            return;
        }

        auditLogService.recordSuccess(request, admin, "USER", "USER_CREATE", "USER", null,
                username + " (" + roleName + ")", null,
                AuditLogService.mapOf("username", username, "fullName", fullName, "email", email,
                        "phone", phone, "role", roleName, "status", status));
        SecurityUtil.setFlash(request, "successMessage", "Đã tạo tài khoản [" + username + "] thành công!");
        redirect(request, response, "/users");
    }

    private void update(HttpServletRequest request, HttpServletResponse response, User admin)
            throws ServletException, IOException {
        int targetId = intParam(request, "userId");
        User target = userDAO.findById(targetId);
        if (target == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        String fullName = ValidationUtil.trim(request.getParameter("fullName"));
        String email = ValidationUtil.trim(request.getParameter("email"));
        String phone = ValidationUtil.trim(request.getParameter("phone"));
        String newPassword = request.getParameter("password");
        String status = ValidationUtil.trim(request.getParameter("status")).toUpperCase();
        int roleId = intParam(request, "roleId");
        String newRole = roleName(roleId);
        String oldRole = target.getPrimaryRoleName();
        String auditAction = Objects.equals(oldRole, newRole) ? "USER_UPDATE" : "USER_ROLE_CHANGE";
        boolean demoting = !"ADMIN".equalsIgnoreCase(newRole) || !"ACTIVE".equals(status);

        String error = validate(target.getUsername(), fullName, email, phone, newPassword,
                request.getParameter("confirmPassword"), roleId, status, targetId);
        // ADMIN không được tự khóa / tự hạ quyền, và hệ thống luôn còn ít nhất 1 ADMIN hoạt động
        if (error == null && targetId == admin.getUserId() && demoting) {
            error = !"ACTIVE".equals(status)
                    ? "Không thể tự khóa hoặc vô hiệu hóa tài khoản quản trị đang đăng nhập."
                    : "Không thể tự hạ vai trò của tài khoản quản trị đang đăng nhập.";
        }
        if (error == null && target.hasRole("ADMIN") && demoting && userDAO.countActiveAdminsExcluding(targetId) == 0) {
            error = "Hệ thống phải giữ tối thiểu 1 tài khoản ADMIN đang hoạt động.";
        }
        if (error == null) {
            error = userDAO.updateUserByAdmin(targetId, fullName, email, phone, roleId, status, newPassword);
        }
        if (error != null) {
            auditLogService.recordFailure(request, admin, admin.getUsername(),
                    "USER", auditAction, "USER", targetId, target.getUsername(), error);
            showForm(request, response, target, error);
            return;
        }

        auditLogService.recordSuccess(request, admin, "USER", auditAction, "USER", targetId,
                target.getUsername() + " (" + newRole + ")",
                AuditLogService.mapOf("fullName", target.getFullName(), "email", target.getEmail(),
                        "phone", target.getPhone(), "role", oldRole, "status", target.getStatus()),
                AuditLogService.mapOf("fullName", fullName, "email", email, "phone", phone,
                        "role", newRole, "status", status,
                        "passwordUpdatedByAdmin", newPassword != null && !newPassword.isEmpty()));
        if (targetId == admin.getUserId()) {
            refreshSessionUser(request, targetId);
        }
        SecurityUtil.setFlash(request, "successMessage", "Cập nhật tài khoản [" + target.getUsername() + "] thành công!");
        redirect(request, response, "/users");
    }

    private void toggleStatus(HttpServletRequest request, HttpServletResponse response, User admin)
            throws IOException {
        int targetId = intParam(request, "userId");
        String newStatus = ValidationUtil.trim(request.getParameter("newStatus")).toUpperCase();
        User target = targetId > 0 ? userDAO.findById(targetId) : null;

        String error = null;
        if (targetId <= 0 || !ALLOWED_STATUSES.contains(newStatus)) {
            error = "Yêu cầu thay đổi trạng thái không hợp lệ.";
        } else if (targetId == admin.getUserId()) {
            error = "Không thể tự khóa tài khoản đang đăng nhập.";
        } else if (target == null) {
            error = "Tài khoản không tồn tại.";
        } else if (target.hasRole("ADMIN") && !"ACTIVE".equals(newStatus)
                && userDAO.countActiveAdminsExcluding(targetId) == 0) {
            error = "Không thể khóa tài khoản ADMIN hoạt động cuối cùng.";
        } else if (!userDAO.updateStatus(targetId, newStatus)) {
            error = "Không thể cập nhật trạng thái tài khoản.";
        }

        if (error == null) {
            auditLogService.recordSuccess(request, admin, "USER", "USER_STATUS_CHANGE", "USER", targetId,
                    target.getUsername() + " (" + target.getStatus() + " -> " + newStatus + ")",
                    AuditLogService.mapOf("status", target.getStatus()), AuditLogService.mapOf("status", newStatus));
            SecurityUtil.setFlash(request, "successMessage",
                    "Đã cập nhật trạng thái tài khoản [" + target.getUsername() + "] sang " + newStatus + ".");
        } else {
            if (target != null && targetId != admin.getUserId()) {
                auditLogService.recordFailure(request, admin, admin.getUsername(),
                        "USER", "USER_STATUS_CHANGE", "USER", targetId, target.getUsername(), error);
            }
            SecurityUtil.setFlash(request, "errorMessage", error);
        }
        redirect(request, response, "/users");
    }

    // ==================== Hồ sơ cá nhân (mọi người dùng) ====================

    private void updateOwnProfile(HttpServletRequest request, HttpServletResponse response, User user)
            throws IOException {
        String fullName = ValidationUtil.trim(request.getParameter("fullName"));
        String email = ValidationUtil.trim(request.getParameter("email"));
        String phone = ValidationUtil.trim(request.getParameter("phone"));

        String error;
        if (fullName.length() < 2 || fullName.length() > 100) {
            error = "Họ và tên phải từ 2 đến 100 ký tự.";
        } else if (!ValidationUtil.isValidEmail(email)) {
            error = "Email không đúng định dạng.";
        } else if (!ValidationUtil.isValidPhone(phone)) {
            error = "Số điện thoại phải gồm 10–11 chữ số và bắt đầu bằng số 0.";
        } else if (userDAO.existsExcluding("email", email, user.getUserId())) {
            error = "Email này đã được sử dụng bởi tài khoản khác.";
        } else if (userDAO.existsExcluding("phone", phone, user.getUserId())) {
            error = "Số điện thoại này đã được sử dụng bởi tài khoản khác.";
        } else {
            error = userDAO.updateSelfProfile(user.getUserId(), fullName, email, phone);
            if (error != null) {
                auditLogService.recordFailure(request, user, user.getUsername(),
                        "USER", "SELF_PROFILE_UPDATE", "USER", user.getUserId(), user.getUsername(), error);
            } else {
                auditLogService.recordSuccess(request, user, "USER", "SELF_PROFILE_UPDATE", "USER",
                        user.getUserId(), user.getUsername(),
                        AuditLogService.mapOf("fullName", user.getFullName(), "email", user.getEmail(), "phone", user.getPhone()),
                        AuditLogService.mapOf("fullName", fullName, "email", email, "phone", phone));
                refreshSessionUser(request, user.getUserId());
            }
        }
        flashResult(request, error, "Cập nhật hồ sơ cá nhân thành công!");
        redirect(request, response, "/users?action=profile");
    }

    private void changePassword(HttpServletRequest request, HttpServletResponse response, User user)
            throws IOException {
        String currentPassword = request.getParameter("currentPassword");
        String newPassword = request.getParameter("newPassword");

        String error;
        if (currentPassword == null || currentPassword.isEmpty()) {
            error = "Vui lòng nhập mật khẩu hiện tại.";
        } else if (!ValidationUtil.isValidPassword(newPassword)) {
            error = "Mật khẩu mới tối thiểu 8 ký tự, gồm cả chữ cái và chữ số.";
        } else if (!newPassword.equals(request.getParameter("confirmPassword"))) {
            error = "Mật khẩu xác nhận không khớp.";
        } else {
            error = userDAO.changePasswordWithVerify(user.getUserId(), currentPassword, newPassword);
            if (error != null) {
                auditLogService.recordFailure(request, user, user.getUsername(),
                        "AUTH", "PASSWORD_CHANGE", "USER", user.getUserId(), user.getUsername(), error);
            } else {
                auditLogService.recordSuccess(request, user, "AUTH", "PASSWORD_CHANGE", "USER",
                        user.getUserId(), user.getUsername(), null, AuditLogService.mapOf("passwordChanged", true));
            }
        }
        flashResult(request, error, "Đổi mật khẩu thành công!");
        redirect(request, response, "/users?action=profile");
    }

    // ==================== Tiện ích ====================

    /** Form tạo (editUser = null) hoặc sửa tài khoản. */
    private void showForm(HttpServletRequest request, HttpServletResponse response, User editUser, String error)
            throws ServletException, IOException {
        attrs(request, "roles", userDAO.findAllRoles(), "editUser", editUser, "isEdit", editUser != null,
                "errorMessage", error, "pageTitle", "Quản lý tài khoản - CarCareBooking");
        view(request, response, "user/form.jsp");
    }

    private static void flashResult(HttpServletRequest request, String error, String successMessage) {
        if (error == null) {
            SecurityUtil.setFlash(request, "successMessage", successMessage);
        } else {
            SecurityUtil.setFlash(request, "errorMessage", error);
        }
    }

    private void refreshSessionUser(HttpServletRequest request, int userId) {
        User refreshed = userDAO.findById(userId);
        if (refreshed != null) request.getSession().setAttribute("currentUser", refreshed);
    }

    /** Trả về thông báo lỗi đầu tiên, hoặc null nếu hợp lệ. excludeUserId = null khi tạo mới. */
    private String validate(String username, String fullName, String email, String phone,
                            String password, String confirmPassword, int roleId,
                            String status, Integer excludeUserId) {
        boolean isNew = excludeUserId == null;
        if (isNew && !ValidationUtil.isValidUsername(username)) {
            return "Tên đăng nhập phải từ 4–30 ký tự (chữ cái, chữ số, dấu gạch dưới).";
        }
        if (isNew && userDAO.existsExcluding("username", username, null)) {
            return "Tên đăng nhập đã tồn tại.";
        }
        // Khi sửa, để trống mật khẩu nghĩa là giữ nguyên
        if (isNew || (password != null && !password.isEmpty())) {
            if (!ValidationUtil.isValidPassword(password)) {
                return (isNew ? "Mật khẩu" : "Mật khẩu mới") + " tối thiểu 8 ký tự, gồm ít nhất 1 chữ cái và 1 chữ số.";
            }
            if (!password.equals(confirmPassword)) {
                return "Mật khẩu xác nhận không khớp.";
            }
        }
        if (fullName.length() < 2 || fullName.length() > 100) return "Họ và tên phải từ 2 đến 100 ký tự.";
        if (!ValidationUtil.isValidEmail(email)) return "Địa chỉ email không hợp lệ.";
        if (userDAO.existsExcluding("email", email, excludeUserId)) return "Email đã được sử dụng bởi tài khoản khác.";
        if (!ValidationUtil.isValidPhone(phone)) return "Số điện thoại không hợp lệ (10–11 chữ số, bắt đầu bằng 0).";
        if (userDAO.existsExcluding("phone", phone, excludeUserId)) return "Số điện thoại đã được sử dụng bởi tài khoản khác.";
        if (roleName(roleId) == null) return "Vui lòng chọn vai trò hợp lệ.";
        if (!ALLOWED_STATUSES.contains(status)) return "Trạng thái tài khoản không hợp lệ.";
        return null;
    }

    private String roleName(int roleId) {
        for (Role r : userDAO.findAllRoles()) {
            if (r.getRoleId() == roleId) return r.getRoleName();
        }
        return null;
    }
}
