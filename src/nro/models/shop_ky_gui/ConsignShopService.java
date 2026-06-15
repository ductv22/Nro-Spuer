package nro.models.shop_ky_gui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import nro.models.consts.ConstNpc;
import nro.models.item.Item;
import nro.models.item.Item.ItemOption;
import nro.models.map.service.NpcService;
import nro.models.network.Message;
import nro.models.player.Player;
import nro.models.player.Inventory;
import nro.models.services.InventoryService;
import nro.models.services.ItemService;
import nro.models.services.Service;
import nro.models.services_func.TransactionMath;

/**
 *
 * @author By Đức Đẹp Trai
 * 
 */

public class ConsignShopService {

    // ========================= KÝ GỬI - CONFIG CỐ ĐỊNH =========================
    // NPC Ký gửi (id 28) đứng ở Map 84. Chặn mở shop/packet ở map khác.
    private static final int MAP_ID_KY_GUI = 84;

    // Option cho phép ký gửi theo loại tiền
    private static final int OPT_KY_GUI_GOLD = 86; // ký gửi bằng VÀNG
    private static final int OPT_KY_GUI_GEM = 87;  // ký gửi bằng NGỌC

    // Option đánh dấu + giới hạn số lần ký gửi
    private static final int OPT_KY_GUI_MARK = 37;   // đánh dấu vật phẩm đã qua ký gửi
    private static final int OPT_KY_GUI_REMAIN = 235; // còn bao nhiêu lần ký gửi

    // Phí đăng bán lên sàn: 10.000.000 vàng / lần
    private static final int LISTING_FEE_GOLD = 10_000_000;

    // Một món đồ tối đa được ký gửi (BÁN THÀNH CÔNG) 10 lần
    // Lưu ý: option 235 thể hiện SỐ LẦN CÒN LẠI. Sau lần bán đầu tiên sẽ gán 9.
    private static final int MAX_CONSIGN_SOLD_TIMES = 10;
    // ===========================================================================

    // Lock riêng cho hệ thống shop ký gửi để tránh race buy/del/claim gây dup hoặc mất tiền.
    private final Object kyGuiLock = new Object();

    private static ConsignShopService instance;

    public static ConsignShopService gI() {
        if (instance == null) {
            instance = new ConsignShopService();
        }
        return instance;
    }

    // ============================= HELPERS (KÝ GỬI) =============================
    /**
     * Chỉ cho phép dùng shop ký gửi khi:
     * - Tài khoản đã kích hoạt (actived)
     * - Đang đứng đúng Map 84 (NPC Ký gửi)
     */
    private boolean canUseKyGui(Player pl) {
        if (pl == null || pl.getSession() == null) {
            return false;
        }
        if (!pl.getSession().actived) {
            Service.gI().sendThongBao(pl, "Bạn chưa kích hoạt thành viên!");
            return false;
        }
        if (pl.zone == null || pl.zone.map == null || pl.zone.map.mapId != MAP_ID_KY_GUI) {
            Service.gI().sendThongBao(pl, "Cửa hàng ký gửi chỉ hoạt động tại Map " + MAP_ID_KY_GUI + ".");
            return false;
        }
        return true;
    }

    /** Snapshot listItem để tránh ConcurrentModificationException khi vừa mở shop vừa có người mua/hủy */
    private List<ConsignItem> snapshotItems() {
        synchronized (kyGuiLock) {
            return new ArrayList<>(ConsignShopManager.gI().listItem);
        }
    }

    private boolean hasOption(Item it, int optionId) {
        if (it == null || it.itemOptions == null) {
            return false;
        }
        return it.itemOptions.stream().anyMatch(op -> op != null && op.optionTemplate != null && op.optionTemplate.id == optionId);
    }

    private ItemOption findOption(List<ItemOption> ops, int optionId) {
        if (ops == null) {
            return null;
        }
        for (ItemOption op : ops) {
            if (op != null && op.optionTemplate != null && op.optionTemplate.id == optionId) {
                return op;
            }
        }
        return null;
    }

