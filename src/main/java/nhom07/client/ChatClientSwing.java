package nhom07.client;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Giao diện Trò chuyện Đa tuyến Thuần Tiếng Việt (Java Swing hiện đại, chuẩn UTF-8)
 * Nhóm 07 - Bài 03 + Bài 06 - Đề BT03.
 * Mọi cập nhật giao diện từ tuyến nhận / tuyến chẩn đoán mạng đều chạy qua SwingUtilities.invokeLater().
 *
 * Nhóm thực hiện: Nhóm 07 | Bài 03 + Bài 06 (Đề BT03)
 */
public class ChatClientSwing extends JFrame implements ClientListener {

    // ===== Bảng màu giao diện hiện đại =====
    private static final Color BG_APP = new Color(0xF1, 0xF5, 0xF9);
    private static final Color BG_CARD = Color.WHITE;
    private static final Color BORDER_CARD = new Color(0xCB, 0xD5, 0xE1);
    private static final Color HEADER_START = new Color(0x1E, 0x3A, 0x8A);
    private static final Color HEADER_END = new Color(0x25, 0x63, 0xEB);

    private static final Color PRIMARY_BLUE = new Color(0x25, 0x63, 0xEB);
    private static final Color INDIGO_ACCENT = new Color(0x4F, 0x46, 0xE5);
    private static final Color EMERALD_GREEN = new Color(0x05, 0x96, 0x69);
    private static final Color TEAL_ACCENT = new Color(0x0D, 0x94, 0x88);
    private static final Color AMBER_ORANGE = new Color(0xD9, 0x77, 0x06);
    private static final Color DANGER_RED = new Color(0xDC, 0x26, 0x26);
    private static final Color SLATE_SECONDARY = new Color(0x47, 0x55, 0x69);
    private static final Color SLATE_LIGHT_BTN = new Color(0xE2, 0xE8, 0xF0);

    private static final Color TEXT_PRIMARY = new Color(0x0F, 0x17, 0x2A);
    private static final Color TEXT_MUTED = new Color(0x64, 0x74, 0x8B);

    private static final Color[] SENDER_PALETTE = new Color[]{
            new Color(0x0D, 0x94, 0x88),
            new Color(0x7C, 0x3A, 0xED),
            new Color(0xEA, 0x58, 0x0C),
            new Color(0x02, 0x84, 0xC7),
            new Color(0xBE, 0x18, 0x5D),
            new Color(0x15, 0x80, 0x3D)
    };

    private static final Pattern ROOM_MSG_PATTERN = Pattern.compile(
            "^(?:\\[[^\\]]+\\]\\s*)*\\[([^\\]]+)\\]\\s*([^:]+?)\\s*:\\s*(.+)$"
    );
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

    // Quản lý đa cửa sổ & Máy chủ thử nghiệm nội bộ dùng chung trong tiến trình
    private static final AtomicInteger OPEN_WINDOWS = new AtomicInteger(0);
    private static final AtomicInteger WINDOW_SEQ = new AtomicInteger(1);
    private static final LocalDemoServer LOCAL_SERVER = new LocalDemoServer();

    private static final String UI_FONT_FAMILY = detectBestFont("Segoe UI", "Tahoma", "Arial", Font.SANS_SERIF);
    private static final String MONO_FONT_FAMILY = detectBestFont("Consolas", "Cascadia Mono", Font.MONOSPACED);

    private final ChatClientEngine engine;

    // Huy hiệu trên thanh tiêu đề
    private final PillLabel lblStatusBadge = new PillLabel("● Chưa kết nối",
            new Color(0xFE, 0xE2, 0xE2), new Color(0x99, 0x1B, 0x1B));
    private final PillLabel lblNickBadge = new PillLabel("Biệt danh: Chưa đặt",
            new Color(255, 255, 255, 38), Color.WHITE);
    private final PillLabel lblRoomBadge = new PillLabel("Phòng: Chưa vào",
            new Color(255, 255, 255, 38), Color.WHITE);

    // Dòng kết nối máy chủ
    private final ModernTextField txtHost = new ModernTextField("localhost", 11, "Địa chỉ IP hoặc tên máy chủ");
    private final ModernTextField txtPort = new ModernTextField(String.valueOf(ClientConfig.DEFAULT_TCP_PORT), 5, "7007");
    private final ModernButton btnDiscoverUdp = new ModernButton("Dò máy chủ (UDP 8007)", TEAL_ACCENT, Color.WHITE);
    private final ModernButton btnConnect = new ModernButton("Kết nối", PRIMARY_BLUE, Color.WHITE);
    private final ModernButton btnReconnect = new ModernButton("Kết nối lại (R6)", SLATE_SECONDARY, Color.WHITE);
    private final JCheckBox chkAutoJoin = new JCheckBox("Tự vào phòng khi kết nối", true);
    private final ModernButton btnLocalServer = new ModernButton("Bật máy chủ thử nghiệm", EMERALD_GREEN, Color.WHITE);
    private final ModernButton btnNewWindow = new ModernButton("Mở thêm cửa sổ", INDIGO_ACCENT, Color.WHITE);
    private final JLabel lblEndpoints = new JLabel("Địa chỉ máy trạm: Chưa kết nối   ➜   Máy chủ đích: Chưa xác định");

    // Dòng định danh & phòng trò chuyện Tiếng Việt
    private final ModernTextField txtNick;
    private final JComboBox<String> cboRoom = new JComboBox<>(new String[]{"lop", "nhom07", "thao-luan", "chung"});

    // Khung trò chuyện Tiếng Việt (JTextPane giàu định dạng)
    private final JLabel lblChatTitle = new JLabel("Khung Trò chuyện Tiếng Việt (Chuẩn UTF-8)");
    private final JCheckBox chkHideAuto = new JCheckBox("Thu gọn tin tự động", true);
    private final JTextPane chatPane = new JTextPane();
    private final ModernTextField txtInput = new ModernTextField("", 30,
            "Nhập tin nhắn Tiếng Việt có dấu tại đây rồi nhấn Enter để gửi...");

