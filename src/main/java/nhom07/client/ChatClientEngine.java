package nhom07.client;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Queue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * Lõi xử lý Máy trạm đa tuyến (2 tuyến gửi/nhận UTF-8 độc lập) cho Nhóm 07 - Đề BT03:
 *  - Tuyến nhận (Client-Receiver): liên tục đọc BufferedReader UTF-8, phát hiện mất mạng đột ngột (R6)
 *  - Tuyến gửi  (Client-Sender)  : đọc hàng đợi BlockingQueue và ghi ra PrintWriter UTF-8 (không chặn giao diện)
 *  - Hỗ trợ đầy đủ Tiếng Việt có dấu (UTF-8), lệnh Tiếng Việt thân thiện và giao thức chuẩn BT03.
 *
 * Nhóm thực hiện: Nhóm 07 | Bài 03 + Bài 06 (Đề BT03)
 */
public class ChatClientEngine {

    private final ClientListener listener;
    private final AutoMessageTracker autoTracker = new AutoMessageTracker();
    private final BlockingQueue<String> sendQueue = new LinkedBlockingQueue<>();

    private volatile String serverHost = "localhost";
    private volatile int serverPort = ClientConfig.DEFAULT_TCP_PORT;

    private volatile Socket socket;
    private volatile BufferedReader in;
    private volatile PrintWriter out;
    private volatile boolean connected = false;
    private volatile boolean intentionalDisconnect = false;

    private volatile String currentNick = null;
    private volatile String currentRoom = null;
    private final Queue<String[]> pendingActions = new ConcurrentLinkedQueue<>();

    private Thread receiverThread;
    private Thread senderThread;
    private Thread heartbeatThread;
    private volatile boolean stressRunning = false;
    private volatile boolean autoRunning = false;

    public ChatClientEngine(ClientListener listener) {
        this.listener = listener;
    }

    public boolean isConnected() {
        return connected && socket != null && !socket.isClosed();
    }

    public boolean isStressRunning() {
        return stressRunning;
    }

    public String getServerHost() {
        return serverHost;
    }

    public int getServerPort() {
        return serverPort;
    }

    public String getCurrentNick() {
        return currentNick;
    }

    public String getCurrentRoom() {
        return currentRoom;
    }

    public AutoMessageTracker getAutoTracker() {
        return autoTracker;
    }

