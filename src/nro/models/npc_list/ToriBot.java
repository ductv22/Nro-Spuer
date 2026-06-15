package nro.models.npc_list;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import nro.models.database.PlayerDAO;
import nro.models.item.Item;
import nro.models.item.Item.ItemOption;
import nro.models.npc.Npc;
import nro.models.player.Player;
import nro.models.services.InventoryService;
import nro.models.services.ItemService;
import nro.models.services.PetService;
import nro.models.services.Service;

public class ToriBot extends Npc {

    private static final LocalDateTime VIP_SEASON_START_DATE = LocalDateTime.of(LocalDate.now().getYear(), Month.JUNE, 5, 0, 0, 0);
    private static final LocalDateTime VIP_SEASON_END_DATE = LocalDateTime.of(LocalDate.now().getYear(), Month.JULY, 5, 23, 59, 59);
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss");
    private static final long VIP_TIME_30_DAYS = 30L * 24 * 60 * 60 * 1000;

    public ToriBot(int mapId, int status, int cx, int cy, int tempId, int avartar) {
        super(mapId, status, cx, cy, tempId, avartar);
    }

    @Override
    public void openBaseMenu(Player player) {
        LocalDateTime currentDateTime = LocalDateTime.now();
        if (currentDateTime.isAfter(VIP_SEASON_END_DATE)) {
            this.createOtherMenu(player, 0, "Ngươi tìm ta có việc gì?", "Đóng");
        } else {
            int currentPurchases = player.vipPurchaseCount;
            String vipInfoMessage = "Lưu ý: nâng cấp VIP chỉ được tối đa 4 lần mỗi mùa (Bạn đã mua: " + currentPurchases + "/4 lần)";
            String startDateStr = VIP_SEASON_START_DATE.format(DATE_TIME_FORMATTER);
            String endDateStr = VIP_SEASON_END_DATE.format(DATE_TIME_FORMATTER);
            Duration remainingDuration = Duration.between(currentDateTime, VIP_SEASON_END_DATE);
            long days = remainingDuration.toDays();
            long hours = remainingDuration.toHours() % 24;
            long minutes = remainingDuration.toMinutes() % 60;
            long seconds = remainingDuration.getSeconds() % 60;

            String remainingTimeString;
            if (remainingDuration.isNegative() || remainingDuration.isZero()) {
                remainingTimeString = "Mùa VIP sắp kết thúc!";
            } else if (days == 0 && hours == 0 && minutes == 0) {
                remainingTimeString = "Còn " + seconds + " giây!";
            } else if (days == 0 && hours == 0) {
                remainingTimeString = "Còn " + minutes + " phút " + seconds + " giây!";
            } else if (days == 0) {
                remainingTimeString = "Còn " + hours + " giờ " + minutes + " phút " + seconds + " giây!";
            } else {
                remainingTimeString = "Còn " + days + " ngày " + hours + " giờ " + minutes + " phút " + seconds + " giây!";
            }

            this.createOtherMenu(player, 0,
                    "Trong thời gian mùa VIP diễn ra\n(Từ " + startDateStr + " đến hết " + endDateStr + ")\n"
                    + "Thời gian còn lại: " + remainingTimeString + "\n"
                    + "Tạo nhân vật mới sẽ được X2 Kinh nghiệm toàn mùa\n Nếu nâng cấp VIP sẽ được nhận\n nhiều ưu đãi hơn nữa.\n" + vipInfoMessage,
                    "Vip 1", "Vip 2", "Vip 3", "Vip 4");
        }
    }

