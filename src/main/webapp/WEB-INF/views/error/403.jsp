<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="403 - Không có quyền truy cập - CarCare" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main id="main-content" class="content-wrapper">
    <div class="error-shell">
        <div class="error-code">403</div>
        <h1 class="h3 mt-2 mb-3">Không có quyền truy cập</h1>
        <p class="text-muted mb-4">
                Tài khoản <strong><c:out value="${sessionScope.currentUser != null ? sessionScope.currentUser.fullName : 'Khách'}" /></strong>
                (<c:out value="${sessionScope.currentUser != null ? sessionScope.currentUser.primaryRoleLabelVi : 'chưa đăng nhập'}" />)
                không được phép mở trang này. Nếu cần quyền, hãy liên hệ quản trị viên.
        </p>
        <div class="d-flex justify-content-center flex-wrap gap-2">
            <a href="${pageContext.request.contextPath}/home" class="btn btn-primary px-4"><i class="bi bi-house-door"></i>Về bảng điều khiển</a>
            <button type="button" class="btn btn-outline-secondary px-4" onclick="history.back()"><i class="bi bi-arrow-left"></i>Quay lại</button>
        </div>
    </div>
</main>

<%@ include file="../layout/footer.jspf" %>
