# STORAGE CONFIGURATION – CLOUDFLARE R2 S3-COMPATIBLE (WP-F)

## 1. Phân loại lưu trữ trong GoToeic

1. **Loại 1 – Static Repository Media (`297` tệp đề thi chuẩn):**
   - Bao gồm `mock01` (`73`), `mock02` (`73`), `mock03` (`73`), `mock04` (`73`) và `toeic` (`5` SVG).
   - Được build từ `frontend/public/media/` vào `backend/src/main/resources/static/media/` và đóng gói trực tiếp trong Spring Boot JAR. Không cần R2 cho nhóm này.
2. **Loại 2 – Runtime Uploads (cần lưu trữ bền vững trên Render):**
   - Ghi âm Speaking do học viên tải lên (`POST /api/exam/speaking/upload-recording`) → object key: `speaking-recordings/<storageFileName>`.
   - Ảnh/Audio do Admin upload hoặc thay thế (`POST /api/admin/media/upload`, `/{id}/replace`, `DELETE /{id}`) → object key: `toeic-media/images/<fileName>` hoặc `toeic-media/audio/<fileName>`.
   - Vì filesystem của Render Free bị xóa sau mỗi lần redeploy/restart/spin down, chế độ production mặc định sử dụng **Cloudflare R2** (`STORAGE_PROVIDER=r2`).

---

## 2. Kiến trúc Adapter (Không thêm SDK nặng, không đổi DB Schema)

- Thành phần mới:
  - [MediaStorageService.java](../../backend/src/main/java/com/nhom5/toeicbackend/service/MediaStorageService.java)
  - [R2S3Client.java](../../backend/src/main/java/com/nhom5/toeicbackend/service/R2S3Client.java)
- **Ưu điểm cho Render Free 512MB RAM:** Dùng trực tiếp Java 21 `HttpClient` + ký AWS SigV4 (`HMAC-SHA256`), không thêm Netty/AWS SDK v2 cồng kềnh (~30–40MB).
- **Giữ nguyên đường dẫn & bảo mật:**
  - DB vẫn lưu đường dẫn `/api/media/recordings/{fileName}` và `/api/media/files/{fileName}`.
  - Bucket R2 **KHÔNG** bật Public Access / R2.dev URL. Mọi request tải audio ghi âm đều đi qua `MediaController.streamSpeakingRecording()` để kiểm tra session còn hoạt động (`sessionAuthService`) và quyền sở hữu (`userId` hoặc `ADMIN`) trước khi proxy stream từ R2 về client (hỗ trợ HTTP `206 Partial Content` Range qua Spring `ByteArrayResource`).

---

## 3. Hướng dẫn tạo Cloudflare R2 Bucket & API Token (Thao tác thủ công)

1. Đăng nhập **Cloudflare Dashboard** → chọn mục **R2 Object Storage**.
2. Chọn **Create bucket** → đặt tên bucket riêng (ví dụ `gotoeic-prod-media`), chọn location gợi ý **APAC (Asia-Pacific)** gần Render Singapore, giữ **Public access = Disabled** (quan trọng!).
3. Vào **Manage R2 API Tokens** → **Create API token**:
   - Permission: **Object Read & Write** (chỉ định phạm vi áp dụng duy nhất bucket vừa tạo để tuân thủ nguyên tắc quyền tối thiểu).
   - Lưu lại **Access Key ID**, **Secret Access Key** và **S3 Endpoint URL** dạng `https://<ACCOUNT_ID>.r2.cloudflarestorage.com`.
4. Nhập trực tiếp vào Render Dashboard -> Service Environment:
   - `STORAGE_PROVIDER=r2`
   - `R2_ENDPOINT=https://<ACCOUNT_ID>.r2.cloudflarestorage.com`
   - `R2_BUCKET=<TEN_BUCKET>`
   - `R2_ACCESS_KEY=<ACCESS_KEY_ID>`
   - `R2_SECRET_KEY=<SECRET_ACCESS_KEY>`
   - `R2_REGION=auto`

*(Trong môi trường phát triển/test trên Windows 11, giữ `STORAGE_PROVIDER=local` để đọc/ghi nhanh trong thư mục cục bộ.)*
