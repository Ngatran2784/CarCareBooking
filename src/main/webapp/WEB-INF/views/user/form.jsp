<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="${isEdit ? 'Chỉnh sửa tài khoản' : 'Tạo tài khoản mới'} - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main id="main-content" class="content-wrapper">
    <div class="container-fluid py-3">
        <div class="d-flex justify-content-between align-items-center mb-4">
            <div>
                <h1 class="page-title fw-bold mb-1">
                    <i class="bi bi-person-gear text-primary me-2"></i>
                    ${isEdit ? 'Chỉnh sửa tài khoản &amp; phân quyền' : 'Tạo tài khoản người dùng mới'}
                </h1>
                <p class="text-muted small mb-0">Hệ thống tự động đồng bộ hồ sơ khách hàng hoặc nhân sự xưởng theo vai trò được gán.</p>
            </div>
            <a href="${ctx}/users" class="btn btn-outline-secondary btn-sm"><i class="bi bi-arrow-left me-1"></i>Danh sách tài khoản</a>
        </div>

        <c:if test="${not empty errorMessage}">
            <div class="alert alert-danger" role="alert"><i class="bi bi-exclamation-triangle me-2"></i><c:out value="${errorMessage}" /></div>
        </c:if>

        <div class="card border-0 shadow-sm" style="max-width: 780px;">
            <div class="card-body p-4">
                <form method="post" action="${ctx}/users" class="row g-3">
                    <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}" />
                    <input type="hidden" name="action" value="${isEdit ? 'update' : 'create'}" />
                    <c:if test="${isEdit}">
                        <input type="hidden" name="userId" value="${editUser.userId}" />
                    </c:if>

                    <div class="col-md-6">
                        <label class="form-label fw-semibold" for="username">Tên đăng nhập *</label>
                        <c:choose>
                            <c:when test="${isEdit}">
                                <input type="text" id="username" class="form-control bg-light" value="<c:out value='${editUser.username}' />" readonly />
                            </c:when>
                            <c:otherwise>
                                <input type="text" id="username" name="username" class="form-control" required minlength="4" maxlength="30"
                                       value="<c:out value='${formUsername}' />" placeholder="vd: ktv_minh02" />
                            </c:otherwise>
                        </c:choose>
                    </div>

                    <div class="col-md-6">
                        <label class="form-label fw-semibold" for="fullName">Họ và tên *</label>
                        <input type="text" id="fullName" name="fullName" class="form-control" required minlength="2" maxlength="100"
                               value="<c:out value='${isEdit ? editUser.fullName : formFullName}' />" />
                    </div>

                    <div class="col-md-6">
                        <label class="form-label fw-semibold" for="email">Email *</label>
                        <input type="email" id="email" name="email" class="form-control" required maxlength="100"
                               value="<c:out value='${isEdit ? editUser.email : formEmail}' />" />
                    </div>

                    <div class="col-md-6">
                        <label class="form-label fw-semibold" for="phone">Số điện thoại *</label>
                        <input type="text" id="phone" name="phone" class="form-control" required maxlength="11"
                               value="<c:out value='${isEdit ? editUser.phone : formPhone}' />" placeholder="09xxxxxxxx" />
                    </div>

                    <div class="col-md-6">
                        <label class="form-label fw-semibold" for="roleId">Vai trò hệ thống *</label>
                        <select id="roleId" name="roleId" class="form-select" required>
                            <c:set var="curRoleId" value="${isEdit ? editUser.roleId : formRoleId}" />
                            <c:forEach var="r" items="${roles}">
                                <option value="${r.roleId}" ${curRoleId == r.roleId ? 'selected' : ''}>
                                    <c:choose>
                                        <c:when test="${r.roleName == 'ADMIN'}">Quản trị viên</c:when>
                                        <c:when test="${r.roleName == 'MANAGER'}">Quản lý cơ sở</c:when>
                                        <c:when test="${r.roleName == 'RECEPTIONIST'}">Nhân viên tiếp nhận</c:when>
                                        <c:when test="${r.roleName == 'TECHNICIAN'}">Kỹ thuật viên</c:when>
                                        <c:when test="${r.roleName == 'CUSTOMER'}">Khách hàng</c:when>
                                        <c:otherwise><c:out value="${displayLabels[r.roleName]}" default="—" /></c:otherwise>
                                    </c:choose> — <c:out value="${r.description}" />
                                </option>
                            </c:forEach>
                        </select>
                    </div>

                    <div class="col-md-6">
                        <label class="form-label fw-semibold" for="status">Trạng thái *</label>
                        <c:set var="curStatus" value="${isEdit ? editUser.status : (empty formStatus ? 'ACTIVE' : formStatus)}" />
                        <select id="status" name="status" class="form-select" required>
                            <option value="ACTIVE" ${curStatus == 'ACTIVE' ? 'selected' : ''}>Hoạt động</option>
                            <option value="LOCKED" ${curStatus == 'LOCKED' ? 'selected' : ''}>Đã khóa</option>
                            <option value="INACTIVE" ${curStatus == 'INACTIVE' ? 'selected' : ''}>Tạm dừng</option>
                        </select>
                    </div>

                    <div class="col-md-6">
                        <label class="form-label fw-semibold" for="password">${isEdit ? 'Mật khẩu mới (để trống nếu giữ nguyên)' : 'Mật khẩu *'}</label>
                        <input type="password" id="password" name="password" class="form-control" ${isEdit ? '' : 'required'} minlength="8" autocomplete="new-password" />
                    </div>

                    <div class="col-md-6">
                        <label class="form-label fw-semibold" for="confirmPassword">${isEdit ? 'Xác nhận mật khẩu mới' : 'Xác nhận mật khẩu *'}</label>
                        <input type="password" id="confirmPassword" name="confirmPassword" class="form-control" ${isEdit ? '' : 'required'} minlength="8" autocomplete="new-password" />
                    </div>

                    <div class="col-12 d-flex gap-2 pt-2">
                        <button type="submit" class="btn btn-primary"><i class="bi bi-save me-1"></i>${isEdit ? 'Lưu thay đổi' : 'Tạo tài khoản'}</button>
                        <a href="${ctx}/users" class="btn btn-outline-secondary">Hủy</a>
                    </div>
                </form>
            </div>
        </div>
    </div>
</main>
<%@ include file="../layout/footer.jspf" %>
