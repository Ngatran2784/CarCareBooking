package controller;

import common.ValidationUtil;
import model.bean.AuditLog;
import model.bean.User;
import model.bo.AuditLogService;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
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
public class AuditLogServlet extends BaseServlet {
    private static final int DEFAULT_PAGE_SIZE = 20;

    private final AuditLogService auditLogService = new AuditLogService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User currentUser = currentUser(request);
        // Bảo vệ hai lớp (ngoài AuthFilter) để chắc chắn chỉ ADMIN mới đọc/xuất nhật ký toàn hệ thống
        if (!currentUser.hasRole("ADMIN")) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            view(request, response, "error/403.jsp");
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

        attrs(request, "summary", overallSummary, "logs", logs, "totalFiltered", totalFiltered, "currentPage", page,
                "pageSize", pageSize, "totalPages", totalPages, "distinctModules", distinctModules,
                "distinctActions", distinctActions, "filterKeyword", filter.getKeyword(), "filterRole", filter.getActorRole(),
                "filterModule", filter.getModuleName(), "filterAction", filter.getActionName(),
                "filterStatus", filter.getStatus(), "filterDateFrom", filter.getDateFrom(),
                "filterDateTo", filter.getDateTo());

        view(request, response, "audit-log/list.jsp");
    }

    private void handleDetail(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        long auditId = ValidationUtil.parsePositiveLong(request.getParameter("id"), 0L);
        if (auditId <= 0L) {
            redirect(request, response, "/audit-logs");
            return;
        }
        AuditLog log = auditLogService.getById(auditId);
        if (log == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "Không tìm thấy bản ghi nhật ký hoạt động.");
            return;
        }
        request.setAttribute("auditLog", log);
        view(request, response, "audit-log/detail.jsp");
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
