package com.carcare.service;

import static com.carcare.service.WorkOrderRules.intake;
import static com.carcare.service.WorkOrderRules.price;
import static com.carcare.service.WorkOrderRules.require;
import static com.carcare.service.WorkOrderRules.text;

import com.carcare.dal.DBContext;
import com.carcare.dal.JobDAO;
import com.carcare.model.User;
import com.carcare.model.enums.BookingStatus;
import com.carcare.model.enums.JobCardStatus;
import com.carcare.model.enums.QualityCheckStatus;
import com.carcare.util.BusinessRuleValidator;
import com.carcare.util.SecurityUtil;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Service điều phối vòng đời Thẻ công việc (Job Card):
 * tiếp nhận xe (Check-in), thi công hạng mục, dịch vụ phát sinh, kiểm định QC và bàn giao thanh toán.
 *
 * Mỗi thao tác thay đổi dữ liệu chạy trong một transaction:
 *   mở kết nối (autoCommit=false) -> khóa Job Card bằng UPDLOCK, HOLDLOCK -> kiểm tra quy tắc -> cập nhật -> commit.
 * Nếu có lỗi (vi phạm quy tắc hoặc lỗi SQL) thì rollback toàn bộ.
 * Mọi câu SQL nằm trong {@link JobDAO}.
 */
public class WorkOrderService {

    /** Trạng thái Job Card còn cho phép thi công / đề xuất phát sinh. */
    private static final Set<String> WORKABLE_STATUSES = Set.of("CREATED", "INSPECTING", "IN_SERVICE");
    private static final String NOT_ASSIGNED = "Bạn không được phân công công việc này.";

    private final JobDAO jobDAO = new JobDAO();

    // =====================================================================
    // Phân quyền
    // =====================================================================

    /** Lễ tân / quản lý / quản trị: được tiếp nhận xe và xem mọi công việc. */
    public boolean frontDesk(User user) {
        return SecurityUtil.isFrontDesk(user);
    }

    /** Quản lý hoặc quản trị: được thao tác thay kỹ thuật viên. */
    public boolean supervisor(User user) {
        return WorkflowAccess.supervisor(user);
    }

    public int actorStaffId(User user) throws SQLException {
        try (Connection c = DBContext.getConnection()) {
            return jobDAO.findActiveStaffIdByUser(c, user.getUserId());
        }
    }

    /** Presentation decisions use the same rules as commands; POST always rechecks under locks. */
    private void accessFlags(Connection c, Map<String, Object> job, User user) throws SQLException {
        int self = jobDAO.activeStaffIdOrZero(c, user.getUserId());
        List<Map<String, Object>> assignments = jobDAO.lockActiveAssignments(c, job.get("booking_id"));
        boolean liveBooking = Set.of("CHECKED_IN", "IN_PROGRESS").contains(job.get("booking_status"));
        boolean canWork = liveBooking && WorkflowAccess.canWork(user, self, assignments);
        int jobId = JobDAO.number(job, "job_id");
        boolean qcReady = jobDAO.hasItems(c, jobId) && !jobDAO.hasUnfinishedItems(c, jobId)
                && !jobDAO.hasPendingRequests(c, jobId);
        job.put("can_work", canWork);
        job.put("actor_staff_id", self);
        job.put("can_qc", qcReady && "IN_PROGRESS".equals(job.get("booking_status")) && WorkflowAccess.canQc(user, self,
                jobDAO.participated(c, job.get("booking_id"), self), String.valueOf(job.get("status"))));
        job.put("can_upload", liveBooking && (frontDesk(user) || canWork) && WORKABLE_STATUSES.contains(job.get("status")));
        job.put("can_submit_qc", canWork && "IN_SERVICE".equals(job.get("status")) && qcReady);
    }

    /** Có công đoạn nào trong danh sách do nhân viên này phụ trách không? */
    private static boolean hasTechnician(List<Map<String, Object>> assignments, int staffId) {
        for (Map<String, Object> assignment : assignments) {
            if (JobDAO.number(assignment, "technician_id") == staffId) {
                return true;
            }
        }
        return false;
    }

