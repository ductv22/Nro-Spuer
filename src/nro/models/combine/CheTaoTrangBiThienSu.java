
package nro.models.combine;

import nro.models.consts.ConstNpc;
import nro.models.item.Item;
import nro.models.item.Item.ItemOption;
import java.util.ArrayList;
import java.util.Arrays;
import nro.models.player.Player;
import nro.models.services.ItemService;
import nro.models.services.Service;
import nro.models.services.InventoryService;
import nro.models.utils.Util;

/**
 *
 * @author By Đức Đẹp Trai
 */
public class CheTaoTrangBiThienSu {

    private static final int GOLD_COST = 500_000_000;
    private static final int REQUIRED_MANH_TS = 999;
    private static final int BASE_SUCCESS_RATE = 25;
    private static final int MAX_SUCCESS_RATE = 75;
    private static final short[][] ITEM_IDS = {
        {1048, 1051, 1054, 1057, 1060},
        {1049, 1052, 1055, 1058, 1061},
        {1050, 1053, 1056, 1059, 1062}
    };

    public static void showInfoCombine(Player player) {
        CombineMaterial material = getMaterial(player, false);
        if (material.error != null) {
            CombineService.gI().whis.createOtherMenu(player, ConstNpc.IGNORE_MENU, material.error, "Đóng");
            return;
        }

        StringBuilder npcSay = new StringBuilder();
        npcSay.append("|2|Chế tạo trang bị thiên sứ\n\n");
        npcSay.append("|2|Tỉ lệ thành công: ").append(material.successRate).append("%\n");
        npcSay.append("|2|Tỉ lệ ra thêm ").append(material.luckyRate).append("%\n");
        npcSay.append("|2|Cần 1 ").append(material.congThuc.template.name).append("\n");
        npcSay.append("|2|Cần ").append(REQUIRED_MANH_TS).append(" ").append(material.manhTS.template.name).append("\n");
        npcSay.append("|2|Cần: ").append(Util.numberToMoney(GOLD_COST)).append(" vàng\n");
        if (material.daNangCap != null) {
            npcSay.append("|1|Đá nâng cấp: ").append(material.daNangCap.template.name)
                    .append(" (+").append(getUpgradeStoneBonusRate(material.daNangCap)).append("% thành công)\n");
        } else {
            npcSay.append("|7|Không dùng đá nâng cấp: chỉ dùng tỉ lệ mặc định\n");
        }
        if (material.daMayMan != null) {
            npcSay.append("|1|Đá may mắn: ").append(material.daMayMan.template.name)
                    .append(" (+").append(material.luckyRate).append("% ra dòng phụ, chỉ số tối đa 5%)\n");
        } else {
            npcSay.append("|7|Không dùng đá may mắn: không có tỉ lệ dòng phụ\n");
        }

        if (player.inventory.gold < GOLD_COST) {
            npcSay.append("|7|Còn thiếu ").append(Util.numberToMoney(GOLD_COST - player.inventory.gold)).append(" vàng");
            CombineService.gI().whis.createOtherMenu(player, ConstNpc.IGNORE_MENU, npcSay.toString(), "Đóng");
            return;
        }
        if (InventoryService.gI().getCountEmptyBag(player) < 1) {
            npcSay.append("|7|Hành trang cần ít nhất 1 ô trống");
            CombineService.gI().whis.createOtherMenu(player, ConstNpc.IGNORE_MENU, npcSay.toString(), "Đóng");
            return;
        }

        CombineService.gI().whis.createOtherMenu(player, CombineService.CHE_TAO_TRANG_BI_THIEN_SU,
                npcSay.toString(), "Nâng cấp\n500tr vàng", "Hủy");
    }

