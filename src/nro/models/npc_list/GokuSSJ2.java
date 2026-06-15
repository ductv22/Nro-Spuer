package nro.models.npc_list;

import java.util.ArrayList;
import java.util.List;
import nro.models.consts.ConstNpc;
import nro.models.consts.ConstTask;
import nro.models.item.Item;
import nro.models.map.Zone;
import nro.models.map.service.ChangeMapService;
import nro.models.map.service.MapService;
import nro.models.npc.Npc;
import nro.models.player.Player;
import nro.models.server.Client;
import nro.models.services.InventoryService;
import nro.models.services.ItemService;
import nro.models.services.Service;
import nro.models.services.TaskService;
import nro.models.utils.Util;

/**
 *
 * @author By Đức Đẹp Trai
 * 
 */

public class GokuSSJ2 extends Npc {

    private static final int BI_KIEP_ID = 590;
    private static final int BI_KIEP_OPTION_ID = 31;
    private static final int BI_KIEP_REQUIRE = 9999;
    private static final int DUOI_KHI_BARDUCK_ID = 1045;
    private static final int DUOI_KHI_REWARD_QUANTITY = 10;
    private static final int MAP_PHONG_THI_NGHIEM_MYUU = 166;
    private static final int MAP_YARDRAT = 133;
    private static final int YARDRAT_RETURN_X = 1323;
    private static final int YARDRAT_RETURN_Y = 288;

    public GokuSSJ2(int mapId, int status, int cx, int cy, int tempId, int avartar) {
        super(mapId, status, cx, cy, tempId, avartar);
    }

    @Override
    public void openBaseMenu(Player player) {
        if (canOpenNpc(player)) {
            if (this.mapId == MAP_PHONG_THI_NGHIEM_MYUU) {
                this.createOtherMenu(player, ConstNpc.BASE_MENU,
                        "Ta sẽ đưa con quay về Hành Tinh Yardrat.",
                        "Quay về", "Đóng");
                return;
            }
            if (TaskService.gI().isCurrentTask(player, ConstTask.TASK_31_0)) {
                TaskService.gI().checkDoneTaskTalkNpc(player, this);
                this.createOtherMenu(player, ConstNpc.BASE_MENU,
                        "Muốn học dịch chuyển tức thời, trước hết hãy thu thập đủ 9.999 Bí Kiếp tại Hành Tinh Yardrat.",
                        "OK");
                return;
            }
            if (TaskService.gI().isCurrentTask(player, ConstTask.TASK_31_1)) {
                int current = player.playerTask.taskMain.subTasks.get(player.playerTask.taskMain.index).count;
                this.createOtherMenu(player, ConstNpc.BASE_MENU,
                        "Hãy tiếp tục thu thập Bí Kiếp tại các map Hành Tinh Yardrat.\nTiến độ: " + current + "/" + BI_KIEP_REQUIRE,
                        "OK");
                return;
            }
            if (TaskService.gI().isCurrentTask(player, ConstTask.TASK_31_2)) {
                this.createOtherMenu(player, ConstNpc.BASE_MENU,
                        "Con đã thu thập đủ Bí Kiếp rồi chứ? Hãy báo cáo để ta kiểm tra.",
                        "Báo cáo", "Đóng");
                return;
            }
            if (TaskService.gI().isCurrentTask(player, ConstTask.TASK_31_3)) {
                int soluong = InventoryService.gI().getParam(player, BI_KIEP_OPTION_ID, BI_KIEP_ID);
                this.createOtherMenu(player, ConstNpc.BASE_MENU,
                        "Ta có thể đổi cho con võ phục Yardrat.\nCần: 9.999 Bí Kiếp\nHiện có: " + soluong + "/" + BI_KIEP_REQUIRE,
                        "Đổi", "Đóng");
                return;
            }
            if (TaskService.gI().isCurrentTask(player, ConstTask.TASK_31_4)) {
                this.createOtherMenu(player, ConstNpc.BASE_MENU,
                        "Hãy mặc võ phục Yardrat rồi thử dịch chuyển tức thời tới một người chơi ngẫu nhiên.",
                        "Dịch chuyển\nthử", "Đóng");
                return;
            }
            if (TaskService.gI().isCurrentTask(player, ConstTask.TASK_32_3)) {
                this.createOtherMenu(player, ConstNpc.BASE_MENU,
                        "Con đã mang được Đuôi khỉ của Bardock về rồi sao? Hãy báo cáo để nhận phần thưởng.\nNếu cần quay lại Phòng thí nghiệm Myuu thì ta vẫn có thể đưa con tới đó.",
                        "Báo cáo", "Tới phòng\nthí nghiệm", "Đóng");
                return;
            }
            if (hasReachedMyuuTask(player)) {
                this.createOtherMenu(player, ConstNpc.BASE_MENU,
                        "Ta có thể đưa con tới Phòng thí nghiệm Myuu bất cứ khi nào con cần.",
                        "Tới phòng\nthí nghiệm", "Đóng");
                return;
            }

            this.createOtherMenu(player, ConstNpc.BASE_MENU,
                    "Hãy cố gắng luyện tập. Khi đến nhiệm vụ Yardrat, ta sẽ hướng dẫn con thu thập Bí Kiếp.",
                    "OK");
        }
    }

