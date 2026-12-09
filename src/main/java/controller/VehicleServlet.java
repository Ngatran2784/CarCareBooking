package controller;

import common.SecurityUtil;
import common.ValidationUtil;
import model.bean.Customer;
import model.bean.User;
import model.bean.Vehicle;
import model.bo.AuditLogService;
import model.dao.CustomerDAO;
import model.dao.VehicleDAO;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Year;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Quản lý xe: khách hàng tự quản lý xe của mình, lễ tân/quản lý quản lý xe của mọi khách hàng.
 * URL: /vehicles
 */
@WebServlet(name = "VehicleServlet", urlPatterns = {"/vehicles"})
public class VehicleServlet extends BaseServlet {

    public static final List<String> VEHICLE_TYPES = List.of(
            "SEDAN", "SUV", "CUV", "MPV", "HATCHBACK", "PICKUP", "TRUCK", "VAN", "OTHER");

    // Biển số xe Việt Nam: VD 30A-123.45, 51K-99999, 29B1-23456, 43A-1234
    private static final Pattern PLATE_PATTERN = Pattern.compile("^[0-9]{2}[A-Z0-9]{1,3}[- ]?[0-9]{3,5}([.][0-9]{2})?$");
    private static final String LIST_URL = "/vehicles?action=list";

