<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Bảng điều khiển - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<c:set var="ctx" value="${pageContext.request.contextPath}" />
<c:set var="role" value="${empty dashboardRole ? 'CUSTOMER' : dashboardRole}" />
<c:set var="isShopWide" value="${role == 'ADMIN' || role == 'MANAGER' || role == 'RECEPTIONIST'}" />

<main class="content-wrapper">
    <div class="container-fluid ${isCustomer ? 'px-md-4 py-3' : ''}">

        <!-- Cảnh báo kết nối CSDL nếu chưa kết nối -->
        <c:if test="${dbConnected == false}">
            <div class="alert alert-warning d-flex align-items-center gap-2 mb-4" role="alert">
                <i class="bi bi-database-exclamation fs-5 flex-shrink-0"></i>
                <div class="small">
                    Chưa kết nối được cơ sở dữ liệu nên các số liệu đang tạm thời hiển thị bằng 0.
                    Vui lòng kiểm tra MySQL (cổng 3306) và file <code>db.properties</code>.
                </div>
            </div>
        </c:if>

        <c:choose>
            <%-- =============================================================
                 1. GIAO DIỆN KHÁCH HÀNG (CUSTOMER PORTAL)
                 ============================================================= --%>
            <c:when test="${role == 'CUSTOMER'}">
                <!-- Hero Banner Khách hàng -->
                <div class="customer-hero mb-4" style="background: linear-gradient(135deg, #0F172A 0%, #1E3A8A 50%, #2563EB 100%) !important; color: #FFFFFF !important;">
                    <div class="row align-items-center position-relative" style="z-index: 2;">
                        <div class="col-lg-8">
                            <span class="badge bg-white bg-opacity-20 text-white border border-white border-opacity-25 mb-3 px-3 py-1">
                                <i class="bi bi-star-fill text-warning me-1"></i> Dịch vụ Chăm sóc Ô tô Tiêu chuẩn Cao cấp
                            </span>
                            <h2 class="display-6 fw-bold text-white mb-2">Xin chào, <c:out value="${sessionScope.currentUser.fullName}" />!</h2>
                            <p class="text-white-50 lead fs-6 mb-4" style="max-width: 600px;">
                                Đặt lịch chăm sóc xe trực tuyến nhanh chóng, theo dõi trạng thái thi công tại xưởng và lịch sử bảo dưỡng phương tiện của bạn.
                            </p>
                            <div class="d-flex flex-wrap gap-2">
                                <a href="${ctx}/bookings" class="btn btn-light btn-lg fw-bold text-primary shadow-sm">
                                    <i class="bi bi-calendar2-plus-fill me-1"></i> Đặt lịch hẹn ngay
                                </a>
                                <a href="${ctx}/services" class="btn btn-outline-light btn-lg fw-semibold">
                                    <i class="bi bi-card-checklist me-1"></i> Bảng giá dịch vụ
                                </a>
                                <a href="${ctx}/vehicles" class="btn btn-outline-light btn-lg fw-semibold">
                                    <i class="bi bi-car-front me-1"></i> Xe của tôi
                                </a>
                            </div>
                        </div>
                    </div>
                </div>

                <!-- Thẻ chỉ số cá nhân của Khách hàng -->
                <div class="row g-3 mb-4">
                    <div class="col-6 col-lg-3">
                        <div class="stat-card">
                            <div class="d-flex justify-content-between align-items-center">
                                <div>
                                    <div class="stat-title">Tổng lịch hẹn</div>
                                    <div class="stat-value"><c:out value="${stats.myTotal != null ? stats.myTotal : 0}" /></div>
                                    <div class="stat-desc">Đã đặt từ trước đến nay</div>
                                </div>
                                <div class="stat-icon bg-primary-subtle text-primary">
                                    <i class="bi bi-calendar-check"></i>
                                </div>
                            </div>
                        </div>
                    </div>
                    <div class="col-6 col-lg-3">
                        <div class="stat-card stat-info">
                            <div class="d-flex justify-content-between align-items-center">
                                <div>
                                    <div class="stat-title">Lịch sắp tới</div>
                                    <div class="stat-value text-info"><c:out value="${stats.myUpcoming != null ? stats.myUpcoming : 0}" /></div>
                                    <div class="stat-desc">Đang chờ xác nhận / đã hẹn</div>
                                </div>
                                <div class="stat-icon bg-info-subtle text-info">
                                    <i class="bi bi-calendar-event"></i>
                                </div>
                            </div>
                        </div>
                    </div>
                    <div class="col-6 col-lg-3">
                        <div class="stat-card stat-warning">
                            <div class="d-flex justify-content-between align-items-center">
                                <div>
                                    <div class="stat-title">Đang chăm sóc</div>
                                    <div class="stat-value text-warning"><c:out value="${stats.myInProgress != null ? stats.myInProgress : 0}" /></div>
                                    <div class="stat-desc">Xe đang ở trong xưởng</div>
                                </div>
                                <div class="stat-icon bg-warning-subtle text-warning">
                                    <i class="bi bi-tools"></i>
                                </div>
                            </div>
                        </div>
                    </div>
                    <div class="col-6 col-lg-3">
                        <div class="stat-card stat-success">
                            <div class="d-flex justify-content-between align-items-center">
                                <div>
                                    <div class="stat-title">Đã hoàn thành</div>
                                    <div class="stat-value text-success"><c:out value="${stats.myCompleted != null ? stats.myCompleted : 0}" /></div>
                                    <div class="stat-desc">Lượt dịch vụ hoàn tất</div>
                                </div>
                                <div class="stat-icon bg-success-subtle text-success">
                                    <i class="bi bi-check2-circle"></i>
                                </div>
                            </div>
                        </div>
                    </div>
                </div>

                <!-- Lối tắt tác vụ Khách hàng -->
                <div class="row g-3 mb-4">
                    <div class="col-md-4">
                        <a href="${ctx}/vehicles" class="quick-action-card h-100">
                            <div class="quick-action-icon">
                                <i class="bi bi-car-front"></i>
                            </div>
                            <div>
                                <div class="fw-bold">Phương tiện của tôi</div>
                                <div class="text-muted small">Đăng ký thêm xe, biển số và phân loại xe</div>
                            </div>
                        </a>
                    </div>
                    <div class="col-md-4">
                        <a href="${ctx}/booking-history" class="quick-action-card h-100">
                            <div class="quick-action-icon" style="background-color: var(--color-success-subtle); color: var(--color-success);">
                                <i class="bi bi-clock-history"></i>
                            </div>
                            <div>
                                <div class="fw-bold">Lịch sử dịch vụ</div>
                                <div class="text-muted small">Xem lại các hóa đơn và tiến độ chăm sóc</div>
                            </div>
                        </a>
                    </div>
                    <div class="col-md-4">
                        <a href="${ctx}/customers?action=profile" class="quick-action-card h-100">
                            <div class="quick-action-icon" style="background-color: var(--color-info-subtle); color: var(--color-info);">
                                <i class="bi bi-person-vcard"></i>
                            </div>
                            <div>
                                <div class="fw-bold">Hồ sơ cá nhân</div>
                                <div class="text-muted small">Cập nhật họ tên, số điện thoại và thông tin liên hệ</div>
                            </div>
                        </a>
                    </div>
                </div>

                <!-- Chuẩn bị component Wizard 4 bước đặt lịch sẵn sàng -->
                <div class="card mb-4 border-0 shadow-sm">
                    <div class="card-header bg-white py-3 border-bottom d-flex justify-content-between align-items-center">
                        <div class="fw-bold text-dark">
                            <i class="bi bi-lightning-charge-fill text-warning me-2"></i>Quy trình Đặt lịch Chăm sóc Xe 4 bước
                        </div>
                        <a href="${ctx}/bookings" class="btn btn-sm btn-primary">Bắt đầu ngay</a>
                    </div>
                    <div class="card-body p-4">
                        <div class="wizard-steps mb-0">
                            <div class="wizard-step completed">
                                <div class="wizard-step-circle"><i class="bi bi-car-front"></i></div>
                                <div class="wizard-step-title">1. Chọn phương tiện</div>
                            </div>
                            <div class="wizard-step active">
                                <div class="wizard-step-circle"><i class="bi bi-card-checklist"></i></div>
                                <div class="wizard-step-title">2. Chọn dịch vụ</div>
                            </div>
                            <div class="wizard-step">
                                <div class="wizard-step-circle"><i class="bi bi-calendar3"></i></div>
                                <div class="wizard-step-title">3. Chọn ngày & giờ</div>
                            </div>
                            <div class="wizard-step">
                                <div class="wizard-step-circle"><i class="bi bi-check2"></i></div>
                                <div class="wizard-step-title">4. Xác nhận đặt chỗ</div>
                            </div>
                        </div>
                    </div>
                </div>
            </c:when>

            <%-- =============================================================
                 2. GIAO DIỆN QUẢN TRỊ VIÊN / QUẢN LÝ / LỄ TÂN (STAFF)
                 ============================================================= --%>
            <c:when test="${isShopWide}">
                <!-- Banner chào mừng Ban Quản lý / Lễ tân -->
                <div class="welcome-banner mb-4" style="background: linear-gradient(135deg, #0F172A 0%, #1E3A8A 100%);">
                    <div class="d-flex flex-wrap justify-content-between align-items-center gap-3">
                        <div>
                            <div class="small text-white-50 mb-1 d-flex align-items-center gap-1">
                                <i class="bi bi-shield-lock-fill text-warning"></i>
                                <span>
                                    <c:choose>
                                        <c:when test="${role == 'ADMIN'}">Quản trị viên Hệ thống (System Administrator)</c:when>
                                        <c:when test="${role == 'MANAGER'}">Quản lý Cơ sở Xưởng (Workshop Manager)</c:when>
                                        <c:otherwise>Lễ tân Điều phối Tiếp nhận (Front Desk Receptionist)</c:otherwise>
                                    </c:choose>
                                </span>
                            </div>
                            <h3 class="fw-bold mb-1 text-white">Xin chào, <c:out value="${sessionScope.currentUser.fullName}" />!</h3>
                            <p class="mb-0 text-white-50 small">
                                <c:choose>
                                    <c:when test="${role == 'ADMIN'}">Theo dõi cấu hình hệ thống, quản trị tài khoản người dùng và giám sát toàn diện.</c:when>
                                    <c:when test="${role == 'MANAGER'}">Quản lý hiệu suất khoang bãi, phân công nhân sự và kiểm soát tiến độ xưởng.</c:when>
                                    <c:otherwise>Tiếp nhận khách hàng, kiểm tra lịch hẹn hôm nay và điều phối phương tiện vào khoang.</c:otherwise>
                                </c:choose>
                            </p>
                        </div>
                        <div class="d-flex gap-2">
                            <a href="${ctx}/bookings" class="btn btn-light fw-semibold text-primary">
                                <i class="bi bi-calendar2-plus me-1"></i> Tiếp nhận lịch
                            </a>
                            <c:if test="${role == 'ADMIN' || role == 'MANAGER'}">
                                <a href="${ctx}/users" class="btn btn-outline-light fw-semibold">
                                    <i class="bi bi-people me-1"></i> Quản lý tài khoản
                                </a>
                            </c:if>
                        </div>
                    </div>
                </div>

                <!-- Thống kê toàn xưởng (5 Chỉ số nghiệp vụ chuẩn) -->
                <div class="row g-3 mb-4">
                    <div class="col-sm-6 col-xl">
                        <div class="stat-card">
                            <div class="d-flex justify-content-between align-items-center">
                                <div>
                                    <div class="stat-title">Tổng lịch hẹn</div>
                                    <div class="stat-value"><c:out value="${stats.totalBookings != null ? stats.totalBookings : 0}" /></div>
                                    <div class="stat-desc">Đã ghi nhận trong hệ thống</div>
                                </div>
                                <div class="stat-icon bg-primary-subtle text-primary"><i class="bi bi-calendar-check"></i></div>
                            </div>
                        </div>
                    </div>
                    <div class="col-sm-6 col-xl">
                        <div class="stat-card stat-success">
                            <div class="d-flex justify-content-between align-items-center">
                                <div>
                                    <div class="stat-title">Lịch hẹn hôm nay</div>
                                    <div class="stat-value text-success"><c:out value="${stats.todayBookings != null ? stats.todayBookings : 0}" /></div>
                                    <div class="stat-desc">Khách đặt trong ngày</div>
                                </div>
                                <div class="stat-icon bg-success-subtle text-success"><i class="bi bi-calendar-day"></i></div>
                            </div>
                        </div>
                    </div>
                    <div class="col-sm-6 col-xl">
                        <div class="stat-card stat-warning">
                            <div class="d-flex justify-content-between align-items-center">
                                <div>
                                    <div class="stat-title">Xe đang chăm sóc</div>
                                    <div class="stat-value text-warning"><c:out value="${stats.inProgressVehicles != null ? stats.inProgressVehicles : 0}" /></div>
                                    <div class="stat-desc">Hiện trạng tại xưởng</div>
                                </div>
                                <div class="stat-icon bg-warning-subtle text-warning"><i class="bi bi-car-front"></i></div>
                            </div>
                        </div>
                    </div>
                    <div class="col-sm-6 col-xl">
                        <div class="stat-card stat-info">
                            <div class="d-flex justify-content-between align-items-center">
                                <div>
                                    <div class="stat-title">Công việc thực hiện</div>
                                    <div class="stat-value text-info"><c:out value="${stats.activeJobs != null ? stats.activeJobs : 0}" /></div>
                                    <div class="stat-desc">Job Card đang thi công</div>
                                </div>
                                <div class="stat-icon bg-info-subtle text-info"><i class="bi bi-tools"></i></div>
                            </div>
                        </div>
                    </div>
                    <div class="col-sm-12 col-xl">
                        <div class="stat-card stat-danger">
                            <div class="d-flex justify-content-between align-items-center">
                                <div>
                                    <div class="stat-title">Công suất khoang</div>
                                    <div class="stat-value text-danger">
                                        <c:out value="${stats.occupiedBays != null ? stats.occupiedBays : 0}" /> / <c:out value="${stats.totalBays != null ? stats.totalBays : 0}" />
                                    </div>
                                    <div class="stat-desc">Khoang bãi đang phục vụ</div>
                                </div>
                                <div class="stat-icon bg-danger-subtle text-danger"><i class="bi bi-bounding-box-circles"></i></div>
                            </div>
                        </div>
                    </div>
                </div>

                <!-- Tình trạng khoang bãi trực quan -->
                <div class="card mb-4 border-0 shadow-sm">
                    <div class="card-header bg-white py-3 d-flex justify-content-between align-items-center">
                        <span class="fw-bold"><i class="bi bi-bounding-box me-2 text-primary"></i>Tình trạng Khoang & Cầu dịch vụ trực tiếp</span>
                        <c:if test="${role == 'ADMIN' || role == 'MANAGER'}">
                            <a href="${ctx}/bays" class="btn btn-sm btn-outline-primary">Quản lý khoang</a>
                        </c:if>
                    </div>
                    <div class="card-body">
                        <c:choose>
                            <c:when test="${not empty bays}">
                                <div class="row g-3">
                                    <c:forEach var="bay" items="${bays}">
                                        <div class="col-md-6 col-xl-3">
                                            <div class="border rounded-3 p-3 bg-white h-100 shadow-xs" style="border-left: 4px solid ${bay.status == 'AVAILABLE' ? 'var(--color-success)' : (bay.status == 'OCCUPIED' ? 'var(--color-danger)' : 'var(--color-warning)')} !important;">
                                                <div class="d-flex justify-content-between align-items-start mb-2">
                                                    <span class="fw-bold text-dark"><c:out value="${bay.bayName}" /></span>
                                                    <c:choose>
                                                        <c:when test="${bay.status == 'AVAILABLE'}"><span class="badge badge-subtle-success">Trống</span></c:when>
                                                        <c:when test="${bay.status == 'OCCUPIED'}"><span class="badge badge-subtle-danger">Đang phục vụ</span></c:when>
                                                        <c:otherwise><span class="badge badge-subtle-warning">Bảo trì</span></c:otherwise>
                                                    </c:choose>
                                                </div>
                                                <div class="small text-muted mb-0"><i class="bi bi-tag me-1"></i>Loại: <c:out value="${bay.bayType}" /></div>
                                            </div>
                                        </div>
                                    </c:forEach>
                                </div>
                            </c:when>
                            <c:otherwise>
                                <div class="empty-state py-4">
                                    <div class="empty-state-icon"><i class="bi bi-bounding-box"></i></div>
                                    <div class="empty-state-title">Chưa có khoang dịch vụ</div>
                                    <div class="empty-state-text">Hệ thống chưa ghi nhận thông tin khoang hoặc cầu dịch vụ trong CSDL.</div>
                                </div>
                            </c:otherwise>
                        </c:choose>
                    </div>
                </div>

                <!-- Lối tắt nghiệp vụ chuyên sâu theo vai trò -->
                <div class="card border-0 shadow-sm">
                    <div class="card-header bg-white py-3 fw-bold">
                        <i class="bi bi-grid-fill me-2 text-primary"></i>Lối tắt thao tác nhanh
                    </div>
                    <div class="card-body">
                        <div class="row g-3">
                            <c:choose>
                                <c:when test="${role == 'ADMIN' || role == 'MANAGER'}">
                                    <div class="col-6 col-md-3">
                                        <a class="quick-action-card" href="${ctx}/users">
                                            <div class="quick-action-icon"><i class="bi bi-people"></i></div>
                                            <div>
                                                <div class="fw-bold small">Tài khoản</div>
                                                <div class="text-muted" style="font-size: 0.75rem;">Phân quyền người dùng</div>
                                            </div>
                                        </a>
                                    </div>
                                    <div class="col-6 col-md-3">
                                        <a class="quick-action-card" href="${ctx}/staff">
                                            <div class="quick-action-icon" style="background-color: var(--color-success-subtle); color: var(--color-success);"><i class="bi bi-person-gear"></i></div>
                                            <div>
                                                <div class="fw-bold small">Nhân sự</div>
                                                <div class="text-muted" style="font-size: 0.75rem;">Kỹ thuật viên & Ca trực</div>
                                            </div>
                                        </a>
                                    </div>
                                    <div class="col-6 col-md-3">
                                        <a class="quick-action-card" href="${ctx}/dispatch">
                                            <div class="quick-action-icon" style="background-color: var(--color-info-subtle); color: var(--color-info);"><i class="bi bi-diagram-3"></i></div>
                                            <div>
                                                <div class="fw-bold small">Điều phối xưởng</div>
                                                <div class="text-muted" style="font-size: 0.75rem;">Giao việc & Phân khoang</div>
                                            </div>
                                        </a>
                                    </div>
                                    <div class="col-6 col-md-3">
                                        <a class="quick-action-card" href="${ctx}/reports">
                                            <div class="quick-action-icon" style="background-color: var(--color-warning-subtle); color: var(--color-warning);"><i class="bi bi-graph-up"></i></div>
                                            <div>
                                                <div class="fw-bold small">Báo cáo</div>
                                                <div class="text-muted" style="font-size: 0.75rem;">Thống kê doanh thu</div>
                                            </div>
                                        </a>
                                    </div>
                                </c:when>

                                <c:otherwise>
                                    <div class="col-6 col-md-3">
                                        <a class="quick-action-card" href="${ctx}/bookings">
                                            <div class="quick-action-icon"><i class="bi bi-calendar2-plus"></i></div>
                                            <div>
                                                <div class="fw-bold small">Đặt lịch</div>
                                                <div class="text-muted" style="font-size: 0.75rem;">Tiếp nhận lịch hẹn</div>
                                            </div>
                                        </a>
                                    </div>
                                    <div class="col-6 col-md-3">
                                        <a class="quick-action-card" href="${ctx}/checkin">
                                            <div class="quick-action-icon" style="background-color: var(--color-success-subtle); color: var(--color-success);"><i class="bi bi-box-arrow-in-down-right"></i></div>
                                            <div>
                                                <div class="fw-bold small">Check-in xe</div>
                                                <div class="text-muted" style="font-size: 0.75rem;">Tiếp nhận phương tiện</div>
                                            </div>
                                        </a>
                                    </div>
                                    <div class="col-6 col-md-3">
                                        <a class="quick-action-card" href="${ctx}/customers">
                                            <div class="quick-action-icon" style="background-color: var(--color-info-subtle); color: var(--color-info);"><i class="bi bi-person-vcard"></i></div>
                                            <div>
                                                <div class="fw-bold small">Khách hàng</div>
                                                <div class="text-muted" style="font-size: 0.75rem;">Tra cứu hồ sơ khách</div>
                                            </div>
                                        </a>
                                    </div>
                                    <div class="col-6 col-md-3">
                                        <a class="quick-action-card" href="${ctx}/invoices">
                                            <div class="quick-action-icon" style="background-color: var(--color-warning-subtle); color: var(--color-warning);"><i class="bi bi-receipt"></i></div>
                                            <div>
                                                <div class="fw-bold small">Hóa đơn</div>
                                                <div class="text-muted" style="font-size: 0.75rem;">Thu ngân & Xuất hóa đơn</div>
                                            </div>
                                        </a>
                                    </div>
                                </c:otherwise>
                            </c:choose>
                        </div>
                    </div>
                </div>
            </c:when>

            <%-- =============================================================
                 3. GIAO DIỆN KỸ THUẬT VIÊN (TECHNICIAN - TOUCH OPTIMIZED)
                 ============================================================= --%>
            <c:otherwise>
                <div class="welcome-banner mb-4" style="background: linear-gradient(135deg, #0F172A 0%, #0369A1 100%);">
                    <div class="d-flex flex-wrap justify-content-between align-items-center gap-3">
                        <div>
                            <div class="small text-white-50 mb-1"><i class="bi bi-tools me-1"></i>Kỹ thuật viên xưởng chăm sóc xe</div>
                            <h3 class="fw-bold mb-1 text-white">Xin chào, <c:out value="${sessionScope.currentUser.fullName}" />!</h3>
                            <p class="mb-0 text-white-50 small">Theo dõi thẻ công việc được phân công, cập nhật tiến độ thi công và biên bản hiện trạng xe.</p>
                        </div>
                        <a href="${ctx}/jobs" class="btn btn-light fw-bold text-primary">
                            <i class="bi bi-file-earmark-medical me-1"></i> Mở danh sách việc
                        </a>
                    </div>
                </div>

                <!-- Thống kê việc làm cá nhân của Kỹ thuật viên -->
                <div class="row g-3 mb-4">
                    <div class="col-md-4">
                        <div class="stat-card">
                            <div class="d-flex justify-content-between align-items-center">
                                <div>
                                    <div class="stat-title">Việc được giao</div>
                                    <div class="stat-value"><c:out value="${stats.myAssigned != null ? stats.myAssigned : 0}" /></div>
                                    <div class="stat-desc">Chờ bắt đầu thực hiện</div>
                                </div>
                                <div class="stat-icon bg-primary-subtle text-primary"><i class="bi bi-clipboard-check"></i></div>
                            </div>
                        </div>
                    </div>
                    <div class="col-md-4">
                        <div class="stat-card stat-warning">
                            <div class="d-flex justify-content-between align-items-center">
                                <div>
                                    <div class="stat-title">Đang thực hiện</div>
                                    <div class="stat-value text-warning"><c:out value="${stats.myInProgress != null ? stats.myInProgress : 0}" /></div>
                                    <div class="stat-desc">Đang thi công tại khoang</div>
                                </div>
                                <div class="stat-icon bg-warning-subtle text-warning"><i class="bi bi-tools"></i></div>
                            </div>
                        </div>
                    </div>
                    <div class="col-md-4">
                        <div class="stat-card stat-success">
                            <div class="d-flex justify-content-between align-items-center">
                                <div>
                                    <div class="stat-title">Hoàn thành hôm nay</div>
                                    <div class="stat-value text-success"><c:out value="${stats.myCompletedToday != null ? stats.myCompletedToday : 0}" /></div>
                                    <div class="stat-desc">Đã nghiệm thu trong ngày</div>
                                </div>
                                <div class="stat-icon bg-success-subtle text-success"><i class="bi bi-check2-circle"></i></div>
                            </div>
                        </div>
                    </div>
                </div>

                <!-- Lối tắt công việc tối ưu nút bấm lớn cho Tablet / Cảm ứng -->
                <div class="card border-0 shadow-sm">
                    <div class="card-header bg-white py-3 fw-bold">
                        <i class="bi bi-hand-index-thumb me-2 text-primary"></i>Thao tác Kỹ thuật viên (Tối ưu cảm ứng)
                    </div>
                    <div class="card-body p-4">
                        <div class="row g-3">
                            <div class="col-6 col-md-3">
                                <a class="quick-action-card p-3 h-100" href="${ctx}/jobs">
                                    <div class="quick-action-icon"><i class="bi bi-file-earmark-medical"></i></div>
                                    <div>
                                        <div class="fw-bold">Thẻ công việc</div>
                                        <div class="text-muted small">Xem Job Card cá nhân</div>
                                    </div>
                                </a>
                            </div>
                            <div class="col-6 col-md-3">
                                <a class="quick-action-card p-3 h-100" href="${ctx}/inspections">
                                    <div class="quick-action-icon" style="background-color: var(--color-success-subtle); color: var(--color-success);"><i class="bi bi-camera"></i></div>
                                    <div>
                                        <div class="fw-bold">Biên bản & Ảnh</div>
                                        <div class="text-muted small">Chụp ảnh hiện trạng xe</div>
                                    </div>
                                </a>
                            </div>
                            <div class="col-6 col-md-3">
                                <a class="quick-action-card p-3 h-100" href="${ctx}/additional-services">
                                    <div class="quick-action-icon" style="background-color: var(--color-info-subtle); color: var(--color-info);"><i class="bi bi-plus-circle"></i></div>
                                    <div>
                                        <div class="fw-bold">Dịch vụ phát sinh</div>
                                        <div class="text-muted small">Đề xuất thêm hạng mục</div>
                                    </div>
                                </a>
                            </div>
                            <div class="col-6 col-md-3">
                                <a class="quick-action-card p-3 h-100" href="${ctx}/quality-checks">
                                    <div class="quick-action-icon" style="background-color: var(--color-warning-subtle); color: var(--color-warning);"><i class="bi bi-patch-check"></i></div>
                                    <div>
                                        <div class="fw-bold">Nghiệm thu QC</div>
                                        <div class="text-muted small">Kiểm tra chất lượng xe</div>
                                    </div>
                                </a>
                            </div>
                        </div>
                    </div>
                </div>
            </c:otherwise>
        </c:choose>

    </div>
</main>

<%@ include file="../layout/footer.jspf" %>
