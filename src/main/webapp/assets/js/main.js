// CarCareBooking - Global Script
document.addEventListener('DOMContentLoaded', function () {
    // 1. Tô sáng mục menu đang mở trong sidebar hoặc navbar ngang
    var currentPath = window.location.pathname.replace(/\/+$/, '');
    var currentSearch = window.location.search;
    var currentFull = currentPath + currentSearch;

    var matchedLink = null;
    var exactMatchFound = false;

    var navLinks = document.querySelectorAll('.sidebar .nav-link, .app-topbar .nav-link');
    navLinks.forEach(function (link) {
        var href = link.getAttribute('href');
        if (!href || href === '#' || href.startsWith('javascript:')) return;

        try {
            var linkUrl = new URL(link.href, window.location.origin);
            var linkPath = linkUrl.pathname.replace(/\/+$/, '');
            var linkFull = linkPath + linkUrl.search;

            if (linkFull === currentFull) {
                matchedLink = link;
                exactMatchFound = true;
            } else if (!exactMatchFound && linkPath === currentPath && currentPath !== '' && !linkPath.endsWith('/home')) {
                matchedLink = link;
            } else if (!exactMatchFound && linkPath.endsWith('/home') && (currentPath.endsWith('/home') || currentPath === '' || currentPath.endsWith('/carcare'))) {
                matchedLink = link;
            }
        } catch (e) {}
    });

    if (matchedLink) {
        matchedLink.classList.add('active');
        matchedLink.setAttribute('aria-current', 'page');
    }

    // 2. Tự động hỗ trợ toggle mật khẩu trên mọi form
    document.querySelectorAll('[data-toggle-password]').forEach(function (btn) {
        btn.addEventListener('click', function () {
            var targetId = btn.getAttribute('data-toggle-password');
            var input = document.getElementById(targetId);
            if (!input) return;
            var isPass = input.type === 'password';
            input.type = isPass ? 'text' : 'password';
            var icon = btn.querySelector('i');
            if (icon) {
                icon.className = isPass ? 'bi bi-eye-slash' : 'bi bi-eye';
            }
        });
    });

    // 3. Tự động đóng alert sau 6 giây nếu có class alert-auto-dismiss
    document.querySelectorAll('.alert-auto-dismiss').forEach(function (alertElem) {
        setTimeout(function () {
            var bsAlert = bootstrap.Alert.getOrCreateInstance(alertElem);
            if (bsAlert) bsAlert.close();
        }, 6000);
    });
});