    /**
     * Kiểm tra người dùng được thao tác trên Job Card đã khóa và trả về các công đoạn (đã khóa).
     * Kỹ thuật viên phải có ít nhất một công đoạn trong lịch; quản lý được làm thay.
     * Đồng thời gắn lại Job Card với công đoạn đầu tiên nếu liên kết cũ không còn hiệu lực.
     */
    private List<Map<String, Object>> requireAssigned(Connection c, Map<String, Object> job, User user) throws SQLException {
        require(Set.of("CHECKED_IN", "IN_PROGRESS").contains(job.get("booking_status")), "Lịch hẹn không còn cho phép thi công.");
        List<Map<String, Object>> assignments = jobDAO.lockActiveAssignments(c, job.get("booking_id"));
        require(!assignments.isEmpty(), "Công việc chưa được phân công khoang và kỹ thuật viên.");

        if (!supervisor(user)) {
            require(user.hasRole("TECHNICIAN"), NOT_ASSIGNED);
            int selfStaffId = jobDAO.findActiveStaffIdByUser(c, user.getUserId());
            require(hasTechnician(assignments, selfStaffId), NOT_ASSIGNED);
        }

        Object linkedAssignmentId = job.get("assignment_id");
        boolean linkStillActive = false;
        if (linkedAssignmentId != null) {
            for (Map<String, Object> assignment : assignments) {
                if (assignment.get("assignment_id").equals(linkedAssignmentId)) {
                    linkStillActive = true;
                    break;
                }
            }
        }
        if (!linkStillActive) {
            jobDAO.linkAssignment(c, job.get("job_id"), assignments.get(0).get("assignment_id"));
        }
        return assignments;
    }

    /**
     * Kiểm tra quyền xem Job Card: lễ tân xem tất cả, khách hàng chỉ xem xe của mình,
     * kỹ thuật viên xem việc được phân công, việc đang chờ QC hoặc phiếu mình đã kiểm định.
     */
    private void requireVisible(Connection c, Map<String, Object> job, User user) throws SQLException {
        if (frontDesk(user)) {
            return;
        }
        if (user.hasRole("TECHNICIAN") && jobDAO.visibleToTechnician(c, job.get("job_id"), user.getUserId())) {
            return;
        }
        if (user.hasRole("CUSTOMER")) {
            jobDAO.requireCustomerOwner(c, job.get("customer_id"), user.getUserId());
            return;
        }
        require(false, NOT_ASSIGNED);
    }

    // =====================================================================
    // Đọc dữ liệu cho màn hình
    // =====================================================================

    public List<Map<String, Object>> staffList() throws SQLException {
        return jobDAO.findActiveStaff();
    }

    public List<Map<String, Object>> serviceList() throws SQLException {
        return jobDAO.findActiveServices();
    }

    public List<Map<String, Object>> search(String query) throws SQLException {
        return jobDAO.searchOpenBookings(text(query, 50, false));
    }

    public Map<String, Object> checkInBooking(int bookingId) throws SQLException {
        try (Connection c = DBContext.beginTransaction()) {
            try {
                Map<String, Object> booking = jobDAO.lockBooking(c, bookingId);
                boolean eligible = "CONFIRMED".equals(booking.get("status"))
                        && !jobDAO.hasJobCard(c, bookingId) && jobDAO.hasBookingServices(c, bookingId);
                DBContext.commit(c);
                return eligible ? booking : null;
            } catch (SQLException | RuntimeException e) { DBContext.rollback(c); throw e; }
        }
    }

    /** Danh sách công việc theo menu; kỹ thuật viên chỉ thấy việc của mình. */
    public List<Map<String, Object>> jobsByRoute(User user, String routePath, String statusFilter) throws SQLException {
        Integer technicianUserId = null;
        if (!frontDesk(user)) {
            require(user.hasRole("TECHNICIAN"), "Bạn không có quyền xem công việc.");
            technicianUserId = user.getUserId();
        }
        return jobDAO.findJobs(technicianUserId, routePath, jobStatusFilter(statusFilter));
    }

    public static String jobStatusFilter(String value) {
        String status = value == null || value.isBlank() ? "ALL" : value.trim().toUpperCase(java.util.Locale.ROOT);
        require(Set.of("ALL","CREATED","INSPECTING","IN_SERVICE","QC_PENDING","QC_PASSED","DONE",
                "PASSED","FAILED","REWORK_REQUIRED").contains(status), "Bộ lọc trạng thái không hợp lệ.");
        return status;
    }

    public JobDAO.JobPage jobPage(User user, String routePath, String status, String query, int page) throws SQLException {
        require(frontDesk(user) || user.hasRole("TECHNICIAN"), "Bạn không có quyền xem công việc.");
        return jobDAO.findJobPage(frontDesk(user) ? null : user.getUserId(), routePath,
                jobStatusFilter(status), text(query,80,false), page);
    }

