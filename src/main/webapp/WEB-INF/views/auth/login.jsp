<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="java.time.Year" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Đăng nhập hệ thống - CarCareBooking</title>
    <!-- Google Fonts: Be Vietnam Pro -->
    <link rel="preconnect" href="https://fonts.googleapis.com">
    <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
    <link href="https://fonts.googleapis.com/css2?family=Be+Vietnam+Pro:wght@400;500;600;700&display=swap" rel="stylesheet">
    <!-- Bootstrap 5 CSS -->
    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.min.css" rel="stylesheet">
    <!-- Bootstrap Icons -->
    <link href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.min.css" rel="stylesheet">
    <!-- Auth Layout CSS -->
    <link href="${pageContext.request.contextPath}/assets/css/auth.css?v=5" rel="stylesheet">
</head>
<body class="auth-body">

<div class="auth-split-wrapper">
    <!-- CỘT TRÁI: Automotive Showcase Brand (52% chiều rộng) -->
    <div class="auth-col-showcase" style="background: #0F172A !important; color: #FFFFFF !important;">
        <!-- Logo & Thương hiệu -->
        <div>
            <a href="${pageContext.request.contextPath}/home" class="auth-brand-logo text-decoration-none">
                <span class="auth-logo-badge">
                    <i class="bi bi-car-front-fill fs-4 text-white"></i>
                </span>
                <span class="auth-brand-name text-white">CarCare<span style="color: #60A5FA;">Booking</span></span>
            </a>
        </div>

        <!-- Nội dung giới thiệu & Đồ họa xe -->
        <div class="auth-showcase-content">
            <h1 class="auth-showcase-title text-white">Giải pháp Chăm sóc &amp; Quản lý Xưởng Xe Toàn diện</h1>
            <p class="auth-showcase-desc text-white-50">
                Hệ thống chuẩn hóa toàn diện quy trình tiếp nhận xe, điều phối khoang thông minh và mang lại trải nghiệm đặt lịch nhanh chóng cho mọi khách hàng.
            </p>

            <div class="auth-features-list">
                <div class="auth-feature-item">
                    <div class="auth-feature-icon">
                        <i class="bi bi-calendar2-check-fill"></i>
                    </div>
                    <div>
                        <div class="auth-feature-text-title text-white">Đặt lịch &amp; Nhắc hẹn tự động</div>
                        <div class="auth-feature-text-sub text-white-50">Tiết kiệm thời gian chờ đợi cho khách hàng</div>
                    </div>
                </div>

                <div class="auth-feature-item">
                    <div class="auth-feature-icon">
                        <i class="bi bi-diagram-3-fill"></i>
                    </div>
                    <div>
                        <div class="auth-feature-text-title text-white">Điều phối khoang &amp; Kỹ thuật viên</div>
                        <div class="auth-feature-text-sub text-white-50">Theo dõi công suất và điều phối khoang dịch vụ</div>
                    </div>
                </div>

                <div class="auth-feature-item">
                    <div class="auth-feature-icon">
                        <i class="bi bi-shield-check"></i>
                    </div>
                    <div>
                        <div class="auth-feature-text-title text-white">Minh bạch dịch vụ &amp; Thanh toán</div>
                        <div class="auth-feature-text-sub text-white-50">Theo dõi tiến độ, chi phí và báo cáo tức thì</div>
                    </div>
                </div>
            </div>
        </div>

        <!-- Chân trang thương hiệu -->
        <div class="auth-showcase-footer text-white-50">
            &copy; ${Year.now().value} CarCareBooking Enterprise Platform.
        </div>
    </div>

    <!-- CỘT PHẢI: Form Đăng nhập Căn giữa (48% chiều rộng) -->
    <div class="auth-col-form">
        <div class="auth-form-container">
            <div class="mb-4">
                <h2 class="auth-form-title">Đăng nhập</h2>
                <p class="auth-form-subtitle mb-0">Truy cập vào tài khoản để quản lý hoặc đặt lịch dịch vụ</p>
            </div>

            <!-- Thông báo kết quả và lỗi -->
            <c:if test="${not empty errorMessage}">
                <div class="alert alert-danger d-flex align-items-center py-2 px-3 mb-3 rounded-3" role="alert">
                    <i class="bi bi-exclamation-triangle-fill me-2 fs-5 flex-shrink-0"></i>
                    <div class="small"><c:out value="${errorMessage}" /></div>
                </div>
            </c:if>

            <c:if test="${param.logout == 'success'}">
                <div class="alert alert-success d-flex align-items-center py-2 px-3 mb-3 rounded-3" role="alert">
                    <i class="bi bi-check-circle-fill me-2 fs-5 flex-shrink-0 text-success"></i>
                    <div class="small">Đăng xuất thành công. Phiên làm việc đã kết thúc an toàn.</div>
                </div>
            </c:if>

            <c:if test="${param.registered == 'success'}">
                <div class="alert alert-success d-flex align-items-center py-2 px-3 mb-3 rounded-3" role="alert">
                    <i class="bi bi-check-circle-fill me-2 fs-5 flex-shrink-0 text-success"></i>
                    <div class="small">Đăng ký thành công! Bạn có thể đăng nhập ngay bây giờ.</div>
                </div>
            </c:if>

            <c:if test="${param.reset == 'success'}">
                <div class="alert alert-success d-flex align-items-center py-2 px-3 mb-3 rounded-3" role="alert">
                    <i class="bi bi-check-circle-fill me-2 fs-5 flex-shrink-0 text-success"></i>
                    <div class="small">Đặt lại mật khẩu thành công! Vui lòng đăng nhập bằng mật khẩu mới.</div>
                </div>
            </c:if>

            <!-- Biểu mẫu đăng nhập -->
            <form action="${pageContext.request.contextPath}/auth" method="post" id="loginForm" autocomplete="on">
                <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}">
                <div class="mb-3">
                    <label for="username" class="auth-form-label">Tên đăng nhập hoặc Email</label>
                    <div class="auth-input-group">
                        <i class="bi bi-person auth-input-icon"></i>
                        <input type="text" class="auth-input" id="username" name="username"
                               placeholder="Nhập tên tài khoản hoặc email" autocomplete="username"
                               value="<c:out value='${username}' />" required autofocus>
                    </div>
                </div>

                <div class="mb-3">
                    <div class="d-flex justify-content-between align-items-center mb-1">
                        <label for="password" class="auth-form-label mb-0">Mật khẩu</label>
                        <a href="${pageContext.request.contextPath}/auth?action=forgot" class="auth-link small fw-normal">Quên mật khẩu?</a>
                    </div>
                    <div class="auth-input-group">
                        <i class="bi bi-lock auth-input-icon"></i>
                        <input type="password" class="auth-input has-toggle" id="password" name="password"
                               placeholder="Nhập mật khẩu" autocomplete="current-password" required>
                        <button type="button" class="auth-password-toggle" id="togglePassword" aria-label="Hiện hoặc ẩn mật khẩu">
                            <i class="bi bi-eye" id="togglePasswordIcon"></i>
                        </button>
                    </div>
                </div>

                <div class="d-grid mt-4">
                    <button type="submit" class="auth-btn-submit" id="loginButton">
                        <i class="bi bi-box-arrow-in-right me-1"></i> Đăng nhập hệ thống
                    </button>
                </div>
            </form>

            <div class="text-center mt-4 pt-2">
                <span class="small text-muted">Chưa có tài khoản khách hàng? </span>
                <a href="${pageContext.request.contextPath}/auth?action=register" class="auth-link small">Đăng ký ngay</a>
            </div>
        </div>
    </div>
</div>

<script>
// Hiện / ẩn mật khẩu
document.getElementById('togglePassword').addEventListener('click', function () {
    var input = document.getElementById('password');
    var icon = document.getElementById('togglePasswordIcon');
    var show = input.type === 'password';
    input.type = show ? 'text' : 'password';
    icon.className = show ? 'bi bi-eye-slash' : 'bi bi-eye';
});

// Chống bấm gửi lặp nhiều lần
document.getElementById('loginForm').addEventListener('submit', function () {
    var btn = document.getElementById('loginButton');
    btn.disabled = true;
    btn.innerHTML = '<span class="spinner-border spinner-border-sm me-2"></span>Đang xác thực...';
});
</script>

<!-- Bootstrap 5 Bundle JS -->
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/js/bootstrap.bundle.min.js"></script>
</body>
</html>