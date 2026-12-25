package nhom07.bt03.protocol;

import java.net.InetAddress;
import java.util.List;
import java.util.stream.Collectors;
import nhom07.bt03.server.ChatRoom;
import nhom07.bt03.server.ClientHandler;
import nhom07.bt03.server.RoomManager;
import nhom07.bt03.server.ServerConfig;
import nhom07.bt03.server.ServerLogger;

/**
 * ============================================================================
 * PHẦN 2 - XỬ LÝ GIAO THỨC LỆNH, TIN NHẮN RIÊNG & LỊCH SỬ PHÒNG
 * Sinh viên thực hiện : Nguyễn Bùi Minh Phi
 * MSSV                : 2380601665
 * Lớp                 : 23DTHE4 - Nhóm 07
 * ============================================================================
 * Xử lý toàn bộ các lệnh theo giao thức BT03:
 * - Cơ bản   : /nick, /rooms, /join, <tin nhắn>, /who, /whois, /leave, /quit
 * - Nâng cao : /pm <tên> <nội dung>, gửi lại 10 tin gần nhất khi vào phòng,
 *              thông báo giới hạn 10 người/phòng.
 * - Hỗ trợ R6: /ping -> PONG (heartbeat).
 */
public class CommandProcessor {

    private final RoomManager roomManager;

    public CommandProcessor(RoomManager roomManager) {
        this.roomManager = roomManager;
    }

    /**
     * Xử lý 1 dòng nhận được từ client.
     *
     * @return true nếu tiếp tục giữ kết nối; false nếu client gửi /quit.
     */
    public boolean processLine(ClientHandler client, String rawLine) {
        if (rawLine == null) {
            return false;
        }
        String line = rawLine.trim();
        if (line.isEmpty()) {
            return true;
        }

        // Heartbeat ẩn - không ghi log dày đặc để giữ log demo sạch đẹp
        if (ProtocolConstants.CMD_PING.equalsIgnoreCase(line)) {
            client.sendLine(ProtocolConstants.RESP_PONG);
            return true;
        }

        if (line.startsWith("/")) {
            return handleCommand(client, line);
        } else {
            handleRoomMessage(client, line);
            return true;
        }
    }

    private boolean handleCommand(ClientHandler client, String line) {
        String[] parts = line.split("\\s+", 3);
        String cmd = parts[0].toLowerCase();

        switch (cmd) {
            case ProtocolConstants.CMD_NICK:
                handleNick(client, parts.length >= 2 ? parts[1] : null);
                return true;

            case ProtocolConstants.CMD_ROOMS:
                handleRooms(client);
                return true;

            case ProtocolConstants.CMD_JOIN:
                handleJoin(client, parts.length >= 2 ? parts[1] : null);
                return true;

            case ProtocolConstants.CMD_WHO:
                handleWho(client);
                return true;

            case ProtocolConstants.CMD_WHOIS:
                handleWhois(client, parts.length >= 2 ? parts[1] : null);
                return true;

            case ProtocolConstants.CMD_PM:
                handlePrivateMessage(client, line);
                return true;

            case ProtocolConstants.CMD_LEAVE:
                handleLeave(client);
                return true;

            case ProtocolConstants.CMD_QUIT:
                handleQuit(client);
                return false;

            default:
                client.sendLine(ProtocolConstants.RESP_ERR + " Lệnh không hợp lệ: " + cmd);
                return true;
        }
    }

    private void handleNick(ClientHandler client, String requestedNick) {
        if (requestedNick == null || requestedNick.isBlank()) {
            client.sendLine(ProtocolConstants.RESP_ERR + " Cú pháp: /nick <tên>");
            return;
        }
        if (requestedNick.length() > 30 || requestedNick.contains(" ")) {
            client.sendLine(ProtocolConstants.RESP_ERR + " Tên không được chứa khoảng trắng và tối đa 30 ký tự");
            return;
        }

        String oldNick = client.getNickname();
        boolean ok = roomManager.registerNickname(client, requestedNick);
        if (!ok) {
            client.sendLine(ProtocolConstants.RESP_ERR + " tên đã tồn tại");
            ServerLogger.clientEvent(client.getInetAddress(), client.getPort(), oldNick,
                    "Từ chối /nick " + requestedNick + " (trùng tên).");
            return;
        }

        client.sendLine(ProtocolConstants.RESP_OK + " Đã đặt tên thành: " + requestedNick);
        ServerLogger.clientEvent(client.getInetAddress(), client.getPort(), requestedNick,
                oldNick == null ? "Đặt tên mới: " + requestedNick : "Đổi tên từ " + oldNick + " -> " + requestedNick);
    }

