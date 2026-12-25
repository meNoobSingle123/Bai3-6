# Hướng dẫn Cấu hình Mạng & Kịch bản Demo (Phần 4 – Nguyễn Hoàng Khiêm, MSSV: 2380614745)

## 1. Mô hình triển khai thực tế của Nhóm 07
- **Máy Server (máy S):** MacBook của **Đỗ Mạnh Duy** — kết nối mạng **4G** (phát từ điện thoại).
- **3 Máy Client (C1, C2, C3):** 3 máy Windows của **Nguyễn Bùi Minh Phi**, **Nguyễn Phan Việt Hoàng**, **Nguyễn Hoàng Khiêm** — kết nối **Wi-Fi trường**.
- **Kết nối liên mạng (2 mạng vật lý khác nhau):** Cả 4 máy cùng đăng nhập vào chung 1 mạng **Tailscale** (hoặc **ZeroTier**).
  - *Lý do:* Mạng 4G bị CGNAT nên máy ở Wi-Fi trường không trỏ thẳng vào IP 4G được; Tailscale cấp mỗi máy 1 IP VPN dạng `100.x.y.z` và **tên máy (MagicDNS)** dùng luôn cho phần nâng cao phân giải tên máy bằng `InetAddress`.

## 2. Mở Firewall trước khi Demo
- **Trên máy Mac (Server – Đỗ Mạnh Duy):**
  - Vào *System Settings → Network → Firewall*: cho phép Java nhận kết nối (hoặc tạm tắt Firewall trong lúc demo).
  - Kiểm tra IP 4G và IP Tailscale:
    ```bash
    ifconfig | grep "inet "
    ```
- **Trên 3 máy Windows (Client):**
  - Kiểm tra IP Wi-Fi trường và IP Tailscale:
    ```cmd
    ipconfig
    ```
  - Kiểm tra thông mạng tới Server:
    ```cmd
    ping <IP_hoặc_tên_máy_Server>
    tracert <IP_hoặc_tên_máy_Server>
    ```

## 3. Lệnh chạy Server trên máy Mac
- **Chế độ an toàn (Bước 1 → Bước 5, mặc định `SAFE_MODE = true`):**
  ```bash
  mvn compile
  java -cp target/classes nhom07.bt03.server.ChatServer --timeout=10000
  ```
  *(Đặt `--timeout=10000` giúp Bước 5 phát hiện tắt 4G/VPN đột ngột chỉ sau 10 giây nếu Client gửi `/ping` định kỳ mỗi 3–5 giây).*
- **Chế độ tắt đồng bộ (Bước 6, `SAFE_MODE = false`):**
  ```bash
  java -cp target/classes nhom07.bt03.server.ChatServer --unsafe
  ```

## 4. Kịch bản Demo chi tiết (Bước 0 → Bước 6) & Checklist ảnh chụp

| Bước | Thao tác thực hiện | Kết quả cần chỉ ra & Chụp ảnh |
| :-: | :--- | :--- |
| **0** | Máy Mac chạy `ifconfig`; 3 máy Win chạy `ipconfig` và `/net` (`ping`, `tracert` tới Server) | Ảnh chứng minh IP vật lý máy Mac (4G) khác mạng 3 máy Win (Wi-Fi trường); `ping`/`tracert` qua VPN thành công. |
| **1** | Máy Mac chạy `ChatServer` (`SAFE_MODE=true`); 3 máy Win chạy Client, đặt `/nick`, `/join lop` và gửi tin có dấu tiếng Việt | Dòng chào `[G07] Hệ thống phòng chat nhiều phòng`, cổng `7007`, tiếng Việt UTF-8 hiển thị đúng trên cả 4 máy. |
| **2** | 1 thành viên `/join phong2`, sau đó gõ `/rooms` (rồi tất cả rời `phong2` và gõ `/rooms` lại) | Phòng cũ giảm thành viên; phòng trống tự động bị xóa (có log Server). |
| **3** | Gõ `/whois <tên một thành viên ở mạng khác>` | Hiện đúng IP khác mạng máy S (IP VPN), tên máy, cổng từ `Socket`/`InetAddress`. |
| **4** | Cả 3 máy Win cùng ở phòng `"lop"`, đếm `3-2-1` cùng gõ `/auto 20` | Mỗi máy báo nhận đủ **40 tin** (`20 × (3 − 1)`), đúng thứ tự `1..20` từng người; log Server có tên tuyến `G07-Client-*`. |
| **5** | Máy Win 3 (Khiêm) tắt Wi-Fi/VPN hoặc đóng đột ngột cửa sổ Client | Server phát hiện (`readLine==null` / `SocketTimeoutException`), xóa khỏi phòng, thông báo cho phòng; 2 máy còn lại chat bình thường. |
| **6** | Máy Mac chạy lại Server với `--unsafe` (`SAFE_MODE=false`); 2 máy Win chạy `/auto 20`, 1 máy liên tục `/join lop` và `/leave` | Log Server xuất hiện `ConcurrentModificationException` hoặc Client nhận thiếu tin nhắn. |
| **Nâng cao** | 1) Test `/pm <tên> <nội dung>` & người mới vào phòng thấy 10 tin gần nhất.<br>2) Test UDP `WHERE_IS_CHAT_G07` (cổng `8007`): chứng minh thất bại giữa 2 mạng 4G–Wi-Fi, thành công khi cùng mạng, khắc phục bằng tên máy VPN.<br>3) Giải thích/test giới hạn 10 người/phòng (`Semaphore(10)`). | Ảnh chụp minh chứng đầy đủ để cộng điểm lên 9–10. |
