package nhom07.bt03.server;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import nhom07.bt03.protocol.CommandProcessor;

/**
 * ============================================================================
 * PHẦN 1 - TUYẾN PHỤC VỤ TỪNG CLIENT (MỖI CLIENT 1 TUYẾN - R1, R4, R6)
 * Sinh viên thực hiện : Đỗ Mạnh Duy
 * MSSV                : 2380600329
 * Lớp                 : 23DTHE4 - Nhóm 07
 * ============================================================================
 * - Mỗi Client kết nối TCP được phục vụ bởi một tuyến riêng (ClientHandler).
 * - Đọc/ghi dòng văn bản chuẩn UTF-8 (R5).
 * - Khi client mất mạng đột ngột (SocketTimeoutException, IOException, readLine==null),
 *   tự động đóng socket, xóa khỏi phòng/danh sách dùng chung và không làm sập Server (R6).
 */
public class ClientHandler implements Runnable {

    private final Socket socket;
    private final RoomManager roomManager;
    private final CommandProcessor commandProcessor;
    private final Object sendLock = new Object();

    private BufferedReader reader;
    private PrintWriter writer;

    private volatile String nickname;
    private volatile ChatRoom currentRoom;
    private volatile boolean running = true;

    public ClientHandler(Socket socket, RoomManager roomManager, CommandProcessor commandProcessor) {
        this.socket = socket;
        this.roomManager = roomManager;
        this.commandProcessor = commandProcessor;
    }

    @Override
    public void run() {
        String disconnectReason = "thoát bình thường";
        try {
            socket.setKeepAlive(true);
            socket.setSoTimeout(ServerConfig.CLIENT_SO_TIMEOUT_MS);

            reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            writer = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);

            ServerLogger.clientEvent(getInetAddress(), getPort(), nickname, "Kết nối mới được chấp nhận.");

            // Gửi dòng chào bắt buộc của Nhóm 07 ngay khi kết nối
            sendLine(ServerConfig.WELCOME_MESSAGE);

            String line;
            while (running && (line = reader.readLine()) != null) {
                boolean keepAlive = commandProcessor.processLine(this, line);
                if (!keepAlive) {
                    running = false;
                    break;
                }
            }
            if (running) {
                disconnectReason = "client đóng kết nối đột ngột";
            }
        } catch (SocketTimeoutException e) {
            disconnectReason = "hết thời gian chờ (mất mạng/timeout)";
            ServerLogger.clientEvent(getInetAddress(), getPort(), nickname,
                    "Phát hiện mất tín hiệu (SocketTimeoutException): " + e.getMessage());
        } catch (IOException e) {
            disconnectReason = "lỗi kết nối mạng";
            ServerLogger.clientEvent(getInetAddress(), getPort(), nickname,
                    "Mất kết nối đột ngột (IOException): " + e.getMessage());
        } catch (Exception e) {
            disconnectReason = "lỗi xử lý: " + e.getClass().getSimpleName();
            ServerLogger.error("Lỗi trong tuyến phục vụ " + getRemoteEndpoint()
                    + " (SAFE_MODE=" + roomManager.isSafeMode() + ")", e);
            sendLine("ERR Lỗi máy chủ: " + e.getClass().getSimpleName());
        } finally {
            cleanup(disconnectReason);
        }
    }

    /**
     * Gửi một dòng văn bản UTF-8 về client. Đồng bộ ghi trên từng client để
     * hai người gửi cùng lúc không bị trộn ký tự trên cùng 1 PrintWriter.
     */
    public void sendLine(String message) {
        if (writer == null) {
            return;
        }
        if (roomManager.isSafeMode()) {
            synchronized (sendLock) {
                writer.println(message);
                if (writer.checkError()) {
                    running = false;
                }
            }
        } else {
            writer.println(message);
        }
    }

    public void stopHandler() {
        running = false;
        closeSocketQuietly();
    }

    private void cleanup(String reason) {
        running = false;
        try {
            roomManager.removeClientCompletely(this, reason);
        } catch (Exception e) {
            ServerLogger.error("Lỗi khi dọn dẹp phòng cho " + getRemoteEndpoint(), e);
        }
        closeSocketQuietly();
        ServerLogger.clientEvent(getInetAddress(), getPort(), nickname, "Đã đóng kết nối (" + reason + ").");
    }

    private void closeSocketQuietly() {
        try {
            if (reader != null) {
                reader.close();
            }
        } catch (IOException ignored) {
        }
        if (writer != null) {
            writer.close();
        }
        try {
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException ignored) {
        }
    }

    public InetAddress getInetAddress() {
        return socket.getInetAddress();
    }

    public int getPort() {
        return socket.getPort();
    }

    public String getRemoteEndpoint() {
        InetAddress addr = getInetAddress();
        return (addr != null ? addr.getHostAddress() : "unknown") + ":" + getPort();
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public ChatRoom getCurrentRoom() {
        return currentRoom;
    }

    public void setCurrentRoom(ChatRoom currentRoom) {
        this.currentRoom = currentRoom;
    }
}
