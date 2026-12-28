# DrMayDay frontend

Ứng dụng React 19 và Vite cho DrMayDay, viết bằng JavaScript/JSX. Module cơ sở vật chất đã có màn danh sách, chi tiết, thêm, sửa, xóa, tìm kiếm và các trạng thái lỗi cho Chi nhánh, Khoa và Phòng.

Xem [SPEC.md](../../SPEC.md) để nhận việc theo module, đọc cây thư mục toàn dự án và tiêu chí hoàn thành PR. [README gốc](../../README.md) hướng dẫn phối hợp frontend/backend.

## Trạng thái phiên bản

Tài liệu được đối chiếu ngày 26/12/2026 trên nhánh `feat/frontend`.

| Phần | Trạng thái bản tích hợp |
| --- | --- |
| Cơ sở vật chất | List/detail/CRUD, modal, validation, tìm kiếm, fix P2 và khung sidebar mới |
| Đăng nhập | Phương án B nền xanh có mây, số điện thoại, hiện/ẩn mật khẩu và nút đổi trạng thái khi nhập |
| Điều hướng | AppRouter nối đầy đủ các module hiện có, sidebar luôn mở và kiểm tra quyền route |
| Typography | Be Vietnam Pro self-hosted, trọng lượng 400/500/600/700 |
| Kiểm tra phân quyền | `tests/access.test.mjs` và `tests/routes.test.mjs` kiểm tra policy, session, menu và URL con |

Login desktop co theo chiều cao màn hình, đã kiểm tra không cần cuộn ở 1366×650 và 1920×880; màn hình hẹp chuyển sang một cột. AppRouter nối các màn Bệnh nhân, Bệnh án, lịch sử khám, UAS7, tổn thương da, kho ảnh, đơn thuốc, xét nghiệm, mẫu phiếu khám, thông báo và quản trị. Quyền thao tác và phạm vi dữ liệu vẫn do từng module và backend kiểm soát.

## Chạy trên máy

Cài Node.js đáp ứng yêu cầu của phiên bản Vite trong lockfile. Từ thư mục gốc repository, chạy

```bash
cd frontend/mayday
npm ci
npm run dev
```

Mở URL trong terminal. Cổng mặc định là `5173` nếu còn trống. Các lệnh dùng được trong PowerShell hoặc Git Bash.

Nếu cần đổi cấu hình, sao chép `.env.example` thành `.env.local` trong thư mục này, ví dụ bằng PowerShell

```powershell
Copy-Item .env.example .env.local
```

Cấu hình mẫu hiện có

```dotenv
VITE_API_BASE_URL=/api
VITE_API_PROXY_TARGET=https://mayday.leafer.dev
```

`VITE_API_BASE_URL` là tiền tố HTTP client ghép trước đường dẫn module. `VITE_API_PROXY_TARGET` là backend mà Vite chuyển yêu cầu `/api` tới trong chế độ dev. Khi đổi backend, cập nhật `.env.local` và khởi động lại Vite. Các biến `VITE_*` xuất hiện trong frontend nên chỉ dùng cho cấu hình công khai như URL.

Nếu dùng backend local, đặt proxy target theo địa chỉ/cổng backend đang chạy. Checkout backend hiện tại chưa có controller auth local. Việc thử đăng nhập thành công cần backend đã triển khai auth và tài khoản được cấp.

## API và đăng nhập

Với `VITE_API_BASE_URL=/api`, đường dẫn được ghép như sau

| Chức năng | Đường dẫn tương đối trong module | URL phía browser |
| --- | --- | --- |
| Đăng nhập phương án B | `/auth/login` | `/api/auth/login` |
| Chi nhánh | `/branches` | `/api/branches` |
| Khoa | `/departments` | `/api/departments` |
| Phòng | `/rooms` | `/api/rooms` |

Auth dùng `/auth/login`. Client gửi `POST` với `{ phone, password }`, nhận `token` và `user_info` trong `data`. Kiểm tra `src/features/auth/api.js` của checkout đang chạy khi đối chiếu lỗi 404 để xác định URL thực tế.

HTTP client trong `src/shared/api/http.js` đọc envelope `{ code, message, data }`, kiểm tra mã thành công `'1000'` và trả `data`. Lỗi có `status`, `code`, `details`. Khi tích hợp backend khác, đối chiếu mã phản hồi và hình dạng request/response với hợp đồng API của môi trường đó.

Các adapter Khoa và Phòng gửi quan hệ bằng `branch_id` và `department_id`. Tìm kiếm hiện lọc trên danh sách đã tải, phân trang danh sách được xử lý tại frontend. Xóa Khoa giữ lại các Phòng liên quan ở trạng thái chưa gán khoa. Form sửa Phòng gửi khoa mới khi chọn thay đổi, giữ trường quan hệ khi người dùng giữ nguyên theo hợp đồng API hiện có.

