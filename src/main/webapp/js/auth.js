// Trang đăng nhập / đăng ký / khôi phục mật khẩu: hiện mật khẩu và chống gửi form hai lần.
document.addEventListener('DOMContentLoaded', function () {
    document.querySelectorAll('[data-toggle-password]').forEach(function (button) {
        button.addEventListener('click', function () {
            var input = document.getElementById(button.dataset.togglePassword);
            if (!input) return;
            var show = input.type === 'password';
            input.type = show ? 'text' : 'password';
            button.querySelector('i').className = show ? 'bi bi-eye-slash' : 'bi bi-eye';
        });
    });

    document.querySelectorAll('form[data-busy-text]').forEach(function (form) {
        form.addEventListener('submit', function () {
            var button = form.querySelector('[type="submit"]');
            if (!button) return;
            button.dataset.label = button.innerHTML;
            button.disabled = true;
            button.innerHTML = '<span class="spinner-border spinner-border-sm" aria-hidden="true"></span> '
                + form.dataset.busyText;
        });
    });
});

// Quay lại bằng nút Back: bật lại nút gửi đã bị khóa.
window.addEventListener('pageshow', function () {
    document.querySelectorAll('form[data-busy-text] [type="submit"]:disabled').forEach(function (button) {
        button.disabled = false;
        if (button.dataset.label) button.innerHTML = button.dataset.label;
    });
});
