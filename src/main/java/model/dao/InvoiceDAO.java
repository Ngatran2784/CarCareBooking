package model.dao;

import common.BusinessRuleValidator;
import common.DBContext;
import model.bean.Invoice;
import model.bean.InvoiceItem;
import model.bean.Payment;
import model.bean.enums.InvoiceStatus;
import model.bean.enums.JobCardStatus;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Data Access Object: InvoiceDAO
 * Quản lý hóa đơn, chi tiết hạng mục hóa đơn và xác nhận bàn giao xe.
 */
public class InvoiceDAO extends DBContext {

    private static final String BASE_SELECT_SQL =
            "SELECT i.invoice_id, i.booking_id, i.subtotal, i.discount_amount, i.tax_amount, i.total_amount, " +
            "       i.status, i.created_at, " +
            "       b.booking_code, b.status AS booking_status, b.booking_time, " +
            "       c.customer_id, COALESCE(c.user_id, 0) AS customer_user_id, c.full_name AS customer_name, " +
            "       c.phone AS customer_phone, c.email AS customer_email, c.membership_level, " +
            "       v.vehicle_id, v.license_plate, v.brand, v.model, " +
            "       COALESCE(jc.job_id, 0) AS job_id, jc.status AS job_status, " +
            "       (SELECT qc.status FROM quality_checks qc WHERE qc.job_id = jc.job_id ORDER BY qc.checked_at DESC, qc.qc_id DESC OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY) AS qc_status, " +
            "       COALESCE((SELECT SUM(p.amount) FROM payments p WHERE p.invoice_id = i.invoice_id), 0.00) AS paid_amount, " +
            "       (SELECT p2.payment_method FROM payments p2 WHERE p2.invoice_id = i.invoice_id ORDER BY p2.paid_at DESC, p2.payment_id DESC OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY) AS latest_payment_method, " +
            "       CASE WHEN EXISTS(SELECT 1 FROM reviews r WHERE r.booking_id = i.booking_id) THEN 1 ELSE 0 END AS has_review " +
            "FROM invoices i " +
            "JOIN bookings b ON b.booking_id = i.booking_id " +
            "JOIN customers c ON c.customer_id = b.customer_id " +
            "JOIN vehicles v ON v.vehicle_id = b.vehicle_id " +
            "LEFT JOIN job_cards jc ON jc.booking_id = b.booking_id ";

    public Invoice findById(int invoiceId) {
        return findOne("i.invoice_id = ?", invoiceId);
    }

    /** Một hóa đơn kèm hạng mục và lịch sử thanh toán. */
    private Invoice findOne(String condition, int id) {
        try (Connection conn = getConnection()) {
            Invoice inv = selectOne(conn, null, BASE_SELECT_SQL + "WHERE " + condition, this::mapInvoice, id);
            if (inv != null) {
                inv.setItems(findItemsByInvoiceId(conn, inv.getInvoiceId()));
                inv.setPayments(findPaymentsByInvoiceId(conn, inv.getInvoiceId()));
            }
            return inv;
        } catch (SQLException e) {
            System.err.println("[InvoiceDAO] Loi tim hoa don: " + e.getMessage());
            return null;
        }
    }

    public Invoice findByBookingId(int bookingId) {
        return findOne("i.booking_id = ?", bookingId);
    }

    public List<Invoice> findAll(String keyword, String status) {
        StringBuilder sql = new StringBuilder(BASE_SELECT_SQL + "WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            sql.append("AND i.status = ? ");
            params.add(status.trim().toUpperCase());
        }
        if (keyword != null && !keyword.isBlank()) {
            String kw = "%" + keyword.trim() + "%";
            sql.append("AND (CONCAT('INV-', RIGHT(CONCAT('00000', i.invoice_id), 5)) LIKE ? OR b.booking_code LIKE ? "
                    + "OR c.full_name LIKE ? OR c.phone LIKE ? OR v.license_plate LIKE ?) ");
            params.addAll(List.of(kw, kw, kw, kw, kw));
        }
        sql.append("ORDER BY i.created_at DESC, i.invoice_id DESC");
        return select(sql.toString(), this::mapInvoice, params.toArray());
    }

