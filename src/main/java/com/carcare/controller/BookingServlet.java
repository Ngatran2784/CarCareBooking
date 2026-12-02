
package com.carcare.controller;

import com.carcare.dal.BookingDAO;
import com.carcare.dal.BookingHistoryDAO;
import com.carcare.dal.CustomerDAO;
import com.carcare.dal.ServiceDAO;
import com.carcare.dal.VehicleDAO;

import com.carcare.model.Booking;
import com.carcare.model.BookingService;
import com.carcare.model.Customer;
import com.carcare.model.Service;
import com.carcare.model.User;
import com.carcare.model.Vehicle;

import com.carcare.service.BookingServiceManager;
import com.carcare.util.CsrfUtil;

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
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebServlet(name = "BookingServlet", urlPatterns = {"/bookings"})
public class BookingServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger LOGGER =
            Logger.getLogger(BookingServlet.class.getName());

    private final BookingDAO bookingDAO = new BookingDAO();
    private final BookingHistoryDAO bookingHistoryDAO = new BookingHistoryDAO();
    private final CustomerDAO customerDAO = new CustomerDAO();
    private final VehicleDAO vehicleDAO = new VehicleDAO();
    private final ServiceDAO serviceDAO = new ServiceDAO();

    private final BookingServiceManager bookingManager =
            new BookingServiceManager(bookingDAO);

    // =====================================================
    // GET
    // =====================================================

    @Override
    protected void doGet(HttpServletRequest request,
                         HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        User user = getCurrentUser(request);

        if (user == null) {
            response.sendRedirect(
                    request.getContextPath() + "/auth?action=login"
            );
            return;
        }

        if (!isBookingActor(user)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        String action = request.getParameter("action");

        // Tải giờ bắt đầu trong giờ hoạt động theo thời lượng dịch vụ.
        if ("availableSlots".equalsIgnoreCase(action)) {
            loadAvailableSlots(request, response);
            return;
        }

        // Mở form đặt lịch
        if ("create".equalsIgnoreCase(action)
                || "add".equalsIgnoreCase(action)) {

            showBookingForm(request, response, user, null);
            return;
        }

        if ("detail".equalsIgnoreCase(action)) {
            showBookingDetail(request, response, user);
            return;
        }

        // Mặc định hiển thị danh sách
        showBookingList(request, response, user);
    }

    // =====================================================
    // TẢI DANH SÁCH KHUNG GIỜ
    // =====================================================

    private void loadAvailableSlots(HttpServletRequest request,
                                    HttpServletResponse response)
            throws IOException {

        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");

        try {

            // 1. Lấy ngày đặt lịch

            String dateValue = request.getParameter("date");

            if (dateValue == null || dateValue.isBlank()) {
                sendJson(response, 200,
                        "{\"slots\":[],\"message\":\"Vui lòng chọn ngày hẹn.\"}");
                return;
            }

            LocalDate bookingDate = LocalDate.parse(dateValue);

            // 2. Lấy danh sách dịch vụ

            String[] serviceIds =
                    request.getParameterValues("serviceIds");

            if (serviceIds == null || serviceIds.length == 0) {
                sendJson(response, 200,
                        "{\"slots\":[],\"message\":\"Vui lòng chọn ít nhất một dịch vụ.\"}");
                return;
            }

            List<BookingService> selectedServices =
                    new ArrayList<>();

            Set<Integer> uniqueIds = new HashSet<>();

            for (String value : serviceIds) {

                int serviceId = Integer.parseInt(value);

                if (serviceId <= 0 || !uniqueIds.add(serviceId)) {
                    sendJson(response, 200,
                            "{\"slots\":[],\"message\":\"Danh sách dịch vụ không hợp lệ.\"}");
                    return;
                }

                BookingService bookingService =
                        new BookingService();

                bookingService.setServiceId(serviceId);
                selectedServices.add(bookingService);
            }

            // 3. Đọc cấu hình giờ hoạt động

            String openingValue =
                    bookingDAO.getSettingValue("OPENING_TIME");

            String closingValue =
                    bookingDAO.getSettingValue("CLOSING_TIME");

            String bufferValue =
                    bookingDAO.getSettingValue("BUFFER_MINUTES");

            String intervalValue =
                    bookingDAO.getSettingValue("SLOT_INTERVAL_MINUTES");

            String advanceValue =
                    bookingDAO.getSettingValue("MAX_ADVANCE_BOOKING_DAYS");

            if (openingValue == null || closingValue == null
                    || bufferValue == null || intervalValue == null
                    || advanceValue == null) {

                sendJson(response, 500,
                        "{\"slots\":[],\"message\":\"Chưa cấu hình thời gian hoạt động.\"}");
                return;
            }

            LocalTime openingTime = LocalTime.parse(openingValue);
            LocalTime closingTime = LocalTime.parse(closingValue);

            int bufferMinutes = Integer.parseInt(bufferValue);
            int slotInterval = Integer.parseInt(intervalValue);
            int maxAdvanceDays = Integer.parseInt(advanceValue);

            if (slotInterval <= 0
                    || bufferMinutes < 0
                    || maxAdvanceDays < 0
                    || !openingTime.isBefore(closingTime)
                    || openingTime.getSecond() != 0
                    || openingTime.getNano() != 0
                    || closingTime.getSecond() != 0
                    || closingTime.getNano() != 0) {

                sendJson(response, 500,
                        "{\"slots\":[],\"message\":\"Cấu hình thời gian hoạt động không hợp lệ.\"}");
                return;
            }

            // 4. Kiểm tra ngày đặt lịch

            LocalDate today = LocalDate.now();

            long daysAhead =
                    ChronoUnit.DAYS.between(today, bookingDate);

            if (daysAhead < 0) {
                sendJson(response, 200,
                        "{\"slots\":[],\"message\":\"Không thể đặt lịch trong quá khứ.\"}");
                return;
            }

            if (daysAhead > maxAdvanceDays) {
                sendJson(response, 200,
                        "{\"slots\":[],\"message\":\"Ngày đặt lịch vượt quá thời hạn cho phép.\"}");
                return;
            }

            // 5. Kiểm tra ngày nghỉ

            if (bookingDAO.isClosedHoliday(bookingDate)) {
                sendJson(response, 200,
                        "{\"slots\":[],\"message\":\"Trung tâm nghỉ vào ngày này.\"}");
                return;
            }

            // 6. Tính tổng thời lượng dịch vụ từ database

            int totalDuration =
                    bookingDAO.getTotalServiceDuration(selectedServices);

            if (totalDuration <= 0) {
                sendJson(response, 200,
                        "{\"slots\":[],\"message\":\"Không tìm thấy thời lượng dịch vụ hợp lệ.\"}");
                return;
            }

            // Tổng thời gian cần thiết gồm dịch vụ và thời gian đệm

            long totalRequiredMinutes =
                    (long) totalDuration + bufferMinutes;

        // 7. Tạo các giờ bắt đầu nằm trong giờ hoạt động và đủ thời lượng.

            List<String> slots = new ArrayList<>();

            LocalDateTime now = LocalDateTime.now();
            int openingMinute = openingTime.toSecondOfDay() / 60;
            int closingMinute = closingTime.toSecondOfDay() / 60;
            for (long slotMinute = openingMinute;
                 slotMinute + totalRequiredMinutes <= closingMinute;
                 slotMinute += slotInterval) {
                LocalTime currentSlot = LocalTime.of(
                        (int) (slotMinute / 60), (int) (slotMinute % 60));
                LocalDateTime slotDateTime =
                        bookingDate.atTime(currentSlot);

                // Không cho phép chọn giờ trong quá khứ
                boolean isFuture =
                        slotDateTime.isAfter(now);

                // Dịch vụ phải hoàn thành trước hoặc đúng giờ đóng cửa
                if (isFuture) {

                    slots.add(
                            currentSlot.toString()
                                    .substring(0, 5)
                    );
                }

            }

            // 8. Trả JSON cho JavaScript

            if (slots.isEmpty()) {
                sendJson(response, 200,
                        "{\"slots\":[],\"message\":\"Không có giờ bắt đầu phù hợp với thời lượng trong ngày này.\"}");
                return;
            }

            StringBuilder json = new StringBuilder();

            json.append("{\"slots\":[");

            for (int i = 0; i < slots.size(); i++) {

                if (i > 0) {
                    json.append(",");
                }

                json.append("\"")
                        .append(slots.get(i))
                        .append("\"");
            }

            json.append("],\"message\":\"Đã tải giờ bắt đầu theo giờ hoạt động và thời lượng dịch vụ.\"}");

            sendJson(response, 200, json.toString());

        } catch (DateTimeParseException e) {

            sendJson(response, 200,
                    "{\"slots\":[],\"message\":\"Ngày đặt lịch không hợp lệ.\"}");

        } catch (NumberFormatException e) {

            sendJson(response, 200,
                    "{\"slots\":[],\"message\":\"Thông tin dịch vụ hoặc cấu hình không hợp lệ.\"}");

        } catch (SQLException e) {

            LOGGER.log(Level.SEVERE,
                    "Lỗi database khi tải khung giờ đặt lịch.", e);

            sendJson(response, 500,
                    "{\"slots\":[],\"message\":\"Không thể truy vấn dữ liệu đặt lịch.\"}");

        } catch (Exception e) {

            LOGGER.log(Level.SEVERE,
                    "Lỗi khi tải khung giờ đặt lịch.", e);

            sendJson(response, 500,
                    "{\"slots\":[],\"message\":\"Có lỗi xảy ra khi tải khung giờ.\"}");
        }
    }

    // =====================================================
    // GỬI JSON
    // =====================================================

    private void sendJson(HttpServletResponse response,
                          int status,
                          String json)
            throws IOException {

        response.setStatus(status);
        response.getWriter().write(json);
        response.getWriter().flush();
    }

    // =====================================================
    // POST: TẠO LỊCH HẸN
    // =====================================================

    @Override
    protected void doPost(HttpServletRequest request,
                          HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        User user = getCurrentUser(request);

        if (user == null) {
            response.sendRedirect(
                    request.getContextPath() + "/auth?action=login"
            );
            return;
        }

        if (!isBookingActor(user)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        String action = request.getParameter("action");

        if (!CsrfUtil.validateToken(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        if ("confirm".equals(action) || "reject".equals(action)
                || "cancel".equals(action)) {
            handleStatusAction(request, response, user, action);
            return;
        }

        if (!"saveBooking".equals(action)) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        boolean staff = isStaffUser(user);

        try {

            // 1. Xác định khách hàng

            Customer customer;

            if (staff) {

                String customerIdValue =
                        request.getParameter("customerId");

                if (customerIdValue == null
                        || customerIdValue.isBlank()) {

                    throw new IllegalArgumentException(
                            "Vui lòng chọn khách hàng."
                    );
                }

                int customerId =
                        Integer.parseInt(customerIdValue);

                customer = customerDAO.findById(customerId);

            } else {

                customer = getOrCreateCustomer(user);
            }

            if (customer == null
                    || customer.getCustomerId() <= 0) {

                throw new IllegalArgumentException(
                        "Không tìm thấy thông tin khách hàng."
                );
            }

            // 2. Kiểm tra phương tiện

            String vehicleValue =
                    request.getParameter("vehicleId");

            if (vehicleValue == null || vehicleValue.isBlank()) {
                throw new IllegalArgumentException(
                        "Vui lòng chọn phương tiện."
                );
            }

            int vehicleId = Integer.parseInt(vehicleValue);

            if (!vehicleDAO.isOwner(
                    vehicleId,
                    customer.getCustomerId())) {

                throw new IllegalArgumentException(
                        "Xe không thuộc khách hàng đã chọn."
                );
            }

            // 3. Lấy ngày và giờ

            String bookingDate =
                    request.getParameter("bookingDate");

            String timeSlot =
                    request.getParameter("timeSlot");

            if (bookingDate == null || bookingDate.isBlank()
                    || timeSlot == null || timeSlot.isBlank()) {

                throw new IllegalArgumentException(
                        "Vui lòng chọn ngày và giờ hẹn."
                );
            }

            LocalDate date = LocalDate.parse(bookingDate);
            LocalTime time = LocalTime.parse(timeSlot);

            LocalDateTime bookingTime =
                    LocalDateTime.of(date, time);

            // 4. Lấy dịch vụ

            String[] serviceIds =
                    request.getParameterValues("serviceIds");

            if (serviceIds == null || serviceIds.length == 0) {
                throw new IllegalArgumentException(
                        "Vui lòng chọn ít nhất một dịch vụ."
                );
            }

            List<BookingService> selectedServices =
                    new ArrayList<>();

            Set<Integer> uniqueServiceIds =
                    new HashSet<>();

            for (String value : serviceIds) {

                int serviceId = Integer.parseInt(value);

                if (serviceId <= 0
                        || !uniqueServiceIds.add(serviceId)) {

                    throw new IllegalArgumentException(
                            "Danh sách dịch vụ không hợp lệ."
                    );
                }

                BookingService bookingService =
                        new BookingService();

                bookingService.setServiceId(serviceId);

                selectedServices.add(bookingService);
            }

            // 5. Tạo đối tượng Booking

            String notes =
                    request.getParameter("customerNotes");

            if (notes != null && notes.length() > 500) {
                throw new IllegalArgumentException(
                        "Ghi chú không được vượt quá 500 ký tự."
                );
            }

            Booking booking = new Booking();

            booking.setCustomerId(customer.getCustomerId());
            booking.setVehicleId(vehicleId);
            booking.setBookingTime(bookingTime);
            booking.setNotes(notes == null ? "" : notes.trim());
            booking.setServices(selectedServices);

            // 6. Gọi lớp nghiệp vụ

            boolean created =
                    bookingManager.createBooking(booking);

            if (!created) {
                throw new IllegalArgumentException(
                        "Không thể tạo lịch hẹn. "
                        + "Vui lòng kiểm tra ngày, giờ "
                        + "và dịch vụ đã chọn."
                );
            }

            // 7. Quay về danh sách

            response.sendRedirect(
                    request.getContextPath()
                    + "/bookings?msg=created"
            );

        } catch (NumberFormatException e) {

            showBookingForm(
                    request,
                    response,
                    user,
                    "Thông tin khách hàng, xe hoặc dịch vụ không hợp lệ."
            );

        } catch (DateTimeParseException e) {

            showBookingForm(
                    request,
                    response,
                    user,
                    "Ngày hoặc giờ đặt lịch không hợp lệ."
            );

        } catch (IllegalArgumentException e) {

            showBookingForm(
                    request,
                    response,
                    user,
                    e.getMessage()
            );
        }
    }

    private void handleStatusAction(HttpServletRequest request,
                                    HttpServletResponse response,
                                    User user, String action)
            throws IOException {
        boolean staff = isStaffUser(user);
        if (("confirm".equals(action) || "reject".equals(action)) && !staff) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if ("cancel".equals(action) && staff) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        int bookingId;
        try {
            bookingId = Integer.parseInt(request.getParameter("bookingId"));
        } catch (RuntimeException e) {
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
        String comment = "reject".equals(action)
                ? "Lịch hẹn bị từ chối bởi lễ tân."
                : ("cancel".equals(action) ? "Khách hàng hủy lịch hẹn." : "Lễ tân xác nhận lịch hẹn.");
        boolean updated = bookingDAO.transitionStatus(
                bookingId, action, user.getUserId(), comment);
        String result = updated ? "updated" : "invalid";
        response.sendRedirect(request.getContextPath()
                + "/bookings?action=detail&id=" + bookingId + "&msg=" + result);
    }

    private void showBookingDetail(HttpServletRequest request,
                                   HttpServletResponse response,
                                   User user)
            throws ServletException, IOException {
        int bookingId;
        try {
            bookingId = Integer.parseInt(request.getParameter("id"));
        } catch (RuntimeException e) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        Booking booking = bookingDAO.findById(bookingId);
        if (booking == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        boolean staff = isStaffUser(user);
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
        request.setAttribute("isCustomer", !staff);
        request.setAttribute("successMessage", "updated".equals(request.getParameter("msg"))
                ? "Trạng thái lịch hẹn đã được cập nhật." : null);
        request.setAttribute("errorMessage", "invalid".equals(request.getParameter("msg"))
                ? "Lịch hẹn không còn ở trạng thái cho phép thao tác." : null);
        request.setAttribute("moduleName", "Booking");
        request.getRequestDispatcher("/WEB-INF/views/booking/detail.jsp").forward(request, response);
    }

    // =====================================================
    // HIỂN THỊ DANH SÁCH LỊCH HẸN
    // =====================================================

    private void showBookingList(HttpServletRequest request,
                                 HttpServletResponse response,
                                 User user)
            throws ServletException, IOException {

        boolean staff = isStaffUser(user);

        Integer customerId = null;

        if (!staff) {

            Customer customer =
                    customerDAO.findByUserId(user.getUserId());

            if (customer == null) {
                // A missing customer profile must never widen the query to all bookings.
                customerId = -1;
            } else {
                customerId = customer.getCustomerId();
            }
        }

        String keyword = request.getParameter("keyword");
        String date = request.getParameter("date");
        String status = request.getParameter("status");

        List<Map<String, Object>> bookingList =
                bookingDAO.findForList(
                        customerId,
                        keyword,
                        date,
                        status
                );

        request.setAttribute("bookingList", bookingList);
        request.setAttribute("isCustomer", !staff);

        request.setAttribute("keyword", keyword);
        request.setAttribute("selectedDate", date);
        request.setAttribute("selectedStatus", status);

        request.setAttribute("moduleName", "Booking");

        request.setAttribute(
                "pageTitle",
                "Quản lý lịch hẹn - CarCareBooking"
        );

        request.setAttribute(
                "successMessage",
                "created".equals(request.getParameter("msg"))
                        ? "Đặt lịch hẹn thành công!"
                        : null
        );

        request.getRequestDispatcher(
                "/WEB-INF/views/booking/list.jsp"
        ).forward(request, response);
    }

    // =====================================================
    // HIỂN THỊ FORM ĐẶT LỊCH
    // =====================================================

    private void showBookingForm(HttpServletRequest request,
                                 HttpServletResponse response,
                                 User user,
                                 String errorMessage)
            throws ServletException, IOException {

        boolean staff = isStaffUser(user);

        List<Vehicle> userVehicles;

        if (staff) {

            userVehicles = vehicleDAO.findAll();

            request.setAttribute(
                    "customerList",
                    customerDAO.findAll()
            );

        } else {

            Customer customer =
                    getOrCreateCustomer(user);

            userVehicles = new ArrayList<>();

            if (customer != null) {

                userVehicles =
                        vehicleDAO.findByCustomerId(
                                customer.getCustomerId()
                        );
            }
        }

        List<Service> serviceList = serviceDAO.findAll();
        serviceList.removeIf(service -> service == null
                || !"ACTIVE".equalsIgnoreCase(service.getStatus()));

        request.setAttribute("userVehicles", userVehicles);
        request.setAttribute("serviceList", serviceList);

        request.setAttribute("isCustomer", !staff);
        request.setAttribute("isStaffBooking", staff);
        request.setAttribute("errorMessage", errorMessage);

        request.setAttribute(
                "pageTitle",
                "Đặt lịch chăm sóc xe - CarCareBooking"
        );

        request.getRequestDispatcher(
                "/WEB-INF/views/booking/form.jsp"
        ).forward(request, response);
    }

    // =====================================================
    // LẤY HOẶC TẠO HỒ SƠ KHÁCH HÀNG
    // =====================================================

    private Customer getOrCreateCustomer(User user) {

        Customer customer =
                customerDAO.findByUserId(user.getUserId());

        if (customer == null) {

            Customer newCustomer = new Customer();

            newCustomer.setUserId(user.getUserId());
            newCustomer.setFullName(user.getFullName());
            newCustomer.setPhone(user.getPhone());
            newCustomer.setEmail(user.getEmail());
            newCustomer.setMembershipLevel("STANDARD");

            int customerId =
                    customerDAO.insert(newCustomer);

            if (customerId > 0) {
                customer =
                        customerDAO.findById(customerId);
            }
        }

        return customer;
    }

    // =====================================================
    // LẤY NGƯỜI DÙNG ĐANG ĐĂNG NHẬP
    // =====================================================

    private User getCurrentUser(HttpServletRequest request) {

        HttpSession session =
                request.getSession(false);

        if (session == null) {
            return null;
        }

        return (User) session.getAttribute("currentUser");
    }

    // =====================================================
    // KIỂM TRA TÀI KHOẢN NHÂN VIÊN
    // =====================================================

    private boolean isStaffUser(User user) {

        return user.hasRole("ADMIN")
                || user.hasRole("MANAGER")
                || user.hasRole("RECEPTIONIST");
    }

    private boolean isBookingActor(User user) {
        return isStaffUser(user) || user.hasRole("CUSTOMER");
    }
}