    @Override
    public void confirmMenu(Player pl, int select) {
        if (!canOpenNpc(pl)) {
            return;
        }
        LocalDateTime currentDateTime = LocalDateTime.now();
        if (currentDateTime.isAfter(VIP_SEASON_END_DATE)) {
            Service.gI().sendThongBao(pl, "Mùa VIP đã kết thúc. Bạn không thể mua VIP vào lúc này.");
            return;
        }
        switch (pl.idMark.getIndexMenu()) {
            case 0 -> {
                switch (select) {
                    case 0 ->
                        createOtherMenu(pl, 1, "Nâng cấp VIP 1 bạn sẽ nhận được\n200 thỏi vàng, 10 phiếu giảm giá 80%\nX3 Kinh nghiệm toàn mùa\nThú cưỡi ve sầu xên hsd 30 ngày\nTặng 1 đệ tử, 5 viên đá bảo vệ\nPet bọ cánh cứng hsd 30 ngày\nBúa hắc hường hsd 30 ngày",
                                "50.000\nđiểm mùa [" + pl.getSession().vnd + "]",
                                "Đóng");
                    case 1 ->
                        createOtherMenu(pl, 2, "Nâng cấp VIP 2 bạn sẽ nhận được\n500 thỏi vàng, 10 phiếu giảm giá 80%\nX3 Kinh nghiệm toàn mùa\nThú cưỡi ve sầu xên hsd 30 ngày\nTặng 1 đệ tử, 10 viên đá bảo vệ\nPet bọ cánh cứng hsd 30 ngày\nBúa hắc hường hsd 30 ngày\nCải trang thỏ buma hsd 30 ngày",
                                "100.000\nđiểm mùa [" + pl.getSession().vnd + "]",
                                "Đóng");
                    case 2 ->
                        createOtherMenu(pl, 3, "Nâng cấp VIP 3 bạn sẽ nhận được\n700 thỏi vàng, 10 phiếu giảm giá 80%\nX3 Kinh nghiệm toàn mùa\nThú cưỡi ve sầu xên vĩnh viễn\nTặng 1 đệ tử, 30 viên đá bảo vệ\nPet bọ cánh cứng vĩnh viễn\nBúa hắc hường vĩnh viễn\n2 viên capsule kích hoạt\n10 thẻ đội trưởng vàng\nCải trang thỏ buma vĩnh viễn",
                                "150.000\nđiểm mùa [" + pl.getSession().vnd + "]",
                                "Đóng");
                    case 3 ->
                        createOtherMenu(pl, 4, "Nâng cấp VIP 4 bạn sẽ nhận được\n1000 thỏi vàng, 10 phiếu giảm giá 80%\nX3 Kinh nghiệm toàn mùa\nCải trang hắc mị vĩnh viễn\nTặng 1 đệ tử mabu, 50 viên đá bảo vệ\nTàu ngầm cam 19 vĩnh viễn\nPet rồng nhí vĩnh viễn\n5 viên capsule kích hoạt\n20 thẻ rồng thần",
                                "200.000\nđiểm mùa [" + pl.getSession().vnd + "]",
                                "Đóng");
                }
            }
            case 1 -> BuyVip(pl, 1, 50000);
            case 2 -> BuyVip(pl, 2, 100000);
            case 3 -> BuyVip(pl, 3, 150000);
            case 4 -> BuyVip(pl, 4, 200000);
        }
    }

    private void BuyVip(Player pl, int vipLevel, int cost) {
        LocalDateTime currentDateTime = LocalDateTime.now();
        if (currentDateTime.isAfter(VIP_SEASON_END_DATE)) {
            Service.gI().sendThongBao(pl, "Mùa VIP đã kết thúc. Bạn không thể mua VIP vào lúc này.");
            openBaseMenu(pl);
            return;
        }

        if (pl.getSession() == null) {
            Service.gI().sendThongBao(pl, "Không thể thực hiện giao dịch lúc này.");
            return;
        }

        if (pl.vipPurchaseCount >= 4) {
            Service.gI().sendThongBao(pl, "Bạn đã mua tối đa 4 lượt VIP mùa này rồi!");
            return;
        }
        if (pl.vip >= vipLevel) {
            Service.gI().sendThongBao(pl, "Bạn đã có VIP cấp " + pl.vip + ". Bạn vẫn có thể mua gói này để nhận lại phần thưởng.");
        }

        List<Item> rewards = createVipRewards(pl, vipLevel);
        if (rewards == null || rewards.isEmpty()) {
            Service.gI().sendThongBao(pl, "Không thể tạo phần thưởng VIP, vui lòng báo admin.");
            return;
        }

        synchronized (pl.inventory.itemsBag) {
            if (!canAddRewards(pl, rewards)) {
                Service.gI().sendThongBao(pl, "Hành trang không đủ chỗ trống để nhận đủ phần thưởng VIP.");
                return;
            }

            if (!PlayerDAO.subvnd(pl, cost)) {
                Service.gI().sendThongBao(pl, "Không đủ tiền (" + (cost / 1000) + "k VND) để mua VIP!");
                return;
            }

            if (!addRewards(pl, rewards)) {
                PlayerDAO.addvnd(pl, cost);
                Service.gI().sendThongBao(pl, "Hành trang thay đổi, giao dịch VIP đã bị hủy và hoàn VND.");
                InventoryService.gI().sendItemBags(pl);
                Service.gI().sendMoney(pl);
                return;
            }

            if (vipLevel > pl.vip) {
                pl.vip = (byte) vipLevel;
            }
            pl.vipPurchaseCount++;
            extendVipTime(pl);
            if (pl.pet == null && vipLevel >= 1 && vipLevel <= 3) {
                PetService.gI().createNormalPet(pl);
            }
        }

        InventoryService.gI().sendItemBags(pl);
        Service.gI().sendMoney(pl);
        Service.gI().sendThongBao(pl, "Mua VIP " + vipLevel + " thành công! Bạn đã mua " + pl.vipPurchaseCount + "/4 lượt VIP mùa này.");
        openBaseMenu(pl);
    }

