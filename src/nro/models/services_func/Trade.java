package nro.models.services_func;

import nro.models.database.HistoryTransactionDAO;
import nro.models.item.Item;
import nro.models.player.Inventory;
import nro.models.player.Player;
import nro.models.network.Message;
import nro.models.services.ItemService;
import nro.models.services.PlayerService;
import nro.models.services.Service;
import nro.models.services.InventoryService;
import nro.models.utils.Logger;
import nro.models.utils.Util;
import java.util.ArrayList;
import java.util.List;
import nro.models.Bot.Bot;
import nro.models.server.PlayerItemAuditService;

/**
 *
 * @author By Đức Đẹp Trai
 *
 */
public class Trade {

    public static final int TIME_TRADE = 180000;
    public static final int QUANLITY_MAX = 2_000_000_000;
    public static final int MAX_GOLD_TRADE_PER_TIME = 10_000_000;
    private static final int MAX_TRADE_ITEMS = 20;
    /**
     * Item 190 là vật phẩm vàng trong game. Không cho phép giao dịch trực tiếp
     * giữa người chơi để tránh clone/bug chuyển tài nguyên qua trade.
     */
    private static final short BLOCKED_PLAYER_TRADE_ITEM_ID = 190;

    private Player player1;
    private Player player2;

    private long gold1Before;
    private long gold2Before;
    private List<Item> bag1Before;
    private List<Item> bag2Before;

    private List<Item> itemsBag1;
    private List<Item> itemsBag2;

    private List<Item> itemsTrade1;
    private List<Item> itemsTrade2;
    private int goldTrade1;
    private int goldTrade2;

    public byte accept;

    private long lastTimeStart;
    private boolean start;
    private boolean locked1;
    private boolean locked2;
    private boolean accepted1;
    private boolean accepted2;
    private boolean completed;

    public Trade(Player pl1, Player pl2) {
        this.player1 = pl1;
        this.player2 = pl2;
        this.gold1Before = pl1.inventory.gold;
        this.gold2Before = pl2.inventory.gold;
        this.bag1Before = InventoryService.gI().copyItemsBag(player1);
        this.bag2Before = InventoryService.gI().copyItemsBag(player2);
        this.itemsBag1 = InventoryService.gI().copyItemsBag(player1);
        this.itemsBag2 = InventoryService.gI().copyItemsBag(player2);
        this.itemsTrade1 = new ArrayList<>();
        this.itemsTrade2 = new ArrayList<>();
        TransactionService.PLAYER_TRADE.put(pl1, this);
        TransactionService.PLAYER_TRADE.put(pl2, this);
    }

    public synchronized void openTabTrade() {
        if (player1 == null || player2 == null || completed) {
            return;
        }
        player1.idMark.setAcpTrade(true);
        player2.idMark.setAcpTrade(true);
        this.lastTimeStart = System.currentTimeMillis();
        this.start = true;
        Message msg = null;
        try {
            msg = new Message(-86);
            msg.writer().writeByte(1);
            msg.writer().writeInt((int) player1.id);
            if (!player2.isBot) {
                player2.sendMessage(msg);
            }
            msg.cleanup();
            msg = new Message(-86);
            msg.writer().writeByte(1);
            msg.writer().writeInt((int) player2.id);
            player1.sendMessage(msg);
        } catch (Exception e) {
            Logger.logException(Trade.class, e);
        } finally {
            if (msg != null) {
                msg.cleanup();
            }
        }
    }

