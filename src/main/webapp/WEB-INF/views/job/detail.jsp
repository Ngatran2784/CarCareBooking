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
<div class="d-flex flex-wrap justify-content-between gap-3 mb-4 page-head">
    <div>
        <h1 class="page-title fw-bold">JOB-<c:out value="${job.job_id}"/> · <c:out value="${job.license_plate}"/>
        </h1>
        <p class="text-muted mb-1">
            <c:out value="${job.booking_code}"/> · <c:out value="${job.full_name}"/>
        </p>
        <span class="badge bg-primary"><c:out value="${stateLabels[job.status]}"/></span>
    </div>
    <c:url var="backToList" value="${routePath}"><c:param name="status" value="${statusFilter}"/><c:param name="q" value="${listQuery}"/><c:param name="page" value="${listPage}"/></c:url>
    <a href="<c:out value='${backToList}'/>" class="btn btn-outline-secondary align-self-start">${routePath == '/quality-checks' ? 'Danh sách QC' : 'Danh sách công việc'}</a>
</div>
<div class="row g-4"><div class="col-xl-8">
<div class="card shadow-sm mb-4">
    <div class="card-header d-flex justify-content-between align-items-center">
        <strong>Tiến độ từng hạng mục</strong><c:if test="${canWork && (job.status == 'CREATED' || job.status == 'INSPECTING' || (job.status == 'IN_SERVICE' && hasStartableStage))}">
        <form method="post" action="${ctx}/jobs">
            <input type="hidden" name="csrfToken" value="${csrfToken}"><input type="hidden" name="jobId" value="${job.job_id}"><button name="action" value="start" class="btn btn-primary btn-sm"><c:out value="${job.status == 'IN_SERVICE' ? 'Bắt đầu công đoạn' : 'Bắt đầu công việc'}"/></button>
        </form>
        </c:if>
    </div>
    <div class="card-body">
<c:forEach var="item" items="${items}">
<div class="border rounded p-3 mb-3">
    <div class="d-flex justify-content-between gap-2">
        <strong><c:out value="${item.service_name}"/></strong><span class="badge bg-secondary align-self-start"><c:out value="${stateLabels[item.status]}"/></span>
    </div>
    <p class="small text-muted mt-1">Giá chốt: <fmt:formatNumber value="${item.final_price}" pattern="#,##0.##"/> ₫ <c:if test="${not empty item.additional_request_id}"> · Phát sinh đã duyệt</c:if>
    </p>
    <c:if test="${not empty item.result}">
    <p class="mb-2">
        <c:out value="${item.result}"/>
    </p>
    </c:if><c:if test="${item.can_complete && job.status == 'IN_SERVICE' && item.status != 'COMPLETED'}">
    <form method="post" action="${ctx}/jobs" class="d-flex flex-wrap gap-2">
        <input type="hidden" name="csrfToken" value="${csrfToken}"><input type="hidden" name="jobId" value="${job.job_id}"><input type="hidden" name="itemId" value="${item.job_service_id}"><input name="result" maxlength="4000" class="form-control" placeholder="Kết quả thực hiện hạng mục" aria-label="Kết quả thực hiện" required><button name="action" value="completeItem" class="btn btn-outline-success btn-sm">Hoàn thành hạng mục</button>
    </form>
    </c:if>
</div>
</c:forEach>
<c:if test="${canSubmitQc}">
<form method="post" action="${ctx}/jobs">
    <input type="hidden" name="csrfToken" value="${csrfToken}"><input type="hidden" name="jobId" value="${job.job_id}"><button name="action" value="submitQC" class="btn btn-success">Gửi kiểm định chất lượng</button>
</form>
</c:if>
<c:if test="${job.status == 'QC_PASSED'}"><div class="alert alert-success mb-0">Đã đạt QC, đủ điều kiện chuyển lập hóa đơn. Bộ phận thanh toán sử dụng kết quả và giá chốt các hạng mục.</div></c:if>
</div></div>
<div id="inspectionsSection" class="card shadow-sm mb-4">
    <div class="card-header fw-bold">Biên bản kiểm tra xe &amp; Ảnh BEFORE / AFTER</div>
    <div class="card-body">
        <c:forEach var="i" items="${inspections}">
        <p>
            <strong>ODO:</strong> <c:out value="${i.odometer_km}"/> km · <strong>Nhiên liệu:</strong> <c:out value="${stateLabels[i.fuel_level]}" default="${i.fuel_level}"/>
        </p>
        <p>
            <strong>Ngoại quan:</strong> <c:out value="${i.exterior_condition}"/>
        </p>
        <p>
            <strong>Tài sản:</strong> <c:out value="${i.belongings}"/>
        </p>
        <p class="small text-muted">Nhân sự kiểm tra: <c:out value="${i.inspector_name}"/> · <c:out value="${i.created_at_display}"/>
        </p>
        </c:forEach>
