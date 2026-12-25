package nhom07.bt03.server;

/**
 * ============================================================================
 * PHẦN 1 - LÕI SERVER ĐA TUYẾN & CẤU HÌNH NHÓM 07
 * Sinh viên thực hiện : Đỗ Mạnh Duy
 * MSSV                : 2380600329
 * Lớp                 : 23DTHE4 - Nhóm 07
 * ============================================================================
 * Chứa các tham số riêng bắt buộc của Nhóm 07 theo đề BT03:
 * - Cổng TCP = 7000 + 7 = 7007
 * - Cổng UDP = 8000 + 7 = 8007
 * - Dòng chào Server: [G07] Hệ thống phòng chat nhiều phòng
 * - Hằng SAFE_MODE (true/false) để bật/tắt cơ chế đồng bộ khi demo Bước 6.
 */
public final class ServerConfig {

    public static final int GROUP_ID = 7;
    public static final String GROUP_CODE = "G07";

    public static final int TCP_PORT = 7000 + GROUP_ID; // 7007
    public static final int UDP_PORT = 8000 + GROUP_ID; // 8007

    public static final String APP_NAME = "Hệ thống phòng chat nhiều phòng";
    public static final String WELCOME_MESSAGE = "[" + GROUP_CODE + "] " + APP_NAME;

    public static final String UDP_DISCOVERY_REQUEST = "WHERE_IS_CHAT_" + GROUP_CODE;
    public static final String UDP_DISCOVERY_RESPONSE_PREFIX = "CHAT_SERVER_" + GROUP_CODE + ":";

    public static final int MAX_USERS_PER_ROOM = 10;
    public static final int MAX_ROOM_HISTORY = 10;

    /**
     * Timeout đọc socket (ms): mặc định 12 giây (Client tự gửi heartbeat /ping mỗi 4 giây).
     * Khi Client tắt Wi-Fi/4G/VPN đột ngột (Bước 5), Server sẽ tự phát hiện sau tối đa 12 giây,
     * đóng socket và xóa khỏi phòng mà không làm gián đoạn các máy khác.
     */
    public static volatile int CLIENT_SO_TIMEOUT_MS = 12_000;

    /**
     * Cờ đồng bộ dùng chung theo yêu cầu R2:
     * - true : bảo vệ đầy đủ bằng ConcurrentHashMap, CopyOnWriteArraySet,
     *          synchronized và Semaphore(10).
     * - false: tắt đồng bộ (dùng HashMap/ArrayList không khóa) để chứng minh lỗi
     *          ConcurrentModificationException hoặc thiếu tin nhắn ở Bước 6.
     */
    public static volatile boolean SAFE_MODE = true;

    /**
     * Độ trễ nhỏ (ms) chỉ áp dụng khi SAFE_MODE = false lúc duyệt danh sách gửi tin,
     * giúp dễ dàng quan sát ConcurrentModificationException khi demo Bước 6.
     */
    public static final int UNSAFE_BROADCAST_DELAY_MS = 5;

    private ServerConfig() {
    }
}
