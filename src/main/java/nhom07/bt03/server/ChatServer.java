package nhom07.bt03.server;

import java.io.IOException;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.Enumeration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import nhom07.bt03.protocol.CommandProcessor;
import nhom07.bt03.protocol.UdpDiscoveryService;

/**
 * ============================================================================
 * PHẦN 1 - MÁY CHỦ PHÒNG CHAT ĐA TUYẾN (BT03 - NHÓM 07)
 * Sinh viên thực hiện : Đỗ Mạnh Duy
 * MSSV                : 2380600329
 * Lớp                 : 23DTHE4 - Nhóm 07
 * ============================================================================
 * Cách chạy:
 * - Chế độ an toàn (mặc định, SAFE_MODE = true):
 *       java -cp target/classes nhom07.bt03.server.ChatServer
 * - Chế độ tắt đồng bộ để demo lỗi Bước 6 (SAFE_MODE = false):
 *       java -cp target/classes nhom07.bt03.server.ChatServer --unsafe
 * - Tùy chỉnh timeout phát hiện mất mạng (ms), ví dụ 10 giây:
 *       java -cp target/classes nhom07.bt03.server.ChatServer --timeout=10000
 */
public class ChatServer {

    private final int tcpPort;
    private final int udpPort;
    private final boolean safeMode;

    private final RoomManager roomManager;
    private final CommandProcessor commandProcessor;
    private final List<ClientHandler> activeHandlers = new CopyOnWriteArrayList<>();
    private final AtomicInteger clientThreadSeq = new AtomicInteger(1);

    private volatile boolean running = false;
    private ServerSocket serverSocket;
    private UdpDiscoveryService udpDiscoveryService;
    private Thread udpThread;

    public ChatServer(int tcpPort, int udpPort, boolean safeMode) {
        this.tcpPort = tcpPort;
        this.udpPort = udpPort;
        this.safeMode = safeMode;
        this.roomManager = new RoomManager(safeMode);
        this.commandProcessor = new CommandProcessor(roomManager);
    }

    public void start() throws IOException {
        running = true;
        serverSocket = new ServerSocket(tcpPort);

        System.out.println("=================================================================");
        System.out.println(ServerConfig.WELCOME_MESSAGE);
        System.out.println("Nhóm thực hiện : Nhóm 07 - Lớp 23DTHE4");
        System.out.println("Cổng TCP       : " + tcpPort);
        System.out.println("Cổng UDP       : " + udpPort + " (Broadcast: " + ServerConfig.UDP_DISCOVERY_REQUEST + ")");
        System.out.println("SAFE_MODE      : " + safeMode);
        System.out.println("Client timeout : " + ServerConfig.CLIENT_SO_TIMEOUT_MS + " ms");
        System.out.println("=================================================================");
        printLocalNetworkAddresses();

        ServerLogger.info(ServerConfig.WELCOME_MESSAGE + " đã khởi động (TCP=" + tcpPort
                + ", UDP=" + udpPort + ", SAFE_MODE=" + safeMode + ")");

        // Khởi chạy tuyến UDP Discovery (Phần 2 - Nguyễn Bùi Minh Phi)
        udpDiscoveryService = new UdpDiscoveryService(udpPort, tcpPort);
        udpThread = new Thread(udpDiscoveryService, "G07-UDP-Discovery");
        udpThread.setDaemon(true);
        udpThread.start();

        // Hook dọn dẹp sạch khi nhấn Ctrl+C
        Runtime.getRuntime().addShutdownHook(new Thread(this::stop, "G07-Shutdown-Hook"));

        // Tuyến chính chỉ lắng nghe và chấp nhận kết nối (R1)
        while (running) {
            try {
                Socket clientSocket = serverSocket.accept();
                ClientHandler handler = new ClientHandler(clientSocket, roomManager, commandProcessor);
                activeHandlers.add(handler);

                String threadName = "G07-Client-" + clientThreadSeq.getAndIncrement();
                Thread clientThread = new Thread(() -> {
                    try {
                        handler.run();
                    } finally {
                        activeHandlers.remove(handler);
                    }
                }, threadName);
                clientThread.start();
            } catch (SocketException e) {
                if (running) {
                    ServerLogger.error("Lỗi ServerSocket.accept()", e);
                }
            } catch (IOException e) {
                if (running) {
                    ServerLogger.error("Lỗi I/O khi nhận kết nối mới", e);
                }
            }
        }
    }

    public void stop() {
        if (!running) {
            return;
        }
        running = false;
        ServerLogger.info("Đang dừng " + ServerConfig.WELCOME_MESSAGE + "...");
        if (udpDiscoveryService != null) {
            udpDiscoveryService.stop();
        }
        for (ClientHandler handler : activeHandlers) {
            handler.stopHandler();
        }
        activeHandlers.clear();
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException ignored) {
        }
        ServerLogger.info("Server đã dừng hoàn toàn.");
    }

    public RoomManager getRoomManager() {
        return roomManager;
    }

    private void printLocalNetworkAddresses() {
        try {
            System.out.println("Các địa chỉ mạng đang hoạt động trên máy Server:");
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface nif = interfaces.nextElement();
                if (!nif.isUp() || nif.isLoopback()) {
                    continue;
                }
                Enumeration<InetAddress> addrs = nif.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (addr.getHostAddress().indexOf(':') < 0) { // IPv4
                        System.out.println("  - " + nif.getName() + " : " + addr.getHostAddress()
                                + " (host: " + addr.getHostName() + ")");
                    }
                }
            }
            System.out.println("=================================================================");
        } catch (SocketException e) {
            ServerLogger.warn("Không liệt kê được giao diện mạng: " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        boolean safe = ServerConfig.SAFE_MODE;
        for (String arg : args) {
            if ("--unsafe".equalsIgnoreCase(arg) || "SAFE_MODE=false".equalsIgnoreCase(arg)) {
                safe = false;
            } else if ("--safe".equalsIgnoreCase(arg) || "SAFE_MODE=true".equalsIgnoreCase(arg)) {
                safe = true;
            } else if (arg.startsWith("--timeout=")) {
                try {
                    ServerConfig.CLIENT_SO_TIMEOUT_MS = Integer.parseInt(arg.substring("--timeout=".length()));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        ServerConfig.SAFE_MODE = safe;

        ChatServer server = new ChatServer(ServerConfig.TCP_PORT, ServerConfig.UDP_PORT, safe);
        try {
            server.start();
        } catch (IOException e) {
            ServerLogger.error("Không thể khởi động Server trên cổng " + ServerConfig.TCP_PORT, e);
        }
    }
}
