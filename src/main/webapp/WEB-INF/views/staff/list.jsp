<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Ca & Kỹ năng kỹ thuật viên"/><%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>
<main id="main-content" class="content-wrapper workspace-page"><div class="container-fluid">

<div class="page-eyebrow">Đội ngũ CarCare</div>
<div class="page-hero">
    <div>
        <h1 class="page-title fw-bold mb-1">Nhân sự &amp; Ca làm</h1>
        <p>Đúng người, đúng kỹ năng. Sắp xếp lịch làm việc và quản lý năng lực đội ngũ kỹ thuật viên.</p>
    </div>
    <button class="btn btn-primary" type="button" data-open-editor="staffEditorPanel"><i class="bi bi-plus-lg me-2"></i>Lập ca / Gán kỹ năng</button>
</div>
<nav class="workspace-nav" aria-label="Danh mục và nhân sự">
    <a href="${ctx}/services" class=""><i class="bi bi-grid me-2"></i>Dịch vụ &amp; Bảng giá</a><c:if test="${isAdminOrManager}"><a href="${ctx}/bays" class=""><i class="bi bi-shop me-2"></i>Khoang dịch vụ</a></c:if><c:if test="${isAdminOrManager}"><a href="${ctx}/staff" class="active" aria-current="page"><i class="bi bi-people me-2"></i>Nhân sự &amp; Ca làm</a></c:if>
</nav>
<c:if test="${not empty error}">
<div class="alert alert-danger" role="alert">
    <c:out value="${error}"/>
</div>
</c:if>
<c:if test="${not empty successMessage}"><div class="alert alert-success" role="status" data-flash><c:out value="${successMessage}"/></div></c:if>
<c:if test="${ready}">
<div class="metric-grid">
    <div class="metric">
        <i class="bi bi-people"></i>
        <div>
            <strong>${technicians.size()}</strong><span>Kỹ thuật viên</span>
        </div>
    </div>
    <div class="metric">
        <i class="bi bi-calendar2-week"></i>
        <div>
            <strong>${shifts.size()}</strong><span>Ca làm đã lập</span>
        </div>
    </div>
    <div class="metric">
        <i class="bi bi-patch-check"></i>
        <div>
            <strong>${skills.size()}</strong><span>Kỹ năng đã gán</span>
        </div>
    </div>
</div>
<div class="alert alert-light border d-flex align-items-center flex-wrap gap-2">
    <i class="bi bi-clock text-primary"></i><span>Giờ hoạt động: <strong><c:out value="${settings.OPENING_TIME}"/> – <c:out value="${settings.CLOSING_TIME}"/></strong> · Đệm giữa hai lượt dịch vụ: <strong><c:out value="${settings.BUFFER_MINUTES}"/> phút</strong>. Ca không được trùng nhau hoặc rơi vào ngày nghỉ.</span>
</div>
<section class="card mb-4">
    <div class="card-body">
        <h5 class="mb-3">Hồ sơ &amp; Trạng thái nhân sự <span class="badge bg-primary">${staffProfiles.size()}</span>
        </h5>
        <div class="search-field mb-3">
            <i class="bi bi-search"></i><label class="visually-hidden" for="staffProfileSearch">Tìm hồ sơ nhân sự</label><input id="staffProfileSearch" class="form-control" type="search" placeholder="Tìm tên nhân sự, chức danh, cấp bậc..." data-filter-table="staffProfilesTable">
        </div>
        <div class="table-responsive">
            <table id="staffProfilesTable" class="table align-middle" data-paginate="10" data-empty-message="Chưa có hồ sơ nhân sự.">
                <thead>
                    <tr>
                        <th>Mã NV</th>
                        <th>Họ tên</th>
                        <th>Chức danh</th>
                        <th>Cấp bậc</th>
                        <th>Trạng thái thủ công</th>
                        <th>Tải công việc</th>
                        <th>Thao tác</th>
                    </tr>
                </thead>
                <tbody>
