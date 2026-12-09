# CarCare — Design System

Hướng giao diện: **xưởng chăm sóc xe cao cấp + nền tảng dịch vụ hiện đại**. Chính xác, tiết chế, dữ liệu là nhân vật chính.
Mã nguồn: `src/main/webapp/css/app.css` (token + thành phần), `src/main/webapp/js/ui.js` (toast, kiểm tra form), `src/main/webapp/js/main.js` (hành vi chung).

## 1. Vấn đề của giao diện cũ

- Quá nhiều màu nhấn cùng lúc (xanh, cam, tím, gradient), mỗi thẻ một màu → mắt không biết nhìn đâu trước.
- Mọi thứ là thẻ bo tròn + icon tròn màu → lặp lại, "giống template AI".
- Tiêu đề, nút, ô số liệu đều có icon trang trí; con số không nổi bật bằng icon.
- Thông báo thành công là khối alert chắn đầu trang, không tự ẩn; báo lỗi form dùng bong bóng mặc định của trình duyệt (tiếng Anh).
- Bảng: mã lịch, ngày, tên khách xuống dòng; biển số hiển thị không thống nhất.

## 2. Nguyên tắc

1. **Một màu hành động** (navy logo). Màu phụ ngọc chỉ là tín hiệu nhỏ: mục đang chọn, việc đang diễn ra.
2. Xanh lá / cam / đỏ **chỉ** để báo trạng thái.
3. Khối phẳng, viền 1px; bóng đổ chỉ cho lớp nổi (menu, modal, toast).
4. Không gradient trang trí (ngoại lệ duy nhất: mép ảnh bìa trang chủ khách hàng hòa vào nền).
5. Con số và tiêu đề dùng font hẹp Barlow Semi Condensed (gợi đồng hồ, biển báo xe).
6. Bố cục theo mục đích trang, không phải lưới thẻ giống nhau.

## 3. Token

| Nhóm | Sáng | Tối |
|---|---|---|
| `--cc-primary` | `#17375F` | `#A3BEE2` |
| `--cc-secondary` | `#0B7C71` | `#4CC7B6` |
| `--cc-bg` / `--cc-surface` | `#F3F4F6` / `#FFFFFF` | `#0C0F13` / `#14181D` |
| `--cc-border` / `--cc-border-strong` | `#E1E4E8` / `#C9CED6` | `#262C34` / `#37404B` |
| `--cc-text` / `--cc-muted` | `#111418` / `#687180` | `#E7E9EC` / `#8B93A0` |
| `--cc-ink` (sidebar) | `#101419` | `#090B0E` |
| success / warning / danger / info | `#1B6E46` `#94580A` `#B12A21` `#24578F` | `#6CC497` `#E2B163` `#EF8B83` `#8FB4E3` |
| Biểu đồ `--cc-chart-1..4` | navy, ngọc, xám xanh, đồng | bản sáng tương ứng |

- **Chữ:** Be Vietnam Pro (nội dung), Barlow Semi Condensed (h1, số liệu, giá, biển số). Thang: 12 · 13 · 15 · 17 · 22 · 30 · 40px.
- **Khoảng cách:** bậc 4px — `--cc-s1..s7` = 4/8/12/16/24/32/48.
- **Bo góc:** 4 (badge) · 6 (nút, ô nhập) · 8 (panel) · 12 (modal, ảnh bìa).
- **Chế độ tối:** chỉ đổi biến; thành phần không cần viết lại.

## 4. Thành phần

