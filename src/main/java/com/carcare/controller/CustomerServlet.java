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
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Controller quản lý hồ sơ khách hàng (tự cập nhật hồ sơ cá nhân và tra cứu/cập nhật cho nhân sự).
 * URL Mapping: /customers
 */
@WebServlet(name = "CustomerServlet", urlPatterns = {"/customers"})
public class CustomerServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    private static final Pattern PHONE_PATTERN = Pattern.compile("^0\\d{9,10}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[\\w-\\.]+@([\\w-]+\\.)+[\\w-]{2,6}$");
    private static final java.util.Set<String> ALLOWED_MEMBERSHIPS = java.util.Set.of("STANDARD", "SILVER", "GOLD", "PLATINUM");

    private CustomerDAO customerDAO;
    private VehicleDAO vehicleDAO;
    private AuditLogService auditLogService;

    @Override
    public void init() throws ServletException {
        this.customerDAO = new CustomerDAO();
        this.vehicleDAO = new VehicleDAO();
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
        boolean isStaff = SecurityUtil.isFrontDesk(currentUser);

        // Khách hàng mặc định vào trang hồ sơ cá nhân
        if (!isStaff) {
            if (action == null || action.isBlank() || "profile".equalsIgnoreCase(action) || "detail".equalsIgnoreCase(action)) {
                handleCustomerProfile(request, response, currentUser);
                return;
            }
            // Khách hàng không được phép truy cập action list hoặc của staff
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Bạn không có quyền truy cập chức năng này.");
            return;
        }

        // Dành cho nhân viên (ADMIN, MANAGER, RECEPTIONIST)
        if (action == null || action.isBlank() || "list".equalsIgnoreCase(action)) {
            handleStaffList(request, response);
        } else if ("detail".equalsIgnoreCase(action)) {
            handleStaffDetail(request, response);
        } else if ("add".equalsIgnoreCase(action) || "form".equalsIgnoreCase(action)) {
            handleStaffAddForm(request, response);
        } else if ("edit".equalsIgnoreCase(action)) {
            handleStaffEditForm(request, response);
        } else if ("delete".equalsIgnoreCase(action)) {
            response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED, "Không hỗ trợ xóa bằng GET.");
        } else {
            response.sendRedirect(request.getContextPath() + "/customers?action=list");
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
        boolean isStaff = SecurityUtil.isFrontDesk(currentUser);

        if ("updateProfile".equalsIgnoreCase(action)) {
            handleUpdateProfile(request, response, currentUser);
        } else if (isStaff && "save".equalsIgnoreCase(action)) {
            handleStaffSave(request, response, currentUser);
        } else if (isStaff && "update".equalsIgnoreCase(action)) {
            handleStaffUpdate(request, response, currentUser);
        } else if (isStaff && "delete".equalsIgnoreCase(action)) {
            handleStaffDelete(request, response, currentUser);
        } else {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Hành động không hợp lệ.");
        }
    }

    // ==========================================
    // CÁC HÀM XỬ LÝ KHÁCH HÀNG (CUSTOMER)
    // ==========================================

    private void handleCustomerProfile(HttpServletRequest request, HttpServletResponse response, User currentUser)
            throws ServletException, IOException {
        Customer customer = customerDAO.findOrCreateByUser(currentUser);
        if (customer == null || customer.getCustomerId() <= 0) {
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE, "Không thể tải hoặc khởi tạo hồ sơ khách hàng.");
            return;
        }
        List<Vehicle> vehicles = vehicleDAO.findByCustomerId(customer.getCustomerId());

        request.setAttribute("customer", customer);
        request.setAttribute("vehicles", vehicles);
        request.setAttribute("isSelfProfile", true);
        request.setAttribute("pageTitle", "Hồ sơ của tôi - CarCareBooking");
        request.getRequestDispatcher("/WEB-INF/views/customer/form.jsp").forward(request, response);
    }

    private void handleUpdateProfile(HttpServletRequest request, HttpServletResponse response, User currentUser)
            throws ServletException, IOException {
        Customer customer = customerDAO.findByUserId(currentUser.getUserId());
        if (customer == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "Không tìm thấy thông tin hồ sơ khách hàng.");
            return;
        }

        String fullName = request.getParameter("fullName");
        String phone = request.getParameter("phone");
        String email = request.getParameter("email");
        String address = request.getParameter("address");

        fullName = fullName != null ? fullName.trim() : "";
        phone = phone != null ? phone.trim() : "";
        email = email != null ? email.trim() : "";
        address = address != null ? address.trim() : "";

        // Kiểm tra hợp lệ phía Server
        StringBuilder errors = new StringBuilder();
        if (fullName.isEmpty() || fullName.length() < 2 || fullName.length() > 100) {
            errors.append("Họ và tên phải từ 2 đến 100 ký tự. ");
        }

        if (!PHONE_PATTERN.matcher(phone).matches()) {
            errors.append("Số điện thoại không hợp lệ (10–11 chữ số, bắt đầu bằng số 0). ");
        } else {
            // Kiểm tra trùng SĐT với khách hàng khác
            Customer existingWithPhone = customerDAO.findByPhone(phone);
            if (existingWithPhone != null && existingWithPhone.getCustomerId() != customer.getCustomerId()) {
                errors.append("Số điện thoại này đã được sử dụng bởi khách hàng khác. ");
            }
        }

        if (!email.isEmpty()) {
            if (!EMAIL_PATTERN.matcher(email).matches()) {
                errors.append("Định dạng email không hợp lệ. ");
            } else if (customerDAO.existsByEmail(email, customer.getCustomerId())) {
                errors.append("Email này đã được sử dụng bởi khách hàng khác. ");
            }
        }

        if (errors.length() > 0) {
            customer.setFullName(fullName);
            customer.setPhone(phone);
            customer.setEmail(email);
            customer.setAddress(address);

            List<Vehicle> vehicles = vehicleDAO.findByCustomerId(customer.getCustomerId());
            request.setAttribute("customer", customer);
            request.setAttribute("vehicles", vehicles);
            request.setAttribute("isSelfProfile", true);
            request.setAttribute("errorMessage", errors.toString());
            request.getRequestDispatcher("/WEB-INF/views/customer/form.jsp").forward(request, response);
            return;
        }

        Map<String, Object> oldProfile = AuditLogService.mapOf(
                "fullName", customer.getFullName(),
                "phone", customer.getPhone(),
                "email", customer.getEmail(),
                "address", customer.getAddress()
        );
        boolean ok = customerDAO.updateProfile(customer.getCustomerId(), fullName, phone, email, address);
        if (ok) {
            auditLogService.recordSuccess(request, currentUser, "CUSTOMER", "SELF_PROFILE_UPDATE", "CUSTOMER",
                    customer.getCustomerId(), fullName + " (" + phone + ")", oldProfile,
                    AuditLogService.mapOf("fullName", fullName, "phone", phone, "email", email, "address", address));
            // Cập nhật thông tin phiên đăng nhập
            currentUser.setFullName(fullName);
            currentUser.setPhone(phone);
            currentUser.setEmail(email);
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.setAttribute("currentUser", currentUser);
            }
            response.sendRedirect(request.getContextPath() + "/customers?action=profile&msg=" + ValidationUtil.urlEncode("Cập nhật hồ sơ thành công!"));
        } else {
            request.setAttribute("customer", customer);
            request.setAttribute("isSelfProfile", true);
            request.setAttribute("errorMessage", "Không thể lưu hồ sơ. Vui lòng thử lại sau.");
            request.getRequestDispatcher("/WEB-INF/views/customer/form.jsp").forward(request, response);
        }
    }

    // ==========================================
    // CÁC HÀM XỬ LÝ NHÂN VIÊN (STAFF)
    // ==========================================

    private void handleStaffList(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String keyword = request.getParameter("keyword");
        List<Customer> customerList;
        if (keyword != null && !keyword.isBlank()) {
            customerList = customerDAO.search(keyword.trim());
        } else {
            customerList = customerDAO.findAll();
        }

        request.setAttribute("customerList", customerList);
        request.setAttribute("keyword", keyword);
        request.setAttribute("pageTitle", "Quản lý khách hàng - CarCareBooking");
        request.getRequestDispatcher("/WEB-INF/views/customer/list.jsp").forward(request, response);
    }

    private void handleStaffDetail(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        int id = ValidationUtil.parseInt(request.getParameter("id"), 0);
        Customer customer = customerDAO.findById(id);
        if (customer == null) {
            response.sendRedirect(request.getContextPath() + "/customers?action=list&error=" + ValidationUtil.urlEncode("Khách hàng không tồn tại."));
            return;
        }

        List<Vehicle> vehicles = vehicleDAO.findByCustomerId(customer.getCustomerId());
        request.setAttribute("customer", customer);
        request.setAttribute("vehicles", vehicles);
        request.setAttribute("isSelfProfile", false);
        request.setAttribute("pageTitle", "Chi tiết khách hàng: " + customer.getFullName());
        request.getRequestDispatcher("/WEB-INF/views/customer/form.jsp").forward(request, response);
    }

    private void handleStaffAddForm(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Customer customer = new Customer();
        customer.setMembershipLevel("STANDARD");
        request.setAttribute("customer", customer);
        request.setAttribute("isNew", true);
        request.setAttribute("isSelfProfile", false);
        request.setAttribute("pageTitle", "Thêm mới khách hàng - CarCareBooking");
        request.getRequestDispatcher("/WEB-INF/views/customer/form.jsp").forward(request, response);
    }

    private void handleStaffEditForm(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        int id = ValidationUtil.parseInt(request.getParameter("id"), 0);
        Customer customer = customerDAO.findById(id);
        if (customer == null) {
            response.sendRedirect(request.getContextPath() + "/customers?action=list&error=" + ValidationUtil.urlEncode("Khách hàng không tồn tại."));
            return;
        }

        List<Vehicle> vehicles = vehicleDAO.findByCustomerId(customer.getCustomerId());
        request.setAttribute("customer", customer);
        request.setAttribute("vehicles", vehicles);
        request.setAttribute("isNew", false);
        request.setAttribute("isSelfProfile", false);
        request.setAttribute("pageTitle", "Chỉnh sửa khách hàng: " + customer.getFullName());
        request.getRequestDispatcher("/WEB-INF/views/customer/form.jsp").forward(request, response);
    }

    private void handleStaffSave(HttpServletRequest request, HttpServletResponse response, User currentUser)
            throws ServletException, IOException {
        Customer customer = readCustomerForm(request);
        String errors = validateCustomerForm(customer, null);
        if (!errors.isEmpty()) {
            auditLogService.recordFailure(request, currentUser, currentUser.getUsername(),
                    "CUSTOMER", "CUSTOMER_CREATE", "CUSTOMER", null, customer.getFullName() + " (" + customer.getPhone() + ")", errors);
            request.setAttribute("customer", customer);
            request.setAttribute("isNew", true);
            request.setAttribute("isSelfProfile", false);
            request.setAttribute("errorMessage", errors);
            request.getRequestDispatcher("/WEB-INF/views/customer/form.jsp").forward(request, response);
            return;
        }

        int genId = customerDAO.insert(customer);
        if (genId > 0) {
            auditLogService.recordSuccess(request, currentUser, "CUSTOMER", "CUSTOMER_CREATE", "CUSTOMER",
                    genId, customer.getFullName() + " (" + customer.getPhone() + ")", null,
                    AuditLogService.mapOf("fullName", customer.getFullName(), "phone", customer.getPhone(),
                            "email", customer.getEmail(), "address", customer.getAddress(),
                            "membershipLevel", customer.getMembershipLevel()));
            response.sendRedirect(request.getContextPath() + "/customers?action=detail&id=" + genId + "&msg=" + ValidationUtil.urlEncode("Thêm khách hàng thành công!"));
        } else {
            auditLogService.recordFailure(request, currentUser, currentUser.getUsername(),
                    "CUSTOMER", "CUSTOMER_CREATE", "CUSTOMER", null, customer.getFullName() + " (" + customer.getPhone() + ")", "Không thể thêm khách hàng.");
            request.setAttribute("customer", customer);
            request.setAttribute("isNew", true);
            request.setAttribute("isSelfProfile", false);
            request.setAttribute("errorMessage", "Không thể thêm khách hàng. Vui lòng kiểm tra lại.");
            request.getRequestDispatcher("/WEB-INF/views/customer/form.jsp").forward(request, response);
        }
    }

    private void handleStaffUpdate(HttpServletRequest request, HttpServletResponse response, User currentUser)
            throws ServletException, IOException {
        int customerId = ValidationUtil.parseInt(request.getParameter("customerId"), 0);
        Customer customer = customerDAO.findById(customerId);
        if (customer == null) {
            response.sendRedirect(request.getContextPath() + "/customers?action=list&error=" + ValidationUtil.urlEncode("Khách hàng không tồn tại."));
            return;
        }
        Map<String, Object> oldSnapshot = AuditLogService.mapOf(
                "fullName", customer.getFullName(),
                "phone", customer.getPhone(),
                "email", customer.getEmail(),
                "address", customer.getAddress(),
                "membershipLevel", customer.getMembershipLevel()
        );

        Customer form = readCustomerForm(request);
        customer.setFullName(form.getFullName());
        customer.setPhone(form.getPhone());
        customer.setEmail(form.getEmail());
        customer.setAddress(form.getAddress());
        customer.setMembershipLevel(form.getMembershipLevel());

        String errors = validateCustomerForm(customer, customerId);
        if (!errors.isEmpty()) {
            auditLogService.recordFailure(request, currentUser, currentUser.getUsername(),
                    "CUSTOMER", "CUSTOMER_UPDATE", "CUSTOMER", customerId, customer.getFullName() + " (" + customer.getPhone() + ")", errors);
            List<Vehicle> vehicles = vehicleDAO.findByCustomerId(customer.getCustomerId());
            request.setAttribute("customer", customer);
            request.setAttribute("vehicles", vehicles);
            request.setAttribute("isSelfProfile", false);
            request.setAttribute("errorMessage", errors);
            request.getRequestDispatcher("/WEB-INF/views/customer/form.jsp").forward(request, response);
            return;
        }

        boolean ok = customerDAO.update(customer);
        if (ok) {
            auditLogService.recordSuccess(request, currentUser, "CUSTOMER", "CUSTOMER_UPDATE", "CUSTOMER",
                    customerId, customer.getFullName() + " (" + customer.getPhone() + ")", oldSnapshot,
                    AuditLogService.mapOf("fullName", customer.getFullName(), "phone", customer.getPhone(),
                            "email", customer.getEmail(), "address", customer.getAddress(),
                            "membershipLevel", customer.getMembershipLevel()));
            response.sendRedirect(request.getContextPath() + "/customers?action=detail&id=" + customerId + "&msg=" + ValidationUtil.urlEncode("Cập nhật thông tin khách hàng thành công!"));
        } else {
            auditLogService.recordFailure(request, currentUser, currentUser.getUsername(),
                    "CUSTOMER", "CUSTOMER_UPDATE", "CUSTOMER", customerId, customer.getFullName() + " (" + customer.getPhone() + ")", "Không thể cập nhật khách hàng.");
            List<Vehicle> vehicles = vehicleDAO.findByCustomerId(customer.getCustomerId());
            request.setAttribute("customer", customer);
            request.setAttribute("vehicles", vehicles);
            request.setAttribute("isSelfProfile", false);
            request.setAttribute("errorMessage", "Không thể cập nhật khách hàng.");
            request.getRequestDispatcher("/WEB-INF/views/customer/form.jsp").forward(request, response);
        }
    }

    private void handleStaffDelete(HttpServletRequest request, HttpServletResponse response, User currentUser)
            throws ServletException, IOException {
        int id = ValidationUtil.parseInt(request.getParameter("id"), 0);
        Customer target = customerDAO.findById(id);
        Map<String, Object> oldSnapshot = target != null ? AuditLogService.mapOf(
                "fullName", target.getFullName(), "phone", target.getPhone(), "email", target.getEmail(),
                "membershipLevel", target.getMembershipLevel()) : null;
        String summary = target != null ? target.getFullName() + " (" + target.getPhone() + ")" : "Customer #" + id;
        boolean ok = customerDAO.delete(id);
        if (ok) {
            auditLogService.recordSuccess(request, currentUser, "CUSTOMER", "CUSTOMER_DELETE", "CUSTOMER",
                    id, summary, oldSnapshot, null);
            response.sendRedirect(request.getContextPath() + "/customers?action=list&msg=" + ValidationUtil.urlEncode("Đã xóa khách hàng thành công."));
        } else {
            auditLogService.recordFailure(request, currentUser, currentUser.getUsername(),
                    "CUSTOMER", "CUSTOMER_DELETE", "CUSTOMER", id, summary, "Không thể xóa khách hàng do có dữ liệu liên quan.");
            response.sendRedirect(request.getContextPath() + "/customers?action=list&error=" + ValidationUtil.urlEncode("Không thể xóa khách hàng này do đã phát sinh xe hoặc giao dịch liên quan."));
        }
    }

    private Customer readCustomerForm(HttpServletRequest request) {
        Customer c = new Customer();
        c.setFullName(ValidationUtil.trim(request.getParameter("fullName")));
        c.setPhone(ValidationUtil.trim(request.getParameter("phone")));
        c.setEmail(ValidationUtil.trim(request.getParameter("email")));
        c.setAddress(ValidationUtil.trim(request.getParameter("address")));
        String level = ValidationUtil.trim(request.getParameter("membershipLevel")).toUpperCase();
        c.setMembershipLevel(level.isEmpty() ? "STANDARD" : level);
        return c;
    }

    private String validateCustomerForm(Customer c, Integer excludeId) {
        StringBuilder errors = new StringBuilder();
        if (c.getFullName().isEmpty() || c.getFullName().length() < 2) {
            errors.append("Họ tên không được để trống. ");
        }
        if (!PHONE_PATTERN.matcher(c.getPhone()).matches()) {
            errors.append("Số điện thoại không hợp lệ (10–11 số, bắt đầu bằng 0). ");
        } else if (customerDAO.existsByPhone(c.getPhone(), excludeId)) {
            errors.append(excludeId == null ? "Số điện thoại này đã được sử dụng. " : "Số điện thoại này đã được sử dụng bởi khách hàng khác. ");
        }
        if (!c.getEmail().isEmpty()) {
            if (!EMAIL_PATTERN.matcher(c.getEmail()).matches()) {
                errors.append("Email không đúng định dạng. ");
            } else if (customerDAO.existsByEmail(c.getEmail(), excludeId)) {
                errors.append("Email này đã được sử dụng bởi khách hàng khác. ");
            }
        }
        if (!ALLOWED_MEMBERSHIPS.contains(c.getMembershipLevel())) {
            errors.append("Hạng thành viên không hợp lệ (chỉ chấp nhận STANDARD, SILVER, GOLD, PLATINUM). ");
        }
        return errors.toString().trim();
    }
}