    private void handleRooms(ClientHandler client) {
        List<ChatRoom> roomList = roomManager.getAllRoomsSorted();
        if (roomList.isEmpty()) {
            client.sendLine(ProtocolConstants.RESP_ROOMS + " (chưa có phòng nào)");
        } else {
            String summary = roomList.stream()
                    .map(r -> r.getRoomName() + "(" + r.getMemberCount() + ")")
                    .collect(Collectors.joining(" "));
            client.sendLine(ProtocolConstants.RESP_ROOMS + " " + summary);
        }
        ServerLogger.clientEvent(client.getInetAddress(), client.getPort(), client.getNickname(),
                "Yêu cầu danh sách phòng (/rooms).");
    }

    private void handleJoin(ClientHandler client, String roomName) {
        if (!ensureHasNick(client)) {
            return;
        }
        if (roomName == null || roomName.isBlank()) {
            client.sendLine(ProtocolConstants.RESP_ERR + " Cú pháp: /join <tên_phòng>");
            return;
        }

        ChatRoom joined = roomManager.joinRoom(client, roomName);
        if (joined == null) {
            client.sendLine(ProtocolConstants.RESP_ERR + " Phòng " + roomName
                    + " đã đầy (tối đa " + ServerConfig.MAX_USERS_PER_ROOM + " người)");
            ServerLogger.clientEvent(client.getInetAddress(), client.getPort(), client.getNickname(),
                    "Không thể vào phòng [" + roomName + "] do đã đạt giới hạn " + ServerConfig.MAX_USERS_PER_ROOM + " người.");
            return;
        }

        client.sendLine(ProtocolConstants.RESP_OK + " Đã vào phòng " + roomName
                + " (" + joined.getMemberCount() + "/" + ServerConfig.MAX_USERS_PER_ROOM + ")");

        // Nâng cao: gửi lại tối đa 10 tin nhắn gần nhất của phòng cho người vừa vào (định dạng khớp ChatClientSwing)
        List<String> history = joined.getRecentHistory();
        if (!history.isEmpty()) {
            client.sendLine("[Lịch sử phòng " + roomName + " — " + history.size() + " tin gần nhất]");
            for (String oldMsg : history) {
                client.sendLine("  (Lịch sử) " + oldMsg);
            }
        }

        joined.broadcast("[Phòng " + roomName + "] Thành viên '" + client.getNickname() + "' vừa tham gia phòng.", false);

        ServerLogger.clientEvent(client.getInetAddress(), client.getPort(), client.getNickname(),
                "Tham gia phòng [" + roomName + "] (số thành viên: " + joined.getMemberCount() + ").");
    }

    private void handleRoomMessage(ClientHandler client, String content) {
        if (!ensureHasNick(client)) {
            return;
        }
        ChatRoom room = client.getCurrentRoom();
        if (room == null) {
            client.sendLine(ProtocolConstants.RESP_ERR + " Bạn chưa vào phòng nào. Hãy dùng /join <phòng>");
            return;
        }

        String formatted = "[" + room.getRoomName() + "] " + client.getNickname() + ": " + content;
        boolean isAutoMsg = content.startsWith("AUTO#");
        ServerLogger.clientEvent(client.getInetAddress(), client.getPort(), client.getNickname(),
                "Gửi tin tới phòng [" + room.getRoomName() + "]: " + content);
        room.broadcast(formatted, !isAutoMsg);
    }