    private void addOrUpdateOption(List<ItemOption> ops, int optionId, int param) {
        ItemOption op = findOption(ops, optionId);
        if (op == null) {
            ops.add(new ItemOption(optionId, param));
        } else {
            op.param = param;
        }
    }

    private void removeOption(List<ItemOption> ops, int optionId) {
        if (ops == null || ops.isEmpty()) {
            return;
        }
        ops.removeIf(op -> op != null && op.optionTemplate != null && op.optionTemplate.id == optionId);
    }

    /**
     * Option 235 = còn bao nhiêu lần ký gửi.
     * - Nếu chưa có option 235 => coi như chưa bị giới hạn (được phép ký gửi).
     * - Nếu có option 235 và param <= 0 => chặn ký gửi.
     */
    private int getRemainConsignTimes(Item it) {
        if (it == null || it.itemOptions == null) {
            return -1;
        }
        for (ItemOption op : it.itemOptions) {
            if (op != null && op.optionTemplate != null && op.optionTemplate.id == OPT_KY_GUI_REMAIN) {
                return op.param;
            }
        }
        return -1;
    }

    /**
     * Sau khi mua thành công (người khác mua), mới gán/giảm option 235.
     * - Nếu chưa có 235: gán = MAX_CONSIGN_SOLD_TIMES - 1 (ví dụ 9)
     * - Nếu đã có 235: giảm 1, min = 0
     */
    private void applyRemainAfterSuccessfulPurchase(Item boughtItem) {
        if (boughtItem == null) {
            return;
        }
        ItemOption opRemain = findOption(boughtItem.itemOptions, OPT_KY_GUI_REMAIN);
        if (opRemain == null) {
            boughtItem.itemOptions.add(new ItemOption(OPT_KY_GUI_REMAIN, Math.max(0, MAX_CONSIGN_SOLD_TIMES - 1)));
        } else {
            int remain = opRemain.param - 1;
            if (remain < 0) {
                remain = 0;
            }
            opRemain.param = remain;
        }
    }

    private List<ItemOption> cloneOptions(List<ItemOption> ops) {
        List<ItemOption> out = new ArrayList<>();
        if (ops != null) {
            for (ItemOption op : ops) {
                if (op != null) {
                    out.add(new ItemOption(op));
                }
            }
        }
        return out;
    }
    // =========================== END HELPERS (KÝ GỬI) ===========================

    private List<ConsignItem> getItemKyGui2(Player pl, byte tab, byte to, byte max) {
        List<ConsignItem> filtered = snapshotItems().stream()
                .filter(it -> it != null && it.tab == tab && !it.isBuy)
                .sorted(Comparator.comparingInt((ConsignItem it) -> it.isUpTop).reversed())
                .collect(Collectors.toList());

        List<ConsignItem> result = new ArrayList<>();
        for (int i = to; i <= max && i < filtered.size(); i++) {
            result.add(filtered.get(i));
        }
        return result;
    }

    private List<ConsignItem> getItemKyGui(Player pl, byte tab, byte... max) {
        List<ConsignItem> filtered = snapshotItems().stream()
                .filter(it -> it != null && it.tab == tab && !it.isBuy && it.player_sell != pl.id)
                .sorted(Comparator.comparingInt((ConsignItem it) -> it.isUpTop).reversed())
                .collect(Collectors.toList());

        List<ConsignItem> result = new ArrayList<>();

        if (max.length == 2) {
            int from = max[0], to = max[1];
            for (int i = from; i < to && i < filtered.size(); i++) {
                result.add(filtered.get(i));
            }
        } else if (max.length == 1) {
            int limit = max[0];
            for (int i = 0; i < limit && i < filtered.size(); i++) {
                result.add(filtered.get(i));
            }
        } else {
            return filtered;
        }

        return result;
    }

    private List<ConsignItem> getItemKyGui() {
        return snapshotItems().stream()
                .filter(it -> it != null && !it.isBuy)
                .sorted(Comparator.comparingInt((ConsignItem it) -> it.isUpTop).reversed())
                .collect(Collectors.toList());
    }