| Thành phần | Class | Ghi chú |
|---|---|---|
| Đầu trang | `.page-head` | Tiêu đề + mô tả trái, hành động phải |
| Tiêu đề mục | `.section-head` | Dùng ngoài khối dữ liệu |
| Dải KPI | `.kpi-strip` trên `.row` | Các ô liền nhau, chia bằng đường kẻ; 2 cột trên mobile |
| Lối tắt | `.quick-links` + `.role-quick-card` | Hàng liên kết có mũi tên, không icon |
| Dây chuyền | `.job-pipeline` | Công đoạn nối tiếp (dashboard quản lý) |
| Nút | `.btn-primary`, `.btn-outline-secondary` | Mọi biến thể outline màu gộp về một kiểu trung tính |
| Đang xử lý | `.btn.is-loading` | Tự gắn khi gửi form |
| Form | `.form-control`, `.cc-field-error` | Lỗi hiện ngay dưới ô, tiếng Việt |
| Bộ lọc | `.filter-bar` | Thanh công cụ phẳng ngay trên bảng |
| Badge trạng thái | `.badge-subtle-*` | Chấm màu + chữ trên nền nhạt |
| Biển số | `.plate` | Kiểu biển số trắng viền đen |
| Toast | `CarCareToast(msg, tone)` | Tự ẩn sau 5s, dừng khi rê chuột |
| Modal xác nhận | `#actionConfirm` | Tự áp cho form POST có `data-confirm` |
| Trạng thái rỗng | `.empty-state` | Icon xám + tiêu đề + gợi ý + hành động |

Thông báo thành công từ Servlet: thêm `data-flash` vào alert → tự chuyển thành toast.

## 5. Bố cục theo trang

- **Trang chủ khách hàng:** ảnh bìa xưởng → dải tổng quan → lịch hẹn đang theo dõi (dữ liệu thật, có trạng thái rỗng) → bảng tiến độ → xe của tôi → bảng giá dạng thực đơn.
- **Dashboard quản lý:** KPI → doanh thu & hiệu suất KTV → dây chuyền thi công → bảng khoang.
- **Danh sách:** đầu trang → thanh lọc phẳng → bảng (cột mã không xuống dòng, cột thao tác căn phải).
- **Form đặt lịch:** các mục đánh số trong cột chính + tóm tắt dính bên phải (xuống dưới khi màn hẹp).

## 6. Responsive

Mốc: 1200 (menu khách hàng gập), 992 (ảnh bìa xếp dọc, bảng giá 1 cột), 768 (sidebar thành offcanvas), 576 (KPI 2 cột).
Hỗ trợ `prefers-reduced-motion`; bản in luôn dùng màu sáng.

## 7. Vòng Design Critique (bản sắc từng loại trang)

| Tiêu chí | Vấn đề tìm thấy | Đã xử lý |
|---|---|---|
| Card thiếu mục đích | Chi tiết lịch hẹn có 4 card, trang chủ khách hàng lặp số liệu | Chi tiết lịch hẹn thành hồ sơ một cột kèm thanh bên mảnh; bỏ dải KPI và hàng lối tắt trùng menu ở trang chủ khách |
| Bo góc đồng loạt | Mọi khối đều 8px | Thang 2 / 4 / 6 / 10px theo vai trò của từng thành phần |
| Màu thiếu chiều sâu | Toàn bộ xám–trắng, phẳng | Dải điều hành than chì ở dashboard nhân viên; nền trang tối hơn một bậc |
| Bố cục giống nhau | Trang nào cũng là tiêu đề + KPI + card bảng | Dashboard = dải điều hành tối; Dịch vụ (khách) = danh mục biên tập chia chương 01/02/03; Quản lý = bảng dày, thao tác dạng icon |
| Typography | Ít cấp bậc | Nhãn eyebrow (chữ hẹp, in hoa, giãn chữ), tiêu đề danh mục 52px, số KPI 40px |
| Bảng | Hàng cao vì chữ và nút xuống dòng | Tên, ngày, biển số không xuống dòng; từ 3 thao tác trở lên chỉ hiện icon có chú thích |
| Tin cậy | Khách thấy số liệu nội bộ ("Ngừng cung cấp") | Khách chỉ thấy dịch vụ đang mở và cam kết duyệt hạng mục phát sinh |

Thành phần mới: `.eyebrow`, `.ops-date`, `.catalog-head`, `.catalog-chapter`, `.attention-list`, `.record-layout`, `.record-section`, `.record-aside`, `.table-actions.is-compact`.
