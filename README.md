# Mayday

DrMayDay là dự án quản lý bệnh nhân, hồ sơ bệnh án và cơ sở vật chất y tế. Repository gồm frontend React/Vite và backend Spring Boot.

## Bắt đầu đọc dự án

- [SPEC.md](./SPEC.md) mô tả cây thư mục toàn dự án, trạng thái từng module, cách nhận việc và tiêu chí hoàn thành PR frontend.
- [README frontend](./frontend/mayday/README.md) hướng dẫn chạy UI, cấu hình môi trường và đối chiếu API.
- [Kiến trúc backend cơ sở vật chất](./backend/mayday/ARCHITECTURE.md) mô tả trách nhiệm các tầng và hợp đồng API topology.
- [Quy ước đặt tên backend](./backend/mayday/docs/NAMING_CONVENTION.md) và [từ điển nghiệp vụ](./backend/mayday/docs/DICTIONARY.md) hỗ trợ đối chiếu dữ liệu.

## Cấu trúc chính

```text
mayday/
├── frontend/mayday/      # React/Vite, giao diện và kết nối API
├── backend/mayday/       # Spring Boot, nghiệp vụ và truy cập dữ liệu
├── SPEC.md              # Cấu trúc chi tiết và việc frontend cần hoàn thiện
└── README.md             # Điểm bắt đầu cho thành viên mới
```

## Trạng thái frontend

Nhánh `feat/frontend` được tạo từ `feat/facility-ui` tại commit `633b73f`, đã gồm màn danh sách, chi tiết, thêm, sửa, xóa Chi nhánh/Khoa/Phòng và bản sửa điều hướng sau khi xóa qua URL bí danh.

Bản tích hợp ngày 07/12/2026 bổ sung login phương án B desktop, font Be Vietnam Pro, dashboard, sidebar tài nguyên và phân quyền giao diện cho admin/bác sĩ/bệnh nhân. Login dùng `/auth/login` tương đối với API base. Bản mobile riêng của login đã được bỏ theo yêu cầu. Xem trạng thái `[GIT]`, `[LOCAL]`, `[TODO]` trong `SPEC.md` khi nhận việc.

Các module bệnh nhân, bệnh án, lịch sử khám, UAS7, đơn thuốc, xét nghiệm và quản lý người dùng cần tiếp tục triển khai/tích hợp UI theo bảng công việc trong spec.

## Chạy frontend

Cài Node.js đáp ứng yêu cầu phiên bản Vite trong `frontend/mayday/package-lock.json`, sau đó chạy từ thư mục gốc repository

```bash
cd frontend/mayday
npm ci
npm run dev
```

Mở URL Vite in trong terminal, mặc định là `http://localhost:5173` khi cổng trống. Cấu hình mẫu chuyển `/api` tới `https://mayday.leafer.dev`. Xem README frontend để đổi môi trường và kiểm tra đường dẫn đăng nhập tương ứng với phiên bản code đang dùng.

## Chạy backend local

Backend yêu cầu JDK 25 theo `build.gradle`. Chuẩn bị kết nối database và cấu hình xác thực theo môi trường nhóm cung cấp. `application.properties` đang đặt `spring.jpa.hibernate.ddl-auto=validate`, vì vậy database cần có schema tương thích trước khi khởi động ứng dụng. Cấu hình database được đọc từ biến môi trường hoặc `src/main/resources/database.properties` riêng của máy.

Trong PowerShell, từ thư mục gốc repository

```powershell
cd backend/mayday
.\gradlew.bat bootRun
```

Trên Linux/macOS hoặc Git Bash, dùng `./gradlew bootRun` trong thư mục backend. Checkout backend hiện tại chưa có controller đăng nhập local. Để thử đăng nhập thành công cần môi trường backend đã triển khai auth và tài khoản được cơ sở y tế cấp.

## Quy trình làm việc frontend

```text
feat/ui-<chuc-nang> → PR vào feat/frontend
feat/frontend      → Nhóm kiểm tra tích hợp, chốt đợt phát hành → PR vào main
```

Hiện nhóm đang dùng `feat/frontend` để tích hợp UI, việc merge vào `main` chờ thống nhất đợt phát hành. Khi tạo PR chức năng, chọn **base `feat/frontend`** và **compare nhánh chức năng của mình**. Nhóm trưởng review và merge vào nhánh tích hợp.

`feat/frontend` đã kế thừa code `feat/facility-ui` tại mốc khởi tạo. Khi nhánh facility có commit mới, tiếp tục đưa thay đổi mới vào `feat/frontend` qua PR. Thành viên xem `SPEC.md` để biết phần cần làm tiếp và tiêu chí hoàn thành PR.

## Kiểm tra thay đổi

Trong `frontend/mayday`, chạy `npm run lint` và `npm run build`. Trong `backend/mayday`, chạy `.\gradlew.bat test` trên PowerShell hoặc `./gradlew test` trên Git Bash/Linux/macOS. Ghi môi trường backend và các luồng đã test trong PR để người review đối chiếu.