    /** Chi tiết Job Card sau khi kiểm tra quyền xem (khóa ngắn để đọc nhất quán). */
    public Map<String, Object> detail(int jobId, User user) throws SQLException {
        try (Connection c = DBContext.beginTransaction()) {
            try {
                Map<String, Object> locked = jobDAO.lockJob(c, jobId);
                requireVisible(c, locked, user);
                Map<String, Object> job = jobDAO.findJobDetail(c, jobId);
                accessFlags(c, job, user);
                DBContext.commit(c);
                return job;
            } catch (SQLException | RuntimeException e) {
                DBContext.rollback(c);
                throw e;
            }
        }
    }

    public List<Map<String, Object>> assignments(int jobId, User user) throws SQLException {
        Map<String, Object> job = detail(jobId, user);
        return jobDAO.findAssignments(JobDAO.number(job, "booking_id"));
    }

    public List<Map<String, Object>> items(int jobId, User user) throws SQLException {
        Map<String, Object> job = detail(jobId, user);
        List<Map<String, Object>> items = jobDAO.findItems(jobId);
        List<Map<String, Object>> assignments = jobDAO.findAssignments(JobDAO.number(job, "booking_id"));
        int self = ((Number) job.get("actor_staff_id")).intValue();
        for (Map<String, Object> item : items) {
            item.put("can_complete", Boolean.TRUE.equals(job.get("can_work"))
                    && assignments.stream().anyMatch(a -> String.valueOf(a.get("bay_type")).equalsIgnoreCase(String.valueOf(item.get("bay_type")))
                    && (supervisor(user) || JobDAO.number(a, "technician_id") == self)));
        }
        return items;
    }

    public List<Map<String, Object>> inspections(int jobId, User user) throws SQLException {
        detail(jobId, user);
        return jobDAO.findInspections(jobId);
    }

    /** Ảnh hiện trạng; tách nhãn "[BEFORE]"/"[AFTER]" ở đầu chú thích thành photo_stage và caption_text. */
    public List<Map<String, Object>> photos(int jobId, User user) throws SQLException {
        detail(jobId, user);
        List<Map<String, Object>> list = jobDAO.findPhotos(jobId);
        for (Map<String, Object> row : list) {
            String rawCaption = row.get("caption") == null ? "" : String.valueOf(row.get("caption")).trim();
            String stage = "BEFORE";
            String cleanCaption = rawCaption;
            if (rawCaption.startsWith("[AFTER]")) {
                stage = "AFTER";
                cleanCaption = rawCaption.substring(7).trim();
            } else if (rawCaption.startsWith("[BEFORE]")) {
                cleanCaption = rawCaption.substring(8).trim();
            }
            row.put("photo_stage", stage);
            row.put("caption_text", cleanCaption);
        }
        return list;
    }

    /** Một ảnh, sau khi kiểm tra người dùng được xem Job Card chứa ảnh đó. */
    public Map<String, Object> photo(int photoId, User user) throws SQLException {
        try (Connection c = DBContext.getConnection()) {
            Map<String, Object> photo = jobDAO.findPhoto(c, photoId);
            requireVisible(c, jobDAO.findJobWithCustomer(c, photo.get("job_id")), user);
            return photo;
        }
    }

    public List<Map<String, Object>> requests(int jobId, User user) throws SQLException {
        detail(jobId, user);
        return jobDAO.findAdditionalRequests(jobId);
    }

    public List<Map<String, Object>> customerRequests(User user) throws SQLException {
        return jobDAO.findCustomerRequests(user.getUserId());
    }

    public List<Map<String, Object>> quality(int jobId, User user) throws SQLException {
        detail(jobId, user);
        return jobDAO.findQualityChecks(jobId);
    }

    /** Chuẩn hóa nhãn BEFORE/AFTER và chú thích lưu vào inspection_photos.caption. */
    public static String formatPhotoCaption(String stage, String caption) {
        String cleanStage = "AFTER".equalsIgnoreCase(stage) ? "AFTER" : "BEFORE";
        String cleanText = text(caption, 200, false).replaceAll("^\\[(BEFORE|AFTER)\\]\\s*", "");
        return cleanText.isEmpty() ? "[" + cleanStage + "]" : "[" + cleanStage + "] " + cleanText;
    }

    // =====================================================================
    // Tiếp nhận xe (Check-in) và ảnh
    // =====================================================================

