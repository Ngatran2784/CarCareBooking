<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<c:set var="pageTitle" value="Nhật ký hoạt động hệ thống - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main id="main-content" class="content-wrapper">
    <div class="container-fluid py-3">
        <div class="d-flex flex-wrap justify-content-between align-items-center mb-4 gap-2">
            <div>
                <h1 class="page-title fw-bold mb-1">
                    <i class="bi bi-journal-text text-primary me-2"></i>Nhật ký hoạt động hệ thống
                </h1>
                <p class="text-muted small mb-0">
                    Theo dõi tập trung các sự kiện xác thực, phân quyền, thay đổi bảng giá, đặt lịch, điều phối, kỹ thuật và thanh toán
                </p>
            </div>
            <div class="d-flex gap-2">
                <c:url var="exportUrl" value="/audit-logs">
                    <c:param name="action" value="export" />
                    <c:param name="keyword" value="${filterKeyword}" />
                    <c:param name="role" value="${filterRole}" />
                    <c:param name="module" value="${filterModule}" />
                    <c:param name="actionName" value="${filterAction}" />
                    <c:param name="status" value="${filterStatus}" />
                    <c:param name="dateFrom" value="${filterDateFrom}" />
                    <c:param name="dateTo" value="${filterDateTo}" />
                </c:url>
                <a href="${exportUrl}" class="btn btn-outline-success btn-sm">
                    <i class="bi bi-file-earmark-spreadsheet me-1"></i> Xuất CSV
                </a>
                <a href="${ctx}/home" class="btn btn-outline-secondary btn-sm">
                    <i class="bi bi-arrow-left me-1"></i> Bảng điều khiển
                </a>
            </div>
        </div>

        <!-- KPI Summary Cards -->
        <div class="row g-4 mb-4">
            <div class="col-sm-6 col-xl-3">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-body">
                        <div class="text-muted small fw-semibold text-uppercase">Tổng số hoạt động</div>
                        <div class="fs-2 fw-bold text-primary mt-1"><c:out value="${summary.totalCount}" /></div>
                        <div class="small text-muted">Toàn hệ thống</div>
                    </div>
                </div>
            </div>
            <div class="col-sm-6 col-xl-3">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-body">
                        <div class="text-muted small fw-semibold text-uppercase">Hoạt động thành công</div>
                        <div class="fs-2 fw-bold text-success mt-1"><c:out value="${summary.successCount}" /></div>
                        <div class="small text-muted">Trạng thái SUCCESS</div>
                    </div>
                </div>
            </div>
            <div class="col-sm-6 col-xl-3">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-body">
                        <div class="text-muted small fw-semibold text-uppercase">Hoạt động thất bại</div>
                        <div class="fs-2 fw-bold text-danger mt-1"><c:out value="${summary.failedCount}" /></div>
                        <div class="small text-muted">Đăng nhập sai / lỗi nghiệp vụ</div>
                    </div>
                </div>
            </div>
            <div class="col-sm-6 col-xl-3">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-body">
                        <div class="text-muted small fw-semibold text-uppercase">Kết quả theo bộ lọc</div>
                        <div class="fs-2 fw-bold text-dark mt-1"><c:out value="${totalFiltered}" /></div>
                        <div class="small text-muted">Trang <c:out value="${currentPage}" /> / <c:out value="${totalPages}" /></div>
                    </div>
                </div>
            </div>
        </div>

        <!-- Bộ lọc máy chủ -->
        <div class="card border-0 shadow-sm mb-3">
            <div class="card-body py-3">
                <form method="get" action="${ctx}/audit-logs" class="row g-2 align-items-end">
                    <div class="col-12 col-sm-6 col-lg-3">
                        <label class="form-label small fw-semibold" for="kwInput">Từ khóa</label>
                        <input type="text" id="kwInput" name="keyword" class="form-control form-control-sm"
                               value="<c:out value='${filterKeyword}' />"
                               placeholder="Tài khoản, hành động, đối tượng...">
                    </div>
                    <div class="col-12 col-sm-6 col-lg-3">
                        <label class="form-label small fw-semibold" for="roleFilter">Vai trò</label>
                        <select id="roleFilter" name="role" class="form-select form-select-sm">
                            <option value="">Tất cả vai trò</option>
                            <option value="ADMIN" ${filterRole == 'ADMIN' ? 'selected' : ''}>Quản trị viên</option>
                            <option value="MANAGER" ${filterRole == 'MANAGER' ? 'selected' : ''}>Quản lý cơ sở</option>
                            <option value="RECEPTIONIST" ${filterRole == 'RECEPTIONIST' ? 'selected' : ''}>Lễ tân / Tiếp nhận</option>
                            <option value="TECHNICIAN" ${filterRole == 'TECHNICIAN' ? 'selected' : ''}>Kỹ thuật viên</option>
                            <option value="CUSTOMER" ${filterRole == 'CUSTOMER' ? 'selected' : ''}>Khách hàng</option>
                            <option value="ANONYMOUS" ${filterRole == 'ANONYMOUS' ? 'selected' : ''}>Chưa đăng nhập</option>
                        </select>
                    </div>
                    <div class="col-12 col-sm-6 col-lg-3">
                        <label class="form-label small fw-semibold" for="moduleFilter">Phân hệ</label>
                        <select id="moduleFilter" name="module" class="form-select form-select-sm">
                            <option value="">Tất cả phân hệ</option>
                            <c:forEach var="m" items="${distinctModules}">
                                <option value="<c:out value='${m}' />" ${filterModule == m ? 'selected' : ''}>
                                    <c:out value="${m}" />
                                </option>
                            </c:forEach>
                        </select>
                    </div>
                    <div class="col-12 col-sm-6 col-lg-3">
                        <label class="form-label small fw-semibold" for="actionFilter">Hành động</label>
                        <select id="actionFilter" name="actionName" class="form-select form-select-sm">
                            <option value="">Tất cả hành động</option>
                            <c:forEach var="act" items="${distinctActions}">
                                <option value="<c:out value='${act}' />" ${filterAction == act ? 'selected' : ''}>
                                    <c:out value="${act}" />
                                </option>
                            </c:forEach>
                        </select>
                    </div>
                    <div class="col-12 col-sm-4 col-lg-2">
                        <label class="form-label small fw-semibold" for="statusFilter">Kết quả</label>
                        <select id="statusFilter" name="status" class="form-select form-select-sm">
                            <option value="">Tất cả</option>
                            <option value="SUCCESS" ${filterStatus == 'SUCCESS' ? 'selected' : ''}>Thành công</option>
                            <option value="FAILED" ${filterStatus == 'FAILED' ? 'selected' : ''}>Thất bại</option>
                        </select>
                    </div>
                    <div class="col-12 col-sm-4 col-lg-2">
                        <label class="form-label small fw-semibold" for="dateFrom">Từ ngày</label>
                        <input type="date" id="dateFrom" name="dateFrom" class="form-control form-control-sm"
                               value="<c:out value='${filterDateFrom}' />">
                    </div>
                    <div class="col-12 col-sm-4 col-lg-2">
                        <label class="form-label small fw-semibold" for="dateTo">Đến ngày</label>
                        <input type="date" id="dateTo" name="dateTo" class="form-control form-control-sm"
                               value="<c:out value='${filterDateTo}' />">
                    </div>
                    <div class="col-12 col-lg-6 d-flex gap-2 justify-content-lg-end">
                        <button type="submit" class="btn btn-primary btn-sm">
                            <i class="bi bi-funnel me-1"></i> Lọc nhật ký
                        </button>
                        <a href="${ctx}/audit-logs" class="btn btn-outline-secondary btn-sm">Đặt lại</a>
                    </div>
                </form>
            </div>
        </div>

        <!-- Bảng nhật ký -->
        <style>
            .audit-table th, .audit-table td { padding: 0.5rem 0.55rem; vertical-align: middle; }
            .audit-table th { font-size: 0.72rem; white-space: nowrap; }
        </style>
        <div class="card border-0 shadow-sm">
            <div class="table-responsive">
                <table class="table table-sm table-hover align-middle mb-0 audit-table">
                    <thead class="table-light">
                        <tr>
                            <th>Thời gian</th>
                            <th>Tài khoản</th>
                            <th>Vai trò</th>
                            <th>Phân hệ</th>
                            <th>Hành động</th>
                            <th>Đối tượng tác động</th>
                            <th>Kết quả</th>
                            <th>IP</th>
                            <th class="text-end">Chi tiết</th>
                        </tr>
                    </thead>
                    <tbody>
                        <c:choose>
                            <c:when test="${not empty logs}">
                                <c:forEach var="item" items="${logs}">
                                    <tr>
                                        <td class="text-nowrap small text-muted">
                                            <div><fmt:formatDate value="${item.createdAt}" pattern="dd/MM/yyyy" /></div>
                                            <div><fmt:formatDate value="${item.createdAt}" pattern="HH:mm:ss" /></div>
                                        </td>
                                        <td style="max-width: 145px;">
                                            <div class="fw-semibold small text-truncate" title="<c:out value='${item.actorUsername}' />">
                                                <c:out value="${not empty item.actorUsername ? item.actorUsername : '(Ẩn danh)'}" />
                                            </div>
                                            <c:if test="${not empty item.actorFullName}">
                                                <div class="small text-muted text-truncate" title="<c:out value='${item.actorFullName}' />">
                                                    <c:out value="${item.actorFullName}" />
                                                </div>
                                            </c:if>
                                        </td>
                                        <td>
                                            <span class="badge bg-light text-dark border">
                                                <c:out value="${item.actorRole}" />
                                            </span>
                                        </td>
                                        <td>
                                            <span class="badge bg-primary-subtle text-primary">
                                                <c:out value="${item.moduleName}" />
                                            </span>
                                        </td>
                                        <td class="small fw-semibold" style="max-width: 170px; word-break: break-word;">
                                            <code><c:out value="${item.actionName}" /></code>
                                        </td>
                                        <td class="small" style="max-width: 210px; word-break: break-word;">
                                            <div class="fw-semibold"><c:out value="${not empty item.targetSummary ? item.targetSummary : '-'}" /></div>
                                            <c:if test="${not empty item.entityType}">
                                                <div class="text-muted">
                                                    <c:out value="${item.entityType}" />
                                                    <c:if test="${not empty item.entityId}">#<c:out value="${item.entityId}" /></c:if>
                                                </div>
                                            </c:if>
                                            <c:if test="${item.diffValues}">
                                                <span class="badge bg-info-subtle text-info-emphasis mt-1">Có thay đổi</span>
                                            </c:if>
                                        </td>
                                        <td>
                                            <span class="badge ${item.success ? 'bg-success-subtle text-success' : 'bg-danger-subtle text-danger'}">
                                                <c:out value="${displayLabels[item.status]}" default="—" />
                                            </span>
                                            <c:if test="${not item.success and not empty item.errorMessage}">
                                                <div class="small text-danger text-truncate" style="max-width: 150px;"
                                                     title="<c:out value='${item.errorMessage}' />">
                                                    <c:out value="${item.errorMessage}" />
                                                </div>
                                            </c:if>
                                        </td>
                                        <td class="small text-muted text-nowrap">
                                            <c:out value="${not empty item.ipAddress ? item.ipAddress : '-'}" />
                                        </td>
                                        <td class="text-end text-nowrap">
                                            <a href="${ctx}/audit-logs?action=detail&amp;id=${item.auditId}"
                                               class="btn btn-sm btn-outline-primary py-1 px-2">
                                                <i class="bi bi-eye"></i> Xem
                                            </a>
                                        </td>
                                    </tr>
                                </c:forEach>
                            </c:when>
                            <c:otherwise>
                                <tr>
                                    <td colspan="9" class="text-center text-muted py-4">
                                        Không có bản ghi nhật ký nào phù hợp với điều kiện tìm kiếm.
                                    </td>
                                </tr>
                            </c:otherwise>
                        </c:choose>
                    </tbody>
                </table>
            </div>

            <!-- Phân trang -->
            <c:if test="${totalPages > 1}">
                <div class="card-footer bg-white d-flex flex-wrap justify-content-between align-items-center gap-2 py-2">
                    <div class="small text-muted">
                        Hiển thị trang <c:out value="${currentPage}" /> / <c:out value="${totalPages}" />
                        (<c:out value="${totalFiltered}" /> bản ghi)
                    </div>
                    <nav aria-label="Phân trang nhật ký">
                        <ul class="pagination pagination-sm mb-0">
                            <c:forEach var="p" begin="1" end="${totalPages}">
                                <c:url var="pageUrl" value="/audit-logs">
                                    <c:param name="page" value="${p}" />
                                    <c:param name="pageSize" value="${pageSize}" />
                                    <c:param name="keyword" value="${filterKeyword}" />
                                    <c:param name="role" value="${filterRole}" />
                                    <c:param name="module" value="${filterModule}" />
                                    <c:param name="actionName" value="${filterAction}" />
                                    <c:param name="status" value="${filterStatus}" />
                                    <c:param name="dateFrom" value="${filterDateFrom}" />
                                    <c:param name="dateTo" value="${filterDateTo}" />
                                </c:url>
                                <li class="page-item ${p == currentPage ? 'active' : ''}">
                                    <a class="page-link" href="${pageUrl}"><c:out value="${p}" /></a>
                                </li>
                            </c:forEach>
                        </ul>
                    </nav>
                </div>
            </c:if>
        </div>
    </div>
</main>
<%@ include file="../layout/footer.jspf" %>
