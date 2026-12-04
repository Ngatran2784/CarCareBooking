<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Hồ sơ cá nhân & Đổi mật khẩu - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main id="main-content" class="content-wrapper">
    <div class="${isCustomer ? 'customer-portal-container' : 'container-fluid'} py-3">
        <div class="d-flex justify-content-between align-items-center mb-4">
            <div>
                <h1 class="page-title fw-bold mb-1"><i class="bi bi-person-circle text-primary me-2"></i>Hồ sơ cá nhân &amp; Bảo mật</h1>
                <p class="text-muted small mb-0">Cập nhật thông tin tài khoản và thay đổi mật khẩu đăng nhập</p>
            </div>
            <a href="${ctx}/home" class="btn btn-outline-secondary btn-sm"><i class="bi bi-arrow-left me-1"></i>Bảng điều khiển</a>
        </div>

        <c:if test="${not empty successMessage}">
            <div class="alert alert-success" role="status"><i class="bi bi-check-circle me-2"></i><c:out value="${successMessage}" /></div>
        </c:if>
        <c:if test="${not empty errorMessage}">
            <div class="alert alert-danger" role="alert"><i class="bi bi-exclamation-triangle me-2"></i><c:out value="${errorMessage}" /></div>
        </c:if>

        <div class="row g-4">
            <div class="col-lg-6">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-header bg-white py-3"><h5 class="fw-bold mb-0">Thông tin tài khoản</h5></div>
                    <div class="card-body">
                        <form method="post" action="${ctx}/users" class="vstack gap-3">
                            <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}" />
                            <input type="hidden" name="action" value="updateSelfProfile" />
                            <div>
                                <label class="form-label small fw-semibold">Tên đăng nhập</label>
                                <input type="text" class="form-control bg-light" value="<c:out value='${profileUser.username}' />" readonly />
                            </div>
                            <div>
                                <label class="form-label small fw-semibold">Vai trò</label>
                                <input type="text" class="form-control bg-light" value="<c:out value='${profileUser.primaryRoleName}' />" readonly />
                            </div>
                            <div>
                                <label class="form-label small fw-semibold" for="selfFullName">Họ và tên *</label>
                                <input type="text" id="selfFullName" name="fullName" class="form-control" required minlength="2" maxlength="100" value="<c:out value='${profileUser.fullName}' />" />
                            </div>
                            <div>
                                <label class="form-label small fw-semibold" for="selfEmail">Email *</label>
                                <input type="email" id="selfEmail" name="email" class="form-control" required maxlength="100" value="<c:out value='${profileUser.email}' />" />
                            </div>
                            <div>
                                <label class="form-label small fw-semibold" for="selfPhone">Số điện thoại *</label>
                                <input type="text" id="selfPhone" name="phone" class="form-control" required maxlength="11" value="<c:out value='${profileUser.phone}' />" />
                            </div>
                            <button type="submit" class="btn btn-primary"><i class="bi bi-save me-1"></i>Cập nhật hồ sơ</button>
                        </form>
                    </div>
                </div>
            </div>

            <div class="col-lg-6">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-header bg-white py-3"><h5 class="fw-bold mb-0">Đổi mật khẩu</h5></div>
                    <div class="card-body">
                        <form method="post" action="${ctx}/users" class="vstack gap-3">
                            <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}" />
                            <input type="hidden" name="action" value="changePassword" />
                            <div>
                                <label class="form-label small fw-semibold" for="currentPassword">Mật khẩu hiện tại *</label>
                                <input type="password" id="currentPassword" name="currentPassword" class="form-control" required autocomplete="current-password" />
                            </div>
                            <div>
                                <label class="form-label small fw-semibold" for="newPassword">Mật khẩu mới *</label>
                                <input type="password" id="newPassword" name="newPassword" class="form-control" required minlength="8" autocomplete="new-password" />
                                <div class="form-text">Tối thiểu 8 ký tự, gồm ít nhất 1 chữ cái và 1 chữ số.</div>
                            </div>
                            <div>
                                <label class="form-label small fw-semibold" for="confirmNewPassword">Xác nhận mật khẩu mới *</label>
                                <input type="password" id="confirmNewPassword" name="confirmPassword" class="form-control" required minlength="8" autocomplete="new-password" />
                            </div>
                            <button type="submit" class="btn btn-outline-primary"><i class="bi bi-key me-1"></i>Đổi mật khẩu</button>
                        </form>
                    </div>
                </div>
            </div>
        </div>
    </div>
</main>
<%@ include file="../layout/footer.jspf" %>
