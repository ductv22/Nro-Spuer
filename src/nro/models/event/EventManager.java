package nro.models.event;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import nro.models.boss.Boss;
import nro.models.boss.Boss_Manager.BossManager;
import nro.models.boss.Boss_Manager.ChristmasEventManager;
import nro.models.boss.Boss_Manager.HalloweenEventManager;
import nro.models.boss.Boss_Manager.HungVuongEventManager;
import nro.models.boss.Boss_Manager.LunarNewYearEventManager;
import nro.models.boss.Boss_Manager.TrungThuEventManager;
import nro.models.event_list.TopUp;
import nro.models.event_list.TrungThu;
import nro.models.event_list.HungVuong;
import nro.models.event_list.Christmas;
import nro.models.event_list.Halloween;
import nro.models.event_list.LunarNewYear;
import nro.models.event_list.Default;
import nro.models.event_list.InternationalWomensDay;
import nro.models.map.Map;
import nro.models.map.Zone;
import nro.models.map.ItemMap;
import nro.models.map.service.ItemMapService;
import nro.models.server.Client;
import nro.models.npc.Npc;
import nro.models.player.Player;
import nro.models.server.Manager;
import nro.models.services.Service;
import nro.models.utils.Logger;

/**
 * EventManager:
 * - Quản lý trạng thái event toàn server.
 * - Hỗ trợ apply nóng từ panel admin: bật 1 event, ẩn/hiện NPC theo flag,
 *   spawn boss/NPC event mới và refresh map cho người chơi online.
 */
public class EventManager {

    public static final String EVENT_NONE = "NONE";
    public static final String EVENT_LUNAR = "LUNNAR_NEW_YEAR";
    public static final String EVENT_IWD = "INTERNATIONAL_WOMANS_DAY";
    public static final String EVENT_HALLOWEEN = "HALLOWEEN";
    public static final String EVENT_CHRISTMAS = "CHRISTMAS";
    public static final String EVENT_HUNG_VUONG = "HUNG_VUONG";
    public static final String EVENT_TRUNG_THU = "TRUNG_THU";
    public static final String EVENT_TOP_UP = "TOP_UP";

    private static final String CONFIG_FILE = "events.properties";

    private static EventManager instance;

    public static boolean LUNNAR_NEW_YEAR = false;
    public static boolean INTERNATIONAL_WOMANS_DAY = false;
    public static boolean CHRISTMAS = false;
    public static boolean HALLOWEEN = false;
    public static boolean HUNG_VUONG = false;
    public static boolean TRUNG_THU = false;
    public static boolean TOP_UP = false;

    // FIX(EVENT_RUNTIME_DEFAULTS): Bổ sung luôn NPC id động của event để có thể ẩn/hiện runtime.
    private static String NPCS_LUNAR = "49,66,72,84";
    private static String NPCS_IWD = "";
    private static String NPCS_HALLOWEEN = "";
    private static String NPCS_CHRISTMAS = "";
    // FIX(HUNG_VUONG_EVENT_NPCS): Sự kiện Giỗ Tổ dùng riêng 3 NPC runtime.
    // FIX(HUNG_VUONG_NOI_BANH_NPC): Bổ sung thêm NPC 93 (Nồi Bánh) vào cụm NPC runtime của event.
    private static String NPCS_HUNG_VUONG = "52,75,93,86";
    private static String NPCS_TRUNG_THU = "111,68,80";
    private static String NPCS_TOP_UP = "";

    // Các vật phẩm rơi ngoài map của sự kiện Trung Thu. Khi tắt event ở panel,
    // các item này sẽ bị xoá ngay khỏi map để người chơi không nhặt tiếp.
    private static final int[] TRUNG_THU_EVENT_ITEM_IDS = {1045, 888, 889, 886, 887, 1312};

    public static final class EventOption {
        public final String key;
        public final String label;

