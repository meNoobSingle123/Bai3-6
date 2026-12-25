package nhom07.client;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Scanner;

/**
 * Phiên bản Giao diện Dòng lệnh (Console) thuần Tiếng Việt UTF-8 của Máy trạm đa tuyến.
 * Hỗ trợ tham số dòng lệnh theo R3: java nhom07.client.ChatClientConsole <địa_chỉ_máy_chủ> <cổng>
 *
 * Nhóm thực hiện: Nhóm 07 | Bài 03 + Bài 06 (Đề BT03)
 */
public class ChatClientConsole {

    public static void main(String[] args) {
        System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));
        System.setErr(new PrintStream(System.err, true, StandardCharsets.UTF_8));

        System.out.println("====================================================================");
        System.out.println("  [NHÓM 07] ỨNG DỤNG TRÒ CHUYỆN ĐA TUYẾN (DÒNG LỆNH UTF-8) - BT03");
        System.out.println("  Nhóm thực hiện: Nhóm 07 | Cổng TCP: 7007 | UDP: 8007 | Chuẩn UTF-8");
        System.out.println("====================================================================");

        ClientListener consoleListener = new ClientListener() {
            @Override
            public void onConnected(String localEndpoint, String resolvedServerInfo) {
                System.out.println("[ĐÃ KẾT NỐI] Máy trạm: " + localEndpoint + " -> Máy chủ: " + resolvedServerInfo);
            }

            @Override
            public void onDisconnected(String reason, boolean unexpected) {
                System.out.println((unexpected ? "\n[CẢNH BÁO MẤT MẠNG] " : "\n[NGẮT KẾT NỐI] ") + reason);
                if (unexpected) {
                    System.out.println("-> Gõ '/ketnoilai' (hoặc '/reconnect') để kết nối lại, hoặc '/thoat' để thoát.");
                }
            }

            @Override
            public void onServerLineReceived(String line) {
                System.out.println(line);
            }

            @Override
            public void onSystemLog(String message) {
                System.out.println(message);
            }

            @Override
            public void onAutoStatsUpdated(List<AutoMessageTracker.SenderStats> statsList, int totalFromOthers) {
                // Báo cáo văn bản sẽ tự động in khi hoàn tất /tudong hoặc gõ /thongke
            }

            @Override
            public void onNetOutput(String line) {
                System.out.println(line);
            }
        };

        ChatClientEngine engine = new ChatClientEngine(consoleListener);
        Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8.name());

        String host;
        int port;
        if (args.length >= 1) {
            host = args[0];
            port = (args.length >= 2) ? Integer.parseInt(args[1]) : ClientConfig.DEFAULT_TCP_PORT;
        } else {
            System.out.print("Dò tìm Máy chủ trong mạng nội bộ qua UDP cổng " + ClientConfig.DEFAULT_UDP_PORT + "? (c/k) [k]: ");
            String ans = scanner.nextLine().trim();
            NetworkDiagnosticRunner.DiscoveredServer found = null;
            if (ans.equalsIgnoreCase("c") || ans.equalsIgnoreCase("y")) {
                found = NetworkDiagnosticRunner.discoverServerViaUdp(
                        ClientConfig.DEFAULT_UDP_PORT, ClientConfig.UDP_TIMEOUT_MS, System.out::println);
            }
            if (found != null) {
                host = found.ipAddress;
                port = found.tcpPort;
            } else {
                System.out.print("Nhập địa chỉ IP hoặc tên Máy chủ (Enter = localhost): ");
                String h = scanner.nextLine().trim();
                host = h.isEmpty() ? "localhost" : h;
                System.out.print("Nhập cổng TCP Máy chủ (Enter = " + ClientConfig.DEFAULT_TCP_PORT + "): ");
                String p = scanner.nextLine().trim();
                port = p.isEmpty() ? ClientConfig.DEFAULT_TCP_PORT : Integer.parseInt(p);
            }
        }

        engine.connect(host, port, false);
        System.out.println("Lệnh Tiếng Việt: /ten <tên> | /vao <phòng> | /roi | /dsphong | /thanhvien | /tracuu <tên> | /rieng <tên> <nội_dung>");
        System.out.println("                 /tudong 20 | /thongke | /xoathongke | /xungdot lop 40 30 | /dungxungdot");
        System.out.println("                 /mang [ping|tracert|ip] [máy_chủ] | /dotim | /ketnoilai | /trogiup | /thoat");

        while (true) {
            if (!scanner.hasNextLine()) {
                break;
            }
            String line = scanner.nextLine().trim();
            if (line.isEmpty()) {
                continue;
            }
            engine.handleUserCommand(line);
            if (line.equalsIgnoreCase("/quit") || line.equalsIgnoreCase("/thoat")) {
                break;
            }
        }
    }
}
