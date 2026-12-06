<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<c:set var="pageTitle" value="Tiếp nhận và công việc - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>
<main id="main-content" class="content-wrapper"><div class="container-fluid py-3">
<c:if test="${not empty workflowError}"><div class="alert alert-danger" role="alert"><c:out value="${workflowError}"/></div></c:if>
<c:if test="${not empty sessionScope.flashMessage}">
<div class="alert alert-success" role="status">
    <c:out value="${sessionScope.flashMessage}"/>
</div>
<c:remove var="flashMessage" scope="session"/><c:remove var="flashType" scope="session"/></c:if>
<h1 class="page-title fw-bold">Tiếp nhận xe</h1>
<p class="text-muted">Tra cứu lịch đã xác nhận, kiểm tra ngoại quan và tạo thẻ công việc.</p>
<form class="d-flex gap-2 mb-4" method="get" action="${ctx}/checkin">
    <input class="form-control" name="q" maxlength="50" value="<c:out value='${param.q}'/>" placeholder="Mã lịch hẹn hoặc biển số" aria-label="Tra cứu lịch"><button class="btn btn-primary text-nowrap">Tra cứu</button><a class="btn btn-outline-secondary text-nowrap" href="${ctx}/jobs">Công việc</a>
</form>
<div class="row g-4">
    <div class="col-xl-6">
        <div class="card shadow-sm">
            <div class="card-header fw-bold">Lịch hẹn</div>
            <div class="table-responsive">
                <table class="table align-middle mb-0" data-paginate="10">
                    <thead>
                        <tr>
                            <th>Lịch / Xe</th>
                            <th>Khách hàng</th>
                            <th>Tiếp nhận</th>
                        </tr>
                    </thead>
                    <tbody>
<c:forEach var="b" items="${bookings}">
<tr>
    <td>
        <strong><c:out value="${b.booking_code}"/></strong><br><c:out value="${b.license_plate}"/><br><small><c:out value="${b.booking_time_display}"/></small>
    </td>
    <td>
        <c:out value="${b.full_name}"/><br><span class="badge bg-secondary"><c:out value="${stateLabels[b.status]}"/></span>
    </td>
    <td>
        <c:choose><c:when test="${not empty b.job_id}"><a href="${ctx}/jobs?jobId=${b.job_id}" class="btn btn-outline-primary btn-sm">Xem thẻ</a></c:when><c:otherwise><a href="${ctx}/checkin?bookingId=${b.booking_id}" class="btn btn-primary btn-sm">Chọn lịch</a></c:otherwise></c:choose>
    </td>
</tr>
</c:forEach>
<c:if test="${empty bookings}"><tr><td colspan="3" class="text-muted text-center py-4">Không tìm thấy lịch phù hợp.</td></tr></c:if>
</tbody></table></div></div></div>
<div class="col-xl-6"><div class="card shadow-sm"><div class="card-header fw-bold">Biên bản tiếp nhận</div><div class="card-body">
<c:choose><c:when test="${not empty param.bookingId}">
<form method="post" action="${ctx}/checkin" enctype="multipart/form-data" class="vstack gap-3">
<input type="hidden" name="action" value="receive"><input type="hidden" name="csrfToken" value="${csrfToken}"><input type="hidden" name="bookingId" value="<c:out value='${param.bookingId}'/>">
<p class="mb-0">Lịch được chọn: <strong>#<c:out value="${param.bookingId}"/></strong></p>
<label class="form-label">Nhân sự kiểm tra<select name="inspectorId" class="form-select" required>
<option value="">Chọn nhân sự</option>
<c:forEach items="${staffList}" var="st">
<option value="${st.staff_id}">
    <c:out value="${st.full_name}"/>
</option>
</c:forEach></select></label>
<div class="row">
    <label class="col-md-6 form-label">ODO (km)<input name="odometer" type="number" min="0" max="9999999" class="form-control" required></label><label class="col-md-6 form-label">Nhiên liệu<select name="fuel" class="form-select" required>
    <option value="EMPTY">Cạn</option>
    <option value="QUARTER">1/4 bình</option>
    <option value="HALF">1/2 bình</option>
    <option value="THREE_QUARTERS">3/4 bình</option>
    <option value="FULL">Đầy bình</option>
    </select></label>
</div>
<label class="form-label">Ngoại quan / Hư hại<textarea name="exterior" maxlength="5000" rows="3" class="form-control" required></textarea></label>
<label class="form-label">Tài sản trên xe<textarea name="belongings" maxlength="2000" class="form-control" rows="2"></textarea></label>
<label class="form-label">Ảnh hiện trạng (BEFORE)<input type="file" name="photos" multiple accept="image/jpeg,image/png" class="form-control"><small class="text-muted">JPEG/PNG, tối đa 5 MB/ảnh, 10 ảnh và tổng yêu cầu 22 MB.</small></label>
<div class="row g-2">
    <input type="hidden" name="photoStage" value="BEFORE">
    <div class="col-12">
        <label class="form-label" for="checkinPhotoCaption">Chú thích ảnh tiếp nhận</label><input id="checkinPhotoCaption" name="photoCaption" maxlength="200" class="form-control" placeholder="VD: Trầy nhẹ cản trước bên phải (tùy chọn)">
    </div>
</div>
<button class="btn btn-primary">Xác nhận tiếp nhận và tạo thẻ</button></form>
</c:when><c:otherwise><p class="text-muted mb-0">Chọn một lịch đã xác nhận ở danh sách để ghi biên bản.</p></c:otherwise></c:choose>
</div></div></div></div><script src="${ctx}/assets/js/work-orders.js" defer></script>
</div></main>
<%@ include file="../layout/footer.jspf" %>