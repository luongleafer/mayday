# Tìm nhanh cơ sở vật chất

`GET /api/v1/search/facilities?q=da%20lieu&limit=8`

Alias tương thích: `/api/search/facilities`. Yêu cầu đăng nhập bằng JWT và vai trò `admin`, giống các API Chi nhánh/Khoa/Phòng hiện tại.

- `q` bắt buộc, tối đa 120 ký tự. Chuỗi trắng hoặc chỉ dấu câu trả danh sách rỗng.
- `limit` mặc định 8, hợp lệ từ 1 đến 20. Xếp hạng toàn bộ kết quả trước khi lấy giới hạn.
- Dùng envelope chung `{ code: "1000", message, data: [...] }`.
- Mỗi gợi ý có `type` (`branches`, `departments`, `rooms`), `id`, `name`, `context`, `path`.
- Tìm theo tên, địa chỉ/số điện thoại chi nhánh; khoa và phòng còn tìm được theo tên/địa chỉ đơn vị cha, mô tả. Phòng chưa gán khoa vẫn được tìm theo tên và mô tả.

## Cách khớp

Chuẩn hóa chữ thường, dấu tiếng Việt và `đ/d`. Ưu tiên số từ truy vấn khớp, sau đó khớp nguyên cụm, rồi chất lượng từng từ: chính xác > chứa chuỗi > sai một ký tự. Có thể khớp một phần các từ, giống tìm kiếm hiện có. Cho phép thêm, thiếu, thay một chữ hoặc đảo hai chữ liền nhau với từ chữ cái dài ít nhất 3 ký tự. Chuỗi số và mã lẫn chữ/số không áp dụng dung sai lỗi gõ. Điện thoại thuần số có thể bỏ khoảng trắng/dấu định dạng. Kết quả bằng điểm được xếp theo loại và ID để ổn định.

`FuzzySearch` chỉ phụ trách so khớp và điểm số. `PatientSearch` tiếp tục giữ lọc bệnh nhân, phân trang, sort tường minh và kiểm tra quyền riêng tại API bệnh nhân. Không có API tìm kiếm toàn hệ thống và không thay đổi policy vai trò.

## Frontend và triển khai

Ô “Tìm nhanh cơ sở vật chất” gọi API sau 250ms ngừng gõ. Khi đổi từ khóa/đóng hộp thoại, request cũ được hủy; kết quả cũ không được dùng cho từ khóa mới. Giới hạn 8 kết quả, giữ highlight và đường dẫn chi tiết hiện có. Tìm kiếm trong bảng và các ô chọn cha vẫn dùng lọc local như trước.

Cần chạy/deploy backend chứa endpoint mới, rồi đặt `VITE_API_PROXY_TARGET` trỏ đúng backend trong môi trường dev. Không tự động quay về lọc local khi API lỗi hoặc bị từ chối quyền.

Phiên bản này tái sử dụng ba service danh sách, thực hiện trong transaction chỉ đọc và xếp hạng trong bộ nhớ, không đổi schema hay thêm thư viện tìm kiếm. Phù hợp catalog cơ sở vật chất nhỏ; giới hạn trả về không giới hạn số ứng viên đọc từ DB. Với catalog lớn cần đo hiệu năng rồi thêm truy vấn ứng viên/index theo DB thực tế.

## Kiểm chứng

`FuzzySearchTest`, `PatientSearchTest` và `FacilitySearchApiTests` kiểm tra tiếng Việt, lỗi gõ, chuỗi số, xếp hạng trước limit, dữ liệu cha, phòng chưa gán khoa, tham số và quyền HTTP. API test dùng H2 riêng và khóa RSA tạm được tạo/xóa trong vòng đời test. `tests/facility-search.test.mjs` kiểm tra hợp đồng gọi API frontend.
