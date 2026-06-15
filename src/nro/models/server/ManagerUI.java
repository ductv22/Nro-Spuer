package nro.models.server;

import nro.models.data.LocalManager;
import nro.models.database.PlayerDAO;
import nro.models.database.ShopManagerDAO;
import nro.models.event.EventManager;
import nro.models.item.Item;
import nro.models.player.Inventory;
import nro.models.player.Player;
import nro.models.services.InventoryService;
import nro.models.services.ItemService;
import nro.models.services.PlayerService;
import nro.models.services.Service;
import nro.models.services.RewardService;
import nro.models.services.TaskService;
import nro.models.task.TaskMain;
import nro.models.player_system.Template.ItemOptionTemplate;
import nro.models.player_system.Template.ItemTemplate;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.OutputStream;
import java.lang.management.ManagementFactory;
import java.io.PrintStream;
import java.text.DecimalFormat;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.HashSet;
import java.util.Set;
import org.json.simple.JSONArray;
import org.json.simple.JSONObject;

/**
 * Manager UI chạy chung JVM (Swing).
 * - Điều khiển bảo trì/restart/auto-maintenance
 * - Panel admin: buff tiền, tặng item, broadcast, kick player
 *
 * Lưu ý: UI chỉ gọi API sẵn có trong source, không thay đổi gameplay logic.
 */
public final class ManagerUI {

    private static volatile boolean launched = false;

    private final JFrame frame;
    private final ExecutorService worker;
    private final ScheduledExecutorService scheduler;
    private final DefaultListModel<Player> playerListModel;
    private final JList<Player> playerJList;
    private final JTextArea logArea;

    // server controls
    private final JLabel lblServerStatus;
    private final JLabel lblAutoStatus;
    private final JTextField tfMaintSeconds;
    private final JTextField tfRestartDelay;

    // auto maintenance controls
    private final JTextField tfAutoHour;
    private final JTextField tfAutoMin;
    private final JTextField tfAutoAnnounceMinutes;
    private final JTextField tfAutoAnnounceInterval;
    private final JTextField tfAutoCountdownSeconds;

    // runtime reload controls
    private final JLabel lblReloadSummary;
    private final JCheckBox cbReloadSyncOnlinePlayers;

    // realtime monitor
    private final JLabel lblOnlineCount;
    private final JLabel lblThreadCount;
    private final JLabel lblCpuUsage;
    private final JLabel lblRamUsage;
    private final JLabel lblWatchAlert;

    // shield / anti-ddos controls
    private final JLabel lblShieldSummary;
    private final JLabel lblShieldBlocked;
    private final JLabel lblShieldRejected;
    private final JLabel lblShieldAutoBlocked;
    private final JLabel lblShieldFirewall;
    private final JLabel lblShieldLastAction;
    private final JCheckBox cbShieldEnabled;
    private final JCheckBox cbShieldAutoBlock;
    private final JCheckBox cbShieldPacketGuard;
    private final JCheckBox cbShieldFirewall;
    private final JCheckBox cbShieldProtectLocal;
    private final JTextField tfShieldBurstWindow;
    private final JTextField tfShieldBurstLimit;
    private final JTextField tfShieldPacketWindow;
    private final JTextField tfShieldPreAuthPackets;
    private final JTextField tfShieldAuthedPackets;
    private final JTextField tfShieldWrongLoginLimit;
    private final JTextField tfShieldBlockSeconds;
    private final JTextField tfShieldManualIp;
    private final JTextField tfShieldManualReason;
    private final JTextField tfShieldManualSeconds;
    private final DefaultTableModel shieldIpTableModel;
    private final JTable shieldIpTable;
    private final DefaultTableModel shieldBlockedTableModel;
    private final JTable shieldBlockedTable;

    // admin controls
    private final JTextField tfSearchPlayer;
    private final JLabel lblSelected;
    private final JTextField tfAddGold;
    private final JTextField tfAddGem;
    private final JTextField tfAddRuby;
    private final JTextField tfAddVnd;
    private final JTextField tfTaskMainId;
    private final JTextField tfTaskSubIndex;
    private final JCheckBox cbAccountActive;
    private final JCheckBox cbAccountBanned;
    private final JLabel lblAccountFlags;

    // give item
    private final JTextField tfAdminGiveItemSearch;
    private final JComboBox<ItemEntry> cbAdminGiveItemPicker;
    private ItemEntry lastSelectedAdminGiveItem;
    private volatile boolean adminGiveItemComboUpdating = false;
    private final JTextField tfGiveItemId;
    private final JTextField tfGiveItemQty;
    private final JCheckBox cbInitItemBaseStats;
    private final JCheckBox cbOverwriteOptionParam;
    private final DefaultTableModel adminGiveItemTableModel;
    private final JTable adminGiveItemTable;
    private final JLabel lblAdminGiveItemIcon;
    private final JLabel lblAdminGiveItemPreview;

    // option editor (combobox + table)
    private final JComboBox<OptionEntry> cbOption;
    private final JTextField tfOptionId;
    private final JTextField tfOptionParam;
    private final DefaultTableModel optionTableModel;
    private final JTable optionTable;
    private final List<OptionEntry> optionEntriesAll;

    // ------------------------- option catalog (optionCatalog.txt) -------------------------
    private static final String OPTION_CATALOG_FILE = "optionCatalog.txt";
    private final Map<Integer, String> optionCatalog;
    private final DefaultListModel<CatalogEntry> catalogListModel;
    private final JList<CatalogEntry> catalogJList;
    private final DefaultListModel<CatalogEntry> selectedCatalogModel;
    private final JList<CatalogEntry> selectedCatalogJList;
    private final JTextField tfCatalogSearch;
    private final JTextArea taCatalogImport;


    // giftcode quick creator controls
    private final JTextField tfGiftCodeCode;
    private final JTextField tfGiftCodeCountLeft;
    private final JTextField tfGiftCodeExpired;
    private final JComboBox<String> cbGiftCodeItemType;
    private final JTextField tfGiftCodeItemSearch;
    private final JComboBox<ItemEntry> cbGiftCodeItem;
    private ItemEntry lastSelectedGiftCodeItem;
    private final JTextField tfGiftCodeItemQty;
    private final JLabel lblGiftCodeItemIcon;
    private final JLabel lblGiftCodeItemPreview;
    private final JComboBox<OptionEntry> cbGiftCodeOption;
    private final JTextField tfGiftCodeOptionId;
    private final JTextField tfGiftCodeOptionParam;
    private final DefaultTableModel giftCodeOptionTableModel;
    private final JTable giftCodeOptionTable;
    private final DefaultTableModel giftCodeItemTableModel;
    private final JTable giftCodeItemTable;
    private final JLabel lblGiftCodeStatus;
    private final JTextField tfGiftCodeManageSearch;
    private final DefaultTableModel giftCodeManageTableModel;
    private final JTable giftCodeManageTable;
    private final JLabel lblGiftCodeEditing;
    private final List<ItemEntry> giftCodeItemEntriesAll;
    private volatile boolean giftCodeManageTableUpdating = false;
    private int editingGiftCodeId = -1;

    // broadcast
    private final JTextArea taBroadcast;

    // event manager controls
    private final JComboBox<EventManager.EventOption> cbEventSelection;
    private final JLabel lblEventCurrent;

    // shop manager controls
    private final JComboBox<ShopManagerDAO.ShopInfo> cbShopManagerShop;
    private final JComboBox<ShopManagerDAO.TabInfo> cbShopManagerTab;
    private final DefaultTableModel shopItemTableModel;
    private final JTable shopItemTable;
    private final DefaultTableModel shopOptionTableModel;
    private final JTable shopOptionTable;
    private final JTextField tfShopItemSearch;
    private final JComboBox<ItemEntry> cbShopItemPicker;
    private ItemEntry lastSelectedShopItem;
    private final JTextField tfShopTempId;
    private final JTextField tfShopCost;
    private final JTextField tfShopTypeSell;
    private final JTextField tfShopIconSpec;
    private final JCheckBox cbShopIsNew;
    private final JCheckBox cbShopIsSell;
    private final JTextField tfShopOptionSearch;
    private final JComboBox<OptionEntry> cbShopOptionPicker;
    private final JTextField tfShopOptionId;
    private final JTextField tfShopOptionParam;
    private final JLabel lblShopEditor;
    private final List<ItemEntry> shopItemEntriesAll;
    private final List<OptionEntry> shopOptionEntriesAll;
    private final Map<Integer, ImageIcon> itemIconPreviewCache;
    private static final String ICON_DIR_PROPERTY = "nro.icon.dir";
    private static final String ICON_DIR_FALLBACK = "E:\\D_Clone\\may cu\\SRC JAVA NRO\\Source Teamobi NGON super 17-5\\Source Teamobi NGON super\\data\\icon\\x4";
    private volatile boolean shopItemComboUpdating = false;
    private volatile boolean shopOptionComboUpdating = false;

