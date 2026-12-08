<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="com.carcare.util.FormatUtil" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Chi tiết hóa đơn ${invoice.invoiceCode} - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main id="main-content" class="content-wrapper">
    <div class="${isCustomer ? 'customer-portal-container py-3' : 'container-fluid'}">
        <!-- Thanh tiêu đề & thao tác -->
        <div class="d-flex flex-wrap justify-content-between align-items-center mb-4 gap-2">
            <div>
                <div class="d-flex align-items-center gap-2">
                    <h1 class="page-title fw-bold mb-0"><i class="bi bi-receipt-cutoff text-primary me-2"></i>Hóa đơn <c:out value="${invoice.invoiceCode}" /></h1>
                    <c:choose>
                        <c:when test="${invoice.status == 'PAID'}">
                            <span class="badge badge-subtle-success"><i class="bi bi-check-circle-fill me-1"></i>Đã thanh toán</span>
                        </c:when>
                        <c:when test="${invoice.status == 'PARTIALLY_PAID'}">
                            <span class="badge badge-subtle-info"><i class="bi bi-pie-chart-fill me-1"></i>Thanh toán một phần</span>
                        </c:when>
                        <c:when test="${invoice.status == 'CANCELLED'}">
                            <span class="badge badge-subtle-danger">Đã hủy</span>
                        </c:when>
                        <c:otherwise>
                            <span class="badge badge-subtle-warning"><i class="bi bi-clock me-1"></i>Chưa thanh toán</span>
                        </c:otherwise>
                    </c:choose>
                    <c:if test="${invoice.bookingStatus == 'COMPLETED'}">
                        <span class="badge badge-subtle-success"><i class="bi bi-car-front-fill me-1"></i>Đã bàn giao xe</span>
                    </c:if>
                </div>
                <p class="text-muted small mb-0 mt-1">
                    Lịch hẹn: <strong><c:out value="${invoice.bookingCode}" /></strong> &middot;
                    Ngày lập: ${FormatUtil.formatDateTime(invoice.createdAt)} &middot;
                    Trạng thái QC: <strong class="text-success"><c:out value="${invoice.qcStatus != null ? invoice.qcStatus : 'PASSED'}" /></strong>
                </p>
            </div>
            <div class="d-flex flex-wrap gap-2">
                <a href="${ctx}/invoices?action=print&id=${invoice.invoiceId}" class="btn btn-outline-primary btn-sm">
                    <i class="bi bi-printer me-1"></i> In hóa đơn / Phiếu thu
                </a>
                <c:if test="${canCustomerReview}">
                    <a href="${ctx}/reviews?action=create&bookingId=${invoice.bookingId}" class="btn btn-warning btn-sm">
                        <i class="bi bi-star-fill me-1"></i> Đánh giá dịch vụ
                    </a>
                </c:if>
                <a href="${ctx}/invoices" class="btn btn-outline-secondary btn-sm">
                    <i class="bi bi-arrow-left me-1"></i> Danh sách hóa đơn
                </a>
            </div>
        </div>

        <!-- Thông báo -->
        <c:if test="${not empty successMessage}">
            <div class="alert alert-success alert-dismissible fade show d-flex align-items-center" role="alert">
                <i class="bi bi-check-circle-fill me-2"></i>
                <div><c:out value="${successMessage}" /></div>
                <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Đóng"></button>
            </div>
        </c:if>
        <c:if test="${not empty errorMessage}">
            <div class="alert alert-danger alert-dismissible fade show d-flex align-items-center" role="alert">
                <i class="bi bi-exclamation-triangle-fill me-2"></i>
                <div><c:out value="${errorMessage}" /></div>
                <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Đóng"></button>
            </div>
        </c:if>

        <div class="row g-4">
            <!-- Cột trái: Thông tin khách hàng/xe + Bảng kê chi tiết + Lịch sử thanh toán -->
            <div class="col-lg-8">
                <!-- Thông tin khách hàng & phương tiện -->
                <div class="card border-0 shadow-sm mb-4">
                    <div class="card-body">
                        <div class="row g-3">
                            <div class="col-md-6">
                                <div class="text-muted small text-uppercase fw-semibold mb-1">Thông tin khách hàng</div>
                                <div class="fw-bold text-dark fs-6"><c:out value="${invoice.customerName}" /></div>
                                <div class="small text-secondary"><i class="bi bi-telephone me-1"></i><c:out value="${invoice.customerPhone}" /></div>
                                <c:if test="${not empty invoice.customerEmail}">
                                    <div class="small text-secondary"><i class="bi bi-envelope me-1"></i><c:out value="${invoice.customerEmail}" /></div>
                                </c:if>
                                <span class="badge badge-subtle-primary mt-1">Hạng thành viên: <c:out value="${membershipLabels[invoice.membershipLevel]}" default="—" /></span>
                            </div>
                            <div class="col-md-6 border-md-start">
                                <div class="text-muted small text-uppercase fw-semibold mb-1">Thông tin phương tiện &amp; Lịch hẹn</div>
                                <div class="fw-bold text-dark fs-6">
                                    <span class="badge badge-subtle-secondary font-monospace me-1"><c:out value="${invoice.licensePlate}" /></span>
                                    <c:out value="${invoice.vehicleDisplay}" />
                                </div>
                                <div class="small text-secondary mt-1">Mã lịch hẹn: <strong><c:out value="${invoice.bookingCode}" /></strong></div>
                                <div class="small text-secondary">Trạng thái lịch hẹn: <strong><c:out value="${invoice.bookingStatus}" /></strong></div>
                                <div class="small text-secondary">Trạng thái Job Card: <strong><c:out value="${invoice.jobStatus != null ? invoice.jobStatus : 'N/A'}" /></strong></div>
                            </div>
                        </div>
                    </div>
                </div>

                <!-- Bảng kê chi tiết hạng mục hóa đơn -->
                <div class="card border-0 shadow-sm mb-4">
                    <div class="card-header bg-white py-3 d-flex justify-content-between align-items-center">
                        <span class="fw-bold text-dark"><i class="bi bi-list-check text-primary me-2"></i>Chi tiết hạng mục dịch vụ &amp; phát sinh</span>
                        <span class="badge badge-subtle-secondary">${invoice.items.size()} hạng mục</span>
                    </div>
                    <div class="table-responsive">
                        <table class="table align-middle mb-0">
                            <thead>
                                <tr>
                                    <th style="width: 50px;">#</th>
                                    <th>Hạng mục</th>
                                    <th class="text-center">Loại</th>
                                    <th class="text-center">SL</th>
                                    <th class="text-end">Đơn giá</th>
                                    <th class="text-end">Thành tiền</th>
                                </tr>
                            </thead>
                            <tbody>
                                <c:forEach var="item" items="${invoice.items}" varStatus="st">
                                    <tr>
                                        <td class="text-muted">${st.index + 1}</td>
                                        <td class="fw-semibold text-dark"><c:out value="${item.itemName}" /></td>
                                        <td class="text-center">
                                            <c:choose>
                                                <c:when test="${item.itemType == 'ADDITIONAL_SERVICE'}">
                                                    <span class="badge badge-subtle-warning">Phát sinh đã duyệt</span>
                                                </c:when>
                                                <c:when test="${item.itemType == 'PART'}">
                                                    <span class="badge badge-subtle-info">Phụ tùng</span>
                                                </c:when>
                                                <c:otherwise>
                                                    <span class="badge badge-subtle-primary">Dịch vụ chính</span>
                                                </c:otherwise>
                                            </c:choose>
                                        </td>
                                        <td class="text-center">${item.quantity}</td>
                                        <td class="text-end">${FormatUtil.formatCurrency(item.unitPrice)}</td>
                                        <td class="text-end fw-semibold">${FormatUtil.formatCurrency(item.totalPrice)}</td>
                                    </tr>
                                </c:forEach>
                            </tbody>
                            <tfoot class="table-light">
                                <tr>
                                    <td colspan="5" class="text-end text-muted">Tạm tính (Subtotal):</td>
                                    <td class="text-end fw-semibold">${FormatUtil.formatCurrency(invoice.subtotal)}</td>
                                </tr>
                                <tr>
                                    <td colspan="5" class="text-end text-muted">Chiết khấu thành viên (<c:out value="${membershipLabels[invoice.membershipLevel]}" default="—" />):</td>
                                    <td class="text-end text-success fw-semibold">- ${FormatUtil.formatCurrency(invoice.discountAmount)}</td>
                                </tr>
                                <tr>
                                    <td colspan="5" class="text-end text-muted">Thuế VAT:</td>
                                    <td class="text-end fw-semibold">${FormatUtil.formatCurrency(invoice.taxAmount)}</td>
                                </tr>
                                <tr>
                                    <td colspan="5" class="text-end fw-bold fs-6 text-dark">TỔNG CỘNG THANH TOÁN:</td>
                                    <td class="text-end fw-bold fs-5 text-primary">${FormatUtil.formatCurrency(invoice.totalAmount)}</td>
                                </tr>
                            </tfoot>
                        </table>
                    </div>
                </div>

                <!-- Lịch sử giao dịch thanh toán -->
                <div class="card border-0 shadow-sm">
                    <div class="card-header bg-white py-3 d-flex justify-content-between align-items-center">
                        <span class="fw-bold text-dark"><i class="bi bi-clock-history text-primary me-2"></i>Lịch sử giao dịch thanh toán</span>
                        <span class="badge badge-subtle-secondary">${invoice.payments.size()} giao dịch</span>
                    </div>
                    <div class="table-responsive">
                        <table class="table table-hover align-middle mb-0">
                            <thead>
                                <tr>
                                    <th>Mã GD</th>
                                    <th>Thời gian</th>
                                    <th>Phương thức</th>
                                    <th>Mã tham chiếu</th>
                                    <th class="text-end">Số tiền</th>
                                </tr>
                            </thead>
                            <tbody>
                                <c:choose>
                                    <c:when test="${empty invoice.payments}">
                                        <tr>
                                            <td colspan="5" class="text-center text-muted py-4">Chưa có giao dịch thanh toán nào được ghi nhận.</td>
                                        </tr>
                                    </c:when>
                                    <c:otherwise>
                                        <c:forEach var="pay" items="${invoice.payments}">
                                            <tr>
                                                <td class="font-monospace small">#PAY-${pay.paymentId}</td>
                                                <td class="small">${FormatUtil.formatDateTime(pay.paidAt)}</td>
                                                <td>
                                                    <c:choose>
                                                        <c:when test="${pay.paymentMethod == 'CASH'}"><span class="badge badge-subtle-secondary"><i class="bi bi-cash me-1"></i>Tiền mặt</span></c:when>
                                                        <c:when test="${pay.paymentMethod == 'BANK_TRANSFER'}"><span class="badge badge-subtle-info"><i class="bi bi-bank me-1"></i>Chuyển khoản</span></c:when>
                                                        <c:when test="${pay.paymentMethod == 'CREDIT_CARD'}"><span class="badge badge-subtle-primary"><i class="bi bi-credit-card me-1"></i>Thẻ ngân hàng</span></c:when>
                                                        <c:otherwise><span class="badge badge-subtle-warning"><i class="bi bi-wallet2 me-1"></i>Ví điện tử</span></c:otherwise>
                                                    </c:choose>
                                                </td>
                                                <td class="font-monospace small text-muted">
                                                    <c:out value="${not empty pay.transactionReference ? pay.transactionReference : '—'}" />
                                                </td>
                                                <td class="text-end fw-bold text-success">${FormatUtil.formatCurrency(pay.amount)}</td>
                                            </tr>
                                        </c:forEach>
                                    </c:otherwise>
                                </c:choose>
                            </tbody>
                        </table>
                    </div>
                </div>
            </div>

            <!-- Cột phải: Tóm tắt công nợ + Form thu tiền + Xác nhận bàn giao xe -->
            <div class="col-lg-4">
                <!-- Tóm tắt số dư -->
                <div class="card border-0 shadow-sm mb-4">
                    <div class="card-header bg-white py-3 fw-bold text-dark">
                        <i class="bi bi-wallet2 text-primary me-2"></i>Tình trạng công nợ
                    </div>
                    <div class="card-body">
                        <div class="d-flex justify-content-between mb-2">
                            <span class="text-muted">Tổng phải thu:</span>
                            <span class="fw-bold">${FormatUtil.formatCurrency(invoice.totalAmount)}</span>
                        </div>
                        <div class="d-flex justify-content-between mb-2">
                            <span class="text-muted">Đã thanh toán:</span>
                            <span class="fw-bold text-success">${FormatUtil.formatCurrency(invoice.paidAmount)}</span>
                        </div>
                        <hr>
                        <div class="d-flex justify-content-between align-items-center">
                            <span class="fw-bold text-dark">Số dư còn lại:</span>
                            <span class="fs-5 fw-bold ${invoice.remainingBalance > 0 ? 'text-danger' : 'text-success'}">
                                ${FormatUtil.formatCurrency(invoice.remainingBalance)}
                            </span>
                        </div>
                    </div>
                </div>

                <!-- Form ghi nhận thanh toán (Chỉ Lễ tân / Quản lý / Admin) -->
                <c:if test="${canManageInvoices}">
                    <div class="card border-0 shadow-sm mb-4">
                        <div class="card-header bg-white py-3 fw-bold text-dark">
                            <i class="bi bi-cash-coin text-success me-2"></i>Ghi nhận thanh toán
                        </div>
                        <div class="card-body">
                            <c:choose>
                                <c:when test="${canRecordPayment}">
                                    <form method="post" action="${ctx}/payments" id="paymentForm" novalidate>