    public synchronized void addItemTrade(Player pl, byte index, int quantity) {
        if (!isValidTradeActor(pl) || completed) {
            return;
        }
        if (!pl.isBot && (pl.getSession() == null || !pl.getSession().actived)) {
            Service.gI().sendThongBaoFromAdmin(pl,
                    "|5|VUI LÒNG KÍCH HOẠT TÀI KHOẢN TẠI\n|7|Liên Hệ Admin\n|5 ĐỂ MỞ GIAO DỊCH");
            cancelTrade();
            return;
        }
        if (locked1 || locked2 || accepted1 || accepted2) {
            Service.gI().sendThongBao(pl, "Không thể thêm vật phẩm/vàng sau khi đã khóa giao dịch");
            cancelTrade();
            return;
        }
        if (!TransactionMath.isValidAmount(quantity, QUANLITY_MAX)) {
            Service.gI().sendThongBao(pl, "Số lượng giao dịch không hợp lệ");
            cancelTrade();
            return;
        }

        if (index == -1) { // Giao dịch vàng
            setGoldTrade(pl, quantity);
            return;
        }

        if (quantity <= 0) {
            quantity = 1;
        }

        List<Item> bagTrade = pl.equals(this.player1) ? itemsBag1 : itemsBag2;
        if (bagTrade == null || index < 0 || index >= bagTrade.size()) {
            Service.gI().sendThongBao(pl, "Vị trí vật phẩm giao dịch không hợp lệ");
            cancelTrade();
            return;
        }

        Item item = bagTrade.get(index);
        if (item == null || !item.isNotNullItem() || item.template == null) {
            Service.gI().sendThongBao(pl, "Vật phẩm giao dịch không hợp lệ");
            cancelTrade();
            return;
        }
        if (isBlockedPlayerTradeItem(item)) {
            Service.gI().sendThongBao(pl, "Không thể giao dịch vàng vật phẩm");
            removeItemTrade(pl, index);
            return;
        }
        if (item.template.id == 570) {
            Service.gI().sendThongBao(pl, "Không thể giao dịch Rương Gỗ");
            removeItemTrade2(pl, index);
            return;
        }
        if (isItemCannotTran(item)) {
            removeItemTrade(pl, index);
            return;
        }
        if (quantity > item.quantity) {
            Service.gI().sendThongBao(pl, "Số lượng vật phẩm giao dịch không đủ");
            cancelTrade();
            return;
        }

        List<Item> itemsTrade = getItemsTrade(pl);
        int slotsNeeded = getTradeSlotsNeeded(quantity);
        if (itemsTrade == null || slotsNeeded <= 0 || itemsTrade.size() + slotsNeeded > MAX_TRADE_ITEMS) {
            Service.gI().sendThongBao(pl, "Mỗi bên chỉ được đặt tối đa " + MAX_TRADE_ITEMS + " ô vật phẩm trong giao dịch");
            removeItemTrade2(pl, index);
            return;
        }

        addItemTradeInternal(pl, item, quantity);
    }

    private void setGoldTrade(Player pl, int quantity) {
        if (!TransactionMath.isValidAmount(quantity, MAX_GOLD_TRADE_PER_TIME)) {
            clearGoldTrade(pl);
            Service.gI().sendThongBao(pl, "Số vàng giao dịch không được vượt quá " + MAX_GOLD_TRADE_PER_TIME + " vàng.");
            sendUpdateGoldTrade(pl);
            return;
        }
        // Với BOT bán đồ bằng VND: client nhập số VND vào ô vàng giao dịch, không trừ vàng thật.
        boolean goldIsVirtualForBot = player2 != null && player2.isBot && pl.equals(player1);
        if (!goldIsVirtualForBot && !TransactionMath.canAfford(pl.inventory.gold, quantity)) {
            clearGoldTrade(pl);
            Service.gI().sendThongBao(pl, "Bạn không đủ vàng để giao dịch");
            sendUpdateGoldTrade(pl);
            return;
        }
        if (pl.equals(this.player1)) {
            goldTrade1 = quantity;
        } else {
            goldTrade2 = quantity;
        }
    }

    private void clearGoldTrade(Player pl) {
        if (pl != null && pl.equals(this.player1)) {
            goldTrade1 = 0;
        } else if (pl != null && pl.equals(this.player2)) {
            goldTrade2 = 0;
        }
    }

    private void addItemTradeInternal(Player pl, Item item, int quantity) {
        quantity = quantity <= 0 ? 1 : quantity;
        if (quantity > 99) {
            int n = quantity / 99;
            int left = quantity % 99;
            for (int i = 0; i < n; i++) {
                if (!addItemTradeStack(pl, item, 99)) {
                    return;
                }
            }
            if (left > 0) {
                addItemTradeStack(pl, item, left);
            }
        } else {
            addItemTradeStack(pl, item, quantity);
        }
    }

