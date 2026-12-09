<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="java.time.Year" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="vi">
<head>
    <title>Quên mật khẩu - CarCare</title>
<%@ include file="/WEB-INF/views/layout/head.jspf" %>
    <link href="${pageContext.request.contextPath}/css/auth.css?v=20" rel="stylesheet">
</head>
<body class="auth-body">
<div class="auth-shell">
    <%@ include file="/WEB-INF/views/layout/auth-cover.jspf" %>

    <div class="auth-panel">
        <%@ include file="/WEB-INF/views/layout/auth-top.jspf" %>

        <main class="auth-main">
            <div class="auth-form">
                <span class="auth-icon"><i class="bi bi-shield-lock"></i></span>
                <h1 class="auth-title">Khôi phục mật khẩu</h1>
                <p class="auth-subtitle">Nhập email bạn đã dùng khi đăng ký tài khoản.</p>

                <c:if test="${not empty errorMessage}">
                    <div class="alert alert-danger d-flex gap-2 align-items-start small" role="alert">
                        <i class="bi bi-exclamation-triangle-fill"></i><span><c:out value="${errorMessage}" /></span>
                    </div>
                </c:if>

                <c:choose>
                    <c:when test="${sent}">
                        <div class="alert alert-success d-flex gap-2 align-items-start small" role="status">
                            <i class="bi bi-check-circle-fill"></i><span>Yêu cầu đặt lại mật khẩu đã được xử lý.</span>
                        </div>
                        <c:if test="${not empty resetLink}">
                            <div class="p-3 bg-light rounded-3 border small">
                                <span class="text-muted d-block mb-1"><i class="bi bi-link-45deg"></i> Liên kết đặt lại mật khẩu</span>
                                <a href="<c:out value='${resetLink}' />" class="text-break fw-semibold"><c:out value="${resetLink}" /></a>
                            </div>
                        </c:if>
                    </c:when>
                    <c:otherwise>
                        <form action="${pageContext.request.contextPath}/auth" method="post" data-busy-text="Đang gửi yêu cầu...">
                            <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}">
                            <input type="hidden" name="action" value="forgot">
                            <label for="email" class="form-label">Email đã đăng ký</label>
                            <div class="auth-field mb-4">
                                <input type="email" class="form-control" id="email" name="email"
                                       placeholder="email@example.com" maxlength="100" required autofocus>
                            </div>
                            <button type="submit" class="btn btn-primary w-100 auth-submit">
                                <i class="bi bi-send"></i> Gửi yêu cầu
                            </button>
                        </form>
                    </c:otherwise>
                </c:choose>

                <p class="text-center small mt-4 mb-0">
                    <a href="${pageContext.request.contextPath}/auth?action=login" class="fw-semibold"><i class="bi bi-arrow-left"></i> Quay lại đăng nhập</a>
                </p>
            </div>
        </main>

        <p class="auth-foot mb-0">&copy; ${Year.now().value} CarCare · Rửa xe, chăm sóc và bảo dưỡng</p>
    </div>
</div>
<script src="${pageContext.request.contextPath}/js/auth.js?v=10" defer></script>
</body>
</html>
