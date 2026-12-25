package nhom07.bt03.server;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * ============================================================================
 * PHẦN 1 - GHI NHẬT KÝ SERVER CHUẨN R4
 * Sinh viên thực hiện : Đỗ Mạnh Duy
 * MSSV                : 2380600329
 * Lớp                 : 23DTHE4 - Nhóm 07
 * ============================================================================
 * Ghi log mọi sự kiện theo yêu cầu R4:
 * - Thời điểm (yyyy-MM-dd HH:mm:ss.SSS)
 * - Tên tuyến xử lý (Thread.currentThread().getName())
 * - IP, tên máy (InetAddress) và cổng client
 * Đồng thời in ra console và lưu vào logs/server.log (UTF-8) để tiện chụp minh chứng.
 */
public final class ServerLogger {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
    private static final Object FILE_LOCK = new Object();
    private static final File LOG_FILE = new File("logs", "server.log");

    private ServerLogger() {
    }

    public static void info(String message) {
        writeLine("INFO", "SERVER", message);
    }

    public static void warn(String message) {
        writeLine("WARN", "SERVER", message);
    }

    public static void error(String message, Throwable t) {
        String detail = (t == null) ? "" : " | " + t.getClass().getSimpleName() + ": " + t.getMessage();
        writeLine("ERROR", "SERVER", message + detail);
    }

    public static void clientEvent(InetAddress address, int port, String nick, String message) {
        String hostIp = (address != null) ? address.getHostAddress() : "unknown-ip";
        String hostName = (address != null) ? address.getHostName() : "unknown-host";
        String actor = (nick != null && !nick.isEmpty()) ? nick : "chưa-đặt-tên";
        String clientTag = String.format("%s (%s:%d) [%s]", hostIp, hostName, port, actor);
        writeLine("EVENT", clientTag, message);
    }

    private static void writeLine(String level, String source, String message) {
        String timestamp = LocalDateTime.now().format(TIME_FMT);
        String threadName = Thread.currentThread().getName();
        String formatted = String.format("[%s] [%s] [%s] [%s] [%s] %s",
                timestamp, ServerConfig.GROUP_CODE, level, threadName, source, message);

        synchronized (FILE_LOCK) {
            System.out.println(formatted);
            appendToFile(formatted);
        }
    }

    private static void appendToFile(String line) {
        File parent = LOG_FILE.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        try (BufferedWriter writer = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(LOG_FILE, true), StandardCharsets.UTF_8))) {
            writer.write(line);
            writer.newLine();
        } catch (IOException ignored) {
            // Không làm gián đoạn server nếu không ghi được tệp log
        }
    }
}
