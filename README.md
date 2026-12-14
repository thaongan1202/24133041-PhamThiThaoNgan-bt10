# Bài tập Tuần 10 - JWT với Nimbus JOSE + JWT

- **Sinh viên:** Phạm Thị Thảo Ngân
- **MSSV:** 24133041
- **Môn học:** Lập trình Web (WEBPR330479)
- **GitHub:** https://github.com/thaongan1202/24133041-PhamThiThaoNgan-bt10.git

## Nội dung thực hiện
- Triển khai bài tập mẫu JWT trên Spring Boot 3 - Security 6 (`04_JWT.pdf`).
- Thay thế thư viện JJWT bằng **Nimbus JOSE + JWT** (`com.nimbusds:nimbus-jose-jwt`).
- Bổ sung quản lý token trong MySQL (bảng `tokens`): lưu access token, refresh token, hỗ trợ refresh token rotation và thu hồi token (`revoke`, `logout`).
- Giao diện Thymeleaf + jQuery AJAX (`/login`, `/user/profile`) và bộ collection Postman.

## Cấu hình và chạy dự án
1. Chạy script SQL trong `database/schema.sql` để tạo database `tuan10_jwt_nimbus` (`users`, `tokens`).
2. Tạo file `.env` từ mẫu `.env.example` và điền thông tin MySQL (`DB_USERNAME`, `DB_PASSWORD`).
3. Chạy ứng dụng:
   - macOS / Linux: `./mvnw spring-boot:run`
   - Windows: `.\mvnw.cmd spring-boot:run`
4. Truy cập: `http://localhost:8005/login`

## API chính
- `POST /auth/signup` - Đăng ký tài khoản
- `POST /auth/login` - Đăng nhập, trả về access token và refresh token
- `POST /auth/refresh-token` - Làm mới token (thu hồi refresh token cũ trong DB)
- `POST /auth/revoke` - Thu hồi một token cụ thể hoặc token hiện tại
- `POST /auth/revoke-all` - Thu hồi toàn bộ token của user
- `POST /auth/logout` - Đăng xuất và thu hồi token phiên hiện tại
- `GET /auth/tokens` - Danh sách token của user trong DB
- `GET /users/me` - Thông tin user đang đăng nhập
- `GET /users` - Danh sách người dùng

## Chạy test
```bash
./mvnw test
```
