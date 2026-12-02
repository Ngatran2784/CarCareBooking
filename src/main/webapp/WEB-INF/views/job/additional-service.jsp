<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<c:set var="pageTitle" value="Tiếp nhận và công việc - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>
<main class="content-wrapper"><div class="container-fluid py-3">
<c:if test="${not empty workflowError}"><div class="alert alert-danger" role="alert"><c:out value="${workflowError}"/></div></c:if>
<c:if test="${not empty sessionScope.flashMessage}"><div class="alert alert-success" role="status"><c:out value="${sessionScope.flashMessage}"/></div><c:remove var="flashMessage" scope="session"/><c:remove var="flashType" scope="session"/></c:if><h3 class="fw-bold">Duyệt dịch vụ phát sinh</h3><p class="text-muted">Xem lý do và chi phí trước khi quyết định. Giá được chốt theo chi phí bạn đồng ý.</p>
<div class="row g-3"><c:forEach var="r" items="${requests}"><div class="col-lg-6"><div class="card h-100 shadow-sm"><div class="card-body"><span class="badge bg-secondary mb-2"><c:out value="${stateLabels[r.customer_approved]}"/></span><h5><c:out value="${r.service_name}"/></h5><p><c:out value="${r.booking_code}"/> · <c:out value="${r.license_plate}"/></p><p class="text-muted"><c:out value="${r.reason}"/></p><p class="fs-5 fw-bold"><fmt:formatNumber value="${r.estimated_cost}" pattern="#,##0.##"/> đ</p><c:if test="${r.customer_approved == 'PENDING'}"><form method="post" action="${ctx}/additional-services" class="d-flex gap-2"><input type="hidden" name="csrfToken" value="${csrfToken}"><input type="hidden" name="requestId" value="${r.request_id}"><button name="action" value="approve" class="btn btn-success">Đồng ý chi phí</button><button name="action" value="reject" class="btn btn-outline-danger">Từ chối</button></form></c:if></div></div></div></c:forEach><c:if test="${empty requests}"><div class="col-12"><div class="alert alert-info">Chưa có dịch vụ phát sinh cần phản hồi.</div></div></c:if></div><script src="${ctx}/assets/js/work-orders.js" defer></script>
</div></main>
<%@ include file="../layout/footer.jspf" %>