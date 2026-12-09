<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="common.FormatUtil" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Báo cáo thống kê & Doanh thu - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main id="main-content" class="content-wrapper">
    <div class="container-fluid">
        <!-- Tiêu đề trang -->
        <div class="d-flex flex-wrap justify-content-between align-items-center mb-4 gap-2 page-head">
            <div>
                <h1 class="page-title fw-bold mb-1">Báo cáo Thống kê &amp; Hiệu suất Xưởng</h1>
                <p class="text-muted small mb-0">Số liệu thực tế theo khoảng thời gian: doanh thu, sản lượng dịch vụ, công suất khoang và năng suất kỹ thuật viên</p>
            </div>
            <div class="d-flex gap-2">
                <a href="${ctx}/payments" class="btn btn-outline-primary btn-sm">
                    <i class="bi bi-credit-card-2-front me-1"></i> Giao dịch thanh toán
                </a>
                <a href="${ctx}/home" class="btn btn-outline-secondary btn-sm">
                    <i class="bi bi-arrow-left me-1"></i> Bảng điều khiển
                </a>
            </div>
        </div>

        <!-- Bộ lọc thời gian -->
        <div class="card border-0 shadow-sm mb-4 filter-bar">
            <div class="card-body py-3">
                <form method="get" action="${ctx}/reports" class="row g-2 align-items-end">
                    <div class="col-sm-6 col-md-3">
                        <label class="form-label small fw-semibold mb-1">Từ ngày</label>
                        <input type="date" name="fromDate" value="${fromDate}" class="form-control form-control-sm" required>
                    </div>
                    <div class="col-sm-6 col-md-3">
                        <label class="form-label small fw-semibold mb-1">Đến ngày</label>
                        <input type="date" name="toDate" value="${toDate}" class="form-control form-control-sm" required>
                    </div>
                    <div class="col-md-2">
                        <button type="submit" class="btn btn-primary btn-sm w-100">
                            <i class="bi bi-funnel me-1"></i> Xem báo cáo
                        </button>
                    </div>
                    <div class="col-md-4 d-flex flex-wrap gap-1 justify-content-md-end">
                        <a href="${ctx}/reports?preset=7d" class="btn btn-sm ${preset == '7d' ? 'btn-primary' : 'btn-outline-secondary'}">7 ngày</a>
                        <a href="${ctx}/reports?preset=30d" class="btn btn-sm ${preset == '30d' ? 'btn-primary' : 'btn-outline-secondary'}">30 ngày</a>
                        <a href="${ctx}/reports?preset=month" class="btn btn-sm ${preset == 'month' ? 'btn-primary' : 'btn-outline-secondary'}">Tháng này</a>
                        <a href="${ctx}/reports?preset=year" class="btn btn-sm ${preset == 'year' ? 'btn-primary' : 'btn-outline-secondary'}">Năm nay</a>
                    </div>
                </form>
            </div>
        </div>

        <!-- 4 Thẻ chỉ số KPI dữ liệu thực -->
        <div class="row mb-4 kpi-strip">
            <div class="col-sm-6 col-xl-3">
                <div class="stat-card stat-success">
                    <div class="d-flex justify-content-between align-items-center">
                        <div>
                            <div class="stat-title">Doanh thu thực thu</div>
                            <div class="stat-value text-success fs-4">${FormatUtil.formatCurrency(overview.actualRevenue)}</div>
                            <div class="stat-desc">${overview.paymentTransactions} giao dịch &middot; ${overview.paidInvoices}/${overview.totalInvoices} HĐ đã thu đủ</div>
                        </div>
                        <div class="stat-icon bg-success-subtle text-success"><i class="bi bi-currency-dollar"></i></div>
                    </div>
                </div>
            </div>
            <div class="col-sm-6 col-xl-3">
                <div class="stat-card stat-info">
                    <div class="d-flex justify-content-between align-items-center">
                        <div>
                            <div class="stat-title">Lượt xe hoàn tất</div>
                            <div class="stat-value text-info fs-4">${overview.completedBookings} <span class="fs-6 text-muted">/ ${overview.totalBookingsInRange} lịch</span></div>
                            <div class="stat-desc">TB hóa đơn: ${FormatUtil.formatCurrency(overview.avgInvoiceValue)}</div>
                        </div>
                        <div class="stat-icon bg-info-subtle text-info"><i class="bi bi-car-front"></i></div>
                    </div>
                </div>
            </div>
            <div class="col-sm-6 col-xl-3">
                <div class="stat-card">
                    <div class="d-flex justify-content-between align-items-center">
                        <div>
                            <div class="stat-title">Công suất khoang TB</div>
                            <div class="stat-value text-primary fs-4">${avgBayUtilization}%</div>
                            <div class="stat-desc">Trên ${bayUtilization.size()} khoang dịch vụ</div>
                        </div>
                        <div class="stat-icon bg-primary-subtle text-primary"><i class="bi bi-speedometer"></i></div>
                    </div>
                </div>
            </div>
            <div class="col-sm-6 col-xl-3">
                <div class="stat-card stat-warning">
                    <div class="d-flex justify-content-between align-items-center">
                        <div>
                            <div class="stat-title">Hài lòng khách hàng</div>
                            <div class="stat-value text-warning fs-4">${satisfaction.averageRating}<span class="fs-6 text-muted">/5.0</span></div>
                            <div class="stat-desc">${satisfaction.totalReviews} lượt đánh giá trong kỳ</div>
                        </div>
                        <div class="stat-icon bg-warning-subtle text-warning"><i class="bi bi-star-fill"></i></div>
                    </div>
                </div>
            </div>
        </div>

        <!-- Hàng biểu đồ 1: Doanh thu theo thời gian & Phân bổ phương thức thanh toán -->
        <div class="row g-4 mb-4">
            <div class="col-lg-8">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-header bg-white py-3 fw-bold text-dark d-flex justify-content-between align-items-center">
                        <span>Biểu đồ Doanh thu thực thu theo ngày</span>
                        <span class="small text-muted fw-normal">${fromDate} &rarr; ${toDate}</span>
                    </div>
                    <div class="card-body">
                        <c:choose>
                            <c:when test="${empty revenueByDate}">
                                <div class="text-center text-muted py-5">
                                    <i class="bi bi-bar-chart fs-1 d-block mb-2"></i>
                                    Chưa có giao dịch thu tiền trong khoảng thời gian đã chọn.
                                </div>
                            </c:when>
                            <c:otherwise>
                                <div style="height: 280px;">
                                    <canvas id="revenueChart"></canvas>
                                </div>
                            </c:otherwise>
                        </c:choose>
                    </div>
                </div>
            </div>

            <div class="col-lg-4">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-header bg-white py-3 fw-bold text-dark">
                        Theo phương thức thanh toán
                    </div>
                    <div class="card-body d-flex flex-column justify-content-center">
                        <c:choose>
                            <c:when test="${empty revenueByMethod}">
                                <div class="text-center text-muted py-5 small">Chưa có dữ liệu thanh toán trong kỳ.</div>
                            </c:when>
                            <c:otherwise>
                                <div style="height: 210px;">
                                    <canvas id="methodChart"></canvas>
                                </div>
                                <div class="mt-3 small">
                                    <c:forEach var="m" items="${revenueByMethod}">
                                        <div class="d-flex justify-content-between py-1 border-bottom">
                                            <span class="fw-semibold">
                                                <c:choose>
                                                    <c:when test="${m.method == 'CASH'}">Tiền mặt</c:when>
                                                    <c:when test="${m.method == 'BANK_TRANSFER'}">Chuyển khoản</c:when>
                                                    <c:when test="${m.method == 'CREDIT_CARD'}">Thẻ ngân hàng</c:when>
                                                    <c:when test="${m.method == 'E_WALLET'}">Ví điện tử</c:when>
                                                    <c:otherwise><c:out value="${m.method}" /></c:otherwise>
                                                </c:choose>
                                                (${m.txCount} GD)
                                            </span>
                                            <span class="fw-bold text-primary">${FormatUtil.formatCurrency(m.totalAmount)}</span>
                                        </div>
                                    </c:forEach>
                                </div>
                            </c:otherwise>
                        </c:choose>
                    </div>
                </div>
            </div>
        </div>

        <!-- Hàng 2: Cơ cấu lượt dịch vụ & Hài lòng khách hàng -->
        <div class="row g-4 mb-4">
            <div class="col-lg-7">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-header bg-white py-3 fw-bold text-dark">
                        Số lượt dịch vụ &amp; Cơ cấu doanh thu theo hạng mục
                    </div>
                    <div class="card-body p-4">
                        <c:choose>
                            <c:when test="${empty serviceBreakdown}">
                                <div class="text-center text-muted py-4">Chưa có hạng mục dịch vụ nào được xuất hóa đơn trong kỳ.</div>
                            </c:when>
                            <c:otherwise>
                                <c:forEach var="srv" items="${serviceBreakdown}">
                                    <div class="mb-3">
                                        <div class="d-flex justify-content-between small mb-1">
                                            <span class="fw-semibold">
                                                <c:out value="${srv.itemName}" />
                                                <span class="badge badge-subtle-secondary ms-1">${srv.usageCount} lượt</span>
                                            </span>
                                            <span class="fw-bold text-primary">${srv.percentage}% (${FormatUtil.formatCurrency(srv.totalRevenue)})</span>
                                        </div>
                                        <div class="progress" style="height: 9px;">
                                            <div class="progress-bar ${srv.itemType == 'ADDITIONAL_SERVICE' ? 'bg-warning' : 'bg-primary'}"
                                                 role="progressbar" style="width: ${srv.percentage}%;"></div>
                                        </div>
                                    </div>
                                </c:forEach>
                            </c:otherwise>
                        </c:choose>
                    </div>
                </div>
            </div>

            <div class="col-lg-5">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-header bg-white py-3 fw-bold text-dark d-flex justify-content-between align-items-center">
                        <span>Phản hồi &amp; Hài lòng khách hàng</span>
                        <a href="${ctx}/reviews" class="btn btn-outline-primary btn-sm">Xem chi tiết</a>
                    </div>
                    <div class="card-body p-4 text-center">
                        <div class="display-5 fw-bold text-primary mb-1">${satisfaction.averageRating}<span class="fs-5 text-muted">/5.0</span></div>
                        <div class="text-warning mb-2 fs-5">
                            <c:forEach begin="1" end="5" var="st">
                                <i class="bi ${satisfaction.averageRating >= st ? 'bi-star-fill' : (satisfaction.averageRating >= (st - 0.5) ? 'bi-star-half' : 'bi-star')}"></i>
                            </c:forEach>
                        </div>
                        <p class="text-muted small mb-3">Dựa trên <strong>${satisfaction.totalReviews}</strong> lượt đánh giá trong kỳ</p>
                        <div class="text-start small">
                            <div class="d-flex justify-content-between py-1"><span>5 sao</span><span class="fw-bold">${satisfaction.star5}</span></div>
                            <div class="d-flex justify-content-between py-1"><span>4 sao</span><span class="fw-bold">${satisfaction.star4}</span></div>
                            <div class="d-flex justify-content-between py-1"><span>3 sao</span><span class="fw-bold">${satisfaction.star3}</span></div>
                            <div class="d-flex justify-content-between py-1"><span>2 sao</span><span class="fw-bold">${satisfaction.star2}</span></div>
                            <div class="d-flex justify-content-between py-1"><span>1 sao</span><span class="fw-bold">${satisfaction.star1}</span></div>
                        </div>
                    </div>
                </div>
            </div>
        </div>

        <!-- Hàng 3: Sử dụng khoang dịch vụ & Năng suất kỹ thuật viên -->
        <div class="row g-4">
            <div class="col-lg-6">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-header bg-white py-3 fw-bold text-dark">
                        Hiệu suất sử dụng Khoang / Cầu dịch vụ
                    </div>
                    <div class="card-body">
                        <c:if test="${not empty bayUtilization}">
                            <div style="height: 220px;" class="mb-3">
                                <canvas id="bayChart"></canvas>
                            </div>
                        </c:if>
                        <div class="table-responsive">
                            <table class="table table-sm table-hover align-middle mb-0">
                                <thead>
                                    <tr>
                                        <th>Khoang dịch vụ</th>
                                        <th class="text-center">Số lượt</th>
                                        <th class="text-center">Hoàn thành</th>
                                        <th class="text-end">Tổng giờ</th>
                                        <th class="text-end">Tỷ lệ SD</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    <c:forEach var="bay" items="${bayUtilization}">
                                        <tr>
                                            <td>
                                                <div class="fw-semibold small"><c:out value="${bay.bayName}" /></div>
                                                <span class="text-muted" style="font-size: 0.72rem;">
                                                    <c:choose>
                                                        <c:when test="${bay.bayType == 'WASHING'}">Khoang rửa xe</c:when>
                                                        <c:when test="${bay.bayType == 'DETAILING'}">Khoang chăm sóc sơn</c:when>
                                                        <c:when test="${bay.bayType == 'MECHANICAL'}">Cầu nâng kỹ thuật</c:when>
                                                        <c:otherwise><c:out value="${displayLabels[bay.bayType]}" default="—" /></c:otherwise>
                                                    </c:choose>
                                                </span>
                                            </td>
                                            <td class="text-center">${bay.assignmentCount}</td>
                                            <td class="text-center text-success fw-semibold">${bay.completedCount}</td>
                                            <td class="text-end">${bay.totalHours}h</td>
                                            <td class="text-end fw-bold text-primary">${bay.utilizationPct}%</td>
                                        </tr>
                                    </c:forEach>
                                </tbody>
                            </table>
                        </div>
                    </div>
                </div>
            </div>

            <div class="col-lg-6">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-header bg-white py-3 fw-bold text-dark">
                        Năng suất Kỹ thuật viên
                    </div>
                    <div class="card-body">
                        <c:if test="${not empty techProductivity}">
                            <div style="height: 220px;" class="mb-3">
                                <canvas id="techChart"></canvas>
                            </div>
                        </c:if>
                        <div class="table-responsive">
                            <table class="table table-sm table-hover align-middle mb-0">
                                <thead>
                                    <tr>
                                        <th>Kỹ thuật viên</th>
                                        <th class="text-center">Được giao</th>
                                        <th class="text-center">Hoàn thành</th>
                                        <th class="text-end">TB phút/xe</th>
                                        <th class="text-end">Tỷ lệ HT</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    <c:choose>
                                        <c:when test="${empty techProductivity}">
                                            <tr><td colspan="5" class="text-center text-muted py-3">Chưa có dữ liệu kỹ thuật viên.</td></tr>
                                        </c:when>
                                        <c:otherwise>
                                            <c:forEach var="tech" items="${techProductivity}">
                                                <tr>
                                                    <td>
                                                        <div class="fw-semibold small"><c:out value="${tech.fullName}" /></div>
                                                        <span class="text-muted" style="font-size: 0.72rem;"><c:out value="${tech.position}" /></span>
                                                    </td>
                                                    <td class="text-center">${tech.assignedCount}</td>
                                                    <td class="text-center text-success fw-semibold">${tech.completedCount}</td>
                                                    <td class="text-end">${tech.avgMinutes} phút</td>
                                                    <td class="text-end fw-bold text-primary">${tech.completionRate}%</td>
                                                </tr>
                                            </c:forEach>
                                        </c:otherwise>
                                    </c:choose>
                                </tbody>
                            </table>
                        </div>
                    </div>
                </div>
            </div>
        </div>
    </div>
