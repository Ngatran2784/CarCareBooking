<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Quên mật khẩu - CarCareBooking</title>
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
            <i class="bi bi-shield-lock-fill fs-4"></i>
        </div>
        <h4 class="fw-bold mb-1 text-dark">Khôi phục mật khẩu</h4>
        <p class="text-muted small mb-0">Hệ thống CarCareBooking sẽ tạo liên kết khôi phục an toàn</p>
    </div>

    <div class="p-4">
        <c:if test="${not empty errorMessage}">
            <div class="alert alert-danger d-flex align-items-center py-2 px-3 mb-3 rounded-3" role="alert">
                <i class="bi bi-exclamation-triangle-fill me-2 fs-5 flex-shrink-0"></i>
                <div class="small"><c:out value="${errorMessage}" /></div>
            </div>
        </c:if>

        <c:choose>
            <c:when test="${sent}">
                <div class="alert alert-success d-flex align-items-start py-3 px-3 mb-3 rounded-3" role="alert">
                    <i class="bi bi-check-circle-fill me-2 fs-5 flex-shrink-0 text-success"></i>
                    <div class="small">
                        Nếu email tồn tại trong hệ thống, liên kết đặt lại mật khẩu đã được tạo. Vui lòng kiểm tra hộp thư.
                    </div>
                </div>
                <c:if test="${not empty resetLink}">
                    <div class="p-3 bg-light rounded border mb-3 small">
                        <span class="text-muted d-block mb-1"><i class="bi bi-terminal me-1"></i>Liên kết trực tiếp:</span>
                        <a href="<c:out value='${resetLink}' />" class="text-break fw-semibold"><c:out value="${resetLink}" /></a>
                    </div>
                </c:if>
            </c:when>
            <c:otherwise>
                <form action="${pageContext.request.contextPath}/auth" method="post">
                    <input type="hidden" name="action" value="forgot">
                    <div class="mb-3">
                        <label for="email" class="form-label fw-semibold text-dark">Địa chỉ Email đã đăng ký</label>
                        <div class="input-group">
                            <span class="input-group-text"><i class="bi bi-envelope"></i></span>
                            <input type="email" class="form-control" id="email" name="email"
                                   placeholder="email@example.com" maxlength="100" required autofocus>
                        </div>
                        <div class="form-text small">Hệ thống sẽ gửi mã xác thực tới email này.</div>
                    </div>
                    <div class="d-grid mt-4">
                        <button type="submit" class="btn btn-primary py-2 fw-semibold" style="height: 46px; background-color: #2563EB;">
                            <i class="bi bi-send me-1"></i> Gửi yêu cầu đặt lại mật khẩu
                        </button>
                    </div>
                </form>
            </c:otherwise>
        </c:choose>

        <div class="text-center mt-3 pt-3 border-top">
            <a href="${pageContext.request.contextPath}/auth?action=login" class="small text-decoration-none fw-semibold" style="color: #2563EB;">
                <i class="bi bi-arrow-left me-1"></i>Quay lại màn hình đăng nhập
            </a>
        </div>
    </div>
</div>

<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/js/bootstrap.bundle.min.js"></script>
</body>
</html>