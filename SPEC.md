# Mayday — cấu trúc dự án và hướng dẫn phát triển frontend

Tài liệu dành cho thành viên frontend khi nhận việc và tạo pull request vào `feat/frontend`. Mốc khởi tạo ngày 07/12/2026, lấy từ `feat/facility-ui` tại commit `633b73f`, đã có bản sửa điều hướng sau khi xóa qua URL bí danh.

## 1. Luồng nhánh làm việc

```text
main                                      # Phiên bản nhóm đã thống nhất để phát hành
└── feat/frontend                         # Nhánh tích hợp các chức năng UI
    ├── feat/ui-auth                      # Ví dụ nhánh công việc đăng nhập
    ├── feat/ui-dashboard                 # Ví dụ nhánh công việc Tổng quan và sidebar
    ├── feat/ui-patients                  # Ví dụ nhánh công việc Bệnh nhân
    ├── feat/ui-medical-records           # Ví dụ nhánh công việc Hồ sơ bệnh án
    └── feat/ui-<chuc-nang>                # Mỗi đầu việc tạo nhánh riêng từ feat/frontend

feat/ui-<chuc-nang> ── PR ──> feat/frontend ── PR tích hợp ──> main
feat/facility-ui ───────────> Đã được kế thừa khi tạo feat/frontend
```

Các tên `feat/ui-*` ở trên là gợi ý đặt tên cho nhánh mới. Thành viên đặt base của PR chức năng là `feat/frontend`. Người phụ trách tích hợp kiểm tra các module cùng chạy trước khi mở PR từ `feat/frontend` sang `main`. Nhóm vẫn cần phân công người review và người chốt đợt tích hợp.

Ví dụ bắt đầu công việc khi working tree đã sạch và đã lưu việc đang làm

```bash
git fetch origin
git switch feat/frontend
git pull --ff-only origin feat/frontend
git switch -c feat/ui-patients
```

## 2. Cách đọc trạng thái

- `[GIT]` là thư mục hoặc chức năng đã nằm trong lịch sử nhánh tại mốc khởi tạo.
- `[LOCAL]` là phần đang có trong workspace người khởi tạo, còn chờ commit và PR. Thành viên clone nhánh cần đợi phần này được tích hợp.
- `[TODO]` là cấu trúc và công việc đề xuất cho các chức năng tiếp theo. Chỉ tạo thư mục khi bắt đầu triển khai.

Trạng thái này mô tả mã nguồn tại mốc khởi tạo. Kiểm thử với backend và môi trường triển khai vẫn là bước riêng. Khi module được tích hợp, tác giả cập nhật trạng thái tương ứng trong tài liệu.

## 3. Cây thư mục tổng quát

