<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<fmt:setLocale value="vi_VN" />
<c:set var="pageTitle" value="Bảng điều khiển - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main id="main-content" class="content-wrapper">
    <div class="${isCustomer ? 'customer-portal-container' : 'container-fluid'}">
        <c:if test="${!dbConnected}">
            <div class="alert alert-danger d-flex align-items-center gap-2 mb-4" role="alert">
                <i class="bi bi-database-x fs-5"></i>
                <div>Không thể kết nối tới cơ sở dữ liệu SQL Server. Vui lòng kiểm tra cấu hình JDBC và cổng SQL Server.</div>
            </div>
        </c:if>

        <c:choose>
            <%-- ================================================================
                 1. DASHBOARD QUẢN TRỊ VIÊN HỆ THỐNG (ADMIN)
                 ================================================================ --%>
            <c:when test="${dashboardRole == 'ADMIN'}">
                <div class="role-hero-card mb-4">
                    <div class="d-flex flex-wrap justify-content-between align-items-center gap-3">
                        <div>
                            <h1>Quản trị hệ thống</h1>
                            <p class="mb-0 text-muted">Giám sát tài khoản, phân quyền 5 vai trò, cấu hình vận hành và nhật ký hoạt động toàn hệ thống.</p>
                        </div>
                        <div class="d-flex flex-wrap gap-2">
                            <a href="${ctx}/users" class="btn btn-primary fw-semibold"><i class="bi bi-people-fill me-1"></i>Quản trị tài khoản</a>
                            <a href="${ctx}/settings" class="btn btn-outline-primary"><i class="bi bi-sliders me-1"></i>Cấu hình hệ thống</a>
                        </div>
                    </div>
                </div>

                <!-- KPI Quản trị tài khoản & Hệ thống -->
                <div class="row g-4 mb-4 dashboard-metrics">
                    <div class="col-sm-6 col-xl-3">
                        <div class="card border-0 shadow-sm h-100"><div class="card-body">
                            <span class="metric-icon"><i class="bi bi-people" aria-hidden="true"></i></span>
                            <div class="text-muted small">Tổng tài khoản</div>
                            <div class="fs-2 fw-bold text-primary"><c:out value="${stats.totalUsers}" /></div>
                            <div class="small text-muted">Toàn bộ người dùng đăng ký</div>
                        </div></div>
                    </div>
                    <div class="col-sm-6 col-xl-3">
                        <div class="card border-0 shadow-sm h-100"><div class="card-body">
                            <span class="metric-icon"><i class="bi bi-person-check" aria-hidden="true"></i></span>
                            <div class="text-muted small">Tài khoản đang hoạt động</div>
                            <div class="fs-2 fw-bold text-success"><c:out value="${stats.activeUsers}" /></div>
                            <div class="small text-muted">Trạng thái Hoạt động</div>
                        </div></div>
                    </div>
                    <div class="col-sm-6 col-xl-3">
                        <div class="card border-0 shadow-sm h-100"><div class="card-body">
                            <span class="metric-icon"><i class="bi bi-lock" aria-hidden="true"></i></span>
                            <div class="text-muted small">Tài khoản bị khóa / Tạm dừng</div>
                            <div class="fs-2 fw-bold text-danger"><c:out value="${stats.lockedUsers + stats.inactiveUsers}" /></div>
                            <div class="small text-muted">Đã khóa: <c:out value="${stats.lockedUsers}" /> · Tạm dừng: <c:out value="${stats.inactiveUsers}" /></div>
                        </div></div>
                    </div>
                    <div class="col-sm-6 col-xl-3">
                        <div class="card border-0 shadow-sm h-100"><div class="card-body">
                            <span class="metric-icon"><i class="bi bi-activity" aria-hidden="true"></i></span>
                            <div class="text-muted small">Hoạt động hệ thống</div>
                            <div class="fs-2 fw-bold text-dark"><c:out value="${stats.auditEventCount}" /></div>
                            <div class="small text-muted">Sự kiện ghi trong nhật ký</div>
                        </div></div>
                    </div>
                </div>

                <div class="row g-4 mb-4">
                    <!-- Phân bố vai trò -->
                    <div class="col-lg-5">
                        <div class="card border-0 shadow-sm h-100">
                            <div class="card-header bg-white py-3 d-flex flex-wrap justify-content-between align-items-center gap-2">
                                <h5 class="fw-bold mb-0"><i class="bi bi-diagram-2 text-primary me-2"></i>Phân bố theo vai trò</h5>
                                <a href="${ctx}/users" class="btn btn-sm btn-outline-primary text-nowrap">Phân quyền</a>
                            </div>
                            <div class="card-body">
                                <div class="dashboard-bars">
                                    <c:forEach var="rd" items="${stats.roleDistribution}">
                                        <div>
                                            <label for="role-count-${rd.roleName}"><span class="fw-semibold">
                                                <c:choose>
                                                    <c:when test="${rd.roleName == 'ADMIN'}">Quản trị viên</c:when>
                                                    <c:when test="${rd.roleName == 'MANAGER'}">Quản lý cơ sở</c:when>
                                                    <c:when test="${rd.roleName == 'RECEPTIONIST'}">Nhân viên tiếp nhận</c:when>
                                                    <c:when test="${rd.roleName == 'TECHNICIAN'}">Kỹ thuật viên</c:when>
                                                    <c:otherwise>Khách hàng</c:otherwise>
                                                </c:choose>
                                            </span>
                                            <strong><c:out value="${rd.count}" /></strong></label>
                                            <meter id="role-count-${rd.roleName}" min="0" max="${stats.totalUsers > 0 ? stats.totalUsers : 1}" value="${rd.count}"></meter>
                                        </div>
                                    </c:forEach>
                                </div>
                            </div>
                        </div>
                    </div>

                    <!-- Nhật ký hoạt động hệ thống -->
                    <div class="col-lg-7">
                        <div class="card border-0 shadow-sm h-100">
                            <div class="card-header bg-white py-3 d-flex flex-wrap justify-content-between align-items-center gap-2">
                                <h5 class="fw-bold mb-0"><i class="bi bi-activity text-primary me-2"></i>Nhật ký gần đây</h5>
                                <div class="d-flex gap-2">
                                    <a href="${ctx}/audit-logs" class="btn btn-sm btn-outline-primary text-nowrap">Xem tất cả</a>
                                    <a href="${ctx}/reports" class="btn btn-sm btn-outline-secondary text-nowrap">Báo cáo</a>
                                </div>
                            </div>
                            <div class="table-responsive">
                                <table class="table table-sm align-middle mb-0">
                                    <thead class="table-light"><tr><th>Thời điểm</th><th>Đối tượng</th><th>Người thực hiện</th><th>Chi tiết</th></tr></thead>
                                    <tbody>
                                        <c:forEach var="act" items="${stats.recentActivities}">
                                            <tr>
                                                <td class="text-nowrap small"><fmt:formatDate value="${act.eventTime}" pattern="dd/MM HH:mm" /></td>
                                                <td class="fw-semibold small"><c:out value="${act.target}" /></td>
                                                <td class="small"><c:out value="${act.actor}" /></td>
                                                <td class="small text-muted"><c:out value="${act.detail}" /></td>
                                            </tr>
                                        </c:forEach>
                                        <c:if test="${empty stats.recentActivities}">
                                            <tr><td colspan="4" class="text-center text-muted py-4">Chưa có nhật ký hoạt động hệ thống.</td></tr>
                                        </c:if>
                                    </tbody>
                                </table>
                            </div>
                        </div>
                    </div>
                </div>

                <!-- Lối tắt quản trị -->
                <div class="row g-4">
                    <div class="col-sm-6 col-xl-3">
                        <a class="role-quick-card" href="${ctx}/users?action=create"><i class="bi bi-person-plus-fill fs-3 text-primary"></i>
                        <div>
                            <div class="fw-bold">Tạo tài khoản mới</div>
                            <div class="small text-muted">Cấp tài khoản &amp; gán vai trò</div>
                        </div>
                        </a>
                    </div>
                    <div class="col-sm-6 col-xl-3">
                        <a class="role-quick-card" href="${ctx}/settings"><i class="bi bi-gear-fill fs-3 text-success"></i>
                        <div>
                            <div class="fw-bold">Cấu hình vận hành</div>
                            <div class="small text-muted">Giờ mở cửa, ngày nghỉ, đệm</div>
                        </div>
                        </a>
                    </div>
                    <div class="col-sm-6 col-xl-3">
                        <a class="role-quick-card" href="${ctx}/audit-logs"><i class="bi bi-journal-text fs-3 text-warning"></i>
                        <div>
                            <div class="fw-bold">Nhật ký hoạt động</div>
                            <div class="small text-muted">Tra cứu thay đổi hệ thống</div>
                        </div>
                        </a>
                    </div>
                    <div class="col-sm-6 col-xl-3">
                        <a class="role-quick-card" href="${ctx}/dispatch"><i class="bi bi-diagram-3-fill fs-3 text-info"></i>
                        <div>
                            <div class="fw-bold">Giám sát điều phối</div>
                            <div class="small text-muted">Theo dõi khoang &amp; tiến độ xưởng</div>
                        </div>
                        </a>
                    </div>
                </div>
            </c:when>

            <%-- ================================================================
                 2. DASHBOARD QUẢN LÝ CƠ SỞ (MANAGER) - KHÔNG CÓ QUẢN LÝ TÀI KHOẢN
                 ================================================================ --%>
            <c:when test="${dashboardRole == 'MANAGER'}">
                <div class="role-hero-card mb-4">
                    <div class="d-flex flex-wrap justify-content-between align-items-center gap-3">
                        <div>
                            <h1>Tổng quan xưởng</h1>
                            <p class="mb-0 text-muted">Theo dõi lịch hẹn hôm nay, công suất khoang, ca trực nhân sự, tiến độ thi công và doanh thu cơ sở.</p>
                        </div>
                        <div class="d-flex flex-wrap gap-2">
                            <a href="${ctx}/dispatch" class="btn btn-primary fw-semibold"><i class="bi bi-diagram-3 me-1"></i>Bảng điều phối</a>
                            <a href="${ctx}/reports" class="btn btn-outline-primary"><i class="bi bi-graph-up me-1"></i>Báo cáo doanh thu</a>
                        </div>
                    </div>
                </div>

                <!-- KPI Vận hành & Kinh doanh -->
                <div class="row g-4 mb-4 dashboard-metrics">
                    <div class="col-sm-6 col-xl-3">
                        <div class="card border-0 shadow-sm h-100"><div class="card-body">
                            <span class="metric-icon"><i class="bi bi-calendar2-check" aria-hidden="true"></i></span>
                            <div class="text-muted small">Lịch hẹn hôm nay</div>
                            <div class="fs-2 fw-bold text-primary"><c:out value="${stats.todayBookings}" /></div>
                            <div class="small text-muted">Xe đang chăm sóc: <strong><c:out value="${stats.inProgressVehicles}" /></strong></div>
                        </div></div>
                    </div>
                    <div class="col-sm-6 col-xl-3">
                        <div class="card border-0 shadow-sm h-100"><div class="card-body">
                            <span class="metric-icon"><i class="bi bi-grid-3x3-gap" aria-hidden="true"></i></span>
                            <div class="text-muted small">Công suất khoang hiện tại</div>
                            <div class="fs-2 fw-bold text-info"><c:out value="${stats.occupiedBays}" /> / <c:out value="${stats.totalBays}" /></div>
                            <div class="small text-muted">Sẵn sàng: <c:out value="${stats.availableBays}" /> · Bảo trì: <c:out value="${stats.maintenanceBays}" /></div>
                        </div></div>
                    </div>
                    <div class="col-sm-6 col-xl-3">
                        <div class="card border-0 shadow-sm h-100"><div class="card-body">
                            <span class="metric-icon"><i class="bi bi-people" aria-hidden="true"></i></span>
                            <div class="text-muted small">Nhân sự có ca làm hôm nay</div>
                            <div class="fs-2 fw-bold text-success"><c:out value="${stats.staffWorkingToday}" /></div>
                            <div class="small text-muted">Kỹ thuật viên đang trực xưởng</div>
                        </div></div>
                    </div>
                    <div class="col-sm-6 col-xl-3">
                        <div class="card border-0 shadow-sm h-100"><div class="card-body">
                            <span class="metric-icon"><i class="bi bi-cash-stack" aria-hidden="true"></i></span>
                            <div class="text-muted small">Doanh thu tháng / hôm nay</div>
                            <div class="fs-4 fw-bold text-dark"><fmt:formatNumber value="${stats.monthRevenue}" pattern="#,##0" /> đ</div>
                            <div class="small text-muted">Hôm nay: <fmt:formatNumber value="${stats.todayRevenue}" pattern="#,##0" /> đ</div>
                        </div></div>
                    </div>
                </div>

                <%@ include file="manager-charts.jspf" %>

                <div class="row g-4 mb-4">
                    <!-- Tình trạng khoang thời gian thực -->
                    <div class="col-lg-7">
                        <div class="card border-0 shadow-sm h-100">
                            <div class="card-header bg-white py-3 d-flex justify-content-between align-items-center">
                                <h5 class="fw-bold mb-0"><i class="bi bi-bounding-box text-primary me-2"></i>Công suất &amp; Trạng thái khoang dịch vụ</h5>
                                <a href="${ctx}/bays" class="btn btn-sm btn-outline-primary">Quản lý khoang</a>
                            </div>
                            <div class="card-body">
                                <div class="row g-2">
                                    <c:forEach var="bay" items="${bays}">
                                        <div class="col-md-6">
                                            <div class="border rounded-3 p-3 d-flex justify-content-between align-items-center">
                                                <div>
                                                    <div class="fw-semibold"><c:out value="${bay.bayName}" /></div>
                                                    <div class="small text-muted">
                                                        <c:choose>
                                                            <c:when test="${bay.bayType == 'WASHING'}">Khoang rửa xe</c:when>
                                                            <c:when test="${bay.bayType == 'DETAILING'}">Khoang chăm sóc sơn</c:when>
                                                            <c:when test="${bay.bayType == 'MECHANICAL'}">Cầu nâng kỹ thuật</c:when>
                                                            <c:otherwise><c:out value="${displayLabels[bay.bayType]}" default="—" /></c:otherwise>
                                                        </c:choose>
                                                    </div>
                                                </div>
                                                <span class="badge ${bay.status == 'AVAILABLE' ? 'bg-success-subtle text-success' : (bay.status == 'OCCUPIED' ? 'bg-primary-subtle text-primary' : 'bg-warning-subtle text-warning-emphasis')}">
                                                    <c:choose>
                                                        <c:when test="${bay.status == 'AVAILABLE'}">Sẵn sàng</c:when>
                                                        <c:when test="${bay.status == 'OCCUPIED'}">Đang thi công</c:when>
                                                        <c:otherwise>Bảo trì</c:otherwise>
                                                    </c:choose>
                                                </span>
                                            </div>
                                        </div>
                                    </c:forEach>
                                </div>
                            </div>
                        </div>
                    </div>

                    <!-- Tiến độ công việc xưởng -->
                    <div class="col-lg-5">
                        <div class="card border-0 shadow-sm h-100">
                            <div class="card-header bg-white py-3 d-flex justify-content-between align-items-center">
                                <h5 class="fw-bold mb-0"><i class="bi bi-kanban text-primary me-2"></i>Tiến độ thi công xưởng</h5>
                                <a href="${ctx}/quality-checks" class="btn btn-sm btn-outline-success">Kiểm định QC</a>
                            </div>
                            <div class="card-body vstack gap-3">
                                <div class="d-flex justify-content-between border-bottom pb-2"><span>Chờ bắt đầu / Kiểm tra đầu vào</span><span class="badge bg-secondary-subtle text-secondary fs-6"><c:out value="${stats.jobsCreated}" /></span></div>
                                <div class="d-flex justify-content-between border-bottom pb-2"><span>Đang thi công tại khoang</span><span class="badge bg-primary-subtle text-primary fs-6"><c:out value="${stats.jobsInService}" /></span></div>
                                <div class="d-flex justify-content-between border-bottom pb-2">
                                    <span>Chờ kiểm định chất lượng (QC)</span><span class="badge bg-warning-subtle text-warning-emphasis fs-6"><c:out value="${stats.jobsQcPending}" /></span>
                                </div>
                                <div class="d-flex justify-content-between"><span>Đã đạt QC / Hoàn tất</span><span class="badge bg-success-subtle text-success fs-6"><c:out value="${stats.jobsQcPassed}" /></span></div>
                            </div>
                        </div>
                    </div>
                </div>

                <!-- Lối tắt nghiệp vụ Quản lý cơ sở (KHÔNG có Tài khoản / Phân quyền) -->
                <div class="row g-4">
                    <div class="col-sm-6 col-xl-3">
                        <a class="role-quick-card" href="${ctx}/services"><i class="bi bi-card-checklist fs-3 text-primary"></i>
                        <div>
                            <div class="fw-bold">Dịch vụ &amp; Bảng giá</div>
                            <div class="small text-muted">Cập nhật giá &amp; lịch sử giá</div>
                        </div>
                        </a>
                    </div>
                    <div class="col-sm-6 col-xl-3">
                        <a class="role-quick-card" href="${ctx}/staff"><i class="bi bi-calendar-week fs-3 text-success"></i>
                        <div>
                            <div class="fw-bold">Nhân sự &amp; Phân ca</div>
                            <div class="small text-muted">Kỹ năng KTV &amp; lịch trực</div>
                        </div>
                        </a>
                    </div>
                    <div class="col-sm-6 col-xl-3">
                        <a class="role-quick-card" href="${ctx}/dispatch"><i class="bi bi-diagram-3 fs-3 text-info"></i>
                        <div>
                            <div class="fw-bold">Điều phối khoang</div>
                            <div class="small text-muted">Phân công &amp; chuyển đổi KTV</div>
                        </div>
                        </a>
                    </div>
                    <div class="col-sm-6 col-xl-3">
                        <a class="role-quick-card" href="${ctx}/reports"><i class="bi bi-graph-up-arrow fs-3 text-warning"></i>
                        <div>
                            <div class="fw-bold">Báo cáo hiệu suất</div>
                            <div class="small text-muted">Doanh thu, khoang &amp; đánh giá</div>
                        </div>
                        </a>
                    </div>
                </div>
            </c:when>

            <%-- ================================================================
                 3. DASHBOARD NHÂN VIÊN TIẾP NHẬN (RECEPTIONIST)
                 ================================================================ --%>
            <c:when test="${dashboardRole == 'RECEPTIONIST'}">
                <div class="role-hero-card mb-4">
                    <div class="d-flex flex-wrap justify-content-between align-items-center gap-3">
                        <div>
                            <h1>Quầy tiếp nhận</h1>
                            <p class="mb-0 text-muted">Xác nhận lịch hẹn, tiếp nhận xe đầu vào, điều phối khoang và xử lý hóa đơn – bàn giao xe.</p>
                        </div>
                        <div class="d-flex flex-wrap gap-2">
                            <a href="${ctx}/bookings?action=create" class="btn btn-primary fw-semibold"><i class="bi bi-calendar2-plus me-1"></i>Đặt lịch hộ khách</a>
                            <a href="${ctx}/checkin" class="btn btn-outline-primary"><i class="bi bi-box-arrow-in-down-right me-1"></i>Tiếp nhận xe</a>
                        </div>
                    </div>
                </div>

                <!-- 5 KPI trọng tâm Lễ tân -->
                <div class="row g-4 mb-4 dashboard-metrics">
                    <div class="col-sm-6 col-xl-3">
                        <div class="card border-0 shadow-sm h-100"><div class="card-body">
                            <span class="metric-icon"><i class="bi bi-calendar2-check" aria-hidden="true"></i></span>
                            <div class="text-muted small">Lịch cần xác nhận</div>
                            <div class="fs-2 fw-bold text-warning"><c:out value="${stats.pendingBookings}" /></div>
                        </div></div>
                    </div>
                    <div class="col-sm-6 col-xl-3">
                        <div class="card border-0 shadow-sm h-100"><div class="card-body">
                            <span class="metric-icon"><i class="bi bi-car-front" aria-hidden="true"></i></span>
                            <div class="text-muted small">Xe chờ tiếp nhận</div>
                            <div class="fs-2 fw-bold text-info"><c:out value="${stats.waitingCheckIn}" /></div>
                        </div></div>
                    </div>
                    <div class="col-sm-6 col-xl-3">
                        <div class="card border-0 shadow-sm h-100"><div class="card-body">
                            <span class="metric-icon"><i class="bi bi-receipt" aria-hidden="true"></i></span>
                            <div class="text-muted small">Hóa đơn chờ thanh toán</div>
                            <div class="fs-2 fw-bold text-danger"><c:out value="${stats.unpaidInvoices}" /></div>
                        </div></div>
                    </div>
                    <div class="col-sm-6 col-xl-3">
                        <div class="card border-0 shadow-sm h-100"><div class="card-body">
                            <span class="metric-icon"><i class="bi bi-key" aria-hidden="true"></i></span>
                            <div class="text-muted small">Xe chờ bàn giao</div>
                            <div class="fs-2 fw-bold text-success"><c:out value="${stats.waitingHandover}" /></div>
                        </div></div>
                    </div>
                </div>

                <!-- Danh sách lịch hẹn cần xử lý ngay -->
                <div class="card border-0 shadow-sm mb-4">
                    <div class="card-header bg-white py-3 d-flex justify-content-between align-items-center">
                        <h5 class="fw-bold mb-0"><i class="bi bi-clock text-primary me-2"></i>Lịch hẹn cần xác nhận hoặc chờ tiếp nhận</h5>
                        <a href="${ctx}/bookings" class="btn btn-sm btn-outline-primary">Xem tất cả</a>
                    </div>
                    <div class="table-responsive">
                        <table class="table align-middle mb-0">
                            <thead class="table-light"><tr><th>Mã lịch</th><th>Khách hàng</th><th>Biển số</th><th>Giờ hẹn</th><th>Trạng thái</th><th class="text-end">Thao tác</th></tr></thead>
                            <tbody>
                                <c:forEach var="bk" items="${stats.actionableBookings}">
                                    <tr>
                                        <td class="fw-bold text-primary"><c:out value="${bk.bookingCode}" /></td>
                                        <td><c:out value="${bk.customerName}" /></td>
                                        <td class="font-monospace"><c:out value="${bk.licensePlate}" /></td>
                                        <td class="small"><fmt:formatDate value="${bk.bookingTime}" pattern="dd/MM/yyyy HH:mm" /></td>
                                        <td>
                                            <span class="badge ${bk.status == 'PENDING' ? 'bg-warning text-dark' : 'bg-primary'}">
                                                ${bk.status == 'PENDING' ? 'Chờ xác nhận' : 'Đã xác nhận'}
                                            </span>
                                        </td>
                                        <td class="text-end text-nowrap">
                                            <a href="${ctx}/bookings?action=detail&amp;id=${bk.bookingId}" class="btn btn-sm btn-outline-primary">Chi tiết</a>
                                            <c:if test="${bk.status == 'CONFIRMED'}">
                                                <a href="${ctx}/checkin?bookingId=${bk.bookingId}" class="btn btn-sm btn-primary">Tiếp nhận</a>
                                            </c:if>
                                        </td>
                                    </tr>
                                </c:forEach>
                                <c:if test="${empty stats.actionableBookings}">
                                    <tr><td colspan="6" class="text-center text-muted py-4">Hiện không có lịch hẹn chờ xác nhận hoặc chờ tiếp nhận.</td></tr>
                                </c:if>
                            </tbody>
                        </table>
                    </div>
                </div>

                <!-- Lối tắt Lễ tân -->
                <div class="row g-4">
                    <div class="col-sm-6 col-xl-3">
                        <a class="role-quick-card" href="${ctx}/customers"><i class="bi bi-person-vcard fs-3 text-primary"></i>
                        <div>
                            <div class="fw-bold">Hồ sơ khách hàng</div>
                            <div class="small text-muted">Tra cứu &amp; thêm khách mới</div>
                        </div>
                        </a>
                    </div>
                    <div class="col-sm-6 col-xl-3">
                        <a class="role-quick-card" href="${ctx}/checkin"><i class="bi bi-box-arrow-in-down-right fs-3 text-info"></i>
                        <div>
                            <div class="fw-bold">Tiếp nhận xe</div>
                            <div class="small text-muted">Biên bản ODO &amp; ảnh hiện trạng</div>
                        </div>
                        </a>
                    </div>
                    <div class="col-sm-6 col-xl-3">
                        <a class="role-quick-card" href="${ctx}/dispatch"><i class="bi bi-diagram-3 fs-3 text-warning"></i>
                        <div>
                            <div class="fw-bold">Điều phối khoang</div>
                            <div class="small text-muted">Gán khoang &amp; kỹ thuật viên</div>
                        </div>
                        </a>
                    </div>
                    <div class="col-sm-6 col-xl-3">
                        <a class="role-quick-card" href="${ctx}/invoices"><i class="bi bi-receipt fs-3 text-success"></i>
                        <div>
                            <div class="fw-bold">Hóa đơn &amp; Bàn giao</div>
                            <div class="small text-muted">Thu tiền, in HĐ &amp; giao xe</div>
                        </div>
                        </a>
                    </div>
                </div>
            </c:when>

            <%-- ================================================================
                 4. DASHBOARD KỸ THUẬT VIÊN (TECHNICIAN)
                 ================================================================ --%>
            <c:when test="${dashboardRole == 'TECHNICIAN'}">
                <div class="role-hero-card mb-4">
                    <div class="d-flex flex-wrap justify-content-between align-items-center gap-3">
                        <div>
                            <h1>Công việc kỹ thuật</h1>
                            <p class="mb-0 text-muted">Theo dõi các thẻ công việc được phân công, ca làm việc cá nhân, đề xuất phát sinh và yêu cầu làm lại.</p>
                        </div>
                        <a href="${ctx}/jobs" class="btn btn-primary fw-semibold"><i class="bi bi-file-earmark-medical me-1"></i>Mở thẻ công việc</a>
                    </div>
                </div>

                <!-- 4 KPI Kỹ thuật viên -->
                <div class="row g-4 mb-4 dashboard-metrics">
                    <div class="col-sm-6 col-xl-3">
                        <div class="card border-0 shadow-sm h-100"><div class="card-body">
                            <span class="metric-icon"><i class="bi bi-clipboard-check" aria-hidden="true"></i></span>
                            <div class="text-muted small">Công việc được giao</div>
                            <div class="fs-2 fw-bold text-primary"><c:out value="${stats.myAssigned}" /></div>
                            <div class="small text-muted">Chờ bắt đầu thi công</div>
                        </div></div>
                    </div>
                    <div class="col-sm-6 col-xl-3">
                        <div class="card border-0 shadow-sm h-100"><div class="card-body">
                            <span class="metric-icon"><i class="bi bi-tools" aria-hidden="true"></i></span>
                            <div class="text-muted small">Đang thực hiện</div>
                            <div class="fs-2 fw-bold text-warning"><c:out value="${stats.myInProgress}" /></div>
                            <div class="small text-muted">Đang xử lý tại khoang</div>
                        </div></div>
                    </div>
                    <div class="col-sm-6 col-xl-3">
                        <div class="card border-0 shadow-sm h-100"><div class="card-body">
                            <span class="metric-icon"><i class="bi bi-check2-circle" aria-hidden="true"></i></span>
                            <div class="text-muted small">Hoàn thành hôm nay</div>
                            <div class="fs-2 fw-bold text-success"><c:out value="${stats.myCompletedToday}" /></div>
                            <div class="small text-muted">Lượt xe hoàn tất trong ngày</div>
                        </div></div>
                    </div>
                    <div class="col-sm-6 col-xl-3">
                        <div class="card border-0 shadow-sm h-100"><div class="card-body">
                            <span class="metric-icon"><i class="bi bi-arrow-repeat" aria-hidden="true"></i></span>
                            <div class="text-muted small">Yêu cầu làm lại (QC)</div>
                            <div class="fs-2 fw-bold text-danger"><c:out value="${stats.myReworkCount}" /></div>
                            <div class="small text-muted">Cần khắc phục và gửi lại QC</div>
                        </div></div>
                    </div>
                </div>

                <div class="row g-4 mb-4">
                    <!-- Công việc được giao -->
                    <div class="col-lg-7">
                        <div class="card border-0 shadow-sm h-100">
                            <div class="card-header bg-white py-3 d-flex justify-content-between align-items-center">
                                <h5 class="fw-bold mb-0"><i class="bi bi-list-task text-primary me-2"></i>Thẻ công việc của tôi</h5>
                                <a href="${ctx}/jobs" class="btn btn-sm btn-outline-primary">Xem tất cả</a>
                            </div>
                            <div class="table-responsive">
                                <table class="table align-middle mb-0">
                                    <thead class="table-light"><tr><th>Thẻ</th><th>Xe</th><th>Khoang</th><th>Trạng thái</th><th class="text-end">Mở</th></tr></thead>
                                    <tbody>
                                        <c:forEach var="j" items="${stats.myJobs}">
                                            <tr>
                                                <td class="fw-bold">JOB-<c:out value="${j.jobId}" /></td>
                                                <td class="font-monospace"><c:out value="${j.licensePlate}" /></td>
                                                <td><c:out value="${j.bayName}" /></td>
                                                <td>
                                                    <span class="badge bg-primary-subtle text-primary">
                                                        <c:choose>
                                                            <c:when test="${j.jobStatus == 'CREATED'}">Mới tạo</c:when>
                                                            <c:when test="${j.jobStatus == 'IN_SERVICE'}">Đang thi công</c:when>
                                                            <c:when test="${j.jobStatus == 'QC_PENDING'}">Chờ kiểm định</c:when>
                                                            <c:when test="${j.jobStatus == 'QC_PASSED'}">Đạt kiểm định</c:when>
                                                            <c:otherwise><c:out value="${j.jobStatus}" /></c:otherwise>
                                                        </c:choose>
                                                    </span>
                                                </td>
                                                <td class="text-end"><a href="${ctx}/jobs?jobId=${j.jobId}" class="btn btn-sm btn-primary">Xử lý</a></td>
                                            </tr>
                                        </c:forEach>
                                        <c:if test="${empty stats.myJobs}">
                                            <tr><td colspan="5" class="text-center text-muted py-4">Hiện chưa có thẻ công việc nào được phân công cho bạn.</td></tr>
                                        </c:if>
                                    </tbody>
                                </table>
                            </div>
                        </div>
                    </div>

                    <!-- Ca làm việc cá nhân -->
                    <div class="col-lg-5">
                        <div class="card border-0 shadow-sm h-100">
                            <div class="card-header bg-white py-3"><h5 class="fw-bold mb-0"><i class="bi bi-calendar-week text-primary me-2"></i>Ca làm việc cá nhân sắp tới</h5></div>
                            <div class="table-responsive">
                                <table class="table table-sm align-middle mb-0">
                                    <thead class="table-light"><tr><th>Ngày</th><th>Khung giờ</th><th>Trạng thái</th></tr></thead>
                                    <tbody>
                                        <c:forEach var="sh" items="${stats.myShifts}">
                                            <tr>
                                                <td class="text-nowrap"><fmt:formatDate value="${sh.shiftDate}" pattern="dd/MM/yyyy" /></td>
                                                <td class="text-nowrap small"><fmt:formatDate value="${sh.startTime}" pattern="HH:mm" />–<fmt:formatDate value="${sh.endTime}" pattern="HH:mm" /></td>
                                                <td class="text-nowrap">
                                                    <span class="badge ${sh.status == 'ATTENDED' ? 'bg-success-subtle text-success' : (sh.status == 'ABSENT' ? 'bg-danger-subtle text-danger' : 'bg-primary-subtle text-primary')}">
                                                        <c:choose>
                                                            <c:when test="${sh.status == 'SCHEDULED'}">Đã lên lịch</c:when>
                                                            <c:when test="${sh.status == 'ATTENDED'}">Có mặt</c:when>
                                                            <c:otherwise>Vắng mặt</c:otherwise>
                                                        </c:choose>
                                                    </span>
                                                </td>
                                            </tr>
                                        </c:forEach>
                                        <c:if test="${empty stats.myShifts}">
                                            <tr><td colspan="3" class="text-center text-muted py-4">Chưa có lịch ca làm việc sắp tới.</td></tr>
                                        </c:if>
                                    </tbody>
                                </table>
                            </div>
                        </div>
                    </div>
                </div>

                <!-- 4 Thao tác nhanh Kỹ thuật viên (responsive grid, không tràn viền) -->
                <div class="row g-4">
                    <div class="col-sm-6 col-xl-3">
                        <a class="role-quick-card" href="${ctx}/jobs"><i class="bi bi-file-earmark-medical fs-3 text-primary"></i>
                        <div>
                            <div class="fw-bold">Thẻ công việc</div>
                            <div class="small text-muted">Cập nhật tiến độ hạng mục</div>
                        </div>
                        </a>
                    </div>
                    <div class="col-sm-6 col-xl-3">
                        <a class="role-quick-card" href="${ctx}/inspections"><i class="bi bi-camera fs-3 text-info"></i>
                        <div>
                            <div class="fw-bold">Biên bản &amp; Ảnh xe</div>
                            <div class="small text-muted">Bổ sung ảnh hiện trạng</div>
                        </div>
                        </a>
                    </div>
                    <div class="col-sm-6 col-xl-3">
                        <a class="role-quick-card" href="${ctx}/additional-services"><i class="bi bi-plus-circle fs-3 text-warning"></i>
                        <div>
                            <div class="fw-bold">Đề xuất phát sinh</div>
                            <div class="small text-muted">Gửi báo giá khách duyệt</div>
                        </div>
                        </a>
                    </div>
                    <div class="col-sm-6 col-xl-3">
                        <a class="role-quick-card" href="${ctx}/quality-checks"><i class="bi bi-patch-check fs-3 text-success"></i>
                        <div>
                            <div class="fw-bold">Kiểm định QC</div>
                            <div class="small text-muted">Theo dõi kết quả nghiệm thu</div>
                        </div>
                        </a>
                    </div>
                </div>
            </c:when>

            <%-- ================================================================
                 5. PORTAL KHÁCH HÀNG (CUSTOMER SERVICE PORTAL)
                 ================================================================ --%>
            <c:otherwise>
                <!-- Studio Hero Banner với hình ảnh chăm sóc xe -->
                <section class="customer-studio-hero mb-4"
                         style="background-image: linear-gradient(95deg, rgba(15, 23, 42, 0.94) 0%, rgba(15, 23, 42, 0.78) 54%, rgba(15, 23, 42, 0.25) 100%), url('${ctx}/assets/img/hero-carcare.jpg');">
                    <div class="row align-items-center w-100">
                        <div class="col-lg-7">
                            <span class="customer-hero-pill mb-3">
                                <i class="bi bi-award-fill text-warning"></i>
                                Hội viên · <c:out value="${membershipLabels[stats.myMembershipLevel]}" default="Tiêu chuẩn" />
                            </span>
                            <h1 class="display-6 fw-bold mb-2">Xin chào, <c:out value="${cu.fullName}" /></h1>
                            <p class="mb-4 text-white-50 fs-6" style="max-width: 560px;">
                                Đặt lịch chăm sóc xe, theo dõi tiến độ và xem hóa đơn trong cùng một nơi.
                            </p>
                            <div class="d-flex flex-wrap gap-3">
                                <a href="${ctx}/bookings?action=create" class="btn btn-primary btn-lg px-4 shadow-sm">
                                    <i class="bi bi-calendar2-plus"></i>Đặt lịch ngay
                                </a>
                                <a href="${ctx}/services" class="btn btn-outline-light btn-lg px-4">
                                    <i class="bi bi-stars"></i>Xem bảng giá dịch vụ
                                </a>
                            </div>
                        </div>
                    </div>
                </section>

                <!-- 4 KPI Tổng quan Khách hàng -->
                <section class="row g-4 mb-4">
                    <div class="col-sm-6 col-xl-3">
                        <div class="stat-card h-100">
                            <div class="d-flex justify-content-between align-items-start gap-3">
                                <div>
                                    <div class="stat-title">Xe của tôi</div>
                                    <div class="stat-value text-primary"><c:out value="${stats.myVehicles}" /></div>
                                    <div class="stat-desc">Phương tiện đã đăng ký</div>
                                </div>
                                <div class="stat-icon bg-primary-subtle text-primary">
                                    <i class="bi bi-car-front-fill"></i>
                                </div>
                            </div>
                        </div>
                    </div>
                    <div class="col-sm-6 col-xl-3">
                        <div class="stat-card stat-info h-100">
                            <div class="d-flex justify-content-between align-items-start gap-3">
                                <div>
                                    <div class="stat-title">Lịch hẹn sắp tới</div>
                                    <div class="stat-value" style="color: #0284C7;"><c:out value="${stats.myUpcoming}" /></div>
                                    <div class="stat-desc">Đã đặt hoặc chờ tiếp nhận</div>
                                </div>
                                <div class="stat-icon bg-info-subtle text-info">
                                    <i class="bi bi-calendar-event-fill"></i>
                                </div>
                            </div>
                        </div>
                    </div>
                    <div class="col-sm-6 col-xl-3">
                        <div class="stat-card stat-warning h-100">
                            <div class="d-flex justify-content-between align-items-start gap-3">
                                <div>
                                    <div class="stat-title">Đang chăm sóc</div>
                                    <div class="stat-value" style="color: #D97706;"><c:out value="${stats.myInProgress}" /></div>
                                    <div class="stat-desc">Xe đang thi công tại xưởng</div>
                                </div>
                                <div class="stat-icon bg-warning-subtle text-warning-emphasis">
                                    <i class="bi bi-tools"></i>
                                </div>
                            </div>
                        </div>
                    </div>
                    <div class="col-sm-6 col-xl-3">
                        <div class="stat-card stat-danger h-100">
                            <div class="d-flex justify-content-between align-items-start gap-3">
                                <div>
                                    <div class="stat-title">Phát sinh / Hóa đơn mở</div>
                                    <div class="stat-value text-danger"><c:out value="${stats.myPendingAdditional}" /> / <c:out value="${stats.myUnpaidInvoices}" /></div>
                                    <div class="stat-desc">Chờ duyệt &amp; chờ thanh toán</div>
                                </div>
                                <div class="stat-icon bg-danger-subtle text-danger">
                                    <i class="bi bi-receipt-cutoff"></i>
                                </div>
                            </div>
                        </div>
                    </div>
                </section>

                <!-- Dịch vụ nổi bật từ SQL Server -->
                <section class="mb-4">
                    <div class="customer-section-header">
                        <div>
                            <h4 class="fw-bold mb-1">Dịch vụ chăm sóc nổi bật</h4>
                            <p class="text-muted small mb-0">Bảng giá niêm yết trực tiếp từ xưởng, tối ưu thời gian thi công theo từng loại khoang.</p>
                        </div>
                        <a href="${ctx}/services" class="btn btn-outline-primary btn-sm">
                            Xem tất cả dịch vụ <i class="bi bi-arrow-right"></i>
                        </a>
                    </div>
                    <c:choose>
                        <c:when test="${not empty stats.featuredServices}">
                            <div class="row g-4">
                                <c:forEach var="srv" items="${stats.featuredServices}">
                                    <div class="col-md-6 col-xl-4">
                                        <div class="service-card">
                                            <div>
                                                <div class="d-flex justify-content-between align-items-center gap-2 mb-3">
                                                    <span class="badge-subtle badge-subtle-primary">
                                                        <c:choose>
                                                            <c:when test="${srv.bayType == 'WASHING'}"><i class="bi bi-droplet"></i>Khoang rửa xe</c:when>
                                                            <c:when test="${srv.bayType == 'DETAILING'}"><i class="bi bi-stars"></i>Khoang Detailing</c:when>
                                                            <c:when test="${srv.bayType == 'MECHANICAL'}"><i class="bi bi-wrench"></i>Khoang kỹ thuật</c:when>
                                                            <c:otherwise><c:out value="${displayLabels[srv.bayType]}" default="—" /></c:otherwise>
                                                        </c:choose>
                                                    </span>
                                                    <span class="text-muted small fw-semibold">
                                                        <i class="bi bi-clock me-1"></i><c:out value="${srv.durationMinutes}" /> phút
                                                    </span>
                                                </div>
                                                <h5 class="fw-bold mb-2"><c:out value="${srv.serviceName}" /></h5>
                                                <p class="text-muted small mb-3">
                                                    <c:out value="${not empty srv.description ? srv.description : 'Quy trình chăm sóc tiêu chuẩn với dung dịch an toàn cho bề mặt sơn và nội thất.'}" />
                                                </p>
                                            </div>
                                            <div class="d-flex justify-content-between align-items-center pt-3 border-top">
                                                <div class="service-card-price">
                                                    <fmt:formatNumber value="${srv.basePrice}" pattern="#,##0" /> đ
                                                </div>
                                                <a href="${ctx}/bookings?action=create&amp;serviceId=${srv.serviceId}" class="btn btn-sm btn-primary">
                                                    <i class="bi bi-calendar2-plus"></i>Đặt lịch
                                                </a>
                                            </div>
                                        </div>
                                    </div>
                                </c:forEach>
                            </div>
                        </c:when>
                        <c:otherwise>
                            <div class="card border-0 shadow-sm">
                                <div class="empty-state">
                                    <div class="empty-state-icon"><i class="bi bi-stars"></i></div>
                                    <div class="empty-state-title">Chưa có dịch vụ khả dụng</div>
                                    <div class="empty-state-text">Danh mục dịch vụ đang được cập nhật. Vui lòng quay lại sau hoặc liên hệ quầy tiếp nhận.</div>
                                </div>
                            </div>
                        </c:otherwise>
                    </c:choose>
                </section>

                <!-- Phương tiện cá nhân của tôi -->
                <section class="mb-4">
                    <div class="customer-section-header">
                        <div>
                            <h4 class="fw-bold mb-1">Xe của tôi</h4>
                            <p class="text-muted small mb-0">Chọn nhanh phương tiện cá nhân để đặt lịch bảo dưỡng hoặc chăm sóc định kỳ.</p>
                        </div>
                        <a href="${ctx}/vehicles" class="btn btn-outline-primary btn-sm">
                            <i class="bi bi-car-front"></i>Quản lý xe (<c:out value="${stats.myVehicles}" />)
                        </a>
                    </div>
                    <c:choose>
                        <c:when test="${not empty stats.myVehicleList}">
                            <div class="row g-4">
                                <c:forEach var="vh" items="${stats.myVehicleList}">
                                    <div class="col-sm-6 col-xl-3">
                                        <div class="customer-vehicle-card d-flex flex-column justify-content-between">
                                            <div>
                                                <div class="d-flex justify-content-between align-items-center mb-3">
                                                    <span class="customer-plate-tag"><c:out value="${vh.licensePlate}" /></span>
                                                    <span class="badge-subtle badge-subtle-secondary"><c:out value="${displayLabels[vh.vehicleType]}" default="—" /></span>
                                                </div>
                                                <h6 class="fw-bold mb-1">
                                                    <c:out value="${vh.brand}" /> <c:out value="${vh.model}" />
                                                </h6>
                                                <div class="text-muted small mb-3">
                                                    <c:if test="${not empty vh.year}">Đời <c:out value="${vh.year}" /></c:if>
                                                    <c:if test="${not empty vh.color}"> · Màu <c:out value="${vh.color}" /></c:if>
                                                </div>
                                            </div>
                                            <a href="${ctx}/bookings?action=create&amp;vehicleId=${vh.vehicleId}" class="btn btn-outline-primary btn-sm w-100">
                                                <i class="bi bi-calendar2-check"></i>Đặt lịch cho xe này
                                            </a>
                                        </div>
                                    </div>
                                </c:forEach>
                            </div>
                        </c:when>
                        <c:otherwise>
                            <div class="card border-0 shadow-sm">
                                <div class="empty-state">
                                    <div class="empty-state-icon"><i class="bi bi-car-front"></i></div>
                                    <div class="empty-state-title">Bạn chưa thêm phương tiện nào</div>
                                    <div class="empty-state-text">Lưu thông tin biển số và dòng xe để đặt lịch chỉ với một chạm cho các lần chăm sóc tiếp theo.</div>
                                    <a href="${ctx}/vehicles" class="btn btn-primary btn-sm"><i class="bi bi-plus-lg"></i>Thêm xe ngay</a>
                                </div>
                            </div>
                        </c:otherwise>
                    </c:choose>
                </section>

                <!-- Lịch hẹn & Theo dõi tiến độ chăm sóc xe -->
                <section id="progress" class="card border-0 shadow-sm mb-4">
                    <div class="card-header bg-white py-3 d-flex flex-wrap justify-content-between align-items-center gap-2">
                        <div>
                            <h5 class="fw-bold mb-0"><i class="bi bi-activity text-primary me-2"></i>Lịch hẹn &amp; Tiến độ chăm sóc xe</h5>
                            <div class="text-muted small">Theo dõi trạng thái lịch hẹn và công đoạn xử lý tại xưởng theo thời gian thực.</div>
                        </div>
                        <div class="d-flex flex-wrap gap-2">
                            <a href="${ctx}/bookings" class="btn btn-sm btn-outline-primary">Lịch hẹn của tôi</a>
                            <a href="${ctx}/booking-history" class="btn btn-sm btn-light">Lịch sử đặt lịch</a>
                        </div>
                    </div>
                    <c:choose>
                        <c:when test="${not empty stats.myRecentBookings}">
                            <div class="table-responsive">
                                <table class="table align-middle mb-0">
                                    <thead>
                                        <tr>
                                            <th>Mã lịch</th>
                                            <th>Biển số xe</th>
                                            <th>Thời gian hẹn</th>
                                            <th>Trạng thái lịch</th>
                                            <th>Tiến độ chăm sóc tại xưởng</th>
                                            <th class="text-end">Thao tác</th>
                                        </tr>
                                    </thead>
                                    <tbody>
                                        <c:forEach var="bk" items="${stats.myRecentBookings}">
                                            <tr>
                                                <td class="fw-bold text-primary"><c:out value="${bk.bookingCode}" /></td>
                                                <td><span class="customer-plate-tag"><c:out value="${bk.licensePlate}" /></span></td>
                                                <td class="small text-nowrap"><fmt:formatDate value="${bk.bookingTime}" pattern="dd/MM/yyyy HH:mm" /></td>
                                                <td>
                                                    <span class="badge-subtle ${bk.status == 'COMPLETED' ? 'badge-subtle-success' : (bk.status == 'CANCELLED' ? 'badge-subtle-danger' : (bk.status == 'IN_PROGRESS' ? 'badge-subtle-warning' : 'badge-subtle-primary'))}">
                                                        <c:choose>
                                                            <c:when test="${bk.status == 'PENDING'}">Chờ xác nhận</c:when>
                                                            <c:when test="${bk.status == 'CONFIRMED'}">Đã xác nhận</c:when>
                                                            <c:when test="${bk.status == 'CHECKED_IN'}">Đã tiếp nhận</c:when>
                                                            <c:when test="${bk.status == 'IN_PROGRESS'}">Đang thi công</c:when>
                                                            <c:when test="${bk.status == 'COMPLETED'}">Hoàn thành</c:when>
                                                            <c:when test="${bk.status == 'CANCELLED'}">Đã hủy</c:when>
                                                            <c:otherwise><c:out value="${displayLabels[bk.status]}" default="—" /></c:otherwise>
                                                        </c:choose>
                                                    </span>
                                                </td>
                                                <td>
                                                    <c:choose>
                                                        <c:when test="${empty bk.jobStatus}">
                                                            <span class="badge-subtle badge-subtle-secondary"><i class="bi bi-hourglass-split"></i>Chưa vào xưởng</span>
                                                        </c:when>
                                                        <c:when test="${bk.jobStatus == 'CREATED'}">
                                                            <span class="badge-subtle badge-subtle-info"><i class="bi bi-clipboard-check"></i>Đã mở thẻ công việc</span>
                                                        </c:when>
                                                        <c:when test="${bk.jobStatus == 'IN_SERVICE'}">
                                                            <span class="badge-subtle badge-subtle-warning"><i class="bi bi-gear-wide-connected"></i>Đang thi công tại khoang</span>
                                                        </c:when>
                                                        <c:when test="${bk.jobStatus == 'QC_PENDING'}">
                                                            <span class="badge-subtle badge-subtle-primary"><i class="bi bi-patch-check"></i>Đang kiểm định chất lượng</span>
                                                        </c:when>
                                                        <c:when test="${bk.jobStatus == 'QC_PASSED'}">
                                                            <span class="badge-subtle badge-subtle-success"><i class="bi bi-check2-circle"></i>Đạt kiểm định · Chờ thanh toán</span>
                                                        </c:when>
                                                        <c:when test="${bk.jobStatus == 'DONE'}">
                                                            <span class="badge-subtle badge-subtle-success"><i class="bi bi-key"></i>Đã hoàn tất &amp; Bàn giao</span>
                                                        </c:when>
                                                        <c:otherwise><span class="badge-subtle badge-subtle-secondary"><c:out value="${bk.jobStatus}" /></span></c:otherwise>
                                                    </c:choose>
                                                </td>
                                                <td class="text-end text-nowrap">
                                                    <a href="${ctx}/bookings?action=detail&amp;id=${bk.bookingId}" class="btn btn-sm btn-outline-primary">
                                                        Xem chi tiết
                                                    </a>
                                                </td>
                                            </tr>
                                        </c:forEach>
                                    </tbody>
                                </table>
                            </div>
                        </c:when>
                        <c:otherwise>
                            <div class="empty-state">
                                <div class="empty-state-icon"><i class="bi bi-calendar2-check"></i></div>
                                <div class="empty-state-title">Bạn chưa có lịch hẹn nào</div>
                                <div class="empty-state-text">Đặt lịch ngay để giữ khung giờ đẹp và nhận thông báo tiến độ từng công đoạn.</div>
                                <a href="${ctx}/bookings?action=create" class="btn btn-primary btn-sm"><i class="bi bi-calendar2-plus"></i>Đặt lịch ngay</a>
                            </div>
                        </c:otherwise>
                    </c:choose>
                </section>

                <!-- Tiện ích nhanh Giao dịch & Phản hồi -->
                <section class="row g-4">
                    <div class="col-sm-6 col-lg-3">
                        <a class="quick-action-card" href="${ctx}/additional-services">
                            <div class="quick-action-icon"><i class="bi bi-plus-circle"></i></div>
                            <div>
                                <div class="fw-bold">Dịch vụ phát sinh</div>
                                <div class="small text-muted">Xem &amp; duyệt báo giá bổ sung</div>
                            </div>
                        </a>
                    </div>
                    <div class="col-sm-6 col-lg-3">
                        <a class="quick-action-card" href="${ctx}/invoices">
                            <div class="quick-action-icon"><i class="bi bi-receipt"></i></div>
                            <div>
                                <div class="fw-bold">Hóa đơn &amp; Thanh toán</div>
                                <div class="small text-muted">Tra cứu công nợ &amp; chứng từ</div>
                            </div>
                        </a>
                    </div>
                    <div class="col-sm-6 col-lg-3">
                        <a class="quick-action-card" href="${ctx}/reviews">
                            <div class="quick-action-icon"><i class="bi bi-star"></i></div>
                            <div>
                                <div class="fw-bold">Đánh giá dịch vụ</div>
                                <div class="small text-muted">Góp ý sau khi bàn giao xe</div>
                            </div>
                        </a>
                    </div>
                    <div class="col-sm-6 col-lg-3">
                        <a class="quick-action-card" href="${ctx}/customers?action=profile">
                            <div class="quick-action-icon"><i class="bi bi-person-vcard"></i></div>
                            <div>
                                <div class="fw-bold">Hồ sơ cá nhân</div>
                                <div class="small text-muted">Cập nhật thông tin liên hệ</div>
                            </div>
                        </a>
                    </div>
                </section>
            </c:otherwise>
        </c:choose>
    </div>
</main>
<%@ include file="../layout/footer.jspf" %>