<div class="row g-3">
    <c:forEach var="p" items="${photos}">
    <div class="col-6 col-md-4">
        <div class="border rounded p-2 h-100">
            <a href="${ctx}/inspections?action=photo&amp;photoId=${p.photo_id}" target="_blank" rel="noopener"><img src="${ctx}/inspections?action=photo&amp;photoId=${p.photo_id}" alt="Ảnh ${p.photo_stage} ${p.photo_id}" class="img-fluid rounded border mb-2" loading="lazy"></a>
            <div class="d-flex flex-column gap-1">
                <span class="badge align-self-start ${p.photo_stage == 'AFTER' ? 'bg-success' : 'bg-info text-dark'}">${p.photo_stage == 'AFTER' ? 'AFTER · Sau chăm sóc' : 'BEFORE · Trước chăm sóc'}</span><c:if test="${not empty p.caption_text}"><small class="text-muted"><c:out value="${p.caption_text}"/></small></c:if>
            </div>
        </div>
    </div>
    </c:forEach>
</div>
<c:if test="${canUpload}">
<form method="post" action="${ctx}/inspections" enctype="multipart/form-data" class="mt-3 row g-2">
    <input type="hidden" name="csrfToken" value="${csrfToken}"><input type="hidden" name="jobId" value="${job.job_id}"><input type="hidden" name="action" value="upload">
    <div class="col-md-4">
        <label class="form-label" for="photoStage">Phân loại ảnh</label><select id="photoStage" name="photoStage" class="form-select">
        <option value="BEFORE">BEFORE (Trước chăm sóc)</option>
        <option value="AFTER">AFTER (Sau chăm sóc)</option>
        </select>
    </div>
    <div class="col-md-8">
        <label class="form-label" for="photoCaption">Chú thích ảnh</label><input id="photoCaption" name="photoCaption" maxlength="200" class="form-control" placeholder="Mô tả vị trí hoặc tình trạng sau thi công">
    </div>
    <div class="col-12">
        <label class="form-label">Chọn ảnh JPEG/PNG (tối đa 5 MB/ảnh)<input name="photos" type="file" multiple accept="image/jpeg,image/png" class="form-control" required></label>
    </div>
    <div class="col-12">
        <button class="btn btn-outline-primary btn-sm">Lưu ảnh kiểm tra</button>
    </div>
</form>
</c:if>
</div></div>
<div id="qcSection" class="card shadow-sm mb-4"><div class="card-header fw-bold">Kiểm định chất lượng</div><div class="card-body">
<c:if test="${canQc}">
<form method="post" action="${ctx}/quality-checks" class="vstack gap-3">
    <input type="hidden" name="csrfToken" value="${csrfToken}"><input type="hidden" name="jobId" value="${job.job_id}"><input type="hidden" name="action" value="review"><label class="form-label">Nhân sự kiểm định<input class="form-control" value="<c:out value='${sessionScope.currentUser.fullName}'/>" readonly></label>
<p class="small text-muted mb-0">Xác nhận đã kiểm tra từng hạng mục. Hạng mục không tích Đạt sẽ được trả về làm lại.</p>
<c:forEach var="i" items="${items}">
<div class="border rounded p-2">
    <strong><c:out value="${i.service_name}"/></strong>
    <div class="d-flex gap-4">
        <label><input type="checkbox" name="reviewed" value="${i.job_service_id}" required> Đã kiểm tra</label><label><input type="checkbox" name="passed" value="${i.job_service_id}"> Đạt</label>
    </div>
