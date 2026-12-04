package com.carcare.controller;

import com.carcare.model.AuditLog;
import com.carcare.model.User;
import com.carcare.service.AuditLogService;
import com.carcare.util.SecurityUtil;
import com.carcare.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Controller: AuditLogServlet
 * Tra cứu, lọc, phân trang, xem chi tiết thay đổi và xuất CSV Nhật ký hoạt động.
 * Chỉ dành cho Quản trị viên (ADMIN). Chỉ đọc (GET) — không cho phép sửa/xóa nhật ký.
 * Mapping: /audit-logs
 */
@WebServlet(name = "AuditLogServlet", urlPatterns = {"/audit-logs"})
public class AuditLogServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private static final int DEFAULT_PAGE_SIZE = 20;

    private AuditLogService auditLogService;

    @Override
    public void init() throws ServletException {
        super.init();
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
        // Bảo vệ hai lớp (ngoài AuthFilter) để chắc chắn chỉ ADMIN mới đọc/xuất nhật ký toàn hệ thống
        if (!currentUser.hasRole("ADMIN")) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            request.getRequestDispatcher("/WEB-INF/views/error/403.jsp").forward(request, response);
            return;
        }

        String action = ValidationUtil.trim(request.getParameter("action"));
        if ("detail".equalsIgnoreCase(action)) {
            handleDetail(request, response);
            return;
        }
        if ("export".equalsIgnoreCase(action)) {
            handleExportCsv(request, response);
            return;
        }

        handleList(request, response);
    }

    /**
     * Chặn mọi yêu cầu ghi/sửa/xóa qua HTTP POST nhằm giữ tính bất biến của dữ liệu truy vết.
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED,
                "Nhật ký hoạt động là dữ liệu bất biến, không hỗ trợ thêm/sửa/xóa trực tiếp.");
    }

    private void handleList(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        AuditLog.Filter filter = buildFilter(request);
        int page = ValidationUtil.parsePositiveInt(request.getParameter("page"), 1);
        int pageSize = Math.min(100, Math.max(10, ValidationUtil.parsePositiveInt(request.getParameter("pageSize"), DEFAULT_PAGE_SIZE)));

        AuditLog.Summary overallSummary = auditLogService.getSummary(new AuditLog.Filter());
        int totalFiltered = auditLogService.countFiltered(filter);
        int totalPages = Math.max(1, (int) Math.ceil((double) totalFiltered / pageSize));
        if (page > totalPages) {
            page = totalPages;
        }

        List<AuditLog> logs = auditLogService.search(filter, page, pageSize);
        List<String> distinctModules = auditLogService.getDistinctModules(false);
        List<String> distinctActions = auditLogService.getDistinctActions(false);

        request.setAttribute("summary", overallSummary);
        request.setAttribute("logs", logs);
        request.setAttribute("totalFiltered", totalFiltered);
        request.setAttribute("currentPage", page);
        request.setAttribute("pageSize", pageSize);
        request.setAttribute("totalPages", totalPages);
        request.setAttribute("distinctModules", distinctModules);
        request.setAttribute("distinctActions", distinctActions);
        request.setAttribute("filterKeyword", filter.getKeyword());
        request.setAttribute("filterRole", filter.getActorRole());
        request.setAttribute("filterModule", filter.getModuleName());
        request.setAttribute("filterAction", filter.getActionName());
        request.setAttribute("filterStatus", filter.getStatus());
        request.setAttribute("filterDateFrom", filter.getDateFrom());
        request.setAttribute("filterDateTo", filter.getDateTo());

        request.getRequestDispatcher("/WEB-INF/views/audit-log/list.jsp").forward(request, response);
    }

    private void handleDetail(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        long auditId = ValidationUtil.parsePositiveLong(request.getParameter("id"), 0L);
        if (auditId <= 0L) {
            response.sendRedirect(request.getContextPath() + "/audit-logs");
            return;
        }
        AuditLog log = auditLogService.getById(auditId);
        if (log == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "Không tìm thấy bản ghi nhật ký hoạt động.");
            return;
        }
        request.setAttribute("auditLog", log);
        request.getRequestDispatcher("/WEB-INF/views/audit-log/detail.jsp").forward(request, response);
    }

    private void handleExportCsv(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        AuditLog.Filter filter = buildFilter(request);
        String filename = "audit-logs-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + ".csv";
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("text/csv; charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=\"" + filename + "\"");
        response.setHeader("X-Content-Type-Options", "nosniff");
        auditLogService.exportCsv(filter, response.getWriter());
    }

    private AuditLog.Filter buildFilter(HttpServletRequest request) {
        AuditLog.Filter filter = new AuditLog.Filter();
        filter.setKeyword(ValidationUtil.trim(request.getParameter("keyword")));
        filter.setActorRole(normalizeUpper(request.getParameter("role")));
        filter.setModuleName(normalizeUpper(request.getParameter("module")));
        filter.setActionName(normalizeUpper(request.getParameter("actionName")));
        filter.setStatus(normalizeUpper(request.getParameter("status")));
        filter.setDateFrom(sanitizeDate(request.getParameter("dateFrom")));
        filter.setDateTo(sanitizeDate(request.getParameter("dateTo")));
        filter.setExcludeSecurityModules(false);
        return filter;
    }

    private static String sanitizeDate(String raw) {
        LocalDate parsed = ValidationUtil.parseDate(raw);
        return parsed == null ? "" : parsed.toString();
    }

    private static String normalizeUpper(String raw) {
        String s = ValidationUtil.trim(raw);
        return s.isEmpty() ? "" : s.toUpperCase(Locale.ROOT);
    }
}
