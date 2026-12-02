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
<c:if test="${not empty sessionScope.flashMessage}"><div class="alert alert-info"><c:out value="${sessionScope.flashMessage}"/></div><c:remove var="flashMessage" scope="session"/><c:remove var="flashType" scope="session"/></c:if><div class="card p-3"><h4>Hồ sơ nhân viên</h4><details><summary>Thêm nhân viên</summary><form method="post" action="${pageContext.request.contextPath}/staff" class="border rounded p-3 mb-3"><input type="hidden" name="csrfToken" value="${csrf}"><input type="hidden" name="id" value="0"><label class="form-label">ID tài khoản<input class="form-control" name="uid" type="number" value="<c:out value=""/>" required min="1"></label><label class="form-label">Mã NV<input class="form-control" name="code" type="text" value="<c:out value=""/>" required></label><label class="form-label">Họ tên<input class="form-control" name="name" type="text" value="<c:out value=""/>" required></label><label class="form-label">Điện thoại<input class="form-control" name="phone" type="text" value="<c:out value=""/>" required></label><label class="form-label">Email<input class="form-control" name="email" type="text" value="<c:out value=""/>" ></label><label class="form-label">Chức vụ<input class="form-control" name="position" type="text" value="<c:out value=""/>" required></label><select class="form-select" name="status"><option>ACTIVE</option><option>INACTIVE</option><option>OFF_DUTY</option></select><button class="btn btn-primary">Lưu</button></form></details><c:forEach items="${staffList}" var="e"><details><summary>Sửa <c:out value="${e.fullName}"/></summary><form method="post" action="${pageContext.request.contextPath}/staff" class="border rounded p-3 mb-3"><input type="hidden" name="csrfToken" value="${csrf}"><input type="hidden" name="id" value="${e.staffId}"><label class="form-label">ID tài khoản<input class="form-control" name="uid" type="number" value="<c:out value="${e.userId}"/>" required min="1" readonly></label><label class="form-label">Mã NV<input class="form-control" name="code" type="text" value="<c:out value="${e.employeeCode}"/>" required></label><label class="form-label">Họ tên<input class="form-control" name="name" type="text" value="<c:out value="${e.fullName}"/>" required></label><label class="form-label">Điện thoại<input class="form-control" name="phone" type="text" value="<c:out value="${e.phone}"/>" required></label><label class="form-label">Email<input class="form-control" name="email" type="text" value="<c:out value="${e.email}"/>" ></label><label class="form-label">Chức vụ<input class="form-control" name="position" type="text" value="<c:out value="${e.position}"/>" required></label><select name="status" class="form-select"><option>${e.status}</option><option>ACTIVE</option><option>INACTIVE</option><option>OFF_DUTY</option></select><button class="btn btn-primary">Lưu</button></form></details></c:forEach></div><div class="card p-3 mt-3"><h4>Kỹ năng theo dịch vụ</h4><form method="post" action="${pageContext.request.contextPath}/staff" class="border rounded p-3 mb-3"><input type="hidden" name="csrfToken" value="${csrf}"><input type="hidden" name="action" value="skill"><select name="staff" class="form-select" required><c:forEach items="${technicians}" var="t"><option value="${t.staff_id}"><c:out value="${t.full_name}"/></option></c:forEach></select><select name="service" class="form-select" required><c:forEach items="${services}" var="s"><option value="${s.serviceId}"><c:out value="${s.serviceName}"/></option></c:forEach></select><select class="form-select" name="level"><option>BEGINNER</option><option>INTERMEDIATE</option><option>ADVANCED</option><option>EXPERT</option></select><button class="btn btn-primary">Lưu</button></form><c:forEach items="${skills}" var="k"><p><c:out value="${k.full_name}"/> — <c:out value="${k.service_name}"/> — ${k.proficiency_level}</p></c:forEach><a class="btn btn-outline-primary" href="${pageContext.request.contextPath}/shifts">Quản lý ca làm việc</a></div></main>

<%@ include file="../layout/footer.jspf" %>
