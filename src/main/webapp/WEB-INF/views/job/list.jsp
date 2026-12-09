<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<c:set var="pageTitle" value="${routePath == '/quality-checks' ? 'Kiểm định chất lượng - CarCareBooking' : 'Tiếp nhận và công việc - CarCareBooking'}" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>
<main id="main-content" class="content-wrapper"><div class="container-fluid py-3">
<c:if test="${not empty workflowError}"><div class="alert alert-danger" role="alert"><c:out value="${workflowError}"/></div></c:if>
<c:if test="${not empty sessionScope.flashMessage}">
<div class="alert alert-success" role="status" data-flash>
    <c:out value="${sessionScope.flashMessage}"/>
</div>
<c:remove var="flashMessage" scope="session"/><c:remove var="flashType" scope="session"/></c:if>
<div class="d-flex flex-wrap justify-content-between gap-2 mb-3 page-head">
    <div>
        <h1 class="page-title fw-bold">
            <c:out value="${pageHeading}" default="Thẻ công việc"/>
        </h1>
        <p class="text-muted">
            <c:out value="${pageSubheading}" default="Theo dõi tiếp nhận, thi công và kiểm định chất lượng."/>
        </p>
    </div>
    <c:if test="${isFrontDesk}"><a href="${ctx}/checkin" class="btn btn-primary align-self-start">Tiếp nhận xe</a></c:if>
</div>
<div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
<nav class="nav nav-pills small">
    <a class="nav-link ${routePath == '/jobs' ? 'active' : ''}" href="${ctx}/jobs">Thẻ công việc</a><a class="nav-link ${routePath == '/inspections' ? 'active' : ''}" href="${ctx}/inspections">Kiểm tra &amp; Ảnh</a><a class="nav-link ${routePath == '/additional-services' ? 'active' : ''}" href="${ctx}/additional-services">Dịch vụ phát sinh</a><a class="nav-link ${routePath == '/quality-checks' ? 'active' : ''}" href="${ctx}/quality-checks">Kiểm định QC</a>
</nav>
<form method="get" action="${ctx}${not empty routePath ? routePath : '/jobs'}" class="d-flex gap-2 align-items-center">
    <input name="q" class="form-control form-control-sm" maxlength="80" aria-label="Tìm phiếu" placeholder="JOB-…, mã lịch, biển số, khách hàng" value="<c:out value='${listQuery}'/>">
    <select name="status" class="form-select form-select-sm" style="width:auto;" aria-label="Lọc trạng thái">
    <option value="ALL" ${statusFilter == 'ALL' ? 'selected' : ''}>Tất cả trạng thái</option>
    <c:if test="${routePath != '/quality-checks'}">
    <option value="CREATED" ${statusFilter == 'CREATED' ? 'selected' : ''}>Chờ bắt đầu</option>
    <option value="INSPECTING" ${statusFilter == 'INSPECTING' ? 'selected' : ''}>Đang kiểm tra</option>
    <option value="IN_SERVICE" ${statusFilter == 'IN_SERVICE' ? 'selected' : ''}>Đang thi công</option>
    </c:if>
    <option value="QC_PENDING" ${statusFilter == 'QC_PENDING' ? 'selected' : ''}>Chờ kiểm định</option>
    <option value="QC_PASSED" ${statusFilter == 'QC_PASSED' ? 'selected' : ''}>Đã đạt QC</option>
    <option value="DONE" ${statusFilter == 'DONE' ? 'selected' : ''}>Đã hoàn tất</option>
    <option value="PASSED" ${statusFilter == 'PASSED' ? 'selected' : ''}>Kết quả QC: Đạt</option>
    <option value="REWORK_REQUIRED" ${statusFilter == 'REWORK_REQUIRED' ? 'selected' : ''}>Kết quả QC: Cần làm lại</option>
    <option value="FAILED" ${statusFilter == 'FAILED' ? 'selected' : ''}>Kết quả QC: Không đạt</option>
    </select><button class="btn btn-outline-primary btn-sm text-nowrap">Lọc</button>
