package com.carcare.controller;

import com.carcare.dal.BookingDAO;
import com.carcare.dal.BookingHistoryDAO;
import com.carcare.dal.CustomerDAO;
import com.carcare.dal.NotificationDAO;
import com.carcare.dal.ServiceDAO;
import com.carcare.dal.VehicleDAO;
import com.carcare.model.Booking;
import com.carcare.model.BookingService;
import com.carcare.model.Customer;
import com.carcare.model.Service;
import com.carcare.model.User;
import com.carcare.model.Vehicle;
import com.carcare.service.AuditLogService;
import com.carcare.service.BookingServiceManager;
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
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Controller đặt lịch chăm sóc xe: tra cứu khung giờ rảnh theo sức chứa khoang,
 * tạo lịch mới, xem chi tiết, xác nhận/hủy và đổi lịch hẹn.
 * Mapping: /bookings
 */
@WebServlet(name = "BookingServlet", urlPatterns = {"/bookings"})
public class BookingServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(BookingServlet.class.getName());

    private final BookingDAO bookingDAO = new BookingDAO();
    private final BookingHistoryDAO bookingHistoryDAO = new BookingHistoryDAO();
    private final CustomerDAO customerDAO = new CustomerDAO();
    private final VehicleDAO vehicleDAO = new VehicleDAO();
    private final ServiceDAO serviceDAO = new ServiceDAO();
    private final BookingServiceManager bookingManager = new BookingServiceManager(bookingDAO);
    private final AuditLogService auditLogService = new AuditLogService();
    private final NotificationDAO notificationDAO = new NotificationDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User user = SecurityUtil.getCurrentUser(request);
        if (user == null) {
            response.sendRedirect(request.getContextPath() + "/auth?action=login");
            return;
        }
        if (!isBookingActor(user)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        String action = request.getParameter("action");
        if ("availableSlots".equalsIgnoreCase(action)) {
            loadAvailableSlots(request, response);
        } else if ("create".equalsIgnoreCase(action) || "add".equalsIgnoreCase(action)) {
            showBookingForm(request, response, user, null);
        } else if ("detail".equalsIgnoreCase(action)) {
            showBookingDetail(request, response, user);
        } else {
            showBookingList(request, response, user);
        }
    }

    /**
     * Trả JSON danh sách khung giờ còn trống theo ngày, tổng thời lượng dịch vụ,
     * cấu hình giờ mở/đóng cửa, ngày nghỉ lễ và sức chứa khoang tương thích.
     */
    private void loadAvailableSlots(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");

        try {
            String dateValue = request.getParameter("date");
            if (dateValue == null || dateValue.isBlank()) {
                sendJson(response, 200, "{\"slots\":[],\"message\":\"Vui lòng chọn ngày hẹn.\"}");
                return;
            }
            LocalDate bookingDate = LocalDate.parse(dateValue);

            List<BookingService> selectedServices = parseSelectedServices(request.getParameterValues("serviceIds"), false);
            if (selectedServices == null || selectedServices.isEmpty()) {
                sendJson(response, 200, "{\"slots\":[],\"message\":\"Vui lòng chọn ít nhất một dịch vụ.\"}");
                return;
            }

            String openingValue = bookingDAO.getSettingValue("OPENING_TIME");
            String closingValue = bookingDAO.getSettingValue("CLOSING_TIME");
            String bufferValue = bookingDAO.getSettingValue("BUFFER_MINUTES");
            String intervalValue = bookingDAO.getSettingValue("SLOT_INTERVAL_MINUTES");
            String advanceValue = bookingDAO.getSettingValue("MAX_ADVANCE_BOOKING_DAYS");
            if (openingValue == null || closingValue == null || bufferValue == null
                    || intervalValue == null || advanceValue == null) {
                sendJson(response, 500, "{\"slots\":[],\"message\":\"Chưa cấu hình thời gian hoạt động.\"}");
                return;
            }

            LocalTime openingTime = LocalTime.parse(openingValue);
            LocalTime closingTime = LocalTime.parse(closingValue);
            int bufferMinutes = Integer.parseInt(bufferValue);
            int slotInterval = Integer.parseInt(intervalValue);
            int maxAdvanceDays = Integer.parseInt(advanceValue);

            if (slotInterval <= 0 || bufferMinutes < 0 || maxAdvanceDays < 0
                    || !openingTime.isBefore(closingTime)
                    || openingTime.getSecond() != 0 || openingTime.getNano() != 0
                    || closingTime.getSecond() != 0 || closingTime.getNano() != 0) {
                sendJson(response, 500, "{\"slots\":[],\"message\":\"Cấu hình thời gian hoạt động không hợp lệ.\"}");
                return;
            }

            long daysAhead = ChronoUnit.DAYS.between(LocalDate.now(), bookingDate);
            if (daysAhead < 0) {
                sendJson(response, 200, "{\"slots\":[],\"message\":\"Không thể đặt lịch trong quá khứ.\"}");
                return;
            }
            if (daysAhead > maxAdvanceDays) {
                sendJson(response, 200, "{\"slots\":[],\"message\":\"Ngày đặt lịch vượt quá thời hạn cho phép.\"}");
                return;
            }
            if (bookingDAO.isClosedHoliday(bookingDate)) {
                sendJson(response, 200, "{\"slots\":[],\"message\":\"Trung tâm nghỉ vào ngày này.\"}");
                return;
            }

            int totalDuration = bookingDAO.getTotalServiceDuration(selectedServices);
            if (totalDuration <= 0) {
                sendJson(response, 200, "{\"slots\":[],\"message\":\"Không tìm thấy thời lượng dịch vụ hợp lệ.\"}");
                return;
            }

            long totalRequiredMinutes = (long) totalDuration + bufferMinutes;
            List<Integer> serviceIdList = new ArrayList<>();
            for (BookingService bs : selectedServices) {
                serviceIdList.add(bs.getServiceId());
            }
            int excludeRaw = ValidationUtil.parsePositiveInt(request.getParameter("excludeBookingId"), 0);
            Integer excludeId = excludeRaw > 0 ? excludeRaw : null;

            List<String> slots = new ArrayList<>();
            LocalDateTime now = LocalDateTime.now();
            int openingMinute = openingTime.toSecondOfDay() / 60;
            int closingMinute = closingTime.toSecondOfDay() / 60;

            for (long slotMinute = openingMinute;
                 slotMinute + totalRequiredMinutes <= closingMinute;
                 slotMinute += slotInterval) {
                LocalTime currentSlot = LocalTime.of((int) (slotMinute / 60), (int) (slotMinute % 60));
                LocalDateTime slotDateTime = bookingDate.atTime(currentSlot);
                // Loại bỏ giờ đã qua và các khung giờ hết khoang tương thích (kể cả đang bảo trì)
                if (slotDateTime.isAfter(now)
                        && bookingDAO.isSlotAvailable(slotDateTime, serviceIdList, bufferMinutes, excludeId)) {
                    slots.add(currentSlot.toString().substring(0, 5));
                }
            }

            if (slots.isEmpty()) {
                sendJson(response, 200, "{\"slots\":[],\"message\":\"Không có giờ bắt đầu phù hợp với thời lượng trong ngày này.\"}");
                return;
            }

            StringBuilder json = new StringBuilder("{\"slots\":[");
            for (int i = 0; i < slots.size(); i++) {
                if (i > 0) json.append(",");
                json.append("\"").append(slots.get(i)).append("\"");
            }
            json.append("],\"message\":\"Đã tải giờ bắt đầu theo giờ hoạt động và thời lượng dịch vụ.\"}");
            sendJson(response, 200, json.toString());

        } catch (DateTimeParseException e) {
            sendJson(response, 200, "{\"slots\":[],\"message\":\"Ngày đặt lịch không hợp lệ.\"}");
        } catch (NumberFormatException e) {
            sendJson(response, 200, "{\"slots\":[],\"message\":\"Thông tin dịch vụ hoặc cấu hình không hợp lệ.\"}");
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Lỗi database khi tải khung giờ đặt lịch.", e);
            sendJson(response, 500, "{\"slots\":[],\"message\":\"Không thể truy vấn dữ liệu đặt lịch.\"}");
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Lỗi khi tải khung giờ đặt lịch.", e);
            sendJson(response, 500, "{\"slots\":[],\"message\":\"Có lỗi xảy ra khi tải khung giờ.\"}");
        }
    }

    private void sendJson(HttpServletResponse response, int status, String json) throws IOException {
        response.setStatus(status);
        response.getWriter().write(json);
        response.getWriter().flush();
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User user = SecurityUtil.getCurrentUser(request);
        if (user == null) {
            response.sendRedirect(request.getContextPath() + "/auth?action=login");
            return;
        }
        if (!isBookingActor(user)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (!CsrfUtil.validateToken(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        String action = request.getParameter("action");
        if ("confirm".equals(action) || "reject".equals(action) || "cancel".equals(action)) {
            handleStatusAction(request, response, user, action);
            return;
        }
        if ("reschedule".equals(action)) {
            handleRescheduleAction(request, response, user);
            return;
        }
        if (!"saveBooking".equals(action)) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        boolean staff = SecurityUtil.isFrontDesk(user);
        try {
            Customer customer;
            if (staff) {
                String customerIdValue = request.getParameter("customerId");
                if (customerIdValue == null || customerIdValue.isBlank()) {
                    throw new IllegalArgumentException("Vui lòng chọn khách hàng.");
                }
                customer = customerDAO.findById(Integer.parseInt(customerIdValue));
            } else {
                customer = customerDAO.findOrCreateByUser(user);
            }
            if (customer == null || customer.getCustomerId() <= 0) {
                throw new IllegalArgumentException("Không tìm thấy thông tin khách hàng.");
            }

            String vehicleValue = request.getParameter("vehicleId");
            if (vehicleValue == null || vehicleValue.isBlank()) {
                throw new IllegalArgumentException("Vui lòng chọn phương tiện.");
            }
            int vehicleId = Integer.parseInt(vehicleValue);
            // Xác minh xe thuộc đúng khách hàng để tránh đặt hộ trái phép qua vehicleId giả
            if (!vehicleDAO.isOwner(vehicleId, customer.getCustomerId())) {
                throw new IllegalArgumentException("Xe không thuộc khách hàng đã chọn.");
            }

            String bookingDate = request.getParameter("bookingDate");
            String timeSlot = request.getParameter("timeSlot");
            if (bookingDate == null || bookingDate.isBlank() || timeSlot == null || timeSlot.isBlank()) {
                throw new IllegalArgumentException("Vui lòng chọn ngày và giờ hẹn.");
            }
            LocalDateTime bookingTime = LocalDateTime.of(LocalDate.parse(bookingDate), LocalTime.parse(timeSlot));

            List<BookingService> selectedServices = parseSelectedServices(request.getParameterValues("serviceIds"), true);

            String notes = request.getParameter("customerNotes");
            if (notes != null && notes.length() > 500) {
                throw new IllegalArgumentException("Ghi chú không được vượt quá 500 ký tự.");
            }

            Booking booking = new Booking();
            booking.setCustomerId(customer.getCustomerId());
            booking.setVehicleId(vehicleId);
            booking.setBookingTime(bookingTime);
            booking.setNotes(notes == null ? "" : notes.trim());
            booking.setServices(selectedServices);

            // Kiểm tra giờ hoạt động, ngày nghỉ, bảo trì khoang và khóa SELECT UPDLOCK, HOLDLOCK chống đặt trùng đồng thời
            String createError = bookingManager.createBookingWithError(booking);
            if (createError != null) {
                throw new IllegalArgumentException(createError);
            }

            auditLogService.recordSuccess(
                    request, user, "BOOKING", "BOOKING_CREATE", "BOOKING",
                    booking.getBookingId() > 0 ? booking.getBookingId() : null,
                    (booking.getBookingCode() != null ? booking.getBookingCode() : "Đặt lịch mới") + " @ " + bookingTime,
                    null,
                    AuditLogService.mapOf("customerId", booking.getCustomerId(),
                            "vehicleId", booking.getVehicleId(),
                            "bookingTime", bookingTime.toString(),
                            "serviceCount", selectedServices.size(),
                            "bookingCode", booking.getBookingCode()));

            String bCode = booking.getBookingCode() != null ? booking.getBookingCode() : "#" + booking.getBookingId();
            String fmtTime = bookingTime.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
            notificationDAO.notifyCustomerByCustomerId(booking.getCustomerId(),
                    "Đặt lịch hẹn thành công " + bCode,
                    "Lịch hẹn " + bCode + " lúc " + fmtTime + " đã được ghi nhận ở trạng thái Chờ xác nhận.");
            if (!staff) {
                notificationDAO.notifyRoles("Có lịch hẹn mới " + bCode,
                        "Khách hàng vừa đặt lịch " + bCode + " vào khung giờ " + fmtTime + ".",
                        "RECEPTIONIST", "MANAGER");
            }

            response.sendRedirect(request.getContextPath() + "/bookings?msg=created");
        } catch (NumberFormatException e) {
            String msg = "Thông tin khách hàng, xe hoặc dịch vụ không hợp lệ.";
            auditLogService.recordFailure(request, user, user.getUsername(), "BOOKING", "BOOKING_CREATE", "BOOKING", null, "Đặt lịch thất bại", msg);
            showBookingForm(request, response, user, msg);
        } catch (DateTimeParseException e) {
            String msg = "Ngày hoặc giờ đặt lịch không hợp lệ.";
            auditLogService.recordFailure(request, user, user.getUsername(), "BOOKING", "BOOKING_CREATE", "BOOKING", null, "Đặt lịch thất bại", msg);
            showBookingForm(request, response, user, msg);
        } catch (IllegalArgumentException e) {
            auditLogService.recordFailure(request, user, user.getUsername(), "BOOKING", "BOOKING_CREATE", "BOOKING", null, "Đặt lịch thất bại", e.getMessage());
            showBookingForm(request, response, user, e.getMessage());
        }
    }

    private void handleStatusAction(HttpServletRequest request, HttpServletResponse response, User user, String action)
            throws IOException {
        boolean staff = SecurityUtil.isFrontDesk(user);
        // Chỉ lễ tân/quản lý xác nhận hoặc từ chối; chỉ khách hàng tự hủy lịch của mình
        if (("confirm".equals(action) || "reject".equals(action)) && !staff) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if ("cancel".equals(action) && staff) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        int bookingId = ValidationUtil.parseInt(request.getParameter("bookingId"), -1);
        if (bookingId <= 0) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        Booking booking = bookingDAO.findById(bookingId);
        if (booking == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        if (!staff) {
            Customer customer = customerDAO.findByUserId(user.getUserId());
            if (customer == null || customer.getCustomerId() != booking.getCustomerId()) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
        }

        String oldStatus = booking.getStatus();
        String targetStatus = "confirm".equals(action) ? "CONFIRMED" : "CANCELLED";
        String auditAction = "BOOKING_" + action.toUpperCase();
        String comment = "reject".equals(action) ? "Lịch hẹn bị từ chối bởi lễ tân."
                : ("cancel".equals(action) ? "Khách hàng hủy lịch hẹn." : "Lễ tân xác nhận lịch hẹn.");

        boolean updated = bookingDAO.transitionStatus(bookingId, action, user.getUserId(), comment);
        String summary = booking.getBookingCode() != null ? booking.getBookingCode() : "#" + bookingId;
        if (updated) {
            auditLogService.recordSuccess(request, user, "BOOKING", auditAction, "BOOKING", bookingId, summary,
                    AuditLogService.mapOf("status", oldStatus),
                    AuditLogService.mapOf("status", targetStatus, "comment", comment));
            if ("confirm".equals(action)) {
                notificationDAO.notifyCustomerByCustomerId(booking.getCustomerId(),
                        "Lịch hẹn " + summary + " đã được xác nhận",
                        "Xưởng đã xác nhận lịch hẹn " + summary + ". Vui lòng đến đúng giờ hẹn.");
            } else if ("reject".equals(action)) {
                notificationDAO.notifyCustomerByCustomerId(booking.getCustomerId(),
                        "Lịch hẹn " + summary + " bị từ chối",
                        "Rất tiếc, lịch hẹn " + summary + " không thể tiếp nhận và đã chuyển sang trạng thái Đã hủy.");
            } else if ("cancel".equals(action)) {
                notificationDAO.notifyCustomerByCustomerId(booking.getCustomerId(),
                        "Đã hủy lịch hẹn " + summary,
                        "Lịch hẹn " + summary + " của bạn đã được hủy thành công.");
                notificationDAO.notifyRoles("Khách hàng đã hủy lịch " + summary,
                        "Lịch hẹn " + summary + " vừa bị khách hàng hủy và các phân công liên quan đã được giải phóng.",
                        "RECEPTIONIST", "MANAGER");
            }
        } else {
            auditLogService.recordFailure(request, user, user.getUsername(), "BOOKING", auditAction, "BOOKING",
                    bookingId, summary, "Không thể chuyển trạng thái từ " + oldStatus + " sang " + targetStatus);
        }
        response.sendRedirect(request.getContextPath() + "/bookings?action=detail&id=" + bookingId + "&msg=" + (updated ? "updated" : "invalid"));
    }

    private void handleRescheduleAction(HttpServletRequest request, HttpServletResponse response, User user)
            throws IOException {
        boolean staff = SecurityUtil.isFrontDesk(user);
        int bookingId = ValidationUtil.parseInt(request.getParameter("bookingId"), -1);
        if (bookingId <= 0) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        Booking booking = bookingDAO.findById(bookingId);
        if (booking == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        if (!staff) {
            Customer customer = customerDAO.findByUserId(user.getUserId());
            if (customer == null || customer.getCustomerId() != booking.getCustomerId()) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
        }

        String newDateStr = request.getParameter("newBookingDate");
        String newTimeStr = request.getParameter("newTimeSlot");
        String reason = request.getParameter("rescheduleReason");
        HttpSession session = request.getSession(true);
        if (newDateStr == null || newDateStr.isBlank() || newTimeStr == null || newTimeStr.isBlank()) {
            session.setAttribute("bookingFlashError", "Vui lòng chọn ngày và giờ hẹn mới.");
            response.sendRedirect(request.getContextPath() + "/bookings?action=detail&id=" + bookingId);
            return;
        }

        String summary = booking.getBookingCode() != null ? booking.getBookingCode() : "#" + bookingId;
        try {
            LocalDateTime newTime = LocalDateTime.of(LocalDate.parse(newDateStr.trim()), LocalTime.parse(newTimeStr.trim()));
            String oldTimeStr = booking.getBookingTime() != null ? booking.getBookingTime().toString() : null;
            String err = bookingManager.rescheduleBooking(bookingId, newTime, user.getUserId(), reason);
            if (err != null) {
                auditLogService.recordFailure(request, user, user.getUsername(), "BOOKING", "BOOKING_RESCHEDULE",
                        "BOOKING", bookingId, summary, err);
                session.setAttribute("bookingFlashError", err);
            } else {
                auditLogService.recordSuccess(request, user, "BOOKING", "BOOKING_RESCHEDULE", "BOOKING",
                        bookingId, summary,
                        AuditLogService.mapOf("bookingTime", oldTimeStr, "status", booking.getStatus()),
                        AuditLogService.mapOf("bookingTime", newTime.toString(), "reason", reason));
                String newFmt = newTime.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
                notificationDAO.notifyCustomerByCustomerId(booking.getCustomerId(),
                        "Đổi lịch hẹn " + summary + " thành công",
                        "Lịch hẹn " + summary + " đã được cập nhật sang " + newFmt + ".");
                if (!staff) {
                    notificationDAO.notifyRoles("Khách hàng đổi lịch hẹn " + summary,
                            "Lịch hẹn " + summary + " đã được dời sang " + newFmt + ".",
                            "RECEPTIONIST", "MANAGER");
                }
                session.setAttribute("bookingFlashSuccess", "Đổi lịch hẹn thành công!");
            }
        } catch (DateTimeParseException e) {
            String msg = "Định dạng ngày hoặc giờ hẹn mới không hợp lệ.";
            auditLogService.recordFailure(request, user, user.getUsername(), "BOOKING", "BOOKING_RESCHEDULE",
                    "BOOKING", bookingId, summary, msg);
            session.setAttribute("bookingFlashError", msg);
        }
        response.sendRedirect(request.getContextPath() + "/bookings?action=detail&id=" + bookingId);
    }

    private void showBookingDetail(HttpServletRequest request, HttpServletResponse response, User user)
            throws ServletException, IOException {
        int bookingId = ValidationUtil.parseInt(request.getParameter("id"), -1);
        if (bookingId <= 0) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        Booking booking = bookingDAO.findById(bookingId);
        if (booking == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        boolean staff = SecurityUtil.isFrontDesk(user);
        if (!staff) {
            Customer currentCustomer = customerDAO.findByUserId(user.getUserId());
            if (currentCustomer == null || currentCustomer.getCustomerId() != booking.getCustomerId()) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
        }

        booking.setCustomer(customerDAO.findById(booking.getCustomerId()));
        booking.setVehicle(vehicleDAO.findById(booking.getVehicleId()));
        request.setAttribute("booking", booking);
        request.setAttribute("bookingHistory", bookingHistoryDAO.findByBookingId(bookingId));
        request.setAttribute("formattedBookingTime", booking.getBookingTime() == null ? ""
                : booking.getBookingTime().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")));

        SecurityUtil.consumeFlash(request, "bookingFlashSuccess", "bookingFlashError");
        Object flashSuccess = request.getAttribute("bookingFlashSuccess");
        Object flashError = request.getAttribute("bookingFlashError");

        request.setAttribute("isCustomer", !staff);
        request.setAttribute("successMessage", flashSuccess != null ? flashSuccess
                : ("updated".equals(request.getParameter("msg")) ? "Trạng thái lịch hẹn đã được cập nhật." : null));
        request.setAttribute("errorMessage", flashError != null ? flashError
                : ("invalid".equals(request.getParameter("msg")) ? "Lịch hẹn không còn ở trạng thái cho phép thao tác." : null));
        request.setAttribute("bookingDateIso", booking.getBookingTime() == null ? "" : booking.getBookingTime().toLocalDate().toString());
        request.setAttribute("bookingTimeIso", booking.getBookingTime() == null ? "" : booking.getBookingTime().toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm")));
        request.setAttribute("moduleName", "Booking");
        request.getRequestDispatcher("/WEB-INF/views/booking/detail.jsp").forward(request, response);
    }

    private void showBookingList(HttpServletRequest request, HttpServletResponse response, User user)
            throws ServletException, IOException {
        boolean staff = SecurityUtil.isFrontDesk(user);
        Integer customerId = null;
        if (!staff) {
            Customer customer = customerDAO.findByUserId(user.getUserId());
            // Khách hàng chưa có hồ sơ thì gán -1 để không bao giờ lộ danh sách toàn xưởng
            customerId = (customer == null) ? -1 : customer.getCustomerId();
        }

        String keyword = request.getParameter("keyword");
        String date = request.getParameter("date");
        String status = request.getParameter("status");

        request.setAttribute("bookingList", bookingDAO.findForList(customerId, keyword, date, status));
        request.setAttribute("isCustomer", !staff);
        request.setAttribute("keyword", keyword);
        request.setAttribute("selectedDate", date);
        request.setAttribute("selectedStatus", status);
        request.setAttribute("moduleName", "Booking");
        request.setAttribute("pageTitle", "Quản lý lịch hẹn - CarCareBooking");
        request.setAttribute("successMessage", "created".equals(request.getParameter("msg")) ? "Đặt lịch hẹn thành công!" : null);
        request.getRequestDispatcher("/WEB-INF/views/booking/list.jsp").forward(request, response);
    }

    private void showBookingForm(HttpServletRequest request, HttpServletResponse response, User user, String errorMessage)
            throws ServletException, IOException {
        boolean staff = SecurityUtil.isFrontDesk(user);
        List<Vehicle> userVehicles;
        if (staff) {
            userVehicles = vehicleDAO.findAll();
            request.setAttribute("customerList", customerDAO.findAll());
        } else {
            Customer customer = customerDAO.findOrCreateByUser(user);
            userVehicles = customer != null ? vehicleDAO.findByCustomerId(customer.getCustomerId()) : new ArrayList<>();
        }

        // Chỉ cho chọn dịch vụ đang hoạt động
        List<Service> serviceList = new ArrayList<>();
        for (Service service : serviceDAO.findAll()) {
            if (service != null && "ACTIVE".equalsIgnoreCase(service.getStatus())) {
                serviceList.add(service);
            }
        }

        request.setAttribute("userVehicles", userVehicles);
        request.setAttribute("serviceList", serviceList);
        request.setAttribute("isCustomer", !staff);
        request.setAttribute("isStaffBooking", staff);
        request.setAttribute("errorMessage", errorMessage);
        request.setAttribute("pageTitle", "Đặt lịch chăm sóc xe - CarCareBooking");
        request.getRequestDispatcher("/WEB-INF/views/booking/form.jsp").forward(request, response);
    }

    private List<BookingService> parseSelectedServices(String[] serviceIds, boolean throwIfInvalid) {
        if (serviceIds == null || serviceIds.length == 0) {
            if (throwIfInvalid) throw new IllegalArgumentException("Vui lòng chọn ít nhất một dịch vụ.");
            return null;
        }
        List<BookingService> selected = new ArrayList<>();
        Set<Integer> uniqueIds = new HashSet<>();
        for (String value : serviceIds) {
            int serviceId = Integer.parseInt(value);
            if (serviceId <= 0 || !uniqueIds.add(serviceId)) {
                if (throwIfInvalid) throw new IllegalArgumentException("Danh sách dịch vụ không hợp lệ.");
                throw new NumberFormatException("Duplicate or non-positive serviceId");
            }
            BookingService bs = new BookingService();
            bs.setServiceId(serviceId);
            selected.add(bs);
        }
        return selected;
    }

    private boolean isBookingActor(User user) {
        return SecurityUtil.isFrontDesk(user) || user.hasRole("CUSTOMER");
    }
}