```text
mayday/
├── spec..md                              # [GIT] Điểm bắt đầu đọc cấu trúc và nhận việc của FE
├── README.md                             # [GIT] Giới thiệu repository, cần bổ sung hướng dẫn chung
├── DESIGN.md                             # [LOCAL] Quy ước Be Vietnam Pro, login B, sidebar tài nguyên
├── CODEX_FIGMA_DESIGN_WORKFLOW.md          # [LOCAL] Hướng dẫn quy trình làm việc với Figma
├── .gitignore                            # [GIT] Quy định file môi trường và đầu ra được bỏ qua
├── frontend/
│   └── mayday/                           # [GIT] Ứng dụng React 19 + Vite, viết JavaScript/JSX
│       ├── package.json                  # Lệnh dev, lint, build, preview và dependency
│       ├── package-lock.json             # Khóa phiên bản dependency cho cả nhóm
│       ├── .env.example                  # Cấu hình mẫu, thành viên tạo .env.local riêng
│       ├── vite.config.js                # Proxy /api khi chạy dev
│       ├── eslint.config.js              # Kiểm tra JavaScript và React hooks
│       ├── index.html                    # HTML đầu vào của ứng dụng
│       ├── README.md                     # Hướng dẫn chạy FE hiện có, xem lưu ý API bên dưới
│       ├── public/                       # File phục vụ nguyên trạng theo URL
│       │   └── favicon.svg               # [GIT] Biểu tượng ứng dụng
│       ├── src/
│       │   ├── main.jsx                  # [GIT] Mount ứng dụng React, import CSS nền
│       │   ├── App.jsx                   # [GIT] Vòng đời đăng nhập, khôi phục phiên, đăng xuất
│       │   ├── App.css                   # [GIT] Style khung ứng dụng và thành phần hiện có
│       │   ├── index.css                 # [GIT] Màu nền, token CSS, reset và typography nền
│       │   ├── fonts.css                 # [LOCAL] Khai báo font Be Vietnam Pro self-hosted
│       │   ├── app/                      # Khung ứng dụng, điều hướng và chính sách truy cập
│       │   │   ├── navigation.js         # [GIT] navigate(), theo dõi thay đổi pathname
│       │   │   ├── RouteLink.jsx         # [GIT] Link nội bộ sử dụng điều hướng chung
│       │   │   ├── AppShell.jsx          # [GIT + LOCAL] Header có sẵn, bản mới ghép sidebar
│       │   │   ├── ResourceSidebar.jsx   # [LOCAL] Sidebar theo nhóm tài nguyên
│       │   │   ├── sidebar.css           # [LOCAL] Sidebar mở rộng, thu gọn, responsive
│       │   │   └── permissions.js        # [LOCAL] Chính sách dùng chung cho menu, card và route
│       │   ├── features/                 # Mỗi nghiệp vụ sở hữu màn hình, API và logic riêng
│       │   │   ├── auth/                 # [GIT + LOCAL] Login, API auth và lưu phiên
│       │   │   ├── dashboard/            # [LOCAL] Tổng quan hiển thị module theo quyền
│       │   │   ├── facilities/           # [GIT] Chi nhánh, Khoa, Phòng
│       │   │   ├── patients/             # [TODO] Danh sách, tìm kiếm, tạo và chi tiết bệnh nhân
│       │   │   ├── medical-records/      # [TODO] Bệnh án cấp/mạn và bệnh án của bệnh nhân
│       │   │   ├── medical-history/      # [TODO] Lịch sử, chi tiết các lần khám
│       │   │   ├── uas7/                 # [TODO] Ghi nhận và xem diễn biến chỉ số UAS7
│       │   │   ├── prescriptions/        # [TODO] Đơn thuốc theo hợp đồng API đã chốt
│       │   │   ├── lab/                  # [TODO] Yêu cầu xét nghiệm và kết quả xét nghiệm
│       │   │   └── users/                # [TODO] Tài khoản, vai trò và quyền hạn
│       │   ├── shared/                   # Thành phần và tiện ích dùng qua nhiều nghiệp vụ
│       │   │   ├── api/http.js           # [GIT] apiRequest(), ApiError, URL nền và Bearer token
│       │   │   └── ui/                   # [GIT] Modal.jsx và Icon.jsx
│       │   └── assets/
│       │       ├── figma/                # [GIT + LOCAL] Icon và hình được module sử dụng
│       │       ├── login/                # [LOCAL] Logo, mây và icon của phương án B
│       │       └── fonts/be-vietnam-pro/ # [LOCAL] Font 400, 500, 600, 700 dùng cho tiếng Việt
│       └── tests/                        # [LOCAL] access.test.mjs, kiểm tra quyền và phiên
├── backend/
│   └── mayday/                           # [GIT] Spring Boot, Java 25, Gradle
│       ├── build.gradle                  # Dependency, Java toolchain và cấu hình test
│       ├── settings.gradle               # Cấu hình project Gradle
│       ├── gradlew / gradlew.bat         # Chạy Gradle trên Linux/macOS và Windows
│       ├── ARCHITECTURE.md               # Trách nhiệm các tầng và hợp đồng topology
│       ├── docs/                         # Từ điển và quy ước đặt tên backend
│       └── src/
│           ├── main/
│           │   ├── java/mayday/
│           │   │   ├── MaydayApplication.java # Điểm khởi động backend
│           │   │   ├── configurations/   # Spring Security và cấu hình hệ thống
│           │   │   ├── controllers/      # Route HTTP để FE đối chiếu endpoint
│           │   │   ├── dto/              # Request/response, hình dạng dữ liệu trao đổi
│           │   │   ├── services/         # Nghiệp vụ và transaction
│           │   │   ├── repositories/     # Truy vấn dữ liệu
│           │   │   ├── entities/         # Ánh xạ dữ liệu cơ sở vật chất, người, bệnh án, phiên khám
│           │   │   ├── mappers/          # Chuyển entity sang response
│           │   │   ├── exceptions/       # Phản hồi lỗi dùng chung
│           │   │   └── utils/            # Tiện ích backend
│           │   └── resources/            # application.properties và tài nguyên backend
│           └── test/java/mayday/         # Test ứng dụng, topology và bệnh án hiện có
└── work/                                 # [LOCAL] Dữ liệu công cụ/cache tạm của máy phát triển
```

