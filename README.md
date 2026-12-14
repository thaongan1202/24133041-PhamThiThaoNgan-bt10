# BÀI TẬP TUẦN 10: XÁC THỰC & PHÂN QUYỀN JWT VỚI NIMBUS JOSE + JWT VÀ QUẢN LÝ TOKEN TRONG DATABASE

- **Họ và tên:** Phạm Thị Thảo Ngân
- **Mã số sinh viên (MSSV):** 24133041
- **Email:** phamthithaongan1226@gmail.com
- **Môn học:** Lập trình Web (WEBPR330479) — HCMUTE
- **Kho lưu trữ GitHub:** [https://github.com/thaongan1202/24133041-PhamThiThaoNgan-bt10.git](https://github.com/thaongan1202/24133041-PhamThiThaoNgan-bt10.git)

---

## 1. Mục tiêu bài tập & Các yêu cầu đã hoàn thành

Dự án hoàn thành **đầy đủ cả 3 yêu cầu** từ bài giảng `04_JWT.pdf` (trang 15 – 34) và đề bài trên UTEX LMS:

1. **Làm bài tập ví dụ trong bài giảng `04_JWT.pdf` (Spring Boot 3 – Security 6):**
   - Entity `User` implements `UserDetails`, mật khẩu mã hóa `BCryptPasswordEncoder`, DTO `UserResponse` ẩn trường mật khẩu.
   - Cấu hình `ApplicationConfiguration`, `SecurityConfiguration` (`SessionCreationPolicy.STATELESS`, CORS, `HandlerExceptionResolver`).
   - `JwtAuthenticationFilter` trích xuất `Authorization: Bearer <token>` và đặt xác thực vào `SecurityContextHolder`.
   - `GlobalExceptionHandler` chuẩn hóa lỗi bằng `ProblemDetail` (RFC 7807) cho `401`, `403`, `400`, `409`, `500`.
   - Giao diện Thymeleaf + Bootstrap 5 + jQuery AJAX (`login.html`, `profile.html`, `mainjs.js`).
2. **Sử dụng thư viện Nimbus JOSE + JWT thay thế JJWT (`io.jsonwebtoken`):**
   - Dùng `com.nimbusds:nimbus-jose-jwt` (`JWTClaimsSet.Builder`, `JWSHeader`, `SignedJWT`, `MACSigner`, `MACVerifier`).
   - Kiểm tra đầy đủ thuật toán `HS256`, chữ ký HMAC, `exp`, `nbf`, `sub`, `jti` và claim `token_type` (`ACCESS` / `REFRESH`).
3. **Bổ sung chức năng quản lý token (`refresh token`, `revoke token`) trong database:**
   - Bảng `tokens` trong MySQL (`Token` entity + `TokenRepository` + `TokenService`) lưu cả Access Token và Refresh Token kèm `jti`, `token_type`, `revoked`, `expired`, `expires_at`, `revoked_at`, `user_id`.
   - **Refresh Token Rotation (`POST /auth/refresh-token`):** Xác thực Refresh Token bằng Nimbus + kiểm tra trạng thái trong DB, thu hồi Refresh Token cũ và cấp cặp Access/Refresh Token mới.
   - **Revoke Token (`POST /auth/revoke`, `POST /auth/revoke-all`, `POST /auth/logout`):** Cho phép thu hồi từng token cụ thể, thu hồi toàn bộ token của user hoặc thu hồi phiên khi đăng xuất.
   - **Kiểm tra thu hồi thời gian thực trong `JwtAuthenticationFilter`:** Mọi request dùng Access Token đã bị thu hồi trong DB đều bị từ chối với HTTP `401 Unauthorized`.

---

## 2. Yêu cầu môi trường (Prerequisites)

- **Java Development Kit (JDK):** Java 21 trở lên.
- **MySQL Server:** Phiên bản 8.0+ đang chạy tại `localhost:3306` (cho chế độ chạy thực tế; kiểm thử tự động dùng H2 in-memory tương thích MySQL).
- **Maven Wrapper:** Đã kèm sẵn `./mvnw` (macOS/Linux) và `mvnw.cmd` (Windows).

---

## 3. Hướng dẫn cài đặt và khởi chạy

### Bước 1: Clone repository
```bash
git clone https://github.com/thaongan1202/24133041-PhamThiThaoNgan-bt10.git
cd 24133041-PhamThiThaoNgan-bt10
```

### Bước 2: Khởi tạo Database & file `.env`
- Import file [database/schema.sql](database/schema.sql) vào MySQL (tạo database `tuan10_jwt_nimbus` với 2 bảng `users` và `tokens`).
- Sao chép `.env.example` thành `.env` và cập nhật `DB_USERNAME` / `DB_PASSWORD`:
```bash
cp .env.example .env
```

### Bước 3: Khởi chạy ứng dụng
- **Trên macOS / Linux:**
```bash
chmod +x mvnw setup.sh run.sh
./run.sh
```
- **Trên Windows (PowerShell):**
```powershell
powershell -ExecutionPolicy Bypass -File .\setup.ps1
powershell -ExecutionPolicy Bypass -File .\run.ps1
```
- Truy cập giao diện tại: **`http://localhost:8005/login`**

---

## 4. Danh sách REST API & Giao diện

File Postman collection có sẵn tại: [postman/JWT_Nimbus.postman_collection.json](postman/JWT_Nimbus.postman_collection.json).

| STT | Phương thức | Đường dẫn | Quyền truy cập | Mô tả |
| :---: | :---: | :--- | :---: | :--- |
| 1 | `POST` | `/auth/signup` | Public | Đăng ký tài khoản mới (`fullName`, `email`, `password`) |
| 2 | `POST` | `/auth/login` | Public | Đăng nhập, lưu Access & Refresh Token vào DB, trả về cặp token |
| 3 | `POST` | `/auth/refresh-token` | Public | Đổi Refresh Token lấy cặp token mới (thu hồi Refresh Token cũ) |
| 4 | `POST` | `/auth/revoke` | Bearer Token | Thu hồi một token (`token`, `tokenId`, hoặc Bearer token hiện tại) |
| 5 | `POST` | `/auth/revoke-all` | Bearer Token | Thu hồi toàn bộ token đang hoạt động của user hiện tại |
| 6 | `POST` | `/auth/logout` | Bearer Token | Đăng xuất và thu hồi token phiên hiện tại trong DB |
| 7 | `GET` | `/auth/tokens` | Bearer Token | Xem danh sách token (Active / Revoked / Expired) của user trong DB |
| 8 | `GET` | `/users/me` | Bearer Token | Lấy thông tin người dùng đang xác thực |
| 9 | `GET` | `/users` | Bearer Token | Lấy danh sách toàn bộ người dùng |
| 10 | `GET` | `/login` | Public | Giao diện HTML đăng nhập & đăng ký |
| 11 | `GET` | `/user/profile` | Public HTML | Giao diện HTML hồ sơ, bảng người dùng & quản lý token DB |

---

## 5. Chạy bộ kiểm thử tự động

```bash
./mvnw test
```
Bộ kiểm thử [JwtFlowIntegrationTest.java](src/test/java/vn/iotstar/JwtFlowIntegrationTest.java) bao phủ:
- Đăng ký, mã hóa BCrypt, đăng nhập sinh cặp Access/Refresh Token bằng Nimbus và lưu vào DB.
- Gọi `/users/me`, `/users`, `/auth/tokens` với Bearer token (không tạo `JSESSIONID`).
- Refresh Token Rotation: cấp token mới, chặn sử dụng lại Refresh Token cũ (`401`).
- Không cho phép dùng Refresh Token làm Bearer Access Token (`401`).
- Thu hồi token (`POST /auth/revoke`, `POST /auth/revoke-all`, `POST /auth/logout`) và kiểm tra token bị thu hồi lập tức bị chặn với `401`.
- Xử lý lỗi `400`, `401`, `403`, `409` chuẩn `ProblemDetail` và kiểm tra view `/login`, `/user/profile`.

---

## 6. Đối chiếu nội dung bài giảng `04_JWT.pdf`

| Slide | Nội dung bài giảng | Hiện thực trong dự án |
| :---: | :--- | :--- |
| **15** | Dependencies | `pom.xml`: Spring Boot 3.5.8 + Security 6 + `com.nimbusds:nimbus-jose-jwt` |
| **16** | Entity `User` | `vn.iotstar.entity.User` (+ `Token`, `TokenType` cho quản lý DB) |
| **17** | Models DTO | `RegisterUserModel`, `LoginUserModel`, `LoginResponse`, `UserResponse`, `RefreshTokenRequest`, `RevokeTokenRequest`, `TokenInfoResponse` |
| **18–19** | Repository & Services | `UserRepository`, `TokenRepository`, `UserService`, `AuthenticationService`, `TokenService` |
| **20–21** | `JwtService` & cấu hình | `JwtService` sử dụng Nimbus `JWTClaimsSet`, `SignedJWT`, `MACSigner`, `MACVerifier` |
| **22** | `ApplicationConfiguration` | `UserDetailsService`, `BCryptPasswordEncoder`, `DaoAuthenticationProvider`, `AuthenticationManager` |
| **23** | `JwtAuthenticationFilter` | Kiểm tra Nimbus JWT + trạng thái `revoked`/`expired` trong DB |
| **24–25** | `SecurityConfiguration` | Stateless filter chain + CORS `localhost:8005` + exception delegation |
| **26–27** | REST Controllers | `AuthenticationController`, `UserController`, `AuthController` |
| **30–31** | `GlobalExceptionHandler` | `@RestControllerAdvice` trả về `ProblemDetail` |
| **32–34** | Giao diện AJAX | `login.html`, `profile.html`, `mainjs.js` |
