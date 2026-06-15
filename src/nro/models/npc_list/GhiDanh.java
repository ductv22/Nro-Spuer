package nro.models.npc_list;

import nro.models.consts.ConstNpc;
import nro.models.item.Item;
import nro.models.matches.dai_hoi_vo_thuat.The23rdMartialArtCongressService;
import nro.models.matches.dai_hoi_vo_thuat.WorldMartialArtsTournamentService;
import nro.models.npc.Npc;
import nro.models.player.Player;
import nro.models.services.InventoryService;
import nro.models.services.ItemService;
import nro.models.map.service.NpcService;
import nro.models.services.PlayerService;
import nro.models.services.Service;
import nro.models.map.service.ChangeMapService;
import nro.models.server.Manager;
import nro.models.utils.Util;

/**
 *
 * @author By Đức Đẹp Trai
 * 
 */

public class GhiDanh extends Npc {

    private static final long START_GOLD_CHALLENGE = 50_000_000L;
    private static final long START_GOLD_BAR_CHALLENGE = 2L;
    private static final int MENU_REWARD_WOOD_CHEST = 1;
    private static final int MENU_CHOOSE_GOLD_BAR = 2;
    private static final int LOCKED_GOLD_BAR_ITEM_ID = 1819;
    private static final int NORMAL_GOLD_BAR_ITEM_ID = 457;

    String[] menuselect = new String[]{};

    public GhiDanh(int mapId, int status, int cx, int cy, int tempId, int avartar) {
        super(mapId, status, cx, cy, tempId, avartar);
    }

    @Override
    public void openBaseMenu(Player pl) {
        if (canOpenNpc(pl)) {
            switch (this.mapId) {
                case 42, 43, 44 ->
                    this.createOtherMenu(pl, ConstNpc.MAY_DAM, "Tính điểm máy đấm nào các thí sinh\nMáy đấm đằng kia không phải tôi.",
                            "Top 100\n Trái đất",
                            "Top 100\nNamek",
                            "Top 100\nXayda",
                            "Xem điểm",
                            "Đóng");
                case 52 ->
                    WorldMartialArtsTournamentService.menu(this, pl);
                case 129 -> {
                    resetDailyChallengeIfNeed(pl);
                    long goldchallenge = pl.goldChallenge;
                    long goldBarChallenge = pl.rubyChallenge;
                    if (pl.levelWoodChest == 0) {
                        menuselect = new String[]{"Hướng\ndẫn\nthêm", "Thi đấu\n" + Util.numberToMoney(goldBarChallenge) + " thỏi vàng", "Thi đấu\n" + Util.numberToMoney(goldchallenge) + " vàng", "Về\nĐại Hội\nVõ Thuật"};
                    } else {
                        menuselect = new String[]{"Hướng\ndẫn\nthêm", "Thi đấu\n" + Util.numberToMoney(goldBarChallenge) + " thỏi vàng", "Thi đấu\n" + Util.numberToMoney(goldchallenge) + " vàng", "Nhận\nthưởng\nRương Cấp\n" + pl.levelWoodChest, "Về\nĐại Hội\nVõ Thuật"};
                    }
                    this.createOtherMenu(pl, ConstNpc.BASE_MENU, "Đại hội võ thuật lần thứ 23\nDiễn ra bất kể ngày đêm, ngày nghỉ, ngày lễ\nPhần thưởng vô cùng quý giá\nNhanh chóng tham gia nào", menuselect, "Từ chối");
                }
                default ->
                    super.openBaseMenu(pl);
            }
        }
    }

    @Override
    public void confirmMenu(Player player, int select) {
        if (canOpenNpc(player)) {
            if (this.mapId == 52) {
                WorldMartialArtsTournamentService.confirm(this, player, select);
            } else if (this.mapId == 129) {
                switch (player.idMark.getIndexMenu()) {
                    case ConstNpc.BASE_MENU -> handleBaseMenu(player, select);
                    case MENU_REWARD_WOOD_CHEST -> receiveWoodChest(player, select);
                    case MENU_CHOOSE_GOLD_BAR -> handleGoldBarMenu(player, select);
                }
            } else if (this.mapId == 44 || this.mapId == 43 || this.mapId == 42) {
                switch (player.idMark.getIndexMenu()) {
                    case ConstNpc.MAY_DAM -> {
                        switch (select) {
                            case 0 ->
                                Service.gI().showListTopTraiDat(player, Manager.Topmaydam);
                            case 1 ->
                                Service.gI().showListTopNamek(player, Manager.Topmaydam);
                            case 2 ->
                                Service.gI().showListTopXayda(player, Manager.Topmaydam);
                            case 3 ->
                                Service.gI().sendThongBao(player, "Điểm hiện tại của bạn là: " + player.point_maydam);
                        }
                    }
                }
            }
        }
    }

    private void handleBaseMenu(Player player, int select) {
        if (player.levelWoodChest == 0) {
            switch (select) {
                case 0 -> NpcService.gI().createTutorial(player, tempId, this.avartar, ConstNpc.NPC_DHVT23);
                case 1 -> openGoldBarChallengeMenu(player);
                case 2 -> startChallengeByGold(player);
                case 3 -> ChangeMapService.gI().changeMapNonSpaceship(player, 52, player.location.x, 336);
            }
        } else {
            switch (select) {
                case 0 -> NpcService.gI().createTutorial(player, tempId, this.avartar, ConstNpc.NPC_DHVT23);
                case 1 -> openGoldBarChallengeMenu(player);
                case 2 -> startChallengeByGold(player);
                case 3 -> this.createOtherMenu(player, MENU_REWARD_WOOD_CHEST, "Phần thưởng của bạn đang ở cấp " + player.levelWoodChest + " / 12\n"
                        + "Mỗi ngày chỉ được nhận được nhận thưởng 1 lần\n"
                        + "bạn có chắc sẽ nhận phần thưởng ngay bây giờ?", "OK", "Từ chối");
                case 4 -> ChangeMapService.gI().changeMapNonSpaceship(player, 52, player.location.x, 336);
            }
        }
    }

