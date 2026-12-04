<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="com.carcare.util.FormatUtil" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Hóa đơn & Thanh toán - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main id="main-content" class="content-wrapper">
    <div class="${isCustomer ? 'customer-portal-container py-3' : 'container-fluid'}">
        <!-- Tiêu đề trang & Tác vụ -->
        <div class="d-flex flex-wrap justify-content-between align-items-center mb-4 gap-2">
            <div>
                <h1 class="page-title fw-bold mb-1">
                    <i class="bi bi-receipt text-primary me-2"></i>
                    <c:choose>
                        <c:when test="${canManageInvoices}">Quản lý Hóa đơn, Thanh toán &amp; Bàn giao xe</c:when>
                        <c:otherwise>Hóa đơn dịch vụ của tôi</c:otherwise>
                    </c:choose>
                </h1>
                <p class="text-muted small mb-0">
                    <c:choose>
                        <c:when test="${canManageInvoices}">Lập hóa đơn sau kiểm định QC, thu tiền thanh toán, in phiếu và xác nhận bàn giao xe</c:when>
                        <c:otherwise>Tra cứu chi tiết chi phí dịch vụ, trạng thái thanh toán và in phiếu hóa đơn của quý khách</c:otherwise>
                    </c:choose>
                </p>
            </div>
            <div class="d-flex gap-2">
                <c:if test="${canManageInvoices}">
                    <a href="${ctx}/payments" class="btn btn-outline-primary btn-sm">
                        <i class="bi bi-credit-card-2-front me-1"></i> Tra cứu giao dịch
                    </a>
                </c:if>
                <a href="${ctx}/home" class="btn btn-outline-secondary btn-sm">
                    <i class="bi bi-arrow-left me-1"></i> Bảng điều khiển
                </a>
            </div>
        </div>

        <!-- Thông báo kết quả thao tác -->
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

        <!-- Thẻ tổng hợp nhanh -->
        <div class="row g-4 mb-4">
            <div class="col-sm-6 col-xl-3">
                <div class="stat-card">
                    <div class="d-flex justify-content-between align-items-center">
                        <div>
                            <div class="stat-title">Tổng giá trị hóa đơn</div>
                            <div class="stat-value text-primary fs-4">${FormatUtil.formatCurrency(totalBilled)}</div>
                            <div class="stat-desc">${invoices.size()} hóa đơn trong danh sách</div>
                        </div>
                        <div class="stat-icon bg-primary-subtle text-primary"><i class="bi bi-receipt-cutoff"></i></div>
                    </div>
                </div>
            </div>
            <div class="col-sm-6 col-xl-3">
                <div class="stat-card stat-success">
                    <div class="d-flex justify-content-between align-items-center">
                        <div>
                            <div class="stat-title">Đã thực thu</div>
                            <div class="stat-value text-success fs-4">${FormatUtil.formatCurrency(totalCollected)}</div>
                            <div class="stat-desc">${paidCount} hóa đơn đã thanh toán đủ</div>
                        </div>
                        <div class="stat-icon bg-success-subtle text-success"><i class="bi bi-cash-coin"></i></div>
                    </div>
                </div>
            </div>
            <div class="col-sm-6 col-xl-3">
                <div class="stat-card stat-warning">
                    <div class="d-flex justify-content-between align-items-center">
                        <div>
                            <div class="stat-title">Chờ thanh toán</div>
                            <div class="stat-value text-warning fs-4">${unpaidCount}</div>
                            <div class="stat-desc">Chưa thu hoặc thu một phần</div>
                        </div>
                        <div class="stat-icon bg-warning-subtle text-warning"><i class="bi bi-hourglass-split"></i></div>
                    </div>
                </div>
            </div>
            <c:if test="${canManageInvoices}">
                <div class="col-sm-6 col-xl-3">
                    <div class="stat-card stat-info">
                        <div class="d-flex justify-content-between align-items-center">
                            <div>
                                <div class="stat-title">Chờ lập hóa đơn (Đạt QC)</div>
                                <div class="stat-value text-info fs-4">${eligibleBookings != null ? eligibleBookings.size() : 0}</div>
                                <div class="stat-desc">Đủ điều kiện xuất hóa đơn</div>
                            </div>
                            <div class="stat-icon bg-info-subtle text-info"><i class="bi bi-patch-check"></i></div>
                        </div>
                    </div>
                </div>
            </c:if>
        </div>

        <!-- Khu vực lập hóa đơn cho các lịch hẹn đã đạt QC (Chỉ dành cho Lễ tân / Quản lý / Admin) -->
        <c:if test="${canManageInvoices}">
            <div class="card border-0 shadow-sm mb-4">
                <div class="card-header bg-white py-3 d-flex flex-wrap justify-content-between align-items-center gap-2">
                    <span class="fw-bold text-dark">
                        <i class="bi bi-patch-check-fill text-success me-2"></i>Lịch hẹn đã đạt kiểm định QC — Sẵn sàng lập hóa đơn
                    </span>
                    <span class="badge badge-subtle-success">${eligibleBookings != null ? eligibleBookings.size() : 0} lịch hẹn</span>
                </div>
                <c:choose>
                    <c:when test="${not empty eligibleBookings}">
                        <div class="table-responsive">
                            <table class="table table-hover align-middle mb-0" data-paginate="10">
                                <thead>
                                    <tr>
                                        <th>Mã lịch hẹn</th>
                                        <th>Khách hàng</th>
                                        <th>Phương tiện</th>
                                        <th class="text-end">Dịch vụ chính</th>
                                        <th class="text-end">Phát sinh đã duyệt</th>
                                        <th class="text-end">Tạm tính</th>
                                        <th class="text-end" style="width: 260px;">Lập hóa đơn</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    <c:forEach var="eb" items="${eligibleBookings}">
                                        <tr>
                                            <td>
                                                <span class="badge badge-subtle-primary font-monospace"><c:out value="${eb.bookingCode}" /></span>
                                                <div class="small text-success mt-1"><i class="bi bi-check-circle me-1"></i>QC PASSED</div>
                                            </td>
                                            <td>
                                                <div class="fw-semibold text-dark"><c:out value="${eb.customerName}" /></div>
                                                <small class="text-muted"><c:out value="${eb.customerPhone}" /> &middot; Hạng <c:out value="${membershipLabels[eb.membershipLevel]}" default="—" /></small>
                                            </td>
                                            <td>
                                                <span class="badge badge-subtle-secondary font-monospace"><c:out value="${eb.licensePlate}" /></span>
                                                <div class="small text-muted"><c:out value="${eb.vehicleDisplay}" /></div>
                                            </td>
                                            <td class="text-end">${FormatUtil.formatCurrency(eb.mainServicesTotal)}</td>
                                            <td class="text-end">
                                                <c:choose>
                                                    <c:when test="${eb.approvedExtraTotal > 0}">
                                                        <span class="text-primary fw-semibold">${FormatUtil.formatCurrency(eb.approvedExtraTotal)}</span>
                                                    </c:when>
                                                    <c:otherwise><span class="text-muted">0 ₫</span></c:otherwise>
                                                </c:choose>
                                            </td>
                                            <td class="text-end fw-bold">${FormatUtil.formatCurrency(eb.estimatedSubtotal)}</td>
                                            <td class="text-end">
                                                <form method="post" action="${ctx}/invoices" class="d-inline-flex align-items-center gap-1">
                                                    <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}">
                                                    <input type="hidden" name="action" value="create">
                                                    <input type="hidden" name="bookingId" value="${eb.bookingId}">
                                                    <select name="vatRate" class="form-select form-select-sm" style="width: 96px;" title="Thuế suất VAT">
                                                        <option value="8" selected>VAT 8%</option>
                                                        <option value="10">VAT 10%</option>
                                                        <option value="0">VAT 0%</option>
                                                    </select>
                                                    <button type="submit" class="btn btn-primary btn-sm text-nowrap">
                                                        <i class="bi bi-file-earmark-plus me-1"></i> Lập hóa đơn
                                                    </button>
                                                </form>
                                            </td>
                                        </tr>
                                    </c:forEach>
                                </tbody>
                            </table>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <div class="card-body text-center text-muted py-3 small">
                            <i class="bi bi-check2-all me-1"></i>Hiện không có lịch hẹn đạt QC nào chờ lập hóa đơn.
                        </div>
                    </c:otherwise>
                </c:choose>
            </div>
        </c:if>

        <!-- Bảng danh sách hóa đơn thực tế -->
        <div class="card border-0 shadow-sm">
            <div class="card-header bg-white py-3 d-flex flex-wrap justify-content-between align-items-center gap-2">
                <span class="fw-bold text-dark"><i class="bi bi-cash-stack me-2 text-primary"></i>Danh sách chứng từ hóa đơn</span>
                <form method="get" action="${ctx}/invoices" class="d-flex flex-wrap gap-2">
                    <c:if test="${canManageInvoices}">
                        <input type="text" name="keyword" value="<c:out value='${keyword}' />" class="form-control form-control-sm"
                               placeholder="Mã HĐ, mã lịch, tên khách, biển số..." style="width: 240px;">
                    </c:if>
                    <select name="status" class="form-select form-select-sm" style="min-width: 195px; width: auto;">
                        <option value="ALL" ${selectedStatus == 'ALL' ? 'selected' : ''}>Tất cả trạng thái</option>
                        <option value="UNPAID" ${selectedStatus == 'UNPAID' ? 'selected' : ''}>Chưa thanh toán</option>
                        <option value="PARTIALLY_PAID" ${selectedStatus == 'PARTIALLY_PAID' ? 'selected' : ''}>Thanh toán một phần</option>
                        <option value="PAID" ${selectedStatus == 'PAID' ? 'selected' : ''}>Đã thanh toán</option>
                        <option value="CANCELLED" ${selectedStatus == 'CANCELLED' ? 'selected' : ''}>Đã hủy</option>
                    </select>
                    <button type="submit" class="btn btn-primary btn-sm">
                        <i class="bi bi-search me-1"></i> Lọc
                    </button>
                    <a href="${ctx}/invoices" class="btn btn-outline-secondary btn-sm">Đặt lại</a>
                </form>
            </div>
            <div class="table-responsive">
                <table class="table table-hover align-middle mb-0" data-paginate="10">
                    <thead>
                        <tr>
                            <th>Mã hóa đơn</th>
                            <th>Khách hàng</th>
                            <th>Phương tiện</th>
                            <th>Ngày lập</th>
                            <th class="text-end">Tổng cộng</th>
                            <th class="text-end">Đã thanh toán</th>
                            <th class="text-center">Thanh toán</th>
                            <th class="text-center">Bàn giao xe</th>
                            <th class="text-end">Thao tác</th>
                        </tr>
                    </thead>
                    <tbody>
                        <c:choose>
                            <c:when test="${empty invoices}">
                                <tr>
                                    <td colspan="9" class="text-center text-muted py-5">
                                        <i class="bi bi-inbox fs-2 d-block mb-2"></i>
                                        Chưa có hóa đơn nào phù hợp với điều kiện tra cứu.
                                    </td>
                                </tr>
                            </c:when>
                            <c:otherwise>
                                <c:forEach var="inv" items="${invoices}">
                                    <tr>
                                        <td>
                                            <a href="${ctx}/invoices?action=detail&id=${inv.invoiceId}" class="text-decoration-none">
                                                <span class="badge badge-subtle-primary font-monospace"><c:out value="${inv.invoiceCode}" /></span>
                                            </a>
                                            <div class="small text-muted mt-1"><c:out value="${inv.bookingCode}" /></div>
                                        </td>
                                        <td>
                                            <div class="fw-semibold text-dark"><c:out value="${inv.customerName}" /></div>
                                            <small class="text-muted">Hạng <c:out value="${membershipLabels[inv.membershipLevel]}" default="—" /></small>
                                        </td>
                                        <td>
                                            <span class="badge badge-subtle-secondary font-monospace"><c:out value="${inv.licensePlate}" /></span>
                                            <div class="small text-muted"><c:out value="${inv.vehicleDisplay}" /></div>
                                        </td>
                                        <td>
                                            <div class="small fw-semibold text-dark">${FormatUtil.formatDateTime(inv.createdAt)}</div>
                                        </td>
                                        <td class="text-end fw-bold text-dark">${FormatUtil.formatCurrency(inv.totalAmount)}</td>
                                        <td class="text-end">
                                            <div class="fw-semibold text-success">${FormatUtil.formatCurrency(inv.paidAmount)}</div>
                                            <c:if test="${inv.remainingBalance > 0 && inv.status != 'CANCELLED'}">
                                                <small class="text-danger">Còn: ${FormatUtil.formatCurrency(inv.remainingBalance)}</small>
                                            </c:if>
                                        </td>
                                        <td class="text-center">
                                            <c:choose>
                                                <c:when test="${inv.status == 'PAID'}">
                                                    <span class="badge badge-subtle-success"><i class="bi bi-check-circle-fill me-1"></i>Đã thanh toán</span>
                                                </c:when>
                                                <c:when test="${inv.status == 'PARTIALLY_PAID'}">
                                                    <span class="badge badge-subtle-info"><i class="bi bi-pie-chart-fill me-1"></i>Thu một phần</span>
                                                </c:when>
                                                <c:when test="${inv.status == 'CANCELLED'}">
                                                    <span class="badge badge-subtle-danger">Đã hủy</span>
                                                </c:when>
                                                <c:otherwise>
                                                    <span class="badge badge-subtle-warning"><i class="bi bi-clock me-1"></i>Chưa thu</span>
                                                </c:otherwise>
                                            </c:choose>
                                        </td>
                                        <td class="text-center">
                                            <c:choose>
                                                <c:when test="${inv.bookingStatus == 'COMPLETED'}">
                                                    <span class="badge badge-subtle-success"><i class="bi bi-car-front-fill me-1"></i>Đã bàn giao</span>
                                                </c:when>
                                                <c:when test="${inv.status == 'PAID'}">
                                                    <span class="badge badge-subtle-primary">Chờ bàn giao</span>
                                                </c:when>
                                                <c:otherwise>
                                                    <span class="badge badge-subtle-secondary">Chưa đủ ĐK</span>
                                                </c:otherwise>
                                            </c:choose>
                                        </td>
                                        <td class="text-end text-nowrap">
                                            <a href="${ctx}/invoices?action=detail&id=${inv.invoiceId}" class="btn btn-outline-primary btn-sm" title="Xem chi tiết">
                                                <i class="bi bi-eye"></i> Chi tiết
                                            </a>
                                            <a href="${ctx}/invoices?action=print&id=${inv.invoiceId}" class="btn btn-outline-secondary btn-sm" title="In hóa đơn" aria-label="In hóa đơn">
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
