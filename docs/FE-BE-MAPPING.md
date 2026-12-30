# Mapping Frontend và Backend

## Backlog — quyết định team-lead (chưa triển khai)

- Ảnh lâm sàng là bệnh nhân-ghi/bác sĩ-chỉ-đọc (xem ARCHITECTURE/GCS_STORAGE). Receptionist trên FE chỉ còn dashboard + notifications; admin FE thu hẹp còn dashboard, cơ sở vật chất (branches/departments/rooms), users/roles/permissions/roles-permissions, notifications (không còn patients/medical-records/medical-history/uas7/templates). Backend classification API không đổi.
- Thông báo nhắc hẹn/theo lịch (scheduled reminders) bị HOÃN — chưa có scheduler. Các sự kiện trong Google Doc §4 chưa triển khai: follow-up approaching/overdue (§4.2/4.4), nhắc UAS/AAS hằng ngày (§4.5), ngày bắt đầu ngừng thuốc (§4.6), thuốc sắp hết (§4.6), bệnh án pending quá lâu (§4.1/4.4), phiếu khám tiền-visit chưa điền (§4.1), yêu cầu xét nghiệm quá hạn (§4.2).


## Cập nhật FE sau đối chiếu

- Đã bổ sung `/account/profile` cho bệnh nhân: tải và lưu hồ sơ qua GET/PUT `/api/v1/profile`. Menu tài khoản có liên kết mở trang. Đã xác nhận lưu trên giao diện và API local.
- Đã bổ sung `/account/password` cho tài khoản đăng nhập: gửi đúng `old_password`, `new_password`, `confirm_password`. Đã kiểm tra đổi mật khẩu, đăng nhập với mật khẩu mới và khôi phục mật khẩu trên tài khoản seed local.
- Đã nối thao tác đăng xuất với POST `/api/v1/auth/logout`. BE hiện trả `1004`, token chưa bị thu hồi. FE vẫn xóa phiên thiết bị và báo rõ việc máy chủ chưa xác nhận thu hồi; chưa coi tích hợp logout hoàn thành.
- Đã sửa ID JSON gắn ảnh thành số nguyên dương hợp lệ và giới hạn chọn ảnh thành 5 MB. Chưa xác nhận upload thật do local chưa có GCS.
- Danh mục `/api/v1/labs` và `/api/v1/medicines` đã có phía BE, chỉ dành cho bác sĩ (doctor).
- `work_place` chưa mở sửa riêng: BE hiện ghi trường này vào cùng thuộc tính nghề nghiệp (`setNgheNghiep`), cần BE tách dữ liệu trước.
- Build đạt, 12 test tài khoản/route/phân quyền/media đạt, lint các file sửa đạt. Lint toàn repo còn 8 lỗi ngoài các file sửa. Bảng bên dưới là snapshot trước đợt bổ sung này.

Backend local `aa36ff7`, Swagger trực tiếp tại http://127.0.0.1:9094/swagger-ui.html. API base FE `/api`, proxy tới `http://127.0.0.1:9094`. Dữ liệu giả trong PostgreSQL riêng `mayday_mapping_test`.

Bảng đối chiếu method và đường dẫn từ OpenAPI với lời gọi `apiRequest` trong source FE. Các alias /api và /api/v1 được gom cùng một dòng. “Đã có FE” xác nhận adapter có chỗ gọi, chưa đồng nghĩa toàn bộ UI và nghiệp vụ đã qua kiểm thử end-to-end. “Chưa thấy FE” cần rà soát thêm trước khi kết luận thiếu chức năng. Các API nội bộ test được loại khỏi bảng nghiệp vụ.

