<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Bảng điều phối xưởng - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main id="main-content" class="content-wrapper">
    <div class="container-fluid py-3">
        <div class="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4">
            <div>
                <h1 class="page-title fw-bold mb-1"><i class="bi bi-diagram-3 text-primary me-2"></i>Bảng điều phối khoang &amp; kỹ thuật viên</h1>
                <p class="text-muted small mb-0">Trạng thái khoang trực tiếp từ CSDL, hỗ trợ điều phối nhiều công đoạn theo loại khoang, kỹ năng và ca trực.</p>
            </div>
            <form method="get" action="${ctx}/dispatch" class="d-flex flex-wrap align-items-center gap-2">
                <input type="date" name="date" class="form-control form-control-sm" value="<c:out value='${selectedDate}' />" aria-label="Chọn ngày điều phối" />
                <button type="submit" class="btn btn-primary btn-sm text-nowrap"><i class="bi bi-funnel me-1"></i>Lọc ngày</button>
                <a href="${ctx}/dispatch" class="btn btn-outline-secondary btn-sm text-nowrap">Tất cả lịch chờ</a>
            </form>
        </div>

        <c:if test="${not empty successMessage}">
            <div class="alert alert-success alert-dismissible fade show" role="status">
                <i class="bi bi-check-circle me-2"></i><c:out value="${successMessage}" />
                <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Đóng"></button>
            </div>
        </c:if>
        <c:if test="${not empty errorMessage}">
            <div class="alert alert-danger alert-dismissible fade show" role="alert">
                <i class="bi bi-exclamation-triangle me-2"></i><c:out value="${errorMessage}" />
                <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Đóng"></button>
            </div>
        </c:if>

        <!-- Tổng quan khoang trực tiếp -->
        <div class="row g-3 mb-4">
            <div class="col-sm-4">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-body d-flex align-items-center justify-content-between">
                        <div>
                            <div class="text-muted small">Khoang sẵn sàng</div>
                            <div class="fs-3 fw-bold text-success"><c:out value="${availBayCount}" /></div>
                        </div>
                        <span class="badge bg-success-subtle text-success p-3 rounded-3"><i class="bi bi-check2-circle fs-4"></i></span>
                    </div>
                </div>
            </div>
            <div class="col-sm-4">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-body d-flex align-items-center justify-content-between">
                        <div>
                            <div class="text-muted small">Khoang đang thi công</div>
                            <div class="fs-3 fw-bold text-primary"><c:out value="${occupiedBayCount}" /></div>
                        </div>
                        <span class="badge bg-primary-subtle text-primary p-3 rounded-3"><i class="bi bi-tools fs-4"></i></span>
                    </div>
                </div>
            </div>
            <div class="col-sm-4">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-body d-flex align-items-center justify-content-between">
                        <div>
                            <div class="text-muted small">Khoang đang bảo trì</div>
                            <div class="fs-3 fw-bold text-warning"><c:out value="${maintenanceBayCount}" /></div>
                        </div>
                        <span class="badge bg-warning-subtle text-warning-emphasis p-3 rounded-3"><i class="bi bi-wrench-adjustable fs-4"></i></span>
                    </div>
                </div>
            </div>
        </div>

        <!-- Sơ đồ khoang thực tế -->
        <div class="card border-0 shadow-sm mb-4">
            <div class="card-header bg-white py-3 d-flex justify-content-between align-items-center">
                <h5 class="fw-bold mb-0"><i class="bi bi-bounding-box me-2 text-primary"></i>Trạng thái khoang dịch vụ thời gian thực</h5>
                <span class="text-muted small"><c:out value="${bays.size()}" /> khoang trong hệ thống</span>
            </div>
            <div class="card-body">
                <div class="row g-3">
                    <c:forEach var="bay" items="${bays}">
                        <div class="col-md-6 col-xl-4">
                            <div class="border rounded-3 p-3 h-100 ${bay.effectiveStatus == 'AVAILABLE' ? 'border-success-subtle bg-success-subtle bg-opacity-10' : (bay.effectiveStatus == 'OCCUPIED' ? 'border-primary-subtle bg-primary-subtle bg-opacity-10' : 'border-warning-subtle bg-warning-subtle bg-opacity-10')}">
                                <div class="d-flex justify-content-between align-items-start gap-2 mb-2">
                                    <div>
                                        <div class="fw-bold"><c:out value="${bay.bayName}" /></div>
                                        <span class="badge bg-light text-dark border small">
                                            <c:choose>
                                                <c:when test="${bay.bayType == 'WASHING'}">Khoang rửa xe</c:when>
                                                <c:when test="${bay.bayType == 'DETAILING'}">Khoang chăm sóc sơn</c:when>
                                                <c:when test="${bay.bayType == 'MECHANICAL'}">Cầu nâng kỹ thuật</c:when>
                                                <c:otherwise><c:out value="${displayLabels[bay.bayType]}" default="—" /></c:otherwise>
                                            </c:choose>
                                        </span>
                                    </div>
                                    <span class="badge ${bay.effectiveStatus == 'AVAILABLE' ? 'bg-success' : (bay.effectiveStatus == 'OCCUPIED' ? 'bg-primary' : 'bg-warning text-dark')}">
                                        <c:choose>
                                            <c:when test="${bay.effectiveStatus == 'AVAILABLE'}">Sẵn sàng</c:when>
                                            <c:when test="${bay.effectiveStatus == 'OCCUPIED'}">Đang thi công</c:when>
                                            <c:otherwise>Bảo trì</c:otherwise>
                                        </c:choose>
                                    </span>
                                </div>
                                <c:choose>
                                    <c:when test="${bay.effectiveStatus == 'MAINTENANCE'}">
                                        <div class="small text-muted"><i class="bi bi-cone-striped me-1"></i><c:out value="${empty bay.maintenanceReason ? 'Đang trong thời gian bảo trì định kỳ' : bay.maintenanceReason}" /></div>
                                    </c:when>
                                    <c:when test="${not empty bay.activeBookingCode}">
                                        <div class="small">
                                            <div><strong>Lịch:</strong> <c:out value="${bay.activeBookingCode}" /> · <strong>Xe:</strong> <c:out value="${bay.activePlate}" /></div>
                                            <div class="text-muted"><strong>KTV:</strong> <c:out value="${bay.activeTechName}" /></div>
                                        </div>
                                    </c:when>
                                    <c:otherwise>
                                        <div class="small text-muted">Chưa có xe được phân công vào khoang.</div>
                                    </c:otherwise>
                                </c:choose>
                            </div>
                        </div>
                    </c:forEach>
                    <c:if test="${empty bays}">
                        <div class="col-12 text-center text-muted py-4">Chưa có khoang dịch vụ nào được cấu hình.</div>
                    </c:if>
                </div>
            </div>
        </div>

        <!-- Danh sách lịch hẹn cần điều phối / đã phân công -->
        <div class="card border-0 shadow-sm mb-4">
            <div class="card-header bg-white py-3 d-flex justify-content-between align-items-center">
                <h5 class="fw-bold mb-0"><i class="bi bi-calendar2-check me-2 text-primary"></i>Lịch hẹn sẵn sàng điều phối</h5>
                <span class="badge bg-primary"><c:out value="${bookings.size()}" /> lịch</span>
            </div>
            <div class="table-responsive">
                <table class="table align-middle mb-0" data-paginate="10">
                    <thead class="table-light">
                        <tr>
                            <th>Mã lịch &amp; Giờ hẹn</th>
                            <th>Khách hàng &amp; Xe</th>
                            <th>Dịch vụ &amp; Công đoạn khoang</th>
                            <th>Trạng thái</th>
                            <th class="text-end">Điều phối</th>
                        </tr>
                    </thead>
                    <tbody>
                        <c:forEach var="bk" items="${bookings}">
                            <tr>
                                <td class="text-nowrap">
                                    <div class="fw-bold text-primary"><c:out value="${bk.bookingCode}" /></div>
                                    <div class="small text-muted"><c:out value="${bk.bookingTime}" /></div>
                                </td>
                                <td>
                                    <div class="fw-semibold"><c:out value="${bk.customerName}" /></div>
                                    <div class="small text-muted"><c:out value="${bk.licensePlate}" /> · <c:out value="${bk.vehicleLabel}" /></div>
                                </td>
                                <td>
                                    <div class="small"><c:out value="${bk.serviceNames}" /></div>
                                    <div class="small text-muted mt-1">
                                        <span class="badge bg-info-subtle text-info-emphasis"><c:out value="${bk.bayTypes}" /></span>
                                        · <c:out value="${bk.totalDuration}" /> phút
                                        · Đã phân công: <strong><c:out value="${bk.activeAssignmentCount}" />/<c:out value="${bk.stageCount}" /></strong> công đoạn
                                    </div>
                                </td>
                                <td>
                                    <span class="badge ${bk.status == 'CONFIRMED' ? 'bg-primary' : (bk.status == 'CHECKED_IN' ? 'bg-info text-dark' : 'bg-warning text-dark')}">
                                        <c:choose>
                                            <c:when test="${bk.status == 'CONFIRMED'}">Đã xác nhận</c:when>
                                            <c:when test="${bk.status == 'CHECKED_IN'}">Đã tiếp nhận</c:when>
                                            <c:when test="${bk.status == 'IN_PROGRESS'}">Đang thực hiện</c:when>
                                            <c:otherwise><c:out value="${displayLabels[bk.status]}" default="—" /></c:otherwise>
                                        </c:choose>
                                    </span>
                                </td>
                                <td class="text-end text-nowrap">
                                    <a href="${ctx}/dispatch?action=assign&amp;bookingId=${bk.bookingId}" class="btn btn-sm btn-primary">
                                        <i class="bi bi-sliders me-1"></i>Phân công / Chuyển đổi
                                    </a>
                                </td>
                            </tr>
                        </c:forEach>
                        <c:if test="${empty bookings}">
                            <tr><td colspan="5" class="text-center text-muted py-4">Không có lịch hẹn nào đang ở trạng thái Đã xác nhận / Đã tiếp nhận / Đang thi công.</td></tr>
                        </c:if>
                    </tbody>
                </table>
            </div>
        </div>

        <!-- Lịch phân công trong ngày -->
        <div class="card border-0 shadow-sm">
            <div class="card-header bg-white py-3 d-flex justify-content-between align-items-center">
                <h5 class="fw-bold mb-0"><i class="bi bi-clock-history me-2 text-primary"></i>Lịch phân công ngày <c:out value="${selectedDate}" /></h5>
                <span class="badge bg-secondary"><c:out value="${dayAssignments.size()}" /> lượt</span>
            </div>
            <div class="table-responsive">
                <table class="table align-middle mb-0" data-paginate="10">
                    <thead class="table-light">
                        <tr>
                            <th>Khung giờ</th>
                            <th>Khoang</th>
                            <th>Kỹ thuật viên</th>
                            <th>Lịch hẹn &amp; Xe</th>
                            <th>Trạng thái</th>
                            <th class="text-end">Thao tác</th>
                        </tr>
                    </thead>
                    <tbody>
                        <c:forEach var="asg" items="${dayAssignments}">
                            <tr>
                                <td class="text-nowrap small"><c:out value="${asg.startTime}" /> → <c:out value="${asg.estimatedEndTime}" /></td>
                                <td><strong><c:out value="${asg.bayName}" /></strong> <span class="badge bg-light text-dark border">
                                    <c:choose>
                                        <c:when test="${asg.bayType == 'WASHING'}">Khoang rửa xe</c:when>
                                        <c:when test="${asg.bayType == 'DETAILING'}">Khoang chăm sóc sơn</c:when>
                                        <c:when test="${asg.bayType == 'MECHANICAL'}">Cầu nâng kỹ thuật</c:when>
                                        <c:otherwise><c:out value="${displayLabels[asg.bayType]}" default="—" /></c:otherwise>
                                    </c:choose>
                                </span></td>
                                <td><c:out value="${asg.techName}" /></td>
                                <td><c:out value="${asg.bookingCode}" /> · <c:out value="${asg.licensePlate}" /> (<c:out value="${asg.customerName}" />)</td>
                                <td><span class="badge bg-primary-subtle text-primary">
                                    <c:choose>
                                        <c:when test="${asg.status == 'ASSIGNED'}">Đã phân công</c:when>
                                        <c:when test="${asg.status == 'IN_PROGRESS'}">Đang thực hiện</c:when>
                                        <c:when test="${asg.status == 'COMPLETED'}">Hoàn thành</c:when>
                                        <c:when test="${asg.status == 'REASSIGNED'}">Đã chuyển đổi</c:when>
                                        <c:otherwise><c:out value="${displayLabels[asg.status]}" default="—" /></c:otherwise>
                                    </c:choose>
                                </span></td>
                                <td class="text-end"><a href="${ctx}/dispatch?action=assign&amp;bookingId=${asg.bookingId}" class="btn btn-sm btn-outline-primary">Chuyển đổi</a></td>
                            </tr>
                        </c:forEach>
                        <c:if test="${empty dayAssignments}">
                            <tr><td colspan="6" class="text-center text-muted py-4">Chưa có phân công nào trong ngày <c:out value="${selectedDate}" />.</td></tr>
                        </c:if>
                    </tbody>
                </table>
            </div>
        </div>
    </div>
</main>
<%@ include file="../layout/footer.jspf" %>
