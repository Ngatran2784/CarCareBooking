// Client feedback complements the server's decoded-image and multipart validation.
document.querySelectorAll('input[type="file"][name="photos"]').forEach(function (input) {
    function validate() {
        const files = Array.from(input.files || []);
        let message = '';
        if (files.length > 10) message = 'Chọn tối đa 10 ảnh mỗi lần.';
        else if (files.some(file => !['image/jpeg', 'image/png'].includes(file.type))) message = 'Chỉ chấp nhận ảnh JPEG hoặc PNG.';
        else if (files.some(file => file.size === 0 || file.size > 5 * 1024 * 1024)) message = 'Mỗi ảnh phải từ 1 byte đến 5 MB.';
        else if (files.reduce((total, file) => total + file.size, 0) > 21 * 1024 * 1024) message = 'Tổng dung lượng ảnh tối đa 21 MB.';
        input.setCustomValidity(message);
        if (message) input.reportValidity();
    }
    input.addEventListener('change', validate);
    input.form.addEventListener('submit', function (event) {
        validate();
        if (!input.checkValidity()) event.preventDefault();
    });
});
