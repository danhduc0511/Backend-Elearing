# EduZone E-Learning – Backend

REST API cho nền tảng học trực tuyến EduZone, phục vụ ba vai trò: học viên, giảng viên và quản trị viên.

Frontend: [Fe-Elearing](https://github.com/danhduc0511/Fe-Elearing)

## Chức năng

- **Tài khoản:** đăng ký, đăng nhập bằng JWT, đặt lại mật khẩu bằng OTP qua email.
- **Khóa học:** danh mục, chương, bài học, tài liệu, ghi chú, tiến độ, đánh giá, thông báo của khóa.
- **Bài tập:** trắc nghiệm, tự luận (AI chấm), lập trình (chạy code bằng Piston); ngân hàng câu hỏi nhập từ Excel.
- **Tự học:** mục tiêu học và ôn tập cho học viên.
- **Cộng đồng:** bài thảo luận, bình luận, hashtag, upvote, lưu bài.
- **Bài viết:** bài kiến thức của giảng viên.
- **Trợ lý AI:** gợi ý khóa học cho học viên.
- **Thanh toán:** chuyển khoản qua SePay, tự cấp quyền học khi nhận tiền.
- **Thông báo:** trong ứng dụng và qua email.
- **Quản trị:** người dùng, duyệt khóa học, danh mục, đánh giá, nhật ký, thống kê, doanh thu.

## Công nghệ

| Thành phần | Sử dụng |
|---|---|
| Nền tảng | Java 21, Spring Boot 4.1, Maven Wrapper |
| Dữ liệu | PostgreSQL 17, Spring Data JPA, Flyway |
| Bảo mật | Spring Security, JWT (HS512) |
| Cache, giới hạn request | Redis 7 |
| Hàng đợi | RabbitMQ |
| Email | Spring Mail, Thymeleaf; Mailpit khi phát triển |
| AI | Spring AI, API tương thích OpenAI (mặc định Groq) |
| Lưu file | Cloudinary |
| Chạy code | Piston |
| Giám sát | Actuator, Micrometer, Prometheus, Grafana |
| Tài liệu API | springdoc OpenAPI (Swagger UI) |

## Cài đặt

### 1. Yêu cầu

- JDK 21
- Docker Desktop
- Tài khoản Cloudinary và API key của một nhà cung cấp AI tương thích OpenAI

### 2. Tạo file `.env`

Tạo `.env` ở thư mục gốc. Không commit file này.

```dotenv
# JWT
JWT_SECRET=chuoi-ngau-nhien-toi-thieu-64-ky-tu
JWT_ACCESS_TOKEN_EXPIRATION=3600
JWT_REFRESH_TOKEN_EXPIRATION=14

# RabbitMQ
RABBITMQ_USERNAME=elearning
RABBITMQ_PASSWORD=dat-mat-khau-cua-ban

# Cloudinary
CLOUDINARY_CLOUD_NAME=
CLOUDINARY_API_KEY=
CLOUDINARY_API_SECRET=

# AI
AI_API_KEY=
```

`JWT_ACCESS_TOKEN_EXPIRATION` tính bằng giây, `JWT_REFRESH_TOKEN_EXPIRATION` tính bằng ngày.

Biến tùy chọn:

| Biến | Mặc định | Ghi chú |
|---|---|---|
| `AI_BASE_URL` | `https://api.groq.com/openai/v1` | |
| `AI_MODEL` | `openai/gpt-oss-120b` | Cần hỗ trợ `response_format: json_schema` |
| `JWT_REFRESH_COOKIE_SECURE` | `false` | Đặt `true` khi chạy HTTPS |
| `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD` | Khớp Docker Compose | |
| `RABBITMQ_HOST`, `RABBITMQ_PORT` | `localhost`, `5672` | |
| `MAIL_HOST`, `MAIL_PORT` | `localhost`, `1025` | Mặc định gửi vào Mailpit |
| `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM` | | Dùng khi gửi qua SMTP thật |
| `MAIL_SMTP_AUTH`, `MAIL_SMTP_STARTTLS` | `false` | Gmail cần cả hai là `true` |
| `SEPAY_API_KEY`, `SEPAY_BANK_ACCOUNT`, `SEPAY_BANK_CODE`, `SEPAY_ACCOUNT_NAME` | | Cần khi dùng thanh toán |
| `CODE_RUNNER_URL` | `http://localhost:2000` | Địa chỉ Piston |
| `FRONTEND_URL` | `http://localhost:5173` | Dùng cho link trong email |
| `SUPPORT_EMAIL` | `support@eduzone.local` | |

### 3. Chạy các dịch vụ

```powershell
docker compose up -d
```

| Dịch vụ | Cổng | Giao diện |
|---|---|---|
| PostgreSQL | 5432 | |
| Redis | 6379 | |
| RabbitMQ | 5672 | http://localhost:15672 |
| Mailpit | 1025 | http://localhost:8025 |

Tài khoản PostgreSQL cho môi trường dev nằm trong `docker-compose.yaml` và `application-dev.yaml`; đổi thì phải sửa cả hai.

### 4. Tạo bảng dữ liệu

Flyway tạo bảng khi ứng dụng khởi động, từ các file trong `src/main/resources/db/migration`.

> Các file migration không có trên GitHub. Hãy xin nhóm phát triển và chép vào đúng thư mục trên trước khi chạy; thiếu chúng, ứng dụng sẽ không khởi động được với database trống.

### 5. Chạy ứng dụng

```powershell
./mvnw spring-boot:run "-Dspring-boot.run.jvmArguments=-Duser.timezone=Asia/Ho_Chi_Minh"
```

- API: http://localhost:8080/api/v1
- Swagger UI: http://localhost:8080/swagger-ui.html

Nếu cổng 8080 đang bận, đặt biến môi trường `SERVER_PORT` trước khi chạy.

### 6. Bật bài tập lập trình (tùy chọn)

```powershell
docker compose -f docker-compose.piston.yml up -d
```

Lần đầu cần cài ngôn ngữ cho Piston:

```powershell
$packages = @{ gcc = "10.2.0"; java = "15.0.2"; python = "3.12.0"; node = "20.11.1"; sqlite3 = "3.36.0" }
foreach ($name in $packages.Keys) {
    $body = @{ language = $name; version = $packages[$name] } | ConvertTo-Json
    Invoke-RestMethod -Method Post -Uri http://localhost:2000/api/v2/packages -ContentType application/json -Body $body -TimeoutSec 900
}
```

Phiên bản phải khớp `code-runner.languages` trong `application.yaml`.

### 7. Bật giám sát (tùy chọn)

Thêm vào `.env`:

```dotenv
METRICS_PASSWORD=dat-mat-khau-cua-ban
GRAFANA_ADMIN_PASSWORD=dat-mat-khau-cua-ban
# Cổng backend đang chạy, mặc định 8080
BACKEND_PORT=8080
```

Khởi động lại backend để nhận `METRICS_PASSWORD`, rồi chạy:

```powershell
docker compose -f docker-compose.monitoring.yml up -d
```

- Grafana: http://localhost:3001, tài khoản `admin`, mở sẵn dashboard "Backend eLearning".
- Prometheus: http://localhost:9090, trạng thái kết nối ở mục Status → Target health.
- Backend xuất metric tại `/actuator/prometheus`, chỉ tài khoản `METRICS_USERNAME` (mặc định `prometheus`) đọc được. Chưa đặt `METRICS_PASSWORD` thì mọi request nhận 401.
- Đổi `BACKEND_PORT` hoặc `METRICS_PASSWORD` thì chạy lại lệnh trên kèm `--force-recreate`.
- `GRAFANA_ADMIN_PASSWORD` chỉ có tác dụng ở lần chạy đầu; sau đó đổi mật khẩu trong Grafana.

## Dùng API

1. Đăng ký bằng `POST /api/v1/users/create`, đăng nhập bằng `POST /api/v1/auth/login`.
2. Gửi access token trong header `Authorization: Bearer <token>`.
3. Khi token hết hạn, gọi `POST /api/v1/auth/refresh`; refresh token nằm trong cookie HttpOnly.

- `/api/v1/admin/**` chỉ dành cho `ADMIN`; `/api/v1/self-study/**` và trợ lý AI chỉ dành cho `STUDENT`.
- Gọi quá nhanh sẽ nhận mã 429 kèm header `Retry-After`.
- CORS cho phép `http://localhost:3000` và `http://localhost:5173`; thêm địa chỉ khác trong `SecurityConfig`.
- Webhook SePay: `POST /api/v1/payments/sepay/webhook`, xác thực bằng header `Authorization: Apikey <SEPAY_API_KEY>`.

## Kiểm thử và đóng gói

```powershell
./mvnw test
./mvnw test "-Dtest=ChapterControllerTest"
./mvnw clean package
```

## Cấu trúc mã nguồn

Mã nguồn chia theo tính năng trong `src/main/java/vn/elearning/backend_elearing`:

| Package | Nội dung |
|---|---|
| `auth`, `user`, `security` | Đăng nhập, tài khoản, phân quyền |
| `course`, `document` | Khóa học, bài học, tài liệu |
| `exercises`, `coderunner` | Bài tập, ngân hàng câu hỏi, chạy code |
| `selfstudy` | Tự học |
| `community`, `blog` | Thảo luận, bài viết |
| `ai` | Chấm tự luận, trợ lý tìm khóa học |
| `payments`, `notification` | Thanh toán, thông báo |
| `admin`, `analytics`, `audit` | Quản trị, thống kê, nhật ký |
| `ratelimit`, `config`, `comon` | Giới hạn request, cấu hình, phần dùng chung |

Luồng xử lý chung: `Controller → Service → Repository`. Khi đổi entity, thêm file migration mới, không sửa file đã chạy.
