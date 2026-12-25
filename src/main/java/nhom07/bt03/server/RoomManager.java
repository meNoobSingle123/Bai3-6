package nhom07.bt03.server;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ============================================================================
 * PHẦN 1 - QUẢN LÝ PHÒNG & DANH SÁCH NGƯỜI DÙNG DÙNG CHUNG
 * Sinh viên thực hiện : Đỗ Mạnh Duy
 * MSSV                : 2380600329
 * Lớp                 : 23DTHE4 - Nhóm 07
 * ============================================================================
 * Quản lý tập trung:
 * - Map<tên phòng, ChatRoom> (tự tạo phòng khi vào, tự xóa phòng khi không còn ai)
 * - Map<nickname, ClientHandler> (đảm bảo không trùng tên và hỗ trợ /whois, /pm)
 * - Đồng bộ an toàn khi SAFE_MODE = true; tắt đồng bộ khi SAFE_MODE = false.
 */
public class RoomManager {

    private final boolean safeMode;
    private final Map<String, ChatRoom> rooms;
    private final Map<String, ClientHandler> usersByNick;
    private final Object roomLifecycleLock = new Object();

    public RoomManager(boolean safeMode) {
        this.safeMode = safeMode;
        if (safeMode) {
            this.rooms = new ConcurrentHashMap<>();
            this.usersByNick = new ConcurrentHashMap<>();
        } else {
            this.rooms = new HashMap<>();
            this.usersByNick = new HashMap<>();
        }
    }

    public boolean isSafeMode() {
        return safeMode;
    }

    /**
     * Đăng ký hoặc đổi tên nickname (không trùng).
     */
    public boolean registerNickname(ClientHandler client, String newNick) {
        if (safeMode) {
            synchronized (usersByNick) {
                ClientHandler existing = usersByNick.get(newNick);
                if (existing != null && existing != client) {
                    return false;
                }
                String oldNick = client.getNickname();
                if (oldNick != null && !oldNick.equals(newNick)) {
                    usersByNick.remove(oldNick, client);
                }
                usersByNick.put(newNick, client);
                client.setNickname(newNick);
                return true;
            }
        } else {
            ClientHandler existing = usersByNick.get(newNick);
            if (existing != null && existing != client) {
                return false;
            }
            String oldNick = client.getNickname();
            if (oldNick != null && !oldNick.equals(newNick)) {
                usersByNick.remove(oldNick);
            }
            usersByNick.put(newNick, client);
            client.setNickname(newNick);
            return true;
        }
    }

    public ClientHandler findUser(String nick) {
        return usersByNick.get(nick);
    }

    public int getOnlineUserCount() {
        return usersByNick.size();
    }

    /**
     * Cho client vào phòng (tạo mới nếu chưa có, tự động rời phòng cũ trước).
     * Trả về ChatRoom nếu thành công, trả về null nếu phòng đã đầy (>= 10 người).
     */
    public ChatRoom joinRoom(ClientHandler client, String targetRoomName) {
        if (safeMode) {
            synchronized (roomLifecycleLock) {
                return doJoinRoom(client, targetRoomName);
            }
        } else {
            return doJoinRoom(client, targetRoomName);
        }
    }

    private ChatRoom doJoinRoom(ClientHandler client, String targetRoomName) {
        ChatRoom current = client.getCurrentRoom();
        if (current != null && current.getRoomName().equals(targetRoomName)) {
            return current;
        }

        ChatRoom target = rooms.get(targetRoomName);
        boolean createdNew = false;
        if (target == null) {
            target = new ChatRoom(targetRoomName, safeMode);
            rooms.put(targetRoomName, target);
            createdNew = true;
        }

        if (!target.addMember(client)) {
            if (createdNew && target.isEmpty()) {
                rooms.remove(targetRoomName);
            }
            return null;
        }

        // Chỉ rời phòng cũ sau khi đã vào được phòng mới thành công
        if (current != null) {
            doLeaveRoom(client, true);
        }

        client.setCurrentRoom(target);
        return target;
    }

    /**
     * Rời phòng hiện tại; tự động xóa phòng nếu không còn thành viên nào.
     * Trả về tên phòng vừa rời (hoặc null nếu client chưa ở phòng nào).
     */
    public String leaveCurrentRoom(ClientHandler client, boolean notifyRoom) {
        if (safeMode) {
            synchronized (roomLifecycleLock) {
                return doLeaveRoom(client, notifyRoom);
            }
        } else {
            return doLeaveRoom(client, notifyRoom);
        }
    }

    private String doLeaveRoom(ClientHandler client, boolean notifyRoom) {
        ChatRoom current = client.getCurrentRoom();
        if (current == null) {
            return null;
        }
        String roomName = current.getRoomName();
        current.removeMember(client);
        client.setCurrentRoom(null);

        if (current.isEmpty()) {
            rooms.remove(roomName);
            ServerLogger.info("Phòng [" + roomName + "] không còn thành viên -> đã tự động xóa.");
        } else if (notifyRoom) {
            String displayNick = client.getNickname() != null ? client.getNickname() : "Ẩn danh";
            current.broadcast("[Phòng " + roomName + "] Thành viên '" + displayNick + "' đã rời khỏi phòng.", false);
        }
        return roomName;
    }

    /**
     * Dọn dẹp toàn bộ trạng thái khi client thoát hoặc rớt mạng đột ngột (R6).
     */
    public void removeClientCompletely(ClientHandler client, String reason) {
        ChatRoom current = client.getCurrentRoom();
        String nick = client.getNickname();

        if (current != null) {
            String roomName = current.getRoomName();
            if (safeMode) {
                synchronized (roomLifecycleLock) {
                    current.removeMember(client);
                    client.setCurrentRoom(null);
                    if (current.isEmpty()) {
                        rooms.remove(roomName);
                        ServerLogger.info("Phòng [" + roomName + "] trống sau khi " + nick + " ngắt kết nối -> đã xóa.");
                    } else {
                        String displayNick = (nick != null) ? nick : client.getRemoteEndpoint();
                        current.broadcast("INFO [" + roomName + "] " + displayNick + " đã ngắt kết nối (" + reason + ").", false);
                    }
                }
            } else {
                current.removeMember(client);
                client.setCurrentRoom(null);
                if (current.isEmpty()) {
                    rooms.remove(roomName);
                } else {
                    String displayNick = (nick != null) ? nick : client.getRemoteEndpoint();
                    current.broadcast("INFO [" + roomName + "] " + displayNick + " đã ngắt kết nối (" + reason + ").", false);
                }
            }
        }

        if (nick != null) {
            if (safeMode) {
                usersByNick.remove(nick, client);
            } else {
                usersByNick.remove(nick);
            }
        }
    }

    /**
     * Lấy danh sách phòng kèm số thành viên để trả về cho lệnh /rooms.
     */
    public List<ChatRoom> getAllRoomsSorted() {
        List<ChatRoom> list;
        if (safeMode) {
            synchronized (roomLifecycleLock) {
                list = new ArrayList<>(rooms.values());
            }
        } else {
            list = new ArrayList<>(rooms.values());
        }
        list.sort(Comparator.comparing(ChatRoom::getRoomName));
        return list;
    }
}
