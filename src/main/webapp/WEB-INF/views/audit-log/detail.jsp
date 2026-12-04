<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<c:set var="pageTitle" value="Chi tiết Nhật ký hoạt động - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main id="main-content" class="content-wrapper">
    <div class="container-fluid py-3">
        <div class="d-flex flex-wrap justify-content-between align-items-center mb-4 gap-2">
            <div>
                <h1 class="page-title fw-bold mb-1">
                    <i class="bi bi-file-earmark-diff text-primary me-2"></i>Chi tiết nhật ký #<c:out value="${auditLog.auditId}" />
                </h1>
                <p class="text-muted small mb-0">
                    Thông tin truy vết đầy đủ và đối chiếu dữ liệu trước / sau khi thay đổi
                </p>
            </div>
            <a href="${ctx}/audit-logs" class="btn btn-outline-secondary btn-sm">
                <i class="bi bi-arrow-left me-1"></i> Quay lại danh sách
            </a>
        </div>

        <div class="row g-3 mb-4">
            <div class="col-lg-6">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-header bg-white py-3">
                        <h5 class="fw-bold mb-0"><i class="bi bi-person-badge text-primary me-2"></i>Tác nhân &amp; Thời gian</h5>
                    </div>
                    <div class="card-body">
                        <dl class="row mb-0 small">
                            <dt class="col-sm-4 text-muted">Thời điểm</dt>
                            <dd class="col-sm-8 fw-semibold"><fmt:formatDate value="${auditLog.createdAt}" pattern="dd/MM/yyyy HH:mm:ss" /></dd>

                            <dt class="col-sm-4 text-muted">Tài khoản</dt>
                            <dd class="col-sm-8 fw-semibold">
                                <c:out value="${not empty auditLog.actorUsername ? auditLog.actorUsername : '(Ẩn danh)'}" />
                                <c:if test="${not empty auditLog.actorFullName}">
                                    — <c:out value="${auditLog.actorFullName}" />
                                </c:if>
                            </dd>

                            <dt class="col-sm-4 text-muted">Vai trò</dt>
                            <dd class="col-sm-8"><span class="badge bg-light text-dark border"><c:out value="${auditLog.actorRole}" /></span></dd>

                            <dt class="col-sm-4 text-muted">Địa chỉ IP</dt>
                            <dd class="col-sm-8"><c:out value="${not empty auditLog.ipAddress ? auditLog.ipAddress : '-'}" /></dd>

                            <dt class="col-sm-4 text-muted">Trình duyệt / Client</dt>
                            <dd class="col-sm-8 text-break text-muted"><c:out value="${not empty auditLog.userAgent ? auditLog.userAgent : '-'}" /></dd>
                        </dl>
                    </div>
                </div>
            </div>

            <div class="col-lg-6">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-header bg-white py-3">
                        <h5 class="fw-bold mb-0"><i class="bi bi-activity text-primary me-2"></i>Nghiệp vụ &amp; Kết quả</h5>
                    </div>
                    <div class="card-body">
                        <dl class="row mb-0 small">
                            <dt class="col-sm-4 text-muted">Phân hệ</dt>
                            <dd class="col-sm-8"><span class="badge bg-primary-subtle text-primary"><c:out value="${auditLog.moduleName}" /></span></dd>

                            <dt class="col-sm-4 text-muted">Hành động</dt>
                            <dd class="col-sm-8"><code><c:out value="${auditLog.actionName}" /></code></dd>

                            <dt class="col-sm-4 text-muted">Đối tượng</dt>
                            <dd class="col-sm-8">
                                <c:out value="${not empty auditLog.entityType ? auditLog.entityType : '-'}" />
                                <c:if test="${not empty auditLog.entityId}">#<c:out value="${auditLog.entityId}" /></c:if>
                            </dd>

                            <dt class="col-sm-4 text-muted">Tóm tắt</dt>
                            <dd class="col-sm-8 fw-semibold"><c:out value="${not empty auditLog.targetSummary ? auditLog.targetSummary : '-'}" /></dd>

                            <dt class="col-sm-4 text-muted">Kết quả</dt>
                            <dd class="col-sm-8">
                                <span class="badge ${auditLog.success ? 'bg-success' : 'bg-danger'}">
                                    <c:out value="${displayLabels[auditLog.status]}" default="—" />
                                </span>
                            </dd>

                            <c:if test="${not empty auditLog.errorMessage}">
                                <dt class="col-sm-4 text-muted">Thông báo lỗi</dt>
                                <dd class="col-sm-8 text-danger fw-semibold"><c:out value="${auditLog.errorMessage}" /></dd>
                            </c:if>
                        </dl>
                    </div>
                </div>
            </div>
        </div>

        <!-- So sánh giá trị trước và sau -->
        <div class="row g-3">
            <div class="col-md-6">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-header bg-white py-3">
                        <h5 class="fw-bold mb-0 text-secondary">
                            <i class="bi bi-clock-history me-2"></i>Giá trị trước khi thay đổi (Old Value)
                        </h5>
                    </div>
                    <div class="card-body">
                        <c:choose>
                            <c:when test="${not empty auditLog.oldValue}">
                                <pre class="bg-light border rounded p-3 mb-0 small json-pretty" style="white-space: pre-wrap; word-break: break-word;"><c:out value="${auditLog.oldValue}" /></pre>
                            </c:when>
                            <c:otherwise>
                                <div class="text-muted small fst-italic">Không có dữ liệu trước thay đổi (thao tác tạo mới hoặc sự kiện không biến đổi).</div>
                            </c:otherwise>
                        </c:choose>
                    </div>
                </div>
            </div>
            <div class="col-md-6">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-header bg-white py-3">
                        <h5 class="fw-bold mb-0 text-primary">
                            <i class="bi bi-check2-square me-2"></i>Giá trị sau khi thay đổi (New Value)
                        </h5>
                    </div>
                    <div class="card-body">
                        <c:choose>
                            <c:when test="${not empty auditLog.newValue}">
                                <pre class="bg-light border rounded p-3 mb-0 small json-pretty" style="white-space: pre-wrap; word-break: break-word;"><c:out value="${auditLog.newValue}" /></pre>
                            </c:when>
                            <c:otherwise>
                                <div class="text-muted small fst-italic">Không có dữ liệu sau thay đổi (thao tác xóa hoặc sự kiện thất bại).</div>
                            </c:otherwise>
                        </c:choose>
                    </div>
                </div>
            </div>
        </div>
    </div>
</main>

<script>
document.querySelectorAll('.json-pretty').forEach(function (el) {
    try {
        var parsed = JSON.parse(el.textContent);
        el.textContent = JSON.stringify(parsed, null, 2);
    } catch (e) {
        // Giữ nguyên văn bản thuần đã escape nếu không phải JSON
    }
});
</script>
<%@ include file="../layout/footer.jspf" %>
