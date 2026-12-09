package controller;

import common.SecurityUtil;
import common.ValidationUtil;
import model.bean.Customer;
import model.bean.User;
import model.bo.AuditLogService;
import model.dao.CustomerDAO;
import model.dao.VehicleDAO;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Hồ sơ khách hàng: khách hàng tự xem/sửa hồ sơ, nhân viên tra cứu và quản lý mọi khách hàng.
 * URL: /customers
 */
@WebServlet(name = "CustomerServlet", urlPatterns = {"/customers"})
public class CustomerServlet extends BaseServlet {

    private static final Pattern PHONE_PATTERN = Pattern.compile("^0\\d{9,10}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[\\w-\\.]+@([\\w-]+\\.)+[\\w-]{2,6}$");
    private static final Set<String> ALLOWED_MEMBERSHIPS = Set.of("STANDARD", "SILVER", "GOLD", "PLATINUM");
    private static final String LIST_URL = "/customers?action=list";

    private final CustomerDAO customerDAO = new CustomerDAO();
    private final VehicleDAO vehicleDAO = new VehicleDAO();
    private final AuditLogService auditLogService = new AuditLogService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User user = currentUser(request);
        String action = action(request, "");

        // Khách hàng chỉ có trang hồ sơ của chính mình
        if (!SecurityUtil.isFrontDesk(user)) {
            if (action.isEmpty() || action.equals("profile") || action.equals("detail")) {
                showOwnProfile(request, response, user);
            } else {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Bạn không có quyền truy cập chức năng này.");
            }
            return;
        }

        switch (action) {
            case "", "list" -> showList(request, response);
            case "detail", "edit" -> showDetail(request, response);
            case "add", "form" -> {
                Customer customer = new Customer();
                customer.setMembershipLevel("STANDARD");
                showForm(request, response, customer, false, null);
            }
            case "delete" -> response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED, "Không hỗ trợ xóa bằng GET.");
            default -> redirect(request, response, LIST_URL);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User user = currentUser(request);
        String action = action(request, "");
        boolean staff = SecurityUtil.isFrontDesk(user);