    public List<Invoice> findByCustomerUserId(int userId, String status) {
        String sql = BASE_SELECT_SQL + "WHERE c.user_id = ? ";
        String order = "ORDER BY i.created_at DESC, i.invoice_id DESC";
        return status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)
                ? select(sql + "AND i.status = ? " + order, this::mapInvoice, userId, status.trim().toUpperCase())
                : select(sql + order, this::mapInvoice, userId);
    }

    public List<InvoiceItem> findItemsByInvoiceId(int invoiceId) {
        try (Connection conn = getConnection()) {
            return findItemsByInvoiceId(conn, invoiceId);
        } catch (SQLException e) {
            System.err.println("[InvoiceDAO] Loi findItemsByInvoiceId: " + e.getMessage());
            return new ArrayList<>();
        }
    }

    public List<InvoiceItem> findItemsByInvoiceId(Connection conn, int invoiceId) throws SQLException {
        String sql = "SELECT item_id, invoice_id, item_type, item_name, quantity, unit_price, total_price, created_at " +
                     "FROM invoice_items WHERE invoice_id = ? ORDER BY item_id ASC";
        return select(conn, sql, rs -> {
            InvoiceItem item = new InvoiceItem();
            item.setItemId(rs.getInt("item_id"));
            item.setInvoiceId(rs.getInt("invoice_id"));
            item.setItemType(rs.getString("item_type"));
            item.setItemName(rs.getString("item_name"));
            item.setQuantity(rs.getInt("quantity"));
            item.setUnitPrice(rs.getBigDecimal("unit_price"));
            item.setTotalPrice(rs.getBigDecimal("total_price"));
            item.setCreatedAt(dateTime(rs, "created_at"));
            return item;
        }, invoiceId);
    }

    private List<Payment> findPaymentsByInvoiceId(Connection conn, int invoiceId) throws SQLException {
        return select(conn, "SELECT payment_id, invoice_id, payment_method, amount, transaction_reference, paid_at "
                + "FROM payments WHERE invoice_id = ? ORDER BY paid_at DESC, payment_id DESC", rs -> {
            Payment p = new Payment();
            p.setPaymentId(rs.getInt("payment_id"));
            p.setInvoiceId(rs.getInt("invoice_id"));
            p.setPaymentMethod(rs.getString("payment_method"));
            p.setAmount(rs.getBigDecimal("amount"));
            p.setTransactionReference(rs.getString("transaction_reference"));
            p.setPaidAt(dateTime(rs, "paid_at"));
            return p;
        }, invoiceId);
    }

    /**
     * Danh sách các lịch hẹn đã đạt QC nhưng chưa lập hóa đơn.
     */
    public List<Map<String, Object>> findEligibleBookingsForInvoicing() {
        String latestQc = "(SELECT qc.status FROM quality_checks qc WHERE qc.job_id = jc.job_id "
                + "ORDER BY qc.checked_at DESC, qc.qc_id DESC OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY)";
        String sql = "SELECT b.booking_id, b.booking_code, b.booking_time, b.status AS booking_status, "
                + "c.full_name AS customer_name, c.phone AS customer_phone, c.membership_level, "
                + "v.license_plate, v.brand, v.model, jc.job_id, jc.status AS job_status, " + latestQc + " AS qc_status, "
                + "COALESCE((SELECT SUM(bs.price) FROM booking_services bs WHERE bs.booking_id = b.booking_id), 0) AS main_services_total, "
                + "COALESCE((SELECT SUM(asr.estimated_cost) FROM additional_service_requests asr "
                + "WHERE asr.job_id = jc.job_id AND asr.customer_approved = 'APPROVED'), 0) AS approved_extra_total "
                + "FROM bookings b JOIN customers c ON c.customer_id = b.customer_id "
                + "JOIN vehicles v ON v.vehicle_id = b.vehicle_id JOIN job_cards jc ON jc.booking_id = b.booking_id "
                + "LEFT JOIN invoices i ON i.booking_id = b.booking_id "
                + "WHERE i.invoice_id IS NULL AND b.status <> 'CANCELLED' AND jc.status IN ('QC_PASSED', 'DONE') "
                + "AND " + latestQc + " = 'PASSED' ORDER BY b.booking_time DESC, b.booking_id DESC";
        return select(sql, rs -> {
            BigDecimal mainTotal = orZero(rs.getBigDecimal("main_services_total"));
            BigDecimal extraTotal = orZero(rs.getBigDecimal("approved_extra_total"));
            return map("bookingId", rs.getInt("booking_id"), "bookingCode", rs.getString("booking_code"),
                    "bookingTime", dateTime(rs, "booking_time"), "bookingStatus", rs.getString("booking_status"),
                    "customerName", rs.getString("customer_name"), "customerPhone", rs.getString("customer_phone"),
                    "membershipLevel", rs.getString("membership_level"), "licensePlate", rs.getString("license_plate"),
                    "vehicleDisplay", (rs.getString("brand") + " " + rs.getString("model")).trim(),
                    "jobId", rs.getInt("job_id"), "jobStatus", rs.getString("job_status"), "qcStatus", rs.getString("qc_status"),
                    "mainServicesTotal", mainTotal, "approvedExtraTotal", extraTotal, "estimatedSubtotal", mainTotal.add(extraTotal));
        });
    }

    /**
     * Lấy thông tin bối cảnh của Booking trong Transaction (khóa dòng booking để tránh lập hóa đơn trùng đồng thời).
     */
    public Map<String, Object> getBookingContextForUpdate(Connection conn, int bookingId) throws SQLException {
        String sql = "SELECT b.booking_id, b.booking_code, b.status AS booking_status, c.customer_id, c.membership_level, "
                + "jc.job_id, jc.status AS job_status, "
                + "(SELECT qc.status FROM quality_checks qc WHERE qc.job_id = jc.job_id ORDER BY qc.checked_at DESC, qc.qc_id DESC OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY) AS qc_status, "
                + "(SELECT TOP (1) i.invoice_id FROM invoices i WHERE i.booking_id = b.booking_id) AS existing_invoice_id "
                + "FROM bookings b WITH (UPDLOCK, HOLDLOCK) JOIN customers c ON c.customer_id = b.customer_id "
                + "LEFT JOIN job_cards jc ON jc.booking_id = b.booking_id WHERE b.booking_id = ?";
        // getInt trả 0 khi cột NULL (chưa có Job Card / chưa có hóa đơn)
        return selectOne(conn, null, sql, rs -> map("bookingId", rs.getInt("booking_id"), "bookingCode", rs.getString("booking_code"),
                "bookingStatus", rs.getString("booking_status"), "customerId", rs.getInt("customer_id"),
                "membershipLevel", rs.getString("membership_level"), "jobId", rs.getInt("job_id"),
                "jobStatus", rs.getString("job_status"), "qcStatus", rs.getString("qc_status"),
                "existingInvoiceId", rs.getInt("existing_invoice_id")), bookingId);
    }

    /**
     * Lấy danh sách dịch vụ chính của lịch hẹn theo GIÁ ĐÃ CHỐT (booking_services.price).
     */
    public List<InvoiceItem> findLockedBookingServices(Connection conn, int bookingId) throws SQLException {
        return select(conn, "SELECT s.service_name, bs.price FROM booking_services bs JOIN services s ON s.service_id = bs.service_id "
                + "WHERE bs.booking_id = ? ORDER BY bs.booking_service_id ASC",
                rs -> new InvoiceItem(0, "SERVICE", rs.getString("service_name"), 1, orZero(rs.getBigDecimal("price"))), bookingId);
    }

    /**
     * Lấy danh sách dịch vụ phát sinh đã được khách hàng phê duyệt (APPROVED) trên job_id.
     */
    public List<InvoiceItem> findApprovedAdditionalServices(Connection conn, int jobId) throws SQLException {
        if (jobId <= 0) return new ArrayList<>();
        return select(conn, "SELECT s.service_name, asr.estimated_cost FROM additional_service_requests asr "
                + "JOIN services s ON s.service_id = asr.service_id "
                + "WHERE asr.job_id = ? AND asr.customer_approved = 'APPROVED' "
                + "AND EXISTS (SELECT 1 FROM job_card_services x WHERE x.additional_request_id=asr.request_id AND x.job_id=asr.job_id AND x.status='COMPLETED') "
                + "ORDER BY asr.request_id ASC", rs -> new InvoiceItem(0, "ADDITIONAL_SERVICE",
                rs.getString("service_name") + " (Phát sinh)", 1, orZero(rs.getBigDecimal("estimated_cost"))), jobId);
    }

    /**
     * Tạo hóa đơn và lưu toàn bộ chi tiết hạng mục trong cùng một Transaction.
     */
    public int insertWithItems(Connection conn, Invoice invoice, List<InvoiceItem> items) throws SQLException {
        int generatedId = insertKey(conn, "INSERT INTO invoices (booking_id, subtotal, discount_amount, tax_amount, total_amount, status) "
                + "VALUES (?, ?, ?, ?, ?, ?)", invoice.getBookingId(), invoice.getSubtotal(), invoice.getDiscountAmount(),
                invoice.getTaxAmount(), invoice.getTotalAmount(), invoice.getStatus() != null ? invoice.getStatus() : InvoiceStatus.UNPAID.name());
        invoice.setInvoiceId(generatedId);
        for (InvoiceItem item : items != null ? items : List.<InvoiceItem>of()) {
            execute(conn, "INSERT INTO invoice_items (invoice_id, item_type, item_name, quantity, unit_price, total_price) "
                    + "VALUES (?, ?, ?, ?, ?, ?)", generatedId, item.getItemType() != null ? item.getItemType() : "SERVICE",
                    item.getItemName(), item.getQuantity(), item.getUnitPrice(), item.getTotalPrice());
        }
        return generatedId;
    }

    /**
     * Xác nhận bàn giao xe (hoàn tất lịch hẹn) trong Transaction an toàn.
     * Trả về null nếu thành công, hoặc thông báo lỗi nghiệp vụ nếu không đủ điều kiện.
     */
    public String completeHandoverTransaction(int invoiceId, int actorUserId, String handoverNote) {
        try (Connection conn = beginTransaction()) {
            try {
                Map<String, Object> locked = selectOne(conn, null, "SELECT i.booking_id, i.status AS invoice_status, "
                        + "b.status AS booking_status, jc.job_id, jc.status AS job_status "
                        + "FROM invoices i WITH (UPDLOCK, HOLDLOCK) "
                        + "JOIN bookings b WITH (UPDLOCK, HOLDLOCK) ON b.booking_id = i.booking_id "
                        + "LEFT JOIN job_cards jc WITH (UPDLOCK,HOLDLOCK) ON jc.booking_id = b.booking_id "
                        + "WHERE i.invoice_id = ?", rs -> map("bookingId", rs.getInt("booking_id"),
                        "invoiceStatus", rs.getString("invoice_status"), "bookingStatus", rs.getString("booking_status"),
                        "jobId", rs.getInt("job_id"), "jobStatus", rs.getString("job_status")), invoiceId);
                String error = locked == null ? "Không tìm thấy hóa đơn cần bàn giao xe." : checkHandover(conn, invoiceId, actorUserId, locked);
                if (error != null) {
                    rollback(conn);
                    return error;
                }
                int bookingId = (int) locked.get("bookingId"), jobId = (int) locked.get("jobId");

                // 1. Lịch hẹn hoàn tất, Job Card xong
                execute(conn, "UPDATE bookings SET status = 'COMPLETED' WHERE booking_id = ?", bookingId);
                execute(conn, "UPDATE job_cards SET status = 'DONE', completed_time = COALESCE(completed_time, CURRENT_TIMESTAMP) WHERE job_id = ?", jobId);

                // 2. Phân công đã thực hiện -> COMPLETED, chưa từng thực hiện -> REASSIGNED; giải phóng khoang
                String done = "(a.status = 'IN_PROGRESS' OR EXISTS (SELECT 1 FROM job_card_services jcs "
                        + "JOIN services sv ON sv.service_id = jcs.service_id WHERE jcs.job_id = ? AND jcs.status = 'COMPLETED' "
                        + "AND UPPER(COALESCE(sv.bay_type, 'WASHING')) = UPPER(sb.bay_type)))";
                execute(conn, "UPDATE a SET status = CASE WHEN " + done + " THEN 'COMPLETED' ELSE 'REASSIGNED' END, "
                        + "actual_end_time = CASE WHEN " + done + " THEN COALESCE(a.actual_end_time, CURRENT_TIMESTAMP) ELSE a.actual_end_time END "
                        + "FROM assignments a JOIN service_bays sb ON sb.bay_id = a.bay_id "
                        + "WHERE a.booking_id = ? AND a.status IN ('ASSIGNED', 'IN_PROGRESS')", jobId, jobId, bookingId);
                execute(conn, "UPDATE service_bays SET status = 'AVAILABLE' WHERE service_bays.status = 'OCCUPIED' "
                        + "AND service_bays.bay_id IN (SELECT DISTINCT bay_id FROM assignments WHERE booking_id = ? AND bay_id IS NOT NULL) "
                        + "AND NOT EXISTS (SELECT 1 FROM assignments a2 WHERE a2.bay_id = service_bays.bay_id AND a2.status = 'IN_PROGRESS')", bookingId);

                // 3. Lịch sử trạng thái
                String comment = handoverNote != null && !handoverNote.isBlank()
                        ? "Xác nhận bàn giao xe: " + handoverNote.trim()
                        : "Xác nhận bàn giao xe và hoàn tất lịch hẹn sau khi thanh toán đủ hóa đơn.";
                execute(conn, "INSERT INTO booking_history (booking_id, previous_status, new_status, changed_by, comment) "
                        + "VALUES (?, ?, 'COMPLETED', ?, ?)", bookingId, locked.get("bookingStatus"), actorUserId > 0 ? actorUserId : null, comment);
                commit(conn);
                return null;
            } catch (SQLException e) {
                rollback(conn);
                throw e;
            }
        } catch (SQLException e) {
            System.err.println("[InvoiceDAO] Loi completeHandoverTransaction: " + e.getMessage());
            return "Không thể xác nhận bàn giao xe do lỗi hệ thống. Vui lòng thử lại sau.";
        }
    }

    /** Điều kiện bàn giao: quyền lễ tân, QC đạt, hạng mục xong, không còn yêu cầu chờ, đã thu đủ tiền. */
    private String checkHandover(Connection conn, int invoiceId, int actorUserId, Map<String, Object> locked) throws SQLException {
        String bookingStatus = (String) locked.get("bookingStatus");
        int jobId = (int) locked.get("jobId");
        if ("COMPLETED".equalsIgnoreCase(bookingStatus)) return "Lịch hẹn này đã được xác nhận bàn giao và hoàn tất trước đó.";
        if ("CANCELLED".equalsIgnoreCase(bookingStatus)) return "Không thể bàn giao xe cho lịch hẹn đã bị hủy.";
        if (!ActorDAO.frontDesk(conn, actorUserId)) return "Bạn không có quyền bàn giao xe.";
        JobDAO jobDAO = new JobDAO();
        if (!"IN_PROGRESS".equals(bookingStatus) || jobId <= 0 || !jobDAO.hasItems(conn, jobId)
                || !"PASSED".equals(jobDAO.findLatestQcStatus(conn, jobId))
                || jobDAO.hasUnfinishedItems(conn, jobId) || jobDAO.hasPendingRequests(conn, jobId)) {
            return "Xe chưa đủ điều kiện QC và hạng mục để bàn giao.";
        }
        Map<String, Object> balance = one(conn, "SELECT i.total_amount, (SELECT COALESCE(SUM(p.amount),0) FROM payments p WITH (HOLDLOCK) "
                + "WHERE p.invoice_id=i.invoice_id) paid FROM invoices i WHERE i.invoice_id=?", invoiceId);
        if (((BigDecimal) balance.get("paid")).compareTo((BigDecimal) balance.get("total_amount")) != 0) {
            return "Hóa đơn chưa được thanh toán đủ theo giao dịch thực thu.";
        }
        InvoiceStatus invoiceStatus = parse(InvoiceStatus.class, (String) locked.get("invoiceStatus"));
        if (!BusinessRuleValidator.canCompleteBooking(parse(JobCardStatus.class, (String) locked.get("jobStatus")), invoiceStatus)) {
            return invoiceStatus != InvoiceStatus.PAID ? "Không thể bàn giao xe: Hóa đơn chưa được thanh toán đủ 100%."
                    : "Không thể bàn giao xe: Thẻ công việc chưa đạt kiểm định chất lượng (QC_PASSED/DONE).";
        }
        return null;
    }

    public boolean insert(Invoice item) {
        if (item == null) return false;
        try (Connection conn = beginTransaction()) {
            try {
                int id = insertWithItems(conn, item, item.getItems());
                commit(conn);
                return id > 0;
            } catch (SQLException e) {
                rollback(conn);
                throw e;
            }
        } catch (SQLException e) {
            System.err.println("[InvoiceDAO] Loi insert: " + e.getMessage());
            return false;
        }
    }

    private Invoice mapInvoice(ResultSet rs) throws SQLException {
        Invoice inv = new Invoice();
        inv.setInvoiceId(rs.getInt("invoice_id"));
        inv.setBookingId(rs.getInt("booking_id"));
        inv.setSubtotal(rs.getBigDecimal("subtotal"));
        inv.setDiscountAmount(rs.getBigDecimal("discount_amount"));
        inv.setTaxAmount(rs.getBigDecimal("tax_amount"));
        inv.setTotalAmount(rs.getBigDecimal("total_amount"));
        inv.setStatus(rs.getString("status"));
        inv.setCreatedAt(dateTime(rs, "created_at"));
        inv.setBookingCode(rs.getString("booking_code"));
        inv.setBookingStatus(rs.getString("booking_status"));
        inv.setBookingTime(dateTime(rs, "booking_time"));
        inv.setCustomerId(rs.getInt("customer_id"));
        inv.setCustomerUserId(rs.getInt("customer_user_id"));
        inv.setCustomerName(rs.getString("customer_name"));
        inv.setCustomerPhone(rs.getString("customer_phone"));
        inv.setCustomerEmail(rs.getString("customer_email"));
        inv.setMembershipLevel(rs.getString("membership_level"));
        inv.setVehicleId(rs.getInt("vehicle_id"));
        inv.setLicensePlate(rs.getString("license_plate"));
        inv.setVehicleBrand(rs.getString("brand"));
        inv.setVehicleModel(rs.getString("model"));
        inv.setJobId(rs.getInt("job_id"));
        inv.setJobStatus(rs.getString("job_status"));
        inv.setQcStatus(rs.getString("qc_status"));
        BigDecimal paid = orZero(rs.getBigDecimal("paid_amount"));
        inv.setPaidAmount(paid);
        inv.setRemainingBalance(inv.getTotalAmount().subtract(paid).max(BigDecimal.ZERO));
        inv.setLatestPaymentMethod(rs.getString("latest_payment_method"));
        inv.setHasReview(rs.getBoolean("has_review"));
        return inv;
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String status) {
        try {
            return status == null ? null : Enum.valueOf(type, status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static BigDecimal orZero(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

}