    /** Tiếp nhận xe với ảnh mặc định là ảnh trước khi làm (BEFORE), không chú thích. */
    public int checkIn(int bookingId, int inspectorId, int odometer, String fuel, String exterior, String belongings,
                       List<String> photos, User user) throws SQLException {
        return checkIn(bookingId, inspectorId, odometer, fuel, exterior, belongings, photos, "BEFORE", null, user);
    }

    /**
     * Tiếp nhận xe (Check-in): khóa lịch CONFIRMED, mở Job Card, lưu biên bản kiểm tra và ảnh,
     * chép các hạng mục dịch vụ đã đặt, chuyển lịch sang CHECKED_IN và ghi lịch sử.
     */
    public int checkIn(int bookingId, int inspectorId, int odometer, String fuel, String exterior, String belongings,
                       List<String> photos, String photoStage, String photoCaption, User user) throws SQLException {
        require(frontDesk(user), "Chỉ bộ phận tiếp nhận được check-in.");
        intake(odometer, fuel);
        String condition = text(exterior, 5000, true);
        String goods = text(belongings, 2000, false);
        String storedCaption = formatPhotoCaption(photoStage, photoCaption);

        require(photoStage == null || "BEFORE".equalsIgnoreCase(photoStage), "Ảnh tiếp nhận phải là ảnh BEFORE.");

        try (Connection c = DBContext.beginTransaction()) {
            try {
                Map<String, Object> booking = jobDAO.lockBooking(c, bookingId);
                require("CONFIRMED".equals(booking.get("status")), "Chỉ tiếp nhận lịch đã xác nhận và chưa check-in.");
                require(!jobDAO.hasJobCard(c, bookingId), "Lịch đã có thẻ công việc.");
                require(jobDAO.hasBookingServices(c, bookingId), "Lịch chưa có hạng mục dịch vụ.");
                int actorStaffId = jobDAO.findActiveStaffIdByUser(c, user.getUserId());
                require(inspectorId == actorStaffId, "Sai nhân sự tiếp nhận.");

                int jobId = jobDAO.insertJobCard(c, bookingId);
                Object firstAssignmentId = jobDAO.findFirstAssignmentId(c, bookingId);
                if (firstAssignmentId != null) {
                    jobDAO.linkAssignment(c, jobId, firstAssignmentId);
                }
                int inspectionId = jobDAO.insertInspection(c, jobId, inspectorId, odometer, fuel, condition, goods);
                for (String path : photos) {
                    jobDAO.insertPhoto(c, inspectionId, path, storedCaption);
                }
                jobDAO.copyBookingServicesToJob(c, jobId, bookingId);
                jobDAO.updateBookingStatus(c, bookingId, "CHECKED_IN");
                jobDAO.insertBookingHistory(c, bookingId, "CONFIRMED", "CHECKED_IN", user.getUserId(),
                        "Tiếp nhận xe và lập biên bản kiểm tra");

                new AuditLogService().recordSuccess(c, null, user, "WORK_ORDER", "CHECKIN", "JOB_CARD", jobId, "CHECKIN", null, null);
                DBContext.commit(c);
                return jobId;
            } catch (SQLException | RuntimeException e) {
                DBContext.rollback(c);
                throw e;
            }
        }
    }

    /** Bổ sung ảnh vào biên bản kiểm tra mới nhất (không cho phép khi công việc đã nghiệm thu). */
    public void addPhotos(int jobId, List<String> paths, String photoStage, String photoCaption, User user) throws SQLException {
        require(!paths.isEmpty(), "Vui lòng chọn ảnh.");
        String storedCaption = formatPhotoCaption(photoStage, photoCaption);

        try (Connection c = DBContext.beginTransaction()) {
            try {
                Map<String, Object> job = jobDAO.lockJob(c, jobId);
                require(WORKABLE_STATUSES.contains(job.get("status")), "Chỉ bổ sung ảnh trước khi gửi QC.");
                require(Set.of("CHECKED_IN", "IN_PROGRESS").contains(job.get("booking_status")), "Lịch hẹn không còn cho phép bổ sung ảnh.");
                if (!frontDesk(user)) {
                    requireAssigned(c, job, user);
                }
                Object inspectionId = jobDAO.findLatestInspectionId(c, jobId);
                for (String path : paths) {
                    jobDAO.insertPhoto(c, inspectionId, path, storedCaption);
                }
                new AuditLogService().recordSuccess(c, null, user, "WORK_ORDER", "PHOTOS_ADDED", "JOB_CARD", jobId, "PHOTOS_ADDED", null, null);
                DBContext.commit(c);
            } catch (SQLException | RuntimeException e) {
                DBContext.rollback(c);
                throw e;
            }
        }
    }

