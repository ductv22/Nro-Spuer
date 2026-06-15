package nro.models.npc_list;

import nro.models.consts.ConstNpc;
import nro.models.npc.Npc;
import nro.models.player.Player;
import nro.models.services.TaskService;
import nro.models.item.Item;
import nro.models.services.InventoryService;
import nro.models.services.ItemService;
import nro.models.services.Service;
import nro.models.shop.ShopService;
import nro.models.utils.Util;
/**
 *
 * @author By Đức Đẹp Trai
 *
 */
public class Bardock extends Npc {

    public Bardock(int mapId, int status, int cx, int cy, int tempId, int avartar) {
        super(mapId, status, cx, cy, tempId, avartar);
    }

    @Override
    public void openBaseMenu(Player player) {
        if (canOpenNpc(player)) {
            if (TaskService.gI().checkDoneTaskTalkNpc(player, this)) {
                this.npcChat(player, "Tốt! Giờ tiếp tục nhiệm vụ nhé!");
                return;
            }
        }
    }

    @Override
public void confirmMenu(Player player, int select) {
    if (!canOpenNpc(player)) return;

    // Menu chính
    if (player.idMark.isBaseMenu()) {
        switch (select) {
            case 0 -> { // "Nhận nhiệm vụ"
                // Nếu bạn đang để TaskService xử lý nhiệm vụ khi nói chuyện NPC:
                TaskService.gI().checkDoneTaskTalkNpc(player, this);

                // Gợi ý thêm lời thoại
                this.npcChat(player, "Đi đến map 160-163 và hạ Tobi/Cabira theo yêu cầu!");
            }
            case 1 -> { // "Xem tiến độ"
                if (player.playerTask != null && player.playerTask.taskMain != null) {
                    var tm = player.playerTask.taskMain;
                    int idx = tm.index;
                    if (idx >= 0 && idx < tm.subTasks.size()) {
                        var st = tm.subTasks.get(idx);
                        this.createOtherMenu(player, ConstNpc.BASE_MENU,
                                "Tiến độ hiện tại:\n" + st.notify + "\n(" + st.count + "/" + st.maxCount + ")",
                                "OK");
                    }
                }
            }
        }
    }
}
}
