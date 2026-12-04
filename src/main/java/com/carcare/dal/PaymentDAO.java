package com.carcare.dal;

import com.carcare.model.Payment;
import com.carcare.model.enums.InvoiceStatus;
import com.carcare.model.enums.PaymentMethod;
import com.carcare.util.BusinessRuleValidator;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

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

    public Payment findById(int paymentId) {
        String sql = BASE_SELECT_SQL + "WHERE p.payment_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, paymentId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapPayment(rs);
                }
            }
        } catch (SQLException e) {
            System.err.println("[PaymentDAO] Loi findById: " + e.getMessage());
        }
        return null;
    }

    public List<Payment> findByInvoiceId(int invoiceId) {
        List<Payment> list = new ArrayList<>();
        String sql = BASE_SELECT_SQL + "WHERE p.invoice_id = ? ORDER BY p.paid_at DESC, p.payment_id DESC";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, invoiceId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    list.add(mapPayment(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("[PaymentDAO] Loi findByInvoiceId: " + e.getMessage());
        }
        return list;
    }

    public List<Payment> findAll() {
        return findFiltered(null, null, null, null);
    }

    public List<Payment> findFiltered(String keyword, String method, LocalDate fromDate, LocalDate toDate) {
        List<Payment> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder(BASE_SELECT_SQL);
        sql.append("WHERE 1=1 ");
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
            sql.append("AND (CONCAT('INV-', RIGHT(CONCAT('00000', p.invoice_id), 5)) LIKE ? OR b.booking_code LIKE ? OR c.full_name LIKE ? OR v.license_plate LIKE ? OR p.transaction_reference LIKE ?) ");
            params.add(kw);
            params.add(kw);
            params.add(kw);
            params.add(kw);
            params.add(kw);
        }

        sql.append("ORDER BY p.paid_at DESC, p.payment_id DESC");

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                stmt.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    list.add(mapPayment(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("[PaymentDAO] Loi findFiltered: " + e.getMessage());
        }
        return list;
    }

    /**
     * Ghi nhận giao dịch thanh toán trong Transaction có khóa dòng (SELECT ... UPDLOCK, HOLDLOCK)
     * nhằm ngăn chặn thanh toán vượt số dư hoặc ghi nhận trùng khi có yêu cầu đồng thời.
     * Trả về null nếu thành công, hoặc thông báo lỗi nếu bị chặn.
     */
    public String recordPaymentTransaction(int invoiceId, PaymentMethod method, BigDecimal amount, String transactionRef) {
        if (method == null) {
            return "Phương thức thanh toán không hợp lệ.";
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return "Số tiền thanh toán phải lớn hơn 0.";
        }

        String normalizedRef = (transactionRef != null && !transactionRef.isBlank()) ? transactionRef.trim() : null;

        Connection conn = null;
        try {
            conn = beginTransaction();

            // 1. Khóa dòng hóa đơn để đảm bảo tính tuần tự khi có nhiều request thanh toán đồng thời
            String lockSql = "SELECT total_amount, status FROM invoices WITH (UPDLOCK, HOLDLOCK) WHERE invoice_id = ?";
            BigDecimal totalAmount;
            String currentStatusStr;
            try (PreparedStatement stmt = conn.prepareStatement(lockSql)) {
                stmt.setInt(1, invoiceId);
                try (ResultSet rs = stmt.executeQuery()) {
                    if (!rs.next()) {
                        rollback(conn);
                        return "Không tìm thấy hóa đơn cần thanh toán.";
                    }
                    totalAmount = rs.getBigDecimal("total_amount");
                    currentStatusStr = rs.getString("status");
                }
            }

            InvoiceStatus currentStatus;
            try {
                currentStatus = InvoiceStatus.valueOf(currentStatusStr);
            } catch (Exception e) {
                rollback(conn);
                return "Trạng thái hóa đơn không hợp lệ.";
            }

            // 2. Kiểm tra trùng mã tham chiếu giao dịch (nếu có)
            if (normalizedRef != null) {
                try (PreparedStatement stmt = conn.prepareStatement(
                        "SELECT COUNT(*) FROM payments WHERE transaction_reference = ?")) {
                    stmt.setString(1, normalizedRef);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (rs.next() && rs.getInt(1) > 0) {
                            rollback(conn);
                            return "Mã tham chiếu giao dịch '" + normalizedRef + "' đã tồn tại. Từ chối ghi nhận trùng.";
                        }
                    }
                }
            }

            // 3. Tính tổng tiền đã thu thực tế bên trong Transaction sau khi đã lock
            BigDecimal alreadyPaid = BigDecimal.ZERO;
            try (PreparedStatement stmt = conn.prepareStatement(
                    "SELECT COALESCE(SUM(amount), 0.00) FROM payments WHERE invoice_id = ?")) {
                stmt.setInt(1, invoiceId);
                try (ResultSet rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        BigDecimal sum = rs.getBigDecimal(1);
                        if (sum != null) alreadyPaid = sum;
                    }
                }
            }

            // 4. Kiểm tra quy tắc nghiệp vụ: không vượt số dư, không trả trên hóa đơn đã PAID/CANCELLED
            if (!BusinessRuleValidator.canRecordPayment(currentStatus, totalAmount, alreadyPaid, amount)) {
                rollback(conn);
                if (currentStatus == InvoiceStatus.PAID) {
                    return "Hóa đơn đã được thanh toán đủ trước đó. Không thể ghi nhận thêm.";
                }
                if (currentStatus == InvoiceStatus.CANCELLED) {
                    return "Hóa đơn đã bị hủy. Không thể ghi nhận thanh toán.";
                }
                BigDecimal remaining = totalAmount.subtract(alreadyPaid);
                return "Số tiền thanh toán vượt quá số dư còn lại (" + remaining.toPlainString() + " VNĐ).";
            }

            // 5. Ghi nhận bản ghi thanh toán mới
            String insertSql = "INSERT INTO payments (invoice_id, payment_method, amount, transaction_reference) VALUES (?, ?, ?, ?)";
            try (PreparedStatement stmt = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                stmt.setInt(1, invoiceId);
                stmt.setString(2, method.name());
                stmt.setBigDecimal(3, amount);
                if (normalizedRef != null) {
                    stmt.setString(4, normalizedRef);
                } else {
                    stmt.setNull(4, java.sql.Types.VARCHAR);
                }
                stmt.executeUpdate();
            }

            // 6. Cập nhật trạng thái hóa đơn mới (PAID hoặc PARTIALLY_PAID)
            BigDecimal newPaid = alreadyPaid.add(amount);
            InvoiceStatus nextStatus = (newPaid.compareTo(totalAmount) >= 0)
                    ? InvoiceStatus.PAID
                    : InvoiceStatus.PARTIALLY_PAID;

            try (PreparedStatement stmt = conn.prepareStatement(
                    "UPDATE invoices SET status = ? WHERE invoice_id = ?")) {
                stmt.setString(1, nextStatus.name());
                stmt.setInt(2, invoiceId);
                stmt.executeUpdate();
            }

            commit(conn);
            return null;
        } catch (SQLException e) {
            rollback(conn);
            System.err.println("[PaymentDAO] Loi recordPaymentTransaction: " + e.getMessage());
            if (isDuplicateKey(e)) {
                return "Mã tham chiếu giao dịch đã tồn tại trong hệ thống (chống ghi nhận trùng).";
            }
            return "Không thể ghi nhận thanh toán do lỗi hệ thống. Vui lòng thử lại sau.";
        } finally {
            close(conn);
        }
    }

    public boolean insert(Payment item) {
        if (item == null) return false;
        String sql = "INSERT INTO payments (invoice_id, payment_method, amount, transaction_reference) VALUES (?, ?, ?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setInt(1, item.getInvoiceId());
            stmt.setString(2, item.getPaymentMethod());
            stmt.setBigDecimal(3, item.getAmount());
            stmt.setString(4, item.getTransactionReference());
            int affected = stmt.executeUpdate();
            if (affected > 0) {
                try (ResultSet keys = stmt.getGeneratedKeys()) {
                    if (keys.next()) {
                        item.setPaymentId(keys.getInt(1));
                    }
                }
                return true;
            }
        } catch (SQLException e) {
            System.err.println("[PaymentDAO] Loi insert: " + e.getMessage());
        }
        return false;
    }

    public boolean update(Payment item) {
        if (item == null || item.getPaymentId() <= 0) return false;
        String sql = "UPDATE payments SET payment_method = ?, amount = ?, transaction_reference = ? WHERE payment_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, item.getPaymentMethod());
            stmt.setBigDecimal(2, item.getAmount());
            stmt.setString(3, item.getTransactionReference());
            stmt.setInt(4, item.getPaymentId());
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("[PaymentDAO] Loi update: " + e.getMessage());
            return false;
        }
    }

    public boolean delete(int paymentId) {
        String sql = "DELETE FROM payments WHERE payment_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, paymentId);
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("[PaymentDAO] Loi delete: " + e.getMessage());
            return false;
        }
    }

    private Payment mapPayment(ResultSet rs) throws SQLException {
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
        p.setBookingCode(rs.getString("booking_code"));
        p.setCustomerName(rs.getString("customer_name"));
        p.setLicensePlate(rs.getString("license_plate"));
        p.setInvoiceStatus(rs.getString("invoice_status"));
        p.setInvoiceTotal(rs.getBigDecimal("invoice_total"));
        return p;
    }
}