<c:forEach var="sp" items="${staffProfiles}">
<tr>
    <td>
        <span class="badge bg-light text-dark border"><c:out value="${sp.employee_code}" default="NV"/></span>
    </td>
    <td>
        <div class="fw-semibold">
            <c:out value="${sp.full_name}"/>
        </div>
        <small class="text-muted"><c:out value="${sp.role_name}"/> · <c:out value="${sp.phone}"/></small>
    </td>
    <td>
        <c:out value="${sp.position}" default="Chưa cập nhật"/>
    </td>
    <td>
        <c:out value="${sp.experience_level}" default="Nhân sự chính thức"/>
    </td>
    <td>
        <c:choose><c:when test="${sp.manual_status == 'OFF_DUTY'}"><span class="badge bg-secondary">Nghỉ / Ngoài ca (OFF_DUTY)</span></c:when><c:otherwise><span class="badge bg-success-subtle text-success">Sẵn sàng (AVAILABLE)</span></c:otherwise></c:choose>
    </td>
    <td>
        <c:choose><c:when test="${sp.active_jobs > 0}"><span class="badge bg-warning text-dark">Đang thi công (${sp.active_jobs})</span></c:when><c:when test="${sp.assigned_jobs > 0}"><span class="badge bg-info text-dark">Có lịch phân công (${sp.assigned_jobs})</span></c:when><c:otherwise><span class="badge bg-light text-muted border">Nhàn rỗi</span></c:otherwise></c:choose>
    </td>
    <td class="text-nowrap">
        <button type="button" class="btn btn-sm btn-outline-primary edit-staff-profile" data-id="${sp.staff_id}" data-name="<c:out value='${sp.full_name}'/>" data-position="<c:out value='${sp.position}'/>" data-exp="<c:out value='${sp.experience_level}'/>" data-status="${sp.manual_status == 'OFF_DUTY' ? 'OFF_DUTY' : 'AVAILABLE'}">Sửa hồ sơ</button>
    </td>
</tr>
</c:forEach>
<c:if test="${empty staffProfiles}"><tr><td colspan="7" class="text-center text-muted py-4">Chưa có hồ sơ nhân sự.</td></tr></c:if>
</tbody></table></div></div></section>
<section class="card mb-4">
    <div class="card-body">
        <h5 class="mb-3">Danh sách ca làm việc <span class="badge bg-primary">${shifts.size()}</span>
        </h5>
        <div class="search-field mb-3">
            <i class="bi bi-search"></i><label class="visually-hidden" for="staffSearch">Tìm ca làm việc</label><input id="staffSearch" class="form-control" type="search" placeholder="Tìm kỹ thuật viên, ngày hoặc trạng thái..." data-filter-table="shiftsTable">
        </div>
        <div class="table-responsive">
            <table id="shiftsTable" class="table align-middle" data-paginate="10" data-empty-message="Không tìm thấy ca làm việc phù hợp.">
                <thead>
                    <tr>
                        <th>Kỹ thuật viên</th>
                        <th>Ngày</th>
                        <th>Khung giờ</th>
                        <th>Trạng thái</th>
                        <th>Thao tác</th>
                    </tr>
                </thead>
                <tbody>
<c:forEach var="r" items="${shifts}">
<tr data-record-id="${r.shift_id}">
    <td>
        <c:out value="${r.full_name}"/>
    </td>
    <td>${r.shift_date}</td>
    <td>${r.start_time} – ${r.end_time}</td>
    <td>
        <c:choose><c:when test="${r.status == 'SCHEDULED'}">Đã lên lịch</c:when><c:when test="${r.status == 'ATTENDED'}">Có mặt</c:when><c:otherwise>Vắng mặt</c:otherwise></c:choose>
    </td>
    <td class="text-nowrap">
<button type="button" class="btn btn-sm btn-outline-primary edit-shift" data-id="${r.shift_id}" data-staff="${r.staff_id}" data-date="${r.shift_date}" data-start="${r.start_time}" data-end="${r.end_time}" data-status="${r.status}">Sửa</button>
<form method="post" class="d-inline">
    <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}"><input type="hidden" name="action" value="deleteShift"><input type="hidden" name="id" value="${r.shift_id}"><button class="btn btn-sm btn-outline-danger">Xóa</button>
