package nhom07.client;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Máy chủ thử nghiệm nội bộ chuẩn UTF-8 (tích hợp sẵn để tự kiểm thử trò chuyện Tiếng Việt nhiều cửa sổ
 * ngay trên một máy khi chưa kết nối với máy chủ của nhóm).
 * Tuân thủ đúng giao thức BT03 Nhóm 07: TCP 7007 (UTF-8) + Quảng bá UDP 8007 (WHERE_IS_CHAT_G07).
 *
 * Nhóm thực hiện: Nhóm 07 | Bài 03 + Bài 06 (Đề BT03)
 */
public final class LocalDemoServer {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final int MAX_ROOM_HISTORY = 10;

    private volatile boolean running = false;
    private ServerSocket tcpServer;
    private DatagramSocket udpServer;
    private int tcpPort = ClientConfig.DEFAULT_TCP_PORT;

    private final AtomicInteger guestCounter = new AtomicInteger(1);
    private final List<ClientSession> allSessions = new CopyOnWriteArrayList<>();
    private final Map<String, CopyOnWriteArrayList<ClientSession>> rooms = new ConcurrentHashMap<>();
    private final Map<String, Deque<String>> roomHistory = new ConcurrentHashMap<>();

    public synchronized boolean isRunning() {
        return running && tcpServer != null && !tcpServer.isClosed();
    }

    public int getTcpPort() {
        return tcpPort;
    }

    public synchronized String start(int port) {
        if (isRunning()) {
            return "Máy chủ thử nghiệm đã đang hoạt động tại cổng " + this.tcpPort;
        }
        try {
            this.tcpServer = new ServerSocket(port);
            this.tcpPort = port;
            this.running = true;

            // Khởi tạo sẵn các phòng mẫu Tiếng Việt
            rooms.computeIfAbsent("lop", k -> new CopyOnWriteArrayList<>());
            rooms.computeIfAbsent("nhom07", k -> new CopyOnWriteArrayList<>());
            rooms.computeIfAbsent("thao-luan", k -> new CopyOnWriteArrayList<>());

            Thread acceptThread = new Thread(this::acceptLoop, "LocalDemoServer-TCP");
            acceptThread.setDaemon(true);
            acceptThread.start();

            startUdpResponder();
            return null; // Thành công
        } catch (IOException e) {
            this.running = false;
            return "Không thể mở cổng " + port + " (có thể đã có máy chủ khác đang chạy trên cổng này): " + e.getMessage();
        }
    }

    private void startUdpResponder() {
        try {
            this.udpServer = new DatagramSocket(ClientConfig.DEFAULT_UDP_PORT);
            Thread udpThread = new Thread(() -> {
                byte[] buf = new byte[512];
                while (running && udpServer != null && !udpServer.isClosed()) {
                    try {
                        DatagramPacket packet = new DatagramPacket(buf, buf.length);
                        udpServer.receive(packet);
                        String msg = new String(packet.getData(), packet.getOffset(), packet.getLength(), StandardCharsets.UTF_8).trim();
                        if (ClientConfig.UDP_DISCOVERY_REQUEST.equals(msg)) {
                            byte[] resp = (ClientConfig.UDP_DISCOVERY_RESPONSE_PREFIX + tcpPort).getBytes(StandardCharsets.UTF_8);
                            DatagramPacket reply = new DatagramPacket(resp, resp.length, packet.getAddress(), packet.getPort());
                            udpServer.send(reply);
                        }
                    } catch (IOException ignored) {
                    }
                }
            }, "LocalDemoServer-UDP");
            udpThread.setDaemon(true);
            udpThread.start();
        } catch (IOException ignored) {
            // Bỏ qua nếu cổng UDP 8007 đã được tiến trình khác giữ
        }
    }

    public synchronized void stop() {
        running = false;
        try {
            if (udpServer != null && !udpServer.isClosed()) {
                udpServer.close();
            }
        } catch (Exception ignored) {
        }
        for (ClientSession s : allSessions) {
            s.closeQuietly();
        }
        allSessions.clear();
        rooms.clear();
        roomHistory.clear();
        try {
            if (tcpServer != null && !tcpServer.isClosed()) {
                tcpServer.close();
            }
        } catch (IOException ignored) {
        }
    }

    private void acceptLoop() {
        while (running && tcpServer != null && !tcpServer.isClosed()) {
            try {
                Socket clientSocket = tcpServer.accept();
                ClientSession session = new ClientSession(clientSocket);
                allSessions.add(session);
                Thread t = new Thread(session, "LocalDemo-Session-" + session.nickname);
                t.setDaemon(true);
                t.start();
            } catch (IOException e) {
                if (!running) {
                    break;
                }
            }
        }
    }

    private ClientSession findByNick(String nick) {
        if (nick == null) {
            return null;
        }
        for (ClientSession s : allSessions) {
            if (nick.equalsIgnoreCase(s.nickname)) {
                return s;
            }
        }
        return null;
    }