    private boolean addItemTradeStack(Player pl, Item item, int quantity) {
        List<Item> itemsTrade = getItemsTrade(pl);
        List<Item> itemsBag = getItemsBagTrade(pl);
        if (itemsTrade == null || itemsBag == null || itemsTrade.size() >= MAX_TRADE_ITEMS) {
            return false;
        }
        Item itemTrade = ItemService.gI().copyItem(item);
        itemTrade.quantity = quantity;
        itemTrade.quantityGD = itemTrade.quantity;
        InventoryService.gI().subQuantityItem(itemsBag, item, itemTrade.quantity);
        itemsTrade.add(itemTrade);
        return true;
    }

    private List<Item> getItemsTrade(Player pl) {
        if (pl != null && pl.equals(this.player1)) {
            return itemsTrade1;
        }
        if (pl != null && pl.equals(this.player2)) {
            return itemsTrade2;
        }
        return null;
    }

    private List<Item> getItemsBagTrade(Player pl) {
        if (pl != null && pl.equals(this.player1)) {
            return itemsBag1;
        }
        if (pl != null && pl.equals(this.player2)) {
            return itemsBag2;
        }
        return null;
    }

    private int getTradeSlotsNeeded(int quantity) {
        if (quantity <= 0) {
            return 1;
        }
        return (quantity + 98) / 99;
    }

    private void sendUpdateGoldTrade(Player pl) {
        Message msg = null;
        try {
            msg = new Message(-86);
            msg.writer().writeByte(5); // Mã lệnh để cập nhật vàng giao dịch
            msg.writer().writeInt(0);  // Đặt vàng hiển thị về 0
            pl.sendMessage(msg);
        } catch (Exception e) {
            Logger.logException(Trade.class, e);
        } finally {
            if (msg != null) {
                msg.cleanup();
            }
        }
    }

    private void removeItemTrade(Player pl, byte index) {
        Message msg = null;
        try {
            msg = new Message(-86);
            msg.writer().writeByte(2);
            msg.writer().write(index);
            pl.sendMessage(msg);
            Service.gI().sendThongBao(pl, "Không thể giao dịch vật phẩm này");
        } catch (Exception e) {
            Logger.logException(Trade.class, e);
        } finally {
            if (msg != null) {
                msg.cleanup();
            }
        }
    }

    private void removeItemTrade2(Player pl, byte index) {
        Message msg = null;
        try {
            msg = new Message(-86);
            msg.writer().writeByte(2);
            msg.writer().write(index);
            pl.sendMessage(msg);
        } catch (Exception e) {
            Logger.logException(Trade.class, e);
        } finally {
            if (msg != null) {
                msg.cleanup();
            }
        }
    }

    private boolean isItemCannotTran(Item item) {
        if (item == null || !item.isNotNullItem() || item.template == null) {
            return true;
        }
        for (Item.ItemOption io : item.itemOptions) {
            if (io.optionTemplate.id == 30) {
                return true;
            }
        }
        switch (item.template.id) {
            case 454:
            case 921:
                return true;
        }
        switch (item.template.type) {
            case 27: //
                return item.template.id == 590;
            case 5: //cải trang
            case 6: //đậu thần
            case 7: //sách skill
            case 8: //vật phẩm nhiệm vụ
            case 11: //flag bag
            case 13: //bùa
            case 22: //vệ tinh
            case 23: //ván bay
            case 24: //ván bay vip
            case 28: //cờ
            case 31: //bánh trung thu, bánh tết
            case 32: //giáp tập luyện
                return true;
            default:
                return false;
        }
    }

    public synchronized void cancelTrade() {
        if (completed) {
            return;
        }
        String notifiText = "Giao dịch bị hủy bỏ";
        if (player1 != null) {
            Service.gI().sendThongBao(player1, notifiText);
        }
        if (player2 != null && !player2.isBot) {
            Service.gI().sendThongBao(player2, notifiText);
        }
        closeTab();
        dispose();
    }

    private void closeTab() {
        Message msg = null;
        try {
            msg = new Message(-86);
            msg.writer().writeByte(7);
            if (player1 != null) {
                player1.sendMessage(msg);
            }
            if (player2 != null && !player2.isBot) {
                player2.sendMessage(msg);
            }
        } catch (Exception e) {
            Logger.logException(Trade.class, e);
        } finally {
            if (msg != null) {
                msg.cleanup();
            }
        }
    }

