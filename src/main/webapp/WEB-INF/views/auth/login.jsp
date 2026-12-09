<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="java.time.Year" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="vi">
<head>
    <title>Đăng nhập - CarCare</title>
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
                <h1 class="auth-title">Chào mừng trở lại</h1>
                <p class="auth-subtitle">Đăng nhập để đặt lịch, theo dõi xe hoặc vào không gian làm việc của xưởng.</p>

                <c:if test="${not empty errorMessage}">
                    <div class="alert alert-danger d-flex gap-2 align-items-start small" role="alert">
                        <i class="bi bi-exclamation-triangle-fill"></i><span><c:out value="${errorMessage}" /></span>
                    </div>
                </c:if>
                <c:if test="${param.logout == 'success'}">
                    <div class="alert alert-success d-flex gap-2 align-items-start small" role="status">
                        <i class="bi bi-check-circle-fill"></i><span>Bạn đã đăng xuất an toàn.</span>
                    </div>
                </c:if>
                <c:if test="${param.registered == 'success'}">
                    <div class="alert alert-success d-flex gap-2 align-items-start small" role="status">
                        <i class="bi bi-check-circle-fill"></i><span>Đăng ký thành công. Bạn có thể đăng nhập ngay.</span>
                    </div>
                </c:if>
                <c:if test="${param.reset == 'success'}">
                    <div class="alert alert-success d-flex gap-2 align-items-start small" role="status">
                        <i class="bi bi-check-circle-fill"></i><span>Đã đổi mật khẩu. Hãy đăng nhập bằng mật khẩu mới.</span>
                    </div>
                </c:if>

                <form action="${pageContext.request.contextPath}/auth" method="post" autocomplete="on" data-busy-text="Đang đăng nhập...">
                    <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}">

                    <div class="mb-3">
                        <label for="username" class="form-label">Tên đăng nhập hoặc email</label>
                        <div class="auth-field">
                            <input type="text" class="form-control" id="username" name="username"
                                   placeholder="vd: nguyenvana" autocomplete="username"
                                   value="<c:out value='${username}' />" required autofocus>
                        </div>
                    </div>

                    <div class="mb-4">
                        <div class="d-flex justify-content-between align-items-baseline">
                            <label for="password" class="form-label">Mật khẩu</label>
                            <a href="${pageContext.request.contextPath}/auth?action=forgot" class="small">Quên mật khẩu?</a>
                        </div>
                        <div class="auth-field">
                            <input type="password" class="form-control has-toggle" id="password" name="password"
                                   placeholder="Nhập mật khẩu" autocomplete="current-password" required>
                            <button type="button" class="auth-eye" data-toggle-password="password" aria-label="Hiện hoặc ẩn mật khẩu">
                                <i class="bi bi-eye"></i>
                            </button>
                        </div>
                    </div>

                    <button type="submit" class="btn btn-primary w-100 auth-submit">
                        Đăng nhập
                    </button>
                </form>

                <p class="text-center small text-muted mt-4 mb-0">
                    Chưa có tài khoản?
                    <a href="${pageContext.request.contextPath}/auth?action=register" class="fw-semibold">Đăng ký khách hàng</a>
                </p>
            </div>
        </main>

        <p class="auth-foot mb-0">&copy; ${Year.now().value} CarCare · Rửa xe, chăm sóc và bảo dưỡng</p>
    </div>
</div>
<script src="${pageContext.request.contextPath}/js/auth.js?v=10" defer></script>
</body>
</html>
