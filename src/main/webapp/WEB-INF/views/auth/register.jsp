<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Đăng ký tài khoản - CarCareBooking</title>
    <!-- Google Fonts: Be Vietnam Pro -->
    <link rel="preconnect" href="https://fonts.googleapis.com">
    <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
    <link href="https://fonts.googleapis.com/css2?family=Be+Vietnam+Pro:wght@400;500;600;700&display=swap" rel="stylesheet">
    <!-- Bootstrap 5 CSS -->
    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.min.css" rel="stylesheet">
    <!-- Bootstrap Icons -->
    <link href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.min.css" rel="stylesheet">
    <!-- Auth Layout CSS -->
    <link href="${pageContext.request.contextPath}/assets/css/auth.css?v=2.2" rel="stylesheet">
    <style>
        body.auth-body {
            margin: 0;
            padding: 0;
            background-color: #FFFFFF;
            font-family: 'Be Vietnam Pro', system-ui, -apple-system, sans-serif;
            color: #0F172A;
            overflow-x: hidden;
        }
        .auth-split-wrapper {
            display: flex;
            min-height: 100vh;
            width: 100%;
        }
        .auth-col-showcase {
            flex: 0 0 46%;
            max-width: 46%;
            background: linear-gradient(145deg, #0B1120 0%, #0F172A 50%, #1E3A8A 100%) !important;
            color: #FFFFFF !important;
            padding: 3.5rem 3rem;
            display: flex;
            flex-direction: column;
            justify-content: space-between;
            position: relative;
            overflow: hidden;
        }
        .auth-col-form {
            flex: 1;
            display: flex;
            align-items: center;
            justify-content: center;
            padding: 2.5rem 2rem;
            background-color: #FFFFFF !important;
        }
        .auth-register-container {
            width: 100%;
            max-width: 520px;
        }
        @media (max-width: 991.98px) {
            .auth-split-wrapper {
                flex-direction: column;
            }
            .auth-col-showcase {
                flex: 0 0 auto;
                max-width: 100%;
                padding: 2.5rem 1.75rem;
            }
            .auth-col-showcase .auth-features-list,
            .auth-col-showcase .auth-showcase-footer {
                display: none;
            }
            .auth-col-form {
                flex: 1 0 auto;
                padding: 2rem 1.25rem;
            }
        }
    </style>
</head>
<body class="auth-body">

<div class="auth-split-wrapper">
    <!-- CỘT TRÁI: Automotive Showcase Brand -->
    <div class="auth-col-showcase" style="background: #0F172A !important; color: #FFFFFF !important;">
        <!-- Logo thương hiệu -->
        <div>
            <a href="${pageContext.request.contextPath}/home" class="auth-brand-logo text-decoration-none">
                <span class="auth-logo-badge">
                    <i class="bi bi-car-front-fill fs-4 text-white"></i>
                </span>
                <span class="auth-brand-name text-white">CarCare<span style="color: #60A5FA;">Booking</span></span>
            </a>
        </div>

        <!-- Nội dung giới thiệu -->
        <div class="auth-showcase-content">
            <h1 class="auth-showcase-title text-white">Gia nhập Hệ thống Chăm sóc Xe Chuyên nghiệp</h1>
            <p class="auth-showcase-desc text-white-50">
                Tạo tài khoản khách hàng chỉ trong 1 phút để quản lý phương tiện, nhận thông báo nhắc lịch và theo dõi tiến độ chăm sóc xe theo thời gian thực.
            </p>

            <div class="auth-features-list">
                <div class="auth-feature-item">
                    <div class="auth-feature-icon">
                        <i class="bi bi-clock-history"></i>
                    </div>
                    <div>
                        <div class="auth-feature-text-title text-white">Lịch sử bảo dưỡng chi tiết</div>
                        <div class="auth-feature-text-sub text-white-50">Lưu trữ toàn bộ hồ sơ từng lần chăm sóc xe</div>
                    </div>
                </div>

                <div class="auth-feature-item">
                    <div class="auth-feature-icon">
                        <i class="bi bi-award-fill"></i>
                    </div>
                    <div>
                        <div class="auth-feature-text-title text-white">Tích điểm hội viên tự động</div>
                        <div class="auth-feature-text-sub text-white-50">Nâng hạng thẻ và nhận nhiều ưu đãi định kỳ</div>
                    </div>
                </div>

                <div class="auth-feature-item">
                    <div class="auth-feature-icon">
                        <i class="bi bi-shield-check"></i>
                    </div>
                    <div>
                        <div class="auth-feature-text-title text-white">Quy trình nghiệm thu chuẩn hóa</div>
                        <div class="auth-feature-text-sub text-white-50">Biên bản bàn giao và hình ảnh hiện trạng xe rõ ràng</div>
                    </div>
                </div>
            </div>
        </div>

        <!-- Chân trang -->
        <div class="auth-showcase-footer text-white-50">
            &copy; <%= java.time.Year.now().getValue() %> CarCareBooking Enterprise Platform.
        </div>
    </div>

    <!-- CỘT PHẢI: Form Đăng ký -->
    <div class="auth-col-form">
        <div class="auth-register-container">
            <div class="mb-3">
                <h2 class="auth-form-title">Đăng ký tài khoản</h2>
                <p class="auth-form-subtitle mb-0">Điền thông tin để đăng ký thành viên khách hàng mới</p>
            </div>

            <c:if test="${not empty errorMessage}">
                <div class="alert alert-danger d-flex align-items-center py-2 px-3 mb-3 rounded-3" role="alert">
                    <i class="bi bi-exclamation-triangle-fill me-2 fs-5 flex-shrink-0"></i>
                    <div class="small"><c:out value="${errorMessage}" /></div>
                </div>
            </c:if>

            <form action="${pageContext.request.contextPath}/auth" method="post" autocomplete="off" novalidate id="registerForm">
                <input type="hidden" name="action" value="register">

                <div class="mb-3">
                    <label for="fullName" class="auth-form-label">Họ và tên <span class="text-danger">*</span></label>
                    <div class="auth-input-group mb-0">
                        <i class="bi bi-person auth-input-icon"></i>
                        <input type="text" class="auth-input ${not empty errors.fullName ? 'is-invalid' : ''}" id="fullName" name="fullName"
                               placeholder="Nguyễn Văn A" maxlength="100" value="<c:out value='${fullName}' />" required>
                    </div>
                    <c:if test="${not empty errors.fullName}">
                        <div class="text-danger small mt-1"><c:out value="${errors.fullName}" /></div>
                    </c:if>
                </div>

                <div class="row g-2 mb-3">
                    <div class="col-md-6">
                        <label for="username" class="auth-form-label">Tên đăng nhập <span class="text-danger">*</span></label>
                        <div class="auth-input-group mb-0">
                            <i class="bi bi-person-badge auth-input-icon"></i>
                            <input type="text" class="auth-input ${not empty errors.username ? 'is-invalid' : ''}" id="username" name="username"
                                   placeholder="nguyenvana" maxlength="30" value="<c:out value='${username}' />" required>
                        </div>
                        <c:if test="${not empty errors.username}">
                            <div class="text-danger small mt-1"><c:out value="${errors.username}" /></div>
                        </c:if>
                    </div>
                    <div class="col-md-6">
                        <label for="phone" class="auth-form-label">Số điện thoại <span class="text-danger">*</span></label>
                        <div class="auth-input-group mb-0">
                            <i class="bi bi-telephone auth-input-icon"></i>
                            <input type="text" class="auth-input ${not empty errors.phone ? 'is-invalid' : ''}" id="phone" name="phone"
                                   placeholder="0901234567" maxlength="11" value="<c:out value='${phone}' />" required>
                        </div>
                        <c:if test="${not empty errors.phone}">
                            <div class="text-danger small mt-1"><c:out value="${errors.phone}" /></div>
                        </c:if>
                    </div>
                </div>

                <div class="mb-3">
                    <label for="email" class="auth-form-label">Địa chỉ Email <span class="text-danger">*</span></label>
                    <div class="auth-input-group mb-0">
                        <i class="bi bi-envelope auth-input-icon"></i>
                        <input type="email" class="auth-input ${not empty errors.email ? 'is-invalid' : ''}" id="email" name="email"
                               placeholder="email@example.com" maxlength="100" value="<c:out value='${email}' />" required>
                    </div>
                    <c:if test="${not empty errors.email}">
                        <div class="text-danger small mt-1"><c:out value="${errors.email}" /></div>
                    </c:if>
                </div>

                <div class="row g-2 mb-3">
                    <div class="col-md-6">
                        <label for="password" class="auth-form-label">Mật khẩu <span class="text-danger">*</span></label>
                        <div class="auth-input-group mb-0">
                            <i class="bi bi-lock auth-input-icon"></i>
                            <input type="password" class="auth-input ${not empty errors.password ? 'is-invalid' : ''}" id="password" name="password"
                                   placeholder="Tối thiểu 8 ký tự" maxlength="72" required>
                        </div>
                        <c:if test="${not empty errors.password}">
                            <div class="text-danger small mt-1"><c:out value="${errors.password}" /></div>
                        </c:if>
                    </div>
                    <div class="col-md-6">
                        <label for="confirmPassword" class="auth-form-label">Xác nhận mật khẩu <span class="text-danger">*</span></label>
                        <div class="auth-input-group mb-0">
                            <i class="bi bi-shield-check auth-input-icon"></i>
                            <input type="password" class="auth-input ${not empty errors.confirmPassword ? 'is-invalid' : ''}" id="confirmPassword" name="confirmPassword"
                                   placeholder="Nhập lại mật khẩu" maxlength="72" required>
                        </div>
                        <c:if test="${not empty errors.confirmPassword}">
                            <div class="text-danger small mt-1"><c:out value="${errors.confirmPassword}" /></div>
                        </c:if>
                    </div>
                </div>

                <div class="d-grid mt-4">
                    <button type="submit" class="auth-btn-submit" id="registerBtn">
                        <i class="bi bi-check2-circle me-1"></i> Hoàn tất đăng ký
                    </button>
                </div>
            </form>

            <div class="text-center mt-3 pt-2">
                <span class="small text-muted">Đã có tài khoản? </span>
                <a href="${pageContext.request.contextPath}/auth?action=login" class="auth-link small">Đăng nhập ngay</a>
            </div>
        </div>
    </div>
</div>

<!-- Bootstrap 5 Bundle JS -->
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/js/bootstrap.bundle.min.js"></script>
</body>
</html>