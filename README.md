# Mayday

## Thông tin cơ bản
Website hiện đang được host tại địa chỉ [https://mayday.leafer.dev](https://mayday.leafer.dev)


## Lưu ý cho nhóm phát triển:

### Cách thức chạy server back-end từ codebase

Sau khi clone repo hoặc pull từ main, tại thư mục `main/java/resources/` thêm các file sau:
- `database.properties` chứa thông tin kết nối đến database (tham khảo các dòng được comment trong `application.properties`. Nội dung mẫu:
 
```
spring.datasource.url=jdbc:postgresql://localhost:5432/mayday_dev
spring.datasource.username=spring
spring.datasource.password=spring
```

Ngoài ra có thể sử dụng database in-memory là H2. Khi này cần chỉnh sửa thuộc tính sau trong `application.properties` để Spring tạo database:


```
spring.jpa.hibernate.ddl-auto=create # hoặc create-drop
```

Ưu tiên dùng các cơ sở dữ liệu riêng trong môi trường phát triển, tránh kết nối với database chung/remote.

- `mayday.pub` và `mayday.key` là cặp khóa RSA dùng trong việc ký và xác minh JWT. Cặp khóa này có thể được tạo sử dụng lệnh genpkey của [OpenSSL](https://docs.openssl.org/master/man1/openssl-genpkey/)

```bash 
openssl genpkey -algorithm rsa -out mayday.key -outpubkey mayday.pub
```

Sau khi thêm các file cần thiết, thực thi lệnh `./gradlew bootRun` hoặc `.\gradle.bat bootRun`, server sẽ chạy ở cổng 8080

## Hướng dẫn cấu hình Google Cloud Storage (GCS) cho môi trường Local

Hệ thống sử dụng **Private Bucket (`mayday-bucket`)** và cơ chế **V4 Signed URL** thông qua **Application Default Credentials (ADC) Impersonation** (không dùng file JSON key tĩnh để đảm bảo bảo mật).

### Bước 1: Cài đặt Google Cloud CLI (`gcloud`)

* **Linux (Arch / CachyOS):**
  ```bash
  sudo pacman -S google-cloud-cli
  ```
* **Linux (Ubuntu / Debian):**
  ```bash
  sudo apt-get update && sudo apt-get install -y apt-transport-https ca-certificates gnupg curl
  curl https://google.com | sudo gpg --dearmor -o /usr/share/keyrings/cloud.google.gpg
  echo "deb [signed-by=/usr/share/keyrings/cloud.google.gpg] https://google.com cloud-sdk main" | sudo tee -a /etc/apt/sources.list.d/google-cloud-sdk.list
  sudo apt-get update && sudo apt-get install -y google-cloud-cli
  ```
* **macOS (Homebrew):**
  ```bash
  brew install --cask google-cloud-sdk
  ```
* **Windows (PowerShell / Winget):**
  ```powershell
  winget install Google.CloudSDK
  ```
  *(restart terminal sau khi cài xong trên Windows)*

---

### Bước 2: Đăng nhập & Cấp quyền ADC Impersonation

> **Lưu ý:** Gửi email Google cho luongleafer để được thêm quyền truy cập vào Service Account `mayday-storage-signer` trước khi chạy lệnh dưới đây.

Mở terminal và chạy lệnh tương ứng với hệ điều hành của bạn:

#### 1. Linux (Bash / Zsh) & macOS
```bash
gcloud auth login
gcloud config set project mayday-storage-2026
gcloud auth application-default login \
  --impersonate-service-account=mayday-storage-signer@https://gserviceaccount.com
```

#### 2. Linux (Fish shell)
```fish
gcloud auth login
gcloud config set project mayday-storage-2026
gcloud auth application-default login \
  --impersonate-service-account=mayday-storage-signer@https://gserviceaccount.com
```

#### 3. Windows (PowerShell)
```powershell
gcloud auth login
gcloud config set project mayday-storage-2026
gcloud auth application-default login `
  --impersonate-service-account=mayday-storage-signer@https://gserviceaccount.com
```

*(Trình duyệt sẽ tự động mở ra - đăng nhập bằng tài khoản Google đã được cấp quyền và nhấn **Allow**).*

---

### Bước 3: Kiểm tra cấu hình

1. Đảm bảo file `application.properties` đã có cấu hình tên bucket (mặc định đã được đặt sẵn trong repo):
   ```properties
   mayday.storage.gcs.bucket=\${MAYDAY_STORAGE_GCS_BUCKET:mayday-bucket}
   ```
2. Chạy lệnh kiểm tra token trên terminal:
   ```bash
   gcloud auth application-default print-access-token
   ```
   Nếu terminal in ra một chuỗi token bắt đầu bằng `ya29....` thì cấu hình đã thành công. Bạn có thể khởi động Spring Boot (`./gradlew bootRun` hoặc `.\gradlew.bat bootRun` trên Windows) và sử dụng các API upload/xem ảnh bình thường.

## Ghi công

Cấu trúc cơ sở dữ liệu của dự án được triển khai dựa trên schema gốc có thể được tìm thấy tại [đây](https://github.com/ngminhan/mayday-database).

## Mức sử dụng AI

Một phần nhỏ mã nguồn và tài liệu được tạo bởi các công cụ LLM. Đội ngũ con người vẫn chịu trách nhiệm phần lớn trong việc phát triển, kiểm thử và vận hành sản phẩm.
