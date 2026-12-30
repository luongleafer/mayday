# Mapping trạng thái mẫu phiếu

- POST/PUT templates: NHAP gửi chuỗi "1", NGUNG_DUNG gửi chuỗi "0".
- GET danh sách/bộ lọc vẫn dùng NHAP, DANG_DUNG, NGUNG_DUNG.
- Form tạo không có lựa chọn Đang dùng; form sửa chỉ giữ nguyên DANG_DUNG cho mẫu vốn đang dùng, không gửi lại trạng thái khi chưa đổi. Nội dung mẫu đã phát hành chỉ đọc.
- Build, lint các file sửa và 3 test template đạt. Adapter thực tế qua proxy local: POST "1" tạo nháp thành công; PUT metadata không gửi is_active; PUT "1" giữ trạng thái NHAP.

## Điểm cần BE xác nhận

POST gửi đúng is_active="0" vẫn trả HTTP 400/code 1004. Log PostgreSQL trên DB test đã chạy migration main báo: "Phải tạo nháp trước khi phát hành", tại fn_trg_chu_mau_benh_an(). Contract cho phép tạo NGUNG_DUNG nhưng trigger hiện yêu cầu mẫu mới phải NHAP. FE không đổi sang "1" thay người dùng và không sửa BE/DB để bỏ ràng buộc này.