    private ManagerUI() {
        this.worker = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "ManagerUI-Worker");
            t.setDaemon(true);
            return t;
        });
        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "ManagerUI-Scheduler");
            t.setDaemon(true);
            return t;
        });

        this.frame = new JFrame("Dragon Super - Admin Control Panel");
        this.frame.setDefaultCloseOperation(WindowConstants.HIDE_ON_CLOSE);
        this.frame.setMinimumSize(new Dimension(980, 640));
        this.frame.setSize(new Dimension(1160, 720));
        this.frame.setLocationRelativeTo(null);

        this.playerListModel = new DefaultListModel<>();
        this.playerJList = new JList<>(playerListModel);
        this.playerJList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        this.playerJList.setCellRenderer(new PlayerCellRenderer());
        this.playerJList.setFixedCellHeight(28);

        this.logArea = new JTextArea();
        this.logArea.setEditable(false);
        this.logArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));

        this.lblServerStatus = new JLabel();
        this.lblAutoStatus = new JLabel();
        this.tfMaintSeconds = new JTextField("60", 8);
        this.tfRestartDelay = new JTextField("0", 8);

        this.tfAutoHour = new JTextField(String.valueOf(AutoMaintenance.MAINT_HOUR), 4);
        this.tfAutoMin = new JTextField(String.valueOf(AutoMaintenance.MAINT_MIN), 4);
        // "Cảnh báo trước" (phút) - dùng biến chuẩn trong AutoMaintenance
        this.tfAutoAnnounceMinutes = new JTextField(String.valueOf(AutoMaintenance.ANNOUNCE_BEFORE_MINUTES), 4);
        this.tfAutoAnnounceInterval = new JTextField(String.valueOf(AutoMaintenance.ANNOUNCE_INTERVAL_SECONDS), 4);
        this.tfAutoCountdownSeconds = new JTextField(String.valueOf(AutoMaintenance.COUNTDOWN_SECONDS), 6);
        this.lblReloadSummary = new JLabel("Chưa tải lại dữ liệu SQL runtime");
        this.cbReloadSyncOnlinePlayers = new JCheckBox("Đồng bộ item mới cho người đang online", true);
        this.lblOnlineCount = new JLabel("0");
        this.lblThreadCount = new JLabel("0");
        this.lblCpuUsage = new JLabel("0%");
        this.lblRamUsage = new JLabel("0 MB");
        this.lblWatchAlert = new JLabel("Chưa có cảnh báo 457");

        ConnectionGuardService.GuardConfigSnapshot shieldCfg = ConnectionGuardService.gI().getConfigSnapshot();
        this.lblShieldSummary = new JLabel("Shield chưa tải");
        this.lblShieldBlocked = new JLabel("0");
        this.lblShieldRejected = new JLabel("0");
        this.lblShieldAutoBlocked = new JLabel("0");
        this.lblShieldFirewall = new JLabel("0");
        this.lblShieldLastAction = new JLabel("Chưa có hoạt động");
        this.cbShieldEnabled = new JCheckBox("Bật bảo vệ", shieldCfg.enabled);
        this.cbShieldAutoBlock = new JCheckBox("Auto block", shieldCfg.autoBlock);
        this.cbShieldPacketGuard = new JCheckBox("Packet guard", shieldCfg.packetGuard);
        this.cbShieldFirewall = new JCheckBox("Windows Firewall", shieldCfg.firewallEnabled);
        this.cbShieldProtectLocal = new JCheckBox("Bảo vệ cả localhost", shieldCfg.protectLocalhost);
        this.tfShieldBurstWindow = new JTextField(String.valueOf(shieldCfg.burstWindowMs), 6);
        this.tfShieldBurstLimit = new JTextField(String.valueOf(shieldCfg.burstConnectLimit), 4);
        this.tfShieldPacketWindow = new JTextField(String.valueOf(shieldCfg.packetWindowMs), 6);
        this.tfShieldPreAuthPackets = new JTextField(String.valueOf(shieldCfg.maxPreAuthPacketsPerWindow), 4);
        this.tfShieldAuthedPackets = new JTextField(String.valueOf(shieldCfg.maxAuthedPacketsPerWindow), 4);
        this.tfShieldWrongLoginLimit = new JTextField(String.valueOf(shieldCfg.maxWrongLoginBeforeBlock), 4);
        this.tfShieldBlockSeconds = new JTextField(String.valueOf(shieldCfg.tempBlockSeconds), 5);
        this.tfShieldManualIp = new JTextField("", 14);
        this.tfShieldManualReason = new JTextField("Manual block", 18);
        this.tfShieldManualSeconds = new JTextField(String.valueOf(shieldCfg.tempBlockSeconds), 5);
        this.shieldIpTableModel = new DefaultTableModel(new Object[]{"IP", "Conn", "Burst", "Pkt", "Wrong", "P-Vi", "C-Vi", "User", "Cmd"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
        this.shieldIpTable = new JTable(shieldIpTableModel);
        this.shieldBlockedTableModel = new DefaultTableModel(new Object[]{"IP", "Lý do", "Còn(s)", "FW", "Vĩnh viễn"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
        this.shieldBlockedTable = new JTable(shieldBlockedTableModel);

        this.tfSearchPlayer = new JTextField("", 16);
        this.lblSelected = new JLabel("Chưa chọn người chơi");
        this.tfAddGold = new JTextField("0", 8);
        this.tfAddGem = new JTextField("0", 8);
        this.tfAddRuby = new JTextField("0", 8);
        this.tfAddVnd = new JTextField("0", 8);
        this.tfTaskMainId = new JTextField("0", 5);
        this.tfTaskSubIndex = new JTextField("0", 5);
        this.cbAccountActive = new JCheckBox("Active", true);
        this.cbAccountBanned = new JCheckBox("Ban", false);
        this.lblAccountFlags = new JLabel("SQL active=? | ban=?");

        this.tfAdminGiveItemSearch = new JTextField("", 16);
        this.cbAdminGiveItemPicker = new JComboBox<>();
        this.cbAdminGiveItemPicker.setEditable(true);
        this.cbAdminGiveItemPicker.setMaximumRowCount(14);
        this.tfGiveItemId = new JTextField("0", 8);
        this.tfGiveItemQty = new JTextField("1", 6);
        this.cbInitItemBaseStats = new JCheckBox("Init chỉ số gốc (tự add option mặc định)", true);
        this.cbOverwriteOptionParam = new JCheckBox("✅ Ghi đè param option cũ (khuyên dùng)", true);
        this.adminGiveItemTableModel = new DefaultTableModel(new Object[]{"Item ID", "Tên vật phẩm", "Số lượng", "Options JSON"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return column == 2; }
            @Override public Class<?> getColumnClass(int columnIndex) {
                return (columnIndex == 0 || columnIndex == 2) ? Integer.class : String.class;
            }
        };
        this.adminGiveItemTable = new JTable(adminGiveItemTableModel);
        this.adminGiveItemTable.setRowHeight(22);
        this.adminGiveItemTable.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        this.lblAdminGiveItemIcon = new JLabel("Icon", SwingConstants.CENTER);
        this.lblAdminGiveItemPreview = new JLabel("Chưa chọn item");

        this.tfOptionId = new JTextField("0", 6);
        this.tfOptionParam = new JTextField("0", 6);
        this.cbOption = new JComboBox<>();
        this.cbOption.setEditable(true);
        this.cbOption.setMaximumRowCount(14);

        this.optionEntriesAll = loadOptionEntriesAll();

        // Option catalog (optionCatalog.txt): dùng để chọn nhanh nhiều option theo format "id<TAB>tên"
        this.optionCatalog = new LinkedHashMap<>();
        this.catalogListModel = new DefaultListModel<>();
        this.catalogJList = new JList<>(catalogListModel);
        this.catalogJList.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);

        this.selectedCatalogModel = new DefaultListModel<>();
        this.selectedCatalogJList = new JList<>(selectedCatalogModel);
        this.selectedCatalogJList.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);

        this.tfCatalogSearch = new JTextField("", 14);
        this.taCatalogImport = new JTextArea(10, 26);
        this.taCatalogImport.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        this.taCatalogImport.setLineWrap(true);
        this.taCatalogImport.setWrapStyleWord(true);

        loadOptionCatalogOnStartup();

        DefaultComboBoxModel<OptionEntry> optModel = new DefaultComboBoxModel<>();
        for (OptionEntry e : this.optionEntriesAll) {
            optModel.addElement(e);
        }
        this.cbOption.setModel(optModel);

        this.optionTableModel = new DefaultTableModel(new Object[]{"Option ID", "Tên option", "Param"}, 0) {
            @Override public boolean isCellEditable(int row, int column) {
                // cho sửa trực tiếp ID/param nếu muốn
                return column == 0 || column == 2;
            }
            @Override public Class<?> getColumnClass(int columnIndex) {
                return (columnIndex == 0 || columnIndex == 2) ? Integer.class : String.class;
            }
        };
        this.optionTable = new JTable(optionTableModel);
        this.optionTable.setRowHeight(22);

        this.tfGiftCodeCode = new JTextField("", 14);
        this.tfGiftCodeCountLeft = new JTextField("1000", 8);
        this.tfGiftCodeExpired = new JTextField("2030-01-01 00:00:00", 16);
        this.cbGiftCodeItemType = new JComboBox<>(new String[]{
                "Tất cả", "Áo (type 0)", "Quần (type 1)", "Găng (type 2)",
                "Giày (type 3)", "Rada/Phụ kiện (type 4)", "Cải trang/Khác mặc (type 5)"
        });
        this.tfGiftCodeItemSearch = new JTextField("", 16);
        this.cbGiftCodeItem = new JComboBox<>();
        this.cbGiftCodeItem.setEditable(true);
        this.cbGiftCodeItem.setMaximumRowCount(18);
        this.tfGiftCodeItemQty = new JTextField("1", 6);
        this.lblGiftCodeItemIcon = new JLabel("Icon", SwingConstants.CENTER);
        this.lblGiftCodeItemPreview = new JLabel("Chưa chọn item");
        this.giftCodeItemEntriesAll = new ArrayList<>();
        this.cbGiftCodeOption = new JComboBox<>();
        this.cbGiftCodeOption.setEditable(true);
        this.cbGiftCodeOption.setMaximumRowCount(14);
        this.tfGiftCodeOptionId = new JTextField("0", 6);
        this.tfGiftCodeOptionParam = new JTextField("0", 6);
        this.giftCodeOptionTableModel = new DefaultTableModel(new Object[]{"Option ID", "Tên option", "Param"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return column == 0 || column == 2; }
            @Override public Class<?> getColumnClass(int columnIndex) { return (columnIndex == 0 || columnIndex == 2) ? Integer.class : String.class; }
        };
        this.giftCodeOptionTable = new JTable(giftCodeOptionTableModel);
        this.giftCodeOptionTable.setRowHeight(22);
        this.giftCodeItemTableModel = new DefaultTableModel(new Object[]{"Item ID", "Tên vật phẩm", "Số lượng", "Options JSON"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return column == 2; }
            @Override public Class<?> getColumnClass(int columnIndex) { return (columnIndex == 0 || columnIndex == 2) ? Integer.class : String.class; }
        };
        this.giftCodeItemTable = new JTable(giftCodeItemTableModel);
        this.giftCodeItemTable.setRowHeight(22);
        this.giftCodeItemTable.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        this.lblGiftCodeStatus = new JLabel("Chưa tạo giftcode");
        this.tfGiftCodeManageSearch = new JTextField("", 18);
        this.giftCodeManageTableModel = new DefaultTableModel(new Object[]{"ID", "Code", "Lượt còn", "Ngày tạo", "Hạn", "Số item", "Tóm tắt"}, 0) {
            @Override public boolean isCellEditable(int row, int column) {
                // Cho sửa nhanh lượt còn, hạn và cột tóm tắt ngay trên bảng quản lý.
                // Cột Tóm tắt dùng cú pháp: itemId xSốLượng Tên [optionId:param,optionId:param]; ...
                return column == 2 || column == 4 || column == 6;
            }
            @Override public Class<?> getColumnClass(int columnIndex) {
                return (columnIndex == 0 || columnIndex == 2 || columnIndex == 5) ? Integer.class : String.class;
            }
        };
        this.giftCodeManageTable = new JTable(giftCodeManageTableModel);
        this.giftCodeManageTable.setRowHeight(22);
        this.giftCodeManageTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        this.giftCodeManageTable.setToolTipText("Có thể sửa Lượt còn, Hạn hoặc Tóm tắt. Tóm tắt: 659 x1 Tên [47:10,6:100]; 457 x100");
        this.giftCodeManageTableModel.addTableModelListener(e -> handleGiftCodeManageTableEdited(e));
        this.lblGiftCodeEditing = new JLabel("Đang tạo giftcode mới");
        refreshGiftCodeCombos();

        this.taBroadcast = new JTextArea(4, 40);

        this.cbEventSelection = new JComboBox<>();
        this.lblEventCurrent = new JLabel("Không có sự kiện");

        this.cbShopManagerShop = new JComboBox<>();
        this.cbShopManagerTab = new JComboBox<>();
        this.shopItemTableModel = new DefaultTableModel(new Object[]{"item_shop_id", "temp_id", "Tên vật phẩm", "icon", "Giá", "Loại bán", "Icon bán", "New", "Sell", "Số opt"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
        this.shopItemTable = new JTable(shopItemTableModel);
        this.shopOptionTableModel = new DefaultTableModel(new Object[]{"Option ID", "Tên option", "Param"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return column == 0 || column == 2; }
            @Override public Class<?> getColumnClass(int columnIndex) { return (columnIndex == 0 || columnIndex == 2) ? Integer.class : String.class; }
        };
        this.shopOptionTable = new JTable(shopOptionTableModel);
        this.shopOptionTable.setRowHeight(22);
        this.tfShopItemSearch = new JTextField("", 16);
        this.cbShopItemPicker = new JComboBox<>();
        this.cbShopItemPicker.setEditable(true);
        this.tfShopTempId = new JTextField("0", 8);
        this.tfShopCost = new JTextField("0", 10);
        this.tfShopTypeSell = new JTextField("0", 6);
        this.tfShopIconSpec = new JTextField("0", 6);
        this.cbShopIsNew = new JCheckBox("Đánh dấu NEW", false);
        this.cbShopIsSell = new JCheckBox("Được bán", true);
        this.tfShopOptionSearch = new JTextField("", 16);
        this.cbShopOptionPicker = new JComboBox<>();
        this.cbShopOptionPicker.setEditable(true);
        this.tfShopOptionId = new JTextField("0", 6);
        this.tfShopOptionParam = new JTextField("0", 6);
        this.lblShopEditor = new JLabel("Đang tạo vật phẩm shop mới");
        this.shopItemEntriesAll = new ArrayList<>();
        this.shopOptionEntriesAll = new ArrayList<>();
        this.itemIconPreviewCache = new LinkedHashMap<>();

        buildUI();
        applyGlobalStyling();
        hookEvents();
        hookConsoleToLog();
        scheduleRefresh();

        refreshStatusLabels();
        refreshPlayers();
        refreshRealtimeMonitor();
        refreshShieldPanel();
        refreshEventPanel();
        loadShopManagerData();
        this.frame.setLocationRelativeTo(null);
    }

    /**
     * Launch UI (chạy chung JVM). Gọi từ ServerManager.main.
     */
    public static void launch() {
        if (launched) return;
        launched = true;
        if (GraphicsEnvironment.isHeadless()) {
            System.out.println("[ManagerUI] Headless environment detected - UI will not be shown.");
            return;
        }

        SwingUtilities.invokeLater(() -> {
            try {
                // Best-effort system look&feel
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
            }
            new ManagerUI().frame.setVisible(true);
        });
    }

    // ------------------------- UI building -------------------------

    private void buildUI() {
        JTabbedPane tabs = new JTabbedPane(JTabbedPane.TOP, JTabbedPane.SCROLL_TAB_LAYOUT);
        tabs.addTab("Tổng quan", buildServerTab());
        tabs.addTab("Người chơi", buildAdminTab());
        tabs.addTab("Shop", buildShopManagerTab());
        tabs.addTab("GiftCode", buildGiftCodeTab());
        tabs.addTab("Sự kiện", buildEventTab());
        tabs.addTab("Shield", buildShieldTab());
        tabs.addTab("Logs", buildLogTab());
        styleSideTabs(tabs);

        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.setBorder(new EmptyBorder(8, 8, 8, 8));
        content.add(buildPanelHeader(), BorderLayout.NORTH);
        content.add(tabs, BorderLayout.CENTER);
        this.frame.setContentPane(content);
    }

    private JPanel buildPanelHeader() {
        JPanel header = new JPanel(new BorderLayout(8, 4));
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(210, 216, 225)),
                new EmptyBorder(0, 2, 6, 2)));

        JLabel title = new JLabel("Dragon Super - Admin Control Panel");
        title.setFont(new Font("Segoe UI", Font.BOLD, 17));
        title.setForeground(new Color(35, 55, 85));
        header.add(title, BorderLayout.WEST);

        JLabel hint = new JLabel("Các chức năng nặng đã được gom theo nhóm/tab để dùng được ở cửa sổ nhỏ.");
        hint.setForeground(new Color(90, 96, 105));
        header.add(hint, BorderLayout.EAST);
        return header;
    }

    private void styleSideTabs(JTabbedPane tabs) {
        if (tabs == null) {
            return;
        }
        tabs.setTabPlacement(JTabbedPane.TOP);
        tabs.setFocusable(false);
        tabs.setFont(new Font("Segoe UI", Font.BOLD, 13));
        tabs.setBorder(new EmptyBorder(0, 0, 0, 0));
        for (int i = 0; i < tabs.getTabCount(); i++) {
            JLabel label = new JLabel(tabs.getTitleAt(i));
            label.setHorizontalAlignment(SwingConstants.CENTER);
            label.setFont(new Font("Segoe UI", Font.BOLD, 13));
            label.setBorder(new EmptyBorder(0, 10, 0, 10));
            label.setPreferredSize(new Dimension(96, 30));
            tabs.setTabComponentAt(i, label);
        }
    }

    private JPanel buildServerTab() {
        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBorder(new EmptyBorder(12, 12, 12, 12));

        JPanel top = new JPanel(new GridLayout(2, 2, 12, 12));
        top.add(buildServerControlCard());
        top.add(buildAutoMaintenanceCard());
        top.add(buildRuntimeReloadCard());
        top.add(buildRealtimeMonitorCard());
        root.add(top, BorderLayout.CENTER);

        return root;
    }

    private JPanel buildServerControlCard() {
        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createTitledBorder("Điều khiển server"));

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        row1.add(new JLabel("Trạng thái:"));
        row1.add(lblServerStatus);
        row1.add(Box.createHorizontalStrut(10));
        row1.add(new JLabel("Auto:"));
        row1.add(lblAutoStatus);
        card.add(row1);

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton btnMaintNow = new JButton("Bảo trì ngay");
        JButton btnMaintAfter = new JButton("Bảo trì sau (giây)");
        row2.add(btnMaintNow);
        row2.add(btnMaintAfter);
        row2.add(tfMaintSeconds);
        card.add(row2);

        JPanel row3 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton btnRestartNow = new JButton("Restart ngay");
        JButton btnRestartDelay = new JButton("Restart + Delay relaunch (giây)");
        row3.add(btnRestartNow);
        row3.add(btnRestartDelay);
        row3.add(tfRestartDelay);
        card.add(row3);

        JPanel row4 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton btnRefresh = new JButton("Refresh status");
        row4.add(btnRefresh);
        card.add(row4);

        // actions
        btnMaintNow.addActionListener(e -> doMaintenanceNow());
        btnMaintAfter.addActionListener(e -> doMaintenanceAfter());
        btnRestartNow.addActionListener(e -> doRestartWithDelay(0));
        btnRestartDelay.addActionListener(e -> doRestartWithDelay(parseInt(tfRestartDelay.getText(), 0)));
        btnRefresh.addActionListener(e -> refreshStatusLabels());

        return card;
    }

    private JPanel buildAutoMaintenanceCard() {
        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createTitledBorder("Auto bảo trì hằng ngày"));

        JPanel r1 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton btnAutoOn = new JButton("Bật auto");
        JButton btnAutoOff = new JButton("Tắt auto");
        r1.add(btnAutoOn);
        r1.add(btnAutoOff);
        card.add(r1);

        JPanel r2 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        r2.add(new JLabel("Giờ:"));
        r2.add(tfAutoHour);
        r2.add(new JLabel("Phút:"));
        r2.add(tfAutoMin);
        card.add(r2);

        JPanel r3 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        r3.add(new JLabel("Cảnh báo trước (phút):"));
        r3.add(tfAutoAnnounceMinutes);
        r3.add(new JLabel("Tần suất TB (giây):"));
        r3.add(tfAutoAnnounceInterval);
        card.add(r3);

        JPanel r4 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        r4.add(new JLabel("Countdown bảo trì (giây):"));
        r4.add(tfAutoCountdownSeconds);
        JButton btnApply = new JButton("Áp dụng cấu hình");
        r4.add(btnApply);
        card.add(r4);

        btnAutoOn.addActionListener(e -> {
            AutoMaintenance.AutoMaintenance = true;
            AutoMaintenance.INTERVAL_MINUTES = 0;
            AutoMaintenance.rescheduleNow();
            AutoMaintenance.saveConfig();
            refreshStatusLabels();
            log("[AutoMaintenance] Enabled and config saved");
        });
        btnAutoOff.addActionListener(e -> {
            AutoMaintenance.AutoMaintenance = false;
            AutoMaintenance.rescheduleNow();
            AutoMaintenance.saveConfig();
            refreshStatusLabels();
            log("[AutoMaintenance] Disabled and config saved");
        });
        btnApply.addActionListener(e -> applyAutoConfig());

        return card;
    }

    private JPanel buildRuntimeReloadCard() {
        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createTitledBorder("Tải lại SQL runtime"));

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        row1.add(new JLabel("Lần gần nhất:"));
        row1.add(lblReloadSummary);
        card.add(row1);

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        row2.add(cbReloadSyncOnlinePlayers);
        card.add(row2);

        JPanel row3 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton btnReloadRuntime = new JButton("Tải lại SQL runtime");
        JButton btnRefreshPanel = new JButton("Làm mới panel");
        row3.add(btnReloadRuntime);
        row3.add(btnRefreshPanel);
        card.add(row3);


        btnReloadRuntime.addActionListener(e -> doReloadRuntimeDatabase());
        btnRefreshPanel.addActionListener(e -> {
            refreshStatusLabels();
            refreshPlayers();
            refreshOptionEntriesFromManager();
            log("[ManagerUI] Panel refreshed");
        });
        return card;
    }

    private JPanel buildRealtimeMonitorCard() {
        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createTitledBorder("Realtime server"));

        card.add(infoRow("Online:", lblOnlineCount));
        card.add(infoRow("Threads:", lblThreadCount));
        card.add(infoRow("CPU JVM/System:", lblCpuUsage));
        card.add(infoRow("RAM JVM:", lblRamUsage));
        card.add(infoRow("Cảnh báo 457:", lblWatchAlert));

        return card;
    }

    private JPanel infoRow(String label, JLabel value) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        JLabel key = new JLabel(label);
        key.setPreferredSize(new Dimension(110, 24));
        value.setForeground(new Color(34, 90, 170));
        row.add(key);
        row.add(value);
        return row;
    }

    private JPanel buildShieldTab() {
        JPanel root = new JPanel(new BorderLayout(6, 6));
        root.setBorder(new EmptyBorder(8, 8, 8, 8));

        JPanel top = new JPanel(new GridBagLayout());
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(2, 2, 2, 2);
        gc.gridx = 0;
        gc.gridy = 0;
        gc.weightx = 1;
        gc.fill = GridBagConstraints.HORIZONTAL;
        top.add(buildShieldStatusCard(), gc);

        gc.gridy++;
        top.add(buildShieldConfigCard(), gc);

        gc.gridy++;
        top.add(buildShieldManualCard(), gc);

        root.add(top, BorderLayout.NORTH);

        JScrollPane spLive = new JScrollPane(shieldIpTable);
        spLive.setBorder(BorderFactory.createTitledBorder("IP đang hoạt động / nghi vấn"));
        JScrollPane spBlocked = new JScrollPane(shieldBlockedTable);
        spBlocked.setBorder(BorderFactory.createTitledBorder("IP đang bị chặn"));

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, spLive, spBlocked);
        split.setResizeWeight(0.56);
        split.setDividerLocation(220);
        root.add(split, BorderLayout.CENTER);


        shieldIpTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int row = shieldIpTable.getSelectedRow();
                if (row >= 0) {
                    Object ip = shieldIpTableModel.getValueAt(row, 0);
                    if (ip != null) {
                        tfShieldManualIp.setText(String.valueOf(ip));
                    }
                }
            }
        });
        shieldBlockedTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int row = shieldBlockedTable.getSelectedRow();
                if (row >= 0) {
                    Object ip = shieldBlockedTableModel.getValueAt(row, 0);
                    if (ip != null) {
                        tfShieldManualIp.setText(String.valueOf(ip));
                    }
                }
            }
        });

        return root;
    }

    private JPanel buildShieldStatusCard() {
        JPanel card = new JPanel(new GridLayout(3, 2, 6, 2));
        card.setBorder(BorderFactory.createTitledBorder("Shield realtime"));
        card.add(infoRow("Tóm tắt:", lblShieldSummary));
        card.add(infoRow("Blocked:", lblShieldBlocked));
        card.add(infoRow("Rejected:", lblShieldRejected));
        card.add(infoRow("Auto block:", lblShieldAutoBlocked));
        card.add(infoRow("Firewall OK:", lblShieldFirewall));
        card.add(infoRow("Hành động cuối:", lblShieldLastAction));
        return card;
    }

    private JPanel buildShieldConfigCard() {
        JPanel card = new JPanel(new BorderLayout(6, 6));
        card.setBorder(BorderFactory.createTitledBorder("Cấu hình chống flood / ddos"));

        JPanel toggles = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        toggles.add(cbShieldEnabled);
        toggles.add(cbShieldAutoBlock);
        toggles.add(cbShieldPacketGuard);
        toggles.add(cbShieldFirewall);
        toggles.add(cbShieldProtectLocal);
        card.add(toggles, BorderLayout.CENTER);

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        JButton btnApply = new JButton("Áp dụng shield");
        JButton btnAdvanced = new JButton("Cấu hình nâng cao...");
        JButton btnReload = new JButton("Nạp file");
        JButton btnRefresh = new JButton("Refresh");
        btnRow.add(btnApply);
        btnRow.add(btnAdvanced);
        btnRow.add(btnReload);
        btnRow.add(btnRefresh);
        card.add(btnRow, BorderLayout.SOUTH);

        btnApply.addActionListener(e -> doApplyShieldConfig());
        btnAdvanced.addActionListener(e -> showShieldAdvancedDialog());
        btnReload.addActionListener(e -> {
            ConnectionGuardService.gI().reloadFiles();
            refreshShieldPanel();
            log("[Shield] Reloaded file config");
        });
        btnRefresh.addActionListener(e -> refreshShieldPanel());
        return card;
    }

    private void showShieldAdvancedDialog() {
        JDialog dialog = new JDialog(frame, "Cấu hình Shield nâng cao", true);
        JPanel root = new JPanel(new BorderLayout(8, 8));
        root.setBorder(new EmptyBorder(10, 10, 10, 10));

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createTitledBorder("Giới hạn kết nối / packet"));
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(3, 4, 3, 4);
        gc.anchor = GridBagConstraints.WEST;
        gc.fill = GridBagConstraints.HORIZONTAL;

        int row = 0;
        addAdvancedField(form, gc, row++, "Burst window ms", tfShieldBurstWindow,
                "Khoảng thời gian kiểm tra burst connect.");
        addAdvancedField(form, gc, row++, "Burst limit", tfShieldBurstLimit,
                "Số connect tối đa trong burst window.");
        addAdvancedField(form, gc, row++, "Packet window ms", tfShieldPacketWindow,
                "Khoảng thời gian kiểm tra packet flood.");
        addAdvancedField(form, gc, row++, "PreAuth packets", tfShieldPreAuthPackets,
                "Giới hạn packet khi chưa đăng nhập.");
        addAdvancedField(form, gc, row++, "Authed packets", tfShieldAuthedPackets,
                "Giới hạn packet khi đã đăng nhập.");
        addAdvancedField(form, gc, row++, "Wrong login / 60s", tfShieldWrongLoginLimit,
                "Số lần sai đăng nhập trước khi block.");
        addAdvancedField(form, gc, row++, "Block seconds", tfShieldBlockSeconds,
                "Thời gian block tạm thời.");

        root.add(form, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 2));
        JButton btnApply = new JButton("Áp dụng");
        JButton btnClose = new JButton("Đóng");
        actions.add(btnApply);
        actions.add(btnClose);
        root.add(actions, BorderLayout.SOUTH);

        btnApply.addActionListener(e -> {
            doApplyShieldConfig();
            dialog.dispose();
        });
        btnClose.addActionListener(e -> dialog.dispose());

        dialog.setContentPane(root);
        dialog.pack();
        dialog.setMinimumSize(new Dimension(520, 360));
        dialog.setLocationRelativeTo(frame);
        dialog.setVisible(true);
    }

    private void addAdvancedField(JPanel panel, GridBagConstraints gc, int row, String label, JTextField field, String note) {
        gc.gridy = row;
        gc.gridx = 0;
        gc.weightx = 0;
        panel.add(new JLabel(label), gc);
        gc.gridx = 1;
        gc.weightx = 1;
        panel.add(field, gc);
        gc.gridx = 2;
        gc.weightx = 1;
        JLabel hint = new JLabel(note);
        hint.setForeground(new Color(90, 96, 105));
        panel.add(hint, gc);
    }

    private JPanel buildShieldManualCard() {
        JPanel card = new JPanel(new GridBagLayout());
        card.setBorder(BorderFactory.createTitledBorder("Thủ công"));
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(2, 2, 2, 2);
        gc.anchor = GridBagConstraints.WEST;
        gc.fill = GridBagConstraints.HORIZONTAL;

        gc.gridx = 0; gc.gridy = 0; card.add(new JLabel("IP"), gc);
        gc.gridx = 1; gc.weightx = 1; card.add(tfShieldManualIp, gc);
        gc.gridx = 2; gc.weightx = 0; card.add(new JLabel("Lý do"), gc);
        gc.gridx = 3; gc.weightx = 1; card.add(tfShieldManualReason, gc);
        gc.gridx = 4; gc.weightx = 0; card.add(new JLabel("Block(s)"), gc);
        gc.gridx = 5; card.add(tfShieldManualSeconds, gc);

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        JButton btnBlock = new JButton("Block IP");
        JButton btnUnblock = new JButton("Unblock IP");
        JButton btnWhitelist = new JButton("Mở allow_ips.txt");
        btnRow.add(btnBlock);
        btnRow.add(btnUnblock);
        btnRow.add(btnWhitelist);
        gc.gridx = 0; gc.gridy = 1; gc.gridwidth = 6; card.add(btnRow, gc);

        btnBlock.addActionListener(e -> doShieldBlockManual());
        btnUnblock.addActionListener(e -> doShieldUnblockSelected());
        btnWhitelist.addActionListener(e -> openTextFile(Paths.get("chongddos", "allow_ips.txt")));
        return card;
    }

    private JPanel buildEventTab() {
        JPanel root = new JPanel(new BorderLayout(8, 8));
        root.setBorder(new EmptyBorder(10, 10, 10, 10));

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        cbEventSelection.setPreferredSize(new Dimension(240, 30));
        JButton btnApply = new JButton("Áp dụng sự kiện");
        JButton btnRefresh = new JButton("Làm mới");
        top.add(new JLabel("Sự kiện:"));
        top.add(cbEventSelection);
        top.add(btnApply);
        top.add(btnRefresh);
        root.add(top, BorderLayout.NORTH);

        JPanel center = new JPanel();
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));
        center.setBorder(BorderFactory.createTitledBorder("Trạng thái sự kiện"));
        center.add(infoRow("Đang bật:", lblEventCurrent));

        root.add(center, BorderLayout.CENTER);

        btnApply.addActionListener(e -> doApplyEventSelection());
        btnRefresh.addActionListener(e -> refreshEventPanel());
        return root;
    }

    private void refreshEventPanel() {
        DefaultComboBoxModel<EventManager.EventOption> model = new DefaultComboBoxModel<>();
        String currentKey = EventManager.gI().getCurrentSingleEventKey();
        int selectedIndex = 0;
        int i = 0;
        for (EventManager.EventOption option : EventManager.gI().getAdminEventOptions()) {
            model.addElement(option);
            if (option.key.equals(currentKey)) {
                selectedIndex = i;
            }
            i++;
        }
        cbEventSelection.setModel(model);
        if (model.getSize() > 0) {
            cbEventSelection.setSelectedIndex(selectedIndex);
        }
        lblEventCurrent.setText(EventManager.gI().getCurrentSingleEventLabel());
    }

    private void doApplyEventSelection() {
        EventManager.EventOption selected = (EventManager.EventOption) cbEventSelection.getSelectedItem();
        if (selected == null) {
            JOptionPane.showMessageDialog(frame, "Chưa chọn sự kiện.");
            return;
        }
        int choice = JOptionPane.showConfirmDialog(frame,
                "Áp dụng: " + selected.label + " ?\nNgười chơi online sẽ được refresh map ngay lập tức.",
                "Xác nhận áp dụng sự kiện", JOptionPane.YES_NO_OPTION);
        if (choice != JOptionPane.YES_OPTION) {
            return;
        }
        worker.submit(() -> {
            try {
                String applied = EventManager.gI().applySingleEventRuntime(selected.key);
                log("[Event] Applied: " + applied);
                SwingUtilities.invokeLater(() -> {
                    refreshEventPanel();
                    JOptionPane.showMessageDialog(frame, "Đã áp dụng: " + applied);
                });
            } catch (Exception ex) {
                log("[ERROR] Apply event: " + ex.getMessage());
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(frame,
                        "Lỗi áp dụng sự kiện: " + ex.getMessage()));
            }
        });
    }

    private JPanel buildShopManagerTab() {
        JPanel root = new JPanel(new BorderLayout(8, 8));
        root.setBorder(new EmptyBorder(10, 10, 10, 10));

        JPanel top = new JPanel(new BorderLayout(6, 4));
        top.setBorder(BorderFactory.createTitledBorder("Chọn shop / thao tác nhanh"));
        JButton btnReloadShops = new JButton("Tải shop");
        JButton btnReloadSql = new JButton("Reload SQL");
        JButton btnNewItem = new JButton("Item mới");
        JButton btnSaveItem = new JButton("Lưu item");
        JButton btnDeleteItem = new JButton("Xóa item");
        JButton btnDeleteItemReload = new JButton("Xóa + Reload SQL");

        JPanel selectRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        selectRow.add(new JLabel("Shop:"));
        cbShopManagerShop.setPreferredSize(new Dimension(220, 26));
        selectRow.add(cbShopManagerShop);
        selectRow.add(new JLabel("Tab:"));
        cbShopManagerTab.setPreferredSize(new Dimension(220, 26));
        selectRow.add(cbShopManagerTab);
        selectRow.add(btnReloadShops);
        selectRow.add(btnReloadSql);
        top.add(selectRow, BorderLayout.NORTH);

        JPanel actionRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        actionRow.add(btnNewItem);
        actionRow.add(btnSaveItem);
        actionRow.add(btnDeleteItem);
        actionRow.add(btnDeleteItemReload);
        top.add(actionRow, BorderLayout.SOUTH);
        root.add(top, BorderLayout.NORTH);

        shopItemTable.setRowHeight(24);
        shopOptionTable.setRowHeight(22);
        JScrollPane spItems = new JScrollPane(shopItemTable);
        spItems.setBorder(BorderFactory.createTitledBorder("Danh sách vật phẩm trong tab"));

        JPanel editor = new JPanel(new BorderLayout(8, 8));
        editor.setBorder(BorderFactory.createTitledBorder("Sửa / thêm vật phẩm"));
        editor.add(lblShopEditor, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(2, 2, 2, 2);
        gc.anchor = GridBagConstraints.WEST;
        gc.gridx = 0; gc.gridy = 0; gc.gridwidth = 1; form.add(new JLabel("Tìm item"), gc);
        gc.gridx = 1; gc.gridwidth = 2; gc.fill = GridBagConstraints.HORIZONTAL; form.add(tfShopItemSearch, gc);
        gc.gridx = 3; gc.gridwidth = 3; form.add(cbShopItemPicker, gc);
        gc.fill = GridBagConstraints.NONE;
        gc.gridx = 6; gc.gridwidth = 1; form.add(new JLabel("Temp ID"), gc);
        gc.gridx = 7; form.add(tfShopTempId, gc);

        gc.gridx = 0; gc.gridy = 1; gc.gridwidth = 1; form.add(new JLabel("Giá bán"), gc);
        gc.gridx = 1; form.add(tfShopCost, gc);
        gc.gridx = 2; form.add(new JLabel("type_sell"), gc);
        gc.gridx = 3; form.add(tfShopTypeSell, gc);
        gc.gridx = 4; form.add(new JLabel("icon_spec"), gc);
        gc.gridx = 5; form.add(tfShopIconSpec, gc);
        gc.gridx = 6; gc.gridwidth = 1; form.add(cbShopIsNew, gc);
        gc.gridx = 7; form.add(cbShopIsSell, gc);

        gc.gridx = 0; gc.gridy = 2; gc.gridwidth = 1; form.add(new JLabel("Tìm option"), gc);
        gc.gridx = 1; gc.gridwidth = 2; gc.fill = GridBagConstraints.HORIZONTAL; form.add(tfShopOptionSearch, gc);
        gc.gridx = 3; gc.gridwidth = 3; form.add(cbShopOptionPicker, gc);
        gc.fill = GridBagConstraints.NONE;
        gc.gridx = 6; gc.gridwidth = 1; form.add(new JLabel("Option ID"), gc);
        gc.gridx = 7; form.add(tfShopOptionId, gc);

        gc.gridx = 0; gc.gridy = 3; gc.gridwidth = 1; form.add(new JLabel("Param"), gc);
        gc.gridx = 1; form.add(tfShopOptionParam, gc);
        JButton btnAddOption = new JButton("Thêm opt");
        JButton btnRemoveOption = new JButton("Xóa opt");
        gc.gridx = 2; form.add(btnAddOption, gc);
        gc.gridx = 3; form.add(btnRemoveOption, gc);

        editor.add(form, BorderLayout.NORTH);
        editor.add(new JScrollPane(shopOptionTable), BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, spItems, editor);
        split.setResizeWeight(0.60);
        split.setDividerLocation(290);
        root.add(split, BorderLayout.CENTER);


        btnReloadShops.addActionListener(e -> loadShopManagerData());
        btnReloadSql.addActionListener(e -> doReloadRuntimeDatabase());
        btnNewItem.addActionListener(e -> resetShopEditor());
        btnSaveItem.addActionListener(e -> doSaveShopItem());
        btnDeleteItem.addActionListener(e -> doDeleteSelectedShopItem(false));
        btnDeleteItemReload.addActionListener(e -> doDeleteSelectedShopItem(true));
        btnAddOption.addActionListener(e -> addOrUpdateShopOption());
        btnRemoveOption.addActionListener(e -> removeSelectedShopOption());
        cbShopManagerShop.addActionListener(e -> loadShopManagerTabs());
        cbShopManagerTab.addActionListener(e -> loadShopManagerItems());
        shopItemTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                fillShopEditorFromSelection();
            }
        });

        return root;
    }

    private JPanel buildAdminTab() {
        JPanel root = new JPanel(new BorderLayout(8, 8));
        root.setBorder(new EmptyBorder(8, 8, 8, 8));

        JPanel left = new JPanel(new BorderLayout(6, 6));
        left.setBorder(BorderFactory.createTitledBorder("Người chơi online"));

        JPanel searchRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        searchRow.add(new JLabel("Tìm:"));
        searchRow.add(tfSearchPlayer);
        JButton btnRefresh = new JButton("Refresh");
        searchRow.add(btnRefresh);
        left.add(searchRow, BorderLayout.NORTH);

        JScrollPane spPlayers = new JScrollPane(playerJList);
        spPlayers.setPreferredSize(new Dimension(210, 360));
        left.add(spPlayers, BorderLayout.CENTER);

        JPanel right = new JPanel(new BorderLayout(8, 8));
        right.add(buildSelectedPlayerPanel(), BorderLayout.NORTH);

        JTabbedPane adminTools = new JTabbedPane(JTabbedPane.TOP, JTabbedPane.SCROLL_TAB_LAYOUT);
        adminTools.addTab("Tài khoản", buildAdminQuickActionsPanel());
        adminTools.addTab("Tặng item", buildItemPanel());
        adminTools.addTab("Tin nhắn", buildAdminMessagePanel());
        adminTools.setFocusable(false);
        right.add(adminTools, BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
        split.setResizeWeight(0.20);
        split.setDividerLocation(220);
        root.add(split, BorderLayout.CENTER);

        btnRefresh.addActionListener(e -> refreshPlayers());
        return root;
    }

    private JPanel buildAdminQuickActionsPanel() {
        JPanel root = new JPanel(new BorderLayout(8, 8));
        root.setBorder(new EmptyBorder(8, 8, 8, 8));

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, buildMoneyPanel(), buildTaskAccountPanel());
        split.setResizeWeight(0.52);
        split.setDividerLocation(360);
        split.setBorder(null);
        root.add(split, BorderLayout.NORTH);

        JTextArea note = new JTextArea(
                "Khu vực thao tác nhanh cho người chơi đang chọn.\n"
                + "Các chức năng nặng như tặng item/option đã chuyển sang tab riêng để panel gọn hơn.");
        note.setEditable(false);
        note.setOpaque(false);
        note.setLineWrap(true);
        note.setWrapStyleWord(true);
        root.add(note, BorderLayout.CENTER);
        return root;
    }

    private JPanel buildAdminMessagePanel() {
        JPanel root = new JPanel(new BorderLayout(8, 8));
        root.setBorder(new EmptyBorder(8, 8, 8, 8));
        root.add(buildBroadcastPanel(), BorderLayout.CENTER);
        root.add(buildKickPanel(), BorderLayout.SOUTH);
        return root;
    }

    private JPanel buildSelectedPlayerPanel() {
        JPanel panel = new JPanel(new BorderLayout(4, 4));
        panel.setBorder(BorderFactory.createTitledBorder("Thông tin chọn"));
        lblSelected.setVerticalAlignment(SwingConstants.TOP);
        panel.add(lblSelected, BorderLayout.CENTER);
        panel.add(lblAccountFlags, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildMoneyPanel() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBorder(BorderFactory.createTitledBorder("Buff tiền"));
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(2, 3, 2, 3);
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.weightx = 1;
        addMoneyRow(p, gc, 0, "Gold (+/-)", tfAddGold, this::doAddGold);
        addMoneyRow(p, gc, 1, "Gem (+/-)", tfAddGem, this::doAddGem);
        addMoneyRow(p, gc, 2, "Ruby (+/-)", tfAddRuby, this::doAddRuby);
        addMoneyRow(p, gc, 3, "VND (+/-)", tfAddVnd, this::doAddVnd);
        return p;
    }

    private void addMoneyRow(JPanel panel, GridBagConstraints gc, int row, String label, JTextField field, Runnable action) {
        gc.gridy = row;
        gc.gridx = 0;
        gc.weightx = 0;
        panel.add(new JLabel(label), gc);
        gc.gridx = 1;
        gc.weightx = 1;
        panel.add(field, gc);
        gc.gridx = 2;
        gc.weightx = 0;
        JButton btn = new JButton("Áp dụng");
        btn.addActionListener(e -> action.run());
        panel.add(btn, gc);
    }

    private JPanel buildTaskAccountPanel() {
        JPanel root = new JPanel(new GridBagLayout());
        root.setBorder(BorderFactory.createTitledBorder("Nhiệm vụ / tài khoản"));
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(2, 3, 2, 3);
        gc.anchor = GridBagConstraints.WEST;
        gc.fill = GridBagConstraints.HORIZONTAL;

        gc.gridx = 0; gc.gridy = 0; root.add(new JLabel("Task ID"), gc);
        gc.gridx = 1; gc.weightx = 1; root.add(tfTaskMainId, gc);
        gc.gridx = 2; gc.weightx = 0; root.add(new JLabel("Index"), gc);
        gc.gridx = 3; gc.weightx = 1; root.add(tfTaskSubIndex, gc);
        gc.gridx = 4; gc.weightx = 0;
        JButton btnApplyTask = new JButton("Next task");
        btnApplyTask.addActionListener(e -> doApplyTaskState());
        root.add(btnApplyTask, gc);

        gc.gridx = 0; gc.gridy = 1; gc.gridwidth = 2; gc.weightx = 0; root.add(cbAccountActive, gc);
        gc.gridx = 2; gc.gridwidth = 1; root.add(cbAccountBanned, gc);
        gc.gridx = 3; gc.gridwidth = 2;
        JButton btnApplyFlags = new JButton("Áp dụng SQL");
        btnApplyFlags.addActionListener(e -> doApplyAccountFlags());
        root.add(btnApplyFlags, gc);

        return root;
    }

    private JPanel buildItemPanel() {
        JPanel root = new JPanel(new BorderLayout(8, 8));
        root.setBorder(BorderFactory.createTitledBorder("Tặng vật phẩm"));

        // --- hàng nhập item ---
        JPanel top = new JPanel(new GridBagLayout());
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(2, 2, 2, 2);
        gc.anchor = GridBagConstraints.WEST;

        gc.gridx = 0; gc.gridy = 0; gc.gridwidth = 1;
        top.add(new JLabel("Tìm item"), gc);
        gc.gridx = 1; gc.gridwidth = 2; gc.weightx = 1; gc.fill = GridBagConstraints.HORIZONTAL;
        top.add(tfAdminGiveItemSearch, gc);
        gc.gridx = 3; gc.gridwidth = 3; gc.weightx = 1;
        cbAdminGiveItemPicker.setPreferredSize(new Dimension(320, 24));
        top.add(cbAdminGiveItemPicker, gc);
        gc.fill = GridBagConstraints.NONE; gc.weightx = 0;
        gc.gridx = 6; gc.gridwidth = 1;
        top.add(new JLabel("Item ID"), gc);
        gc.gridx = 7;
        top.add(tfGiveItemId, gc);

        gc.gridx = 0; gc.gridy = 1;
        top.add(new JLabel("Số lượng"), gc);
        gc.gridx = 1;
        top.add(tfGiveItemQty, gc);

        gc.gridx = 2; gc.gridwidth = 2;
        top.add(cbInitItemBaseStats, gc);

        gc.gridx = 4; gc.gridwidth = 1;
        JButton btnAddToList = new JButton("Thêm vào DS");
        btnAddToList.addActionListener(e -> addAdminGiveItemFromInputs());
        top.add(btnAddToList, gc);

        gc.gridx = 5;
        JButton btnGiveOne = new JButton("Tặng item hiện tại");
        btnGiveOne.addActionListener(e -> doGiveItem());
        top.add(btnGiveOne, gc);

        gc.gridx = 6;
        JButton btnGiveAll = new JButton("Gửi tất cả");
        btnGiveAll.addActionListener(e -> doGiveAllItems());
        top.add(btnGiveAll, gc);

        JPanel topWrap = new JPanel(new BorderLayout(6, 4));
        JPanel topLeft = new JPanel(new BorderLayout(4, 4));
        topLeft.add(top, BorderLayout.NORTH);
        JPanel topNote = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        topNote.add(cbOverwriteOptionParam);
        topLeft.add(topNote, BorderLayout.SOUTH);
        topWrap.add(topLeft, BorderLayout.CENTER);
        topWrap.add(buildAdminGiveItemPreviewPanel(), BorderLayout.EAST);
        root.add(topWrap, BorderLayout.NORTH);

        JPanel itemListPanel = new JPanel(new BorderLayout(6, 6));
        itemListPanel.setBorder(BorderFactory.createTitledBorder("Danh sách vật phẩm sẽ gửi"));
        JScrollPane itemListScroll = new JScrollPane(adminGiveItemTable);
        itemListScroll.setPreferredSize(new Dimension(520, 155));
        itemListPanel.add(itemListScroll, BorderLayout.CENTER);

        JPanel itemListButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        JButton btnRemoveItems = new JButton("Xóa vật phẩm chọn");
        btnRemoveItems.addActionListener(e -> removeSelectedAdminGiveItems());
        JButton btnClearItems = new JButton("Clear DS");
        btnClearItems.addActionListener(e -> adminGiveItemTableModel.setRowCount(0));
        JButton btnEditSelectedOptions = new JButton("Thêm/Sửa option item chọn");
        btnEditSelectedOptions.addActionListener(e -> openSelectedAdminGiveItemOptionDialog());
        JButton btnClearOptSelected = new JButton("Clear opt item chọn");
        btnClearOptSelected.addActionListener(e -> clearAdminGiveOptionsForSelectedItems());
        itemListButtons.add(btnRemoveItems);
        itemListButtons.add(btnClearItems);
        itemListButtons.add(btnEditSelectedOptions);
        itemListButtons.add(btnClearOptSelected);
        itemListPanel.add(itemListButtons, BorderLayout.SOUTH);

        adminGiveItemTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateAdminGivePreviewFromSelectedRow();
            }
        });
        adminGiveItemTable.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && adminGiveItemTable.getSelectedRow() >= 0) {
                    openSelectedAdminGiveItemOptionDialog();
                }
            }
        });

        root.add(itemListPanel, BorderLayout.CENTER);
        return root;
    }

    private JPanel buildGiftCodeItemPreviewPanel() {
        JPanel panel = new JPanel(new BorderLayout(4, 4));
        panel.add(buildItemIconPreviewPanel(lblGiftCodeItemIcon, lblGiftCodeItemPreview), BorderLayout.CENTER);

        JPanel buttons = new JPanel(new GridLayout(2, 1, 4, 4));
        JButton btnEditOpt = new JButton("Thêm/Sửa option");
        btnEditOpt.setToolTipText("Chọn 1 vật phẩm trong danh sách giftcode rồi bấm để thêm option riêng cho vật phẩm đó.");
        btnEditOpt.addActionListener(e -> openSelectedGiftCodeItemOptionDialog());

        JButton btnClearOpt = new JButton("Xóa option");
        btnClearOpt.setToolTipText("Xóa toàn bộ option riêng của vật phẩm giftcode đang chọn.");
        btnClearOpt.addActionListener(e -> clearGiftCodeOptionsForSelectedItems());

        buttons.add(btnEditOpt);
        buttons.add(btnClearOpt);
        panel.add(buttons, BorderLayout.SOUTH);
        return panel;
    }

    private void openSelectedGiftCodeItemOptionDialog() {
        int[] viewRows = giftCodeItemTable.getSelectedRows();
        if (viewRows == null || viewRows.length != 1) {
            JOptionPane.showMessageDialog(frame, "Hãy chọn đúng 1 vật phẩm trong danh sách giftcode để sửa option.");
            return;
        }
        int row = giftCodeItemTable.convertRowIndexToModel(viewRows[0]);
        if (row < 0 || row >= giftCodeItemTableModel.getRowCount()) {
            return;
        }

        int itemId = parseInt(String.valueOf(giftCodeItemTableModel.getValueAt(row, 0)), -1);
        String itemName = String.valueOf(giftCodeItemTableModel.getValueAt(row, 1));
        Object currentJson = giftCodeItemTableModel.getValueAt(row, 3);

        JDialog dialog = new JDialog(frame, "Option GiftCode cho [" + itemId + "] " + itemName, true);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        dialog.setLayout(new BorderLayout(8, 8));

        DefaultTableModel dialogModel = new DefaultTableModel(new Object[]{"Option ID", "Tên option", "Param"}, 0) {
            @Override public boolean isCellEditable(int r, int c) {
                return c == 0 || c == 2;
            }
            @Override public Class<?> getColumnClass(int columnIndex) {
                return (columnIndex == 0 || columnIndex == 2) ? Integer.class : String.class;
            }
        };

        JSONArray options = parseGiftCodeOptionsJson(currentJson);
        for (Object obj : options) {
            if (!(obj instanceof JSONObject)) {
                continue;
            }
            JSONObject jo = (JSONObject) obj;
            int id = parseInt(String.valueOf(jo.get("id")), -1);
            int param = parseInt(String.valueOf(jo.get("param")), 0);
            if (id >= 0) {
                dialogModel.addRow(new Object[]{id, getOptionNameSafe(id), param});
            }
        }

        JTable dialogTable = new JTable(dialogModel);
        dialogTable.setRowHeight(22);
        dialogTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JTextField tfSearch = new JTextField("", 24);
        JTextField tfOptionId = new JTextField("0", 6);
        JTextField tfParam = new JTextField("0", 7);
        DefaultListModel<OptionEntry> resultModel = new DefaultListModel<>();
        JList<OptionEntry> resultList = new JList<>(resultModel);
        resultList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        resultList.setVisibleRowCount(7);
        refreshDialogOptionResultList(tfSearch, resultModel, tfOptionId);

        tfSearch.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) {
                SwingUtilities.invokeLater(() -> refreshDialogOptionResultList(tfSearch, resultModel, tfOptionId));
            }
            @Override public void removeUpdate(DocumentEvent e) {
                SwingUtilities.invokeLater(() -> refreshDialogOptionResultList(tfSearch, resultModel, tfOptionId));
            }
            @Override public void changedUpdate(DocumentEvent e) {
                SwingUtilities.invokeLater(() -> refreshDialogOptionResultList(tfSearch, resultModel, tfOptionId));
            }
        });
        resultList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                chooseDialogOption(resultList.getSelectedValue(), tfSearch, tfOptionId);
            }
        });
        resultList.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                chooseDialogOption(resultList.getSelectedValue(), tfSearch, tfOptionId);
            }
        });
        tfSearch.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override public void keyReleased(java.awt.event.KeyEvent e) {
                if (e.getKeyCode() == java.awt.event.KeyEvent.VK_ENTER && resultModel.size() > 0) {
                    OptionEntry entry = resultList.getSelectedValue();
                    if (entry == null) {
                        entry = resultModel.getElementAt(0);
                    }
                    chooseDialogOption(entry, tfSearch, tfOptionId);
                    tfParam.requestFocusInWindow();
                } else if (e.getKeyCode() == java.awt.event.KeyEvent.VK_DOWN && resultModel.size() > 0) {
                    resultList.requestFocusInWindow();
                    resultList.setSelectedIndex(Math.max(0, resultList.getSelectedIndex()));
                }
            }
        });
        resultList.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override public void keyReleased(java.awt.event.KeyEvent e) {
                if (e.getKeyCode() == java.awt.event.KeyEvent.VK_ENTER) {
                    chooseDialogOption(resultList.getSelectedValue(), tfSearch, tfOptionId);
                    tfParam.requestFocusInWindow();
                }
            }
        });

        dialogTable.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) {
                return;
            }
            int selectedRow = dialogTable.getSelectedRow();
            if (selectedRow < 0) {
                return;
            }
            int modelRow = dialogTable.convertRowIndexToModel(selectedRow);
            if (modelRow < 0 || modelRow >= dialogModel.getRowCount()) {
                return;
            }
            int optionId = parseInt(String.valueOf(dialogModel.getValueAt(modelRow, 0)), -1);
            int param = parseInt(String.valueOf(dialogModel.getValueAt(modelRow, 2)), 0);
            tfOptionId.setText(String.valueOf(optionId));
            tfParam.setText(String.valueOf(param));
            selectOptionListById(resultList, optionId);
        });

        JPanel info = new JPanel(new BorderLayout(6, 4));
        JLabel lblInfo = new JLabel("Vật phẩm GiftCode: [" + itemId + "] " + itemName);
        JLabel lblHint = new JLabel("Option lưu riêng cho dòng vật phẩm giftcode đang chọn, không áp dụng lan sang vật phẩm khác.");
        lblHint.setForeground(new Color(90, 90, 90));
        info.add(lblInfo, BorderLayout.NORTH);
        info.add(lblHint, BorderLayout.SOUTH);
        info.setBorder(new EmptyBorder(8, 8, 0, 8));
        dialog.add(info, BorderLayout.NORTH);

        JPanel input = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        input.setBorder(BorderFactory.createTitledBorder("Thêm / cập nhật option"));
        input.add(new JLabel("Tìm option:"));
        tfSearch.setPreferredSize(new Dimension(260, 24));
        input.add(tfSearch);
        input.add(new JLabel("ID"));
        input.add(tfOptionId);
        input.add(new JLabel("Param"));
        input.add(tfParam);

        JButton btnAdd = new JButton("Thêm/Cập nhật");
        btnAdd.addActionListener(e -> {
            int optionId = parseInt(tfOptionId.getText(), -1);
            int param = parseInt(tfParam.getText(), 0);
            if (optionId < 0) {
                JOptionPane.showMessageDialog(dialog, "Option ID không hợp lệ.");
                return;
            }
            upsertDialogOption(dialogModel, optionId, param);
        });
        input.add(btnAdd);

        JButton btnRemove = new JButton("Xóa dòng");
        btnRemove.addActionListener(e -> {
            int selectedRow = dialogTable.getSelectedRow();
            if (selectedRow >= 0) {
                int modelRow = dialogTable.convertRowIndexToModel(selectedRow);
                if (modelRow >= 0 && modelRow < dialogModel.getRowCount()) {
                    dialogModel.removeRow(modelRow);
                }
            }
        });
        input.add(btnRemove);

        JButton btnClear = new JButton("Clear");
        btnClear.addActionListener(e -> dialogModel.setRowCount(0));
        input.add(btnClear);

        JPanel resultPanel = new JPanel(new BorderLayout(4, 4));
        resultPanel.setBorder(BorderFactory.createTitledBorder("Kết quả tìm option"));
        JScrollPane resultScroll = new JScrollPane(resultList);
        resultScroll.setPreferredSize(new Dimension(285, 220));
        resultPanel.add(resultScroll, BorderLayout.CENTER);

        JScrollPane tableScroll = new JScrollPane(dialogTable);
        tableScroll.setPreferredSize(new Dimension(420, 220));
        JSplitPane optionSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, resultPanel, tableScroll);
        optionSplit.setResizeWeight(0.35);
        optionSplit.setDividerLocation(300);

        JPanel center = new JPanel(new BorderLayout(6, 6));
        center.setBorder(new EmptyBorder(4, 8, 4, 8));
        center.add(input, BorderLayout.NORTH);
        center.add(optionSplit, BorderLayout.CENTER);
        dialog.add(center, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4));
        JButton btnSave = new JButton("Lưu option vào vật phẩm");
        btnSave.addActionListener(e -> {
            giftCodeItemTableModel.setValueAt(dialogOptionsToJson(dialogModel).toJSONString(), row, 3);
            dialog.dispose();
        });
        JButton btnCancel = new JButton("Đóng");
        btnCancel.addActionListener(e -> dialog.dispose());
        actions.add(btnSave);
        actions.add(btnCancel);
        dialog.add(actions, BorderLayout.SOUTH);

        dialog.pack();
        dialog.setMinimumSize(new Dimension(680, 420));
        dialog.setLocationRelativeTo(frame);
        dialog.setVisible(true);
    }

    private JPanel buildAdminGiveItemPreviewPanel() {
        JPanel panel = new JPanel(new BorderLayout(4, 4));
        panel.add(buildItemIconPreviewPanel(lblAdminGiveItemIcon, lblAdminGiveItemPreview), BorderLayout.CENTER);

        JPanel buttons = new JPanel(new GridLayout(2, 1, 4, 4));
        JButton btnEditOpt = new JButton("Thêm/Sửa option");
        btnEditOpt.setToolTipText("Chọn 1 vật phẩm trong danh sách đã thêm rồi bấm để thêm option riêng cho vật phẩm đó.");
        btnEditOpt.addActionListener(e -> openSelectedAdminGiveItemOptionDialog());

        JButton btnClearOpt = new JButton("Xóa option");
        btnClearOpt.setToolTipText("Xóa toàn bộ option riêng của vật phẩm đang chọn.");
        btnClearOpt.addActionListener(e -> clearAdminGiveOptionsForSelectedItems());

        buttons.add(btnEditOpt);
        buttons.add(btnClearOpt);
        panel.add(buttons, BorderLayout.SOUTH);
        return panel;
    }

    private void updateAdminGivePreviewFromSelectedRow() {
        int viewRow = adminGiveItemTable.getSelectedRow();
        if (viewRow < 0) {
            updateAdminGiveItemPreview(null);
            return;
        }
        int row = adminGiveItemTable.convertRowIndexToModel(viewRow);
        if (row < 0 || row >= adminGiveItemTableModel.getRowCount()) {
            updateAdminGiveItemPreview(null);
            return;
        }
        int itemId = parseInt(String.valueOf(adminGiveItemTableModel.getValueAt(row, 0)), -1);
        updateItemPreview(lblAdminGiveItemIcon, lblAdminGiveItemPreview, findShopItemEntryById(itemId), itemId);
    }

    private void openSelectedAdminGiveItemOptionDialog() {
        int[] viewRows = adminGiveItemTable.getSelectedRows();
        if (viewRows == null || viewRows.length != 1) {
            JOptionPane.showMessageDialog(frame, "Hãy chọn đúng 1 vật phẩm trong danh sách đã thêm để sửa option.");
            return;
        }
        int row = adminGiveItemTable.convertRowIndexToModel(viewRows[0]);
        if (row < 0 || row >= adminGiveItemTableModel.getRowCount()) {
            return;
        }

        int itemId = parseInt(String.valueOf(adminGiveItemTableModel.getValueAt(row, 0)), -1);
        String itemName = String.valueOf(adminGiveItemTableModel.getValueAt(row, 1));
        Object currentJson = adminGiveItemTableModel.getValueAt(row, 3);

        JDialog dialog = new JDialog(frame, "Option cho [" + itemId + "] " + itemName, true);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        dialog.setLayout(new BorderLayout(8, 8));

        DefaultTableModel dialogModel = new DefaultTableModel(new Object[]{"Option ID", "Tên option", "Param"}, 0) {
            @Override public boolean isCellEditable(int r, int c) {
                return c == 0 || c == 2;
            }
            @Override public Class<?> getColumnClass(int columnIndex) {
                return (columnIndex == 0 || columnIndex == 2) ? Integer.class : String.class;
            }
        };

        JSONArray options = parseAdminGiveOptionsJson(currentJson);
        for (Object obj : options) {
            if (!(obj instanceof JSONObject)) {
                continue;
            }
            JSONObject jo = (JSONObject) obj;
            int id = parseInt(String.valueOf(jo.get("id")), -1);
            int param = parseInt(String.valueOf(jo.get("param")), 0);
            if (id >= 0) {
                dialogModel.addRow(new Object[]{id, getOptionNameSafe(id), param});
            }
        }

        JTable dialogTable = new JTable(dialogModel);
        dialogTable.setRowHeight(22);
        dialogTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JTextField tfDialogOptionSearch = new JTextField("", 24);
        JTextField tfDialogOptionId = new JTextField("0", 6);
        JTextField tfDialogParam = new JTextField("0", 7);
        DefaultListModel<OptionEntry> dialogOptionListModel = new DefaultListModel<>();
        JList<OptionEntry> dialogOptionList = new JList<>(dialogOptionListModel);
        dialogOptionList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        dialogOptionList.setVisibleRowCount(7);
        refreshDialogOptionResultList(tfDialogOptionSearch, dialogOptionListModel, tfDialogOptionId);

        tfDialogOptionSearch.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) {
                SwingUtilities.invokeLater(() -> refreshDialogOptionResultList(tfDialogOptionSearch, dialogOptionListModel, tfDialogOptionId));
            }
            @Override public void removeUpdate(DocumentEvent e) {
                SwingUtilities.invokeLater(() -> refreshDialogOptionResultList(tfDialogOptionSearch, dialogOptionListModel, tfDialogOptionId));
            }
            @Override public void changedUpdate(DocumentEvent e) {
                SwingUtilities.invokeLater(() -> refreshDialogOptionResultList(tfDialogOptionSearch, dialogOptionListModel, tfDialogOptionId));
            }
        });

        dialogOptionList.addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) {
                return;
            }
            chooseDialogOption(dialogOptionList.getSelectedValue(), tfDialogOptionSearch, tfDialogOptionId);
        });
        dialogOptionList.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() >= 1) {
                    chooseDialogOption(dialogOptionList.getSelectedValue(), tfDialogOptionSearch, tfDialogOptionId);
                }
            }
        });
        tfDialogOptionSearch.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override public void keyReleased(java.awt.event.KeyEvent e) {
                if (e.getKeyCode() == java.awt.event.KeyEvent.VK_ENTER && dialogOptionListModel.size() > 0) {
                    OptionEntry entry = dialogOptionList.getSelectedValue();
                    if (entry == null) {
                        entry = dialogOptionListModel.getElementAt(0);
                    }
                    chooseDialogOption(entry, tfDialogOptionSearch, tfDialogOptionId);
                } else if (e.getKeyCode() == java.awt.event.KeyEvent.VK_DOWN && dialogOptionListModel.size() > 0) {
                    dialogOptionList.requestFocusInWindow();
                    dialogOptionList.setSelectedIndex(Math.max(0, dialogOptionList.getSelectedIndex()));
                }
            }
        });
        dialogOptionList.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override public void keyReleased(java.awt.event.KeyEvent e) {
                if (e.getKeyCode() == java.awt.event.KeyEvent.VK_ENTER) {
                    chooseDialogOption(dialogOptionList.getSelectedValue(), tfDialogOptionSearch, tfDialogOptionId);
                    tfDialogParam.requestFocusInWindow();
                }
            }
        });

        dialogTable.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) {
                return;
            }
            int selectedRow = dialogTable.getSelectedRow();
            if (selectedRow < 0) {
                return;
            }
            int modelRow = dialogTable.convertRowIndexToModel(selectedRow);
            if (modelRow < 0 || modelRow >= dialogModel.getRowCount()) {
                return;
            }
            int optionId = parseInt(String.valueOf(dialogModel.getValueAt(modelRow, 0)), -1);
            int param = parseInt(String.valueOf(dialogModel.getValueAt(modelRow, 2)), 0);
            tfDialogOptionId.setText(String.valueOf(optionId));
            tfDialogParam.setText(String.valueOf(param));
            selectOptionListById(dialogOptionList, optionId);
        });

        JPanel info = new JPanel(new BorderLayout(6, 4));
        JLabel lblInfo = new JLabel("Vật phẩm: [" + itemId + "] " + itemName);
        JLabel lblHint = new JLabel("Option lưu riêng cho dòng item đang chọn, không áp dụng lan sang vật phẩm khác.");
        lblHint.setForeground(new Color(90, 90, 90));
        info.add(lblInfo, BorderLayout.NORTH);
        info.add(lblHint, BorderLayout.SOUTH);
        info.setBorder(new EmptyBorder(8, 8, 0, 8));
        dialog.add(info, BorderLayout.NORTH);

        JPanel input = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        input.setBorder(BorderFactory.createTitledBorder("Thêm / cập nhật option"));
        input.add(new JLabel("Tìm option:"));
        tfDialogOptionSearch.setPreferredSize(new Dimension(260, 24));
        input.add(tfDialogOptionSearch);
        input.add(new JLabel("ID"));
        input.add(tfDialogOptionId);
        input.add(new JLabel("Param"));
        input.add(tfDialogParam);

        JButton btnAdd = new JButton("Thêm/Cập nhật");
        btnAdd.addActionListener(e -> {
            int optionId = parseInt(tfDialogOptionId.getText(), -1);
            int param = parseInt(tfDialogParam.getText(), 0);
            if (optionId < 0) {
                JOptionPane.showMessageDialog(dialog, "Option ID không hợp lệ.");
                return;
            }
            upsertDialogOption(dialogModel, optionId, param);
        });
        input.add(btnAdd);

        JButton btnRemove = new JButton("Xóa dòng");
        btnRemove.addActionListener(e -> {
            int selectedRow = dialogTable.getSelectedRow();
            if (selectedRow >= 0) {
                int modelRow = dialogTable.convertRowIndexToModel(selectedRow);
                if (modelRow >= 0 && modelRow < dialogModel.getRowCount()) {
                    dialogModel.removeRow(modelRow);
                }
            }
        });
        input.add(btnRemove);

        JButton btnClear = new JButton("Clear");
        btnClear.addActionListener(e -> dialogModel.setRowCount(0));
        input.add(btnClear);

        JPanel center = new JPanel(new BorderLayout(6, 6));
        center.setBorder(new EmptyBorder(4, 8, 4, 8));
        center.add(input, BorderLayout.NORTH);

        JPanel resultPanel = new JPanel(new BorderLayout(4, 4));
        resultPanel.setBorder(BorderFactory.createTitledBorder("Kết quả tìm option"));
        JScrollPane resultScroll = new JScrollPane(dialogOptionList);
        resultScroll.setPreferredSize(new Dimension(285, 220));
        resultPanel.add(resultScroll, BorderLayout.CENTER);

        JScrollPane scroll = new JScrollPane(dialogTable);
        scroll.setPreferredSize(new Dimension(420, 220));
        JSplitPane optionSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, resultPanel, scroll);
        optionSplit.setResizeWeight(0.35);
        optionSplit.setDividerLocation(300);
        center.add(optionSplit, BorderLayout.CENTER);
        dialog.add(center, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4));
        JButton btnSave = new JButton("Lưu option vào item");
        btnSave.addActionListener(e -> {
            adminGiveItemTableModel.setValueAt(dialogOptionsToJson(dialogModel).toJSONString(), row, 3);
            dialog.dispose();
        });
        JButton btnCancel = new JButton("Đóng");
        btnCancel.addActionListener(e -> dialog.dispose());
        actions.add(btnSave);
        actions.add(btnCancel);
        dialog.add(actions, BorderLayout.SOUTH);

        dialog.pack();
        dialog.setMinimumSize(new Dimension(680, 420));
        dialog.setLocationRelativeTo(frame);
        dialog.setVisible(true);
    }

    private void refreshDialogOptionResultList(JTextField searchField, DefaultListModel<OptionEntry> model, JTextField idField) {
        if (model == null) {
            return;
        }
        String keyword = searchField == null || searchField.getText() == null
                ? "" : searchField.getText().trim().toLowerCase();
        model.clear();
        int limit = 180;
        OptionEntry first = null;
        for (OptionEntry entry : optionEntriesAll) {
            if (entry == null) {
                continue;
            }
            if (keyword.isEmpty() || entry.searchKey.contains(keyword)) {
                if (first == null) {
                    first = entry;
                }
                model.addElement(entry);
                if (--limit == 0) {
                    break;
                }
            }
        }
        if (first != null && idField != null) {
            idField.setText(String.valueOf(first.id));
        }
    }

    private void chooseDialogOption(OptionEntry entry, JTextField searchField, JTextField idField) {
        if (entry == null) {
            return;
        }
        if (idField != null) {
            idField.setText(String.valueOf(entry.id));
        }
        if (searchField != null && !entry.toString().equals(searchField.getText())) {
            searchField.setText(entry.toString());
            searchField.setCaretPosition(Math.min(searchField.getText().length(), entry.toString().length()));
        }
    }

    private void selectOptionListById(JList<OptionEntry> list, int optionId) {
        if (list == null || optionId < 0) {
            return;
        }
        ListModel<OptionEntry> model = list.getModel();
        for (int i = 0; i < model.getSize(); i++) {
            OptionEntry entry = model.getElementAt(i);
            if (entry != null && entry.id == optionId) {
                list.setSelectedIndex(i);
                list.ensureIndexIsVisible(i);
                return;
            }
        }
    }

    private void filterDialogOptionCombo(JComboBox<OptionEntry> combo, String raw, JTextField idField) {
        if (Boolean.TRUE.equals(combo.getClientProperty("dialogOptionFiltering"))) {
            return;
        }
        combo.putClientProperty("dialogOptionFiltering", Boolean.TRUE);
        try {
            String text = raw == null ? "" : raw;
            String keyword = text.trim().toLowerCase();
            DefaultComboBoxModel<OptionEntry> model = new DefaultComboBoxModel<>();
            int limit = 160;
            OptionEntry firstMatch = null;
            OptionEntry exactMatch = null;

            for (OptionEntry entry : optionEntriesAll) {
                if (entry == null) {
                    continue;
                }
                if (keyword.isEmpty() || entry.searchKey.contains(keyword)) {
                    if (firstMatch == null) {
                        firstMatch = entry;
                    }
                    if (!keyword.isEmpty()
                            && (String.valueOf(entry.id).equals(keyword)
                            || entry.toString().equalsIgnoreCase(text.trim())
                            || entry.name.toLowerCase().equals(keyword))) {
                        exactMatch = entry;
                    }
                    model.addElement(entry);
                    if (--limit == 0) {
                        break;
                    }
                }
            }

            combo.setModel(model);
            combo.setSelectedItem(null);

            Component ed = combo.getEditor().getEditorComponent();
            if (ed instanceof JTextField) {
                JTextField editor = (JTextField) ed;
                editor.setText(text);
                editor.setCaretPosition(Math.min(editor.getText().length(), text.length()));
            }

            OptionEntry auto = exactMatch != null ? exactMatch : firstMatch;
            if (auto != null && idField != null) {
                idField.setText(String.valueOf(auto.id));
            }

            if (!keyword.isEmpty() && combo.isShowing() && model.getSize() > 0) {
                SwingUtilities.invokeLater(() -> {
                    try {
                        combo.setPopupVisible(true);
                    } catch (Exception ignored) {
                    }
                });
            }
        } catch (Exception ignored) {
        } finally {
            combo.putClientProperty("dialogOptionFiltering", Boolean.FALSE);
        }
    }

    private OptionEntry findOptionEntryByText(String raw) {
        if (raw == null) {
            return null;
        }
        String text = raw.trim();
        if (text.isEmpty()) {
            return null;
        }
        int id = parseInt(text.split("\\\\s+|-")[0], -1);
        if (id >= 0) {
            for (OptionEntry entry : optionEntriesAll) {
                if (entry != null && entry.id == id) {
                    return entry;
                }
            }
        }
        String lowered = text.toLowerCase();
        for (OptionEntry entry : optionEntriesAll) {
            if (entry != null && (entry.toString().equalsIgnoreCase(text) || entry.searchKey.contains(lowered))) {
                return entry;
            }
        }
        return null;
    }

    private void selectOptionComboById(JComboBox<OptionEntry> combo, int optionId) {
        for (int i = 0; i < optionEntriesAll.size(); i++) {
            OptionEntry entry = optionEntriesAll.get(i);
            if (entry != null && entry.id == optionId) {
                combo.setSelectedItem(entry);
                return;
            }
        }
    }

    private void upsertDialogOption(DefaultTableModel model, int optionId, int param) {
        for (int i = 0; i < model.getRowCount(); i++) {
            int currentId = parseInt(String.valueOf(model.getValueAt(i, 0)), -1);
            if (currentId == optionId) {
                model.setValueAt(optionId, i, 0);
                model.setValueAt(getOptionNameSafe(optionId), i, 1);
                model.setValueAt(param, i, 2);
                return;
            }
        }
        model.addRow(new Object[]{optionId, getOptionNameSafe(optionId), param});
    }

    private JSONArray dialogOptionsToJson(DefaultTableModel model) {
        JSONArray arr = new JSONArray();
        for (int i = 0; i < model.getRowCount(); i++) {
            int id = parseInt(String.valueOf(model.getValueAt(i, 0)), -1);
            int param = parseInt(String.valueOf(model.getValueAt(i, 2)), 0);
            if (id >= 0) {
                JSONObject jo = new JSONObject();
                jo.put("id", id);
                jo.put("param", param);
                arr.add(jo);
            }
        }
        return arr;
    }

    private JPanel buildItemIconPreviewPanel(JLabel iconLabel, JLabel infoLabel) {
        JPanel panel = new JPanel(new BorderLayout(4, 4));
        panel.setBorder(BorderFactory.createTitledBorder("Icon"));
        iconLabel.setPreferredSize(new Dimension(72, 72));
        iconLabel.setMinimumSize(new Dimension(72, 72));
        iconLabel.setHorizontalAlignment(SwingConstants.CENTER);
        iconLabel.setVerticalAlignment(SwingConstants.CENTER);
        iconLabel.setOpaque(true);
        iconLabel.setBackground(new Color(245, 245, 245));

        infoLabel.setPreferredSize(new Dimension(180, 34));
        infoLabel.setFont(infoLabel.getFont().deriveFont(Font.PLAIN, 11f));
        infoLabel.setHorizontalAlignment(SwingConstants.CENTER);

        panel.add(iconLabel, BorderLayout.CENTER);
        panel.add(infoLabel, BorderLayout.SOUTH);
        return panel;
    }

    private void updateAdminGiveItemPreview(ItemEntry entry) {
        if (entry == null) {
            int itemId = parseInt(tfGiveItemId.getText(), -1);
            entry = findShopItemEntryById(itemId);
        }
        updateItemPreview(lblAdminGiveItemIcon, lblAdminGiveItemPreview, entry,
                entry != null ? entry.id : parseInt(tfGiveItemId.getText(), -1));
    }

    private void updateGiftCodeItemPreview(ItemEntry entry) {
        updateItemPreview(lblGiftCodeItemIcon, lblGiftCodeItemPreview, entry,
                entry != null ? entry.id : -1);
    }

    private void updateItemPreview(JLabel iconLabel, JLabel infoLabel, ItemEntry entry, int itemId) {
        if (iconLabel == null || infoLabel == null) {
            return;
        }
        if (entry == null && itemId >= 0) {
            entry = findShopItemEntryById(itemId);
        }
        int id = entry != null ? entry.id : itemId;
        int iconId = entry != null ? entry.iconId : findRuntimeItemIconId(id);

        if (id < 0) {
            iconLabel.setIcon(null);
            iconLabel.setText("Icon");
            infoLabel.setText("Chưa chọn item");
            infoLabel.setToolTipText(null);
            return;
        }

        ImageIcon icon = loadItemIcon(iconId, 58);
        if (icon != null) {
            iconLabel.setText("");
            iconLabel.setIcon(icon);
        } else {
            iconLabel.setIcon(null);
            iconLabel.setText("?");
        }

        String name = entry != null ? entry.name : itemNameById(id);
        String text = "[" + id + "] " + name + " | icon " + iconId;
        infoLabel.setText("<html><div style='text-align:center;'>" + escapeHtml("[" + id + "] " + name)
                + "<br/>icon: " + iconId + "</div></html>");
        Path iconPath = resolveIconPath(iconId);
        infoLabel.setToolTipText(text + (iconPath != null ? " | " + iconPath : " | Không tìm thấy file icon"));
    }

    private String itemNameById(int itemId) {
        try {
            ItemTemplate item = ItemService.gI().getTemplate(itemId);
            if (item != null && item.name != null) {
                return item.name;
            }
        } catch (Exception ignored) {
        }
        return "Item " + itemId;
    }

    private int findRuntimeItemIconId(int itemId) {
        if (itemId < 0) {
            return -1;
        }
        try {
            ItemTemplate item = ItemService.gI().getTemplate(itemId);
            if (item != null) {
                return item.iconID;
            }
        } catch (Exception ignored) {
        }
        try {
            for (ItemTemplate item : Manager.ITEM_TEMPLATES) {
                if (item != null && item.id == itemId) {
                    return item.iconID;
                }
            }
        } catch (Exception ignored) {
        }
        return -1;
    }

    private ImageIcon loadItemIcon(int iconId, int size) {
        if (iconId < 0) {
            return null;
        }
        ImageIcon cached = itemIconPreviewCache.get(iconId);
        if (cached != null) {
            return cached;
        }
        Path path = resolveIconPath(iconId);
        if (path == null) {
            return null;
        }
        try {
            BufferedImage image = ImageIO.read(path.toFile());
            if (image == null) {
                return null;
            }
            Image scaled = image.getScaledInstance(size, size, Image.SCALE_SMOOTH);
            ImageIcon icon = new ImageIcon(scaled);
            itemIconPreviewCache.put(iconId, icon);
            return icon;
        } catch (Exception ignored) {
            return null;
        }
    }

    private Path resolveIconPath(int iconId) {
        if (iconId < 0) {
            return null;
        }
        for (Path dir : getIconDirectories()) {
            if (dir == null || !Files.isDirectory(dir)) {
                continue;
            }
            for (String name : getIconFileNameCandidates(iconId)) {
                Path p = dir.resolve(name);
                if (Files.isRegularFile(p)) {
                    return p;
                }
            }
        }
        return null;
    }

    private List<Path> getIconDirectories() {
        List<Path> dirs = new ArrayList<>();
        try {
            String custom = System.getProperty(ICON_DIR_PROPERTY);
            if (custom != null && !custom.trim().isEmpty()) {
                dirs.add(Paths.get(custom.trim()));
            }
        } catch (Exception ignored) {
        }
        try {
            dirs.add(Paths.get("data", "icon", "x4").toAbsolutePath());
        } catch (Exception ignored) {
        }
        try {
            dirs.add(Paths.get(System.getProperty("user.dir"), "data", "icon", "x4"));
        } catch (Exception ignored) {
        }
        try {
            dirs.add(Paths.get(ICON_DIR_FALLBACK));
        } catch (Exception ignored) {
        }
        return dirs;
    }

    private List<String> getIconFileNameCandidates(int iconId) {
        List<String> names = new ArrayList<>();
        names.add(iconId + ".png");
        names.add(String.format("%02d.png", iconId));
        names.add(String.format("%03d.png", iconId));
        names.add(String.format("%04d.png", iconId));
        names.add(String.format("%05d.png", iconId));
        return names;
    }

    private String escapeHtml(String input) {
        if (input == null) {
            return "";
        }
        return input.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    private JPanel buildGiftCodeTab() {
        JPanel root = new JPanel(new BorderLayout(8, 8));
        root.setBorder(new EmptyBorder(10, 10, 10, 10));

        JPanel top = new JPanel(new BorderLayout(6, 4));
        top.setBorder(BorderFactory.createTitledBorder("Tạo / cập nhật giftcode"));
        JButton btnRandom = new JButton("Sinh code");
        JButton btnSave = new JButton("Lưu mới");
        JButton btnSaveReload = new JButton("Lưu mới + Reload SQL");
        JButton btnUpdateGiftCode = new JButton("Cập nhật chọn");
        JButton btnUpdateGiftCodeReload = new JButton("Cập nhật + Reload SQL");
        JButton btnResetGiftCode = new JButton("Reset form");

        JPanel codeRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        codeRow.add(new JLabel("Code"));
        tfGiftCodeCode.setPreferredSize(new Dimension(160, 26));
        codeRow.add(tfGiftCodeCode);
        codeRow.add(btnRandom);
        codeRow.add(new JLabel("Lượt"));
        codeRow.add(tfGiftCodeCountLeft);
        codeRow.add(new JLabel("Hạn"));
        tfGiftCodeExpired.setPreferredSize(new Dimension(160, 26));
        codeRow.add(tfGiftCodeExpired);
        top.add(codeRow, BorderLayout.NORTH);

        JPanel actionRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        actionRow.add(btnSave);
        actionRow.add(btnSaveReload);
        actionRow.add(btnUpdateGiftCode);
        actionRow.add(btnUpdateGiftCodeReload);
        actionRow.add(btnResetGiftCode);
        actionRow.add(lblGiftCodeEditing);
        top.add(actionRow, BorderLayout.CENTER);

        JPanel statusRow = new JPanel(new BorderLayout());
        statusRow.add(lblGiftCodeStatus, BorderLayout.CENTER);
        top.add(statusRow, BorderLayout.SOUTH);
        root.add(top, BorderLayout.NORTH);

        JPanel itemPanel = new JPanel(new BorderLayout(6, 6));
        itemPanel.setBorder(BorderFactory.createTitledBorder("Vật phẩm trong giftcode"));

        JPanel itemInput = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        itemInput.add(new JLabel("Loại:"));
        cbGiftCodeItemType.setPreferredSize(new Dimension(160, 24));
        itemInput.add(cbGiftCodeItemType);
        itemInput.add(new JLabel("Tìm:"));
        itemInput.add(tfGiftCodeItemSearch);
        JButton btnRefreshGiftItems = new JButton("Làm mới DS");
        itemInput.add(btnRefreshGiftItems);
        itemInput.add(new JLabel("Vật phẩm:"));
        cbGiftCodeItem.setPreferredSize(new Dimension(320, 24));
        itemInput.add(cbGiftCodeItem);
        itemInput.add(new JLabel("SL:"));
        itemInput.add(tfGiftCodeItemQty);
        JButton btnAddItem = new JButton("Thêm vật phẩm");
        JButton btnRemoveItem = new JButton("Xóa vật phẩm chọn");
        JButton btnClearItem = new JButton("Clear vật phẩm");
        itemInput.add(btnAddItem);
        itemInput.add(btnRemoveItem);
        itemInput.add(btnClearItem);
        itemPanel.add(itemInput, BorderLayout.NORTH);
        itemPanel.add(buildGiftCodeItemPreviewPanel(), BorderLayout.EAST);

        JScrollPane spGiftItems = new JScrollPane(giftCodeItemTable);
        spGiftItems.setPreferredSize(new Dimension(560, 220));
        itemPanel.add(spGiftItems, BorderLayout.CENTER);
        giftCodeItemTable.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && giftCodeItemTable.getSelectedRow() >= 0) {
                    openSelectedGiftCodeItemOptionDialog();
                }
            }
        });

        JPanel center = new JPanel(new BorderLayout(6, 6));
        center.add(buildGiftCodeManagePanel(), BorderLayout.NORTH);
        center.add(itemPanel, BorderLayout.CENTER);
        root.add(center, BorderLayout.CENTER);


        btnRandom.addActionListener(e -> {
            resetGiftCodeEditingState(false);
            tfGiftCodeCode.setText(generateGiftCodeText());
        });
        btnSave.addActionListener(e -> doSaveGiftCode(false));
        btnSaveReload.addActionListener(e -> doSaveGiftCode(true));
        btnUpdateGiftCode.addActionListener(e -> doUpdateGiftCode(false));
        btnUpdateGiftCodeReload.addActionListener(e -> doUpdateGiftCode(true));
        btnResetGiftCode.addActionListener(e -> resetGiftCodeEditorForNew());
        btnRefreshGiftItems.addActionListener(e -> reloadGiftCodeItemsFromSql(true));
        btnAddItem.addActionListener(e -> addGiftCodeItemFromInputs());
        btnRemoveItem.addActionListener(e -> removeSelectedGiftCodeItem());
        btnClearItem.addActionListener(e -> giftCodeItemTableModel.setRowCount(0));
        return root;
    }

    private JPanel buildGiftCodeManagePanel() {
        JPanel panel = new JPanel(new BorderLayout(6, 6));
        panel.setBorder(BorderFactory.createTitledBorder("Quản lý giftcode hiện có trong SQL"));

        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        row.add(new JLabel("Tìm code:"));
        row.add(tfGiftCodeManageSearch);
        JButton btnLoad = new JButton("Tải danh sách");
        JButton btnLoadSelected = new JButton("Nạp giftcode chọn vào form");
        JButton btnDeleteSelected = new JButton("Xóa giftcode chọn");
        JButton btnDeleteSelectedReload = new JButton("Xóa + Reload SQL");
        JButton btnRefreshRuntime = new JButton("Reload SQL runtime");
        row.add(btnLoad);
        row.add(btnLoadSelected);
        row.add(btnDeleteSelected);
        row.add(btnDeleteSelectedReload);
        row.add(btnRefreshRuntime);
        panel.add(row, BorderLayout.NORTH);

        JScrollPane sp = new JScrollPane(giftCodeManageTable);
        sp.setPreferredSize(new Dimension(900, 150));
        panel.add(sp, BorderLayout.CENTER);

        btnLoad.addActionListener(e -> requestRefreshGiftCodeManageTable());
        btnLoadSelected.addActionListener(e -> loadSelectedGiftCodeIntoEditor());
        btnDeleteSelected.addActionListener(e -> deleteSelectedGiftCode(false));
        btnDeleteSelectedReload.addActionListener(e -> deleteSelectedGiftCode(true));
        btnRefreshRuntime.addActionListener(e -> reloadSqlRuntimeFromGiftCodePanel());
        tfGiftCodeManageSearch.addActionListener(e -> requestRefreshGiftCodeManageTable());
        giftCodeManageTable.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() >= 2) {
                    int col = giftCodeManageTable.columnAtPoint(e.getPoint());
                    // Không tự nạp form khi double-click vào các cột có thể sửa trực tiếp.
                    if (col == 2 || col == 4 || col == 6) {
                        return;
                    }
                    loadSelectedGiftCodeIntoEditor();
                }
            }
        });
        return panel;
    }

    private JPanel buildBroadcastPanel() {
        JPanel p = new JPanel();
        p.setLayout(new BorderLayout(8, 8));
        p.setBorder(BorderFactory.createTitledBorder("Thông báo toàn server"));
        taBroadcast.setRows(3);
        JScrollPane sp = new JScrollPane(taBroadcast);
        p.add(sp, BorderLayout.CENTER);
        JButton btn = new JButton("Gửi thông báo");
        btn.addActionListener(e -> doBroadcast());
        p.add(btn, BorderLayout.SOUTH);
        return p;
    }

    private JPanel buildKickPanel() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT));
        p.setBorder(BorderFactory.createTitledBorder("Khác"));
        JButton btnKick = new JButton("Kick player");
        btnKick.addActionListener(e -> doKickSelected());
        p.add(btnKick);
        return p;
    }

    private JPanel buildLogTab() {
        JPanel root = new JPanel(new BorderLayout(8, 8));
        root.setBorder(new EmptyBorder(12, 12, 12, 12));
        JScrollPane sp = new JScrollPane(logArea);
        root.add(sp, BorderLayout.CENTER);

        JButton btnClear = new JButton("Clear");
        btnClear.addActionListener(e -> logArea.setText(""));
        root.add(btnClear, BorderLayout.SOUTH);
        return root;
    }

    // ------------------------- events & refresh -------------------------

    private void hookEvents() {
        this.playerJList.addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            updateSelectedPlayerLabel();
        });

        this.tfSearchPlayer.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { refreshPlayers(); }
            @Override public void removeUpdate(DocumentEvent e) { refreshPlayers(); }
            @Override public void changedUpdate(DocumentEvent e) { refreshPlayers(); }
        });

        installOptionComboHooks();
        installAdminGiveItemPickerHooks();
        installGiftCodeComboHooks();
        installShopManagerComboHooks();
    }

    private void scheduleRefresh() {
        this.scheduler.scheduleAtFixedRate(() -> {
            try {
                SwingUtilities.invokeLater(() -> {
                    refreshStatusLabels();
                    refreshPlayers();
                    refreshRealtimeMonitor();
                    refreshShieldPanel();
                    updateSelectedPlayerLabel();
                });
            } catch (Exception ignored) {
            }
        }, 2, 2, TimeUnit.SECONDS);
    }

    private void refreshShieldPanel() {
        try {
            ConnectionGuardService guard = ConnectionGuardService.gI();
            lblShieldSummary.setText(guard.getSummaryText());
            lblShieldBlocked.setText(String.valueOf(guard.getBlockedCount()));
            lblShieldRejected.setText(String.valueOf(guard.getTotalRejected()));
            lblShieldAutoBlocked.setText(String.valueOf(guard.getTotalAutoBlocked()));
            lblShieldFirewall.setText(String.valueOf(guard.getTotalFirewallApplied()));
            lblShieldLastAction.setText(guard.getLastAction());

            shieldIpTableModel.setRowCount(0);
            for (ConnectionGuardService.IpRow row : guard.getTopIpRows(100)) {
                shieldIpTableModel.addRow(new Object[]{
                        row.ip, row.activeConnections, row.burstRecent, row.packetRecent,
                        row.wrongLogins, row.packetViolations, row.connectViolations,
                        row.lastUser != null ? row.lastUser : "", row.lastCommand
                });
            }

            shieldBlockedTableModel.setRowCount(0);
            for (ConnectionGuardService.BlockRow row : guard.getBlockedRows()) {
                shieldBlockedTableModel.addRow(new Object[]{
                        row.ip,
                        row.reason,
                        row.permanent ? "PERM" : row.remainSeconds,
                        row.firewall,
                        row.permanent
                });
            }
        } catch (Exception e) {
            lblShieldSummary.setText("Shield refresh failed");
        }
    }

    private void doApplyShieldConfig() {
        worker.submit(() -> {
            try {
                ConnectionGuardService.gI().applyConfig(
                        cbShieldEnabled.isSelected(),
                        cbShieldAutoBlock.isSelected(),
                        cbShieldPacketGuard.isSelected(),
                        cbShieldFirewall.isSelected(),
                        cbShieldProtectLocal.isSelected(),
                        parseInt(tfShieldBurstWindow.getText(), 10_000),
                        parseInt(tfShieldBurstLimit.getText(), 35),
                        parseInt(tfShieldPacketWindow.getText(), 10_000),
                        parseInt(tfShieldPreAuthPackets.getText(), 80),
                        parseInt(tfShieldAuthedPackets.getText(), 300),
                        parseInt(tfShieldWrongLoginLimit.getText(), 20),
                        parseInt(tfShieldBlockSeconds.getText(), 900)
                );
                SwingUtilities.invokeLater(() -> {
                    refreshShieldPanel();
                    JOptionPane.showMessageDialog(frame, "Đã áp dụng cấu hình Shield.");
                });
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(frame, "Lỗi áp dụng shield: " + e.getMessage()));
            }
        });
    }

    private void doShieldBlockManual() {
        String ip = tfShieldManualIp.getText() != null ? tfShieldManualIp.getText().trim() : "";
        if (ip.isEmpty()) {
            JOptionPane.showMessageDialog(frame, "Nhập IP cần block.");
            return;
        }
        worker.submit(() -> {
            int sec = parseInt(tfShieldManualSeconds.getText(), 900);
            String reason = tfShieldManualReason.getText();
            ConnectionGuardService.gI().blockIp(ip, reason, sec, cbShieldFirewall.isSelected());
            SwingUtilities.invokeLater(() -> {
                refreshShieldPanel();
                JOptionPane.showMessageDialog(frame, "Đã block IP " + ip);
            });
        });
    }

    private void doShieldUnblockSelected() {
        String ip = tfShieldManualIp.getText() != null ? tfShieldManualIp.getText().trim() : "";
        int row = shieldBlockedTable.getSelectedRow();
        if ((ip == null || ip.isEmpty()) && row >= 0) {
            Object val = shieldBlockedTableModel.getValueAt(row, 0);
            ip = val != null ? String.valueOf(val) : "";
        }
        if (ip.isEmpty()) {
            JOptionPane.showMessageDialog(frame, "Chọn hoặc nhập IP cần bỏ block.");
            return;
        }
        final String unblockIp = ip;
        worker.submit(() -> {
            ConnectionGuardService.gI().unblockIp(unblockIp, "manager-ui");
            SwingUtilities.invokeLater(() -> {
                refreshShieldPanel();
                JOptionPane.showMessageDialog(frame, "Đã unblock IP " + unblockIp);
            });
        });
    }

    private void openTextFile(Path path) {
        try {
            if (path == null) {
                return;
            }
            if (!Files.exists(path)) {
                Files.createDirectories(path.getParent());
                Files.write(path, new ArrayList<String>(), StandardCharsets.UTF_8);
            }
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(path.toFile());
            } else {
                JOptionPane.showMessageDialog(frame, "Desktop API không hỗ trợ trên máy chủ này. File: " + path);
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(frame, "Không mở được file: " + e.getMessage());
        }
    }

    private void refreshStatusLabels() {
        lblServerStatus.setText(ServerManager.isRunning ? "RUNNING" : "STOPPED");
        lblServerStatus.setForeground(ServerManager.isRunning ? new Color(0, 128, 0) : new Color(180, 40, 40));
        lblAutoStatus.setText(AutoMaintenance.AutoMaintenance ? "ON" : "OFF");
        lblAutoStatus.setForeground(AutoMaintenance.AutoMaintenance ? new Color(0, 128, 0) : new Color(150, 110, 0));
    }

    private void refreshRealtimeMonitor() {
        try {
            int online = Client.gI().getPlayers() != null ? Client.gI().getPlayers().size() : 0;
            lblOnlineCount.setText(String.valueOf(online));
            lblThreadCount.setText(String.valueOf(ManagementFactory.getThreadMXBean().getThreadCount()));

            Runtime runtime = Runtime.getRuntime();
            long usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024);
            long maxMb = runtime.maxMemory() / (1024 * 1024);
            lblRamUsage.setText(usedMb + " / " + maxMb + " MB");

            String cpuText = "N/A";
            java.lang.management.OperatingSystemMXBean bean = ManagementFactory.getOperatingSystemMXBean();
            if (bean instanceof com.sun.management.OperatingSystemMXBean) {
                com.sun.management.OperatingSystemMXBean os = (com.sun.management.OperatingSystemMXBean) bean;
                double proc = os.getProcessCpuLoad();
                double sys = os.getSystemCpuLoad();
                cpuText = String.format("JVM %.0f%% | SYS %.0f%%", Math.max(0, proc) * 100.0, Math.max(0, sys) * 100.0);
            }
            lblCpuUsage.setText(cpuText);
            lblWatchAlert.setText(PlayerItemAuditService.gI().getLastAlert());
        } catch (Exception e) {
            lblCpuUsage.setText("N/A");
        }
    }

    private void refreshPlayers() {
        String q = tfSearchPlayer.getText();
        String query = q == null ? "" : q.trim().toLowerCase();

        List<Player> players = new ArrayList<>(Client.gI().getPlayers());
        players.removeIf(Objects::isNull);
        if (!query.isEmpty()) {
            players.removeIf(p -> p.name == null || !p.name.toLowerCase().contains(query));
        }
        players.sort((a, b) -> {
            String an = a.name == null ? "" : a.name;
            String bn = b.name == null ? "" : b.name;
            return an.compareToIgnoreCase(bn);
        });

        Player selected = playerJList.getSelectedValue();
        playerListModel.clear();
        for (Player p : players) {
            playerListModel.addElement(p);
        }
        if (selected != null) {
            for (int i = 0; i < playerListModel.size(); i++) {
                if (playerListModel.get(i) == selected) {
                    playerJList.setSelectedIndex(i);
                    break;
                }
            }
        }
        updateSelectedPlayerLabel();
    }

    private void updateSelectedPlayerLabel() {
        Player p = playerJList.getSelectedValue();
        if (p == null) {
            lblSelected.setText("<html>Chưa chọn người chơi</html>");
            lblAccountFlags.setText("SQL active=? | ban=?");
            return;
        }
        long gold = p.inventory != null ? p.inventory.gold : 0;
        int gem = p.inventory != null ? p.inventory.gem : 0;
        int ruby = p.inventory != null ? p.inventory.ruby : 0;
        int vnd = (p.getSession() != null) ? p.getSession().vnd : 0;
        int bag457 = PlayerItemAuditService.gI().countWatchedItemInBag(p);
        int box457 = PlayerItemAuditService.gI().countWatchedItemInBox(p);
        int total457 = bag457 + box457;
        int currentTaskId = (p.playerTask != null && p.playerTask.taskMain != null) ? p.playerTask.taskMain.id : -1;
        int currentTaskIndex = (p.playerTask != null && p.playerTask.taskMain != null) ? p.playerTask.taskMain.index : -1;
        if (!tfTaskMainId.hasFocus()) {
            tfTaskMainId.setText(String.valueOf(currentTaskId));
        }
        if (!tfTaskSubIndex.hasFocus()) {
            tfTaskSubIndex.setText(String.valueOf(currentTaskIndex));
        }
        if (!cbAccountActive.hasFocus()) {
            cbAccountActive.setSelected(p.getSession() != null && p.getSession().actived);
        }
        lblSelected.setText(String.format("<html><b>%s</b> | playerId=%d | accountId=%d<br>gold=%s | gem=%d | ruby=%d | vnd=%d | task=[%d,%d,0,0] | 457 bag=%d box=%d total=%d</html>",
                p.name, p.id, p.getSession() != null ? p.getSession().userId : -1,
                formatNumber(gold), gem, ruby, vnd, currentTaskId, currentTaskIndex, bag457, box457, total457));
        refreshSelectedPlayerAccountFlagsAsync(p);
    }

    private void refreshSelectedPlayerAccountFlagsAsync(Player player) {
        if (player == null || player.getSession() == null) {
            lblAccountFlags.setText("SQL active=? | ban=?");
            return;
        }
        final int userId = player.getSession().userId;
        worker.submit(() -> {
            try (Connection con = LocalManager.getConnection();
                 PreparedStatement ps = con.prepareStatement("select active, ban from account where id = ? limit 1")) {
                ps.setInt(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        final boolean active = rs.getInt("active") == 1;
                        final boolean banned = rs.getInt("ban") == 1;
                        SwingUtilities.invokeLater(() -> {
                            Player selected = playerJList.getSelectedValue();
                            if (selected == player) {
                                if (!cbAccountActive.hasFocus()) {
                                    cbAccountActive.setSelected(active);
                                }
                                if (!cbAccountBanned.hasFocus()) {
                                    cbAccountBanned.setSelected(banned);
                                }
                                lblAccountFlags.setText("SQL active=" + (active ? 1 : 0) + " | ban=" + (banned ? 1 : 0));
                            }
                        });
                    }
                }
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> lblAccountFlags.setText("SQL active/ban lỗi: " + ex.getMessage()));
            }
        });
    }

    // ------------------------- actions -------------------------

    private void doMaintenanceNow() {
        int choice = JOptionPane.showConfirmDialog(frame,
                "Bảo trì ngay sẽ kick toàn bộ người chơi, lưu dữ liệu và tắt server. Server sẽ không tự khởi động lại. Tiếp tục?",
                "Xác nhận", JOptionPane.YES_NO_OPTION);
        if (choice != JOptionPane.YES_OPTION) return;
        worker.submit(() -> {
            try {
                Maintenance.gI().startImmediately(false, 0);
            } catch (Exception ex) {
                log("[ERROR] Maintenance now: " + ex.getMessage());
            }
        });
    }

    private void doMaintenanceAfter() {
        int seconds = parseInt(tfMaintSeconds.getText(), 60);
        if (seconds < 1) seconds = 1;
        int choice = JOptionPane.showConfirmDialog(frame,
                "Bảo trì sau " + seconds + " giây. Hết thời gian sẽ lưu dữ liệu, kick toàn bộ người chơi và tắt server. Server sẽ không tự khởi động lại. Tiếp tục?",
                "Xác nhận", JOptionPane.YES_NO_OPTION);
        if (choice != JOptionPane.YES_OPTION) return;

        final int sec = seconds;
        worker.submit(() -> {
            try {
                Maintenance.gI().startSeconds(sec, false, 0);
            } catch (Exception ex) {
                log("[ERROR] Maintenance after: " + ex.getMessage());
            }
        });
    }

    private void doRestartWithDelay(int delaySeconds) {
        if (delaySeconds < 0) delaySeconds = 0;
        int choice = JOptionPane.showConfirmDialog(frame,
                "Restart server sẽ kick toàn bộ người chơi, lưu dữ liệu và relaunch jar. Delay relaunch: "
                        + delaySeconds + " giây. Tiếp tục?",
                "Xác nhận", JOptionPane.YES_NO_OPTION);
        if (choice != JOptionPane.YES_OPTION) return;
        final int ds = delaySeconds;
        worker.submit(() -> {
            try {
                ServerManager.gI().shutdown(true, ds);
            } catch (Exception ex) {
                log("[ERROR] Restart: " + ex.getMessage());
            }
        });
    }

    private void doReloadRuntimeDatabase() {
        int choice = JOptionPane.showConfirmDialog(frame,
                "Tải lại SQL runtime sẽ nạp lại item/giftcode/shop/notify/ký gửi mà không restart server.\n"
                        + "Map/mob/npc/task lõi sẽ không bị đụng tới. Tiếp tục?",
                "Xác nhận hot-reload SQL", JOptionPane.YES_NO_OPTION);
        if (choice != JOptionPane.YES_OPTION) {
            return;
        }

        final boolean syncOnlinePlayers = cbReloadSyncOnlinePlayers.isSelected();
        setReloadSummary("Đang tải lại dữ liệu SQL runtime...");
        worker.submit(() -> {
            log("[ReloadDB] Start hot-reload runtime data | sync_online=" + syncOnlinePlayers);
            Manager.RuntimeReloadReport report = Manager.gI().reloadRuntimeDatabase(syncOnlinePlayers);
            log(report.toMultilineString());
            SwingUtilities.invokeLater(() -> {
                refreshOptionEntriesFromManager();
                refreshPlayers();
                setReloadSummary(report.success
                        ? "OK | item=" + report.itemTemplateCount + " | giftcode=" + report.giftCodeCount + " | " + report.durationMs + "ms"
                        : "Thất bại | xem tab Logs để biết chi tiết");
                JOptionPane.showMessageDialog(frame,
                        report.toMultilineString(),
                        report.success ? "Tải lại SQL thành công" : "Tải lại SQL thất bại",
                        report.success ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.ERROR_MESSAGE);
            });
        });
    }

    private void setReloadSummary(String text) {
        lblReloadSummary.setText(text == null ? "" : text);
        lblReloadSummary.setForeground(new Color(34, 90, 170));
    }

    // FIX(UI): khi hot-reload DB, combobox option trong panel admin cũng cần cập nhật lại ngay.
    private void refreshOptionEntriesFromManager() {
        optionEntriesAll.clear();
        optionEntriesAll.addAll(loadOptionEntriesAll());
        DefaultComboBoxModel<OptionEntry> model = new DefaultComboBoxModel<>();
        for (OptionEntry entry : optionEntriesAll) {
            model.addElement(entry);
        }
        cbOption.setModel(model);
        refreshGiftCodeCombos();
    }

    private void applyAutoConfig() {
        int hour = parseInt(tfAutoHour.getText(), AutoMaintenance.MAINT_HOUR);
        int min = parseInt(tfAutoMin.getText(), AutoMaintenance.MAINT_MIN);
        int announceMin = parseInt(tfAutoAnnounceMinutes.getText(), AutoMaintenance.ANNOUNCE_BEFORE_MINUTES);
        int announceInterval = parseInt(tfAutoAnnounceInterval.getText(), AutoMaintenance.ANNOUNCE_INTERVAL_SECONDS);
        int countdownSec = parseInt(tfAutoCountdownSeconds.getText(), AutoMaintenance.COUNTDOWN_SECONDS);

        if (hour < 0) hour = 0;
        if (hour > 23) hour = 23;
        if (min < 0) min = 0;
        if (min > 59) min = 59;
        // Cho phép 0 để tắt "cảnh báo trước"
        if (announceMin < 0) announceMin = 0;
        if (announceMin > 1440) announceMin = 1440;
        if (announceInterval < 5) announceInterval = 5;
        if (announceInterval > 300) announceInterval = 300;
        if (countdownSec < 5) countdownSec = 5;
        if (countdownSec > 3600) countdownSec = 3600;

        AutoMaintenance.MAINT_HOUR = hour;
        AutoMaintenance.MAINT_MIN = min;
        // Ép tắt chế độ interval cũ nếu còn lưu từ các bản test trước đó.
        // Auto bảo trì hằng ngày chỉ chạy khi tới đúng giờ/phút, xong sẽ chờ tới ngày hôm sau.
        AutoMaintenance.INTERVAL_MINUTES = 0;
        AutoMaintenance.ANNOUNCE_BEFORE_MINUTES = announceMin;
        AutoMaintenance.ANNOUNCE_INTERVAL_SECONDS = announceInterval;
        AutoMaintenance.COUNTDOWN_SECONDS = countdownSec;

        AutoMaintenance.rescheduleNow();
        AutoMaintenance.saveConfig();
        refreshStatusLabels();

        log(String.format("[AutoMaintenance] Config applied and saved: %02d:%02d | announce=%dm | interval=%ds | countdown=%ds",
                hour, min, announceMin, announceInterval, countdownSec));
        JOptionPane.showMessageDialog(frame, "Đã áp dụng và lưu cấu hình AutoMaintenance.");
    }

    private void doAddGold() {
        Player p = requireSelectedPlayer();
        if (p == null) return;
        long delta = parseLong(tfAddGold.getText(), 0);
        worker.submit(() -> {
            synchronized (p) {
                long next = p.inventory.gold + delta;
                if (next < 0) next = 0;
                if (next > Inventory.LIMIT_GOLD) next = Inventory.LIMIT_GOLD;
                p.inventory.gold = next;
            }
            Service.gI().sendMoney(p);
            Service.gI().sendThongBao(p, "Gold thay đổi: " + formatSigned(delta) + ". Hiện tại: " + formatNumber(p.inventory.gold));
            SwingUtilities.invokeLater(this::updateSelectedPlayerLabel);
        });
    }

    private void doAddGem() {
        Player p = requireSelectedPlayer();
        if (p == null) return;
        int delta = (int) parseLong(tfAddGem.getText(), 0);
        worker.submit(() -> {
            synchronized (p) {
                long next = (long) p.inventory.gem + (long) delta;
                if (next < 0) next = 0;
                if (next > Integer.MAX_VALUE) next = Integer.MAX_VALUE;
                p.inventory.gem = (int) next;
            }
            Service.gI().sendMoney(p);
            Service.gI().sendThongBao(p, "Gem thay đổi: " + formatSigned(delta) + ". Hiện tại: " + p.inventory.gem);
            SwingUtilities.invokeLater(this::updateSelectedPlayerLabel);
        });
    }

    private void doAddRuby() {
        Player p = requireSelectedPlayer();
        if (p == null) return;
        int delta = (int) parseLong(tfAddRuby.getText(), 0);
        worker.submit(() -> {
            synchronized (p) {
                long next = (long) p.inventory.ruby + (long) delta;
                if (next < 0) next = 0;
                if (next > Integer.MAX_VALUE) next = Integer.MAX_VALUE;
                p.inventory.ruby = (int) next;
            }
            Service.gI().sendMoney(p);
            Service.gI().sendThongBao(p, "Ruby thay đổi: " + formatSigned(delta) + ". Hiện tại: " + p.inventory.ruby);
            SwingUtilities.invokeLater(this::updateSelectedPlayerLabel);
        });
    }

    private void doAddVnd() {
        Player p = requireSelectedPlayer();
        if (p == null) return;
        int delta = (int) parseLong(tfAddVnd.getText(), 0);
        worker.submit(() -> {
            boolean ok;
            if (delta >= 0) {
                ok = PlayerDAO.addvnd(p, delta);
            } else {
                ok = PlayerDAO.subvnd(p, Math.abs(delta));
            }
            if (ok) {
                Service.gI().sendThongBao(p, "VND thay đổi: " + formatSigned(delta) + ". Hiện tại: " + p.getSession().vnd);
            } else {
                Service.gI().sendThongBao(p, "Không thể thay đổi VND (không đủ hoặc lỗi DB)");
            }
            SwingUtilities.invokeLater(this::updateSelectedPlayerLabel);
        });
    }

    private void doApplyTaskState() {
        Player p = requireSelectedPlayer();
        if (p == null) return;
        int taskId = parseInt(tfTaskMainId.getText(), -1);
        int taskIndex = parseInt(tfTaskSubIndex.getText(), 0);
        if (taskId < 0) {
            JOptionPane.showMessageDialog(frame, "Task ID không hợp lệ.");
            return;
        }
        worker.submit(() -> {
            try {
                if (p.playerTask == null) {
                    throw new IllegalStateException("Người chơi chưa có playerTask");
                }
                if (!taskExists(taskId)) {
                    throw new IllegalArgumentException("Không tồn tại task id=" + taskId);
                }
                TaskMain newTask = TaskService.gI().getTaskMainById(p, taskId);
                if (newTask == null || newTask.subTasks == null || newTask.subTasks.isEmpty()) {
                    throw new IllegalStateException("Không load được task id=" + taskId);
                }
                int nextIndex = taskIndex;
                if (nextIndex < 0) nextIndex = 0;
                if (nextIndex >= newTask.subTasks.size()) nextIndex = newTask.subTasks.size() - 1;
                newTask.index = (byte) nextIndex;
                newTask.subTasks.get(nextIndex).count = 0;
                newTask.lastTime = 0L;
                p.playerTask.taskMain = newTask;
                persistTaskState(p, taskId, nextIndex);
                TaskService.gI().sendTaskMain(p);
                TaskService.gI().sendUpdateCountSubTask(p);
                boolean autoActived = PlayerDAO.autoActivateAccountByTask(p);
                if (autoActived) {
                    Service.gI().sendThongBao(p, "Tài khoản đã tự động kích hoạt do đạt mốc nhiệm vụ 22");
                }
                Service.gI().sendThongBao(p, "Admin đã chuyển nhiệm vụ sang [" + taskId + "," + nextIndex + ",0,0]");
                log("[AdminTask] " + p.name + " -> [" + taskId + "," + nextIndex + ",0,0]" + (autoActived ? " | autoActive=1" : ""));
                SwingUtilities.invokeLater(() -> {
                    if (autoActived) {
                        cbAccountActive.setSelected(true);
                    }
                    updateSelectedPlayerLabel();
                });
            } catch (Exception ex) {
                log("[ERROR] Apply task state: " + ex.getMessage());
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(frame, "Đổi nhiệm vụ lỗi: " + ex.getMessage()));
            }
        });
    }

    private void doApplyAccountFlags() {
        Player p = requireSelectedPlayer();
        if (p == null || p.getSession() == null) return;
        final boolean active = cbAccountActive.isSelected();
        final boolean banned = cbAccountBanned.isSelected();
        worker.submit(() -> {
            try {
                LocalManager.executeUpdate("update account set active = ?, ban = ? where id = ?", active ? 1 : 0, banned ? 1 : 0, p.getSession().userId);
                p.getSession().actived = active;
                log("[AdminAccount] userId=" + p.getSession().userId + " active=" + (active ? 1 : 0) + " ban=" + (banned ? 1 : 0));
                if (banned) {
                    Service.gI().sendThongBao(p, "Tài khoản đã bị khóa bởi admin.");
                    Client.gI().kickSession(p.getSession());
                } else {
                    Service.gI().sendThongBao(p, "Tài khoản cập nhật: active=" + (active ? 1 : 0) + ", ban=0");
                }
                SwingUtilities.invokeLater(() -> {
                    lblAccountFlags.setText("SQL active=" + (active ? 1 : 0) + " | ban=" + (banned ? 1 : 0));
                    updateSelectedPlayerLabel();
                });
            } catch (Exception ex) {
                log("[ERROR] Apply account flags: " + ex.getMessage());
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(frame, "Cập nhật active/ban lỗi: " + ex.getMessage()));
            }
        });
    }

    private boolean taskExists(int taskId) {
        for (TaskMain task : Manager.TASKS) {
            if (task != null && task.id == taskId) {
                return true;
            }
        }
        return false;
    }

    private void persistTaskState(Player player, int taskId, int taskIndex) throws Exception {
        JSONArray data = new JSONArray();
        data.add(taskId);
        data.add(taskIndex);
        data.add(0);
        data.add(0);
        LocalManager.executeUpdate("update player set data_task = ? where id = ?", data.toJSONString(), player.id);
    }

    private void doGiveItem() {
        Player p = requireSelectedPlayer();
        if (p == null) return;
        ItemEntry selectedItem = resolveSelectedAdminGiveItem();
        int itemId = selectedItem != null ? selectedItem.id : parseInt(tfGiveItemId.getText(), -1);
        int qty = parseInt(tfGiveItemQty.getText(), 1);
        if (itemId < 0 || qty < 1) {
            JOptionPane.showMessageDialog(frame, "Item ID hoặc số lượng không hợp lệ.");
            return;
        }

        // snapshot option list + flags (đọc trên EDT trước khi vào worker)
        final boolean initBase = cbInitItemBaseStats.isSelected();
        final boolean overwriteParam = cbOverwriteOptionParam.isSelected();
        final List<OptionParam> customOps = new ArrayList<>();

        worker.submit(() -> {
            try {
                if (InventoryService.gI().getCountEmptyBag(p) <= 0) {
                    Service.gI().sendThongBao(p, "Hành trang đã đầy, không thể nhận vật phẩm");
                    return;
                }

                Item it = ItemService.gI().createNewItem((short) itemId);
                it.quantity = qty;

                if (initBase) {
                    try {
                        RewardService.gI().initChiSoItem(it);
                    } catch (Exception ignored) {
                    }
                }

                if (customOps != null && !customOps.isEmpty()) {
                    applyCustomOptionsToItem(it, customOps, overwriteParam);
                }

                boolean added = InventoryService.gI().addItemBag(p, it);
                if (added) {
                    InventoryService.gI().sendItemBags(p);
                    PlayerService.gI().sendInfoHpMpMoney(p);
                    Service.gI().sendThongBao(p, "Bạn nhận được vật phẩm: " + it.template.name + " x" + qty);
                } else {
                    Service.gI().sendThongBao(p, "Không thể thêm vật phẩm vào hành trang");
                }
            } catch (Exception ex) {
                log("[ERROR] Give item: " + ex.getMessage());
            }
        });
    }


    private void addAdminGiveItemFromInputs() {
        ItemEntry selectedItem = resolveSelectedAdminGiveItem();
        int itemId = selectedItem != null ? selectedItem.id : parseInt(tfGiveItemId.getText(), -1);
        int qty = parseInt(tfGiveItemQty.getText(), 1);
        if (itemId < 0 || qty < 1) {
            JOptionPane.showMessageDialog(frame, "Item ID hoặc số lượng không hợp lệ.");
            return;
        }
        String itemName = selectedItem != null ? selectedItem.name : getItemNameSafe(itemId);
        adminGiveItemTableModel.addRow(new Object[]{itemId, itemName, qty, "[]"});
        int newRow = adminGiveItemTableModel.getRowCount() - 1;
        if (newRow >= 0) {
            int viewRow = adminGiveItemTable.convertRowIndexToView(newRow);
            if (viewRow >= 0) {
                adminGiveItemTable.setRowSelectionInterval(viewRow, viewRow);
                adminGiveItemTable.scrollRectToVisible(adminGiveItemTable.getCellRect(viewRow, 0, true));
            }
        }
    }

    private void removeSelectedAdminGiveItems() {
        int[] viewRows = adminGiveItemTable.getSelectedRows();
        if (viewRows == null || viewRows.length == 0) {
            JOptionPane.showMessageDialog(frame, "Chưa chọn vật phẩm trong danh sách gửi.");
            return;
        }
        for (int i = viewRows.length - 1; i >= 0; i--) {
            int row = adminGiveItemTable.convertRowIndexToModel(viewRows[i]);
            if (row >= 0 && row < adminGiveItemTableModel.getRowCount()) {
                adminGiveItemTableModel.removeRow(row);
            }
        }
    }

    private JSONArray collectAdminGiveOptionsJson() {
        JSONArray arr = new JSONArray();
        for (OptionParam op : collectOptionsFromTable()) {
            JSONObject jo = new JSONObject();
            jo.put("id", op.id);
            jo.put("param", op.param);
            arr.add(jo);
        }
        return arr;
    }

    private JSONArray parseAdminGiveOptionsJson(Object optObj) {
        JSONArray options = new JSONArray();
        if (optObj == null) return options;
        String text = String.valueOf(optObj).trim();
        if (text.isEmpty()) return options;
        Object parsed = org.json.simple.JSONValue.parse(text);
        if (parsed instanceof JSONArray) {
            options = (JSONArray) parsed;
        }
        return options;
    }

    private List<OptionParam> parseAdminGiveOptionParams(Object optObj) {
        List<OptionParam> out = new ArrayList<>();
        JSONArray options = parseAdminGiveOptionsJson(optObj);
        for (Object obj : options) {
            if (!(obj instanceof JSONObject)) continue;
            JSONObject jo = (JSONObject) obj;
            int id = parseInt(String.valueOf(jo.get("id")), -1);
            int param = parseInt(String.valueOf(jo.get("param")), 0);
            if (id >= 0) {
                out.add(new OptionParam(id, param));
            }
        }
        return out;
    }

    private void loadSelectedAdminGiveItemOptionsToEditor() {
        int[] viewRows = adminGiveItemTable.getSelectedRows();
        if (viewRows == null || viewRows.length != 1) {
            JOptionPane.showMessageDialog(frame, "Hãy chọn đúng 1 vật phẩm để nạp option riêng.");
            return;
        }
        int row = adminGiveItemTable.convertRowIndexToModel(viewRows[0]);
        if (row < 0 || row >= adminGiveItemTableModel.getRowCount()) return;
        JSONArray options = parseAdminGiveOptionsJson(adminGiveItemTableModel.getValueAt(row, 3));
        optionTableModel.setRowCount(0);
        for (Object obj : options) {
            if (!(obj instanceof JSONObject)) continue;
            JSONObject jo = (JSONObject) obj;
            int id = parseInt(String.valueOf(jo.get("id")), -1);
            int param = parseInt(String.valueOf(jo.get("param")), 0);
            if (id >= 0) {
                int optionRow = findOptionRowById(id);
                if (optionRow >= 0) {
                    optionTableModel.setValueAt(id, optionRow, 0);
                    optionTableModel.setValueAt(getOptionNameSafe(id), optionRow, 1);
                    optionTableModel.setValueAt(param, optionRow, 2);
                } else {
                    optionTableModel.addRow(new Object[]{id, getOptionNameSafe(id), param});
                }
            }
        }
    }

    private void applyAdminGiveOptionsToSelectedItems() {
        int[] viewRows = adminGiveItemTable.getSelectedRows();
        if (viewRows == null || viewRows.length == 0) {
            JOptionPane.showMessageDialog(frame, "Chưa chọn vật phẩm trong danh sách gửi.");
            return;
        }
        String json = collectAdminGiveOptionsJson().toJSONString();
        for (int viewRow : viewRows) {
            int row = adminGiveItemTable.convertRowIndexToModel(viewRow);
            if (row >= 0 && row < adminGiveItemTableModel.getRowCount()) {
                adminGiveItemTableModel.setValueAt(json, row, 3);
            }
        }
    }

    private void applyAdminGiveOptionsToAllItems() {
        if (adminGiveItemTableModel.getRowCount() <= 0) {
            JOptionPane.showMessageDialog(frame, "Danh sách gửi chưa có vật phẩm nào.");
            return;
        }
        String json = collectAdminGiveOptionsJson().toJSONString();
        for (int row = 0; row < adminGiveItemTableModel.getRowCount(); row++) {
            adminGiveItemTableModel.setValueAt(json, row, 3);
        }
    }

    private void clearAdminGiveOptionsForSelectedItems() {
        int[] viewRows = adminGiveItemTable.getSelectedRows();
        if (viewRows == null || viewRows.length == 0) {
            JOptionPane.showMessageDialog(frame, "Chưa chọn vật phẩm trong danh sách gửi.");
            return;
        }
        for (int viewRow : viewRows) {
            int row = adminGiveItemTable.convertRowIndexToModel(viewRow);
            if (row >= 0 && row < adminGiveItemTableModel.getRowCount()) {
                adminGiveItemTableModel.setValueAt("[]", row, 3);
            }
        }
    }

    private void doGiveAllItems() {
        Player p = requireSelectedPlayer();
        if (p == null) return;
        if (adminGiveItemTableModel.getRowCount() <= 0) {
            JOptionPane.showMessageDialog(frame, "Danh sách gửi chưa có vật phẩm nào.");
            return;
        }

        final boolean initBase = cbInitItemBaseStats.isSelected();
        final boolean overwriteParam = cbOverwriteOptionParam.isSelected();
        final List<AdminGiveItemDraft> drafts = new ArrayList<>();
        for (int i = 0; i < adminGiveItemTableModel.getRowCount(); i++) {
            int itemId = parseInt(String.valueOf(adminGiveItemTableModel.getValueAt(i, 0)), -1);
            int qty = parseInt(String.valueOf(adminGiveItemTableModel.getValueAt(i, 2)), 0);
            Object optObj = adminGiveItemTableModel.getValueAt(i, 3);
            if (itemId < 0 || qty < 1) {
                JOptionPane.showMessageDialog(frame, "Dòng vật phẩm không hợp lệ ở dòng " + (i + 1));
                return;
            }
            drafts.add(new AdminGiveItemDraft(itemId, qty, parseAdminGiveOptionParams(optObj)));
        }

        worker.submit(() -> {
            try {
                int requiredSlots = drafts.size();
                int emptySlots = InventoryService.gI().getCountEmptyBag(p);
                if (emptySlots < requiredSlots) {
                    Service.gI().sendThongBao(p, "Hành trang cần ít nhất " + requiredSlots + " ô trống để nhận đủ vật phẩm admin gửi");
                    SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(frame,
                            "Người chơi không đủ ô trống. Cần " + requiredSlots + " ô, hiện có " + emptySlots + " ô."));
                    return;
                }

                int addedCount = 0;
                StringBuilder summary = new StringBuilder();
                for (AdminGiveItemDraft draft : drafts) {
                    Item it = ItemService.gI().createNewItem((short) draft.itemId);
                    if (it == null || it.template == null) {
                        log("[WARN] Admin give item skipped invalid itemId=" + draft.itemId);
                        continue;
                    }
                    it.quantity = draft.quantity;
                    if (initBase) {
                        try {
                            RewardService.gI().initChiSoItem(it);
                        } catch (Exception ignored) {
                        }
                    }
                    if (draft.options != null && !draft.options.isEmpty()) {
                        applyCustomOptionsToItem(it, draft.options, overwriteParam);
                    }
                    boolean added = InventoryService.gI().addItemBag(p, it);
                    if (added) {
                        addedCount++;
                        if (summary.length() < 220) {
                            if (summary.length() > 0) summary.append(", ");
                            summary.append(it.template.name).append(" x").append(draft.quantity);
                        }
                    } else {
                        log("[WARN] Admin give item failed: player=" + p.name + " itemId=" + draft.itemId);
                    }
                }

                InventoryService.gI().sendItemBags(p);
                PlayerService.gI().sendInfoHpMpMoney(p);
                String msg = "Admin gửi " + addedCount + "/" + drafts.size() + " vật phẩm";
                if (summary.length() > 0) {
                    msg += ": " + summary;
                }
                Service.gI().sendThongBao(p, msg);
                log("[AdminGiveItems] " + p.name + " received " + addedCount + "/" + drafts.size() + " items");
            } catch (Exception ex) {
                log("[ERROR] Give all items: " + ex.getMessage());
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(frame, "Gửi vật phẩm lỗi: " + ex.getMessage()));
            }
        });
    }

    private static final class AdminGiveItemDraft {
        final int itemId;
        final int quantity;
        final List<OptionParam> options;
        AdminGiveItemDraft(int itemId, int quantity, List<OptionParam> options) {
            this.itemId = itemId;
            this.quantity = quantity;
            this.options = options;
        }
    }

    private void installAdminGiveItemPickerHooks() {
        try {
            tfGiveItemId.getDocument().addDocumentListener(new DocumentListener() {
                @Override public void insertUpdate(DocumentEvent e) { SwingUtilities.invokeLater(() -> updateAdminGiveItemPreview(null)); }
                @Override public void removeUpdate(DocumentEvent e) { SwingUtilities.invokeLater(() -> updateAdminGiveItemPreview(null)); }
                @Override public void changedUpdate(DocumentEvent e) { SwingUtilities.invokeLater(() -> updateAdminGiveItemPreview(null)); }
            });
            tfAdminGiveItemSearch.getDocument().addDocumentListener(new DocumentListener() {
                @Override public void insertUpdate(DocumentEvent e) { refreshAdminGiveItemCombo(""); }
                @Override public void removeUpdate(DocumentEvent e) { refreshAdminGiveItemCombo(""); }
                @Override public void changedUpdate(DocumentEvent e) { refreshAdminGiveItemCombo(""); }
            });
            cbAdminGiveItemPicker.addActionListener(e -> {
                if (adminGiveItemComboUpdating) return;
                applySelectedAdminGiveItemFromCombo(cbAdminGiveItemPicker.getSelectedItem(), true);
            });
            cbAdminGiveItemPicker.addItemListener(e -> {
                if (adminGiveItemComboUpdating || e.getStateChange() != java.awt.event.ItemEvent.SELECTED) return;
                applySelectedAdminGiveItemFromCombo(e.getItem(), true);
            });
            cbAdminGiveItemPicker.addPopupMenuListener(new javax.swing.event.PopupMenuListener() {
                @Override public void popupMenuWillBecomeVisible(javax.swing.event.PopupMenuEvent e) {}
                @Override public void popupMenuCanceled(javax.swing.event.PopupMenuEvent e) {}
                @Override public void popupMenuWillBecomeInvisible(javax.swing.event.PopupMenuEvent e) {
                    SwingUtilities.invokeLater(() -> applySelectedAdminGiveItemFromCombo(cbAdminGiveItemPicker.getSelectedItem(), true));
                }
            });
            if (cbAdminGiveItemPicker.isEditable()) {
                Component ed = cbAdminGiveItemPicker.getEditor().getEditorComponent();
                if (ed instanceof JTextField) {
                    JTextField editor = (JTextField) ed;
                    editor.setToolTipText("Gõ ID hoặc tên vật phẩm từ SQL item_template để lọc nhanh.");
                    editor.getDocument().addDocumentListener(new DocumentListener() {
                        @Override public void insertUpdate(DocumentEvent e) { refreshAdminGiveItemCombo(editor.getText()); }
                        @Override public void removeUpdate(DocumentEvent e) { refreshAdminGiveItemCombo(editor.getText()); }
                        @Override public void changedUpdate(DocumentEvent e) { refreshAdminGiveItemCombo(editor.getText()); }
                    });
                    editor.addKeyListener(new java.awt.event.KeyAdapter() {
                        @Override public void keyReleased(java.awt.event.KeyEvent e) {
                            if (e.getKeyCode() == java.awt.event.KeyEvent.VK_ENTER) {
                                applySelectedAdminGiveItemFromCombo(cbAdminGiveItemPicker.getSelectedItem(), true);
                            }
                        }
                    });
                    editor.addFocusListener(new java.awt.event.FocusAdapter() {
                        @Override public void focusLost(java.awt.event.FocusEvent e) {
                            applySelectedAdminGiveItemFromCombo(cbAdminGiveItemPicker.getSelectedItem(), true);
                        }
                    });
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void applySelectedAdminGiveItemFromCombo(Object selected, boolean syncEditor) {
        ItemEntry entry = null;
        if (selected instanceof ItemEntry) {
            entry = (ItemEntry) selected;
        } else if (selected != null) {
            entry = findAdminGiveItemEntryByText(String.valueOf(selected));
        }
        if (entry == null) {
            try {
                Component ed = cbAdminGiveItemPicker.getEditor().getEditorComponent();
                if (ed instanceof JTextField) {
                    entry = findAdminGiveItemEntryByText(((JTextField) ed).getText());
                }
            } catch (Exception ignored) {
            }
        }
        if (entry == null) {
            return;
        }
        lastSelectedAdminGiveItem = entry;
        tfGiveItemId.setText(String.valueOf(entry.id));
        updateAdminGiveItemPreview(entry);
        if (syncEditor && cbAdminGiveItemPicker.isEditable()) {
            boolean oldUpdating = adminGiveItemComboUpdating;
            adminGiveItemComboUpdating = true;
            try {
                cbAdminGiveItemPicker.setSelectedItem(entry);
                Component ed = cbAdminGiveItemPicker.getEditor().getEditorComponent();
                if (ed instanceof JTextField) {
                    ((JTextField) ed).setText(entry.toString());
                }
            } catch (Exception ignored) {
            } finally {
                adminGiveItemComboUpdating = oldUpdating;
            }
        }
    }

    private void refreshAdminGiveItemCombo(String typedText) {
        if (adminGiveItemComboUpdating) return;
        adminGiveItemComboUpdating = true;
        try {
            String search = tfAdminGiveItemSearch == null || tfAdminGiveItemSearch.getText() == null
                    ? "" : tfAdminGiveItemSearch.getText().trim().toLowerCase();
            String typed = typedText == null ? "" : typedText.trim().toLowerCase();
            DefaultComboBoxModel<ItemEntry> model = new DefaultComboBoxModel<>();
            int limit = 250;
            for (ItemEntry entry : shopItemEntriesAll) {
                if (entry == null) continue;
                if (!search.isEmpty() && !entry.searchKey.contains(search)) continue;
                if (!typed.isEmpty() && !entry.searchKey.contains(typed)) continue;
                model.addElement(entry);
                if (--limit == 0) break;
            }
            cbAdminGiveItemPicker.setModel(model);
            cbAdminGiveItemPicker.setSelectedItem(null);
            Component ed = cbAdminGiveItemPicker.getEditor().getEditorComponent();
            if (ed instanceof JTextField) {
                ((JTextField) ed).setText(typedText == null ? "" : typedText);
            }
            ItemEntry exactItem = findAdminGiveItemEntryByText(!typed.isEmpty() ? typedText : search);
            if (exactItem != null && (String.valueOf(exactItem.id).equals(typed) || String.valueOf(exactItem.id).equals(search))) {
                lastSelectedAdminGiveItem = exactItem;
                tfGiveItemId.setText(String.valueOf(exactItem.id));
                updateAdminGiveItemPreview(exactItem);
            }
            if ((!search.isEmpty() || !typed.isEmpty()) && model.getSize() > 0 && cbAdminGiveItemPicker.isShowing()) {
                cbAdminGiveItemPicker.setPopupVisible(true);
            }
        } catch (Exception ignored) {
        } finally {
            adminGiveItemComboUpdating = false;
        }
    }

    private ItemEntry resolveSelectedAdminGiveItem() {
        String editorText = null;
        try {
            Component ed = cbAdminGiveItemPicker.getEditor().getEditorComponent();
            if (ed instanceof JTextField) {
                editorText = ((JTextField) ed).getText();
            }
        } catch (Exception ignored) {
        }
        ItemEntry byText = findAdminGiveItemEntryByText(editorText);
        if (byText != null) {
            lastSelectedAdminGiveItem = byText;
            tfGiveItemId.setText(String.valueOf(byText.id));
            updateAdminGiveItemPreview(byText);
            return byText;
        }
        Object selected = cbAdminGiveItemPicker.getSelectedItem();
        if (selected instanceof ItemEntry) {
            lastSelectedAdminGiveItem = (ItemEntry) selected;
            tfGiveItemId.setText(String.valueOf(lastSelectedAdminGiveItem.id));
            updateAdminGiveItemPreview(lastSelectedAdminGiveItem);
            return lastSelectedAdminGiveItem;
        }
        if (selected != null) {
            byText = findAdminGiveItemEntryByText(String.valueOf(selected));
            if (byText != null) {
                lastSelectedAdminGiveItem = byText;
                tfGiveItemId.setText(String.valueOf(byText.id));
                return byText;
            }
        }
        int itemId = parseInt(tfGiveItemId.getText(), -1);
        if (itemId >= 0) {
            return findShopItemEntryById(itemId);
        }
        return null;
    }

    private ItemEntry findAdminGiveItemEntryByText(String raw) {
        return findShopItemEntryByText(raw);
    }

    // ------------------------- giftcode quick creator helpers -------------------------

    private volatile boolean giftCodeItemComboUpdating = false;
    private volatile boolean giftCodeOptionComboUpdating = false;

    private void installGiftCodeComboHooks() {
        try {
            cbGiftCodeItemType.addActionListener(e -> refreshGiftCodeItemCombo());
            tfGiftCodeItemSearch.getDocument().addDocumentListener(new DocumentListener() {
                @Override public void insertUpdate(DocumentEvent e) { refreshGiftCodeItemCombo(); }
                @Override public void removeUpdate(DocumentEvent e) { refreshGiftCodeItemCombo(); }
                @Override public void changedUpdate(DocumentEvent e) { refreshGiftCodeItemCombo(); }
            });
            cbGiftCodeItem.addActionListener(e -> {
                if (giftCodeItemComboUpdating) return;
                Object sel = cbGiftCodeItem.getSelectedItem();
                if (sel instanceof ItemEntry) {
                    lastSelectedGiftCodeItem = (ItemEntry) sel;
                    updateGiftCodeItemPreview(lastSelectedGiftCodeItem);
                    lblGiftCodeStatus.setText("Đã chọn vật phẩm SQL: " + lastSelectedGiftCodeItem.toString());
                    lblGiftCodeStatus.setForeground(new Color(34, 90, 170));
                }
            });
            if (cbGiftCodeItem.isEditable()) {
                Component ed = cbGiftCodeItem.getEditor().getEditorComponent();
                if (ed instanceof JTextField) {
                    JTextField editor = (JTextField) ed;
                    editor.setToolTipText("Gõ chữ cái/tên/id để lọc nhanh vật phẩm từ SQL item_template.");
                    editor.getDocument().addDocumentListener(new DocumentListener() {
                        @Override public void insertUpdate(DocumentEvent e) { handleGiftCodeItemEditorChanged(editor); }
                        @Override public void removeUpdate(DocumentEvent e) { handleGiftCodeItemEditorChanged(editor); }
                        @Override public void changedUpdate(DocumentEvent e) { handleGiftCodeItemEditorChanged(editor); }
                    });
                }
            }
            cbGiftCodeOption.addActionListener(e -> {
                if (giftCodeOptionComboUpdating) return;
                Object sel = cbGiftCodeOption.getSelectedItem();
                if (sel instanceof OptionEntry) {
                    tfGiftCodeOptionId.setText(String.valueOf(((OptionEntry) sel).id));
                }
            });
            if (cbGiftCodeOption.isEditable()) {
                Component ed = cbGiftCodeOption.getEditor().getEditorComponent();
                if (ed instanceof JTextField) {
                    JTextField editor = (JTextField) ed;
                    editor.getDocument().addDocumentListener(new DocumentListener() {
                        @Override public void insertUpdate(DocumentEvent e) { refilterGiftCodeOptionCombo(editor.getText()); }
                        @Override public void removeUpdate(DocumentEvent e) { refilterGiftCodeOptionCombo(editor.getText()); }
                        @Override public void changedUpdate(DocumentEvent e) { refilterGiftCodeOptionCombo(editor.getText()); }
                    });
                }
            }
        } catch (Exception ignored) {
        }
    }

    private JPanel buildGiftCodeOptionCatalogPanel() {
        JPanel root = new JPanel(new BorderLayout(6, 6));
        root.setBorder(BorderFactory.createTitledBorder("Kho option (optionCatalog.txt)"));

        DefaultListModel<CatalogEntry> allModel = new DefaultListModel<>();
        DefaultListModel<CatalogEntry> pickedModel = new DefaultListModel<>();
        JList<CatalogEntry> allList = new JList<>(allModel);
        JList<CatalogEntry> pickedList = new JList<>(pickedModel);
        allList.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        pickedList.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        allList.setVisibleRowCount(10);
        pickedList.setVisibleRowCount(10);

        JTextField search = new JTextField("", 14);
        JTextArea importArea = new JTextArea(8, 26);
        importArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        importArea.setLineWrap(true);
        importArea.setWrapStyleWord(true);
        importArea.setText(exportOptionCatalogToText());

        Runnable refresh = () -> fillGiftOptionCatalogModel(allModel, search.getText());
        refresh.run();

        JPanel pick = new JPanel(new BorderLayout(6, 6));
        JPanel searchRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        JButton btnReload = new JButton("Reload");
        searchRow.add(new JLabel("Tìm ID/Tên:"));
        searchRow.add(search);
        searchRow.add(btnReload);
        pick.add(searchRow, BorderLayout.NORTH);

        JScrollPane spAll = new JScrollPane(allList);
        spAll.setBorder(BorderFactory.createTitledBorder("Danh sách option"));
        spAll.setPreferredSize(new Dimension(180, 170));

        JScrollPane spPicked = new JScrollPane(pickedList);
        spPicked.setBorder(BorderFactory.createTitledBorder("Đã chọn"));
        spPicked.setPreferredSize(new Dimension(180, 170));

        JPanel btnCol = new JPanel(new GridLayout(0, 1, 4, 4));
        JButton btnAdd = new JButton(">>");
        JButton btnRemove = new JButton("Xóa chọn");
        JButton btnClear = new JButton("Xóa hết");
        JButton btnToTable = new JButton("Thêm vào bảng");
        btnCol.add(btnAdd);
        btnCol.add(btnRemove);
        btnCol.add(btnClear);
        btnCol.add(btnToTable);

        JPanel center = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(0, 0, 0, 0);
        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0.5; gbc.weighty = 1; gbc.fill = GridBagConstraints.BOTH;
        center.add(spAll, gbc);
        gbc.gridx = 1; gbc.gridy = 0; gbc.weightx = 0; gbc.weighty = 1; gbc.fill = GridBagConstraints.VERTICAL;
        gbc.insets = new Insets(0, 6, 0, 6);
        center.add(btnCol, gbc);
        gbc.gridx = 2; gbc.gridy = 0; gbc.weightx = 0.5; gbc.weighty = 1; gbc.fill = GridBagConstraints.BOTH;
        gbc.insets = new Insets(0, 0, 0, 0);
        center.add(spPicked, gbc);
        pick.add(center, BorderLayout.CENTER);


        JPanel imp = new JPanel(new BorderLayout(6, 6));
        JPanel impTop = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        JButton btnLoadFile = new JButton("Nạp file");
        JButton btnImport = new JButton("Import/Update");
        JButton btnSave = new JButton("Lưu file");
        JButton btnFillFromDb = new JButton("Fill từ DB");
        impTop.add(btnLoadFile);
        impTop.add(btnImport);
        impTop.add(btnSave);
        impTop.add(btnFillFromDb);
        imp.add(impTop, BorderLayout.NORTH);
        imp.add(new JScrollPane(importArea), BorderLayout.CENTER);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Chọn nhanh", pick);
        tabs.addTab("Nhập/Import", imp);
        root.add(tabs, BorderLayout.CENTER);

        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { refresh.run(); }
            @Override public void removeUpdate(DocumentEvent e) { refresh.run(); }
            @Override public void changedUpdate(DocumentEvent e) { refresh.run(); }
        });

        btnReload.addActionListener(e -> {
            loadOptionCatalogFromFile();
            if (optionCatalog.isEmpty()) {
                for (OptionEntry oe : optionEntriesAll) {
                    if (oe != null) optionCatalog.put(oe.id, oe.name != null ? oe.name : "");
                }
                saveOptionCatalogToFile();
            }
            importArea.setText(exportOptionCatalogToText());
            taCatalogImport.setText(exportOptionCatalogToText());
            refresh.run();
        });
        btnAdd.addActionListener(e -> addSelectedGiftCatalog(allList, pickedModel));
        btnRemove.addActionListener(e -> removeSelectedGiftCatalog(pickedList, pickedModel));
        btnClear.addActionListener(e -> pickedModel.clear());
        btnToTable.addActionListener(e -> addGiftCatalogModelToOptionTable(pickedModel));

        allList.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) {
                    addSelectedGiftCatalog(allList, pickedModel);
                }
            }
        });
        allList.addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            CatalogEntry ce = allList.getSelectedValue();
            if (ce == null) return;
            tfGiftCodeOptionId.setText(String.valueOf(ce.id));
            syncGiftCodeOptionCombo(ce.id);
        });

        btnLoadFile.addActionListener(e -> {
            try {
                Path p = getOptionCatalogPath();
                if (Files.exists(p)) {
                    importArea.setText(new String(Files.readAllBytes(p), StandardCharsets.UTF_8));
                } else {
                    JOptionPane.showMessageDialog(frame, "Không tìm thấy " + p.toAbsolutePath());
                }
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(frame, "Lỗi nạp file: " + ex.getMessage());
            }
        });
        btnImport.addActionListener(e -> {
            try {
                String content = importArea.getText();
                int changed = 0;
                if (content != null && !content.trim().isEmpty()) {
                    String[] lines = content.split("\\R");
                    for (String raw : lines) {
                        CatalogEntry ce = parseCatalogLine(raw);
                        if (ce == null) continue;
                        optionCatalog.put(ce.id, ce.name);
                        changed++;
                    }
                    saveOptionCatalogToFile();
                    taCatalogImport.setText(exportOptionCatalogToText());
                    refresh.run();
                }
                JOptionPane.showMessageDialog(frame, "Đã import/update " + changed + " dòng.");
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(frame, "Lỗi import: " + ex.getMessage());
            }
        });
        btnSave.addActionListener(e -> {
            saveOptionCatalogToFile();
            importArea.setText(exportOptionCatalogToText());
            JOptionPane.showMessageDialog(frame, "Đã lưu: " + getOptionCatalogPath().toAbsolutePath());
        });
        btnFillFromDb.addActionListener(e -> {
            optionCatalog.clear();
            for (OptionEntry oe : optionEntriesAll) {
                if (oe != null) optionCatalog.put(oe.id, oe.name != null ? oe.name : "");
            }
            saveOptionCatalogToFile();
            importArea.setText(exportOptionCatalogToText());
            taCatalogImport.setText(exportOptionCatalogToText());
            refresh.run();
            JOptionPane.showMessageDialog(frame, "Đã fill từ DB templates và lưu optionCatalog.txt");
        });
        return root;
    }

    private void fillGiftOptionCatalogModel(DefaultListModel<CatalogEntry> model, String queryRaw) {
        String q = queryRaw == null ? "" : queryRaw.trim().toLowerCase();
        model.clear();
        for (Map.Entry<Integer, String> e : optionCatalog.entrySet()) {
            int id = e.getKey();
            String name = e.getValue() == null ? "" : e.getValue();
            if (q.isEmpty() || String.valueOf(id).contains(q) || name.toLowerCase().contains(q)) {
                model.addElement(new CatalogEntry(id, name));
            }
        }
    }

    private void addSelectedGiftCatalog(JList<CatalogEntry> source, DefaultListModel<CatalogEntry> target) {
        List<CatalogEntry> selected = source.getSelectedValuesList();
        if (selected == null || selected.isEmpty()) return;
        Set<Integer> exists = new HashSet<>();
        for (int i = 0; i < target.size(); i++) {
            exists.add(target.get(i).id);
        }
        for (CatalogEntry ce : selected) {
            if (ce != null && !exists.contains(ce.id)) {
                target.addElement(ce);
                exists.add(ce.id);
            }
        }
    }

    private void removeSelectedGiftCatalog(JList<CatalogEntry> list, DefaultListModel<CatalogEntry> model) {
        List<CatalogEntry> selected = list.getSelectedValuesList();
        if (selected == null || selected.isEmpty()) return;
        for (CatalogEntry ce : selected) {
            model.removeElement(ce);
        }
    }

    private void addGiftCatalogModelToOptionTable(DefaultListModel<CatalogEntry> model) {
        if (model.isEmpty()) {
            JOptionPane.showMessageDialog(frame, "Chưa chọn option nào ở kho option.");
            return;
        }
        int defaultParam = parseInt(tfGiftCodeOptionParam.getText(), 0);
        for (int i = 0; i < model.size(); i++) {
            CatalogEntry ce = model.get(i);
            if (ce == null) continue;
            addOrUpdateGiftCodeOptionRow(ce.id, ce.name, defaultParam);
        }
    }

    private void syncGiftCodeOptionCombo(int optionId) {
        for (int i = 0; i < cbGiftCodeOption.getItemCount(); i++) {
            OptionEntry oe = cbGiftCodeOption.getItemAt(i);
            if (oe != null && oe.id == optionId) {
                cbGiftCodeOption.setSelectedIndex(i);
                return;
            }
        }
    }

    private void handleGiftCodeItemEditorChanged(JTextField editor) {
        String text = editor == null ? "" : editor.getText();
        if (text != null) {
            String trimmed = text.trim();
            if (trimmed.contains(" - ") || trimmed.contains("| type=")) {
                ItemEntry exact = findGiftCodeItemEntryByText(trimmed);
                if (exact != null) {
                    lastSelectedGiftCodeItem = exact;
                    updateGiftCodeItemPreview(exact);
                    return;
                }
            }
        }
        refilterGiftCodeItemCombo(text);
    }

    private void refreshGiftCodeCombos() {
        if (giftCodeItemEntriesAll.isEmpty()) {
            reloadGiftCodeItemsFromSql(false);
        } else {
            refreshGiftCodeItemCombo();
        }
        DefaultComboBoxModel<OptionEntry> optModel = new DefaultComboBoxModel<>();
        for (OptionEntry entry : optionEntriesAll) {
            optModel.addElement(entry);
        }
        cbGiftCodeOption.setModel(optModel);
    }

    private void reloadGiftCodeItemsFromSql(boolean showMessage) {
        try {
            List<ItemEntry> rows = loadGiftCodeItemEntriesFromSql();
            giftCodeItemEntriesAll.clear();
            giftCodeItemEntriesAll.addAll(rows);
            refreshGiftCodeItemCombo();
            if (showMessage) {
                lblGiftCodeStatus.setText("Đã tải " + rows.size() + " vật phẩm từ SQL item_template.");
                lblGiftCodeStatus.setForeground(new Color(34, 90, 170));
            }
        } catch (Exception ex) {
            log("[ERROR] Load SQL item_template for giftcode: " + ex.getMessage());
            if (showMessage) {
                JOptionPane.showMessageDialog(frame,
                        "Tải item_template từ SQL lỗi: " + ex.getMessage(),
                        "Lỗi", JOptionPane.ERROR_MESSAGE);
            }
            // Fallback để UI vẫn dùng được nếu DB chưa sẵn sàng lúc mở panel.
            if (giftCodeItemEntriesAll.isEmpty()) {
                giftCodeItemEntriesAll.addAll(loadGiftCodeItemEntriesFromRuntime());
                refreshGiftCodeItemCombo();
            }
        }
    }

    private List<ItemEntry> loadGiftCodeItemEntriesFromSql() throws Exception {
        List<ItemEntry> out = new ArrayList<>();
        String sql = "SELECT id, TYPE, gender, NAME, icon_id FROM item_template ORDER BY id ASC";
        try (Connection con = LocalManager.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                out.add(new ItemEntry(
                        rs.getInt("id"),
                        rs.getString("NAME"),
                        rs.getInt("TYPE"),
                        rs.getInt("gender"),
                        rs.getInt("icon_id")));
            }
        }
        return out;
    }

    private List<ItemEntry> loadGiftCodeItemEntriesFromRuntime() {
        List<ItemEntry> out = new ArrayList<>();
        try {
            for (ItemTemplate item : Manager.ITEM_TEMPLATES) {
                if (item == null) continue;
                out.add(new ItemEntry(item.id, item.name, item.type, item.gender, item.iconID));
            }
        } catch (Exception ignored) {
        }
        out.sort((a, b) -> Integer.compare(a.id, b.id));
        return out;
    }

    private void refreshGiftCodeItemCombo() {
        refilterGiftCodeItemCombo("");
    }

    private void refilterGiftCodeItemCombo(String typedText) {
        if (giftCodeItemComboUpdating) return;
        giftCodeItemComboUpdating = true;
        try {
            String searchText = tfGiftCodeItemSearch == null || tfGiftCodeItemSearch.getText() == null
                    ? "" : tfGiftCodeItemSearch.getText().trim().toLowerCase();
            String typed = typedText == null ? "" : typedText.trim().toLowerCase();
            int selectedType = getSelectedGiftCodeItemType();
            DefaultComboBoxModel<ItemEntry> model = new DefaultComboBoxModel<>();
            for (ItemEntry entry : giftCodeItemEntriesAll) {
                if (entry == null) continue;
                if (selectedType >= 0 && entry.type != selectedType) continue;
                if (!searchText.isEmpty() && !entry.searchKey.contains(searchText)) continue;
                if (!typed.isEmpty() && !entry.searchKey.contains(typed)) continue;
                model.addElement(entry);
            }
            cbGiftCodeItem.setModel(model);
            cbGiftCodeItem.setSelectedItem(null);
            Component ed = cbGiftCodeItem.getEditor().getEditorComponent();
            if (ed instanceof JTextField) {
                ((JTextField) ed).setText(typedText == null ? "" : typedText);
            }
            if ((!searchText.isEmpty() || !typed.isEmpty()) && model.getSize() > 0 && cbGiftCodeItem.isShowing()) {
                cbGiftCodeItem.setPopupVisible(true);
            }
        } catch (Exception ignored) {
        } finally {
            giftCodeItemComboUpdating = false;
        }
    }

    private int getSelectedGiftCodeItemType() {
        int idx = cbGiftCodeItemType != null ? cbGiftCodeItemType.getSelectedIndex() : 0;
        if (idx <= 0) return -1;
        return idx - 1;
    }

    private void refilterGiftCodeOptionCombo(String raw) {
        if (giftCodeOptionComboUpdating) return;
        giftCodeOptionComboUpdating = true;
        try {
            String text = raw == null ? "" : raw;
            String f = text.trim().toLowerCase();
            DefaultComboBoxModel<OptionEntry> model = new DefaultComboBoxModel<>();
            int limit = 120;
            for (OptionEntry e : optionEntriesAll) {
                if (f.isEmpty() || e.searchKey.contains(f)) {
                    model.addElement(e);
                    if (--limit == 0) break;
                }
            }
            cbGiftCodeOption.setModel(model);
            cbGiftCodeOption.setSelectedItem(null);
            Component ed = cbGiftCodeOption.getEditor().getEditorComponent();
            if (ed instanceof JTextField) {
                ((JTextField) ed).setText(text);
            }
            if (!f.isEmpty() && model.getSize() > 0) {
                cbGiftCodeOption.setPopupVisible(true);
            }
        } catch (Exception ignored) {
        } finally {
            giftCodeOptionComboUpdating = false;
        }
    }

    private void addOrUpdateGiftCodeOptionFromInputs() {
        int id = parseInt(tfGiftCodeOptionId.getText(), -1);
        int param = parseInt(tfGiftCodeOptionParam.getText(), 0);
        if (id < 0) {
            JOptionPane.showMessageDialog(frame, "Option ID không hợp lệ.");
            return;
        }
        addOrUpdateGiftCodeOptionRow(id, getOptionNameSafe(id), param);
    }

    private void addOrUpdateGiftCodeOptionRow(int id, String name, int param) {
        int row = findGiftCodeOptionRowById(id);
        if (row >= 0) {
            giftCodeOptionTableModel.setValueAt(id, row, 0);
            giftCodeOptionTableModel.setValueAt(name, row, 1);
            giftCodeOptionTableModel.setValueAt(param, row, 2);
        } else {
            giftCodeOptionTableModel.addRow(new Object[]{id, name, param});
        }
    }


    private int findGiftCodeOptionRowById(int id) {
        for (int i = 0; i < giftCodeOptionTableModel.getRowCount(); i++) {
            Object v = giftCodeOptionTableModel.getValueAt(i, 0);
            int rid = (v instanceof Number) ? ((Number) v).intValue() : parseInt(String.valueOf(v), -999);
            if (rid == id) return i;
        }
        return -1;
    }

    private void removeSelectedGiftCodeOption() {
        int row = giftCodeOptionTable.getSelectedRow();
        if (row >= 0 && row < giftCodeOptionTableModel.getRowCount()) {
            giftCodeOptionTableModel.removeRow(row);
        }
    }

    private JSONArray collectGiftCodeOptionsJson() {
        JSONArray options = new JSONArray();
        for (int i = 0; i < giftCodeOptionTableModel.getRowCount(); i++) {
            Object idObj = giftCodeOptionTableModel.getValueAt(i, 0);
            Object paramObj = giftCodeOptionTableModel.getValueAt(i, 2);
            int id = (idObj instanceof Number) ? ((Number) idObj).intValue() : parseInt(String.valueOf(idObj), -1);
            int param = (paramObj instanceof Number) ? ((Number) paramObj).intValue() : parseInt(String.valueOf(paramObj), 0);
            if (id < 0) continue;
            JSONObject option = new JSONObject();
            option.put("id", id);
            option.put("param", param);
            options.add(option);
        }
        return options;
    }

    private ItemEntry resolveSelectedGiftCodeItem() {
        String editorText = null;
        try {
            Component ed = cbGiftCodeItem.getEditor().getEditorComponent();
            if (ed instanceof JTextField) {
                editorText = ((JTextField) ed).getText();
            }
        } catch (Exception ignored) {
        }
        ItemEntry byText = findGiftCodeItemEntryByText(editorText);
        if (byText != null) {
            lastSelectedGiftCodeItem = byText;
            return byText;
        }

        if (lastSelectedGiftCodeItem != null) {
            return lastSelectedGiftCodeItem;
        }

        Object selected = cbGiftCodeItem.getSelectedItem();
        if (selected instanceof ItemEntry) {
            lastSelectedGiftCodeItem = (ItemEntry) selected;
            return lastSelectedGiftCodeItem;
        }

        if (selected != null) {
            byText = findGiftCodeItemEntryByText(String.valueOf(selected));
            if (byText != null) {
                lastSelectedGiftCodeItem = byText;
                return byText;
            }
        }

        return null;
    }

    private ItemEntry findGiftCodeItemEntryByText(String raw) {
        if (raw == null) return null;
        String text = raw.trim();
        if (text.isEmpty()) return null;

        int id = -1;
        int pos = 0;
        while (pos < text.length() && Character.isWhitespace(text.charAt(pos))) {
            pos++;
        }
        int start = pos;
        while (pos < text.length() && Character.isDigit(text.charAt(pos))) {
            pos++;
        }
        if (pos > start) {
            id = parseInt(text.substring(start, pos), -1);
        }

        if (id >= 0) {
            for (ItemEntry entry : giftCodeItemEntriesAll) {
                if (entry != null && entry.id == id) {
                    return entry;
                }
            }
        }

        String lowered = text.toLowerCase();
        for (ItemEntry entry : giftCodeItemEntriesAll) {
            if (entry == null) continue;
            if (entry.toString().equalsIgnoreCase(text) || entry.searchKey.equals(lowered)) {
                return entry;
            }
        }
        return null;
    }

    private void addGiftCodeItemFromInputs() {
        ItemEntry item = resolveSelectedGiftCodeItem();
        if (item == null) {
            JOptionPane.showMessageDialog(frame, "Chưa chọn vật phẩm.");
            return;
        }
        int qty = parseInt(tfGiftCodeItemQty.getText(), 1);
        if (qty < 1) {
            JOptionPane.showMessageDialog(frame, "Số lượng vật phẩm không hợp lệ.");
            return;
        }
        int row = findGiftCodeItemRowById(item.id);
        if (row >= 0) {
            giftCodeItemTableModel.setValueAt(item.id, row, 0);
            giftCodeItemTableModel.setValueAt(item.name, row, 1);
            giftCodeItemTableModel.setValueAt(qty, row, 2);
        } else {
            giftCodeItemTableModel.addRow(new Object[]{item.id, item.name, qty, "[]"});
            row = giftCodeItemTableModel.getRowCount() - 1;
        }
        if (row >= 0) {
            int viewRow = giftCodeItemTable.convertRowIndexToView(row);
            if (viewRow >= 0) {
                giftCodeItemTable.setRowSelectionInterval(viewRow, viewRow);
                giftCodeItemTable.scrollRectToVisible(giftCodeItemTable.getCellRect(viewRow, 0, true));
            }
        }
        lblGiftCodeStatus.setText("Đã thêm/cập nhật vật phẩm " + item.name + ". Có thể bấm Thêm/Sửa option để gán option riêng.");
    }


    private int findGiftCodeItemRowById(int id) {
        for (int i = 0; i < giftCodeItemTableModel.getRowCount(); i++) {
            Object v = giftCodeItemTableModel.getValueAt(i, 0);
            int rid = (v instanceof Number) ? ((Number) v).intValue() : parseInt(String.valueOf(v), -999);
            if (rid == id) return i;
        }
        return -1;
    }

    private void removeSelectedGiftCodeItem() {
        int row = giftCodeItemTable.getSelectedRow();
        if (row >= 0 && row < giftCodeItemTableModel.getRowCount()) {
            giftCodeItemTableModel.removeRow(row);
        }
    }

    private void applyGiftCodeOptionsToSelectedItems() {
        int[] viewRows = giftCodeItemTable.getSelectedRows();
        if (viewRows == null || viewRows.length == 0) {
            JOptionPane.showMessageDialog(frame, "Chưa chọn vật phẩm trong bảng giftcode.");
            return;
        }
        JSONArray options = collectGiftCodeOptionsJson();
        if (options.isEmpty()) {
            JOptionPane.showMessageDialog(frame, "Bộ option đang soạn đang trống. Nếu muốn xóa option, dùng nút Clear option vật phẩm chọn.");
            return;
        }
        String json = options.toJSONString();
        int changed = 0;
        for (int viewRow : viewRows) {
            int row = giftCodeItemTable.convertRowIndexToModel(viewRow);
            if (row >= 0 && row < giftCodeItemTableModel.getRowCount()) {
                giftCodeItemTableModel.setValueAt(json, row, 3);
                changed++;
            }
        }
        lblGiftCodeStatus.setText("Đã áp dụng bộ option cho " + changed + " vật phẩm được chọn.");
    }

    private void applyGiftCodeOptionsToAllItems() {
        if (giftCodeItemTableModel.getRowCount() <= 0) {
            JOptionPane.showMessageDialog(frame, "Giftcode chưa có vật phẩm nào.");
            return;
        }
        JSONArray options = collectGiftCodeOptionsJson();
        if (options.isEmpty()) {
            JOptionPane.showMessageDialog(frame, "Bộ option đang soạn đang trống. Nếu muốn xóa option, dùng nút Clear option vật phẩm chọn.");
            return;
        }
        String json = options.toJSONString();
        for (int row = 0; row < giftCodeItemTableModel.getRowCount(); row++) {
            giftCodeItemTableModel.setValueAt(json, row, 3);
        }
        lblGiftCodeStatus.setText("Đã áp dụng bộ option cho tất cả " + giftCodeItemTableModel.getRowCount() + " vật phẩm.");
    }

    private void loadSelectedGiftCodeItemOptionsToEditor() {
        int[] viewRows = giftCodeItemTable.getSelectedRows();
        if (viewRows == null || viewRows.length != 1) {
            JOptionPane.showMessageDialog(frame, "Hãy chọn đúng 1 vật phẩm để nạp option riêng.");
            return;
        }
        int row = giftCodeItemTable.convertRowIndexToModel(viewRows[0]);
        if (row < 0 || row >= giftCodeItemTableModel.getRowCount()) return;
        Object optObj = giftCodeItemTableModel.getValueAt(row, 3);
        JSONArray options = parseGiftCodeOptionsJson(optObj);
        giftCodeOptionTableModel.setRowCount(0);
        for (Object obj : options) {
            if (!(obj instanceof JSONObject)) continue;
            JSONObject jo = (JSONObject) obj;
            int id = parseInt(String.valueOf(jo.get("id")), -1);
            int param = parseInt(String.valueOf(jo.get("param")), 0);
            if (id >= 0) {
                addOrUpdateGiftCodeOptionRow(id, getOptionNameSafe(id), param);
            }
        }
        lblGiftCodeStatus.setText("Đã nạp option riêng của vật phẩm được chọn vào bộ option đang soạn.");
    }

    private void clearGiftCodeOptionsForSelectedItems() {
        int[] viewRows = giftCodeItemTable.getSelectedRows();
        if (viewRows == null || viewRows.length == 0) {
            JOptionPane.showMessageDialog(frame, "Chưa chọn vật phẩm trong bảng giftcode.");
            return;
        }
        int changed = 0;
        for (int viewRow : viewRows) {
            int row = giftCodeItemTable.convertRowIndexToModel(viewRow);
            if (row >= 0 && row < giftCodeItemTableModel.getRowCount()) {
                giftCodeItemTableModel.setValueAt("[]", row, 3);
                changed++;
            }
        }
        lblGiftCodeStatus.setText("Đã clear option của " + changed + " vật phẩm được chọn.");
    }

    private JSONArray parseGiftCodeOptionsJson(Object optObj) {
        JSONArray options = new JSONArray();
        if (optObj == null) return options;
        String text = String.valueOf(optObj).trim();
        if (text.isEmpty()) return options;
        Object parsed = org.json.simple.JSONValue.parse(text);
        if (parsed instanceof JSONArray) {
            options = (JSONArray) parsed;
        }
        return options;
    }

    private JSONArray buildGiftCodeDetailJson() throws Exception {
        JSONArray detail = new JSONArray();
        for (int i = 0; i < giftCodeItemTableModel.getRowCount(); i++) {
            Object idObj = giftCodeItemTableModel.getValueAt(i, 0);
            Object qtyObj = giftCodeItemTableModel.getValueAt(i, 2);
            Object optObj = giftCodeItemTableModel.getValueAt(i, 3);
            int itemId = (idObj instanceof Number) ? ((Number) idObj).intValue() : parseInt(String.valueOf(idObj), -1);
            int qty = (qtyObj instanceof Number) ? ((Number) qtyObj).intValue() : parseInt(String.valueOf(qtyObj), 0);
            if (itemId < 0 || qty < 1) {
                throw new Exception("Dòng vật phẩm giftcode không hợp lệ ở dòng " + (i + 1));
            }
            JSONArray options = new JSONArray();
            if (optObj != null && !String.valueOf(optObj).trim().isEmpty()) {
                Object parsed = org.json.simple.JSONValue.parse(String.valueOf(optObj));
                if (parsed instanceof JSONArray) {
                    options = (JSONArray) parsed;
                }
            }
            JSONObject item = new JSONObject();
            item.put("id", itemId);
            item.put("quantity", qty);
            item.put("options", options);
            detail.add(item);
        }
        return detail;
    }

    private void doSaveGiftCode(boolean reloadAfterSave) {
        String code = tfGiftCodeCode.getText() == null ? "" : tfGiftCodeCode.getText().trim();
        if (code.isEmpty()) {
            JOptionPane.showMessageDialog(frame, "Chưa nhập giftcode.");
            return;
        }
        int countLeft = parseInt(tfGiftCodeCountLeft.getText(), 0);
        if (countLeft == 0 || countLeft < -1) {
            JOptionPane.showMessageDialog(frame, "Lượt dùng phải là số dương hoặc -1 để không giới hạn.");
            return;
        }
        String expiredText = tfGiftCodeExpired.getText() == null ? "" : tfGiftCodeExpired.getText().trim();
        if (expiredText.isEmpty()) {
            expiredText = "2030-01-01 00:00:00";
        }
        if (giftCodeItemTableModel.getRowCount() <= 0) {
            JOptionPane.showMessageDialog(frame, "Giftcode chưa có vật phẩm nào.");
            return;
        }

        final String finalCode = code;
        final int finalCountLeft = countLeft;
        final String finalExpired = expiredText;
        final String detailJson;
        try {
            detailJson = buildGiftCodeDetailJson().toJSONString();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(frame, ex.getMessage());
            return;
        }

        worker.submit(() -> {
            try {
                int insertedId = insertGiftCodeToDatabase(finalCode, finalCountLeft, detailJson, finalExpired);
                log("[GiftCode] Inserted id=" + insertedId + " code=" + finalCode + " detail=" + detailJson);
                Manager.RuntimeReloadReport report = null;
                if (reloadAfterSave) {
                    boolean syncOnlinePlayers = cbReloadSyncOnlinePlayers.isSelected();
                    report = Manager.gI().reloadRuntimeDatabase(syncOnlinePlayers);
                    log(report.toMultilineString());
                }
                final Manager.RuntimeReloadReport finalReport = report;
                SwingUtilities.invokeLater(() -> {
                    String msg = "Đã lưu giftcode: " + finalCode + " | id=" + insertedId;
                    if (finalReport != null) {
                        msg += finalReport.success ? " | Reload SQL OK" : " | Reload SQL thất bại";
                        setReloadSummary(finalReport.success
                                ? "OK | item=" + finalReport.itemTemplateCount + " | giftcode=" + finalReport.giftCodeCount + " | " + finalReport.durationMs + "ms"
                                : "Thất bại | xem tab Logs để biết chi tiết");
                    }
                    lblGiftCodeStatus.setText(msg);
                    lblGiftCodeStatus.setForeground(new Color(0, 128, 0));
                    requestRefreshGiftCodeManageTable();
                    JOptionPane.showMessageDialog(frame, msg);
                });
            } catch (Exception ex) {
                log("[ERROR] Save giftcode: " + ex.getMessage());
                SwingUtilities.invokeLater(() -> {
                    lblGiftCodeStatus.setText("Lỗi lưu giftcode: " + ex.getMessage());
                    lblGiftCodeStatus.setForeground(new Color(180, 40, 40));
                    JOptionPane.showMessageDialog(frame, "Lưu giftcode lỗi: " + ex.getMessage(), "Lỗi", JOptionPane.ERROR_MESSAGE);
                });
            }
        });
    }

    private int insertGiftCodeToDatabase(String code, int countLeft, String detailJson, String expiredText) throws Exception {
        java.sql.Timestamp now = new java.sql.Timestamp(System.currentTimeMillis());
        java.sql.Timestamp expired = java.sql.Timestamp.valueOf(expiredText);
        try (Connection con = LocalManager.getConnection()) {
            try (PreparedStatement check = con.prepareStatement("SELECT id FROM giftcode WHERE code = ? LIMIT 1")) {
                check.setString(1, code);
                try (ResultSet rs = check.executeQuery()) {
                    if (rs.next()) {
                        throw new Exception("Giftcode đã tồn tại trong SQL: " + code);
                    }
                }
            }
            try (PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO giftcode(code, count_left, detail, datecreate, expired) VALUES (?, ?, ?, ?, ?)",
                    java.sql.Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, code);
                ps.setInt(2, countLeft);
                ps.setString(3, detailJson);
                ps.setTimestamp(4, now);
                ps.setTimestamp(5, expired);
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next()) return rs.getInt(1);
                }
            }
        }
        return -1;
    }


    private void requestRefreshGiftCodeManageTable() {
        final String search = tfGiftCodeManageSearch.getText() == null ? "" : tfGiftCodeManageSearch.getText().trim();
        worker.submit(() -> {
            try {
                List<Object[]> rows = fetchGiftCodeManageRows(search);
                SwingUtilities.invokeLater(() -> {
                    giftCodeManageTableUpdating = true;
                    try {
                        giftCodeManageTableModel.setRowCount(0);
                        for (Object[] row : rows) {
                            giftCodeManageTableModel.addRow(row);
                        }
                    } finally {
                        giftCodeManageTableUpdating = false;
                    }
                    lblGiftCodeStatus.setText("Đã tải " + rows.size() + " giftcode từ SQL.");
                    lblGiftCodeStatus.setForeground(new Color(34, 90, 170));
                });
            } catch (Exception ex) {
                log("[ERROR] Load giftcode list: " + ex.getMessage());
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(frame,
                        "Tải danh sách giftcode lỗi: " + ex.getMessage(),
                        "Lỗi", JOptionPane.ERROR_MESSAGE));
            }
        });
    }

    private List<Object[]> fetchGiftCodeManageRows(String search) throws Exception {
        List<Object[]> rows = new ArrayList<>();
        String f = search == null ? "" : search.trim();
        String sql = "SELECT id, code, count_left, detail, datecreate, expired FROM giftcode";
        if (!f.isEmpty()) {
            sql += " WHERE code LIKE ?";
        }
        sql += " ORDER BY id DESC";
        try (Connection con = LocalManager.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            if (!f.isEmpty()) {
                ps.setString(1, "%" + f + "%");
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String detail = rs.getString("detail");
                    rows.add(new Object[]{
                            rs.getInt("id"),
                            rs.getString("code"),
                            rs.getInt("count_left"),
                            formatSqlTimestamp(rs.getTimestamp("datecreate")),
                            formatSqlTimestamp(rs.getTimestamp("expired")),
                            countGiftCodeItems(detail),
                            summarizeGiftCodeDetail(detail)
                    });
                }
            }
        }
        return rows;
    }

    private void loadSelectedGiftCodeIntoEditor() {
        int viewRow = giftCodeManageTable.getSelectedRow();
        if (viewRow < 0) {
            JOptionPane.showMessageDialog(frame, "Chưa chọn giftcode trong danh sách.");
            return;
        }
        int row = giftCodeManageTable.convertRowIndexToModel(viewRow);
        int id = parseInt(String.valueOf(giftCodeManageTableModel.getValueAt(row, 0)), -1);
        if (id < 0) {
            JOptionPane.showMessageDialog(frame, "Giftcode được chọn không hợp lệ.");
            return;
        }
        worker.submit(() -> {
            try {
                GiftCodeDbData data = fetchGiftCodeById(id);
                if (data == null) {
                    SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(frame, "Không tìm thấy giftcode id=" + id));
                    return;
                }
                SwingUtilities.invokeLater(() -> loadGiftCodeDataToEditor(data));
            } catch (Exception ex) {
                log("[ERROR] Load giftcode id=" + id + ": " + ex.getMessage());
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(frame,
                        "Nạp giftcode lỗi: " + ex.getMessage(),
                        "Lỗi", JOptionPane.ERROR_MESSAGE));
            }
        });
    }

    private GiftCodeDbData fetchGiftCodeById(int id) throws Exception {
        try (Connection con = LocalManager.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT id, code, count_left, detail, datecreate, expired FROM giftcode WHERE id = ? LIMIT 1")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    GiftCodeDbData data = new GiftCodeDbData();
                    data.id = rs.getInt("id");
                    data.code = rs.getString("code");
                    data.countLeft = rs.getInt("count_left");
                    data.detail = rs.getString("detail");
                    data.dateCreate = rs.getTimestamp("datecreate");
                    data.expired = rs.getTimestamp("expired");
                    return data;
                }
            }
        }
        return null;
    }

    private void loadGiftCodeDataToEditor(GiftCodeDbData data) {
        editingGiftCodeId = data.id;
        tfGiftCodeCode.setText(data.code == null ? "" : data.code);
        tfGiftCodeCountLeft.setText(String.valueOf(data.countLeft));
        tfGiftCodeExpired.setText(formatSqlTimestamp(data.expired));
        lblGiftCodeEditing.setText("Đang sửa giftcode id=" + data.id + " | tạo lúc=" + formatSqlTimestamp(data.dateCreate));
        lblGiftCodeEditing.setForeground(new Color(180, 100, 0));
        loadGiftCodeDetailToItemTable(data.detail);
        giftCodeOptionTableModel.setRowCount(0);
        lblGiftCodeStatus.setText("Đã nạp giftcode " + data.code + " vào form. Sửa xong bấm Cập nhật giftcode chọn.");
        lblGiftCodeStatus.setForeground(new Color(34, 90, 170));
    }

    private void loadGiftCodeDetailToItemTable(String detailText) {
        giftCodeItemTableModel.setRowCount(0);
        Object parsed = org.json.simple.JSONValue.parse(detailText == null ? "" : detailText.trim());
        if (!(parsed instanceof JSONArray)) {
            return;
        }
        JSONArray arr = (JSONArray) parsed;
        for (Object obj : arr) {
            if (!(obj instanceof JSONObject)) continue;
            JSONObject jo = (JSONObject) obj;
            int itemId = parseInt(String.valueOf(jo.get("id")), -1);
            int quantity = parseInt(String.valueOf(jo.get("quantity")), 1);
            if (itemId < 0) continue;
            Object optionsObj = jo.get("options");
            String optionsJson = "[]";
            if (optionsObj instanceof JSONArray) {
                optionsJson = ((JSONArray) optionsObj).toJSONString();
            }
            giftCodeItemTableModel.addRow(new Object[]{itemId, getItemNameSafe(itemId), quantity, optionsJson});
        }
    }

    private void doUpdateGiftCode(boolean reloadAfterSave) {
        if (editingGiftCodeId < 0) {
            JOptionPane.showMessageDialog(frame, "Chưa nạp giftcode cần sửa. Chọn giftcode trong danh sách rồi bấm Nạp giftcode chọn vào form.");
            return;
        }
        String code = tfGiftCodeCode.getText() == null ? "" : tfGiftCodeCode.getText().trim();
        if (code.isEmpty()) {
            JOptionPane.showMessageDialog(frame, "Chưa nhập giftcode.");
            return;
        }
        int countLeft = parseInt(tfGiftCodeCountLeft.getText(), 0);
        if (countLeft == 0 || countLeft < -1) {
            JOptionPane.showMessageDialog(frame, "Lượt dùng phải là số dương hoặc -1 để không giới hạn.");
            return;
        }
        String expiredText = tfGiftCodeExpired.getText() == null ? "" : tfGiftCodeExpired.getText().trim();
        if (expiredText.isEmpty()) {
            expiredText = "2030-01-01 00:00:00";
        }
        if (giftCodeItemTableModel.getRowCount() <= 0) {
            JOptionPane.showMessageDialog(frame, "Giftcode chưa có vật phẩm nào.");
            return;
        }
        final int finalId = editingGiftCodeId;
        final String finalCode = code;
        final int finalCountLeft = countLeft;
        final String finalExpired = expiredText;
        final String detailJson;
        try {
            detailJson = buildGiftCodeDetailJson().toJSONString();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(frame, ex.getMessage());
            return;
        }

        worker.submit(() -> {
            try {
                updateGiftCodeInDatabase(finalId, finalCode, finalCountLeft, detailJson, finalExpired);
                log("[GiftCode] Updated id=" + finalId + " code=" + finalCode + " detail=" + detailJson);
                Manager.RuntimeReloadReport report = null;
                if (reloadAfterSave) {
                    boolean syncOnlinePlayers = cbReloadSyncOnlinePlayers.isSelected();
                    report = Manager.gI().reloadRuntimeDatabase(syncOnlinePlayers);
                    log(report.toMultilineString());
                }
                final Manager.RuntimeReloadReport finalReport = report;
                SwingUtilities.invokeLater(() -> {
                    String msg = "Đã cập nhật giftcode id=" + finalId + " | code=" + finalCode;
                    if (finalReport != null) {
                        msg += finalReport.success ? " | Reload SQL OK" : " | Reload SQL thất bại";
                        setReloadSummary(finalReport.success
                                ? "OK | item=" + finalReport.itemTemplateCount + " | giftcode=" + finalReport.giftCodeCount + " | " + finalReport.durationMs + "ms"
                                : "Thất bại | xem tab Logs để biết chi tiết");
                    }
                    lblGiftCodeStatus.setText(msg);
                    lblGiftCodeStatus.setForeground(new Color(0, 128, 0));
                    requestRefreshGiftCodeManageTable();
                    JOptionPane.showMessageDialog(frame, msg);
                });
            } catch (Exception ex) {
                log("[ERROR] Update giftcode: " + ex.getMessage());
                SwingUtilities.invokeLater(() -> {
                    lblGiftCodeStatus.setText("Lỗi cập nhật giftcode: " + ex.getMessage());
                    lblGiftCodeStatus.setForeground(new Color(180, 40, 40));
                    JOptionPane.showMessageDialog(frame, "Cập nhật giftcode lỗi: " + ex.getMessage(), "Lỗi", JOptionPane.ERROR_MESSAGE);
                });
            }
        });
    }

    private void updateGiftCodeInDatabase(int id, String code, int countLeft, String detailJson, String expiredText) throws Exception {
        java.sql.Timestamp expired = java.sql.Timestamp.valueOf(expiredText);
        try (Connection con = LocalManager.getConnection()) {
            try (PreparedStatement check = con.prepareStatement("SELECT id FROM giftcode WHERE code = ? AND id <> ? LIMIT 1")) {
                check.setString(1, code);
                check.setInt(2, id);
                try (ResultSet rs = check.executeQuery()) {
                    if (rs.next()) {
                        throw new Exception("Đã có giftcode khác dùng code: " + code);
                    }
                }
            }
            try (PreparedStatement ps = con.prepareStatement("UPDATE giftcode SET code = ?, count_left = ?, detail = ?, expired = ? WHERE id = ?")) {
                ps.setString(1, code);
                ps.setInt(2, countLeft);
                ps.setString(3, detailJson);
                ps.setTimestamp(4, expired);
                ps.setInt(5, id);
                int updated = ps.executeUpdate();
                if (updated <= 0) {
                    throw new Exception("Không cập nhật được giftcode id=" + id);
                }
            }
        }
    }


    private void handleGiftCodeManageTableEdited(javax.swing.event.TableModelEvent e) {
        if (giftCodeManageTableUpdating || e == null || e.getType() != javax.swing.event.TableModelEvent.UPDATE) {
            return;
        }
        int row = e.getFirstRow();
        int col = e.getColumn();
        if (row < 0 || row >= giftCodeManageTableModel.getRowCount()) {
            return;
        }
        if (col != 2 && col != 4 && col != 6) {
            return;
        }
        int giftCodeId = parseInt(String.valueOf(giftCodeManageTableModel.getValueAt(row, 0)), -1);
        if (giftCodeId < 0) {
            return;
        }
        Object value = giftCodeManageTableModel.getValueAt(row, col);
        String text = value == null ? "" : String.valueOf(value).trim();
        if (col == 2) {
            int countLeft = parseInt(text, Integer.MIN_VALUE);
            if (countLeft == Integer.MIN_VALUE || countLeft == 0 || countLeft < -1) {
                JOptionPane.showMessageDialog(frame, "Lượt còn phải là số dương hoặc -1.");
                requestRefreshGiftCodeManageTable();
                return;
            }
            updateGiftCodeInline(giftCodeId, "count_left", countLeft, null);
        } else if (col == 4) {
            try {
                java.sql.Timestamp.valueOf(text);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(frame, "Hạn phải đúng dạng yyyy-MM-dd HH:mm:ss");
                requestRefreshGiftCodeManageTable();
                return;
            }
            updateGiftCodeInline(giftCodeId, "expired", 0, text);
        } else if (col == 6) {
            updateGiftCodeSummaryInline(giftCodeId, text);
        }
    }

    private void updateGiftCodeInline(int giftCodeId, String column, int intValue, String textValue) {
        worker.submit(() -> {
            try {
                try (Connection con = LocalManager.getConnection()) {
                    String sql;
                    if ("count_left".equals(column)) {
                        sql = "UPDATE giftcode SET count_left = ? WHERE id = ?";
                        try (PreparedStatement ps = con.prepareStatement(sql)) {
                            ps.setInt(1, intValue);
                            ps.setInt(2, giftCodeId);
                            if (ps.executeUpdate() <= 0) throw new Exception("Không cập nhật được giftcode id=" + giftCodeId);
                        }
                    } else if ("expired".equals(column)) {
                        sql = "UPDATE giftcode SET expired = ? WHERE id = ?";
                        try (PreparedStatement ps = con.prepareStatement(sql)) {
                            ps.setTimestamp(1, java.sql.Timestamp.valueOf(textValue));
                            ps.setInt(2, giftCodeId);
                            if (ps.executeUpdate() <= 0) throw new Exception("Không cập nhật được giftcode id=" + giftCodeId);
                        }
                    }
                }
                SwingUtilities.invokeLater(() -> {
                    lblGiftCodeStatus.setText("Đã cập nhật nhanh giftcode id=" + giftCodeId + ".");
                    lblGiftCodeStatus.setForeground(new Color(0, 128, 0));
                });
            } catch (Exception ex) {
                log("[ERROR] Inline update giftcode id=" + giftCodeId + ": " + ex.getMessage());
                SwingUtilities.invokeLater(() -> {
                    JOptionPane.showMessageDialog(frame, "Cập nhật nhanh giftcode lỗi: " + ex.getMessage(), "Lỗi", JOptionPane.ERROR_MESSAGE);
                    requestRefreshGiftCodeManageTable();
                });
            }
        });
    }

    private void updateGiftCodeSummaryInline(int giftCodeId, String summaryText) {
        worker.submit(() -> {
            try {
                GiftCodeDbData oldData = fetchGiftCodeById(giftCodeId);
                if (oldData == null) throw new Exception("Không tìm thấy giftcode id=" + giftCodeId);
                JSONArray detail = parseGiftCodeSummaryToDetail(summaryText, oldData.detail);
                if (detail.isEmpty()) throw new Exception("Tóm tắt không có vật phẩm hợp lệ.");
                String detailJson = detail.toJSONString();
                try (Connection con = LocalManager.getConnection();
                     PreparedStatement ps = con.prepareStatement("UPDATE giftcode SET detail = ? WHERE id = ?")) {
                    ps.setString(1, detailJson);
                    ps.setInt(2, giftCodeId);
                    if (ps.executeUpdate() <= 0) throw new Exception("Không cập nhật được detail giftcode id=" + giftCodeId);
                }
                log("[GiftCode] Inline summary updated id=" + giftCodeId + " detail=" + detailJson);
                SwingUtilities.invokeLater(() -> {
                    lblGiftCodeStatus.setText("Đã cập nhật cột Tóm tắt cho giftcode id=" + giftCodeId + ".");
                    lblGiftCodeStatus.setForeground(new Color(0, 128, 0));
                    requestRefreshGiftCodeManageTable();
                    if (editingGiftCodeId == giftCodeId) {
                        loadGiftCodeDetailToItemTable(detailJson);
                    }
                });
            } catch (Exception ex) {
                log("[ERROR] Inline summary giftcode id=" + giftCodeId + ": " + ex.getMessage());
                SwingUtilities.invokeLater(() -> {
                    JOptionPane.showMessageDialog(frame,
                            "Sửa cột Tóm tắt lỗi: " + ex.getMessage()
                                    + "\n\nCú pháp: 659 x1 Tên vật phẩm [47:10,6:100]; 457 x100"
                                    + "\nNếu chỉ sửa số lượng, giữ nguyên dạng hiện có, ví dụ: 659 x2 Tên vật phẩm",
                            "Lỗi", JOptionPane.ERROR_MESSAGE);
                    requestRefreshGiftCodeManageTable();
                });
            }
        });
    }

    private JSONArray parseGiftCodeSummaryToDetail(String summaryText, String oldDetailText) throws Exception {
        JSONArray result = new JSONArray();
        Map<Integer, JSONArray> oldOptionsByItem = new LinkedHashMap<>();
        Object oldParsed = org.json.simple.JSONValue.parse(oldDetailText == null ? "" : oldDetailText.trim());
        if (oldParsed instanceof JSONArray) {
            for (Object obj : (JSONArray) oldParsed) {
                if (!(obj instanceof JSONObject)) continue;
                JSONObject jo = (JSONObject) obj;
                int itemId = parseInt(String.valueOf(jo.get("id")), -1);
                Object optObj = jo.get("options");
                if (itemId >= 0 && optObj instanceof JSONArray) {
                    oldOptionsByItem.put(itemId, (JSONArray) optObj);
                }
            }
        }

        String text = summaryText == null ? "" : summaryText.trim();
        if (text.isEmpty()) {
            return result;
        }
        String[] parts = text.split(";");
        for (String rawPart : parts) {
            String part = rawPart == null ? "" : rawPart.trim();
            if (part.isEmpty() || "...".equals(part)) continue;

            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("^(\\d+)\\s*[xX]\\s*(\\d+)(.*)$")
                    .matcher(part);
            if (!m.find()) {
                throw new Exception("Không đọc được đoạn: " + part);
            }
            int itemId = parseInt(m.group(1), -1);
            int qty = parseInt(m.group(2), 0);
            if (itemId < 0 || qty < 1) {
                throw new Exception("Item hoặc số lượng không hợp lệ ở đoạn: " + part);
            }

            JSONArray options = null;
            String tail = m.group(3) == null ? "" : m.group(3);
            int open = tail.indexOf('[');
            int close = tail.lastIndexOf(']');
            if (open >= 0 && close > open) {
                String optText = tail.substring(open + 1, close).trim();
                options = parseCompactGiftCodeOptions(optText);
            }
            if (options == null) {
                JSONArray old = oldOptionsByItem.get(itemId);
                options = old == null ? new JSONArray() : cloneJsonArray(old);
            }

            JSONObject item = new JSONObject();
            item.put("id", itemId);
            item.put("quantity", qty);
            item.put("options", options);
            result.add(item);
        }
        return result;
    }

    private JSONArray parseCompactGiftCodeOptions(String optText) throws Exception {
        JSONArray options = new JSONArray();
        if (optText == null || optText.trim().isEmpty()) {
            return options;
        }
        String[] parts = optText.split(",");
        for (String raw : parts) {
            String item = raw == null ? "" : raw.trim();
            if (item.isEmpty()) continue;
            String[] kv = item.split(":");
            if (kv.length != 2) {
                throw new Exception("Option phải có dạng id:param, lỗi ở: " + item);
            }
            int id = parseInt(kv[0], -1);
            int param = parseInt(kv[1], 0);
            if (id < 0) {
                throw new Exception("Option ID không hợp lệ: " + item);
            }
            JSONObject option = new JSONObject();
            option.put("id", id);
            option.put("param", param);
            options.add(option);
        }
        return options;
    }

    private JSONArray cloneJsonArray(JSONArray input) {
        JSONArray out = new JSONArray();
        if (input == null) return out;
        for (Object obj : input) {
            if (obj instanceof JSONObject) {
                JSONObject src = (JSONObject) obj;
                JSONObject dst = new JSONObject();
                dst.putAll(src);
                out.add(dst);
            } else {
                out.add(obj);
            }
        }
        return out;
    }

    private void deleteSelectedGiftCode(boolean reloadAfterDelete) {
        int viewRow = giftCodeManageTable.getSelectedRow();
        if (viewRow < 0) {
            JOptionPane.showMessageDialog(frame, "Chưa chọn giftcode cần xóa.");
            return;
        }
        int row = giftCodeManageTable.convertRowIndexToModel(viewRow);
        int id = parseInt(String.valueOf(giftCodeManageTableModel.getValueAt(row, 0)), -1);
        String code = String.valueOf(giftCodeManageTableModel.getValueAt(row, 1));
        if (id < 0) {
            JOptionPane.showMessageDialog(frame, "Giftcode được chọn không hợp lệ.");
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(frame,
                "Xóa vĩnh viễn giftcode này khỏi SQL?\n\nID: " + id + "\nCode: " + code,
                "Xác nhận xóa giftcode", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        worker.submit(() -> {
            try {
                try (Connection con = LocalManager.getConnection();
                     PreparedStatement ps = con.prepareStatement("DELETE FROM giftcode WHERE id = ?")) {
                    ps.setInt(1, id);
                    if (ps.executeUpdate() <= 0) {
                        throw new Exception("Không xóa được giftcode id=" + id);
                    }
                }
                Manager.RuntimeReloadReport report = null;
                if (reloadAfterDelete) {
                    boolean syncOnlinePlayers = cbReloadSyncOnlinePlayers.isSelected();
                    report = Manager.gI().reloadRuntimeDatabase(syncOnlinePlayers);
                    log(report.toMultilineString());
                }
                final Manager.RuntimeReloadReport finalReport = report;
                SwingUtilities.invokeLater(() -> {
                    if (editingGiftCodeId == id) {
                        resetGiftCodeEditorForNew();
                    }
                    String msg = "Đã xóa giftcode id=" + id + " | code=" + code;
                    if (finalReport != null) {
                        msg += finalReport.success ? " | Reload SQL OK" : " | Reload SQL thất bại";
                        setReloadSummary(finalReport.success
                                ? "OK | item=" + finalReport.itemTemplateCount + " | giftcode=" + finalReport.giftCodeCount + " | " + finalReport.durationMs + "ms"
                                : "Thất bại | xem tab Logs để biết chi tiết");
                    }
                    lblGiftCodeStatus.setText(msg);
                    lblGiftCodeStatus.setForeground(new Color(0, 128, 0));
                    requestRefreshGiftCodeManageTable();
                    JOptionPane.showMessageDialog(frame, msg);
                });
            } catch (Exception ex) {
                log("[ERROR] Delete giftcode id=" + id + ": " + ex.getMessage());
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(frame,
                        "Xóa giftcode lỗi: " + ex.getMessage(),
                        "Lỗi", JOptionPane.ERROR_MESSAGE));
            }
        });
    }

    private void resetGiftCodeEditorForNew() {
        resetGiftCodeEditingState(true);
        tfGiftCodeCode.setText("");
        tfGiftCodeCountLeft.setText("1000");
        tfGiftCodeExpired.setText("2030-01-01 00:00:00");
        giftCodeItemTableModel.setRowCount(0);
        giftCodeOptionTableModel.setRowCount(0);
        lblGiftCodeStatus.setText("Đã reset form, đang ở chế độ tạo giftcode mới.");
        lblGiftCodeStatus.setForeground(new Color(34, 90, 170));
    }

    private void resetGiftCodeEditingState(boolean updateStatusLabel) {
        editingGiftCodeId = -1;
        lblGiftCodeEditing.setText("Đang tạo giftcode mới");
        lblGiftCodeEditing.setForeground(new Color(34, 90, 170));
        if (updateStatusLabel) {
            lblGiftCodeStatus.setText("Đang tạo giftcode mới.");
            lblGiftCodeStatus.setForeground(new Color(34, 90, 170));
        }
    }

    private void reloadSqlRuntimeFromGiftCodePanel() {
        doReloadRuntimeDatabase();
    }

    private int countGiftCodeItems(String detailText) {
        Object parsed = org.json.simple.JSONValue.parse(detailText == null ? "" : detailText.trim());
        if (parsed instanceof JSONArray) {
            return ((JSONArray) parsed).size();
        }
        return 0;
    }

    private String summarizeGiftCodeDetail(String detailText) {
        Object parsed = org.json.simple.JSONValue.parse(detailText == null ? "" : detailText.trim());
        if (!(parsed instanceof JSONArray)) {
            return "";
        }
        JSONArray arr = (JSONArray) parsed;
        StringBuilder sb = new StringBuilder();
        int limit = arr.size();
        for (int i = 0; i < limit; i++) {
            Object obj = arr.get(i);
            if (!(obj instanceof JSONObject)) continue;
            JSONObject jo = (JSONObject) obj;
            int itemId = parseInt(String.valueOf(jo.get("id")), -1);
            int quantity = parseInt(String.valueOf(jo.get("quantity")), 0);
            if (sb.length() > 0) sb.append("; ");
            sb.append(itemId).append(" x").append(quantity);
            String name = getItemNameSafe(itemId);
            if (name != null && !name.isEmpty() && !"(unknown)".equals(name)) {
                sb.append(" ").append(name);
            }
            Object optionsObj = jo.get("options");
            if (optionsObj instanceof JSONArray && !((JSONArray) optionsObj).isEmpty()) {
                sb.append(" [").append(formatGiftCodeOptionsCompact((JSONArray) optionsObj)).append("]");
            }
        }
        return sb.toString();
    }

    private String formatGiftCodeOptionsCompact(JSONArray options) {
        StringBuilder sb = new StringBuilder();
        for (Object optObj : options) {
            if (!(optObj instanceof JSONObject)) continue;
            JSONObject opt = (JSONObject) optObj;
            int id = parseInt(String.valueOf(opt.get("id")), -1);
            int param = parseInt(String.valueOf(opt.get("param")), 0);
            if (id < 0) continue;
            if (sb.length() > 0) sb.append(",");
            sb.append(id).append(":").append(param);
        }
        return sb.toString();
    }

    private String getItemNameSafe(int itemId) {
        try {
            for (ItemEntry item : giftCodeItemEntriesAll) {
                if (item != null && item.id == itemId) {
                    return item.name == null ? "" : item.name;
                }
            }
            for (ItemTemplate item : Manager.ITEM_TEMPLATES) {
                if (item != null && item.id == itemId) {
                    return item.name == null ? "" : item.name;
                }
            }
        } catch (Exception ignored) {
        }
        return "(unknown)";
    }

    private String formatSqlTimestamp(java.sql.Timestamp ts) {
        if (ts == null) {
            return "";
        }
        String text = ts.toString();
        return text.length() > 19 ? text.substring(0, 19) : text;
    }

    private String generateGiftCodeText() {
        String seed = Long.toString(System.currentTimeMillis(), 36).toUpperCase();
        return "GC" + seed;
    }

    // ------------------------- option editor helpers -------------------------

    private volatile boolean optionComboUpdating = false;

    private List<OptionEntry> loadOptionEntriesAll() {
        List<OptionEntry> out = new ArrayList<>();
        try {
            for (ItemOptionTemplate t : Manager.ITEM_OPTION_TEMPLATES) {
                if (t == null) continue;
                String name = t.name == null ? "" : t.name;
                out.add(new OptionEntry(t.id, name));
            }
        } catch (Exception ignored) {
        }
        out.sort((a, b) -> Integer.compare(a.id, b.id));
        return out;
    }

    private void installOptionComboHooks() {
        try {
            cbOption.addActionListener(e -> {
                if (optionComboUpdating) return;
                Object sel = cbOption.getSelectedItem();
                if (sel instanceof OptionEntry) {
                    tfOptionId.setText(String.valueOf(((OptionEntry) sel).id));
                }
            });

            if (cbOption.isEditable()) {
                Component ed = cbOption.getEditor().getEditorComponent();
                if (ed instanceof JTextField) {
                    JTextField editor = (JTextField) ed;
                    editor.getDocument().addDocumentListener(new DocumentListener() {
                        @Override public void insertUpdate(DocumentEvent e) { refilterOptionCombo(editor.getText()); }
                        @Override public void removeUpdate(DocumentEvent e) { refilterOptionCombo(editor.getText()); }
                        @Override public void changedUpdate(DocumentEvent e) { refilterOptionCombo(editor.getText()); }
                    });
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void refilterOptionCombo(String raw) {
        if (optionComboUpdating) return;
        optionComboUpdating = true;
        try {
            String text = raw == null ? "" : raw;
            String f = text.trim().toLowerCase();

            DefaultComboBoxModel<OptionEntry> m = new DefaultComboBoxModel<>();
            int limit = 120;
            for (OptionEntry e : optionEntriesAll) {
                if (f.isEmpty() || e.searchKey.contains(f)) {
                    m.addElement(e);
                    if (--limit == 0) break;
                }
            }
            cbOption.setModel(m);
            cbOption.setSelectedItem(null);

            Component ed = cbOption.getEditor().getEditorComponent();
            if (ed instanceof JTextField) {
                ((JTextField) ed).setText(text);
            }

            if (!f.isEmpty() && m.getSize() > 0) {
                cbOption.setPopupVisible(true);
            }
        } catch (Exception ignored) {
        } finally {
            optionComboUpdating = false;
        }
    }

    private void addOrUpdateOptionFromInputs() {
        int id = parseInt(tfOptionId.getText(), -1);
        int param = parseInt(tfOptionParam.getText(), 0);
        if (id < 0) {
            JOptionPane.showMessageDialog(frame, "Option ID không hợp lệ.");
            return;
        }
        String name = getOptionNameSafe(id);

        int row = findOptionRowById(id);
        if (row >= 0) {
            optionTableModel.setValueAt(id, row, 0);
            optionTableModel.setValueAt(name, row, 1);
            optionTableModel.setValueAt(param, row, 2);
        } else {
            optionTableModel.addRow(new Object[]{id, name, param});
        }
    }

    private void removeSelectedOptionRow() {
        int row = optionTable.getSelectedRow();
        if (row >= 0 && row < optionTableModel.getRowCount()) {
            optionTableModel.removeRow(row);
        }
    }

    private void clearOptionTable() {
        optionTableModel.setRowCount(0);
    }

    private int findOptionRowById(int id) {
        for (int i = 0; i < optionTableModel.getRowCount(); i++) {
            Object v = optionTableModel.getValueAt(i, 0);
            int rid = (v instanceof Number) ? ((Number) v).intValue() : parseInt(String.valueOf(v), -999);
            if (rid == id) return i;
        }
        return -1;
    }

    private String getOptionNameSafe(int id) {
        try {
            ItemOptionTemplate t = ItemService.gI().getItemOptionTemplate(id);
            if (t != null && t.name != null) return t.name;
        } catch (Exception ignored) {
        }
        for (OptionEntry e : optionEntriesAll) {
            if (e.id == id) return e.name;
        }
        return "(unknown)";
    }

    private List<OptionParam> collectOptionsFromTable() {
        List<OptionParam> out = new ArrayList<>();
        for (int i = 0; i < optionTableModel.getRowCount(); i++) {
            Object idObj = optionTableModel.getValueAt(i, 0);
            Object paramObj = optionTableModel.getValueAt(i, 2);

            int id = (idObj instanceof Number) ? ((Number) idObj).intValue() : parseInt(String.valueOf(idObj), -1);
            int param = (paramObj instanceof Number) ? ((Number) paramObj).intValue() : parseInt(String.valueOf(paramObj), 0);

            if (id >= 0) {
                out.add(new OptionParam(id, param));
            }
        }
        return out;
    }

    private void applyCustomOptionsToItem(Item it, List<OptionParam> ops, boolean overwriteParam) {
        if (it.itemOptions == null) {
            it.itemOptions = new ArrayList<>();
        }

        for (OptionParam op : ops) {
            boolean applied = false;
            if (overwriteParam) {
                for (Item.ItemOption io : it.itemOptions) {
                    if (io != null && io.optionTemplate != null && io.optionTemplate.id == op.id) {
                        io.param = op.param;
                        applied = true;
                        break;
                    }
                }
            }
            if (!applied) {
                it.itemOptions.add(new Item.ItemOption(op.id, op.param));
            }
        }
    }

    private static final class OptionParam {
        final int id;
        final int param;
        OptionParam(int id, int param) {
            this.id = id;
            this.param = param;
        }
    }

    
    // ------------------------- option catalog -------------------------

    private void loadOptionCatalogOnStartup() {
        // 1) load from optionCatalog.txt (nếu có)
        loadOptionCatalogFromFile();

        // 2) nếu file trống / không có -> auto fill từ DB templates để dùng ngay
        if (optionCatalog.isEmpty()) {
            for (OptionEntry e : optionEntriesAll) {
                if (e != null) {
                    optionCatalog.put(e.id, e.name != null ? e.name : "");
                }
            }
            saveOptionCatalogToFile();
        }

        refreshCatalogList("");
        taCatalogImport.setText(exportOptionCatalogToText());
    }

    private Path getOptionCatalogPath() {
        // relative theo working dir (thường là nơi bạn chạy run.bat / chạy jar)
        return Paths.get(OPTION_CATALOG_FILE);
    }

    private void loadOptionCatalogFromFile() {
        optionCatalog.clear();
        try {
            Path p = getOptionCatalogPath();
            if (!Files.exists(p)) return;
            List<String> lines = Files.readAllLines(p, StandardCharsets.UTF_8);
            for (String raw : lines) {
                CatalogEntry ce = parseCatalogLine(raw);
                if (ce != null) {
                    optionCatalog.put(ce.id, ce.name);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void saveOptionCatalogToFile() {
        try {
            Path p = getOptionCatalogPath();
            Files.write(p, exportOptionCatalogToText().getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        }
    }

    private String exportOptionCatalogToText() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Integer, String> e : optionCatalog.entrySet()) {
            int id = e.getKey() == null ? 0 : e.getKey();
            String name = e.getValue() == null ? "" : e.getValue();
            sb.append(id).append('\t').append(name).append('\n');
        }
        return sb.toString();
    }

    private CatalogEntry parseCatalogLine(String raw) {
        if (raw == null) return null;
        String line = raw.trim();
        if (line.isEmpty()) return null;
        if (line.startsWith("#") || line.startsWith("//")) return null;

        // Format: <id><TAB or spaces><name>
        String[] parts = line.split("\\s+", 2);
        if (parts.length == 0) return null;

        int id;
        try {
            id = Integer.parseInt(parts[0].trim());
        } catch (Exception ex) {
            return null;
        }
        String name = parts.length > 1 ? parts[1].trim() : "";

        // Nếu không có name thì thử lấy từ DB template
        if (name.isEmpty()) {
            String fromDb = findOptionNameFromDb(id);
            if (fromDb != null) name = fromDb;
        }
        return new CatalogEntry(id, name);
    }

    private String findOptionNameFromDb(int id) {
        try {
            for (ItemOptionTemplate t : Manager.ITEM_OPTION_TEMPLATES) {
                if (t != null && t.id == id) {
                    return t.name;
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private void refreshCatalogList(String queryRaw) {
        String q = queryRaw == null ? "" : queryRaw.trim().toLowerCase();
        catalogListModel.clear();
        for (Map.Entry<Integer, String> e : optionCatalog.entrySet()) {
            int id = e.getKey();
            String name = e.getValue() == null ? "" : e.getValue();
            if (q.isEmpty()) {
                catalogListModel.addElement(new CatalogEntry(id, name));
            } else {
                String idStr = String.valueOf(id);
                if (idStr.contains(q) || name.toLowerCase().contains(q)) {
                    catalogListModel.addElement(new CatalogEntry(id, name));
                }
            }
        }
    }

    private void addCatalogSelectionToSelected() {
        List<CatalogEntry> selected = catalogJList.getSelectedValuesList();
        if (selected == null || selected.isEmpty()) return;

        // tránh trùng id
        Set<Integer> exists = new HashSet<>();
        for (int i = 0; i < selectedCatalogModel.size(); i++) {
            exists.add(selectedCatalogModel.get(i).id);
        }
        for (CatalogEntry ce : selected) {
            if (ce == null) continue;
            if (!exists.contains(ce.id)) {
                selectedCatalogModel.addElement(ce);
                exists.add(ce.id);
            }
        }
    }

    private void removeSelectedCatalogSelection() {
        List<CatalogEntry> sel = selectedCatalogJList.getSelectedValuesList();
        if (sel == null || sel.isEmpty()) return;

        for (CatalogEntry ce : sel) {
            selectedCatalogModel.removeElement(ce);
        }
    }

    private void clearSelectedCatalogSelection() {
        selectedCatalogModel.clear();
    }

    private void addSelectedCatalogToOptionTable() {
        if (selectedCatalogModel.isEmpty()) {
            JOptionPane.showMessageDialog(frame, "Chưa chọn option nào ở danh sách bên trái.");
            return;
        }
        int defaultParam = parseInt(tfOptionParam.getText(), 0);

        // add to optionTableModel nếu chưa có
        for (int i = 0; i < selectedCatalogModel.size(); i++) {
            CatalogEntry ce = selectedCatalogModel.get(i);
            if (ce == null) continue;

            int rowIdx = findRowByOptionId(ce.id);
            if (rowIdx >= 0) {
                // update tên theo catalog (param giữ nguyên để bạn dễ chỉnh)
                optionTableModel.setValueAt(ce.name, rowIdx, 1);
            } else {
                optionTableModel.addRow(new Object[]{ce.id, ce.name, defaultParam});
            }
        }
    }

    private JPanel buildOptionCatalogPanel() {
        JPanel root = new JPanel(new BorderLayout(6, 6));
        root.setBorder(BorderFactory.createTitledBorder("Kho option (optionCatalog.txt)"));

        // ---- tab 1: chọn nhanh
        JPanel pick = new JPanel(new BorderLayout(6, 6));

        JPanel searchRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        JButton btnReload = new JButton("Reload");
        searchRow.add(new JLabel("Tìm ID/Tên:"));
        searchRow.add(tfCatalogSearch);
        searchRow.add(btnReload);
        pick.add(searchRow, BorderLayout.NORTH);

        // lists + buttons
        catalogJList.setVisibleRowCount(12);
        selectedCatalogJList.setVisibleRowCount(12);

        JScrollPane spAll = new JScrollPane(catalogJList);
        spAll.setBorder(BorderFactory.createTitledBorder("Danh sách option"));
        spAll.setPreferredSize(new Dimension(165, 180));

        JScrollPane spSel = new JScrollPane(selectedCatalogJList);
        spSel.setBorder(BorderFactory.createTitledBorder("Đã chọn"));
        spSel.setPreferredSize(new Dimension(165, 180));

        JPanel btnCol = new JPanel(new GridLayout(0, 1, 4, 4));
        JButton btnAdd = new JButton(">>");
        JButton btnRemove = new JButton("Xóa chọn");
        JButton btnClear = new JButton("Xóa hết");
        JButton btnToTable = new JButton("Thêm vào bảng");
        btnCol.add(btnAdd);
        btnCol.add(btnRemove);
        btnCol.add(btnClear);
        btnCol.add(btnToTable);

        JPanel center = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(0, 0, 0, 0);

        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0.5; gbc.weighty = 1; gbc.fill = GridBagConstraints.BOTH;
        center.add(spAll, gbc);

        gbc.gridx = 1; gbc.gridy = 0; gbc.weightx = 0; gbc.weighty = 1; gbc.fill = GridBagConstraints.VERTICAL;
        gbc.insets = new Insets(0, 6, 0, 6);
        center.add(btnCol, gbc);

        gbc.gridx = 2; gbc.gridy = 0; gbc.weightx = 0.5; gbc.weighty = 1; gbc.fill = GridBagConstraints.BOTH;
        gbc.insets = new Insets(0, 0, 0, 0);
        center.add(spSel, gbc);

        pick.add(center, BorderLayout.CENTER);


        // ---- tab 2: import/update
        JPanel imp = new JPanel(new BorderLayout(6, 6));
        JPanel impTop = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        JButton btnLoadFile = new JButton("Nạp file");
        JButton btnImport = new JButton("Import/Update");
        JButton btnSave = new JButton("Lưu file");
        JButton btnFillFromDb = new JButton("Fill từ DB");
        impTop.add(btnLoadFile);
        impTop.add(btnImport);
        impTop.add(btnSave);
        impTop.add(btnFillFromDb);
        imp.add(impTop, BorderLayout.NORTH);

        JScrollPane spTa = new JScrollPane(taCatalogImport);
        spTa.setBorder(BorderFactory.createTitledBorder("Nội dung optionCatalog.txt"));
        imp.add(spTa, BorderLayout.CENTER);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Chọn nhanh", pick);
        tabs.addTab("Nhập/Import", imp);
        root.add(tabs, BorderLayout.CENTER);

        // -------- events
        tfCatalogSearch.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { refreshCatalogList(tfCatalogSearch.getText()); }
            @Override public void removeUpdate(DocumentEvent e) { refreshCatalogList(tfCatalogSearch.getText()); }
            @Override public void changedUpdate(DocumentEvent e) { refreshCatalogList(tfCatalogSearch.getText()); }
        });

        btnReload.addActionListener(e -> {
            loadOptionCatalogFromFile();
            if (optionCatalog.isEmpty()) {
                // fallback: từ DB
                for (OptionEntry oe : optionEntriesAll) {
                    optionCatalog.put(oe.id, oe.name != null ? oe.name : "");
                }
                saveOptionCatalogToFile();
            }
            taCatalogImport.setText(exportOptionCatalogToText());
            refreshCatalogList(tfCatalogSearch.getText());
        });

        btnAdd.addActionListener(e -> addCatalogSelectionToSelected());
        btnRemove.addActionListener(e -> removeSelectedCatalogSelection());
        btnClear.addActionListener(e -> clearSelectedCatalogSelection());
        btnToTable.addActionListener(e -> addSelectedCatalogToOptionTable());

        // Double click để add nhanh
        catalogJList.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) {
                    addCatalogSelectionToSelected();
                }
            }
        });

        // click 1 option -> fill ID + set combobox (nếu có)
        catalogJList.addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            CatalogEntry ce = catalogJList.getSelectedValue();
            if (ce == null) return;
            tfOptionId.setText(String.valueOf(ce.id));
            // thử sync combobox
            for (int i = 0; i < cbOption.getItemCount(); i++) {
                OptionEntry oe = cbOption.getItemAt(i);
                if (oe != null && oe.id == ce.id) {
                    cbOption.setSelectedIndex(i);
                    break;
                }
            }
        });

        btnLoadFile.addActionListener(e -> {
            try {
                Path p = getOptionCatalogPath();
                if (Files.exists(p)) {
                    taCatalogImport.setText(new String(Files.readAllBytes(p), StandardCharsets.UTF_8));
                } else {
                    JOptionPane.showMessageDialog(frame, "Không tìm thấy " + p.toAbsolutePath());
                }
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(frame, "Lỗi nạp file: " + ex.getMessage());
            }
        });

        btnImport.addActionListener(e -> {
            try {
                String content = taCatalogImport.getText();
                int changed = 0;
                if (content != null && !content.trim().isEmpty()) {
                    String[] lines = content.split("\\R");
                    for (String raw : lines) {
                        CatalogEntry ce = parseCatalogLine(raw);
                        if (ce == null) continue;
                        optionCatalog.put(ce.id, ce.name);
                        changed++;
                    }
                    saveOptionCatalogToFile();
                    refreshCatalogList(tfCatalogSearch.getText());
                }
                JOptionPane.showMessageDialog(frame, "Đã import/update " + changed + " dòng.");
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(frame, "Lỗi import: " + ex.getMessage());
            }
        });

        btnSave.addActionListener(e -> {
            saveOptionCatalogToFile();
            JOptionPane.showMessageDialog(frame, "Đã lưu: " + getOptionCatalogPath().toAbsolutePath());
        });

        btnFillFromDb.addActionListener(e -> {
            optionCatalog.clear();
            for (OptionEntry oe : optionEntriesAll) {
                optionCatalog.put(oe.id, oe.name != null ? oe.name : "");
            }
            saveOptionCatalogToFile();
            taCatalogImport.setText(exportOptionCatalogToText());
            refreshCatalogList(tfCatalogSearch.getText());
            JOptionPane.showMessageDialog(frame, "Đã fill từ DB templates và lưu optionCatalog.txt");
        });

        return root;
    }

    private int findRowByOptionId(int optionId) {
        for (int i = 0; i < optionTableModel.getRowCount(); i++) {
            Object v = optionTableModel.getValueAt(i, 0);
            int id = -1;
            if (v instanceof Number) id = ((Number) v).intValue();
            else {
                try { id = Integer.parseInt(String.valueOf(v)); } catch (Exception ignored) {}
            }
            if (id == optionId) return i;
        }
        return -1;
    }

    private static final class CatalogEntry {
        final int id;
        final String name;

        CatalogEntry(int id, String name) {
            this.id = id;
            this.name = name == null ? "" : name;
        }

        @Override
        public String toString() {
            // đúng format user muốn: "id<TAB>tên"
            return id + "\t" + name;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof CatalogEntry)) return false;
            return id == ((CatalogEntry) o).id;
        }

        @Override
        public int hashCode() {
            return Integer.hashCode(id);
        }
    }


    private static final class GiftCodeDbData {
        int id;
        String code;
        int countLeft;
        String detail;
        java.sql.Timestamp dateCreate;
        java.sql.Timestamp expired;
    }

    private static final class ItemEntry {
        final int id;
        final String name;
        final int type;
        final int gender;
        final int iconId;
        final String searchKey;

        ItemEntry(int id, String name, int type, int gender) {
            this(id, name, type, gender, -1);
        }

        ItemEntry(int id, String name, int type, int gender, int iconId) {
            this.id = id;
            this.name = name == null ? "" : name;
            this.type = type;
            this.gender = gender;
            this.iconId = iconId;
            this.searchKey = (id + " " + this.name + " type " + type + " gender " + gender + " icon " + iconId).toLowerCase();
        }

        @Override public String toString() {
            return id + " - " + name + " | type=" + type + " | gender=" + gender;
        }
    }

private static final class OptionEntry {
        final int id;
        final String name;
        final String searchKey;
        OptionEntry(int id, String name) {
            this.id = id;
            this.name = name == null ? "" : name;
            this.searchKey = (id + " " + this.name).toLowerCase();
        }
        @Override public String toString() {
            return id + " - " + name;
        }
    }

    private void doBroadcast() {
        String msg = taBroadcast.getText();
        if (msg == null || msg.trim().isEmpty()) {
            JOptionPane.showMessageDialog(frame, "Nội dung thông báo trống.");
            return;
        }
        String finalMsg = msg.trim();
        worker.submit(() -> {
            try {
                Service.gI().sendThongBaoAllPlayer(finalMsg);
                log("[Broadcast] " + finalMsg);
            } catch (Exception ex) {
                log("[ERROR] Broadcast: " + ex.getMessage());
            }
        });
    }

    private void doKickSelected() {
        Player p = requireSelectedPlayer();
        if (p == null) return;
        int choice = JOptionPane.showConfirmDialog(frame,
                "Kick player: " + p.name + " ?",
                "Xác nhận", JOptionPane.YES_NO_OPTION);
        if (choice != JOptionPane.YES_OPTION) return;

        worker.submit(() -> {
            try {
                if (p.getSession() != null) {
                    Client.gI().kickSession(p.getSession());
                    log("[Kick] " + p.name);
                }
            } catch (Exception ex) {
                log("[ERROR] Kick: " + ex.getMessage());
            }
        });
    }


    private void installShopManagerComboHooks() {
        try {
            tfShopItemSearch.getDocument().addDocumentListener(new DocumentListener() {
                @Override public void insertUpdate(DocumentEvent e) { refreshShopItemCombo(); }
                @Override public void removeUpdate(DocumentEvent e) { refreshShopItemCombo(); }
                @Override public void changedUpdate(DocumentEvent e) { refreshShopItemCombo(); }
            });
            cbShopItemPicker.addActionListener(e -> {
                if (shopItemComboUpdating) return;
                applySelectedShopItemFromCombo(cbShopItemPicker.getSelectedItem(), true);
            });
            cbShopItemPicker.addItemListener(e -> {
                if (shopItemComboUpdating || e.getStateChange() != java.awt.event.ItemEvent.SELECTED) return;
                applySelectedShopItemFromCombo(e.getItem(), true);
            });
            cbShopItemPicker.addPopupMenuListener(new javax.swing.event.PopupMenuListener() {
                @Override public void popupMenuWillBecomeVisible(javax.swing.event.PopupMenuEvent e) {}
                @Override public void popupMenuCanceled(javax.swing.event.PopupMenuEvent e) {}
                @Override public void popupMenuWillBecomeInvisible(javax.swing.event.PopupMenuEvent e) {
                    SwingUtilities.invokeLater(() -> applySelectedShopItemFromCombo(cbShopItemPicker.getSelectedItem(), true));
                }
            });
            if (cbShopItemPicker.isEditable()) {
                Component ed = cbShopItemPicker.getEditor().getEditorComponent();
                if (ed instanceof JTextField) {
                    JTextField editor = (JTextField) ed;
                    editor.setToolTipText("Gõ ID hoặc tên vật phẩm từ SQL item_template để lọc nhanh.");
                    editor.getDocument().addDocumentListener(new DocumentListener() {
                        @Override public void insertUpdate(DocumentEvent e) { refreshShopItemCombo(editor.getText()); }
                        @Override public void removeUpdate(DocumentEvent e) { refreshShopItemCombo(editor.getText()); }
                        @Override public void changedUpdate(DocumentEvent e) { refreshShopItemCombo(editor.getText()); }
                    });
                    editor.addKeyListener(new java.awt.event.KeyAdapter() {
                        @Override public void keyReleased(java.awt.event.KeyEvent e) {
                            if (e.getKeyCode() == java.awt.event.KeyEvent.VK_ENTER) {
                                applySelectedShopItemFromCombo(cbShopItemPicker.getSelectedItem(), true);
                            }
                        }
                    });
                    editor.addFocusListener(new java.awt.event.FocusAdapter() {
                        @Override public void focusLost(java.awt.event.FocusEvent e) {
                            applySelectedShopItemFromCombo(cbShopItemPicker.getSelectedItem(), true);
                        }
                    });
                }
            }

            tfShopOptionSearch.getDocument().addDocumentListener(new DocumentListener() {
                @Override public void insertUpdate(DocumentEvent e) { refreshShopOptionCombo(""); }
                @Override public void removeUpdate(DocumentEvent e) { refreshShopOptionCombo(""); }
                @Override public void changedUpdate(DocumentEvent e) { refreshShopOptionCombo(""); }
            });
            cbShopOptionPicker.addActionListener(e -> {
                if (shopOptionComboUpdating) return;
                applySelectedShopOptionFromCombo(cbShopOptionPicker.getSelectedItem(), true);
            });
            cbShopOptionPicker.addItemListener(e -> {
                if (shopOptionComboUpdating || e.getStateChange() != java.awt.event.ItemEvent.SELECTED) return;
                applySelectedShopOptionFromCombo(e.getItem(), true);
            });
            cbShopOptionPicker.addPopupMenuListener(new javax.swing.event.PopupMenuListener() {
                @Override public void popupMenuWillBecomeVisible(javax.swing.event.PopupMenuEvent e) {}
                @Override public void popupMenuCanceled(javax.swing.event.PopupMenuEvent e) {}
                @Override public void popupMenuWillBecomeInvisible(javax.swing.event.PopupMenuEvent e) {
                    SwingUtilities.invokeLater(() -> applySelectedShopOptionFromCombo(cbShopOptionPicker.getSelectedItem(), true));
                }
            });
            if (cbShopOptionPicker.isEditable()) {
                Component ed = cbShopOptionPicker.getEditor().getEditorComponent();
                if (ed instanceof JTextField) {
                    JTextField editor = (JTextField) ed;
                    editor.setToolTipText("Gõ ID hoặc tên option từ SQL item_option_template để lọc nhanh.");
                    editor.getDocument().addDocumentListener(new DocumentListener() {
                        @Override public void insertUpdate(DocumentEvent e) { refreshShopOptionCombo(editor.getText()); }
                        @Override public void removeUpdate(DocumentEvent e) { refreshShopOptionCombo(editor.getText()); }
                        @Override public void changedUpdate(DocumentEvent e) { refreshShopOptionCombo(editor.getText()); }
                    });
                    editor.addKeyListener(new java.awt.event.KeyAdapter() {
                        @Override public void keyReleased(java.awt.event.KeyEvent e) {
                            if (e.getKeyCode() == java.awt.event.KeyEvent.VK_ENTER) {
                                applySelectedShopOptionFromCombo(cbShopOptionPicker.getSelectedItem(), true);
                            }
                        }
                    });
                    editor.addFocusListener(new java.awt.event.FocusAdapter() {
                        @Override public void focusLost(java.awt.event.FocusEvent e) {
                            applySelectedShopOptionFromCombo(cbShopOptionPicker.getSelectedItem(), true);
                        }
                    });
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void applySelectedShopItemFromCombo(Object selected, boolean syncEditor) {
        ItemEntry entry = null;
        if (selected instanceof ItemEntry) {
            entry = (ItemEntry) selected;
        } else if (selected != null) {
            entry = findShopItemEntryByText(String.valueOf(selected));
        }
        if (entry == null) {
            try {
                Component ed = cbShopItemPicker.getEditor().getEditorComponent();
                if (ed instanceof JTextField) {
                    entry = findShopItemEntryByText(((JTextField) ed).getText());
                }
            } catch (Exception ignored) {
            }
        }
        if (entry == null) {
            return;
        }
        lastSelectedShopItem = entry;
        tfShopTempId.setText(String.valueOf(entry.id));
        lblShopEditor.setText("Đã chọn vật phẩm SQL: " + entry.toString());
        if (syncEditor && cbShopItemPicker.isEditable()) {
            boolean oldUpdating = shopItemComboUpdating;
            shopItemComboUpdating = true;
            try {
                cbShopItemPicker.setSelectedItem(entry);
                Component ed = cbShopItemPicker.getEditor().getEditorComponent();
                if (ed instanceof JTextField) {
                    ((JTextField) ed).setText(entry.toString());
                }
            } catch (Exception ignored) {
            } finally {
                shopItemComboUpdating = oldUpdating;
            }
        }
    }

    private void applySelectedShopOptionFromCombo(Object selected, boolean syncEditor) {
        OptionEntry option = null;
        if (selected instanceof OptionEntry) {
            option = (OptionEntry) selected;
        } else if (selected != null) {
            option = findShopOptionEntryByText(String.valueOf(selected));
        }
        if (option == null) {
            try {
                Component ed = cbShopOptionPicker.getEditor().getEditorComponent();
                if (ed instanceof JTextField) {
                    option = findShopOptionEntryByText(((JTextField) ed).getText());
                }
            } catch (Exception ignored) {
            }
        }
        if (option == null) {
            return;
        }
        tfShopOptionId.setText(String.valueOf(option.id));
        if (syncEditor && cbShopOptionPicker.isEditable()) {
            boolean oldUpdating = shopOptionComboUpdating;
            shopOptionComboUpdating = true;
            try {
                cbShopOptionPicker.setSelectedItem(option);
                Component ed = cbShopOptionPicker.getEditor().getEditorComponent();
                if (ed instanceof JTextField) {
                    ((JTextField) ed).setText(option.toString());
                }
            } catch (Exception ignored) {
            } finally {
                shopOptionComboUpdating = oldUpdating;
            }
        }
    }

    private void refreshShopItemCombo() {
        refreshShopItemCombo("");
    }

    private void refreshShopItemCombo(String typedText) {
        if (shopItemComboUpdating) return;
        shopItemComboUpdating = true;
        try {
            String search = tfShopItemSearch == null || tfShopItemSearch.getText() == null
                    ? "" : tfShopItemSearch.getText().trim().toLowerCase();
            String typed = typedText == null ? "" : typedText.trim().toLowerCase();
            DefaultComboBoxModel<ItemEntry> model = new DefaultComboBoxModel<>();
            int limit = 250;
            for (ItemEntry entry : shopItemEntriesAll) {
                if (entry == null) continue;
                if (!search.isEmpty() && !entry.searchKey.contains(search)) continue;
                if (!typed.isEmpty() && !entry.searchKey.contains(typed)) continue;
                model.addElement(entry);
                if (--limit == 0) break;
            }
            cbShopItemPicker.setModel(model);
            cbShopItemPicker.setSelectedItem(null);
            Component ed = cbShopItemPicker.getEditor().getEditorComponent();
            if (ed instanceof JTextField) {
                ((JTextField) ed).setText(typedText == null ? "" : typedText);
            }
            ItemEntry exactItem = findShopItemEntryByText(!typed.isEmpty() ? typedText : search);
            if (exactItem != null && (String.valueOf(exactItem.id).equals(typed) || String.valueOf(exactItem.id).equals(search))) {
                lastSelectedShopItem = exactItem;
                tfShopTempId.setText(String.valueOf(exactItem.id));
            }
            if ((!search.isEmpty() || !typed.isEmpty()) && model.getSize() > 0 && cbShopItemPicker.isShowing()) {
                cbShopItemPicker.setPopupVisible(true);
            }
        } catch (Exception ignored) {
        } finally {
            shopItemComboUpdating = false;
        }
    }

    private ItemEntry resolveSelectedShopItem() {
        String editorText = null;
        try {
            Component ed = cbShopItemPicker.getEditor().getEditorComponent();
            if (ed instanceof JTextField) {
                editorText = ((JTextField) ed).getText();
            }
        } catch (Exception ignored) {
        }
        ItemEntry byText = findShopItemEntryByText(editorText);
        if (byText != null) {
            lastSelectedShopItem = byText;
            return byText;
        }
        Object selected = cbShopItemPicker.getSelectedItem();
        if (selected instanceof ItemEntry) {
            lastSelectedShopItem = (ItemEntry) selected;
            return lastSelectedShopItem;
        }
        if (selected != null) {
            byText = findShopItemEntryByText(String.valueOf(selected));
            if (byText != null) {
                lastSelectedShopItem = byText;
                return byText;
            }
        }
        int tempId = parseInt(tfShopTempId.getText(), -1);
        if (tempId >= 0) {
            return findShopItemEntryById(tempId);
        }
        return lastSelectedShopItem;
    }

    private ItemEntry findShopItemEntryByText(String raw) {
        if (raw == null) return null;
        String text = raw.trim();
        if (text.isEmpty()) return null;
        int id = parseLeadingInt(text);
        if (id >= 0) {
            return findShopItemEntryById(id);
        }
        String lowered = text.toLowerCase();
        for (ItemEntry entry : shopItemEntriesAll) {
            if (entry == null) continue;
            if (entry.toString().equalsIgnoreCase(text) || entry.searchKey.equals(lowered)) {
                return entry;
            }
        }
        for (ItemEntry entry : shopItemEntriesAll) {
            if (entry != null && entry.searchKey.contains(lowered)) {
                return entry;
            }
        }
        return null;
    }

    private ItemEntry findShopItemEntryById(int id) {
        for (ItemEntry entry : shopItemEntriesAll) {
            if (entry != null && entry.id == id) {
                return entry;
            }
        }
        return null;
    }

    private void syncShopItemPicker(int tempId) {
        if (tempId < 0) return;
        ItemEntry entry = findShopItemEntryById(tempId);
        if (entry == null) return;
        lastSelectedShopItem = entry;
        shopItemComboUpdating = true;
        try {
            DefaultComboBoxModel<ItemEntry> model = new DefaultComboBoxModel<>();
            model.addElement(entry);
            cbShopItemPicker.setModel(model);
            cbShopItemPicker.setSelectedItem(entry);
            Component ed = cbShopItemPicker.getEditor().getEditorComponent();
            if (ed instanceof JTextField) {
                ((JTextField) ed).setText(entry.toString());
            }
        } finally {
            shopItemComboUpdating = false;
        }
    }

    private void refreshShopOptionCombo(String typedText) {
        if (shopOptionComboUpdating) return;
        shopOptionComboUpdating = true;
        try {
            String search = tfShopOptionSearch == null || tfShopOptionSearch.getText() == null
                    ? "" : tfShopOptionSearch.getText().trim().toLowerCase();
            String typed = typedText == null ? "" : typedText.trim().toLowerCase();
            DefaultComboBoxModel<OptionEntry> model = new DefaultComboBoxModel<>();
            int limit = 250;
            for (OptionEntry entry : shopOptionEntriesAll) {
                if (entry == null) continue;
                if (!search.isEmpty() && !entry.searchKey.contains(search)) continue;
                if (!typed.isEmpty() && !entry.searchKey.contains(typed)) continue;
                model.addElement(entry);
                if (--limit == 0) break;
            }
            cbShopOptionPicker.setModel(model);
            cbShopOptionPicker.setSelectedItem(null);
            Component ed = cbShopOptionPicker.getEditor().getEditorComponent();
            if (ed instanceof JTextField) {
                ((JTextField) ed).setText(typedText == null ? "" : typedText);
            }
            OptionEntry exactOption = findShopOptionEntryByText(!typed.isEmpty() ? typedText : search);
            if (exactOption != null && (String.valueOf(exactOption.id).equals(typed) || String.valueOf(exactOption.id).equals(search))) {
                tfShopOptionId.setText(String.valueOf(exactOption.id));
            }
            if ((!search.isEmpty() || !typed.isEmpty()) && model.getSize() > 0 && cbShopOptionPicker.isShowing()) {
                cbShopOptionPicker.setPopupVisible(true);
            }
        } catch (Exception ignored) {
        } finally {
            shopOptionComboUpdating = false;
        }
    }

    private void resolveSelectedShopOptionToField() {
        String editorText = null;
        try {
            Component ed = cbShopOptionPicker.getEditor().getEditorComponent();
            if (ed instanceof JTextField) {
                editorText = ((JTextField) ed).getText();
            }
        } catch (Exception ignored) {
        }
        OptionEntry option = findShopOptionEntryByText(editorText);
        if (option == null) {
            Object selected = cbShopOptionPicker.getSelectedItem();
            if (selected instanceof OptionEntry) {
                option = (OptionEntry) selected;
            } else if (selected != null) {
                option = findShopOptionEntryByText(String.valueOf(selected));
            }
        }
        if (option != null) {
            tfShopOptionId.setText(String.valueOf(option.id));
        }
    }

    private OptionEntry findShopOptionEntryByText(String raw) {
        if (raw == null) return null;
        String text = raw.trim();
        if (text.isEmpty()) return null;
        int id = parseLeadingInt(text);
        if (id >= 0) {
            for (OptionEntry entry : shopOptionEntriesAll) {
                if (entry != null && entry.id == id) return entry;
            }
        }
        String lowered = text.toLowerCase();
        for (OptionEntry entry : shopOptionEntriesAll) {
            if (entry == null) continue;
            if (entry.toString().equalsIgnoreCase(text) || entry.searchKey.equals(lowered)) return entry;
        }
        for (OptionEntry entry : shopOptionEntriesAll) {
            if (entry != null && entry.searchKey.contains(lowered)) return entry;
        }
        return null;
    }

    private String getShopOptionNameSafe(int optionId) {
        for (OptionEntry entry : shopOptionEntriesAll) {
            if (entry != null && entry.id == optionId) {
                return entry.name;
            }
        }
        return getOptionNameSafe(optionId);
    }

    private int parseLeadingInt(String text) {
        if (text == null) return -1;
        int pos = 0;
        while (pos < text.length() && Character.isWhitespace(text.charAt(pos))) pos++;
        int start = pos;
        while (pos < text.length() && Character.isDigit(text.charAt(pos))) pos++;
        if (pos > start) {
            return parseInt(text.substring(start, pos), -1);
        }
        return -1;
    }

    private void doDeleteSelectedShopItem(boolean reloadRuntime) {
        int selectedRow = shopItemTable.getSelectedRow();
        if (selectedRow < 0) {
            JOptionPane.showMessageDialog(frame, "Bạn chưa chọn vật phẩm shop cần xóa.");
            return;
        }
        int modelRow = shopItemTable.convertRowIndexToModel(selectedRow);
        int itemShopId = parseInt(String.valueOf(shopItemTableModel.getValueAt(modelRow, 0)), -1);
        String itemName = String.valueOf(shopItemTableModel.getValueAt(modelRow, 2));
        if (itemShopId <= 0) {
            JOptionPane.showMessageDialog(frame, "item_shop_id không hợp lệ.");
            return;
        }
        int choice = JOptionPane.showConfirmDialog(frame,
                "Xóa vật phẩm shop id=" + itemShopId + " - " + itemName + " ?\nOption của vật phẩm này cũng sẽ bị xóa.",
                "Xác nhận xóa vật phẩm shop", JOptionPane.YES_NO_OPTION);
        if (choice != JOptionPane.YES_OPTION) return;
        worker.submit(() -> {
            try {
                boolean deleted = ShopManagerDAO.deleteShopItem(itemShopId);
                log("[ShopManager] Delete item_shop id=" + itemShopId + " result=" + deleted);
                SwingUtilities.invokeLater(() -> {
                    JOptionPane.showMessageDialog(frame, deleted ? "Đã xóa vật phẩm shop." : "Không tìm thấy vật phẩm shop để xóa.");
                    loadShopManagerItems();
                    if (reloadRuntime) {
                        doReloadRuntimeDatabase();
                    }
                });
            } catch (Exception ex) {
                log("[ERROR] Delete shop item: " + ex.getMessage());
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(frame, "Xóa shop lỗi: " + ex.getMessage()));
            }
        });
    }

    private void loadShopManagerData() {
        worker.submit(() -> {
            try {
                List<ShopManagerDAO.ItemTemplateInfo> sqlItems = ShopManagerDAO.listItemTemplates();
                List<ShopManagerDAO.OptionTemplateInfo> sqlOptions = ShopManagerDAO.listOptionTemplates();
                List<ShopManagerDAO.ShopInfo> shops = ShopManagerDAO.listShops();
                SwingUtilities.invokeLater(() -> {
                    shopItemEntriesAll.clear();
                    for (ShopManagerDAO.ItemTemplateInfo item : sqlItems) {
                        shopItemEntriesAll.add(new ItemEntry(item.id, item.name, item.type, item.gender, findRuntimeItemIconId(item.id)));
                    }
                    shopOptionEntriesAll.clear();
                    for (ShopManagerDAO.OptionTemplateInfo option : sqlOptions) {
                        shopOptionEntriesAll.add(new OptionEntry(option.id, option.name));
                    }
                    refreshShopItemCombo();
                    refreshAdminGiveItemCombo("");
                    refreshShopOptionCombo("");
                    DefaultComboBoxModel<ShopManagerDAO.ShopInfo> model = new DefaultComboBoxModel<>();
                    for (ShopManagerDAO.ShopInfo shop : shops) {
                        model.addElement(shop);
                    }
                    cbShopManagerShop.setModel(model);
                    if (model.getSize() > 0) {
                        cbShopManagerShop.setSelectedIndex(0);
                    }
                    loadShopManagerTabs();
                });
            } catch (Exception ex) {
                log("[ERROR] Load shop list: " + ex.getMessage());
            }
        });
    }

    private void loadShopManagerTabs() {
        ShopManagerDAO.ShopInfo shop = (ShopManagerDAO.ShopInfo) cbShopManagerShop.getSelectedItem();
        if (shop == null) {
            cbShopManagerTab.setModel(new DefaultComboBoxModel<>());
            return;
        }
        worker.submit(() -> {
            try {
                List<ShopManagerDAO.TabInfo> tabs = ShopManagerDAO.listTabs(shop.shopId);
                SwingUtilities.invokeLater(() -> {
                    DefaultComboBoxModel<ShopManagerDAO.TabInfo> model = new DefaultComboBoxModel<>();
                    for (ShopManagerDAO.TabInfo tab : tabs) {
                        model.addElement(tab);
                    }
                    cbShopManagerTab.setModel(model);
                    if (model.getSize() > 0) {
                        cbShopManagerTab.setSelectedIndex(0);
                    }
                    loadShopManagerItems();
                });
            } catch (Exception ex) {
                log("[ERROR] Load shop tabs: " + ex.getMessage());
            }
        });
    }

    private void loadShopManagerItems() {
        ShopManagerDAO.TabInfo tab = (ShopManagerDAO.TabInfo) cbShopManagerTab.getSelectedItem();
        if (tab == null) {
            shopItemTableModel.setRowCount(0);
            return;
        }
        worker.submit(() -> {
            try {
                List<ShopManagerDAO.ShopItemRow> items = ShopManagerDAO.listItemsByTab(tab.tabId);
                SwingUtilities.invokeLater(() -> {
                    shopItemTableModel.setRowCount(0);
                    for (ShopManagerDAO.ShopItemRow item : items) {
                        shopItemTableModel.addRow(new Object[]{item.itemShopId, item.tempId, item.itemName, item.iconId, item.cost,
                                item.typeSell, item.iconSpec, item.isNew, item.isSell, item.options.size()});
                    }
                    resetShopEditor();
                });
            } catch (Exception ex) {
                log("[ERROR] Load shop items: " + ex.getMessage());
            }
        });
    }

    private void fillShopEditorFromSelection() {
        int viewRow = shopItemTable.getSelectedRow();
        if (viewRow < 0) {
            return;
        }
        int row = shopItemTable.convertRowIndexToModel(viewRow);
        Object idObj = shopItemTableModel.getValueAt(row, 0);
        Object tempObj = shopItemTableModel.getValueAt(row, 1);
        Object costObj = shopItemTableModel.getValueAt(row, 4);
        Object typeSellObj = shopItemTableModel.getValueAt(row, 5);
        Object iconSpecObj = shopItemTableModel.getValueAt(row, 6);
        Object isNewObj = shopItemTableModel.getValueAt(row, 7);
        Object isSellObj = shopItemTableModel.getValueAt(row, 8);
        tfShopTempId.setText(String.valueOf(tempObj));
        syncShopItemPicker(parseInt(String.valueOf(tempObj), -1));
        tfShopCost.setText(String.valueOf(costObj));
        tfShopTypeSell.setText(String.valueOf(typeSellObj));
        tfShopIconSpec.setText(String.valueOf(iconSpecObj));
        cbShopIsNew.setSelected(Boolean.parseBoolean(String.valueOf(isNewObj)));
        cbShopIsSell.setSelected(Boolean.parseBoolean(String.valueOf(isSellObj)));
        lblShopEditor.setText("Đang sửa item_shop id=" + idObj + " | temp_id=" + tempObj);

        ShopManagerDAO.TabInfo tab = (ShopManagerDAO.TabInfo) cbShopManagerTab.getSelectedItem();
        if (tab == null) {
            return;
        }
        worker.submit(() -> {
            try {
                List<ShopManagerDAO.ShopItemRow> items = ShopManagerDAO.listItemsByTab(tab.tabId);
                int id = parseInt(String.valueOf(idObj), 0);
                ShopManagerDAO.ShopItemRow selected = null;
                for (ShopManagerDAO.ShopItemRow item : items) {
                    if (item.itemShopId == id) {
                        selected = item;
                        break;
                    }
                }
                final ShopManagerDAO.ShopItemRow finalSelected = selected;
                SwingUtilities.invokeLater(() -> {
                    shopOptionTableModel.setRowCount(0);
                    if (finalSelected != null) {
                        for (ShopManagerDAO.ItemOptionRow option : finalSelected.options) {
                            shopOptionTableModel.addRow(new Object[]{option.optionId, option.optionName, option.param});
                        }
                    }
                });
            } catch (Exception ex) {
                log("[ERROR] Load item options: " + ex.getMessage());
            }
        });
    }

    private void resetShopEditor() {
        shopItemTable.clearSelection();
        tfShopItemSearch.setText("");
        lastSelectedShopItem = null;
        tfShopTempId.setText("0");
        refreshShopItemCombo();
        tfShopCost.setText("0");
        tfShopTypeSell.setText("0");
        tfShopIconSpec.setText("0");
        cbShopIsNew.setSelected(false);
        cbShopIsSell.setSelected(true);
        tfShopOptionSearch.setText("");
        tfShopOptionId.setText("0");
        refreshShopOptionCombo("");
        tfShopOptionParam.setText("0");
        shopOptionTableModel.setRowCount(0);
        lblShopEditor.setText("Đang tạo vật phẩm shop mới");
    }

    private void addOrUpdateShopOption() {
        resolveSelectedShopOptionToField();
        int optionId = parseInt(tfShopOptionId.getText(), -1);
        int param = parseInt(tfShopOptionParam.getText(), 0);
        if (optionId < 0) {
            JOptionPane.showMessageDialog(frame, "Option shop không hợp lệ");
            return;
        }
        String optionName = getShopOptionNameSafe(optionId);
        for (int i = 0; i < shopOptionTableModel.getRowCount(); i++) {
            int rowId = parseInt(String.valueOf(shopOptionTableModel.getValueAt(i, 0)), -1);
            if (rowId == optionId) {
                shopOptionTableModel.setValueAt(optionName, i, 1);
                shopOptionTableModel.setValueAt(param, i, 2);
                return;
            }
        }
        shopOptionTableModel.addRow(new Object[]{optionId, optionName, param});
    }

    private void removeSelectedShopOption() {
        int row = shopOptionTable.getSelectedRow();
        if (row >= 0) {
            shopOptionTableModel.removeRow(row);
        }
    }

    private void doSaveShopItem() {
        ShopManagerDAO.TabInfo tab = (ShopManagerDAO.TabInfo) cbShopManagerTab.getSelectedItem();
        if (tab == null) {
            JOptionPane.showMessageDialog(frame, "Bạn chưa chọn tab shop.");
            return;
        }
        ShopManagerDAO.ShopItemRow row = new ShopManagerDAO.ShopItemRow();
        int selectedRow = shopItemTable.getSelectedRow();
        if (selectedRow >= 0) {
            int modelRow = shopItemTable.convertRowIndexToModel(selectedRow);
            row.itemShopId = parseInt(String.valueOf(shopItemTableModel.getValueAt(modelRow, 0)), 0);
        }
        ItemEntry selectedShopItem = resolveSelectedShopItem();
        if (selectedShopItem != null) {
            tfShopTempId.setText(String.valueOf(selectedShopItem.id));
        }
        row.tabId = tab.tabId;
        row.tempId = parseInt(tfShopTempId.getText(), -1);
        row.cost = parseInt(tfShopCost.getText(), 0);
        row.typeSell = parseInt(tfShopTypeSell.getText(), 0);
        row.iconSpec = parseInt(tfShopIconSpec.getText(), 0);
        row.isNew = cbShopIsNew.isSelected();
        row.isSell = cbShopIsSell.isSelected();
        if (row.tempId < 0) {
            JOptionPane.showMessageDialog(frame, "Temp ID không hợp lệ.");
            return;
        }
        for (int i = 0; i < shopOptionTableModel.getRowCount(); i++) {
            ShopManagerDAO.ItemOptionRow option = new ShopManagerDAO.ItemOptionRow();
            option.optionId = parseInt(String.valueOf(shopOptionTableModel.getValueAt(i, 0)), -1);
            option.optionName = String.valueOf(shopOptionTableModel.getValueAt(i, 1));
            option.param = parseInt(String.valueOf(shopOptionTableModel.getValueAt(i, 2)), 0);
            if (option.optionId >= 0) {
                row.options.add(option);
            }
        }

        worker.submit(() -> {
            try {
                int itemShopId = ShopManagerDAO.saveShopItem(row);
                log("[ShopManager] Saved item_shop id=" + itemShopId + " temp_id=" + row.tempId + " tab=" + tab.tabId);
                SwingUtilities.invokeLater(() -> {
                    JOptionPane.showMessageDialog(frame, "Đã lưu item_shop id=" + itemShopId + ". Bạn có thể bấm Reload SQL để áp dụng runtime.");
                    loadShopManagerItems();
                });
            } catch (Exception ex) {
                log("[ERROR] Save shop item: " + ex.getMessage());
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(frame, "Lưu shop lỗi: " + ex.getMessage()));
            }
        });
    }

    private Player requireSelectedPlayer() {
        Player p = playerJList.getSelectedValue();
        if (p == null) {
            JOptionPane.showMessageDialog(frame, "Bạn chưa chọn người chơi.");
            return null;
        }
        return p;
    }

    // FIX(UI): tinh chỉnh giao diện tổng thể để panel dễ nhìn và nút bấm rộng hơn.
    private void applyGlobalStyling() {
        Font baseFont = new Font("Segoe UI", Font.PLAIN, 12);
        Font boldFont = baseFont.deriveFont(Font.BOLD, 12.5f);
        applyStyleRecursive(this.frame.getRootPane(), baseFont, boldFont);
        this.logArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        this.logArea.setMargin(new Insets(8, 8, 8, 8));
        this.optionTable.setRowHeight(Math.max(this.optionTable.getRowHeight(), 24));
        this.shopItemTable.setRowHeight(Math.max(this.shopItemTable.getRowHeight(), 24));
        this.shopOptionTable.setRowHeight(Math.max(this.shopOptionTable.getRowHeight(), 24));
        this.giftCodeItemTable.setRowHeight(Math.max(this.giftCodeItemTable.getRowHeight(), 24));
        this.giftCodeOptionTable.setRowHeight(Math.max(this.giftCodeOptionTable.getRowHeight(), 24));
        this.giftCodeManageTable.setRowHeight(Math.max(this.giftCodeManageTable.getRowHeight(), 24));
        this.shieldIpTable.setRowHeight(Math.max(this.shieldIpTable.getRowHeight(), 24));
        this.shieldBlockedTable.setRowHeight(Math.max(this.shieldBlockedTable.getRowHeight(), 24));
        this.playerJList.setFixedCellHeight(28);
        this.playerJList.setSelectionBackground(new Color(220, 235, 255));
        this.playerJList.setSelectionForeground(Color.BLACK);
    }

    private void applyStyleRecursive(Component component, Font baseFont, Font boldFont) {
        if (component == null) {
            return;
        }
        if (component instanceof JPanel) {
            component.setBackground(new Color(245, 247, 250));
        }
        if (component instanceof JButton) {
            JButton button = (JButton) component;
            button.setFont(boldFont);
            button.setFocusable(false);
            button.setMargin(new Insets(3, 8, 3, 8));
            Dimension pref = button.getPreferredSize();
            button.setPreferredSize(new Dimension(Math.max(pref.width, 72), Math.max(pref.height, 28)));
        } else if (component instanceof JTextField) {
            JTextField field = (JTextField) component;
            field.setFont(baseFont);
            field.setMargin(new Insets(2, 5, 2, 5));
            Dimension pref = field.getPreferredSize();
            field.setPreferredSize(new Dimension(pref.width, Math.max(pref.height, 26)));
        } else if (component instanceof JComboBox) {
            component.setFont(baseFont);
            Dimension pref = component.getPreferredSize();
            component.setPreferredSize(new Dimension(pref.width, Math.max(pref.height, 26)));
        } else if (component instanceof JTable) {
            JTable table = (JTable) component;
            table.setFont(baseFont);
            table.setRowHeight(Math.max(table.getRowHeight(), 24));
            if (table.getTableHeader() != null) {
                table.getTableHeader().setFont(boldFont);
                table.getTableHeader().setPreferredSize(new Dimension(table.getTableHeader().getPreferredSize().width, 26));
            }
        } else if (component instanceof JTextArea || component instanceof JLabel || component instanceof JCheckBox
                || component instanceof JList || component instanceof JTabbedPane) {
            component.setFont(baseFont);
        }

        if (component instanceof JComponent) {
            JComponent jc = (JComponent) component;
            javax.swing.border.Border border = jc.getBorder();
            if (border instanceof javax.swing.border.TitledBorder) {
                javax.swing.border.TitledBorder tb = (javax.swing.border.TitledBorder) border;
                tb.setTitleFont(boldFont);
                tb.setTitleColor(new Color(35, 55, 90));
                jc.setBorder(BorderFactory.createCompoundBorder(
                        tb,
                        new EmptyBorder(6, 8, 8, 8)
                ));
            }
        }

        if (component instanceof Container) {
            for (Component child : ((Container) component).getComponents()) {
                applyStyleRecursive(child, baseFont, boldFont);
            }
        }
    }

    // ------------------------- logging -------------------------

    private void hookConsoleToLog() {
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;

        PrintStream teeOut = new PrintStream(new TeeOutputStream(originalOut, new SwingOutputStream(this::appendLog)), true, StandardCharsets.UTF_8);
        PrintStream teeErr = new PrintStream(new TeeOutputStream(originalErr, new SwingOutputStream(this::appendLog)), true, StandardCharsets.UTF_8);

        System.setOut(teeOut);
        System.setErr(teeErr);
    }

    private void log(String s) {
        appendLog(s + "\n");
    }

    private void appendLog(String text) {
        if (text == null || text.isEmpty()) return;
        SwingUtilities.invokeLater(() -> {
            logArea.append(text);
            // keep tail to avoid memory blowup
            int max = 200_000;
            if (logArea.getDocument().getLength() > max) {
                try {
                    logArea.getDocument().remove(0, logArea.getDocument().getLength() - max);
                } catch (Exception ignored) {
                }
            }
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }

    // ------------------------- util -------------------------

    private static int parseInt(String s, int def) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return def;
        }
    }

    private static long parseLong(String s, long def) {
        try {
            return Long.parseLong(s.trim());
        } catch (Exception e) {
            return def;
        }
    }

    private static String formatSigned(long n) {
        return (n >= 0 ? "+" : "") + n;
    }

    private static String formatNumber(long n) {
        return new DecimalFormat("#,###").format(n);
    }

    // ------------------------- nested classes -------------------------

    private static final class PlayerCellRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
            super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            if (value instanceof Player) {
                Player p = (Player) value;
                int vnd = (p.getSession() != null) ? p.getSession().vnd : 0;
                int item457 = PlayerItemAuditService.gI().countWatchedItemTotal(p);
                setText(p.name + "  |  id=" + p.id + "  |  vnd=" + vnd + "  |  457=" + item457);
            }
            return this;
        }
    }

    private static final class SwingOutputStream extends OutputStream {
        private final java.util.function.Consumer<String> consumer;
        private final StringBuilder buffer = new StringBuilder(256);

        private SwingOutputStream(java.util.function.Consumer<String> consumer) {
            this.consumer = consumer;
        }

        @Override
        public void write(int b) {
            if (b == '\n') {
                flushBuffer();
            } else {
                buffer.append((char) b);
            }
        }

        @Override
        public void flush() {
            flushBuffer();
        }

        private void flushBuffer() {
            if (buffer.length() == 0) return;
            consumer.accept(buffer.toString() + "\n");
            buffer.setLength(0);
        }
    }

    private static final class TeeOutputStream extends OutputStream {
        private final OutputStream a;
        private final OutputStream b;

        private TeeOutputStream(OutputStream a, OutputStream b) {
            this.a = a;
            this.b = b;
        }

        @Override
        public void write(int x) {
            try {
                a.write(x);
            } catch (Exception ignored) {
            }
            try {
                b.write(x);
            } catch (Exception ignored) {
            }
        }

        @Override
        public void flush() {
            try { a.flush(); } catch (Exception ignored) {}
            try { b.flush(); } catch (Exception ignored) {}
        }
    }
}