    private boolean isKyGui(Item item) {
        switch (item.template.type) {
            case 27:
                switch (item.template.id) {
                    case 921:
                    case 1155:
                    case 1156:
                    case 568:
                        return true;
                }
                return false;
            case 21:
            case 72:
                return true;
        }
        for (int i = 0; i < item.itemOptions.size(); i++) {
            if (item.itemOptions.get(i).optionTemplate.id == 86) {
                return true;
            }
        }
        return false;
    }

    private boolean SubThoiVang(Player pl, int quatity) {
        for (Item item : pl.inventory.itemsBag) {
            if (item.isNotNullItem() && item.template.id == 457 && item.quantity >= quatity) {
                nro.models.services.InventoryService.gI().subQuantityItemsBag(pl, item, quatity);
                return true;
            }
        }
        return false;
    }

    public void buyItem(Player pl, int id) {
        // Chặn mở/interaction shop ký gửi khi chưa active hoặc không đứng map 84
        if (!canUseKyGui(pl)) {
            return;
        }
        if (pl.nPoint.power < 17000000000L) {
            Service.gI().sendThongBao(pl, "Yêu cầu sức mạnh lớn hơn 17 tỷ");
            openShopKyGui(pl);
            return;
        }
        boolean bought = false;
        synchronized (kyGuiLock) {
            // Re-check trong lock để tránh 2 người mua cùng lúc (dup)
            ConsignItem it = null;
            for (ConsignItem ci : ConsignShopManager.gI().listItem) {
                if (ci != null && ci.id == id) {
                    it = ci;
                    break;
                }
            }
            if (it == null || it.isBuy) {
                Service.gI().sendThongBao(pl, "Vật phẩm không tồn tại hoặc đã được bán");
                return;
            }
            if (it.player_sell == pl.id) {
                Service.gI().sendThongBao(pl, "Không thể mua vật phẩm bản thân đăng bán");
                return;
            }

            // 1) Trừ tiền trước (có rollback nếu add item fail)
            long goldBefore = pl.inventory.gold;
            int gemBefore = pl.inventory.gem;

            if (it.goldSell > 0) {
                if (pl.inventory.gold < it.goldSell) {
                    Service.gI().sendThongBao(pl, "Bạn không đủ vàng để mua vật phẩm");
                    return;
                }
                pl.inventory.gold -= it.goldSell;
            } else if (it.gemSell > 0) {
                if (pl.inventory.gem < it.gemSell) {
                    Service.gI().sendThongBao(pl, "Bạn không đủ Ngọc Xanh để mua vật phẩm này!");
                    return;
                }
                pl.inventory.gem -= it.gemSell;
            } else {
                Service.gI().sendThongBao(pl, "Có lỗi xảy ra (giá bán không hợp lệ)");
                return;
            }

            // 2) Tạo item và gán option 235 (giới hạn số lần ký gửi) sau khi mua thành công
            Item item = ItemService.gI().createNewItem(it.itemId);
            item.quantity = it.quantity;
            item.itemOptions.addAll(cloneOptions(it.options));
            // FIX: Chỉ sau khi người khác mua thành công mới gán/giảm option 235
            applyRemainAfterSuccessfulPurchase(item);

            // 3) Thêm item vào hành trang - nếu fail => rollback tiền và không đánh dấu isBuy
            if (!InventoryService.gI().addItemBag(pl, item)) {
                // rollback
                pl.inventory.gold = goldBefore;
                pl.inventory.gem = gemBefore;
                Service.gI().sendMoney(pl);
                Service.gI().sendThongBao(pl, "Hành trang không đủ chỗ, không thể mua vật phẩm.");
                return;
            }

            // 4) Đánh dấu đã bán và lưu DB
            it.isBuy = true;
            ConsignShopManager.gI().save();
            InventoryService.gI().sendItemBags(pl);
            Service.gI().sendMoney(pl);
            Service.gI().sendThongBao(pl, "Bạn đã nhận được " + item.template.name);
            bought = true;
        }
        if (bought) {
            openShopKyGui(pl);
        }
    }

