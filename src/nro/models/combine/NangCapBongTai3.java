package nro.models.combine;

import nro.models.consts.ConstNpc;
import nro.models.item.Item;
import nro.models.player.Player;
import nro.models.services.InventoryService;
import nro.models.services.ItemService;
import nro.models.services.Service;
import nro.models.utils.Util;

/**
 *
 * @author By Đức Đẹp Trai (patched by Đức Đẹp Trai)
 */
public class NangCapBongTai3 {

    private static final int GOLD_BONG_TAI = 500_000_000;
    private static final int GEM_BONG_TAI = 1_000;
    private static final int RATIO_BONG_TAI = 50;

    private static final int ITEM_BONG_TAI_2 = 921;
    private static final int ITEM_BONG_TAI_3 = 1816;

    private static final int ITEM_MANH_VO = 1818;
    private static final int ITEM_DA_XANH_LAM = 935;

    private static final int REQUIRE_MANH_VO = 9999;
    private static final int FAIL_LOSS_MANH_VO = 999;

    public static void showInfoCombine(Player player) {
        if (player.combineNew.itemsCombine.size() != 3) {
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                    "Cần 1 Bông tai Porata cấp 2, 9999 Mảnh vỡ bông tai cấp 3 và 1 Đá xanh lam", "Đóng");
            return;
        }

        Item bongTai2 = null;
        Item manhVo = null;
        Item daXanhLam = null;

        for (Item item : player.combineNew.itemsCombine) {
            if (item == null || !item.isNotNullItem() || item.template == null) {
                continue;
            }
            if (item.isNotNullItem()) {
                switch (item.template.id) {
                    case ITEM_BONG_TAI_2 -> bongTai2 = item;
                    case ITEM_MANH_VO -> manhVo = item;
                    case ITEM_DA_XANH_LAM -> daXanhLam = item;
                }
            }
        }