</main>

<!-- Chart.js CDN để vẽ biểu đồ dữ liệu thực -->
<script src="https://cdn.jsdelivr.net/npm/chart.js@4.4.3/dist/chart.umd.min.js"></script>
<script>
(function () {
    if (typeof Chart === 'undefined') return;

    // Màu biểu đồ lấy từ biến CSS để tự đổi theo giao diện sáng / tối
    function palette() {
        const css = getComputedStyle(document.documentElement);
        const v = name => css.getPropertyValue(name).trim();
        return {
            main: v('--cc-chart-1'), second: v('--cc-chart-2'), third: v('--cc-chart-3'),
            fourth: v('--cc-chart-4'), muted: v('--cc-border-strong'),
            text: v('--cc-muted'), grid: v('--cc-border')
        };
    }
    const money = value => value.toLocaleString('vi-VN') + ' ₫';
    const charts = [];

    function draw() {
        charts.splice(0).forEach(chart => chart.destroy());
        const c = palette();
        Chart.defaults.color = c.text;
        Chart.defaults.borderColor = c.grid;
        Chart.defaults.font.family = getComputedStyle(document.body).fontFamily;

        // 1. Doanh thu theo ngày
        const revCanvas = document.getElementById('revenueChart');
        if (revCanvas) {
            const revLabels = [<c:forEach var="r" items="${revenueByDate}" varStatus="st">'<c:out value="${r.dateLabel}" />'${!st.last ? ',' : ''}</c:forEach>];
            const revValues = [<c:forEach var="r" items="${revenueByDate}" varStatus="st">${r.revenue}${!st.last ? ',' : ''}</c:forEach>];
            charts.push(new Chart(revCanvas, {
                type: 'bar',
                data: { labels: revLabels, datasets: [{ label: 'Doanh thu thực thu', data: revValues, backgroundColor: c.main, borderRadius: 3, maxBarThickness: 42 }] },
                options: {
                    responsive: true, maintainAspectRatio: false,
                    plugins: { legend: { display: false }, tooltip: { callbacks: { label: ctx => money(ctx.parsed.y) } } },
                    scales: { y: { beginAtZero: true, ticks: { callback: money } }, x: { grid: { display: false } } }
                }
            }));
        }

        // 2. Phương thức thanh toán
        const methodCanvas = document.getElementById('methodChart');
        if (methodCanvas) {
            const methodNameMap = { CASH: 'Tiền mặt', BANK_TRANSFER: 'Chuyển khoản', CREDIT_CARD: 'Thẻ ngân hàng', E_WALLET: 'Ví điện tử' };
            const rawMethodLabels = [<c:forEach var="m" items="${revenueByMethod}" varStatus="st">'<c:out value="${m.method}" />'${!st.last ? ',' : ''}</c:forEach>];
            const methodValues = [<c:forEach var="m" items="${revenueByMethod}" varStatus="st">${m.totalAmount}${!st.last ? ',' : ''}</c:forEach>];
            charts.push(new Chart(methodCanvas, {
                type: 'doughnut',
                data: {
                    labels: rawMethodLabels.map(k => methodNameMap[k] || k),
                    datasets: [{ data: methodValues, backgroundColor: [c.main, c.second, c.third, c.fourth], borderWidth: 0 }]
                },
                options: {
                    responsive: true, maintainAspectRatio: false, cutout: '62%',
                    plugins: { legend: { position: 'bottom' }, tooltip: { callbacks: { label: ctx => ctx.label + ': ' + money(ctx.parsed) } } }
                }
            }));
        }

        // 3. Mức sử dụng khoang
        const bayCanvas = document.getElementById('bayChart');
        if (bayCanvas) {
            const bayLabels = [<c:forEach var="b" items="${bayUtilization}" varStatus="st">'<c:out value="${b.bayName}" />'${!st.last ? ',' : ''}</c:forEach>];
            const bayCounts = [<c:forEach var="b" items="${bayUtilization}" varStatus="st">${b.assignmentCount}${!st.last ? ',' : ''}</c:forEach>];
            charts.push(new Chart(bayCanvas, {
                type: 'bar',
                data: { labels: bayLabels, datasets: [{ label: 'Số lượt phân công', data: bayCounts, backgroundColor: c.second, borderRadius: 3, maxBarThickness: 36 }] },
                options: {
                    responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false } },
                    scales: { y: { beginAtZero: true, ticks: { precision: 0 } }, x: { grid: { display: false } } }
                }
            }));
        }

        // 4. Năng suất kỹ thuật viên
        const techCanvas = document.getElementById('techChart');
        if (techCanvas) {
            const techLabels = [<c:forEach var="t" items="${techProductivity}" varStatus="st">'<c:out value="${t.fullName}" />'${!st.last ? ',' : ''}</c:forEach>];
            const techAssigned = [<c:forEach var="t" items="${techProductivity}" varStatus="st">${t.assignedCount}${!st.last ? ',' : ''}</c:forEach>];
            const techCompleted = [<c:forEach var="t" items="${techProductivity}" varStatus="st">${t.completedCount}${!st.last ? ',' : ''}</c:forEach>];
            charts.push(new Chart(techCanvas, {
                type: 'bar',
                data: {
                    labels: techLabels,
                    datasets: [
                        { label: 'Được giao', data: techAssigned, backgroundColor: c.muted, borderRadius: 3 },
                        { label: 'Hoàn thành', data: techCompleted, backgroundColor: c.main, borderRadius: 3 }
                    ]
                },
                options: {
                    responsive: true, maintainAspectRatio: false,
                    scales: { y: { beginAtZero: true, ticks: { precision: 0 } }, x: { grid: { display: false } } }
                }
            }));
        }
    }

    draw();
    document.addEventListener('carcare:theme', draw);
})();
</script>

<%@ include file="../layout/footer.jspf" %>