</form>
</td>
</tr>
</c:forEach>
<c:if test="${empty shifts}"><tr><td colspan="5" class="text-center text-muted py-4">Chưa có ca làm việc.</td></tr></c:if>
</tbody></table></div></div></section>
<section class="card mb-4">
    <div class="card-body">
        <h5 class="mb-3">Kỹ năng theo dịch vụ <span class="badge bg-primary">${skills.size()}</span>
        </h5>
        <div class="table-responsive">
            <table id="skillsTable" class="table align-middle" data-paginate="10">
                <thead>
                    <tr>
                        <th>Kỹ thuật viên</th>
                        <th>Dịch vụ</th>
                        <th>Trình độ</th>
                        <th>Thao tác</th>
                    </tr>
                </thead>
                <tbody>
<c:forEach var="r" items="${skills}">
<tr>
    <td>
        <c:out value="${r.full_name}"/>
    </td>
    <td>
        <c:out value="${r.service_name}"/>
    </td>
    <td>
        <c:choose><c:when test="${r.proficiency_level == 'BEGINNER'}">Cơ bản</c:when><c:when test="${r.proficiency_level == 'INTERMEDIATE'}">Trung cấp</c:when><c:when test="${r.proficiency_level == 'ADVANCED'}">Nâng cao</c:when><c:otherwise>Chuyên gia</c:otherwise></c:choose>
    </td>
    <td class="text-nowrap">
<button type="button" class="btn btn-sm btn-outline-primary edit-skill" data-id="${r.skill_id}" data-staff="${r.staff_id}" data-service="${r.service_id}" data-level="${r.proficiency_level}">Sửa</button>
<form method="post" class="d-inline">
    <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}"><input type="hidden" name="action" value="deleteSkill"><input type="hidden" name="id" value="${r.skill_id}"><button class="btn btn-sm btn-outline-danger">Xóa</button>
</form>
</td>
</tr>
</c:forEach>
<c:if test="${empty skills}"><tr><td colspan="4" class="text-center text-muted py-4">Chưa có kỹ năng được gán.</td></tr></c:if>
</tbody></table></div></div></section>
<details class="editor-panel" id="staffEditorPanel" ${not empty form ? 'open' : ''}><summary><i class="bi bi-pencil-square me-2"></i>Lập ca làm việc &amp; Gán kỹ năng</summary>
<div class="row g-4 mb-4">
    <div class="col-xl-6">
        <section class="card h-100">
            <div class="card-body">
<h5 class="card-title mb-3">Lập / sửa ca làm việc</h5>
<form method="post" id="shiftForm" class="row g-3"><input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}"><input type="hidden" name="action" value="shift"><input type="hidden" name="id" value="0">
<div class="col-12">
    <label class="form-label" for="shiftstaff">Kỹ thuật viên</label><select class="form-select" id="shiftstaff" name="staffId" required>
    <option value="">Chọn kỹ thuật viên</option>
    <c:forEach var="t" items="${technicians}">
    <option value="${t.staff_id}">
        <c:out value="${t.full_name}"/>
    </option>
    </c:forEach></select>
</div>
<div class="col-12"><label class="form-label" for="shiftdate">Ngày làm việc</label><input class="form-control" id="shiftdate" type="date" name="date" required></div>
<div class="col-6"><label class="form-label" for="shiftstart">Bắt đầu</label><input class="form-control" id="shiftstart" type="time" name="start" required></div>
<div class="col-6"><label class="form-label" for="shiftend">Kết thúc</label><input class="form-control" id="shiftend" type="time" name="end" required></div>
<div class="col-12">
    <label class="form-label" for="shiftstatus">Trạng thái</label><select class="form-select" id="shiftstatus" name="status">
    <option value="SCHEDULED">Đã lên lịch</option>
    <option value="ATTENDED">Có mặt</option>
    <option value="ABSENT">Vắng mặt</option>
    </select>
