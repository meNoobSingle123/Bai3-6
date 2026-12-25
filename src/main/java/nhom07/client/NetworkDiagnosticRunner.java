package nhom07.client;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.SocketTimeoutException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Công cụ chẩn đoán mạng cho Máy trạm BT03:
 *  1. Tìm Máy chủ qua quảng bá UDP ("WHERE_IS_CHAT_G07", cổng 8007, chờ tối đa 3 giây).
 *  2. Phân giải tên máy / địa chỉ IP bằng InetAddress.getByName().
 *  3. Chẩn đoán mạng dùng ProcessBuilder chạy ping, tracert/traceroute và ipconfig/ifconfig theo thời gian thực trên tuyến nền.
 *
 * Nhóm thực hiện: Nhóm 07 | Bài 03 + Bài 06 (Đề BT03)
 */
public final class NetworkDiagnosticRunner {

    public static final class DiscoveredServer {
        public final String ipAddress;
        public final int tcpPort;
        public final String rawResponse;

        public DiscoveredServer(String ipAddress, int tcpPort, String rawResponse) {
            this.ipAddress = ipAddress;
            this.tcpPort = tcpPort;
            this.rawResponse = rawResponse;
        }
    }

    private NetworkDiagnosticRunner() {
    }

    public static boolean isWindows() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        return os.contains("win");
    }

    public static boolean isMac() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        return os.contains("mac");
    }

    /**
     * Phát gói quảng bá UDP "WHERE_IS_CHAT_G07" tới cổng 8007 (thời gian chờ 3 giây - R6).
     */
    public static DiscoveredServer discoverServerViaUdp(int udpPort, int timeoutMs, Consumer<String> logger) {
        if (logger != null) {
            logger.accept("[DÒ TÌM MÁY CHỦ] Đang phát tín hiệu quảng bá UDP '" + ClientConfig.UDP_DISCOVERY_REQUEST
                    + "' tới cổng " + udpPort + " (chờ tối đa " + timeoutMs + " ms)...");
        }
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setBroadcast(true);
            socket.setSoTimeout(timeoutMs);

            byte[] reqBytes = ClientConfig.UDP_DISCOVERY_REQUEST.getBytes(StandardCharsets.UTF_8);
            List<InetAddress> targets = getBroadcastTargets();
            for (InetAddress target : targets) {
                try {
                    socket.send(new DatagramPacket(reqBytes, reqBytes.length, target, udpPort));
                } catch (IOException ignored) {
                }
            }

            byte[] recvBuf = new byte[512];
            DatagramPacket reply = new DatagramPacket(recvBuf, recvBuf.length);
            socket.receive(reply);

            String responseText = new String(
                    reply.getData(), reply.getOffset(), reply.getLength(), StandardCharsets.UTF_8).trim();
            int tcpPort = parseTcpPort(responseText, ClientConfig.DEFAULT_TCP_PORT);
            String serverIp = reply.getAddress().getHostAddress();

            if (logger != null) {
                logger.accept("[DÒ TÌM MÁY CHỦ] Thành công! Tìm thấy máy chủ tại " + serverIp
                        + ":" + reply.getPort() + " -> '" + responseText + "' (Cổng TCP: " + tcpPort + ")");
            }
            return new DiscoveredServer(serverIp, tcpPort, responseText);
        } catch (SocketTimeoutException e) {
            if (logger != null) {
                logger.accept("[DÒ TÌM MÁY CHỦ] Hết thời gian chờ (" + timeoutMs + " ms) — Không nhận được phản hồi quảng bá UDP.");
                logger.accept("[GỢI Ý KẾT NỐI] Quảng bá UDP không đi qua bộ định tuyến hoặc hai mạng khác nhau -> Vui lòng nhập trực tiếp địa chỉ IP hoặc tên máy chủ rồi bấm 'Kết nối'.");
            }
        } catch (IOException e) {
            if (logger != null) {
                logger.accept("[DÒ TÌM MÁY CHỦ] Lỗi mạng khi dò tìm: " + e.getMessage());
            }
        }
        return null;
    }

    private static int parseTcpPort(String responseText, int fallbackPort) {
        if (responseText == null || responseText.isEmpty()) {
            return fallbackPort;
        }
        if (responseText.startsWith(ClientConfig.UDP_DISCOVERY_RESPONSE_PREFIX)) {
            String rest = responseText.substring(ClientConfig.UDP_DISCOVERY_RESPONSE_PREFIX.length()).trim();
            try {
                return Integer.parseInt(rest);
            } catch (NumberFormatException ignored) {
            }
        }
        String[] tokens = responseText.split("[:\\s]+");
        for (int i = tokens.length - 1; i >= 0; i--) {
            try {
                int p = Integer.parseInt(tokens[i]);
                if (p > 0 && p <= 65535) {
                    return p;
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return fallbackPort;
    }

    private static List<InetAddress> getBroadcastTargets() {
        Set<InetAddress> set = new LinkedHashSet<>();
        try {
            Enumeration<NetworkInterface> nifs = NetworkInterface.getNetworkInterfaces();
            while (nifs != null && nifs.hasMoreElements()) {
                NetworkInterface nif = nifs.nextElement();
                if (!nif.isUp() || nif.isLoopback()) {
                    continue;
                }
                for (InterfaceAddress ia : nif.getInterfaceAddresses()) {
                    if (ia.getBroadcast() != null) {
                        set.add(ia.getBroadcast());
                    }
                }
            }
            set.add(InetAddress.getByName("255.255.255.255"));
        } catch (Exception ignored) {
        }
        return new ArrayList<>(set);
    }

    public static String describeResolvedHost(String host) throws IOException {
        InetAddress addr = InetAddress.getByName(host);
        return addr.getHostName() + " (" + addr.getHostAddress() + ")";
    }

    /**
     * Thực thi lệnh hệ thống (ping / tracert / ipconfig) bằng ProcessBuilder trên tuyến riêng theo thời gian thực.
     */
    public static Thread runNetCommandAsync(String mode, String targetHost, Consumer<String> outputConsumer) {
        Thread t = new Thread(() -> {
            String normalized = (mode == null) ? "all" : mode.trim().toLowerCase(Locale.ROOT);
            if (normalized.equals("ip") || normalized.equals("ipconfig") || normalized.equals("ifconfig")) {
                List<String> cmd;
                if (isWindows()) {
                    cmd = Arrays.asList("ipconfig");
                } else if (isMac()) {
                    cmd = Arrays.asList("ifconfig");
                } else {
                    cmd = Arrays.asList("ip", "addr");
                }
                executeProcess(cmd, "XEM CẤU HÌNH ĐỊA CHỈ MẠNG MÁY TRẠM (" + String.join(" ", cmd) + ")", outputConsumer);
                return;
            }

            String host = (targetHost == null || targetHost.trim().isEmpty()) ? "localhost" : targetHost.trim();
            String resolvedIp = host;
            try {
                InetAddress addr = InetAddress.getByName(host);
                resolvedIp = addr.getHostAddress();
                outputConsumer.accept("[CHẨN ĐOÁN MẠNG] Phân giải địa chỉ máy chủ: " + host + " -> " + addr.getHostName()
                        + " (" + resolvedIp + ")");
            } catch (IOException e) {
                outputConsumer.accept("[CHẨN ĐOÁN MẠNG] Không thể phân giải tên máy '" + host + "': " + e.getMessage());
                return;
            }

            if (normalized.equals("ping") || normalized.equals("all")) {
                List<String> pingCmd = isWindows()
                        ? Arrays.asList("ping", "-n", "4", resolvedIp)
                        : Arrays.asList("ping", "-c", "4", resolvedIp);
                executeProcess(pingCmd, "KIỂM TRA ĐỘ TRỄ PHẢN HỒI TỚI MÁY CHỦ (" + resolvedIp + ")", outputConsumer);
            }

            if (normalized.equals("tracert") || normalized.equals("traceroute") || normalized.equals("all")) {
                List<String> traceCmd = isWindows()
                        ? Arrays.asList("tracert", "-d", "-h", "15", resolvedIp)
                        : Arrays.asList("traceroute", "-n", "-m", "15", resolvedIp);
                executeProcess(traceCmd, "DÒ ĐƯỜNG TRUYỀN MẠNG TỚI MÁY CHỦ (" + resolvedIp + ")", outputConsumer);
            }
        }, "NetDiagnostic-Thread");
        t.setDaemon(true);
        t.start();
        return t;
    }

    private static void executeProcess(List<String> command, String title, Consumer<String> outputConsumer) {
        outputConsumer.accept("\n━━━ [BẮT ĐẦU] " + title + " ━━━");
        outputConsumer.accept("Lệnh thực thi: " + String.join(" ", command));
        try {
            ProcessBuilder pb = new ProcessBuilder(command);
            pb.redirectErrorStream(true);
            Process process = pb.start();

            Charset consoleCharset = isWindows() ? Charset.defaultCharset() : StandardCharsets.UTF_8;
            try (BufferedReader br = new BufferedReader(new InputStreamReader(process.getInputStream(), consoleCharset))) {
                String line;
                while ((line = br.readLine()) != null) {
                    outputConsumer.accept(line);
                }
            }
            int exitCode = process.waitFor();
            outputConsumer.accept("━━━ [HOÀN TẤT] " + title + " | Mã kết thúc: " + exitCode + " ━━━");
        } catch (Exception e) {
            outputConsumer.accept("[LỖI CHẨN ĐOÁN] Không chạy được lệnh '" + String.join(" ", command) + "': " + e.getMessage());
        }
    }
}
