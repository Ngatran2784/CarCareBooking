<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Quản lý Người dùng - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main class="content-wrapper">
    <div class="container-fluid">
        <!-- Header trang -->
        <div class="d-flex flex-wrap justify-content-between align-items-center mb-3 gap-2">
            <div>
                <h3 class="fw-bold mb-1"><i class="bi bi-people-fill text-primary me-2"></i>Quản lý tài khoản người dùng</h3>
                <p class="text-muted small mb-0">Giám sát tài khoản đăng nhập, trạng thái bảo mật và vai trò vận hành toàn hệ thống</p>
            </div>
            <div>
                <a href="${pageContext.request.contextPath}/home" class="btn btn-outline-secondary btn-sm">
                    <i class="bi bi-arrow-left me-1"></i> Bảng điều khiển
                </a>
            </div>
        </div>

        <!-- Bảng danh sách người dùng -->
        <div class="card border-0 shadow-sm">
            <div class="card-header bg-white py-3 d-flex flex-wrap justify-content-between align-items-center gap-2">
                <span class="fw-bold text-dark">
                    <i class="bi bi-list-check me-2 text-primary"></i>Danh sách người dùng (<c:out value="${users != null ? users.size() : 0}" /> tài khoản)
                </span>
                <div class="d-flex gap-2">
                    <input type="text" id="userSearchInput" class="form-control form-control-sm" placeholder="Tìm nhanh theo tên, email..." style="width: 240px;">
                </div>
            </div>
            <div class="table-responsive">
                <table class="table table-hover align-middle mb-0" id="userTable">
                    <thead>
                        <tr>
                            <th style="width: 70px;">ID</th>
                            <th>Tài khoản</th>
                            <th>Họ và tên</th>
                            <th>Email liên hệ</th>
                            <th>Số điện thoại</th>
                            <th class="text-center">Vai trò vận hành</th>
                            <th class="text-center">Trạng thái</th>
                        </tr>
                    </thead>
                    <tbody>
                        <c:choose>
                            <c:when test="${not empty users}">
                                <c:forEach var="u" items="${users}">
                                    <tr>
                                        <td class="text-muted font-monospace fw-bold">#<c:out value="${u.userId}" /></td>
                                        <td>
                                            <div class="d-flex align-items-center gap-2">
                                                <div class="user-avatar-circle" style="width: 28px; height: 28px; font-size: 0.75rem;">
                                                    <c:out value="${u.username.substring(0, 1).toUpperCase()}" />
                                                </div>
                                                <span class="fw-bold text-dark font-monospace"><c:out value="${u.username}" /></span>
                                            </div>
                                        </td>
                                        <td><div class="fw-semibold text-dark"><c:out value="${u.fullName}" /></div></td>
                                        <td>
                                            <i class="bi bi-envelope text-muted me-1"></i><c:out value="${u.email}" />
                                        </td>
                                        <td>
                                            <c:choose>
                                                <c:when test="${not empty u.phone}">
                                                    <i class="bi bi-telephone text-muted me-1"></i><c:out value="${u.phone}" />
                                                </c:when>
                                                <c:otherwise><span class="text-muted fst-italic">Chưa có</span></c:otherwise>
                                            </c:choose>
                                        </td>
                                        <td class="text-center">
                                            <c:choose>
                                                <c:when test="${u.role.roleName == 'ADMIN'}">
                                                    <span class="badge badge-subtle-danger">
                                                        <i class="bi bi-shield-shaded me-1"></i>ADMIN
                                                    </span>
                                                </c:when>
                                                <c:when test="${u.role.roleName == 'MANAGER'}">
                                                    <span class="badge badge-subtle-primary">
                                                        <i class="bi bi-shield-check me-1"></i>MANAGER
                                                    </span>
                                                </c:when>
                                                <c:when test="${u.role.roleName == 'RECEPTIONIST'}">
                                                    <span class="badge badge-subtle-info">
                                                        <i class="bi bi-person-badge me-1"></i>RECEPTIONIST
                                                    </span>
                                                </c:when>
                                                <c:when test="${u.role.roleName == 'TECHNICIAN'}">
                                                    <span class="badge badge-subtle-warning">
                                                        <i class="bi bi-tools me-1"></i>TECHNICIAN
                                                    </span>
                                                </c:when>
                                                <c:otherwise>
                                                    <span class="badge badge-subtle-success">
                                                        <i class="bi bi-person me-1"></i>CUSTOMER
                                                    </span>
                                                </c:otherwise>
                                            </c:choose>
                                        </td>
                                        <td class="text-center">
                                            <c:choose>
                                                <c:when test="${u.status == 'ACTIVE'}">
                                                    <span class="badge badge-subtle-success">
                                                        <i class="bi bi-check-circle-fill me-1"></i>Hoạt động
                                                    </span>
                                                </c:when>
                                                <c:when test="${u.status == 'LOCKED'}">
                                                    <span class="badge badge-subtle-danger">
                                                        <i class="bi bi-lock-fill me-1"></i>Đã khóa
                                                    </span>
                                                </c:when>
                                                <c:otherwise>
                                                    <span class="badge badge-subtle-secondary">
                                                        <i class="bi bi-pause-circle me-1"></i>Tạm dừng
                                                    </span>
                                                </c:otherwise>
                                            </c:choose>
                                        </td>
                                    </tr>
                                </c:forEach>
                            </c:when>
                            <c:otherwise>
                                <tr>
                                    <td colspan="7">
                                        <div class="empty-state py-5">
                                            <div class="empty-state-icon"><i class="bi bi-people"></i></div>
                                            <div class="empty-state-title">Chưa có người dùng</div>
                                            <div class="empty-state-text">Không tìm thấy tài khoản người dùng nào trong cơ sở dữ liệu.</div>
                                        </div>
                                    </td>
                                </tr>
                            </c:otherwise>
                        </c:choose>
                    </tbody>
                </table>
            </div>
        </div>
    </div>
</main>

<script>
document.getElementById('userSearchInput')?.addEventListener('keyup', function() {
    var filter = this.value.toLowerCase();
    var rows = document.querySelectorAll('#userTable tbody tr');
    rows.forEach(function(row) {
        var text = row.textContent.toLowerCase();
        row.style.display = text.indexOf(filter) > -1 ? '' : 'none';
    });
});
</script>

<%@ include file="../layout/footer.jspf" %>