    public synchronized void dispose() {
        if (completed) {
            return;
        }
        completed = true;
        if (player1 != null) {
            player1.idMark.setPlayerTradeId(-1);
            player1.idMark.setAcpTrade(false);
            TransactionService.PLAYER_TRADE.remove(player1, this);
        }
        if (player2 != null) {
            player2.idMark.setPlayerTradeId(-1);
            player2.idMark.setAcpTrade(false);
            TransactionService.PLAYER_TRADE.remove(player2, this);
        }
        this.player1 = null;
        this.player2 = null;
        this.bag1Before = null;
        this.bag2Before = null;
        this.itemsBag1 = null;
        this.itemsBag2 = null;
        this.itemsTrade1 = null;
        this.itemsTrade2 = null;
    }

    public synchronized void lockTran(Player pl) {
        if (!isValidTradeActor(pl) || completed) {
            return;
        }
        if ((!this.player1.isBot && this.player1.getSession() == null)
                || (!this.player2.isBot && this.player2.getSession() == null)) {
            this.cancelTrade();
            return;
        }
        if (pl.equals(player1) && locked1 || pl.equals(player2) && locked2) {
            return;
        }
        byte validateStatus = validateBeforeLock(pl);
        if (validateStatus != SUCCESS) {
            sendNotifyTrade(validateStatus);
            closeTab();
            dispose();
            return;
        }

        if (pl.equals(player1)) {
            locked1 = true;
        } else {
            locked2 = true;
        }

        // Version phải lấy theo NGƯỜI NHẬN gói tin (để encode quantity đúng định dạng)
        final Player receiver = pl.equals(player1) ? player2 : player1;
        int receiverVersion = 999;
        if (receiver != null && !receiver.isBot && receiver.getSession() != null) {
            receiverVersion = receiver.getSession().version;
        }

        Message msg = null;
        try {
            msg = new Message(-86);
            msg.writer().writeByte(6);
            if (pl.equals(player1)) {
                msg.writer().writeInt(goldTrade1);
                writeItemsTrade(msg, itemsTrade1, receiverVersion);
                if (receiver != null && !receiver.isBot) {
                    receiver.sendMessage(msg);
                }
            } else {
                msg.writer().writeInt(goldTrade2);
                writeItemsTrade(msg, itemsTrade2, receiverVersion);
                if (receiver != null && !receiver.isBot) {
                    receiver.sendMessage(msg);
                }
            }
        } catch (Exception e) {
            Logger.logException(Trade.class, e);
        } finally {
            if (msg != null) {
                msg.cleanup();
            }
            if (!completed && player2 != null && player2.isBot) {
                if (pl.equals(player1)) {
                    ((Bot) player2).shop.CheckTraDe(itemsTrade1, goldTrade1);

                    // AUTO: Người chơi chỉ cần bấm "Khóa" là hoàn tất với BOT
                    // BOT đã lock+accept 1 lần, ta tự accept lần còn lại để startTrade()
                    if (this.player1 != null && this.player2 != null && this.accept == 1) {
                        this.acceptTrade();
                    }
                }
            }
        }
    }

    private void writeItemsTrade(Message msg, List<Item> items, int receiverVersion) throws Exception {
        int size = items == null ? 0 : Math.min(items.size(), MAX_TRADE_ITEMS);
        msg.writer().writeByte(size);
        for (int i = 0; i < size; i++) {
            Item item = items.get(i);
            msg.writer().writeShort(item.template.id);
            if (receiverVersion < 222) {
                msg.writer().writeByte(item.quantity > Byte.MAX_VALUE ? Byte.MAX_VALUE : item.quantity);
            } else {
                msg.writer().writeInt(item.quantity);
            }
            msg.writer().writeByte(item.itemOptions.size());
            for (Item.ItemOption io : item.itemOptions) {
                msg.writer().writeByte(io.optionTemplate.id);
                msg.writer().writeShort(io.param);
            }
        }
    }