Các file preview HTML, ảnh thuyết trình và cache Gradle đang có trong workspace phục vụ thiết kế/thử nghiệm. Thành viên kiểm tra danh sách file trước khi commit để tránh đưa chúng vào PR tính năng ngoài ý muốn.

## 4. Mẫu tổ chức một module frontend

`facilities/` đã có cấu trúc này để làm ví dụ. Module mới có thể áp dụng theo nhu cầu thực tế

```text
features/<module>/
├── <Module>Page.jsx                  # Màn hình đầu vào, ghép component và trạng thái nghiệp vụ
├── <module>.css                      # CSS có prefix hoặc class riêng của module
├── api/                              # Endpoint và request, gọi shared/api/http.js
│   └── <resource>.js                 # Ví dụ patients.js hoặc records.js
├── components/                       # Component hiển thị, form, danh sách, dialog của module
├── hooks/                            # Hook tải dữ liệu/vòng đời chỉ khi module cần
└── model/                            # Validation, ánh xạ response và logic dữ liệu thuần
```

`facilities/FacilityWorkspace.jsx` hiện ghép shell, route và tải catalog cho cơ sở vật chất. Bản local còn điều phối dashboard và các route chưa triển khai. Khi tích hợp module mới, nối màn hình tại lớp điều phối ứng dụng và giữ việc tải catalog cơ sở vật chất trong workspace của nó. Có thể tách bộ điều phối sang `app/` khi triển khai bước tích hợp này.

Dùng `AppShell`, `RouteLink`, `navigate`, HTTP client, font và token màu chung. Component trình bày nhận dữ liệu cùng callback qua props. Logic API nằm trong `api/`, logic validation và chuyển dữ liệu nằm trong `model/`. Thành phần chỉ chuyển vào `shared/` khi có nhu cầu dùng chung giữa các module. Import từ module khác qua điểm xuất được thống nhất, tránh phụ thuộc sâu vào component nội bộ của nhau.

## 5. Bảng nhận việc và đầu ra cần hoàn thiện