    // =====================================================================
    // Thi công
    // =====================================================================

    /**
     * Bắt đầu thi công: Job Card -> IN_SERVICE, lịch hẹn -> IN_PROGRESS (ghi lịch sử),
     * và bắt đầu công đoạn ASSIGNED đầu tiên của người thao tác (khoang -> OCCUPIED).
     */
    public void start(int jobId, User user) throws SQLException {
        try (Connection c = DBContext.beginTransaction()) {
            try {
                Map<String, Object> job = jobDAO.lockJob(c, jobId);
                List<Map<String, Object>> assignments = requireAssigned(c, job, user);

                boolean checkedIn = jobDAO.hasInspection(c, jobId);
                BookingStatus bookingStatus = BookingStatus.valueOf((String) job.get("booking_status"));
                require(BusinessRuleValidator.canStartJob(bookingStatus, checkedIn), "Xe chưa được tiếp nhận hợp lệ.");
                String jobStatus = String.valueOf(job.get("status"));
                require(WORKABLE_STATUSES.contains(jobStatus), "Trạng thái không cho phép bắt đầu.");
                require("IN_SERVICE".equals(jobStatus) || "CHECKED_IN".equals(job.get("booking_status")),
                        "Trạng thái lịch và thẻ công việc không nhất quán.");

                // Kỹ thuật viên bắt đầu công đoạn của chính mình; quản lý bắt đầu công đoạn ASSIGNED đầu tiên
                Integer selfStaffId = supervisor(user) ? null : jobDAO.findActiveStaffIdByUser(c, user.getUserId());
                Map<String, Object> stageToStart = null;
                for (Map<String, Object> assignment : assignments) {
                    boolean mine = selfStaffId == null || JobDAO.number(assignment, "technician_id") == selfStaffId;
                    if (mine && "ASSIGNED".equals(assignment.get("status"))) {
                        stageToStart = assignment;
                        break;
                    }
                }

                if ("IN_SERVICE".equals(jobStatus)) {
                    require(stageToStart != null, "Công đoạn hiện tại đã được bắt đầu hoặc hoàn tất.");
                } else {
                    jobDAO.startJob(c, jobId);
                }
                if (!"IN_PROGRESS".equals(job.get("booking_status"))) {
                    jobDAO.updateBookingStatus(c, job.get("booking_id"), "IN_PROGRESS");
                    jobDAO.insertBookingHistory(c, job.get("booking_id"), job.get("booking_status"), "IN_PROGRESS",
                            user.getUserId(), "Kỹ thuật viên bắt đầu thi công Job Card #" + jobId);
                }
                if (stageToStart != null) {
                    jobDAO.requireStageAvailable(c, stageToStart);
                    jobDAO.startAssignment(c, stageToStart.get("assignment_id"));
                    jobDAO.occupyBay(c, stageToStart.get("bay_id"));
                }
                new AuditLogService().recordSuccess(c, null, user, "WORK_ORDER", "WORK_STARTED", "JOB_CARD", jobId, "WORK_STARTED", null, null);
                DBContext.commit(c);
            } catch (SQLException | RuntimeException e) {
                DBContext.rollback(c);
                throw e;
            }
        }
    }