    private void extendVipTime(Player pl) {
        long currentTime = System.currentTimeMillis();
        if (pl.timevip < currentTime) {
            pl.timevip = currentTime + VIP_TIME_30_DAYS;
        } else {
            pl.timevip += VIP_TIME_30_DAYS;
        }
    }

    private boolean canAddRewards(Player pl, List<Item> rewards) {
        List<Item> previewBag = InventoryService.gI().copyItemsBag(pl);
        for (Item reward : rewards) {
            if (reward == null || reward.template == null || reward.quantity <= 0) {
                return false;
            }
            if (!InventoryService.gI().addItemList(previewBag, ItemService.gI().copyItem(reward))) {
                return false;
            }
        }
        return true;
    }

    private boolean addRewards(Player pl, List<Item> rewards) {
        for (Item reward : rewards) {
            if (!InventoryService.gI().addItemBag(pl, reward)) {
                return false;
            }
        }
        return true;
    }

    private List<Item> createVipRewards(Player pl, int vipLevel) {
        switch (vipLevel) {
            case 1:
                return createVip1Rewards();
            case 2:
                return createVip2Rewards();
            case 3:
                return createVip3Rewards();
            case 4:
                return createVip4Rewards();
            default:
                return new ArrayList<>();
        }
    }

    private List<Item> createVip1Rewards() {
        List<Item> rewards = new ArrayList<>();
        rewards.add(ItemService.gI().createNewItem((short) 457, 200));
        rewards.add(ItemService.gI().createNewItem((short) 459, 10));

        Item mount = ItemService.gI().createNewItem((short) 1252);
        mount.itemOptions.add(new ItemOption(50, 10));
        mount.itemOptions.add(new ItemOption(77, 10));
        mount.itemOptions.add(new ItemOption(103, 10));
        mount.itemOptions.add(new ItemOption(93, 30));
        rewards.add(mount);

        Item pet = ItemService.gI().createNewItem((short) 1248);
        pet.itemOptions.add(new ItemOption(50, 10));
        pet.itemOptions.add(new ItemOption(77, 10));
        pet.itemOptions.add(new ItemOption(103, 10));
        pet.itemOptions.add(new ItemOption(93, 30));
        rewards.add(pet);

        Item hammer = ItemService.gI().createNewItem((short) 1256);
        hammer.itemOptions.add(new ItemOption(50, 10));
        hammer.itemOptions.add(new ItemOption(77, 10));
        hammer.itemOptions.add(new ItemOption(103, 10));
        hammer.itemOptions.add(new ItemOption(93, 30));
        rewards.add(hammer);

        rewards.add(ItemService.gI().createNewItem((short) 987, 5));
        return rewards;
    }

    private List<Item> createVip2Rewards() {
        List<Item> rewards = new ArrayList<>();
        rewards.add(ItemService.gI().createNewItem((short) 457, 500));
        rewards.add(ItemService.gI().createNewItem((short) 459, 10));

        Item mount = ItemService.gI().createNewItem((short) 1252);
        mount.itemOptions.add(new ItemOption(50, 12));
        mount.itemOptions.add(new ItemOption(77, 12));
        mount.itemOptions.add(new ItemOption(103, 12));
        mount.itemOptions.add(new ItemOption(93, 30));
        rewards.add(mount);

        Item pet = ItemService.gI().createNewItem((short) 1248);
        pet.itemOptions.add(new ItemOption(50, 12));
        pet.itemOptions.add(new ItemOption(77, 12));
        pet.itemOptions.add(new ItemOption(103, 12));
        pet.itemOptions.add(new ItemOption(93, 30));
        rewards.add(pet);

        Item hammer = ItemService.gI().createNewItem((short) 1254);
        hammer.itemOptions.add(new ItemOption(50, 12));
        hammer.itemOptions.add(new ItemOption(77, 12));
        hammer.itemOptions.add(new ItemOption(103, 12));
        hammer.itemOptions.add(new ItemOption(93, 30));
        rewards.add(hammer);

        rewards.add(ItemService.gI().createNewItem((short) 987, 10));

        Item caiTrang = ItemService.gI().createNewItem((short) 584);
        caiTrang.itemOptions.add(new ItemOption(50, 24));
        caiTrang.itemOptions.add(new ItemOption(77, 24));
        caiTrang.itemOptions.add(new ItemOption(117, 15));
        caiTrang.itemOptions.add(new ItemOption(93, 30));
        rewards.add(caiTrang);
        return rewards;
    }