| Module và route dự kiến | Trạng thái tại mốc khởi tạo | Việc thành viên cần hoàn thiện |
| --- | --- | --- |
| Nền ứng dụng và phân quyền | `[LOCAL]` Sidebar và policy có mã tại máy người khởi tạo | Commit các file liên quan thành PR riêng, kiểm tra ba vai trò, URL trực tiếp, reload, đăng xuất và 401. Chốt người phụ trách `app/` để giảm xung đột |
| Auth | `[GIT]` Luồng cũ kiểm tra admin, gọi `/v1/auth/login`. `[LOCAL]` Login B, `/auth/login`, nhận nhiều vai trò | Tích hợp bản local và assets/font, bỏ điều kiện chỉ admin. Test tài khoản được cấp, thông báo sai thông tin, mắt mật khẩu và hết phiên với backend auth thực tế |
| `/dashboard` | `[LOCAL]` Card nhóm tài nguyên đã có | Tích hợp cùng sidebar/policy. Nối card tới module sau khi module chạy được. Kiểm tra bố cục desktop/mobile |
| `/branches`, `/departments`, `/rooms` | `[GIT]` List/detail/CRUD, modal, tìm kiếm, lỗi. Đã có fix P2 `633b73f` | Test tích hợp backend, tên/địa chỉ trùng, quan hệ chi nhánh–khoa–phòng, khoa bị xóa, phòng chưa gán khoa và lỗi xóa bị chặn |
| `/patients` | `[TODO]` Chưa có UI module. Checkout backend có controller/service bệnh nhân | Chốt API và trường dữ liệu. Dựng danh sách, tìm kiếm, tạo, chi tiết, validation và liên kết tới bệnh án |
| `/medical-records`, `/my-medical-record` | `[TODO]` Checkout backend có module bệnh án | Chốt hợp đồng cấp/mạn và phạm vi dữ liệu theo tài khoản. Dựng list/detail/form theo nghiệp vụ đã duyệt, hỗ trợ bệnh nhân xem bệnh án của mình |
| `/medical-history` | `[TODO]` Chưa có UI module | Đối chiếu nhánh backend `feature/medical-history`, chốt luồng phiên khám và các trường timeline/detail |
| `/uas7` | `[TODO]` Chưa có UI module | Đối chiếu `feature/uas7`, chốt kỳ nhập, validation, lịch sử và cách hiển thị diễn biến |
| `/prescriptions`, `/lab-requests`, `/lab-results` | `[TODO]` Chưa có UI module | Đối chiếu `feature/rx-lab`, chốt quan hệ với bệnh án/phiên khám, các trạng thái và thao tác được phép |
| `/users`, `/roles-permissions` | `[TODO]` Chưa có UI module | Chốt API quản lý tài khoản được cấp, vai trò và quyền. Dựng quản lý người dùng và form theo hợp đồng đã thống nhất |

Các tên nhánh backend là đầu mối đối chiếu trong repository. Nhóm cần xác nhận API nào đã được merge và deploy trước khi nối FE. Sự có mặt của entity hoặc đường dẫn trên sidebar chưa xác nhận chức năng đã hoạt động end-to-end. Người nhận việc cập nhật link issue, người phụ trách và PR trong mô tả đầu việc của nhóm.

## 6. Quyền truy cập và giao diện chung

Admin, bác sĩ và bệnh nhân dùng chung khung ứng dụng. Menu và thao tác hiển thị theo quyền tài khoản được backend cấp.

| Tài nguyên | Admin | Bác sĩ | Bệnh nhân |
| --- | --- | --- | --- |
| Tổng quan | Có | Có | Có |
| Chi nhánh, Khoa, Phòng | Có | Access denied | Access denied |
| Bệnh nhân, Hồ sơ bệnh án, Lịch sử khám | Có | Có | Qua màn Bệnh án của tôi |
| UAS7, Đơn thuốc, Xét nghiệm | Có theo policy local | Có theo policy local | Cần chốt yêu cầu nếu mở thêm |
| Người dùng và quyền | Có | Access denied | Access denied |

Policy local hiện dùng quyền truy cập dạng `<resource>:view`. Khi thêm thao tác tạo/sửa/xóa, nhóm chốt quyền thao tác với backend rồi cập nhật cùng policy. Backend kiểm soát quyền API và dữ liệu từng người. Phạm vi bệnh án bác sĩ được xem cần xác nhận từ nghiệp vụ và API. FE cần xử lý cả 401 và 403 khi tài khoản bị hết phiên hoặc bị từ chối quyền.

## 7. Chạy dự án và đối chiếu API

Tại `frontend/mayday`, dùng Node đáp ứng yêu cầu của phiên bản Vite trong lockfile và chạy

```bash
npm ci
npm run dev
```

Vite mặc định mở cổng 5173 nếu cổng đang trống. Kiểm tra URL trong terminal nếu Vite chọn cổng khác. `.env.example` dùng `VITE_API_BASE_URL=/api` và `VITE_API_PROXY_TARGET=https://mayday.leafer.dev`. Thành viên tạo `.env.local` khi cần đổi backend. Đối chiếu host được nhóm cung cấp với cấu hình hiện tại trước khi test.