        public EventOption(String key, String label) {
            this.key = key;
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public static EventManager gI() {
        if (instance == null) {
            instance = new EventManager();
        }
        return instance;
    }

    public void init() {
        loadConfigOrCreateDefault();

        // FIX(EVENT_RUNTIME_INIT): Không remove NPC khỏi map.npcs nữa.
        // Việc ẩn/hiện sẽ được xử lý động qua NpcManager.getNpcsByMapPlayer(...).
        // Như vậy admin có thể bật lại event nóng mà không cần restart server.
        new Default().init();
        initEnabledEventsRuntime();
    }

    public synchronized List<EventOption> getAdminEventOptions() {
        List<EventOption> options = new ArrayList<>();
        options.add(new EventOption(EVENT_NONE, "Không có sự kiện"));
        options.add(new EventOption(EVENT_LUNAR, "Sự kiện Tết"));
        options.add(new EventOption(EVENT_TRUNG_THU, "Sự kiện Trung Thu"));
        options.add(new EventOption(EVENT_HALLOWEEN, "Sự kiện Halloween"));
        options.add(new EventOption(EVENT_CHRISTMAS, "Sự kiện Noel"));
        options.add(new EventOption(EVENT_IWD, "Sự kiện Quốc tế Phụ nữ"));
        options.add(new EventOption(EVENT_HUNG_VUONG, "Sự kiện Hùng Vương"));
        options.add(new EventOption(EVENT_TOP_UP, "Sự kiện Nạp Thẻ"));
        return options;
    }

    public synchronized String getCurrentSingleEventKey() {
        if (LUNNAR_NEW_YEAR) {
            return EVENT_LUNAR;
        }
        if (TRUNG_THU) {
            return EVENT_TRUNG_THU;
        }
        if (HALLOWEEN) {
            return EVENT_HALLOWEEN;
        }
        if (CHRISTMAS) {
            return EVENT_CHRISTMAS;
        }
        if (INTERNATIONAL_WOMANS_DAY) {
            return EVENT_IWD;
        }
        if (HUNG_VUONG) {
            return EVENT_HUNG_VUONG;
        }
        if (TOP_UP) {
            return EVENT_TOP_UP;
        }
        return EVENT_NONE;
    }

    public synchronized String getCurrentSingleEventLabel() {
        String key = getCurrentSingleEventKey();
        for (EventOption option : getAdminEventOptions()) {
            if (option.key.equals(key)) {
                return option.label;
            }
        }
        return "Không có sự kiện";
    }

    public synchronized String applySingleEventRuntime(String selectionKey) {
        String key = normalizeActive(selectionKey);

        // FIX(EVENT_RUNTIME_SWITCH): Mỗi lần apply sẽ dọn boss event cũ, set lại flags,
        // spawn lại event mới và refresh map cho toàn bộ người chơi online.
        clearEventBosses();
        disableAllSingleEvents();
        switch (key) {
            case EVENT_LUNAR -> LUNNAR_NEW_YEAR = true;
            case EVENT_IWD -> INTERNATIONAL_WOMANS_DAY = true;
            case EVENT_HALLOWEEN -> HALLOWEEN = true;
            case EVENT_CHRISTMAS -> CHRISTMAS = true;
            case EVENT_HUNG_VUONG -> HUNG_VUONG = true;
            case EVENT_TRUNG_THU -> TRUNG_THU = true;
            case EVENT_TOP_UP -> TOP_UP = true;
            default -> {
            }
        }

        cleanupDisabledEventRuntimeObjects();
        saveConfig();
        restoreConfiguredEventNpcReferences();
        initEnabledEventsRuntime();
        refreshOnlinePlayersMapInfo();
        Service.gI().sendThongBaoAllPlayer("[Sự kiện] Máy chủ vừa áp dụng: " + getCurrentSingleEventLabel());
        return getCurrentSingleEventLabel();
    }

    public boolean isNpcVisible(int npcId) {
        if (getNpcIdsForEvent(EVENT_LUNAR).contains(npcId)) {
            return LUNNAR_NEW_YEAR;
        }
        if (getNpcIdsForEvent(EVENT_IWD).contains(npcId)) {
            return INTERNATIONAL_WOMANS_DAY;
        }
        if (getNpcIdsForEvent(EVENT_HALLOWEEN).contains(npcId)) {
            return HALLOWEEN;
        }
        if (getNpcIdsForEvent(EVENT_CHRISTMAS).contains(npcId)) {
            return CHRISTMAS;
        }
        if (getNpcIdsForEvent(EVENT_HUNG_VUONG).contains(npcId)) {
            return HUNG_VUONG;
        }
        if (getNpcIdsForEvent(EVENT_TRUNG_THU).contains(npcId)) {
            return TRUNG_THU;
        }
        if (getNpcIdsForEvent(EVENT_TOP_UP).contains(npcId)) {
            return TOP_UP;
        }
        return true;
    }

    private void initEnabledEventsRuntime() {
        if (LUNNAR_NEW_YEAR) {
            new LunarNewYear().init();
        }
        if (INTERNATIONAL_WOMANS_DAY) {
            new InternationalWomensDay().init();
        }
        if (HALLOWEEN) {
            new Halloween().init();
        }
        if (CHRISTMAS) {
            new Christmas().init();
        }
        if (HUNG_VUONG) {
            new HungVuong().init();
        }
        if (TRUNG_THU) {
            new TrungThu().init();
        }
        if (TOP_UP) {
            new TopUp().init();
        }
    }

    private void disableAllSingleEvents() {
        LUNNAR_NEW_YEAR = false;
        INTERNATIONAL_WOMANS_DAY = false;
        HALLOWEEN = false;
        CHRISTMAS = false;
        HUNG_VUONG = false;
        TRUNG_THU = false;
        TOP_UP = false;
    }

    private void clearEventBosses() {
        clearBossManager(LunarNewYearEventManager.gI());
        clearBossManager(HalloweenEventManager.gI());
        clearBossManager(ChristmasEventManager.gI());
        clearBossManager(HungVuongEventManager.gI());
        clearBossManager(TrungThuEventManager.gI());
    }

    private void clearBossManager(BossManager manager) {
        try {
            List<Boss> copy = new ArrayList<>(manager.getBosses());
            for (Boss boss : copy) {
                if (boss != null) {
                    try {
                        boss.leaveMapNew();
                    } catch (Exception ignored) {
                    }
                }
            }
            manager.getBosses().clear();
        } catch (Exception e) {
            Logger.logException(EventManager.class, e);
        }
    }

    private void restoreConfiguredEventNpcReferences() {
        try {
            Set<Integer> enabledNpcIds = new HashSet<>();
            if (LUNNAR_NEW_YEAR) {
                enabledNpcIds.addAll(getNpcIdsForEvent(EVENT_LUNAR));
            }
            if (INTERNATIONAL_WOMANS_DAY) {
                enabledNpcIds.addAll(getNpcIdsForEvent(EVENT_IWD));
            }
            if (HALLOWEEN) {
                enabledNpcIds.addAll(getNpcIdsForEvent(EVENT_HALLOWEEN));
            }
            if (CHRISTMAS) {
                enabledNpcIds.addAll(getNpcIdsForEvent(EVENT_CHRISTMAS));
            }
            if (HUNG_VUONG) {
                enabledNpcIds.addAll(getNpcIdsForEvent(EVENT_HUNG_VUONG));
            }
            if (TRUNG_THU) {
                enabledNpcIds.addAll(getNpcIdsForEvent(EVENT_TRUNG_THU));
            }
            if (TOP_UP) {
                enabledNpcIds.addAll(getNpcIdsForEvent(EVENT_TOP_UP));
            }
            if (enabledNpcIds.isEmpty()) {
                return;
            }
            for (Npc npc : Manager.NPCS) {
                if (npc == null || npc.map == null) {
                    continue;
                }
                if (!enabledNpcIds.contains(npc.tempId)) {
                    continue;
                }
                if (!npc.map.npcs.contains(npc)) {
                    npc.map.npcs.add(npc);
                }
            }
        } catch (Exception e) {
            Logger.logException(EventManager.class, e);
        }
    }


    /**
     * Dọn tài nguyên runtime khi admin tắt/chuyển event từ panel.
     * Không đụng tới dữ liệu hành trang/DB của người chơi, chỉ xoá vật phẩm đang nằm ngoài map.
     */
    private void cleanupDisabledEventRuntimeObjects() {
        if (!TRUNG_THU) {
            removeEventItemsFromAllZones(TRUNG_THU_EVENT_ITEM_IDS);
        }
    }

    private void removeEventItemsFromAllZones(int[] itemIds) {
        if (itemIds == null || itemIds.length == 0) {
            return;
        }
        Set<Integer> ids = new HashSet<>();
        for (int id : itemIds) {
            ids.add(id);
        }
        try {
            for (Map map : Manager.MAPS) {
                if (map == null || map.zones == null) {
                    continue;
                }
                for (Zone zone : map.zones) {
                    if (zone == null || zone.items == null || zone.items.isEmpty()) {
                        continue;
                    }
                    List<ItemMap> copy = new ArrayList<>(zone.items);
                    for (ItemMap itemMap : copy) {
                        if (itemMap == null || itemMap.itemTemplate == null) {
                            continue;
                        }
                        if (ids.contains(itemMap.itemTemplate.id)) {
                            ItemMapService.gI().removeItemMapAndSendClient(itemMap);
                        }
                    }
                }
            }
        } catch (Exception e) {
            Logger.logException(EventManager.class, e);
        }
    }

    public static boolean isTrungThuEventItem(int itemId) {
        for (int id : TRUNG_THU_EVENT_ITEM_IDS) {
            if (id == itemId) {
                return true;
            }
        }
        return false;
    }

    public boolean isTrungThuShopTag(String tagName) {
        return tagName != null && tagName.startsWith("TRUNG_THU_");
    }

    private void syncEventNpcVisibility(Player player) {
        if (player == null) {
            return;
        }
        try {
            Set<Integer> npcIds = getAllConfiguredEventNpcIds();
            for (int npcId : npcIds) {
                Service.gI().sendHideNpc(player, npcId, !isNpcVisible(npcId));
            }
        } catch (Exception e) {
            Logger.logException(EventManager.class, e);
        }
    }

    private Set<Integer> getAllConfiguredEventNpcIds() {
        Set<Integer> ids = new HashSet<>();
        ids.addAll(getNpcIdsForEvent(EVENT_LUNAR));
        ids.addAll(getNpcIdsForEvent(EVENT_IWD));
        ids.addAll(getNpcIdsForEvent(EVENT_HALLOWEEN));
        ids.addAll(getNpcIdsForEvent(EVENT_CHRISTMAS));
        ids.addAll(getNpcIdsForEvent(EVENT_HUNG_VUONG));
        ids.addAll(getNpcIdsForEvent(EVENT_TRUNG_THU));
        ids.addAll(getNpcIdsForEvent(EVENT_TOP_UP));
        return ids;
    }

    private void refreshOnlinePlayersMapInfo() {
        List<Player> players = new ArrayList<>(Client.gI().getPlayers());
        for (Player player : players) {
            try {
                if (player == null || player.zone == null || player.getSession() == null) {
                    continue;
                }
                // FIX(EVENT_RUNTIME_REFRESH_MAP): clearMap + mapInfo để NPC event hiện/ẩn ngay
                // mà không cần người chơi out game hoặc đổi map thủ công.
                syncEventNpcVisibility(player);
                Service.gI().clearMap(player);
                player.zone.mapInfo(player);
                syncEventNpcVisibility(player);
                Service.gI().Send_Info_NV(player);
                Service.gI().point(player);
            } catch (Exception e) {
                Logger.logException(EventManager.class, e);
            }
        }
    }

    private Set<Integer> getNpcIdsForEvent(String eventKey) {
        Set<Integer> ids = new HashSet<>();
        switch (normalizeActive(eventKey)) {
            case EVENT_LUNAR -> ids.addAll(parseNpcList(NPCS_LUNAR));
            case EVENT_IWD -> ids.addAll(parseNpcList(NPCS_IWD));
            case EVENT_HALLOWEEN -> ids.addAll(parseNpcList(NPCS_HALLOWEEN));
            case EVENT_CHRISTMAS -> ids.addAll(parseNpcList(NPCS_CHRISTMAS));
            case EVENT_HUNG_VUONG -> ids.addAll(parseNpcList(NPCS_HUNG_VUONG));
            case EVENT_TRUNG_THU -> ids.addAll(parseNpcList(NPCS_TRUNG_THU));
            case EVENT_TOP_UP -> ids.addAll(parseNpcList(NPCS_TOP_UP));
            default -> {
            }
        }
        // FIX(EVENT_RUNTIME_DYNAMIC_NPC_IDS): Bổ sung id động để config cũ/trống vẫn bật-tắt đúng.
        switch (normalizeActive(eventKey)) {
            case EVENT_LUNAR -> {
                ids.add(49); // DUONG_TANG
                ids.add(66); // NOI_BANH
                ids.add(72); // CAY_NEU
                ids.add(84); // XE_NUOC_MIA
            }
//            case EVENT_IWD -> ids.add(81);
            case EVENT_CHRISTMAS -> ids.add(5); // SANTA
            case EVENT_HUNG_VUONG -> {
                // FIX(HUNG_VUONG_EVENT_NPCS): đảm bảo panel bật/tắt nóng đúng đủ 3 NPC của sự kiện.
                ids.add(52);  // Vua Hùng
                ids.add(75);  // Thỏ Đỏ ChiChi - shop sự kiện Hùng Vương
                ids.add(93);  // Bulma Bunny - đổi điểm Hùng Vương
                ids.add(86);  // Nồi Bánh Hùng Vương
            }
            case EVENT_TRUNG_THU -> {
                ids.add(111);  // Nồi bánh Trung Thu
                ids.add(68);  // NPC shop Trung Thu đang dùng trong bản source này
                ids.add(80); // Cây treo đèn
            }
            default -> {
            }
        }
        return ids;
    }

    private void loadConfigOrCreateDefault() {
        try {
            File f = new File(CONFIG_FILE);
            if (!f.exists()) {
                saveConfig();
                Logger.log(Logger.GREEN + "Đã tạo " + CONFIG_FILE + " (bạn có thể sửa để bật/tắt event nhanh)\n");
                return;
            }

            Properties p = new Properties();
            try (FileInputStream fis = new FileInputStream(f)) {
                p.load(fis);
            }

            String active = p.getProperty("active", "MULTI").trim();

            boolean lunarEnabled = Boolean.parseBoolean(p.getProperty("lunar_new_year.enabled", String.valueOf(LUNNAR_NEW_YEAR)));
            boolean iwdEnabled = Boolean.parseBoolean(p.getProperty("international_womens_day.enabled", String.valueOf(INTERNATIONAL_WOMANS_DAY)));
            boolean halloweenEnabled = Boolean.parseBoolean(p.getProperty("halloween.enabled", String.valueOf(HALLOWEEN)));
            boolean christmasEnabled = Boolean.parseBoolean(p.getProperty("christmas.enabled", String.valueOf(CHRISTMAS)));
            boolean hungVuongEnabled = Boolean.parseBoolean(p.getProperty("hung_vuong.enabled", String.valueOf(HUNG_VUONG)));
            boolean trungThuEnabled = Boolean.parseBoolean(p.getProperty("trung_thu.enabled", String.valueOf(TRUNG_THU)));
            boolean topUpEnabled = Boolean.parseBoolean(p.getProperty("top_up.enabled", String.valueOf(TOP_UP)));

            NPCS_LUNAR = p.getProperty("lunar_new_year.npcs", NPCS_LUNAR);
            NPCS_IWD = p.getProperty("international_womens_day.npcs", NPCS_IWD);
            NPCS_HALLOWEEN = p.getProperty("halloween.npcs", NPCS_HALLOWEEN);
            NPCS_CHRISTMAS = p.getProperty("christmas.npcs", NPCS_CHRISTMAS);
            NPCS_HUNG_VUONG = p.getProperty("hung_vuong.npcs", NPCS_HUNG_VUONG);
            NPCS_TRUNG_THU = p.getProperty("trung_thu.npcs", NPCS_TRUNG_THU);
            NPCS_TOP_UP = p.getProperty("top_up.npcs", NPCS_TOP_UP);

            if (!active.equalsIgnoreCase("MULTI")) {
                String a = normalizeActive(active);
                lunarEnabled = false;
                iwdEnabled = false;
                halloweenEnabled = false;
                christmasEnabled = false;
                hungVuongEnabled = false;
                trungThuEnabled = false;
                topUpEnabled = false;

                if (!a.equals(EVENT_NONE)) {
                    switch (a) {
                        case EVENT_LUNAR -> lunarEnabled = true;
                        case EVENT_IWD -> iwdEnabled = true;
                        case EVENT_HALLOWEEN -> halloweenEnabled = true;
                        case EVENT_CHRISTMAS -> christmasEnabled = true;
                        case EVENT_HUNG_VUONG -> hungVuongEnabled = true;
                        case EVENT_TRUNG_THU -> trungThuEnabled = true;
                        case EVENT_TOP_UP -> topUpEnabled = true;
                        default -> {
                            lunarEnabled = Boolean.parseBoolean(p.getProperty("lunar_new_year.enabled", String.valueOf(LUNNAR_NEW_YEAR)));
                            iwdEnabled = Boolean.parseBoolean(p.getProperty("international_womens_day.enabled", String.valueOf(INTERNATIONAL_WOMANS_DAY)));
                            halloweenEnabled = Boolean.parseBoolean(p.getProperty("halloween.enabled", String.valueOf(HALLOWEEN)));
                            christmasEnabled = Boolean.parseBoolean(p.getProperty("christmas.enabled", String.valueOf(CHRISTMAS)));
                            hungVuongEnabled = Boolean.parseBoolean(p.getProperty("hung_vuong.enabled", String.valueOf(HUNG_VUONG)));
                            trungThuEnabled = Boolean.parseBoolean(p.getProperty("trung_thu.enabled", String.valueOf(TRUNG_THU)));
                            topUpEnabled = Boolean.parseBoolean(p.getProperty("top_up.enabled", String.valueOf(TOP_UP)));
                        }
                    }
                }
            }

            LUNNAR_NEW_YEAR = lunarEnabled;
            INTERNATIONAL_WOMANS_DAY = iwdEnabled;
            HALLOWEEN = halloweenEnabled;
            CHRISTMAS = christmasEnabled;
            HUNG_VUONG = hungVuongEnabled;
            TRUNG_THU = trungThuEnabled;
            TOP_UP = topUpEnabled;

        } catch (Exception e) {
            Logger.logException(EventManager.class, e);
        }
    }

    public static synchronized void saveConfig() {
        try {
            Properties p = new Properties();
            p.setProperty("active", "MULTI");
            p.setProperty("lunar_new_year.enabled", String.valueOf(LUNNAR_NEW_YEAR));
            p.setProperty("international_womens_day.enabled", String.valueOf(INTERNATIONAL_WOMANS_DAY));
            p.setProperty("halloween.enabled", String.valueOf(HALLOWEEN));
            p.setProperty("christmas.enabled", String.valueOf(CHRISTMAS));
            p.setProperty("hung_vuong.enabled", String.valueOf(HUNG_VUONG));
            p.setProperty("trung_thu.enabled", String.valueOf(TRUNG_THU));
            p.setProperty("top_up.enabled", String.valueOf(TOP_UP));
            p.setProperty("lunar_new_year.npcs", NPCS_LUNAR);
            p.setProperty("international_womens_day.npcs", NPCS_IWD);
            p.setProperty("halloween.npcs", NPCS_HALLOWEEN);
            p.setProperty("christmas.npcs", NPCS_CHRISTMAS);
            p.setProperty("hung_vuong.npcs", NPCS_HUNG_VUONG);
            p.setProperty("trung_thu.npcs", NPCS_TRUNG_THU);
            p.setProperty("top_up.npcs", NPCS_TOP_UP);

            try (FileOutputStream fos = new FileOutputStream(CONFIG_FILE)) {
                p.store(fos, "EventManager config (admin UI can hot-switch event without restart)");
            }
        } catch (Exception e) {
            Logger.logException(EventManager.class, e);
        }
    }

    private static String normalizeActive(String active) {
        String a = active == null ? "MULTI" : active.trim().toUpperCase().replace(' ', '_');
        if (a.equals("TET") || a.equals("LUNAR_NEW_YEAR")) return EVENT_LUNAR;
        if (a.equals("8_3") || a.equals("IWD") || a.equals("WOMENS_DAY") || a.equals("QUOC_TE_PHU_NU")) return EVENT_IWD;
        if (a.equals("NOEL")) return EVENT_CHRISTMAS;
        if (a.equals("TRUNGTHU")) return EVENT_TRUNG_THU;
        if (a.equals("HUNGVUONG")) return EVENT_HUNG_VUONG;
        if (a.equals("TOPUP") || a.equals("NAP_THE")) return EVENT_TOP_UP;
        if (a.equals("NONE") || a.equals("OFF") || a.equals("KHONG_CO_SU_KIEN")) return EVENT_NONE;
        return a;
    }

    private static Set<Integer> parseNpcList(String csv) {
        Set<Integer> set = new HashSet<>();
        if (csv == null) return set;
        String s = csv.trim();
        if (s.isEmpty()) return set;
        String[] parts = s.split("[,;\\s]+");
        for (String part : parts) {
            if (part == null) continue;
            String t = part.trim();
            if (t.isEmpty()) continue;
            try {
                int id = Integer.parseInt(t);
                if (id >= 0) set.add(id);
            } catch (Exception ignored) {
            }
        }
        return set;
    }
}
