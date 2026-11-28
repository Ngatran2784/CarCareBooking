<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Đánh giá & Phản hồi dịch vụ - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main class="content-wrapper">
    <div class="container-fluid ${isCustomer ? 'px-md-4 py-3' : ''}">
        <!-- Tiêu đề trang -->
        <div class="d-flex flex-wrap justify-content-between align-items-center mb-4 gap-2">
            <div>
                <h3 class="fw-bold mb-1"><i class="bi bi-star-fill text-warning me-2"></i>Đánh giá & Phản hồi từ Khách hàng</h3>
                <p class="text-muted small mb-0">Lắng nghe ý kiến của khách hàng để không ngừng nâng cao chất lượng dịch vụ xưởng</p>
            </div>
            <div>
                <a href="${pageContext.request.contextPath}/home" class="btn btn-outline-secondary btn-sm">
                    <i class="bi bi-arrow-left me-1"></i> Bảng điều khiển
                </a>
            </div>
        </div>

        <!-- Lưới thẻ nhận xét & đánh giá -->
        <div class="row g-3">
            <div class="col-md-6 col-xl-4">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-body p-4">
                        <div class="d-flex justify-content-between align-items-center mb-2">
                            <div class="d-flex align-items-center gap-2">
                                <div class="user-avatar-circle" style="width: 32px; height: 32px; font-size: 0.8rem;">A</div>
                                <div class="fw-bold text-dark">Nguyễn Văn A</div>
                            </div>
                            <div class="text-warning small">
                                <i class="bi bi-star-fill"></i><i class="bi bi-star-fill"></i><i class="bi bi-star-fill"></i><i class="bi bi-star-fill"></i><i class="bi bi-star-fill"></i>
                            </div>
                        </div>
                        <span class="badge badge-subtle-primary mb-2">Đánh bóng sơn & Phủ Ceramic</span>
                        <p class="text-secondary small mb-2">
                            "Dịch vụ phủ ceramic rất bóng và đẹp, nhân viên kỹ thuật tư vấn nhiệt tình, bàn giao xe đúng giờ hẹn. Rất hài lòng!"
                        </p>
                        <small class="text-muted d-block pt-2 border-top"><i class="bi bi-calendar3 me-1"></i>Đánh giá ngày: 28/11/2026</small>
                    </div>
                </div>
            </div>

            <div class="col-md-6 col-xl-4">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-body p-4">
                        <div class="d-flex justify-content-between align-items-center mb-2">
                            <div class="d-flex align-items-center gap-2">
                                <div class="user-avatar-circle" style="width: 32px; height: 32px; font-size: 0.8rem; background: #16A34A;">B</div>
                                <div class="fw-bold text-dark">Trần Thị B</div>
                            </div>
                            <div class="text-warning small">
                                <i class="bi bi-star-fill"></i><i class="bi bi-star-fill"></i><i class="bi bi-star-fill"></i><i class="bi bi-star-fill"></i><i class="bi bi-star-fill"></i>
                            </div>
                        </div>
                        <span class="badge badge-subtle-info mb-2">Rửa xe chi tiết & Hút bụi</span>
                        <p class="text-secondary small mb-2">
                            "Xe rửa sạch sẽ từ trong ra ngoài, khoang máy và nội thất được hút bụi rất kỹ. Phòng chờ mát mẻ, có nước uống miễn phí."
                        </p>
                        <small class="text-muted d-block pt-2 border-top"><i class="bi bi-calendar3 me-1"></i>Đánh giá ngày: 27/11/2026</small>
                    </div>
                </div>
            </div>

            <div class="col-md-6 col-xl-4">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-body p-4">
                        <div class="d-flex justify-content-between align-items-center mb-2">
                            <div class="d-flex align-items-center gap-2">
                                <div class="user-avatar-circle" style="width: 32px; height: 32px; font-size: 0.8rem; background: #D97706;">C</div>
                                <div class="fw-bold text-dark">Lê Hoàng C</div>
                            </div>
                            <div class="text-warning small">
                                <i class="bi bi-star-fill"></i><i class="bi bi-star-fill"></i><i class="bi bi-star-fill"></i><i class="bi bi-star-fill"></i><i class="bi bi-star-half"></i>
                            </div>
                        </div>
                        <span class="badge badge-subtle-warning mb-2">Thay dầu & Bảo dưỡng định kỳ</span>
                        <p class="text-secondary small mb-2">
                            "Kỹ thuật viên thao tác chuyên nghiệp, kiểm tra an toàn gầm bệ kỹ lưỡng. Sẽ tiếp tục ủng hộ xưởng ở các lần bảo dưỡng sau."
                        </p>
                        <small class="text-muted d-block pt-2 border-top"><i class="bi bi-calendar3 me-1"></i>Đánh giá ngày: 25/11/2026</small>
                    </div>
                </div>
            </div>
        </div>
    </div>
</main>

<%@ include file="../layout/footer.jspf" %>
