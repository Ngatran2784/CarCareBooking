<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Bảng điều phối xưởng dịch vụ - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main class="content-wrapper">
    <div class="container-fluid">
        <!-- Tiêu đề trang & Bộ điều khiển ngày -->
        <div class="d-flex flex-wrap justify-content-between align-items-center mb-4 gap-2">
            <div>
                <h3 class="fw-bold mb-1"><i class="bi bi-diagram-3-fill text-primary me-2"></i>Bảng điều phối xưởng & Khoang dịch vụ</h3>
                <p class="text-muted small mb-0">Theo dõi công suất khoang, phân bổ kỹ thuật viên và tiến độ thi công trong ngày</p>
            </div>
            <div class="d-flex gap-2">
                <input type="date" class="form-control form-control-sm" value="<%= java.time.LocalDate.now() %>" style="width: 160px;" />
                <a href="${pageContext.request.contextPath}/home" class="btn btn-outline-secondary btn-sm">
                    <i class="bi bi-arrow-left me-1"></i> Bảng điều khiển
                </a>
            </div>
        </div>

        <!-- Trực quan hóa tiến độ điều phối xưởng -->
        <div class="card border-0 shadow-sm mb-4">
            <div class="card-header bg-white py-3 d-flex justify-content-between align-items-center">
                <span class="fw-bold text-dark"><i class="bi bi-kanban me-2 text-primary"></i>Sơ đồ bố trí xe tại các khoang bãi</span>
                <span class="badge badge-subtle-success"><i class="bi bi-circle-fill me-1" style="font-size: 0.5rem;"></i>Hệ thống sẵn sàng</span>
            </div>
            <div class="card-body p-4">
                <div class="row g-3">
                    <div class="col-md-6 col-xl-4">
                        <div class="border rounded-3 p-3 bg-light h-100">
                            <div class="d-flex justify-content-between align-items-center mb-2">
                                <span class="fw-bold text-dark">Khoang Rửa Xe 01</span>
                                <span class="badge badge-subtle-success">Trống</span>
                            </div>
                            <div class="small text-muted mb-2">Phân loại: Rửa xe nhanh & Hút bụi</div>
                            <div class="p-3 bg-white rounded border border-dashed text-center text-muted small">
                                <i class="bi bi-plus-circle me-1"></i> Sẵn sàng tiếp nhận xe tiếp theo
                            </div>
                        </div>
                    </div>

                    <div class="col-md-6 col-xl-4">
                        <div class="border rounded-3 p-3 bg-light h-100">
                            <div class="d-flex justify-content-between align-items-center mb-2">
                                <span class="fw-bold text-dark">Khoang Detailing 01</span>
                                <span class="badge badge-subtle-danger">Đang chăm sóc</span>
                            </div>
                            <div class="small text-muted mb-2">Phân loại: Đánh bóng & Phủ Ceramic</div>
                            <div class="p-3 bg-white rounded border shadow-xs">
                                <div class="d-flex justify-content-between align-items-center mb-1">
                                    <span class="badge badge-subtle-secondary font-monospace">30A-123.45</span>
                                    <small class="text-primary fw-bold">65% tiến độ</small>
                                </div>
                                <div class="fw-semibold text-dark small">Phủ Ceramic 3 lớp cao cấp</div>
                                <div class="text-muted" style="font-size: 0.75rem;"><i class="bi bi-person me-1"></i>Phụ trách: KTV Nguyễn Văn B</div>
                            </div>
                        </div>
                    </div>

                    <div class="col-md-6 col-xl-4">
                        <div class="border rounded-3 p-3 bg-light h-100">
                            <div class="d-flex justify-content-between align-items-center mb-2">
                                <span class="fw-bold text-dark">Cầu Nâng Kỹ Thuật 01</span>
                                <span class="badge badge-subtle-warning">Bảo dưỡng</span>
                            </div>
                            <div class="small text-muted mb-2">Phân loại: Thay dầu & Gầm bệ</div>
                            <div class="p-3 bg-white rounded border shadow-xs">
                                <div class="d-flex justify-content-between align-items-center mb-1">
                                    <span class="badge badge-subtle-secondary font-monospace">51F-888.99</span>
                                    <span class="badge badge-subtle-warning">Kiểm tra</span>
                                </div>
                                <div class="fw-semibold text-dark small">Thay dầu máy & Lọc nhớt</div>
                                <div class="text-muted" style="font-size: 0.75rem;"><i class="bi bi-clock me-1"></i>Dự kiến xong: 10:45</div>
                            </div>
                        </div>
                    </div>
                </div>
            </div>
        </div>
    </div>
</main>

<%@ include file="../layout/footer.jspf" %>
