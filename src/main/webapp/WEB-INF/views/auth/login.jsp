<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="java.time.Year" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="vi">
<head>
    <title>Đăng nhập - CarCare</title>
<%@ include file="/WEB-INF/views/layout/head.jspf" %>
    <link href="${pageContext.request.contextPath}/css/auth.css?v=22" rel="stylesheet">
</head>
<body class="auth-body">
<div class="auth-shell">
    <%@ include file="/WEB-INF/views/layout/auth-cover.jspf" %>

    <div class="auth-panel">
        <%@ include file="/WEB-INF/views/layout/auth-top.jspf" %>

        <main class="auth-main">
            <div class="auth-form">
                <h1 class="auth-title">Chào mừng trở lại</h1>
                <p class="auth-subtitle">Đăng nhập để đặt lịch chăm sóc, theo dõi xe của bạn hoặc quản lý công việc tại xưởng.</p>

                <%-- Chỉ hiện thông báo khi hệ thống thực sự trả về (lỗi đăng nhập hoặc tham số chuyển hướng). --%>
                <c:if test="${not empty errorMessage}">
                    <div class="alert alert-danger" role="alert">
                        <i class="bi bi-exclamation-triangle-fill" aria-hidden="true"></i><span><c:out value="${errorMessage}" /></span>
                    </div>
                </c:if>
                <c:if test="${param.logout == 'success'}">
                    <div class="alert alert-success" role="status">
                        <i class="bi bi-check-circle-fill" aria-hidden="true"></i><span>Bạn đã đăng xuất an toàn.</span>
                    </div>
                </c:if>
                <c:if test="${param.registered == 'success'}">
                    <div class="alert alert-success" role="status">
                        <i class="bi bi-check-circle-fill" aria-hidden="true"></i><span>Đăng ký thành công. Bạn có thể đăng nhập ngay.</span>
                    </div>
                </c:if>
                <c:if test="${param.reset == 'success'}">
                    <div class="alert alert-success" role="status">
                        <i class="bi bi-check-circle-fill" aria-hidden="true"></i><span>Đã đổi mật khẩu. Hãy đăng nhập bằng mật khẩu mới.</span>
                    </div>
                </c:if>

                <form action="${pageContext.request.contextPath}/auth" method="post" autocomplete="on" data-busy-text="Đang đăng nhập...">
                    <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}">

                    <div class="mb-3">
                        <label for="username" class="form-label">Tên đăng nhập hoặc email</label>
                        <div class="auth-field has-icon">
                            <i class="bi bi-person auth-field-icon" aria-hidden="true"></i>
                            <input type="text" class="form-control" id="username" name="username"
                                   placeholder="vd: nguyenvana" autocomplete="username"
                                   value="<c:out value='${username}' />" required autofocus>
                        </div>
                    </div>

                    <div class="mb-4">
                        <div class="auth-label-row">
                            <label for="password" class="form-label">Mật khẩu</label>
                            <a href="${pageContext.request.contextPath}/auth?action=forgot" class="auth-link-sm">Quên mật khẩu?</a>
                        </div>
                        <div class="auth-field has-icon">
                            <i class="bi bi-lock auth-field-icon" aria-hidden="true"></i>
                            <input type="password" class="form-control has-toggle" id="password" name="password"
                                   placeholder="Nhập mật khẩu" autocomplete="current-password" required>
                            <button type="button" class="auth-eye" data-toggle-password="password" aria-label="Hiện hoặc ẩn mật khẩu">
                                <i class="bi bi-eye" aria-hidden="true"></i>
                            </button>
                        </div>
                    </div>

                    <button type="submit" class="btn btn-primary w-100 auth-submit">
                        <i class="bi bi-box-arrow-in-right" aria-hidden="true"></i><span>Đăng nhập</span>
                    </button>
                </form>

                <p class="auth-alt">
                    Chưa có tài khoản?
                    <a href="${pageContext.request.contextPath}/auth?action=register">Đăng ký khách hàng <i class="bi bi-arrow-right" aria-hidden="true"></i></a>
                </p>
            </div>
        </main>

        <p class="auth-foot">&copy; ${Year.now().value} CarCare · Rửa xe, chăm sóc và bảo dưỡng</p>
    </div>
</div>
<script src="${pageContext.request.contextPath}/js/auth.js?v=10" defer></script>
</body>
</html>
