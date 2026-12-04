
<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>

<c:set var="pageTitle" value="Đặt lịch chăm sóc xe - CarCareBooking" />

<%@ include file="../layout/header.jspf" %>
<%@ include file="../layout/sidebar.jspf" %>

<main id="main-content" class="content-wrapper">
    <div class="${isCustomer ? 'customer-portal-container' : 'container-fluid px-md-4'} py-3">

        <!-- TIÊU ĐỀ -->
        <div class="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4">
            <div>
                <h1 class="page-title fw-bold mb-1">
                    <i class="bi bi-calendar2-check text-primary me-2"></i>
                    Đặt lịch chăm sóc xe
                </h1>
                <p class="text-muted mb-0">
                    Lựa chọn phương tiện, dịch vụ và thời gian phù hợp.
                </p>
            </div>

            <a href="${pageContext.request.contextPath}/bookings"
               class="btn btn-outline-secondary">
                <i class="bi bi-arrow-left me-1"></i>
                Danh sách lịch hẹn
            </a>
        </div>

        <!-- THÔNG BÁO LỖI -->
        <c:if test="${not empty errorMessage}">
            <div class="alert alert-danger alert-dismissible fade show" role="alert">
                <i class="bi bi-exclamation-circle me-2"></i>
                <c:out value="${errorMessage}" />
                <button type="button" class="btn-close"
                        data-bs-dismiss="alert"></button>
            </div>
        </c:if>

        <c:if test="${param.msg == 'created'}">
            <div class="alert alert-success">
                <i class="bi bi-check-circle me-2"></i>
                Đặt lịch hẹn thành công!
            </div>
        </c:if>

        <!-- THANH CÁC BƯỚC -->
        <div class="card border-0 shadow-sm mb-4">
            <div class="card-body py-3">
                <div class="row g-3 text-center">

                    <div class="col-6 col-md-3">
                        <div class="text-primary fw-bold">
                            <i class="bi bi-1-circle-fill me-1"></i>
                            Phương tiện
                        </div>
                    </div>

                    <div class="col-6 col-md-3">
                        <div class="text-primary fw-bold">
                            <i class="bi bi-2-circle-fill me-1"></i>
                            Dịch vụ
                        </div>
                    </div>

                    <div class="col-6 col-md-3">
                        <div class="text-primary fw-bold">
                            <i class="bi bi-3-circle-fill me-1"></i>
                            Thời gian
                        </div>
                    </div>

                    <div class="col-6 col-md-3">
                        <div class="text-primary fw-bold">
                            <i class="bi bi-4-circle-fill me-1"></i>
                            Xác nhận
                        </div>
                    </div>

                </div>
            </div>
        </div>

        <form method="post"
              action="${pageContext.request.contextPath}/bookings"
              id="bookingWizardForm">

            <input type="hidden" name="action" value="saveBooking" />
            <input type="hidden" name="csrfToken" value="${sessionScope.CSRF_TOKEN}" />

            <div class="row g-4">

                <!-- CỘT THÔNG TIN ĐẶT LỊCH -->
                <div class="col-lg-8">

                    <!-- 1. PHƯƠNG TIỆN -->
                    <div class="card border-0 shadow-sm mb-4">
                        <div class="card-body p-4">

                            <div class="d-flex align-items-center mb-4">
                                <div class="rounded-circle bg-primary bg-opacity-10
                                            text-primary p-3 me-3">
                                    <i class="bi bi-car-front-fill fs-4"></i>
                                </div>

                                <div>
                                    <h5 class="fw-bold mb-1">
                                        1. Thông tin phương tiện
                                    </h5>
                                    <p class="text-muted small mb-0">
                                        Chọn xe cần sử dụng dịch vụ chăm sóc.
                                    </p>
                                </div>
                            </div>

                            <c:if test="${isStaffBooking}">
                                <div class="mb-3">
                                    <label class="form-label fw-semibold">
                                        Khách hàng
                                        <span class="text-danger">*</span>
                                    </label>

                                    <select class="form-select"
                                            name="customerId"
                                            id="customerId"
                                            required>

                                        <option value="">
                                            -- Chọn khách hàng --
                                        </option>

                                        <c:forEach var="customer"
                                                   items="${customerList}">
                                            <option value="${customer.customerId}">
                                                <c:out value="${customer.fullName}" />
                                                -
                                                <c:out value="${customer.phone}" />
                                            </option>
                                        </c:forEach>

                                    </select>
                                </div>
                            </c:if>

                            <div>
                                <label class="form-label fw-semibold">
                                    <c:choose>
                                        <c:when test="${isStaffBooking}">
                                            Phương tiện của khách hàng
                                        </c:when>
                                        <c:otherwise>
                                            Phương tiện của bạn
                                        </c:otherwise>
                                    </c:choose>
                                    <span class="text-danger">*</span>
                                </label>

                                <select class="form-select"
                                        name="vehicleId"
                                        id="vehicleId"
                                        required>

                                    <option value="">
                                        -- Chọn phương tiện --
                                    </option>

                                    <c:forEach var="v" items="${userVehicles}">
                                        <option value="${v.vehicleId}"
                                                data-customer-id="${v.customerId}"
                                                ${param.vehicleId == v.vehicleId ? 'selected' : ''}>

                                            <c:out value="${v.licensePlate}" />
                                            -
                                            <c:out value="${v.brand}" />
                                            <c:out value="${v.model}" />
                                            (
                                            <c:out value="${displayLabels[v.vehicleType]}" default="—" />
                                            )

                                        </option>
                                    </c:forEach>

                                </select>

                                <c:if test="${isCustomer}">
                                    <div class="mt-3">
                                        <a href="${pageContext.request.contextPath}/vehicles?action=add"
                                           class="btn btn-outline-primary btn-sm">
                                            <i class="bi bi-plus-circle me-1"></i>
                                            Đăng ký xe mới
                                        </a>
                                    </div>
                                </c:if>
                            </div>

                        </div>
                    </div>

                    <!-- 2. DỊCH VỤ -->
                    <div class="card border-0 shadow-sm mb-4">
                        <div class="card-body p-4">

                            <div class="d-flex align-items-center mb-4">
                                <div class="rounded-circle bg-success bg-opacity-10
                                            text-success p-3 me-3">
                                    <i class="bi bi-tools fs-4"></i>
                                </div>

                                <div>
                                    <h5 class="fw-bold mb-1">
                                        2. Lựa chọn dịch vụ
                                    </h5>
                                    <p class="text-muted small mb-0">
                                        Bạn có thể lựa chọn nhiều dịch vụ cùng lúc.
                                    </p>
                                </div>
                            </div>

                            <div class="row g-3">

                                <c:forEach var="s" items="${serviceList}">
                                    <div class="col-md-6">

                                        <label class="card h-100 border service-option
                                                      p-3"
                                               style="cursor:pointer;">

                                            <div class="d-flex align-items-start gap-3">

                                                <input
                                                    class="form-check-input service-checkbox mt-1"
                                                    type="checkbox"
                                                    name="serviceIds"
                                                    value="${s.serviceId}"
                                                    data-price="${s.basePrice}"
                                                    data-duration="${s.estimatedDurationMinutes}"
                                                    ${param.serviceId == s.serviceId ? 'checked' : ''}>

                                                <div class="flex-grow-1">

                                                    <div class="fw-semibold mb-2">
                                                        <c:out value="${s.serviceName}" />
                                                    </div>

                                                    <div class="small text-muted mb-2">
                                                        <i class="bi bi-clock me-1"></i>
                                                        <c:out value="${s.estimatedDurationMinutes}" />
                                                        phút
                                                    </div>

                                                    <div class="text-primary fw-bold">
                                                        <fmt:formatNumber
                                                            value="${s.basePrice}"
                                                            pattern="#,##0.##" />
                                                        VNĐ
                                                    </div>

                                                </div>

                                            </div>

                                        </label>
                                    </div>
                                </c:forEach>

                            </div>

                            <div class="alert alert-light border mt-4 mb-0">
                                <i class="bi bi-info-circle text-primary me-2"></i>
                                Thời lượng và giá tiền được tính theo các dịch vụ
                                bạn lựa chọn.
                            </div>

                            <!-- GHI CHÚ -->
                            <div class="mt-4">
                                <label class="form-label fw-semibold">
                                    Ghi chú / Yêu cầu đặc biệt
                                </label>

                                <textarea class="form-control"
                                          name="customerNotes"
                                          rows="3"
                                          maxlength="500"
                                          placeholder="Nhập yêu cầu thêm nếu có..."></textarea>
                            </div>

                        </div>
                    </div>

                    <!-- 3. NGÀY VÀ GIỜ -->
                    <div class="card border-0 shadow-sm mb-4">
                        <div class="card-body p-4">

                            <div class="d-flex align-items-center mb-4">
                                <div class="rounded-circle bg-warning bg-opacity-10
                                            text-warning p-3 me-3">
                                    <i class="bi bi-calendar-week fs-4"></i>
                                </div>

                                <div>
                                    <h5 class="fw-bold mb-1">
                                        3. Thời gian tiếp nhận
                                    </h5>
                                    <p class="text-muted small mb-0">
                                        Chọn ngày và giờ bắt đầu trong giờ làm việc; dịch vụ cần kết thúc trước giờ đóng cửa.
                                    </p>
                                </div>
                            </div>

                            <div class="row g-3">

                                <div class="col-md-6">
                                    <label class="form-label fw-semibold">
                                        Ngày hẹn
                                        <span class="text-danger">*</span>
                                    </label>

                                    <input type="date"
                                           class="form-control"
                                           name="bookingDate"
                                           id="bookingDate"
                                           required />
                                </div>

                                <div class="col-md-6">
                                    <label class="form-label fw-semibold">
                                        Giờ hẹn
                                        <span class="text-danger">*</span>
                                    </label>

                                    <select class="form-select"
                                            name="timeSlot"
                                            id="timeSlot"
                                            required
                                            disabled>

                                        <option value="">
                                            -- Chọn ngày và dịch vụ trước --
                                        </option>

                                    </select>
                                </div>

                            </div>

                            <div class="mt-3 small text-muted"
                                 id="timeSlotMessage">
                                <i class="bi bi-info-circle me-1"></i>
                                Giờ bắt đầu sẽ được hiển thị sau khi bạn chọn ngày và dịch vụ.
                                Tình trạng sức chứa sẽ dùng cơ chế chung của đặt lịch và điều phối.
                            </div>

                        </div>
                    </div>

                    <!-- 4. XÁC NHẬN -->
                    <div class="card border-0 shadow-sm mb-4">
                        <div class="card-body p-4">

                            <div class="d-flex align-items-center mb-3">
                                <div class="rounded-circle bg-info bg-opacity-10
                                            text-info p-3 me-3">
                                    <i class="bi bi-clipboard-check fs-4"></i>
                                </div>

                                <div>
                                    <h5 class="fw-bold mb-1">
                                        4. Xác nhận đặt lịch
                                    </h5>
                                    <p class="text-muted small mb-0">
                                        Kiểm tra thông tin trước khi gửi yêu cầu.
                                    </p>
                                </div>
                            </div>

                            <div class="bg-light rounded p-3">
                                <div class="mb-2">
                                    <span class="text-muted">Phương tiện:</span>
                                    <strong id="summaryVehicle">Chưa chọn</strong>
                                </div>

                                <div class="mb-2">
                                    <span class="text-muted">Ngày hẹn:</span>
                                    <strong id="summaryDate">Chưa chọn</strong>
                                </div>

                                <div>
                                    <span class="text-muted">Giờ hẹn:</span>
                                    <strong id="summaryTime">Chưa chọn</strong>
                                </div>
                            </div>

                        </div>
                    </div>

                    <!-- NÚT ĐIỀU KHIỂN -->
                    <div class="d-flex flex-wrap justify-content-between gap-2">
                        <a href="${pageContext.request.contextPath}/bookings"
                           class="btn btn-outline-secondary px-4">
                            <i class="bi bi-x-circle me-1"></i>
                            Hủy thao tác
                        </a>

                        <button type="submit"
                                class="btn btn-primary px-4 fw-semibold">
                            <i class="bi bi-check2-circle me-1"></i>
                            Xác nhận đặt lịch
                        </button>
                    </div>

                </div>

                <!-- CỘT TÓM TẮT -->
                <div class="col-lg-4">

                    <div class="card border-0 shadow-sm"
                         style="position:sticky; top:20px;">

                        <div class="card-header bg-primary text-white py-3">
                            <h5 class="fw-bold mb-0">
                                <i class="bi bi-receipt me-2"></i>
                                Tóm tắt đặt lịch
                            </h5>
                        </div>

                        <div class="card-body p-4">

                            <div class="d-flex justify-content-between mb-3">
                                <span class="text-muted">Số dịch vụ</span>
                                <strong id="selectedServiceCount">0</strong>
                            </div>

                            <div class="d-flex justify-content-between mb-3">
                                <span class="text-muted">Thời lượng</span>
                                <strong id="estimatedDuration">0 phút</strong>
                            </div>

                            <hr />

                            <div class="mb-3">
                                <div class="text-muted small mb-2">
                                    Dịch vụ đã chọn
                                </div>

                                <div id="summaryServices"
                                     class="small text-secondary">
                                    Chưa chọn dịch vụ
                                </div>
                            </div>

                            <hr />

                            <div class="d-flex justify-content-between align-items-center">
                                <span class="fw-semibold">
                                    Tổng tiền dự kiến
                                </span>
                            </div>

                            <div class="text-primary fw-bold fs-3 mt-2"
                                 id="estimatedTotal">
                                0 VNĐ
                            </div>

                            <div class="alert alert-info small mt-4 mb-0">
                                <i class="bi bi-info-circle me-1"></i>
                                Giá tiền được xác nhận theo bảng giá tại thời
                                điểm tạo lịch hẹn.
                            </div>

                        </div>
                    </div>

                </div>

            </div>
        </form>

    </div>
