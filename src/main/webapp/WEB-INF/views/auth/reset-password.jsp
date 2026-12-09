<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="java.time.Year" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="vi">
<head>
    <title>Đặt mật khẩu mới - CarCare</title>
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
                <span class="auth-icon"><i class="bi bi-key"></i></span>
                <h1 class="auth-title">Đặt mật khẩu mới</h1>
                <p class="auth-subtitle">Chọn một mật khẩu bạn chưa dùng ở nơi khác.</p>

                <c:choose>
                    <c:when test="${tokenInvalid}">
                        <div class="alert alert-danger d-flex gap-2 align-items-start small" role="alert">
                            <i class="bi bi-x-circle-fill"></i><span>Liên kết không hợp lệ, đã được dùng hoặc đã hết hạn.</span>
                        </div>
                        <a href="${pageContext.request.contextPath}/auth?action=forgot" class="btn btn-primary w-100 auth-submit">
                            <i class="bi bi-arrow-repeat"></i> Yêu cầu liên kết mới
                        </a>
                    </c:when>
                    <c:otherwise>
                        <c:if test="${not empty errorMessage}">
                            <div class="alert alert-danger d-flex gap-2 align-items-start small" role="alert">
                                <i class="bi bi-exclamation-triangle-fill"></i><span><c:out value="${errorMessage}" /></span>
                            </div>
                        </c:if>
                        <form action="${pageContext.request.contextPath}/auth" method="post" autocomplete="off" data-busy-text="Đang lưu...">
                            <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}">
                            <input type="hidden" name="action" value="reset">
                            <input type="hidden" name="token" value="<c:out value='${token}' />">

                            <label for="password" class="form-label">Mật khẩu mới <span class="text-danger">*</span></label>
                            <div class="auth-field mb-3">
                                <input type="password" class="form-control has-toggle" id="password" name="password"
                                       placeholder="Tối thiểu 8 ký tự, có chữ và số" maxlength="72" autocomplete="new-password" required autofocus>
                                <button type="button" class="auth-eye" data-toggle-password="password" aria-label="Hiện hoặc ẩn mật khẩu"><i class="bi bi-eye"></i></button>
                            </div>

                            <label for="confirmPassword" class="form-label">Nhập lại mật khẩu mới <span class="text-danger">*</span></label>
                            <div class="auth-field mb-4">
                                <input type="password" class="form-control" id="confirmPassword" name="confirmPassword"
                                       placeholder="Nhập lại mật khẩu mới" maxlength="72" autocomplete="new-password" required>
                            </div>

                            <button type="submit" class="btn btn-primary w-100 auth-submit">
                                <i class="bi bi-check2-circle"></i> Lưu mật khẩu mới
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
