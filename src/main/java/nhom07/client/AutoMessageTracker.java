package nhom07.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Bộ đếm và kiểm tra thứ tự tin nhắn cho chế độ phát tự động /auto n (BT03 - Bước 4 & Bước 6).
 * Tương thích linh hoạt với định dạng quảng bá của Máy chủ BT03: "[phòng] tên: AUTO#<seq>/<total>"
 * cũng như các biến thể tin /auto từ máy trạm của thành viên khác trong nhóm.
 *
 * Nhóm thực hiện: Nhóm 07 | Bài 03 + Bài 06 (Đề BT03)
 */
public class AutoMessageTracker {

    // Tách "[phòng] người_gửi: nội_dung" (cho phép có tiền tố thời gian hoặc [G07] phía trước)
    private static final Pattern ROOM_BROADCAST_PATTERN = Pattern.compile(
            "^(?:\\[[^\\]]+\\]\\s*)*\\[([^\\]]+)\\]\\s*([^:]+?)\\s*:\\s*(.+)$"
    );

    // Khớp chuẩn "AUTO#1/20", "AUTO 1/20", "[AUTO 1/20] ...", "Tin auto #1/20"
    private static final Pattern PAYLOAD_SEQ_TOTAL = Pattern.compile(
            "(?i)^(?:\\[?auto\\]?|.*\\bauto\\b)[^0-9]*(\\d+)\\s*/\\s*(\\d+).*$"
    );

    // Khớp biến thể không kèm tổng số "AUTO#1", "AUTO-1", "AUTO 1"
    private static final Pattern PAYLOAD_SEQ_ONLY = Pattern.compile(
            "(?i)^(?:\\[?auto\\]?|.*\\bauto\\b)[#\\-_:\\s]*(\\d+)\\b.*$"
    );

    public static final class SenderStats {
        public final String senderName;
        public final String roomName;
        public final int receivedCount;
        public final int expectedTotal;
        public final int lastSeq;
        public final boolean inOrder;
        public final int outOfOrderCount;

        public SenderStats(String senderName, String roomName, int receivedCount,
                           int expectedTotal, int lastSeq, boolean inOrder, int outOfOrderCount) {
            this.senderName = senderName;
            this.roomName = roomName;
            this.receivedCount = receivedCount;
            this.expectedTotal = expectedTotal;
            this.lastSeq = lastSeq;
            this.inOrder = inOrder;
            this.outOfOrderCount = outOfOrderCount;
        }
    }

    private static final class MutableStats {
        String roomName;
        int receivedCount = 0;
        int expectedTotal = 0;
        int lastSeq = 0;
        boolean inOrder = true;
        int outOfOrderCount = 0;
    }

    private final Map<String, MutableStats> statsBySender = new ConcurrentHashMap<>();

    public static boolean isAutoBroadcastLine(String line) {
        if (line == null) {
            return false;
        }
        Matcher m = ROOM_BROADCAST_PATTERN.matcher(line.trim());
        if (!m.matches()) {
            return false;
        }
        String payload = m.group(3).trim();
        return PAYLOAD_SEQ_TOTAL.matcher(payload).matches() || PAYLOAD_SEQ_ONLY.matcher(payload).matches();
    }

