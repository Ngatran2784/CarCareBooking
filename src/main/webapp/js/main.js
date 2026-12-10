// Phản hồi tại biểu mẫu. Thông báo kết quả nghiệp vụ vẫn do Servlet trả về.
window.CarCareFeedback = function (form, message, tone = 'warning') {
    if (!form) return;
    let notice = form.querySelector(':scope > [data-form-feedback]');
    if (!notice) {
        notice = document.createElement('div');
        notice.dataset.formFeedback = '';
        notice.setAttribute('role', 'alert');
        form.prepend(notice);
    }
    notice.className = 'alert alert-' + tone;
    notice.textContent = message;
    notice.tabIndex = -1;
    notice.focus();
};
// CarCareBooking - Global Script
document.addEventListener('DOMContentLoaded', function () {
    // Thông báo thành công từ Servlet hiển thị thành toast thay cho khối alert chắn đầu trang.
    document.querySelectorAll('main [data-flash], main .alert-success.alert-dismissible, main .alert-info.alert-dismissible').forEach(function (notice) {
        const text = notice.textContent.replace(/\s+/g, ' ').trim();
        if (!text) return;
        window.CarCareToast(text, notice.classList.contains('alert-info') ? 'info' : 'success');
        notice.remove();
    });

    const sidebarToggle = document.getElementById('sidebarToggle');
    if (sidebarToggle) {
        const setCollapsed = function (collapsed) {
            document.body.classList.toggle('sidebar-collapsed', collapsed);
            sidebarToggle.setAttribute('aria-expanded', String(!collapsed));
            sidebarToggle.setAttribute('aria-label', collapsed ? 'Mở rộng thanh bên' : 'Thu gọn thanh bên');
        };
        try {
            setCollapsed(localStorage.getItem('carcare.sidebarCollapsed') === 'true');
        } catch (error) {
            setCollapsed(false);
        }
        sidebarToggle.addEventListener('click', function () {
            const collapsed = !document.body.classList.contains('sidebar-collapsed');
            setCollapsed(collapsed);
            try {
                localStorage.setItem('carcare.sidebarCollapsed', String(collapsed));
            } catch (error) {
                // Thu gọn vẫn hoạt động khi trình duyệt chặn lưu tùy chọn.
            }
        });
    }

    document.querySelectorAll('.sidebar .nav-link').forEach(function (link) {
        const label = link.textContent.trim();
        link.setAttribute('aria-label', label);
        link.title = label;
    });

    const actionIcons = new Map([
        ['Thêm mới', 'plus-lg'], ['Xem chi tiết', 'eye'], ['Chi tiết', 'eye'],
        ['Chỉnh sửa', 'pencil'], ['Sửa', 'pencil'], ['Xóa', 'trash'],
        ['Lưu', 'check-lg'], ['Hủy', 'x-lg'], ['Quay lại', 'arrow-left'],
        ['Tìm kiếm', 'search'], ['Lọc', 'funnel'], ['Đặt lại', 'arrow-counterclockwise'],
        ['Xác nhận', 'check-circle'], ['Từ chối', 'x-circle'], ['Phê duyệt', 'check-circle'],
        ['Phân công', 'person-check'], ['Thanh toán', 'credit-card'],
        ['Bàn giao', 'key'], ['Xác nhận bàn giao', 'key'], ['In hóa đơn', 'printer'],
        ['Xuất dữ liệu', 'download'], ['Xuất CSV', 'download'], ['Lưu thay đổi', 'check-lg'],
        ['Ghi nhận thanh toán', 'credit-card']
    ]);
    const iconLabels = {
        eye: 'Xem chi tiết', 'eye-fill': 'Xem chi tiết', pencil: 'Chỉnh sửa',
        'pencil-square': 'Chỉnh sửa', 'pencil-fill': 'Chỉnh sửa', trash: 'Xóa',
        'trash-fill': 'Xóa', 'trash3': 'Xóa', 'plus-lg': 'Thêm mới',
        'person-plus': 'Thêm mới', printer: 'In hóa đơn', download: 'Xuất dữ liệu',
        lock: 'Khóa tài khoản', unlock: 'Mở khóa tài khoản', search: 'Tìm kiếm',
        funnel: 'Lọc', 'arrow-left': 'Quay lại', 'chevron-left': 'Trang trước',
        'chevron-right': 'Trang sau', 'box-arrow-up-right': 'Mở chi tiết'
    };

    document.querySelectorAll('main .btn, .app-topbar .btn').forEach(function (button) {
        const label = button.textContent.trim().replace(/\s+/g, ' ');
        let icon = button.querySelector('.bi');
        if (!icon && actionIcons.has(label)) {
            icon = document.createElement('i');
            icon.className = 'bi bi-' + actionIcons.get(label);
            button.prepend(icon);
        }
        if (!icon) return;
        icon.setAttribute('aria-hidden', 'true');
        if (label || button.querySelector('img')) return;

        const iconName = Array.from(icon.classList).find(function (name) {
            return name.startsWith('bi-');
        });
        const accessibleName = button.getAttribute('aria-label') || button.title
            || (iconName && iconLabels[iconName.slice(3)]);
        if (accessibleName) {
            button.classList.add('btn-icon');
            button.setAttribute('aria-label', accessibleName);
            if (!button.title) button.title = accessibleName;
        }
    });

    document.querySelectorAll('main .table').forEach(function (table) {
        let region = table.closest('.table-responsive');
        if (!region) {
            region = document.createElement('div');
            region.className = 'table-responsive';
            table.before(region);
            region.append(table);
        }
        region.tabIndex = 0;
        region.setAttribute('role', 'region');
        region.setAttribute('aria-label', 'Bảng dữ liệu có thể cuộn ngang');

        table.querySelectorAll('tbody td').forEach(function (cell) {
            let group = cell.querySelector(':scope > .table-actions');
            const container = cell.children.length === 1 && cell.firstElementChild.matches('div.d-flex')
                ? cell.firstElementChild : cell;
            const actions = Array.from(container.children);
            const isAction = function (node) {
                return node.matches('a.btn, button.btn, form:has(.btn), .dropdown:has(.btn)');
            };
            if (!group && actions.length && actions.every(isAction)
                    && !Array.from(container.childNodes).some(n => n.nodeType === Node.TEXT_NODE && n.textContent.trim())) {
                group = container === cell ? document.createElement('div') : container;
                group.classList.add('table-actions');
                if (container === cell) {
                    group.append(...actions);
                    cell.append(group);
                }
            }
            if (!group) return;

            cell.classList.add('table-action-cell');
            const heading = table.tHead?.rows[0]?.cells[cell.cellIndex];
            if (heading) heading.classList.add('table-action-heading');
            // Từ 3 thao tác trở lên: chỉ hiện icon (tên thao tác nằm trong title/aria-label) để hàng không bị cao.
            const buttons = group.querySelectorAll('.btn');
            if (buttons.length >= 3 && buttons.length <= 4 && Array.from(buttons).every(b => b.querySelector('.bi'))) {
                buttons.forEach(function (button) {
                    const label = button.textContent.trim().replace(/\s+/g, ' ');
                    button.title = label;
                    button.setAttribute('aria-label', label);
                });
                group.classList.add('is-compact');
            }
            if (buttons.length <= 4) return;

            // Mở rộng trong hàng để danh sách không bị vùng cuộn ngang cắt mất.
            const details = document.createElement('details');
            details.className = 'table-action-menu';
            const summary = document.createElement('summary');
            summary.className = 'btn btn-sm btn-light';
            summary.innerHTML = '<i class="bi bi-three-dots" aria-hidden="true"></i> Thao tác';
            group.before(details);
            details.append(summary, group);
        });
    });

    const submittedForms = new Set();
    const modalElement = document.getElementById('actionConfirm');
    const modal = modalElement && window.bootstrap?.Modal.getOrCreateInstance(modalElement);
    const accept = modalElement?.querySelector('[data-confirm-accept]');
    let pending = null;
    let approved = null;

    const actions = {
        deleteService: ['Xóa dịch vụ', 'danger'], deleteShift: ['Xóa ca làm việc', 'danger'],
        deleteBay: ['Xóa khoang dịch vụ', 'danger'], deleteMaintenance: ['Xóa lịch bảo trì', 'danger'],
        deleteSkill: ['Xóa kỹ năng', 'danger'], deleteHoliday: ['Xóa ngày nghỉ', 'danger'],
        cancel: ['Hủy lịch hẹn', 'warning'], reject: ['Từ chối lịch hẹn', 'warning'],
        confirm: ['Xác nhận lịch hẹn', 'primary'], reschedule: ['Đổi lịch hẹn', 'warning'],
        assign: ['Phân công công đoạn', 'primary'], autoAssign: ['Điều phối tự động', 'primary'],
        reassign: ['Thay đổi điều phối', 'warning'], approve: ['Chấp thuận chi phí phát sinh', 'primary'],
        submitQC: ['Gửi kiểm định chất lượng', 'primary'], handover: ['Bàn giao xe', 'primary'],
        receive: ['Xác nhận tiếp nhận xe', 'primary'], propose: ['Gửi đề xuất phát sinh', 'primary'],
        start: ['Bắt đầu công việc', 'primary'], completeItem: ['Hoàn thành hạng mục', 'primary'],
        changePassword: ['Đổi mật khẩu', 'warning'], hours: ['Cập nhật giờ hoạt động', 'warning'],
        'invoices:create': ['Lập hóa đơn', 'primary'],
        'additional-services:reject': ['Từ chối dịch vụ phát sinh', 'warning']
    };

    function confirmationFor(form, action, fields) {
        const endpoint = new URL(form.getAttribute('action') || location.href, location.href).pathname.split('/').pop();
        if (endpoint === 'payments') return ['Xác nhận thanh toán', 'primary'];
        if (action === 'delete') {
            return [endpoint === 'vehicles' ? 'Xóa phương tiện' : 'Xóa khách hàng', 'danger'];
        }
        if (action === 'toggleStatus') {
            return fields.get('newStatus') === 'LOCKED'
                ? ['Khóa tài khoản', 'warning'] : ['Mở khóa tài khoản', 'primary'];
        }
        if (endpoint === 'users' && action === 'update') return ['Lưu thay đổi tài khoản và phân quyền', 'warning'];
        if (action === 'service' && fields.get('status') === 'INACTIVE') {
            return ['Ngừng hoạt động dịch vụ', 'warning'];
        }
        if (action === 'shift' && fields.get('status') === 'ABSENT') {
            return ['Đánh dấu vắng ca làm việc', 'warning'];
        }
        if (endpoint === 'quality-checks' && action === 'review') {
            return fields.getAll('passed').length < fields.getAll('reviewed').length
                ? ['Yêu cầu làm lại', 'warning'] : ['Xác nhận nghiệm thu', 'primary'];
        }
        return actions[endpoint + ':' + action] || actions[action];
    }

    function confirmationSubject(form, fields) {
        const row = form.closest('tr');
        const rowLabel = row && Array.from(row.cells).slice(0, 2)
            .map(cell => cell.textContent.trim().replace(/\s+/g, ' ')).join(' · ');
        const heading = form.closest('.card-body')?.querySelector('h5')?.textContent.trim();
        const selectedLabels = ['roleId', 'bayId', 'technicianId'].map(name =>
            form.querySelector('select[name="' + name + '"]')?.selectedOptions[0]?.textContent.trim()
        ).filter(Boolean);
        const identifiers = [
            ['invoiceId', 'Hóa đơn'], ['bookingId', 'Lịch hẹn'], ['jobId', 'Thẻ công việc'],
            ['requestId', 'Yêu cầu'], ['id', 'Bản ghi']
        ];
        const identifier = identifiers.find(([key]) => fields.get(key));
        const base = form.dataset.confirmSubject || rowLabel || heading
            || fields.get('service_name') || (identifier && identifier[1] + ' #' + fields.get(identifier[0]))
            || document.querySelector('main h1')?.textContent.trim();
        const amount = fields.get('amount');
        const price = amount && Number.isFinite(Number(amount))
            ? new Intl.NumberFormat('vi-VN', {style: 'currency', currency: 'VND'}).format(Number(amount)) : '';
        return [base, ...selectedLabels, price].filter(Boolean).join(' · ');
    }

    modalElement?.addEventListener('shown.bs.modal', function () {
        modalElement.querySelector('[data-bs-dismiss="modal"]').focus();
    });
    modalElement?.addEventListener('hidden.bs.modal', function () {
        const request = pending;
        pending = null;
        if (!request) return;
        request.origin?.focus();
        if (!request.accepted || !request.form.isConnected) return;
        // Chỉ lần gửi lại này được qua modal và vẫn chạy validation của biểu mẫu.
        approved = request.form;
        try {
            request.form.requestSubmit(request.submitter || undefined);
        } finally {
            approved = null;
        }
    });
    modalElement?.addEventListener('hide.bs.modal', function () {
        // Chuyển focus ra ngoài modal trước khi Bootstrap ẩn vùng trợ năng.
        if (modalElement.contains(document.activeElement)) document.activeElement.blur();
    });
    accept?.addEventListener('click', function () {
        if (!pending || pending.accepted) return;
        pending.accepted = true;
        accept.disabled = true;
        modal.hide();
    });

    document.addEventListener('submit', function (event) {
        const form = event.target;
        if (event.defaultPrevented || form.getAttribute('method')?.toLowerCase() !== 'post') return;
        if (submittedForms.has(form) || pending) {
            event.preventDefault();
            return;
        }
        const fields = new FormData(form);
        const action = event.submitter?.name === 'action' ? event.submitter.value : fields.get('action');
        const config = confirmationFor(form, action, fields);
        if (config && approved !== form) {
            event.preventDefault();
            if (!modal) {
                window.CarCareFeedback(form, 'Không thể mở hộp thoại xác nhận. Vui lòng tải lại trang.', 'danger');
                return;
            }
            const [title, tone] = config;
            const subject = confirmationSubject(form, fields);
            pending = {form, submitter: event.submitter, origin: event.submitter || document.activeElement};
            modalElement.dataset.tone = tone;
            modalElement.querySelector('.action-confirm-icon i').className = 'bi bi-' +
                ({danger: 'trash3', warning: 'exclamation-triangle', primary: 'check-circle'}[tone]);
            modalElement.querySelector('#actionConfirmTitle').textContent = title;
            modalElement.querySelector('#actionConfirmMessage').textContent = form.dataset.confirm
                || 'Bạn có muốn tiếp tục thao tác này không?';
            const subjectElement = modalElement.querySelector('#actionConfirmSubject');
            subjectElement.textContent = subject;
            subjectElement.hidden = !subject;
            accept.className = 'btn btn-' + tone;
            accept.textContent = tone === 'danger' ? 'Xác nhận xóa' : 'Xác nhận';
            accept.disabled = false;
            modal.show();
            return;
        }

        submittedForms.add(form);
        form.setAttribute('aria-busy', 'true');
        if (event.submitter) {
            event.submitter.setAttribute('aria-disabled', 'true');
            if (event.submitter.matches('.btn')) event.submitter.classList.add('is-loading');
        }
    });
    window.addEventListener('pageshow', function () {
        submittedForms.forEach(function (form) {
            form.removeAttribute('aria-busy');
            form.querySelectorAll('[aria-disabled="true"]:is(button,input)').forEach(function (button) {
                button.removeAttribute('aria-disabled');
                button.classList.remove('is-loading');
            });
        });
        submittedForms.clear();
    });

    // 1. Tô sáng mục menu đang mở trong sidebar, navbar ngang hoặc dropdown khách hàng
    var currentPath = window.location.pathname.replace(/\/+$/, '');
    var currentSearch = window.location.search;
    var currentFull = currentPath + currentSearch;

    var matchedLink = null;
    var exactMatchFound = false;

    var navLinks = document.querySelectorAll('.sidebar .nav-link, .app-topbar .nav-link, .app-topbar .dropdown-item, .app-topbar .btn-book-now');
    navLinks.forEach(function (link) {
        var href = link.getAttribute('href');
        if (!href || href === '#' || href.startsWith('javascript:')) return;

        try {
            var linkUrl = new URL(link.href, window.location.origin);
            if (linkUrl.hash) return;
            var linkPath = linkUrl.pathname.replace(/\/+$/, '');
            var linkFull = linkPath + linkUrl.search;

            if (linkFull === currentFull) {
                matchedLink = link;
                exactMatchFound = true;
            } else if (!exactMatchFound && !linkUrl.search && linkPath === currentPath) {
                matchedLink = link;
            } else if (!exactMatchFound && linkPath.endsWith('/home') && (currentPath.endsWith('/home') || currentPath === '' || currentPath.endsWith('/carcare'))) {
                matchedLink = link;
            }
        } catch (e) {}
    });

    if (matchedLink) {
        matchedLink.classList.add('active');
        matchedLink.setAttribute('aria-current', 'page');
        var parentDropdown = matchedLink.closest('.dropdown');
        if (parentDropdown) {
            var toggle = parentDropdown.querySelector('.nav-link.dropdown-toggle');
            if (toggle) toggle.classList.add('active');
        }
    }

    // Sidebar giữ vị trí cuộn khi chuyển trang: vị trí đã được khôi phục ngay trong sidebar.jspf;
    // ở đây chỉ cuộn vừa đủ nếu mục đang chọn nằm ngoài vùng nhìn thấy, rồi lưu lại vị trí mới.
    // Chỉ đổi scrollTop của vùng menu, không dùng scrollIntoView để nội dung chính không bị cuộn theo.
    const sidebarNav = document.getElementById('sidebarNav');
    if (sidebarNav && sidebarNav.dataset.scrollKey) {
        const scrollKey = sidebarNav.dataset.scrollKey;
        const saveScroll = function () {
            try {
                sessionStorage.setItem(scrollKey, String(Math.round(sidebarNav.scrollTop)));
            } catch (error) {
                // Không lưu được thì lần sau sidebar chỉ cuộn tới mục đang chọn.
            }
        };
        const revealActive = function () {
            const active = sidebarNav.querySelector('.nav-link.active');
            if (!active || sidebarNav.clientHeight === 0) return;
            const box = sidebarNav.getBoundingClientRect();
            const item = active.getBoundingClientRect();
            const margin = 12;
            if (item.top < box.top + margin) {
                sidebarNav.scrollTop -= box.top + margin - item.top;
            } else if (item.bottom > box.bottom - margin) {
                sidebarNav.scrollTop += item.bottom - box.bottom + margin;
            }
        };
        revealActive();
        saveScroll();
        let saveTimer = null;
        sidebarNav.addEventListener('scroll', function () {
            clearTimeout(saveTimer);
            saveTimer = setTimeout(saveScroll, 120);
        }, {passive: true});
        sidebarNav.addEventListener('click', function (event) {
            if (event.target.closest('a')) saveScroll();
        });
        window.addEventListener('pagehide', saveScroll);
        // Thu gọn / mở rộng làm thay đổi chiều cao các mục: giữ mục đang chọn trong tầm nhìn.
        if (sidebarToggle) sidebarToggle.addEventListener('click', function () {
            requestAnimationFrame(function () { revealActive(); saveScroll(); });
        });
        // Mở menu trên điện thoại: offcanvas lúc trước bị ẩn nên cần kiểm tra lại khi hiện.
        sidebarNav.closest('.sidebar').addEventListener('shown.bs.offcanvas', revealActive);
    }

    const locationLabel = document.getElementById('workspaceLocation');
    if (locationLabel) {
        const pageHeading = document.querySelector('main h1, main h2');
        const label = pageHeading || matchedLink;
        if (label) locationLabel.textContent = label.textContent.trim();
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
    document.querySelectorAll('main .alert').forEach(function (notice) {
        if (!notice.hasAttribute('role')) {
            notice.setAttribute('role', notice.matches('.alert-danger, .alert-warning') ? 'alert' : 'status');
        }
    });
    document.querySelectorAll('.alert-auto-dismiss').forEach(function (alertElem) {
        setTimeout(function () {
            var bsAlert = window.bootstrap?.Alert.getOrCreateInstance(alertElem);
            if (bsAlert) bsAlert.close();
        }, 6000);
    });

    // 4. Phân trang thống nhất cho bảng và danh sách [data-paginate], [data-paginate-list], [data-paginate-grid]
    function attachPagination(container, getItems, pageSize, insertTarget) {
        if (!container || pageSize <= 0) return;
        let currentPage = 1;
        const footer = document.createElement('div');
        footer.className = 'card-footer d-flex flex-wrap justify-content-between align-items-center gap-2 py-2 border-top';
        footer.hidden = true;
        insertTarget.after(footer);

        function render(resetPage) {
            if (resetPage) currentPage = 1;
            const items = getItems().filter(function (el) { return !el.hidden; });
            const total = items.length;
            const totalPages = Math.max(1, Math.ceil(total / pageSize));
            if (currentPage > totalPages) currentPage = totalPages;
            const start = (currentPage - 1) * pageSize;
            const end = start + pageSize;

            items.forEach(function (el, idx) {
                el.classList.toggle('d-none', idx < start || idx >= end);
            });

            if (total <= pageSize) {
                footer.hidden = true;
                footer.innerHTML = '';
                return;
            }
            footer.hidden = false;
            const showFrom = start + 1;
            const showTo = Math.min(end, total);

            let pagesHtml = '';
            const addBtn = function (label, page, disabled, active) {
                pagesHtml += '<li class="page-item' + (disabled ? ' disabled' : '') + (active ? ' active' : '') + '">'
                    + '<button type="button" class="page-link" data-page="' + page + '"'
                    + (disabled ? ' disabled' : '') + '>' + label + '</button></li>';
            };
            addBtn('&laquo;', currentPage - 1, currentPage === 1, false);
            const winStart = Math.max(1, currentPage - 2);
            const winEnd = Math.min(totalPages, currentPage + 2);
            if (winStart > 1) {
                addBtn('1', 1, false, false);
                if (winStart > 2) pagesHtml += '<li class="page-item disabled"><span class="page-link">…</span></li>';
            }
            for (let p = winStart; p <= winEnd; p++) {
                addBtn(String(p), p, false, p === currentPage);
            }
            if (winEnd < totalPages) {
                if (winEnd < totalPages - 1) pagesHtml += '<li class="page-item disabled"><span class="page-link">…</span></li>';
                addBtn(String(totalPages), totalPages, false, false);
            }
            addBtn('&raquo;', currentPage + 1, currentPage === totalPages, false);

            footer.innerHTML = '<div class="small text-muted">Hiển thị <strong>' + showFrom + '–' + showTo + '</strong> / <strong>' + total + '</strong> mục (Trang ' + currentPage + '/' + totalPages + ')</div>'
                + '<nav aria-label="Phân trang danh sách"><ul class="pagination pagination-sm mb-0">' + pagesHtml + '</ul></nav>';
        }

        footer.addEventListener('click', function (ev) {
            const btn = ev.target.closest('button[data-page]');
            if (!btn || btn.disabled) return;
            currentPage = parseInt(btn.dataset.page, 10) || 1;
            render(false);
        });

        container.addEventListener('carcare:tableFiltered', function () {
            render(true);
        });

        render(true);
    }

    document.querySelectorAll('table[data-paginate]').forEach(function (table) {
        const size = parseInt(table.dataset.paginate, 10) || 10;
        const target = table.closest('.table-responsive') || table;
        attachPagination(table, function () {
            const rows = Array.from(table.querySelectorAll('tbody > tr'));
            return rows.filter(function (tr) {
                return !(tr.cells.length === 1 && tr.cells[0].colSpan > 1);
            });
        }, size, target);
    });

    document.querySelectorAll('[data-paginate-list], [data-paginate-grid]').forEach(function (el) {
        const size = parseInt(el.dataset.paginateList || el.dataset.paginateGrid, 10) || 10;
        attachPagination(el, function () {
            return Array.from(el.children);
        }, size, el);
    });
});
