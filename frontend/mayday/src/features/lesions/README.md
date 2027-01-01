# Theo dõi tổn thương da

Đối chiếu backend `origin/feature/lesion` tại commit `43d5eac`, ngày 26/12/2026. Chỉ cập nhật frontend trên `feat/frontend`; không merge hoặc sửa backend của nhánh lesion.

## Hợp đồng API

Base `/api/v1`. Các thao tác đọc yêu cầu vai trò `patient` hoặc `doctor`; ghi (tạo/sửa/xóa đợt/vị trí, tạo ảnh, sửa mốc, void ảnh) chỉ dành cho `patient` chủ dữ liệu (`@PreAuthorize hasRole('patient')` + kiểm tra quyền sở hữu). Bác sĩ được phân công (`existsByMaHoSoAndMaBacSi`) chỉ đọc ở mọi trạng thái; bệnh nhân đọc dữ liệu của mình ở mọi trạng thái. Bệnh án `completed`/`cancelled` không nhận cập nhật mới. Admin/receptionist không có quyền truy cập ảnh lâm sàng. Thêm `POST /lesion-photos/:id/void` với `{reason}` bắt buộc: void đánh dấu tệp đính kèm `VOIDED` (giữ dòng + object GCS), ảnh voided bị ẩn; không sửa file ảnh hiện có — tải ảnh mới rồi void ảnh cũ:

| Nhóm | API |
| --- | --- |
| Đợt tổn thương | POST `/lesion-episodes`; GET `/lesion-episodes/my?medical_record_id=...`; GET/PATCH/DELETE `/lesion-episodes/:id` |
| Vị trí | POST `/lesion-locations`; GET `/lesion-locations/episode/:episodeId`; PATCH/DELETE `/lesion-locations/:id` |
| Ảnh tiến triển | POST `/lesion-photos`; GET `/lesion-photos/location/:locationId`; PATCH `/lesion-photos/:id/milestone`; DELETE `/lesion-photos/:id` |

Ghi thành công trả HTTP 200/201 với `code=1000`. Mã `1001` là lỗi database, không phải thành công tạo mới. GET danh sách đợt trả `9994` khi không có đợt phù hợp hoặc không có bệnh án mạn tính đang hoạt động; frontend hiển thị trạng thái rỗng. Các mã lỗi khác, kể cả `1010` trong HTTP 200, vẫn là lỗi nghiệp vụ.

## Ràng buộc giao diện

- Ẩn menu/chặn URL tổn thương với vai trò không có `patient`/`doctor`, đúng `@PreAuthorize` của backend. Backend vẫn quyết định phân công/phân quyền. Bệnh nhân ghi dữ liệu của mình; bác sĩ được phân công chỉ đọc.
- Đợt mới thuộc bệnh án mề đay mạn tính của chính bệnh nhân; bệnh án đã hoàn thành/hủy không nhận cập nhật tương ứng.
- `context_tags` là chuỗi JSON tối đa 255 ký tự. Chọn “Khác” gửi `["Khac"]` và bắt buộc mô tả `context_other`; đổi về bối cảnh thường gửi chuỗi rỗng để xóa mô tả cũ khi sửa. Dữ liệu bối cảnh dạng text cũ vẫn hiển thị/điền vào form.
- DTO điểm là chuỗi số nguyên 0–10. Không tự biến giá trị chưa ghi nhận thành 0; bệnh nhân chọn “Ghi nhận điểm” trước khi nhập. Giá trị 0 được giữ. API PATCH hiện không cho chuỗi rỗng với các số đã ghi, nên frontend báo lỗi khi xóa trắng chúng.
- `hives_count` là chuỗi số nguyên không âm; `local_auas` có tối đa 3 chữ số phần nguyên và 2 số thập phân theo DTO. Timestamp mới có timezone; sửa trường khác giữ nguyên timestamp gốc nếu thời điểm không đổi.
- Ảnh cần `attachment_id` từ `tepdinhkem` thuộc cùng bệnh án; vị trí phải thuộc cùng đợt. Nhánh backend này chưa có API tải ảnh hoặc danh sách tệp của bệnh án, nên form chỉ nhận mã ảnh đã đính kèm, không dùng API kho ảnh cá nhân để thay thế. Backend trả `attachment.file_url` cho ảnh xem trước.

## Kiểm tra

`node --test tests/lesions.test.mjs tests/routes.test.mjs` kiểm tra đủ endpoint, body DTO, `9994`, lỗi nghiệp vụ trong 2xx, phân quyền, ID, bối cảnh Khác, điểm 0/giá trị chưa ghi và timezone. Chạy thêm lint/build và toàn bộ test frontend trước khi push.

Backend lesion chưa được merge vào `feat/frontend`; cần triển khai backend phù hợp trước khi thử với dữ liệu thật. Những test frontend dùng mock response để kiểm tra hợp đồng, không xác nhận CRUD thực với PostgreSQL.
