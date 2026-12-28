# Lịch sử và chi tiết phiên khám

## Cập nhật sau merge main a2db421

Nhánh feat/frontend đã nhận main a2db421 (PR #71). Hai GET visits hiện được ghép trực tiếp vào BE của nhánh FE, không còn cần runtime ghép 4 file riêng. Các sửa import build đã có trước đó được giữ lại; bootJar main sau merge build thành công.

API tạo phiên có đường dẫn thống nhất `POST /api/v1/medical_records/{id}/sessions`; vẫn giữ alias main `/api/medical-records/{id}/session`. `GET /api/v1/medical_records/{id}/session-templates?page=1&limit=100` chỉ trả mẫu BENH_AN đã phát hành và được phép dùng. FE mở modal Tạo phiên khám từ hồ sơ in_progress của bác sĩ, chọn mẫu/ngày, gửi template_id dạng số và điều hướng bằng session_id trả về.

Sửa tiếp nhận để hồ sơ pending chưa có phiên vẫn chuyển sang in_progress. Khi tạo phiên, khóa hàng hồ sơ để cấp lần khám tuần tự; tạo phiên, bảng con CAP/MAN và phieutraloi trong cùng transaction. Chặn giả assigned_doctor_id, mẫu phân loại/chưa phát hành, mẫu riêng của bác sĩ khác và room_id không hợp lệ. Không đổi bác sĩ của những phiên lịch sử khi tiếp nhận.

### Migration bắt buộc, chưa áp dụng production

Chạy theo thứ tự sau migration 2026_12_25_20_45_00.sql và các migration hiện có:

1. `migration_2026_12_28_visit_doctor_role_alias.sql`: fn_bac_si_hien_tai nhận doctor/bac_si, giữ kiểm tra tài khoản hoạt động và đúng nhân viên/context. Người dùng đã cho phép viết migration và áp dụng riêng DB QA local.
2. `migration_2026_12_28_visit_templates.sql`: schema cũ cấm CAP/MAN gắn mẫu trong khi API main yêu cầu mẫu. Cho CAP/MAN chọn mẫu và thêm trigger kiểm tra đúng bác sĩ, mẫu BENH_AN phát hành/quyền riêng tư; giữ quy tắc TUY_CHINH cũ. Bổ sung cột ma_nguoi_tao nullable mà entity trên main đang đọc. Không gán giả người tạo cho dữ liệu cũ.

Đã áp dụng và test trên mayday_medrec_e2e local; không chạy migration trên DB chung/production. FE 5174 hiện nối chính BE của nhánh sau merge tại 9097.

### Kết quả test sau đồng bộ

- UI bác sĩ: MR003 pending chưa có phiên -> tiếp nhận -> in_progress -> chọn đúng mẫu BENH_AN -> tạo phiên #3 -> mở chi tiết -> xuất hiện trong lịch sử bệnh nhân.
- API CAP qua UI và MAN qua proxy FE đều trả 1000; alias cũ tạo được phiên; DB có đúng liên kết phiên/bảng con/phiếu DANG_TRA_LOI.
- Request sai trạng thái 409; dùng mẫu phân loại 400; giả bác sĩ 403; phòng không hợp lệ 400; bệnh nhân tạo phiên 403. Các request lỗi không tạo thêm phiên/phiếu.
- Bệnh nhân đọc được phiên mới của mình; API visits và detail đã chạy trên BE nhánh hiện tại.
- 3 unit test BE về trạng thái/quyền bác sĩ/mẫu riêng tư đạt; 16 test FE liên quan đạt; lint file FE sửa và build FE/BE đạt. Không tuyên bố đã chạy toàn bộ test suite.

Phạm vi còn lại: phần đọc/sửa nội dung phiếu bằng AnswerListMapper cũ chưa được thay bằng API câu trả lời động trong thay đổi này. Form tạo phiên hiện tập trung hồ sơ CAP/MAN; TUY_CHINH chưa được mở trong SessionService.

## Lịch sử kiểm tra trước lần đồng bộ

Contract đối chiếu BE `fix/luongbenhnhan2` (`243804f`), chưa có trên main `49d906a` tại thời điểm kiểm tra.

| API | Giao diện |
| --- | --- |
| GET /api/v1/medical_records/patients/{patientId}/visits?page=1&limit=20 | Bác sĩ: /medical-history/{patientId}; bệnh nhân: /my-history |
| GET /api/v1/medical_records/visits/{sessionId} | Bác sĩ: /medical-history/visits/{sessionId}; bệnh nhân: /my-history/visits/{sessionId} |

Lịch sử hiển thị ngày khám, lần khám, bác sĩ, hồ sơ liên quan, tóm tắt và ngày hẹn. Chi tiết có chỉ dẫn, liên kết về lịch sử và hồ sơ đúng phạm vi tài khoản. Mã phiên khám và mã bệnh án được dùng riêng. Danh sách bệnh án /my-medical-record vẫn dùng API history cũ.

Quyền theo BE: bác sĩ và bệnh nhân xem phiên khám; bệnh nhân chỉ xem của mình. Admin/lễ tân giữ màn hồ sơ cũ. Có phân trang BE, trạng thái tải/lỗi/thử lại/rỗng, thông báo khi dữ liệu thiếu. Không coi response sai định dạng là lịch sử trống. Sửa thông báo phiên khám không tồn tại từng dùng nhầm lỗi bệnh án. Sửa khoảng cách breadcrumb. Tra cứu số điện thoại không còn bị hiểu nhầm là mã bệnh nhân; mã nhập dạng P004/BN004.

## Kiểm tra trực tiếp trên trình duyệt

Dữ liệu giả trong DB riêng mayday_medrec_e2e; FE 5174 -> BE test 9096.

- Bác sĩ mở lịch sử bệnh nhân 4: thứ tự ngày giảm dần; mở phiên 11 có thông tin đầy đủ và quay lại đúng lịch sử.
- Phiên 22 có tóm tắt/chỉ dẫn/ngày hẹn null: hiển thị nội dung thay thế rõ ràng.
- 21 phiên giả: trang 1 có 20, trang 2 có 1; nút sau khóa ở trang cuối và nút trước đưa về trang 1.
- Bệnh nhân 5 chưa có phiên: hiển thị trạng thái chưa có phiên, không coi là chưa có bệnh án.
- Phiên 999999 không tồn tại: thông báo đúng về phiên khám, có đường về lịch sử.
- Bệnh nhân 4 đăng nhập vào URL lịch sử bác sĩ: bị chặn; /my-history và /my-history/visits/11 xem được, liên kết hồ sơ trỏ /my-medical-record/1.
- Đã xem ảnh chụp layout chi tiết trên desktop.

Test tự động adapter/route/regression hồ sơ, lint các file sửa và build FE đã chạy. Cấu hình, seed và khóa local không đưa vào Git.

## Phụ thuộc triển khai

BE test được tạo ở checkout riêng từ bản giao hàng trước và đúng 4 file API phiên khám của nhánh fix/luongbenhnhan2. Giữ hai method repository cũ để các service hiện có tiếp tục biên dịch. Không đưa phần ghép BE test vào commit FE này. Khi triển khai cần BE có hai endpoint trên; main hiện chưa có nên không thể dùng main nguyên trạng để xác nhận tính năng. Không kiểm tra mọi thao tác khám khác.