        if (action.equals("updateprofile")) {
            updateOwnProfile(request, response, user);
        } else if (staff && action.equals("save")) {
            save(request, response, user, true);
        } else if (staff && action.equals("update")) {
            save(request, response, user, false);
        } else if (staff && action.equals("delete")) {
            delete(request, response, user);
        } else {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Hành động không hợp lệ.");
        }
    }

    // ==================== Khách hàng tự quản lý hồ sơ ====================

    private void showOwnProfile(HttpServletRequest request, HttpServletResponse response, User user)
            throws ServletException, IOException {
        Customer customer = customerDAO.findOrCreateByUser(user);
        if (customer == null || customer.getCustomerId() <= 0) {
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE, "Không thể tải hoặc khởi tạo hồ sơ khách hàng.");
            return;
        }
        showForm(request, response, customer, true, null);
    }

    private void updateOwnProfile(HttpServletRequest request, HttpServletResponse response, User user)
            throws ServletException, IOException {
        Customer customer = customerDAO.findByUserId(user.getUserId());
        if (customer == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "Không tìm thấy thông tin hồ sơ khách hàng.");
            return;
        }
        Map<String, Object> oldData = snapshot(customer);
        readForm(request, customer, false);

        String errors = validate(customer, customer.getCustomerId());
        if (errors.isEmpty() && !customerDAO.updateProfile(customer.getCustomerId(), customer.getFullName(),
                customer.getPhone(), customer.getEmail(), customer.getAddress())) {
            errors = "Không thể lưu hồ sơ. Vui lòng thử lại sau.";
        }
        if (!errors.isEmpty()) {
            showForm(request, response, customer, true, errors);
            return;
        }

        auditLogService.recordSuccess(request, user, "CUSTOMER", "SELF_PROFILE_UPDATE", "CUSTOMER",
                customer.getCustomerId(), summary(customer), oldData, snapshot(customer));
        // Cập nhật thông tin hiển thị trong phiên đăng nhập
        user.setFullName(customer.getFullName());
        user.setPhone(customer.getPhone());
        user.setEmail(customer.getEmail());
        request.getSession().setAttribute("currentUser", user);
        redirectMsg(request, response, "/customers?action=profile", "Cập nhật hồ sơ thành công!");
    }

    // ==================== Nhân viên quản lý khách hàng ====================

    private void showList(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String keyword = request.getParameter("keyword");
        attrs(request, "customerList", customerDAO.search(keyword), "keyword", keyword,
                "pageTitle", "Quản lý khách hàng - CarCareBooking");
        view(request, response, "customer/list.jsp");
    }

    private void showDetail(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Customer customer = customerDAO.findById(intParam(request, "id"));
        if (customer == null) {
            redirectError(request, response, LIST_URL, "Khách hàng không tồn tại.");
        } else {
            showForm(request, response, customer, false, null);
        }
    }

    private void save(HttpServletRequest request, HttpServletResponse response, User user, boolean isNew)
            throws ServletException, IOException {
        Customer customer = new Customer();
        Integer customerId = null;
        Map<String, Object> oldData = null;
        if (!isNew) {
            customerId = intParam(request, "customerId");
            customer = customerDAO.findById(customerId);
            if (customer == null) {
                redirectError(request, response, LIST_URL, "Khách hàng không tồn tại.");
                return;
            }
            oldData = snapshot(customer);
        }
        readForm(request, customer, true);

        String auditAction = isNew ? "CUSTOMER_CREATE" : "CUSTOMER_UPDATE";
        String errors = validate(customer, customerId);
        if (errors.isEmpty()) {
            boolean ok;
            if (isNew) {
                customerId = customerDAO.insert(customer);
                ok = customerId > 0;
            } else {
                ok = customerDAO.update(customer);
            }
            if (ok) {
                auditLogService.recordSuccess(request, user, "CUSTOMER", auditAction, "CUSTOMER",
                        customerId, summary(customer), oldData, snapshot(customer));
                redirectMsg(request, response, "/customers?action=detail&id=" + customerId,
                        isNew ? "Thêm khách hàng thành công!" : "Cập nhật thông tin khách hàng thành công!");
                return;
            }
            errors = isNew ? "Không thể thêm khách hàng. Vui lòng kiểm tra lại." : "Không thể cập nhật khách hàng.";
        }
        auditLogService.recordFailure(request, user, user.getUsername(), "CUSTOMER", auditAction, "CUSTOMER",
                isNew ? null : customerId, summary(customer), errors);
        showForm(request, response, customer, false, errors);
    }

    private void delete(HttpServletRequest request, HttpServletResponse response, User user)
            throws IOException {
        int id = intParam(request, "id");
        Customer target = customerDAO.findById(id);
        Map<String, Object> oldData = target != null ? snapshot(target) : null;
        String summary = target != null ? summary(target) : "Customer #" + id;
        if (customerDAO.delete(id)) {
            auditLogService.recordSuccess(request, user, "CUSTOMER", "CUSTOMER_DELETE", "CUSTOMER",
                    id, summary, oldData, null);
            redirectMsg(request, response, LIST_URL, "Đã xóa khách hàng thành công.");
        } else {
            auditLogService.recordFailure(request, user, user.getUsername(), "CUSTOMER", "CUSTOMER_DELETE",
                    "CUSTOMER", id, summary, "Không thể xóa khách hàng do có dữ liệu liên quan.");
            redirectError(request, response, LIST_URL,
                    "Không thể xóa khách hàng này do đã phát sinh xe hoặc giao dịch liên quan.");
        }
    }

    // ==================== Tiện ích ====================

    /** Mở form hồ sơ. Khách hàng mới (chưa có id) thì không có danh sách xe. */
    private void showForm(HttpServletRequest request, HttpServletResponse response, Customer customer,
                          boolean selfProfile, String errorMessage) throws ServletException, IOException {
        boolean isNew = customer.getCustomerId() <= 0;
        if (!isNew) {
            request.setAttribute("vehicles", vehicleDAO.findByCustomerId(customer.getCustomerId()));
        }
        attrs(request, "customer", customer, "isNew", isNew, "isSelfProfile", selfProfile, "errorMessage", errorMessage);
        request.setAttribute("pageTitle", selfProfile ? "Hồ sơ của tôi - CarCareBooking"
                : isNew ? "Thêm mới khách hàng - CarCareBooking"
                : "Khách hàng: " + customer.getFullName());
        view(request, response, "customer/form.jsp");
    }

    /** Đọc form vào customer; hạng thành viên chỉ nhân viên được sửa. */
    private void readForm(HttpServletRequest request, Customer c, boolean withMembership) {
        c.setFullName(ValidationUtil.trim(request.getParameter("fullName")));
        c.setPhone(ValidationUtil.trim(request.getParameter("phone")));
        c.setEmail(ValidationUtil.trim(request.getParameter("email")));
        c.setAddress(ValidationUtil.trim(request.getParameter("address")));
        if (withMembership) {
            String level = ValidationUtil.trim(request.getParameter("membershipLevel")).toUpperCase();
            c.setMembershipLevel(level.isEmpty() ? "STANDARD" : level);
        }
    }

    /** excludeId: id khách hàng đang sửa (bỏ qua khi kiểm tra trùng), null nếu thêm mới. */
    private String validate(Customer c, Integer excludeId) {
        StringBuilder errors = new StringBuilder();
        if (c.getFullName().length() < 2 || c.getFullName().length() > 100) {
            errors.append("Họ và tên phải từ 2 đến 100 ký tự. ");
        }
        if (!PHONE_PATTERN.matcher(c.getPhone()).matches()) {
            errors.append("Số điện thoại không hợp lệ (10–11 chữ số, bắt đầu bằng số 0). ");
        } else if (customerDAO.existsByPhone(c.getPhone(), excludeId)) {
            errors.append("Số điện thoại này đã được sử dụng bởi khách hàng khác. ");
        }
        if (!c.getEmail().isEmpty()) {
            if (!EMAIL_PATTERN.matcher(c.getEmail()).matches()) {
                errors.append("Định dạng email không hợp lệ. ");
            } else if (customerDAO.existsByEmail(c.getEmail(), excludeId)) {
                errors.append("Email này đã được sử dụng bởi khách hàng khác. ");
            }
        }
        if (c.getMembershipLevel() != null && !ALLOWED_MEMBERSHIPS.contains(c.getMembershipLevel())) {
            errors.append("Hạng thành viên không hợp lệ (chỉ chấp nhận STANDARD, SILVER, GOLD, PLATINUM). ");
        }
        return errors.toString().trim();
    }

    private static Map<String, Object> snapshot(Customer c) {
        return AuditLogService.mapOf("fullName", c.getFullName(), "phone", c.getPhone(), "email", c.getEmail(),
                "address", c.getAddress(), "membershipLevel", c.getMembershipLevel());
    }

    private static String summary(Customer c) {
        return c.getFullName() + " (" + c.getPhone() + ")";
    }
}
