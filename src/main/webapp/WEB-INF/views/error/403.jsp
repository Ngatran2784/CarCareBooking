<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="403 - Quyền truy cập bị từ chối - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main id="main-content" class="content-wrapper">
    <div class="container-fluid py-5 text-center">
        <div class="card p-5 mx-auto border-0 shadow-sm" style="max-width: 580px;">
            <div class="mb-4">
                <div class="d-inline-flex align-items-center justify-content-center rounded-circle bg-danger-subtle text-danger" style="width: 80px; height: 80px;">
                    <i class="bi bi-shield-lock-fill display-5"></i>
                </div>
            </div>
            <h1 class="page-title fw-bold text-dark mb-2">403 - Quyền truy cập bị từ chối</h1>
            <p class="text-muted mb-4" style="font-size: 0.95rem;">
                Tài khoản <strong><c:out value="${sessionScope.currentUser != null ? sessionScope.currentUser.fullName : 'Khách'}" /></strong> 
                (Vai trò: <code><c:out value="${sessionScope.currentUser != null ? sessionScope.currentUser.primaryRoleLabelVi : 'Chưa đăng nhập'}" /></code>)
                không có đủ thẩm quyền để truy cập vào địa chỉ này.
            </p>
            <div class="d-flex justify-content-center gap-2">
                <a href="${pageContext.request.contextPath}/home" class="btn btn-primary px-4 fw-semibold">
                    <i class="bi bi-house-door me-1"></i> Quay lại Bảng điều khiển
                </a>
                <form method="post" action="${pageContext.request.contextPath}/auth" class="m-0 d-inline">
                    <input type="hidden" name="action" value="logout" />
                    <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}" />
                    <button type="submit" class="btn btn-outline-danger px-3">
                        <i class="bi bi-box-arrow-right me-1"></i> Đổi tài khoản
                    </button>
                </form>
            </div>
        </div>
    </div>
</main>

<%@ include file="../layout/footer.jspf" %>
