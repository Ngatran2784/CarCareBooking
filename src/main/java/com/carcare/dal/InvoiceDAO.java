package com.carcare.dal;

import com.carcare.model.Invoice;
import com.carcare.model.InvoiceItem;
import com.carcare.model.Payment;
import com.carcare.model.enums.InvoiceStatus;
import com.carcare.model.enums.JobCardStatus;
import com.carcare.util.BusinessRuleValidator;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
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
        String sql = BASE_SELECT_SQL + "WHERE i.invoice_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, invoiceId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    Invoice inv = mapInvoice(rs);
                    inv.setItems(findItemsByInvoiceId(conn, invoiceId));
                    inv.setPayments(findPaymentsByInvoiceId(conn, invoiceId));
                    return inv;
                }
            }
        } catch (SQLException e) {
            System.err.println("[InvoiceDAO] Loi findById: " + e.getMessage());
        }
        return null;
    }

    public Invoice findByBookingId(int bookingId) {
        String sql = BASE_SELECT_SQL + "WHERE i.booking_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, bookingId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    Invoice inv = mapInvoice(rs);
                    inv.setItems(findItemsByInvoiceId(conn, inv.getInvoiceId()));
                    inv.setPayments(findPaymentsByInvoiceId(conn, inv.getInvoiceId()));
                    return inv;
                }
            }
        } catch (SQLException e) {
            System.err.println("[InvoiceDAO] Loi findByBookingId: " + e.getMessage());
        }
        return null;
    }

    public List<Invoice> findAll(String keyword, String status) {
        List<Invoice> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder(BASE_SELECT_SQL);
        List<Object> params = new ArrayList<>();
        sql.append("WHERE 1=1 ");

        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            sql.append("AND i.status = ? ");
            params.add(status.trim().toUpperCase());
        }

        if (keyword != null && !keyword.isBlank()) {
            String kw = "%" + keyword.trim() + "%";
            sql.append("AND (CONCAT('INV-', RIGHT(CONCAT('00000', i.invoice_id), 5)) LIKE ? OR b.booking_code LIKE ? OR c.full_name LIKE ? OR c.phone LIKE ? OR v.license_plate LIKE ?) ");
            params.add(kw);
            params.add(kw);
            params.add(kw);
            params.add(kw);
            params.add(kw);
        }

        sql.append("ORDER BY i.created_at DESC, i.invoice_id DESC");

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                stmt.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    list.add(mapInvoice(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("[InvoiceDAO] Loi findAll: " + e.getMessage());
        }
        return list;
    }

    public List<Invoice> findByCustomerUserId(int userId, String status) {
        List<Invoice> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder(BASE_SELECT_SQL);
        sql.append("WHERE c.user_id = ? ");
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            sql.append("AND i.status = ? ");
        }
        sql.append("ORDER BY i.created_at DESC, i.invoice_id DESC");

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql.toString())) {
            stmt.setInt(1, userId);
            if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
                stmt.setString(2, status.trim().toUpperCase());
            }
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    list.add(mapInvoice(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("[InvoiceDAO] Loi findByCustomerUserId: " + e.getMessage());
        }
        return list;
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
        List<InvoiceItem> items = new ArrayList<>();
        String sql = "SELECT item_id, invoice_id, item_type, item_name, quantity, unit_price, total_price, created_at " +
                     "FROM invoice_items WHERE invoice_id = ? ORDER BY item_id ASC";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, invoiceId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    InvoiceItem item = new InvoiceItem();
                    item.setItemId(rs.getInt("item_id"));
                    item.setInvoiceId(rs.getInt("invoice_id"));
                    item.setItemType(rs.getString("item_type"));
                    item.setItemName(rs.getString("item_name"));
                    item.setQuantity(rs.getInt("quantity"));
                    item.setUnitPrice(rs.getBigDecimal("unit_price"));
                    item.setTotalPrice(rs.getBigDecimal("total_price"));
                    Timestamp ts = rs.getTimestamp("created_at");
                    if (ts != null) {
                        item.setCreatedAt(ts.toLocalDateTime());
                    }
                    items.add(item);
                }
            }
        }
        return items;
    }

    private List<Payment> findPaymentsByInvoiceId(Connection conn, int invoiceId) throws SQLException {
        List<Payment> payments = new ArrayList<>();
        String sql = "SELECT payment_id, invoice_id, payment_method, amount, transaction_reference, paid_at " +
                     "FROM payments WHERE invoice_id = ? ORDER BY paid_at DESC, payment_id DESC";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, invoiceId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Payment p = new Payment();
                    p.setPaymentId(rs.getInt("payment_id"));
                    p.setInvoiceId(rs.getInt("invoice_id"));
                    p.setPaymentMethod(rs.getString("payment_method"));
                    p.setAmount(rs.getBigDecimal("amount"));
                    p.setTransactionReference(rs.getString("transaction_reference"));
                    Timestamp ts = rs.getTimestamp("paid_at");
                    if (ts != null) {
                        p.setPaidAt(ts.toLocalDateTime());
                    }
                    payments.add(p);
                }
            }
        }
        return payments;
    }

    /**
     * Danh sách các lịch hẹn đã đạt QC nhưng chưa lập hóa đơn.
     */
    public List<Map<String, Object>> findEligibleBookingsForInvoicing() {
        List<Map<String, Object>> result = new ArrayList<>();
        String sql =
                "SELECT b.booking_id, b.booking_code, b.booking_time, b.status AS booking_status, " +
                "       c.full_name AS customer_name, c.phone AS customer_phone, c.membership_level, " +
                "       v.license_plate, v.brand, v.model, " +
                "       jc.job_id, jc.status AS job_status, " +
                "       (SELECT qc.status FROM quality_checks qc WHERE qc.job_id = jc.job_id ORDER BY qc.checked_at DESC, qc.qc_id DESC OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY) AS qc_status, " +
                "       COALESCE((SELECT SUM(bs.price) FROM booking_services bs WHERE bs.booking_id = b.booking_id), 0) AS main_services_total, " +
                "       COALESCE((SELECT SUM(asr.estimated_cost) FROM additional_service_requests asr WHERE asr.job_id = jc.job_id AND asr.customer_approved = 'APPROVED'), 0) AS approved_extra_total " +
                "FROM bookings b " +
                "JOIN customers c ON c.customer_id = b.customer_id " +
                "JOIN vehicles v ON v.vehicle_id = b.vehicle_id " +
                "JOIN job_cards jc ON jc.booking_id = b.booking_id " +
                "LEFT JOIN invoices i ON i.booking_id = b.booking_id " +
                "WHERE i.invoice_id IS NULL " +
                "  AND b.status <> 'CANCELLED' " +
                "  AND jc.status IN ('QC_PASSED', 'DONE') " +
                "  AND (SELECT qc.status FROM quality_checks qc WHERE qc.job_id = jc.job_id ORDER BY qc.checked_at DESC, qc.qc_id DESC OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY) = 'PASSED' " +
                "ORDER BY b.booking_time DESC, b.booking_id DESC";

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> row = new HashMap<>();
                row.put("bookingId", rs.getInt("booking_id"));
                row.put("bookingCode", rs.getString("booking_code"));
                Timestamp bt = rs.getTimestamp("booking_time");
                row.put("bookingTime", bt != null ? bt.toLocalDateTime() : null);
                row.put("bookingStatus", rs.getString("booking_status"));
                row.put("customerName", rs.getString("customer_name"));
                row.put("customerPhone", rs.getString("customer_phone"));
                row.put("membershipLevel", rs.getString("membership_level"));
                row.put("licensePlate", rs.getString("license_plate"));
                row.put("vehicleDisplay", (rs.getString("brand") + " " + rs.getString("model")).trim());
                row.put("jobId", rs.getInt("job_id"));
                row.put("jobStatus", rs.getString("job_status"));
                row.put("qcStatus", rs.getString("qc_status"));
                BigDecimal mainTotal = rs.getBigDecimal("main_services_total");
                BigDecimal extraTotal = rs.getBigDecimal("approved_extra_total");
                row.put("mainServicesTotal", mainTotal != null ? mainTotal : BigDecimal.ZERO);
                row.put("approvedExtraTotal", extraTotal != null ? extraTotal : BigDecimal.ZERO);
                row.put("estimatedSubtotal", (mainTotal != null ? mainTotal : BigDecimal.ZERO)
                        .add(extraTotal != null ? extraTotal : BigDecimal.ZERO));
                result.add(row);
            }
        } catch (SQLException e) {
            System.err.println("[InvoiceDAO] Loi findEligibleBookingsForInvoicing: " + e.getMessage());
        }
        return result;
    }

    /**
     * Lấy thông tin bối cảnh của Booking trong Transaction (khóa dòng booking để tránh lập hóa đơn trùng đồng thời).
     */
    public Map<String, Object> getBookingContextForUpdate(Connection conn, int bookingId) throws SQLException {
        String sql =
                "SELECT b.booking_id, b.booking_code, b.status AS booking_status, " +
                "       c.customer_id, c.membership_level, " +
                "       jc.job_id, jc.status AS job_status, " +
                "       (SELECT qc.status FROM quality_checks qc WHERE qc.job_id = jc.job_id ORDER BY qc.checked_at DESC, qc.qc_id DESC OFFSET 0 ROWS FETCH NEXT 1 ROWS ONLY) AS qc_status, " +
                "       (SELECT TOP (1) i.invoice_id FROM invoices i WHERE i.booking_id = b.booking_id) AS existing_invoice_id " +
                "FROM bookings b WITH (UPDLOCK, HOLDLOCK) " +
                "JOIN customers c ON c.customer_id = b.customer_id " +
                "LEFT JOIN job_cards jc ON jc.booking_id = b.booking_id " +
                "WHERE b.booking_id = ?";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, bookingId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    Map<String, Object> ctx = new HashMap<>();
                    ctx.put("bookingId", rs.getInt("booking_id"));
                    ctx.put("bookingCode", rs.getString("booking_code"));
                    ctx.put("bookingStatus", rs.getString("booking_status"));
                    ctx.put("customerId", rs.getInt("customer_id"));
                    ctx.put("membershipLevel", rs.getString("membership_level"));
                    ctx.put("jobId", rs.getObject("job_id") != null ? rs.getInt("job_id") : 0);
                    ctx.put("jobStatus", rs.getString("job_status"));
                    ctx.put("qcStatus", rs.getString("qc_status"));
                    ctx.put("existingInvoiceId", rs.getObject("existing_invoice_id") != null ? rs.getInt("existing_invoice_id") : 0);
                    return ctx;
                }
            }
        }
        return null;
    }

    /**
     * Lấy danh sách dịch vụ chính của lịch hẹn theo GIÁ ĐÃ CHỐT (booking_services.price).
     */
    public List<InvoiceItem> findLockedBookingServices(Connection conn, int bookingId) throws SQLException {
        List<InvoiceItem> items = new ArrayList<>();
        String sql =
                "SELECT s.service_name, bs.price " +
                "FROM booking_services bs " +
                "JOIN services s ON s.service_id = bs.service_id " +
                "WHERE bs.booking_id = ? " +
                "ORDER BY bs.booking_service_id ASC";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, bookingId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    String serviceName = rs.getString("service_name");
                    BigDecimal lockedPrice = rs.getBigDecimal("price");
                    if (lockedPrice == null) lockedPrice = BigDecimal.ZERO;
                    items.add(new InvoiceItem(0, "SERVICE", serviceName, 1, lockedPrice));
                }
            }
        }
        return items;
    }

    /**
     * Lấy danh sách dịch vụ phát sinh đã được khách hàng phê duyệt (APPROVED) trên job_id.
     */
    public List<InvoiceItem> findApprovedAdditionalServices(Connection conn, int jobId) throws SQLException {
        List<InvoiceItem> items = new ArrayList<>();
        if (jobId <= 0) return items;
        String sql =
                "SELECT s.service_name, asr.estimated_cost, asr.customer_approved " +
                "FROM additional_service_requests asr " +
                "JOIN services s ON s.service_id = asr.service_id " +
                "WHERE asr.job_id = ? AND asr.customer_approved = 'APPROVED' " +
                "AND EXISTS (SELECT 1 FROM job_card_services x WHERE x.additional_request_id=asr.request_id AND x.job_id=asr.job_id AND x.status='COMPLETED') " +
                "ORDER BY asr.request_id ASC";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, jobId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    String serviceName = rs.getString("service_name");
                    BigDecimal cost = rs.getBigDecimal("estimated_cost");
                    if (cost == null) cost = BigDecimal.ZERO;
                    items.add(new InvoiceItem(0, "ADDITIONAL_SERVICE", serviceName + " (Phát sinh)", 1, cost));
                }
            }
        }
        return items;
    }

    /**
     * Tạo hóa đơn và lưu toàn bộ chi tiết hạng mục trong cùng một Transaction.
     */
    public int insertWithItems(Connection conn, Invoice invoice, List<InvoiceItem> items) throws SQLException {
        String insertInvoiceSql =
                "INSERT INTO invoices (booking_id, subtotal, discount_amount, tax_amount, total_amount, status) " +
                "VALUES (?, ?, ?, ?, ?, ?)";
        int generatedId = 0;
        try (PreparedStatement stmt = conn.prepareStatement(insertInvoiceSql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setInt(1, invoice.getBookingId());
            stmt.setBigDecimal(2, invoice.getSubtotal());
            stmt.setBigDecimal(3, invoice.getDiscountAmount());
            stmt.setBigDecimal(4, invoice.getTaxAmount());
            stmt.setBigDecimal(5, invoice.getTotalAmount());
            stmt.setString(6, invoice.getStatus() != null ? invoice.getStatus() : InvoiceStatus.UNPAID.name());
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    generatedId = keys.getInt(1);
                    invoice.setInvoiceId(generatedId);
                }
            }
        }

        if (generatedId > 0 && items != null && !items.isEmpty()) {
            String insertItemSql =
                    "INSERT INTO invoice_items (invoice_id, item_type, item_name, quantity, unit_price, total_price) " +
                    "VALUES (?, ?, ?, ?, ?, ?)";
            try (PreparedStatement itemStmt = conn.prepareStatement(insertItemSql)) {
                for (InvoiceItem item : items) {
                    itemStmt.setInt(1, generatedId);
                    itemStmt.setString(2, item.getItemType() != null ? item.getItemType() : "SERVICE");
                    itemStmt.setString(3, item.getItemName());
                    itemStmt.setInt(4, item.getQuantity());
                    itemStmt.setBigDecimal(5, item.getUnitPrice());
                    itemStmt.setBigDecimal(6, item.getTotalPrice());
                    itemStmt.addBatch();
                }
                itemStmt.executeBatch();
            }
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
                String lockSql =
                        "SELECT i.invoice_id, i.booking_id, i.status AS invoice_status, " +
                        "       b.status AS booking_status, jc.job_id, jc.status AS job_status " +
                        "FROM invoices i WITH (UPDLOCK, HOLDLOCK) " +
                        "JOIN bookings b WITH (UPDLOCK, HOLDLOCK) ON b.booking_id = i.booking_id " +
                        "LEFT JOIN job_cards jc WITH (UPDLOCK,HOLDLOCK) ON jc.booking_id = b.booking_id " +
                        "WHERE i.invoice_id = ?";

                int bookingId;
                String invoiceStatusStr;
                String bookingStatusStr;
                int jobId;
                String jobStatusStr;

                try (PreparedStatement stmt = conn.prepareStatement(lockSql)) {
                    stmt.setInt(1, invoiceId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (!rs.next()) {
                            rollback(conn);
                            return "Không tìm thấy hóa đơn cần bàn giao xe.";
                        }
                        bookingId = rs.getInt("booking_id");
                        invoiceStatusStr = rs.getString("invoice_status");
                        bookingStatusStr = rs.getString("booking_status");
                        jobId = rs.getObject("job_id") != null ? rs.getInt("job_id") : 0;
                        jobStatusStr = rs.getString("job_status");
                    }
                }

                if ("COMPLETED".equalsIgnoreCase(bookingStatusStr)) {
                    rollback(conn);
                    return "Lịch hẹn này đã được xác nhận bàn giao và hoàn tất trước đó.";
                }
                if ("CANCELLED".equalsIgnoreCase(bookingStatusStr)) {
                    rollback(conn);
                    return "Không thể bàn giao xe cho lịch hẹn đã bị hủy.";
                }

                InvoiceStatus invoiceStatus = parseInvoiceStatus(invoiceStatusStr);
                JobCardStatus jobStatus = parseJobCardStatus(jobStatusStr);

                if (!ActorDAO.frontDesk(conn, actorUserId)) {
                    rollback(conn); return "Bạn không có quyền bàn giao xe.";
                }
                if (!"IN_PROGRESS".equals(bookingStatusStr) || jobId <= 0
                        || !new JobDAO().hasItems(conn, jobId)
                        || !"PASSED".equals(new JobDAO().findLatestQcStatus(conn, jobId))
                        || new JobDAO().hasUnfinishedItems(conn, jobId)
                        || new JobDAO().hasPendingRequests(conn, jobId)) {
                    rollback(conn); return "Xe chưa đủ điều kiện QC và hạng mục để bàn giao.";
                }
                java.util.Map<String, Object> balance = JobDAO.one(conn,
                        "SELECT i.total_amount, (SELECT COALESCE(SUM(p.amount),0) FROM payments p WITH (HOLDLOCK) "
                        + "WHERE p.invoice_id=i.invoice_id) paid FROM invoices i WHERE i.invoice_id=?", invoiceId);
                if (((BigDecimal) balance.get("paid")).compareTo((BigDecimal) balance.get("total_amount")) != 0) {
                    rollback(conn); return "Hóa đơn chưa được thanh toán đủ theo giao dịch thực thu.";
                }

                if (!BusinessRuleValidator.canCompleteBooking(jobStatus, invoiceStatus)) {
                    rollback(conn);
                    if (invoiceStatus != InvoiceStatus.PAID) {
                        return "Không thể bàn giao xe: Hóa đơn chưa được thanh toán đủ 100%.";
                    }
                    return "Không thể bàn giao xe: Thẻ công việc chưa đạt kiểm định chất lượng (QC_PASSED/DONE).";
                }

                // 1. Cập nhật bookings -> COMPLETED
                try (PreparedStatement stmt = conn.prepareStatement(
                        "UPDATE bookings SET status = 'COMPLETED' WHERE booking_id = ?")) {
                    stmt.setInt(1, bookingId);
                    stmt.executeUpdate();
                }

                // 2. Cập nhật job_cards -> DONE
                if (jobId > 0) {
                    try (PreparedStatement stmt = conn.prepareStatement(
                            "UPDATE job_cards SET status = 'DONE', completed_time = COALESCE(completed_time, CURRENT_TIMESTAMP) WHERE job_id = ?")) {
                        stmt.setInt(1, jobId);
                        stmt.executeUpdate();
                    }
                }

                // 3. Cập nhật tất cả assignments liên quan -> COMPLETED (nếu đã thực hiện) hoặc REASSIGNED (nếu chưa từng thực hiện) và giải phóng khoang
                try (PreparedStatement stmt = conn.prepareStatement(
                        "UPDATE a SET status = CASE " +
                        "    WHEN a.status = 'IN_PROGRESS' OR EXISTS (" +
                        "        SELECT 1 FROM job_card_services jcs " +
                        "        JOIN services sv ON sv.service_id = jcs.service_id " +
                        "        WHERE jcs.job_id = ? AND jcs.status = 'COMPLETED' " +
                        "        AND UPPER(COALESCE(sv.bay_type, 'WASHING')) = UPPER(sb.bay_type)" +
                        "    ) THEN 'COMPLETED' ELSE 'REASSIGNED' END, " +
                        "actual_end_time = CASE " +
                        "    WHEN a.status = 'IN_PROGRESS' OR EXISTS (" +
                        "        SELECT 1 FROM job_card_services jcs2 " +
                        "        JOIN services sv2 ON sv2.service_id = jcs2.service_id " +
                        "        WHERE jcs2.job_id = ? AND jcs2.status = 'COMPLETED' " +
                        "        AND UPPER(COALESCE(sv2.bay_type, 'WASHING')) = UPPER(sb.bay_type)" +
                        "    ) THEN COALESCE(a.actual_end_time, CURRENT_TIMESTAMP) ELSE a.actual_end_time END " +
                        "FROM assignments a JOIN service_bays sb ON sb.bay_id = a.bay_id " +
                        "WHERE a.booking_id = ? AND a.status IN ('ASSIGNED', 'IN_PROGRESS')")) {
                    stmt.setInt(1, jobId);
                    stmt.setInt(2, jobId);
                    stmt.setInt(3, bookingId);
                    stmt.executeUpdate();
                }
                try (PreparedStatement stmt = conn.prepareStatement(
                        "UPDATE service_bays SET status = 'AVAILABLE' " +
                        "WHERE service_bays.status = 'OCCUPIED' " +
                        "AND service_bays.bay_id IN (SELECT DISTINCT bay_id FROM assignments WHERE booking_id = ? AND bay_id IS NOT NULL) " +
                        "AND NOT EXISTS (SELECT 1 FROM assignments a2 WHERE a2.bay_id = service_bays.bay_id AND a2.status = 'IN_PROGRESS')")) {
                    stmt.setInt(1, bookingId);
                    stmt.executeUpdate();
                }

                // 4. Ghi nhật ký lịch sử trạng thái booking_history
                String comment = (handoverNote != null && !handoverNote.isBlank())
                        ? "Xác nhận bàn giao xe: " + handoverNote.trim()
                        : "Xác nhận bàn giao xe và hoàn tất lịch hẹn sau khi thanh toán đủ hóa đơn.";
                try (PreparedStatement stmt = conn.prepareStatement(
                        "INSERT INTO booking_history (booking_id, previous_status, new_status, changed_by, comment) VALUES (?, ?, 'COMPLETED', ?, ?)")) {
                    stmt.setInt(1, bookingId);
                    stmt.setString(2, bookingStatusStr);
                    if (actorUserId > 0) {
                        stmt.setInt(3, actorUserId);
                    } else {
                        stmt.setNull(3, java.sql.Types.INTEGER);
                    }
                    stmt.setString(4, comment);
                    stmt.executeUpdate();
                }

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
        Timestamp createdTs = rs.getTimestamp("created_at");
        if (createdTs != null) {
            inv.setCreatedAt(createdTs.toLocalDateTime());
        }

        inv.setBookingCode(rs.getString("booking_code"));
        inv.setBookingStatus(rs.getString("booking_status"));
        Timestamp bookingTs = rs.getTimestamp("booking_time");
        if (bookingTs != null) {
            inv.setBookingTime(bookingTs.toLocalDateTime());
        }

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

        BigDecimal paid = rs.getBigDecimal("paid_amount");
        if (paid == null) paid = BigDecimal.ZERO;
        inv.setPaidAmount(paid);
        BigDecimal remaining = inv.getTotalAmount().subtract(paid);
        if (remaining.compareTo(BigDecimal.ZERO) < 0) {
            remaining = BigDecimal.ZERO;
        }
        inv.setRemainingBalance(remaining);
        inv.setLatestPaymentMethod(rs.getString("latest_payment_method"));
        inv.setHasReview(rs.getBoolean("has_review"));
        return inv;
    }

    private InvoiceStatus parseInvoiceStatus(String status) {
        if (status == null) return null;
        try {
            return InvoiceStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private JobCardStatus parseJobCardStatus(String status) {
        if (status == null) return null;
        try {
            return JobCardStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
