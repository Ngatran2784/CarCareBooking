<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Đặt lại mật khẩu - CarCareBooking</title>
    <!-- Google Fonts: Be Vietnam Pro -->
    <link rel="preconnect" href="https://fonts.googleapis.com">
    <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
    <link href="https://fonts.googleapis.com/css2?family=Be+Vietnam+Pro:wght@400;500;600;700&display=swap" rel="stylesheet">
    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.min.css" rel="stylesheet">
    <link href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.min.css" rel="stylesheet">
    <link href="${pageContext.request.contextPath}/assets/css/style.css?v=2.2" rel="stylesheet">
    <link href="${pageContext.request.contextPath}/assets/css/auth.css?v=2.2" rel="stylesheet">
</head>
<body class="auth-page" style="background: linear-gradient(135deg, #0F172A 0%, #1E293B 100%) !important; min-height: 100vh; display: flex; align-items: center; justify-content: center; padding: 2rem 1rem;">

<div class="card shadow-lg border-0" style="max-width: 460px; width: 100%; border-radius: 16px; overflow: hidden; background: #FFFFFF;">
    <div class="p-4 text-center border-bottom bg-light">
        <div class="d-inline-flex align-items-center justify-content-center brand-icon-wrapper mb-2" style="width: 48px; height: 48px; border-radius: 12px; background: #2563EB; color: #FFFFFF;">
            <i class="bi bi-key-fill fs-4"></i>
        </div>
        <h4 class="fw-bold mb-1 text-dark">Thiết lập mật khẩu mới</h4>
        <p class="text-muted small mb-0">Nhập mật khẩu an toàn mới cho tài khoản của bạn</p>
    </div>

    <div class="p-4">
        <c:choose>
            <c:when test="${tokenInvalid}">
                <div class="alert alert-danger d-flex align-items-center py-2 px-3 mb-3 rounded-3" role="alert">
                    <i class="bi bi-x-circle-fill me-2 fs-5 flex-shrink-0"></i>
                    <div class="small">Liên kết đặt lại mật khẩu không hợp lệ, đã được sử dụng hoặc đã hết hạn.</div>
                </div>
                <div class="d-grid">
                    <a href="${pageContext.request.contextPath}/auth?action=forgot" class="btn btn-primary fw-semibold" style="height: 46px; background-color: #2563EB;">
                        <i class="bi bi-arrow-repeat me-1"></i> Yêu cầu liên kết mới
                    </a>
                </div>
            </c:when>
            <c:otherwise>
                <c:if test="${not empty errorMessage}">
                    <div class="alert alert-danger d-flex align-items-center py-2 px-3 mb-3 rounded-3" role="alert">
                        <i class="bi bi-exclamation-triangle-fill me-2 fs-5 flex-shrink-0"></i>
                        <div class="small"><c:out value="${errorMessage}" /></div>
                    </div>
                </c:if>
                <form action="${pageContext.request.contextPath}/auth" method="post" autocomplete="off">
                    <input type="hidden" name="action" value="reset">
                    <input type="hidden" name="token" value="<c:out value='${token}' />">
                    <div class="mb-3">
                        <label for="password" class="form-label fw-semibold text-dark">Mật khẩu mới <span class="text-danger">*</span></label>
                        <input type="password" class="form-control" id="password" name="password"
                               placeholder="Tối thiểu 8 ký tự, có chữ và số" maxlength="72" required autofocus style="height: 46px;">
                    </div>
                    <div class="mb-3">
                        <label for="confirmPassword" class="form-label fw-semibold text-dark">Xác nhận mật khẩu mới <span class="text-danger">*</span></label>
                        <input type="password" class="form-control" id="confirmPassword" name="confirmPassword"
                               placeholder="Nhập lại mật khẩu mới" maxlength="72" required style="height: 46px;">
                    </div>
                    <div class="d-grid mt-4">
                        <button type="submit" class="btn btn-primary py-2 fw-semibold" style="height: 46px; background-color: #2563EB;">
                            <i class="bi bi-check2-circle me-1"></i> Lưu mật khẩu mới
                        </button>
                    </div>
                </form>
            </c:otherwise>
        </c:choose>

        <div class="text-center mt-3 pt-3 border-top">
            <a href="${pageContext.request.contextPath}/auth?action=login" class="small text-decoration-none fw-semibold" style="color: #2563EB;">
                <i class="bi bi-arrow-left me-1"></i>Quay lại đăng nhập
            </a>
        </div>
    </div>
</div>

<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/js/bootstrap.bundle.min.js"></script>
</body>
</html>