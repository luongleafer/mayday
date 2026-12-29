# Theo dõi tổn thương da

## Hợp đồng API

Base `/api/v1`. Bệnh nhân dùng các API dưới đây cho dữ liệu của mình. Backend kiểm tra quyền trên từng yêu cầu.

| Nhóm | API |
| --- | --- |
| Đợt tổn thương | POST `/lesion-episodes`; GET `/lesion-episodes/my?medical_record_id=...`; GET/PATCH/DELETE `/lesion-episodes/:id` |
| Vị trí | POST `/lesion-locations`; GET `/lesion-locations/episode/:episodeId`; PATCH/DELETE `/lesion-locations/:id` |
| Ảnh tiến triển | POST `/lesion-photos`; GET `/lesion-photos/location/:locationId`; PATCH `/lesion-photos/:id/milestone`; DELETE `/lesion-photos/:id` |

Form tạo đợt dùng thêm `GET /lesion-episodes/eligible-records` để lấy hồ sơ mạn còn mở của bệnh nhân đang đăng nhập. Mỗi mục trả `medical_record_id`, `status` và `first_visit_at` nếu đã ghi nhận. Form chọn sẵn khi chỉ có một hồ sơ phù hợp.

Bác sĩ mở tab **Theo dõi tổn thương** trong chi tiết bệnh án ở chế độ chỉ đọc. `GET /lesion-episodes/records/:recordId` trả các đợt của hồ sơ, kể cả khi hồ sơ đã đóng. Backend dùng bác sĩ của phiên khám có số lần khám cao nhất làm bác sĩ phụ trách. Quyền này cũng được kiểm tra khi đọc chi tiết đợt, vị trí và ảnh. Bác sĩ thiếu quyền nhận HTTP 403 với `code=1009`. Các API tạo, sửa, xóa dành cho bệnh nhân.

Ghi thành công trả HTTP 200/201 với `code=1000`. Mã `1001` là lỗi database. GET danh sách đợt gồm cả lịch sử của hồ sơ đã hoàn thành hoặc hủy. Danh sách hồ sơ lọc trên giao diện được tạo từ các đợt đã tải. API trả `9994` khi không có đợt phù hợp và frontend hiển thị trạng thái rỗng.

DELETE đợt thuộc hồ sơ đã hoàn thành hoặc hủy trả HTTP 409 với `code=1010`. Nếu đợt còn vị trí hoặc ảnh, API trả HTTP 409 với `code=1004` và hướng dẫn xóa dữ liệu liên quan trước.

## Ràng buộc giao diện

- Ẩn menu/chặn URL tổn thương với vai trò không có `patient`, đúng `@PreAuthorize` của backend. Backend vẫn quyết định quyền sở hữu dữ liệu.
- Đợt mới thuộc bệnh án mề đay mạn tính của chính bệnh nhân; bệnh án đã hoàn thành/hủy không nhận cập nhật tương ứng.
- `context_tags` là chuỗi JSON tối đa 255 ký tự. Chọn “Khác” gửi `["Khac"]` và bắt buộc mô tả `context_other`; đổi về bối cảnh thường gửi chuỗi rỗng để xóa mô tả cũ khi sửa. Dữ liệu bối cảnh dạng text cũ vẫn hiển thị/điền vào form.
- DTO điểm là chuỗi số nguyên 0–10. Không tự biến giá trị chưa ghi nhận thành 0; bệnh nhân chọn “Ghi nhận điểm” trước khi nhập. Giá trị 0 được giữ. API PATCH hiện không cho chuỗi rỗng với các số đã ghi, nên frontend báo lỗi khi xóa trắng chúng.
- `hives_count` là chuỗi số nguyên không âm; `local_auas` có tối đa 3 chữ số phần nguyên và 2 số thập phân theo DTO. Timestamp mới có timezone; sửa trường khác giữ nguyên timestamp gốc nếu thời điểm không đổi.
- Ảnh cần `attachment_id` từ `tepdinhkem` thuộc cùng bệnh án; vị trí phải thuộc cùng đợt. Nhánh backend này chưa có API tải ảnh hoặc danh sách tệp của bệnh án, nên form chỉ nhận mã ảnh đã đính kèm, không dùng API kho ảnh cá nhân để thay thế. Backend trả `attachment.file_url` cho ảnh xem trước.

## Kiểm tra

`node --test tests/lesions.test.mjs tests/routes.test.mjs` kiểm tra đủ endpoint, body DTO, `9994`, lỗi nghiệp vụ trong 2xx, phân quyền, ID, bối cảnh Khác, điểm 0/giá trị chưa ghi và timezone. Chạy thêm lint/build và toàn bộ test frontend trước khi push.

Test frontend dùng mock response để kiểm tra hợp đồng API.
