<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Chi tiết lịch hẹn - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main class="content-wrapper">
    <div class="container-fluid ${isCustomer ? 'px-md-4 py-3' : ''}">
        <!-- Tiêu đề trang -->
        <div class="d-flex flex-wrap justify-content-between align-items-center mb-4 gap-2">
            <div>
                <h3 class="fw-bold mb-1"><i class="bi bi-file-earmark-text-fill text-primary me-2"></i>Chi tiết lịch hẹn dịch vụ</h3>
                <p class="text-muted small mb-0">Hồ sơ tiếp nhận phương tiện và các dịch vụ chăm sóc đã đăng ký</p>
            </div>
            <div class="d-flex gap-2">
                <a href="${pageContext.request.contextPath}/bookings" class="btn btn-outline-secondary btn-sm">
                    <i class="bi bi-arrow-left me-1"></i> Danh sách lịch hẹn
                </a>
            </div>
        </div>

        <div class="row g-4">
            <!-- Cột trái: Thông tin lịch & Tiến độ -->
            <div class="col-lg-8">
                <div class="card border-0 shadow-sm mb-4">
                    <div class="card-header bg-white py-3 d-flex justify-content-between align-items-center">
                        <span class="fw-bold text-dark"><i class="bi bi-calendar-event me-2 text-primary"></i>Thông tin lịch đặt chỗ</span>
                        <span class="badge badge-subtle-primary"><i class="bi bi-check-circle me-1"></i>Đã tiếp nhận</span>
                    </div>
                    <div class="card-body p-4">
                        <div class="row g-3 mb-4">
                            <div class="col-sm-6 col-md-3">
                                <div class="text-muted small">Mã lịch hẹn</div>
                                <div class="fw-bold font-monospace text-dark fs-5">#<c:out value="${param.id != null ? param.id : '101'}" /></div>
                            </div>
                            <div class="col-sm-6 col-md-3">
                                <div class="text-muted small">Thời gian hẹn</div>
                                <div class="fw-bold text-dark">09:00 - 10:30</div>
                            </div>
                            <div class="col-sm-6 col-md-3">
                                <div class="text-muted small">Khoang dịch vụ</div>
                                <div class="fw-bold text-primary">Khoang Detailing 01</div>
                            </div>
                            <div class="col-sm-6 col-md-3">
                                <div class="text-muted small">Kỹ thuật viên phụ trách</div>
                                <div class="fw-bold text-dark">KTV Nguyễn Văn B</div>
                            </div>
                        </div>

                        <h6 class="fw-bold text-dark mb-3"><i class="bi bi-card-checklist text-primary me-2"></i>Danh mục dịch vụ đã đăng ký</h6>
                        <div class="table-responsive border rounded">
                            <table class="table table-hover align-middle mb-0">
                                <thead>
                                    <tr>
                                        <th>Hạng mục dịch vụ</th>
                                        <th class="text-center">Thời lượng</th>
                                        <th class="text-end">Đơn giá niêm yết</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    <tr>
                                        <td>
                                            <div class="fw-bold text-dark">Rửa xe chi tiết & Hút bụi nội thất</div>
                                            <small class="text-muted">Quy trình rửa 3 bước không chạm, vệ sinh dưỡng lốp</small>
                                        </td>
                                        <td class="text-center"><span class="badge badge-subtle-info">45 phút</span></td>
                                        <td class="text-end fw-bold text-dark">150.000 VNĐ</td>
                                    </tr>
                                </tbody>
                            </table>
                        </div>
                    </div>
                </div>
            </div>

            <!-- Cột phải: Thông tin Khách hàng & Xe -->
            <div class="col-lg-4">
                <div class="card border-0 shadow-sm mb-4">
                    <div class="card-header bg-white py-3 fw-bold text-dark">
                        <i class="bi bi-car-front text-primary me-2"></i>Phương tiện tiếp nhận
                    </div>
                    <div class="card-body p-4">
                        <div class="text-center p-3 bg-light rounded border mb-3">
                            <div class="badge badge-subtle-secondary font-monospace fs-5 px-3 py-1 mb-2">
                                30A-123.45
                            </div>
                            <div class="fw-bold text-dark fs-6">Toyota Camry 2.5Q</div>
                            <small class="text-muted">Phân loại: Sedan 5 chỗ</small>
                        </div>
                        <div class="d-flex justify-content-between mb-2 small">
                            <span class="text-muted">Chủ sở hữu:</span>
                            <strong class="text-dark"><c:out value="${sessionScope.currentUser.fullName}" /></strong>
                        </div>
                        <div class="d-flex justify-content-between mb-2 small">
                            <span class="text-muted">Số điện thoại:</span>
                            <span class="text-dark font-monospace"><c:out value="${sessionScope.currentUser.phone != null ? sessionScope.currentUser.phone : '0912345678'}" /></span>
                        </div>
                    </div>
                </div>
            </div>
        </div>
    </div>
</main>

<%@ include file="../layout/footer.jspf" %>
