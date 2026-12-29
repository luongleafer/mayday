# FE contract và kết quả kiểm tra

Phạm vi: chỉ frontend. Đối chiếu main a2db421 (PR71) và PR72 head 676d832.

## Endpoint sử dụng

- main: POST /api/medical-records/{recordId}/session, body template_id dạng số và date YYYY-MM-DD. Không dùng alias /v1/.../sessions hay session-templates do FE tự đặt.
- PR72: GET /api/v1/medical_records/patients/{patientId}/visits?page=1&limit=20 và GET /api/v1/medical_records/visits/{sessionId}.
- PR72: GET/PUT /api/v1/medical_records/{recordId}/answers. PUT gửi template_id khi response có và answers [{question_id, answer_value}]. Hiện vẫn theo mã bệnh án, không tự đổi sang mã phiên khám.

## FE đã triển khai

- Phiếu tự khai theo metadata API: text, number, date, yesno, radio, checkbox; giữ nguyên số 0, boolean false, mã lựa chọn và mảng.
- Chỉ gửi câu đã thay đổi, giữ ID gốc; không ép mọi giá trị thành chuỗi. Numeric 0 và chuỗi nhập 0 được coi tương đương khi tính thay đổi.
- Tuân theo editable của BE và quyền/trạng thái FE. Khi khóa phiếu, hiển thị chỉ đọc và nhãn thay cho mã lựa chọn.
- Bác sĩ xem riêng pre_visit_form của bệnh nhân, chỉ đọc; nội dung khám được nhóm theo phần hiện có. Không cho nhập thêm mã câu hỏi thủ công.
- Báo lỗi tiếng Việt, giữ nội dung khi lưu thất bại, cảnh báo khi rời trang với thay đổi chưa lưu. Không thông báo lưu thành công khi API lỗi.
- Lịch sử và chi tiết phiên khám có trạng thái tải, lỗi, không có dữ liệu, phân trang và liên kết về hồ sơ; không dùng recordId thay sessionId.
- Form tạo phiên gọi đúng endpoint main, hiển thị kết quả tại hồ sơ; không chuyển ngay sang endpoint GET phiên nếu BE chưa cung cấp.

## Kiểm tra thực tế

BE PR72 được build và chạy nguyên trạng ở checkout riêng, git status sạch. DB mayday_pr72_fe mới được tạo từ schema/migration của chính PR72; không dùng hai migration từng do FE thêm. FE 5174 proxy tới PR72 local 9098. Dữ liệu và tài khoản đều là fixture giả, không đưa cấu hình/khóa vào commit.

Đã kiểm tra trên UI:
- Bệnh nhân điền đủ 6 loại trường, lưu 1000; reload giữ đúng dữ liệu, gồm 0, Không và nhiều lựa chọn.
- Nhập số ngoài giới hạn: BE từ chối, FE giữ giá trị đang nhập và hiển thị câu lỗi theo tên câu hỏi.
- Sau tiếp nhận trên fixture có sẵn phiên khám, bệnh nhân chỉ đọc, không còn nút lưu.
- Bác sĩ xem được phiếu tự khai riêng và phần khám; PUT lỗi BE được báo rõ, bản đang nhập không mất.

Không kết luận toàn bộ nghiệp vụ đã đạt: bác sĩ cập nhật trên PR72 nguyên trạng đang trả code 9999; log NullPointerException tại MedicalRecordManagementService.java:160 vì BenhAnMayDayCap.getTinhTrangNhiemTrung() trả null. FE không sửa BE để che lỗi.

## Hoàn tác BE

Đã khôi phục những file BE do FE sửa/thêm về bản main và bỏ hai migration visit_doctor_role_alias / visit_templates cùng test BE tự thêm. Giữ nguyên các thay đổi BE sẵn có của nhóm trên nhánh. Dừng runtime BE tự ghép/sửa; các DB thử cũ được giữ riêng, không dùng để chứng minh PR72 chạy đúng. Không có sửa hay triển khai production.

## Còn chờ BE

1. Sửa lỗi 9999 khi bác sĩ lưu câu trả lời CAP (tinhTrangNhiemTrung null).
2. main và PR72 chưa hợp nhất đầy đủ; main có POST tạo phiên, PR72 có visits và pre-visit answers.
3. GET/PUT câu trả lời theo mã phiên khám và thao tác kết thúc phiên độc lập với chốt bệnh án chưa có contract chính thức.
4. main đang thiếu import; schema CAP/MAN và template_id của POST tạo phiên cần BE xác nhận. Chưa xác nhận tạo phiên end-to-end trên main nguyên trạng.
5. Response legacy của bác sĩ thiếu metadata type/options cho nhiều trường null; response tự khai chưa có điều kiện câu hỏi/min-max; danh sách template chưa có loại mẫu để FE lọc chắc chắn. FE không tự đoán dữ liệu thiếu.
## Cập nhật main 09d3a9a

Đã merge main mới, bao gồm PR74 fix login và các API câu trả lời theo phiên. Khi giải quyết conflict, dùng DTO/repository BE nguyên trạng main và giữ UI typed-answer của FE.

Bác sĩ lấy session_id từ response bệnh án, đọc/lưu qua GET/PUT /api/v1/sessions/{sessionId}/answers; bệnh nhân vẫn dùng /medical_records/{recordId}/answers. Payload giữ template_id và kiểu JSON; pre_visit_form được giữ riêng, chỉ đọc trong màn bác sĩ. Không dùng recordId thay sessionId.

FE và BE build đạt; 29 test FE liên quan đạt; lint phần FE sửa đạt. Những ghi chú main thiếu API theo phiên/lỗi 9999 ở các phần trước là kết quả của phiên bản PR72 cũ, không phải kết luận đã kiểm chứng trên main mới này.