    /**
     * Dùng cho người chơi thật. Mỗi bên chỉ được đồng ý 1 lần và phải khóa giao dịch trước.
     */
    public synchronized void acceptTrade(Player pl) {
        if (!isValidTradeActor(pl) || completed) {
            return;
        }
        if (pl.equals(player1)) {
            if (!locked1) {
                Service.gI().sendThongBao(player1, "Vui lòng khóa giao dịch trước");
                return;
            }
            if (accepted1) {
                return;
            }
            accepted1 = true;
        } else {
            if (!locked2) {
                if (!player2.isBot) {
                    Service.gI().sendThongBao(player2, "Vui lòng khóa giao dịch trước");
                }
                return;
            }
            if (accepted2) {
                return;
            }
            accepted2 = true;
        }
        this.accept = countAccepted();
        if (this.accept == 2) {
            this.startTrade();
        }
    }

    /**
     * Giữ lại để tương thích với BOT cũ. Với giao dịch BOT, lần gọi đầu là BOT đồng ý,
     * lần gọi sau là người chơi đồng ý tự động.
     */
    public synchronized void acceptTrade() {
        if (completed || player1 == null || player2 == null) {
            return;
        }
        if (player2.isBot) {
            if (!accepted2) {
                if (!locked2) {
                    locked2 = true;
                }
                accepted2 = true;
            } else if (!accepted1) {
                if (!locked1) {
                    locked1 = true;
                }
                accepted1 = true;
            }
        } else {
            return;
        }
        this.accept = countAccepted();
        if (this.accept == 2) {
            this.startTrade();
        }
    }

    private byte countAccepted() {
        byte count = 0;
        if (accepted1) {
            count++;
        }
        if (accepted2) {
            count++;
        }
        return count;
    }

    private void startTrade() {
        if (completed || player1 == null || player2 == null) {
            return;
        }
        byte tradeStatus = validateBeforeCommit();

        if (tradeStatus == SUCCESS) {
            // 1) Chuyển vật phẩm trên bản sao trước. Chỉ commit vào inventory thật khi mọi thứ hợp lệ.
            if (!player2.isBot) {
                for (Item item : itemsTrade1) {
                    if (!InventoryService.gI().addItemList(itemsBag2, ItemService.gI().copyItem(item))) {
                        tradeStatus = FAIL_NOT_ENOUGH_BAG_P1;
                        break;
                    }
                }
            }
        }

        if (tradeStatus == SUCCESS) {
            for (Item item : itemsTrade2) {
                if (!InventoryService.gI().addItemList(itemsBag1, ItemService.gI().copyItem(item))) {
                    tradeStatus = FAIL_NOT_ENOUGH_BAG_P2;
                    break;
                }
            }
        }

        if (tradeStatus == SUCCESS) {
            long newGold1 = player1.inventory.gold;
            long newGold2 = player2.inventory.gold;
            if (!player2.isBot) {
                newGold1 = TransactionMath.goldAfterExchange(player1.inventory.gold, goldTrade1, goldTrade2);
                newGold2 = TransactionMath.goldAfterExchange(player2.inventory.gold, goldTrade2, goldTrade1);
                if (newGold1 < 0) {
                    tradeStatus = FAIL_NOT_ENOUGH_GOLD_PLAYER1;
                } else if (newGold2 < 0) {
                    tradeStatus = FAIL_NOT_ENOUGH_GOLD_PLAYER2;
                } else if (!TransactionMath.isValidGoldBalance(newGold1, Inventory.LIMIT_GOLD)) {
                    tradeStatus = FAIL_MAX_GOLD_PLAYER1;
                } else if (!TransactionMath.isValidGoldBalance(newGold2, Inventory.LIMIT_GOLD)) {
                    tradeStatus = FAIL_MAX_GOLD_PLAYER2;
                }
            }

            if (tradeStatus == SUCCESS) {
                player1.inventory.itemsBag = itemsBag1;
                if (!player2.isBot) {
                    player2.inventory.itemsBag = itemsBag2;
                    player1.inventory.gold = newGold1;
                    player2.inventory.gold = newGold2;
                }

                InventoryService.gI().sendItemBags(player1);
                PlayerService.gI().sendInfoHpMpMoney(player1);

                if (!player2.isBot) {
                    InventoryService.gI().sendItemBags(player2);
                    PlayerService.gI().sendInfoHpMpMoney(player2);

                    HistoryTransactionDAO.insert(player1, player2, goldTrade1, goldTrade2, itemsTrade1, itemsTrade2,
                            bag1Before, bag2Before, this.player1.inventory.itemsBag, this.player2.inventory.itemsBag,
                            gold1Before, gold2Before, this.player1.inventory.gold, this.player2.inventory.gold);
                    PlayerItemAuditService.gI().logTrade(player1, player2, goldTrade1, goldTrade2, itemsTrade1, itemsTrade2);
                }
            }
        }

        sendNotifyTrade(tradeStatus);
        closeTab();
        dispose();
    }

