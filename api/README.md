# change AVT liqi — API & Web UI

Bản **REST API + giao diện Web** dùng trực tiếp lõi Rust **`garena-avatar-core`**, giống **100%** bản Android APK:

- Cùng giao thức đăng nhập GXX + `vendor/sign_cos.wasm` (sandbox `wasmi`).
- Cùng **allowlist cứng 3 domain Garena** (`mconnect.gxx.garenanow.com`, `f.gxx.garenanow.com`, `captcha.garena.com`).
- Cùng thuật toán xử lý ảnh siêu nét: **cắt 1 lượt từ ảnh gốc → `Lanczos3` → `unsharpen(0.50, 3)` → lossless PNG 512×512** (hỗ trợ cả chế độ **Lấp đầy** lẫn **Vừa khung nền mờ**).
- Cùng luồng **Intro `DUVANSI` WebGL → Đăng nhập → Đổi ảnh (cắt/zoom/xoay) → Menu (Sáng cobalt / Tối đỏ đô, Donate VietQR Techcombank `9991462006`, Facebook `dusi146`)**.
- **Không lưu / không log** mật khẩu trên server.

## Chạy nhanh

Tải file thực thi ở mục Releases (`change-AVT-liqi-api-windows-x86_64.zip` hoặc `change-AVT-liqi-api-linux-x86_64.tar.gz`), giải nén và chạy:

```bash
# Linux / macOS
PORT=8080 ./change-avt-liqi-api

# Windows (PowerShell)
$env:PORT=8080; .\change-avt-liqi-api.exe
```

Sau đó mở trình duyệt tại **`http://localhost:8080/`** để dùng giao diện giống hệt APK, hoặc gọi trực tiếp các REST endpoints bên dưới.

## Chạy bằng Docker

```bash
docker build -f api/Dockerfile -t change-avt-liqi-api .
docker run --rm -p 8080:8080 change-avt-liqi-api
```

## REST Endpoints

| Method | Path | Mô tả |
| --- | --- | --- |
| `GET` | `/` | Giao diện Web Liquid Glass giống 100% APK |
| `GET` | `/api/v1/health` | Trạng thái server, version core, danh sách host cho phép |
| `GET` | `/api/v1/openapi.json` | Tài liệu OpenAPI 3.0 |
| `POST` | `/api/v1/login` | JSON `{ account, password }` → `{ ok, code, handle?, captcha_image? }` |
| `POST` | `/api/v1/captcha` | JSON `{ handle, answer }` → tiếp tục phiên captcha |
| `DELETE` | `/api/v1/captcha/{handle}` | Huỷ phiên captcha |
| `POST` | `/api/v1/logout` | JSON `{ handle }` → đóng phiên đăng nhập |
| `POST` | `/api/v1/avatar/session` | Multipart (`handle`, `image`, optional crop fields) → đổi avatar trên phiên đã login |
| `POST` | `/api/v1/avatar` | Multipart (`account`, `password`, `image`, optional crop fields) → đổi avatar 1 chạm |
| `POST` | `/api/v1/image/prepare` | Multipart (`image`, optional crop fields) → trả về ảnh PNG 512×512 siêu nét xem trước |
| `GET` | `/api/v1/donate-qr` | Ảnh VietQR Techcombank `9991462006` |
| `GET` | `/api/v1/logo` | Logo ứng dụng |

### Ví dụ `curl` (đổi avatar 1 chạm)

```bash
curl -X POST http://localhost:8080/api/v1/avatar \
  -F "account=tai_khoan" \
  -F "password=mat_khau" \
  -F "image=@avatar.jpg" \
  -F "force_png=true"
```

### Biến môi trường

- `HOST` (mặc định `0.0.0.0`)
- `PORT` (mặc định `8080`)
- `CORS_ORIGIN` (mặc định `*`)
