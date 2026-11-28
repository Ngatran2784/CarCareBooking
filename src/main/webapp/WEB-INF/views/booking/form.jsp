<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Đặt lịch chăm sóc xe trực tuyến - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main class="content-wrapper">
    <div class="container-fluid ${isCustomer ? 'px-md-4 py-3' : ''}">
        <!-- Tiêu đề trang -->
        <div class="d-flex flex-wrap justify-content-between align-items-center mb-4 gap-2">
            <div>
                <h3 class="fw-bold mb-1"><i class="bi bi-calendar2-plus-fill text-primary me-2"></i>Quy trình Đặt lịch Chăm sóc Xe</h3>
                <p class="text-muted small mb-0">Hoàn tất 4 bước đơn giản để lựa chọn dịch vụ và đặt chỗ khoang chăm sóc</p>
            </div>
            <div>
                <a href="${pageContext.request.contextPath}/bookings" class="btn btn-outline-secondary btn-sm">
                    <i class="bi bi-arrow-left me-1"></i> Danh sách lịch hẹn
                </a>
            </div>
        </div>

        <!-- Component Wizard 4 Bước chuẩn hóa -->
        <div class="card border-0 shadow-sm mb-4">
            <div class="card-body p-4">
                <div class="wizard-steps mb-4">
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
                        <div class="wizard-step-title">3. Chọn thời gian</div>
                    </div>
                    <div class="wizard-step">
                        <div class="wizard-step-circle"><i class="bi bi-check2"></i></div>
                        <div class="wizard-step-title">4. Xác nhận thông tin</div>
                    </div>
                </div>

                <form method="post" action="${pageContext.request.contextPath}/bookings" id="bookingWizardForm">
                    <input type="hidden" name="action" value="saveBooking" />

                    <!-- Bước 1: Chọn Phương tiện -->
                    <div class="p-3 bg-light rounded border mb-4">
                        <h6 class="fw-bold text-dark mb-3"><i class="bi bi-car-front text-primary me-2"></i>Bước 1: Chọn phương tiện của bạn</h6>
                        <div class="row g-3">
                            <div class="col-md-6">
                                <label class="form-label">Chọn xe đã đăng ký <span class="text-danger">*</span></label>
                                <select class="form-select" name="vehicleId" required>
                                    <option value="">-- Chọn phương tiện --</option>
                                    <c:forEach var="v" items="${userVehicles}">
                                        <option value="${v.vehicleId}">
                                            <c:out value="${v.licensePlate}" /> - <c:out value="${v.brand}" /> <c:out value="${v.model}" /> (<c:out value="${v.vehicleType}" />)
                                        </option>
                                    </c:forEach>
                                </select>
                            </div>
                            <div class="col-md-6 d-flex align-items-end">
                                <a href="${pageContext.request.contextPath}/vehicles?action=add" class="btn btn-outline-primary btn-sm mb-1">
                                    <i class="bi bi-plus-circle me-1"></i> Đăng ký thêm xe mới
                                </a>
                            </div>
                        </div>
                    </div>

                    <!-- Bước 2: Chọn Dịch vụ -->
                    <div class="p-3 bg-light rounded border mb-4">
                        <h6 class="fw-bold text-dark mb-3"><i class="bi bi-card-checklist text-primary me-2"></i>Bước 2: Lựa chọn gói dịch vụ</h6>
                        <div class="row g-3">
                            <div class="col-md-6">
                                <label class="form-label">Dịch vụ chính <span class="text-danger">*</span></label>
                                <select class="form-select" name="serviceId" required>
                                    <option value="">-- Chọn gói dịch vụ chăm sóc --</option>
                                    <c:forEach var="s" items="${serviceList}">
                                        <option value="${s.serviceId}">
                                            <c:out value="${s.serviceName}" /> (<c:out value="${s.estimatedDurationMinutes}" /> phút)
                                        </option>
                                    </c:forEach>
                                </select>
                            </div>
                            <div class="col-md-6">
                                <label class="form-label">Yêu cầu đặc biệt (Ghi chú)</label>
                                <input type="text" class="form-control" name="customerNotes" placeholder="VD: Kiểm tra thêm gương chiếu hậu, xe bám bụi bẩn nhiều..." />
                            </div>
                        </div>
                    </div>

                    <!-- Bước 3: Chọn Thời gian -->
                    <div class="p-3 bg-light rounded border mb-4">
                        <h6 class="fw-bold text-dark mb-3"><i class="bi bi-clock text-primary me-2"></i>Bước 3: Chọn ngày & Khung giờ tiếp nhận</h6>
                        <div class="row g-3">
                            <div class="col-md-6">
                                <label class="form-label">Ngày hẹn <span class="text-danger">*</span></label>
                                <input type="date" class="form-control" name="bookingDate" required />
                            </div>
                            <div class="col-md-6">
                                <label class="form-label">Khung giờ tiếp nhận <span class="text-danger">*</span></label>
                                <select class="form-select" name="timeSlot" required>
                                    <option value="">-- Chọn khung giờ tiếp nhận --</option>
                                    <option value="08:00">08:00 - 09:00 (Sáng)</option>
                                    <option value="09:00">09:00 - 10:00 (Sáng)</option>
                                    <option value="10:00">10:00 - 11:00 (Sáng)</option>
                                    <option value="13:30">13:30 - 14:30 (Chiều)</option>
                                    <option value="14:30">14:30 - 15:30 (Chiều)</option>
                                    <option value="15:30">15:30 - 16:30 (Chiều)</option>
                                </select>
                            </div>
                        </div>
                    </div>

                    <!-- Điều khiển chuyển bước -->
                    <div class="d-flex justify-content-between align-items-center pt-3 border-top">
                        <a href="${pageContext.request.contextPath}/bookings" class="btn btn-outline-secondary">
                            <i class="bi bi-x me-1"></i> Hủy thao tác
                        </a>
                        <button type="submit" class="btn btn-primary px-4 fw-bold">
                            <i class="bi bi-check2-circle me-1"></i> Xác nhận đặt lịch hẹn
                        </button>
                    </div>
                </form>
            </div>
        </div>
    </div>
</main>

<%@ include file="../layout/footer.jspf" %>
