# Dữ liệu test local

## Bộ đầy đủ

Nạp `mock_full.sql` khi cần test phân trang, phân quyền và nhiều hồ sơ liên kết. Script tự nạp bộ nhỏ trước, rồi chạy lần lượt ba phần trong `full/`. Các migration PostgreSQL của repo cần được áp dụng trước, gồm migration ảnh Slide 8 và migration hợp nhất vai trò bác sĩ.

```bash
docker compose -f backend/mayday/docker-compose.yml exec -T db \
  psql -X -v ON_ERROR_STOP=1 -U mayday_dev2 -d mayday_dev2 \
  -f /docker-entrypoint-initdb.d/data/mock_full.sql
```

Trên database mới, kết quả gồm **200 tài khoản, 674 bệnh án, 957 phiên khám và 24.559 dòng trên 63 bảng**, tính cả bộ nhỏ và dữ liệu mặc định từ migration. Chạy lại giữ dữ liệu đã có và không nhân bản các ca mẫu. Phần lớn dữ liệu có nhãn `[MOCKFULL]`. Dùng mã HIS `MOCKFULL-<số>` để nhận diện bệnh nhân và dùng ID do PostgreSQL cấp sau khi nạp.

| Tình huống | Số điện thoại mẫu |
|---|---|
| Bệnh nhân có nhiều hồ sơ và nhật ký | `0908100001` |
| Bệnh nhân có bộ hồ sơ khác để kiểm tra phân quyền | `0908100002` |
| Bệnh nhân chưa có hồ sơ | `0908100161` |
| Bệnh nhân bị khóa | `0908100037` |
| Bác sĩ có ca tùy chỉnh được phân công | `0908180001`, `0908180002` |
| Bác sĩ có ca cố định được phân công | `0908180005` |
| Lễ tân | `0908170001` |
| Quản trị viên | `0908190001` |

Mật khẩu chung là `MaydayMock2026!`. Các nhóm có thể kiểm thử gồm:

- Chi nhánh, khoa, phòng, tài khoản hoạt động và bị khóa, vai trò và quyền.
- Hồ sơ `CAP`, `MAN`, `TUY_CHINH`, nhiều trạng thái và nhiều phiên. Có hồ sơ chưa có phiên để thử tiếp nhận, phiếu tự khai, phiếu phân loại và phiếu theo phiên đủ sáu kiểu câu hỏi. Phiếu phân loại mẫu được sinh khi bộ phân loại mặc định `MOCK_PHAN_LOAI` đang dùng.
- Nhật ký UAS7 đủ và thiếu ngày, AAS có và không có đợt sưng, sinh hiệu, đánh giá bệnh, đơn thuốc, xét nghiệm và sàng lọc báo động đỏ.
- Thông báo đã đọc, chưa đọc và đã xóa. Thiết bị nhận thông báo mẫu đã vô hiệu. Các phiên đăng nhập và mã khôi phục mẫu đều đã hết hạn.
- Đợt tổn thương, vị trí, ảnh tổn thương và ảnh theo câu trả lời. Dữ liệu ảnh là metadata giả lập dùng để test truy vấn DB. Test tải hoặc mở ảnh thật cần tệp được upload vào môi trường lưu trữ đã cấu hình.

## Bộ nhỏ

Chạy lệnh sau từ thư mục gốc repo sau khi PostgreSQL đã chạy các migration. Thư mục `data/` nằm bên dưới thư mục khởi tạo của Docker, nên cần gọi file seed trực tiếp.

```bash
docker compose -f backend/mayday/docker-compose.yml exec -T db \
  psql -X -v ON_ERROR_STOP=1 -U mayday_dev2 -d mayday_dev2 \
  -f /docker-entrypoint-initdb.d/data/mock_test.sql
```

Script có thể chạy lại mà không tạo thêm bản ghi trùng. Chỉ dùng các tài khoản mẫu này trên local.

| Tài khoản | Số điện thoại | Mật khẩu |
|---|---|---|
| Bệnh nhân A | `0900009101` | `MaydayMock2026!` |
| Bệnh nhân B | `0900009102` | `MaydayMock2026!` |
| Bác sĩ A | `0900009201` | `MaydayMock2026!` |
| Bác sĩ B | `0900009202` | `MaydayMock2026!` |

Bệnh nhân A có một hồ sơ chờ tiếp nhận (`pending`), một hồ sơ đang khám (`in_progress`) của bác sĩ A và một hồ sơ mạn đã hoàn thành (`completed`) có hai phiên khám. Bệnh nhân B có một hồ sơ đã hoàn thành của bác sĩ B. Dùng hai cặp tài khoản để thử quyền xem lịch sử và lưu câu trả lời.

Script tạo mẫu sàng lọc phân loại và mẫu tự khai trước khám khi database chưa có mẫu đang dùng cho loại tương ứng. ID được PostgreSQL cấp lúc nạp dữ liệu.
