package nhom07.client;

import java.util.List;

/**
 * Giao diện phản hồi sự kiện tách biệt tầng mạng đa tuyến khỏi tầng hiển thị (Swing / Dòng lệnh).
 * Nhóm thực hiện: Nhóm 07 | Bài 03 + Bài 06 (Đề BT03)
 */
public interface ClientListener {

    void onConnected(String localEndpoint, String resolvedServerInfo);

    void onDisconnected(String reason, boolean unexpected);

    void onServerLineReceived(String line);

    void onSystemLog(String message);

    void onAutoStatsUpdated(List<AutoMessageTracker.SenderStats> statsList, int totalFromOthers);

    void onNetOutput(String line);

    default void onSessionStateChanged(String nickname, String room) {
        // Mặc định không xử lý thêm nếu giao diện không cần hiển thị huy hiệu phiên
    }
}