    /**
     * Hoàn thành một hạng mục. Mỗi hạng mục thuộc một loại khoang (bay_type) và chỉ kỹ thuật viên
     * của công đoạn cùng loại khoang được cập nhật. Khi mọi hạng mục của loại khoang đó đã xong
     * và không còn phát sinh chờ duyệt, công đoạn được đóng và khoang được giải phóng.
     */
    public void completeItem(int jobId, int itemId, String result, User user) throws SQLException {
        String note = text(result, 4000, true);

        try (Connection c = DBContext.beginTransaction()) {
            try {
                Map<String, Object> job = jobDAO.lockJob(c, jobId);
                List<Map<String, Object>> assignments = requireAssigned(c, job, user);
                require("IN_SERVICE".equals(job.get("status")), "Cần bắt đầu công việc trước khi cập nhật.");

                Map<String, Object> item = jobDAO.lockItem(c, itemId, jobId);
                require(!"COMPLETED".equals(item.get("status")), "Hạng mục đã hoàn thành.");
                require(item.get("additional_request_id") == null || "APPROVED".equals(item.get("customer_approved")),
                        "Dịch vụ phát sinh chưa được duyệt.");

                // Các công đoạn cùng loại khoang với hạng mục
                String itemBayType = String.valueOf(item.get("bay_type"));
                List<Map<String, Object>> stageAssignments = new ArrayList<>();
                for (Map<String, Object> assignment : assignments) {
                    if (itemBayType.equalsIgnoreCase(String.valueOf(assignment.get("bay_type")))
                            && (supervisor(user) || JobDAO.number(assignment, "technician_id")
                            == jobDAO.findActiveStaffIdByUser(c, user.getUserId()))) {
                        stageAssignments.add(assignment);
                    }
                }
                require(!stageAssignments.isEmpty(), "Hạng mục chưa được điều phối công đoạn phù hợp.");
                if (!supervisor(user)) {
                    int selfStaffId = jobDAO.findActiveStaffIdByUser(c, user.getUserId());
                    require(hasTechnician(stageAssignments, selfStaffId),
                            "Hạng mục thuộc công đoạn " + itemBayType + " do kỹ thuật viên khác phụ trách.");
                }

                // Công đoạn chưa bắt đầu thì bắt đầu luôn
                for (Map<String, Object> stage : stageAssignments) {
                    if ("ASSIGNED".equals(stage.get("status"))) {
                        jobDAO.requireStageAvailable(c, stage);
                        jobDAO.startAssignment(c, stage.get("assignment_id"));
                        jobDAO.occupyBay(c, stage.get("bay_id"));
                    }
                }
                jobDAO.completeItem(c, itemId, note);

                boolean stageHasUnfinished = jobDAO.hasUnfinishedItemsForBayType(c, jobId, itemBayType);
                boolean stageHasPending = jobDAO.hasPendingRequestsForBayType(c, jobId, itemBayType);
                if (!stageHasUnfinished && !stageHasPending) {
                    for (Map<String, Object> stage : stageAssignments) {
                        jobDAO.completeInProgressAssignment(c, stage.get("assignment_id"));
                        jobDAO.releaseBay(c, stage.get("bay_id"));
                    }
                }
                new AuditLogService().recordSuccess(c, null, user, "WORK_ORDER", "ITEM_COMPLETED", "JOB_CARD", jobId, "ITEM_COMPLETED", null, null);
                DBContext.commit(c);
            } catch (SQLException | RuntimeException e) {
                DBContext.rollback(c);
                throw e;
            }
        }
    }

    /** Gửi kiểm định: mọi hạng mục đã xong và không còn phát sinh chờ khách duyệt. */
    public void submitQC(int jobId, User user) throws SQLException {
        try (Connection c = DBContext.beginTransaction()) {
            try {
                Map<String, Object> job = jobDAO.lockJob(c, jobId);
                requireAssigned(c, job, user);
                require("IN_SERVICE".equals(job.get("status")), "Chỉ gửi QC khi đang thi công.");
                require(jobDAO.hasItems(c, jobId), "Chưa có hạng mục.");
                require(!jobDAO.hasUnfinishedItems(c, jobId), "Còn hạng mục chưa hoàn thành.");
                require(!jobDAO.hasPendingRequests(c, jobId), "Còn dịch vụ phát sinh chờ khách hàng phản hồi.");
                jobDAO.updateJobStatus(c, jobId, "QC_PENDING");
                new AuditLogService().recordSuccess(c, null, user, "WORK_ORDER", "QC_SENT", "JOB_CARD", jobId, "QC_SENT", null, null);
                DBContext.commit(c);
            } catch (SQLException | RuntimeException e) {
                DBContext.rollback(c);
                throw e;
            }
        }
    }

    // =====================================================================
    // Dịch vụ phát sinh
    // =====================================================================

    /** Kỹ thuật viên đề xuất dịch vụ phát sinh trong quá trình thi công (chờ khách phê duyệt trước khi tính tiền). */
    public void propose(int jobId, int serviceId, String reason, BigDecimal cost, User user) throws SQLException {
        String note = text(reason, 4000, true);
        price(cost.toPlainString());

        try (Connection c = DBContext.beginTransaction()) {
            try {
                Map<String, Object> job = jobDAO.lockJob(c, jobId);
                requireAssigned(c, job, user);
                require(WORKABLE_STATUSES.contains(job.get("status")), "Không thể đề xuất ở trạng thái này.");
                jobDAO.requireActiveService(c, serviceId);
                require(!jobDAO.hasOpenRequest(c, jobId, serviceId), "Dịch vụ đã được đề xuất.");
                jobDAO.insertAdditionalRequest(c, jobId, serviceId, note, cost);
                new AuditLogService().recordSuccess(c, null, user, "WORK_ORDER", "ADDITIONAL_PROPOSED", "JOB_CARD", jobId, "ADDITIONAL_PROPOSED", null, null);
                DBContext.commit(c);
            } catch (SQLException | RuntimeException e) {
                DBContext.rollback(c);
                throw e;
            }
        }
    }