    public static void CheTaoTS(Player player) {
        CombineMaterial material = getMaterial(player, true);
        if (material.error != null) {
            Service.gI().sendThongBao(player, material.error.replace("|7|", "").replace("|2|", ""));
            return;
        }
        if (player.inventory.gold < GOLD_COST) {
            Service.gI().sendThongBao(player, "Không đủ vàng để thực hiện");
            return;
        }
        if (InventoryService.gI().getCountEmptyBag(player) < 1) {
            Service.gI().sendThongBao(player, "Bạn phải có ít nhất 1 ô trống hành trang");
            return;
        }

        int gender = material.congThuc.template.gender > 2 ? player.gender : material.congThuc.template.gender;
        Item itemTS = ItemService.gI().DoThienSu(ITEM_IDS[gender][material.manhTS.typeIdManh()], material.congThuc.template.gender);
        addLuckyOption(itemTS, material.luckyRate);
        applyRandomPowerRequireOption21(itemTS);
        if (!canReceiveTrangBiThienSu(player, itemTS, material)) {
            Service.gI().sendThongBao(player, "Hành trang không đủ chỗ trống để nhận vật phẩm.");
            return;
        }

        player.inventory.gold -= GOLD_COST;
        boolean success = Util.isTrue(material.successRate, 100);
        if (success) {
            if (InventoryService.gI().addItemBag(player, itemTS)) {
                CombineService.gI().sendEffectSuccessCombine(player);
                Service.gI().sendThongBao(player, "Bạn đã nhận được " + itemTS.template.name);
            } else {
                Service.gI().sendThongBao(player, "Không thể nhận vật phẩm, vui lòng kiểm tra hành trang.");
                return;
            }
        } else {
            CombineService.gI().sendEffectFailCombine(player);
            Service.gI().sendThongBao(player, "Chế tạo trang bị thiên sứ thất bại");
        }

        consumeMaterials(player, material);
        InventoryService.gI().sendItemBags(player);
        Service.gI().sendMoney(player);
        player.combineNew.itemsCombine.clear();
        CombineService.gI().reOpenItemCombine(player);
    }

    private static CombineMaterial getMaterial(Player player, boolean strict) {
        CombineMaterial material = new CombineMaterial();
        if (player == null || player.combineNew == null) {
            material.error = "Dữ liệu chế tạo không hợp lệ";
            return material;
        }
        int count = player.combineNew.itemsCombine.size();
        if (count < 2 || count > 4) {
            material.error = "Cần 1 công thức, " + REQUIRED_MANH_TS + " mảnh thiên sứ. Đá nâng cấp và đá may mắn là tùy chọn";
            return material;
        }

        for (Item item : player.combineNew.itemsCombine) {
            if (item == null || !item.isNotNullItem() || item.template == null) {
                continue;
            }
            if (item.isCongThucVip()) {
                if (material.congThuc != null) {
                    material.error = "Chỉ được chọn 1 công thức";
                    return material;
                }
                material.congThuc = item;
            } else if (item.isManhTS()) {
                if (material.manhTS != null) {
                    material.error = "Chỉ được chọn 1 loại mảnh thiên sứ";
                    return material;
                }
                material.manhTS = item;
            } else if (item.isDaNangCap1()) {
                if (material.daNangCap != null) {
                    material.error = "Chỉ được chọn 1 đá nâng cấp";
                    return material;
                }
                material.daNangCap = item;
            } else if (item.isDaMayMan()) {
                if (material.daMayMan != null) {
                    material.error = "Chỉ được chọn 1 đá may mắn";
                    return material;
                }
                material.daMayMan = item;
            } else {
                material.error = "Vật phẩm " + item.template.name + " không dùng để chế tạo trang bị thiên sứ";
                return material;
            }
        }

        if (material.congThuc == null) {
            material.error = "Thiếu Công Thức";
            return material;
        }
        if (material.manhTS == null || getMaterialAmount(material.manhTS) < REQUIRED_MANH_TS) {
            int current = material.manhTS == null ? 0 : getMaterialAmount(material.manhTS);
            material.error = "Thiếu Mảnh Thiên Sứ: " + current + "/" + REQUIRED_MANH_TS;
            return material;
        }
        if (material.manhTS.typeIdManh() < 0 || material.manhTS.typeIdManh() > 4) {
            material.error = "Loại mảnh thiên sứ không hợp lệ";
            return material;
        }

        material.successRate = Math.min(MAX_SUCCESS_RATE, BASE_SUCCESS_RATE + getUpgradeStoneBonusRate(material.daNangCap));
        material.luckyRate = getLuckyStoneRate(material.daMayMan);
        return material;
    }

