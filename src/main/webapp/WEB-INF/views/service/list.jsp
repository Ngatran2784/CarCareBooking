<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<c:set var="pageTitle" value="Bảng giá dịch vụ - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main class="content-wrapper"><c:if test="${not empty sessionScope.flashMessage}"><div class="alert alert-info"><c:out value="${sessionScope.flashMessage}"/></div><c:remove var="flashMessage" scope="session"/><c:remove var="flashType" scope="session"/></c:if><form method="get" class="p-3 d-flex gap-2"><input name="q" class="form-control" placeholder="Tên dịch vụ"><select name="status" class="form-select"><option value="">Tất cả</option><option>ACTIVE</option><option>INACTIVE</option></select><button class="btn btn-primary">Lọc</button></form><c:if test="${canManage}"><details class="p-3"><summary>Thêm dịch vụ</summary><form method="post" action="${pageContext.request.contextPath}/services" class="border rounded p-3 mb-3"><input type="hidden" name="csrfToken" value="${csrf}"><input type="hidden" name="id" value="0"><label class="form-label">Tên dịch vụ<input class="form-control" name="name" type="text" value="<c:out value=""/>" required maxlength="100"></label><label class="form-label">Mô tả<input class="form-control" name="description" type="text" value="<c:out value=""/>" ></label><label class="form-label">Giá<input class="form-control" name="price" type="number" value="<c:out value=""/>" required min="0" step="0.01"></label><label class="form-label">Phút<input class="form-control" name="duration" type="number" value="<c:out value="60"/>" required min="1" max="1440"></label><select class="form-select" name="status"><option>ACTIVE</option><option>INACTIVE</option></select><button class="btn btn-primary">Lưu</button></form></details></c:if>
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
                            <div class="service-card shadow-xs"><c:if test="${canManage}"><details><summary>Sửa dịch vụ</summary><form method="post" action="${pageContext.request.contextPath}/services" class="border rounded p-3 mb-3"><input type="hidden" name="csrfToken" value="${csrf}"><input type="hidden" name="id" value="${s.serviceId}"><label class="form-label">Tên dịch vụ<input class="form-control" name="name" type="text" value="<c:out value="${s.serviceName}"/>" required maxlength="100"></label><label class="form-label">Mô tả<input class="form-control" name="description" type="text" value="<c:out value="${s.description}"/>" ></label><label class="form-label">Giá<input class="form-control" name="price" type="number" value="<c:out value="${s.basePrice}"/>" required min="0" step="0.01"></label><label class="form-label">Phút<input class="form-control" name="duration" type="number" value="<c:out value="${s.estimatedDurationMinutes}"/>" required min="1" max="1440"></label><select name="status" class="form-select"><option>${s.status}</option><option>ACTIVE</option><option>INACTIVE</option></select><button class="btn btn-primary">Lưu</button></form></details></c:if>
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
<c:if test="${canManage}"><div class="card p-3"><h4>Lịch sử giá</h4><c:forEach items="${history}" var="h"><p><c:out value="${h.service_name}"/>: ${h.old_price} → ${h.new_price} (${h.effective_date})</p></c:forEach></div></c:if></main>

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
