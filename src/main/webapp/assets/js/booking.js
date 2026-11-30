
// CarCareBooking - Booking Form

document.addEventListener("DOMContentLoaded", function () {
    const checkboxes = document.querySelectorAll(".service-checkbox");
    const form = document.getElementById("bookingWizardForm");

    const countElement = document.getElementById("selectedServiceCount");
    const durationElement = document.getElementById("estimatedDuration");
    const totalElement = document.getElementById("estimatedTotal");

    function formatCurrency(amount) {
        return new Intl.NumberFormat("vi-VN").format(amount) + " VN\u0110";
    }

    function calculateEstimatedTotal() {
        let totalPrice = 0;
        let totalDuration = 0;
        let count = 0;

        checkboxes.forEach(function (checkbox) {
            if (checkbox.checked) {
                totalPrice += Number(checkbox.dataset.price || 0);
                totalDuration += Number(checkbox.dataset.duration || 0);
                count++;
            }
        });

        if (countElement) {
            countElement.textContent = count;
        }

        if (durationElement) {
            durationElement.textContent = totalDuration + " ph\u00FAt";
        }

        if (totalElement) {
            totalElement.textContent = formatCurrency(totalPrice);
        }
    }

    checkboxes.forEach(function (checkbox) {
        checkbox.addEventListener("change", calculateEstimatedTotal);
    });

    if (form) {
        form.addEventListener("submit", function (event) {
            const selectedServices = document.querySelectorAll(
                ".service-checkbox:checked"
            );

            if (selectedServices.length === 0) {
                event.preventDefault();
                alert("Vui l\u00F2ng ch\u1ECDn \u00EDt nh\u1EA5t m\u1ED9t d\u1ECBch v\u1EE5.");
            }
        });
    }

    calculateEstimatedTotal();
});