    /**
     * Kiểm tra một dòng nhận từ Máy chủ. Nếu là tin /auto từ máy trạm khác thì cập nhật thống kê.
     *
     * @return true nếu đã cập nhật thống kê
     */
    public boolean processIncomingLine(String line, String selfNickname) {
        if (line == null) {
            return false;
        }
        Matcher m = ROOM_BROADCAST_PATTERN.matcher(line.trim());
        if (!m.matches()) {
            return false;
        }

        String room = m.group(1).trim();
        String sender = m.group(2).trim();
        String payload = m.group(3).trim();

        int seq;
        int total;
        Matcher mTotal = PAYLOAD_SEQ_TOTAL.matcher(payload);
        if (mTotal.matches()) {
            seq = Integer.parseInt(mTotal.group(1));
            total = Integer.parseInt(mTotal.group(2));
        } else {
            Matcher mOnly = PAYLOAD_SEQ_ONLY.matcher(payload);
            if (!mOnly.matches()) {
                return false;
            }
            seq = Integer.parseInt(mOnly.group(1));
            total = 0;
        }

        // Chỉ đếm tin từ các máy Client khác theo đúng yêu cầu đề: 20 x (số máy Client - 1)
        if (selfNickname != null && selfNickname.equalsIgnoreCase(sender)) {
            return false;
        }

        MutableStats st = statsBySender.computeIfAbsent(sender, k -> new MutableStats());
        synchronized (st) {
            if (seq == 1 && st.receivedCount > 0 && (st.expectedTotal == 0 || st.receivedCount >= st.expectedTotal)) {
                st.receivedCount = 0;
                st.lastSeq = 0;
                st.inOrder = true;
                st.outOfOrderCount = 0;
            }
            st.roomName = room;
            if (total > 0) {
                st.expectedTotal = total;
            } else {
                st.expectedTotal = Math.max(st.expectedTotal, Math.max(ClientConfig.DEFAULT_AUTO_COUNT, seq));
            }
            st.receivedCount++;
            if (seq != st.lastSeq + 1) {
                st.inOrder = false;
                st.outOfOrderCount++;
            }
            st.lastSeq = seq;
        }
        return true;
    }

    public List<SenderStats> getSnapshot() {
        List<SenderStats> result = new ArrayList<>();
        for (Map.Entry<String, MutableStats> entry : statsBySender.entrySet()) {
            MutableStats st = entry.getValue();
            synchronized (st) {
                result.add(new SenderStats(
                        entry.getKey(),
                        st.roomName != null ? st.roomName : "",
                        st.receivedCount,
                        st.expectedTotal,
                        st.lastSeq,
                        st.inOrder,
                        st.outOfOrderCount
                ));
            }
        }
        return result;
    }

    public int getTotalFromOthers() {
        int sum = 0;
        for (SenderStats s : getSnapshot()) {
            sum += s.receivedCount;
        }
        return sum;
    }

    public void reset() {
        statsBySender.clear();
    }

    public String formatTextReport() {
        List<SenderStats> list = getSnapshot();
        StringBuilder sb = new StringBuilder();
        sb.append("\n================ THỐNG KÊ TIN /AUTO NHẬN TỪ CÁC MÁY KHÁC ================\n");
        if (list.isEmpty()) {
            sb.append("  Chưa nhận được tin /auto nào từ các thành viên khác.\n");
        } else {
            int totalReceived = 0;
            int totalExpected = 0;
            boolean allOrderOk = true;
            for (SenderStats s : list) {
                totalReceived += s.receivedCount;
                totalExpected += s.expectedTotal;
                if (!s.inOrder) {
                    allOrderOk = false;
                }
                sb.append(String.format(
                        "  Người gửi: %-15s | Phòng: %-8s | Đã nhận: %d/%d | Mã cuối: %d | Thứ tự: %s%n",
                        s.senderName, s.roomName, s.receivedCount, s.expectedTotal,
                        s.lastSeq, s.inOrder ? "ĐÚNG THỨ TỰ" : ("SAI THỨ TỰ (" + s.outOfOrderCount + " lần)")));
            }
            int otherClients = list.size();
            int totalClients = otherClients + 1;
            int perClient = list.get(0).expectedTotal;
            sb.append("  -----------------------------------------------------------------------\n");
            sb.append(String.format("  TỔNG NHẬN TỪ %d MÁY KHÁC: %d / %d tin  [Công thức: %d × (%d - 1) máy Client]%n",
                    otherClients, totalReceived, totalExpected, perClient, totalClients));
            if (totalReceived == totalExpected && allOrderOk) {
                sb.append("  KẾT LUẬN: ĐỦ 100% SỐ TIN VÀ ĐÚNG THỨ TỰ CỦA TỪNG NGƯỜI GỬI!\n");
            } else {
                sb.append("  KẾT LUẬN: THIẾU TIN HOẶC SAI THỨ TỰ (Xảy ra khi SAFE_MODE = false ở Bước 6)!\n");
            }
        }
        sb.append("=========================================================================");
        return sb.toString();
    }
}
