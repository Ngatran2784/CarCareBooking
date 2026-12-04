<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" isErrorPage="true"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="500 - Sự cố máy chủ - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main id="main-content" class="content-wrapper">
    <div class="container-fluid py-5 text-center">
        <div class="card p-5 mx-auto border-0 shadow-sm" style="max-width: 580px;">
            <div class="mb-4">
                <div class="d-inline-flex align-items-center justify-content-center rounded-circle bg-danger-subtle text-danger" style="width: 80px; height: 80px;">
                    <i class="bi bi-exclamation-triangle-fill display-5"></i>
                </div>
            </div>
            <h1 class="page-title fw-bold text-dark mb-2">500 - Sự cố máy chủ xử lý</h1>
            <p class="text-muted mb-4" style="font-size: 0.95rem;">
                Hệ thống gặp lỗi không mong muốn trong quá trình thực thi yêu cầu. Đội ngũ kỹ thuật đã được thông báo để kiểm tra và khắc phục.
            </p>
            <div class="d-flex justify-content-center gap-2">
                <a href="${pageContext.request.contextPath}/home" class="btn btn-primary px-4 fw-semibold">
                    <i class="bi bi-house-door me-1"></i> Quay lại Bảng điều khiển
                </a>
            </div>
        </div>
    </div>
</main>

<%@ include file="../layout/footer.jspf" %>
