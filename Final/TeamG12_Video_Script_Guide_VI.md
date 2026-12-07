# Hướng dẫn quay Video Final (~14 phút 40 giây) — Team G12

File transcript tiếng Anh chuẩn để nộp kèm video nằm tại:
`Final/TeamG12_Video_Transcript.txt`

Slide dùng để trình chiếu khi quay nằm tại:
`Final/TeamG12_Presentation_for_SaigonBite.pptx` (**chỉ cần chiếu Slide 1 → Slide 9**, các slide 10–50 là phần gộp lưu trữ Part 1 + Part 2 + Part 3).

---

## Chuẩn bị trước khi bấm quay (mất ~2 phút)

1. Khởi động app SaigonBite ở terminal:
   ```zsh
   export JAVA_HOME=/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
   export PATH="/opt/homebrew/opt/openjdk/bin:$PATH"
   cd /Users/haidang/Documents/Code/RAD_FinalProject/ofdh-app
   ./mvnw spring-boot:run
   ```
2. Mở sẵn 3 cửa sổ/tab sạch:
   - **Cửa sổ 1**: Slide `Final/TeamG12_Presentation_for_SaigonBite.pptx` (bắt đầu ở Slide 1).
   - **Cửa sổ 2**: Terminal đã đứng sẵn ở `ofdh-app/` để gõ `./mvnw test` lúc phút `10:00`.
   - **Cửa sổ 3**: Trình duyệt mở sẵn `http://localhost:8080` (đang ở trạng thái chưa đăng nhập để thấy trang chủ Storefront công khai).
3. Mở file `Final/TeamG12_Video_Transcript.txt` ở màn hình phụ hoặc điện thoại để đọc khớp từng mốc thời gian.

---

## Bảng cue thao tác màn hình theo từng mốc thời gian

| Thời gian | Màn hình hiển thị | Điểm chấm (30đ) | Thao tác cụ thể |
|---|---|---|---|
| **00:00 – 01:15** | Slide 1 → Slide 2 → Slide 3 | Giới thiệu + Sprint 3 | Giới thiệu tên, MSSV `523H0009`, bài toán SaigonBite, tổng quan 3 Sprint (55/55 SP, 46 tests, `v1.0.0-final`), chốt Best Use Case = **UC1: Place an order**. |
| **01:15 – 04:00** | **Slide 4** (UC1 Analysis) | **Analysis Model (6đ)** | Rê chuột chỉ 4 thông điệp trên SSD (`listEligibleHubs`, `getHubMenu`, `priceOrder`, `confirmOrder`), giải thích Pre-condition & PC1–PC6 nối thẳng sang **Order State Machine** (`PendingKitchen → ... → Delivered`). |
| **04:00 – 06:45** | **Slide 5** (UC1 Design) | **Design Model (6đ)** | Chỉ 4 tầng trên Final DCD (View → Controller → Domain → Data Access), đọc nhanh CRC, rồi chỉ luồng `confirmOrder` trên Sequence Diagram (`FOR UPDATE` khóa Hub & Voucher, kiểm tra `idempotency_key`, kiểm tra `shownTotal`). |
| **06:45 – 08:45** | **Slide 6** (UC1 UI) | **User Interface (5đ)** | Chỉ tiến trình Sketch → Wireframe → Web Storefront 28 món, và giải thích ánh xạ **4 thông điệp SSD → 4 nhóm control trên UI**. |
| **08:45 – 10:30** | **Slide 7** → **Terminal** | **Test Cases (4đ)** | Giải thích T-01 đến T-06 sinh trực tiếp từ PC1–PC6 → chuyển sang Terminal chạy `./mvnw test` cho thầy thấy xanh **46/46 Tests PASS**. |
| **10:30 – 14:00** | **Slide 8** → **Browser (`localhost:8080`)** | **Programming Model (6đ)** | 1 phút giới thiệu Package/ERD/Code trên Slide 8 → 2.5 phút demo live trên trình duyệt:<br>1. Storefront `/` → lọc món, thêm *Phở bò tái* + *Cà phê sữa đá*, bấm voucher `SAVE10`.<br>2. Bấm Checkout → `/login` đăng nhập `minhanh@example.test` / `SaigonBite123!` → đặt đơn thanh toán **Ví MoMo** → hiện hóa đơn & tracker.<br>3. Đăng xuất → đăng nhập `kitchen.q1@saigonbite.test` → Accept → Start cooking → Mark ready.<br>4. Đăng nhập `shipper.a@saigonbite.test` → Claim → Pick up → Delivered.<br>5. Mở nhanh `office@saigonbite.test` (`/office`), `admin@saigonbite.test` (`/admin/catalog`, `/admin/archive`), `manager@saigonbite.test` (`/manager/reports`). |
| **14:00 – 14:40** | **Slide 9** (Conclusions) | **Video & Transcript (3đ)** | Kết luận thành quả, thừa nhận trung thực 4 giới hạn (mock gateway/distance, polling, solo self-review, dữ liệu tổng hợp) & 4 khuyến nghị phát triển tiếp. Chào cảm ơn và dừng quay. |

## Sau khi quay xong
1. Xuất file video đúng tên: **`TeamG12_Project_for_SaigonBite.mp4`** (dưới 15 phút).
2. Upload video lên Google Drive (nhớ bật quyền *Anyone with the link → Viewer*) và dán link vào mục `Final video link:` trong `Final/Readme.txt`.
3. Ký tay hoặc chèn ảnh chữ ký vào `Final/TeamG12_Contribution_Statement.pdf` (và ô Signature ở Appendix 4 nếu muốn).
