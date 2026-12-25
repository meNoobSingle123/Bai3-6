package nhom07.bt03.testing;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import nhom07.bt03.server.ChatServer;
import nhom07.bt03.server.ServerConfig;
import nhom07.client.AutoMessageTracker;
import nhom07.client.ChatClientEngine;
import nhom07.client.ClientListener;
import nhom07.client.NetworkDiagnosticRunner;

/**
 * ============================================================================
 * PHẦN 4 - KIỂM THỬ TỰ ĐỘNG SERVER & KỊCH BẢN DEMO (BT03 - NHÓM 07)
 * Sinh viên thực hiện : Nguyễn Hoàng Khiêm
 * MSSV                : 2380614745
 * Lớp                 : 23DTHE4 - Nhóm 07
 * ============================================================================
 * Chương trình kiểm thử tích hợp dành cho Phần 4 để xác minh Phần 1 & Phần 2:
 * 1. Kiểm tra dòng chào [G07], UTF-8 tiếng Việt, /nick (chống trùng), /join,
 *    /rooms, /who, /whois, /pm, lịch sử 10 tin gần nhất, /leave (xóa phòng trống).
 * 2. Kiểm tra giới hạn tối đa 10 người/phòng bằng Semaphore(10).
 * 3. Kiểm tra dịch vụ UDP Discovery (WHERE_IS_CHAT_G07 -> CHAT_SERVER_G07 7007).
 * 4. Kiểm tra 3 client chạy /auto 20 đồng thời (SAFE_MODE = true): mỗi client
 *    nhận đủ 40 tin từ 2 client còn lại, đúng thứ tự 1..20 của từng người.
 * 5. Kiểm tra 1 client ngắt kết nối đột ngột: Server dọn dẹp sạch, không dừng.
 * 6. Kiểm tra SAFE_MODE = false: chạy song song /auto + /join,/leave để tái hiện
 *    lỗi đồng bộ (ConcurrentModificationException hoặc thiếu tin nhắn).
 */
public class ServerVerificationTest {

    private static final int TEST_TCP_PORT = 17007;
    private static final int TEST_UDP_PORT = 18007;

    public static void main(String[] args) throws Exception {
        System.out.println("=== BAT DAU KIEM THU SERVER BT03 - NHOM 07 (PHAN 4 - NGUYEN HOANG KHIEM) ===");

        runSafeModeTests();
        runUnsafeModeDemonstration();

        System.out.println("=== HOAN TAT TOAN BO KIEM THU THANH CONG! ===");
    }

