package com.carcare.controller;

import com.carcare.dal.NotificationDAO;
import com.carcare.model.User;
import com.carcare.service.AuditLogService;
import com.carcare.service.WorkOrderRules;
import com.carcare.service.WorkOrderService;
import com.carcare.util.CsrfUtil;
import com.carcare.util.SecurityUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.imageio.IIOException;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

/**
 * Servlet của khu vực xưởng: tiếp nhận xe, thẻ công việc, ảnh kiểm tra,
 * dịch vụ phát sinh và kiểm định chất lượng (QC).
 *
 * Một servlet phục vụ 5 đường dẫn; getServletPath() cho biết người dùng đang ở màn hình nào.
 * Mọi thay đổi dữ liệu được ghi nhật ký (audit log) và gửi thông báo cho khách/kỹ thuật viên.
 */
@WebServlet(name = "WorkOrderServlet",
        urlPatterns = {"/checkin", "/jobs", "/inspections", "/additional-services", "/quality-checks"})
@MultipartConfig(maxFileSize = 5242880, maxRequestSize = 23068672, fileSizeThreshold = 1048576)
public class WorkOrderServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOG = Logger.getLogger(WorkOrderServlet.class.getName());

    private static final int MAX_PHOTOS = 10;
    private static final int MAX_PHOTO_BYTES = 5 * 1024 * 1024;
    private static final long MAX_PHOTO_PIXELS = 20_000_000L;

    /** Nhãn tiếng Việt cho các trạng thái hiển thị trên giao diện xưởng. */
    private static final Map<String, String> STATE_LABELS = Map.ofEntries(
            Map.entry("CREATED", "Chờ bắt đầu"), Map.entry("INSPECTING", "Đang kiểm tra"),
            Map.entry("IN_SERVICE", "Đang thi công"), Map.entry("QC_PENDING", "Chờ kiểm định"),
            Map.entry("QC_PASSED", "Đã đạt QC"), Map.entry("DONE", "Đã hoàn tất"),
            Map.entry("PENDING", "Chờ xử lý"), Map.entry("IN_PROGRESS", "Đang thực hiện"),
            Map.entry("COMPLETED", "Hoàn thành"), Map.entry("APPROVED", "Đã đồng ý"),
            Map.entry("REJECTED", "Đã từ chối"), Map.entry("CONFIRMED", "Đã xác nhận"),
            Map.entry("CHECKED_IN", "Đã tiếp nhận"), Map.entry("PASSED", "Đạt"),
            Map.entry("FAILED", "Không đạt"), Map.entry("REWORK_REQUIRED", "Cần làm lại"),
            Map.entry("EMPTY", "Cạn"), Map.entry("QUARTER", "1/4 bình"), Map.entry("HALF", "1/2 bình"),
            Map.entry("THREE_QUARTERS", "3/4 bình"), Map.entry("FULL", "Đầy bình"));

    private final WorkOrderService workOrderService = new WorkOrderService();
    private final AuditLogService auditLogService = new AuditLogService();
    private final NotificationDAO notificationDAO = new NotificationDAO();

    /** Thông tin ghi nhật ký cho một thao tác POST. */
    private static class AuditInfo {
        String action;
        String entityType = "JOB_CARD";
        Object entityId;
        String summary;
        Map<String, Object> oldValue;
        Map<String, Object> newValue;
    }

    // ===================================================================== GET

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User user = SecurityUtil.getCurrentUser(request);
        if (user == null) {
            response.sendRedirect(request.getContextPath() + "/auth?action=login");
            return;
        }
        String path = request.getServletPath();
        boolean isPhotoRequest = "/inspections".equals(path) && "photo".equals(request.getParameter("action"));
        // Khách hàng chỉ được xem ảnh xe của chính mình (WorkOrderService kiểm tra quyền sở hữu).
        boolean customerViewsPhoto = isPhotoRequest && user.hasRole("CUSTOMER");
        if (!customerViewsPhoto && !canAccess(user, path)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        try {
            if (isPhotoRequest) {
                servePhoto(request, response, user);
                return;
            }
            request.setAttribute("csrfToken", CsrfUtil.getToken(request.getSession()));
            request.setAttribute("stateLabels", STATE_LABELS);
            request.setAttribute("routePath", path);
            request.setAttribute("statusFilter", WorkOrderService.jobStatusFilter(request.getParameter("status")));
            request.setAttribute("listQuery", WorkOrderRules.text(request.getParameter("q"), 80, false));
            request.setAttribute("listPage", readPage(request));

            if ("/checkin".equals(path)) {
                showCheckIn(request, response);
            } else if ("/additional-services".equals(path) && user.hasRole("CUSTOMER")) {
                request.setAttribute("requests", workOrderService.customerRequests(user));
                forward(request, response, "additional-service");
            } else if (request.getParameter("jobId") == null) {
                showJobList(request, response, user, path);
            } else {
                showJobDetail(request, response, user);
            }
        } catch (IllegalArgumentException e) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (SQLException e) {
            sendDatabaseError(response, e);
        }
    }

    private void showCheckIn(HttpServletRequest request, HttpServletResponse response)
            throws SQLException, ServletException, IOException {
        request.setAttribute("bookings", workOrderService.search(request.getParameter("q")));
        if (request.getParameter("bookingId") != null) {
            request.setAttribute("selectedBooking", workOrderService.checkInBooking(readId(request, "bookingId")));
        }
        forward(request, response, "checkin");
    }

    private void showJobList(HttpServletRequest request, HttpServletResponse response, User user, String path)
            throws SQLException, ServletException, IOException {
        String statusFilter = WorkOrderService.jobStatusFilter(request.getParameter("status"));
        request.setAttribute("routePath", path);
        request.setAttribute("statusFilter", statusFilter);
        switch (path) {
            case "/inspections":
                request.setAttribute("pageHeading", "Kiểm tra hiện trạng & Ảnh BEFORE/AFTER");
                request.setAttribute("pageSubheading", "Quản lý biên bản tiếp nhận, phân loại ảnh trước và sau thi công kèm chú thích.");
                break;
            case "/additional-services":
                request.setAttribute("pageHeading", "Quản lý dịch vụ phát sinh");
                request.setAttribute("pageSubheading", "Theo dõi các yêu cầu phát sinh chờ khách hàng phê duyệt và đề xuất hạng mục mới.");
                break;
            case "/quality-checks":
                request.setAttribute("pageHeading", "Kiểm định chất lượng (QC)");
                request.setAttribute("pageSubheading", "Nghiệm thu kết quả thi công theo từng hạng mục (kiểm định độc lập).");
                break;
            default:
                request.setAttribute("pageHeading", "Thẻ công việc");
                request.setAttribute("pageSubheading", "Theo dõi tiếp nhận, tiến độ thi công từng công đoạn và kiểm định chất lượng.");
                break;
        }
        com.carcare.dal.JobDAO.JobPage page = workOrderService.jobPage(user, path, statusFilter,
                request.getParameter("q"), readPage(request));
        request.setAttribute("jobs", page.jobs());
        request.setAttribute("listPage", page.page());
        request.setAttribute("pageCount", page.pageCount());
        request.setAttribute("totalJobs", page.total());
        forward(request, response, "list");
    }

    private void showJobDetail(HttpServletRequest request, HttpServletResponse response, User user)
            throws SQLException, ServletException, IOException {
        int jobId = readId(request, "jobId");
        Map<String, Object> job = workOrderService.detail(jobId, user);
        List<Map<String, Object>> assignments = workOrderService.assignments(jobId, user);
        List<Map<String, Object>> staffList = workOrderService.staffList();

        request.setAttribute("job", job);
        request.setAttribute("assignments", assignments);
        request.setAttribute("hasStartableStage", hasStartableStage(user, assignments, staffList));
        request.setAttribute("items", workOrderService.items(jobId, user));
        request.setAttribute("inspections", workOrderService.inspections(jobId, user));
        request.setAttribute("photos", workOrderService.photos(jobId, user));
        request.setAttribute("requests", workOrderService.requests(jobId, user));
        request.setAttribute("qualityChecks", workOrderService.quality(jobId, user));
        request.setAttribute("staffList", staffList);
        request.setAttribute("services", workOrderService.serviceList());
        request.setAttribute("canWork", job.get("can_work"));
        request.setAttribute("canQc", job.get("can_qc"));
        request.setAttribute("canUpload", job.get("can_upload"));
        request.setAttribute("canSubmitQc", job.get("can_submit_qc"));
        forward(request, response, "detail");
    }

    /**
     * Có công đoạn nào người dùng được phép bấm "Bắt đầu" không?
     * Quản lý/Admin: bất kỳ công đoạn ASSIGNED. Kỹ thuật viên: chỉ công đoạn ASSIGNED giao cho chính mình.
     */
    private boolean hasStartableStage(User user, List<Map<String, Object>> assignments,
                                      List<Map<String, Object>> staffList) {
        boolean supervisor = workOrderService.supervisor(user);
        if (!supervisor && !user.hasRole("TECHNICIAN")) {
            return false;
        }
        for (Map<String, Object> assignment : assignments) {
            if (!"ASSIGNED".equals(assignment.get("status"))) {
                continue;
            }
            if (supervisor) {
                return true;
            }
            for (Map<String, Object> staff : staffList) {
                boolean sameStaff = String.valueOf(staff.get("staff_id")).equals(String.valueOf(assignment.get("technician_id")));
                boolean isMe = ((Number) staff.get("user_id")).intValue() == user.getUserId();
                if (sameStaff && isMe) {
                    return true;
                }
            }
        }
        return false;
    }

    // ==================================================================== POST

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User user = SecurityUtil.getCurrentUser(request);
        if (user == null) {
            response.sendRedirect(request.getContextPath() + "/auth?action=login");
            return;
        }
        String path = request.getServletPath();
        if (!canAccess(user, path)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        // Ảnh đã ghi xuống đĩa trong request này; bị xóa lại nếu thao tác không thành công.
        List<Path> storedFiles = new ArrayList<>();
        boolean committed = false;
        try {
            // Đọc multipart trước khi kiểm tra CSRF để lỗi vượt dung lượng trả về thông báo dễ hiểu.
            if (isMultipart(request)) {
                try {
                    request.getParts();
                } catch (IllegalStateException | ServletException e) {
                    response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Ảnh tối đa 5 MB/tệp, tổng yêu cầu tối đa 22 MB.");
                    return;
                }
            }
            if (!CsrfUtil.validateToken(request)) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Phiên xác thực không hợp lệ. Vui lòng tải lại trang.");
                return;
            }

            String action = request.getParameter("action");
            AuditInfo audit = new AuditInfo();
            audit.action = (action != null && !action.isBlank()) ? action.toUpperCase(Locale.ROOT) : "WORK_ORDER_ACTION";
            audit.summary = path;
            int jobId = 0;
            try {
                if ("/checkin".equals(path) && "receive".equals(action)) {
                    jobId = handleCheckIn(request, user, storedFiles, audit);
                } else if ("/inspections".equals(path) && "upload".equals(action)) {
                    jobId = handlePhotoUpload(request, user, storedFiles, audit);
                } else if ("/jobs".equals(path)) {
                    jobId = handleJobAction(request, user, action, audit);
                } else if ("/additional-services".equals(path)) {
                    jobId = handleAdditionalService(request, user, action, audit);
                } else if ("/quality-checks".equals(path) && "review".equals(action)) {
                    jobId = handleQualityReview(request, user, audit);
                } else {
                    throw new IllegalArgumentException("Hành động không hợp lệ.");
                }

                auditLogService.recordSuccess(request, user, "WORK_ORDER", audit.action, audit.entityType,
                        audit.entityId, audit.summary, audit.oldValue, audit.newValue);
                committed = true;
                boolean qcNavigation = "/quality-checks".equals(path) || "submitQC".equals(action);
                String message = "/quality-checks".equals(path) ? "Đã lưu kết quả QC thành công."
                        : "submitQC".equals(action) ? "Đã gửi phiếu kiểm định chất lượng." : "Đã lưu kết quả thành công.";
                SecurityUtil.setFlashMessage(request, "success", message);
                boolean customerDecision = "/additional-services".equals(path) && ("approve".equals(action) || "reject".equals(action));
                String target = qcNavigation ? "/quality-checks?jobId=" + jobId + "&status=ALL&q=JOB-" + jobId + "#qcSection"
                        : customerDecision ? "/additional-services"
                        : ("/checkin".equals(path) ? "/jobs" : path) + "?jobId=" + jobId;
                response.sendRedirect(request.getContextPath() + target);
            } catch (IllegalArgumentException | IllegalStateException e) {
                Object failedEntity = audit.entityId;
                if (failedEntity == null && jobId > 0) {
                    failedEntity = jobId;
                }
                auditLogService.recordFailure(request, user, user.getUsername(), "WORK_ORDER", audit.action,
                        audit.entityType, failedEntity, audit.summary, e.getMessage());
                throw e;
            }
        } catch (IllegalArgumentException | IllegalStateException e) {
            // Lỗi nghiệp vụ: hiển thị lại trang hiện tại kèm thông báo.
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            request.setAttribute("workflowError", e.getMessage());
            doGet(request, response);
        } catch (SQLException e) {
            sendDatabaseError(response, e);
        } finally {
            if (!committed) {
                for (Path file : storedFiles) {
                    Files.deleteIfExists(file);
                }
            }
        }
    }

    /** Lễ tân tiếp nhận xe: lập biên bản (ODO, nhiên liệu, ngoại thất), lưu ảnh và tạo thẻ công việc. */
    private int handleCheckIn(HttpServletRequest request, User user, List<Path> storedFiles, AuditInfo audit)
            throws SQLException, IOException, ServletException {
        audit.action = "CHECKIN";
        int bookingId = readId(request, "bookingId");
        audit.entityId = bookingId;
        int odometer;
        try {
            odometer = Integer.parseInt(request.getParameter("odometer"));
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("ODO không hợp lệ.");
        }
        int inspectorId = workOrderService.actorStaffId(user);
        String fuel = request.getParameter("fuel");
        List<String> photoNames = savePhotos(request, storedFiles);

        int jobId = workOrderService.checkIn(bookingId, inspectorId, odometer, fuel,
                request.getParameter("exterior"), request.getParameter("belongings"), photoNames,
                request.getParameter("photoStage"), request.getParameter("photoCaption"), user);

        storedFiles.clear(); // Database commit owns these files now.
        audit.entityId = jobId;
        audit.summary = "Check-in Booking #" + bookingId + " -> Job Card #" + jobId;
        audit.oldValue = AuditLogService.mapOf("bookingStatus", "CONFIRMED");
        audit.newValue = AuditLogService.mapOf("bookingId", bookingId, "jobId", jobId, "inspectorId", inspectorId,
                "odometer", odometer, "fuel", fuel, "photoCount", photoNames.size(), "bookingStatus", "CHECKED_IN");
        notificationDAO.notifyCustomerByBookingId(bookingId,
                "Xe của bạn đã được tiếp nhận (Job #" + jobId + ")",
                "Xưởng đã hoàn tất biên bản kiểm tra tiếp nhận xe và chuẩn bị thi công dịch vụ.");
        notificationDAO.notifyAssignedTechniciansByBookingId(bookingId,
                "Xe đã check-in sẵn sàng thi công (Job #" + jobId + ")",
                "Khách hàng đã bàn giao xe (ODO " + odometer + " km). Có thể bắt đầu thi công công việc.");
        return jobId;
    }

    /** Tải thêm ảnh BEFORE/AFTER cho thẻ công việc. */
    private int handlePhotoUpload(HttpServletRequest request, User user, List<Path> storedFiles, AuditInfo audit)
            throws SQLException, IOException, ServletException {
        audit.action = "INSPECTION_PHOTO_UPLOAD";
        int jobId = readId(request, "jobId");
        audit.entityId = jobId;
        String photoStage = request.getParameter("photoStage");
        String photoCaption = request.getParameter("photoCaption");
        List<String> photoNames = savePhotos(request, storedFiles);
        workOrderService.addPhotos(jobId, photoNames, photoStage, photoCaption, user);
        storedFiles.clear();
        audit.summary = "Tải lên " + photoNames.size() + " ảnh kiểm tra Job Card #" + jobId;
        audit.newValue = AuditLogService.mapOf("jobId", jobId, "photoCount", photoNames.size(),
                "photoStage", photoStage, "caption", photoCaption, "files", photoNames);
        return jobId;
    }

    /** Thao tác trên thẻ công việc: bắt đầu công đoạn, hoàn thành hạng mục, gửi QC. */
    private int handleJobAction(HttpServletRequest request, User user, String action, AuditInfo audit)
            throws SQLException {
        int jobId = readId(request, "jobId");
        audit.entityId = jobId;
        if ("start".equals(action)) {
            audit.action = "JOB_START";
            workOrderService.start(jobId, user);
            audit.summary = "Bắt đầu thi công Job Card #" + jobId;
            audit.oldValue = AuditLogService.mapOf("jobStatus", "CREATED");
            audit.newValue = AuditLogService.mapOf("jobStatus", "IN_SERVICE", "bookingStatus", "IN_PROGRESS");
        } else if ("completeItem".equals(action)) {
            audit.action = "JOB_ITEM_COMPLETE";
            int itemId = readId(request, "itemId");
            String result = request.getParameter("result");
            workOrderService.completeItem(jobId, itemId, result, user);
            audit.summary = "Hoàn thành hạng mục #" + itemId + " (Job #" + jobId + ")";
            audit.oldValue = AuditLogService.mapOf("itemStatus", "PENDING");
            audit.newValue = AuditLogService.mapOf("jobId", jobId, "itemId", itemId, "itemStatus", "COMPLETED", "result", result);
        } else if ("submitQC".equals(action)) {
            audit.action = "QC_SUBMIT";
            workOrderService.submitQC(jobId, user);
            audit.summary = "Gửi kiểm định QC Job Card #" + jobId;
            audit.oldValue = AuditLogService.mapOf("jobStatus", "IN_SERVICE");
            audit.newValue = AuditLogService.mapOf("jobStatus", "QC_PENDING");
        } else {
            throw new IllegalArgumentException("Hành động không hợp lệ.");
        }
        return jobId;
    }

    /** Dịch vụ phát sinh: kỹ thuật viên đề xuất, khách hàng đồng ý hoặc từ chối. */
    private int handleAdditionalService(HttpServletRequest request, User user, String action, AuditInfo audit)
            throws SQLException {
        audit.entityType = "ADDITIONAL_SERVICE";
        if ("approve".equals(action) || "reject".equals(action)) {
            boolean approved = "approve".equals(action);
            audit.action = approved ? "ADDITIONAL_SERVICE_APPROVE" : "ADDITIONAL_SERVICE_REJECT";
            int requestId = readId(request, "requestId");
            audit.entityId = requestId;
            workOrderService.approve(requestId, approved, user);
            audit.summary = (approved ? "Duyệt" : "Từ chối") + " dịch vụ phát sinh #" + requestId;
            audit.oldValue = AuditLogService.mapOf("customerApproved", "PENDING");
            audit.newValue = AuditLogService.mapOf("requestId", requestId, "customerApproved", approved ? "APPROVED" : "REJECTED");
            notificationDAO.notifyAssignedTechniciansByRequestId(requestId,
                    "Khách hàng " + (approved ? "đã duyệt" : "từ chối") + " dịch vụ phát sinh #" + requestId,
                    "Yêu cầu dịch vụ phát sinh #" + requestId + " vừa được phản hồi: "
                            + (approved ? "Chấp thuận thi công" : "Từ chối") + ".");
            return 0;
        }
        if ("propose".equals(action)) {
            audit.action = "ADDITIONAL_SERVICE_PROPOSE";
            int jobId = readId(request, "jobId");
            audit.entityId = jobId;
            int serviceId = readId(request, "serviceId");
            String reason = request.getParameter("reason");
            BigDecimal cost = WorkOrderRules.price(request.getParameter("cost"));
            workOrderService.propose(jobId, serviceId, reason, cost, user);
            audit.summary = "Đề xuất dịch vụ phát sinh cho Job Card #" + jobId;
            audit.newValue = AuditLogService.mapOf("jobId", jobId, "serviceId", serviceId, "estimatedCost", cost, "reason", reason);
            notificationDAO.notifyCustomerByJobId(jobId,
                    "Đề xuất dịch vụ phát sinh cần xác nhận (Job #" + jobId + ")",
                    "Kỹ thuật viên đề xuất dịch vụ phát sinh (chi phí dự kiến " + cost + " đ): " + (reason == null ? "" : reason));
            return jobId;
        }
        throw new IllegalArgumentException("Hành động không hợp lệ.");
    }

    /**
     * Nghiệm thu QC: "reviewed" là các hạng mục được kiểm, "passed" là các hạng mục đạt.
     * Đạt toàn bộ thì PASSED, còn lại phải làm lại (REWORK_REQUIRED).
     */
    private int handleQualityReview(HttpServletRequest request, User user, AuditInfo audit) throws SQLException {
        audit.action = "QC_REVIEW";
        audit.entityType = "QC";
        int jobId = readId(request, "jobId");
        audit.entityId = jobId;
        int checkerId = workOrderService.actorStaffId(user);
        Set<Integer> passed = readIdSet(request, "passed");
        Set<Integer> reviewed = readIdSet(request, "reviewed");
        String notes = request.getParameter("notes");
        workOrderService.qc(jobId, checkerId, passed, reviewed, notes, user);

        boolean allPassed = passed.equals(reviewed);
        String outcome = allPassed ? "PASSED" : "REWORK_REQUIRED";
        audit.summary = "Nghiệm thu QC Job Card #" + jobId + ": " + outcome;
        audit.oldValue = AuditLogService.mapOf("jobStatus", "QC_PENDING");
        audit.newValue = AuditLogService.mapOf("jobId", jobId, "checkerId", checkerId, "outcome", outcome,
                "passedCount", passed.size(), "reviewedCount", reviewed.size(), "notes", notes);
        String technicianMessage = allPassed ? "Đạt chất lượng." : "Cần làm lại - " + (notes == null ? "" : notes);
        notificationDAO.notifyAssignedTechniciansByJobId(jobId,
                "Kết quả kiểm định QC Job #" + jobId + ": " + (allPassed ? "Đạt" : "Cần làm lại"),
                "Kiểm định viên đã đánh giá Job #" + jobId + ": " + technicianMessage);
        if (allPassed) {
            notificationDAO.notifyCustomerByJobId(jobId,
                    "Xe đã hoàn tất kiểm định chất lượng (Job #" + jobId + ")",
                    "Các hạng mục chăm sóc xe đã đạt QC và sẵn sàng lập hóa đơn bàn giao.");
        }
        return jobId;
    }

    // ============================================================ Ảnh kiểm tra

    /**
     * Lưu các ảnh trong trường "photos" ra thư mục ảnh với tên ngẫu nhiên (UUID).
     * Kiểm tra toàn bộ ảnh trước, chỉ ghi xuống đĩa khi tất cả đều hợp lệ.
     */
    private List<String> savePhotos(HttpServletRequest request, List<Path> storedFiles)
            throws IOException, ServletException {
        if (!isMultipart(request)) {
            return List.of();
        }
        List<byte[]> images = new ArrayList<>();
        List<String> extensions = new ArrayList<>();
        for (Part part : request.getParts()) {
            String fileName = part.getSubmittedFileName();
            if (!"photos".equals(part.getName()) || fileName == null || fileName.isBlank()) {
                continue;
            }
            if (part.getSize() == 0 || part.getSize() > MAX_PHOTO_BYTES || images.size() >= MAX_PHOTOS) {
                throw new IllegalArgumentException("Tối đa 10 ảnh, mỗi ảnh từ 1 byte đến 5 MB.");
            }
            byte[] bytes;
            try (InputStream input = part.getInputStream()) {
                bytes = input.readNBytes(MAX_PHOTO_BYTES + 1);
            }
            extensions.add(validateImage(bytes, part.getContentType()));
            images.add(bytes);
        }
        List<String> names = new ArrayList<>();
        Path folder = photoFolder();
        for (int i = 0; i < images.size(); i++) {
            String name = UUID.randomUUID() + "." + extensions.get(i);
            Path file = folder.resolve(name);
            storedFiles.add(file);
            Files.write(file, images.get(i), StandardOpenOption.CREATE_NEW);
            names.add(name);
        }
        return names;
    }

    /**
     * Kiểm tra nội dung thật của ảnh (không tin phần mở rộng tệp): chỉ nhận JPEG/PNG,
     * MIME khớp định dạng, tối đa 5 MB và 20 triệu điểm ảnh. Trả về phần mở rộng "jpg" hoặc "png".
     */
    public static String validateImage(byte[] bytes, String mimeType) throws IOException {
        if (bytes.length == 0 || bytes.length > MAX_PHOTO_BYTES) {
            throw new IllegalArgumentException("Ảnh vượt giới hạn 5 MB.");
        }
        try (ImageInputStream stream = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) {
                throw new IllegalArgumentException("Tệp không phải ảnh JPEG/PNG hợp lệ.");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(stream, true, true);
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                boolean isJpeg = format.equals("jpeg") || format.equals("jpg");
                boolean isPng = format.equals("png");
                boolean mimeMatches = isJpeg ? "image/jpeg".equals(mimeType) : isPng && "image/png".equals(mimeType);
                if (!mimeMatches) {
                    throw new IllegalArgumentException("Chỉ chấp nhận JPEG/PNG đúng định dạng.");
                }
                if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_PHOTO_PIXELS) {
                    throw new IllegalArgumentException("Ảnh tối đa 20 triệu điểm ảnh.");
                }
                if (reader.read(0) == null) {
                    throw new IllegalArgumentException("Ảnh bị hỏng.");
                }
                return isJpeg ? "jpg" : "png";
            } finally {
                reader.dispose();
            }
        } catch (IIOException e) {
            throw new IllegalArgumentException("Ảnh bị hỏng.");
        }
    }

    /** Trả ảnh về trình duyệt sau khi đã kiểm tra quyền xem và chống truy cập ngoài thư mục ảnh. */
    private void servePhoto(HttpServletRequest request, HttpServletResponse response, User user)
            throws SQLException, IOException {
        Map<String, Object> photo = workOrderService.photo(readId(request, "photoId"), user);
        String name = (String) photo.get("photo_url");
        if (name == null || !name.matches("[a-f0-9-]{36}\\.(jpg|png)")) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Path folder = photoFolder();
        Path file = folder.resolve(name).normalize();
        if (!file.getParent().equals(folder) || !Files.isRegularFile(file)) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        response.setContentType(name.endsWith(".png") ? "image/png" : "image/jpeg");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Cache-Control", "private, no-store");
        response.setContentLengthLong(Files.size(file));
        Files.copy(file, response.getOutputStream());
    }

    /** Thư mục lưu ảnh: tham số "inspectionPhotoDirectory" hoặc mặc định {catalina.base}/carcare-inspections. */
    private Path photoFolder() throws IOException {
        String configured = getServletContext().getInitParameter("inspectionPhotoDirectory");
        Path folder;
        if (configured == null) {
            String base = System.getProperty("catalina.base", System.getProperty("java.io.tmpdir"));
            folder = Path.of(base, "carcare-inspections");
        } else {
            folder = Path.of(configured);
        }
        return Files.createDirectories(folder.toAbsolutePath().normalize());
    }

    // ================================================================ Tiện ích

    /** Phân quyền theo màn hình (AuthFilter đã chặn trước theo vai trò, đây là lớp kiểm tra thứ hai). */
    private boolean canAccess(User user, String path) {
        boolean technician = user.hasRole("TECHNICIAN");
        if ("/additional-services".equals(path)) {
            return workOrderService.frontDesk(user) || technician || user.hasRole("CUSTOMER");
        }
        if ("/checkin".equals(path)) {
            return workOrderService.frontDesk(user);
        }
        return workOrderService.frontDesk(user) || technician;
    }

    private static boolean isMultipart(HttpServletRequest request) {
        String contentType = request.getContentType();
        return contentType != null && contentType.toLowerCase(Locale.ROOT).startsWith("multipart/form-data");
    }

    /** Đọc tham số mã số nguyên dương; sai định dạng thì báo lỗi nghiệp vụ. */
    private int readId(HttpServletRequest request, String name) {
        try {
            int value = Integer.parseInt(request.getParameter(name));
            if (value > 0) {
                return value;
            }
        } catch (RuntimeException ignored) {
            // rơi xuống thông báo lỗi bên dưới
        }
        throw new IllegalArgumentException("Mã dữ liệu không hợp lệ: " + name);
    }

    private int readPage(HttpServletRequest request) {
        String raw = request.getParameter("page");
        if (raw == null || raw.isBlank()) return 1;
        try { return Math.max(1, Integer.parseInt(raw)); }
        catch (NumberFormatException e) { throw new IllegalArgumentException("Số trang không hợp lệ."); }
    }

    /** Đọc danh sách mã hạng mục (checkbox) thành tập số nguyên. */
    private Set<Integer> readIdSet(HttpServletRequest request, String name) {
        Set<Integer> values = new HashSet<>();
        String[] raw = request.getParameterValues(name);
        if (raw != null) {
            for (String value : raw) {
                try {
                    values.add(Integer.parseInt(value));
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("Hạng mục QC không hợp lệ.");
                }
            }
        }
        return values;
    }

    private void forward(HttpServletRequest request, HttpServletResponse response, String view)
            throws ServletException, IOException {
        request.getRequestDispatcher("/WEB-INF/views/job/" + view + ".jsp").forward(request, response);
    }

    private void sendDatabaseError(HttpServletResponse response, SQLException e) throws IOException {
        LOG.log(Level.SEVERE, "Work-order database operation failed", e);
        response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                "Không thể lưu/đọc dữ liệu. Kiểm tra kết nối CSDL và cấu trúc bảng thẻ công việc rồi thử lại.");
    }
}
