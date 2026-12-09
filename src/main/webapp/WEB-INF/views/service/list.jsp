<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<fmt:setLocale value="vi_VN"/>
<c:set var="pageTitle" value="Dịch vụ & Bảng giá"/><%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>
<main id="main-content" class="content-wrapper workspace-page"><div class="${isCustomer ? 'customer-portal-container' : 'container-fluid'}">

<c:choose><c:when test="${isCustomer}">
<header class="catalog-head">
    <div>
        <span class="page-eyebrow">Bảng giá niêm yết</span>
        <h1>Dịch vụ chăm sóc xe</h1>
        <p>Giá và thời gian thi công dự kiến được công bố trước. Mọi hạng mục phát sinh đều cần bạn duyệt trước khi thực hiện.</p>
    </div>
    <div class="catalog-head-aside">
        <ul class="catalog-index" aria-label="Nhóm dịch vụ">
            <li><a href="#nhom-rua-xe">Rửa xe</a></li>
            <li><a href="#nhom-cham-soc">Chăm sóc chuyên sâu</a></li>
            <li><a href="#nhom-ky-thuat">Kỹ thuật</a></li>
        </ul>
        <a href="${ctx}/bookings?action=create" class="btn btn-primary btn-lg">Đặt lịch chăm sóc</a>
    </div>
</header>
</c:when><c:otherwise>
<div class="page-eyebrow">Quản lý danh mục</div>
<div class="page-hero">
    <div>
        <h1 class="page-title fw-bold mb-1">Dịch vụ &amp; Bảng giá</h1>
        <p>Mọi dịch vụ, một nơi quản lý. Cập nhật giá và thời lượng để xưởng luôn vận hành nhịp nhàng.</p>
    </div>
    <div class="d-flex gap-2">
        <c:if test="${isAdminOrManager}"><button type="button" class="btn btn-primary" data-open-editor="serviceEditorPanel"><i class="bi bi-plus-lg"></i>Thêm dịch vụ</button></c:if>
    </div>
</div>
</c:otherwise></c:choose>
<c:if test="${!isCustomer}">
<nav class="workspace-nav" aria-label="Danh mục và nhân sự">
    <a href="${ctx}/services" class="active" aria-current="page"><i class="bi bi-grid"></i>Dịch vụ &amp; Bảng giá</a><c:if test="${isAdminOrManager}"><a href="${ctx}/bays" class=""><i class="bi bi-shop"></i>Khoang dịch vụ</a></c:if><c:if test="${isAdminOrManager}"><a href="${ctx}/staff" class=""><i class="bi bi-people"></i>Nhân sự &amp; Ca làm</a></c:if>
</nav>
</c:if><c:if test="${not empty error}">
<div class="alert alert-danger" role="alert">
    <c:out value="${error}"/>
</div>
</c:if>
<c:if test="${not empty successMessage}"><div class="alert alert-success" role="status" data-flash><c:out value="${successMessage}"/></div></c:if>
<c:if test="${ready}">
<c:set var="activeCount" value="0"/><c:forEach var="service" items="${items}"><c:if test="${service.status == 'ACTIVE'}"><c:set var="activeCount" value="${activeCount + 1}"/></c:if></c:forEach>
<c:choose><c:when test="${isCustomer}">
<div class="catalog">
<section class="catalog-chapter" id="nhom-rua-xe" aria-labelledby="nhom-rua-xe-title">
    <div>
        <span class="catalog-chapter-no">01</span>
        <h2 id="nhom-rua-xe-title">Rửa xe</h2>
        <p class="catalog-chapter-intro">Thực hiện tại khoang rửa xe.</p>
    </div>
    <ul class="price-menu">
        <c:set var="groupCount" value="0"/>
        <c:forEach var="r" items="${items}">
            <c:if test="${r.status == 'ACTIVE' && r.bay_type == 'WASHING'}">
                <c:set var="groupCount" value="${groupCount + 1}"/>
                <li>
                    <h3 class="price-menu-name"><c:out value="${r.service_name}"/></h3>
                    <span class="price-menu-price"><fmt:formatNumber value="${r.base_price}" maxFractionDigits="0"/> ₫</span>
                    <p class="price-menu-desc"><c:out value="${r.description}"/></p>
                    <span class="price-menu-meta">Khoảng ${r.estimated_duration_minutes} phút</span>
                    <a class="btn btn-sm btn-outline-secondary price-menu-action" href="${ctx}/bookings?action=create&amp;serviceId=${r.service_id}">Đặt lịch</a>
                </li>
            </c:if>
        </c:forEach>
        <c:if test="${groupCount == 0}"><li class="text-muted">Nhóm này hiện chưa mở dịch vụ.</li></c:if>
    </ul>