    private byte validateBeforeLock(Player pl) {
        if (!isTradeBagUnchanged(pl)) {
            return FAIL_BAG_CHANGED;
        }
        if (hasBlockedPlayerTradeItem(pl)) {
            return FAIL_BLOCKED_PLAYER_TRADE_ITEM;
        }
        int goldTrade = pl.equals(player1) ? goldTrade1 : goldTrade2;
        if (goldTrade < 0) {
            return pl.equals(player1) ? FAIL_NOT_ENOUGH_GOLD_PLAYER1 : FAIL_NOT_ENOUGH_GOLD_PLAYER2;
        }
        boolean goldIsVirtualForBot = player2 != null && player2.isBot && pl.equals(player1);
        if (!goldIsVirtualForBot && goldTrade > pl.inventory.gold) {
            return pl.equals(player1) ? FAIL_NOT_ENOUGH_GOLD_PLAYER1 : FAIL_NOT_ENOUGH_GOLD_PLAYER2;
        }
        return SUCCESS;
    }

    private byte validateBeforeCommit() {
        if (!locked1 || (!player2.isBot && !locked2)) {
            return FAIL_NOT_LOCKED;
        }
        if (!accepted1 || (!player2.isBot && !accepted2)) {
            return FAIL_NOT_LOCKED;
        }
        if (!isTradeBagUnchanged(player1) || (!player2.isBot && !isTradeBagUnchanged(player2))) {
            return FAIL_BAG_CHANGED;
        }
        if (hasBlockedPlayerTradeItem(player1) || hasBlockedPlayerTradeItem(player2)) {
            return FAIL_BLOCKED_PLAYER_TRADE_ITEM;
        }
        if (!TransactionMath.isValidAmount(goldTrade1, MAX_GOLD_TRADE_PER_TIME)) {
            return FAIL_NOT_ENOUGH_GOLD_PLAYER1;
        }
        if (!TransactionMath.isValidAmount(goldTrade2, MAX_GOLD_TRADE_PER_TIME)) {
            return FAIL_NOT_ENOUGH_GOLD_PLAYER2;
        }
        if (!player2.isBot && !TransactionMath.canAfford(player1.inventory.gold, goldTrade1)) {
            return FAIL_NOT_ENOUGH_GOLD_PLAYER1;
        }
        if (!player2.isBot && !TransactionMath.canAfford(player2.inventory.gold, goldTrade2)) {
            return FAIL_NOT_ENOUGH_GOLD_PLAYER2;
        }
        if (!player2.isBot) {
            long newGold1 = TransactionMath.goldAfterExchange(player1.inventory.gold, goldTrade1, goldTrade2);
            long newGold2 = TransactionMath.goldAfterExchange(player2.inventory.gold, goldTrade2, goldTrade1);
            if (newGold1 < 0) {
                return FAIL_NOT_ENOUGH_GOLD_PLAYER1;
            }
            if (newGold2 < 0) {
                return FAIL_NOT_ENOUGH_GOLD_PLAYER2;
            }
            if (!TransactionMath.isValidGoldBalance(newGold1, Inventory.LIMIT_GOLD)) {
                return FAIL_MAX_GOLD_PLAYER1;
            }
            if (!TransactionMath.isValidGoldBalance(newGold2, Inventory.LIMIT_GOLD)) {
                return FAIL_MAX_GOLD_PLAYER2;
            }
        }
        return SUCCESS;
    }

    private boolean isPlayerToPlayerTrade() {
        return player1 != null && player2 != null && !player1.isBot && !player2.isBot;
    }

