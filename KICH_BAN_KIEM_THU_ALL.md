# KẾ HOẠCH & KỊCH BẢN KIỂM THỬ TOÀN DIỆN (FULL QA/QC TEST PLAN & TEST SUITE)
## DỰ ÁN: HỆ THỐNG XÁC THỰC 2 LỚP TOTP 2FA (SPRING BOOT - VUE - FLUTTER - DOCKER)

---

### MỤC LỤC
1. [TỔNG QUAN & DỰ ÁN KIỂM THỬ](#1-tổng-quan--dự-án-kiểm-thử)
2. [CHIẾN LƯỢC VÀ MÔI TRƯỜNG KIỂM THỬ](#2-chiến-lược-và-môi-trường-kiểm-thử)
3. [MA TRẬN KỊCH BẢN KIỂM THỬ (TEST CASES MASTER SUITE)](#3-ma-trận-kịch-bản-kiểm-thử-test-cases-master-suite)
   - [MODULE 1: AUTHENTICATION & SESSION MANAGEMENT (XÁC THỰC & PHIÊN)](#module-1-authentication--session-management-xác-thực--phiên)
   - [MODULE 2: TOTP 2FA ENROLLMENT - QUY TRÌNH 3 PHA (ĐĂNG KÝ 2FA)](#module-2-totp-2fa-enrollment---quy-trình-3-pha-đăng-ký-2fa)
   - [MODULE 3: TOTP VERIFICATION & REPLAY PROTECTION (XÁC THỰC 2FA)](#module-3-totp-verification--replay-protection-xác-thực-2fa)
   - [MODULE 4: MOBILE AUTHENTICATOR APP (ỨNG DỤNG FLUTTER MOBILE)](#module-4-mobile-authenticator-app-ứng-dụng-flutter-mobile)
   - [MODULE 5: WEB ADMIN MANAGEMENT (QUẢN TRỊ ADMIN PANEL VUE)](#module-5-web-admin-management-quản-trị-admin-panel-vue)
   - [MODULE 6: KIỂM THỬ BẢO MẬT & MÃ HÓA (SECURITY & CRYPTO TESTING)](#module-6-kiểm-thử-bảo-mật--mã-hóa-security--crypto-testing)
   - [MODULE 7: KIỂM THỬ HẠ TẦNG & TÍNH SẴN SÀNG (INFRASTRUCTURE & RELIABILITY)](#module-7-kiểm-thử-hạ-tầng--tính-sẵn-sàng-infrastructure--reliability)
4. [QUY TRÌNH QUẢN LÝ LỖI (DEFECT MANAGEMENT PROCESS)](#4-quy-trình-quản-lý-lỗi-defect-management-process)

---

### 1. TỔNG QUAN & DỰ ÁN KIỂM THỬ

* **Tên dự án:** TOTP 2FA Authentication System
* **Mục tiêu:** Đảm bảo hệ thống đạt độ tin cậy tuyệt đối về mặt chức năng, tính toàn vẹn dữ liệu, hiệu năng và tính an toàn bảo mật tuân thủ chuẩn RFC 6238 (TOTP) & NIST SP 800-63B.
* **Đối tượng kiểm thử:**
  1. **Backend Service:** Spring Boot API (`:8081`)
  2. **Web Admin Frontend:** Vue 3 + Nginx (`:5374`)
  3. **Mobile App:** Flutter App Web (`:5375`) & Android APK trên Emulator
  4. **Database & Cache:** MariaDB (`:3307`), Redis (`:6380`)
  5. **Orchestration:** Docker Compose Stack (`totp-net`)

---

### 2. CHIẾN LƯỢC VÀ MÔI TRƯỜNG KIỂM THỬ

#### 2.1 Môi trường kiểm thử (Test Environment)
* **OS:** Linux Ubuntu / WSL2 Docker Engine
* **Browser:** Chrome, Firefox, Safari (bản mới nhất)
* **Mobile Emulator:** Android Studio Emulator (API 34, Android 14 x86_64)
* **Công cụ hỗ trợ QA/QC:**
  * **API Testing:** Postman / Bruno / HTTPie
  * **Security Audit:** OWASP ZAP, Burp Suite Community Edition, OpenSSL CLI
  * **Performance/Load:** Apache JMeter / k6
  * **DB & Cache Viewer:** DBeaver (MariaDB), Redis Insight / `redis-cli`

#### 2.2 Phân loại mức độ ưu tiên lỗi/kịch bản (Severity & Priority)
* **P1 - Critical (Khẩn cấp):** Hệ thống hỏng, rò rỉ secret TOTP chưa mã hóa, bypass được 2FA, lỗ hổng mã hóa AES/HKDF.
* **P2 - High (Cao):** Chức năng chính không chạy (không sinh mã TOTP, lỗi refresh token, rate limit không block).
* **P3 - Medium (Trung bình):** Lỗi giao diện, lỗi đếm ngược timer lệch 1-2s, thông báo lỗi chưa chuẩn.
* **P4 - Low (Thấp):** Lỗi chính tả, định dạng căn chỉnh UI nhỏ.

---

### 3. MA TRẬN KỊCH BẢN KIỂM THỬ (TEST CASES MASTER SUITE)

---

#### MODULE 1: AUTHENTICATION & SESSION MANAGEMENT (XÁC THỰC & PHIÊN)

| Test Case ID | Tên kịch bản | Tiền điều kiện | Các bước thực hiện | Dữ liệu kiểm thử | Kết quả mong đợi | Ưu tiên |
|:---|:---|:---|:---|:---|:---|:---:|
| **TC_AUTH_001** | Đăng nhập thành công khi chưa bật 2FA | Tài khoản `admin_test` đã tạo, chưa bật 2FA | 1. Mở trang Web Admin (`:5374`)<br>2. Nhập username & password đúng<br>3. Bấm Đăng nhập | User: `admin_test`<br>Pass: `Password123!` | - Trả về HTTP 200<br>- Trả về Access Token (JWT 5 phút)<br>- Thiết lập Cookie Refresh Token (`HttpOnly`, `SameSite=Strict`)<br>- Chuyển hướng tới Dashboard | **P1** |
| **TC_AUTH_002** | Đăng nhập thất bại với Mật khẩu sai | Tài khoản tồn tại | 1. Nhập username đúng, password sai<br>2. Bấm Đăng nhập | User: `admin_test`<br>Pass: `WrongPass` | - Trả về HTTP 401 Unauthorized<br>- Thông báo lỗi generic (không chỉ ra sai user hay sai pass)<br>- Không cấp JWT token | **P1** |
| **TC_AUTH_003** | Khóa đăng nhập IP (Rate Limiting Login) | Hệ thống đang chạy Redis rate limit | 1. Thực hiện 5 lần đăng nhập thất bại liên tiếp từ 1 IP trong 15 phút | IP: `192.168.1.100`<br>Pass: sai 5 lần | - Lần thứ 6 trả về HTTP 429 Too Many Requests<br>- Redis ghi nhận key `rate_limit:login:{ip}`<br>- Block IP trong khoảng thời gian quy định | **P1** |
| **TC_AUTH_004** | Làm mới Access Token (Token Refresh) thành công | Cookie Refresh Token còn hạn | 1. Gửi request `POST /api/web/auth/refresh` kèm cookie Refresh Token hợp lệ | Cookie: `refreshToken=xyz...` | - Trả về HTTP 200<br>- Trả về Access Token mới<br>- Thu hồi Refresh Token cũ và cấp Refresh Token mới (Refresh Token Rotation)<br>- Cập nhật DB MariaDB | **P1** |
| **TC_AUTH_005** | Refresh Token bị thu hồi (Blacklist check) | Refresh Token cũ đã bị xoay (rotated) | 1. Gửi lại request `POST /api/web/auth/refresh` bằng Refresh Token cũ đã dùng | Refresh Token cũ | - Trả về HTTP 401 Unauthorized<br>- Redis/MariaDB phát hiện token đã nằm trong blacklist/invalidated<br>- Hủy toàn bộ chuỗi phiên của user (Security Alert) | **P1** |
| **TC_AUTH_006** | Đăng xuất (Logout) | User đang đăng nhập | 1. Bấm nút Đăng xuất trên Web Admin<br>2. Kiểm tra Cookie & Redis | Session active | - Trả về HTTP 200<br>- Xóa Cookie `refreshToken`<br>- Đưa Refresh Token vào Redis blacklist<br>- Xóa session khỏi DB | **P2** |
| **TC_AUTH_007** | Phân quyền truy cập (RBAC Validation) | Tài khoản có Role `ROLE_VIEWER` | 1. Đăng nhập bằng `ROLE_VIEWER`<br>2. Cố gắng gọi API `DELETE /api/web/admins/1` | Bearer Token of Viewer | - Trả về HTTP 403 Forbidden<br>- Hệ thống chặn không cho xóa admin | **P2** |

---

#### MODULE 2: TOTP 2FA ENROLLMENT - QUY TRÌNH 3 PHA (ĐĂNG KÝ 2FA)

| Test Case ID | Tên kịch bản | Tiền điều kiện | Các bước thực hiện | Dữ liệu kiểm thử | Kết quả mong đợi | Ưu tiên |
|:---|:---|:---|:---|:---|:---|:---:|
| **TC_ENROLL_001** | **Pha 1:** Sinh Secret & Mã QR trên Web | Admin đăng nhập Web, chưa bật 2FA | 1. Gửi `POST /api/web/enroll/generate`<br>2. Kiểm tra Response payload | User Authenticated | - Trả về HTTP 200<br>- Trả về Chuỗi Secret Base32 (20 bytes / 32 chars)<br>- Trả về URL `otpauth://totp/...`<br>- Trả về ảnh QR Base32/PNG<br>- Trả về tham số `period=30`, `algorithm=SHA256` | **P1** |
| **TC_ENROLL_002** | **Pha 2:** Ghi lưu Secret mã hóa (Web Activation) | Đã xong Pha 1 | 1. Gửi `POST /api/web/enroll/activate`<br>2. Truy vấn DB MariaDB kiểm tra bảng `totp_credentials` | Secret, Period: 30, Alg: SHA256 | - Trả về HTTP 200 thành công<br>- MariaDB lưu `encrypted_secret` (AES-256-GCM)<br>- Giá trị `confirmed = 0 (false)`<br>- Giá trị `2fa_enabled = 0 (false)` | **P1** |
| **TC_ENROLL_003** | Mobile lấy thông số Đăng ký chờ (Fetch Pending) | Đã xong Pha 2 trên Web | 1. Mở App Mobile Flutter<br>2. Gọi `GET /api/mobile/enroll/pending` | Mobile User Authenticated | - Trả về HTTP 200<br>- Trả về đúng `secret`, `period`, `algorithm` đã activate ở Pha 2<br>- Backend giải mã đúng secret từ DB với AAD | **P1** |
| **TC_ENROLL_004** | **Pha 3:** Xác nhận TOTP từ Mobile & Kích hoạt 2FA thành công | Đã xong Pha 2 & Mobile có Pending Secret | 1. Mobile sinh mã 6 số TOTP từ Secret<br>2. Gọi `POST /api/mobile/enroll/confirm`<br>3. Kiểm tra MariaDB | Mã TOTP 6 chữ số hợp lệ theo time step | - Trả về HTTP 200 ("2FA Activated")<br>- Cập nhật DB MariaDB: `confirmed = 1 (true)`, `2fa_enabled = 1 (true)`<br>- Ghi nhận mã đã dùng vào Redis `used_totp_codes` | **P1** |
| **TC_ENROLL_005** | Pha 3 thất bại khi nhập sai mã TOTP | Đã xong Pha 2 | 1. Mobile gửi mã TOTP sai (vd: `000000`) tới `POST /api/mobile/enroll/confirm` | TOTP: `000000` | - Trả về HTTP 400 Bad Request / 401<br>- DB MariaDB vẫn giữ `confirmed = 0`<br>- 2FA chưa được kích hoạt | **P1** |
| **TC_ENROLL_006** | Hủy quy trình Đăng ký (Cancel Enrollment) | Đang ở Pha 1 hoặc Pha 2 (chưa confirm) | 1. Bấm nút Hủy Đăng ký trên Web (`POST /api/web/enroll/cancel`)<br>2. Kiểm tra DB MariaDB | Session Admin | - Trả về HTTP 200<br>- Xóa bản ghi credential chưa confirm khỏi MariaDB<br>- Reset trạng thái enrollment của admin | **P2** |
| **TC_ENROLL_007** | Kiểm tra trạng thái Đăng ký (Enrollment Status API) | Admin bất kỳ | 1. Gọi `GET /api/web/enroll/status` | Session Admin | - Trả về trạng thái chính xác: `{ confirmed: boolean, enabled: boolean }` | **P3** |

---

#### MODULE 3: TOTP VERIFICATION & REPLAY PROTECTION (XÁC THỰC 2FA)

| Test Case ID | Tên kịch bản | Tiền điều kiện | Các bước thực hiện | Dữ liệu kiểm thử | Kết quả mong đợi | Ưu tiên |
|:---|:---|:---|:---|:---|:---|:---:|
| **TC_VERIFY_001** | Xác thực 2FA thành công khi Đăng nhập | Account đã `confirmed = true` | 1. Nhập User/Pass đúng<br>2. Nhập mã TOTP 6 số đúng thời điểm trên Mobile App | User, Pass, TOTP code chuẩn | - Trả về HTTP 200<br>- Cấp JWT Access Token & Refresh Cookie<br>- Cho phép truy cập hệ thống | **P1** |
| **TC_VERIFY_002** | Chống phát lại mã TOTP (Replay Protection Test) | Vừa xác thực thành công mã `123456` ở TC_VERIFY_001 | 1. Dùng lại ngay mã `123456` vừa gửi trong cùng khung thời gian (30s) để gửi request khác | Mã TOTP: `123456` (đã dùng) | - Trả về HTTP 400/401 "Code already used"<br>- Redis chặn do key `used_totp_codes:{adminId}:123456` đã tồn tại với TTL = period | **P1** |
| **TC_VERIFY_003** | Xác thực thất bại với Mã TOTP đã hết hạn (Out of Time Window) | Mã TOTP sinh ra từ 2 chu kỳ trước (>60 giây) | 1. Sử dụng mã TOTP của chu kỳ trước đó để xác thực | Mã TOTP cũ | - Trả về HTTP 401 Unauthorized<br>- Thuật toán kiểm tra không chấp nhận mã nằm ngoài time window | **P1** |
| **TC_VERIFY_004** | Rate Limiting thử sai mã TOTP theo tài khoản | Account đã bật 2FA | 1. Gửi sai mã TOTP 10 lần liên tiếp cho 1 tài khoản trong vòng 1 giờ | TOTP sai 10 lần liên tiếp | - Lần thứ 11 trả về HTTP 429 Too Many Requests<br>- Redis lưu `rate_limit:totp_verify:{adminId}`<br>- Khóa tạm thời tính năng 2FA của tài khoản đó | **P1** |
| **TC_VERIFY_005** | Kiểm tra độ lệch thời gian (Clock Skew Tolerance) | Máy chủ backend lệch đồng hồ ±15s so với Mobile | 1. Giả lập đồng hồ lệch ±15 giây giữa Backend và Mobile<br>2. Gửi mã TOTP | Time skew: ±15s | - Xác thực vẫn thành công nếu nằm trong cửa sổ cho phép (Tolerance window ±1 period/step) | **P2** |
| **TC_VERIFY_006** | Kiểm tra Constant-Time Comparison | Backend đang chạy `TotpVerifier.java` | 1. Kiểm tra mã nguồn và đo thời gian phản hồi giữa mã đúng chữ số đầu và sai chữ số đầu | Timings attack payload | - Thời gian xử lý so sánh mã TOTP là đồng nhất (Constant-time string comparison) để chống Side-channel timing attack | **P1** |

---

#### MODULE 4: MOBILE AUTHENTICATOR APP (ỨNG DỤNG FLUTTER MOBILE)

| Test Case ID | Tên kịch bản | Tiền điều kiện | Các bước thực hiện | Dữ liệu kiểm thử | Kết quả mong đợi | Ưu tiên |
|:---|:---|:---|:---|:---|:---|:---:|
| **TC_MOB_001** | Quét mã QR thành công (Scan QR) | App Mobile được cấp quyền Camera | 1. Mở App Flutter -> Chọn Quét QR<br>2. Đưa camera vào mã QR tạo từ Web Admin | Mã QR chuẩn RFC 6238 | - App giải mã thành công URI `otpauth://`<br>- Trích xuất đúng Account, Issuer, Secret, Period, Algorithm<br>- Thêm tài khoản vào danh sách | **P1** |
| **TC_MOB_002** | Nhập Secret thủ công (Manual Input) | Đã có chuỗi Secret mã hóa Base32 | 1. Chọn "Nhập thủ công"<br>2. Nhập tên tài khoản & Secret Base32 hợp lệ<br>3. Bấm Lưu | Secret: `JBSWY3DPEHPK3PXP` | - Lưu tài khoản thành công<br>- Hiển thị mã TOTP đếm ngược chuẩn xác | **P1** |
| **TC_MOB_003** | Đếm ngược Timer & Tự động đổi mã TOTP | Tài khoản đã lưu trong App | 1. Quan sát màn hình danh sách mã TOTP | Period: 30s | - Vòng tròn/Thanh đếm ngược chạy từ 30s về 0s<br>- Khi về 0s, mã TOTP tự đổi sang 6 chữ số mới mà không bị giật lag | **P2** |
| **TC_MOB_004** | Hỗ trợ thuật toán đa dạng (SHA1, SHA256, SHA512) | Các secret cấu hình thuật toán khác nhau | 1. Thêm 3 tài khoản với SHA1, SHA256, SHA512<br>2. Đối chiếu mã tạo ra với chuẩn thư viện mẫu | SHA1 / SHA256 / SHA512 | - App sinh đúng mã 6 chữ số tương ứng cho cả 3 thuật toán | **P2** |
| **TC_MOB_005** | Quản lý nhiều tài khoản (Multi-Account CRUD) | App có >= 3 tài khoản | 1. Thêm/Sửa tên/Xóa tài khoản trên App Mobile | 3 Accounts | - Xóa tài khoản thành công khỏi bộ nhớ máy<br>- Không làm ảnh hưởng mã của các tài khoản khác | **P3** |
| **TC_MOB_006** | Lưu trữ mã hóa tại thiết bị (Encrypted Local Storage) | App đã lưu tài khoản | 1. Kiểm tra dữ liệu lưu trên Shared Preferences / SQLite của thiết bị | Local Storage File | - Secret được mã hóa an toàn bằng AES-GCM (Flutter Secure Storage / Encrypted SharedPreferences)<br>- Không xuất hiện Plaintext Secret trong file storage | **P1** |
| **TC_MOB_007** | Hoạt động Offline (Offline Mode Test) | Thiết bị di động tắt Wifi/4G | 1. Tắt toàn bộ kết nối mạng trên thiết bị<br>2. Mở App Authenticator | Offline State | - App vẫn sinh mã TOTP chính xác theo thời gian thực của thiết bị | **P1** |

---

#### MODULE 5: WEB ADMIN MANAGEMENT (QUẢN TRỊ ADMIN PANEL VUE)

| Test Case ID | Tên kịch bản | Tiền điều kiện | Các bước thực hiện | Dữ liệu kiểm thử | Kết quả mong đợi | Ưu tiên |
|:---|:---|:---|:---|:---|:---|:---:|
| **TC_ADM_001** | Xem danh sách Admin & Trạng thái 2FA | Super Admin đăng nhập | 1. Vào trang Quản lý Admin (`/admins`)<br>2. Quan sát cột Trạng thái 2FA | Admin Session | - Hỗ trợ phân trang, tìm kiếm<br>- Hiển thị rõ cột 2FA Status: `Đã kích hoạt` (Xanh) / `Chưa kích hoạt` (Xám) | **P2** |
| **TC_ADM_002** | Tạo tài khoản Admin mới | Super Admin | 1. Nhấp "Tạo mới Admin"<br>2. Nhập thông tin & gán Role<br>3. Bấm Lưu | Username, Password, Role: ADMIN | - Trả về HTTP 201 Created<br>- Mật khẩu được mã hóa BCrypt trong MariaDB<br>- Tài khoản mới xuất hiện trong danh sách | **P2** |
| **TC_ADM_003** | Cập nhật thông tin & Thay đổi Role | Super Admin | 1. Sửa role của Admin B từ `ROLE_USER` sang `ROLE_ADMIN` | Target Admin ID: 2 | - Trả về HTTP 200<br>- Quyền mới có hiệu lực ở lần request tiếp theo của Admin B | **P2** |
| **TC_ADM_004** | Vô hiệu hóa (Disable) tài khoản Admin | Super Admin | 1. Đổi trạng thái Admin C sang `Disabled`<br>2. Dùng Admin C để gọi API | Target Admin ID: 3 | - Admin C bị đăng xuất lập tức<br>- Mọi request dùng token cũ của Admin C bị chặn (HTTP 401/403) | **P1** |
| **TC_ADM_005** | Reset 2FA cho Admin từ xa (Admin-initiated 2FA Reset) | Super Admin | 1. Chọn Admin D -> Bấm "Reset 2FA"<br>2. Xác nhận hành động | Target Admin ID: 4 | - Trả về HTTP 200 thành công<br>- Xóa bản ghi `totp_credentials` của Admin D trong MariaDB<br>- Trạng thái 2FA của Admin D chuyển về `Chưa kích hoạt`<br>- Yêu cầu Admin D đăng ký lại 2FA ở lần đăng nhập tới | **P1** |

---

#### MODULE 6: KIỂM THỬ BẢO MẬT & MÃ HÓA (SECURITY & CRYPTO TESTING)

| Test Case ID | Tên kịch bản | Tiền điều kiện | Các bước thực hiện | Dữ liệu kiểm thử | Kết quả mong đợi | Ưu tiên |
|:---|:---|:---|:---|:---|:---|:---:|
| **TC_SEC_001** | **Mã hóa DB:** Kiểm tra AES-256-GCM + HKDF | Đã đăng ký 2FA thành công | 1. Truy vấn trực tiếp MariaDB:<br>`SELECT encrypted_secret FROM totp_credentials;` | MariaDB CLI / DBeaver | - Giá trị `encrypted_secret` là chuỗi Binary/Base64 đã mã hóa<br>- Không thể đọc trực tiếp plaintext secret<br>- Có chứa phiên bản key header & IV/GCM Tag | **P1** |
| **TC_SEC_002** | **Rò rỉ Secret:** Kiểm tra Log hệ thống & API Response | Thực hiện đăng ký 2FA | 1. Kiểm tra Log Spring Boot (`./build-containers.sh logs`) và Web network tab | Log files & Response json | - Không chứa Plaintext Secret trong các câu log của Spring Boot<br>- Không trả plaintext secret về Web Admin ngoại trừ lúc sinh QR (Pha 1) | **P1** |
| **TC_SEC_003** | **AAD Binding:** Chống đánh tráo Ciphertext giữa các User | Ciphertext của Admin A | 1. Copy `encrypted_secret` của Admin A gán cho Admin B trong DB MariaDB<br>2. Dùng Admin B xác thực TOTP | Cross-user ciphertext | - Backend giải mã thất bại do sai AAD (`totp:{adminId}:v{version}`)<br>- Trả về lỗi Mã hóa / Exception, ngăn chặn tấn công đánh tráo dữ liệu mã hóa | **P1** |
| **TC_SEC_004** | **Key Rotation:** Kiểm tra xoay Master Key V2 | Hệ thống nâng cấp `TOTP_MASTER_KEY_V2` mới | 1. Cập nhật `TOTP_MASTER_KEY_V2` mới trong `.env`<br>2. Khởi động lại service & xác thực TOTP tài khoản cũ | Env Master Key V2 | - Hệ thống vẫn giải mã được credential cũ (nhờ giữ key V1 cũ trong memory/config)<br>- Tự động re-encrypt sang key V2 mới khi ghi lại | **P1** |
| **TC_SEC_005** | Tấn công sửa đổi JWT (JWT Tampering & Alg None) | Có Access Token hợp lệ | 1. Thay đổi header JWT sang `{"alg": "none"}` hoặc sửa payload user_id<br>2. Gửi request API | Modified JWT Payload | - Trả về HTTP 401 Unauthorized<br>- Spring Security JwtFilter từ chối token bị sửa đổi hoặc thiếu chữ ký hợp lệ | **P1** |
| **TC_SEC_006** | Kiểm tra XSS & Content-Security-Policy (CSP) | Trang Web Admin Vue | 1. Thêm tên Admin chứa script: `<script>alert(1)</script>`<br>2. Xem danh sách Admin trên giao diện | XSS Payload | - Vue 3 tự động encode HTML entities<br>- Nginx trả về header `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`<br>- Không thực thi script | **P2** |
| **TC_SEC_007** | Kiểm tra cấu hình Cookie bảo mật | Đăng nhập thành công | 1. Kiểm tra Response Header `Set-Cookie` của `refreshToken` | Chrome DevTools Network | - Cookie chứa thuộc tính `HttpOnly`<br>- Cookie chứa `SameSite=Strict`<br>- Không thể đọc cookie bằng Javascript (`document.cookie`) | **P1** |

---

#### MODULE 7: KIỂM THỬ HẠ TẦNG & TÍNH SẴN SÀNG (INFRASTRUCTURE & RELIABILITY)

| Test Case ID | Tên kịch bản | Tiền điều kiện | Các bước thực hiện | Dữ liệu kiểm thử | Kết quả mong đợi | Ưu tiên |
|:---|:---|:---|:---|:---|:---|:---:|
| **TC_INF_001** | Khởi động lại Container Backend | Cả 5 container đang chạy | 1. Chạy `docker restart totp_backend`<br>2. Gửi request tới API | Command CLI | - Container backend tự động khôi phục và phục vụ request sau vài giây<br>- Dữ liệu session trong Redis & DB vẫn toàn vẹn | **P2** |
| **TC_INF_002** | Tính bền vững dữ liệu (Data Persistence Volume) | Đã có tài khoản & 2FA trong DB | 1. Chạy `./build-containers.sh down`<br>2. Chạy lại `./build-containers.sh up`<br>3. Đăng nhập lại | Docker restart | - Mọi dữ liệu MariaDB (`mariadb_data`) & Redis (`redis_data`) không bị mất<br>- Người dùng vẫn đăng nhập và dùng 2FA bình thường | **P1** |
| **TC_INF_003** | Khôi phục khi Redis bị sự cố | Redis container bị sập | 1. Dừng container Redis (`docker stop totp_redis`)<br>2. Gửi request API | Redis stop | - Backend ghi log lỗi kết nối Redis<br>- Hệ thống không bị crash fatal toàn bộ (Graceful degradation)<br>- Khi bật lại Redis (`docker start totp_redis`), hệ thống tự kết nối lại thành công | **P2** |
| **TC_INF_004** | Kiểm tra Cô lập Mạng Docker (`totp-net`) | Các container đang chạy | 1. Thử truy cập trực tiếp MariaDB/Redis từ ngoài host qua IP container nội bộ | Docker Network | - Các port MariaDB/Redis nội bộ (3306, 6379) không bị lộ trực tiếp ra ngoài trừ port map cấu hình trong compose (`3307`, `6380`) | **P2** |
| **TC_INF_005** | Tự động sinh file `.env` an toàn (`build-containers.sh init`) | Chưa có file `.env` | 1. Chạy `./build-containers.sh init`<br>2. Kiểm tra nội dung & quyền file `.env` | Script Init | - Sinh ra các mật khẩu MariaDB, Redis, TOTP Master Key V2, JWT Secret ngẫu nhiên đạt độ dài 32+ bytes Base64<br>- Phân quyền file chuẩn `chmod 600` | **P1** |

---

### 4. QUY TRÌNH QUẢN LÝ LỖI (DEFECT MANAGEMENT PROCESS)

#### 4.1 Mẫu báo cáo lỗi chuẩn (Defect Report Template)
Khi phát hiện lỗi trong quá trình kiểm thử, QA/QC cần tạo Bug Ticket với đầy đủ thông tin:
```markdown
* Bug ID: BUG_TOTP_XXX
* Title: [Module] Tóm tắt ngắn gọn lỗi
* Severity: P1-Critical / P2-High / P3-Medium / P4-Low
* Environment: Chrome v120 / Android Emulator API 34 / Docker Linux
* Prerequisites: Tiền điều kiện để bị lỗi
* Steps to Reproduce:
  1. Step 1...
  2. Step 2...
* Expected Result: Kết quả mong đợi chuẩn
* Actual Result: Kết quả thực tế bị lỗi (kèm hình ảnh / log response API)
* Logs: Output log Spring Boot hoặc Docker container nếu có
```

#### 4.2 Tiêu chuẩn nghiệm thu (Acceptance Criteria / Definition of Done)
1. **100% Kịch bản P1 & P2** phải PASS hoàn toàn.
2. Không còn bất kỳ lỗ hổng bảo mật P1/P2 nào liên quan đến rò rỉ secret TOTP hoặc bypass authentication.
3. Toàn bộ mã hóa AES-256-GCM + HKDF hoạt động chính xác với AAD binding.
4. Tài liệu kiểm thử và kết quả Test Run được lưu trữ và nghiệm thu bởi Trưởng nhóm QA (QA Lead).

---
*Tài liệu được biên soạn bởi Chuyên gia QA/QC - Hệ thống TOTP 2FA Authentication.*
