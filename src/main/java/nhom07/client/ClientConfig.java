package nhom07.client;

/**
 * Cau hinh tham so Nhom 07 - Bai 03 + Bai 06 - De BT03 (He thong phong chat nhieu phong).
 * Nhóm thực hiện: Nhóm 07 | Bài 03 + Bài 06 (Đề BT03)
 */
public final class ClientConfig {

    public static final int GROUP_ID = 7;
    public static final int DEFAULT_TCP_PORT = 7000 + GROUP_ID; // 7007
    public static final int DEFAULT_UDP_PORT = 8000 + GROUP_ID; // 8007
    public static final String UDP_DISCOVERY_REQUEST = "WHERE_IS_CHAT_G07";
    public static final String UDP_DISCOVERY_RESPONSE_PREFIX = "CHAT_SERVER_G07:";

    public static final int CONNECT_TIMEOUT_MS = 5000;
    public static final int UDP_TIMEOUT_MS = 3000;
    public static final long AUTO_SEND_INTERVAL_MS = 50L;
    public static final int DEFAULT_AUTO_COUNT = 20;

    public static final int DEFAULT_STRESS_ROUNDS = 120;
    public static final long DEFAULT_STRESS_DELAY_MS = 25L;

    private ClientConfig() {
    }
}
