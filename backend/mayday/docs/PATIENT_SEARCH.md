# Tìm kiếm và sắp xếp bệnh nhân

`GET /api/v1/doctor/patients`, yêu cầu vai trò `admin` hoặc `doctor`.

Tham số frontend/backend dùng chung:

| Tham số | Ý nghĩa |
| --- | --- |
| `keyword` | Tên hoặc số điện thoại; không phân biệt hoa/thường, dấu tiếng Việt hay `đ/d` |
| `sort_by` | `full_name` hoặc `phone`; bỏ trống để dùng thứ tự mặc định |
| `sort_dir` | `asc` (mặc định) hoặc `desc` |
| `gender`, `min_year`, `max_year` | Bộ lọc giới tính và khoảng năm sinh; chỉ nhập một đầu năm sẽ lọc đúng năm đó |
| `page`, `limit` | Trang bắt đầu từ 1 và số kết quả trên trang |

Không chọn sort: truy vấn có từ khóa được xếp theo độ khớp; không có từ khóa được xếp theo mã bệnh nhân tăng dần. Chọn sort sẽ ưu tiên trường và chiều đã chọn, cả khi đang tìm kiếm. Tên được sắp theo quy tắc tiếng Việt, giá trị thiếu đặt cuối và mã bệnh nhân tăng dần dùng để ổn định các giá trị bằng nhau. Lọc và sắp xếp trên toàn bộ ứng viên trước khi phân trang; `total_records` là tổng số kết quả sau lọc, không phải kích thước trang.

Search dùng `FuzzySearch`: `nguyen van an` khớp `Nguyễn Văn An`, `do binh` khớp `Đỗ Bình`. Tìm kiếm có thể khớp một phần các từ, ưu tiên khớp đủ từ/nguyên cụm. Số điện thoại bỏ dấu định dạng, không áp dụng dung sai lỗi gõ cho chữ số. Chuỗi chỉ có dấu câu trả danh sách rỗng.

## Đồng bộ môi trường chạy

Frontend Vite mặc định chuyển `/api` đến `https://mayday.leafer.dev`. Việc pull code hoặc khởi động lại frontend không cập nhật backend đã triển khai. Code `main` đã có search không dấu và tham số sort; phiên thử qua backend đó ngày 27/12/2026 vẫn trả thứ tự không đổi khi đổi sort và không tìm được tên không dấu. Hành vi này khác với backend local đã kiểm thử, cho thấy cần kiểm tra phiên bản dịch vụ và đường dẫn reverse proxy ở môi trường triển khai.

Thay đổi nhánh `feat/search-sort` thống nhất sort tường minh với/không có từ khóa trong `PatientSearch`, tránh phụ thuộc collation của database khi không có từ khóa. Cần build và chạy/deploy backend chứa thay đổi này. Khi thử local, đặt `VITE_API_PROXY_TARGET=http://127.0.0.1:<cổng-backend>` rồi khởi động lại Vite; đăng nhập bằng tài khoản thuộc backend đó.

Search và sort tường minh đọc ứng viên đã lọc vào bộ nhớ để dùng cùng quy tắc tiếng Việt độc lập DB. Danh sách mặc định vẫn phân trang tại DB. Với dữ liệu bệnh nhân lớn, cần đo chi phí và chuyển sang giải pháp tìm kiếm/collation có index phù hợp DB trước khi mở rộng.

## Kiểm thử

Từ `backend/mayday`:

```powershell
.\gradlew.bat test --tests mayday.PatientDirectoryApiTests --tests mayday.PatientSearchSortApiTests --tests mayday.services.PatientSearchTest --tests mayday.utils.FuzzySearchTest
```

Các test API bệnh nhân dùng H2 riêng và khóa ký tạm, không cần database hoặc khóa của môi trường thật. Kiểm tra tên có dấu/không dấu/Unicode tổ hợp, `đ/d`, số điện thoại, sort hai chiều có/không từ khóa, phân trang, bộ lọc, tham số sai và quyền truy cập.

Từ `frontend/mayday`, chạy `node --test tests/patients-records.test.mjs` để kiểm tra frontend gửi đúng tên tham số cùng từ khóa, bộ lọc và sort.
