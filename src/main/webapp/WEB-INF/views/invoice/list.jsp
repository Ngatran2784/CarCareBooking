<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<c:set var="pageTitle" value="Hóa đơn & Thanh toán - CarCareBooking" />
<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main class="content-wrapper">
    <div class="container-fluid">
        <!-- Tiêu đề trang & Tác vụ -->
        <div class="d-flex flex-wrap justify-content-between align-items-center mb-4 gap-2">
            <div>
                <h3 class="fw-bold mb-1"><i class="bi bi-receipt text-primary me-2"></i>Quản lý Hóa đơn & Thanh toán</h3>
                <p class="text-muted small mb-0">Theo dõi dòng tiền thu phí, chiết khấu hội viên và xuất hóa đơn dịch vụ chăm sóc xe</p>
            </div>
            <div>
                <a href="${pageContext.request.contextPath}/home" class="btn btn-outline-secondary btn-sm">
                    <i class="bi bi-arrow-left me-1"></i> Bảng điều khiển
                </a>
            </div>
        </div>

        <!-- Bảng danh sách hóa đơn SaaS -->
        <div class="card border-0 shadow-sm">
            <div class="card-header bg-white py-3 d-flex flex-wrap justify-content-between align-items-center gap-2">
                <span class="fw-bold text-dark"><i class="bi bi-cash-stack me-2 text-primary"></i>Danh sách chứng từ thanh toán</span>
                <div class="d-flex gap-2">
                    <input type="text" class="form-control form-control-sm" placeholder="Tìm theo mã HD, khách hàng..." style="width: 220px;">
                </div>
            </div>
            <div class="table-responsive">
                <table class="table table-hover align-middle mb-0">
                    <thead>
                        <tr>
                            <th style="width: 120px;">Mã hóa đơn</th>
                            <th>Khách hàng</th>
                            <th>Biển số xe</th>
                            <th>Ngày lập</th>
                            <th class="text-end">Tổng tiền dịch vụ</th>
                            <th class="text-center">Phương thức</th>
                            <th class="text-center">Trạng thái</th>
                            <th class="text-end" style="width: 120px;">Thao tác</th>
                        </tr>
                    </thead>
                    <tbody>
                        <tr>
                            <td><span class="badge badge-subtle-secondary font-monospace">#INV-2026-001</span></td>
                            <td>
                                <div class="fw-bold text-dark">Nguyễn Văn A</div>
                                <small class="text-muted">Hội viên Vàng (Gold)</small>
                            </td>
                            <td><span class="badge badge-subtle-secondary font-monospace">30A-123.45</span></td>
                            <td>
                                <div class="fw-semibold text-dark"><%= java.time.LocalDate.now() %></div>
                                <small class="text-muted">10:30</small>
                            </td>
                            <td class="text-end fw-bold text-primary fs-6">2.250.000 VNĐ</td>
                            <td class="text-center"><span class="badge badge-subtle-info"><i class="bi bi-qr-code me-1"></i>Chuyển khoản</span></td>
                            <td class="text-center"><span class="badge badge-subtle-success"><i class="bi bi-check-circle-fill me-1"></i>Đã thanh toán</span></td>
                            <td class="text-end">
                                <button type="button" class="btn btn-outline-primary btn-sm" title="In phiếu thu">
                                    <i class="bi bi-printer"></i>
                                </button>
                            </td>
                        </tr>
                        <tr>
                            <td><span class="badge badge-subtle-secondary font-monospace">#INV-2026-002</span></td>
                            <td>
                                <div class="fw-bold text-dark">Trần Thị B</div>
                                <small class="text-muted">Hội viên Tiêu chuẩn</small>
                            </td>
                            <td><span class="badge badge-subtle-secondary font-monospace">51F-888.99</span></td>
                            <td>
                                <div class="fw-semibold text-dark"><%= java.time.LocalDate.now() %></div>
                                <small class="text-muted">11:15</small>
                            </td>
                            <td class="text-end fw-bold text-dark fs-6">150.000 VNĐ</td>
                            <td class="text-center"><span class="badge badge-subtle-secondary"><i class="bi bi-cash me-1"></i>Tiền mặt</span></td>
                            <td class="text-center"><span class="badge badge-subtle-warning"><i class="bi bi-clock me-1"></i>Chờ thu phí</span></td>
                            <td class="text-end">
                                <button type="button" class="btn btn-primary btn-sm" title="Thu tiền">
                                    <i class="bi bi-credit-card me-1"></i> Thu
                                </button>
                            </td>
                        </tr>
                    </tbody>
                </table>
            </div>
        </div>
    </div>
</main>

<%@ include file="../layout/footer.jspf" %>
