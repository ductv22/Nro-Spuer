package nro.models.combine;

import nro.models.consts.ConstNpc;
import nro.models.item.Item;
import nro.models.player.Player;
import nro.models.services.Service;
import nro.models.services.InventoryService;
import nro.models.utils.Util;

/**
 *
 * @author By Đức Đẹp Trai
 */

public class HoiPhucSach {

    private static int getMaxDoBen(Item sachTuyetKy) {
        if (sachTuyetKy != null && sachTuyetKy.isSachTuyetKy2()) {
            return 2000;
        }
        return 1000;
    }

    private static int getGem(int param, int maxDoBen) {
        int missingDoBen = maxDoBen - param;
        if (missingDoBen <= 0) {
            return 0;
        }
        int gem = missingDoBen * 50 / 1000;
        if (gem < 5) {
            gem = 5;
        }
        return gem;
    }
    
    public static void showInfoCombine(Player player) {
        if (player.combineNew.itemsCombine.size() != 1) {
            Service.gI().sendDialogMessage(player, "Cần Sách Tuyệt Kỹ hỏng để phục hồi.");
            return;
        }
        Item sachTuyetKy = null;
        for (Item item : player.combineNew.itemsCombine) {
            if (item == null || !item.isNotNullItem() || item.template == null) {
                continue;
            }
            if (item.isSachTuyetKy() || item.isSachTuyetKy2()) {
                sachTuyetKy = item;
            }
        }
        if (sachTuyetKy == null) {
            Service.gI().sendDialogMessage(player, "Cần Sách Tuyệt Kỹ hỏng để phục hồi.");
            return;
        }
        int maxDoBen = getMaxDoBen(sachTuyetKy);
        int doBen = sachTuyetKy.getOptionParam(212);
        if (doBen >= maxDoBen) {
            Service.gI().sendDialogMessage(player, "Cần Sách Tuyệt Kỹ hỏng để phục hồi.");
            return;
        }
        int gem = getGem(doBen, maxDoBen);
        StringBuilder text = new StringBuilder();
        text.append("Phục hồi Sách Tuyệt Kỹ ?\n");
        text.append("1 cuốn\n");
        text.append(maxDoBen - doBen).append(" điểm độ bền cần hồi phục\n");
        text.append("Cần ").append(gem).append(" ngọc");
        if (player.inventory.getGem() < gem) {
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU, text.toString(),
                    "Còn thiếu\n" + Util.numberToMoney(gem - player.inventory.getGem()) + " ngọc");
            return;
        }
        CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.MENU_START_COMBINE, text.toString(),
                "Đồng ý", "Từ chối");
    }

    public static void hoiPhucSach(Player player) {
        if (player.combineNew.itemsCombine.size() != 1) {
            return;
        }
        Item sachTuyetKy = null;
        for (Item item : player.combineNew.itemsCombine) {
            if (item == null || !item.isNotNullItem() || item.template == null) {
                continue;
            }
            if (item.isSachTuyetKy() || item.isSachTuyetKy2()) {
                sachTuyetKy = item;
            }
        }
        if (sachTuyetKy == null) {
            return;
        }
        int maxDoBen = getMaxDoBen(sachTuyetKy);
        int doBen = sachTuyetKy.getOptionParam(212);
        if (doBen >= maxDoBen) {
            return;
        }
        int gem = getGem(doBen, maxDoBen);
        if (player.inventory.getGem() < gem) {
            return;
        }
        player.inventory.subGem(gem);
        Item.ItemOption optionDoBen = sachTuyetKy.getOptionById(212);
        if (optionDoBen != null) {
            optionDoBen.param = maxDoBen;
        } else {
            sachTuyetKy.itemOptions.add(new Item.ItemOption(212, maxDoBen));
        }
        CombineService.gI().sendEffectSuccessCombine(player);
        Service.gI().sendMoney(player);
        InventoryService.gI().sendItemBags(player);
        CombineService.gI().reOpenItemCombine(player);
    }
}
