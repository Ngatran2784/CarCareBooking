package com.carcare.controller;

import com.carcare.dal.CustomerDAO;
import com.carcare.dal.VehicleDAO;
import com.carcare.model.Customer;
import com.carcare.model.User;
import com.carcare.model.Vehicle;
import com.carcare.service.AuditLogService;
import com.carcare.util.CsrfUtil;
import com.carcare.util.SecurityUtil;
import com.carcare.util.ValidationUtil;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.time.Year;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Controller quản lý phương tiện xe của khách hàng (tự quản lý xe cá nhân và quản lý cho nhân sự).
 * URL Mapping: /vehicles
 */
@WebServlet(name = "VehicleServlet", urlPatterns = {"/vehicles"})
public class VehicleServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    public static final List<String> VEHICLE_TYPES = Arrays.asList(
            "SEDAN", "SUV", "CUV", "MPV", "HATCHBACK", "PICKUP", "TRUCK", "VAN", "OTHER"
    );

    // Biển số xe Việt Nam: VD 30A-123.45, 51K-99999, 29B1-23456, 43A-1234
    private static final Pattern PLATE_PATTERN = Pattern.compile("^[0-9]{2}[A-Z0-9]{1,3}[- ]?[0-9]{3,5}([.][0-9]{2})?$");

    private VehicleDAO vehicleDAO;
    private CustomerDAO customerDAO;
    private AuditLogService auditLogService;

    @Override
    public void init() throws ServletException {
        this.vehicleDAO = new VehicleDAO();
        this.customerDAO = new CustomerDAO();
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

        String action = request.getParameter("action");
        if (action == null || action.isBlank()) {
            action = "list";
        }

        if ("list".equalsIgnoreCase(action)) {
            handleList(request, response, currentUser);
        } else if ("add".equalsIgnoreCase(action) || "form".equalsIgnoreCase(action)) {
            handleAddForm(request, response, currentUser);
        } else if ("edit".equalsIgnoreCase(action)) {
            handleEditForm(request, response, currentUser);
        } else if ("delete".equalsIgnoreCase(action)) {
            response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED, "Không hỗ trợ xóa phương tiện bằng GET.");
        } else {
            response.sendRedirect(request.getContextPath() + "/vehicles?action=list");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User currentUser = SecurityUtil.getCurrentUser(request);
        if (currentUser == null) {
            response.sendRedirect(request.getContextPath() + "/auth?action=login");
            return;
        }
        if (!CsrfUtil.validateToken(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Token bảo mật không hợp lệ.");
            return;
        }

        String action = request.getParameter("action");
        if ("save".equalsIgnoreCase(action)) {
            handleSave(request, response, currentUser);
        } else if ("update".equalsIgnoreCase(action)) {
            handleUpdate(request, response, currentUser);
        } else if ("delete".equalsIgnoreCase(action)) {
            handleDelete(request, response, currentUser);
        } else {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Thao tác không được hỗ trợ.");
        }
    }

    // ==========================================
    // XỬ LÝ GET
    // ==========================================

    private void handleList(HttpServletRequest request, HttpServletResponse response, User currentUser)
            throws ServletException, IOException {
        boolean isStaff = SecurityUtil.isFrontDesk(currentUser);
        List<Vehicle> vehicles;

        if (!isStaff) {
            Customer customer = customerDAO.findOrCreateByUser(currentUser);
            if (customer == null || customer.getCustomerId() <= 0) {
                response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE, "Không thể tải hồ sơ khách hàng lúc này.");
                return;
            }
            vehicles = vehicleDAO.findByCustomerId(customer.getCustomerId());
            request.setAttribute("isCustomerView", true);
            request.setAttribute("customer", customer);
            request.setAttribute("pageTitle", "Phương tiện của tôi - CarCareBooking");
        } else {
            int filterCustomerId = ValidationUtil.parseInt(request.getParameter("customerId"), 0);
            String keyword = request.getParameter("keyword");

            if (filterCustomerId > 0) {
                vehicles = vehicleDAO.findByCustomerId(filterCustomerId);
                Customer c = customerDAO.findById(filterCustomerId);
                request.setAttribute("filterCustomer", c);
            } else if (keyword != null && !keyword.isBlank()) {
                vehicles = vehicleDAO.search(keyword.trim());
            } else {
                vehicles = vehicleDAO.findAll();
            }

            request.setAttribute("isCustomerView", false);
            request.setAttribute("keyword", keyword);
            request.setAttribute("filterCustomerId", filterCustomerId);
            request.setAttribute("pageTitle", "Quản lý xe khách hàng - CarCareBooking");
        }

        request.setAttribute("vehicleList", vehicles);
        request.getRequestDispatcher("/WEB-INF/views/vehicle/list.jsp").forward(request, response);
    }

    private void handleAddForm(HttpServletRequest request, HttpServletResponse response, User currentUser)
            throws ServletException, IOException {
        boolean isStaff = SecurityUtil.isFrontDesk(currentUser);
        Vehicle vehicle = new Vehicle();
        vehicle.setVehicleType("SEDAN");

        if (!isStaff) {
            Customer customer = customerDAO.findOrCreateByUser(currentUser);
            if (customer == null || customer.getCustomerId() <= 0) {
                response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE, "Không thể tải hồ sơ khách hàng lúc này.");
                return;
            }
            vehicle.setCustomerId(customer.getCustomerId());
            request.setAttribute("isCustomerView", true);
            request.setAttribute("customer", customer);
            request.setAttribute("pageTitle", "Thêm xe mới - CarCareBooking");
        } else {
            int preselectCustomerId = ValidationUtil.parseInt(request.getParameter("customerId"), 0);
            if (preselectCustomerId > 0) {
                vehicle.setCustomerId(preselectCustomerId);
                Customer c = customerDAO.findById(preselectCustomerId);
                request.setAttribute("selectedCustomer", c);
            }
            request.setAttribute("customerList", customerDAO.findAll());
            request.setAttribute("isCustomerView", false);
            request.setAttribute("pageTitle", "Thêm phương tiện mới - CarCareBooking");
        }

        request.setAttribute("vehicle", vehicle);
        request.setAttribute("vehicleTypes", VEHICLE_TYPES);
        request.setAttribute("isNew", true);
        request.getRequestDispatcher("/WEB-INF/views/vehicle/form.jsp").forward(request, response);
    }

    private void handleEditForm(HttpServletRequest request, HttpServletResponse response, User currentUser)
            throws ServletException, IOException {
        int vehicleId = ValidationUtil.parseInt(request.getParameter("id"), 0);
        Vehicle vehicle = vehicleDAO.findById(vehicleId);
        if (vehicle == null) {
            response.sendRedirect(request.getContextPath() + "/vehicles?action=list&error=" + ValidationUtil.urlEncode("Phương tiện không tồn tại."));
            return;
        }

        boolean isStaff = SecurityUtil.isFrontDesk(currentUser);
        if (!isStaff) {
            Customer customer = customerDAO.findOrCreateByUser(currentUser);
            // Chặn sửa xe không thuộc sở hữu khách hàng đang đăng nhập
            if (!vehicleDAO.isOwner(vehicleId, customer.getCustomerId())) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Bạn không có quyền chỉnh sửa phương tiện của khách hàng khác.");
                return;
            }
            request.setAttribute("isCustomerView", true);
            request.setAttribute("customer", customer);
            request.setAttribute("pageTitle", "Chỉnh sửa xe: " + vehicle.getLicensePlate());
        } else {
            request.setAttribute("customerList", customerDAO.findAll());
            request.setAttribute("isCustomerView", false);
            request.setAttribute("pageTitle", "Chỉnh sửa phương tiện: " + vehicle.getLicensePlate());
        }

        request.setAttribute("vehicle", vehicle);
        request.setAttribute("vehicleTypes", VEHICLE_TYPES);
        request.setAttribute("isNew", false);
        request.getRequestDispatcher("/WEB-INF/views/vehicle/form.jsp").forward(request, response);
    }

    private void handleSave(HttpServletRequest request, HttpServletResponse response, User currentUser)
            throws ServletException, IOException {
        boolean isStaff = SecurityUtil.isFrontDesk(currentUser);
        int targetCustomerId;

        if (!isStaff) {
            Customer customer = customerDAO.findOrCreateByUser(currentUser);
            if (customer == null || customer.getCustomerId() <= 0) {
                response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE, "Không thể xác định hồ sơ khách hàng.");
                return;
            }
            targetCustomerId = customer.getCustomerId();
        } else {
            targetCustomerId = ValidationUtil.parseInt(request.getParameter("customerId"), 0);
            if (targetCustomerId <= 0) {
                targetCustomerId = ValidationUtil.parseInt(request.getParameter("selectedCustomerId"), 0);
            }
        }

        Vehicle vehicle = new Vehicle();
        String yearError = populateVehicleFromForm(request, vehicle, targetCustomerId);

        StringBuilder errors = validateVehicle(vehicle, null, targetCustomerId, isStaff);
        if (yearError != null) errors.append(yearError);
        if (errors.length() > 0) {
            auditLogService.recordFailure(request, currentUser, currentUser.getUsername(),
                    "VEHICLE", "VEHICLE_CREATE", "VEHICLE", null,
                    vehicle.getLicensePlate() + " (" + vehicle.getBrand() + " " + vehicle.getModel() + ")",
                    errors.toString().trim());
            forwardWithError(request, response, currentUser, vehicle, true, errors.toString());
            return;
        }

        int genId = vehicleDAO.insert(vehicle);
        if (genId > 0) {
            auditLogService.recordSuccess(request, currentUser, "VEHICLE", "VEHICLE_CREATE", "VEHICLE",
                    genId, vehicle.getLicensePlate() + " - " + vehicle.getBrand() + " " + vehicle.getModel(), null,
                    AuditLogService.mapOf("customerId", targetCustomerId, "licensePlate", vehicle.getLicensePlate(),
                            "brand", vehicle.getBrand(), "model", vehicle.getModel(),
                            "vehicleType", vehicle.getVehicleType(), "color", vehicle.getColor(),
                            "year", vehicle.getYear()));
            response.sendRedirect(request.getContextPath() + "/vehicles?action=list&msg=" + ValidationUtil.urlEncode("Thêm phương tiện mới thành công!"));
        } else {
            auditLogService.recordFailure(request, currentUser, currentUser.getUsername(),
                    "VEHICLE", "VEHICLE_CREATE", "VEHICLE", null, vehicle.getLicensePlate(), "Không thể lưu thông tin xe.");
            forwardWithError(request, response, currentUser, vehicle, true, "Không thể lưu thông tin xe vào cơ sở dữ liệu.");
        }
    }

    private void handleUpdate(HttpServletRequest request, HttpServletResponse response, User currentUser)
            throws ServletException, IOException {
        int vehicleId = ValidationUtil.parseInt(request.getParameter("vehicleId"), 0);
        if (vehicleId <= 0) {
            vehicleId = ValidationUtil.parseInt(request.getParameter("id"), 0);
        }
        Vehicle existing = vehicleDAO.findById(vehicleId);
        if (existing == null) {
            response.sendRedirect(request.getContextPath() + "/vehicles?action=list&error=" + ValidationUtil.urlEncode("Phương tiện không tồn tại."));
            return;
        }

        boolean isStaff = SecurityUtil.isFrontDesk(currentUser);
        int targetCustomerId = existing.getCustomerId();

        if (!isStaff) {
            Customer customer = customerDAO.findOrCreateByUser(currentUser);
            if (customer == null || customer.getCustomerId() <= 0
                    || !vehicleDAO.isOwner(vehicleId, customer.getCustomerId())) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Bạn không có quyền chỉnh sửa phương tiện này.");
                return;
            }
            targetCustomerId = customer.getCustomerId();
        } else {
            int formCustId = ValidationUtil.parseInt(request.getParameter("customerId"), 0);
            if (formCustId > 0) {
                targetCustomerId = formCustId;
            }
        }

        Map<String, Object> oldSnapshot = AuditLogService.mapOf(
                "customerId", existing.getCustomerId(),
                "licensePlate", existing.getLicensePlate(),
                "brand", existing.getBrand(),
                "model", existing.getModel(),
                "vehicleType", existing.getVehicleType(),
                "color", existing.getColor(),
                "year", existing.getYear()
        );

        String yearError = populateVehicleFromForm(request, existing, targetCustomerId);

        StringBuilder errors = validateVehicle(existing, vehicleId, targetCustomerId, isStaff);
        if (yearError != null) errors.append(yearError);
        if (errors.length() > 0) {
            auditLogService.recordFailure(request, currentUser, currentUser.getUsername(),
                    "VEHICLE", "VEHICLE_UPDATE", "VEHICLE", vehicleId, existing.getLicensePlate(), errors.toString().trim());
            forwardWithError(request, response, currentUser, existing, false, errors.toString());
            return;
        }

        boolean ok = vehicleDAO.update(existing);
        if (ok) {
            auditLogService.recordSuccess(request, currentUser, "VEHICLE", "VEHICLE_UPDATE", "VEHICLE",
                    vehicleId, existing.getLicensePlate() + " - " + existing.getBrand() + " " + existing.getModel(), oldSnapshot,
                    AuditLogService.mapOf("customerId", targetCustomerId, "licensePlate", existing.getLicensePlate(),
                            "brand", existing.getBrand(), "model", existing.getModel(),
                            "vehicleType", existing.getVehicleType(), "color", existing.getColor(),
                            "year", existing.getYear()));
            response.sendRedirect(request.getContextPath() + "/vehicles?action=list&msg=" + ValidationUtil.urlEncode("Cập nhật thông tin xe thành công!"));
        } else {
            auditLogService.recordFailure(request, currentUser, currentUser.getUsername(),
                    "VEHICLE", "VEHICLE_UPDATE", "VEHICLE", vehicleId, existing.getLicensePlate(), "Không thể cập nhật thông tin xe.");
            forwardWithError(request, response, currentUser, existing, false, "Không thể cập nhật thông tin xe.");
        }
    }

    private void handleDelete(HttpServletRequest request, HttpServletResponse response, User currentUser)
            throws ServletException, IOException {
        int vehicleId = ValidationUtil.parseInt(request.getParameter("id"), 0);
        if (vehicleId <= 0) {
            vehicleId = ValidationUtil.parseInt(request.getParameter("vehicleId"), 0);
        }

        Vehicle vehicle = vehicleDAO.findById(vehicleId);
        if (vehicle == null) {
            response.sendRedirect(request.getContextPath() + "/vehicles?action=list&error=" + ValidationUtil.urlEncode("Phương tiện không tồn tại."));
            return;
        }

        boolean isStaff = SecurityUtil.isFrontDesk(currentUser);
        if (!isStaff) {
            Customer customer = customerDAO.findOrCreateByUser(currentUser);
            if (customer == null || customer.getCustomerId() <= 0
                    || !vehicleDAO.isOwner(vehicleId, customer.getCustomerId())) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Bạn không có quyền xóa phương tiện này.");
                return;
            }
        }

        Map<String, Object> oldSnapshot = AuditLogService.mapOf(
                "customerId", vehicle.getCustomerId(),
                "licensePlate", vehicle.getLicensePlate(),
                "brand", vehicle.getBrand(),
                "model", vehicle.getModel(),
                "vehicleType", vehicle.getVehicleType()
        );
        String summary = vehicle.getLicensePlate() + " - " + vehicle.getBrand() + " " + vehicle.getModel();
        boolean ok = vehicleDAO.delete(vehicleId);
        if (ok) {
            auditLogService.recordSuccess(request, currentUser, "VEHICLE", "VEHICLE_DELETE", "VEHICLE",
                    vehicleId, summary, oldSnapshot, null);
            response.sendRedirect(request.getContextPath() + "/vehicles?action=list&msg=" + ValidationUtil.urlEncode("Đã xóa phương tiện thành công."));
        } else {
            auditLogService.recordFailure(request, currentUser, currentUser.getUsername(),
                    "VEHICLE", "VEHICLE_DELETE", "VEHICLE", vehicleId, summary, "Không thể xóa do có lịch hẹn/hồ sơ liên quan.");
            response.sendRedirect(request.getContextPath() + "/vehicles?action=list&error=" + ValidationUtil.urlEncode("Không thể xóa phương tiện này do đã có lịch hẹn hoặc hồ sơ kỹ thuật liên quan."));
        }
    }

    private String populateVehicleFromForm(HttpServletRequest request, Vehicle vehicle, int customerId) {
        vehicle.setCustomerId(customerId);
        vehicle.setLicensePlate(ValidationUtil.trim(request.getParameter("licensePlate")).toUpperCase());
        vehicle.setBrand(ValidationUtil.trim(request.getParameter("brand")));
        vehicle.setModel(ValidationUtil.trim(request.getParameter("model")));
        String vehicleType = ValidationUtil.trim(request.getParameter("vehicleType")).toUpperCase();
        vehicle.setVehicleType(vehicleType.isEmpty() ? "SEDAN" : vehicleType);
        vehicle.setColor(ValidationUtil.trim(request.getParameter("color")));
        vehicle.setYear(null);
        return parseAndSetYear(request.getParameter("year"), vehicle);
    }

    // ==========================================
    // TIỆN ÍCH KIỂM TRA HỢP LỆ VÀ ĐIỀU HƯỚNG
    // ==========================================

    private StringBuilder validateVehicle(Vehicle vehicle, Integer currentVehicleId, int customerId, boolean isStaff) {
        StringBuilder errors = new StringBuilder();

        if (isStaff && customerId <= 0) {
            errors.append("Vui lòng chọn khách hàng sở hữu xe. ");
        }

        if (vehicle.getLicensePlate() == null || vehicle.getLicensePlate().isBlank()) {
            errors.append("Biển số xe bắt buộc phải nhập. ");
        } else if (!PLATE_PATTERN.matcher(vehicle.getLicensePlate()).matches()) {
            errors.append("Định dạng biển số xe không hợp lệ (Ví dụ: 30A-123.45 hoặc 51K-99999). ");
        } else if (vehicleDAO.existsByLicensePlate(vehicle.getLicensePlate(), currentVehicleId)) {
            errors.append("Biển số xe này đã tồn tại trên hệ thống. ");
        }

        if (vehicle.getBrand() == null || vehicle.getBrand().isBlank() || vehicle.getBrand().length() < 2) {
            errors.append("Hãng xe không được để trống (tối thiểu 2 ký tự). ");
        }

        if (vehicle.getModel() == null || vehicle.getModel().isBlank()) {
            errors.append("Dòng xe không được để trống. ");
        }

        if (vehicle.getVehicleType() == null || !VEHICLE_TYPES.contains(vehicle.getVehicleType().toUpperCase())) {
            errors.append("Phân loại xe không hợp lệ. ");
        }

        int maxYear = Year.now().getValue() + 1;
        if (vehicle.getYear() != null) {
            if (vehicle.getYear() < 1980 || vehicle.getYear() > maxYear) {
                errors.append("Năm sản xuất phải từ 1980 đến ").append(maxYear).append(". ");
            }
        }

        return errors;
    }

    private String parseAndSetYear(String yearRaw, Vehicle vehicle) {
        if (yearRaw == null || yearRaw.trim().isEmpty()) {
            return null;
        }
        try {
            int parsed = Integer.parseInt(yearRaw.trim());
            vehicle.setYear(parsed);
            return null;
        } catch (NumberFormatException e) {
            return "Năm sản xuất phải là số nguyên hợp lệ. ";
        }
    }

    private void forwardWithError(HttpServletRequest request, HttpServletResponse response, User currentUser,
                                  Vehicle vehicle, boolean isNew, String errorMessage)
            throws ServletException, IOException {
        boolean isStaff = SecurityUtil.isFrontDesk(currentUser);
        request.setAttribute("vehicle", vehicle);
        request.setAttribute("vehicleTypes", VEHICLE_TYPES);
        request.setAttribute("isNew", isNew);
        request.setAttribute("isCustomerView", !isStaff);
        request.setAttribute("errorMessage", errorMessage);

        if (!isStaff) {
            request.setAttribute("customer", customerDAO.findOrCreateByUser(currentUser));
        } else {
            request.setAttribute("customerList", customerDAO.findAll());
        }

        request.setAttribute("pageTitle", isNew ? "Thêm xe mới - CarCareBooking" : "Chỉnh sửa xe - CarCareBooking");
        request.getRequestDispatcher("/WEB-INF/views/vehicle/form.jsp").forward(request, response);
    }
}
