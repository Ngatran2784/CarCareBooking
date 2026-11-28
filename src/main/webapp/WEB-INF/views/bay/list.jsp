<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Quản lý Khoang & Cầu dịch vụ - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main class="content-wrapper">
    <div class="container-fluid">
        <!-- Tiêu đề trang -->
        <div class="d-flex flex-wrap justify-content-between align-items-center mb-4 gap-2">
            <div>
                <h3 class="fw-bold mb-1"><i class="bi bi-bounding-box text-primary me-2"></i>Quản lý Khoang & Cầu dịch vụ</h3>
                <p class="text-muted small mb-0">Theo dõi trạng thái thời gian thực của các khoang rửa xe, detailing và cầu nâng kỹ thuật</p>
            </div>
            <div>
                <a href="${pageContext.request.contextPath}/home" class="btn btn-outline-secondary btn-sm">
                    <i class="bi bi-arrow-left me-1"></i> Bảng điều khiển
                </a>
            </div>
        </div>

        <!-- Trực quan hóa sơ đồ khoang xưởng (Workshop Bay Visual Grid) -->
        <div class="row g-3 mb-4">
            <c:choose>
                <c:when test="${not empty bayList}">
                    <c:forEach var="b" items="${bayList}">
                        <div class="col-md-6 col-xl-4">
                            <div class="card h-100 border-0 shadow-sm" style="border-top: 4px solid ${b.status == 'AVAILABLE' ? 'var(--color-success)' : (b.status == 'OCCUPIED' ? 'var(--color-danger)' : 'var(--color-warning)')} !important;">
                                <div class="card-body p-4">
                                    <div class="d-flex justify-content-between align-items-start mb-3">
                                        <div>
                                            <span class="badge badge-subtle-secondary mb-1">Mã khoang: #<c:out value="${b.bayId}" /></span>
                                            <h5 class="fw-bold text-dark mb-0"><c:out value="${b.bayName}" /></h5>
                                        </div>
                                        <c:choose>
                                            <c:when test="${b.status == 'AVAILABLE'}">
                                                <span class="badge badge-subtle-success"><i class="bi bi-check-circle-fill me-1"></i>Trống</span>
                                            </c:when>
                                            <c:when test="${b.status == 'OCCUPIED'}">
                                                <span class="badge badge-subtle-danger"><i class="bi bi-cone-striped me-1"></i>Đang phục vụ</span>
                                            </c:when>
                                            <c:otherwise>
                                                <span class="badge badge-subtle-warning"><i class="bi bi-wrench-adjustable me-1"></i>Bảo trì</span>
                                            </c:otherwise>
                                        </c:choose>
                                    </div>
                                    <div class="p-2 bg-light rounded border mb-3 small d-flex justify-content-between">
                                        <span class="text-muted">Phân loại khu vực:</span>
                                        <strong class="text-dark"><c:out value="${b.bayType}" /></strong>
                                    </div>
                                    <div class="d-flex justify-content-between align-items-center pt-2 border-top">
                                        <small class="text-muted"><i class="bi bi-clock me-1"></i>Cập nhật tự động</small>
                                        <c:if test="${isAdminOrManager}">
                                            <span class="badge badge-subtle-primary">Cấu hình sẵn</span>
                                        </c:if>
                                    </div>
                                </div>
                            </div>
                        </div>
                    </c:forEach>
                </c:when>
                <c:otherwise>
                    <div class="col-12">
                        <div class="empty-state py-5 bg-white rounded border">
                            <div class="empty-state-icon"><i class="bi bi-bounding-box"></i></div>
                            <div class="empty-state-title">Chưa có thông tin khoang</div>
                            <div class="empty-state-text">Hệ thống chưa ghi nhận khoang dịch vụ nào trong cơ sở dữ liệu.</div>
                        </div>
                    </div>
                </c:otherwise>
            </c:choose>
        </div>
    </div>
</main>

<%@ include file="../layout/footer.jspf" %>