    /** Khách hàng phê duyệt hoặc từ chối dịch vụ phát sinh; chỉ khi APPROVED mới chốt giá và thêm vào job_card_services. */
    public void approve(int requestId, boolean approved, User user) throws SQLException {
        require(user.hasRole("CUSTOMER"), "Chỉ khách hàng được quyết định dịch vụ phát sinh.");

        try (Connection c = DBContext.beginTransaction()) {
            try {
                // Khóa Job Card trước rồi mới khóa yêu cầu, cùng thứ tự với các thao tác khác để tránh deadlock
                Map<String, Object> job = jobDAO.lockJob(c, jobDAO.findRequestJobId(c, requestId));
                jobDAO.requireCustomerOwner(c, job.get("customer_id"), user.getUserId());
                Map<String, Object> request = jobDAO.lockAdditionalRequest(c, requestId);
                require(Set.of("CHECKED_IN", "IN_PROGRESS").contains(job.get("booking_status")), "Lịch hẹn không còn nhận phản hồi phát sinh.");
                require("PENDING".equals(request.get("customer_approved")), "Yêu cầu đã được phản hồi.");
                require(WORKABLE_STATUSES.contains(job.get("status")), "Công việc không còn nhận dịch vụ phát sinh.");

                jobDAO.updateRequestDecision(c, requestId, approved ? "APPROVED" : "REJECTED");
                if (approved) {
                    jobDAO.insertApprovedItem(c, job.get("job_id"), request.get("service_id"), requestId, request.get("estimated_cost"));
                }
                new AuditLogService().recordSuccess(c, null, user, "WORK_ORDER", "ADDITIONAL_DECIDED", "JOB_CARD", job.get("job_id"), "ADDITIONAL_DECIDED", null, null);
                DBContext.commit(c);
            } catch (SQLException | RuntimeException e) {
                DBContext.rollback(c);
                throw e;
            }
        }
    }

    // =====================================================================
    // Kiểm định chất lượng (QC) và bàn giao
    // =====================================================================

