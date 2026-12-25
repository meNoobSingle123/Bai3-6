package nhom07.bt03.protocol;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import nhom07.bt03.server.ServerConfig;
import nhom07.bt03.server.ServerLogger;

/**
 * ============================================================================
 * PHẦN 2 - DỊCH VỤ TÌM SERVER QUA UDP BROADCAST (NÂNG CAO - CỔNG UDP 8007)
 * Sinh viên thực hiện : Nguyễn Bùi Minh Phi
 * MSSV                : 2380601665
 * Lớp                 : 23DTHE4 - Nhóm 07
 * ============================================================================
 * Lắng nghe gói tin UDP broadcast "WHERE_IS_CHAT_G07" trên cổng 8007.
 * Khi nhận đúng thông điệp:
 * - Ghi log IP/tên máy/cổng của Client (chuẩn R4).
 * - Gửi phản hồi "CHAT_SERVER_G07 <TCP_PORT>" về đúng địa chỉ người hỏi.
 * Dùng setSoTimeout(2000) theo yêu cầu R6 để tuyến có thể dừng an toàn khi tắt Server.
 */
public class UdpDiscoveryService implements Runnable {

    private final int udpPort;
    private final int tcpPort;
    private volatile boolean running = true;
    private DatagramSocket socket;

    public UdpDiscoveryService(int udpPort, int tcpPort) {
        this.udpPort = udpPort;
        this.tcpPort = tcpPort;
    }

    @Override
    public void run() {
        try {
            socket = new DatagramSocket(udpPort);
            socket.setBroadcast(true);
            socket.setSoTimeout(2000); // R6: dùng setSoTimeout cho UDP

            ServerLogger.info("UDP Discovery đang lắng nghe trên cổng " + udpPort
                    + " (chờ chuỗi: " + ServerConfig.UDP_DISCOVERY_REQUEST + ")");

            byte[] buffer = new byte[512];
            while (running) {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                try {
                    socket.receive(packet);
                    String received = new String(packet.getData(), 0, packet.getLength(), StandardCharsets.UTF_8).trim();
                    InetAddress clientAddr = packet.getAddress();
                    int clientPort = packet.getPort();

                    if (ServerConfig.UDP_DISCOVERY_REQUEST.equals(received)) {
                        String reply = ServerConfig.UDP_DISCOVERY_RESPONSE_PREFIX + tcpPort;
                        byte[] replyBytes = reply.getBytes(StandardCharsets.UTF_8);
                        DatagramPacket replyPacket = new DatagramPacket(replyBytes, replyBytes.length, clientAddr, clientPort);
                        socket.send(replyPacket);

                        ServerLogger.clientEvent(clientAddr, clientPort, "UDP-Discovery",
                                "Nhận '" + received + "' -> phản hồi '" + reply + "'");
                    }
                } catch (SocketTimeoutException ignored) {
                    // Timeout định kỳ để kiểm tra cờ running
                } catch (SocketException e) {
                    if (running) {
                        ServerLogger.error("Lỗi Socket UDP Discovery", e);
                    }
                } catch (IOException e) {
                    if (running) {
                        ServerLogger.error("Lỗi I/O UDP Discovery", e);
                    }
                }
            }
        } catch (SocketException e) {
            ServerLogger.error("Không thể mở cổng UDP " + udpPort, e);
        } finally {
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
            ServerLogger.info("UDP Discovery đã dừng.");
        }
    }

    public void stop() {
        running = false;
        if (socket != null && !socket.isClosed()) {
            socket.close();
        }
    }
}
