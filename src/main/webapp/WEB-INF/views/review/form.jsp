<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="com.carcare.util.FormatUtil" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Gửi đánh giá dịch vụ - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<style>
.star-rating-group {
    display: inline-flex;
    flex-direction: row-reverse;
    gap: 0.35rem;
}
.star-rating-group input {
    display: none;
}
.star-rating-group label {
    font-size: 2rem;
    color: #CBD5E1;
    cursor: pointer;
    transition: color 0.15s ease;
}
.star-rating-group input:checked ~ label,
.star-rating-group label:hover,
.star-rating-group label:hover ~ label {
    color: #F59E0B;
}
</style>

<main id="main-content" class="content-wrapper">
    <div class="container-fluid px-md-4 py-3" style="max-width: 760px;">
        <div class="d-flex justify-content-between align-items-center mb-4">
            <div>
                <h1 class="page-title fw-bold mb-1"><i class="bi bi-star-fill text-warning me-2"></i>Đánh giá chất lượng dịch vụ</h1>
                <p class="text-muted small mb-0">Mỗi lịch hẹn hoàn tất được đánh giá một lần để ghi nhận phản hồi trung thực nhất</p>
            </div>
            <a href="${ctx}/reviews" class="btn btn-outline-secondary btn-sm">
                <i class="bi bi-arrow-left me-1"></i> Quay lại
            </a>
        </div>

        <c:if test="${not empty errorMessage}">
            <div class="alert alert-danger alert-dismissible fade show" role="alert">
                <i class="bi bi-exclamation-triangle-fill me-2"></i><c:out value="${errorMessage}" />
                <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Đóng"></button>
            </div>
        </c:if>

        <!-- Thông tin lịch hẹn được đánh giá -->
        <div class="card border-0 shadow-sm mb-4">
            <div class="card-body">
                <div class="row g-3">
                    <div class="col-md-6">
                        <div class="small text-muted text-uppercase fw-semibold">Lịch hẹn</div>
                        <div class="fw-bold text-primary font-monospace"><c:out value="${bookingContext.bookingCode}" /></div>
                        <div class="small text-muted">${FormatUtil.formatDateTime(bookingContext.bookingTime)}</div>
                    </div>
                    <div class="col-md-6">
                        <div class="small text-muted text-uppercase fw-semibold">Phương tiện</div>
                        <div class="fw-bold"><c:out value="${bookingContext.licensePlate}" /> &middot; <c:out value="${bookingContext.vehicleInfo}" /></div>
                        <div class="small text-muted">Dịch vụ: <c:out value="${bookingContext.serviceSummary}" /></div>
                    </div>
                </div>
            </div>
        </div>

        <!-- Form đánh giá 1-5 sao -->
        <div class="card border-0 shadow-sm">
            <div class="card-body p-4">
                <form method="post" action="${ctx}/reviews" id="reviewForm">
                    <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}">
                    <input type="hidden" name="bookingId" value="${bookingContext.bookingId}">

                    <div class="mb-4 text-center">
                        <label class="form-label fw-bold d-block mb-2">Mức độ hài lòng của quý khách (1 - 5 sao) <span class="text-danger">*</span></label>
                        <div class="star-rating-group" role="radiogroup" aria-label="Chọn số sao đánh giá">
                            <input type="radio" id="star5" name="rating" value="5" checked required>
                            <label for="star5" title="5 sao - Tuyệt vời"><i class="bi bi-star-fill"></i></label>
                            <input type="radio" id="star4" name="rating" value="4">
                            <label for="star4" title="4 sao - Hài lòng"><i class="bi bi-star-fill"></i></label>
                            <input type="radio" id="star3" name="rating" value="3">
                            <label for="star3" title="3 sao - Bình thường"><i class="bi bi-star-fill"></i></label>
                            <input type="radio" id="star2" name="rating" value="2">
                            <label for="star2" title="2 sao - Chưa hài lòng"><i class="bi bi-star-fill"></i></label>
                            <input type="radio" id="star1" name="rating" value="1">
                            <label for="star1" title="1 sao - Rất tệ"><i class="bi bi-star-fill"></i></label>
                        </div>
                        <div class="small text-muted mt-1" id="ratingLabel">5 sao — Rất hài lòng</div>
                    </div>

                    <div class="mb-4">
                        <label for="comment" class="form-label fw-semibold">Nhận xét chi tiết</label>
                        <textarea name="comment" id="comment" class="form-control" rows="4" maxlength="1000"
                                  placeholder="Chia sẻ cảm nhận về chất lượng chăm sóc xe, thái độ phục vụ, thời gian bàn giao..."></textarea>
                        <div class="form-text">Tối đa 1.000 ký tự.</div>
                    </div>

                    <div class="d-flex justify-content-end gap-2">
                        <a href="${ctx}/reviews" class="btn btn-outline-secondary">Hủy</a>
                        <button type="submit" class="btn btn-primary fw-semibold px-4">
                            <i class="bi bi-send-fill me-1"></i> Gửi đánh giá
                        </button>
                    </div>
                </form>
            </div>
        </div>
    </div>
</main>

<script>
(function () {
    const labels = {
        '5': '5 sao — Rất hài lòng',
        '4': '4 sao — Hài lòng',
        '3': '3 sao — Bình thường',
        '2': '2 sao — Chưa hài lòng',
        '1': '1 sao — Rất không hài lòng'
    };
    const labelEl = document.getElementById('ratingLabel');
    document.querySelectorAll('input[name="rating"]').forEach(function (radio) {
        radio.addEventListener('change', function () {
            if (labelEl) labelEl.textContent = labels[this.value] || '';
        });
    });
})();
</script>

<%@ include file="../layout/footer.jspf" %>