    private List<Item> createVip3Rewards() {
        List<Item> rewards = new ArrayList<>();
        rewards.add(ItemService.gI().createNewItem((short) 457, 700));
        rewards.add(ItemService.gI().createNewItem((short) 459, 10));

        Item mount = ItemService.gI().createNewItem((short) 1252);
        mount.itemOptions.add(new ItemOption(50, 12));
        mount.itemOptions.add(new ItemOption(77, 12));
        mount.itemOptions.add(new ItemOption(103, 12));
        rewards.add(mount);

        Item pet = ItemService.gI().createNewItem((short) 1248);
        pet.itemOptions.add(new ItemOption(50, 12));
        pet.itemOptions.add(new ItemOption(77, 12));
        pet.itemOptions.add(new ItemOption(103, 12));
        rewards.add(pet);

        Item hammer = ItemService.gI().createNewItem((short) 1254);
        hammer.itemOptions.add(new ItemOption(50, 12));
        hammer.itemOptions.add(new ItemOption(77, 12));
        hammer.itemOptions.add(new ItemOption(103, 12));
        rewards.add(hammer);

        rewards.add(ItemService.gI().createNewItem((short) 987, 30));

        Item caiTrang = ItemService.gI().createNewItem((short) 584);
        caiTrang.itemOptions.add(new ItemOption(50, 24));
        caiTrang.itemOptions.add(new ItemOption(77, 24));
        caiTrang.itemOptions.add(new ItemOption(117, 15));
        rewards.add(caiTrang);

        Item capsule = ItemService.gI().createNewItem((short) 1655, 2);
        capsule.itemOptions.add(new ItemOption(30, 0));
        rewards.add(capsule);
        rewards.add(ItemService.gI().createNewItem((short) 956, 10));
        return rewards;
    }

    private List<Item> createVip4Rewards() {
        List<Item> rewards = new ArrayList<>();
        rewards.add(ItemService.gI().createNewItem((short) 457, 1000));
        rewards.add(ItemService.gI().createNewItem((short) 459, 10));
        rewards.add(ItemService.gI().createNewItem((short) 568, 1));
        rewards.add(ItemService.gI().createNewItem((short) 987, 50));

        Item submarine = ItemService.gI().createNewItem((short) 1554);
        submarine.itemOptions.add(new ItemOption(50, 15));
        submarine.itemOptions.add(new ItemOption(77, 15));
        submarine.itemOptions.add(new ItemOption(103, 15));
        submarine.itemOptions.add(new ItemOption(14, 10));
        rewards.add(submarine);

        Item petDragon = ItemService.gI().createNewItem((short) 1771);
        petDragon.itemOptions.add(new ItemOption(50, 18));
        petDragon.itemOptions.add(new ItemOption(77, 18));
        petDragon.itemOptions.add(new ItemOption(5, 18));
        petDragon.itemOptions.add(new ItemOption(14, 10));
        petDragon.itemOptions.add(new ItemOption(236, 15));
        rewards.add(petDragon);

        Item hammer = ItemService.gI().createNewItem((short) 1772);
        hammer.itemOptions.add(new ItemOption(50, 15));
        hammer.itemOptions.add(new ItemOption(77, 15));
        hammer.itemOptions.add(new ItemOption(103, 15));
        hammer.itemOptions.add(new ItemOption(236, 15));
        rewards.add(hammer);

        Item caiTrang = ItemService.gI().createNewItem((short) 1557);
        caiTrang.itemOptions.add(new ItemOption(50, 25));
        caiTrang.itemOptions.add(new ItemOption(77, 25));
        caiTrang.itemOptions.add(new ItemOption(117, 25));
        caiTrang.itemOptions.add(new ItemOption(236, 25));
        rewards.add(caiTrang);

        Item capsule = ItemService.gI().createNewItem((short) 1655, 5);
        capsule.itemOptions.add(new ItemOption(30, 0));
        rewards.add(capsule);
        rewards.add(ItemService.gI().createNewItem((short) 1204, 20));
        return rewards;
    }
}
