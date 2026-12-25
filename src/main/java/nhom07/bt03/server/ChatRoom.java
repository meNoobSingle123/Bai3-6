package nhom07.bt03.server;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.concurrent.Semaphore;

/**
 * ============================================================================
 * PHẦN 1 - MÔ HÌNH PHÒNG CHAT & ĐỒNG BỘ (SAFE_MODE + SEMAPHORE)
 * Sinh viên thực hiện : Đỗ Mạnh Duy
 * MSSV                : 2380600329
 * Lớp                 : 23DTHE4 - Nhóm 07
 * ============================================================================
 * Quản lý thành viên, giới hạn tối đa 10 người/phòng bằng Semaphore(10),
 * và lịch sử 10 tin nhắn gần nhất của từng phòng.
 * Hỗ trợ 2 chế độ:
 * - SAFE_MODE = true : đồng bộ bằng CopyOnWriteArraySet + Semaphore(10) + synchronized.
 * - SAFE_MODE = false: dùng ArrayList không đồng bộ để tái hiện lỗi ở Bước 6.
 */
public class ChatRoom {

    private final String roomName;
    private final boolean safeMode;

    // Dùng khi SAFE_MODE = true
    private final CopyOnWriteArraySet<ClientHandler> safeMembers;
    private final Semaphore capacitySemaphore;

    // Dùng khi SAFE_MODE = false (cố tình không đồng bộ để demo Bước 6)
    private final List<ClientHandler> unsafeMembers;

    // Lịch sử tối đa 10 tin nhắn gần nhất (nâng cao)
    private final Deque<String> recentMessages = new ArrayDeque<>();

    public ChatRoom(String roomName, boolean safeMode) {
        this.roomName = roomName;
        this.safeMode = safeMode;
        this.safeMembers = new CopyOnWriteArraySet<>();
        this.capacitySemaphore = new Semaphore(ServerConfig.MAX_USERS_PER_ROOM, true);
        this.unsafeMembers = new ArrayList<>();
    }

    public String getRoomName() {
        return roomName;
    }

    /**
     * Thêm thành viên vào phòng.
     * Trả về false nếu phòng đã đủ 10 người (khi SAFE_MODE = true).
     */
    public boolean addMember(ClientHandler client) {
        if (safeMode) {
            if (safeMembers.contains(client)) {
                return true;
            }
            if (!capacitySemaphore.tryAcquire()) {
                return false;
            }
            boolean added = safeMembers.add(client);
            if (!added) {
                capacitySemaphore.release();
            }
            return true;
        } else {
            if (unsafeMembers.size() >= ServerConfig.MAX_USERS_PER_ROOM) {
                return false;
            }
            if (!unsafeMembers.contains(client)) {
                unsafeMembers.add(client);
            }
            return true;
        }
    }

    /**
     * Xóa thành viên khỏi phòng và trả lại 1 permit cho Semaphore (nếu thực sự đã ở trong phòng).
     */
    public boolean removeMember(ClientHandler client) {
        if (safeMode) {
            boolean removed = safeMembers.remove(client);
            if (removed) {
                capacitySemaphore.release();
            }
            return removed;
        } else {
            return unsafeMembers.remove(client);
        }
    }

    public int getMemberCount() {
        return safeMode ? safeMembers.size() : unsafeMembers.size();
    }

    public boolean isEmpty() {
        return getMemberCount() == 0;
    }

    public List<ClientHandler> getMembersSnapshot() {
        if (safeMode) {
            return new ArrayList<>(safeMembers);
        }
        return new ArrayList<>(unsafeMembers);
    }

    /**
     * Gửi tin nhắn đến tất cả thành viên trong phòng.
     * Nếu recordHistory = true, lưu vào danh sách 10 tin gần nhất.
     */
    public void broadcast(String formattedMessage, boolean recordHistory) {
        if (recordHistory) {
            addHistory(formattedMessage);
        }

        if (safeMode) {
            for (ClientHandler member : safeMembers) {
                member.sendLine(formattedMessage);
            }
        } else {
            // Cố tình duyệt trực tiếp ArrayList không khóa để tái hiện ConcurrentModificationException ở Bước 6
            for (ClientHandler member : unsafeMembers) {
                member.sendLine(formattedMessage);
                if (ServerConfig.UNSAFE_BROADCAST_DELAY_MS > 0) {
                    try {
                        Thread.sleep(ServerConfig.UNSAFE_BROADCAST_DELAY_MS);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
        }
    }

    private void addHistory(String message) {
        if (safeMode) {
            synchronized (recentMessages) {
                if (recentMessages.size() >= ServerConfig.MAX_ROOM_HISTORY) {
                    recentMessages.removeFirst();
                }
                recentMessages.addLast(message);
            }
        } else {
            if (recentMessages.size() >= ServerConfig.MAX_ROOM_HISTORY) {
                recentMessages.removeFirst();
            }
            recentMessages.addLast(message);
        }
    }

    public List<String> getRecentHistory() {
        if (safeMode) {
            synchronized (recentMessages) {
                return new ArrayList<>(recentMessages);
            }
        }
        return Collections.unmodifiableList(new ArrayList<>(recentMessages));
    }
}
