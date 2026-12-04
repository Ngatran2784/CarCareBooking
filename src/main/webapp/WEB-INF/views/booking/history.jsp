<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<c:set var="pageTitle" value="Theo dõi và lịch sử đặt lịch - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main id="main-content" class="content-wrapper">
    <div class="${isCustomer ? 'customer-portal-container' : 'container-fluid px-md-4'} py-3">
        <div class="d-flex flex-wrap justify-content-between align-items-center mb-4 gap-2">
            <div>
                <h1 class="page-title fw-bold mb-1"><i class="bi bi-clock-history text-primary me-2"></i>
                    <c:choose><c:when test="${isCustomer}">Theo dõi và lịch sử đặt lịch của tôi</c:when><c:otherwise>Tra cứu lịch sử đặt lịch</c:otherwise></c:choose>
                </h1>
                <p class="text-muted small mb-0">Xem trạng thái hiện tại và lần cập nhật gần nhất của từng lịch hẹn.</p>
            </div>
            <div class="d-flex gap-2">
                <a href="${pageContext.request.contextPath}/bookings?action=create" class="btn btn-primary btn-sm">
                    <i class="bi bi-calendar2-plus me-1"></i> Đặt lịch mới
                </a>
                <a href="${pageContext.request.contextPath}/bookings" class="btn btn-outline-secondary btn-sm">Danh sách lịch hẹn</a>
            </div>
        </div>

        <section class="card border-0 shadow-sm mb-4">
            <div class="card-body">
                <form method="get" action="${pageContext.request.contextPath}/booking-history" class="row g-2 align-items-center">
                    <div class="col-md-4"><input class="form-control" type="search" name="keyword" value="<c:out value='${keyword}'/>" placeholder="Mã lịch hoặc biển số xe" /></div>
                    <div class="col-md-3"><input class="form-control" type="date" name="date" value="<c:out value='${selectedDate}'/>" aria-label="Ngày hẹn" /></div>
                    <div class="col-md-3">
                        <select class="form-select" name="status" aria-label="Trạng thái">
                            <option value="">Tất cả trạng thái</option>
                            <option value="PENDING" ${selectedStatus == 'PENDING' ? 'selected' : ''}>Chờ xác nhận</option>
                            <option value="CONFIRMED" ${selectedStatus == 'CONFIRMED' ? 'selected' : ''}>Đã xác nhận</option>
                            <option value="CHECKED_IN" ${selectedStatus == 'CHECKED_IN' ? 'selected' : ''}>Đã tiếp nhận</option>
                            <option value="IN_PROGRESS" ${selectedStatus == 'IN_PROGRESS' ? 'selected' : ''}>Đang thực hiện</option>
                            <option value="COMPLETED" ${selectedStatus == 'COMPLETED' ? 'selected' : ''}>Đã hoàn thành</option>
                            <option value="CANCELLED" ${selectedStatus == 'CANCELLED' ? 'selected' : ''}>Đã hủy</option>
                        </select>
                    </div>
                    <div class="col-md-2 d-grid"><button class="btn btn-primary" type="submit"><i class="bi bi-funnel me-1"></i>Lọc</button></div>
                </form>
            </div>
        </section>

        <section class="card border-0 shadow-sm">
            <div class="card-header bg-white py-3"><strong>Danh sách lịch hẹn</strong><span class="text-muted small ms-2">(<c:out value="${historyList.size()}" />)</span></div>
            <div class="table-responsive">
                <table class="table table-hover align-middle mb-0" data-paginate="10">
                    <thead class="table-light"><tr>
                        <th>Mã lịch</th>
                        <c:if test="${not isCustomer}"><th>Khách hàng</th></c:if>
                        <th>Phương tiện</th><th>Dịch vụ</th><th>Thời gian hẹn</th>
                        <th class="text-end">Tổng tiền</th><th>Trạng thái và cập nhật gần nhất</th><th></th>
                    </tr></thead>
                    <tbody>
                        <c:choose>
                            <c:when test="${not empty historyList}">
                                <c:forEach var="h" items="${historyList}">
                                    <tr>
                                        <td class="fw-semibold"><c:out value="${h.booking_code}" /></td>
                                        <c:if test="${not isCustomer}"><td><c:out value="${h.customer_name}" /><br/><small class="text-muted"><c:out value="${h.customer_phone}" /></small></td></c:if>
                                        <td><c:out value="${h.license_plate}" /></td>
                                        <td><c:out value="${h.service_names}" /></td>
                                        <td><fmt:formatDate value="${h.booking_time}" pattern="dd/MM/yyyy HH:mm" /></td>
                                        <td class="text-end"><fmt:formatNumber value="${h.total_amount}" pattern="#,##0.##" /> VNĐ</td>
                                        <td>
                                            <c:choose>
                                                <c:when test="${h.status == 'PENDING'}"><span class="badge bg-warning text-dark">Chờ xác nhận</span></c:when>
                                                <c:when test="${h.status == 'CONFIRMED'}"><span class="badge bg-primary">Đã xác nhận</span></c:when>
                                                <c:when test="${h.status == 'CHECKED_IN'}"><span class="badge bg-info text-dark">Đã tiếp nhận</span></c:when>
                                                <c:when test="${h.status == 'IN_PROGRESS'}"><span class="badge bg-warning text-dark">Đang thực hiện</span></c:when>
                                                <c:when test="${h.status == 'COMPLETED'}"><span class="badge bg-success">Đã hoàn thành</span></c:when>
                                                <c:when test="${h.status == 'CANCELLED'}"><span class="badge bg-danger">Đã hủy</span></c:when>
                                                <c:otherwise><span class="badge bg-secondary"><c:out value="${displayLabels[h.status]}" default="—" /></span></c:otherwise>
                                            </c:choose>
                                            <c:if test="${not empty h.last_status_change}"><div class="small text-muted mt-1"><fmt:formatDate value="${h.last_status_change}" pattern="dd/MM/yyyy HH:mm" /></div></c:if>
                                            <c:if test="${not empty h.last_status_comment}"><div class="small"><c:out value="${h.last_status_comment}" /></div></c:if>
                                        </td>
                                        <td class="text-end"><a class="btn btn-outline-primary btn-sm" href="${pageContext.request.contextPath}/bookings?action=detail&amp;id=${h.booking_id}"><i class="bi bi-eye me-1"></i>Chi tiết</a></td>
                                    </tr>
                                </c:forEach>
                            </c:when>
                            <c:otherwise><tr><td colspan="${isCustomer ? 7 : 8}" class="text-center py-5">
                                <i class="bi bi-calendar-x text-muted" style="font-size:2rem"></i>
                                <p class="fw-semibold mt-3 mb-1">Chưa có lịch hẹn phù hợp</p>
                                <p class="text-muted small">Các lịch hẹn và cập nhật trạng thái sẽ xuất hiện tại đây.</p>
                                <a href="${pageContext.request.contextPath}/bookings?action=create" class="btn btn-primary btn-sm">Đặt lịch hẹn</a>
                            </td></tr></c:otherwise>
                        </c:choose>
                    </tbody>
                </table>
            </div>
        </section>
    </div>
</main>
<%@ include file="../layout/footer.jspf" %>