</form>
</div>
<div class="card shadow-sm">
    <div class="table-responsive">
        <table id="jobsTable" class="table table-hover align-middle mb-0">
            <thead>
                <tr>
                    <th>Thẻ / Lịch hẹn</th>
                    <th>Xe / Khách hàng</th>
                    <th>Khoang / Kỹ thuật viên</th>
                    <th>Thông tin nghiệp vụ</th>
                    <th>Trạng thái</th>
                    <th>
                    </th>
                </tr>
            </thead>
            <tbody>
<c:forEach items="${jobs}" var="j">
<tr>
    <td>
        <strong>JOB-<c:out value="${j.job_id}"/></strong><br><small><c:out value="${j.booking_code}"/></small>
    </td>
    <td>
        <strong><c:out value="${j.license_plate}"/></strong><br><c:out value="${j.full_name}"/>
    </td>
    <td>
        <c:out value="${j.bay_name}" default="Chờ điều phối"/><br><small><c:out value="${j.technician_name}"/><c:if test="${j.stage_count > 1}"> (${j.stage_count} công đoạn)</c:if></small>
    </td>
    <td>
        <c:choose><c:when test="${routePath == '/inspections'}"><span class="badge bg-info text-dark">BEFORE: ${j.before_photo_count}</span> <span class="badge bg-success">AFTER: ${j.after_photo_count}</span></c:when><c:when test="${routePath == '/additional-services'}"><span class="badge bg-warning text-dark">Chờ duyệt: ${j.pending_additional_count}</span> <small class="text-muted">/ Tổng: ${j.total_additional_count}</small></c:when><c:when test="${routePath == '/quality-checks'}"><c:choose><c:when test="${not empty j.latest_qc_status}"><span class="badge ${j.latest_qc_status == 'PASSED' ? 'bg-success' : 'bg-warning text-dark'}"><c:out value="${stateLabels[j.latest_qc_status]}" default="${j.latest_qc_status}"/></span></c:when><c:otherwise><span class="text-muted small">Chưa kiểm định</span></c:otherwise></c:choose></c:when><c:otherwise><small class="text-muted">${j.inspection_count} biên bản · ${j.before_photo_count + j.after_photo_count} ảnh</small></c:otherwise></c:choose>
    </td>
    <td>
        <span class="badge bg-primary"><c:out value="${stateLabels[j.status]}"/></span>
    </td>
    <td>
        <c:url var="detailUrl" value="${routePath}"><c:param name="jobId" value="${j.job_id}"/><c:param name="status" value="${statusFilter}"/><c:param name="q" value="${listQuery}"/><c:param name="page" value="${listPage}"/></c:url>
        <a href="<c:out value='${detailUrl}'/><c:if test="${routePath == '/inspections'}">#inspectionsSection</c:if><c:if test="${routePath == '/additional-services'}">#additionalSection</c:if><c:if test="${routePath == '/quality-checks'}">#qcSection</c:if>" class="btn btn-outline-primary btn-sm">Chi tiết</a>
    </td>
</tr>
</c:forEach>
<c:if test="${empty jobs}"><tr><td colspan="6" class="text-center py-5 text-muted">Chưa có công việc phù hợp.</td></tr></c:if>
</tbody></table></div></div>
<div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mt-3">
    <span class="small text-muted" id="jobPageSummary">${totalJobs} phiếu · Trang ${listPage}/${pageCount}</span>
    <nav aria-label="Phân trang công việc"><ul class="pagination pagination-sm mb-0">
    <c:if test="${listPage > 1}"><c:url var="previousUrl" value="${routePath}"><c:param name="status" value="${statusFilter}"/><c:param name="q" value="${listQuery}"/><c:param name="page" value="${listPage - 1}"/></c:url><li class="page-item"><a class="page-link" rel="prev" href="<c:out value='${previousUrl}'/>">Trang trước</a></li></c:if>
    <c:if test="${listPage < pageCount}"><c:url var="nextUrl" value="${routePath}"><c:param name="status" value="${statusFilter}"/><c:param name="q" value="${listQuery}"/><c:param name="page" value="${listPage + 1}"/></c:url><li class="page-item"><a class="page-link" rel="next" href="<c:out value='${nextUrl}'/>">Trang sau</a></li></c:if>
    </ul></nav>
</div>
<script src="${ctx}/js/work-orders.js" defer></script>
</div></main>
<%@ include file="../layout/footer.jspf" %>
