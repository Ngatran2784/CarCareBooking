<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Lịch sử đặt lịch & dịch vụ - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main class="content-wrapper">
    <div class="container-fluid ${isCustomer ? 'px-md-4 py-3' : ''}">
        <!-- Tiêu đề trang -->
        <div class="d-flex flex-wrap justify-content-between align-items-center mb-4 gap-2">
            <div>
                <h3 class="fw-bold mb-1"><i class="bi bi-clock-history text-primary me-2"></i>Lịch sử đặt lịch & Dịch vụ của tôi</h3>
                <p class="text-muted small mb-0">Theo dõi tiến độ chăm sóc xe thời gian thực và lịch sử các hóa đơn bảo dưỡng đã hoàn thành</p>
            </div>
            <div class="d-flex gap-2">
                <a href="${pageContext.request.contextPath}/bookings" class="btn btn-primary btn-sm px-3 shadow-sm">
                    <i class="bi bi-calendar2-plus me-1"></i> Đặt lịch hẹn mới
                </a>
                <a href="${pageContext.request.contextPath}/home" class="btn btn-outline-secondary btn-sm">
                    <i class="bi bi-arrow-left me-1"></i> Bảng điều khiển
                </a>
            </div>
        </div>

        <!-- Bảng lịch sử dịch vụ -->
        <div class="card border-0 shadow-sm">
            <div class="card-header bg-white py-3 d-flex justify-content-between align-items-center">
                <span class="fw-bold text-dark"><i class="bi bi-list-stars me-2 text-primary"></i>Danh sách lượt chăm sóc xe</span>
            </div>
            <div class="table-responsive">
                <table class="table table-hover align-middle mb-0">
                    <thead>
                        <tr>
                            <th style="width: 110px;">Mã lịch</th>
                            <th>Phương tiện</th>
                            <th>Gói dịch vụ</th>
                            <th>Ngày hẹn & Giờ</th>
                            <th class="text-center">Khoang bãi</th>
                            <th class="text-center">Trạng thái</th>
                            <th class="text-end" style="width: 140px;">Thao tác</th>
                        </tr>
                    </thead>
                    <tbody>
                        <c:choose>
                            <c:when test="${not empty historyList}">
                                <c:forEach var="h" items="${historyList}">
                                    <tr>
                                        <td><span class="badge badge-subtle-secondary font-monospace">#<c:out value="${h.bookingId}" /></span></td>
                                        <td>
                                            <div class="fw-bold text-dark font-monospace"><c:out value="${h.licensePlate}" /></div>
                                            <small class="text-muted"><c:out value="${h.vehicleBrand}" /> <c:out value="${h.vehicleModel}" /></small>
                                        </td>
                                        <td><div class="fw-semibold text-dark"><c:out value="${h.serviceName}" /></div></td>
                                        <td>
                                            <div class="fw-semibold text-dark"><c:out value="${h.bookingTime}" /></div>
                                            <small class="text-muted"><c:out value="${h.bookingDate}" /></small>
                                        </td>
                                        <td class="text-center">
                                            <span class="badge badge-subtle-info"><c:out value="${not empty h.bayName ? h.bayName : 'Khoang tiếp nhận'}" /></span>
                                        </td>
                                        <td class="text-center">
                                            <c:choose>
                                                <c:when test="${h.status == 'COMPLETED'}"><span class="badge badge-subtle-success"><i class="bi bi-check-circle-fill me-1"></i>Hoàn tất</span></c:when>
                                                <c:when test="${h.status == 'IN_PROGRESS'}"><span class="badge badge-subtle-warning"><i class="bi bi-tools me-1"></i>Đang chăm sóc</span></c:when>
                                                <c:when test="${h.status == 'CANCELLED'}"><span class="badge badge-subtle-danger"><i class="bi bi-x-circle me-1"></i>Đã hủy</span></c:when>
                                                <c:otherwise><span class="badge badge-subtle-primary"><i class="bi bi-calendar-event me-1"></i>Đã xác nhận</span></c:otherwise>
                                            </c:choose>
                                        </td>
                                        <td class="text-end">
                                            <a href="${pageContext.request.contextPath}/bookings?action=detail&id=${h.bookingId}" class="btn btn-outline-primary btn-sm">
                                                <i class="bi bi-eye me-1"></i> Chi tiết
                                            </a>
                                        </td>
                                    </tr>
                                </c:forEach>
                            </c:when>
                            <c:otherwise>
                                <tr>
                                    <td colspan="7">
                                        <div class="empty-state py-5">
                                            <div class="empty-state-icon"><i class="bi bi-clock-history"></i></div>
                                            <div class="empty-state-title">Chưa có lịch sử dịch vụ</div>
                                            <div class="empty-state-text">Bạn chưa thực hiện lượt đặt lịch nào. Hãy đặt lịch chăm sóc xe đầu tiên ngay hôm nay!</div>
                                            <a href="${pageContext.request.contextPath}/bookings" class="btn btn-primary btn-sm">
                                                <i class="bi bi-calendar2-plus me-1"></i> Đặt lịch hẹn ngay
                                            </a>
                                        </div>
                                    </td>
                                </tr>
                            </c:otherwise>
                        </c:choose>
                    </tbody>
                </table>
            </div>
        </div>
    </div>
</main>

<%@ include file="../layout/footer.jspf" %>
