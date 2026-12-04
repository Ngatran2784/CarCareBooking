<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="${pageTitle != null ? pageTitle : 'Hồ sơ khách hàng - CarCareBooking'}" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main id="main-content" class="content-wrapper">
    <div class="${isCustomer ? 'customer-portal-container' : 'container-fluid'}">
        <!-- Tiêu đề trang -->
        <div class="d-flex flex-wrap justify-content-between align-items-center mb-3 gap-2">
            <div>
                <h1 class="page-title fw-bold mb-1">
                    <c:choose>
                        <c:when test="${isSelfProfile}">
                            <i class="bi bi-person-circle text-primary me-2"></i>Hồ sơ cá nhân của tôi
                        </c:when>
                        <c:when test="${isNew}">
                            <i class="bi bi-person-plus-fill text-primary me-2"></i>Thêm khách hàng mới
                        </c:when>
                        <c:otherwise>
                            <i class="bi bi-person-badge-fill text-primary me-2"></i>Hồ sơ khách hàng: <c:out value="${customer.fullName}" />
                        </c:otherwise>
                    </c:choose>
                </h1>
                <p class="text-muted small mb-0">
                    <c:choose>
                        <c:when test="${isSelfProfile}">
                            Quản lý thông tin liên hệ và phương tiện chăm sóc cá nhân của bạn tại trung tâm
                        </c:when>
                        <c:otherwise>
                            Cập nhật thông tin chi tiết và theo dõi phương tiện gắn liền với hồ sơ khách hàng
                        </c:otherwise>
                    </c:choose>
                </p>
            </div>
            <div>
                <c:choose>
                    <c:when test="${isSelfProfile}">
                        <a href="${pageContext.request.contextPath}/home" class="btn btn-outline-secondary btn-sm">
                            <i class="bi bi-arrow-left me-1"></i> Bảng điều khiển
                        </a>
                    </c:when>
                    <c:otherwise>
                        <a href="${pageContext.request.contextPath}/customers?action=list" class="btn btn-outline-secondary btn-sm">
                            <i class="bi bi-arrow-left me-1"></i> Danh sách khách hàng
                        </a>
                    </c:otherwise>
                </c:choose>
            </div>
        </div>

        <!-- Thông báo phản hồi -->
        <c:if test="${not empty param.msg}">
            <div class="alert alert-success alert-dismissible fade show d-flex align-items-center" role="alert">
                <i class="bi bi-check-circle-fill me-2 fs-5 flex-shrink-0"></i>
                <div><c:out value="${param.msg}" /></div>
                <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Đóng"></button>
            </div>
        </c:if>
        <c:if test="${not empty errorMessage}">
            <div class="alert alert-danger alert-dismissible fade show d-flex align-items-center" role="alert">
                <i class="bi bi-exclamation-triangle-fill me-2 fs-5 flex-shrink-0"></i>
                <div><c:out value="${errorMessage}" /></div>
                <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Đóng"></button>
            </div>
        </c:if>

        <div class="row g-4">
            <!-- Cột thông tin hồ sơ -->
            <div class="${isNew ? 'col-lg-8 mx-auto' : 'col-lg-5 col-xl-4'}">
                <div class="card border-0 shadow-sm h-100">
                    <div class="card-header bg-white py-3 border-bottom">
                        <h6 class="card-title mb-0 fw-bold text-dark">
                            <i class="bi bi-card-text text-primary me-2"></i>Thông tin tài khoản & Hồ sơ
                        </h6>
                    </div>
                    <div class="card-body p-4">
                        <form method="post" action="${pageContext.request.contextPath}/customers">
                            <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}" />
                            <c:choose>
                                <c:when test="${isSelfProfile}">
                                    <input type="hidden" name="action" value="updateProfile" />
                                </c:when>
                                <c:when test="${isNew}">
                                    <input type="hidden" name="action" value="save" />
                                </c:when>
                                <c:otherwise>
                                    <input type="hidden" name="action" value="update" />
                                    <input type="hidden" name="customerId" value="${customer.customerId}" />
                                </c:otherwise>
                            </c:choose>

                            <!-- Mã KH & Hạng thẻ -->
                            <c:if test="${!isNew}">
                                <div class="row mb-3 g-2 p-2 bg-light rounded border">
                                    <div class="col-6">
                                        <div class="text-muted" style="font-size: 0.75rem;">Mã khách hàng</div>
                                        <div class="fw-bold font-monospace text-dark">
                                            <c:choose>
                                                <c:when test="${not empty customer.customerCode}"><c:out value="${customer.customerCode}" /></c:when>
                                                <c:otherwise>CUST-<c:out value="${customer.customerId}" /></c:otherwise>
                                            </c:choose>
                                        </div>
                                    </div>
                                    <div class="col-6">
                                        <div class="text-muted" style="font-size: 0.75rem;">Hạng hội viên</div>
                                        <div>
                                            <span class="badge ${customer.membershipBadgeClass} px-2 py-1">
                                                <i class="bi bi-award me-1"></i><c:out value="${membershipLabels[customer.membershipLevel]}" default="—" />
                                            </span>
                                        </div>
                                    </div>
                                </div>
                            </c:if>

                            <!-- Họ và tên -->
                            <div class="mb-3">
                                <label for="fullName" class="form-label">Họ và tên <span class="text-danger">*</span></label>
                                <div class="input-group">
                                    <span class="input-group-text"><i class="bi bi-person"></i></span>
                                    <input type="text" class="form-control" id="fullName" name="fullName"
                                           value="<c:out value='${customer.fullName}' />" required minlength="2" maxlength="100" />
                                </div>
                            </div>

                            <!-- Số điện thoại -->
                            <div class="mb-3">
                                <label for="phone" class="form-label">Số điện thoại <span class="text-danger">*</span></label>
                                <div class="input-group">
                                    <span class="input-group-text"><i class="bi bi-telephone"></i></span>
                                    <input type="tel" class="form-control font-monospace" id="phone" name="phone"
                                           value="<c:out value='${customer.phone}' />" required pattern="0[0-9]{9}"
                                           placeholder="0912345678" />
                                </div>
                                <div class="form-text">Số điện thoại gồm 10 chữ số bắt đầu bằng số 0.</div>
                            </div>

                            <!-- Email -->
                            <div class="mb-3">
                                <label for="email" class="form-label">Địa chỉ Email</label>
                                <div class="input-group">
                                    <span class="input-group-text"><i class="bi bi-envelope"></i></span>
                                    <input type="email" class="form-control" id="email" name="email"
                                           value="<c:out value='${customer.email}' />" placeholder="example@domain.com" />
                                </div>
                            </div>

                            <!-- Địa chỉ -->
                            <div class="mb-3">
                                <label for="address" class="form-label">Địa chỉ liên hệ</label>
                                <textarea class="form-control" id="address" name="address" rows="3"
                                          placeholder="Số nhà, tên đường, phường/xã, quận/huyện..."><c:out value='${customer.address}' /></textarea>
                            </div>

                            <!-- Hạng thành viên nếu là Staff quản trị chỉnh sửa -->
                            <c:if test="${!isSelfProfile && !isCustomer}">
                                <div class="mb-4">
                                    <label for="membershipLevel" class="form-label">Phân hạng khách hàng</label>
                                    <select class="form-select" id="membershipLevel" name="membershipLevel">
                                        <option value="STANDARD" ${'STANDARD' == customer.membershipLevel ? 'selected' : ''}>Tiêu chuẩn</option>
                                        <option value="SILVER" ${'SILVER' == customer.membershipLevel ? 'selected' : ''}>Bạc (ưu đãi 5%)</option>
                                        <option value="GOLD" ${'GOLD' == customer.membershipLevel ? 'selected' : ''}>Vàng (ưu đãi 10%)</option>
                                        <option value="PLATINUM" ${'PLATINUM' == customer.membershipLevel ? 'selected' : ''}>Bạch kim (ưu đãi 15%)</option>
                                    </select>
                                </div>
                            </c:if>

                            <!-- Nút hành động -->
                            <div class="d-grid gap-2 mt-4">
                                <button type="submit" class="btn btn-primary py-2 fw-semibold">
                                    <i class="bi bi-save me-1"></i>
                                    <c:choose>
                                        <c:when test="${isSelfProfile}">Lưu cập nhật hồ sơ</c:when>
                                        <c:when test="${isNew}">Tạo khách hàng mới</c:when>
                                        <c:otherwise>Cập nhật thông tin</c:otherwise>
                                    </c:choose>
                                </button>
                                <c:if test="${!isNew && !isSelfProfile}">
                                    <a href="${pageContext.request.contextPath}/customers?action=list" class="btn btn-outline-secondary">Hủy bỏ</a>
                                </c:if>
                            </div>
                        </form>
                    </div>
                </div>
            </div>

            <!-- Cột danh sách phương tiện sở hữu -->
            <c:if test="${!isNew}">
                <div class="col-lg-7 col-xl-8">
                    <div class="card border-0 shadow-sm h-100">
                        <div class="card-header bg-white py-3 d-flex flex-wrap justify-content-between align-items-center gap-2 border-bottom">
                            <div>
                                <h6 class="card-title mb-0 fw-bold text-dark">
                                    <i class="bi bi-car-front text-primary me-2"></i>Phương tiện xe sở hữu
                                </h6>
                                <small class="text-muted">Các xe đã đăng ký phục vụ đặt lịch và điều phối dịch vụ.</small>
                            </div>
                            <div>
                                <c:choose>
                                    <c:when test="${isSelfProfile}">
                                        <a href="${pageContext.request.contextPath}/vehicles?action=add" class="btn btn-sm btn-primary">
                                            <i class="bi bi-plus-circle me-1"></i> Thêm xe của tôi
                                        </a>
                                    </c:when>
                                    <c:otherwise>
                                        <a href="${pageContext.request.contextPath}/vehicles?action=add&customerId=${customer.customerId}" class="btn btn-sm btn-primary">
                                            <i class="bi bi-plus-circle me-1"></i> Thêm xe cho khách
                                        </a>
                                    </c:otherwise>
                                </c:choose>
                            </div>
                        </div>
                        <div class="card-body p-0">
                            <div class="table-responsive">
                                <table class="table table-hover align-middle mb-0">
                                    <thead>
                                        <tr>
                                            <th style="width: 140px;">Biển số</th>
                                            <th>Hãng & Dòng xe</th>
                                            <th class="text-center">Phân loại</th>
                                            <th class="text-center">Năm SX</th>
                                            <th class="text-center">Màu sắc</th>
                                            <th class="text-end" style="width: 130px;">Thao tác</th>
                                        </tr>
                                    </thead>
                                    <tbody>
                                        <c:choose>
                                            <c:when test="${not empty vehicles}">
                                                <c:forEach var="v" items="${vehicles}">
                                                    <tr>
                                                        <td>
                                                            <span class="badge badge-subtle-secondary font-monospace fs-6 px-2 py-1">
                                                                <c:out value="${v.licensePlate}" />
                                                            </span>
                                                        </td>
                                                        <td>
                                                            <div class="fw-bold text-dark"><c:out value="${v.brand}" /> <c:out value="${v.model}" /></div>
                                                        </td>
                                                        <td class="text-center">
                                                            <span class="badge ${v.typeBadgeClass} px-2 py-1">
                                                                <c:out value="${displayLabels[v.vehicleType]}" default="—" />
                                                            </span>
                                                        </td>
                                                        <td class="text-center">
                                                            <c:out value="${v.year != null && v.year > 0 ? v.year : '-'}" />
                                                        </td>
                                                        <td class="text-center">
                                                            <c:out value="${v.color != null && !v.color.isBlank() ? v.color : '-'}" />
                                                        </td>
                                                        <td class="text-end">
                                                            <div class="table-actions">
                                                                <a href="${pageContext.request.contextPath}/vehicles?action=edit&amp;id=${v.vehicleId}"
                                                                   class="btn btn-outline-secondary" title="Sửa thông tin xe" aria-label="Sửa thông tin xe">
                                                                    <i class="bi bi-pencil"></i>
                                                                </a>
                                                                <form method="post" action="${pageContext.request.contextPath}/vehicles" class="d-inline"
                                                                      data-confirm="Bạn có chắc chắn muốn xóa phương tiện này?" data-confirm-subject="<c:out value='${v.licensePlate}' />">
                                                                    <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}" />
                                                                    <input type="hidden" name="action" value="delete" />
                                                                    <input type="hidden" name="id" value="${v.vehicleId}" />
                                                                    <button type="submit" class="btn btn-outline-danger btn-sm" title="Xóa xe" aria-label="Xóa xe">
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
                                                    <td colspan="6">
                                                        <div class="empty-state py-5">
                                                            <div class="empty-state-icon"><i class="bi bi-car-front"></i></div>
                                                            <div class="empty-state-title">Chưa có phương tiện</div>
                                                            <div class="empty-state-text">Hồ sơ khách hàng này chưa đăng ký phương tiện xe nào.</div>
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
                </div>
            </c:if>
        </div>
    </div>
</main>

<%@ include file="../layout/footer.jspf" %>