    private boolean isBlockedPlayerTradeItem(Item item) {
        return isPlayerToPlayerTrade()
                && item != null
                && item.isNotNullItem()
                && item.template != null
                && item.template.id == BLOCKED_PLAYER_TRADE_ITEM_ID;
    }

    private boolean hasBlockedPlayerTradeItem(Player pl) {
        if (!isPlayerToPlayerTrade()) {
            return false;
        }
        List<Item> itemsTrade = getItemsTrade(pl);
        if (itemsTrade == null || itemsTrade.isEmpty()) {
            return false;
        }
        for (Item item : itemsTrade) {
            if (isBlockedPlayerTradeItem(item)) {
                return true;
            }
        }
        return false;
    }

    private boolean isTradeBagUnchanged(Player pl) {
        if (pl == null || pl.inventory == null || pl.inventory.itemsBag == null) {
            return false;
        }
        if (pl.equals(player1)) {
            return isSameItemList(pl.inventory.itemsBag, bag1Before);
        }
        if (pl.equals(player2)) {
            return isSameItemList(pl.inventory.itemsBag, bag2Before);
        }
        return false;
    }

    private boolean isSameItemList(List<Item> current, List<Item> before) {
        if (current == null || before == null || current.size() != before.size()) {
            return false;
        }
        for (int i = 0; i < current.size(); i++) {
            if (!isSameItem(current.get(i), before.get(i))) {
                return false;
            }
        }
        return true;
    }

    private boolean isSameItem(Item a, Item b) {
        boolean aNull = a == null || !a.isNotNullItem();
        boolean bNull = b == null || !b.isNotNullItem();
        if (aNull || bNull) {
            return aNull == bNull;
        }
        if (a.template == null || b.template == null || a.template.id != b.template.id) {
            return false;
        }
        if (a.quantity != b.quantity || a.createTime != b.createTime) {
            return false;
        }
        if (a.itemOptions == null || b.itemOptions == null || a.itemOptions.size() != b.itemOptions.size()) {
            return false;
        }
        for (int i = 0; i < a.itemOptions.size(); i++) {
            Item.ItemOption oa = a.itemOptions.get(i);
            Item.ItemOption ob = b.itemOptions.get(i);
            if (oa == null || ob == null || oa.optionTemplate == null || ob.optionTemplate == null) {
                if (oa != ob) {
                    return false;
                }
                continue;
            }
            if (oa.optionTemplate.id != ob.optionTemplate.id || oa.param != ob.param) {
                return false;
            }
        }
        return true;
    }

    private boolean isValidTradeActor(Player pl) {
        return pl != null && player1 != null && player2 != null && (pl.equals(player1) || pl.equals(player2));
    }

    private static final byte SUCCESS = 0;
    private static final byte FAIL_MAX_GOLD_PLAYER1 = 1;
    private static final byte FAIL_MAX_GOLD_PLAYER2 = 2;
    private static final byte FAIL_NOT_ENOUGH_BAG_P1 = 3;
    private static final byte FAIL_NOT_ENOUGH_BAG_P2 = 4;
    private static final byte FAIL_ACTVIE = 5;
    private static final byte FAIL_NOT_ENOUGH_GOLD_PLAYER1 = 6;
    private static final byte FAIL_NOT_ENOUGH_GOLD_PLAYER2 = 7;
    private static final byte FAIL_BAG_CHANGED = 8;
    private static final byte FAIL_NOT_LOCKED = 9;
    private static final byte FAIL_BLOCKED_PLAYER_TRADE_ITEM = 10;