</section>
<section class="catalog-chapter" id="nhom-cham-soc" aria-labelledby="nhom-cham-soc-title">
    <div>
        <span class="catalog-chapter-no">02</span>
        <h2 id="nhom-cham-soc-title">Chăm sóc chuyên sâu</h2>
        <p class="catalog-chapter-intro">Thực hiện tại khoang chăm sóc sơn và nội thất.</p>
    </div>
    <ul class="price-menu">
        <c:set var="groupCount" value="0"/>
        <c:forEach var="r" items="${items}">
            <c:if test="${r.status == 'ACTIVE' && r.bay_type == 'DETAILING'}">
                <c:set var="groupCount" value="${groupCount + 1}"/>
                <li>
                    <h3 class="price-menu-name"><c:out value="${r.service_name}"/></h3>
                    <span class="price-menu-price"><fmt:formatNumber value="${r.base_price}" maxFractionDigits="0"/> ₫</span>
                    <p class="price-menu-desc"><c:out value="${r.description}"/></p>
                    <span class="price-menu-meta">Khoảng ${r.estimated_duration_minutes} phút</span>
                    <a class="btn btn-sm btn-outline-secondary price-menu-action" href="${ctx}/bookings?action=create&amp;serviceId=${r.service_id}">Đặt lịch</a>
                </li>
            </c:if>
        </c:forEach>
        <c:if test="${groupCount == 0}"><li class="text-muted">Nhóm này hiện chưa mở dịch vụ.</li></c:if>
    </ul>
</section>
<section class="catalog-chapter" id="nhom-ky-thuat" aria-labelledby="nhom-ky-thuat-title">
    <div>
        <span class="catalog-chapter-no">03</span>
        <h2 id="nhom-ky-thuat-title">Kỹ thuật</h2>
        <p class="catalog-chapter-intro">Thực hiện trên cầu nâng kỹ thuật.</p>
    </div>
    <ul class="price-menu">
        <c:set var="groupCount" value="0"/>
        <c:forEach var="r" items="${items}">
            <c:if test="${r.status == 'ACTIVE' && r.bay_type == 'MECHANICAL'}">
                <c:set var="groupCount" value="${groupCount + 1}"/>
                <li>
                    <h3 class="price-menu-name"><c:out value="${r.service_name}"/></h3>
                    <span class="price-menu-price"><fmt:formatNumber value="${r.base_price}" maxFractionDigits="0"/> ₫</span>
                    <p class="price-menu-desc"><c:out value="${r.description}"/></p>
                    <span class="price-menu-meta">Khoảng ${r.estimated_duration_minutes} phút</span>
                    <a class="btn btn-sm btn-outline-secondary price-menu-action" href="${ctx}/bookings?action=create&amp;serviceId=${r.service_id}">Đặt lịch</a>
                </li>
            </c:if>
        </c:forEach>
        <c:if test="${groupCount == 0}"><li class="text-muted">Nhóm này hiện chưa mở dịch vụ.</li></c:if>
    </ul>
</section>
<p class="catalog-note">Giá cuối cùng được xác nhận khi xưởng tiếp nhận xe. Hạng mục phát sinh chỉ được thực hiện sau khi bạn duyệt báo giá.</p>
</div>
</c:when><c:otherwise>
<div class="metric-grid">
    <div class="metric">
        <i class="bi bi-grid"></i>
        <div>
            <strong>${items.size()}</strong><span>Dịch vụ trong danh mục</span>
        </div>
    </div>
    <div class="metric">
        <i class="bi bi-check2-circle"></i>
        <div>
            <strong>${activeCount}</strong><span>Đang cung cấp</span>
        </div>
    </div>
    <div class="metric">
        <i class="bi bi-pause-circle"></i>
        <div>
            <strong>${items.size() - activeCount}</strong><span>Ngừng cung cấp</span>
        </div>
    </div>
</div>
<c:if test="${isAdminOrManager}"><details class="editor-panel" id="serviceEditorPanel" ${not empty form || not empty param.edit ? 'open' : ''}><summary><i class="bi bi-pencil-square me-2"></i>Thông tin dịch vụ</summary><%@ include file="form.jsp" %></details></c:if>
<section class="card mb-4"><div class="card-body">
<div class="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-3">
    <h5 class="mb-0">Danh mục dịch vụ <span class="badge bg-primary">${items.size()}</span>
    </h5>
    <div class="search-field">
        <i class="bi bi-search"></i><label class="visually-hidden" for="serviceSearch">Tìm dịch vụ</label><input class="form-control" id="serviceSearch" type="search" placeholder="Tìm tên, mô tả, trạng thái..." data-filter-table="servicesTable">
    </div>
</div>
<div class="d-flex flex-wrap gap-2 mb-3">
    <label class="visually-hidden" for="serviceStatusFilter">Lọc trạng thái dịch vụ</label><select class="form-select w-auto" id="serviceStatusFilter" data-status-filter="servicesTable">
    <option value="">Tất cả trạng thái</option>
    <option value="ACTIVE">Đang cung cấp</option>
    <option value="INACTIVE">Ngừng cung cấp</option>
    </select><span class="text-muted small align-self-center" data-result-count="servicesTable" aria-live="polite"></span>