    public ConsignItem getItemBuy(int id) {
        for (ConsignItem it : getItemKyGui()) {
            if (it != null && it.id == id) {
                return it;
            }
        }
        return null;
    }

    public ConsignItem getItemBuy(Player pl, int id) {
        for (ConsignItem it : snapshotItems()) {
            if (it != null && it.id == id && it.player_sell == pl.id) {
                return it;
            }
        }
        return null;
    }

    public void openShopKyGui(Player pl, byte index, int page) {
        if (!canUseKyGui(pl)) {
            return;
        }
        if (page > getItemKyGui(pl, index).size()) {
            return;
        }
        Message msg = null;
        try {
            msg = new Message(-100);
            msg.writer().writeByte(index);
            List<ConsignItem> items = getItemKyGui(pl, index);
            List<ConsignItem> itemsSend = getItemKyGui2(pl, index, (byte) (page * 20), (byte) (page * 20 + 20));
            byte tab = (byte) (items.size() / 20 > 0 ? (items.size() / 20) + 1 : 1);
            msg.writer().writeByte(tab); // max page
            msg.writer().writeByte(page);
            msg.writer().writeByte(itemsSend.size());
            for (int j = 0; j < itemsSend.size(); j++) {
                ConsignItem itk = itemsSend.get(j);
                Item it = ItemService.gI().createNewItem(itk.itemId);
                it.itemOptions.clear();
                if (itk.options.isEmpty()) {
                    it.itemOptions.add(new ItemOption(73, 0));
                } else {
                    it.itemOptions.addAll(itk.options);
                }
                msg.writer().writeShort(it.template.id);
                msg.writer().writeShort(itk.id);
                msg.writer().writeInt(itk.goldSell);
                msg.writer().writeInt(itk.gemSell);
                msg.writer().writeByte(0); // buy type
                if (pl.getSession().version >= 222) {
                    msg.writer().writeInt(itk.quantity);
                } else {
                    msg.writer().writeByte(itk.quantity);
                }
                msg.writer().writeByte(itk.player_sell == pl.id ? 1 : 0); // isMe
                msg.writer().writeByte(it.itemOptions.size());
                for (int a = 0; a < it.itemOptions.size(); a++) {
                    msg.writer().writeByte(it.itemOptions.get(a).optionTemplate.id);
                    msg.writer().writeShort(it.itemOptions.get(a).param);
                }
                msg.writer().writeByte(0);
            }
            pl.sendMessage(msg);
        } catch (IOException e) {
            e.printStackTrace();
        } finally {
            if (msg != null) {
                msg.cleanup();
                msg = null;
            }
        }
    }

    public void upItemToTop(Player pl, int id) {
        if (!canUseKyGui(pl)) {
            return;
        }
        ConsignItem it = getItemBuy(id);
        if (it == null || it.isBuy) {
            Service.gI().sendThongBao(pl, "Vật phẩm không tồn tại hoặc đã được bán");
            return;
        }
        if (it.player_sell != pl.id) {
            Service.gI().sendThongBao(pl, "Vật phẩm không thuộc quyền sở hữu");
            openShopKyGui(pl);
            return;
        }
        pl.idMark.setIdItemUpTop(id);
        NpcService.gI().createMenuConMeo(pl, ConstNpc.UP_TOP_ITEM, -1, "Bạn có muốn đưa vật phẩm ['" + ItemService.gI().createNewItem(it.itemId).template.name + "'] của bản thân lên trang đầu?\nYêu cầu 5 Ngọc Xanh.", "Đồng ý", "Từ Chối");
    }

    public void StartupItemToTop(Player pl) {
        if (!canUseKyGui(pl)) {
            return;
        }
        if (!SubThoiVang(pl, 2)) {
            Service.gI().sendThongBao(pl, "Bạn cần có ít nhất 2 thỏi vàng đưa vật phẩm lên trang đầu");
            return;
        }
        synchronized (kyGuiLock) {
            for (ConsignItem its : ConsignShopManager.gI().listItem) {
                if (its != null && its.id == pl.idMark.getIdItemUpTop()) {
                    its.isUpTop = 1;
                    Service.gI().sendThongBao(pl, "Đưa vật phẩm lên trang đầu thành công");
                    break;
                }
            }
            ConsignShopManager.gI().listItem.sort(Comparator.comparingInt((ConsignItem it) -> it.isUpTop).reversed());
            ConsignShopManager.gI().save();
        }
        openShopKyGui(pl);
    }

