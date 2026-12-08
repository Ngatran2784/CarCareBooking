<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Phân công điều phối - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main id="main-content" class="content-wrapper">
    <div class="container-fluid py-3">
        <div class="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4">
            <div>
                <h1 class="page-title fw-bold mb-1">Điều phối lịch hẹn <span class="text-primary"><c:out value="${booking.bookingCode}" /></span></h1>
                <p class="text-muted small mb-0">
                    Khách hàng: <strong><c:out value="${booking.customer.fullName}" /></strong> ·
                    Xe: <strong><c:out value="${booking.vehicle.licensePlate}" /></strong> (<c:out value="${booking.vehicle.brand}" /> <c:out value="${booking.vehicle.model}" />) ·
                    Trạng thái: <span class="badge bg-primary">
                        <c:choose>
                            <c:when test="${booking.status == 'CONFIRMED'}">Đã xác nhận</c:when>
                            <c:when test="${booking.status == 'CHECKED_IN'}">Đã tiếp nhận</c:when>
                            <c:when test="${booking.status == 'IN_PROGRESS'}">Đang thực hiện</c:when>
                            <c:when test="${booking.status == 'COMPLETED'}">Hoàn thành</c:when>
                            <c:otherwise><c:out value="${displayLabels[booking.status]}" default="—" /></c:otherwise>
                        </c:choose>
                    </span>
                </p>
            </div>
            <div class="d-flex gap-2">
                <c:if test="${canDispatch}"><form method="post" action="${ctx}/dispatch" class="d-inline">
                    <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}" />
                    <input type="hidden" name="action" value="autoAssign" />
                    <input type="hidden" name="bookingId" value="${booking.bookingId}" />
                    <button type="submit" class="btn btn-success btn-sm"><i class="bi bi-magic me-1"></i>Tự động điều phối tất cả công đoạn</button>
                </form></c:if>
                <a href="${ctx}/dispatch" class="btn btn-outline-secondary btn-sm"><i class="bi bi-arrow-left me-1"></i>Quay lại bảng điều phối</a>
            </div>
        </div>

        <c:if test="${not empty successMessage}">
            <div class="alert alert-success" role="status"><i class="bi bi-check-circle me-2"></i><c:out value="${successMessage}" /></div>
        </c:if>
        <c:if test="${not empty errorMessage}">
            <div class="alert alert-danger" role="alert"><i class="bi bi-exclamation-triangle me-2"></i><c:out value="${errorMessage}" /></div>
        </c:if>

        <!-- Các công đoạn theo loại khoang -->
        <div class="row g-4 mb-4">
            <c:forEach var="st" items="${stages}">
                <div class="col-lg-6">
                    <div class="card border-0 shadow-sm h-100">
                        <div class="card-header bg-white py-3 d-flex justify-content-between align-items-center">
                            <h5 class="fw-bold mb-0">Công đoạn <c:out value="${st.index}" />: Khoang <span class="text-primary"><c:out value="${displayLabels[st.bayType]}" default="—" /></span></h5>
                            <span class="badge bg-info-subtle text-info-emphasis"><c:out value="${st.durationMinutes}" /> phút</span>
                        </div>
                        <div class="card-body">
                            <p class="small text-muted mb-3">
                                Khung giờ công đoạn dự kiến: <strong><c:out value="${st.startDisplay}" /></strong> → <strong><c:out value="${st.endDisplay}" /></strong>
                            </p>
                            <c:if test="${canDispatch}"><form method="post" action="${ctx}/dispatch" class="vstack gap-3">
                                <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}" />
                                <input type="hidden" name="action" value="assign" />
                                <input type="hidden" name="bookingId" value="${booking.bookingId}" />
                                <input type="hidden" name="stageBayType" value="<c:out value='${st.bayType}' />" />
                                <input type="hidden" name="stageServiceIds" value="<c:out value='${st.serviceIdsCsv}' />" />

                                <div>
                                    <label class="form-label small fw-semibold">Khoang tương thích (<c:out value="${displayLabels[st.bayType]}" default="—" />)</label>
                                    <select name="bayId" class="form-select" required>
                                        <option value="">-- Chọn khoang --</option>
                                        <c:forEach var="bay" items="${bays}">
                                            <c:if test="${bay.bayType == st.bayType}">
                                                <option value="${bay.bayId}">
                                                    <c:out value="${bay.bayName}" /> (<c:out value="${bay.effectiveStatus}" />)
                                                </option>
                                            </c:if>
                                        </c:forEach>
                                    </select>
                                </div>
                                <div>
                                    <label class="form-label small fw-semibold">Kỹ thuật viên (kiểm tra kỹ năng, ca làm &amp; lịch rảnh)</label>
                                    <select name="technicianId" class="form-select" required>
                                        <option value="">-- Chọn kỹ thuật viên --</option>
                                        <c:forEach var="tech" items="${technicians}">
                                            <option value="${tech.staffId}">
                                                <c:out value="${tech.fullName}" /> — <c:out value="${tech.position}" />
                                            </option>
                                        </c:forEach>
                                    </select>
                                </div>
                                <div class="row g-2">
                                    <div class="col-sm-6">
                                        <label class="form-label small fw-semibold">Bắt đầu</label>
                                        <input type="datetime-local" name="startTime" class="form-control" value="<c:out value='${st.startIso}' />" required />
                                    </div>
                                    <div class="col-sm-6">
                                        <label class="form-label small fw-semibold">Dự kiến kết thúc</label>
                                        <input type="datetime-local" name="endTime" class="form-control" value="<c:out value='${st.endIso}' />" required />
                                    </div>
                                </div>
                                <button type="submit" class="btn btn-primary"><i class="bi bi-check2-square me-1"></i>Phân công công đoạn này</button>
                            </form></c:if>
                        </div>
                    </div>
                </div>
            </c:forEach>
        </div>

        <!-- Phân công hiện tại & Chuyển đổi khoang/KTV -->
        <div class="card border-0 shadow-sm">
            <div class="card-header bg-white py-3">
                <h5 class="fw-bold mb-0"><i class="bi bi-arrow-left-right me-2 text-primary"></i>Danh sách phân công &amp; Chuyển đổi khoang / KTV</h5>
            </div>
            <div class="card-body">
                <c:choose>
                    <c:when test="${not empty assignments}">
                        <div class="vstack gap-3">
                            <c:forEach var="asg" items="${assignments}">
                                <div class="border rounded-3 p-3">
                                    <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-2">
                                        <div>
                                            <strong>#<c:out value="${asg.assignmentId}" /></strong> ·
                                            <c:out value="${asg.bayName}" /> (<span class="badge bg-info-subtle text-info-emphasis"><c:out value="${displayLabels[asg.bayType]}" default="—" /></span>) ·
                                            KTV: <strong><c:out value="${asg.techName}" /></strong>
                                        </div>
                                        <span class="badge ${asg.status == 'ASSIGNED' ? 'bg-primary' : (asg.status == 'IN_PROGRESS' ? 'bg-warning text-dark' : (asg.status == 'COMPLETED' ? 'bg-success' : 'bg-secondary'))}">
                                            <c:choose>
                                                <c:when test="${asg.status == 'ASSIGNED'}">Đã phân công</c:when>
                                                <c:when test="${asg.status == 'IN_PROGRESS'}">Đang thực hiện</c:when>
                                                <c:when test="${asg.status == 'COMPLETED'}">Hoàn thành</c:when>
                                                <c:when test="${asg.status == 'REASSIGNED'}">Đã chuyển đổi</c:when>
                                                <c:otherwise><c:out value="${displayLabels[asg.status]}" default="—" /></c:otherwise>
                                            </c:choose>
                                        </span>
                                    </div>
                                    <div class="small text-muted mb-2">Khung giờ: <c:out value="${asg.startTime}" /> → <c:out value="${asg.estimatedEndTime}" /></div>
                                    <c:if test="${asg.status == 'ASSIGNED' || asg.status == 'IN_PROGRESS'}">
                                        <details>
                                            <summary class="small text-primary fw-semibold" style="cursor:pointer;">Chuyển đổi khoang hoặc kỹ thuật viên</summary>
                                            <c:if test="${canDispatch}"><form method="post" action="${ctx}/dispatch" class="row g-2 mt-2 align-items-end">
                                                <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}" />
                                                <input type="hidden" name="action" value="reassign" />
                                                <input type="hidden" name="bookingId" value="${booking.bookingId}" />
                                                <input type="hidden" name="assignmentId" value="${asg.assignmentId}" />
                                                <input type="hidden" name="stageBayType" value="<c:out value='${asg.bayType}' />" />
                                                <div class="col-md-3">
                                                    <label class="form-label small">Khoang mới (<c:out value="${displayLabels[asg.bayType]}" default="—" />)</label>
                                                    <select name="bayId" class="form-select form-select-sm" required>
                                                        <c:forEach var="bay" items="${bays}">
                                                            <c:if test="${bay.bayType == asg.bayType}">
                                                                <option value="${bay.bayId}" ${bay.bayId == asg.bayId ? 'selected' : ''}><c:out value="${bay.bayName}" /></option>
                                                            </c:if>
                                                        </c:forEach>
                                                    </select>
                                                </div>
                                                <div class="col-md-3">
                                                    <label class="form-label small">Kỹ thuật viên mới</label>
                                                    <select name="technicianId" class="form-select form-select-sm" required>
                                                        <c:forEach var="tech" items="${technicians}">
                                                            <option value="${tech.staffId}" ${tech.staffId == asg.technicianId ? 'selected' : ''}><c:out value="${tech.fullName}" /></option>
                                                        </c:forEach>
                                                    </select>
                                                </div>
                                                <div class="col-md-2">
                                                    <label class="form-label small">Bắt đầu</label>
                                                    <input type="datetime-local" name="startTime" class="form-control form-control-sm" value="<c:out value='${asg.startTime}' />" required />
                                                </div>
                                                <div class="col-md-2">
                                                    <label class="form-label small">Kết thúc</label>
                                                    <input type="datetime-local" name="endTime" class="form-control form-control-sm" value="<c:out value='${asg.estimatedEndTime}' />" required />
                                                </div>
                                                <div class="col-md-2">
                                                    <button type="submit" class="btn btn-outline-primary btn-sm w-100">Lưu chuyển đổi</button>
                                                </div>
                                            </form></c:if>
                                        </details>
                                    </c:if>
                                </div>
                            </c:forEach>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <p class="text-muted mb-0">Lịch hẹn này chưa có phân công nào. Hãy chọn khoang và kỹ thuật viên ở công đoạn phía trên hoặc bấm "Tự động điều phối".</p>
                    </c:otherwise>
                </c:choose>
            </div>
        </div>
    </div>
</main>
<%@ include file="../layout/footer.jspf" %>
