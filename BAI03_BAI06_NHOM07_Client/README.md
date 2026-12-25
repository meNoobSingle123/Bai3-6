# ỨNG DỤNG MÁY TRẠM TRÒ CHUYỆN ĐA TUYẾN (THUẦN TIẾNG VIỆT UTF-8) – NHÓM 07 – BT03
**Nhóm thực hiện:** Nhóm 07 – Bài 03 + Bài 06 (Đề BT03)

## 1. Cấu trúc mã nguồn (`nhom07.client`)
- `ChatClientSwing.java`: Giao diện **Java Swing hiện đại, thuần Tiếng Việt có dấu**, khung hội thoại `JTextPane` phân màu người gửi & tin nhắn riêng, thanh chèn nhanh biểu tượng cảm xúc & mẫu câu Tiếng Việt, hỗ trợ mở nhiều cửa sổ trò chuyện song song.
- `ChatClientConsole.java`: Giao diện **Dòng lệnh thuần Tiếng Việt (UTF-8)** hỗ trợ tham số `<địa_chỉ_máy_chủ> <cổng>`.
- `ChatClientEngine.java`: Lõi Máy trạm đa tuyến gồm **2 tuyến độc lập** `Client-Sender` (`BlockingQueue` + `PrintWriter` UTF-8) và `Client-Receiver` (`BufferedReader` UTF-8), hỗ trợ cả bộ lệnh Tiếng Việt (`/ten`, `/vao`, `/roi`, `/dsphong`, `/thanhvien`, `/tracuu`, `/rieng`, `/tudong`, `/mang`, `/ketnoilai`, `/thoat`) lẫn giao thức chuẩn BT03 (`/nick`, `/join`, `/pm`, `/auto`, `/net`, `/reconnect`).
- `LocalDemoServer.java`: Máy chủ thử nghiệm Tiếng Việt nội bộ chuẩn UTF-8 (TCP `7007` + Quảng bá UDP `8007`) tích hợp ngay trên giao diện giúp tự kiểm thử trò chuyện nhiều người dùng trên cùng một máy khi chưa ghép máy chủ nhóm.
- `AutoMessageTracker.java`: Tự động đếm tin phát tự động nhận từ từng thành viên khác và kiểm tra tính đúng đắn của thứ tự `1..n`.
- `NetworkDiagnosticRunner.java`: Chẩn đoán mạng bằng `ProcessBuilder` (`ping`, `tracert`, `ipconfig`) trên tuyến nền theo thời gian thực và dò tìm máy chủ qua quảng bá UDP (`WHERE_IS_CHAT_G07` cổng `8007`).
- `ClientConfig.java` & `ClientListener.java`: Hằng số cấu hình Nhóm 07 (`TCP 7007`, `UDP 8007`) và giao diện phản hồi sự kiện về tầng hiển thị.

## 2. Cách chạy nhanh để trò chuyện Tiếng Việt ngay trên máy
1. Mở dự án `BAI03_BAI06_NHOM07_Client` trên NetBeans và nhấn **F6** để chạy `ChatClientSwing`.
2. Để trò chuyện Tiếng Việt thử ngay mà không cần chạy dự án Máy chủ bên ngoài:
   - Bấm nút màu xanh lá **`Bật máy chủ thử nghiệm`** (hệ thống tự động khởi chạy máy chủ Tiếng Việt cổng `7007` và tự động kết nối vào phòng `lop`).
   - Bấm nút **`Mở thêm cửa sổ`** để mở cửa sổ người dùng thứ 2 (tự động đặt biệt danh `Nhom07_2` và vào cùng phòng `lop`).
   - Gõ Tiếng Việt có dấu (Unikey / EVKey / Telex / VNI) vào ô nhập tin nhắn và nhấn **Enter** (hoặc thử nút **`Nhắn tin riêng`**) để trò chuyện trực tiếp qua lại giữa các cửa sổ!
3. Khi ghép máy thật với Máy chủ của nhóm trên lớp:
   - Không cần bật máy chủ thử nghiệm; chỉ cần nhập địa chỉ IP / tên máy chủ của nhóm (hoặc bấm **`Dò máy chủ`**) rồi bấm **`Kết nối`**.