    @Override
    public void confirmMenu(Player player, int select) {
        if (canOpenNpc(player)) {
            if (this.mapId == MAP_PHONG_THI_NGHIEM_MYUU) {
                if (select == 0) {
                    goBackToYardrat(player);
                }
                return;
            }
            if (TaskService.gI().isCurrentTask(player, ConstTask.TASK_32_3)) {
                if (select == 0) {
                    rewardDuoiKhiBarduck(player);
                } else if (select == 1) {
                    goToMyuuLaboratory(player);
                }
                return;
            }

            if (hasReachedMyuuTask(player)) {
                if (select == 0) {
                    goToMyuuLaboratory(player);
                }
                return;
            }

            if (select != 0) {
                return;
            }

            if (TaskService.gI().isCurrentTask(player, ConstTask.TASK_31_2)) {
                TaskService.gI().checkDoneTaskTalkNpc(player, this);
                return;
            }

            if (TaskService.gI().isCurrentTask(player, ConstTask.TASK_31_3)) {
                exchangeYardratCostume(player, true);
                return;
            }

            if (TaskService.gI().isCurrentTask(player, ConstTask.TASK_31_4)) {
                teleportToRandomPlayerForTask(player);
            }
        }
    }

    private boolean hasReachedMyuuTask(Player player) {
        return TaskService.gI().getIdTask(player) >= ConstTask.TASK_32_0;
    }

    private void goToMyuuLaboratory(Player player) {
        ChangeMapService.gI().changeMapBySpaceShip(player, MAP_PHONG_THI_NGHIEM_MYUU, -1, 100);
    }

    private void goBackToYardrat(Player player) {
        ChangeMapService.gI().changeMap(player, MAP_YARDRAT, -1, YARDRAT_RETURN_X, YARDRAT_RETURN_Y);
    }

    private void exchangeYardratCostume(Player player, boolean isTaskExchange) {
        int soluong = InventoryService.gI().getParam(player, BI_KIEP_OPTION_ID, BI_KIEP_ID);
        if (soluong < BI_KIEP_REQUIRE) {
            Service.gI().sendThongBao(player, "bạn không có đủ Bí Kiếp để trao đổi");
            return;
        }

        Item yardart = ItemService.gI().createNewItem((short) (player.gender + 592));
        yardart.itemOptions.add(new Item.ItemOption(47, 400));
        yardart.itemOptions.add(new Item.ItemOption(97, 10));
        yardart.itemOptions.add(new Item.ItemOption(14, 10));

        if (!InventoryService.gI().addItemBag(player, yardart)) {
            Service.gI().sendThongBao(player, "Hành trang không còn chỗ trống");
            return;
        }

        InventoryService.gI().subParamItemsBag(player, BI_KIEP_ID, BI_KIEP_OPTION_ID, BI_KIEP_REQUIRE);
        InventoryService.gI().sendItemBags(player);
        Service.gI().sendThongBao(player, "Bạn nhận được võ phục của người Yardrat");

        if (isTaskExchange) {
            TaskService.gI().checkDoneTaskYardratExchange(player);
        }
    }

    private boolean isWearingYardratCostume(Player player) {
        if (player == null || player.inventory == null || player.inventory.itemsBody == null || player.inventory.itemsBody.size() <= 5) {
            return false;
        }
        Item body = player.inventory.itemsBody.get(5);
        return body != null && body.isNotNullItem() && body.template != null
                && body.template.id >= 592 && body.template.id <= 594;
    }

    private void teleportToRandomPlayerForTask(Player player) {
        if (!isWearingYardratCostume(player)) {
            Service.gI().sendThongBao(player, "Hãy mặc võ phục Yardrat trước khi thử dịch chuyển");
            return;
        }
        List<Player> targets = new ArrayList<>();
        for (Player target : Client.gI().getPlayers()) {
            if (target == null || target == player || !target.isPl() || target.isDie() || target.zone == null || target.zone.map == null) {
                continue;
            }
            if (target.itemTime != null && target.itemTime.isUseAnDanh) {
                continue;
            }
            int mapId = target.zone.map.mapId;
            if (MapService.gI().isMapOffline(mapId) || MapService.gI().isMapBlackBallWar(mapId)
                    || MapService.gI().isMapPhoBan(mapId) || MapService.gI().isMapMaBu(mapId)) {
                continue;
            }
            Zone zoneJoin = ChangeMapService.gI().checkMapCanJoin(player, target.zone);
            if (zoneJoin != null && (player.isAdmin() || zoneJoin.getNumOfPlayers() < zoneJoin.maxPlayer)) {
                targets.add(target);
            }
        }

        if (targets.isEmpty()) {
            Service.gI().sendThongBao(player, "Hiện không có mục tiêu phù hợp để dịch chuyển");
            return;
        }

        Player target = targets.get(Util.nextInt(0, targets.size() - 1));
        Zone zoneJoin = ChangeMapService.gI().checkMapCanJoin(player, target.zone);
        if (zoneJoin == null) {
            Service.gI().sendThongBao(player, "Không thể dịch chuyển lúc này");
            return;
        }
        ChangeMapService.gI().changeMapYardrat(player, zoneJoin, target.location.x + Util.nextInt(-5, 5), target.location.y);
        TaskService.gI().checkDoneTaskYardratTeleport(player);
    }

    private void rewardDuoiKhiBarduck(Player player) {
        Item reward = ItemService.gI().createNewItem((short) DUOI_KHI_BARDUCK_ID, DUOI_KHI_REWARD_QUANTITY);
        if (!InventoryService.gI().addItemBag(player, reward)) {
            Service.gI().sendThongBao(player, "Hành trang không còn chỗ trống");
            return;
        }
        InventoryService.gI().sendItemBags(player);
        Service.gI().sendThongBao(player, "Bạn nhận được x" + DUOI_KHI_REWARD_QUANTITY + " " + reward.template.name);
        TaskService.gI().checkDoneTaskGokuSSJ2Reward(player);
    }
}