Phiên đăng nhập được lưu trong localStorage và khôi phục khi token còn hạn. Đăng xuất hoặc API được xử lý là hết phiên sẽ xóa phiên đã lưu. Phiên đăng nhập nhận các vai trò admin/bác sĩ/bệnh nhân để dùng chung khung ứng dụng, đồng thời kiểm tra quyền cho menu và route. Backend cần kiểm soát quyền API và phạm vi dữ liệu theo tài khoản.

## Cấu trúc mã nguồn

```text
src/
├── main.jsx                   # Mount React, import style nền
├── App.jsx                    # Đăng nhập, khôi phục phiên, đăng xuất
├── App.css / index.css        # Style chung và token nền
├── app/                       # Điều hướng, RouteLink và AppShell
│   ├── AppRouter.jsx          # Chọn module, tải lazy và chặn route theo quyền
│   ├── routes.js              # Ghép các parser URL của module
│   ├── navigation.js          # navigate() và theo dõi pathname
│   └── RouteLink.jsx          # Link nội bộ
├── features/
│   ├── auth/                  # Form đăng nhập, API và session
│   └── facilities/
│       ├── FacilityWorkspace.jsx # Nhận route từ AppRouter, tải catalog cơ sở vật chất
│       ├── FacilityPage.jsx   # Ghép danh sách/chi tiết và thao tác
│       ├── api/               # Adapter Chi nhánh, Khoa, Phòng
│       ├── components/        # Danh sách, chi tiết, form, dialog
│       ├── hooks/             # Request và hủy request khi rời trang
│       └── model/             # Cấu hình route, validation và ánh xạ dữ liệu
├── shared/
│   ├── api/http.js            # HTTP client và ApiError
│   └── ui/                    # Icon.jsx và Modal.jsx dùng chung
└── assets/                    # Icon và ảnh ứng dụng
```

Khung ứng dụng còn gồm `app/ResourceSidebar.jsx`, `app/permissions.js`, `app/sidebar.css`, `features/dashboard/`, `fonts.css`, assets login và Be Vietnam Pro. Sidebar, card Tổng quan và chặn route cùng dùng policy trong `permissions.js`.

Component hiển thị nhận dữ liệu và callback qua props. Route nằm trên URL, phiên đăng nhập nằm trong `App`, request được xử lý trong hook, form giữ dữ liệu lần nhập hiện tại. Đặt lời gọi API trong `api/` của module và logic dữ liệu thuần trong `model/`. Dùng HTTP client, shell và thành phần chung khi phát triển module mới.

`AppRouter` là nơi nối tất cả module vào ứng dụng; `routes.js` dùng lại parser của từng module để nhận diện URL và quyền xem. `FacilityWorkspace` chỉ quản lý Chi nhánh/Khoa/Phòng, nhận `route` và `pathname` qua props. Khi thêm chức năng, nối module ở `AppRouter` và `routes.js`, cập nhật policy/menu nếu cần và chạy `node --test tests/routes.test.mjs` để kiểm tra URL cùng quyền truy cập. Mỗi module vẫn kiểm tra quyền thao tác và backend vẫn kiểm soát quyền dữ liệu.

## Kiểm tra và bàn giao

Trong thư mục `frontend/mayday`, chạy

```bash
npm run lint
npm run build
```

`npm run preview` phục vụ bản đã build để xem thử. Proxy `/api` được cấu hình trong `server.proxy` của Vite cho lệnh dev. Khi dùng preview hoặc deploy, chuẩn bị API base/reverse proxy phù hợp với môi trường.

Chạy `node --test tests/access.test.mjs` khi sửa quyền, session hoặc route. Test luồng thực tế với backend và ghi kết quả trong PR, gồm đăng nhập, reload, URL trực tiếp, validation, xóa bị chặn và hiển thị mobile khi có liên quan.

Tạo PR chức năng với **base `feat/frontend`**. Nhóm đang tích hợp UI trên nhánh này, việc đưa sang `main` chờ nhóm thống nhất đợt phát hành. Xem quy trình và tiêu chí bàn giao đầy đủ trong [SPEC.md](../../SPEC.md).

## Phạm vi kiểm chứng bản tích hợp

Đã đối chiếu login theo Figma Mayday, kiểm tra hiện/ẩn mật khẩu, viền khi nhập và trạng thái nút. Sidebar giữ chiều rộng cố định khi rê chuột và giữ vị trí khi cuộn; ô thông báo mở dưới thanh đầu trang, căn phải. Các màn chính đã mở qua URL trực tiếp và menu; đã thử Back, form tạo bệnh án và form thêm người dùng mà không ghi dữ liệu.

Lint, build và các test frontend đã qua. Đăng nhập và tìm nhanh cơ sở vật chất đã được thử với backend local, H2 và tài khoản mẫu. Chưa kiểm chứng toàn bộ CRUD và các luồng nghiệp vụ bằng tài khoản môi trường chung. Nội dung danh sách, địa chỉ, ID và mô tả lấy từ API, nên có thể khác dữ liệu minh họa Figma.
