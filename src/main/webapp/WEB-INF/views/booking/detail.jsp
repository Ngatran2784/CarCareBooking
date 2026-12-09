<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<c:set var="pageTitle" value="Chi tiết lịch hẹn - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main id="main-content" class="content-wrapper">
    <div class="${isCustomer ? 'customer-portal-container' : 'container-fluid px-md-4'} py-3">
        <c:if test="${not empty successMessage}"><div class="alert alert-success" data-flash><c:out value="${successMessage}" /></div></c:if>
        <c:if test="${not empty errorMessage}"><div class="alert alert-warning"><c:out value="${errorMessage}" /></div></c:if>
        <div class="d-flex justify-content-between align-items-center mb-4 page-head">
            <div>
                <h1 class="page-title fw-bold mb-1">Chi tiết lịch hẹn <c:out value="${booking.bookingCode}" /></h1>
                <p class="text-muted mb-0">Lịch sử trạng thái và dịch vụ đã chọn</p>
            </div>
            <a href="${pageContext.request.contextPath}/bookings" class="btn btn-outline-secondary">Danh sách lịch hẹn</a>
        </div>

        <%-- Thanh tiến độ: vị trí hiện tại của lịch hẹn trong quy trình --%>
        <c:set var="stepIndex" value="${{'PENDING': 0, 'CONFIRMED': 1, 'CHECKED_IN': 2, 'IN_PROGRESS': 3, 'COMPLETED': 5}[booking.status]}" />
        <c:choose>
            <c:when test="${booking.status == 'CANCELLED'}">
                <div class="alert alert-danger d-flex align-items-center gap-2 mb-4"><i class="bi bi-x-circle"></i>Lịch hẹn này đã bị hủy.</div>
            </c:when>
            <c:when test="${stepIndex != null}">
                <ol class="booking-steps mb-4" aria-label="Tiến độ lịch hẹn">
                    <c:forEach var="step" items="${['Đặt lịch', 'Xác nhận', 'Tiếp nhận xe', 'Đang thi công', 'Hoàn thành']}" varStatus="st">
                        <li class="${st.index < stepIndex ? 'is-done' : (st.index == stepIndex ? 'is-current' : '')}"
                            ${st.index == stepIndex ? 'aria-current="step"' : ''}>
                            <span class="booking-step-dot"><i class="bi ${st.index < stepIndex ? 'bi-check-lg' : 'bi-circle-fill'}"></i></span>
                            <span class="booking-step-label">${step}</span>
                        </li>
                    </c:forEach>
                </ol>
            </c:when>
        </c:choose>

        <div class="record-layout">
            <div>
                <section class="record-section">
                        <h2>Thông tin lịch hẹn</h2>
                        <div class="row g-3">
                            <div class="col-sm-6"><div class="text-muted small">Thời gian hẹn</div><strong><c:out value="${formattedBookingTime}" /></strong></div>
                            <div class="col-sm-6"><div class="text-muted small">Trạng thái</div>
                                <span class="badge ${booking.status == 'CONFIRMED' ? 'badge-subtle-primary' : booking.status == 'PENDING' ? 'badge-subtle-warning' : booking.status == 'CANCELLED' ? 'badge-subtle-danger' : 'badge-subtle-success'}">
                                    <c:choose>
                                        <c:when test="${booking.status == 'PENDING'}">Chờ xác nhận</c:when>
                                        <c:when test="${booking.status == 'CONFIRMED'}">Đã xác nhận</c:when>
                                        <c:when test="${booking.status == 'CHECKED_IN'}">Đã tiếp nhận</c:when>
                                        <c:when test="${booking.status == 'IN_PROGRESS'}">Đang thực hiện</c:when>
                                        <c:when test="${booking.status == 'COMPLETED'}">Hoàn thành</c:when>
                                        <c:when test="${booking.status == 'CANCELLED'}">Đã hủy</c:when>
                                        <c:otherwise><c:out value="${displayLabels[booking.status]}" default="—" /></c:otherwise>
                                    </c:choose>
                                </span>
                            </div>
                            <div class="col-sm-6"><div class="text-muted small">Khách hàng</div><strong><c:out value="${booking.customer.fullName}" /></strong></div>
                            <div class="col-sm-6"><div class="text-muted small">Điện thoại</div><strong><c:out value="${booking.customer.phone}" /></strong></div>
                            <div class="col-12">
                                <div class="text-muted small">Phương tiện</div>
                                <strong><c:out value="${booking.vehicle.brand}" /> <c:out value="${booking.vehicle.model}" /></strong> <span class="plate ms-1"><c:out value="${booking.vehicle.licensePlate}" /></span>
                            </div>
                            <c:if test="${not empty booking.notes}"><div class="col-12"><div class="text-muted small">Ghi chú</div><c:out value="${booking.notes}" /></div></c:if>
                        </div>
                </section>
                <section class="record-section">
                        <h2>Dịch vụ đã đăng ký</h2>
                        <div class="table-responsive"><table class="table align-middle">
                            <thead><tr><th>Dịch vụ</th><th class="text-center">Thời lượng</th><th class="text-end">Giá đã chốt</th></tr></thead>
                            <tbody>
                                <c:forEach var="item" items="${booking.services}">
                                    <tr>
                                        <td>
                                            <c:out value="${item.service.serviceName}" />
                                        </td>
                                        <td class="text-center">
                                            <c:out value="${item.service.estimatedDurationMinutes}" /> phút</td>
                                        <td class="text-end">
                                            <fmt:formatNumber value="${item.price}" pattern="#,##0" /> ₫</td>
                                    </tr>
                                </c:forEach>
                            </tbody>
                            <tfoot>
                                <tr class="record-total">
                                    <th colspan="2">Tổng tiền</th>
                                    <th class="text-end">
                                        <c:set var="total" value="0" /><c:forEach var="item" items="${booking.services}"><c:set var="total" value="${total + item.price}" /></c:forEach><fmt:formatNumber value="${total}" pattern="#,##0" /> ₫</th>
                                </tr>
                            </tfoot>
                        </table></div>
                </section>

                <section class="record-section">
                        <h2>Lịch sử thay đổi</h2>
                        <c:choose><c:when test="${not empty bookingHistory}">
                            <div class="table-responsive"><table class="table table-sm align-middle mb-0">
                                <thead><tr><th>Thời điểm</th><th>Người cập nhật</th><th>Trạng thái</th><th>Ghi chú</th></tr></thead>
                                <tbody>
                                    <c:forEach var="entry" items="${bookingHistory}">
                                    <tr>
                                        <td>
                                            <c:out value="${entry.formattedChangeTime}" />
                                        </td>
                                        <td>
                                            <c:out value="${entry.changedByName}" />
                                        </td>
                                        <td>
                                            <c:out value="${entry.previousStatusLabel}" /> → <c:out value="${entry.newStatusLabel}" />
                                        </td>
                                        <td>
                                            <c:out value="${entry.comment}" />
                                        </td>
                                    </tr>
                                    </c:forEach>
                                </tbody>
                            </table></div>
                        </c:when><c:otherwise><p class="text-muted mb-0">Chưa có lịch sử trạng thái.</p></c:otherwise></c:choose>
                </section>
            </div>
            <aside class="record-aside">
                <section>
                    <h2>Thao tác</h2>
                    <c:if test="${not isCustomer and booking.status == 'PENDING'}">
                        <form method="post" action="${pageContext.request.contextPath}/bookings" class="mb-2">
                            <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}" /><input type="hidden" name="bookingId" value="${booking.bookingId}" /><input type="hidden" name="action" value="confirm" /><button class="btn btn-success w-100">Xác nhận lịch</button>
                        </form>
                        <form method="post" action="${pageContext.request.contextPath}/bookings" class="mb-2">
                            <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}" /><input type="hidden" name="bookingId" value="${booking.bookingId}" /><input type="hidden" name="action" value="reject" /><button class="btn btn-outline-danger w-100">Từ chối lịch</button>
                        </form>
                    </c:if>
                    <c:if test="${not isCustomer and (booking.status == 'CONFIRMED' or booking.status == 'CHECKED_IN')}">
                        <a href="${pageContext.request.contextPath}/dispatch?bookingId=${booking.bookingId}" class="btn btn-primary w-100 mb-2"><i class="bi bi-diagram-3 me-1"></i>Điều phối khoang &amp; KTV</a>
                        <c:if test="${booking.status == 'CONFIRMED'}">
                            <a href="${pageContext.request.contextPath}/checkin?bookingId=${booking.bookingId}" class="btn btn-outline-primary w-100 mb-2"><i class="bi bi-box-arrow-in-down-right me-1"></i>Tiếp nhận xe (Check-in)</a>
                        </c:if>
                    </c:if>
                    <c:if test="${isCustomer and (booking.status == 'PENDING' or booking.status == 'CONFIRMED')}">
                        <form method="post" action="${pageContext.request.contextPath}/bookings" class="mb-2">
                            <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}" /><input type="hidden" name="bookingId" value="${booking.bookingId}" /><input type="hidden" name="action" value="cancel" /><button class="btn btn-outline-danger w-100">Hủy lịch hẹn</button>
                        </form>
                    </c:if>
                    <c:if test="${booking.status != 'PENDING' and booking.status != 'CONFIRMED' and (isCustomer or booking.status != 'CHECKED_IN')}"><p class="text-muted mb-0">Không có thao tác khả dụng với trạng thái hiện tại.</p></c:if>
                </section>
                <c:if test="${booking.status == 'PENDING' or booking.status == 'CONFIRMED'}">
                    <section>
                        <h2>Đổi lịch hẹn</h2>
                        <form method="post" action="${pageContext.request.contextPath}/bookings" class="vstack gap-3">
                            <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}" />
                            <input type="hidden" name="bookingId" value="${booking.bookingId}" />
                            <input type="hidden" name="action" value="reschedule" />
                            <div>
                                <label class="form-label small fw-semibold" for="newBookingDate">Ngày hẹn mới</label>
                                <input type="date" id="newBookingDate" name="newBookingDate" class="form-control" value="<c:out value='${bookingDateIso}' />" required />
                            </div>
                            <div>
                                <label class="form-label small fw-semibold" for="newTimeSlot">Giờ bắt đầu mới (bội 30 phút)</label>
                                <input type="time" id="newTimeSlot" name="newTimeSlot" class="form-control" step="1800" value="<c:out value='${bookingTimeIso}' />" required />
                            </div>
                            <div>
                                <label class="form-label small fw-semibold" for="rescheduleReason">Lý do đổi lịch</label>
                                <input type="text" id="rescheduleReason" name="rescheduleReason" class="form-control" maxlength="200" placeholder="VD: Khách bận đột xuất..." />
                            </div>
                            <button type="submit" class="btn btn-outline-primary w-100">Xác nhận đổi lịch</button>
                        </form>
                    </section>
                </c:if>
            </aside>
        </div>
    </div>
</main>
<%@ include file="../layout/footer.jspf" %>