    private void handleWho(ClientHandler client) {
        ChatRoom room = client.getCurrentRoom();
        if (room == null) {
            client.sendLine(ProtocolConstants.RESP_ERR + " Bạn chưa ở trong phòng nào");
            return;
        }
        String members = room.getMembersSnapshot().stream()
                .map(m -> m.getNickname() != null ? m.getNickname() : m.getRemoteEndpoint())
                .collect(Collectors.joining(", "));
        client.sendLine(ProtocolConstants.RESP_WHO + " [" + room.getRoomName() + "] ("
                + room.getMemberCount() + "): " + members);
        ServerLogger.clientEvent(client.getInetAddress(), client.getPort(), client.getNickname(),
                "Xem danh sách thành viên phòng [" + room.getRoomName() + "] (/who).");
    }

    private void handleWhois(ClientHandler client, String targetNick) {
        if (targetNick == null || targetNick.isBlank()) {
            client.sendLine(ProtocolConstants.RESP_ERR + " Cú pháp: /whois <tên>");
            return;
        }
        ClientHandler target = roomManager.findUser(targetNick);
        if (target == null) {
            client.sendLine(ProtocolConstants.RESP_ERR + " Không tìm thấy người dùng: " + targetNick);
            return;
        }
        InetAddress addr = target.getInetAddress();
        String ip = (addr != null) ? addr.getHostAddress() : "unknown";
        String host = (addr != null) ? addr.getHostName() : "unknown";
        int port = target.getPort();
        String roomName = (target.getCurrentRoom() != null) ? target.getCurrentRoom().getRoomName() : "(chưa vào phòng)";

        client.sendLine(String.format("%s %s | IP=%s | Host=%s | Port=%d | Room=%s",
                ProtocolConstants.RESP_WHOIS, targetNick, ip, host, port, roomName));
        ServerLogger.clientEvent(client.getInetAddress(), client.getPort(), client.getNickname(),
                "Tra cứu /whois " + targetNick + " -> IP=" + ip + ", Host=" + host + ", Port=" + port);
    }

    private void handlePrivateMessage(ClientHandler client, String fullLine) {
        if (!ensureHasNick(client)) {
            return;
        }
        String[] parts = fullLine.split("\\s+", 3);
        if (parts.length < 3 || parts[2].isBlank()) {
            client.sendLine(ProtocolConstants.RESP_ERR + " Cú pháp: /pm <tên> <nội dung>");
            return;
        }
        String targetNick = parts[1];
        String msgContent = parts[2];

        ClientHandler target = roomManager.findUser(targetNick);
        if (target == null) {
            client.sendLine(ProtocolConstants.RESP_ERR + " Không tìm thấy người dùng: " + targetNick);
            return;
        }

        target.sendLine("[Tin riêng từ " + client.getNickname() + "]: " + msgContent);
        client.sendLine("[Tin riêng gửi tới " + targetNick + "]: " + msgContent);
        ServerLogger.clientEvent(client.getInetAddress(), client.getPort(), client.getNickname(),
                "Gửi tin riêng (/pm) tới " + targetNick + ".");
    }

    private void handleLeave(ClientHandler client) {
        String leftRoom = roomManager.leaveCurrentRoom(client, true);
        if (leftRoom == null) {
            client.sendLine(ProtocolConstants.RESP_ERR + " Bạn chưa ở trong phòng nào");
            return;
        }
        client.sendLine(ProtocolConstants.RESP_OK + " Đã rời phòng " + leftRoom);
        ServerLogger.clientEvent(client.getInetAddress(), client.getPort(), client.getNickname(),
                "Rời phòng [" + leftRoom + "] (/leave).");
    }

    private void handleQuit(ClientHandler client) {
        client.sendLine(ProtocolConstants.RESP_BYE);
        ServerLogger.clientEvent(client.getInetAddress(), client.getPort(), client.getNickname(),
                "Yêu cầu thoát (/quit).");
    }

    private boolean ensureHasNick(ClientHandler client) {
        if (client.getNickname() == null || client.getNickname().isBlank()) {
            client.sendLine(ProtocolConstants.RESP_ERR + " Vui lòng đặt tên trước bằng lệnh /nick <tên>");
            return false;
        }
        return true;
    }
}
