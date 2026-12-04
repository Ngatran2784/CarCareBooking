<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="com.carcare.util.FormatUtil" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Thông báo hệ thống - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main id="main-content" class="content-wrapper">
    <div class="${isCustomer ? 'customer-portal-container' : 'container-fluid'} py-3">
        <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-4">
            <div>
                <h1 class="page-title fw-bold mb-1"><i class="bi bi-bell-fill text-primary me-2"></i>Thông báo của bạn</h1>
                <p class="text-muted small mb-0">Bạn có <strong><c:out value="${unreadCount}" /></strong> thông báo chưa đọc.</p>
            </div>
            <div class="d-flex gap-2">
                <c:if test="${unreadCount > 0}">
                    <form method="post" action="${ctx}/notifications" class="d-inline">
                        <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}" />
                        <input type="hidden" name="action" value="markAllRead" />
                        <button type="submit" class="btn btn-outline-primary btn-sm"><i class="bi bi-check2-all me-1"></i>Đánh dấu đã đọc tất cả</button>
                    </form>
                </c:if>
                <a href="${ctx}/home" class="btn btn-outline-secondary btn-sm"><i class="bi bi-arrow-left me-1"></i>Bảng điều khiển</a>
            </div>
        </div>

        <div class="card border-0 shadow-sm">
            <div class="list-group list-group-flush" data-paginate-list="10">
                <c:choose>
                    <c:when test="${not empty notifications}">
                        <c:forEach var="n" items="${notifications}">
                            <div class="list-group-item py-3 ${n.read ? '' : 'bg-primary-subtle bg-opacity-10'}">
                                <div class="d-flex justify-content-between align-items-start gap-3">
                                    <div>
                                        <div class="fw-bold">
                                            <c:if test="${!n.read}"><span class="badge bg-primary me-2">Mới</span></c:if>
                                            <c:out value="${n.title}" />
                                        </div>
                                        <p class="text-muted small mb-1"><c:out value="${n.message}" /></p>
                                        <div class="text-muted" style="font-size: 0.78rem;"><c:out value="${FormatUtil.formatDateTime(n.createdAt)}" /></div>
                                    </div>
                                    <c:if test="${!n.read}">
                                        <form method="post" action="${ctx}/notifications">
                                            <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}" />
                                            <input type="hidden" name="action" value="markRead" />
                                            <input type="hidden" name="notificationId" value="${n.notificationId}" />
                                            <button type="submit" class="btn btn-sm btn-outline-secondary text-nowrap">Đã đọc</button>
                                        </form>
                                    </c:if>
                                </div>
                            </div>
                        </c:forEach>
                    </c:when>
                    <c:otherwise>
                        <div class="p-5 text-center text-muted">
                            <i class="bi bi-bell-slash fs-2 d-block mb-2"></i>
                            Hiện chưa có thông báo mới nào.
                        </div>
                    </c:otherwise>
                </c:choose>
            </div>
        </div>
    </div>
</main>
<%@ include file="../layout/footer.jspf" %>