</div>
<div class="col-12"><button class="btn btn-primary">Lưu ca làm việc</button> <button type="reset" class="btn btn-outline-secondary">Tạo mới</button></div></form>
</div></section></div><div class="col-xl-6"><section class="card h-100"><div class="card-body">
<h5 class="card-title mb-3">Gán / sửa kỹ năng</h5>
<form method="post" id="skillForm" class="row g-3">
    <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}"><input type="hidden" name="action" value="skill"><input type="hidden" name="id" value="0">
<div class="col-12">
    <label class="form-label" for="skillstaff">Kỹ thuật viên</label><select class="form-select" id="skillstaff" name="staffId" required>
    <option value="">Chọn kỹ thuật viên</option>
    <c:forEach var="t" items="${technicians}">
    <option value="${t.staff_id}">
        <c:out value="${t.full_name}"/>
    </option>
    </c:forEach></select>
</div>
<div class="col-12">
    <label class="form-label" for="skillservice">Dịch vụ</label><select class="form-select" id="skillservice" name="serviceId" required>
    <option value="">Chọn dịch vụ</option>
    <c:forEach var="v" items="${services}">
    <option value="${v.service_id}">
        <c:out value="${v.service_name}"/>
    </option>
    </c:forEach></select>
</div>
<div class="col-12">
    <label class="form-label" for="skilllevel">Trình độ</label><select class="form-select" id="skilllevel" name="level">
    <option value="BEGINNER">Cơ bản</option>
    <option value="INTERMEDIATE">Trung cấp</option>
    <option value="ADVANCED">Nâng cao</option>
    <option value="EXPERT">Chuyên gia</option>
    </select>
</div>
<p class="text-muted small mb-0">Mỗi kỹ thuật viên có một mức trình độ cho mỗi dịch vụ. Chọn Sửa trong danh sách để cập nhật.</p>
<div class="col-12"><button class="btn btn-primary">Lưu kỹ năng</button> <button type="reset" class="btn btn-outline-secondary">Tạo mới</button></div></form>
</div></section></div>
<div class="col-12"><section class="card"><div class="card-body">
<h5 class="card-title mb-3">Cập nhật hồ sơ &amp; Trạng thái nhân sự</h5>
<form method="post" id="staffProfileForm" class="row g-3"><input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}"><input type="hidden" name="action" value="staffProfile"><input type="hidden" name="id" value="0">
<div class="col-md-3"><label class="form-label" for="spName">Nhân sự</label><input class="form-control" id="spName" readonly placeholder="Chọn Sửa hồ sơ ở bảng trên"></div>
<div class="col-md-3"><label class="form-label" for="spPosition">Chức danh</label><input class="form-control" id="spPosition" name="position" maxlength="100" required placeholder="VD: Kỹ thuật viên chính"></div>
<div class="col-md-3"><label class="form-label" for="spExp">Cấp bậc / Kinh nghiệm</label><input class="form-control" id="spExp" name="experienceLevel" maxlength="100" required placeholder="VD: Bậc 3 / Senior"></div>
<div class="col-md-3">
    <label class="form-label" for="spStatus">Trạng thái thủ công</label><select class="form-select" id="spStatus" name="status">
    <option value="AVAILABLE">Sẵn sàng (AVAILABLE)</option>
    <option value="OFF_DUTY">Nghỉ / Ngoài ca (OFF_DUTY)</option>
    </select>
</div>
<div class="col-12"><button class="btn btn-primary">Lưu hồ sơ nhân sự</button> <button type="reset" class="btn btn-outline-secondary">Đặt lại</button></div></form>
</div></section></div>
</div>
</details><c:if test="${not empty form}"><div id="submittedForm" hidden><c:forEach var="entry" items="${form}"><span data-key="<c:out value='${entry.key}'/>" data-value="<c:out value='${entry.value}'/>"></span></c:forEach></div></c:if>
<script src="${ctx}/js/catalog.js?v=8" defer></script><script src="${ctx}/js/operations.js?v=8" defer></script></c:if></div></main><%@ include file="../layout/footer.jspf" %>