# DrMayDay frontend

Ứng dụng React và Vite cho các màn hình Chi nhánh, Khoa và Phòng. Các màn hình danh sách, chi tiết, thêm, sửa, xóa và trạng thái lỗi được dựng theo Figma Mayday. Màn đăng nhập dùng số điện thoại và mật khẩu.

## Chạy trên máy

Trong Git Bash, chuyển tới frontend/mayday rồi chạy:

    npm ci --cache .npm-cache
    npm run dev

Mở http://localhost:5173/. Trong môi trường phát triển, Vite chuyển các yêu cầu /api/... tới https://mayday.leafer.dev. Đổi VITE_API_PROXY_TARGET trong .env.local khi dùng backend khác. Phiên đăng nhập được lưu trong localStorage và khôi phục khi tải lại trang nếu token còn hạn. Đăng xuất hoặc API trả 401 sẽ xóa phiên đã lưu.

Kiểm tra code bằng npm run lint và npm run build.

## Mã nguồn

    src/app/                     Điều hướng và thanh đầu trang
    src/features/auth/           Form đăng nhập và lời gọi API xác thực
    src/features/facilities/api/ Lời gọi API Chi nhánh, Khoa, Phòng
    src/features/facilities/components/ Danh sách, chi tiết, form, xác nhận xóa
    src/features/facilities/hooks/ Trạng thái tải dữ liệu, hủy request khi rời trang
    src/features/facilities/model/ Cấu hình trang, ánh xạ quan hệ, lọc, validation
    src/shared/api/              HTTP client và ApiError
    src/shared/ui/               Icon và modal dùng lại

Các component hiển thị nhận dữ liệu qua props. Trạng thái điều hướng nằm trên URL, trạng thái đăng nhập nằm trong App, trạng thái tải dữ liệu nằm trong hook, còn form giữ giá trị của lần nhập hiện tại. useEffect xử lý request và vòng đời thông báo. Các hàm ánh xạ trong model/ tạo dữ liệu mới từ response.

## Hợp đồng API

- Đăng nhập dùng POST /api/v1/auth/login với phone và password.
- Danh sách và CRUD dùng /api/branches, /api/departments, /api/rooms. Khoa nhận branch_id, Phòng nhận department_id.
- API trả { code, message, data }. HTTP client trả data, còn lỗi có status, code và details.
- Tìm kiếm gợi ý lọc trên danh sách đã tải. Backend hiện chưa có endpoint gợi ý chung hoặc phân trang.
- Khi xóa Khoa, Phòng liên quan được giữ lại với department_id bằng null. Form sửa Phòng gửi department_id mới khi chọn Khoa khác. Bỏ trống trường khi sửa giữ nguyên giá trị theo API hiện tại.

Giao diện Figma có vài mã định danh và số liệu vận hành để minh họa. Frontend hiển thị ID và các trường được API trả về.