| API Backend | Frontend tương ứng | Trạng thái |
| --- | --- | --- |
| `GET /api/admin/users` | [admin/api/admin.js:18](../frontend/mayday/src/features/admin/api/admin.js) | Đã có FE · cần xác nhận tích hợp |
| `POST /api/admin/users` | [admin/api/admin.js:36](../frontend/mayday/src/features/admin/api/admin.js) | Đã có FE · cần xác nhận tích hợp |
| `POST /api/auth/login` | [features/auth/api.js:5](../frontend/mayday/src/features/auth/api.js) | Đã có FE · cần xác nhận tích hợp |
| `POST /api/auth/signup` | [features/auth/api.js:21](../frontend/mayday/src/features/auth/api.js) | Đã có FE · cần xác nhận tích hợp |
| `DELETE /api/branches/{id}` | [facilities/api/branches.js:27](../frontend/mayday/src/features/facilities/api/branches.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/branches/{id}` | [facilities/api/branches.js:10](../frontend/mayday/src/features/facilities/api/branches.js) | Đã có FE · cần xác nhận tích hợp |
| `PUT /api/branches/{id}` | [facilities/api/branches.js:20](../frontend/mayday/src/features/facilities/api/branches.js) | Đã có FE · cần xác nhận tích hợp |
| `DELETE /api/departments/{id}` | [facilities/api/departments.js:36](../frontend/mayday/src/features/facilities/api/departments.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/departments/{id}` | [facilities/api/departments.js:19](../frontend/mayday/src/features/facilities/api/departments.js) | Đã có FE · cần xác nhận tích hợp |
| `PUT /api/departments/{id}` | [facilities/api/departments.js:29](../frontend/mayday/src/features/facilities/api/departments.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/doctor/patients` | [features/dashboard/api.js:13](../frontend/mayday/src/features/dashboard/api.js)<br>[patients/api/patients.js:27](../frontend/mayday/src/features/patients/api/patients.js) | Đã có FE · cần xác nhận tích hợp |
| `POST /api/doctor/patients` | [patients/api/patients.js:38](../frontend/mayday/src/features/patients/api/patients.js) | Đã có FE · cần xác nhận tích hợp |
| `POST /api/lab-requests/` | [rx-lab/api/rxLab.js:32](../frontend/mayday/src/features/rx-lab/api/rxLab.js) | Đã có FE · cần xác nhận tích hợp |
| `POST /api/lesion-locations` | [features/lesions/api.js:20](../frontend/mayday/src/features/lesions/api.js) | Đã có FE · cần xác nhận tích hợp |
| `POST /api/lesion-photos` | [features/lesions/api.js:24](../frontend/mayday/src/features/lesions/api.js) | Đã có FE · cần xác nhận tích hợp |
| `DELETE /api/lesion-photos/{id}` | [features/lesions/api.js:26](../frontend/mayday/src/features/lesions/api.js) | Đã có FE · cần xác nhận tích hợp |
| `PATCH /api/lesion-photos/{id}/milestone` | [features/lesions/api.js:25](../frontend/mayday/src/features/lesions/api.js) | Đã có FE · cần xác nhận tích hợp |
| `DELETE /api/medical_records/{id}` | [medical-records/api/medicalRecords.js:105](../frontend/mayday/src/features/medical-records/api/medicalRecords.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/medical_records/{id}` | [medical-records/api/medicalRecords.js:54](../frontend/mayday/src/features/medical-records/api/medicalRecords.js) | Đã có FE · cần xác nhận tích hợp |
| `PUT /api/medical_records/{id}` | [medical-records/api/medicalRecords.js:86](../frontend/mayday/src/features/medical-records/api/medicalRecords.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/medical_records/{id}/answers` | [medical-records/api/medicalRecords.js:72](../frontend/mayday/src/features/medical-records/api/medicalRecords.js) | Đã có FE · cần xác nhận tích hợp |
| `PUT /api/medical_records/{id}/answers` | [medical-records/api/medicalRecords.js:77](../frontend/mayday/src/features/medical-records/api/medicalRecords.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/medical_records/{id}/summary` | [medical-records/api/medicalRecords.js:59](../frontend/mayday/src/features/medical-records/api/medicalRecords.js) | Đã có FE · cần xác nhận tích hợp |
| `POST /api/medical_records/classify` | [medical-records/api/medicalRecords.js:24](../frontend/mayday/src/features/medical-records/api/medicalRecords.js) | Đã có FE · cần xác nhận tích hợp |
| `DELETE /api/notifications/{id}` | [notifications/api/notifications.js:49](../frontend/mayday/src/features/notifications/api/notifications.js) | Đã có FE · cần xác nhận tích hợp |
| `PUT /api/notifications/{id}/read` | [notifications/api/notifications.js:40](../frontend/mayday/src/features/notifications/api/notifications.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/permissions` | [admin/api/admin.js:139](../frontend/mayday/src/features/admin/api/admin.js) | Đã có FE · cần xác nhận tích hợp |
| `POST /api/permissions` | [admin/api/admin.js:148](../frontend/mayday/src/features/admin/api/admin.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/profile` | — | Chưa thấy chỗ gọi FE |
| `PUT /api/profile` | — | Chưa thấy chỗ gọi FE |
| `GET /api/role_permissions/{roleId}` | [admin/api/admin.js:185](../frontend/mayday/src/features/admin/api/admin.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/roles` | [admin/api/admin.js:114](../frontend/mayday/src/features/admin/api/admin.js) | Đã có FE · cần xác nhận tích hợp |
| `POST /api/roles` | [admin/api/admin.js:123](../frontend/mayday/src/features/admin/api/admin.js) | Đã có FE · cần xác nhận tích hợp |
| `DELETE /api/rooms/{id}` | [facilities/api/rooms.js:36](../frontend/mayday/src/features/facilities/api/rooms.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/rooms/{id}` | [facilities/api/rooms.js:19](../frontend/mayday/src/features/facilities/api/rooms.js) | Đã có FE · cần xác nhận tích hợp |
| `PUT /api/rooms/{id}` | [facilities/api/rooms.js:29](../frontend/mayday/src/features/facilities/api/rooms.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/search/facilities` | [facilities/api/search.js:5](../frontend/mayday/src/features/facilities/api/search.js) | Đã có FE · cần xác nhận tích hợp |
| `DELETE /api/templates/{id}` | [templates/api/templates.js:88](../frontend/mayday/src/features/templates/api/templates.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/templates/{id}` | [medical-records/api/medicalRecords.js:113](../frontend/mayday/src/features/medical-records/api/medicalRecords.js)<br>[templates/api/templates.js:63](../frontend/mayday/src/features/templates/api/templates.js) | Đã có FE · cần xác nhận tích hợp |
| `PUT /api/templates/{id}` | [templates/api/templates.js:78](../frontend/mayday/src/features/templates/api/templates.js) | Đã có FE · cần xác nhận tích hợp |
| `POST /api/templates/{templateId}/sections` | [templates/api/templates.js:97](../frontend/mayday/src/features/templates/api/templates.js) | Đã có FE · cần xác nhận tích hợp |
| `DELETE /api/templates/sections/{sectionId}` | [templates/api/templates.js:128](../frontend/mayday/src/features/templates/api/templates.js) | Đã có FE · cần xác nhận tích hợp |
| `PUT /api/templates/sections/{sectionId}` | [templates/api/templates.js:118](../frontend/mayday/src/features/templates/api/templates.js) | Đã có FE · cần xác nhận tích hợp |
| `DELETE /api/v1/admin/users/{id}` | [admin/api/admin.js:89](../frontend/mayday/src/features/admin/api/admin.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/v1/admin/users/{id}` | [admin/api/admin.js:27](../frontend/mayday/src/features/admin/api/admin.js) | Đã có FE · cần xác nhận tích hợp |
| `PUT /api/v1/admin/users/{id}` | [admin/api/admin.js:79](../frontend/mayday/src/features/admin/api/admin.js) | Đã có FE · cần xác nhận tích hợp |
| `PUT /api/v1/admin/users/{id}/assign` | [admin/api/admin.js:98](../frontend/mayday/src/features/admin/api/admin.js) | Đã có FE · cần xác nhận tích hợp |
| `POST /api/v1/answer-images` | [features/media/api.js:13](../frontend/mayday/src/features/media/api.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/v1/answer-images/{answer_id}` | [features/media/api.js:12](../frontend/mayday/src/features/media/api.js) | Đã có FE · cần xác nhận tích hợp |
| `DELETE /api/v1/answer-images/{id}` | [features/media/api.js:14](../frontend/mayday/src/features/media/api.js) | Đã có FE · cần xác nhận tích hợp |
| `POST /api/v1/auth/change-password` | — | Chưa thấy chỗ gọi FE |
| `POST /api/v1/auth/create-staff` | [admin/api/admin.js:53](../frontend/mayday/src/features/admin/api/admin.js) | Đã có FE · cần xác nhận tích hợp |
| `POST /api/v1/auth/logout` | — | Chưa thấy chỗ gọi FE |
| `GET /api/v1/branches` | [facilities/api/branches.js:7](../frontend/mayday/src/features/facilities/api/branches.js) | Đã có FE · cần xác nhận tích hợp |
| `POST /api/v1/branches` | [facilities/api/branches.js:13](../frontend/mayday/src/features/facilities/api/branches.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/v1/departments` | [facilities/api/departments.js:16](../frontend/mayday/src/features/facilities/api/departments.js) | Đã có FE · cần xác nhận tích hợp |
| `POST /api/v1/departments` | [facilities/api/departments.js:22](../frontend/mayday/src/features/facilities/api/departments.js) | Đã có FE · cần xác nhận tích hợp |
| `DELETE /api/v1/image-attachments/{id}` | [features/media/api.js:11](../frontend/mayday/src/features/media/api.js) | Đã có FE · cần xác nhận tích hợp |
| `POST /api/v1/image-attachments/upload` | [features/media/api.js:10](../frontend/mayday/src/features/media/api.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/v1/image-attachments/user/{user_id}` | [features/media/api.js:9](../frontend/mayday/src/features/media/api.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/v1/lab-results/{recordId}/` | [rx-lab/api/rxLab.js:56](../frontend/mayday/src/features/rx-lab/api/rxLab.js) | Đã có FE · cần xác nhận tích hợp |
| `POST /api/v1/lesion-episodes` | [features/lesions/api.js:16](../frontend/mayday/src/features/lesions/api.js) | Đã có FE · cần xác nhận tích hợp |
| `DELETE /api/v1/lesion-episodes/{id}` | [features/lesions/api.js:18](../frontend/mayday/src/features/lesions/api.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/v1/lesion-episodes/{id}` | [features/lesions/api.js:15](../frontend/mayday/src/features/lesions/api.js) | Đã có FE · cần xác nhận tích hợp |
| `PATCH /api/v1/lesion-episodes/{id}` | [features/lesions/api.js:17](../frontend/mayday/src/features/lesions/api.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/v1/lesion-episodes/my` | [features/lesions/api.js:13](../frontend/mayday/src/features/lesions/api.js) | Đã có FE · cần xác nhận tích hợp |
| `DELETE /api/v1/lesion-locations/{id}` | [features/lesions/api.js:22](../frontend/mayday/src/features/lesions/api.js) | Đã có FE · cần xác nhận tích hợp |
| `PATCH /api/v1/lesion-locations/{id}` | [features/lesions/api.js:21](../frontend/mayday/src/features/lesions/api.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/v1/lesion-locations/episode/{episode_id}` | [features/lesions/api.js:19](../frontend/mayday/src/features/lesions/api.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/v1/lesion-photos/location/{location_id}` | [features/lesions/api.js:23](../frontend/mayday/src/features/lesions/api.js) | Đã có FE · cần xác nhận tích hợp |
| `POST /api/v1/medical_records` | [medical-records/api/medicalRecords.js:33](../frontend/mayday/src/features/medical-records/api/medicalRecords.js) | Đã có FE · cần xác nhận tích hợp |
| `POST /api/v1/medical_records/{id}/accept` | [medical-records/api/medicalRecords.js:64](../frontend/mayday/src/features/medical-records/api/medicalRecords.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/v1/medical_records/all` | [medical-records/api/medicalRecords.js:49](../frontend/mayday/src/features/medical-records/api/medicalRecords.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/v1/medical_records/classify-questions` | [medical-records/api/medicalRecords.js:19](../frontend/mayday/src/features/medical-records/api/medicalRecords.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/v1/medical_records/patients/{id}/history` | [medical-records/api/medicalRecords.js:100](../frontend/mayday/src/features/medical-records/api/medicalRecords.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/v1/notifications/` | [notifications/api/notifications.js:31](../frontend/mayday/src/features/notifications/api/notifications.js) | Đã có FE · cần xác nhận tích hợp |
| `POST /api/v1/notifications/` | [notifications/api/notifications.js:17](../frontend/mayday/src/features/notifications/api/notifications.js) | Đã có FE · cần xác nhận tích hợp |
| `DELETE /api/v1/permissions/{id}` | [admin/api/admin.js:174](../frontend/mayday/src/features/admin/api/admin.js) | Đã có FE · cần xác nhận tích hợp |
| `PUT /api/v1/permissions/{id}` | [admin/api/admin.js:161](../frontend/mayday/src/features/admin/api/admin.js) | Đã có FE · cần xác nhận tích hợp |
| `POST /api/v1/prescriptions/` | [rx-lab/api/rxLab.js:10](../frontend/mayday/src/features/rx-lab/api/rxLab.js) | Đã có FE · cần xác nhận tích hợp |
| `POST /api/v1/role_permissions` | [admin/api/admin.js:194](../frontend/mayday/src/features/admin/api/admin.js) | Đã có FE · cần xác nhận tích hợp |
| `DELETE /api/v1/role_permissions/{roleId}/{permissionId}` | [admin/api/admin.js:207](../frontend/mayday/src/features/admin/api/admin.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/v1/rooms` | [facilities/api/rooms.js:16](../frontend/mayday/src/features/facilities/api/rooms.js) | Đã có FE · cần xác nhận tích hợp |
| `POST /api/v1/rooms` | [facilities/api/rooms.js:22](../frontend/mayday/src/features/facilities/api/rooms.js) | Đã có FE · cần xác nhận tích hợp |
| `POST /api/v1/templates` | [templates/api/templates.js:47](../frontend/mayday/src/features/templates/api/templates.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/v1/templates/all` | [templates/api/templates.js:37](../frontend/mayday/src/features/templates/api/templates.js) | Đã có FE · cần xác nhận tích hợp |
| `DELETE /api/v1/templates/questions/{questionId}` | [templates/api/templates.js:204](../frontend/mayday/src/features/templates/api/templates.js) | Đã có FE · cần xác nhận tích hợp |
| `PUT /api/v1/templates/questions/{questionId}` | [templates/api/templates.js:194](../frontend/mayday/src/features/templates/api/templates.js) | Đã có FE · cần xác nhận tích hợp |
| `POST /api/v1/templates/sections/{sectionId}/questions` | [templates/api/templates.js:157](../frontend/mayday/src/features/templates/api/templates.js) | Đã có FE · cần xác nhận tích hợp |
| `POST /api/v1/uas7-scores` | [features/uas7/api.js:7](../frontend/mayday/src/features/uas7/api.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/v1/uas7-scores/cycles` | [features/uas7/api.js:8](../frontend/mayday/src/features/uas7/api.js) | Đã có FE · cần xác nhận tích hợp |
| `POST /api/v1/uas7-scores/cycles` | [features/uas7/api.js:10](../frontend/mayday/src/features/uas7/api.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/v1/uas7-scores/cycles/{cycle_id}` | [features/uas7/api.js:9](../frontend/mayday/src/features/uas7/api.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/v1/uas7-scores/eligibility` | [features/uas7/api.js:5](../frontend/mayday/src/features/uas7/api.js) | Đã có FE · cần xác nhận tích hợp |
| `GET /api/v1/uas7-scores/patient/{patient_id}` | [features/uas7/api.js:6](../frontend/mayday/src/features/uas7/api.js) | Đã có FE · cần xác nhận tích hợp |

## Lời gọi FE chưa khớp Swagger

Các dòng sau cần kiểm tra alias, đường dẫn động hoặc endpoint chưa triển khai.

| Lời gọi FE | Nguồn |
| --- | --- |
| `GET /api/labs` | frontend/mayday/src/features/rx-lab/api/rxLab.js:50 |

## Kết quả kiểm tra local

Đăng nhập JSON phone/password đã qua BE trực tiếp và FE proxy, code 1000. GET bệnh nhân (limit=1), chi nhánh, templates/all, notifications và image-attachments/user/1 đều trả code 1000 với tài khoản seed admin. Đây là kiểm tra API đọc dữ liệu giả, chưa xác nhận mọi luồng thao tác trên giao diện.

POST /api/auth/login được bổ sung vào bảng bằng source PhoneAndPasswordAuthenticationFilter và request thực tế vì Swagger chưa xuất endpoint này. Alias auth/admin/create-staff và auth/create-staff dùng cùng handler nên được gom cùng một dòng. Lời gọi động trong dashboard dùng helper countList đã có adapter cơ sở vật chất tương ứng.

## Giới hạn kiểm chứng

Các điểm cần ưu tiên khi map FE

- `App.jsx` hiện đăng xuất bằng cách xóa phiên local, chưa gọi `POST /api/auth/logout` để thu hồi token trên BE.
- `GET/PUT /api/profile` và `POST /api/auth/change-password` chưa tìm thấy adapter tương ứng. Dialog quên mật khẩu hiện thông báo liên hệ cơ sở y tế, chưa phải form đổi mật khẩu.
- FE gọi `GET /api/v1/labs` từ `rx-lab/api/rxLab.js`; API này đã có phía BE và chỉ dành cho bác sĩ.
- JSON của `POST /api/v1/answer-images` yêu cầu `answer_id`, `attachment_id` kiểu integer/int64. FE media hiện lấy chuỗi từ FormData và gửi thẳng JSON. Thử trên database test với ID không tồn tại nhận `1003` khi gửi chuỗi và `1004` khi gửi số. Cần chuyển ID JSON sang số hợp lệ trước khi gọi. Không áp dụng quy tắc này cho mọi API vì một số DTO khác dùng ID kiểu string.
- Biểu mẫu dùng `code_template`, `version` dạng string số nguyên và `is_active` enum `NHAP/DANG_DUNG/NGUNG_DUNG`. Trang danh sách biểu mẫu dùng page bắt đầu 0, trong khi FE hiển thị bắt đầu 1 và cần giữ phép chuyển đổi hiện có.
- Upload multipart dùng field `file`, giới hạn dịch vụ GCS hiện là 5 MiB. FE cũ vẫn hiển thị 10 MB, cần ghi nhận là chưa đồng bộ. Tên bucket local là placeholder, chưa kiểm tra GCS thật.

Chưa sửa các adapter hoặc biểu mẫu trong lần lập mapping này. Hai file rx-lab đang có thay đổi local của người dùng được giữ nguyên.

Tên bucket GCS là placeholder local, chưa có credentials hoặc bucket thật. Chưa thử upload/xóa GCS. Các request ghi/xóa nghiệp vụ chưa được chạy hàng loạt. Cần đọc file FE-BE-CONTRACTS.md để đối chiếu kiểu tham số và các trường bắt buộc.