    // Bảng bên phải: Kiểm thử & Chẩn đoán mạng
    private final ModernTextField txtAutoCount = new ModernTextField("20", 4, "20");
    private final ModernButton btnStress = new ModernButton("Kiểm thử xung đột Vào / Rời liên tục (Bước 6)", DANGER_RED, Color.WHITE);
    private final DefaultTableModel autoTableModel = new DefaultTableModel(
            new String[]{"Người gửi", "Phòng", "Đã nhận / Tổng", "Mã cuối", "Thứ tự"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JLabel lblAutoTotal = new JLabel("Tổng tin tự động từ máy khác: 0 tin");
    private final JTextArea txtNetArea = new JTextArea();
    private final JTabbedPane rightTabs = new JTabbedPane();

    private String lastPrivateRecipient = "";

    public ChatClientSwing(String initialHost, int initialPort) {
        this(initialHost, initialPort, suggestDefaultNick());
    }

    public ChatClientSwing(String initialHost, int initialPort, String defaultNick) {
        super("Ứng dụng Trò chuyện Tiếng Việt Đa tuyến — Nhóm 07 (BT03)");
        OPEN_WINDOWS.incrementAndGet();

        this.engine = new ChatClientEngine(this);
        this.txtNick = new ModernTextField(defaultNick, 10, "Nhập biệt danh...");

        if (initialHost != null && !initialHost.isEmpty()) {
            txtHost.setText(initialHost);
        }
        txtPort.setText(String.valueOf(initialPort));

        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        int width = Math.min(1260, Math.max(960, screen.width - 48));
        int height = Math.min(800, Math.max(620, screen.height - 64));
        setSize(width, height);
        setMinimumSize(new Dimension(920, 600));
        setLocationRelativeTo(null);
        // Lệch nhẹ vị trí nếu mở cửa sổ thứ 2, thứ 3 để không đè khít lên nhau
        int offset = ((OPEN_WINDOWS.get() - 1) % 4) * 28;
        if (offset > 0) {
            setLocation(getX() + offset, getY() + offset);
        }

        initUI();
        refreshLocalServerButtonState();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                engine.disconnect();
                if (OPEN_WINDOWS.decrementAndGet() <= 0) {
                    LOCAL_SERVER.stop();
                    System.exit(0);
                }
            }
        });
    }

    private static String suggestDefaultNick() {
        int idx = WINDOW_SEQ.getAndIncrement();
        return (idx == 1) ? "Nhom07" : ("Nhom07_" + idx);
    }

    private static String detectBestFont(String... candidates) {
        Set<String> installed = new HashSet<>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames(Locale.ROOT)));
        for (String c : candidates) {
            if (installed.contains(c)) {
                return c;
            }
        }
        return Font.SANS_SERIF;
    }

    private static Font uiFont(int style, int size) {
        return new Font(UI_FONT_FAMILY, style, size);
    }

    private static Font monoFont(int style, int size) {
        return new Font(MONO_FONT_FAMILY, style, size);
    }

    private void initUI() {
        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBackground(BG_APP);
        root.setBorder(new EmptyBorder(10, 12, 12, 12));
        setContentPane(root);

        // ===== PHẦN ĐẦU: BANNER TIÊU ĐỀ + THẺ ĐIỀU KHIỂN KẾT NỐI & PHÒNG =====
        JPanel topContainer = new JPanel();
        topContainer.setOpaque(false);
        topContainer.setLayout(new BoxLayout(topContainer, BoxLayout.Y_AXIS));

        topContainer.add(buildHeaderBanner());
        topContainer.add(Box.createVerticalStrut(8));
        topContainer.add(buildControlCard());

        root.add(topContainer, BorderLayout.NORTH);

        // ===== PHẦN GIỮA: KHUNG TRÒ CHUYỆN TIẾNG VIỆT (TRÁI) & CÔNG CỤ KỸ THUẬT (PHẢI) =====
        JComponent leftChatCard = buildChatCard();
        JComponent rightToolsCard = buildRightToolsCard();

        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftChatCard, rightToolsCard);
        splitPane.setContinuousLayout(true);
        splitPane.setBorder(null);
        splitPane.setOpaque(false);
        splitPane.setDividerSize(8);
        splitPane.setResizeWeight(0.64);
        splitPane.setDividerLocation((int) (getWidth() * 0.62));

        root.add(splitPane, BorderLayout.CENTER);

        printWelcomeGuide();
    }

    private JPanel buildHeaderBanner() {
        JPanel banner = new JPanel(new BorderLayout(12, 4)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setPaint(new GradientPaint(0, 0, HEADER_START, getWidth(), getHeight(), HEADER_END));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 16, 16);
                g2.dispose();
            }
        };
        banner.setOpaque(false);
        banner.setBorder(new EmptyBorder(12, 18, 12, 18));

        JPanel titleBox = new JPanel();
        titleBox.setOpaque(false);
        titleBox.setLayout(new BoxLayout(titleBox, BoxLayout.Y_AXIS));

        JLabel lblMainTitle = new JLabel("PHÒNG TRÒ CHUYỆN TIẾNG VIỆT ĐA TUYẾN — NHÓM 07");
        lblMainTitle.setFont(uiFont(Font.BOLD, 17));
        lblMainTitle.setForeground(Color.WHITE);

        JLabel lblSubTitle = new JLabel("Nhóm thực hiện: Nhóm 07  •  Bài 03 + Bài 06 (Đề BT03)  •  TCP 7007 / UDP 8007  •  Chuẩn Tiếng Việt UTF-8");
        lblSubTitle.setFont(uiFont(Font.PLAIN, 12));
        lblSubTitle.setForeground(new Color(0xDB, 0xEA, 0xFE));

        titleBox.add(lblMainTitle);
        titleBox.add(Box.createVerticalStrut(2));
        titleBox.add(lblSubTitle);

        JPanel badgesPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        badgesPanel.setOpaque(false);
        badgesPanel.add(lblNickBadge);
        badgesPanel.add(lblRoomBadge);
        badgesPanel.add(lblStatusBadge);

        banner.add(titleBox, BorderLayout.WEST);
        banner.add(badgesPanel, BorderLayout.EAST);
        return banner;
    }

    private JPanel buildControlCard() {
        CardPanel card = new CardPanel(new BorderLayout(0, 6));
        card.setBorder(new EmptyBorder(8, 12, 8, 12));

        JPanel rows = new JPanel();
        rows.setOpaque(false);
        rows.setLayout(new BoxLayout(rows, BoxLayout.Y_AXIS));

        // --- Hàng 1: Kết nối Máy chủ & Chế độ thử nghiệm ---
        JPanel rowConnect = new JPanel(new WrapLayout(FlowLayout.LEFT, 7, 3));
        rowConnect.setOpaque(false);

        rowConnect.add(createFieldLabel("Máy chủ:"));
        rowConnect.add(txtHost);
        rowConnect.add(createFieldLabel("Cổng:"));
        rowConnect.add(txtPort);

        btnDiscoverUdp.setToolTipText("Phát tín hiệu quảng bá UDP cổng 8007 để tự động tìm máy chủ trong mạng nội bộ");
        btnConnect.setToolTipText("Kết nối hoặc ngắt kết nối tới máy chủ trò chuyện");
        btnReconnect.setToolTipText("Khôi phục lại kết nối, biệt danh và phòng trò chuyện sau khi mất mạng");
        btnLocalServer.setToolTipText("Bật máy chủ Tiếng Việt ngay trên máy này (cổng 7007) để tự trò chuyện thử không cần máy chủ ngoài");
        btnNewWindow.setToolTipText("Mở thêm một cửa sổ người dùng nữa để trò chuyện Tiếng Việt qua lại trực tiếp");

        chkAutoJoin.setOpaque(false);
        chkAutoJoin.setFont(uiFont(Font.PLAIN, 12));
        chkAutoJoin.setForeground(TEXT_PRIMARY);
        chkAutoJoin.setToolTipText("Khi vừa kết nối thành công, tự động đặt biệt danh và vào phòng đang chọn để trò chuyện ngay");

        rowConnect.add(btnDiscoverUdp);
        rowConnect.add(btnConnect);
        rowConnect.add(btnReconnect);
        rowConnect.add(chkAutoJoin);
        rowConnect.add(createVerticalDivider());
        rowConnect.add(btnLocalServer);
        rowConnect.add(btnNewWindow);

        // --- Hàng 2: Biệt danh, Phòng trò chuyện & Thao tác thành viên ---
        JPanel rowRoom = new JPanel(new WrapLayout(FlowLayout.LEFT, 7, 3));
        rowRoom.setOpaque(false);

        ModernButton btnSetNick = new ModernButton("Đặt biệt danh", SLATE_LIGHT_BTN, TEXT_PRIMARY);
        btnSetNick.setToolTipText("Đổi biệt danh hiển thị khi trò chuyện");

        cboRoom.setEditable(true);
        cboRoom.setFont(uiFont(Font.PLAIN, 13));
        cboRoom.setPreferredSize(new Dimension(115, 31));
        cboRoom.setSelectedItem("lop");

        ModernButton btnJoin = new ModernButton("Vào phòng", PRIMARY_BLUE, Color.WHITE);
        ModernButton btnLeave = new ModernButton("Rời phòng", SLATE_LIGHT_BTN, TEXT_PRIMARY);
        ModernButton btnRooms = new ModernButton("Danh sách phòng", SLATE_LIGHT_BTN, TEXT_PRIMARY);
        ModernButton btnWho = new ModernButton("Thành viên phòng", SLATE_LIGHT_BTN, TEXT_PRIMARY);
        ModernButton btnWhois = new ModernButton("Tra cứu", SLATE_LIGHT_BTN, TEXT_PRIMARY);
        ModernButton btnPrivateMsg = new ModernButton("Nhắn tin riêng", INDIGO_ACCENT, Color.WHITE);

        btnJoin.setToolTipText("Tham gia vào phòng trò chuyện đã chọn");
        btnLeave.setToolTipText("Rời khỏi phòng trò chuyện hiện tại");
        btnRooms.setToolTipText("Xem danh sách tất cả các phòng đang hoạt động trên máy chủ");
        btnWho.setToolTipText("Xem danh sách các thành viên đang có mặt trong phòng hiện tại");
        btnWhois.setToolTipText("Tra cứu địa chỉ mạng và phòng hiện tại của một thành viên bất kỳ");
        btnPrivateMsg.setToolTipText("Gửi tin nhắn Tiếng Việt riêng tư tới một thành viên");

        rowRoom.add(createFieldLabel("Biệt danh:"));
        rowRoom.add(txtNick);
        rowRoom.add(btnSetNick);
        rowRoom.add(createVerticalDivider());
        rowRoom.add(createFieldLabel("Phòng:"));
        rowRoom.add(cboRoom);
        rowRoom.add(btnJoin);
        rowRoom.add(btnLeave);
        rowRoom.add(createVerticalDivider());
        rowRoom.add(btnRooms);
        rowRoom.add(btnWho);
        rowRoom.add(btnWhois);
        rowRoom.add(btnPrivateMsg);

        // --- Hàng 3: Dòng thông tin điểm cuối gọn gàng ---
        JPanel rowEndpoints = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 1));
        rowEndpoints.setOpaque(false);
        lblEndpoints.setFont(uiFont(Font.PLAIN, 12));
        lblEndpoints.setForeground(TEXT_MUTED);
        rowEndpoints.add(lblEndpoints);

        rows.add(rowConnect);
        rows.add(createHorizontalDivider());
        rows.add(rowRoom);
        rows.add(rowEndpoints);

        card.add(rows, BorderLayout.CENTER);

        // Gắn sự kiện điều khiển
        btnDiscoverUdp.addActionListener(e -> runUdpDiscovery());
        btnConnect.addActionListener(e -> toggleConnect());
        btnReconnect.addActionListener(e -> new Thread(() -> engine.reconnect(true), "UI-Reconnect").start());
        btnLocalServer.addActionListener(e -> toggleLocalDemoServer());
        btnNewWindow.addActionListener(e -> openAnotherClientWindow());

        btnSetNick.addActionListener(e -> applyNickname());
        txtNick.addActionListener(e -> applyNickname());

        btnJoin.addActionListener(e -> joinSelectedRoom());
        btnLeave.addActionListener(e -> engine.handleUserCommand("/leave"));
        btnRooms.addActionListener(e -> engine.handleUserCommand("/rooms"));
        btnWho.addActionListener(e -> engine.handleUserCommand("/who"));
        btnWhois.addActionListener(e -> showWhoisDialog());
        btnPrivateMsg.addActionListener(e -> showPrivateMessageDialog());

        return card;
    }

    private JComponent buildChatCard() {
        CardPanel chatCard = new CardPanel(new BorderLayout(0, 8));
        chatCard.setBorder(new EmptyBorder(10, 12, 12, 12));

        // Thanh tiêu đề khung trò chuyện
        JPanel chatHeader = new JPanel(new BorderLayout(8, 0));
        chatHeader.setOpaque(false);
        lblChatTitle.setFont(uiFont(Font.BOLD, 14));
        lblChatTitle.setForeground(TEXT_PRIMARY);

        JPanel chatHeaderTools = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        chatHeaderTools.setOpaque(false);

        chkHideAuto.setOpaque(false);
        chkHideAuto.setFont(uiFont(Font.PLAIN, 12));
        chkHideAuto.setForeground(TEXT_MUTED);
        chkHideAuto.setToolTipText("Ẩn các dòng AUTO#1/20 trong khung trò chuyện để không làm trôi tin nhắn Tiếng Việt (bộ đếm bên phải vẫn thống kê đầy đủ)");

        ModernButton btnHelp = new ModernButton("Hướng dẫn", SLATE_LIGHT_BTN, TEXT_PRIMARY);
        btnHelp.setCompact(true);
        btnHelp.addActionListener(e -> engine.handleUserCommand("/trogiup"));

        ModernButton btnClearChat = new ModernButton("Xóa khung chat", SLATE_LIGHT_BTN, TEXT_PRIMARY);
        btnClearChat.setCompact(true);
        btnClearChat.addActionListener(e -> chatPane.setText(""));

        chatHeaderTools.add(chkHideAuto);
        chatHeaderTools.add(btnHelp);
        chatHeaderTools.add(btnClearChat);

        chatHeader.add(lblChatTitle, BorderLayout.WEST);
        chatHeader.add(chatHeaderTools, BorderLayout.EAST);

        // Vùng hiển thị hội thoại Tiếng Việt
        chatPane.setEditable(false);
        chatPane.setBackground(new Color(0xF8, 0xFA, 0xFC));
        chatPane.setBorder(new EmptyBorder(10, 12, 10, 12));
        chatPane.setFont(uiFont(Font.PLAIN, 14));

        JScrollPane chatScroll = new JScrollPane(chatPane);
        chatScroll.setBorder(BorderFactory.createLineBorder(new Color(0xE2, 0xE8, 0xF0), 1, true));

        // Khu vực dưới: Thanh biểu tượng cảm xúc & câu mẫu Tiếng Việt + Ô nhập tin nhắn
        JPanel bottomComposer = new JPanel(new BorderLayout(0, 6));
        bottomComposer.setOpaque(false);

        JPanel quickBar = new JPanel(new WrapLayout(FlowLayout.LEFT, 5, 2));
        quickBar.setOpaque(false);

        JLabel lblQuick = new JLabel("Chèn nhanh:");
        lblQuick.setFont(uiFont(Font.PLAIN, 12));
        lblQuick.setForeground(TEXT_MUTED);
        quickBar.add(lblQuick);

        String[] emojis = {"😀", "😄", "👍", "❤️", "🎉", "🔥", "🤝"};
        for (String em : emojis) {
            ModernButton b = new ModernButton(em, new Color(0xF1, 0xF5, 0xF9), TEXT_PRIMARY);
            b.setCompact(true);
            b.setToolTipText("Chèn biểu tượng " + em + " vào ô soạn tin nhắn");
            b.addActionListener(e -> insertEmojiIntoInput(em));
            quickBar.add(b);
        }

        quickBar.add(Box.createHorizontalStrut(4));
        quickBar.add(createQuickPhraseButton("Chào cả phòng",
                "Xin chào tất cả mọi người trong phòng nhé! 👋"));
        quickBar.add(createQuickPhraseButton("Thử dấu Tiếng Việt",
                "Kiểm tra truyền nhận Tiếng Việt có dấu chuẩn UTF-8: Tiếng Việt giàu và đẹp! ✨"));
        quickBar.add(createQuickPhraseButton("Điểm danh Nhóm 07",
                "Thành viên Nhóm 07 đã kết nối sẵn sàng thảo luận! 🚀"));

        JPanel inputRow = new JPanel(new BorderLayout(8, 0));
        inputRow.setOpaque(false);

        txtInput.setFont(uiFont(Font.PLAIN, 14));
        txtInput.setPreferredSize(new Dimension(200, 40));

        ModernButton btnSend = new ModernButton("Gửi tin nhắn", PRIMARY_BLUE, Color.WHITE);
        btnSend.setFont(uiFont(Font.BOLD, 14));
        btnSend.setPreferredSize(new Dimension(138, 40));

        btnSend.addActionListener(e -> submitInputField());
        txtInput.addActionListener(e -> submitInputField());

        inputRow.add(txtInput, BorderLayout.CENTER);
        inputRow.add(btnSend, BorderLayout.EAST);

        bottomComposer.add(quickBar, BorderLayout.NORTH);
        bottomComposer.add(inputRow, BorderLayout.SOUTH);

        chatCard.add(chatHeader, BorderLayout.NORTH);
        chatCard.add(chatScroll, BorderLayout.CENTER);
        chatCard.add(bottomComposer, BorderLayout.SOUTH);

        return chatCard;
    }

    private ModernButton createQuickPhraseButton(String label, String fullSentence) {
        ModernButton btn = new ModernButton(label, new Color(0xEF, 0xF6, 0xFF), new Color(0x1D, 0x4E, 0xD8));
        btn.setCompact(true);
        btn.setToolTipText("Gửi nhanh câu Tiếng Việt: \"" + fullSentence + "\"");
        btn.addActionListener(e -> {
            if (engine.isConnected()) {
                engine.handleUserCommand(fullSentence);
            } else {
                txtInput.setText(fullSentence);
                txtInput.requestFocusInWindow();
            }
        });
        return btn;
    }

    private JComponent buildRightToolsCard() {
        CardPanel rightCard = new CardPanel(new BorderLayout());
        rightCard.setBorder(new EmptyBorder(8, 10, 10, 10));

        rightTabs.setFont(uiFont(Font.BOLD, 13));

        // ===== NGĂN 1: KIỂM THỬ & THỐNG KÊ =====
        JPanel autoTab = new JPanel(new BorderLayout(0, 8));
        autoTab.setOpaque(false);
        autoTab.setBorder(new EmptyBorder(8, 4, 4, 4));

        JPanel autoControls = new JPanel(new BorderLayout(0, 6));
        autoControls.setOpaque(false);

        JPanel autoRow1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        autoRow1.setOpaque(false);
        autoRow1.add(createFieldLabel("Số lượng tin tự động:"));
        txtAutoCount.setPreferredSize(new Dimension(64, 31));
        autoRow1.add(txtAutoCount);

        ModernButton btnRunAuto = new ModernButton("Phát tự động /auto (50 ms/tin)", PRIMARY_BLUE, Color.WHITE);
        btnRunAuto.addActionListener(e -> {
            rightTabs.setSelectedIndex(0);
            engine.handleUserCommand("/auto " + txtAutoCount.getText().trim());
        });
        autoRow1.add(btnRunAuto);

        JPanel autoRow2 = new JPanel(new BorderLayout());
        autoRow2.setOpaque(false);
        btnStress.setToolTipText("Liên tục gửi /join và /leave (120 vòng, 25 ms) cho Demo Client 2 ở Bước 6 khi SAFE_MODE = false");
        btnStress.addActionListener(e -> toggleStressTest());
        autoRow2.add(btnStress, BorderLayout.CENTER);

        autoControls.add(autoRow1, BorderLayout.NORTH);
        autoControls.add(autoRow2, BorderLayout.SOUTH);

        JTable autoTable = new JTable(autoTableModel);
        autoTable.setFont(uiFont(Font.PLAIN, 13));
        autoTable.setRowHeight(28);
        autoTable.setGridColor(new Color(0xE2, 0xE8, 0xF0));
        autoTable.setSelectionBackground(new Color(0xDB, 0xEA, 0xFE));
        autoTable.setSelectionForeground(TEXT_PRIMARY);
        autoTable.setFillsViewportHeight(true);

        JTableHeader header = autoTable.getTableHeader();
        header.setFont(uiFont(Font.BOLD, 12));
        header.setBackground(new Color(0xF1, 0xF5, 0xF9));
        header.setForeground(TEXT_PRIMARY);
        header.setPreferredSize(new Dimension(header.getPreferredSize().width, 32));

        DefaultTableCellRenderer cellRenderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                                                           boolean isSelected, boolean hasFocus, int row, int column) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                lbl.setBorder(new EmptyBorder(0, 8, 0, 8));
                lbl.setHorizontalAlignment(column == 0 ? SwingConstants.LEFT : SwingConstants.CENTER);
                if (!isSelected) {
                    lbl.setBackground(row % 2 == 0 ? Color.WHITE : new Color(0xF8, 0xFA, 0xFC));
                }
                if (column == 4 && value != null) {
                    String text = value.toString();
                    lbl.setFont(uiFont(Font.BOLD, 12));
                    lbl.setForeground(text.startsWith("ĐÚNG") ? EMERALD_GREEN : DANGER_RED);
                } else {
                    lbl.setFont(uiFont(Font.PLAIN, 13));
                    lbl.setForeground(TEXT_PRIMARY);
                }
                return lbl;
            }
        };
        for (int i = 0; i < autoTable.getColumnCount(); i++) {
            autoTable.getColumnModel().getColumn(i).setCellRenderer(cellRenderer);
        }

        JScrollPane tableScroll = new JScrollPane(autoTable);
        tableScroll.setBorder(BorderFactory.createLineBorder(new Color(0xE2, 0xE8, 0xF0), 1, true));

        JPanel autoBottom = new JPanel(new BorderLayout(6, 4));
        autoBottom.setOpaque(false);
        lblAutoTotal.setFont(uiFont(Font.BOLD, 12));
        lblAutoTotal.setForeground(TEXT_PRIMARY);

        JPanel autoBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        autoBtns.setOpaque(false);
        ModernButton btnPrintStats = new ModernButton("In báo cáo", SLATE_LIGHT_BTN, TEXT_PRIMARY);
        ModernButton btnResetStats = new ModernButton("Đặt lại bộ đếm", SLATE_LIGHT_BTN, TEXT_PRIMARY);
        btnPrintStats.setCompact(true);
        btnResetStats.setCompact(true);
        btnPrintStats.addActionListener(e -> engine.handleUserCommand("/stats"));
        btnResetStats.addActionListener(e -> engine.handleUserCommand("/resetstats"));
        autoBtns.add(btnPrintStats);
        autoBtns.add(btnResetStats);

        autoBottom.add(lblAutoTotal, BorderLayout.WEST);
        autoBottom.add(autoBtns, BorderLayout.EAST);

        autoTab.add(autoControls, BorderLayout.NORTH);
        autoTab.add(tableScroll, BorderLayout.CENTER);
        autoTab.add(autoBottom, BorderLayout.SOUTH);

        // ===== NGĂN 2: CHẨN ĐOÁN MẠNG =====
        JPanel netTab = new JPanel(new BorderLayout(0, 8));
        netTab.setOpaque(false);
        netTab.setBorder(new EmptyBorder(8, 4, 4, 4));

        JPanel netBtnGrid = new JPanel(new GridLayout(2, 3, 6, 6));
        netBtnGrid.setOpaque(false);

        ModernButton btnNetIp = new ModernButton("Xem IP máy này (Bước 0)", TEAL_ACCENT, Color.WHITE);
        ModernButton btnNetPing = new ModernButton("Đo phản hồi (Ping)", PRIMARY_BLUE, Color.WHITE);
        ModernButton btnNetTrace = new ModernButton("Dò tuyến (Tracert)", INDIGO_ACCENT, Color.WHITE);
        ModernButton btnNetAll = new ModernButton("Chạy toàn bộ (/net)", EMERALD_GREEN, Color.WHITE);
        ModernButton btnUdpTest = new ModernButton("Quảng bá UDP (8007)", AMBER_ORANGE, Color.WHITE);
        ModernButton btnNetClear = new ModernButton("Xóa kết quả", SLATE_LIGHT_BTN, TEXT_PRIMARY);

        btnNetIp.setCompact(true);
        btnNetPing.setCompact(true);
        btnNetTrace.setCompact(true);
        btnNetAll.setCompact(true);
        btnUdpTest.setCompact(true);
        btnNetClear.setCompact(true);

        btnNetIp.addActionListener(e -> runNetFromUi("ip"));
        btnNetPing.addActionListener(e -> runNetFromUi("ping"));
        btnNetTrace.addActionListener(e -> runNetFromUi("tracert"));
        btnNetAll.addActionListener(e -> runNetFromUi("all"));
        btnUdpTest.addActionListener(e -> runUdpDiscovery());
        btnNetClear.addActionListener(e -> txtNetArea.setText(""));

        netBtnGrid.add(btnNetIp);
        netBtnGrid.add(btnNetPing);
        netBtnGrid.add(btnNetTrace);
        netBtnGrid.add(btnNetAll);
        netBtnGrid.add(btnUdpTest);
        netBtnGrid.add(btnNetClear);

        txtNetArea.setEditable(false);
        txtNetArea.setBackground(new Color(0x0F, 0x17, 0x2A));
        txtNetArea.setForeground(new Color(0xE2, 0xE8, 0xF0));
        txtNetArea.setCaretColor(Color.WHITE);
        txtNetArea.setFont(monoFont(Font.PLAIN, 12));
        txtNetArea.setBorder(new EmptyBorder(10, 10, 10, 10));

        JScrollPane netScroll = new JScrollPane(txtNetArea);
        netScroll.setBorder(BorderFactory.createLineBorder(new Color(0x33, 0x41, 0x55), 1, true));

        netTab.add(netBtnGrid, BorderLayout.NORTH);
        netTab.add(netScroll, BorderLayout.CENTER);

        rightTabs.addTab("Thống kê tự động (/auto)", autoTab);
        rightTabs.addTab("Chẩn đoán mạng (/net)", netTab);
        rightCard.add(rightTabs, BorderLayout.CENTER);
        rightCard.setPreferredSize(new Dimension(440, 520));

        return rightCard;
    }

    private void printWelcomeGuide() {
        appendStyledBlock("🌟 Chào mừng bạn đến với Phòng Trò chuyện Tiếng Việt Đa tuyến — Nhóm 07!",
                INDIGO_ACCENT, true, null);
        appendStyledBlock("  1. Nếu muốn kết nối tới Máy chủ của nhóm: nhập địa chỉ máy chủ rồi bấm \"Kết nối\" (hoặc \"Dò máy chủ\").\n"
                        + "  2. Nếu muốn tự trò chuyện Tiếng Việt ngay trên máy này: bấm \"Bật máy chủ thử nghiệm\" (hệ thống tự kết nối vào phòng) rồi bấm \"Mở thêm cửa sổ\" để trò chuyện giữa nhiều người dùng!\n"
                        + "  3. Gõ Tiếng Việt có dấu (Unikey / EVKey / Telex / VNI) vào ô bên dưới và nhấn Enter để trò chuyện.",
                TEXT_MUTED, false, null);
    }

    // ===== Các hành động giao diện =====

    private void toggleLocalDemoServer() {
        if (LOCAL_SERVER.isRunning()) {
            LOCAL_SERVER.stop();
            refreshLocalServerButtonState();
            onSystemLog("[MÁY CHỦ THỬ NGHIỆM] Đã tắt máy chủ thử nghiệm nội bộ.");
            return;
        }
        int port = parsePortOrDefault();
        String err = LOCAL_SERVER.start(port);
        refreshLocalServerButtonState();
        if (err != null) {
            onSystemLog("[MÁY CHỦ THỬ NGHIỆM] " + err);
            JOptionPane.showMessageDialog(this, err, "Thông báo máy chủ thử nghiệm", JOptionPane.WARNING_MESSAGE);
        } else {
            txtHost.setText("localhost");
            txtPort.setText(String.valueOf(port));
            onSystemLog("[MÁY CHỦ THỬ NGHIỆM] Đã khởi chạy máy chủ Tiếng Việt nội bộ tại localhost:" + port
                    + " (hỗ trợ quảng bá UDP cổng " + ClientConfig.DEFAULT_UDP_PORT + "). Đang tự động kết nối...");
            if (!engine.isConnected()) {
                toggleConnect();
            }
        }
    }

    private void refreshLocalServerButtonState() {
        if (LOCAL_SERVER.isRunning()) {
            btnLocalServer.setText("Tắt máy chủ thử nghiệm (" + LOCAL_SERVER.getTcpPort() + ")");
            btnLocalServer.setColors(AMBER_ORANGE, Color.WHITE);
        } else {
            btnLocalServer.setText("Bật máy chủ thử nghiệm");
            btnLocalServer.setColors(EMERALD_GREEN, Color.WHITE);
        }
    }

    private void openAnotherClientWindow() {
        String host = txtHost.getText().trim().isEmpty() ? "localhost" : txtHost.getText().trim();
        int port = parsePortOrDefault();
        ChatClientSwing secondWindow = new ChatClientSwing(host, port);
        secondWindow.setVisible(true);
        if (LOCAL_SERVER.isRunning()) {
            secondWindow.toggleConnect();
        }
    }

    private int parsePortOrDefault() {
        try {
            return Integer.parseInt(txtPort.getText().trim());
        } catch (NumberFormatException e) {
            return ClientConfig.DEFAULT_TCP_PORT;
        }
    }

    private void runUdpDiscovery() {
        btnDiscoverUdp.setEnabled(false);
        new Thread(() -> {
            NetworkDiagnosticRunner.DiscoveredServer found = NetworkDiagnosticRunner.discoverServerViaUdp(
                    ClientConfig.DEFAULT_UDP_PORT, ClientConfig.UDP_TIMEOUT_MS, this::onSystemLog);
            SwingUtilities.invokeLater(() -> {
                btnDiscoverUdp.setEnabled(true);
                if (found != null) {
                    txtHost.setText(found.ipAddress);
                    txtPort.setText(String.valueOf(found.tcpPort));
                }
            });
        }, "UI-UDP-Discover").start();
    }

    private void toggleConnect() {
        if (engine.isConnected()) {
            engine.disconnect();
            return;
        }
        String host = txtHost.getText().trim();
        if (host.isEmpty()) {
            host = "localhost";
            txtHost.setText(host);
        }
        int port;
        try {
            port = Integer.parseInt(txtPort.getText().trim());
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this,
                    "Cổng kết nối phải là một số nguyên hợp lệ (ví dụ: 7007)!",
                    "Lỗi cấu hình cổng", JOptionPane.ERROR_MESSAGE);
            return;
        }

        btnConnect.setEnabled(false);
        lblStatusBadge.updatePill("● Đang kết nối...", new Color(0xFE, 0xF3, 0xC7), new Color(0x92, 0x40, 0x0E));

        final String targetHost = host;
        final boolean autoJoin = chkAutoJoin.isSelected();
        final String initialNick = txtNick.getText().trim();
        final String initialRoom = getSelectedRoomName();

        new Thread(() -> {
            boolean ok = engine.connect(targetHost, port, false);
            if (ok && autoJoin) {
                if (!initialNick.isEmpty()) {
                    engine.handleUserCommand("/nick " + initialNick);
                }
                if (!initialRoom.isEmpty()) {
                    engine.handleUserCommand("/join " + initialRoom);
                }
            }
            SwingUtilities.invokeLater(() -> {
                btnConnect.setEnabled(true);
                if (!ok) {
                    lblStatusBadge.updatePill("● Kết nối thất bại",
                            new Color(0xFE, 0xE2, 0xE2), new Color(0x99, 0x1B, 0x1B));
                } else {
                    txtInput.requestFocusInWindow();
                }
            });
        }, "UI-Connect").start();
    }

    private void applyNickname() {
        String nick = txtNick.getText().trim();
        if (nick.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Vui lòng nhập biệt danh trước khi đặt tên!",
                    "Thiếu biệt danh", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        if (nick.contains(" ")) {
            nick = nick.replaceAll("\\s+", "_");
            txtNick.setText(nick);
        }
        engine.handleUserCommand("/nick " + nick);
    }

    private String getSelectedRoomName() {
        Object item = cboRoom.getEditor().getItem();
        if (item == null) {
            item = cboRoom.getSelectedItem();
        }
        return item == null ? "lop" : item.toString().trim();
    }

    private void joinSelectedRoom() {
        String room = getSelectedRoomName();
        if (room.isEmpty()) {
            room = "lop";
            cboRoom.setSelectedItem(room);
        }
        engine.handleUserCommand("/join " + room);
        txtInput.requestFocusInWindow();
    }

    private void showWhoisDialog() {
        String target = JOptionPane.showInputDialog(this,
                "Nhập biệt danh của thành viên cần tra cứu thông tin mạng:",
                "Tra cứu thông tin thành viên", JOptionPane.QUESTION_MESSAGE);
        if (target != null && !target.trim().isEmpty()) {
            engine.handleUserCommand("/whois " + target.trim());
        }
    }

    private void showPrivateMessageDialog() {
        JDialog dialog = new JDialog(this, "Gửi tin nhắn riêng tư (Tiếng Việt UTF-8)", true);
        dialog.setSize(450, 220);
        dialog.setLocationRelativeTo(this);
        dialog.setLayout(new BorderLayout(10, 10));

        JPanel content = new JPanel(new GridBagLayout());
        content.setBackground(Color.WHITE);
        content.setBorder(new EmptyBorder(14, 16, 14, 16));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        ModernTextField txtTo = new ModernTextField(lastPrivateRecipient, 18, "Ví dụ: Nhom07_2");
        ModernTextField txtMsg = new ModernTextField("", 24, "Nhập nội dung tin nhắn riêng Tiếng Việt...");

        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 0;
        content.add(createFieldLabel("Người nhận:"), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        content.add(txtTo, gbc);

        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.weightx = 0;
        content.add(createFieldLabel("Nội dung:"), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        content.add(txtMsg, gbc);

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        btnRow.setBackground(BG_APP);
        ModernButton btnCancel = new ModernButton("Hủy bỏ", SLATE_LIGHT_BTN, TEXT_PRIMARY);
        ModernButton btnSendPm = new ModernButton("Gửi tin riêng", INDIGO_ACCENT, Color.WHITE);

        Runnable doSend = () -> {
            String to = txtTo.getText().trim();
            String msg = txtMsg.getText().trim();
            if (to.isEmpty() || msg.isEmpty()) {
                JOptionPane.showMessageDialog(dialog,
                        "Vui lòng nhập đầy đủ biệt danh người nhận và nội dung tin nhắn!",
                        "Thiếu thông tin", JOptionPane.WARNING_MESSAGE);
                return;
            }
            lastPrivateRecipient = to;
            engine.handleUserCommand("/pm " + to + " " + msg);
            dialog.dispose();
        };

        btnCancel.addActionListener(e -> dialog.dispose());
        btnSendPm.addActionListener(e -> doSend.run());
        txtMsg.addActionListener(e -> doSend.run());

        btnRow.add(btnCancel);
        btnRow.add(btnSendPm);

        dialog.add(content, BorderLayout.CENTER);
        dialog.add(btnRow, BorderLayout.SOUTH);
        dialog.setVisible(true);
    }

    private void toggleStressTest() {
        if (engine.isStressRunning()) {
            engine.stopStressTest();
            btnStress.setText("Kiểm thử xung đột Vào / Rời liên tục (Bước 6)");
            btnStress.setColors(DANGER_RED, Color.WHITE);
        } else {
            String room = getSelectedRoomName();
            if (room.isEmpty()) {
                room = "lop";
            }
            engine.startJoinLeaveStress(room, ClientConfig.DEFAULT_STRESS_ROUNDS, ClientConfig.DEFAULT_STRESS_DELAY_MS);
            btnStress.setText("Đang chạy xung đột Vào / Rời — Bấm để dừng");
            btnStress.setColors(AMBER_ORANGE, Color.WHITE);
        }
    }

    private void insertEmojiIntoInput(String emoji) {
        int pos = txtInput.getCaretPosition();
        String current = txtInput.getText();
        String updated = current.substring(0, pos) + emoji + current.substring(pos);
        txtInput.setText(updated);
        txtInput.setCaretPosition(pos + emoji.length());
        txtInput.requestFocusInWindow();
    }

    private void submitInputField() {
        String text = txtInput.getText().trim();
        if (text.isEmpty()) {
            return;
        }
        txtInput.setText("");
        String lower = text.toLowerCase(Locale.ROOT);
        if (lower.startsWith("/net") || lower.startsWith("/mang")) {
            rightTabs.setSelectedIndex(1);
            onSystemLog("[CHẨN ĐOÁN MẠNG] Đang thực thi lệnh qua ProcessBuilder — xem kết quả trực tiếp tại ngăn 'Chẩn đoán mạng (/net)' bên phải.");
        } else if (lower.startsWith("/auto") || lower.startsWith("/tudong")) {
            rightTabs.setSelectedIndex(0);
        }
        engine.handleUserCommand(text);
        txtInput.requestFocusInWindow();
    }

    private void runNetFromUi(String mode) {
        rightTabs.setSelectedIndex(1);
        String target = txtHost.getText().trim();
        if (target.isEmpty()) {
            target = "localhost";
        }
        NetworkDiagnosticRunner.runNetCommandAsync(mode, target, this::onNetOutput);
    }

    // ===== Hiển thị hội thoại giàu định dạng trên JTextPane =====

    private void renderIncomingLine(String rawLine, boolean isSystemLog) {
        if (rawLine == null) {
            return;
        }
        SwingUtilities.invokeLater(() -> {
            String trimmed = rawLine.trim();
            if (trimmed.isEmpty()) {
                return;
            }

            // Lọc bớt dòng AUTO#1/20 trong khung trò chuyện nếu người dùng bật "Thu gọn tin tự động"
            if (!isSystemLog && AutoMessageTracker.isAutoBroadcastLine(trimmed)) {
                if (chkHideAuto.isSelected()) {
                    return;
                }
                appendTimestamp();
                appendSpan(trimmed + "\n", new Color(0x94, 0xA3, 0xB8), false, null, 12);
                scrollToBottom();
                return;
            }

            String lower = trimmed.toLowerCase(Locale.ROOT);

            // 1. Tin nhắn riêng tư
            if (trimmed.startsWith("[Tin riêng") || lower.startsWith("[pm")) {
                appendTimestamp();
                appendSpan("🔒 " + trimmed + "\n", new Color(0x6D, 0x28, 0xD9), true,
                        new Color(0xF5, 0xF3, 0xFF), 14);
                scrollToBottom();
                return;
            }

            // Giảm tải hiển thị hàng trăm dòng OK/thông báo vào-rời khi đang chạy kiểm thử xung đột Bước 6
            if (!isSystemLog && engine.isStressRunning()
                    && (trimmed.startsWith("OK") || trimmed.contains("tham gia phòng") || trimmed.contains("rời khỏi phòng"))) {
                return;
            }

            // 1.5. Phản hồi danh sách phòng chuẩn giao thức BT03: "ROOMS lop(2) nhom07(0) ..."
            if (!isSystemLog && trimmed.startsWith("ROOMS")) {
                String listPart = trimmed.length() > 5 ? trimmed.substring(5).trim() : "(trống)";
                appendTimestamp();
                appendSpan("📋 Danh sách phòng đang mở trên máy chủ: " + listPart + "\n",
                        TEAL_ACCENT, true, null, 13);
                scrollToBottom();
                return;
            }

            // 2. Tin nhắn hội thoại trong phòng: [tên_phòng] người_gửi: nội_dung
            if (!isSystemLog && !trimmed.startsWith("  (Lịch sử)")) {
                Matcher m = ROOM_MSG_PATTERN.matcher(trimmed);
                if (m.matches()) {
                    String room = m.group(1).trim();
                    String sender = m.group(2).trim();
                    String content = m.group(3);
                    // Loại trừ các dòng tiêu đề hệ thống như "[Thành viên phòng lop]: ..." hoặc "[Thông tin thành viên]"
                    if (!room.startsWith("Thành viên") && !room.startsWith("Thông tin")
                            && !room.startsWith("Danh sách") && !room.startsWith("Lịch sử")) {
                        String myNick = engine.getCurrentNick();
                        boolean isMe = (myNick != null && myNick.equalsIgnoreCase(sender));

                        appendTimestamp();
                        appendSpan("[" + room + "] ", new Color(0x02, 0x84, 0xC7), true, null, 13);
                        if (isMe) {
                            appendSpan("Bạn (" + sender + "): ", PRIMARY_BLUE, true, null, 14);
                            appendSpan(content + "\n", TEXT_PRIMARY, false, new Color(0xEF, 0xF6, 0xFF), 14);
                        } else {
                            Color senderColor = SENDER_PALETTE[Math.abs(sender.hashCode()) % SENDER_PALETTE.length];
                            appendSpan(sender + ": ", senderColor, true, null, 14);
                            appendSpan(content + "\n", new Color(0x1E, 0x29, 0x3B), false, null, 14);
                        }
                        scrollToBottom();
                        return;
                    }
                }
            }

            // 3. Thông báo lỗi / cảnh báo mất mạng
            if (trimmed.startsWith("ERR") || trimmed.contains("[LỖI") || trimmed.contains("[CẢNH BÁO")
                    || trimmed.contains("[CHƯA KẾT NỐI]")) {
                String viLine = trimmed.startsWith("ERR ")
                        ? ("Thông báo lỗi từ máy chủ: " + trimmed.substring(4))
                        : trimmed;
                appendTimestamp();
                appendSpan("⚠ " + viLine + "\n", DANGER_RED, true, null, 13);
                scrollToBottom();
                return;
            }

            // 4. Phản hồi thành công từ máy chủ
            if (trimmed.startsWith("OK") || trimmed.startsWith("[KẾT NỐI THÀNH CÔNG]")
                    || trimmed.startsWith("[KHÔI PHỤC PHIÊN]") || trimmed.contains("Thành công!")) {
                String viLine = translateServerOkLine(trimmed);
                appendTimestamp();
                appendSpan("✔ " + viLine + "\n", EMERALD_GREEN, true, null, 13);
                scrollToBottom();
                return;
            }

            // 5. Các thông báo hệ thống / báo cáo thống kê khác
            appendTimestamp();
            appendSpan(rawLine + "\n", new Color(0x33, 0x41, 0x55), false, null, 13);
            scrollToBottom();
        });
    }

    private String translateServerOkLine(String line) {
        if (line.equals("OK")) {
            return "Máy chủ xác nhận thao tác thành công.";
        }
        if (line.startsWith("OK ")) {
            String detail = line.substring(3).trim();
            return "Thành công: " + detail;
        }
        return line;
    }

    private void appendTimestamp() {
        String ts = "[" + LocalTime.now().format(TIME_FMT) + "] ";
        appendSpan(ts, new Color(0x94, 0xA3, 0xB8), false, null, 12);
    }

    private void appendStyledBlock(String text, Color fg, boolean bold, Color bg) {
        SwingUtilities.invokeLater(() -> {
            appendSpan(text + "\n", fg, bold, bg, 13);
            scrollToBottom();
        });
    }

    private void appendSpan(String text, Color fg, boolean bold, Color bg, int fontSize) {
        StyledDocument doc = chatPane.getStyledDocument();
        SimpleAttributeSet attrs = new SimpleAttributeSet();
        StyleConstants.setFontFamily(attrs, UI_FONT_FAMILY);
        StyleConstants.setFontSize(attrs, fontSize);
        StyleConstants.setForeground(attrs, fg);
        StyleConstants.setBold(attrs, bold);
        if (bg != null) {
            StyleConstants.setBackground(attrs, bg);
        }
        try {
            doc.insertString(doc.getLength(), text, attrs);
        } catch (BadLocationException ignored) {
        }
    }

    private void scrollToBottom() {
        chatPane.setCaretPosition(chatPane.getStyledDocument().getLength());
    }

    // ===== Các phương thức xây dựng thành phần phụ trợ =====

    private JLabel createFieldLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(uiFont(Font.BOLD, 12));
        lbl.setForeground(new Color(0x33, 0x41, 0x55));
        return lbl;
    }

    private Component createVerticalDivider() {
        JSeparator sep = new JSeparator(SwingConstants.VERTICAL);
        sep.setPreferredSize(new Dimension(2, 22));
        sep.setForeground(new Color(0xCB, 0xD5, 0xE1));
        return sep;
    }

    private Component createHorizontalDivider() {
        JSeparator sep = new JSeparator(SwingConstants.HORIZONTAL);
        sep.setMaximumSize(new Dimension(Integer.MAX_VALUE, 2));
        sep.setForeground(new Color(0xE2, 0xE8, 0xF0));
        return sep;
    }

    // ===== Triển khai ClientListener (cập nhật an toàn trên Swing EDT) =====

    @Override
    public void onConnected(String localEndpoint, String resolvedServerInfo) {
        SwingUtilities.invokeLater(() -> {
            lblStatusBadge.updatePill("● Đã kết nối máy chủ",
                    new Color(0xDC, 0xFC, 0xE7), new Color(0x16, 0x65, 0x34));
            lblEndpoints.setText("Địa chỉ máy trạm: " + localEndpoint + "   ➜   Máy chủ đích: " + resolvedServerInfo);
            btnConnect.setText("Ngắt kết nối");
            btnConnect.setColors(DANGER_RED, Color.WHITE);
            txtHost.setEditable(false);
            txtPort.setEditable(false);
            refreshLocalServerButtonState();
        });
    }

    @Override
    public void onDisconnected(String reason, boolean unexpected) {
        SwingUtilities.invokeLater(() -> {
            if (unexpected) {
                lblStatusBadge.updatePill("● Mất kết nối mạng",
                        new Color(0xFE, 0xE2, 0xE2), new Color(0x99, 0x1B, 0x1B));
            } else {
                lblStatusBadge.updatePill("● Chưa kết nối",
                        new Color(0xFE, 0xE2, 0xE2), new Color(0x99, 0x1B, 0x1B));
            }
            btnConnect.setText("Kết nối");
            btnConnect.setColors(PRIMARY_BLUE, Color.WHITE);
            btnStress.setText("Kiểm thử xung đột Vào / Rời liên tục (Bước 6)");
            btnStress.setColors(DANGER_RED, Color.WHITE);
            txtHost.setEditable(true);
            txtPort.setEditable(true);
            refreshLocalServerButtonState();

            String msg = (unexpected ? "[CẢNH BÁO MẤT MẠNG] " : "[NGẮT KẾT NỐI] ") + reason
                    + (unexpected ? " -> Hãy bấm nút 'Kết nối lại' hoặc gõ '/ketnoilai' để khôi phục phiên trò chuyện." : "");
            renderIncomingLine(msg, true);
        });
    }

    @Override
    public void onSessionStateChanged(String nickname, String room) {
        SwingUtilities.invokeLater(() -> {
            lblNickBadge.setText("Biệt danh: " + (nickname != null ? nickname : "Chưa đặt"));
            lblRoomBadge.setText("Phòng: " + (room != null ? room : "Chưa vào"));
            if (nickname != null && !nickname.isEmpty()) {
                txtNick.setText(nickname);
            }
            if (room != null && !room.isEmpty()) {
                cboRoom.setSelectedItem(room);
                lblChatTitle.setText("Khung Trò chuyện Tiếng Việt — Đang ở phòng [" + room + "]");
            } else {
                lblChatTitle.setText("Khung Trò chuyện Tiếng Việt (Chuẩn UTF-8)");
            }
        });
    }

    @Override
    public void onServerLineReceived(String line) {
        renderIncomingLine(line, false);
    }

    @Override
    public void onSystemLog(String message) {
        renderIncomingLine(message, true);
        if (message != null && message.contains("Đã hoàn tất chuỗi vào/rời phòng liên tục")) {
            SwingUtilities.invokeLater(() -> {
                btnStress.setText("Kiểm thử xung đột Vào / Rời liên tục (Bước 6)");
                btnStress.setColors(DANGER_RED, Color.WHITE);
            });
        }
    }

    @Override
    public void onAutoStatsUpdated(List<AutoMessageTracker.SenderStats> statsList, int totalFromOthers) {
        SwingUtilities.invokeLater(() -> {
            autoTableModel.setRowCount(0);
            int expectedSum = 0;
            for (AutoMessageTracker.SenderStats s : statsList) {
                expectedSum += s.expectedTotal;
                autoTableModel.addRow(new Object[]{
                        s.senderName,
                        s.roomName,
                        s.receivedCount + " / " + s.expectedTotal,
                        s.lastSeq,
                        s.inOrder ? "ĐÚNG THỨ TỰ" : ("SAI (" + s.outOfOrderCount + " lỗi)")
                });
            }
            if (statsList.isEmpty()) {
                lblAutoTotal.setText("Tổng tin /auto từ máy khác: 0 tin");
            } else {
                int otherCount = statsList.size();
                int perSender = statsList.get(0).expectedTotal;
                lblAutoTotal.setText(String.format("Tổng từ %d máy khác: %d / %d tin  [= %d × (%d − 1) máy]",
                        otherCount, totalFromOthers, expectedSum, perSender, otherCount + 1));
            }
        });
    }

    @Override
    public void onNetOutput(String line) {
        SwingUtilities.invokeLater(() -> {
            txtNetArea.append(line + "\n");
            txtNetArea.setCaretPosition(txtNetArea.getDocument().getLength());
        });
    }

    // ===== Các lớp giao diện tùy chỉnh (Bo góc mượt, không phụ thuộc thư viện ngoài) =====

    private static final class CardPanel extends JPanel {
        CardPanel(BorderLayout layout) {
            super(layout);
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(BG_CARD);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
            g2.setColor(BORDER_CARD);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static final class PillLabel extends JLabel {
        private Color pillBg;

        PillLabel(String text, Color bg, Color fg) {
            super(text);
            this.pillBg = bg;
            setForeground(fg);
            setFont(uiFont(Font.BOLD, 12));
            setBorder(new EmptyBorder(5, 12, 5, 12));
            setOpaque(false);
        }

        void updatePill(String text, Color bg, Color fg) {
            setText(text);
            this.pillBg = bg;
            setForeground(fg);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(pillBg);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static final class ModernButton extends JButton {
        private Color baseBg;
        private boolean hovered = false;
        private boolean pressed = false;

        ModernButton(String text, Color bg, Color fg) {
            super(text);
            this.baseBg = bg;
            setForeground(fg);
            setFont(uiFont(Font.BOLD, 12));
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(7, 13, 7, 13));

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    pressed = false;
                    repaint();
                }

                @Override
                public void mousePressed(MouseEvent e) {
                    if (isEnabled()) {
                        pressed = true;
                        repaint();
                    }
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    pressed = false;
                    repaint();
                }
            });
        }

        void setCompact(boolean compact) {
            if (compact) {
                setFont(uiFont(Font.BOLD, 12));
                setBorder(new EmptyBorder(5, 9, 5, 9));
            }
        }

        void setColors(Color bg, Color fg) {
            this.baseBg = bg;
            setForeground(fg);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            Color drawColor = baseBg;
            if (!isEnabled()) {
                drawColor = new Color(0xCB, 0xD5, 0xE1);
            } else if (pressed) {
                drawColor = adjustBrightness(baseBg, -0.14f);
            } else if (hovered) {
                drawColor = adjustBrightness(baseBg, 0.08f);
            }

            g2.setColor(drawColor);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
            g2.dispose();
            super.paintComponent(g);
        }

        private static Color adjustBrightness(Color c, float factor) {
            int r = clamp((int) (c.getRed() + 255 * factor));
            int g = clamp((int) (c.getGreen() + 255 * factor));
            int b = clamp((int) (c.getBlue() + 255 * factor));
            return new Color(r, g, b);
        }

        private static int clamp(int v) {
            return Math.max(0, Math.min(255, v));
        }
    }

    private static final class ModernTextField extends JTextField {
        private final String placeholder;
        private boolean focused = false;

        ModernTextField(String text, int columns, String placeholder) {
            super(text, columns);
            this.placeholder = placeholder;
            setFont(uiFont(Font.PLAIN, 13));
            setForeground(TEXT_PRIMARY);
            setOpaque(false);
            setBorder(new EmptyBorder(6, 10, 6, 10));

            addFocusListener(new FocusAdapter() {
                @Override
                public void focusGained(FocusEvent e) {
                    focused = true;
                    repaint();
                }

                @Override
                public void focusLost(FocusEvent e) {
                    focused = false;
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(isEditable() ? Color.WHITE : new Color(0xF1, 0xF5, 0xF9));
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 9, 9);

            g2.setColor(focused ? PRIMARY_BLUE : new Color(0xCB, 0xD5, 0xE1));
            g2.setStroke(new BasicStroke(focused ? 1.6f : 1.0f));
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 9, 9);
            g2.dispose();

            super.paintComponent(g);

            if (getText().isEmpty() && placeholder != null && !placeholder.isEmpty()) {
                Graphics2D gp = (Graphics2D) g.create();
                gp.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                gp.setColor(new Color(0x94, 0xA3, 0xB8));
                gp.setFont(getFont());
                FontMetrics fm = gp.getFontMetrics();
                int y = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
                gp.drawString(placeholder, getInsets().left, y);
                gp.dispose();
            }
        }
    }

    /**
     * Bố cục tự động xuống dòng mượt mà khi thu nhỏ chiều ngang cửa sổ (tránh bị khuất nút trên màn hình nhỏ / DPI cao).
     */
    private static final class WrapLayout extends FlowLayout {
        WrapLayout(int align, int hgap, int vgap) {
            super(align, hgap, vgap);
        }

        @Override
        public Dimension preferredLayoutSize(Container target) {
            return layoutSize(target, true);
        }

        @Override
        public Dimension minimumLayoutSize(Container target) {
            Dimension minimum = layoutSize(target, false);
            minimum.width -= (getHgap() + 1);
            return minimum;
        }

        private Dimension layoutSize(Container target, boolean preferred) {
            synchronized (target.getTreeLock()) {
                int targetWidth = target.getSize().width;
                Container container = target;
                while (container.getSize().width == 0 && container.getParent() != null) {
                    container = container.getParent();
                }
                targetWidth = container.getSize().width;
                if (targetWidth == 0) {
                    targetWidth = Integer.MAX_VALUE;
                }

                int hgap = getHgap();
                int vgap = getVgap();
                Insets insets = target.getInsets();
                int horizontalInsetsAndGap = insets.left + insets.right + (hgap * 2);
                int maxWidth = targetWidth - horizontalInsetsAndGap;

                Dimension dim = new Dimension(0, 0);
                int rowWidth = 0;
                int rowHeight = 0;

                int nmembers = target.getComponentCount();
                for (int i = 0; i < nmembers; i++) {
                    Component m = target.getComponent(i);
                    if (m.isVisible()) {
                        Dimension d = preferred ? m.getPreferredSize() : m.getMinimumSize();
                        if (rowWidth + d.width > maxWidth && rowWidth > 0) {
                            dim.width = Math.max(dim.width, rowWidth);
                            dim.height += rowHeight + vgap;
                            rowWidth = 0;
                            rowHeight = 0;
                        }
                        if (rowWidth != 0) {
                            rowWidth += hgap;
                        }
                        rowWidth += d.width;
                        rowHeight = Math.max(rowHeight, d.height);
                    }
                }
                dim.width = Math.max(dim.width, rowWidth);
                dim.height += rowHeight;
                dim.width += horizontalInsetsAndGap;
                dim.height += insets.top + insets.bottom + vgap * 2;
                return dim;
            }
        }
    }

    public static void main(String[] args) {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");

        String host = (args.length >= 1) ? args[0] : "localhost";
        int port = (args.length >= 2) ? Integer.parseInt(args[1]) : ClientConfig.DEFAULT_TCP_PORT;

        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }
        SwingUtilities.invokeLater(() -> {
            ChatClientSwing frame = new ChatClientSwing(host, port);
            frame.setVisible(true);
        });
    }
}
