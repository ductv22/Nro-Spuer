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
public class NangChiSoBongTai3 {

    private static final int GOLD_BONG_TAI = 250_000_000;
    private static final int GEM_NANG_BT = 1_000;
    private static final int RATIO_NANG_CAP = 45;

    private static final int ITEM_BONG_TAI_3 = 1816;
    private static final int ITEM_HON_BONG_TAI = 934;
    private static final int ITEM_DA_XANH_LAM = 935;

    private static final int REQUIRE_HON = 199;

    public static void showInfoCombine(Player player) {
        if (player.combineNew.itemsCombine.size() == 3) {
            Item bongTai3 = null;
            Item honBongTai = null;
            Item daXanhLam = null;

            for (Item item : player.combineNew.itemsCombine) {
                if (item == null || !item.isNotNullItem() || item.template == null) {
                    continue;
                }
                if (item.isNotNullItem()) {
                    switch (item.template.id) {
                        case ITEM_BONG_TAI_3 -> bongTai3 = item;
                        case ITEM_HON_BONG_TAI -> honBongTai = item;
                        case ITEM_DA_XANH_LAM -> daXanhLam = item;
                    }
                }
            }

            if (bongTai3 != null && honBongTai != null && daXanhLam != null) {

                player.combineNew.goldCombine = GOLD_BONG_TAI;
                player.combineNew.gemCombine = GEM_NANG_BT;
                player.combineNew.ratioCombine = RATIO_NANG_CAP;

                String npcSay = "|2|Bông tai Porata [+3]\n\n";
                npcSay += "|2|Tỉ lệ thành công: " + player.combineNew.ratioCombine + "%\n";
                npcSay += "|2|Cần " + REQUIRE_HON + " " + honBongTai.template.name + "\n";
                npcSay += "|2|Cần 1 " + daXanhLam.template.name + "\n";
                npcSay += "|2|Cần: " + Util.numberToMoney(GOLD_BONG_TAI) + " vàng\n";
        npcSay += "|2|Cần: " + GEM_NANG_BT + " ngọc\n";
                npcSay += "|1|+2 Chỉ số ngẫu nhiên\n";

                if (getMaterialAmount(daXanhLam) < 1) {
                    npcSay += "Còn thiếu\n" + (1 - getMaterialAmount(daXanhLam)) + " " + daXanhLam.template.name;
                    CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU, npcSay, "Đóng");
                } else if (getMaterialAmount(honBongTai) < REQUIRE_HON) {
                    npcSay += "Còn thiếu\n" + (REQUIRE_HON - getMaterialAmount(honBongTai)) + " " + honBongTai.template.name;
                    CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU, npcSay, "Đóng");
                } else if (player.inventory.gem < GEM_NANG_BT) {
                    npcSay += "Còn thiếu\n" + (GEM_NANG_BT - player.inventory.gem) + " ngọc xanh";
                    CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU, npcSay, "Đóng");
                                } else if (player.inventory.gold < GOLD_BONG_TAI) {
                    npcSay += "Còn thiếu\n" + Util.numberToMoney(GOLD_BONG_TAI - player.inventory.gold) + " vàng";
                    CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU, npcSay, "Đóng");
                } else {
                    CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.MENU_START_COMBINE, npcSay,
                            "Nâng cấp\n" + Util.numberToMoney(GOLD_BONG_TAI) + " vàng\n" + GEM_NANG_BT + " ngọc", "Từ chối");
                }
                return;
            }
        }

        CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                "Cần 1 Bông tai Porata cấp 3, X199 Mảnh hồn bông tai và 1 Đá xanh lam", "Đóng");
    }

    public static void nangChiSoBongTai(Player player) {
        try {
            if (player.inventory.gold < GOLD_BONG_TAI) {
                Service.gI().sendThongBao(player, "Bạn không đủ vàng để thực hiện");
                return;
            }
            if (player.inventory.gem < GEM_NANG_BT) {
                Service.gI().sendThongBao(player, "Bạn không đủ ngọc để thực hiện");
                return;
            }

            Item bongTai3 = null;
            Item honBongTai = null;
            Item daXanhLam = null;

            for (Item item : player.combineNew.itemsCombine) {
                if (item == null || !item.isNotNullItem() || item.template == null) {
                    continue;
                }
                if (item.template.id == ITEM_BONG_TAI_3) {
                    bongTai3 = item;
                }
                if (item.template.id == ITEM_HON_BONG_TAI) {
                    honBongTai = item;
                }
                if (item.template.id == ITEM_DA_XANH_LAM) {
                    daXanhLam = item;
                }
            }

            if (bongTai3 == null || honBongTai == null || daXanhLam == null) {
                return;
            }

            if (getMaterialAmount(honBongTai) < REQUIRE_HON || getMaterialAmount(daXanhLam) < 1) {
                Service.gI().sendThongBao(player, "Không đủ nguyên liệu để thực hiện");
                return;
            }

            // Fail vẫn trừ vàng + ngọc và nguyên liệu theo yêu cầu
            player.inventory.gold -= GOLD_BONG_TAI;
            player.inventory.gem -= GEM_NANG_BT;
            Service.gI().sendMoney(player);

            if (Util.isTrue(player.combineNew.ratioCombine, 100)) {
                // Danh sách chỉ số ngẫu nhiên cho Bông tai Porata cấp 3
                byte[] option = {77, 80, 81, 103, 50, 94, 5, 14, 101, 95, 96, 100};

                byte optionid1 = option[Util.nextInt(0, option.length - 1)];
                byte optionid2;
                do {
                    optionid2 = option[Util.nextInt(0, option.length - 1)];
                } while (optionid2 == optionid1);

                byte param1 = (byte) Util.nextInt(1, 15);
                byte param2 = (byte) Util.nextInt(1, 15);

                // Mở 2 chỉ số ngẫu nhiên cho Porata cấp 3
                bongTai3.itemOptions.clear();
                bongTai3.itemOptions.add(new Item.ItemOption(optionid1, param1));
                bongTai3.itemOptions.add(new Item.ItemOption(optionid2, param2));
                bongTai3.itemOptions.add(new Item.ItemOption(38, 0));
                bongTai3.itemOptions.add(new Item.ItemOption(72, 3)); // cấp +3
                ensureOption30(bongTai3);

                CombineService.gI().sendEffectSuccessCombine(player);
                CombineService.gI().baHatMit.npcChat(player, "Chúc mừng con nhé");
            } else {
                CombineService.gI().sendEffectFailCombine(player);
            }

            removeStackedItemFromBag(player, ITEM_HON_BONG_TAI, REQUIRE_HON);
            removeOneMaterial(player, daXanhLam);
            InventoryService.gI().sendItemBags(player);
            CombineService.gI().reOpenItemCombine(player);
        } catch (Exception e) {
            e.printStackTrace();
        }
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