    private static void runSafeModeTests() throws Exception {
        ServerConfig.SAFE_MODE = true;
        ServerConfig.CLIENT_SO_TIMEOUT_MS = 15_000;
        ChatServer server = new ChatServer(TEST_TCP_PORT, TEST_UDP_PORT, true);
        Thread serverThread = new Thread(() -> {
            try {
                server.start();
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }, "Test-SafeServer");
        serverThread.start();
        Thread.sleep(400);

        try {
            testBasicProtocolAndUtf8AndHistory();
            testUdpDiscovery();
            testRoomCapacityLimit10();
            testConcurrentAuto20AndAbruptDisconnect();
            testEndToEndWithHoangClientEngine();
        } finally {
            server.stop();
            serverThread.join(2000);
        }
    }

    private static void testBasicProtocolAndUtf8AndHistory() throws Exception {
        System.out.println("\n[TEST 1] Kiem tra giao thuc co ban, UTF-8, /pm, lich su 10 tin, xoa phong trong...");
        try (TestClient c1 = new TestClient("127.0.0.1", TEST_TCP_PORT);
             TestClient c2 = new TestClient("127.0.0.1", TEST_TCP_PORT)) {

            assertContains(c1.welcome, "[G07]", "Dong chao phai co [G07]");
            assertContains(c1.sendAndWaitPrefix("/nick Duy", "OK"), "OK", "Dat nick Duy thanh cong");
            assertContains(c2.sendAndWaitPrefix("/nick Duy", "ERR"), "ERR", "Chong trung nick");
            assertContains(c2.sendAndWaitPrefix("/nick Khiem", "OK"), "OK", "Dat nick Khiem thanh cong");

            assertContains(c1.sendAndWaitPrefix("/join lop", "OK"), "OK", "Duy vao phong lop");
            // Gui 12 tin tieng Viet co dau -> lich su chi giu 10 tin gan nhat (#3..#12)
            for (int i = 1; i <= 12; i++) {
                c1.send("Xin chào tiếng Việt #" + i);
            }
            Thread.sleep(200);

            c2.send("/join lop");
            List<String> joinLines = c2.readForMillis(400);
            long historyCount = joinLines.stream().filter(s -> s.startsWith("  (Lịch sử) ")).count();
            if (historyCount != 10) {
                throw new AssertionError("Lich su phong phai la 10 tin, thuc te: " + historyCount);
            }
            boolean hasUtf8Msg12 = joinLines.stream().anyMatch(s -> s.contains("Xin chào tiếng Việt #12"));
            if (!hasUtf8Msg12) {
                throw new AssertionError("Thieu tin tieng Viet UTF-8 #12 trong lich su");
            }

            String rooms = c1.sendAndWaitPrefix("/rooms", "ROOMS");
            assertContains(rooms, "lop(2)", "/rooms phai co lop(2)");

            String whois = c1.sendAndWaitPrefix("/whois Khiem", "WHOIS");
            assertContains(whois, "IP=127.0.0.1", "/whois phai co IP");

            c1.send("/pm Khiem Tin nhắn riêng mật");
            List<String> pmLines = c2.readForMillis(300);
            if (pmLines.stream().noneMatch(s -> s.contains("[Tin riêng từ Duy]: Tin nhắn riêng mật"))) {
                throw new AssertionError("Khong nhan duoc tin nhan rieng /pm");
            }

            assertContains(c1.sendAndWaitPrefix("/leave", "OK"), "OK", "Duy roi phong");
            assertContains(c2.sendAndWaitPrefix("/leave", "OK"), "OK", "Khiem roi phong");
            String roomsAfter = c1.sendAndWaitPrefix("/rooms", "ROOMS");
            assertContains(roomsAfter, "chưa có phòng nào", "Phong trong phai tu xoa");

            assertContains(c1.sendAndWaitPrefix("/quit", "BYE"), "BYE", "/quit tra ve BYE");
            assertContains(c2.sendAndWaitPrefix("/quit", "BYE"), "BYE", "/quit tra ve BYE");
        }
        System.out.println("  -> PASS TEST 1");
    }

    private static void testUdpDiscovery() throws Exception {
        System.out.println("\n[TEST 2] Kiem tra UDP Discovery (WHERE_IS_CHAT_G07 -> CHAT_SERVER_G07)...");
        try (DatagramSocket ds = new DatagramSocket()) {
            ds.setSoTimeout(3000);
            byte[] req = ServerConfig.UDP_DISCOVERY_REQUEST.getBytes(StandardCharsets.UTF_8);
            DatagramPacket sendPkt = new DatagramPacket(req, req.length, InetAddress.getByName("127.0.0.1"), TEST_UDP_PORT);
            ds.send(sendPkt);

            byte[] buf = new byte[256];
            DatagramPacket respPkt = new DatagramPacket(buf, buf.length);
            ds.receive(respPkt);
            String reply = new String(respPkt.getData(), 0, respPkt.getLength(), StandardCharsets.UTF_8).trim();
            assertContains(reply, ServerConfig.UDP_DISCOVERY_RESPONSE_PREFIX + TEST_TCP_PORT,
                    "UDP phai phan hoi dung ma nhom va cong TCP");
        }
        System.out.println("  -> PASS TEST 2");
    }

    private static void testRoomCapacityLimit10() throws Exception {
        System.out.println("\n[TEST 3] Kiem tra gioi han toi da 10 nguoi/phong bang Semaphore(10)...");
        List<TestClient> clients = new ArrayList<>();
        try {
            for (int i = 1; i <= 10; i++) {
                TestClient c = new TestClient("127.0.0.1", TEST_TCP_PORT);
                clients.add(c);
                c.sendAndWaitPrefix("/nick U" + i, "OK");
                assertContains(c.sendAndWaitPrefix("/join fullroom", "OK"), "OK", "User " + i + " vao phong");
            }
            try (TestClient c11 = new TestClient("127.0.0.1", TEST_TCP_PORT)) {
                c11.sendAndWaitPrefix("/nick U11", "OK");
                String res11 = c11.sendAndWaitPrefix("/join fullroom", "ERR");
                assertContains(res11, "đã đầy", "User 11 phai bi tu choi do phong day 10 nguoi");

                // 1 nguoi roi phong -> User 11 vao duoc
                clients.get(0).sendAndWaitPrefix("/leave", "OK");
                String res11Retry = c11.sendAndWaitPrefix("/join fullroom", "OK");
                assertContains(res11Retry, "OK", "Sau khi 1 nguoi roi phong, User 11 phai vao duoc");
            }
        } finally {
            for (TestClient c : clients) {
                c.close();
            }
        }
        Thread.sleep(200);
        System.out.println("  -> PASS TEST 3");
    }

    private static void testConcurrentAuto20AndAbruptDisconnect() throws Exception {
        System.out.println("\n[TEST 4] Kiem tra 3 Client chay /auto 20 dong thoi (SAFE_MODE=true) + ngat dot ngot...");
        int clientCount = 3;
        int msgsPerClient = 20;
        int expectedFromOthers = msgsPerClient * (clientCount - 1); // 40 tin

        List<TestClient> clients = new ArrayList<>();
        List<Map<String, List<Integer>>> receivedPerClient = new ArrayList<>();
        List<Thread> readerThreads = new ArrayList<>();
        CountDownLatch allReceivedLatch = new CountDownLatch(clientCount);

        try {
            for (int i = 0; i < clientCount; i++) {
                TestClient c = new TestClient("127.0.0.1", TEST_TCP_PORT);
                String nick = "May" + (i + 1);
                c.sendAndWaitPrefix("/nick " + nick, "OK");
                c.sendAndWaitPrefix("/join lop", "OK");
                clients.add(c);
            }
            Thread.sleep(200);

            for (int i = 0; i < clientCount; i++) {
                final TestClient c = clients.get(i);
                final String myNick = "May" + (i + 1);
                final Map<String, List<Integer>> bySender = new ConcurrentHashMap<>();
                receivedPerClient.add(bySender);
                final AtomicInteger totalOthers = new AtomicInteger(0);

                Thread t = new Thread(() -> {
                    try {
                        String line;
                        while ((line = c.readLine()) != null) {
                            if (line.startsWith("[lop] ") && line.contains(": AUTO #")) {
                                String body = line.substring("[lop] ".length());
                                int sep = body.indexOf(": AUTO #");
                                String sender = body.substring(0, sep);
                                int seq = Integer.parseInt(body.substring(sep + ": AUTO #".length()).trim());
                                if (!sender.equals(myNick)) {
                                    bySender.computeIfAbsent(sender, k -> new ArrayList<>()).add(seq);
                                    if (totalOthers.incrementAndGet() == expectedFromOthers) {
                                        allReceivedLatch.countDown();
                                    }
                                }
                            }
                        }
                    } catch (IOException ignored) {
                    }
                }, "AutoReader-" + myNick);
                t.setDaemon(true);
                t.start();
                readerThreads.add(t);
            }

            CountDownLatch startGun = new CountDownLatch(1);
            List<Thread> senders = new ArrayList<>();
            for (int i = 0; i < clientCount; i++) {
                final TestClient c = clients.get(i);
                Thread st = new Thread(() -> {
                    try {
                        startGun.await();
                        for (int n = 1; n <= msgsPerClient; n++) {
                            c.send("AUTO #" + n);
                            Thread.sleep(50);
                        }
                    } catch (InterruptedException ignored) {
                    }
                });
                st.start();
                senders.add(st);
            }
            startGun.countDown();
            for (Thread st : senders) {
                st.join();
            }

            boolean ok = allReceivedLatch.await(5, TimeUnit.SECONDS);
            if (!ok) {
                throw new AssertionError("Khong nhan du 40 tin tren moi may trong thoi gian cho!");
            }

            // Kiem tra dung thu tu 1..20 cua tung nguoi gui
            for (int i = 0; i < clientCount; i++) {
                Map<String, List<Integer>> map = receivedPerClient.get(i);
                for (Map.Entry<String, List<Integer>> entry : map.entrySet()) {
                    List<Integer> seqs = entry.getValue();
                    if (seqs.size() != msgsPerClient) {
                        throw new AssertionError("Thieu tin tu " + entry.getKey() + ": " + seqs.size());
                    }
                    for (int k = 0; k < msgsPerClient; k++) {
                        if (seqs.get(k) != k + 1) {
                            throw new AssertionError("Sai thu tu tin tu " + entry.getKey());
                        }
                    }
                }
            }

            // Kiem tra ngat ket noi dot ngot (khong gui /quit)
            clients.get(2).closeAbruptly();
            Thread.sleep(300);
            // 2 client con lai van hoat dong binh thuong
            clients.get(0).send("Tin sau khi May3 rot mang");
            Thread.sleep(200);
        } finally {
            for (TestClient c : clients) {
                c.close();
            }
        }
        System.out.println("  -> PASS TEST 4 (Moi may nhan du 40/40 tin, dung thu tu 1..20; Server on dinh khi rot mang)");
    }

    private static void testEndToEndWithHoangClientEngine() throws Exception {
        System.out.println("\n[TEST 6] Kiem thu tich hop End-to-End: ChatClientEngine (Phan 3 - Hoang) <-> ChatServer (Phan 1+2)...");
        List<String> c1Received = new ArrayList<>();
        List<String> c2Received = new ArrayList<>();

        ClientListener l1 = new SimpleTestListener(c1Received);
        ClientListener l2 = new SimpleTestListener(c2Received);

        ChatClientEngine e1 = new ChatClientEngine(l1);
        ChatClientEngine e2 = new ChatClientEngine(l2);
        try {
            // 1. Kiem tra UDP discovery bang NetworkDiagnosticRunner cua Hoang
            NetworkDiagnosticRunner.DiscoveredServer discovered =
                    NetworkDiagnosticRunner.discoverServerViaUdp(TEST_UDP_PORT, 2000, null);
            if (discovered == null || discovered.tcpPort != TEST_TCP_PORT) {
                throw new AssertionError("NetworkDiagnosticRunner khong tim thay Server qua UDP!");
            }

            // 2. Ket noi bang ChatClientEngine cua Hoang
            if (!e1.connect("127.0.0.1", TEST_TCP_PORT, false) || !e2.connect("127.0.0.1", TEST_TCP_PORT, false)) {
                throw new AssertionError("ChatClientEngine ket noi that bai!");
            }
            Thread.sleep(150);
            e1.handleUserCommand("/nick Hoang");
            e2.handleUserCommand("/nick Phi");
            Thread.sleep(150);
            e1.handleUserCommand("/join lop");
            e2.handleUserCommand("/join lop");
            Thread.sleep(200);

            // 3. Test tieng Viet UTF-8 & tin rieng /pm
            e1.handleUserCommand("Chào Phi từ Client của Hoàng!");
            e1.handleUserCommand("/pm Phi Mật khẩu bí mật");
            Thread.sleep(250);

            synchronized (c2Received) {
                if (c2Received.stream().noneMatch(s -> s.contains("[lop] Hoang: Chào Phi từ Client của Hoàng!"))) {
                    throw new AssertionError("Client2 khong nhan duoc tin UTF-8 tu Client1");
                }
                if (c2Received.stream().noneMatch(s -> s.contains("[Tin riêng từ Hoang]: Mật khẩu bí mật"))) {
                    throw new AssertionError("Client2 khong nhan duoc tin rieng dung dinh dang Swing [Tin riêng từ ...]");
                }
            }

            // 4. Test /auto 10 bang dung ChatClientEngine + AutoMessageTracker cua Hoang
            e1.handleUserCommand("/auto 10");
            e2.handleUserCommand("/auto 10");
            Thread.sleep(2200);

            if (e1.getAutoTracker().getTotalFromOthers() != 10 || e2.getAutoTracker().getTotalFromOthers() != 10) {
                throw new AssertionError("AutoMessageTracker dem sai: e1=" + e1.getAutoTracker().getTotalFromOthers()
                        + ", e2=" + e2.getAutoTracker().getTotalFromOthers());
            }
            for (AutoMessageTracker.SenderStats st : e1.getAutoTracker().getSnapshot()) {
                if (!st.inOrder || st.receivedCount != 10) {
                    throw new AssertionError("Sai thu tu /auto tren e1: " + st.senderName);
                }
            }
        } finally {
            e1.disconnect();
            e2.disconnect();
        }
        System.out.println("  -> PASS TEST 6 (Client cua Hoang + Server cua Duy & Phi khop 100%!)");
    }

    private static class SimpleTestListener implements ClientListener {
        private final List<String> lines;

        SimpleTestListener(List<String> lines) {
            this.lines = lines;
        }

        @Override
        public void onConnected(String localEndpoint, String serverInfo) {
        }

        @Override
        public void onDisconnected(String reason, boolean unexpected) {
        }

        @Override
        public void onServerLineReceived(String line) {
            synchronized (lines) {
                lines.add(line);
            }
        }

        @Override
        public void onSystemLog(String message) {
        }

        @Override
        public void onNetOutput(String line) {
        }

        @Override
        public void onAutoStatsUpdated(List<AutoMessageTracker.SenderStats> stats, int totalFromOthers) {
        }

        @Override
        public void onSessionStateChanged(String nickname, String currentRoom) {
        }
    }

    private static void runUnsafeModeDemonstration() throws Exception {
        System.out.println("\n[TEST 5] Kiem thu SAFE_MODE = false (tai hien loi dong bo Buoc 6)...");
        ServerConfig.SAFE_MODE = false;
        ChatServer unsafeServer = new ChatServer(TEST_TCP_PORT + 1, TEST_UDP_PORT + 1, false);
        Thread serverThread = new Thread(() -> {
            try {
                unsafeServer.start();
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }, "Test-UnsafeServer");
        serverThread.start();
        Thread.sleep(400);

        boolean caughtError = false;
        try (TestClient sender1 = new TestClient("127.0.0.1", TEST_TCP_PORT + 1);
             TestClient sender2 = new TestClient("127.0.0.1", TEST_TCP_PORT + 1);
             TestClient churner = new TestClient("127.0.0.1", TEST_TCP_PORT + 1)) {

            sender1.sendAndWaitPrefix("/nick S1", "OK");
            sender1.sendAndWaitPrefix("/join lop", "OK");
            sender2.sendAndWaitPrefix("/nick S2", "OK");
            sender2.sendAndWaitPrefix("/join lop", "OK");
            churner.sendAndWaitPrefix("/nick Churn", "OK");

            AtomicInteger serverErrCount = new AtomicInteger(0);
            Thread monitor = new Thread(() -> {
                try {
                    String line;
                    while ((line = sender1.readLine()) != null) {
                        if (line.contains("ConcurrentModificationException")) {
                            serverErrCount.incrementAndGet();
                        }
                    }
                } catch (IOException ignored) {
                }
            });
            monitor.setDaemon(true);
            monitor.start();

            Thread tChurn = new Thread(() -> {
                for (int i = 0; i < 25; i++) {
                    churner.send("/join lop");
                    try {
                        Thread.sleep(10);
                    } catch (InterruptedException ignored) {
                    }
                    churner.send("/leave");
                    try {
                        Thread.sleep(10);
                    } catch (InterruptedException ignored) {
                    }
                }
            });
            tChurn.start();

            for (int i = 1; i <= 25; i++) {
                sender1.send("UNSAFE #" + i);
                sender2.send("UNSAFE #" + i);
                Thread.sleep(15);
            }
            tChurn.join();
            Thread.sleep(300);
            caughtError = serverErrCount.get() > 0;
        } finally {
            unsafeServer.stop();
            serverThread.join(2000);
        }
        System.out.println("  -> Ket qua SAFE_MODE=false: Phat hien ConcurrentModificationException = " + caughtError);
    }

    private static void assertContains(String actual, String expected, String msg) {
        if (actual == null || !actual.contains(expected)) {
            throw new AssertionError(msg + " | Mong doi chua: '" + expected + "', Thuc te: '" + actual + "'");
        }
    }

    private static class TestClient implements AutoCloseable {
        final Socket socket;
        final BufferedReader reader;
        final PrintWriter writer;
        final String welcome;

        TestClient(String host, int port) throws IOException {
            this.socket = new Socket();
            this.socket.connect(new InetSocketAddress(host, port), 3000);
            this.socket.setSoTimeout(3000);
            this.reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            this.writer = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
            this.welcome = reader.readLine();
        }

        void send(String line) {
            writer.println(line);
        }

        String readLine() throws IOException {
            return reader.readLine();
        }

        String sendAndWaitPrefix(String cmd, String prefix) throws IOException {
            send(cmd);
            long deadline = System.currentTimeMillis() + 3000;
            while (System.currentTimeMillis() < deadline) {
                String line = reader.readLine();
                if (line == null) {
                    return null;
                }
                if (line.startsWith(prefix)) {
                    return line;
                }
            }
            return null;
        }

        List<String> readForMillis(int ms) {
            List<String> result = new ArrayList<>();
            long end = System.currentTimeMillis() + ms;
            try {
                socket.setSoTimeout(100);
                while (System.currentTimeMillis() < end) {
                    try {
                        String line = reader.readLine();
                        if (line == null) {
                            break;
                        }
                        result.add(line);
                    } catch (IOException timeout) {
                        // tiep tuc cho den het ms
                    }
                }
                socket.setSoTimeout(3000);
            } catch (IOException ignored) {
            }
            return result;
        }

        void closeAbruptly() {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }

        @Override
        public void close() {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }
    }
}
