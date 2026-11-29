<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Quản lý Lịch hẹn - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main class="content-wrapper">
    <div class="container-fluid ${isCustomer ? 'px-md-4 py-3' : ''}">
        <!-- Tiêu đề trang & Nút tác vụ -->
        <div class="d-flex flex-wrap justify-content-between align-items-center mb-4 gap-2">
            <div>
                <h3 class="fw-bold mb-1"><i class="bi bi-calendar-check-fill text-primary me-2"></i>Quản lý danh sách lịch hẹn</h3>
                <p class="text-muted small mb-0">Theo dõi, tiếp nhận và điều phối các lượt đặt lịch chăm sóc xe trực tuyến</p>
            </div>
            <div class="d-flex gap-2">
                <a href="${pageContext.request.contextPath}/bookings?action=create" class="btn btn-primary btn-sm px-3 shadow-sm">
                    <i class="bi bi-calendar2-plus me-1"></i> Tạo lịch hẹn mới
                </a>
                <a href="${pageContext.request.contextPath}/home" class="btn btn-outline-secondary btn-sm">
                    <i class="bi bi-arrow-left me-1"></i> Bảng điều khiển
                </a>
            </div>
        </div>

        <!-- Bộ lọc tìm kiếm lịch hẹn -->
        <div class="card border-0 shadow-sm mb-4">
            <div class="card-body p-3">
                <form method="get" action="${pageContext.request.contextPath}/bookings" class="row g-2 align-items-center">
                    <div class="col-md-4">
                        <div class="input-group">
                            <span class="input-group-text"><i class="bi bi-search text-muted"></i></span>
                            <input type="text" class="form-control" name="keyword" placeholder="Mã lịch, biển số, SĐT khách..." />
                        </div>
                    </div>
                    <div class="col-md-3">
                        <input type="date" class="form-control" name="date" />
                    </div>
                    <div class="col-md-3">
                        <select class="form-select" name="status">
                            <option value="">-- Tất cả trạng thái --</option>
                            <option value="PENDING">Chờ xác nhận</option>
                            <option value="CONFIRMED">Đã xác nhận</option>
                            <option value="IN_PROGRESS">Đang thực hiện</option>
                            <option value="COMPLETED">Đã hoàn thành</option>
                            <option value="CANCELLED">Đã hủy</option>
                        </select>
                    </div>
                    <div class="col-md-2">
                        <button type="submit" class="btn btn-primary w-100">
                            <i class="bi bi-funnel me-1"></i> Lọc dữ liệu
                        </button>
                    </div>
                </form>
            </div>
        </div>

        <!-- Bảng danh sách lịch hẹn chuẩn SaaS -->
        <div class="card border-0 shadow-sm">
            <div class="card-header bg-white py-3 d-flex justify-content-between align-items-center">
                <span class="fw-bold text-dark"><i class="bi bi-list-task me-2 text-primary"></i>Danh sách lịch hẹn trong hệ thống</span>
            </div>
            <div class="table-responsive">
                <table class="table table-hover align-middle mb-0">
                    <thead>
                        <tr>
                            <th style="width: 100px;">Mã hẹn</th>
                            <th>Khách hàng</th>
                            <th>Biển số xe</th>
                            <th>Thời gian hẹn</th>
                            <th>Dịch vụ yêu cầu</th>
                            <th class="text-center">Khoang</th>
                            <th class="text-center">Trạng thái</th>
                            <th class="text-end" style="width: 140px;">Thao tác</th>
                        </tr>
                    </thead>
                    <tbody>
                        <c:choose>
                            <c:when test="${not empty bookingList}">
                                <c:forEach var="b" items="${bookingList}">
                                    <tr>
                                        <td><span class="badge badge-subtle-secondary font-monospace">#<c:out value="${b.bookingId}" /></span></td>
                                        <td>
                                            <div class="fw-bold text-dark"><c:out value="${b.customerName}" /></div>
                                            <small class="text-muted"><c:out value="${b.customerPhone}" /></small>
                                        </td>
                                        <td>
                                            <span class="badge badge-subtle-secondary font-monospace"><c:out value="${b.licensePlate}" /></span>
                                        </td>
                                        <td>
                                            <div class="fw-semibold text-dark"><c:out value="${b.bookingTime}" /></div>
                                            <small class="text-muted"><c:out value="${b.bookingDate}" /></small>
                                        </td>
                                        <td><c:out value="${b.serviceName}" /></td>
                                        <td class="text-center">
                                            <span class="badge badge-subtle-info"><c:out value="${not empty b.bayName ? b.bayName : 'Chưa xếp'}" /></span>
                                        </td>
                                        <td class="text-center">
                                            <c:choose>
                                                <c:when test="${b.status == 'CONFIRMED'}"><span class="badge badge-subtle-primary">Đã xác nhận</span></c:when>
                                                <c:when test="${b.status == 'IN_PROGRESS'}"><span class="badge badge-subtle-warning">Đang chăm sóc</span></c:when>
                                                <c:when test="${b.status == 'COMPLETED'}"><span class="badge badge-subtle-success">Hoàn thành</span></c:when>
                                                <c:when test="${b.status == 'CANCELLED'}"><span class="badge badge-subtle-danger">Đã hủy</span></c:when>
                                                <c:otherwise><span class="badge badge-subtle-secondary">Chờ duyệt</span></c:otherwise>
                                            </c:choose>
                                        </td>
                                        <td class="text-end">
                                            <div class="btn-group btn-group-sm">
                                                <a href="${pageContext.request.contextPath}/bookings?action=detail&id=${b.bookingId}" class="btn btn-outline-primary" title="Xem chi tiết">
                                                    <i class="bi bi-eye"></i>
                                                </a>
                                            </div>
                                        </td>
                                    </tr>
                                </c:forEach>
                            </c:when>
                            <c:otherwise>
                                <tr>
                                    <td colspan="8">
                                        <div class="empty-state py-5">
                                            <div class="empty-state-icon"><i class="bi bi-calendar-x"></i></div>
                                            <div class="empty-state-title">Chưa có lịch hẹn nào</div>
                                            <div class="empty-state-text">Hiện tại chưa có lịch hẹn nào được ghi nhận theo tiêu chí tra cứu.</div>
                                            <a href="${pageContext.request.contextPath}/bookings?action=create" class="btn btn-primary btn-sm">
                                                <i class="bi bi-calendar-plus me-1"></i> Tạo lịch hẹn ngay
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
