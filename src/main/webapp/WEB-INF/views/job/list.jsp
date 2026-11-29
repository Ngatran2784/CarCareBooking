<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Thẻ công việc (Job Card) - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main class="content-wrapper">
    <div class="container-fluid">
        <!-- Tiêu đề trang -->
        <div class="d-flex flex-wrap justify-content-between align-items-center mb-4 gap-2">
            <div>
                <h3 class="fw-bold mb-1"><i class="bi bi-file-earmark-medical-fill text-primary me-2"></i>Thẻ công việc (Job Card)</h3>
                <p class="text-muted small mb-0">Quản lý các phiếu giao việc, tiến độ từng công đoạn và bàn giao xe sau chăm sóc</p>
            </div>
            <div>
                <a href="${pageContext.request.contextPath}/home" class="btn btn-outline-secondary btn-sm">
                    <i class="bi bi-arrow-left me-1"></i> Bảng điều khiển
                </a>
            </div>
        </div>

        <!-- Bảng danh sách Job Card tối ưu cảm ứng -->
        <div class="row g-3 mb-4">
            <div class="col-md-6 col-xl-4">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-header bg-white py-3 d-flex justify-content-between align-items-center border-bottom">
                        <span class="badge badge-subtle-secondary font-monospace">JOB-2026-001</span>
                        <span class="badge badge-subtle-warning"><i class="bi bi-tools me-1"></i>Đang thi công</span>
                    </div>
                    <div class="card-body p-4">
                        <div class="d-flex align-items-center justify-content-between mb-2">
                            <span class="badge badge-subtle-secondary font-monospace fs-6 px-2 py-1">30A-123.45</span>
                            <span class="small text-muted"><i class="bi bi-bounding-box me-1"></i>Khoang Rửa 01</span>
                        </div>
                        <h6 class="fw-bold text-dark mb-1">Rửa xe chi tiết & Hút bụi nội thất</h6>
                        <p class="text-muted small mb-3">Toyota Camry 2.5Q - Màu Đen</p>
                        
                        <div class="p-2 bg-light rounded border mb-3 small d-flex justify-content-between">
                            <span class="text-muted">Kỹ thuật viên:</span>
                            <strong class="text-dark">KTV Nguyễn Văn B</strong>
                        </div>

                        <div class="d-grid gap-2">
                            <button type="button" class="btn btn-primary py-2 fw-bold">
                                <i class="bi bi-check2-circle me-1"></i> Hoàn thành công việc
                            </button>
                            <a href="${pageContext.request.contextPath}/inspections" class="btn btn-outline-secondary btn-sm">
                                <i class="bi bi-camera me-1"></i> Chụp ảnh hiện trạng xe
                            </a>
                        </div>
                    </div>
                </div>
            </div>

            <div class="col-md-6 col-xl-4">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-header bg-white py-3 d-flex justify-content-between align-items-center border-bottom">
                        <span class="badge badge-subtle-secondary font-monospace">JOB-2026-002</span>
                        <span class="badge badge-subtle-info"><i class="bi bi-clock me-1"></i>Chờ bắt đầu</span>
                    </div>
                    <div class="card-body p-4">
                        <div class="d-flex align-items-center justify-content-between mb-2">
                            <span class="badge badge-subtle-secondary font-monospace fs-6 px-2 py-1">51F-888.99</span>
                            <span class="small text-muted"><i class="bi bi-bounding-box me-1"></i>Khoang Detailing 01</span>
                        </div>
                        <h6 class="fw-bold text-dark mb-1">Đánh bóng sơn & Phủ Ceramic cao cấp</h6>
                        <p class="text-muted small mb-3">Mazda CX-5 - Màu Trắng ngọc trai</p>
                        
                        <div class="p-2 bg-light rounded border mb-3 small d-flex justify-content-between">
                            <span class="text-muted">Thời gian dự kiến:</span>
                            <strong class="text-dark">180 phút</strong>
                        </div>

                        <div class="d-grid gap-2">
                            <button type="button" class="btn btn-outline-primary py-2 fw-bold">
                                <i class="bi bi-play-circle me-1"></i> Bắt đầu thực hiện
                            </button>
                            <a href="${pageContext.request.contextPath}/additional-services" class="btn btn-outline-secondary btn-sm">
                                <i class="bi bi-plus-circle me-1"></i> Đề xuất dịch vụ phát sinh
                            </a>
                        </div>
                    </div>
                </div>
            </div>

            <div class="col-md-6 col-xl-4">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-header bg-white py-3 d-flex justify-content-between align-items-center border-bottom">
                        <span class="badge badge-subtle-secondary font-monospace">JOB-2026-003</span>
                        <span class="badge badge-subtle-success"><i class="bi bi-check-circle-fill me-1"></i>Hoàn tất</span>
                    </div>
                    <div class="card-body p-4">
                        <div class="d-flex align-items-center justify-content-between mb-2">
                            <span class="badge badge-subtle-secondary font-monospace fs-6 px-2 py-1">43A-678.90</span>
                            <span class="small text-muted"><i class="bi bi-bounding-box me-1"></i>Cầu Nâng 01</span>
                        </div>
                        <h6 class="fw-bold text-dark mb-1">Thay dầu nhớt & Bảo dưỡng định kỳ</h6>
                        <p class="text-muted small mb-3">Hyundai Accent - Màu Bạc</p>
                        
                        <div class="p-2 bg-light rounded border mb-3 small d-flex justify-content-between">
                            <span class="text-muted">Nghiệm thu QC:</span>
                            <span class="badge badge-subtle-success">Đạt yêu cầu (PASS)</span>
                        </div>

                        <div class="d-grid">
                            <a href="${pageContext.request.contextPath}/invoices" class="btn btn-light border py-2 fw-semibold text-secondary">
                                <i class="bi bi-receipt me-1"></i> Chuyển sang thu ngân
                            </a>
                        </div>
                    </div>
                </div>
            </div>
        </div>
    </div>
</main>

<%@ include file="../layout/footer.jspf" %>