</div>
<div class="table-responsive">
    <table class="table align-middle" id="servicesTable" data-paginate="12" data-empty-message="Không tìm thấy dịch vụ phù hợp.">
        <thead>
            <tr>
                <th>Dịch vụ</th>
                <th>Loại khoang</th>
                <th class="text-nowrap">Giá (VNĐ)</th>
                <th>Thời lượng</th>
                <th>Trạng thái</th>
                <c:if test="${isAdminOrManager || isCustomer}">
                <th class="text-end">Thao tác</th>
                </c:if>
            </tr>
        </thead>
        <tbody>
<c:forEach var="r" items="${items}">
<tr data-record-id="${r.service_id}" data-status="${r.status}">
    <td>
        <strong><c:out value="${r.service_name}"/></strong>
        <div class="text-muted small text-break" style="max-width:480px;white-space:pre-wrap">
            <c:out value="${r.description}"/>
        </div>
    </td>
    <td class="text-nowrap">
        <span class="badge bg-info-subtle text-info-emphasis"><c:choose><c:when test="${r.bay_type == 'DETAILING'}">Khoang chăm sóc sơn</c:when><c:when test="${r.bay_type == 'MECHANICAL'}">Cầu nâng kỹ thuật</c:when><c:otherwise>Khoang rửa xe</c:otherwise></c:choose></span>
    </td>
    <td class="text-nowrap fw-semibold text-primary">
        <fmt:formatNumber value="${r.base_price}" maxFractionDigits="2"/> ₫</td>
    <td class="text-nowrap">${r.estimated_duration_minutes} phút</td>
    <td>
        <span class="badge ${r.status == 'ACTIVE' ? 'bg-success-subtle text-success' : 'bg-secondary-subtle text-secondary'}">${r.status == 'ACTIVE' ? 'Đang cung cấp' : 'Ngừng cung cấp'}</span>
    </td>
<c:if test="${isCustomer}">
<td class="text-end text-nowrap">
    <c:if test="${r.status == 'ACTIVE'}"><a class="btn btn-sm btn-outline-primary" href="${ctx}/bookings?action=create&amp;serviceId=${r.service_id}"><i class="bi bi-calendar2-plus"></i>Đặt lịch</a></c:if>
</td>
</c:if>
<c:if test="${isAdminOrManager}"><td class="text-end text-nowrap"><a class="btn btn-sm btn-outline-primary" href="${ctx}/services?edit=${r.service_id}#serviceEditor">Sửa</a>
<form class="d-inline" method="post" action="${ctx}/services">
    <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}"><input type="hidden" name="action" value="deleteService"><input type="hidden" name="id" value="${r.service_id}"><button class="btn btn-sm btn-outline-danger">Xóa</button>
</form>
</td>
</c:if>
</tr>
</c:forEach>
<c:if test="${empty items}"><tr><td colspan="6" class="text-center text-muted py-4">Chưa có dịch vụ.</td></tr></c:if>
</tbody></table></div><p class="small text-muted mb-0">Dịch vụ đã được sử dụng hoặc có lịch sử giá cần chuyển sang Ngừng cung cấp thay vì xóa.</p>
</div></section>
</c:otherwise></c:choose>
<c:if test="${isAdminOrManager}">
<section class="card mb-4">
    <div class="card-body">
        <h5 class="mb-3">Lịch sử thay đổi giá</h5>
        <div class="table-responsive">
            <table class="table align-middle" id="pricesTable" data-paginate="10">
                <thead>
                    <tr>
                        <th>Dịch vụ</th>
                        <th>Giá cũ (VNĐ)</th>
                        <th>Giá mới (VNĐ)</th>
                        <th>Thời điểm</th>
                        <th>Người thay đổi</th>
                    </tr>
                </thead>
                <tbody>
<c:forEach var="r" items="${details}">
<tr>
    <td>
        <c:out value="${r.service_name}"/>
    </td>
    <td>
        <fmt:formatNumber value="${r.old_price}" maxFractionDigits="2"/>
    </td>
    <td>
        <fmt:formatNumber value="${r.new_price}" maxFractionDigits="2"/>
    </td>
    <td class="text-nowrap">
        <fmt:formatDate value="${r.effective_date}" pattern="dd/MM/yyyy HH:mm"/>
    </td>
    <td>
        <c:out value="${empty r.full_name ? 'Hệ thống' : r.full_name}"/>
    </td>
</tr>
</c:forEach>
<c:if test="${empty details}"><tr><td colspan="5" class="text-center text-muted py-4">Chưa có thay đổi giá.</td></tr></c:if>
</tbody></table></div></div></section></c:if></c:if></div></main><script src="${ctx}/js/catalog.js?v=7" defer></script><%@ include file="../layout/footer.jspf" %>