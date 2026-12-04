<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Quản lý khách hàng - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main id="main-content" class="content-wrapper">
    <div class="container-fluid">
        <!-- Tiêu đề và nút tác vụ -->
        <div class="d-flex flex-wrap justify-content-between align-items-center mb-3 gap-2">
            <div>
                <h1 class="page-title fw-bold mb-1"><i class="bi bi-person-vcard-fill text-primary me-2"></i>Quản lý danh sách khách hàng</h1>
                <p class="text-muted small mb-0">Tra cứu hồ sơ khách hàng, số điện thoại, hạng hội viên và quản lý danh sách phương tiện</p>
            </div>
            <div class="d-flex gap-2">
                <a href="${pageContext.request.contextPath}/customers?action=add" class="btn btn-primary btn-sm px-3 shadow-sm">
                    <i class="bi bi-person-plus-fill me-1"></i> Thêm khách hàng mới
                </a>
                <a href="${pageContext.request.contextPath}/home" class="btn btn-outline-secondary btn-sm">
                    <i class="bi bi-arrow-left me-1"></i> Bảng điều khiển
                </a>
            </div>
        </div>

        <!-- Thông báo kết quả -->
        <c:if test="${not empty param.msg}">
            <div class="alert alert-success alert-dismissible fade show d-flex align-items-center" role="alert">
                <i class="bi bi-check-circle-fill me-2 fs-5 flex-shrink-0"></i>
                <div><c:out value="${param.msg}" /></div>
                <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Đóng"></button>
            </div>
        </c:if>
        <c:if test="${not empty param.error}">
            <div class="alert alert-danger alert-dismissible fade show d-flex align-items-center" role="alert">
                <i class="bi bi-exclamation-triangle-fill me-2 fs-5 flex-shrink-0"></i>
                <div><c:out value="${param.error}" /></div>
                <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Đóng"></button>
            </div>
        </c:if>

        <!-- Khung tìm kiếm chuyên nghiệp -->
        <div class="card border-0 shadow-sm mb-4">
            <div class="card-body p-3">
                <form method="get" action="${pageContext.request.contextPath}/customers" class="row g-2 align-items-center">
                    <input type="hidden" name="action" value="list" />
                    <div class="col-md-9 col-sm-8">
                        <div class="input-group">
                            <span class="input-group-text"><i class="bi bi-search text-muted"></i></span>
                            <input type="text" class="form-control" name="keyword" value="<c:out value='${keyword}' />"
                                   placeholder="Tìm kiếm theo họ tên, số điện thoại, email hoặc mã khách hàng..." />
                        </div>
                    </div>
                    <div class="col-md-3 col-sm-4 d-flex gap-2">
                        <button type="submit" class="btn btn-primary w-100">
                            <i class="bi bi-search me-1"></i> Tìm kiếm
                        </button>
                        <c:if test="${not empty keyword}">
                            <a href="${pageContext.request.contextPath}/customers" class="btn btn-outline-secondary" title="Xóa bộ lọc" aria-label="Xóa bộ lọc">
                                <i class="bi bi-x-lg"></i>
                            </a>
                        </c:if>
                    </div>
                </form>
            </div>
        </div>

        <!-- Bảng danh sách khách hàng -->
        <div class="card border-0 shadow-sm">
            <div class="card-header bg-white py-3 d-flex justify-content-between align-items-center">
                <span class="fw-bold text-dark">
                    <i class="bi bi-people me-2 text-primary"></i>Tổng số khách hàng: <strong class="text-primary">${customerList != null ? customerList.size() : 0}</strong>
                </span>
            </div>
            <div class="table-responsive">
                <table class="table table-hover align-middle mb-0" data-paginate="10">
                    <thead>
                        <tr>
                            <th style="width: 110px;">Mã KH</th>
                            <th>Khách hàng</th>
                            <th>Số điện thoại</th>
                            <th>Email</th>
                            <th class="text-center">Số lượng xe</th>
                            <th class="text-center">Hạng hội viên</th>
                            <th class="text-end" style="width: 170px;">Thao tác</th>
                        </tr>
                    </thead>
                    <tbody>
                        <c:choose>
                            <c:when test="${not empty customerList}">
                                <c:forEach var="c" items="${customerList}">
                                    <tr>
                                        <td>
                                            <span class="badge badge-subtle-secondary font-monospace">
                                                <c:out value="${c.customerCode != null ? c.customerCode : ('CUST-' + c.customerId)}" />
                                            </span>
                                        </td>
                                        <td>
                                            <div class="fw-bold text-dark"><c:out value="${c.fullName}" /></div>
                                            <small class="text-muted"><c:out value="${c.address != null ? c.address : ''}" /></small>
                                        </td>
                                        <td>
                                            <i class="bi bi-telephone text-muted me-1"></i><c:out value="${c.phone}" />
                                        </td>
                                        <td>
                                            <c:choose>
                                                <c:when test="${not empty c.email}">
                                                    <i class="bi bi-envelope text-muted me-1"></i><c:out value="${c.email}" />
                                                </c:when>
                                                <c:otherwise>
                                                    <span class="text-muted fst-italic">Chưa có</span>
                                                </c:otherwise>
                                            </c:choose>
                                        </td>
                                        <td class="text-center">
                                            <a href="${pageContext.request.contextPath}/vehicles?action=list&customerId=${c.customerId}"
                                               class="badge ${c.vehicleCount > 0 ? 'badge-subtle-primary' : 'badge-subtle-secondary'} text-decoration-none px-2 py-1">
                                                <i class="bi bi-car-front me-1"></i>${c.vehicleCount} xe
                                            </a>
                                        </td>
                                        <td class="text-center">
                                            <span class="badge ${c.membershipBadgeClass} px-2 py-1">
                                                <c:out value="${membershipLabels[c.membershipLevel]}" default="—" />
                                            </span>
                                        </td>
                                        <td class="text-end">
                                            <div class="table-actions">
                                                <a href="${pageContext.request.contextPath}/customers?action=detail&id=${c.customerId}"
                                                   class="btn btn-outline-primary" title="Xem hồ sơ & DS Xe" aria-label="Xem hồ sơ & DS Xe">
                                                    <i class="bi bi-eye"></i>
                                                </a>
                                                <a href="${pageContext.request.contextPath}/vehicles?action=add&customerId=${c.customerId}"
                                                   class="btn btn-outline-success" title="Thêm xe cho khách" aria-label="Thêm xe cho khách">
                                                    <i class="bi bi-plus-lg"></i>
                                                </a>
                                                <a href="${pageContext.request.contextPath}/customers?action=edit&amp;id=${c.customerId}"
                                                   class="btn btn-outline-secondary" title="Sửa thông tin" aria-label="Sửa thông tin">
                                                    <i class="bi bi-pencil"></i>
                                                </a>
                                                <form method="post" action="${pageContext.request.contextPath}/customers" class="d-inline"
                                                      data-confirm="Bạn có chắc chắn muốn xóa khách hàng này?" data-confirm-subject="<c:out value='${c.fullName}' />">
                                                    <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}" />
                                                    <input type="hidden" name="action" value="delete" />
                                                    <input type="hidden" name="id" value="${c.customerId}" />
                                                    <button type="submit" class="btn btn-outline-danger btn-sm" title="Xóa khách hàng" aria-label="Xóa khách hàng">
                                                        <i class="bi bi-trash"></i>
                                                    </button>
                                                </form>
                                            </div>
                                        </td>
                                    </tr>
                                </c:forEach>
                            </c:when>
                            <c:otherwise>
                                <tr>
                                    <td colspan="7">
                                        <div class="empty-state py-5">
                                            <div class="empty-state-icon"><i class="bi bi-person-x"></i></div>
                                            <div class="empty-state-title">Không tìm thấy khách hàng</div>
                                            <div class="empty-state-text">Không có hồ sơ khách hàng nào phù hợp với từ khóa tìm kiếm.</div>
                                            <a href="${pageContext.request.contextPath}/customers?action=add" class="btn btn-primary btn-sm">
                                                <i class="bi bi-person-plus-fill me-1"></i> Thêm khách hàng mới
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