<input type="hidden" name="paymentRequestId" value="${paymentRequestId}">
                                        <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}">
                                        <input type="hidden" name="invoiceId" value="${invoice.invoiceId}">

                                        <div class="mb-3">
                                            <label for="paymentMethod" class="form-label fw-semibold small">Phương thức thanh toán</label>
                                            <select name="paymentMethod" id="paymentMethod" class="form-select" required>
                                                <option value="CASH">Tiền mặt</option>
                                                <option value="BANK_TRANSFER">Chuyển khoản ngân hàng</option>
                                                <option value="CREDIT_CARD">Thẻ ngân hàng</option>
                                                <option value="E_WALLET">Ví điện tử</option>
                                            </select>
                                        </div>

                                        <div class="mb-3">
                                            <label for="paymentAmount" class="form-label fw-semibold small">Số tiền thu (VNĐ)</label>
                                            <input type="number" name="amount" id="paymentAmount" class="form-control"
                                                   step="0.01" min="1" max="${invoice.remainingBalance}"
                                                   value="${invoice.remainingBalance}" required>
                                            <div class="form-text">Tối đa: ${FormatUtil.formatCurrency(invoice.remainingBalance)}</div>
                                        </div>

                                        <div class="mb-3">
                                            <label for="transactionReference" class="form-label fw-semibold small">
                                                Mã giao dịch / Tham chiếu <span id="refRequiredBadge" class="text-danger d-none">*</span>
                                            </label>
                                            <input type="text" name="transactionReference" id="transactionReference"
                                                   class="form-control" maxlength="100"
                                                   placeholder="VD: FT261202001 (bắt buộc nếu CK/Thẻ)">
                                        </div>

                                        <button type="submit" class="btn btn-success w-100 fw-semibold">
                                            <i class="bi bi-check-circle me-1"></i> Xác nhận đã thu tiền
                                        </button>
                                    </form>
                                </c:when>
                                <c:when test="${invoice.status == 'PAID'}">
                                    <div class="alert alert-success mb-0 small d-flex align-items-center">
                                        <i class="bi bi-check-circle-fill fs-5 me-2"></i>
                                        <div>Hóa đơn đã được thanh toán đầy đủ. Không thể ghi nhận thêm giao dịch.</div>
                                    </div>
                                </c:when>
                                <c:otherwise>
                                    <div class="alert alert-warning mb-0 small" role="alert">
                                        Hóa đơn hiện không đủ điều kiện ghi nhận thanh toán.
                                    </div>
                                </c:otherwise>
                            </c:choose>
                        </div>
                    </div>

                    <!-- Khối xác nhận bàn giao xe -->
                    <div class="card border-0 shadow-sm">
                        <div class="card-header bg-white py-3 fw-bold text-dark">
                            <i class="bi bi-key-fill text-primary me-2"></i>Xác nhận bàn giao xe
                        </div>
                        <div class="card-body">
                            <c:choose>
                                <c:when test="${invoice.bookingStatus == 'COMPLETED'}">
                                    <div class="alert alert-success mb-0 small">
                                        <i class="bi bi-check-circle-fill me-1"></i>
                                        Xe đã được bàn giao và lịch hẹn đã chuyển sang trạng thái <strong>COMPLETED</strong>.
                                    </div>
                                </c:when>
                                <c:when test="${canHandover}">
                                    <p class="small text-muted mb-3">
                                        Lịch hẹn đã đạt kiểm định QC và hóa đơn đã thanh toán đủ 100%. Nhấn xác nhận để bàn giao xe cho khách và hoàn tất lịch hẹn.
                                    </p>
                                    <form method="post" action="${ctx}/invoices">
                                        <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}">
                                        <input type="hidden" name="action" value="handover">
                                        <input type="hidden" name="invoiceId" value="${invoice.invoiceId}">
                                        <div class="mb-3">
                                            <label for="handoverNote" class="form-label small fw-semibold">Ghi chú bàn giao (tùy chọn)</label>
                                            <textarea name="handoverNote" id="handoverNote" class="form-control form-control-sm" rows="2"
                                                      maxlength="300" placeholder="VD: Đã bàn giao chìa khóa và kiểm tra ngoại thất cùng khách..."></textarea>
                                        </div>
                                        <button type="submit" class="btn btn-primary w-100 fw-semibold">
                                            <i class="bi bi-car-front-fill me-1"></i> Xác nhận bàn giao xe (Hoàn tất)
                                        </button>
                                    </form>
                                </c:when>
                                <c:otherwise>
                                    <div class="alert alert-warning mb-0 small">
                                        <i class="bi bi-exclamation-circle-fill me-1"></i>
                                        <strong>Chưa đủ điều kiện bàn giao xe:</strong>
                                        Yêu cầu Job Card đạt <code>QC_PASSED/DONE</code> và hóa đơn ở trạng thái <code>PAID</code>.
                                    </div>
                                </c:otherwise>
                            </c:choose>
                        </div>
                    </div>
                </c:if>
            </div>
        </div>
    </div>
