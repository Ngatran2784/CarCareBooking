<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<fmt:setLocale value="vi_VN" />
<jsp:useBean id="today" class="java.util.Date" />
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
                            <span class="eyebrow ops-date"><fmt:formatDate value="${today}" pattern="EEEE, dd/MM/yyyy" /></span>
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
                <div class="row mb-4 dashboard-metrics kpi-strip">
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
                                <h5 class="fw-bold mb-0">Phân bố theo vai trò</h5>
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
                                <h5 class="fw-bold mb-0">Nhật ký gần đây</h5>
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
                <div class="row  quick-links">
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
                            <span class="eyebrow ops-date"><fmt:formatDate value="${today}" pattern="EEEE, dd/MM/yyyy" /></span>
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
                <div class="row mb-4 dashboard-metrics kpi-strip">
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
                            <div class="fs-4 fw-bold text-dark"><fmt:formatNumber value="${stats.monthRevenue}" pattern="#,##0" /> ₫</div>
                            <div class="small text-muted">Hôm nay: <fmt:formatNumber value="${stats.todayRevenue}" pattern="#,##0" /> ₫</div>
                        </div></div>
                    </div>
                </div>

                <%@ include file="manager-charts.jspf" %>

                <!-- Dây chuyền thi công: số xe ở từng công đoạn -->
                <section class="mb-4" aria-labelledby="pipelineTitle">
                    <div class="section-head">
                        <div>
                            <h2 id="pipelineTitle">Dây chuyền thi công</h2>
                            <p>Số thẻ công việc đang nằm ở từng công đoạn trong xưởng.</p>
                        </div>
                        <a href="${ctx}/quality-checks" class="btn btn-sm btn-outline-secondary">Kiểm định chất lượng</a>
                    </div>
                    <ol class="job-pipeline">
                        <li><span class="job-pipeline-count"><c:out value="${stats.jobsCreated}" /></span><span class="job-pipeline-label">Chờ bắt đầu</span><span class="job-pipeline-hint">Kiểm tra đầu vào</span></li>
                        <li class="is-live"><span class="job-pipeline-count"><c:out value="${stats.jobsInService}" /></span><span class="job-pipeline-label">Đang thi công</span><span class="job-pipeline-hint">Tại khoang dịch vụ</span></li>
                        <li class="${stats.jobsQcPending > 0 ? 'is-waiting' : ''}"><span class="job-pipeline-count"><c:out value="${stats.jobsQcPending}" /></span><span class="job-pipeline-label">Chờ kiểm định</span><span class="job-pipeline-hint">QC trước bàn giao</span></li>
                        <li><span class="job-pipeline-count"><c:out value="${stats.jobsQcPassed}" /></span><span class="job-pipeline-label">Đạt QC / Hoàn tất</span><span class="job-pipeline-hint">Sẵn sàng bàn giao</span></li>
                    </ol>
                </section>

                <!-- Trạng thái khoang: bảng gọn, mỗi khoang một hàng -->
                <section class="card mb-4" aria-labelledby="baysTitle">
                    <div class="card-header">
                        <h2 class="h6 mb-0" id="baysTitle">Khoang dịch vụ</h2>
                        <span class="text-muted small"><c:out value="${stats.occupiedBays}" /> đang dùng · <c:out value="${stats.availableBays}" /> sẵn sàng · <c:out value="${stats.maintenanceBays}" /> bảo trì</span>
                        <a href="${ctx}/bays" class="btn btn-sm btn-outline-secondary ms-auto">Quản lý khoang</a>
                    </div>
                    <div class="table-responsive">
                        <table class="table align-middle mb-0">
                            <thead><tr><th>Khoang</th><th>Loại</th><th class="text-end">Trạng thái</th></tr></thead>
                            <tbody>
                                <c:forEach var="bay" items="${bays}">
                                    <tr>
                                        <td class="fw-semibold"><c:out value="${bay.bayName}" /></td>
                                        <td class="text-muted">
                                            <c:choose>
                                                <c:when test="${bay.bayType == 'WASHING'}">Rửa xe</c:when>
                                                <c:when test="${bay.bayType == 'DETAILING'}">Chăm sóc sơn</c:when>
                                                <c:when test="${bay.bayType == 'MECHANICAL'}">Cầu nâng kỹ thuật</c:when>
                                                <c:otherwise><c:out value="${displayLabels[bay.bayType]}" default="—" /></c:otherwise>
                                            </c:choose>
                                        </td>
                                        <td class="text-end">
                                            <c:choose>
                                                <c:when test="${bay.status == 'AVAILABLE'}"><span class="badge badge-subtle-success">Sẵn sàng</span></c:when>
                                                <c:when test="${bay.status == 'OCCUPIED'}"><span class="badge badge-subtle-info">Đang thi công</span></c:when>
                                                <c:otherwise><span class="badge badge-subtle-warning">Bảo trì</span></c:otherwise>
                                            </c:choose>
                                        </td>
                                    </tr>
                                </c:forEach>
                                <c:if test="${empty bays}"><tr><td colspan="3" class="empty-result">Chưa khai báo khoang dịch vụ.</td></tr></c:if>
                            </tbody>
                        </table>
                    </div>
                </section>

                <!-- Lối tắt nghiệp vụ Quản lý cơ sở (KHÔNG có Tài khoản / Phân quyền) -->
                <div class="row  quick-links">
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
                            <span class="eyebrow ops-date"><fmt:formatDate value="${today}" pattern="EEEE, dd/MM/yyyy" /></span>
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
                <div class="row mb-4 dashboard-metrics kpi-strip">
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
                        <h5 class="fw-bold mb-0">Lịch hẹn cần xác nhận hoặc chờ tiếp nhận</h5>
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
                <div class="row  quick-links">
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
                            <span class="eyebrow ops-date"><fmt:formatDate value="${today}" pattern="EEEE, dd/MM/yyyy" /></span>
                            <h1>Công việc kỹ thuật</h1>
                            <p class="mb-0 text-muted">Theo dõi các thẻ công việc được phân công, ca làm việc cá nhân, đề xuất phát sinh và yêu cầu làm lại.</p>
                        </div>
                        <a href="${ctx}/jobs" class="btn btn-primary fw-semibold"><i class="bi bi-file-earmark-medical me-1"></i>Mở thẻ công việc</a>
                    </div>
                </div>

                <!-- 4 KPI Kỹ thuật viên -->
                <div class="row mb-4 dashboard-metrics kpi-strip">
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
                                <h5 class="fw-bold mb-0">Thẻ công việc của tôi</h5>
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
                            <div class="card-header bg-white py-3"><h5 class="fw-bold mb-0">Ca làm việc cá nhân sắp tới</h5></div>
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
                <div class="row  quick-links">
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
                <!-- Ảnh bìa: lời chào + hành động chính -->
                <section class="home-hero" aria-labelledby="homeGreeting">
                    <div class="home-hero-text">
                        <p class="home-hero-kicker">Hội viên hạng <strong><c:out value="${membershipLabels[stats.myMembershipLevel]}" default="Tiêu chuẩn" /></strong></p>
                        <h1 id="homeGreeting">Xin chào, <c:out value="${cu.fullName}" /></h1>
                        <p>Đặt lịch rửa xe, chăm sóc và bảo dưỡng; theo dõi xe của bạn qua từng công đoạn tại xưởng.</p>
                        <div class="d-flex flex-wrap gap-2">
                            <a href="${ctx}/bookings?action=create" class="btn btn-primary btn-lg">Đặt lịch chăm sóc</a>
                            <a href="${ctx}/services" class="btn btn-ghost btn-lg">Bảng giá dịch vụ</a>
                        </div>
                    </div>
                    <div class="home-hero-media" aria-hidden="true">
                        <img src="${ctx}/img/garage.jpg" alt="" width="895" height="941">
                    </div>
                </section>

                <!-- Lịch hẹn đang theo dõi: lịch còn hiệu lực gần nhất -->
                <c:set var="activeBooking" value="${null}" />
                <c:forEach var="bk" items="${stats.myRecentBookings}">
                    <c:if test="${activeBooking == null && bk.status != 'COMPLETED' && bk.status != 'CANCELLED'}">
                        <c:set var="activeBooking" value="${bk}" />
                    </c:if>
                </c:forEach>
                <c:choose>
                    <c:when test="${activeBooking != null}">
                        <section class="next-visit" aria-label="Lịch hẹn đang theo dõi">
                            <div class="next-visit-date">
                                <span class="day"><fmt:formatDate value="${activeBooking.bookingTime}" pattern="dd" /></span>
                                <span class="month"><fmt:formatDate value="${activeBooking.bookingTime}" pattern="'Tháng' M · HH:mm" /></span>
                            </div>
                            <div>
                                <div class="next-visit-label">
                                    <c:choose>
                                        <c:when test="${activeBooking.status == 'IN_PROGRESS' || activeBooking.status == 'CHECKED_IN'}">Xe đang ở xưởng</c:when>
                                        <c:otherwise>Lịch hẹn sắp tới</c:otherwise>
                                    </c:choose>
                                </div>
                                <h2>Lịch <c:out value="${activeBooking.bookingCode}" /></h2>
                                <div class="next-visit-meta">
                                    <span class="customer-plate-tag"><c:out value="${activeBooking.licensePlate}" /></span>
                                    <span>
                                        <c:choose>
                                            <c:when test="${activeBooking.status == 'PENDING'}">Chờ xưởng xác nhận</c:when>
                                            <c:when test="${activeBooking.status == 'CONFIRMED'}">Đã xác nhận, chờ bạn mang xe đến</c:when>
                                            <c:when test="${activeBooking.status == 'CHECKED_IN'}">Xưởng đã tiếp nhận xe</c:when>
                                            <c:when test="${activeBooking.status == 'IN_PROGRESS'}">Đang thi công</c:when>
                                            <c:otherwise><c:out value="${displayLabels[activeBooking.status]}" default="—" /></c:otherwise>
                                        </c:choose>
                                    </span>
                                </div>
                            </div>
                            <a href="${ctx}/bookings?action=detail&amp;id=${activeBooking.bookingId}" class="btn btn-outline-secondary">Theo dõi tiến độ</a>
                        </section>
                    </c:when>
                    <c:otherwise>
                        <section class="next-visit is-empty" aria-label="Lịch hẹn đang theo dõi">
                            <div class="next-visit-date"><span class="day">—</span><span class="month">Chưa có lịch</span></div>
                            <div>
                                <h2>Bạn chưa có lịch hẹn nào đang chờ</h2>
                                <div class="next-visit-meta">Chọn dịch vụ và khung giờ phù hợp, xưởng sẽ xác nhận sớm.</div>
                            </div>
                            <a href="${ctx}/bookings?action=create" class="btn btn-primary">Đặt lịch</a>
                        </section>
                    </c:otherwise>
                </c:choose>

                <%-- Việc cần khách xử lý: chỉ hiện khi thực sự có --%>
                <c:if test="${stats.myPendingAdditional > 0 || stats.myUnpaidInvoices > 0}">
                    <ul class="attention-list" aria-label="Việc cần bạn xử lý">
                        <c:if test="${stats.myPendingAdditional > 0}">
                            <li><span><strong><c:out value="${stats.myPendingAdditional}" /></strong> báo giá phát sinh đang chờ bạn duyệt</span><a href="${ctx}/additional-services" class="btn btn-sm btn-outline-secondary">Xem báo giá</a></li>
                        </c:if>
                        <c:if test="${stats.myUnpaidInvoices > 0}">
                            <li><span><strong><c:out value="${stats.myUnpaidInvoices}" /></strong> hóa đơn chưa thanh toán xong</span><a href="${ctx}/invoices" class="btn btn-sm btn-outline-secondary">Xem hóa đơn</a></li>
                        </c:if>
                    </ul>
                </c:if>

                <!-- Lịch hẹn & Theo dõi tiến độ chăm sóc xe -->
                <section id="progress" class="card mb-5">
                    <div class="card-header bg-white py-3 d-flex flex-wrap justify-content-between align-items-center gap-2">
                        <div>
                            <h5 class="fw-bold mb-0">Lịch hẹn &amp; Tiến độ chăm sóc xe</h5>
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

                <!-- Xe của tôi -->
                <section aria-labelledby="garageTitle">
                    <div class="section-head">
                        <div>
                            <h2 id="garageTitle">Xe của tôi</h2>
                            <p>Chọn xe để đặt lịch nhanh với thông tin đã lưu.</p>
                        </div>
                        <a href="${ctx}/vehicles" class="btn btn-sm btn-outline-secondary">Quản lý xe (<c:out value="${stats.myVehicles}" />)</a>
                    </div>
                    <c:choose>
                        <c:when test="${not empty stats.myVehicleList}">
                            <div class="garage-list">
                                <c:forEach var="vh" items="${stats.myVehicleList}">
                                    <article class="garage-item">
                                        <div class="d-flex justify-content-between align-items-start gap-2">
                                            <span class="customer-plate-tag"><c:out value="${vh.licensePlate}" /></span>
                                            <span class="garage-item-meta"><c:out value="${displayLabels[vh.vehicleType]}" default="—" /></span>
                                        </div>
                                        <div>
                                            <h3><c:out value="${vh.brand}" /> <c:out value="${vh.model}" /></h3>
                                            <div class="garage-item-meta">
                                                <c:if test="${not empty vh.year}">Đời <c:out value="${vh.year}" /></c:if>
                                                <c:if test="${not empty vh.color}"> · Màu <c:out value="${vh.color}" /></c:if>
                                            </div>
                                        </div>
                                        <a href="${ctx}/bookings?action=create&amp;vehicleId=${vh.vehicleId}" class="btn btn-sm btn-outline-secondary">Đặt lịch cho xe này</a>
                                    </article>
                                </c:forEach>
                            </div>
                        </c:when>
                        <c:otherwise>
                            <div class="card mb-5"><div class="empty-state">
                                <div class="empty-state-icon"><i class="bi bi-car-front"></i></div>
                                <div class="empty-state-title">Bạn chưa thêm xe nào</div>
                                <div class="empty-state-text">Lưu biển số và dòng xe để những lần đặt lịch sau chỉ cần một chạm.</div>
                                <a href="${ctx}/vehicles?action=add" class="btn btn-primary btn-sm">Thêm xe</a>
                            </div></div>
                        </c:otherwise>
                    </c:choose>
                </section>

                <!-- Bảng giá: trình bày như thực đơn dịch vụ của xưởng -->
                <section aria-labelledby="menuTitle">
                    <div class="section-head">
                        <div>
                            <h2 id="menuTitle">Bảng giá dịch vụ</h2>
                            <p>Giá niêm yết tại xưởng, thời gian thi công dự kiến cho mỗi xe.</p>
                        </div>
                        <a href="${ctx}/services" class="btn btn-sm btn-outline-secondary">Tất cả dịch vụ</a>
                    </div>
                    <c:choose>
                        <c:when test="${not empty stats.featuredServices}">
                            <ul class="price-menu">
                                <c:forEach var="srv" items="${stats.featuredServices}">
                                    <li>
                                        <h3 class="price-menu-name"><c:out value="${srv.serviceName}" /></h3>
                                        <span class="price-menu-price"><fmt:formatNumber value="${srv.basePrice}" pattern="#,##0" /> ₫</span>
                                        <p class="price-menu-desc"><c:out value="${not empty srv.description ? srv.description : 'Quy trình chăm sóc tiêu chuẩn của xưởng.'}" /></p>
                                        <span class="price-menu-meta">
                                            <c:choose>
                                                <c:when test="${srv.bayType == 'WASHING'}">Rửa xe</c:when>
                                                <c:when test="${srv.bayType == 'DETAILING'}">Chăm sóc chuyên sâu</c:when>
                                                <c:when test="${srv.bayType == 'MECHANICAL'}">Kỹ thuật</c:when>
                                                <c:otherwise><c:out value="${displayLabels[srv.bayType]}" default="—" /></c:otherwise>
                                            </c:choose>
                                            · khoảng <c:out value="${srv.durationMinutes}" /> phút
                                        </span>
                                        <a href="${ctx}/bookings?action=create&amp;serviceId=${srv.serviceId}" class="btn btn-sm btn-outline-secondary price-menu-action">Đặt lịch</a>
                                    </li>
                                </c:forEach>
                            </ul>
                        </c:when>
                        <c:otherwise>
                            <div class="card mb-5"><div class="empty-state">
                                <div class="empty-state-icon"><i class="bi bi-list-ul"></i></div>
                                <div class="empty-state-title">Chưa có dịch vụ khả dụng</div>
                                <div class="empty-state-text">Danh mục dịch vụ đang được cập nhật. Vui lòng quay lại sau hoặc liên hệ quầy tiếp nhận.</div>
                            </div></div>
                        </c:otherwise>
                    </c:choose>
                </section>

            </c:otherwise>
        </c:choose>
    </div>
</main>
<%@ include file="../layout/footer.jspf" %>