Client ghép `VITE_API_BASE_URL` với đường dẫn của module. Bản auth local gọi `/auth/login`, nên với base `/api`, URL phía browser là `/api/auth/login`. Bản auth đã commit tại mốc khởi tạo và README frontend cũ còn ghi `/v1/auth/login`, đây là hạng mục cần cập nhật cùng PR auth. Backend checkout hiện tại chưa có controller auth local, việc test đăng nhập cần backend đã triển khai auth.

Các API cơ sở vật chất dùng `/branches`, `/departments`, `/rooms` tương đối với API base. HTTP client xử lý envelope `{ code, message, data }` và trả `data`. Mỗi module xác nhận mã thành công/lỗi, tên trường và cách gửi giá trị rỗng từ hợp đồng API đang dùng. Nếu có khác biệt giữa nhánh backend và môi trường test, ghi trong issue/PR để nhóm cùng theo dõi.

Proxy Vite hoạt động trong chế độ dev. Khi deploy frontend, nhóm cấu hình API base hoặc reverse proxy tương ứng với host triển khai. Chạy backend local theo Java 25 và cấu hình được nhóm backend cung cấp.

## 8. Hoàn thành một PR chức năng

- [ ] PR đặt base `feat/frontend`, nêu module, route, Figma và API đang dùng.
- [ ] Màn hình đáp ứng luồng chính, loading, empty, lỗi, retry và validation cần thiết.
- [ ] Kiểm tra quyền bằng tài khoản thích hợp và truy cập URL trực tiếp.
- [ ] Kiểm tra desktop/mobile, tiếng Việt và font Be Vietnam Pro theo hướng thiết kế đã chọn.
- [ ] `npm run lint` và `npm run build` thành công từ frontend/mayday.
- [ ] Test luồng thực tế với backend và ghi rõ môi trường, kết quả, phần còn chờ API trong PR.
- [ ] Kiểm tra các chức năng đã tích hợp vẫn chạy sau thay đổi shell, HTTP client hoặc session.
- [ ] Cập nhật trạng thái module trong `spec..md`, kèm hướng dẫn chạy nếu thêm cấu hình.
- [ ] Commit danh sách file đúng phạm vi, gồm assets/dependency cần thiết. Giữ thông tin đăng nhập trong cấu hình riêng của máy.

Sau khi PR nền phân quyền tích hợp `tests/access.test.mjs`, nhóm có thể chạy `node --test tests/access.test.mjs` khi sửa policy/session/route. Thêm test hồi quy khi sửa lỗi cần bảo vệ hoặc logic nghiệp vụ có nhiều trường hợp.

## 9. Gợi ý cho nhóm

1. Ưu tiên tích hợp PR nền gồm login B, font, sidebar và phân quyền local. Sau bước này các thành viên nhận việc từ cùng shell và cùng hợp đồng session.
2. Chọn một người điều phối các file `app/`, `App.jsx`, `main.jsx` và CSS nền. Từng thành viên phát triển module của mình, báo phần cần nối route trong PR.
3. Tạo issue theo lát cắt hoàn chỉnh, ví dụ “Tìm bệnh nhân → mở chi tiết → xem bệnh án”, kèm route, endpoint, Figma và tiêu chí nghiệm thu để dễ test.
4. Đề xuất bật CI chạy lint/build cho PR vào `feat/frontend`, yêu cầu một người review và hạn chế push trực tiếp vào `main`. Nhóm quyết định thiết lập branch protection trên GitHub.
5. Trước mỗi đợt merge `feat/frontend` vào `main`, chạy smoke test liên module với tài khoản admin, bác sĩ và bệnh nhân trên cùng backend, rồi ghi kết quả trong PR tích hợp.

Các mục CI, branch protection và phân công reviewer ở trên là đề xuất để nhóm thống nhất. Tài liệu này ghi lại cấu trúc và cách phối hợp, các thiết lập GitHub đó còn chờ nhóm triển khai.
