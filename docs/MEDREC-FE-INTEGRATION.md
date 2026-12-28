# Ghi chú FE luồng tạo bệnh án

Đã dựng luồng classify-questions -> classify -> create theo MEDREC_FE_HANDOFF: giữ classification_template_id từ envelope, gửi option_value đúng kiểu và tạo hồ sơ bằng classification_form_id. Form có câu hỏi phụ, đánh dấu bắt buộc, giới hạn số và xử lý mẫu đổi/phiên hết hạn. Dùng medical_record_id trả về để mở chi tiết.

Công việc hiện chỉ thuộc FE. Các sửa BE/import và migration do FE từng thêm đã được hoàn tác; backend gốc của nhóm được giữ nguyên. Hướng dẫn và giới hạn tích hợp hiện tại nằm tại VISITS-FE-INTEGRATION.md.

Đã tạo bệnh án giả qua API PR72 nguyên trạng, mở phiếu tự khai và lưu đủ 6 loại câu trả lời trên UI. Phần bác sĩ lưu câu trả lời còn lỗi BE 9999 đã ghi log, không coi là đạt end-to-end toàn bộ.