    private void addHistory(String room, String formattedLine) {
        Deque<String> history = roomHistory.computeIfAbsent(room, k -> new ArrayDeque<>());
        synchronized (history) {
            if (history.size() >= MAX_ROOM_HISTORY) {
                history.pollFirst();
            }
            history.offerLast(formattedLine);
        }
    }

    private List<String> getHistorySnapshot(String room) {
        Deque<String> history = roomHistory.get(room);
        if (history == null) {
            return new ArrayList<>();
        }
        synchronized (history) {
            return new ArrayList<>(history);
        }
    }

    private void broadcastToRoom(String room, String line, boolean recordHistory) {
        if (recordHistory) {
            addHistory(room, line);
        }
        CopyOnWriteArrayList<ClientSession> members = rooms.get(room);
        if (members != null) {
            for (ClientSession member : members) {
                member.sendLine(line);
            }
        }
    }

    private final class ClientSession implements Runnable {
        private final Socket socket;
        private BufferedReader in;
        private PrintWriter out;
        private volatile String nickname;
        private volatile String currentRoom = null;
        private boolean greetedByAssistant = false;

        ClientSession(Socket socket) {
            this.socket = socket;
            this.nickname = "Khách_" + guestCounter.getAndIncrement();
        }

        void sendLine(String line) {
            PrintWriter w = this.out;
            if (w != null) {
                w.println(line);
            }
        }

        void closeQuietly() {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }

        @Override
        public void run() {
            try {
                in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);

                sendLine("[G07] Chào mừng bạn đến với Máy chủ Trò chuyện Tiếng Việt Nhóm 07 (UTF-8)!");

                String raw;
                while (running && (raw = in.readLine()) != null) {
                    String line = raw.trim();
                    if (line.isEmpty()) {
                        continue;
                    }
                    if (!handleCommand(line)) {
                        break;
                    }
                }
            } catch (IOException ignored) {
            } finally {
                leaveCurrentRoom(false);
                allSessions.remove(this);
                closeQuietly();
            }
        }