    public void claimOrDel(Player pl, byte action, int id) {
        if (!canUseKyGui(pl)) {
            return;
        }
        synchronized (kyGuiLock) {
            // Tìm item của chính người bán (trong lock để tránh race)
            ConsignItem it = null;
            for (ConsignItem ci : ConsignShopManager.gI().listItem) {
                if (ci != null && ci.id == id && ci.player_sell == pl.id) {
                    it = ci;
                    break;
                }
            }

            switch (action) {
                case 1: // Hủy đăng bán (chỉ khi CHƯA bán)
                    if (it == null || it.isBuy) {
                        Service.gI().sendThongBao(pl, "Vật phẩm không tồn tại hoặc đã được bán");
                        return;
                    }
                    Item item = ItemService.gI().createNewItem(it.itemId);
                    item.quantity = it.quantity;
                    item.itemOptions.addAll(cloneOptions(it.options));

                    // FIX: hủy bán thì trả lại item "như cũ" -> bỏ option 37 đánh dấu ký gửi
                    removeOption(item.itemOptions, OPT_KY_GUI_MARK);

                    if (!InventoryService.gI().addItemBag(pl, item)) {
                        Service.gI().sendThongBao(pl, "Hành trang không đủ chỗ để nhận lại vật phẩm");
                        return;
                    }
                    ConsignShopManager.gI().listItem.remove(it);
                    ConsignShopManager.gI().save();
                    InventoryService.gI().sendItemBags(pl);
                    Service.gI().sendMoney(pl);
                    Service.gI().sendThongBao(pl, "Hủy bán vật phẩm thành công");
                    break;

                case 2: // Nhận tiền (chỉ khi ĐÃ bán)
                    if (it == null || !it.isBuy) {
                        Service.gI().sendThongBao(pl, "Vật phẩm không tồn tại hoặc chưa được bán");
                        return;
                    }

                    // FIX: phí sàn 10% theo đúng loại tiền ký gửi
                    if (it.goldSell > 0) {
                        long net = (long) it.goldSell - (long) it.goldSell * 10L / 100L;
                        pl.inventory.gold = TransactionMath.clampGold(pl.inventory.gold + net, Inventory.LIMIT_GOLD);
                    } else if (it.gemSell > 0) {
                        long net = (long) it.gemSell - (long) it.gemSell * 10L / 100L;
                        pl.inventory.gem = TransactionMath.clampNonNegativeInt((long) pl.inventory.gem + net);
                    }

                    ConsignShopManager.gI().listItem.remove(it);
                    ConsignShopManager.gI().save();
                    Service.gI().sendMoney(pl);
                    Service.gI().sendThongBao(pl, "Bạn đã bán vật phẩm thành công");
                    break;

                default:
                    Service.gI().sendThongBao(pl, "Không thể thực hiện");
                    break;
            }
        }
        openShopKyGui(pl);
    }

    public List<ConsignItem> getItemCanKiGui(Player pl) {
        List<ConsignItem> its = new ArrayList<>();
        snapshotItems().stream().filter((it) -> (it != null && it.player_sell == pl.id)).forEachOrdered((it) -> {
            its.add(it);
        });
        pl.inventory.itemsBag.stream().filter((it) -> (itemCanConsign(it))).forEachOrdered((it) -> {
            its.add(new ConsignItem(InventoryService.gI().getIndexBag(pl, it), it.template.id, (int) pl.id, (byte) 4, -1, -1, it.quantity, (byte) -1, it.itemOptions, false));
        });
        return its;
    }

