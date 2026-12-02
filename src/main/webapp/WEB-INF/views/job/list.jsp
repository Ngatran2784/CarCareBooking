<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<c:set var="pageTitle" value="Tiếp nhận và công việc - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>
<main class="content-wrapper"><div class="container-fluid py-3">
<c:if test="${not empty workflowError}"><div class="alert alert-danger" role="alert"><c:out value="${workflowError}"/></div></c:if>
<c:if test="${not empty sessionScope.flashMessage}"><div class="alert alert-success" role="status"><c:out value="${sessionScope.flashMessage}"/></div><c:remove var="flashMessage" scope="session"/><c:remove var="flashType" scope="session"/></c:if><div class="d-flex flex-wrap justify-content-between gap-2 mb-4"><div><h3 class="fw-bold">Thẻ công việc</h3><p class="text-muted">Theo dõi tiếp nhận, thi công và kiểm định chất lượng.</p></div><c:if test="${isFrontDesk}"><a href="${ctx}/checkin" class="btn btn-primary align-self-start">Tiếp nhận xe</a></c:if></div>
<div class="card shadow-sm"><div class="table-responsive"><table class="table table-hover align-middle mb-0"><thead><tr><th>Thẻ / Lịch hẹn</th><th>Xe / Khách hàng</th><th>Khoang / Kỹ thuật viên</th><th>Trạng thái</th><th></th></tr></thead><tbody>
<c:forEach items="${jobs}" var="j"><tr><td><strong>JOB-<c:out value="${j.job_id}"/></strong><br><small><c:out value="${j.booking_code}"/></small></td><td><strong><c:out value="${j.license_plate}"/></strong><br><c:out value="${j.full_name}"/></td><td><c:out value="${j.bay_name}" default="Chờ điều phối"/><br><small><c:out value="${j.technician_name}"/></small></td><td><span class="badge bg-primary"><c:out value="${stateLabels[j.status]}"/></span></td><td><a href="${ctx}/jobs?jobId=${j.job_id}" class="btn btn-outline-primary btn-sm">Chi tiết</a></td></tr></c:forEach>
<c:if test="${empty jobs}"><tr><td colspan="5" class="text-center py-5 text-muted">Chưa có công việc phù hợp với phân công của bạn.</td></tr></c:if>
</tbody></table></div></div><script src="${ctx}/assets/js/work-orders.js" defer></script>
</div></main>
<%@ include file="../layout/footer.jspf" %>