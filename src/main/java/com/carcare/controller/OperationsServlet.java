package com.carcare.controller;

import com.carcare.dal.OperationsDAO;
import com.carcare.model.User;
import com.carcare.service.AuditLogService;
import com.carcare.util.CsrfUtil;
import com.carcare.util.SecurityUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.time.DateTimeException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Vận hành xưởng:
 * - /staff    : hồ sơ nhân sự, ca làm việc và kỹ năng kỹ thuật viên.
 * - /settings : giờ mở cửa, thời gian đệm, bước khung giờ và ngày nghỉ.
 * Mọi thao tác ghi đều đi qua OperationsDAO.save (transaction) và ghi nhật ký hoạt động.
 */
@WebServlet(name = "OperationsServlet", urlPatterns = {"/staff", "/settings"})
public class OperationsServlet extends HttpServlet {
    private static final String SUCCESS_KEY = "successMessage";

    private final OperationsDAO dao = new OperationsDAO();
    private final AuditLogService auditLogService = new AuditLogService();

    private boolean isStaffPage(HttpServletRequest request) {
        return "/staff".equals(request.getServletPath());
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        SecurityUtil.consumeFlash(request, SUCCESS_KEY);
        boolean staffPage = isStaffPage(request);
        try {
            request.setAttribute("settings", dao.settings());
            List<String> lists = staffPage
                    ? List.of("technicians", "staffProfiles", "services", "shifts", "skills")
                    : List.of("holidays");
            for (String type : lists) {
                request.setAttribute(type, dao.list(type));
            }
            request.setAttribute("ready", true);
        } catch (SQLException e) {
            log("Cannot load operations", e);
            response.setStatus(503);
            request.setAttribute("error", "Không thể tải dữ liệu. Kiểm tra kết nối CSDL và cấu hình bảng operating_settings.");
        }
        String view = staffPage ? "/WEB-INF/views/staff/list.jsp" : "/WEB-INF/views/settings/index.jsp";
        request.getRequestDispatcher(view).forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        User currentUser = SecurityUtil.getCurrentUser(request);
        if (!com.carcare.service.WorkflowAccess.supervisor(currentUser)) {
            response.sendError(403); return;
        }
        if (!CsrfUtil.validateToken(request)) {
            response.sendError(403, "Phiên biểu mẫu không hợp lệ. Vui lòng tải lại trang.");
            return;
        }
        Map<String, String> form = new HashMap<>();
        for (Map.Entry<String, String[]> param : request.getParameterMap().entrySet()) {
            form.put(param.getKey(), param.getValue()[0]);
        }
        User actor = (User) request.getSession().getAttribute("currentUser");

        String error;
        int status;
        try {
            dao.save(form, isStaffPage(request), actor, request);
            SecurityUtil.setFlash(request, SUCCESS_KEY, "Đã lưu thay đổi thành công.");
            response.sendRedirect(request.getContextPath() + request.getServletPath());
            return;
        } catch (DateTimeException e) {
            error = "Ngày hoặc giờ không hợp lệ.";
            status = 400;
            recordFailure(request, actor, form, error);
        } catch (IllegalArgumentException e) {
            error = e.getMessage();
            status = 400;
            recordFailure(request, actor, form, error);
        } catch (SQLException e) {
            recordFailure(request, actor, form, e.getMessage());
            log("Cannot save operations", e);
            error = "Không lưu được dữ liệu. Vui lòng kiểm tra CSDL và thử lại.";
            status = 503;
        }
        // Hiển thị lại trang với lỗi và dữ liệu người dùng vừa nhập
        request.setAttribute("error", error);
        request.setAttribute("form", form);
        response.setStatus(status);
        doGet(request, response);
    }

    private void recordFailure(HttpServletRequest request, User actor, Map<String, String> form, String reason) {
        auditLogService.recordFailure(request, actor, actor != null ? actor.getUsername() : null, "OPERATIONS",
                form.getOrDefault("action", "OPS_SAVE").toUpperCase(), isStaffPage(request) ? "STAFF" : "SETTINGS",
                form.get("id"), null, reason);
    }
}