</div>
</c:forEach>
<label class="form-label">Ghi chú / Lý do làm lại<textarea name="notes" maxlength="4000" rows="2" class="form-control"></textarea></label><button class="btn btn-primary">Lưu kết quả QC</button></form></c:if>
<c:forEach var="q" items="${qualityChecks}">
<div class="border rounded p-3 mt-3">
    <span class="badge ${q.status == 'PASSED' ? 'bg-success' : 'bg-warning text-dark'}"><c:out value="${stateLabels[q.status]}"/></span>
    <p class="small text-muted mt-2">
        <c:out value="${q.checker_name}"/> · <c:out value="${q.checked_at_display}"/>
    </p>
    <pre class="small" style="white-space:pre-wrap;overflow-wrap:anywhere"><c:out value="${q.checklist_result}"/></pre>
    <p class="mb-0">
        <c:out value="${q.notes}"/>
    </p>
</div>
</c:forEach><c:if test="${empty qualityChecks && job.status != 'QC_PENDING'}">
<p class="text-muted mb-0">Chưa có kết quả kiểm định.</p>
</c:if>
</div></div>
</div><div class="col-xl-4">
<div class="card shadow-sm mb-4"><div class="card-header fw-bold">Thông tin điều phối (${assignments.size()} công đoạn)</div><div class="card-body">
<c:forEach var="a" items="${assignments}" varStatus="st">
<div class="border rounded p-2 mb-2">
    <div class="d-flex justify-content-between align-items-center">
        <strong>Công đoạn ${st.count}: <c:out value="${a.bay_name}"/></strong><span class="badge ${a.status == 'COMPLETED' ? 'bg-success' : (a.status == 'IN_PROGRESS' ? 'bg-warning text-dark' : 'bg-secondary')}"><c:out value="${stateLabels[a.status]}" default="${a.status}"/></span>
    </div>
    <div class="small text-muted">Loại khoang: <c:out value="${a.bay_type}"/> · KTV: <strong><c:out value="${a.technician_name}"/></strong>
    </div>
</div>
</c:forEach>
<c:if test="${empty assignments}"><p>Khoang: <strong><c:out value="${job.bay_name}" default="Chờ phân công"/></strong></p><p>Kỹ thuật viên: <strong><c:out value="${job.technician_name}" default="Chờ phân công"/></strong></p></c:if>
<p class="small text-muted mb-0">Nhận phân công từ bộ phận điều phối theo lịch hẹn. Chỉ kỹ thuật viên được giao hoặc quản lý mới được cập nhật công việc.</p></div></div>
<div id="additionalSection" class="card shadow-sm mb-4"><div class="card-header fw-bold">Dịch vụ phát sinh</div><div class="card-body">
<c:forEach var="r" items="${requests}">
<div class="border-bottom pb-3 mb-3">
    <strong><c:out value="${r.service_name}"/></strong>
    <p class="small mb-1">
        <c:out value="${r.reason}"/>
    </p>
    <p class="mb-1">
        <fmt:formatNumber value="${r.estimated_cost}" pattern="#,##0.##"/> ₫</p>
    <span class="badge bg-secondary"><c:out value="${stateLabels[r.customer_approved]}"/></span>
</div>
</c:forEach>
<c:if test="${canWork && (job.status == 'CREATED' || job.status == 'INSPECTING' || job.status == 'IN_SERVICE')}">
<form method="post" action="${ctx}/additional-services" class="vstack gap-3">
    <input type="hidden" name="csrfToken" value="${csrfToken}"><input type="hidden" name="jobId" value="${job.job_id}"><input type="hidden" name="action" value="propose"><label class="form-label">Dịch vụ<select name="serviceId" class="form-select" required>
    <option value="">Chọn dịch vụ</option>
    <c:forEach var="s" items="${services}">
    <option value="${s.service_id}">
        <c:out value="${s.service_name}"/>
    </option>
    </c:forEach></select></label><label class="form-label">Chi phí đề xuất (đ)<input name="cost" type="number" min="0" max="9999999999.99" step="0.01" class="form-control" required></label><label class="form-label">Lý do<textarea name="reason" maxlength="4000" class="form-control" rows="3" required></textarea></label><button class="btn btn-outline-primary">Gửi khách hàng duyệt</button>
</form>
</c:if>
<c:if test="${empty requests && !canWork}"><p class="text-muted mb-0">Chưa có dịch vụ phát sinh.</p></c:if>
</div></div></div></div><script src="${ctx}/js/work-orders.js" defer></script>
</div></main>
<%@ include file="../layout/footer.jspf" %>