<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="com.carcare.util.FormatUtil" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Đánh giá & Phản hồi dịch vụ - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main id="main-content" class="content-wrapper">
    <div class="${isCustomer ? 'customer-portal-container py-3' : 'container-fluid'}">
        <!-- Tiêu đề trang -->
        <div class="d-flex flex-wrap justify-content-between align-items-center mb-4 gap-2">
            <div>
                <h1 class="page-title fw-bold mb-1"><i class="bi bi-star-fill text-warning me-2"></i>Đánh giá &amp; Phản hồi Dịch vụ</h1>
                <p class="text-muted small mb-0">
                    <c:choose>
                        <c:when test="${isCustomerView}">Chia sẻ trải nghiệm dịch vụ sau khi hoàn tất và thanh toán để giúp xưởng phục vụ tốt hơn</c:when>
                        <c:otherwise>Tra cứu và phân tích phản hồi thực tế của khách hàng về chất lượng dịch vụ xưởng</c:otherwise>
                    </c:choose>
                </p>
            </div>
            <div class="d-flex gap-2">
                <c:if test="${isCustomerView}">
                    <a href="${ctx}/invoices" class="btn btn-outline-primary btn-sm">
                        <i class="bi bi-receipt me-1"></i> Hóa đơn của tôi
                    </a>
                </c:if>
                <a href="${ctx}/home" class="btn btn-outline-secondary btn-sm">
                    <i class="bi bi-arrow-left me-1"></i> Bảng điều khiển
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

        <!-- Dành riêng cho khách hàng: Lịch hẹn đã hoàn tất & thanh toán chờ đánh giá -->
        <c:if test="${isCustomerView}">
            <div class="card border-0 shadow-sm mb-4">
                <div class="card-header bg-white py-3 d-flex justify-content-between align-items-center">
                    <span class="fw-bold text-dark"><i class="bi bi-pencil-square text-primary me-2"></i>Lịch hẹn đã hoàn tất — Chờ quý khách đánh giá</span>
                    <span class="badge badge-subtle-warning">${eligibleBookings != null ? eligibleBookings.size() : 0} lịch hẹn</span>
                </div>
                <c:choose>
                    <c:when test="${not empty eligibleBookings}">
                        <div class="table-responsive">
                            <table class="table table-hover align-middle mb-0" data-paginate="10">
                                <thead>
                                    <tr>
                                        <th>Mã lịch hẹn</th>
                                        <th>Phương tiện</th>
                                        <th>Dịch vụ đã thực hiện</th>
                                        <th class="text-end">Tổng thanh toán</th>
                                        <th class="text-end">Thao tác</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    <c:forEach var="eb" items="${eligibleBookings}">
                                        <tr>
                                            <td>
                                                <span class="badge badge-subtle-primary font-monospace"><c:out value="${eb.bookingCode}" /></span>
                                                <div class="small text-muted">${FormatUtil.formatDateTime(eb.bookingTime)}</div>
                                            </td>
                                            <td>
                                                <span class="badge badge-subtle-secondary font-monospace"><c:out value="${eb.licensePlate}" /></span>
                                                <div class="small text-muted"><c:out value="${eb.vehicleInfo}" /></div>
                                            </td>
                                            <td class="small"><c:out value="${eb.serviceSummary}" /></td>
                                            <td class="text-end fw-bold text-success">${FormatUtil.formatCurrency(eb.totalAmount)}</td>
                                            <td class="text-end">
                                                <a href="${ctx}/reviews?action=create&bookingId=${eb.bookingId}" class="btn btn-warning btn-sm fw-semibold">
                                                    <i class="bi bi-star-fill me-1"></i> Đánh giá ngay
                                                </a>
                                            </td>
                                        </tr>
                                    </c:forEach>
                                </tbody>
                            </table>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <div class="card-body text-muted small py-3">
                            <i class="bi bi-info-circle me-1"></i>Hiện không có lịch hẹn nào chờ đánh giá. Quý khách chỉ có thể đánh giá sau khi xe đã bàn giao (COMPLETED) và hóa đơn đã thanh toán đủ (PAID).
                        </div>
                    </c:otherwise>
                </c:choose>
            </div>
        </c:if>

        <!-- Tổng quan điểm đánh giá & Bộ lọc -->
        <div class="row g-4 mb-4">
            <div class="col-lg-4">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-body p-4 text-center d-flex flex-column justify-content-center">
                        <div class="text-muted small text-uppercase fw-semibold mb-1">Điểm hài lòng trung bình</div>
                        <div class="display-4 fw-bold text-primary mb-1">
                            ${summary.averageRating}<span class="fs-4 text-muted">/5.0</span>
                        </div>
                        <div class="text-warning fs-5 mb-2">
                            <c:forEach begin="1" end="5" var="st">
                                <i class="bi ${summary.averageRating >= st ? 'bi-star-fill' : (summary.averageRating >= (st - 0.5) ? 'bi-star-half' : 'bi-star')}"></i>
                            </c:forEach>
                        </div>
                        <p class="text-muted small mb-0">Dựa trên <strong>${summary.totalReviews}</strong> lượt đánh giá thực tế</p>
                    </div>
                </div>
            </div>
            <div class="col-lg-8">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-body p-4">
                        <div class="fw-bold text-dark mb-3"><i class="bi bi-bar-chart-steps text-primary me-2"></i>Phân bổ số sao đánh giá</div>
                        <c:forEach var="entry" items="${summary.starCounts}">
                            <c:set var="pct" value="${summary.totalReviews > 0 ? (entry.value * 100 / summary.totalReviews) : 0}" />
                            <div class="d-flex align-items-center gap-3 mb-2">
                                <div class="text-nowrap small fw-semibold" style="width: 64px;">
                                    ${entry.key} <i class="bi bi-star-fill text-warning"></i>
                                </div>
                                <div class="progress flex-grow-1" style="height: 10px;">
                                    <div class="progress-bar bg-warning" role="progressbar" style="width: ${pct}%;"></div>
                                </div>
                                <div class="text-muted small text-end" style="width: 48px;">${entry.value}</div>
                            </div>
                        </c:forEach>

                        <hr class="my-3">
                        <form method="get" action="${ctx}/reviews" class="row g-2 align-items-center">
                            <div class="col-md-5">
                                <input type="text" name="keyword" value="<c:out value='${keyword}' />" class="form-control form-control-sm"
                                       placeholder="Tìm theo tên khách, mã lịch, biển số, nhận xét...">
                            </div>
                            <div class="col-md-4">
                                <select name="rating" class="form-select form-select-sm">
                                    <option value="ALL" ${selectedRating == 'ALL' ? 'selected' : ''}>Tất cả mức sao</option>
                                    <option value="5" ${selectedRating == '5' ? 'selected' : ''}>5 sao</option>
                                    <option value="4" ${selectedRating == '4' ? 'selected' : ''}>4 sao</option>
                                    <option value="3" ${selectedRating == '3' ? 'selected' : ''}>3 sao</option>
                                    <option value="2" ${selectedRating == '2' ? 'selected' : ''}>2 sao</option>
                                    <option value="1" ${selectedRating == '1' ? 'selected' : ''}>1 sao</option>
                                </select>
                            </div>
                            <div class="col-md-3 d-flex gap-2">
                                <button type="submit" class="btn btn-primary btn-sm flex-grow-1">
                                    <i class="bi bi-search me-1"></i> Lọc
                                </button>
                                <a href="${ctx}/reviews" class="btn btn-outline-secondary btn-sm">Xóa</a>
                            </div>
                        </form>
                    </div>
                </div>
            </div>
        </div>

        <!-- Lưới thẻ nhận xét & đánh giá thực tế -->
        <c:choose>
            <c:when test="${empty reviews}">
                <div class="card border-0 shadow-sm">
                    <div class="card-body text-center text-muted py-5">
                        <i class="bi bi-chat-square-text fs-1 d-block mb-2"></i>
                        Chưa có đánh giá nào phù hợp với điều kiện lọc.
                    </div>
                </div>
            </c:when>
            <c:otherwise>
                <div class="row g-3" data-paginate-grid="9">
                    <c:forEach var="rev" items="${reviews}">
                        <div class="col-md-6 col-xl-4">
                            <div class="card border-0 shadow-sm h-100">
                                <div class="card-body p-4 d-flex flex-column">
                                    <div class="d-flex justify-content-between align-items-start mb-2">
                                        <div class="d-flex align-items-center gap-2">
                                            <div class="user-avatar-circle" style="width: 34px; height: 34px; font-size: 0.85rem;">
                                                <c:out value="${rev.customerName.length() > 0 ? rev.customerName.substring(0, 1).toUpperCase() : 'K'}" />
                                            </div>
                                            <div>
                                                <div class="fw-bold text-dark"><c:out value="${rev.customerName}" /></div>
                                                <div class="small text-muted font-monospace">
                                                    <c:out value="${rev.bookingCode}" /> &middot; <c:out value="${rev.licensePlate}" />
                                                </div>
                                            </div>
                                        </div>
                                        <div class="text-warning small text-nowrap">
                                            <c:forEach begin="1" end="5" var="st">
                                                <i class="bi ${rev.rating >= st ? 'bi-star-fill' : 'bi-star'}"></i>
                                            </c:forEach>
                                        </div>
                                    </div>
                                    <div class="mb-2">
                                        <span class="badge badge-subtle-primary"><c:out value="${rev.serviceSummary}" /></span>
                                    </div>
                                    <p class="text-secondary small flex-grow-1 mb-3">
                                        <c:choose>
                                            <c:when test="${not empty rev.comment}">"<c:out value="${rev.comment}" />"</c:when>
                                            <c:otherwise><em class="text-muted">(Khách hàng không để lại nhận xét chi tiết)</em></c:otherwise>
                                        </c:choose>
                                    </p>
                                    <small class="text-muted d-block pt-2 border-top">
                                        <i class="bi bi-calendar3 me-1"></i>Đánh giá lúc: ${FormatUtil.formatDateTime(rev.createdAt)}
                                    </small>
                                </div>
                            </div>
                        </div>
                    </c:forEach>
                </div>
            </c:otherwise>
        </c:choose>
    </div>
</main>

<%@ include file="../layout/footer.jspf" %>
