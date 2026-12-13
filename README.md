# DrMayDay

DrMayDay gồm frontend React 19/Vite và backend Spring Boot. Nhánh tích hợp giao diện là `feat/frontend`; thông tin dưới đây được đối chiếu với mã nguồn ngày 13/12/2026.

## Chức năng frontend hiện có

| Khu vực | Giao diện |
| --- | --- |
| Tài khoản | Đăng nhập, đăng ký, khôi phục phiên và đăng xuất |
| Tổng quan | Lối tắt theo quyền và các số lượng lấy từ API hiện có |
| Bệnh nhân và bệnh án | Tra cứu bệnh nhân, tạo bệnh án, danh sách, chi tiết, phiếu trả lời và lịch sử khám |
| Cơ sở vật chất | Danh sách, chi tiết, thêm, sửa, xóa Chi nhánh/Khoa/Phòng |
| Theo dõi UAS7 | Bệnh nhân ghi điểm hằng ngày; bác sĩ/admin tra cứu lịch sử và biểu đồ |
| Đơn thuốc và xét nghiệm | Kê đơn, tạo yêu cầu và xem kết quả theo bệnh án |

Menu còn hiển thị Quản lý người dùng và Vai trò & quyền hạn theo quyền tài khoản; các trang này hiện là trạng thái chưa triển khai. Giao diện dùng chung khung điều hướng cho các vai trò. Frontend chỉ dùng bố cục desktop, rộng tối thiểu 1200 px.

## Chạy frontend

Cài Node.js phù hợp với phiên bản Vite trong `frontend/mayday/package-lock.json`, rồi chạy:

```bash
cd frontend/mayday
npm ci
npm run dev
```

Mở URL Vite in trong terminal. Trong chế độ dev, `/api` được chuyển tiếp tới backend cấu hình bởi `VITE_API_PROXY_TARGET`; giá trị mặc định là `https://mayday.leafer.dev`. Cách đổi môi trường, các route và cấu trúc mã có trong [README frontend](frontend/mayday/README.md).

## Chạy backend local

Backend dùng JDK 25 và Gradle Wrapper. Cấu hình database qua biến môi trường hoặc `backend/mayday/src/main/resources/database.properties` riêng của máy; JPA đang dùng `ddl-auto=validate`, nên database phải có schema tương thích.

```bash
cd backend/mayday
./gradlew bootRun
```

Trong PowerShell dùng `./gradlew.bat bootRun`. Backend trong checkout này không bao phủ toàn bộ API mà frontend sử dụng, nên cần chọn backend phù hợp khi kiểm thử luồng đăng nhập, RX và các chức năng liên quan.

## Tài liệu và cách làm việc

- [README frontend](frontend/mayday/README.md): chạy UI, cấu hình API và các module hiện có.
- [Kiến trúc backend](backend/mayday/ARCHITECTURE.md), [quy ước đặt tên](backend/mayday/docs/NAMING_CONVENTION.md) và [từ điển nghiệp vụ](backend/mayday/docs/DICTIONARY.md): tài liệu backend.
- Nhánh chức năng frontend tạo PR vào `feat/frontend`. Nhánh này được nhóm rà soát trước khi đưa vào `main`.

Kiểm tra frontend bằng `npm run lint` và `npm run build` trong `frontend/mayday`. Kiểm tra backend bằng `./gradlew test` trong `backend/mayday` khi có thay đổi backend.
