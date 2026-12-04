<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Quản lý Tài khoản Người dùng - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main id="main-content" class="content-wrapper">
    <div class="container-fluid py-3">
        <div class="d-flex flex-wrap justify-content-between align-items-center mb-4 gap-2">
            <div>
                <h1 class="page-title fw-bold mb-1"><i class="bi bi-people-fill text-primary me-2"></i>Quản lý tài khoản người dùng</h1>
                <p class="text-muted small mb-0">Tìm kiếm, lọc, tạo mới, cập nhật, khóa/mở khóa và phân quyền 5 vai trò hệ thống (Chỉ Quản trị viên)</p>
            </div>
            <div class="d-flex gap-2">
                <a href="${ctx}/users?action=create" class="btn btn-primary btn-sm">
                    <i class="bi bi-person-plus-fill me-1"></i> Thêm tài khoản
                </a>
                <a href="${ctx}/home" class="btn btn-outline-secondary btn-sm">
                    <i class="bi bi-arrow-left me-1"></i> Bảng điều khiển
                </a>
            </div>
        </div>

        <c:if test="${not empty successMessage}">
            <div class="alert alert-success alert-dismissible fade show" role="status">
                <i class="bi bi-check-circle me-2"></i><c:out value="${successMessage}" />
                <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Đóng"></button>
            </div>
        </c:if>
        <c:if test="${not empty errorMessage}">
            <div class="alert alert-danger alert-dismissible fade show" role="alert">
                <i class="bi bi-exclamation-triangle me-2"></i><c:out value="${errorMessage}" />
                <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Đóng"></button>
            </div>
        </c:if>

        <!-- Bộ lọc máy chủ -->
        <div class="card border-0 shadow-sm mb-3">
            <div class="card-body py-3">
                <form method="get" action="${ctx}/users" class="row g-2 align-items-end">
                    <div class="col-md-4">
                        <label class="form-label small fw-semibold" for="kwInput">Từ khóa</label>
                        <input type="text" id="kwInput" name="keyword" class="form-control form-control-sm"
                               value="<c:out value='${keyword}' />" placeholder="Tên đăng nhập, họ tên, email, SĐT...">
                    </div>
                    <div class="col-md-3">
                        <label class="form-label small fw-semibold" for="roleFilter">Vai trò</label>
                        <select id="roleFilter" name="role" class="form-select form-select-sm">
                            <option value="">Tất cả vai trò</option>
                            <c:forEach var="r" items="${roles}">
                                <option value="<c:out value='${r.roleName}' />" ${selectedRole == r.roleName ? 'selected' : ''}>
                                    <c:choose>
                                        <c:when test="${r.roleName == 'ADMIN'}">Quản trị viên</c:when>
                                        <c:when test="${r.roleName == 'MANAGER'}">Quản lý cơ sở</c:when>
                                        <c:when test="${r.roleName == 'RECEPTIONIST'}">Nhân viên tiếp nhận</c:when>
                                        <c:when test="${r.roleName == 'TECHNICIAN'}">Kỹ thuật viên</c:when>
                                        <c:when test="${r.roleName == 'CUSTOMER'}">Khách hàng</c:when>
                                        <c:otherwise><c:out value="${displayLabels[r.roleName]}" default="—" /></c:otherwise>
                                    </c:choose>
                                </option>
                            </c:forEach>
                        </select>
                    </div>
                    <div class="col-md-3">
                        <label class="form-label small fw-semibold" for="statusFilter">Trạng thái</label>
                        <select id="statusFilter" name="status" class="form-select form-select-sm">
                            <option value="">Tất cả trạng thái</option>
                            <option value="ACTIVE" ${selectedStatus == 'ACTIVE' ? 'selected' : ''}>Hoạt động</option>
                            <option value="LOCKED" ${selectedStatus == 'LOCKED' ? 'selected' : ''}>Đã khóa</option>
                            <option value="INACTIVE" ${selectedStatus == 'INACTIVE' ? 'selected' : ''}>Tạm dừng</option>
                        </select>
                    </div>
                    <div class="col-md-2 d-flex gap-2">
                        <button type="submit" class="btn btn-primary btn-sm flex-grow-1"><i class="bi bi-search me-1"></i>Lọc</button>
                        <a href="${ctx}/users" class="btn btn-outline-secondary btn-sm">Xóa</a>
                    </div>
                </form>
            </div>
        </div>

        <!-- Bảng người dùng -->
        <div class="card border-0 shadow-sm">
            <div class="card-header bg-white py-3 d-flex justify-content-between align-items-center">
                <span class="fw-bold text-dark">
                    <i class="bi bi-list-check me-2 text-primary"></i>Danh sách tài khoản (<c:out value="${users != null ? users.size() : 0}" />)
                </span>
            </div>
            <div class="table-responsive">
                <table class="table table-hover align-middle mb-0" id="userTable" data-paginate="10">
                    <thead class="table-light">
                        <tr>
                            <th>ID</th>
                            <th>Tài khoản</th>
                            <th>Họ và tên</th>
                            <th>Email</th>
                            <th>Số điện thoại</th>
                            <th class="text-center">Vai trò</th>
                            <th class="text-center">Trạng thái</th>
                            <th class="text-end">Thao tác</th>
                        </tr>
                    </thead>
                    <tbody>
                        <c:choose>
                            <c:when test="${not empty users}">
                                <c:forEach var="u" items="${users}">
                                    <tr>
                                        <td class="text-muted font-monospace fw-bold">#<c:out value="${u.userId}" /></td>
                                        <td class="fw-bold font-monospace"><c:out value="${u.username}" /></td>
                                        <td class="fw-semibold"><c:out value="${u.fullName}" /></td>
                                        <td><c:out value="${u.email}" /></td>
                                        <td><c:out value="${empty u.phone ? 'Chưa có' : u.phone}" /></td>
                                        <td class="text-center">
                                            <span class="badge ${u.role.roleName == 'ADMIN' ? 'bg-danger-subtle text-danger' : (u.role.roleName == 'MANAGER' ? 'bg-primary-subtle text-primary' : (u.role.roleName == 'RECEPTIONIST' ? 'bg-info-subtle text-info-emphasis' : (u.role.roleName == 'TECHNICIAN' ? 'bg-warning-subtle text-warning-emphasis' : 'bg-success-subtle text-success')))}">
                                                <c:out value="${u.primaryRoleLabelVi}" />
                                            </span>
                                        </td>
                                        <td class="text-center">
                                            <span class="badge ${u.status == 'ACTIVE' ? 'bg-success-subtle text-success' : (u.status == 'LOCKED' ? 'bg-danger-subtle text-danger' : 'bg-secondary-subtle text-secondary')}">
                                                <c:choose>
                                                    <c:when test="${u.status == 'ACTIVE'}">Hoạt động</c:when>
                                                    <c:when test="${u.status == 'LOCKED'}">Đã khóa</c:when>
                                                    <c:otherwise>Tạm dừng</c:otherwise>
                                                </c:choose>
                                            </span>
                                        </td>
                                        <td class="text-end text-nowrap">
                                            <a href="${ctx}/users?action=edit&amp;id=${u.userId}" class="btn btn-sm btn-outline-primary">
                                                <i class="bi bi-pencil-square me-1"></i>Sửa
                                            </a>
                                            <c:if test="${u.userId != sessionScope.currentUser.userId}">
                                                <form method="post" action="${ctx}/users" class="d-inline" data-confirm-subject="<c:out value='${u.username}' />">
                                                    <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}" />
                                                    <input type="hidden" name="action" value="toggleStatus" />
                                                    <input type="hidden" name="userId" value="${u.userId}" />
                                                    <c:choose>
                                                        <c:when test="${u.status == 'ACTIVE'}">
                                                            <input type="hidden" name="newStatus" value="LOCKED" />
                                                            <button type="submit" class="btn btn-sm btn-outline-danger">
                                                                <i class="bi bi-lock-fill me-1"></i>Khóa
                                                            </button>
                                                        </c:when>
                                                        <c:otherwise>
                                                            <input type="hidden" name="newStatus" value="ACTIVE" />
                                                            <button type="submit" class="btn btn-sm btn-outline-success">
                                                                <i class="bi bi-unlock-fill me-1"></i>Mở khóa
                                                            </button>
                                                        </c:otherwise>
                                                    </c:choose>
                                                </form>
                                            </c:if>
                                        </td>
                                    </tr>
                                </c:forEach>
                            </c:when>
                            <c:otherwise>
                                <tr><td colspan="8" class="text-center text-muted py-4">Không tìm thấy tài khoản phù hợp.</td></tr>
                            </c:otherwise>
                        </c:choose>
                    </tbody>
                </table>
            </div>
        </div>
    </div>
</main>
<%@ include file="../layout/footer.jspf" %>
