<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Quản lý Nhân sự & Kỹ thuật viên - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main class="content-wrapper">
    <div class="container-fluid">
        <!-- Tiêu đề trang -->
        <div class="d-flex flex-wrap justify-content-between align-items-center mb-4 gap-2">
            <div>
                <h3 class="fw-bold mb-1"><i class="bi bi-person-gear text-primary me-2"></i>Quản lý Nhân sự & Kỹ thuật viên</h3>
                <p class="text-muted small mb-0">Danh sách nhân sự điều hành, lễ tân tiếp nhận và đội ngũ kỹ thuật viên xưởng</p>
            </div>
            <div>
                <a href="${pageContext.request.contextPath}/home" class="btn btn-outline-secondary btn-sm">
                    <i class="bi bi-arrow-left me-1"></i> Bảng điều khiển
                </a>
            </div>
        </div>

        <!-- Bảng danh sách nhân sự -->
        <div class="card border-0 shadow-sm">
            <div class="card-header bg-white py-3 d-flex justify-content-between align-items-center">
                <span class="fw-bold text-dark">
                    <i class="bi bi-people me-2 text-primary"></i>Danh sách nhân viên (<c:out value="${staffList != null ? staffList.size() : 0}" /> nhân sự)
                </span>
            </div>
            <div class="table-responsive">
                <table class="table table-hover align-middle mb-0">
                    <thead>
                        <tr>
                            <th style="width: 120px;">Mã NV</th>
                            <th>Họ và tên</th>
                            <th>Số điện thoại</th>
                            <th>Email</th>
                            <th>Vị trí công tác</th>
                            <th class="text-center">Trạng thái</th>
                        </tr>
                    </thead>
                    <tbody>
                        <c:choose>
                            <c:when test="${not empty staffList}">
                                <c:forEach var="st" items="${staffList}">
                                    <tr>
                                        <td>
                                            <span class="badge badge-subtle-secondary font-monospace">
                                                <c:out value="${st.employeeCode != null ? st.employeeCode : ('EMP-' + st.staffId)}" />
                                            </span>
                                        </td>
                                        <td>
                                            <div class="d-flex align-items-center gap-2">
                                                <div class="user-avatar-circle" style="width: 32px; height: 32px; font-size: 0.8rem;">
                                                    <c:out value="${st.fullName != null && st.fullName.length() > 0 ? st.fullName.substring(0, 1).toUpperCase() : 'E'}" />
                                                </div>
                                                <div class="fw-bold text-dark"><c:out value="${st.fullName}" /></div>
                                            </div>
                                        </td>
                                        <td>
                                            <i class="bi bi-telephone text-muted me-1"></i><c:out value="${st.phone}" />
                                        </td>
                                        <td>
                                            <c:choose>
                                                <c:when test="${not empty st.email}">
                                                    <i class="bi bi-envelope text-muted me-1"></i><c:out value="${st.email}" />
                                                </c:when>
                                                <c:otherwise><span class="text-muted fst-italic">Chưa có</span></c:otherwise>
                                            </c:choose>
                                        </td>
                                        <td>
                                            <span class="badge badge-subtle-primary">
                                                <i class="bi bi-briefcase me-1"></i><c:out value="${st.position}" />
                                            </span>
                                        </td>
                                        <td class="text-center">
                                            <c:choose>
                                                <c:when test="${st.status == 'ACTIVE'}">
                                                    <span class="badge badge-subtle-success"><i class="bi bi-check-circle-fill me-1"></i>Đang làm việc</span>
                                                </c:when>
                                                <c:when test="${st.status == 'OFF_DUTY'}">
                                                    <span class="badge badge-subtle-warning"><i class="bi bi-pause-circle me-1"></i>Nghỉ ca</span>
                                                </c:when>
                                                <c:otherwise>
                                                    <span class="badge badge-subtle-secondary">Tạm ngưng</span>
                                                </c:otherwise>
                                            </c:choose>
                                        </td>
                                    </tr>
                                </c:forEach>
                            </c:when>
                            <c:otherwise>
                                <tr>
                                    <td colspan="6">
                                        <div class="empty-state py-5">
                                            <div class="empty-state-icon"><i class="bi bi-people"></i></div>
                                            <div class="empty-state-title">Chưa có dữ liệu nhân sự</div>
                                            <div class="empty-state-text">Không tìm thấy thông tin nhân viên nào trong cơ sở dữ liệu.</div>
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
