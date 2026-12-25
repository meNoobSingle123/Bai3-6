# Đặc tả Giao thức Client ↔ Server (BT03 – Nhóm 07)

Tài liệu dành cho **Phần 3 (`Nguyễn Phan Việt Hoàng` – MSSV `2380600732`)** để xây dựng Client khớp hoàn toàn với Server (Phần 1 & Phần 2).

## 1. Tham số kết nối Nhóm 07
- **Cổng TCP:** `7007`
- **Cổng UDP Discovery:** `8007`
- **Mã hóa:** `StandardCharsets.UTF_8` cho cả `BufferedReader` và `PrintWriter` (mỗi lệnh/phản hồi là 1 dòng kết thúc bằng `\n`).
- **Dòng chào Server gửi ngay khi Client kết nối thành công:**
  ```text
  [G07] Hệ thống phòng chat nhiều phòng
  ```

## 2. Danh sách lệnh & phản hồi

| Lệnh Client gửi | Phản hồi từ Server | Ghi chú |
| :--- | :--- | :--- |
| `/nick <tên>` | `OK Đã đặt tên thành: <tên>` hoặc `ERR tên đã tồn tại` | Bắt buộc đặt trước khi `/join` hoặc nhắn tin |
| `/rooms` | `ROOMS <phòng1>(<số>) <phòng2>(<số>) ...` | Hoặc `ROOMS (chưa có phòng nào)` |
| `/join <phòng>` | `OK Đã vào phòng <phòng> (<k>/10)` + lịch sử tối đa 10 tin (`HISTORY ...`) + `INFO [<phòng>] <tên> đã tham gia phòng.` | Nếu phòng đủ 10 người → `ERR Phòng <phòng> đã đầy (tối đa 10 người)` |
| `<nội dung>` | `[<phòng>] <tên>: <nội dung>` (gửi tới mọi thành viên trong phòng, kể cả người gửi) | Client cần lọc không đếm tin của chính mình khi thống kê `/auto` |
| `/who` | `WHO [<phòng>] (<số>): tên1, tên2, ...` | Thành viên trong phòng hiện tại |
| `/whois <tên>` | `WHOIS <tên> \| IP=<ip> \| Host=<host> \| Port=<port> \| Room=<phòng>` | Lấy từ `Socket`/`InetAddress` |
| `/pm <tên> <nội dung>` | Người nhận nhận: `PM [từ <người_gửi>]: <nội dung>`<br>Người gửi nhận: `OK Đã gửi PM tới <tên>` | Yêu cầu nâng cao |
| `/leave` | `OK Đã rời phòng <phòng>` | Phòng trống tự động bị xóa |
| `/quit` | `BYE` | Server đóng kết nối sạch |
| `/ping` | `PONG` | Heartbeat ẩn Client có thể gửi định kỳ mỗi 5–10 giây (R6) |

## 3. Giao thức UDP Discovery (Nâng cao – Cổng `8007`)
- Client gửi gói UDP broadcast tới `255.255.255.255:8007` với nội dung UTF-8:
  ```text
  WHERE_IS_CHAT_G07
  ```
- Đặt `datagramSocket.setSoTimeout(3000)` (R6).
- Nếu cùng mạng LAN/Wi-Fi, Server phản hồi:
  ```text
  CHAT_SERVER_G07 7007
  ```
  IP của Server lấy từ `replyPacket.getAddress().getHostAddress()`.
- Nếu khác mạng (4G ↔ Wi-Fi trường), broadcast sẽ timeout → Client báo rõ không tìm thấy qua broadcast và cho kết nối bằng tên máy (tên VPN Tailscale/ZeroTier hoặc file `hosts`) phân giải qua `InetAddress.getByName(host)`.

## 4. Yêu cầu riêng trên Client cho Kịch bản Demo
- **Khi kết nối thành công (R4):** In ra `socket.getLocalAddress()` và địa chỉ Server đã phân giải (`socket.getInetAddress()`).
- **Lệnh `/auto <n>` (Bước 4):**
  - Gửi `n` tin (mặc định demo `n = 20`) có STT liên tiếp (ví dụ `AUTO #1` .. `AUTO #20`), `Thread.sleep(50)` giữa mỗi tin.
  - Tuyến nhận đếm số tin nhận được từ **các máy khác** (bỏ qua tin của chính nick mình) và kiểm tra thứ tự `1..20` của từng người gửi, sau đó in tổng kết: `Nhận đủ 40/40 tin (với 3 máy Client), đúng thứ tự`.
- **Lệnh `/net <host>` (Bước 0):** Dùng `ProcessBuilder` gọi `ping` và `tracert` (Windows) / `traceroute` (macOS) tới Server và đọc output realtime bằng 1 tuyến riêng.