</main>

<!-- LỌC XE THEO KHÁCH HÀNG -->
<c:if test="${isStaffBooking}">
    <script>
        document.addEventListener("DOMContentLoaded", function () {

            const customerSelect =
                document.getElementById("customerId");

            const vehicleSelect =
                document.getElementById("vehicleId");

            if (!customerSelect || !vehicleSelect) {
                return;
            }

            function filterVehicles() {

                const customerId = customerSelect.value;

                vehicleSelect.value = "";

                Array.from(vehicleSelect.options).forEach(function (option) {

                    if (!option.value) {
                        option.hidden = false;
                        return;
                    }

                    option.hidden =
                        !customerId ||
                        option.dataset.customerId !== customerId;
                });
            }

            customerSelect.addEventListener("change", filterVehicles);

            filterVehicles();
        });
    </script>
</c:if>

<!-- TẢI DANH SÁCH GIỜ VÀ CẬP NHẬT TÓM TẮT -->
<script>
document.addEventListener("DOMContentLoaded", function () {

    const contextPath = "${pageContext.request.contextPath}";

    const dateInput = document.getElementById("bookingDate");
    const timeSelect = document.getElementById("timeSlot");
    const vehicleSelect = document.getElementById("vehicleId");

    const serviceCheckboxes =
        document.querySelectorAll(".service-checkbox");

    const timeMessage =
        document.getElementById("timeSlotMessage");

    const summaryVehicle =
        document.getElementById("summaryVehicle");

    const summaryDate =
        document.getElementById("summaryDate");

    const summaryTime =
        document.getElementById("summaryTime");

    const summaryServices =
        document.getElementById("summaryServices");

    let requestNumber = 0;

    // Đặt ngày nhỏ nhất là hôm nay
    const today = new Date();
    const localToday = new Date(
        today.getTime() - today.getTimezoneOffset() * 60000
    ).toISOString().split("T")[0];

    dateInput.min = localToday;

    // Lấy dịch vụ được chọn
    function getSelectedServices() {

        return Array.from(serviceCheckboxes)
                .filter(function (checkbox) {
                    return checkbox.checked;
                });
    }

    // Cập nhật thông tin tóm tắt
    function updateSummary() {

        const selectedServices = getSelectedServices();
        let totalPrice = 0;
        let totalDuration = 0;
        for (const service of selectedServices) {
            totalPrice += Number(service.dataset.price || 0);
            totalDuration += Number(service.dataset.duration || 0);
        }
        document.getElementById("selectedServiceCount").textContent = selectedServices.length;
        document.getElementById("estimatedDuration").textContent = totalDuration + " phút";
        document.getElementById("estimatedTotal").textContent = totalPrice.toLocaleString("vi-VN") + " VNĐ";

        if (selectedServices.length === 0) {
            summaryServices.textContent = "Chưa chọn dịch vụ";
        } else {

            const names = selectedServices.map(function (checkbox) {
                const label = checkbox.closest(".service-option");
                const name = label.querySelector(".fw-semibold");
                return name ? name.textContent.trim() : "";
            });

            summaryServices.innerHTML = "";

            names.forEach(function (name) {
                const item = document.createElement("div");
                item.className = "mb-1";
                item.textContent = "• " + name;
                summaryServices.appendChild(item);
            });
        }

        if (vehicleSelect.selectedIndex > 0) {
            summaryVehicle.textContent =
                vehicleSelect.options[vehicleSelect.selectedIndex].text.trim();
        } else {
            summaryVehicle.textContent = "Chưa chọn";
        }

        if (dateInput.value) {
            const date = new Date(dateInput.value + "T00:00:00");

            summaryDate.textContent =
                date.toLocaleDateString("vi-VN");
        } else {
            summaryDate.textContent = "Chưa chọn";
        }

        if (timeSelect.value) {
            summaryTime.textContent = timeSelect.value;
        } else {
            summaryTime.textContent = "Chưa chọn";
        }
    }

    // Hiển thị thông báo và khóa danh sách giờ
    function resetTimeSelect(message) {

        timeSelect.innerHTML = "";

        const option = document.createElement("option");
        option.value = "";
        option.textContent = message;

        timeSelect.appendChild(option);
        timeSelect.disabled = true;

        timeMessage.textContent = message;

        updateSummary();
    }

    // Tải giờ bắt đầu trong giờ hoạt động theo thời lượng dịch vụ.
    async function loadAvailableSlots() {

        const currentRequest = ++requestNumber;

        const selectedServices = getSelectedServices();

        const bookingDate = dateInput.value;

        timeSelect.value = "";

        if (!bookingDate) {
            resetTimeSelect("Vui lòng chọn ngày hẹn.");
            return;
        }

        if (selectedServices.length === 0) {
            resetTimeSelect("Vui lòng chọn ít nhất một dịch vụ.");
            return;
        }

        resetTimeSelect("Đang tải giờ bắt đầu...");

        const params = new URLSearchParams();

        params.append("action", "availableSlots");
        params.append("date", bookingDate);

        selectedServices.forEach(function (checkbox) {
            params.append("serviceIds", checkbox.value);
        });

        try {

            const response = await fetch(
                contextPath + "/bookings?" + params.toString(),
                {
                    method: "GET",
                    cache: "no-store"
                }
            );

            if (!response.ok) {
                throw new Error("Không thể tải danh sách giờ.");
            }

            const data = await response.json();

            // Bỏ qua kết quả của yêu cầu cũ
            if (currentRequest !== requestNumber) {
                return;
            }

            timeSelect.innerHTML = "";

            if (!data.slots || data.slots.length === 0) {

                const option = document.createElement("option");
                option.value = "";
                option.textContent = "-- Không có giờ bắt đầu phù hợp --";

                timeSelect.appendChild(option);
                timeSelect.disabled = true;

                timeMessage.textContent =
                    data.message || "Không có giờ bắt đầu phù hợp.";

                updateSummary();
                return;
            }

            const firstOption = document.createElement("option");
            firstOption.value = "";
            firstOption.textContent = "-- Chọn giờ hẹn --";

            timeSelect.appendChild(firstOption);

            data.slots.forEach(function (slot) {

                const option = document.createElement("option");

                option.value = slot;
                option.textContent = slot;

                timeSelect.appendChild(option);
            });

            timeSelect.disabled = false;

            timeMessage.textContent =
                "Có " + data.slots.length
                + " giờ bắt đầu phù hợp với giờ hoạt động và thời lượng dịch vụ.";

            updateSummary();

        } catch (error) {

            if (currentRequest !== requestNumber) {
                return;
            }

            resetTimeSelect(
                "Không thể tải giờ hẹn. Vui lòng thử lại."
            );

            console.error(error);
        }
    }

    // Khi thay đổi ngày
    dateInput.addEventListener("change", function () {
        loadAvailableSlots();
        updateSummary();
    });

    // Khi thay đổi dịch vụ
    serviceCheckboxes.forEach(function (checkbox) {

        checkbox.addEventListener("change", function () {
            loadAvailableSlots();
            updateSummary();
        });
    });

    // Khi thay đổi phương tiện
    vehicleSelect.addEventListener("change", updateSummary);

    // Khi chọn giờ
    timeSelect.addEventListener("change", updateSummary);

    // Kiểm tra trước khi gửi form
    document.getElementById("bookingWizardForm")
            .addEventListener("submit", function (event) {

        if (!vehicleSelect.value) {
            event.preventDefault();
            window.CarCareFeedback(event.currentTarget, "Vui lòng chọn phương tiện.");
            vehicleSelect.focus();
            return;
        }

        if (getSelectedServices().length === 0) {
            event.preventDefault();
            window.CarCareFeedback(event.currentTarget, "Vui lòng chọn ít nhất một dịch vụ.");
            return;
        }

        if (!dateInput.value || !timeSelect.value) {
            event.preventDefault();
            window.CarCareFeedback(event.currentTarget, "Vui lòng chọn ngày và giờ hẹn hợp lệ.");
            return;
        }
    });

    updateSummary();
});
</script>

<%@ include file="../layout/footer.jspf" %>
