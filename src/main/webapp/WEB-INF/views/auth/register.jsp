<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="java.time.Year" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="vi">
<head>
    <title>Đăng ký tài khoản - CarCare</title>
<%@ include file="/WEB-INF/views/layout/head.jspf" %>
    <link href="${pageContext.request.contextPath}/css/auth.css?v=20" rel="stylesheet">
</head>
<body class="auth-body">
<div class="auth-shell">
    <%@ include file="/WEB-INF/views/layout/auth-cover.jspf" %>

    <div class="auth-panel">
        <%@ include file="/WEB-INF/views/layout/auth-top.jspf" %>

        <main class="auth-main">
            <div class="auth-form is-wide">
                <h1 class="auth-title">Tạo tài khoản khách hàng</h1>
                <p class="auth-subtitle">Lưu xe của bạn, đặt lịch nhanh hơn và xem lại mọi lần chăm sóc.</p>

                <c:if test="${not empty errorMessage}">
                    <div class="alert alert-danger d-flex gap-2 align-items-start small" role="alert">
                        <i class="bi bi-exclamation-triangle-fill"></i><span><c:out value="${errorMessage}" /></span>
                    </div>
                </c:if>

                <form action="${pageContext.request.contextPath}/auth" method="post" autocomplete="off" novalidate data-busy-text="Đang tạo tài khoản...">
                    <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}">
                    <input type="hidden" name="action" value="register">

                    <div class="row g-3">
                        <div class="col-12">
                            <label for="fullName" class="form-label">Họ và tên <span class="text-danger">*</span></label>
                            <div class="auth-field">
                                <input type="text" class="form-control ${not empty errors.fullName ? 'is-invalid' : ''}" id="fullName" name="fullName"
                                       placeholder="Nguyễn Văn A" maxlength="100" value="<c:out value='${fullName}' />" required>
                            </div>
                            <c:if test="${not empty errors.fullName}"><div class="text-danger small mt-1"><c:out value="${errors.fullName}" /></div></c:if>
                        </div>

                        <div class="col-md-6">
                            <label for="username" class="form-label">Tên đăng nhập <span class="text-danger">*</span></label>
                            <div class="auth-field">
                                <input type="text" class="form-control ${not empty errors.username ? 'is-invalid' : ''}" id="username" name="username"
                                       placeholder="nguyenvana" maxlength="30" value="<c:out value='${username}' />" required>
                            </div>
                            <c:if test="${not empty errors.username}"><div class="text-danger small mt-1"><c:out value="${errors.username}" /></div></c:if>
                        </div>

                        <div class="col-md-6">
                            <label for="phone" class="form-label">Số điện thoại <span class="text-danger">*</span></label>
                            <div class="auth-field">
                                <input type="tel" class="form-control ${not empty errors.phone ? 'is-invalid' : ''}" id="phone" name="phone"
                                       placeholder="0901234567" maxlength="11" inputmode="numeric" value="<c:out value='${phone}' />" required>
                            </div>
                            <c:if test="${not empty errors.phone}"><div class="text-danger small mt-1"><c:out value="${errors.phone}" /></div></c:if>
                        </div>

                        <div class="col-12">
                            <label for="email" class="form-label">Email <span class="text-danger">*</span></label>
                            <div class="auth-field">
                                <input type="email" class="form-control ${not empty errors.email ? 'is-invalid' : ''}" id="email" name="email"
                                       placeholder="email@example.com" maxlength="100" value="<c:out value='${email}' />" required>
                            </div>
                            <c:if test="${not empty errors.email}"><div class="text-danger small mt-1"><c:out value="${errors.email}" /></div></c:if>
                        </div>

                        <div class="col-md-6">
                            <label for="password" class="form-label">Mật khẩu <span class="text-danger">*</span></label>
                            <div class="auth-field">
                                <input type="password" class="form-control has-toggle ${not empty errors.password ? 'is-invalid' : ''}" id="password" name="password"
                                       placeholder="Tối thiểu 8 ký tự" maxlength="72" autocomplete="new-password" required>
                                <button type="button" class="auth-eye" data-toggle-password="password" aria-label="Hiện hoặc ẩn mật khẩu"><i class="bi bi-eye"></i></button>
                            </div>
                            <c:if test="${not empty errors.password}"><div class="text-danger small mt-1"><c:out value="${errors.password}" /></div></c:if>
                        </div>

                        <div class="col-md-6">
                            <label for="confirmPassword" class="form-label">Nhập lại mật khẩu <span class="text-danger">*</span></label>
                            <div class="auth-field">
                                <input type="password" class="form-control ${not empty errors.confirmPassword ? 'is-invalid' : ''}" id="confirmPassword" name="confirmPassword"
                                       placeholder="Nhập lại mật khẩu" maxlength="72" autocomplete="new-password" required>
                            </div>
                            <c:if test="${not empty errors.confirmPassword}"><div class="text-danger small mt-1"><c:out value="${errors.confirmPassword}" /></div></c:if>
                        </div>
                        <div class="col-12 form-text mt-1">Mật khẩu gồm ít nhất 8 ký tự, có cả chữ và số.</div>
                    </div>

                    <button type="submit" class="btn btn-primary w-100 auth-submit mt-4">
                        Tạo tài khoản
                    </button>
                </form>

                <p class="text-center small text-muted mt-4 mb-0">
                    Đã có tài khoản?
                    <a href="${pageContext.request.contextPath}/auth?action=login" class="fw-semibold">Đăng nhập</a>
                </p>
            </div>
        </main>

        <p class="auth-foot mb-0">&copy; ${Year.now().value} CarCare · Rửa xe, chăm sóc và bảo dưỡng</p>
    </div>
</div>
<script src="${pageContext.request.contextPath}/js/auth.js?v=10" defer></script>
</body>
</html>
