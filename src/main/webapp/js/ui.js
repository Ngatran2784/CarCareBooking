// Thành phần giao diện dùng chung cho mọi trang (kể cả đăng nhập): toast và kiểm tra dữ liệu form.

// Toast: thông báo kết quả thao tác ở góc dưới phải, tự ẩn sau vài giây (dừng khi rê chuột).
window.CarCareToast = function (message, tone = 'success') {
    let stack = document.querySelector('.cc-toasts');
    if (!stack) {
        stack = document.createElement('div');
        stack.className = 'cc-toasts';
        stack.setAttribute('aria-live', 'polite');
        document.body.append(stack);
    }
    const toast = document.createElement('div');
    toast.className = 'cc-toast';
    toast.dataset.tone = tone;
    toast.setAttribute('role', 'status');
    toast.innerHTML = '<i class="bi ' + (tone === 'info' ? 'bi-info-circle' : 'bi-check-circle') + '" aria-hidden="true"></i>'
        + '<div class="cc-toast-body"></div>'
        + '<button type="button" class="cc-toast-close" aria-label="Đóng thông báo"><i class="bi bi-x-lg" aria-hidden="true"></i></button>';
    toast.querySelector('.cc-toast-body').textContent = message;
    stack.append(toast);

    let timer = null;
    const close = function () {
        clearTimeout(timer);
        toast.classList.add('is-leaving');
        toast.addEventListener('animationend', () => toast.remove(), {once: true});
        setTimeout(() => toast.remove(), 400);
    };
    const start = function () { timer = setTimeout(close, 5000); };
    toast.querySelector('.cc-toast-close').addEventListener('click', close);
    toast.addEventListener('mouseenter', () => clearTimeout(timer));
    toast.addEventListener('mouseleave', start);
    start();
};

// Kiểm tra dữ liệu ngay tại ô nhập thay cho bong bóng mặc định của trình duyệt.
(function () {
    let focusedThisRound = false;
    // Câu báo lỗi tiếng Việt, không phụ thuộc ngôn ngữ của trình duyệt.
    function messageFor(field) {
        const v = field.validity;
        if (v.valueMissing) return field.tagName === 'SELECT' || field.type === 'radio' || field.type === 'checkbox'
            ? 'Vui lòng chọn một mục.' : 'Vui lòng nhập thông tin này.';
        if (v.typeMismatch) return field.type === 'email' ? 'Email chưa đúng định dạng.' : 'Giá trị chưa đúng định dạng.';
        if (v.patternMismatch) return field.title || 'Giá trị chưa đúng định dạng.';
        if (v.tooShort) return 'Cần ít nhất ' + field.minLength + ' ký tự.';
        if (v.tooLong) return 'Tối đa ' + field.maxLength + ' ký tự.';
        if (v.rangeUnderflow) return 'Giá trị nhỏ nhất là ' + field.min + '.';
        if (v.rangeOverflow) return 'Giá trị lớn nhất là ' + field.max + '.';
        if (v.stepMismatch || v.badInput) return 'Giá trị không hợp lệ.';
        return field.validationMessage;
    }
    function errorFor(field) {
        const anchor = field.closest('.input-group, .auth-field') || field;
        let error = anchor.parentElement.querySelector(':scope > .cc-field-error');
        if (!error) {
            error = document.createElement('div');
            error.className = 'cc-field-error';
            error.id = (field.id || field.name || 'field') + '-error';
            anchor.after(error);
        }
        return error;
    }
    document.addEventListener('invalid', function (event) {
        const field = event.target;
        if (!field.matches('input, select, textarea')) return;
        event.preventDefault();
        field.classList.add('is-invalid');
        const error = errorFor(field);
        error.textContent = messageFor(field);
        field.setAttribute('aria-describedby', error.id);
        if (!focusedThisRound) {
            focusedThisRound = true;
            field.focus();
            setTimeout(() => { focusedThisRound = false; }, 0);
        }
    }, true);
    const recheck = function (event) {
        const field = event.target;
        if (!field.classList?.contains('is-invalid') || !field.checkValidity) return;
        if (field.checkValidity()) {
            field.classList.remove('is-invalid');
            field.removeAttribute('aria-describedby');
            const anchor = field.closest('.input-group, .auth-field') || field;
            anchor.parentElement.querySelector(':scope > .cc-field-error')?.remove();
        }
    };
    document.addEventListener('input', recheck);
    document.addEventListener('change', recheck);
})();
