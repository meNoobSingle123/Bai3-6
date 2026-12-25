package nhom07.bt03.protocol;

/**
 * ============================================================================
 * PHẦN 2 - ĐẶC TẢ GIAO THỨC VĂN BẢN UTF-8 (R5)
 * Sinh viên thực hiện : Nguyễn Bùi Minh Phi
 * MSSV                : 2380601665
 * Lớp                 : 23DTHE4 - Nhóm 07
 * ============================================================================
 * Định nghĩa chuẩn các lệnh từ Client và các tiền tố phản hồi từ Server.
 * Mọi thông điệp truyền 1 dòng (kết thúc bằng '\n') dùng mã hóa UTF-8.
 */
public final class ProtocolConstants {

    // --- Lệnh Client -> Server ---
    public static final String CMD_NICK = "/nick";
    public static final String CMD_ROOMS = "/rooms";
    public static final String CMD_JOIN = "/join";
    public static final String CMD_WHO = "/who";
    public static final String CMD_WHOIS = "/whois";
    public static final String CMD_LEAVE = "/leave";
    public static final String CMD_QUIT = "/quit";
    public static final String CMD_PM = "/pm";       // Nâng cao: tin nhắn riêng
    public static final String CMD_PING = "/ping";   // Heartbeat kiểm tra kết nối (R6)

    // --- Phản hồi Server -> Client ---
    public static final String RESP_OK = "OK";
    public static final String RESP_ERR = "ERR";
    public static final String RESP_ROOMS = "ROOMS";
    public static final String RESP_WHO = "WHO";
    public static final String RESP_WHOIS = "WHOIS";
    public static final String RESP_BYE = "BYE";
    public static final String RESP_PONG = "PONG";
    public static final String RESP_INFO = "INFO";
    public static final String RESP_HISTORY = "HISTORY";
    public static final String RESP_PM = "PM";

    private ProtocolConstants() {
    }
}