    private void openGoldBarChallengeMenu(Player player) {
        if (!canJoinChallenge(player)) {
            return;
        }
        long goldBarChallenge = player.rubyChallenge;
        this.createOtherMenu(player, MENU_CHOOSE_GOLD_BAR,
                "Bạn muốn thi đấu bằng loại thỏi vàng nào?\nLệ phí hiện tại: " + Util.numberToMoney(goldBarChallenge) + " thỏi vàng",
                "Thỏi vàng\nkhóa", "Thỏi vàng\nthường", "Từ chối");
    }

    private void handleGoldBarMenu(Player player, int select) {
        switch (select) {
            case 0 -> startChallengeByGoldBar(player, LOCKED_GOLD_BAR_ITEM_ID, "thỏi vàng khóa");
            case 1 -> startChallengeByGoldBar(player, NORMAL_GOLD_BAR_ITEM_ID, "thỏi vàng thường");
        }
    }

    private boolean canJoinChallenge(Player player) {
        if (player.levelWoodChest == 12) {
            Service.gI().sendThongBao(player, "Bạn đã vô địch giải. Vui lòng chờ đến ngày mai");
            return false;
        }
        if (!InventoryService.gI().finditemWoodChest(player)) {
            Service.gI().sendThongBao(player, "Hãy mở rương báu vật trước");
            return false;
        }
        return true;
    }

    private void startChallengeByGold(Player player) {
        if (!canJoinChallenge(player)) {
            return;
        }
        long goldChallenge = player.goldChallenge;
        if (player.inventory.gold >= goldChallenge) {
            The23rdMartialArtCongressService.gI().startChallenge(player);
            player.inventory.gold -= goldChallenge;
            afterStartChallenge(player);
        } else {
            Service.gI().sendThongBao(player, "Bạn không đủ vàng, còn thiếu " + Util.numberToMoney(goldChallenge - player.inventory.gold) + " vàng nữa");
        }
    }

    private void startChallengeByGoldBar(Player player, int itemId, String itemName) {
        if (!canJoinChallenge(player)) {
            return;
        }
        long goldBarChallenge = player.rubyChallenge;
        long currentQuantity = getItemQuantityInBag(player, itemId);
        if (currentQuantity >= goldBarChallenge) {
            The23rdMartialArtCongressService.gI().startChallenge(player);
            subItemQuantityInBag(player, itemId, goldBarChallenge);
            InventoryService.gI().sendItemBags(player);
            afterStartChallenge(player);
        } else {
            Service.gI().sendThongBao(player, "Bạn không đủ " + itemName + ", còn thiếu " + Util.numberToMoney(goldBarChallenge - currentQuantity) + " " + itemName + " nữa");
        }
    }

    private void afterStartChallenge(Player player) {
        PlayerService.gI().sendInfoHpMpMoney(player);
        player.goldChallenge *= 2;
        player.rubyChallenge *= 2;
    }

    private long getItemQuantityInBag(Player player, int itemId) {
        long quantity = 0;
        for (Item item : player.inventory.itemsBag) {
            if (item.isNotNullItem() && item.template.id == itemId) {
                quantity += item.quantity;
            }
        }
        return quantity;
    }

    private void subItemQuantityInBag(Player player, int itemId, long quantity) {
        long remain = quantity;
        for (Item item : player.inventory.itemsBag) {
            if (remain <= 0) {
                break;
            }
            if (item.isNotNullItem() && item.template.id == itemId) {
                int sub = (int) Math.min(remain, item.quantity);
                InventoryService.gI().subQuantityItemsBag(player, item, sub);
                remain -= sub;
            }
        }
    }

    private void receiveWoodChest(Player player, int select) {
        if (select == 0) {
            if (InventoryService.gI().finditemWoodChest(player)) {
                if (InventoryService.gI().getCountEmptyBag(player) > 0) {
                    Item it = ItemService.gI().createNewItem((short) 570);
                    it.itemOptions.add(new Item.ItemOption(72, player.levelWoodChest));
                    it.itemOptions.add(new Item.ItemOption(30, 0));
                    it.createTime = System.currentTimeMillis();
                    InventoryService.gI().addItemBag(player, it);
                    InventoryService.gI().sendItemBags(player);
                    player.levelWoodChest = 0;
                    player.lastTimeRewardWoodChest = System.currentTimeMillis();
                    NpcService.gI().createMenuConMeo(player, -1, -1, "Bạn nhận được\n|1|Rương Gỗ\n|2|Giấu bên trong nhiều vật phẩm quý giá", "OK");
                } else {
                    this.npcChat(player, "Hành trang đã đầy, cần một ô trống trong hành trang để nhận vật phẩm");
                }
            } else {
                Service.gI().sendThongBao(player, "Hãy mở rương báu vật trước");
            }
        }
    }

    private void resetDailyChallengeIfNeed(Player pl) {
        if (Util.isAfterMidnight(pl.lastTimePKDHVT23)) {
            pl.goldChallenge = START_GOLD_CHALLENGE;
            pl.rubyChallenge = START_GOLD_BAR_CHALLENGE;
            pl.levelWoodChest = 0;
        }
        if (pl.goldChallenge < START_GOLD_CHALLENGE) {
            pl.goldChallenge = START_GOLD_CHALLENGE;
        }
        if (pl.rubyChallenge < START_GOLD_BAR_CHALLENGE) {
            pl.rubyChallenge = START_GOLD_BAR_CHALLENGE;
        }
    }

}
