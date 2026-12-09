package model.dao;

import common.BusinessRuleValidator;
import common.DBContext;
import model.bean.Payment;
import model.bean.enums.InvoiceStatus;
import model.bean.enums.PaymentMethod;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Data Access Object: PaymentDAO
 * Quản lý giao dịch thanh toán hóa đơn với khóa dòng (UPDLOCK, HOLDLOCK) chống trùng lặp và vượt số dư.
 */
public class PaymentDAO extends DBContext {

    private static final String BASE_SELECT_SQL =
            "SELECT p.payment_id, p.invoice_id, p.payment_method, p.amount, p.transaction_reference, p.paid_at, " +
            "       b.booking_code, c.full_name AS customer_name, v.license_plate, " +
            "       i.status AS invoice_status, i.total_amount AS invoice_total " +
            "FROM payments p " +
            "JOIN invoices i ON i.invoice_id = p.invoice_id " +
            "JOIN bookings b ON b.booking_id = i.booking_id " +
            "JOIN customers c ON c.customer_id = b.customer_id " +
            "JOIN vehicles v ON v.vehicle_id = b.vehicle_id ";

    public List<Payment> findByInvoiceId(int invoiceId) {
        return select(BASE_SELECT_SQL + "WHERE p.invoice_id = ? ORDER BY p.paid_at DESC, p.payment_id DESC", this::mapPayment, invoiceId);
    }

    public List<Payment> findFiltered(String keyword, String method, LocalDate fromDate, LocalDate toDate) {
        StringBuilder sql = new StringBuilder(BASE_SELECT_SQL + "WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (method != null && !method.isBlank() && !"ALL".equalsIgnoreCase(method)) {
            sql.append("AND p.payment_method = ? ");
            params.add(method.trim().toUpperCase());
        }
        if (fromDate != null) {
            sql.append("AND CAST(p.paid_at AS date) >= ? ");
            params.add(Date.valueOf(fromDate));
        }
        if (toDate != null) {
            sql.append("AND CAST(p.paid_at AS date) <= ? ");
            params.add(Date.valueOf(toDate));
        }
        if (keyword != null && !keyword.isBlank()) {
            String kw = "%" + keyword.trim() + "%";
            sql.append("AND (CONCAT('INV-', RIGHT(CONCAT('00000', p.invoice_id), 5)) LIKE ? OR b.booking_code LIKE ? "
                    + "OR c.full_name LIKE ? OR v.license_plate LIKE ? OR p.transaction_reference LIKE ?) ");
            params.addAll(List.of(kw, kw, kw, kw, kw));
        }
        sql.append("ORDER BY p.paid_at DESC, p.payment_id DESC");
        return select(sql.toString(), this::mapPayment, params.toArray());
    }

    /**
     * Ghi nhận giao dịch thanh toán trong Transaction có khóa dòng (SELECT ... UPDLOCK, HOLDLOCK)
     * nhằm ngăn chặn thanh toán vượt số dư hoặc ghi nhận trùng khi có yêu cầu đồng thời.
     * Trả về null nếu thành công, hoặc thông báo lỗi nếu bị chặn.
     */
    public String recordPaymentTransaction(int invoiceId, PaymentMethod method, BigDecimal amount, String transactionRef, int actorUserId) {
        if (method == null) {
            return "Phương thức thanh toán không hợp lệ.";
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return "Số tiền thanh toán phải lớn hơn 0.";
        }
        String normalizedRef = transactionRef != null && !transactionRef.isBlank() ? transactionRef.trim() : null;
        try (Connection conn = beginTransaction()) {
            try {
                String error = "Bạn không có quyền thu tiền.";
                Map<String, Object> locked = null;
                BigDecimal alreadyPaid = BigDecimal.ZERO;
                if (ActorDAO.frontDesk(conn, actorUserId)) {
                    // Khóa hóa đơn, lịch hẹn và Job Card để các yêu cầu thanh toán đồng thời chạy tuần tự
                    locked = selectOne(conn, null, "SELECT i.total_amount, i.status, b.status booking_status, j.status job_status, j.job_id "
                            + "FROM invoices i WITH (UPDLOCK,HOLDLOCK) JOIN bookings b WITH (UPDLOCK,HOLDLOCK) ON b.booking_id=i.booking_id "
                            + "JOIN job_cards j WITH (UPDLOCK,HOLDLOCK) ON j.booking_id=b.booking_id WHERE i.invoice_id=?",
                            rs -> map("total", rs.getBigDecimal("total_amount"), "status", rs.getString("status"),
                                    "bookingStatus", rs.getString("booking_status"), "jobStatus", rs.getString("job_status"),
                                    "jobId", rs.getInt("job_id")), invoiceId);
                    // Tổng đã thu được tính sau khi khóa để không vượt số dư
                    alreadyPaid = selectOne(conn, BigDecimal.ZERO, "SELECT COALESCE(SUM(amount), 0.00) FROM payments WHERE invoice_id = ?",
                            rs -> rs.getBigDecimal(1), invoiceId);
                    error = checkPayment(conn, locked, normalizedRef, alreadyPaid, amount);
                }
                if (error != null) {
                    rollback(conn);
                    return error;
                }

                execute(conn, "INSERT INTO payments (invoice_id, payment_method, amount, transaction_reference) VALUES (?, ?, ?, ?)",
                        invoiceId, method.name(), amount, normalizedRef);
                // Thu đủ thì hóa đơn PAID, còn thiếu thì PARTIALLY_PAID
                InvoiceStatus nextStatus = alreadyPaid.add(amount).compareTo((BigDecimal) locked.get("total")) >= 0
                        ? InvoiceStatus.PAID : InvoiceStatus.PARTIALLY_PAID;
                execute(conn, "UPDATE invoices SET status = ? WHERE invoice_id = ?", nextStatus.name(), invoiceId);
                ActorDAO.audit(conn, actorUserId, "PAYMENT_RECEIVED", "INVOICE", invoiceId,
                        Map.of("amount", amount, "method", method.name(), "reference", normalizedRef == null ? "" : normalizedRef));
                commit(conn);
                return null;
            } catch (SQLException e) {
                rollback(conn);
                throw e;
            }
        } catch (SQLException e) {
            System.err.println("[PaymentDAO] Loi recordPaymentTransaction: " + e.getMessage());
            if (isDuplicateKey(e)) {
                return "Mã tham chiếu giao dịch đã tồn tại trong hệ thống (chống ghi nhận trùng).";
            }
            return "Không thể ghi nhận thanh toán do lỗi hệ thống. Vui lòng thử lại sau.";
        }
    }

