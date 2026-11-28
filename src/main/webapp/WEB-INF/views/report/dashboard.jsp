<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Báo cáo thống kê & Doanh thu - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main class="content-wrapper">
    <div class="container-fluid">
        <!-- Tiêu đề trang -->
        <div class="d-flex flex-wrap justify-content-between align-items-center mb-4 gap-2">
            <div>
                <h3 class="fw-bold mb-1"><i class="bi bi-graph-up-arrow text-primary me-2"></i>Báo cáo Thống kê & Hiệu suất Xưởng</h3>
                <p class="text-muted small mb-0">Chỉ số tài chính, tổng sản lượng dịch vụ và tỷ lệ lấp đầy công suất khoang</p>
            </div>
            <div>
                <a href="${pageContext.request.contextPath}/home" class="btn btn-outline-secondary btn-sm">
                    <i class="bi bi-arrow-left me-1"></i> Bảng điều khiển
                </a>
            </div>
        </div>

        <!-- 3 Thẻ chỉ số tổng hợp -->
        <div class="row g-3 mb-4">
            <div class="col-md-4">
                <div class="stat-card stat-success">
                    <div class="d-flex justify-content-between align-items-center">
                        <div>
                            <div class="stat-title">Doanh thu ước tính (Tháng)</div>
                            <div class="stat-value text-success">38.500.000 <span class="fs-6 text-muted">VNĐ</span></div>
                            <div class="stat-desc text-success"><i class="bi bi-arrow-up-right me-1"></i>Tăng trưởng ổn định</div>
                        </div>
                        <div class="stat-icon bg-success-subtle text-success"><i class="bi bi-currency-dollar"></i></div>
                    </div>
                </div>
            </div>
            <div class="col-md-4">
                <div class="stat-card stat-info">
                    <div class="d-flex justify-content-between align-items-center">
                        <div>
                            <div class="stat-title">Lượt xe chăm sóc thành công</div>
                            <div class="stat-value text-info">126 <span class="fs-6 text-muted">lượt xe</span></div>
                            <div class="stat-desc">Đã nghiệm thu chất lượng</div>
                        </div>
                        <div class="stat-icon bg-info-subtle text-info"><i class="bi bi-car-front"></i></div>
                    </div>
                </div>
            </div>
            <div class="col-md-4">
                <div class="stat-card">
                    <div class="d-flex justify-content-between align-items-center">
                        <div>
                            <div class="stat-title">Tỷ lệ lấp đầy khoang</div>
                            <div class="stat-value text-primary">82.4%</div>
                            <div class="stat-desc">Công suất trung bình hàng ngày</div>
                        </div>
                        <div class="stat-icon bg-primary-subtle text-primary"><i class="bi bi-speedometer"></i></div>
                    </div>
                </div>
            </div>
        </div>

        <!-- Biểu đồ phân bổ dịch vụ & Hiệu suất trực quan -->
        <div class="row g-4">
            <div class="col-lg-7">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-header bg-white py-3 fw-bold text-dark">
                        <i class="bi bi-bar-chart-fill text-primary me-2"></i>Cơ cấu doanh thu theo gói dịch vụ
                    </div>
                    <div class="card-body p-4">
                        <div class="mb-3">
                            <div class="d-flex justify-content-between small mb-1">
                                <span class="fw-semibold">Đánh bóng sơn & Phủ Ceramic</span>
                                <span class="fw-bold text-primary">45% (17.325.000 VNĐ)</span>
                            </div>
                            <div class="progress" style="height: 10px;">
                                <div class="progress-bar bg-primary" role="progressbar" style="width: 45%;"></div>
                            </div>
                        </div>

                        <div class="mb-3">
                            <div class="d-flex justify-content-between small mb-1">
                                <span class="fw-semibold">Thay dầu nhớt & Bảo dưỡng định kỳ</span>
                                <span class="fw-bold text-success">30% (11.550.000 VNĐ)</span>
                            </div>
                            <div class="progress" style="height: 10px;">
                                <div class="progress-bar bg-success" role="progressbar" style="width: 30%;"></div>
                            </div>
                        </div>

                        <div class="mb-3">
                            <div class="d-flex justify-content-between small mb-1">
                                <span class="fw-semibold">Rửa xe chi tiết & Hút bụi nội thất</span>
                                <span class="fw-bold text-info">15% (5.775.000 VNĐ)</span>
                            </div>
                            <div class="progress" style="height: 10px;">
                                <div class="progress-bar bg-info" role="progressbar" style="width: 15%;"></div>
                            </div>
                        </div>

                        <div>
                            <div class="d-flex justify-content-between small mb-1">
                                <span class="fw-semibold">Vệ sinh khoang máy & Khử mùi</span>
                                <span class="fw-bold text-warning">10% (3.850.000 VNĐ)</span>
                            </div>
                            <div class="progress" style="height: 10px;">
                                <div class="progress-bar bg-warning" role="progressbar" style="width: 10%;"></div>
                            </div>
                        </div>
                    </div>
                </div>
            </div>

            <div class="col-lg-5">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-header bg-white py-3 fw-bold text-dark">
                        <i class="bi bi-pie-chart-fill text-primary me-2"></i>Mức độ hài lòng khách hàng
                    </div>
                    <div class="card-body p-4 text-center">
                        <div class="display-4 fw-bold text-primary mb-1">4.9<span class="fs-4 text-muted">/5.0</span></div>
                        <div class="text-warning mb-2 fs-5">
                            <i class="bi bi-star-fill"></i>
                            <i class="bi bi-star-fill"></i>
                            <i class="bi bi-star-fill"></i>
                            <i class="bi bi-star-fill"></i>
                            <i class="bi bi-star-fill"></i>
                        </div>
                        <p class="text-muted small mb-4">Dựa trên 98 lượt đánh giá phản hồi sau khi nhận xe</p>
                        <a href="${pageContext.request.contextPath}/reviews" class="btn btn-outline-primary btn-sm">
                            <i class="bi bi-star me-1"></i> Xem chi tiết phản hồi
                        </a>
                    </div>
                </div>
            </div>
        </div>
    </div>
</main>

<%@ include file="../layout/footer.jspf" %>