</main>

<script>
(function () {
    const methodEl = document.getElementById('paymentMethod');
    const refEl = document.getElementById('transactionReference');
    const badgeEl = document.getElementById('refRequiredBadge');
    const formEl = document.getElementById('paymentForm');
    if (!methodEl || !refEl || !formEl) return;

    function syncRefRequirement() {
        const needsRef = methodEl.value !== 'CASH';
        refEl.required = needsRef;
        if (badgeEl) badgeEl.classList.toggle('d-none', !needsRef);
    }
    methodEl.addEventListener('change', syncRefRequirement);
    syncRefRequirement();

    formEl.addEventListener('submit', function (e) {
        const amountInput = document.getElementById('paymentAmount');
        const val = parseFloat(amountInput.value);
        const max = parseFloat(amountInput.max);
        if (isNaN(val) || val <= 0 || val > max) {
            e.preventDefault();
            window.CarCareFeedback(formEl, 'Số tiền thanh toán phải lớn hơn 0 và không vượt quá số dư còn lại.');
            return;
        }
        if (methodEl.value !== 'CASH' && !refEl.value.trim()) {
            e.preventDefault();
            window.CarCareFeedback(formEl, 'Vui lòng nhập mã giao dịch / tham chiếu cho hình thức thanh toán này.');
            refEl.focus();
        }
    });
})();
</script>

<%@ include file="../layout/footer.jspf" %>