    public boolean itemCanConsign(Item it) {
        // ===================== FIX THEO YÊU CẦU =====================
        // Chỉ cho phép ký gửi các vật phẩm có option:
        // - 86: ký gửi bằng vàng
        // - 87: ký gửi bằng ngọc
        // Ngoài ra, nếu đã có option 235 (còn lượt ký gửi) thì phải > 0.
        // ============================================================
        if (it == null || it.template == null || it.itemOptions == null) {
            return false;
        }
        boolean allow = it.itemOptions.stream().anyMatch(op -> op != null && op.optionTemplate != null
                && (op.optionTemplate.id == OPT_KY_GUI_GOLD || op.optionTemplate.id == OPT_KY_GUI_GEM));
        if (!allow) {
            return false;
        }
        int remain = getRemainConsignTimes(it);
        return remain < 0 || remain > 0;
    }

    public int getMaxId() {
        try {
            List<Integer> id = new ArrayList<>();
            snapshotItems().stream().filter((it) -> (it != null)).forEachOrdered((it) -> {
                id.add(it.id);
            });

            if (id.isEmpty()) {
                return 0;
            }

            return Collections.max(id);
        } catch (Exception e) {
            e.printStackTrace();
            return 0;
        }
    }

    public byte getTabKiGui(Item it) {
        if (it.template.type >= 0 && it.template.type <= 2) {
            return 0;
        } else if ((it.template.type >= 3 && it.template.type <= 4)) {
            return 1;
        } else if (it.template.type == 29) {
            return 2;
        } else {
            return 3;
        }
    }

