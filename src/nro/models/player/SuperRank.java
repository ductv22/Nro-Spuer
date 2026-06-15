package nro.models.player;

import java.util.ArrayList;
import java.util.List;
import nro.models.consts.ConstTaskBadges;
import nro.models.matches.dai_hoi_vo_thuat.SuperRankService;
import nro.models.services.Service;
import nro.models.services.InventoryService;
import nro.models.services.ItemService;
import nro.models.item.Item;
import nro.models.item.Item.ItemOption;
import nro.models.database.SuperRankDAO;
import nro.models.database.PlayerDAO;
import nro.models.map.service.NpcService;
import nro.models.task.BadgesTaskService;

/**
 *
 * @author By Đức Đẹp Trai
 * 
 */

public class SuperRank {

    private Player player;
    public int rank;
    public int win;
    public int lose;
    public List<String> history;
    public List<Long> lastTime;
    public long lastPKTime;
    public long lastRewardTime;
    public int ticket = 3;

    public SuperRank(Player player) {
        this.player = player;
        this.history = new ArrayList<>();
        this.lastTime = new ArrayList<>();
    }

    public void history(String text, long lastTime) {
        if (this.history.size() > 4) {
            // this.history.removeFirst();
            // this.lastTime.removeFirst();
        }
        this.history.add(text);
        this.lastTime.add(lastTime);
    }

    public void reward() {
        if (player == null || player.inventory == null || player.inventory.itemsBox == null) {
            return;
        }
        if (rank == 1) {
            BadgesTaskService.updateCountBagesTask(player, ConstTaskBadges.CAO_THU_SIEU_HANG, 1);
        }

        int quantity = SuperRankService.gI().reward(rank);
        if (quantity > 0) {
            Item reward = ItemService.gI().createNewItem((short) 1819, quantity);
            reward.itemOptions.add(new ItemOption(30, 0));
            boolean added = InventoryService.gI().addItemBox(player, reward);
            if (added) {
                InventoryService.gI().sendItemBox(player, false);
                Service.gI().sendThongBao(player, "Bạn đang ở TOP " + rank + " Siêu Hạng, nhận được " + quantity + " thỏi vàng trong rương");
            } else {
                Service.gI().sendThongBao(player, "Rương đồ đã đầy, không thể nhận thưởng TOP " + rank + " Siêu Hạng. Hãy dọn rương rồi đăng nhập lại hoặc báo admin kiểm tra.");
                return;
            }
        }

        lastRewardTime = System.currentTimeMillis();
        SuperRankDAO.updateData(player);
        PlayerDAO.updatePlayer(player);
    }

    public void dispose() {
        history.clear();
        lastTime.clear();
        win = -1;
        lose = -1;
        lastPKTime = -1;
        player = null;
    }
}