    /** Điều kiện thu tiền: QC đạt, mã tham chiếu chưa dùng, hóa đơn còn mở và không vượt số dư. */
    private String checkPayment(Connection conn, Map<String, Object> locked, String reference,
                                BigDecimal alreadyPaid, BigDecimal amount) throws SQLException {
        if (locked == null) return "Không tìm thấy hóa đơn cần thanh toán.";
        int jobId = (int) locked.get("jobId");
        JobDAO jobs = new JobDAO();
        if (!"IN_PROGRESS".equals(locked.get("bookingStatus")) || !"QC_PASSED".equals(locked.get("jobStatus"))
                || !"PASSED".equals(jobs.findLatestQcStatus(conn, jobId))
                || jobs.hasUnfinishedItems(conn, jobId) || jobs.hasPendingRequests(conn, jobId)) {
            return "Xe chưa đủ điều kiện QC để thu tiền.";
        }
        InvoiceStatus status;
        try {
            status = InvoiceStatus.valueOf((String) locked.get("status"));
        } catch (RuntimeException e) {
            return "Trạng thái hóa đơn không hợp lệ.";
        }
        if (reference != null && selectOne(conn, 0, "SELECT COUNT(*) FROM payments WHERE transaction_reference = ?",
                rs -> rs.getInt(1), reference) > 0) {
            return "Mã tham chiếu giao dịch '" + reference + "' đã tồn tại. Từ chối ghi nhận trùng.";
        }
        BigDecimal total = (BigDecimal) locked.get("total");
        if (!BusinessRuleValidator.canRecordPayment(status, total, alreadyPaid, amount)) {
            if (status == InvoiceStatus.PAID) return "Hóa đơn đã được thanh toán đủ trước đó. Không thể ghi nhận thêm.";
            if (status == InvoiceStatus.CANCELLED) return "Hóa đơn đã bị hủy. Không thể ghi nhận thanh toán.";
            return "Số tiền thanh toán vượt quá số dư còn lại (" + total.subtract(alreadyPaid).toPlainString() + " VNĐ).";
        }
        return null;
    }

    private Payment mapPayment(ResultSet rs) throws SQLException {
        Payment p = new Payment();
        p.setPaymentId(rs.getInt("payment_id"));
        p.setInvoiceId(rs.getInt("invoice_id"));
        p.setPaymentMethod(rs.getString("payment_method"));
        p.setAmount(rs.getBigDecimal("amount"));
        p.setTransactionReference(rs.getString("transaction_reference"));
        p.setPaidAt(dateTime(rs, "paid_at"));
        p.setBookingCode(rs.getString("booking_code"));
        p.setCustomerName(rs.getString("customer_name"));
        p.setLicensePlate(rs.getString("license_plate"));
        p.setInvoiceStatus(rs.getString("invoice_status"));
        p.setInvoiceTotal(rs.getBigDecimal("invoice_total"));
        return p;
    }
}