    private final VehicleDAO vehicleDAO = new VehicleDAO();
    private final CustomerDAO customerDAO = new CustomerDAO();
    private final AuditLogService auditLogService = new AuditLogService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User user = currentUser(request);
        switch (action(request, "list")) {
            case "list" -> showList(request, response, user);
            case "add", "form" -> showAddForm(request, response, user);
            case "edit" -> showEditForm(request, response, user);
            case "delete" -> response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED,
                    "Không hỗ trợ xóa phương tiện bằng GET.");
            default -> redirect(request, response, LIST_URL);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User user = currentUser(request);
        switch (action(request, "")) {
            case "save" -> save(request, response, user, true);
            case "update" -> save(request, response, user, false);
            case "delete" -> delete(request, response, user);
            default -> response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Thao tác không được hỗ trợ.");
        }
    }

    // ==================== Hiển thị ====================

    private void showList(HttpServletRequest request, HttpServletResponse response, User user)
            throws ServletException, IOException {
        boolean staff = SecurityUtil.isFrontDesk(user);
        List<Vehicle> vehicles;
        if (staff) {
            int customerId = intParam(request, "customerId");
            String keyword = request.getParameter("keyword");
            if (customerId > 0) {
                vehicles = vehicleDAO.findByCustomerId(customerId);
                request.setAttribute("filterCustomer", customerDAO.findById(customerId));
            } else {
                vehicles = vehicleDAO.search(keyword);
            }
            attrs(request, "keyword", keyword, "filterCustomerId", customerId,
                    "pageTitle", "Quản lý xe khách hàng - CarCareBooking");
        } else {
            Customer customer = ownCustomer(user);
            if (customer == null) {
                response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE, "Không thể tải hồ sơ khách hàng lúc này.");
                return;
            }
            vehicles = vehicleDAO.findByCustomerId(customer.getCustomerId());
            request.setAttribute("customer", customer);
            request.setAttribute("pageTitle", "Phương tiện của tôi - CarCareBooking");
        }
        request.setAttribute("isCustomerView", !staff);
        request.setAttribute("vehicleList", vehicles);
        view(request, response, "vehicle/list.jsp");
    }

    private void showAddForm(HttpServletRequest request, HttpServletResponse response, User user)
            throws ServletException, IOException {
        Vehicle vehicle = new Vehicle();
        vehicle.setVehicleType("SEDAN");
        if (SecurityUtil.isFrontDesk(user)) {
            vehicle.setCustomerId(intParam(request, "customerId")); // chọn sẵn khách hàng nếu có
        } else {
            Customer customer = ownCustomer(user);
            if (customer == null) {
                response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE, "Không thể tải hồ sơ khách hàng lúc này.");
                return;
            }
            vehicle.setCustomerId(customer.getCustomerId());
        }
        showForm(request, response, user, vehicle, true, null);
    }

    private void showEditForm(HttpServletRequest request, HttpServletResponse response, User user)
            throws ServletException, IOException {
        int vehicleId = intParam(request, "id");
        Vehicle vehicle = vehicleDAO.findById(vehicleId);
        if (vehicle == null) {
            redirectError(request, response, LIST_URL, "Phương tiện không tồn tại.");
        } else if (!canManage(user, vehicleId)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Bạn không có quyền chỉnh sửa phương tiện của khách hàng khác.");
        } else {
            showForm(request, response, user, vehicle, false, null);
        }
    }

    /** Mở form thêm/sửa xe; errorMessage khác null khi hiển thị lại form có lỗi. */
    private void showForm(HttpServletRequest request, HttpServletResponse response, User user,
                          Vehicle vehicle, boolean isNew, String errorMessage)
            throws ServletException, IOException {
        boolean staff = SecurityUtil.isFrontDesk(user);
        if (staff) {
            request.setAttribute("customerList", customerDAO.findAll());
        } else {
            request.setAttribute("customer", ownCustomer(user));
        }
        attrs(request, "isCustomerView", !staff, "vehicle", vehicle, "vehicleTypes", VEHICLE_TYPES, "isNew", isNew,
                "errorMessage", errorMessage);
        request.setAttribute("pageTitle", isNew ? "Thêm phương tiện mới - CarCareBooking"
                : "Chỉnh sửa phương tiện: " + vehicle.getLicensePlate());
        view(request, response, "vehicle/form.jsp");
    }

    // ==================== Thêm / sửa / xóa ====================

    private void save(HttpServletRequest request, HttpServletResponse response, User user, boolean isNew)
            throws ServletException, IOException {
        boolean staff = SecurityUtil.isFrontDesk(user);
        Vehicle vehicle = new Vehicle();
        Integer vehicleId = null;
        Map<String, Object> oldData = null;

        if (!isNew) {
            vehicleId = firstPositive(intParam(request, "vehicleId"), intParam(request, "id"));
            vehicle = vehicleDAO.findById(vehicleId);
            if (vehicle == null) {
                redirectError(request, response, LIST_URL, "Phương tiện không tồn tại.");
                return;
            }
            if (!canManage(user, vehicleId)) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Bạn không có quyền chỉnh sửa phương tiện này.");
                return;
            }
            oldData = snapshot(vehicle);
        }

        // Khách hàng sở hữu xe: khách tự thêm thì là chính họ, nhân viên thì chọn trên form
        int customerId;
        if (staff) {
            customerId = firstPositive(intParam(request, "customerId"),
                    isNew ? intParam(request, "selectedCustomerId") : vehicle.getCustomerId());
        } else {
            Customer customer = ownCustomer(user);
            if (customer == null) {
                response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE, "Không thể xác định hồ sơ khách hàng.");
                return;
            }
            customerId = customer.getCustomerId();
        }

        String errors = readForm(request, vehicle, customerId) + validate(vehicle, vehicleId, staff);
        String auditAction = isNew ? "VEHICLE_CREATE" : "VEHICLE_UPDATE";
        if (!errors.isEmpty()) {
            auditLogService.recordFailure(request, user, user.getUsername(), "VEHICLE", auditAction,
                    "VEHICLE", vehicleId, summary(vehicle), errors.trim());
            showForm(request, response, user, vehicle, isNew, errors);
            return;
        }

        boolean ok;
        if (isNew) {
            vehicleId = vehicleDAO.insert(vehicle);
            ok = vehicleId > 0;
        } else {
            ok = vehicleDAO.update(vehicle);
        }
        if (ok) {
            auditLogService.recordSuccess(request, user, "VEHICLE", auditAction, "VEHICLE",
                    vehicleId, summary(vehicle), oldData, snapshot(vehicle));
            redirectMsg(request, response, LIST_URL,
                    isNew ? "Thêm phương tiện mới thành công!" : "Cập nhật thông tin xe thành công!");
        } else {
            String error = isNew ? "Không thể lưu thông tin xe vào cơ sở dữ liệu." : "Không thể cập nhật thông tin xe.";
            auditLogService.recordFailure(request, user, user.getUsername(), "VEHICLE", auditAction,
                    "VEHICLE", isNew ? null : vehicleId, summary(vehicle), error);
            showForm(request, response, user, vehicle, isNew, error);
        }
    }

    private void delete(HttpServletRequest request, HttpServletResponse response, User user)
            throws IOException {
        int vehicleId = firstPositive(intParam(request, "id"), intParam(request, "vehicleId"));
        Vehicle vehicle = vehicleDAO.findById(vehicleId);
        if (vehicle == null) {
            redirectError(request, response, LIST_URL, "Phương tiện không tồn tại.");
            return;
        }
        if (!canManage(user, vehicleId)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Bạn không có quyền xóa phương tiện này.");
            return;
        }
        if (vehicleDAO.delete(vehicleId)) {
            auditLogService.recordSuccess(request, user, "VEHICLE", "VEHICLE_DELETE", "VEHICLE",
                    vehicleId, summary(vehicle), snapshot(vehicle), null);
            redirectMsg(request, response, LIST_URL, "Đã xóa phương tiện thành công.");
        } else {
            auditLogService.recordFailure(request, user, user.getUsername(), "VEHICLE", "VEHICLE_DELETE",
                    "VEHICLE", vehicleId, summary(vehicle), "Không thể xóa do có lịch hẹn/hồ sơ liên quan.");
            redirectError(request, response, LIST_URL,
                    "Không thể xóa phương tiện này do đã có lịch hẹn hoặc hồ sơ kỹ thuật liên quan.");
        }
    }

    // ==================== Tiện ích ====================

    /** Hồ sơ khách hàng của tài khoản đăng nhập (tự tạo nếu chưa có); null nếu không tải được. */
    private Customer ownCustomer(User user) {
        Customer customer = customerDAO.findOrCreateByUser(user);
        return customer != null && customer.getCustomerId() > 0 ? customer : null;
    }

    /** Nhân viên quản lý mọi xe; khách hàng chỉ quản lý xe của chính mình. */
    private boolean canManage(User user, int vehicleId) {
        if (SecurityUtil.isFrontDesk(user)) return true;
        Customer customer = ownCustomer(user);
        return customer != null && vehicleDAO.isOwner(vehicleId, customer.getCustomerId());
    }

    /** Đọc dữ liệu form vào vehicle; trả về lỗi năm sản xuất (chuỗi rỗng nếu hợp lệ). */
    private String readForm(HttpServletRequest request, Vehicle vehicle, int customerId) {
        vehicle.setCustomerId(customerId);
        vehicle.setLicensePlate(ValidationUtil.trim(request.getParameter("licensePlate")).toUpperCase());
        vehicle.setBrand(ValidationUtil.trim(request.getParameter("brand")));
        vehicle.setModel(ValidationUtil.trim(request.getParameter("model")));
        String type = ValidationUtil.trim(request.getParameter("vehicleType")).toUpperCase();
        vehicle.setVehicleType(type.isEmpty() ? "SEDAN" : type);
        vehicle.setColor(ValidationUtil.trim(request.getParameter("color")));
        vehicle.setYear(null);
        String year = ValidationUtil.trim(request.getParameter("year"));
        if (year.isEmpty()) return "";
        try {
            vehicle.setYear(Integer.parseInt(year));
            return "";
        } catch (NumberFormatException e) {
            return "Năm sản xuất phải là số nguyên hợp lệ. ";
        }
    }

    private String validate(Vehicle v, Integer vehicleId, boolean staff) {
        StringBuilder errors = new StringBuilder();
        if (staff && v.getCustomerId() <= 0) {
            errors.append("Vui lòng chọn khách hàng sở hữu xe. ");
        }
        if (v.getLicensePlate().isBlank()) {
            errors.append("Biển số xe bắt buộc phải nhập. ");
        } else if (!PLATE_PATTERN.matcher(v.getLicensePlate()).matches()) {
            errors.append("Định dạng biển số xe không hợp lệ (Ví dụ: 30A-123.45 hoặc 51K-99999). ");
        } else if (vehicleDAO.existsByLicensePlate(v.getLicensePlate(), vehicleId)) {
            errors.append("Biển số xe này đã tồn tại trên hệ thống. ");
        }
        if (v.getBrand().length() < 2) {
            errors.append("Hãng xe không được để trống (tối thiểu 2 ký tự). ");
        }
        if (v.getModel().isBlank()) {
            errors.append("Dòng xe không được để trống. ");
        }
        if (!VEHICLE_TYPES.contains(v.getVehicleType())) {
            errors.append("Phân loại xe không hợp lệ. ");
        }
        int maxYear = Year.now().getValue() + 1;
        if (v.getYear() != null && (v.getYear() < 1980 || v.getYear() > maxYear)) {
            errors.append("Năm sản xuất phải từ 1980 đến ").append(maxYear).append(". ");
        }
        return errors.toString();
    }

    private static Map<String, Object> snapshot(Vehicle v) {
        return AuditLogService.mapOf("customerId", v.getCustomerId(), "licensePlate", v.getLicensePlate(),
                "brand", v.getBrand(), "model", v.getModel(), "vehicleType", v.getVehicleType(),
                "color", v.getColor(), "year", v.getYear());
    }

    private static String summary(Vehicle v) {
        return v.getLicensePlate() + " - " + v.getBrand() + " " + v.getModel();
    }

    private static int firstPositive(int value, int fallback) {
        return value > 0 ? value : fallback;
    }
}
