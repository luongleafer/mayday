# Tích hợp luồng tạo bệnh án theo handoff

Đã cập nhật từ main `49d906a` vào nhánh FE. Nguồn contract: MEDREC_FE_HANDOFF.md do nhóm cung cấp.

- GET classify-questions giữ envelope để lấy classification_template_id.
- Form phân loại hỗ trợ text, number, date, yesno, radio, checkbox; giữ thứ tự API; hiển thị bắt buộc, đơn vị và giới hạn số. Câu con phụ thuộc câu cha và show_if_answer; câu ẩn không gửi lên BE.
- POST classify gửi classification_template_id và answers đúng kiểu JSON. Nhân viên gửi thêm patient_id; bệnh nhân tự khai không gửi ID bệnh nhân.
- Xác nhận hiển thị gợi ý, tên mẫu và structure.sections. POST tạo chỉ gửi classification_form_id và patient_id khi tạo hộ. Điều hướng bằng medical_record_id.
- Lỗi không xóa dữ liệu đang nhập. Mẫu thay đổi ở bước phân loại có hành động tải mẫu mới; chưa có mẫu phát hành có trạng thái riêng. Mã 1001 không được coi là tạo thành công.
- Hồ sơ cá nhân chỉ gửi trường thay đổi; chưa có ngày sinh dùng date_of_birth; đã có năm sinh dùng year_of_birth; không có trường nhập work_place.

Kiểm tra: 13 test contract/model/route đạt; lint các file FE thay đổi đạt; build FE đạt.

## Kết quả kiểm tra tích hợp thật

Đã sửa import còn thiếu, bỏ dòng lưu HoSoBenhAn cũ tham chiếu biến không tồn tại sau merge và giữ hằng mã câu hỏi cho TestAdapterController biên dịch. BE bootJar build thành công.

BE mới chạy tại 127.0.0.1:9095; FE 5173 proxy sang 9095 qua .env.local (không commit). Database thử riêng mayday_medrec_e2e được tạo từ base_migration.sql và toàn bộ migration theo thứ tự; không đổi database chung. Dữ liệu seed và mẫu PHAN_LOAI phát hành chỉ dành cho kiểm thử.

| Kiểm tra | Kết quả |
| --- | --- |
| FE bệnh nhân: 4 tuần, không có đợt trước | CAP, tạo MR001, mở chi tiết và hiển thị Chờ tiếp nhận |
| FE bệnh nhân: 8 tuần, có đợt trước và mô tả | MAN, tạo MR002, mở chi tiết và hiển thị Chờ tiếp nhận |
| Câu hỏi phụ | Hiện khi Có, ẩn khi Không; nội dung cũ của câu ẩn không lưu vào DB |
| Bắt buộc trên FE | Chặn khi chưa trả lời; bỏ qua câu không bắt buộc và câu ẩn. Đã sửa validation cũ còn sót |
| Gửi lại phiếu 1 qua API proxy FE | Trả lại hồ sơ 1, không tạo trùng |
| Gửi số tuần dạng chuỗi | BE từ chối với 1003 |
| Bác sĩ tạo hộ qua API proxy FE | Tạo phiếu 3, hồ sơ MR003 với patient_id=4 và trạng thái pending |
| Dữ liệu DB | Phiếu DA_NOP, CAP/MAN đúng; giữ số 0, boolean false đúng kiểu; chưa có phiên khám |
| Build/test sau sửa | BE bootJar và FE build đạt; 13 test FE liên quan đạt; lint FE sửa đạt |

Giới hạn: màn chi tiết mở thành công nhưng API chi tiết/answers hiện chưa trả lại câu trả lời phân loại mới và metadata mẫu, nên UI còn hiện Mẫu phiếu chưa xác định và chưa có câu trả lời. Câu trả lời phân loại đã được xác nhận lưu đúng ở cautraloi/phieutraloi. Chưa kiểm thử mọi thao tác khám sau khi tạo; chưa thử UI nhân viên tạo hộ (đã thử API). GCS không thuộc kiểm tra này.
## Cập nhật UX bệnh án

- Tìm bệnh nhân bằng tên/số điện thoại, chọn kết quả rồi lọc bệnh án qua patient_id trên BE; giữ lọc trạng thái và đặt lại trang 1.
- Mở nhanh hồ sơ bằng mã MR001 hoặc ID; xác nhận API và quyền truy cập trước khi điều hướng.
- Bổ sung cột người tạo; dữ liệu người tạo/ngày tạo thiếu hiển thị Chưa ghi nhận, không suy đoán từ người đang đăng nhập.
- Không còn cho người dùng nhập mã câu hỏi thủ công. Giữ câu hỏi theo metadata mẫu khi có; thiếu câu hỏi có trạng thái giải thích rõ. Có cảnh báo khi rời trang với thay đổi chưa lưu.
- Lỗi tải answers trên trang chi tiết có thông báo và nút tải lại, không coi lỗi API là phiếu trống; ẩn nút sửa trong tình huống này.
- Kiểm tra trực tiếp checkout giao hàng ở cổng 5174: tìm bằng số điện thoại -> chọn bệnh nhân -> lọc danh sách; mở MR001 bằng mã đều đạt. Build, lint các file sửa và 20 test liên quan đạt.

Còn phụ thuộc BE: GET/PUT answers đang dựa vào phiên khám/AnswerListMapper cũ; chưa có contract thay thế đầy đủ cho chỉnh sửa mẫu động. API chi tiết/list chưa trả đủ người tạo/ngày tạo cho các hồ sơ test mới. Các thay đổi UI không đồng nghĩa đã hoàn thành hai phần BE này.
