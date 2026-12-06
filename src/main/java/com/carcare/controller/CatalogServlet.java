package com.carcare.controller;

import com.carcare.dal.CatalogDAO;
import com.carcare.model.User;
import com.carcare.service.AuditLogService;
import com.carcare.service.CatalogRules;
import com.carcare.util.CsrfUtil;
import com.carcare.util.SecurityUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.DateTimeException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Danh mục dịch vụ (/services) và khoang dịch vụ kèm lịch bảo trì (/bays).
 * Khách hàng chỉ xem bảng giá dịch vụ đang hoạt động; quản trị/quản lý được thêm, sửa, ngừng dùng.
 */
@WebServlet(name = "CatalogServlet", urlPatterns = {"/services", "/bays"})
public class CatalogServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private static final String SUCCESS_KEY = "successMessage";

    private final CatalogDAO dao = new CatalogDAO();
    private final AuditLogService auditLogService = new AuditLogService();

    private boolean isServicePage(HttpServletRequest request) {
        return "/services".equals(request.getServletPath());
    }

    private boolean canManage(HttpServletRequest request) {
        User user = (User) request.getSession().getAttribute("currentUser");
        return user != null && (user.hasRole("ADMIN") || user.hasRole("MANAGER"));
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        boolean servicePage = isServicePage(request);
        boolean manager = canManage(request);
        if (!manager && (request.getParameter("edit") != null || request.getParameter("maintenanceEdit") != null)) {
            response.sendError(403);
            return;
        }
        SecurityUtil.consumeFlash(request, SUCCESS_KEY);
        try {
            String listType = servicePage ? (manager ? "services" : "activeServices") : "bays";
            List<Map<String, Object>> items = dao.list(listType);
            request.setAttribute("items", items);

            // Lịch sử giá (dịch vụ) hoặc lịch bảo trì (khoang); khách hàng không xem lịch sử giá
            List<Map<String, Object>> details = (servicePage && !manager)
                    ? List.of()
                    : dao.list(servicePage ? "prices" : "maintenance");
            request.setAttribute("details", details);

            // Mở form sửa khi có ?edit=id (trừ khi đang hiển thị lại form lỗi sau POST)
            if (request.getAttribute("form") == null && request.getParameter("edit") != null) {
                int id = CatalogRules.id(request.getParameter("edit"));
                request.setAttribute("form", toForm(items, id, servicePage ? "service_id" : "bay_id"));
            }
            if (!servicePage && request.getAttribute("maintenanceForm") == null && request.getParameter("maintenanceEdit") != null) {
                int id = CatalogRules.id(request.getParameter("maintenanceEdit"));
                request.setAttribute("maintenanceForm", toForm(details, id, "maintenance_id"));
            }
            request.setAttribute("ready", true);
        } catch (IllegalArgumentException e) {
            response.setStatus(400);
            request.setAttribute("error", e.getMessage());
        } catch (SQLException e) {
            log("Cannot load catalogue", e);
            response.setStatus(503);
            request.setAttribute("error", "Không tải được dữ liệu. Kiểm tra kết nối CSDL và cấu trúc bảng dịch vụ/khoang.");
        }
        String view = servicePage ? "/WEB-INF/views/service/list.jsp" : "/WEB-INF/views/bay/list.jsp";
        request.getRequestDispatcher(view).forward(request, response);
    }

    /** Tìm dòng có khóa = id và chuyển thành Map chuỗi để đổ vào form sửa. */
    private Map<String, String> toForm(List<Map<String, Object>> rows, int id, String key) {
        for (Map<String, Object> row : rows) {
            if (((Number) row.get(key)).intValue() != id) {
                continue;
            }
            Map<String, String> form = new HashMap<>();
            for (Map.Entry<String, Object> column : row.entrySet()) {
                form.put(column.getKey(), column.getValue() == null ? "" : column.getValue().toString());
            }
            form.put("id", String.valueOf(id));
            if (form.containsKey("start_time")) {
                // Ô nhập datetime-local cần dạng yyyy-MM-ddTHH:mm
                form.put("start_time", toDateTimeLocal(row.get("start_time"), form.get("start_time")));
                form.put("end_time", toDateTimeLocal(row.get("end_time"), form.get("end_time")));
            }
            return form;
        }
        throw new IllegalArgumentException("Dữ liệu cần sửa không tồn tại.");
    }

    private static String toDateTimeLocal(Object value, String text) {
        if (value instanceof Timestamp timestamp) {
            return timestamp.toLocalDateTime().toString();
        }
        return text.replace(' ', 'T');
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        if (!canManage(request)) {
            response.sendError(403);
            return;
        }
        if (!CsrfUtil.validateToken(request)) {
            response.sendError(403, "Vui lòng tải lại biểu mẫu.");
            return;
        }
        Map<String, String> form = new HashMap<>();
        for (Map.Entry<String, String[]> param : request.getParameterMap().entrySet()) {
            form.put(param.getKey(), param.getValue()[0]);
        }
        User actor = (User) request.getSession().getAttribute("currentUser");

        try {
            dao.save(form, isServicePage(request), actor.getUserId(), actor, request);
            SecurityUtil.setFlash(request, SUCCESS_KEY, "Đã lưu thay đổi thành công.");
            response.sendRedirect(request.getContextPath() + request.getServletPath());
            return;
        } catch (DateTimeException e) {
            recordFailure(request, actor, form, "Ngày giờ bảo trì không hợp lệ.");
            response.setStatus(400);
            request.setAttribute("error", "Ngày giờ bảo trì không hợp lệ.");
        } catch (IllegalArgumentException e) {
            recordFailure(request, actor, form, e.getMessage());
            response.setStatus(400);
            request.setAttribute("error", e.getMessage());
        } catch (SQLException e) {
            log("Cannot save catalogue", e);
            recordFailure(request, actor, form, e.getMessage());
            // SQLState 23xxx: vi phạm ràng buộc (đang được sử dụng hoặc trùng dữ liệu)
            boolean constraintViolation = e.getSQLState() != null && e.getSQLState().startsWith("23");
            response.setStatus(constraintViolation ? 400 : 503);
            request.setAttribute("error", constraintViolation
                    ? "Dữ liệu đang được sử dụng hoặc bị trùng. Vui lòng tải lại trang và kiểm tra."
                    : "Không lưu được dữ liệu. Vui lòng kiểm tra kết nối CSDL và thử lại.");
        }
        // Hiển thị lại đúng form vừa gửi kèm dữ liệu người dùng đã nhập
        request.setAttribute("maintenance".equals(form.get("action")) ? "maintenanceForm" : "form", form);
        doGet(request, response);
    }

    private void recordFailure(HttpServletRequest request, User actor, Map<String, String> form, String reason) {
        String module = isServicePage(request) ? "SERVICE" : "BAY";
        auditLogService.recordFailure(request, actor, actor.getUsername(), module,
                form.getOrDefault("action", "CATALOG_SAVE").toUpperCase(), module, form.get("id"),
                form.getOrDefault("service_name", form.get("bay_name")), reason);
    }
}