        if (bongTai2 == null || manhVo == null || daXanhLam == null) {
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                    "Cần 1 Bông tai Porata cấp 2, 9999 Mảnh vỡ bông tai và 1 Đá xanh lam", "Đóng");
            return;
        }

        player.combineNew.goldCombine = GOLD_BONG_TAI;
        player.combineNew.gemCombine = GEM_BONG_TAI;
        player.combineNew.ratioCombine = RATIO_BONG_TAI;

        int soManhVo = countItemInBag(player, ITEM_MANH_VO); // FIX: hỗ trợ item 1818 cộng dồn bằng option 31

        String npcSay = "|2|Bông tai Porata [+3]\n\n";
        npcSay += "|2|Tỉ lệ thành công: " + RATIO_BONG_TAI + "%\n";
        npcSay += "|2|Cần " + REQUIRE_MANH_VO + " " + manhVo.template.name + "\n";
        npcSay += "|2|Cần 1 " + daXanhLam.template.name + "\n";
        npcSay += "|2|Cần: " + Util.numberToMoney(GOLD_BONG_TAI) + " vàng\n";
        npcSay += "|2|Cần: " + GEM_BONG_TAI + " ngọc\n";
        npcSay += "|7|Thất bại: -" + FAIL_LOSS_MANH_VO + " " + manhVo.template.name + " (vẫn mất vàng + đá)\n";

        if (InventoryService.gI().findItemBag(player, ITEM_BONG_TAI_3) != null) {
            npcSay += "|7|Ngươi đã có bông tai Porata cấp 3 trong hành trang rồi.";
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU, npcSay, "Đóng");
            return;
        }

        if (soManhVo < REQUIRE_MANH_VO) {
            npcSay += "Còn thiếu " + (REQUIRE_MANH_VO - soManhVo) + " " + manhVo.template.name;
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU, npcSay, "Đóng");
            return;
        }

        if (getMaterialAmount(daXanhLam) < 1) {
            npcSay += "Còn thiếu " + (1 - getMaterialAmount(daXanhLam)) + " " + daXanhLam.template.name;
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU, npcSay, "Đóng");
            return;
        }

        if (player.inventory.gem < GEM_BONG_TAI) {
            npcSay += "Còn thiếu " + (GEM_BONG_TAI - player.inventory.gem) + " ngọc";
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU, npcSay, "Đóng");
            return;
        }

        if (player.inventory.gold < GOLD_BONG_TAI) {
            npcSay += "Còn thiếu " + Util.numberToMoney(GOLD_BONG_TAI - player.inventory.gold) + " vàng";
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU, npcSay, "Đóng");
            return;
        }

        CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.MENU_START_COMBINE, npcSay,
                "Nâng cấp\n" + Util.numberToMoney(GOLD_BONG_TAI) + " vàng\n" + GEM_BONG_TAI + " ngọc", "Từ chối");
    }

    public static void nangCapBongTai(Player player) {
        if (player.combineNew.itemsCombine.size() != 3) {
            return;
        }

        if (player.inventory.gold < GOLD_BONG_TAI) {
            Service.gI().sendThongBao(player, "Không đủ vàng để thực hiện");
            return;
        }
        if (player.inventory.gem < GEM_BONG_TAI) {
            Service.gI().sendThongBao(player, "Không đủ ngọc để thực hiện");
            return;
        }

        Item bongTai2 = null;
        Item manhVo = null;
        Item daXanhLam = null;

        for (Item item : player.combineNew.itemsCombine) {
            if (item == null || !item.isNotNullItem() || item.template == null) {
                continue;
            }
            if (item.template.id == ITEM_BONG_TAI_2) {
                bongTai2 = item;
            } else if (item.template.id == ITEM_MANH_VO) {
                manhVo = item;
            } else if (item.template.id == ITEM_DA_XANH_LAM) {
                daXanhLam = item;
            }
        }

        if (bongTai2 == null || manhVo == null || daXanhLam == null) {
            return;
        }

        if (InventoryService.gI().findItemBag(player, ITEM_BONG_TAI_3) != null) {
            Service.gI().sendThongBao(player, "Ngươi đã có bông tai Porata cấp 3 trong hành trang rồi.");
            return;
        }

        int soManhVo = countItemInBag(player, ITEM_MANH_VO); // FIX: hỗ trợ item 1818 cộng dồn bằng option 31
        if (soManhVo < REQUIRE_MANH_VO) {
            Service.gI().sendThongBao(player, "Không đủ mảnh vỡ bông tai để nâng cấp");
            return;
        }
        if (getMaterialAmount(daXanhLam) < 1) {
            Service.gI().sendThongBao(player, "Không đủ đá xanh lam để nâng cấp");
            return;
        }

        // Fail vẫn trừ vàng và nguyên liệu theo yêu cầu
        player.inventory.gold -= GOLD_BONG_TAI;
        player.inventory.gem -= GEM_BONG_TAI;
        removeOneMaterial(player, daXanhLam);

        boolean success = Util.isTrue(RATIO_BONG_TAI, 100);
        if (success) {
            // Nâng cấp Porata cấp 2 -> cấp 3
            bongTai2.template = ItemService.gI().getTemplate(ITEM_BONG_TAI_3);
            // Nếu Porata cấp 2 có sẵn chỉ số: nâng thành công thì xoá chỉ số cũ
            bongTai2.itemOptions.clear();
            bongTai2.itemOptions.add(new Item.ItemOption(72, 3)); // cấp +3
            ensureOption30(bongTai2);

            CombineService.gI().sendEffectSuccessCombine(player);
            removeStackedItemFromBag(player, ITEM_MANH_VO, REQUIRE_MANH_VO);
        } else {
            CombineService.gI().sendEffectFailCombine(player);
            removeStackedItemFromBag(player, ITEM_MANH_VO, FAIL_LOSS_MANH_VO);
        }

        InventoryService.gI().sendItemBags(player);
        Service.gI().sendMoney(player);
        CombineService.gI().reOpenItemCombine(player);
    }

    private static int getMaterialAmount(Item item) {
        if (item == null || item.template == null) {
            return 0;
        }
        int opt31 = item.getOptionParam(31);
        return opt31 > 0 ? opt31 : item.quantity;
    }

    private static int countItemInBag(Player player, int itemId) {
        int count = 0;
        for (Item item : player.inventory.itemsBag) {
            if (item != null && item.template != null && item.template.id == itemId) {
                count += getMaterialAmount(item);
            }
        }
        return count;
    }

    private static void removeStackedItemFromBag(Player player, int itemId, int amount) {
        for (int i = 0; i < player.inventory.itemsBag.size() && amount > 0; i++) {
            Item item = player.inventory.itemsBag.get(i);
            if (item == null || item.template == null || item.template.id != itemId) {
                continue;
            }
            int opt31 = item.getOptionParam(31);
            if (opt31 > 0) {
                int remove = Math.min(opt31, amount);
                for (Item.ItemOption io : item.itemOptions) {
                    if (io != null && io.optionTemplate != null && io.optionTemplate.id == 31) {
                        io.param -= remove;
                        break;
                    }
                }
                amount -= remove;
                if (item.getOptionParam(31) <= 0) {
                    player.inventory.itemsBag.set(i, ItemService.gI().createItemNull());
                }
            } else if (item.quantity > amount) {
                item.quantity -= amount;
                amount = 0;
            } else {
                amount -= item.quantity;
                player.inventory.itemsBag.set(i, ItemService.gI().createItemNull());
            }
        }
    }

    private static void removeOneMaterial(Player player, Item item) {
        if (item == null) {
            return;
        }
        if (item.getOptionParam(31) > 0) {
            removeStackedItemFromBag(player, item.template.id, 1);
        } else {
            InventoryService.gI().subQuantityItemsBag(player, item, 1);
        }
    }

    private static void ensureOption30(Item item) {
        if (item == null) {
            return;
        }
        for (Item.ItemOption io : item.itemOptions) {
            if (io != null && io.optionTemplate != null && io.optionTemplate.id == 30) {
                return;
            }
        }
        item.itemOptions.add(new Item.ItemOption(30, 0));
    }

}
