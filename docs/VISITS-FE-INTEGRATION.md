# Lịch sử và chi tiết phiên khám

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
