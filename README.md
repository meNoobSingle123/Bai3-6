# BÀI TẬP NHÓM BÀI 03 + BÀI 06 – NHÓM 07 (BT03)

**Tên ứng dụng:** `[G07] Hệ thống phòng chat nhiều phòng`  
**Môn học:** Lập trình mạng máy tính (Java – Đa tuyến & Đa tiến trình)  
**Lớp:** `23DTHE4` – **Nhóm:** `07`  
**Repository:** https://github.com/meNoobSingle123/Bai3-6.git

## 1. Tham số riêng của Nhóm 07
- **Bài tập:** `BT03` (`(7 mod 5) + 1 = 3`)
- **Cổng TCP:** `7007` (`7000 + 7`)
- **Cổng UDP:** `8007` (`8000 + 7`)
- **Dòng chào Server:** `[G07] Hệ thống phòng chat nhiều phòng`
- **Chuỗi UDP Discovery:** `WHERE_IS_CHAT_G07` → `CHAT_SERVER_G07:7007`
- **Giới hạn phòng (nâng cao):** Tối đa `10` người/phòng (`Semaphore(10)`), lưu `10` tin gần nhất/phòng.

## 2. Bảng đóng góp thành viên

| MSSV | Họ và Tên | Công việc đã thực hiện | Tỉ lệ (%) |
| :--- | :--- | :--- | :-: |
| `2380600329` | Đỗ Mạnh Duy | Phần 1: Lõi Server đa tuyến (`ChatServer`, `ClientHandler`, `ChatRoom`, `RoomManager`, `ServerConfig`, `ServerLogger`), đồng bộ `SAFE_MODE`, `Semaphore(10)`, xử lý rớt mạng/timeout (R6) và chủ trì máy Server (macOS – 4G) khi demo | 25% |
| `2380601665` | Nguyễn Bùi Minh Phi | Phần 2: Giao thức lệnh phía Server (`ProtocolConstants`, `CommandProcessor`: `/nick`, `/rooms`, `/join`, `/who`, `/whois`, `/leave`, `/quit`, `/pm`, lịch sử 10 tin) và dịch vụ UDP Discovery (`UdpDiscoveryService` cổng `8007`) | 25% |
| `2380600732` | Nguyễn Phan Việt Hoàng | Phần 3: Ứng dụng Client đa tuyến (`nhom07.client`: `ChatClientSwing`, `ChatClientConsole`, `ChatClientEngine`, `AutoMessageTracker`, `NetworkDiagnosticRunner`, `ClientConfig`), 2 tuyến gửi/nhận UTF-8, chế độ `/auto n`, `/stress`, `/net` (`ProcessBuilder`), tìm Server UDP/tên máy và tự kết nối lại | 25% |
| `2380614745` | Nguyễn Hoàng Khiêm | Phần 4: Thiết lập mạng 4G–Wi-Fi/VPN, kịch bản kiểm thử tích hợp (`ServerVerificationTest`), hướng dẫn demo Bước 0–6 và tổng hợp báo cáo `BAI03_BAI06-NHOM07.docx` | 25% |

## 3. Cấu trúc mã nguồn (NetBeans Maven – JDK 11+)
```text
BAI3_BAI6_SOURCE/
├── pom.xml
├── docs/
│   ├── PROTOCOL_FOR_CLIENT.md        # Đặc tả giao thức Client <-> Server
│   └── HUONG_DAN_MANG_VA_DEMO.md     # Cấu hình mạng 4G-WiFi/VPN & kịch bản Bước 0-6
└── src/main/java/nhom07/
    ├── bt03/
    │   ├── server/    # Phần 1 - Đỗ Mạnh Duy (2380600329)
    │   ├── protocol/  # Phần 2 - Nguyễn Bùi Minh Phi (2380601665)
    │   └── testing/   # Phần 4 - Nguyễn Hoàng Khiêm (2380614745)
    └── client/        # Phần 3 - Nguyễn Phan Việt Hoàng (2380600732)
```

## 4. Hướng dẫn biên dịch và chạy trên NetBeans / Terminal
1. Mở NetBeans → **File → Open Project** → chọn thư mục `BAI3_BAI6_SOURCE`.
   - **Máy Mac (Server):** chuột phải `nhom07.bt03.server.ChatServer` → **Run File**.
   - **3 Máy Windows (Client):** chuột phải `nhom07.client.ChatClientSwing` (hoặc `ChatClientConsole`) → **Run File**.
2. Hoặc chạy bằng Maven trên Terminal:
   ```bash
   # Biên dịch toàn bộ dự án (Server + Client + Test)
   mvn compile

   # Chạy Server chế độ an toàn (SAFE_MODE = true)
   java -cp target/classes nhom07.bt03.server.ChatServer

   # Chạy Server chế độ tắt đồng bộ để demo Bước 6 (SAFE_MODE = false)
   java -cp target/classes nhom07.bt03.server.ChatServer --unsafe

   # Chạy Client giao diện Swing (3 máy Windows)
   java -cp target/classes nhom07.client.ChatClientSwing

   # Chạy kiểm thử tự động tích hợp Phần 1 + 2 + 3 + 4
   java -cp target/classes nhom07.bt03.testing.ServerVerificationTest
   ```