    private void sendNotifyTrade(byte status) {
        if (player1 != null) {
            player1.idMark.setLastTimeTrade(System.currentTimeMillis());
        }
        if (player2 != null) {
            player2.idMark.setLastTimeTrade(System.currentTimeMillis());
        }
        switch (status) {
            case SUCCESS:
                if (player1 != null) {
                    Service.gI().sendThongBao(player1, "Giao dịch thành công");
                }
                if (player2 != null && !player2.isBot) {
                    Service.gI().sendThongBao(player2, "Giao dịch thành công");
                }
                break;
            case FAIL_MAX_GOLD_PLAYER1:
                if (player1 != null) {
                    Service.gI().sendThongBao(player1, "Giao dịch thất bại do số lượng vàng sau giao dịch vượt tối đa");
                }
                if (player2 != null && !player2.isBot && player1 != null) {
                    Service.gI().sendThongBao(player2, "Giao dịch thất bại do số lượng vàng " + player1.name + " sau giao dịch vượt tối đa");
                }
                break;
            case FAIL_MAX_GOLD_PLAYER2:
                if (player1 != null && player2 != null) {
                    Service.gI().sendThongBao(player1, "Giao dịch thất bại do số lượng vàng sau giao dịch của " + player2.name + " vượt tối đa");
                }
                if (player2 != null && !player2.isBot) {
                    Service.gI().sendThongBao(player2, "Giao dịch thất bại do số lượng vàng sau giao dịch vượt tối đa");
                }
                break;
            case FAIL_NOT_ENOUGH_BAG_P1:
                if (player1 != null && player2 != null) {
                    Service.gI().sendThongBao(player1, "Giao dịch thất bại do hành trang " + player2.name + " không đủ chỗ trống");
                }
                if (player2 != null && !player2.isBot) {
                    Service.gI().sendThongBao(player2, "Giao dịch thất bại do hành trang không đủ chỗ trống");
                }
                break;
            case FAIL_NOT_ENOUGH_BAG_P2:
                if (player1 != null) {
                    Service.gI().sendThongBao(player1, "Giao dịch thất bại do hành trang không đủ chỗ trống");
                }
                if (player2 != null && !player2.isBot && player1 != null) {
                    Service.gI().sendThongBao(player2, "Giao dịch thất bại do hành trang " + player1.name + " không đủ chỗ trống");
                }
                break;
            case FAIL_NOT_ENOUGH_GOLD_PLAYER1:
                if (player1 != null) {
                    Service.gI().sendThongBao(player1, "Giao dịch thất bại do bạn không đủ vàng");
                }
                if (player2 != null && !player2.isBot && player1 != null) {
                    Service.gI().sendThongBao(player2, "Giao dịch thất bại do " + player1.name + " không đủ vàng");
                }
                break;
            case FAIL_NOT_ENOUGH_GOLD_PLAYER2:
                if (player1 != null && player2 != null) {
                    Service.gI().sendThongBao(player1, "Giao dịch thất bại do " + player2.name + " không đủ vàng");
                }
                if (player2 != null && !player2.isBot) {
                    Service.gI().sendThongBao(player2, "Giao dịch thất bại do bạn không đủ vàng");
                }
                break;
            case FAIL_BAG_CHANGED:
                if (player1 != null) {
                    Service.gI().sendThongBao(player1, "Giao dịch thất bại do hành trang đã thay đổi trong lúc giao dịch");
                }
                if (player2 != null && !player2.isBot) {
                    Service.gI().sendThongBao(player2, "Giao dịch thất bại do hành trang đã thay đổi trong lúc giao dịch");
                }
                break;
            case FAIL_NOT_LOCKED:
                if (player1 != null) {
                    Service.gI().sendThongBao(player1, "Giao dịch thất bại do chưa khóa/xác nhận đủ 2 bên");
                }
                if (player2 != null && !player2.isBot) {
                    Service.gI().sendThongBao(player2, "Giao dịch thất bại do chưa khóa/xác nhận đủ 2 bên");
                }
                break;
            case FAIL_BLOCKED_PLAYER_TRADE_ITEM:
                if (player1 != null) {
                    Service.gI().sendThongBao(player1, "Giao dịch thất bại: không thể giao dịch vàng vật phẩm qua giao dịch người chơi");
                }
                if (player2 != null && !player2.isBot) {
                    Service.gI().sendThongBao(player2, "Giao dịch thất bại: không thể giao dịch vàng vật phẩm qua giao dịch người chơi");
                }
                break;
            default:
                break;
        }
    }

    public synchronized void addItemBot(Item it) {
        if (!completed && it != null) {
            itemsTrade2.add(it);
        }
    }

    public synchronized void update() {
        if (!completed && this.start && Util.canDoWithTime(lastTimeStart, TIME_TRADE)) {
            this.cancelTrade();
        }
    }
}
