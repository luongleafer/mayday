# DrMayDay frontend

Ứng dụng React 19, Vite và JavaScript/JSX. README này phản ánh nhánh `feat/frontend` ngày 13/12/2026.

## Chạy và cấu hình

```bash
cd frontend/mayday
npm ci
npm run dev
```

Vite in URL local sau khi chạy. Sao chép `.env.example` thành `.env.local` nếu cần đổi backend:

```dotenv
VITE_API_BASE_URL=/api
VITE_API_PROXY_TARGET=https://mayday.leafer.dev
```

`VITE_API_BASE_URL` là tiền tố HTTP client dùng trong browser. `VITE_API_PROXY_TARGET` là backend mà Vite chuyển `/api` tới khi chạy dev. Khởi động lại Vite sau khi đổi `.env.local`. Không đặt bí mật trong biến `VITE_*` vì chúng được đưa vào frontend.

Frontend chỉ có bố cục desktop với chiều rộng tối thiểu 1200 px. Cửa sổ hẹp hơn giữ bố cục desktop và cuộn ngang.

## Các khu vực đang có giao diện

| Khu vực | Route chính | Hiện trạng |
| --- | --- | --- |
| Tổng quan | `/dashboard` | Lối tắt theo quyền; số bệnh nhân, chi nhánh, khoa và phòng từ API. Số bác sĩ và bệnh án hiển thị `—` khi chưa có API tổng số. |
| Bệnh nhân | `/patients` | Tìm kiếm, lọc, phân trang, tạo bệnh nhân và đi tới tạo bệnh án/lịch sử. |
| Bệnh án | `/medical-records`, `/medical-history`, `/my-medical-record`, `/my-history` | Danh sách, tạo, chi tiết, câu trả lời, hoàn tất và lịch sử theo các route của module. |
| Cơ sở vật chất | `/branches`, `/departments`, `/rooms` | Danh sách, chi tiết, thêm, sửa, xóa và xử lý lỗi nghiệp vụ. |
| UAS7 | `/uas7` | Kiểm tra điều kiện và chấm điểm hằng ngày cho bệnh nhân; bác sĩ/admin tra cứu nhật ký theo mã bệnh nhân. |
| Đơn thuốc & xét nghiệm | `/prescriptions`, `/lab-requests`, `/lab-results` | Chọn bệnh án, kê đơn, tạo yêu cầu và xem kết quả. |
| Người dùng & quyền | `/users`, `/roles-permissions` | Có menu và kiểm tra quyền route; nội dung trang chưa triển khai. |

Giao diện chỉ hiển thị route theo quyền ở `src/app/permissions.js`; backend vẫn phải kiểm soát quyền và phạm vi dữ liệu của từng tài khoản. Một số luồng phụ thuộc API đang triển khai trên môi trường backend được chọn.

## Đăng nhập và API

Login dùng `POST /auth/login`, đăng ký dùng `POST /auth/signup` tương đối với `VITE_API_BASE_URL`. Frontend lưu phiên trong `localStorage` và khôi phục token còn hạn. Các yêu cầu API dùng `src/shared/api/http.js`, đọc envelope `{ code, message, data }`; từng module khai báo mã thành công và hiển thị lỗi của mình.

Với cấu hình mẫu, browser gọi `/api/auth/login`; Vite chuyển `/api` tới backend. Nếu dùng backend local, đổi `VITE_API_PROXY_TARGET` cho đúng cổng. Checkout backend của repo không có đủ mọi endpoint frontend đang gọi, đặc biệt cần đối chiếu auth và RX với môi trường thử nghiệm trước khi kết luận lỗi UI.

## Cấu trúc chính

```text
src/
├── app/                  # AppShell, sidebar, route và quyền hiển thị
├── features/
│   ├── auth/
│   ├── dashboard/
│   ├── patients/
│   ├── medical-records/
│   ├── facilities/
│   ├── uas7/
│   └── rx-lab/
├── shared/               # HTTP client, Modal và thành phần dùng chung
└── assets/               # Icon, ảnh và font
```

UAS7 dùng `GET /v1/uas7-scores/eligibility`, `POST /v1/uas7-scores` và `GET /v1/uas7-scores/patient/:id`. Điểm ngày là ISS7 + HSS7 (0–6); biểu đồ dùng các nhật ký đã nhận, không tự điền điểm cho ngày thiếu.

## Kiểm tra thay đổi

Trong thư mục `frontend/mayday`:

```bash
npm run lint
npm run build
```

Các bài kiểm tra hiện có nằm trong `tests/` cho quyền truy cập, bệnh nhân/bệnh án, UAS7 và RX. Chạy bài kiểm tra phù hợp khi sửa luồng đó; kiểm tra với backend và vai trò thực tế trước khi bàn giao chức năng. `npm run preview` phục vụ bản build, nhưng cấu hình proxy trong `vite.config.js` chỉ áp dụng cho `npm run dev`; bản preview/deploy cần reverse proxy hoặc API base phù hợp.

Nhánh chức năng frontend tạo PR với base `feat/frontend`. Thiết kế liên quan nằm trong file Figma Mayday của nhóm.