    private static int getUpgradeStoneBonusRate(Item item) {
        if (item == null || item.template == null || item.template.id < 1074 || item.template.id > 1078) {
            return 0;
        }
        return (item.template.id - 1073) * 10;
    }

    private static int getLuckyStoneRate(Item item) {
        if (item == null || item.template == null || item.template.id < 1079 || item.template.id > 1083) {
            return 0;
        }
        return item.template.id - 1078;
    }

    private static int getMaterialAmount(Item item) {
        if (item == null || item.template == null) {
            return 0;
        }
        int opt31 = item.getOptionParam(31);
        return opt31 > 0 ? opt31 : item.quantity;
    }

    private static void consumeMaterials(Player player, CombineMaterial material) {
        InventoryService.gI().subQuantityItemsBag(player, material.congThuc, 1);
        InventoryService.gI().subQuantityItemsBag(player, material.manhTS, REQUIRED_MANH_TS);
        if (material.daNangCap != null) {
            InventoryService.gI().subQuantityItemsBag(player, material.daNangCap, 1);
        }
        if (material.daMayMan != null) {
            InventoryService.gI().subQuantityItemsBag(player, material.daMayMan, 1);
        }
    }

    private static boolean canReceiveTrangBiThienSu(Player player, Item itemTS, CombineMaterial material) {
        if (material.daNangCap != null && material.daMayMan != null) {
            return CombineSafe.canAddAfterConsumes(player, itemTS,
                    material.congThuc, 1,
                    material.manhTS, REQUIRED_MANH_TS,
                    material.daNangCap, 1,
                    material.daMayMan, 1);
        }
        if (material.daNangCap != null) {
            return CombineSafe.canAddAfterConsumes(player, itemTS,
                    material.congThuc, 1,
                    material.manhTS, REQUIRED_MANH_TS,
                    material.daNangCap, 1);
        }
        if (material.daMayMan != null) {
            return CombineSafe.canAddAfterConsumes(player, itemTS,
                    material.congThuc, 1,
                    material.manhTS, REQUIRED_MANH_TS,
                    material.daMayMan, 1);
        }
        return CombineSafe.canAddAfterConsumes(player, itemTS,
                material.congThuc, 1,
                material.manhTS, REQUIRED_MANH_TS);
    }

    private static void addLuckyOption(Item itemTS, int luckyRate) {
        if (itemTS == null || luckyRate <= 0 || !Util.isTrue(luckyRate, 100)) {
            return;
        }
        ArrayList<Integer> options = new ArrayList<>(Arrays.asList(77, 80, 81, 103, 50, 94, 5));
        int optionId = options.get(Util.nextInt(0, options.size() - 1));
        itemTS.itemOptions.add(new ItemOption(optionId, Util.nextInt(1, 5)));
    }

    private static void applyRandomPowerRequireOption21(Item itemTS) {
        if (itemTS == null || itemTS.itemOptions == null) {
            return;
        }
        int param = Util.nextInt(90, 120);
        for (ItemOption option : itemTS.itemOptions) {
            if (option != null && option.optionTemplate != null && option.optionTemplate.id == 21) {
                option.param = param;
                return;
            }
        }
        itemTS.itemOptions.add(new ItemOption(21, param));
    }

    private static class CombineMaterial {
        Item congThuc;
        Item manhTS;
        Item daNangCap;
        Item daMayMan;
        int successRate;
        int luckyRate;
        String error;
    }
}