        private boolean handleCommand(String line) {
            if (line.equalsIgnoreCase("/ping")) {
                sendLine("PONG");
                return true;
            }
            if (line.equalsIgnoreCase("/quit")) {
                sendLine("BYE");
                return false;
            }

            if (line.startsWith("/nick ")) {
                String newNick = line.substring(6).trim();
                if (newNick.isEmpty() || newNick.contains(" ")) {
                    sendLine("ERR Biệt danh không hợp lệ (không được để trống hoặc chứa khoảng trắng).");
                    return true;
                }
                ClientSession existing = findByNick(newNick);
                if (existing != null && existing != this) {
                    sendLine("ERR Biệt danh '" + newNick + "' đã có người sử dụng, vui lòng chọn tên khác.");
                    return true;
                }
                String oldNick = this.nickname;
                this.nickname = newNick;
                sendLine("OK Đã đặt biệt danh thành: " + newNick);
                if (currentRoom != null && !oldNick.equals(newNick)) {
                    broadcastToRoom(currentRoom, "[Thông báo phòng " + currentRoom + "] '" + oldNick
                            + "' đã đổi biệt danh thành '" + newNick + "'.", false);
                }
                return true;
            }

            if (line.startsWith("/join ")) {
                String targetRoom = line.substring(6).trim();
                if (targetRoom.isEmpty() || targetRoom.contains(" ")) {
                    sendLine("ERR Tên phòng không hợp lệ.");
                    return true;
                }
                if (targetRoom.equals(currentRoom)) {
                    sendLine("OK Bạn đang ở sẵn trong phòng [" + targetRoom + "].");
                    return true;
                }
                leaveCurrentRoom(false);
                CopyOnWriteArrayList<ClientSession> roomMembers = rooms.computeIfAbsent(targetRoom, k -> new CopyOnWriteArrayList<>());
                roomMembers.add(this);
                currentRoom = targetRoom;
                sendLine("OK Đã tham gia phòng [" + targetRoom + "] (Số thành viên hiện tại: " + roomMembers.size() + ").");

                List<String> history = getHistorySnapshot(targetRoom);
                if (!history.isEmpty()) {
                    sendLine("[Lịch sử phòng " + targetRoom + " — " + history.size() + " tin gần nhất]");
                    for (String h : history) {
                        sendLine("  (Lịch sử) " + h);
                    }
                }

                broadcastToRoom(targetRoom, "[Phòng " + targetRoom + "] Thành viên '" + nickname + "' vừa tham gia phòng.", false);

                if (!greetedByAssistant && roomMembers.size() == 1) {
                    greetedByAssistant = true;
                    sendLine("[" + targetRoom + "] Trợ_Lý_Nhóm07: Xin chào " + nickname
                            + "! Bạn có thể gõ tin nhắn Tiếng Việt có dấu ngay bên dưới, hoặc bấm 'Mở thêm cửa sổ' ở thanh trên để trò chuyện trực tiếp giữa nhiều người.");
                }
                return true;
            }

            if (line.equalsIgnoreCase("/leave")) {
                if (currentRoom == null) {
                    sendLine("ERR Bạn hiện chưa tham gia phòng nào.");
                } else {
                    String old = currentRoom;
                    leaveCurrentRoom(true);
                    sendLine("OK Đã rời khỏi phòng [" + old + "].");
                }
                return true;
            }

            if (line.equalsIgnoreCase("/rooms")) {
                StringBuilder sb = new StringBuilder("ROOMS");
                for (Map.Entry<String, CopyOnWriteArrayList<ClientSession>> e : rooms.entrySet()) {
                    sb.append(" ").append(e.getKey()).append("(").append(e.getValue().size()).append(")");
                }
                sendLine(sb.toString());
                return true;
            }

            if (line.equalsIgnoreCase("/who")) {
                if (currentRoom == null) {
                    sendLine("ERR Vui lòng vào một phòng trước khi xem danh sách thành viên.");
                    return true;
                }
                CopyOnWriteArrayList<ClientSession> members = rooms.get(currentRoom);
                List<String> names = new ArrayList<>();
                if (members != null) {
                    for (ClientSession m : members) {
                        names.add(m.nickname);
                    }
                }
                sendLine("[Thành viên phòng " + currentRoom + " (" + names.size() + ")]: " + String.join(", ", names));
                return true;
            }

            if (line.startsWith("/whois ")) {
                String targetName = line.substring(7).trim();
                ClientSession target = findByNick(targetName);
                if (target == null) {
                    sendLine("ERR Không tìm thấy thành viên có biệt danh '" + targetName + "'.");
                } else {
                    String ip = target.socket.getInetAddress().getHostAddress();
                    String host = target.socket.getInetAddress().getHostName();
                    int port = target.socket.getPort();
                    String r = (target.currentRoom != null) ? target.currentRoom : "Chưa vào phòng";
                    sendLine("[Thông tin thành viên] Biệt danh: " + target.nickname
                            + " | Địa chỉ: " + host + " (" + ip + "):" + port
                            + " | Phòng hiện tại: " + r);
                }
                return true;
            }

            if (line.startsWith("/pm ")) {
                String rest = line.substring(4).trim();
                int sp = rest.indexOf(' ');
                if (sp <= 0 || sp >= rest.length() - 1) {
                    sendLine("ERR Cú pháp nhắn riêng: /rieng <biệt_danh_nhận> <nội_dung>");
                    return true;
                }
                String toNick = rest.substring(0, sp).trim();
                String content = rest.substring(sp + 1).trim();
                ClientSession receiver = findByNick(toNick);
                if (receiver == null) {
                    sendLine("ERR Không tìm thấy người nhận '" + toNick + "'.");
                } else {
                    receiver.sendLine("[Tin riêng từ " + this.nickname + "]: " + content);
                    sendLine("[Tin riêng gửi tới " + receiver.nickname + "]: " + content);
                }
                return true;
            }

            if (line.startsWith("/")) {
                sendLine("ERR Lệnh không xác định: " + line);
                return true;
            }

            // Tin nhắn trò chuyện Tiếng Việt thông thường hoặc tin AUTO#
            if (currentRoom == null) {
                // Tự động đưa vào phòng mặc định 'lop' để trải nghiệm chat Tiếng Việt mượt mà
                CopyOnWriteArrayList<ClientSession> roomMembers = rooms.computeIfAbsent("lop", k -> new CopyOnWriteArrayList<>());
                roomMembers.add(this);
                currentRoom = "lop";
                sendLine("OK Tự động tham gia phòng mặc định [lop].");
            }

            String room = currentRoom;
            boolean isAuto = line.startsWith("AUTO#");
            String broadcastLine = "[" + room + "] " + nickname + ": " + line;
            broadcastToRoom(room, broadcastLine, !isAuto);

            // Nếu chỉ có 1 người đang thử nghiệm một mình và gửi tin Tiếng Việt thật (không phải AUTO#),
            // Trợ lý phản hồi thân thiện để người dùng kiểm chứng hiển thị hội thoại 2 chiều
            CopyOnWriteArrayList<ClientSession> members = rooms.get(room);
            if (!isAuto && members != null && members.size() == 1 && allSessions.size() == 1) {
                String time = LocalTime.now().format(TIME_FMT);
                sendLine("[" + room + "] Trợ_Lý_Nhóm07: Đã nhận rõ tin nhắn Tiếng Việt của "
                        + nickname + " lúc " + time + " — \"" + line + "\"");
            }
            return true;
        }

        private void leaveCurrentRoom(boolean announce) {
            String r = this.currentRoom;
            if (r != null) {
                this.currentRoom = null;
                CopyOnWriteArrayList<ClientSession> members = rooms.get(r);
                if (members != null) {
                    members.remove(this);
                    if (announce) {
                        broadcastToRoom(r, "[Phòng " + r + "] Thành viên '" + nickname + "' đã rời khỏi phòng.", false);
                    }
                }
            }
        }
    }
}
