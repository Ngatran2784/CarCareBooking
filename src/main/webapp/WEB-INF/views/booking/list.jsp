
<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>

<c:set var="pageTitle" value="Danh sách lịch hẹn - CarCareBooking" />

<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main id="main-content" class="content-wrapper">
    <div class="${isCustomer ? 'customer-portal-container' : 'container-fluid px-md-4'} py-3">

        <c:if test="${not empty successMessage}">
            <div class="alert alert-success alert-dismissible fade show"
                 role="alert">
                <i class="bi bi-check-circle-fill me-2"></i>
                <c:out value="${successMessage}" />
                <button type="button" class="btn-close"
                        data-bs-dismiss="alert"></button>
            </div>
        </c:if>

        <div class="d-flex flex-wrap justify-content-between
                    align-items-center mb-4 gap-2">
            <div>
                <h1 class="page-title fw-bold mb-1">
                    <i class="bi bi-calendar-check-fill text-primary me-2"></i>
                    <c:choose>
                        <c:when test="${isCustomer}">
                            Lịch hẹn của tôi
                        </c:when>
                        <c:otherwise>
                            Quản lý danh sách lịch hẹn
                        </c:otherwise>
                    </c:choose>
                </h1>
                <p class="text-muted small mb-0">
                    Theo dõi thông tin và trạng thái các lịch hẹn chăm sóc xe.
                </p>
            </div>

            <div class="d-flex gap-2">
                <a href="${pageContext.request.contextPath}/bookings?action=create"
                   class="btn btn-primary btn-sm">
                    <i class="bi bi-calendar-plus me-1"></i>
                    Tạo lịch hẹn mới
                </a>

                <a href="${pageContext.request.contextPath}/home"
                   class="btn btn-outline-secondary btn-sm">
                    <i class="bi bi-arrow-left me-1"></i>
                    Bảng điều khiển
                </a>
            </div>
        </div>

        <!-- Bộ lọc -->
        <div class="card border-0 shadow-sm mb-4">
            <div class="card-body p-3">
                <form method="get"
                      action="${pageContext.request.contextPath}/bookings"
                      accept-charset="UTF-8"
                      class="row g-2 align-items-center">

                    <div class="col-md-4">
                        <input type="text"
                               class="form-control"
                               name="keyword"
                               value="<c:out value='${keyword}'/>"
                               placeholder="Mã lịch, biển số, số điện thoại..." />
                    </div>

                    <div class="col-md-3">
                        <input type="date"
                               class="form-control"
                               name="date"
                               value="<c:out value='${selectedDate}'/>" />
                    </div>

                    <div class="col-md-3">
                        <select class="form-select" name="status">
                            <option value="">Tất cả trạng thái</option>
                            <option value="PENDING"
                                ${selectedStatus == 'PENDING' ? 'selected' : ''}>
                                Chờ xác nhận
                            </option>
                            <option value="CONFIRMED"
                                ${selectedStatus == 'CONFIRMED' ? 'selected' : ''}>
                                Đã xác nhận
                            </option>
                            <option value="CHECKED_IN"
                                ${selectedStatus == 'CHECKED_IN' ? 'selected' : ''}>
                                Đã tiếp nhận
                            </option>
                            <option value="IN_PROGRESS"
                                ${selectedStatus == 'IN_PROGRESS' ? 'selected' : ''}>
                                Đang thực hiện
                            </option>
                            <option value="COMPLETED"
                                ${selectedStatus == 'COMPLETED' ? 'selected' : ''}>
                                Đã hoàn thành
                            </option>
                            <option value="CANCELLED"
                                ${selectedStatus == 'CANCELLED' ? 'selected' : ''}>
                                Đã hủy
                            </option>
                        </select>
                    </div>

                    <div class="col-md-2">
                        <button type="submit" class="btn btn-primary w-100">
                            <i class="bi bi-funnel me-1"></i>
                            Lọc
                        </button>
                    </div>
                </form>
            </div>
        </div>

        <!-- Danh sách lịch hẹn -->
        <div class="card border-0 shadow-sm">
            <div class="card-header bg-white py-3">
                <strong>
                    <i class="bi bi-list-task text-primary me-2"></i>
                    Danh sách lịch hẹn
                </strong>
                <span class="text-muted small ms-2">
                    (${bookingList.size()} lịch hẹn)
                </span>
            </div>

            <div class="table-responsive">
                <table class="table table-hover align-middle mb-0" data-paginate="10">
                    <thead class="table-light">
                        <tr>
                            <th>Mã lịch</th>
                            <c:if test="${not isCustomer}">
                                <th>Khách hàng</th>
                            </c:if>
                            <th>Biển số xe</th>
                            <th>Thời gian hẹn</th>
                            <th>Dịch vụ</th>
                            <th class="text-end">Tổng tiền</th>
                            <th class="text-center">Trạng thái</th>
                            <th class="text-end">Thao tác</th>
                        </tr>
                    </thead>

                    <tbody>
                        <c:choose>
                            <c:when test="${not empty bookingList}">
                                <c:forEach var="b" items="${bookingList}">
                                    <tr>
                                        <td>
                                            <span class="fw-bold text-primary">
                                                <c:out value="${b.booking_code}" />
                                            </span>
                                        </td>

                                        <c:if test="${not isCustomer}">
                                            <td>
                                                <div class="fw-semibold">
                                                    <c:out value="${b.customer_name}" />
                                                </div>
                                                <small class="text-muted">
                                                    <c:out value="${b.customer_phone}" />
                                                </small>
                                            </td>
                                        </c:if>

                                        <td>
                                            <span class="badge bg-light text-dark">
                                                <c:out value="${b.license_plate}" />
                                            </span>
                                        </td>

                                        <td>
                                            <fmt:formatDate
                                                value="${b.booking_time}"
                                                pattern="dd/MM/yyyy HH:mm" />
                                        </td>

                                        <td>
                                            <c:out value="${b.service_names}" />
                                        </td>

                                        <td class="text-end fw-semibold">
                                            <fmt:formatNumber
                                                value="${b.total_amount}"
                                                pattern="#,##0.##" /> VNĐ
                                        </td>

                                        <td class="text-center">
                                            <c:choose>
                                                <c:when test="${b.status == 'PENDING'}">
                                                    <span class="badge bg-warning text-dark">
                                                        Chờ xác nhận
                                                    </span>
                                                </c:when>
                                                <c:when test="${b.status == 'CONFIRMED'}">
                                                    <span class="badge bg-primary">
                                                        Đã xác nhận
                                                    </span>
                                                </c:when>
                                                <c:when test="${b.status == 'CHECKED_IN'}">
                                                    <span class="badge bg-info text-dark">
                                                        Đã tiếp nhận
                                                    </span>
                                                </c:when>
                                                <c:when test="${b.status == 'IN_PROGRESS'}">
                                                    <span class="badge bg-warning text-dark">
                                                        Đang thực hiện
                                                    </span>
                                                </c:when>
                                                <c:when test="${b.status == 'COMPLETED'}">
                                                    <span class="badge bg-success">
                                                        Đã hoàn thành
                                                    </span>
                                                </c:when>
                                                <c:when test="${b.status == 'CANCELLED'}">
                                                    <span class="badge bg-danger">
                                                        Đã hủy
                                                    </span>
                                                </c:when>
                                                <c:otherwise>
                                                    <span class="badge bg-secondary">
                                                        <c:out value="${displayLabels[b.status]}" default="—" />
                                                    </span>
                                                </c:otherwise>
                                            </c:choose>
                                        </td>
                                        <td class="text-end text-nowrap">
                                            <a class="btn btn-outline-primary btn-sm"
                                               href="${pageContext.request.contextPath}/bookings?action=detail&amp;id=${b.booking_id}">
                                                Chi tiết
                                            </a>
                                            <c:choose>
                                                <c:when test="${isCustomer and (b.status == 'PENDING' or b.status == 'CONFIRMED')}">
                                                    <form method="post" action="${pageContext.request.contextPath}/bookings" class="d-inline">
                                                        <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}" />
                                                        <input type="hidden" name="action" value="cancel" />
                                                        <input type="hidden" name="bookingId" value="${b.booking_id}" />
                                                        <button class="btn btn-outline-danger btn-sm" type="submit">Hủy</button>
                                                    </form>
                                                </c:when>
                                                <c:when test="${not isCustomer and b.status == 'PENDING'}">
                                                    <form method="post" action="${pageContext.request.contextPath}/bookings" class="d-inline">
                                                        <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}" />
                                                        <input type="hidden" name="action" value="confirm" />
                                                        <input type="hidden" name="bookingId" value="${b.booking_id}" />
                                                        <button class="btn btn-success btn-sm" type="submit">Xác nhận</button>
                                                    </form>
                                                    <form method="post" action="${pageContext.request.contextPath}/bookings" class="d-inline">
                                                        <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}" />
                                                        <input type="hidden" name="action" value="reject" />
                                                        <input type="hidden" name="bookingId" value="${b.booking_id}" />
                                                        <button class="btn btn-outline-danger btn-sm" type="submit">Từ chối</button>
                                                    </form>
                                                </c:when>
                                            </c:choose>
                                        </td>
                                    </tr>
                                </c:forEach>
                            </c:when>

                            <c:otherwise>
                                <tr>
                                    <td colspan="${isCustomer ? 7 : 8}"
                                        class="text-center py-5">
                                        <i class="bi bi-calendar-x text-muted"
                                           style="font-size: 2.5rem;"></i>
                                        <p class="fw-semibold mt-3 mb-1">
                                            Chưa có lịch hẹn nào
                                        </p>
                                        <p class="text-muted small">
                                            Chưa tìm thấy lịch hẹn phù hợp với điều kiện tra cứu.
                                        </p>
                                        <a href="${pageContext.request.contextPath}/bookings?action=create"
                                           class="btn btn-primary btn-sm">
                                            <i class="bi bi-calendar-plus me-1"></i>
                                            Đặt lịch ngay
                                        </a>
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
