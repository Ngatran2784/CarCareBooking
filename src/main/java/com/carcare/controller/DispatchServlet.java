package com.carcare.controller;

import com.carcare.dal.BookingDAO;
import com.carcare.dal.CustomerDAO;
import com.carcare.dal.NotificationDAO;
import com.carcare.dal.VehicleDAO;
import com.carcare.model.Booking;
import com.carcare.model.User;
import com.carcare.service.AuditLogService;
import com.carcare.service.DispatchService;
import com.carcare.util.CsrfUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Controller: DispatchServlet
 * Bảng điều phối khoang/cầu dịch vụ và phân công kỹ thuật viên từ dữ liệu SQL Server thực tế.
 */
@WebServlet(name = "DispatchServlet", urlPatterns = {"/dispatch"})
public class DispatchServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    private final DispatchService dispatchService = new DispatchService();
    private final BookingDAO bookingDAO = new BookingDAO();
    private final NotificationDAO notificationDAO = new NotificationDAO();
    private final CustomerDAO customerDAO = new CustomerDAO();
    private final VehicleDAO vehicleDAO = new VehicleDAO();
    private final AuditLogService auditLogService = new AuditLogService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        User currentUser = session != null ? (User) session.getAttribute("currentUser") : null;
        if (currentUser == null || !(currentUser.hasRole("ADMIN") || currentUser.hasRole("MANAGER") || currentUser.hasRole("RECEPTIONIST"))) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        // Pull flash messages
        if (session != null) {
            request.setAttribute("successMessage", session.getAttribute("dispatchSuccess"));
            request.setAttribute("errorMessage", session.getAttribute("dispatchError"));
            session.removeAttribute("dispatchSuccess");
            session.removeAttribute("dispatchError");
        }

        String action = request.getParameter("action");
        String bookingIdParam = request.getParameter("bookingId");
        if ("assign".equalsIgnoreCase(action) || (bookingIdParam != null && !bookingIdParam.isBlank())) {
            showAssignmentDetail(request, response, bookingIdParam);
            return;
        }

        LocalDate selectedDate = LocalDate.now();
        String dateParam = request.getParameter("date");
        boolean filterByDate = false;
        if (dateParam != null && !dateParam.isBlank()) {
            try {
                selectedDate = LocalDate.parse(dateParam.trim());
                filterByDate = true;
            } catch (DateTimeParseException ignored) {}
        }

        List<Map<String, Object>> bays = dispatchService.getLiveBaysOverview();
        // Đếm số khoang theo trạng thái thực tế để hiển thị trên thẻ tổng quan
        long availCount = 0;
        long occCount = 0;
        long maintCount = 0;
        for (Map<String, Object> bay : bays) {
            Object status = bay.get("effectiveStatus");
            if ("AVAILABLE".equals(status)) {
                availCount++;
            } else if ("OCCUPIED".equals(status)) {
                occCount++;
            } else if ("MAINTENANCE".equals(status)) {
                maintCount++;
            }
        }

        request.setAttribute("bays", bays);
        request.setAttribute("availBayCount", availCount);
        request.setAttribute("occupiedBayCount", occCount);
        request.setAttribute("maintenanceBayCount", maintCount);
        request.setAttribute("bookings", dispatchService.getDispatchableBookings(filterByDate ? selectedDate : null));
        request.setAttribute("dayAssignments", dispatchService.getAssignmentsForDate(selectedDate));
        request.setAttribute("technicians", dispatchService.getActiveTechnicians());
        request.setAttribute("selectedDate", selectedDate.toString());
        request.setAttribute("filterByDate", filterByDate);
        request.setAttribute("pageTitle", "Bảng điều phối xưởng - CarCareBooking");
        request.getRequestDispatcher("/WEB-INF/views/dispatch/schedule.jsp").forward(request, response);
    }

    private void showAssignmentDetail(HttpServletRequest request, HttpServletResponse response, String bookingIdParam)
            throws ServletException, IOException {
        int bookingId;
        try {
            bookingId = Integer.parseInt(bookingIdParam.trim());
        } catch (RuntimeException e) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        Booking booking = bookingDAO.findById(bookingId);
        if (booking == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        booking.setCustomer(customerDAO.findById(booking.getCustomerId()));
        booking.setVehicle(vehicleDAO.findById(booking.getVehicleId()));

        List<BookingDAO.StageWindow> stages = dispatchService.getStagesForBooking(bookingId);
        List<Map<String, Object>> assignments = dispatchService.getAssignmentsByBooking(bookingId);
        List<Map<String, Object>> bays = dispatchService.getLiveBaysOverview();
        List<Map<String, Object>> technicians = dispatchService.getActiveTechnicians();

        DateTimeFormatter dtFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
        List<Map<String, Object>> stageModels = new ArrayList<>();
        for (int i = 0; i < stages.size(); i++) {
            BookingDAO.StageWindow st = stages.get(i);
            Map<String, Object> m = new java.util.LinkedHashMap<>();
            m.put("index", i + 1);
            m.put("bayType", st.bayType());
            m.put("startIso", st.start().format(dtFmt));
            m.put("endIso", st.end().format(dtFmt));
            m.put("startDisplay", st.start().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")));
            m.put("endDisplay", st.end().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")));
            m.put("durationMinutes", st.durationMinutes());
            StringBuilder csv = new StringBuilder();
            for (int j = 0; j < st.serviceIds().size(); j++) {
                if (j > 0) csv.append(",");
                csv.append(st.serviceIds().get(j));
            }
            m.put("serviceIdsCsv", csv.toString());
            stageModels.add(m);
        }

        try (java.sql.Connection c = com.carcare.dal.DBContext.getConnection()) {
            request.setAttribute("canDispatch", java.util.Set.of("CONFIRMED", "CHECKED_IN", "IN_PROGRESS").contains(booking.getStatus())
                    && com.carcare.dal.JobDAO.rows(c, "SELECT job_id FROM job_cards WHERE booking_id=? AND status IN ('QC_PENDING','QC_PASSED','DONE')", bookingId).isEmpty());
        } catch (java.sql.SQLException e) {
            throw new ServletException("Không xác minh được trạng thái điều phối", e);
        }
        request.setAttribute("booking", booking);
        request.setAttribute("stages", stageModels);
        request.setAttribute("assignments", assignments);
        request.setAttribute("bays", bays);
        request.setAttribute("technicians", technicians);
        request.setAttribute("pageTitle", "Điều phối lịch hẹn " + booking.getBookingCode() + " - CarCareBooking");
        request.getRequestDispatcher("/WEB-INF/views/dispatch/assignment.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        User currentUser = session != null ? (User) session.getAttribute("currentUser") : null;
        if (currentUser == null || !(currentUser.hasRole("ADMIN") || currentUser.hasRole("MANAGER") || currentUser.hasRole("RECEPTIONIST"))) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (!CsrfUtil.validateToken(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        String action = request.getParameter("action");
        String bookingIdParam = request.getParameter("bookingId");
        int bookingId;
        try {
            bookingId = Integer.parseInt(bookingIdParam.trim());
        } catch (RuntimeException e) {
            session.setAttribute("dispatchError", "Mã lịch hẹn không hợp lệ.");
            response.sendRedirect(request.getContextPath() + "/dispatch");
            return;
        }

        if ("autoAssign".equalsIgnoreCase(action)) {
            String err = dispatchService.autoAssignBooking(bookingId, currentUser.getUserId());
            if (err != null) {
                auditLogService.recordFailure(request, currentUser, currentUser.getUsername(),
                        "DISPATCH", "DISPATCH_AUTO", "BOOKING", bookingId, "Booking #" + bookingId, err);
                session.setAttribute("dispatchError", err);
            } else {
                List<Map<String, Object>> assigned = dispatchService.getAssignmentsByBooking(bookingId);
                auditLogService.recordSuccess(request, currentUser, "DISPATCH", "DISPATCH_AUTO", "BOOKING",
                        bookingId, "Tự động điều phối Booking #" + bookingId, null,
                        AuditLogService.mapOf("bookingId", bookingId, "stageCount", assigned != null ? assigned.size() : 0));
                notificationDAO.notifyAssignedTechniciansByBookingId(bookingId,
                        "Phân công công việc mới (Booking #" + bookingId + ")",
                        "Bạn vừa được điều phối tự động cho lịch hẹn #" + bookingId + ". Vui lòng kiểm tra lịch trình.");
                notificationDAO.notifyCustomerByBookingId(bookingId,
                        "Lịch hẹn #" + bookingId + " đã được sắp xếp kỹ thuật viên",
                        "Xưởng đã bố trí khoang và kỹ thuật viên sẵn sàng phục vụ lịch hẹn của bạn.");
                session.setAttribute("dispatchSuccess", "Đã tự động điều phối khoang và kỹ thuật viên cho toàn bộ công đoạn!");
            }
            response.sendRedirect(request.getContextPath() + "/dispatch?action=assign&bookingId=" + bookingId);
            return;
        }

        if ("assign".equalsIgnoreCase(action) || "reassign".equalsIgnoreCase(action)) {
            String auditAction = "reassign".equalsIgnoreCase(action) ? "DISPATCH_REASSIGN" : "DISPATCH_ASSIGN";
            try {
                int bayId = Integer.parseInt(request.getParameter("bayId").trim());
                int techId = Integer.parseInt(request.getParameter("technicianId").trim());
                LocalDateTime startTime = LocalDateTime.parse(request.getParameter("startTime").trim());
                LocalDateTime endTime = LocalDateTime.parse(request.getParameter("endTime").trim());
                String stageBayType = request.getParameter("stageBayType");
                List<Integer> stageServiceIds = parseCsvIds(request.getParameter("stageServiceIds"));

                Map<String, Object> oldAssignmentSnapshot = null;
                String err;
                if ("reassign".equalsIgnoreCase(action)) {
                    int assignmentId = Integer.parseInt(request.getParameter("assignmentId").trim());
                    for (Map<String, Object> row : dispatchService.getAssignmentsByBooking(bookingId)) {
                        if (Integer.valueOf(assignmentId).equals(row.get("assignmentId"))) {
                            oldAssignmentSnapshot = AuditLogService.mapOf(
                                    "assignmentId", assignmentId,
                                    "bayId", row.get("bayId"),
                                    "bayName", row.get("bayName"),
                                    "technicianId", row.get("technicianId"),
                                    "technicianName", row.get("techName"),
                                    "startTime", String.valueOf(row.get("startTime")),
                                    "endTime", String.valueOf(row.get("estimatedEndTime"))
                            );
                            break;
                        }
                    }
                    err = dispatchService.reassignStage(
                            bookingId, assignmentId, bayId, techId, startTime, endTime,
                            stageBayType, stageServiceIds, currentUser.getUserId());
                } else {
                    err = dispatchService.assignStage(
                            bookingId, bayId, techId, startTime, endTime,
                            stageBayType, stageServiceIds, currentUser.getUserId());
                }

                if (err != null) {
                    auditLogService.recordFailure(request, currentUser, currentUser.getUsername(),
                            "DISPATCH", auditAction, "BOOKING", bookingId, "Booking #" + bookingId, err);
                    session.setAttribute("dispatchError", err);
                } else {
                    auditLogService.recordSuccess(request, currentUser, "DISPATCH", auditAction, "BOOKING",
                            bookingId, "Điều phối Booking #" + bookingId + " (" + stageBayType + ")",
                            oldAssignmentSnapshot,
                            AuditLogService.mapOf("bookingId", bookingId, "bayId", bayId, "technicianId", techId,
                                    "startTime", startTime.toString(), "endTime", endTime.toString(),
                                    "stageBayType", stageBayType, "serviceIds", stageServiceIds));
                    notificationDAO.notifyStaffByStaffId(techId,
                            ("reassign".equalsIgnoreCase(action) ? "Cập nhật điều phối" : "Phân công mới") + " (Booking #" + bookingId + ")",
                            "Bạn được phân công vào khoang #" + bayId + " khung giờ " + startTime.format(DateTimeFormatter.ofPattern("dd/MM HH:mm")) + ".");
                    session.setAttribute("dispatchSuccess",
                            "reassign".equalsIgnoreCase(action)
                                    ? "Chuyển đổi khoang và kỹ thuật viên thành công!"
                                    : "Phân công khoang và kỹ thuật viên thành công!");
                }
            } catch (RuntimeException e) {
                auditLogService.recordFailure(request, currentUser, currentUser.getUsername(),
                        "DISPATCH", auditAction, "BOOKING", bookingId, "Booking #" + bookingId,
                        "Dữ liệu khoang, kỹ thuật viên hoặc khung giờ không hợp lệ.");
                session.setAttribute("dispatchError", "Dữ liệu khoang, kỹ thuật viên hoặc khung giờ không hợp lệ.");
            }
            response.sendRedirect(request.getContextPath() + "/dispatch?action=assign&bookingId=" + bookingId);
            return;
        }

        response.sendRedirect(request.getContextPath() + "/dispatch");
    }

    private List<Integer> parseCsvIds(String csv) {
        List<Integer> ids = new ArrayList<>();
        if (csv == null || csv.isBlank()) return ids;
        for (String part : csv.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                try { ids.add(Integer.parseInt(trimmed)); } catch (NumberFormatException ignored) {}
            }
        }
        return ids;
    }
}
