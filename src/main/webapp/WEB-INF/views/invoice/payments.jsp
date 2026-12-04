<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="com.carcare.util.FormatUtil" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Tra cứu giao dịch thanh toán - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main id="main-content" class="content-wrapper">
    <div class="container-fluid">
        <div class="d-flex flex-wrap justify-content-between align-items-center mb-4 gap-2">
            <div>
                <h1 class="page-title fw-bold mb-1"><i class="bi bi-credit-card-2-front text-primary me-2"></i>Tra cứu Giao dịch Thanh toán</h1>
                <p class="text-muted small mb-0">Theo dõi toàn bộ chứng từ thu tiền mặt, chuyển khoản, thẻ và ví điện tử theo thời gian</p>
            </div>
            <div class="d-flex gap-2">
                <a href="${ctx}/invoices" class="btn btn-outline-primary btn-sm">
                    <i class="bi bi-receipt me-1"></i> Danh sách hóa đơn
                </a>
                <a href="${ctx}/home" class="btn btn-outline-secondary btn-sm">
                    <i class="bi bi-arrow-left me-1"></i> Bảng điều khiển
                </a>
            </div>
        </div>

        <!-- 3 Thẻ tổng hợp dòng tiền -->
        <div class="row g-3 mb-4">
            <div class="col-md-4">
                <div class="stat-card stat-success">
                    <div class="stat-title">Tổng tiền thu (Theo bộ lọc)</div>
                    <div class="stat-value text-success fs-4">${FormatUtil.formatCurrency(totalAmount)}</div>
                    <div class="stat-desc">${payments.size()} giao dịch hợp lệ</div>
                </div>
            </div>
            <div class="col-md-4">
                <div class="stat-card">
                    <div class="stat-title">Thu bằng Tiền mặt</div>
                    <div class="stat-value text-dark fs-4">${FormatUtil.formatCurrency(cashTotal)}</div>
                    <div class="stat-desc">Phương thức CASH</div>
                </div>
            </div>
            <div class="col-md-4">
                <div class="stat-card stat-info">
                    <div class="stat-title">Chuyển khoản / Thẻ / Ví</div>
                    <div class="stat-value text-info fs-4">${FormatUtil.formatCurrency(transferTotal)}</div>
                    <div class="stat-desc">Thanh toán không tiền mặt</div>
                </div>
            </div>
        </div>

        <!-- Bộ lọc giao dịch -->
        <div class="card border-0 shadow-sm mb-4">
            <div class="card-body">
                <form method="get" action="${ctx}/payments" class="row g-2 align-items-end">
                    <div class="col-md-3">
                        <label class="form-label small fw-semibold">Từ khóa</label>
                        <input type="text" name="keyword" value="<c:out value='${keyword}' />" class="form-control form-control-sm"
                               placeholder="Mã HĐ, mã GD, tên khách, biển số...">
                    </div>
                    <div class="col-md-2">
                        <label class="form-label small fw-semibold">Phương thức</label>
                        <select name="method" class="form-select form-select-sm">
                            <option value="ALL" ${selectedMethod == 'ALL' ? 'selected' : ''}>Tất cả</option>
                            <option value="CASH" ${selectedMethod == 'CASH' ? 'selected' : ''}>Tiền mặt</option>
                            <option value="BANK_TRANSFER" ${selectedMethod == 'BANK_TRANSFER' ? 'selected' : ''}>Chuyển khoản</option>
                            <option value="CREDIT_CARD" ${selectedMethod == 'CREDIT_CARD' ? 'selected' : ''}>Thẻ ngân hàng</option>
                            <option value="E_WALLET" ${selectedMethod == 'E_WALLET' ? 'selected' : ''}>Ví điện tử</option>
                        </select>
                    </div>
                    <div class="col-md-2">
                        <label class="form-label small fw-semibold">Từ ngày</label>
                        <input type="date" name="fromDate" value="${fromDate}" class="form-control form-control-sm">
                    </div>
                    <div class="col-md-2">
                        <label class="form-label small fw-semibold">Đến ngày</label>
                        <input type="date" name="toDate" value="${toDate}" class="form-control form-control-sm">
                    </div>
                    <div class="col-md-3 d-flex gap-2">
                        <button type="submit" class="btn btn-primary btn-sm flex-grow-1">
                            <i class="bi bi-funnel me-1"></i> Lọc giao dịch
                        </button>
                        <a href="${ctx}/payments" class="btn btn-outline-secondary btn-sm">Đặt lại</a>
                    </div>
                </form>
            </div>
        </div>

        <!-- Bảng lịch sử giao dịch -->
        <div class="card border-0 shadow-sm">
            <div class="table-responsive">
                <table class="table table-hover align-middle mb-0" data-paginate="10">
                    <thead>
                        <tr>
                            <th>Mã GD</th>
                            <th>Hóa đơn</th>
                            <th>Khách hàng &amp; Xe</th>
                            <th>Thời gian thu</th>
                            <th>Phương thức</th>
                            <th>Mã tham chiếu</th>
                            <th class="text-end">Số tiền thu</th>
                            <th class="text-end">Thao tác</th>
                        </tr>
                    </thead>
                    <tbody>
                        <c:choose>
                            <c:when test="${empty payments}">
                                <tr>
                                    <td colspan="8" class="text-center text-muted py-5">Không tìm thấy giao dịch thanh toán nào.</td>
                                </tr>
                            </c:when>
                            <c:otherwise>
                                <c:forEach var="p" items="${payments}">
                                    <tr>
                                        <td class="font-monospace small fw-semibold">#PAY-${p.paymentId}</td>
                                        <td>
                                            <a href="${ctx}/invoices?action=detail&id=${p.invoiceId}" class="text-decoration-none">
                                                <span class="badge badge-subtle-primary font-monospace"><c:out value="${p.invoiceCode}" /></span>
                                            </a>
                                            <div class="small text-muted"><c:out value="${p.bookingCode}" /></div>
                                        </td>
                                        <td>
                                            <div class="fw-semibold text-dark"><c:out value="${p.customerName}" /></div>
                                            <small class="text-muted font-monospace"><c:out value="${p.licensePlate}" /></small>
                                        </td>
                                        <td class="small">${FormatUtil.formatDateTime(p.paidAt)}</td>
                                        <td>
                                            <c:choose>
                                                <c:when test="${p.paymentMethod == 'CASH'}"><span class="badge badge-subtle-secondary"><i class="bi bi-cash me-1"></i>Tiền mặt</span></c:when>
                                                <c:when test="${p.paymentMethod == 'BANK_TRANSFER'}"><span class="badge badge-subtle-info"><i class="bi bi-bank me-1"></i>Chuyển khoản</span></c:when>
                                                <c:when test="${p.paymentMethod == 'CREDIT_CARD'}"><span class="badge badge-subtle-primary"><i class="bi bi-credit-card me-1"></i>Thẻ</span></c:when>
                                                <c:otherwise><span class="badge badge-subtle-warning"><i class="bi bi-wallet2 me-1"></i>Ví điện tử</span></c:otherwise>
                                            </c:choose>
                                        </td>
                                        <td class="font-monospace small text-muted"><c:out value="${not empty p.transactionReference ? p.transactionReference : '—'}" /></td>
                                        <td class="text-end fw-bold text-success">${FormatUtil.formatCurrency(p.amount)}</td>
                                        <td class="text-end">
                                            <a href="${ctx}/invoices?action=print&id=${p.invoiceId}" class="btn btn-outline-secondary btn-sm" title="In phiếu" aria-label="In phiếu">
                                                <i class="bi bi-printer"></i>
                                            </a>
                                        </td>
                                    </tr>
                                </c:forEach>
                            </c:otherwise>
                        </c:choose>
                    </tbody>
                </table>
            </div>
        </div>
    </div>
</main>

<%@ include file="../layout/footer.jspf" %>
