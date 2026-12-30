# Hướng dẫn setup môi trường Local 

Website hiện đang được host tại: [https://leafer.dev](https://leafer.dev)

---

## 1. Cài đặt công cụ cần thiết (Prerequisites)

Cài đặt **Java 25**, **Node.js (LTS)**, **PostgreSQL 16+**, **Git** và **Google Cloud CLI (`gcloud`)** theo hệ điều hành:

### Windows (PowerShell / Terminal)
```powershell
winget install EclipseAdoptium.Temurin.25.JDK
winget install OpenJS.NodeJS.LTS
winget install PostgreSQL.PostgreSQL.16
winget install Git.Git
winget install Google.CloudSDK
```
*(Khởi động lại terminal sau khi cài xong trên Windows).*

### Linux
#### Arch-based (Arch / CachyOS)
```bash
sudo pacman -S --needed jdk25-openjdk nodejs npm postgresql git google-cloud-cli
```
Khởi tạo và bật dịch vụ PostgreSQL (chỉ cần chạy lần đầu sau khi cài):
```bash
sudo -u postgres initdb -D /var/lib/postgres/data
sudo systemctl enable --now postgresql
```

#### Fedora
```bash
sudo dnf install -y java-25-openjdk-devel nodejs npm postgresql-server postgresql-contrib git
sudo postgresql-setup --initdb
sudo systemctl enable --now postgresql
```
*(Cài thêm `google-cloud-cli` theo hướng dẫn chính thức của Google Cloud cho Fedora/RHEL).*

#### Ubuntu / Debian
```bash
sudo apt-get update && sudo apt-get install -y apt-transport-https ca-certificates gnupg curl git nodejs npm postgresql
curl https://google.com | sudo gpg --dearmor -o /usr/share/keyrings/cloud.google.gpg
echo "deb [signed-by=/usr/share/keyrings/cloud.google.gpg] https://google.com cloud-sdk main" | sudo tee -a /etc/apt/sources.list.d/google-cloud-sdk.list
sudo apt-get update && sudo apt-get install -y google-cloud-cli
```

### macOS (Homebrew)
```bash
brew install openjdk@25 node postgresql@16 git
brew install --cask google-cloud-sdk
brew services start postgresql@16
```
> **Lưu ý trên macOS:** Thêm OpenJDK 25 vào `PATH` theo hướng dẫn hiển thị trong terminal sau khi cài đặt bằng Homebrew.

---

## 2. Cấu hình Database (PostgreSQL)

### Bước 1: Tạo database cục bộ (`mayday_dev`)
* **Linux (Arch / Fedora / Ubuntu):**
  ```bash
  sudo -u postgres psql -c "CREATE DATABASE mayday_dev;"
  ```
* **macOS / Windows:**
  ```bash
  psql -U postgres -c "CREATE DATABASE mayday_dev;"
  ```

### Bước 2: Chạy Migration & Nạp dữ liệu mẫu (`[MOCKFULL]`)
Đứng tại thư mục gốc của repository:

1. **Chạy các file schema migration** theo đúng thứ tự thời gian (bao gồm `database/migration_2026_12_25_20_43_30.sql` cho bảng thông báo và thiết bị nhận push):
   ```bash
   psql -h localhost -U postgres -d mayday_dev -f database/migration_2026_12_25_20_43_30.sql
   ```
   *(Nếu database trống hoàn toàn, hãy chạy các file DDL tạo bảng gốc trước rồi mới chạy file migration này).*

2. **Nạp dữ liệu mẫu (`[MOCKFULL]`)** — Bắt buộc chạy gộp 3 file seed trong **một giao dịch duy nhất** (`-1` / `--single-transaction`) để giữ các bảng tạm (`seed_branch`, `seed_record`, `seed_account`):
   * **Linux / macOS (Bash, Zsh, Fish):**
     ```bash
     cat database/01_*.sql database/02_*.sql database/03_*.sql | psql -1 -v ON_ERROR_STOP=1 -h localhost -U postgres -d mayday_dev
     ```
   * **Windows (PowerShell):**
     ```powershell
     Get-Content database\01_*.sql, database\02_*.sql, database\03_*.sql | psql -1 -v ON_ERROR_STOP=1 -h localhost -U postgres -d mayday_dev
     ```

---

## 3. Cấu hình Google Cloud Storage (GCS) cho môi trường Local

Hệ thống sử dụng **Private Bucket (`mayday-bucket`)** và cơ chế **V4 Signed URL** thông qua **Application Default Credentials (ADC) Impersonation** (không dùng file JSON key tĩnh cho GCS để đảm bảo bảo mật).

> **Lưu ý:** Gửi email Google cho @donchezdonta để được cấp quyền truy cập vào Service Account `mayday-storage-signer` trước khi chạy lệnh dưới đây.

### Bước 1: Đăng nhập & Cấp quyền ADC Impersonation
Mở terminal và chạy lệnh tương ứng với hệ điều hành của bạn:

* **Linux (Bash / Zsh / Fish) & macOS:**
  ```bash
  gcloud auth login
  gcloud config set project mayday-storage-2026
  gcloud auth application-default login \
    --impersonate-service-account=mayday-storage-signer@https://gserviceaccount.com
  ```

* **Windows (PowerShell):**
  ```powershell
  gcloud auth login
  gcloud config set project mayday-storage-2026
  gcloud auth application-default login `
    --impersonate-service-account=mayday-storage-signer@https://gserviceaccount.com
  ```
*(Trình duyệt sẽ tự động mở ra — đăng nhập bằng tài khoản Google đã được cấp quyền và nhấn **Allow**).*

### Bước 2: Kiểm tra cấu hình GCS
Chạy lệnh kiểm tra token trên terminal:
```bash
gcloud auth application-default print-access-token
```
Nếu terminal in ra một chuỗi token bắt đầu bằng `ya29....` thì cấu hình GCS đã thành công. *(Tên bucket mặc định `mayday-bucket` đã được khai báo sẵn trong `application.properties`)*.

---

## 4. Cấu hình Backend (Spring Boot)

### Bước 1: Tạo cặp khóa RSA ký JWT (`mayday.key` & `mayday.pub`)
Spring Security yêu cầu cặp khóa RSA nằm trong thư mục `backend/mayday/src/main/resources/` (các file khóa đã được khai báo trong `.gitignore`, **tuyệt đối không** commit lên Git):

```bash
cd backend/mayday/src/main/resources
openssl genpkey -algorithm RSA -out mayday.key -pkeyopt rsa_keygen_bits:2048
openssl rsa -pubout -in mayday.key -out mayday.pub
```
> **Mẹo trên Windows:** Nếu PowerShell chưa có lệnh `openssl`, hãy mở **Git Bash** (đi kèm khi cài Git) để chạy 2 lệnh trên.

### Bước 2: Cấu hình Firebase Admin SDK (cho FCM Push Notification)
1. Nhận file key JSON của Firebase Admin SDK (`firebase-adminsdk-*.json`) từ @donchezdonta
2. Lưu file ra ngoài thư mục Git:
   * **Linux / macOS:** `~/.config/mayday/firebase-adminsdk.json`
   * **Windows:** `C:\Users\<TenBan>\.config\mayday\firebase-adminsdk.json`

### Bước 3: Khởi chạy Backend
Quay lại thư mục `backend/mayday`, thiết lập biến môi trường và chạy Gradle:

* **Linux / macOS (Bash / Zsh):**
  ```bash
  cd backend/mayday
  export SPRING_DATASOURCE_URL="jdbc:postgresql://localhost:5432/mayday_dev"
  export SPRING_DATASOURCE_USERNAME="postgres"
  export SPRING_DATASOURCE_PASSWORD="your_db_password"
  export FIREBASE_CREDENTIALS_PATH="$HOME/.config/mayday/firebase-adminsdk.json"
  ./gradlew bootRun
  ```
* **Linux (Fish shell):**
  ```fish
  cd backend/mayday
  set -gx SPRING_DATASOURCE_URL "jdbc:postgresql://localhost:5432/mayday_dev"
  set -gx SPRING_DATASOURCE_USERNAME "postgres"
  set -gx SPRING_DATASOURCE_PASSWORD "your_db_password"
  set -gx FIREBASE_CREDENTIALS_PATH "$HOME/.config/mayday/firebase-adminsdk.json"
  ./gradlew bootRun
  ```
* **Windows (PowerShell):**
  ```powershell
  cd backend\mayday
  $env:SPRING_DATASOURCE_URL="jdbc:postgresql://localhost:5432/mayday_dev"
  $env:SPRING_DATASOURCE_USERNAME="postgres"
  $env:SPRING_DATASOURCE_PASSWORD="your_db_password"
  $env:FIREBASE_CREDENTIALS_PATH="$env:USERPROFILE\.config\mayday\firebase-adminsdk.json"
  .\gradlew.bat bootRun
  ```

*(Nếu chạy bằng **IntelliJ IDEA**: vào **Run → Edit Configurations... → Environment variables** và dán danh sách biến môi trường trên vào. Lưu ý dùng đường dẫn tuyệt đối thay cho `$HOME` hoặc `$env:USERPROFILE` nếu chạy qua IDE).*

Backend sẽ khởi động tại **`http://localhost:8080`**.

---

## 5. Cấu hình Frontend (React + Vite)

### Bước 1: Cài đặt dependencies & tạo file `.env.local`
Di chuyển vào thư mục `frontend/mayday`:
```bash
cd frontend/mayday
npm ci
```

Tạo file `frontend/mayday/.env.local` (lấy các giá trị thật từ nhóm, **không** commit file `.env.local` lên Git):
```env
VITE_FIREBASE_API_KEY=your_api_key
VITE_FIREBASE_AUTH_DOMAIN=your_https://firebaseapp.com
VITE_FIREBASE_PROJECT_ID=mayday-notifications
VITE_FIREBASE_STORAGE_BUCKET=your_project.firebasestorage.app
VITE_FIREBASE_MESSAGING_SENDER_ID=your_sender_id
VITE_FIREBASE_APP_ID=your_app_id
VITE_FIREBASE_VAPID_KEY=your_vapid_key
```

### Bước 2: Kiểm tra cấu hình Proxy trong `vite.config.js`
Đảm bảo proxy `/api` trỏ về cổng HTTP của backend local (`http://localhost:8080`, **không** dùng `https://`):
```javascript
server: {
  proxy: {
    '/api': {
      target: 'http://localhost:8080',
      changeOrigin: true,
    },
  },
}
```

### Bước 3: Khởi chạy Frontend
```bash
npm run dev
```
Mở trình duyệt và truy cập **`http://localhost:5173`**.

## 6. Kiểm thử nhanh Thông báo & Web Push trên Local

1. Đăng nhập trên `http://localhost:5173` bằng một tài khoản mẫu (ví dụ SĐT `0908100001`).
2. Vào mục **Thông báo** (`/notifications`) → bấm **Bật thông báo** → chọn **Cho phép (Allow)** khi trình duyệt hỏi quyền → xác nhận trạng thái chuyển sang **Đã bật**.
3. Mở Console trình duyệt (`F12`) và chạy đoạn mã sau để gửi thử 1 thông báo push từ Backend:
   ```javascript
   fetch('/api/v1/notifications/test-push', {
     method: 'POST',
     headers: {
       'Authorization': 'Bearer ' + JSON.parse(localStorage.getItem('mayday.auth.session')).accessToken,
       'Content-Type': 'application/json'
     },
     body: JSON.stringify({
       title: 'Test Push Local',
       body: 'Kết nối FCM trên máy cá nhân thành công!'
     })
   })
     .then(r => r.json())
     .then(console.log);
   ```
