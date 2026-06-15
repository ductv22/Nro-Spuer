package nro.models.combine;

import nro.models.consts.ConstFont;
import nro.models.consts.ConstNpc;
import nro.models.item.Item;
import nro.models.player.Player;
import nro.models.services.ItemService;
import nro.models.services.Service;
import nro.models.services.InventoryService;
import nro.models.utils.Util;

/**
 *
 * @author By Đức Đẹp Trai
 */

public class NangCapSachTuyetKy {

    private static final int KIM_BAM_GIAY_ID = 1285;
    private static final int REQUIRED_KIM_BAM_GIAY_QUANTITY = 10;
    private static final int SUCCESS_RATE_PERCENT = 10;
    private static final int OPTION_DO_BEN = 212;
    private static final int BONUS_DO_BEN_CAP_2 = 1000;
    private static final int MAX_DO_BEN_CAP_2 = 2000;

    public static void showInfoCombine(Player player) {
        showInfoCombine(player, false);
    }

    public static void showInfoCombine(Player player, boolean suPhu) {
        if (!hasRequiredItems(player)) {
            Service.gI().sendDialogMessage(player, "Cần Sách Tuyệt Kỹ 1 và 10 Kìm bấm giấy.");
            return;
        }

        Item sachTuyetKy = null;
        Item kimBamGiay = null;

        for (Item item : player.combineNew.itemsCombine) {
            if (item == null || !item.isNotNullItem() || item.template == null) {
                continue;
            }
            if (item.isSachTuyetKy()) {
                sachTuyetKy = item;
            } else if (item.template.id == KIM_BAM_GIAY_ID) {
                kimBamGiay = item;
            }
        }

        if (sachTuyetKy == null || kimBamGiay == null) {
            Service.gI().sendDialogMessage(player, "Cần Sách Tuyệt Kỹ 1 và 10 Kìm bấm giấy.");
            return;
        }

        String tenLoaiSach = suPhu ? "Sư Phụ" : "Đệ Tử";
        String statusColor = kimBamGiay.quantity >= REQUIRED_KIM_BAM_GIAY_QUANTITY ? ConstFont.BOLD_BLUE : ConstFont.BOLD_RED;
        String message = String.format(
            "%sNâng cấp sách tuyệt kỹ %s\n%sCần 10 Kìm bấm giấy\n%sTỉ lệ thành công: %d%%\n%sThành công: Sách cấp 2 được cộng thêm 1000 độ bền\n%sNâng cấp thất bại sẽ mất 10 Kìm bấm giấy",
            ConstFont.BOLD_BLUE, tenLoaiSach, statusColor, ConstFont.BOLD_BLUE, SUCCESS_RATE_PERCENT, ConstFont.BOLD_BLUE, ConstFont.BOLD_BLUE
        );

        if (kimBamGiay.quantity < REQUIRED_KIM_BAM_GIAY_QUANTITY) {
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU, message,
                    String.format("Còn thiếu\n%d Kìm bấm giấy", REQUIRED_KIM_BAM_GIAY_QUANTITY - kimBamGiay.quantity));
            return;
        }

        CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.MENU_START_COMBINE, message,
                "Nâng cấp", "Từ chối");
    }

    public static void nangCapSachTuyetKy(Player player) {
        nangCapSachTuyetKy(player, false);
    }

    public static void nangCapSachTuyetKy(Player player, boolean suPhu) {
        if (!hasRequiredItems(player)) {
            return;
        }

        Item sachTuyetKy = null;
        Item kimBamGiay = null;

        for (Item item : player.combineNew.itemsCombine) {
            if (item == null || !item.isNotNullItem() || item.template == null) {
                continue;
            }
            if (item.isSachTuyetKy()) {
                sachTuyetKy = item;
            } else if (item.template.id == KIM_BAM_GIAY_ID) {
                kimBamGiay = item;
            }
        }

        if (sachTuyetKy == null || kimBamGiay == null) {
            return;
        }

        if (Util.isTrue(SUCCESS_RATE_PERCENT, 100)) {
            int newTemplateId = getTemplateIdAfterUpgrade(sachTuyetKy.template.id, suPhu);
            if (newTemplateId > 0) {
                sachTuyetKy.template = ItemService.gI().getTemplate(newTemplateId);
                congDoBenSachCap2(sachTuyetKy);
                CombineService.gI().sendEffectSuccessCombine(player);
            } else {
                CombineService.gI().sendEffectFailCombine(player);
            }
        } else {
            CombineService.gI().sendEffectFailCombine(player);
        }

        InventoryService.gI().subQuantityItemsBag(player, kimBamGiay, REQUIRED_KIM_BAM_GIAY_QUANTITY);
        InventoryService.gI().sendItemBags(player);
        CombineService.gI().reOpenItemCombine(player);
    }

    private static int getTemplateIdAfterUpgrade(int templateId, boolean suPhu) {
        if (suPhu) {
            switch (templateId) {
                case 1044:
                    return 1847;
                case 1211:
                    return 1848;
                case 1212:
                    return 1849;
                default:
                    return -1;
            }
        }
        switch (templateId) {
            case 1044:
                return 1278;
            case 1211:
                return 1279;
            case 1212:
                return 1280;
            default:
                return -1;
        }
    }

    private static void congDoBenSachCap2(Item sachTuyetKy) {
        if (sachTuyetKy == null || sachTuyetKy.itemOptions == null) {
            return;
        }
        Item.ItemOption optionDoBen = sachTuyetKy.getOptionById(OPTION_DO_BEN);
        if (optionDoBen != null) {
            optionDoBen.param += BONUS_DO_BEN_CAP_2;
            if (optionDoBen.param > MAX_DO_BEN_CAP_2) {
                optionDoBen.param = MAX_DO_BEN_CAP_2;
            }
        } else {
            sachTuyetKy.itemOptions.add(new Item.ItemOption(OPTION_DO_BEN, MAX_DO_BEN_CAP_2));
        }
    }

    private static boolean hasRequiredItems(Player player) {
        if (player.combineNew.itemsCombine.size() != 2) {
            return false;
        }

        boolean hasSachTuyetKy = false;
        boolean hasKimBamGiay = false;

        for (Item item : player.combineNew.itemsCombine) {
            if (item == null || !item.isNotNullItem() || item.template == null) {
                continue;
            }
            if (item.isSachTuyetKy()) {
                hasSachTuyetKy = true;
            } else if (item.template.id == KIM_BAM_GIAY_ID && item.quantity >= REQUIRED_KIM_BAM_GIAY_QUANTITY) {
                hasKimBamGiay = true;
            }
        }

        return hasSachTuyetKy && hasKimBamGiay;
    }
}
