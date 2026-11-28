<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<c:set var="pageTitle" value="Bảng giá dịch vụ - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main class="content-wrapper">
    <div class="container-fluid ${isCustomer ? 'px-md-4 py-3' : ''}">
        <!-- Tiêu đề trang -->
        <div class="d-flex flex-wrap justify-content-between align-items-center mb-4 gap-2">
            <div>
                <h3 class="fw-bold mb-1"><i class="bi bi-card-checklist text-primary me-2"></i>Bảng giá dịch vụ chăm sóc xe</h3>
                <p class="text-muted small mb-0">Danh mục các gói dịch vụ chăm sóc, bảo dưỡng định kỳ và bảng giá niêm yết chuẩn xưởng</p>
            </div>
            <div class="d-flex gap-2">
                <a href="${pageContext.request.contextPath}/bookings" class="btn btn-primary btn-sm px-3 shadow-sm">
                    <i class="bi bi-calendar2-plus me-1"></i> Đặt lịch hẹn ngay
                </a>
                <a href="${pageContext.request.contextPath}/home" class="btn btn-outline-secondary btn-sm">
                    <i class="bi bi-arrow-left me-1"></i> Bảng điều khiển
                </a>
            </div>
        </div>

        <!-- Khung tìm kiếm dịch vụ -->
        <div class="card border-0 shadow-sm mb-4">
            <div class="card-body p-3">
                <div class="row g-2 align-items-center">
                    <div class="col-md-8 col-lg-6">
                        <div class="input-group">
                            <span class="input-group-text"><i class="bi bi-search text-muted"></i></span>
                            <input type="text" id="serviceSearchInput" class="form-control"
                                   placeholder="Tìm kiếm dịch vụ: Rửa xe, Ceramic, Khoang máy, Thay dầu..." />
                        </div>
                    </div>
                    <div class="col-md-4 col-lg-6 text-md-end text-muted small">
                        Hiển thị <strong class="text-primary">${serviceList != null ? serviceList.size() : 0}</strong> gói dịch vụ niêm yết
                    </div>
                </div>
            </div>
        </div>

        <!-- Danh sách thẻ dịch vụ (Service Cards Grid) -->
        <div class="row g-4" id="serviceCardsContainer">
            <c:choose>
                <c:when test="${not empty serviceList}">
                    <c:forEach var="s" items="${serviceList}">
                        <div class="col-md-6 col-xl-4 service-item">
                            <div class="service-card shadow-xs">
                                <div>
                                    <div class="d-flex justify-content-between align-items-start mb-2">
                                        <h5 class="fw-bold text-dark mb-0 service-name"><c:out value="${s.serviceName}" /></h5>
                                        <c:choose>
                                            <c:when test="${s.status == 'ACTIVE'}">
                                                <span class="badge badge-subtle-success">Sẵn sàng</span>
                                            </c:when>
                                            <c:otherwise>
                                                <span class="badge badge-subtle-secondary">Tạm ngưng</span>
                                            </c:otherwise>
                                        </c:choose>
                                    </div>
                                    <p class="text-muted small mb-3 service-desc" style="min-height: 48px;">
                                        <c:out value="${not empty s.description ? s.description : 'Dịch vụ chăm sóc và bảo dưỡng xe chuyên nghiệp theo tiêu chuẩn kỹ thuật cao.'}" />
                                    </p>
                                </div>

                                <div class="pt-3 border-top">
                                    <div class="d-flex justify-content-between align-items-baseline mb-3">
                                        <div>
                                            <div class="text-muted" style="font-size: 0.75rem;">Đơn giá tiêu chuẩn</div>
                                            <div class="service-card-price">
                                                <fmt:formatNumber value="${s.basePrice}" type="currency" currencySymbol="VNĐ" maxFractionDigits="0" />
                                            </div>
                                        </div>
                                        <div class="text-end">
                                            <div class="text-muted" style="font-size: 0.75rem;">Thời gian dự kiến</div>
                                            <span class="badge badge-subtle-info">
                                                <i class="bi bi-clock me-1"></i><c:out value="${s.estimatedDurationMinutes}" /> phút
                                            </span>
                                        </div>
                                    </div>
                                    <div class="d-grid">
                                        <a href="${pageContext.request.contextPath}/bookings" class="btn btn-outline-primary btn-sm fw-semibold">
                                            <i class="bi bi-calendar-check me-1"></i> Chọn dịch vụ này
                                        </a>
                                    </div>
                                </div>
                            </div>
                        </div>
                    </c:forEach>
                </c:when>
                <c:otherwise>
                    <div class="col-12">
                        <div class="empty-state py-5 bg-white rounded border">
                            <div class="empty-state-icon"><i class="bi bi-cone-striped"></i></div>
                            <div class="empty-state-title">Chưa có dữ liệu dịch vụ</div>
                            <div class="empty-state-text">Hệ thống đang đồng bộ danh mục dịch vụ từ cơ sở dữ liệu.</div>
                        </div>
                    </div>
                </c:otherwise>
            </c:choose>
        </div>
    </div>
</main>

<script>
document.getElementById('serviceSearchInput')?.addEventListener('keyup', function() {
    var filter = this.value.toLowerCase();
    var items = document.querySelectorAll('.service-item');
    items.forEach(function(item) {
        var name = item.querySelector('.service-name')?.textContent.toLowerCase() || '';
        var desc = item.querySelector('.service-desc')?.textContent.toLowerCase() || '';
        item.style.display = (name.indexOf(filter) > -1 || desc.indexOf(filter) > -1) ? '' : 'none';
    });
});
</script>

<%@ include file="../layout/footer.jspf" %>
