<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="common.FormatUtil" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="In hóa đơn ${invoice.invoiceCode} - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<style>
@media print {
    body.portal-staff { display: block; }
    .app-topbar, .sidebar, .app-footer, .no-print {
        display: none !important;
    }
    .content-wrapper {
        margin: 0 !important;
        padding: 0 !important;
        width: 100% !important;
    }
    .print-sheet {
        box-shadow: none !important;
        border: none !important;
    }
}
</style>

<main id="main-content" class="content-wrapper">
    <div class="container-fluid" style="max-width: 900px;">
        <!-- Thanh công cụ không in -->
        <div class="d-flex justify-content-between align-items-center mb-3 no-print">
            <a href="${ctx}/invoices?action=detail&id=${invoice.invoiceId}" class="btn btn-outline-secondary btn-sm">
                <i class="bi bi-arrow-left me-1"></i> Quay lại chi tiết hóa đơn
            </a>
            <button type="button" class="btn btn-primary btn-sm" onclick="window.print()">
                <i class="bi bi-printer me-1"></i> In hóa đơn / Phiếu thanh toán
            </button>
        </div>

        <!-- Phiếu in hóa đơn chuẩn -->
        <div class="card border shadow-sm print-sheet">
            <div class="card-body p-4 p-md-5">
                <!-- Header trung tâm -->
                <div class="d-flex justify-content-between align-items-start border-bottom pb-4 mb-4">
                    <div>
                        <img src="${ctx}/img/logo.png" alt="CarCare" width="96" height="96" class="mb-2 d-block">
                        <h4 class="fw-bold mb-1">TRUNG TÂM CHĂM SÓC XE CARCARE</h4>
                        <div class="small text-muted">Địa chỉ: 123 Nguyễn Văn Cừ, Quận 5, TP. Hồ Chí Minh</div>
                        <div class="small text-muted">Hotline: 1900 6868 &middot; Email: support@carcare.vn</div>
                    </div>
                    <div class="text-end">
                        <h5 class="fw-bold text-uppercase mb-1">HÓA ĐƠN DỊCH VỤ &amp; PHIẾU THU</h5>
                        <div class="font-monospace fw-bold text-dark">Số HĐ: <c:out value="${invoice.invoiceCode}" /></div>
                        <div class="small text-muted">Mã lịch hẹn: <c:out value="${invoice.bookingCode}" /></div>
                        <div class="small text-muted">Ngày lập: ${FormatUtil.formatDateTime(invoice.createdAt)}</div>
                    </div>
                </div>

                <!-- Thông tin khách hàng và xe -->
                <div class="row mb-4">
                    <div class="col-6">
                        <div class="small text-muted text-uppercase fw-semibold">Khách hàng</div>
                        <div class="fw-bold"><c:out value="${invoice.customerName}" /></div>
                        <div class="small">SĐT: <c:out value="${invoice.customerPhone}" /></div>
                        <div class="small">Hạng thành viên: <c:out value="${membershipLabels[invoice.membershipLevel]}" default="—" /></div>
                    </div>
                    <div class="col-6 text-end">
                        <div class="small text-muted text-uppercase fw-semibold">Phương tiện</div>
                        <div class="fw-bold"><c:out value="${invoice.licensePlate}" /></div>
                        <div class="small"><c:out value="${invoice.vehicleDisplay}" /></div>
                        <div class="small">Trạng thái: <strong>
                            <c:choose>
                                <c:when test="${invoice.status == 'PAID'}">Đã thanh toán</c:when>
                                <c:when test="${invoice.status == 'PARTIALLY_PAID'}">Thanh toán một phần</c:when>
                                <c:when test="${invoice.status == 'CANCELLED'}">Đã hủy</c:when>
                                <c:otherwise>Chưa thanh toán</c:otherwise>
                            </c:choose>
                        </strong></div>
                    </div>
                </div>

                <!-- Bảng chi tiết hạng mục -->
                <table class="table table-bordered align-middle mb-4">
                    <thead class="table-light">
                        <tr>
                            <th class="text-center" style="width: 45px;">STT</th>
                            <th>Nội dung dịch vụ / Hạng mục</th>
                            <th class="text-center" style="width: 70px;">SL</th>
                            <th class="text-end" style="width: 140px;">Đơn giá</th>
                            <th class="text-end" style="width: 150px;">Thành tiền</th>
                        </tr>
                    </thead>
                    <tbody>
                        <c:forEach var="item" items="${invoice.items}" varStatus="st">
                            <tr>
                                <td class="text-center">${st.index + 1}</td>
                                <td><c:out value="${item.itemName}" /></td>
                                <td class="text-center">${item.quantity}</td>
                                <td class="text-end">${FormatUtil.formatCurrency(item.unitPrice)}</td>
                                <td class="text-end fw-semibold">${FormatUtil.formatCurrency(item.totalPrice)}</td>
                            </tr>
                        </c:forEach>
                    </tbody>
                    <tfoot>
                        <tr>
                            <td colspan="4" class="text-end">Tạm tính:</td>
                            <td class="text-end">${FormatUtil.formatCurrency(invoice.subtotal)}</td>
                        </tr>
                        <tr>
                            <td colspan="4" class="text-end">Chiết khấu thành viên:</td>
                            <td class="text-end">- ${FormatUtil.formatCurrency(invoice.discountAmount)}</td>
                        </tr>
                        <tr>
                            <td colspan="4" class="text-end">Thuế VAT:</td>
                            <td class="text-end">${FormatUtil.formatCurrency(invoice.taxAmount)}</td>
                        </tr>
                        <tr class="table-light">
                            <td colspan="4" class="text-end fw-bold">TỔNG CỘNG PHẢI THANH TOÁN:</td>
                            <td class="text-end fw-bold fs-6 text-primary">${FormatUtil.formatCurrency(invoice.totalAmount)}</td>
                        </tr>
                        <tr>
                            <td colspan="4" class="text-end">Đã thanh toán:</td>
                            <td class="text-end text-success fw-semibold">${FormatUtil.formatCurrency(invoice.paidAmount)}</td>
                        </tr>
                        <tr>
                            <td colspan="4" class="text-end fw-semibold">Còn lại:</td>
                            <td class="text-end fw-bold">${FormatUtil.formatCurrency(invoice.remainingBalance)}</td>
                        </tr>
                    </tfoot>
                </table>

                <!-- Lịch sử thanh toán -->
                <c:if test="${not empty invoice.payments}">
                    <div class="mb-4">
                        <div class="fw-bold small text-uppercase text-muted mb-2">Chi tiết giao dịch thanh toán</div>
                        <table class="table table-sm table-bordered mb-0">
                            <thead class="table-light">
                                <tr>
                                    <th>Thời gian</th>
                                    <th>Hình thức</th>
                                    <th>Mã tham chiếu</th>
                                    <th class="text-end">Số tiền</th>
                                </tr>
                            </thead>
                            <tbody>
                                <c:forEach var="pay" items="${invoice.payments}">
                                    <tr>
                                        <td>${FormatUtil.formatDateTime(pay.paidAt)}</td>
                                        <td>
                                            <c:choose>
                                                <c:when test="${pay.paymentMethod == 'CASH'}">Tiền mặt</c:when>
                                                <c:when test="${pay.paymentMethod == 'BANK_TRANSFER'}">Chuyển khoản</c:when>
                                                <c:when test="${pay.paymentMethod == 'CREDIT_CARD'}">Thẻ ngân hàng</c:when>
                                                <c:when test="${pay.paymentMethod == 'E_WALLET'}">Ví điện tử</c:when>
                                                <c:otherwise><c:out value="${displayLabels[pay.paymentMethod]}" default="—" /></c:otherwise>
                                            </c:choose>
                                        </td>
                                        <td><c:out value="${not empty pay.transactionReference ? pay.transactionReference : '—'}" /></td>
                                        <td class="text-end">${FormatUtil.formatCurrency(pay.amount)}</td>
                                    </tr>
                                </c:forEach>
                            </tbody>
                        </table>
                    </div>
                </c:if>

                <!-- Chữ ký xác nhận -->
                <div class="row text-center mt-5 pt-3">
                    <div class="col-6">
                        <div class="fw-bold">Khách hàng</div>
                        <div class="small text-muted mb-5">(Ký và ghi rõ họ tên)</div>
                        <div class="fw-semibold"><c:out value="${invoice.customerName}" /></div>
                    </div>
                    <div class="col-6">
                        <div class="fw-bold">Nhân viên thu ngân / Lễ tân</div>
                        <div class="small text-muted mb-5">(Ký và đóng dấu xác nhận)</div>
                        <div class="fw-semibold">CarCareBooking</div>
                    </div>
                </div>
            </div>
        </div>
    </div>
</main>

<%@ include file="../layout/footer.jspf" %>