    /**
     * Kết nối tới Máy chủ theo địa chỉ IP hoặc tên máy (phân giải bằng InetAddress), có giới hạn thời gian chờ (R6).
     */
    public synchronized boolean connect(String host, int port, boolean autoRestoreSession) {
        disconnectQuietly(true);
        this.serverHost = host.trim();
        this.serverPort = port;
        this.intentionalDisconnect = false;
        sendQueue.clear();
        pendingActions.clear();

        if (!autoRestoreSession) {
            this.currentNick = null;
            this.currentRoom = null;
        }

        try {
            InetAddress resolvedServer = InetAddress.getByName(this.serverHost);
            Socket s = new Socket();
            s.connect(new InetSocketAddress(resolvedServer, this.serverPort), ClientConfig.CONNECT_TIMEOUT_MS);

            this.socket = s;
            this.in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            this.out = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true);
            this.connected = true;

            String localEndpoint = s.getLocalAddress().getHostAddress() + ":" + s.getLocalPort();
            String serverInfo = resolvedServer.getHostName() + " (" + resolvedServer.getHostAddress() + "):" + this.serverPort;

            senderThread = new Thread(this::sendLoop, "Client-Sender");
            senderThread.setDaemon(true);
            senderThread.start();

            receiverThread = new Thread(this::receiveLoop, "Client-Receiver");
            receiverThread.setDaemon(true);
            receiverThread.start();

            heartbeatThread = new Thread(this::heartbeatLoop, "Client-Heartbeat");
            heartbeatThread.setDaemon(true);
            heartbeatThread.start();

            listener.onConnected(localEndpoint, serverInfo);
            listener.onSessionStateChanged(currentNick, currentRoom);
            listener.onSystemLog("[KẾT NỐI THÀNH CÔNG] Máy trạm: " + localEndpoint + "  ➜  Máy chủ: " + serverInfo);

            if (autoRestoreSession && currentNick != null) {
                listener.onSystemLog("[KHÔI PHỤC PHIÊN] Tự động đặt lại biệt danh '" + currentNick + "'"
                        + (currentRoom != null ? " và vào lại phòng '" + currentRoom + "'" : "") + "...");
                pendingActions.offer(new String[]{"NICK", currentNick});
                enqueueRawLine("/nick " + currentNick);
                if (currentRoom != null) {
                    pendingActions.offer(new String[]{"JOIN", currentRoom});
                    enqueueRawLine("/join " + currentRoom);
                }
            }
            return true;
        } catch (IOException e) {
            connected = false;
            listener.onSystemLog("[LỖI KẾT NỐI] Không thể kết nối tới máy chủ " + this.serverHost + ":" + this.serverPort
                    + " (" + translateNetworkError(e.getMessage()) + ").");
            return false;
        }
    }

    private String translateNetworkError(String rawMsg) {
        if (rawMsg == null || rawMsg.isEmpty()) {
            return "Lỗi không xác định";
        }
        String lower = rawMsg.toLowerCase(Locale.ROOT);
        if (lower.contains("connection refused")) {
            return "Máy chủ từ chối kết nối hoặc chưa khởi động tại cổng này";
        }
        if (lower.contains("timed out")) {
            return "Quá thời gian chờ phản hồi từ máy chủ";
        }
        if (lower.contains("unknown host") || lower.contains("nodename nor servname")) {
            return "Không tìm thấy tên máy chủ";
        }
        if (lower.contains("network is unreachable") || lower.contains("no route to host")) {
            return "Không thể định tuyến tới mạng của máy chủ";
        }
        return rawMsg;
    }

    public boolean reconnect(boolean autoRestoreSession) {
        listener.onSystemLog("[KẾT NỐI LẠI] Đang thử kết nối lại tới " + serverHost + ":" + serverPort + "...");
        return connect(serverHost, serverPort, autoRestoreSession);
    }

    public void disconnect() {
        stopStressTest();
        if (isConnected()) {
            enqueueRawLine("/quit");
            try {
                Thread.sleep(100);
            } catch (InterruptedException ignored) {
            }
        }
        disconnectQuietly(true);
        currentRoom = null;
        pendingActions.clear();
        listener.onSessionStateChanged(currentNick, null);
        listener.onDisconnected("Bạn đã chủ động ngắt kết nối khỏi máy chủ.", false);
    }

    private void disconnectQuietly(boolean intentional) {
        this.intentionalDisconnect = intentional;
        this.connected = false;
        this.stressRunning = false;
        this.autoRunning = false;

        if (senderThread != null) {
            senderThread.interrupt();
        }
        if (heartbeatThread != null) {
            heartbeatThread.interrupt();
        }
        try {
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException ignored) {
        }
        try {
            if (in != null) {
                in.close();
            }
        } catch (IOException ignored) {
        }
        if (out != null) {
            out.close();
        }
    }

    private void sendLoop() {
        try {
            while (connected) {
                String line = sendQueue.take();
                PrintWriter writer = this.out;
                if (writer == null || socket == null || socket.isClosed()) {
                    break;
                }
                writer.println(line);
                if (writer.checkError()) {
                    throw new IOException("Lỗi ghi dữ liệu lên kết nối mạng (đường truyền bị gián đoạn)");
                }
            }
        } catch (InterruptedException ignored) {
            // Đóng luồng gửi sạch sẽ khi ngắt kết nối
        } catch (IOException e) {
            handleUnexpectedDisconnect("Lỗi khi gửi dữ liệu: " + translateNetworkError(e.getMessage()));
        }
    }

    private void heartbeatLoop() {
        try {
            while (connected) {
                Thread.sleep(4000);
                if (connected) {
                    enqueueRawLine("/ping");
                }
            }
        } catch (InterruptedException ignored) {
            // Dừng tuyến heartbeat khi ngắt kết nối
        }
    }

    private void receiveLoop() {
        try {
            String line;
            while (connected && (line = in.readLine()) != null) {
                if ("PONG".equalsIgnoreCase(line.trim())) {
                    continue;
                }
                updateLocalStateFromResponse(line);
                if (autoTracker.processIncomingLine(line, currentNick)) {
                    listener.onAutoStatsUpdated(autoTracker.getSnapshot(), autoTracker.getTotalFromOthers());
                }
                listener.onServerLineReceived(line);
                if ("BYE".equalsIgnoreCase(line.trim())) {
                    intentionalDisconnect = true;
                    break;
                }
            }
            if (!intentionalDisconnect) {
                handleUnexpectedDisconnect("Máy chủ đã đóng kết nối hoặc đường truyền mạng bị ngắt đột ngột.");
            }
        } catch (IOException e) {
            if (!intentionalDisconnect) {
                handleUnexpectedDisconnect("Mất kết nối mạng với máy chủ: " + translateNetworkError(e.getMessage()));
            }
        } finally {
            connected = false;
            stressRunning = false;
            autoRunning = false;
            if (senderThread != null) {
                senderThread.interrupt();
            }
            if (heartbeatThread != null) {
                heartbeatThread.interrupt();
            }
        }
    }

    private void handleUnexpectedDisconnect(String reason) {
        if (!connected && intentionalDisconnect) {
            return;
        }
        connected = false;
        stressRunning = false;
        autoRunning = false;
        listener.onDisconnected(reason, true);
    }

    private void updateLocalStateFromResponse(String serverLine) {
        String trimmed = serverLine.trim();
        if (trimmed.startsWith("OK") || trimmed.contains("] OK")) {
            String[] action = pendingActions.poll();
            if (action != null) {
                if ("NICK".equals(action[0])) {
                    currentNick = action[1];
                } else if ("JOIN".equals(action[0])) {
                    currentRoom = action[1];
                }
                listener.onSessionStateChanged(currentNick, currentRoom);
            }
        } else if (trimmed.startsWith("ERR") || trimmed.contains("] ERR")) {
            pendingActions.poll();
        }
    }

    /**
     * Chuyển đổi các lệnh Tiếng Việt thân thiện sang lệnh giao thức chuẩn để tương thích mọi Máy chủ BT03.
     */
    private String normalizeVietnameseAlias(String line) {
        if (!line.startsWith("/")) {
            return line;
        }
        String[] parts = line.split("\\s+", 2);
        String cmd = parts[0].toLowerCase(Locale.ROOT);
        String rest = (parts.length > 1) ? " " + parts[1].trim() : "";

        switch (cmd) {
            case "/ten":
            case "/bietdanh":
            case "/đặttên":
                return "/nick" + rest;
            case "/vao":
            case "/phong":
            case "/vaophong":
                return "/join" + rest;
            case "/roi":
            case "/roiphong":
                return "/leave";
            case "/dsphong":
                return "/rooms";
            case "/thanhvien":
                return "/who";
            case "/tracuu":
                return "/whois" + rest;
            case "/rieng":
            case "/nhanrieng":
                return "/pm" + rest;
            case "/tudong":
                return "/auto" + rest;
            case "/thongke":
                return "/stats";
            case "/xoathongke":
                return "/resetstats";
            case "/xungdot":
                return "/stress" + rest;
            case "/dungxungdot":
                return "/stopstress";
            case "/mang":
                return "/net" + rest;
            case "/dotim":
                return "/discover";
            case "/ketnoilai":
                return "/reconnect";
            case "/thoat":
                return "/quit";
            default:
                return line;
        }
    }

    /**
     * Xử lý tất cả tin nhắn Tiếng Việt và lệnh điều khiển từ người dùng.
     */
    public void handleUserCommand(String rawInput) {
        if (rawInput == null) {
            return;
        }
        String trimmed = rawInput.trim();
        if (trimmed.isEmpty()) {
            return;
        }

        if (trimmed.equalsIgnoreCase("/trogiup") || trimmed.equalsIgnoreCase("/huongdan") || trimmed.equalsIgnoreCase("/help")) {
            listener.onSystemLog("[HƯỚNG DẪN SỬ DỤNG NHANH]\n"
                    + "  • Trò chuyện Tiếng Việt: Nhập trực tiếp nội dung Tiếng Việt có dấu vào ô chat và nhấn Enter.\n"
                    + "  • Đặt biệt danh: bấm nút 'Đặt tên' hoặc gõ /ten <biệt_danh>\n"
                    + "  • Vào / Rời phòng: bấm 'Vào phòng', 'Rời phòng' hoặc gõ /vao <tên_phòng>, /roi\n"
                    + "  • Xem phòng & thành viên: bấm 'Danh sách phòng' (/dsphong), 'Thành viên' (/thanhvien), 'Tra cứu' (/tracuu <tên>)\n"
                    + "  • Nhắn tin riêng: bấm 'Nhắn riêng' hoặc gõ /rieng <tên_người_nhận> <nội_dung_tiếng_Việt>\n"
                    + "  • Kiểm thử & Mạng: /tudong 20, /thongke, /mang, /ketnoilai, /thoat");
            return;
        }

        String line = normalizeVietnameseAlias(trimmed);

        if (line.equalsIgnoreCase("/net") || line.toLowerCase(Locale.ROOT).startsWith("/net ")) {
            handleNetCommand(line);
            return;
        }

        if (line.equalsIgnoreCase("/discover")) {
            new Thread(() -> {
                NetworkDiagnosticRunner.DiscoveredServer found = NetworkDiagnosticRunner.discoverServerViaUdp(
                        ClientConfig.DEFAULT_UDP_PORT, ClientConfig.UDP_TIMEOUT_MS, listener::onSystemLog);
                if (found != null) {
                    this.serverHost = found.ipAddress;
                    this.serverPort = found.tcpPort;
                }
            }, "UDP-Discovery-Task").start();
            return;
        }

        if (line.equalsIgnoreCase("/reconnect")) {
            new Thread(() -> reconnect(true), "Client-Reconnect").start();
            return;
        }

        if (line.equalsIgnoreCase("/stats")) {
            listener.onSystemLog(autoTracker.formatTextReport());
            listener.onAutoStatsUpdated(autoTracker.getSnapshot(), autoTracker.getTotalFromOthers());
            return;
        }

        if (line.equalsIgnoreCase("/resetstats")) {
            autoTracker.reset();
            listener.onAutoStatsUpdated(autoTracker.getSnapshot(), 0);
            listener.onSystemLog("[THỐNG KÊ] Đã đặt lại bộ đếm tin nhắn tự động về 0.");
            return;
        }

        if (line.equalsIgnoreCase("/stopstress")) {
            stopStressTest();
            return;
        }

        if (line.equalsIgnoreCase("/quit")) {
            disconnect();
            return;
        }

        if (!isConnected()) {
            listener.onSystemLog("[CHƯA KẾT NỐI] Không thể gửi \"" + trimmed
                    + "\". Vui lòng bấm nút 'Kết nối' (hoặc bật 'Máy chủ thử nghiệm' nếu muốn tự trò chuyện thử ngay trên máy).");
            return;
        }

        if (line.toLowerCase(Locale.ROOT).startsWith("/auto")) {
            handleAutoCommand(line);
            return;
        }

        if (line.toLowerCase(Locale.ROOT).startsWith("/stress")) {
            handleStressCommand(line);
            return;
        }

        if (line.startsWith("/nick ")) {
            String nick = line.substring(6).trim();
            if (!nick.isEmpty()) {
                // Nếu người dùng lỡ nhập khoảng trắng trong biệt danh, tự nối bằng dấu gạch dưới để hợp lệ giao thức
                if (nick.contains(" ")) {
                    nick = nick.replaceAll("\\s+", "_");
                    line = "/nick " + nick;
                    listener.onSystemLog("[GHI CHÚ] Biệt danh không chứa khoảng trắng, hệ thống tự chuẩn hóa thành: " + nick);
                }
                pendingActions.offer(new String[]{"NICK", nick});
            }
        } else if (line.startsWith("/join ")) {
            String room = line.substring(6).trim();
            if (!room.isEmpty()) {
                if (room.contains(" ")) {
                    room = room.replaceAll("\\s+", "-");
                    line = "/join " + room;
                }
                pendingActions.offer(new String[]{"JOIN", room});
            }
        } else if (line.equalsIgnoreCase("/leave")) {
            currentRoom = null;
            listener.onSessionStateChanged(currentNick, null);
        }

        enqueueRawLine(line);
    }

    public void enqueueRawLine(String line) {
        if (isConnected()) {
            sendQueue.offer(line);
        }
    }

    private void handleNetCommand(String line) {
        String[] parts = line.split("\\s+");
        String mode = "all";
        String target = serverHost;

        if (parts.length == 2) {
            String arg = parts[1].toLowerCase(Locale.ROOT);
            if (arg.equals("ping") || arg.equals("tracert") || arg.equals("traceroute")
                    || arg.equals("ip") || arg.equals("ipconfig") || arg.equals("ifconfig") || arg.equals("all")) {
                mode = arg;
            } else {
                target = parts[1];
            }
        } else if (parts.length >= 3) {
            mode = parts[1].toLowerCase(Locale.ROOT);
            target = parts[2];
        }
        NetworkDiagnosticRunner.runNetCommandAsync(mode, target, listener::onNetOutput);
    }

    private void handleAutoCommand(String line) {
        if (autoRunning) {
            listener.onSystemLog("[PHÁT TỰ ĐỘNG] Đang có phiên gửi tự động chạy, vui lòng chờ hoàn tất.");
            return;
        }
        String[] parts = line.split("\\s+");
        int count = ClientConfig.DEFAULT_AUTO_COUNT;
        if (parts.length >= 2) {
            try {
                count = Integer.parseInt(parts[1]);
                if (count <= 0 || count > 1000) {
                    listener.onSystemLog("[PHÁT TỰ ĐỘNG] Số lượng tin phải nằm trong khoảng từ 1 đến 1000.");
                    return;
                }
            } catch (NumberFormatException e) {
                listener.onSystemLog("[PHÁT TỰ ĐỘNG] Cú pháp đúng: /tudong <số_tin> (ví dụ: /tudong 20)");
                return;
            }
        }
        startAutoSend(count);
    }

    public void startAutoSend(int count) {
        if (!isConnected()) {
            listener.onSystemLog("[PHÁT TỰ ĐỘNG] Chưa kết nối tới máy chủ.");
            return;
        }
        if (currentNick == null) {
            listener.onSystemLog("[LƯU Ý] Bạn chưa đặt biệt danh (/nick) nên máy chủ có thể dùng tên mặc định. Hãy đặt biệt danh trước để bộ đếm loại trừ chính xác tin của máy bạn.");
        }
        autoRunning = true;
        listener.onSystemLog("[PHÁT TỰ ĐỘNG] Bắt đầu gửi " + count + " tin liên tiếp (cách nhau "
                + ClientConfig.AUTO_SEND_INTERVAL_MS + " mili-giây)...");

        Thread t = new Thread(() -> {
            try {
                for (int i = 1; i <= count; i++) {
                    if (!isConnected() || !autoRunning) {
                        listener.onSystemLog("[PHÁT TỰ ĐỘNG] Đã dừng tại tin #" + i + " do ngắt kết nối.");
                        return;
                    }
                    enqueueRawLine("AUTO#" + i + "/" + count);
                    Thread.sleep(ClientConfig.AUTO_SEND_INTERVAL_MS);
                }
                listener.onSystemLog("[PHÁT TỰ ĐỘNG] Đã gửi hoàn tất " + count + " tin. Đang chờ 1,2 giây để tổng hợp thống kê từ các máy khác...");
                Thread.sleep(1200);
                listener.onSystemLog(autoTracker.formatTextReport());
                listener.onAutoStatsUpdated(autoTracker.getSnapshot(), autoTracker.getTotalFromOthers());
            } catch (InterruptedException ignored) {
            } finally {
                autoRunning = false;
            }
        }, "Client-AutoSender");
        t.setDaemon(true);
        t.start();
    }

    private void handleStressCommand(String line) {
        String[] parts = line.split("\\s+");
        String room = (parts.length >= 2) ? parts[1] : (currentRoom != null ? currentRoom : "lop");
        int rounds = ClientConfig.DEFAULT_STRESS_ROUNDS;
        long delayMs = ClientConfig.DEFAULT_STRESS_DELAY_MS;
        try {
            if (parts.length >= 3) {
                rounds = Integer.parseInt(parts[2]);
            }
            if (parts.length >= 4) {
                delayMs = Long.parseLong(parts[3]);
            }
        } catch (NumberFormatException e) {
            listener.onSystemLog("[KIỂM THỬ XUNG ĐỘT] Cú pháp đúng: /xungdot <phòng> [số_vòng] [độ_trễ_ms]");
            return;
        }
        startJoinLeaveStress(room, rounds, delayMs);
    }

    public void startJoinLeaveStress(String room, int rounds, long delayMs) {
        if (!isConnected()) {
            listener.onSystemLog("[KIỂM THỬ XUNG ĐỘT] Chưa kết nối tới máy chủ.");
            return;
        }
        if (stressRunning) {
            listener.onSystemLog("[KIỂM THỬ XUNG ĐỘT] Phiên kiểm thử đang chạy. Bấm nút dừng hoặc gõ /dungxungdot để dừng.");
            return;
        }
        stressRunning = true;
        listener.onSystemLog("[KIỂM THỬ XUNG ĐỘT - BƯỚC 6] Bắt đầu vào/rời phòng '" + room + "' liên tục ("
                + rounds + " vòng, độ trễ " + delayMs + " ms)...");

        Thread t = new Thread(() -> {
            try {
                for (int i = 1; i <= rounds && stressRunning && isConnected(); i++) {
                    enqueueRawLine("/join " + room);
                    Thread.sleep(delayMs);
                    if (!stressRunning || !isConnected()) {
                        break;
                    }
                    enqueueRawLine("/leave");
                    Thread.sleep(delayMs);
                }
                if (isConnected()) {
                    pendingActions.offer(new String[]{"JOIN", room});
                    enqueueRawLine("/join " + room);
                }
                listener.onSystemLog("[KIỂM THỬ XUNG ĐỘT] Đã hoàn tất chuỗi vào/rời phòng liên tục.");
            } catch (InterruptedException ignored) {
            } finally {
                stressRunning = false;
            }
        }, "Client-StressJoinLeave");
        t.setDaemon(true);
        t.start();
    }

    public void stopStressTest() {
        if (stressRunning) {
            stressRunning = false;
            listener.onSystemLog("[KIỂM THỬ XUNG ĐỘT] Đã gửi tín hiệu dừng kiểm thử vào/rời phòng.");
        }
    }
}