    /**
     * Kiểm định chất lượng (QC): cấm KTV trực tiếp thi công tự nghiệm thu (chống Self-QC).
     * Nếu tất cả hạng mục đạt -> QC_PASSED, đóng mọi công đoạn và giải phóng khoang.
     * Nếu có hạng mục không đạt -> Job Card về IN_SERVICE, hạng mục về PENDING và mở lại công đoạn tương ứng.
     *
     * @param passed   các job_service_id được đánh dấu đạt
     * @param reviewed các job_service_id đã được kiểm (phải đủ toàn bộ hạng mục)
     */
    public void qc(int jobId, int checkerId, Set<Integer> passed, Set<Integer> reviewed, String notes, User user) throws SQLException {
        String note = text(notes, 4000, false);

        try (Connection c = DBContext.beginTransaction()) {
            try {
                Map<String, Object> job = jobDAO.lockJob(c, jobId);
                require(supervisor(user) || user.hasRole("TECHNICIAN"), "Bạn không có quyền kiểm định.");
                require("IN_PROGRESS".equals(job.get("booking_status")), "Lịch hẹn không ở bước thi công và kiểm định.");

                // Chống Self-QC: người kiểm định không được là kỹ thuật viên của bất kỳ công đoạn nào
                List<Map<String, Object>> assignments = jobDAO.lockActiveAssignments(c, job.get("booking_id"));
                int selfStaffId = jobDAO.findActiveStaffIdByUser(c, user.getUserId());
                require(checkerId == selfStaffId, "Sai nhân sự kiểm định.");
                require(WorkflowAccess.canQc(user, selfStaffId,
                        jobDAO.participated(c, job.get("booking_id"), selfStaffId), String.valueOf(job.get("status"))),
                        "Chỉ nhân sự độc lập được kiểm định công việc đang chờ QC (không được Self-QC).");
                require(!jobDAO.hasPendingRequests(c, jobId), "Còn phát sinh chờ duyệt.");

                // Phải kiểm đủ mọi hạng mục, và mọi hạng mục phải đã hoàn thành
                List<Map<String, Object>> items = jobDAO.lockItems(c, jobId);
                Set<Integer> itemIds = new HashSet<>();
                for (Map<String, Object> item : items) {
                    itemIds.add(JobDAO.number(item, "job_service_id"));
                    require("COMPLETED".equals(item.get("status")), "Hạng mục chưa hoàn thành.");
                }
                require(!itemIds.isEmpty() && itemIds.equals(reviewed) && itemIds.containsAll(passed),
                        "Phải kiểm định đầy đủ từng hạng mục.");
                boolean allPassed = passed.equals(itemIds);
                require(allPassed || !note.isBlank(), "Ghi rõ lý do cần làm lại.");

                // Lập checklist "id | dịch vụ | kết quả" và đưa hạng mục không đạt về PENDING
                StringBuilder checklist = new StringBuilder();
                Set<String> passedBayTypes = new HashSet<>();
                Set<String> reworkBayTypes = new HashSet<>();
                for (Map<String, Object> item : items) {
                    int itemId = JobDAO.number(item, "job_service_id");
                    boolean itemPassed = passed.contains(itemId);
                    String bayType = String.valueOf(item.get("bay_type"));
                    checklist.append(itemId).append(" | ").append(item.get("service_name")).append(" | ")
                            .append(itemPassed ? "PASSED" : "REWORK_REQUIRED").append('\n');
                    if (itemPassed) {
                        passedBayTypes.add(bayType);
                    } else {
                        reworkBayTypes.add(bayType);
                        jobDAO.resetItemForRework(c, itemId);
                    }
                }

                jobDAO.insertQualityCheck(c, jobId, checkerId, allPassed ? "PASSED" : "REWORK_REQUIRED", checklist.toString(), note);
                Timestamp completedTime = allPassed ? new Timestamp(System.currentTimeMillis()) : null;
                jobDAO.updateJobAfterQc(c, jobId, allPassed ? "QC_PASSED" : "IN_SERVICE", completedTime);

                if (allPassed) {
                    // Đóng công đoạn đang làm, hoặc công đoạn chưa bắt đầu nhưng các hạng mục của nó đã đạt
                    for (Map<String, Object> assignment : assignments) {
                        String status = String.valueOf(assignment.get("status"));
                        String bayType = String.valueOf(assignment.get("bay_type")).toUpperCase();
                        if ("IN_PROGRESS".equals(status) || ("ASSIGNED".equals(status) && passedBayTypes.contains(bayType))) {
                            jobDAO.completeAssignment(c, assignment.get("assignment_id"));
                        }
                        jobDAO.releaseBay(c, assignment.get("bay_id"));
                    }
                } else {
                    // Mở lại công đoạn đã hoàn tất có hạng mục phải làm lại
                    for (Map<String, Object> assignment : assignments) {
                        String bayType = String.valueOf(assignment.get("bay_type")).toUpperCase();
                        if (reworkBayTypes.contains(bayType) && "COMPLETED".equals(assignment.get("status"))) {
                            jobDAO.reopenAssignment(c, assignment.get("assignment_id"));
                        }
                    }
                }
                new AuditLogService().recordSuccess(c, null, user, "WORK_ORDER", "QC_RESULT", "JOB_CARD", jobId, "QC_RESULT", null, null);
                DBContext.commit(c);
            } catch (SQLException | RuntimeException e) {
                DBContext.rollback(c);
                throw e;
            }
        }
    }

    /** Trả danh sách hạng mục đã hoàn thành và đã duyệt phát sinh sau khi đạt QC để lập hóa đơn. */
    public List<Map<String, Object>> handoverForInvoice(int bookingId) throws SQLException {
        try (Connection c = DBContext.beginTransaction()) {
            try {
                Map<String, Object> job = jobDAO.lockJobByBooking(c, bookingId);
                Object jobId = job.get("job_id");
                String latestQcStatus = jobDAO.findLatestQcStatus(c, jobId);
                require(BusinessRuleValidator.canGenerateInvoice(
                        JobCardStatus.valueOf((String) job.get("status")),
                        QualityCheckStatus.valueOf(latestQcStatus)), "Chỉ bàn giao thanh toán khi QC đã đạt.");
                require(!jobDAO.hasUnfinishedItems(c, jobId), "Còn hạng mục chưa hoàn thành.");
                List<Map<String, Object>> billableItems = jobDAO.findBillableItems(c, jobId);
                DBContext.commit(c);
                return billableItems;
            } catch (SQLException | RuntimeException e) {
                DBContext.rollback(c);
                throw e;
            }
        }
    }
}