    public void KiGui(Player pl, int id, int money, byte moneyType, int quantity) {
        // ===================== FIX KÝ GỬI THEO YÊU CẦU =====================
        // - Chỉ item có option 86 (vàng) hoặc 87 (ngọc) mới được ký gửi
        // - Phí đăng bán: 10.000.000 vàng / lần
        // - Bán thành công: trừ 10% khi NGƯỜI BÁN nhận tiền
        // - Khi đăng bán: gán option 37 lên món đồ (lưu trong shop)
        // - Chỉ sau khi người khác mua thành công mới gán/giảm option 235 (còn lượt ký gửi)
        // ==================================================================
        if (!canUseKyGui(pl)) {
            return;
        }
        try {
            if (id < 0 || id >= pl.inventory.itemsBag.size()) {
                Service.gI().sendThongBao(pl, "Không thể thực hiện");
                return;
            }

            Item bagItem = pl.inventory.itemsBag.get(id);
            if (bagItem == null || !bagItem.isNotNullItem()) {
                Service.gI().sendThongBao(pl, "Không thể thực hiện");
                return;
            }

            // Copy để thao tác option an toàn
            Item it = ItemService.gI().copyItem(bagItem);

            // Chặn item cấm ký gửi (option 30)
            for (Item.ItemOption op : it.itemOptions) {
                if (op != null && op.optionTemplate != null && op.optionTemplate.id == 30) {
                    Service.gI().sendThongBao(pl, "Vật phẩm không thể kí gửi");
                    openShopKyGui(pl);
                    return;
                }
            }

            // Chỉ cho ký gửi item có option 86 hoặc 87
            boolean canGold = hasOption(it, OPT_KY_GUI_GOLD);
            boolean canGem = hasOption(it, OPT_KY_GUI_GEM);
            if (!canGold && !canGem) {
                Service.gI().sendThongBao(pl, "Chỉ vật phẩm có option 86 (vàng) hoặc 87 (ngọc) mới được ký gửi");
                openShopKyGui(pl);
                return;
            }

            // Nếu item đã có option 235 (còn lượt ký gửi) thì phải > 0
            int remain = getRemainConsignTimes(it);
            if (remain == 0) {
                Service.gI().sendThongBao(pl, "Vật phẩm đã hết lượt ký gửi");
                openShopKyGui(pl);
                return;
            }

            // Validate giá + số lượng
            if (money <= 0) {
                openShopKyGui(pl);
                return;
            }
            if (quantity <= 0 || quantity > it.quantity) {
                openShopKyGui(pl);
                return;
            }
            if (quantity > 99) {
                Service.gI().sendThongBao(pl, "Ký gửi tối đa x99");
                openShopKyGui(pl);
                return;
            }

            // Enforce loại tiền theo option trên item
            // moneyType: 0=vàng, 1=ngọc xanh
            if (moneyType == 0 && !canGold) {
                Service.gI().sendThongBao(pl, "Vật phẩm này chỉ được ký gửi bằng NGỌC (option 87)");
                openShopKyGui(pl);
                return;
            }
            if (moneyType == 1 && !canGem) {
                Service.gI().sendThongBao(pl, "Vật phẩm này chỉ được ký gửi bằng VÀNG (option 86)");
                openShopKyGui(pl);
                return;
            }

            // Phí đăng bán: 10tr vàng (bất kể ký gửi bằng vàng hay ngọc)
            if (pl.inventory.gold < LISTING_FEE_GOLD) {
                Service.gI().sendThongBao(pl, "Bạn cần " + LISTING_FEE_GOLD + " vàng để đăng bán lên sàn");
                openShopKyGui(pl);
                return;
            }

            // Giới hạn giá theo int của DB (shop_ky_gui.gold/gem là int)
            if (money > Integer.MAX_VALUE) {
                Service.gI().sendThongBao(pl, "Giá bán quá lớn");
                openShopKyGui(pl);
                return;
            }

            boolean listed = false;
            // Thao tác trừ tiền + trừ item + add vào shop trong lock để tránh race
            synchronized (kyGuiLock) {
                long goldBefore = pl.inventory.gold;
                ConsignItem newRecord = null;
                try {
                    // 1) Trừ phí đăng bán
                    pl.inventory.gold -= LISTING_FEE_GOLD;

                    // 2) Trừ item trong hành trang
                    InventoryService.gI().subQuantityItemsBag(pl, bagItem, quantity);

                    // 3) Gán option 37 lên item lưu trong shop (không trùng)
                    addOrUpdateOption(it.itemOptions, OPT_KY_GUI_MARK, 0);

                    // 4) Tạo bản ghi shop
                    int newId = 0;
                    for (ConsignItem ci : ConsignShopManager.gI().listItem) {
                        if (ci != null && ci.id > newId) {
                            newId = ci.id;
                        }
                    }
                    newId += 1;

                    int goldSell = -1;
                    int gemSell = -1;
                    if (moneyType == 0) {
                        goldSell = money;
                    } else if (moneyType == 1) {
                        gemSell = money;
                    }

                    // Lưu ý: options phải clone để tránh tham chiếu lẫn với item trong bag
                    newRecord = new ConsignItem(
                            newId,
                            it.template.id,
                            (int) pl.id,
                            getTabKiGui(it),
                            goldSell,
                            gemSell,
                            quantity,
                            (byte) 0,
                            cloneOptions(it.itemOptions),
                            false);
                    ConsignShopManager.gI().listItem.add(newRecord);

                    // 5) Save DB
                    ConsignShopManager.gI().save();

                    // Nếu có lỗi bất thường khiến vàng âm thì rollback (cực hiếm, nhưng an toàn)
                    if (pl.inventory.gold < 0) {
                        throw new IllegalStateException("Gold < 0 after listing");
                    }
                    listed = true;
                } catch (Exception ex) {
                    // Rollback: trả lại vàng + trả lại item + remove record
                    try {
                        pl.inventory.gold = goldBefore;
                        if (newRecord != null) {
                            ConsignShopManager.gI().listItem.remove(newRecord);
                        }
                        // trả lại item đã trừ
                        Item restore = ItemService.gI().copyItem(it);
                        restore.quantity = quantity;
                        removeOption(restore.itemOptions, OPT_KY_GUI_MARK);
                        InventoryService.gI().addItemBag(pl, restore);
                    } catch (Exception ignore) {
                    }
                    ex.printStackTrace();
                }
            }

            if (!listed) {
                Service.gI().sendMoney(pl);
                InventoryService.gI().sendItemBags(pl);
                Service.gI().sendThongBao(pl, "Có lỗi khi đăng bán, vui lòng thử lại");
                openShopKyGui(pl);
                return;
            }

            InventoryService.gI().sendItemBags(pl);
            Service.gI().sendMoney(pl);
            Service.gI().sendThongBao(pl, "Đăng bán thành công (phí: " + LISTING_FEE_GOLD + " vàng)");
            openShopKyGui(pl);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void openShopKyGui(Player pl) {
        if (!canUseKyGui(pl)) {
            return;
        }
        Message msg = null;
        try {
            msg = new Message(-44);
            msg.writer().writeByte(2);
            msg.writer().writeByte(5);
            for (byte i = 0; i < 5; i++) {
                if (i == 4) {
                    msg.writer().writeUTF(ConsignShopManager.gI().tabName[i]);
                    msg.writer().writeByte(0);
                    msg.writer().writeByte(getItemCanKiGui(pl).size());
                    for (int j = 0; j < getItemCanKiGui(pl).size(); j++) {
                        ConsignItem itk = getItemCanKiGui(pl).get(j);
                        if (itk == null) {
                            continue;
                        }
                        Item it = ItemService.gI().createNewItem(itk.itemId);
                        it.itemOptions.clear();
                        if (itk.options.isEmpty()) {
                            it.itemOptions.add(new ItemOption(73, 0));
                        } else {
                            it.itemOptions.addAll(itk.options);
                        }
                        msg.writer().writeShort(it.template.id);
                        msg.writer().writeShort(itk.id);
                        msg.writer().writeInt(itk.goldSell);
                        msg.writer().writeInt(itk.gemSell);
                        if (getItemBuy(pl, itk.id) == null) {
                            msg.writer().writeByte(0); // buy type
                        } else if (itk.isBuy) {
                            msg.writer().writeByte(2);
                        } else {
                            msg.writer().writeByte(1);
                        }
                        msg.writer().writeInt(itk.quantity);
                        msg.writer().writeByte(1); // isMe
                        msg.writer().writeByte(it.itemOptions.size());
                        for (int a = 0; a < it.itemOptions.size(); a++) {
                            msg.writer().writeByte(it.itemOptions.get(a).optionTemplate.id);
                            msg.writer().writeShort(it.itemOptions.get(a).param);
                        }
                        msg.writer().writeByte(0);
                        msg.writer().writeByte(0);
                    }
                } else {
                    List<ConsignItem> items = getItemKyGui(pl, i);
                    List<ConsignItem> itemsSend = getItemKyGui2(pl, i, (byte) 0, (byte) 20);
                    msg.writer().writeUTF(ConsignShopManager.gI().tabName[i]);
                    byte tab = (byte) (items.size() / 20 > 0 ? (items.size() / 20) + 1 : 1);
                    msg.writer().writeByte(tab); // max page
                    msg.writer().writeByte(itemsSend.size());
                    for (int j = 0; j < itemsSend.size(); j++) {
                        ConsignItem itk = itemsSend.get(j);
                        Item it = ItemService.gI().createNewItem(itk.itemId);
                        it.itemOptions.clear();
                        if (itk.options.isEmpty()) {
                            it.itemOptions.add(new ItemOption(73, 0));
                        } else {
                            it.itemOptions.addAll(itk.options);
                        }
                        msg.writer().writeShort(it.template.id);
                        msg.writer().writeShort(itk.id);
                        msg.writer().writeInt(itk.goldSell);
                        msg.writer().writeInt(itk.gemSell);
                        msg.writer().writeByte(0); // buy type
                        msg.writer().writeInt(itk.quantity);
                        msg.writer().writeByte(itk.player_sell == pl.id ? 1 : 0); // isMe     
                        msg.writer().writeByte(it.itemOptions.size());
                        for (int a = 0; a < it.itemOptions.size(); a++) {
                            msg.writer().writeByte(it.itemOptions.get(a).optionTemplate.id);
                            msg.writer().writeShort(it.itemOptions.get(a).param);
                        }
                        msg.writer().writeByte(0);
                        msg.writer().writeByte(0);
                    }
                }
            }
            pl.sendMessage(msg);
        } catch (IOException e) {
            e.printStackTrace();
        } finally {
            if (msg != null) {
                msg.cleanup();
                msg = null;
            }
        }
    }
}
