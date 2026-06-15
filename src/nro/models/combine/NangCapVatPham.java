package nro.models.combine;

import nro.models.consts.ConstNpc;
import nro.models.item.Item;
import java.util.Objects;
import static nro.models.combine.CombineService.MAX_LEVEL_ITEM;
import nro.models.consts.ConstTaskBadges;
import nro.models.player.Player;
import nro.models.server.ServerNotify;
import nro.models.services.ChatGlobalService;
import nro.models.services.InventoryService;
import nro.models.services.Service;
import nro.models.task.BadgesTaskService;
import nro.models.utils.Util;

/**
 *
 * @author By Đức Đẹp Trai
 */
public class NangCapVatPham {

    private static final int DA_BAO_VE = 987;
    private static final int DA_NGU_SAC = 674;
    private static final short SO_LUONG_DA_NGU_SAC = 10;
    private static final float TILE_CONG_THEM_DA_NGU_SAC = 2f;

    public static void showInfoCombine(Player player) {
        if (player.combineNew.itemsCombine.size() >= 2 && player.combineNew.itemsCombine.size() <= 4) {
            long countItemDo = player.combineNew.itemsCombine.stream()
                    .filter(item -> item.isNotNullItem() && item.template.type < 5)
                    .count();
            long countItemDNC = player.combineNew.itemsCombine.stream()
                    .filter(item -> item.isNotNullItem() && item.template.type == 14)
                    .count();
            long countItemDBV = player.combineNew.itemsCombine.stream()
                    .filter(item -> item.isNotNullItem() && item.template.id == DA_BAO_VE)
                    .count();
            long countItemDaNguSac = player.combineNew.itemsCombine.stream()
                    .filter(item -> item.isNotNullItem() && item.template.id == DA_NGU_SAC)
                    .count();
            long countItemHopLe = player.combineNew.itemsCombine.stream()
                    .filter(item -> item.isNotNullItem()
                    && (item.template.type < 5 || item.template.type == 14
                    || item.template.id == DA_BAO_VE || item.template.id == DA_NGU_SAC))
                    .count();

            if (countItemDo < 1) {
                CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU, "Thiếu đồ nâng cấp", "Đóng");
                return;
            }
            if (countItemDNC < 1) {
                CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU, "Thiếu đá nâng cấp", "Đóng");
                return;
            }
            if (countItemDo != 1 || countItemDNC != 1 || countItemDBV > 1 || countItemDaNguSac > 1
                    || countItemHopLe != player.combineNew.itemsCombine.size()) {
                CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                        "Hãy chọn 1 trang bị, 1 đá nâng cấp\nvà có thể thêm Đá bảo vệ / Đá ngũ sắc", "Đóng");
                return;
            }

            Item itemDo = null;
            Item itemDNC = null;
            Item itemDBV = null;
            Item itemDaNguSac = null;
            for (Item item : player.combineNew.itemsCombine) {
                if (!item.isNotNullItem()) {
                    continue;
                }
                if (item.template.id == DA_BAO_VE) {
                    itemDBV = item;
                    continue;
                }
                if (item.template.id == DA_NGU_SAC) {
                    itemDaNguSac = item;
                    continue;
                }
                if (item.template.type < 5) {
                    itemDo = item;
                } else if (item.template.type == 14) {
                    itemDNC = item;
                }
            }

            if (CombineSystem.isCoupleItemNangCapCheck(itemDo, itemDNC)) {
                int level = 0;
                for (Item.ItemOption io : itemDo.itemOptions) {
                    if (io.optionTemplate.id == 72) {
                        level = io.param;
                        break;
                    }
                }
                if (level < CombineService.MAX_LEVEL_ITEM) {
                    player.combineNew.goldCombine = CombineSystem.getGoldNangCapDo(level);
                    player.combineNew.ratioCombine = (float) CombineSystem.getTileNangCapDo(level);
                    if (itemDaNguSac != null) {
                        player.combineNew.ratioCombine = Math.min(100f,
                                player.combineNew.ratioCombine + TILE_CONG_THEM_DA_NGU_SAC);
                    }
                    player.combineNew.countDaNangCap = CombineSystem.getCountDaNangCapDo(level);
                    player.combineNew.countDaBaoVe = (short) CombineSystem.getCountDaBaoVe(level);
                    String npcSay = "|2|Hiện tại " + itemDo.template.name + " (+" + level + ")\n|0|";
                    for (Item.ItemOption io : itemDo.itemOptions) {
                        if (io.optionTemplate.id != 72) {
                            npcSay += io.getOptionString() + "\n";
                        }
                    }
                    String option = null;
                    int param = 0;
                    for (Item.ItemOption io : itemDo.itemOptions) {
                        if (io.optionTemplate.id == 47
                                || io.optionTemplate.id == 6
                                || io.optionTemplate.id == 0
                                || io.optionTemplate.id == 7
                                || io.optionTemplate.id == 14
                                || io.optionTemplate.id == 22
                                || io.optionTemplate.id == 23) {
                            option = io.optionTemplate.name;
                            param = io.param + (io.param * 10 / 100);
                            break;
                        }
                    }
                    npcSay += "|2|Sau khi nâng cấp (+" + (level + 1) + ")\n|7|"
                            + option.replaceAll("#", String.valueOf(param))
                            + "\n|7|Tỉ lệ thành công: " + player.combineNew.ratioCombine + "%"
                            + (itemDaNguSac != null ? " (+5% từ Đá ngũ sắc)" : "")
                            + "\n"
                            + (player.combineNew.countDaNangCap > itemDNC.quantity ? "|7|" : "|1|")
                            + "Cần " + player.combineNew.countDaNangCap + " " + itemDNC.template.name
                            + "\n" + (player.combineNew.goldCombine > player.inventory.gold ? "|7|" : "|1|")
                            + "Cần " + Util.numberToMoney(player.combineNew.goldCombine) + " vàng";

                    String daNPC = "";
                    if (itemDBV != null) {
                        daNPC += String.format("\nCần tốn %s đá bảo vệ", player.combineNew.countDaBaoVe);
                    }
                    if (itemDaNguSac != null) {
                        daNPC += "\nCần tốn 1 Đá ngũ sắc";
                    }
                    if ((level == 2 || level == 4 || level == 6) && itemDBV == null) {
                        npcSay += "\nNếu thất bại sẽ rớt xuống (+" + (level - 1) + ")";
                    }
                    if (player.combineNew.countDaNangCap > itemDNC.quantity) {
                        CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                                npcSay, "Còn thiếu\n" + (player.combineNew.countDaNangCap - itemDNC.quantity) + " " + itemDNC.template.name);
                    } else if (player.combineNew.goldCombine > player.inventory.gold) {
                        CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                                npcSay, "Còn thiếu\n" + Util.numberToMoney((player.combineNew.goldCombine - player.inventory.gold)) + " vàng");
                    } else if (Objects.nonNull(itemDBV) && itemDBV.quantity < player.combineNew.countDaBaoVe) {
                        CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                                npcSay, "Còn thiếu\n" + (player.combineNew.countDaBaoVe - itemDBV.quantity) + " đá bảo vệ");
                    } else if (Objects.nonNull(itemDaNguSac) && itemDaNguSac.quantity < SO_LUONG_DA_NGU_SAC) {
                        CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                                npcSay, "Còn thiếu\n1 Đá ngũ sắc");
                    } else {
                        CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.MENU_START_COMBINE,
                                npcSay, "Nâng cấp\n" + Util.numberToMoney(player.combineNew.goldCombine) + " vàng" + daNPC, "Từ chối");
                    }
                } else {
                    CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU, "Trang bị của ngươi đã đạt cấp tối đa", "Đóng");
                }
            } else {
                CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                        "Hãy chọn 1 trang bị và 1 loại đá nâng cấp", "Đóng");
            }
        } else {
            if (player.combineNew.itemsCombine.size() > 4) {
                CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU, "Cất đi con ta không thèm", "Đóng");
                return;
            }
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                    "Hãy chọn 1 trang bị và 1 loại đá nâng cấp", "Đóng");
        }
    }

    public static void nangCapVatPham(Player player) {
        if (player.combineNew.itemsCombine.size() >= 2 && player.combineNew.itemsCombine.size() <= 4) {
            long countItemDo = player.combineNew.itemsCombine.stream()
                    .filter(item -> item.isNotNullItem() && item.template.type < 5)
                    .count();
            long countItemDNC = player.combineNew.itemsCombine.stream()
                    .filter(item -> item.isNotNullItem() && item.template.type == 14)
                    .count();
            long countItemDBV = player.combineNew.itemsCombine.stream()
                    .filter(item -> item.isNotNullItem() && item.template.id == DA_BAO_VE)
                    .count();
            long countItemDaNguSac = player.combineNew.itemsCombine.stream()
                    .filter(item -> item.isNotNullItem() && item.template.id == DA_NGU_SAC)
                    .count();
            long countItemHopLe = player.combineNew.itemsCombine.stream()
                    .filter(item -> item.isNotNullItem()
                    && (item.template.type < 5 || item.template.type == 14
                    || item.template.id == DA_BAO_VE || item.template.id == DA_NGU_SAC))
                    .count();
            if (countItemDo != 1 || countItemDNC != 1 || countItemDBV > 1 || countItemDaNguSac > 1
                    || countItemHopLe != player.combineNew.itemsCombine.size()) {
                return;
            }

            Item itemDo = null;
            Item itemDNC = null;
            Item itemDBV = null;
            Item itemDaNguSac = null;
            for (Item item : player.combineNew.itemsCombine) {
                if (!item.isNotNullItem()) {
                    continue;
                }
                if (item.template.id == DA_BAO_VE) {
                    itemDBV = item;
                    continue;
                }
                if (item.template.id == DA_NGU_SAC) {
                    itemDaNguSac = item;
                    continue;
                }
                if (item.template.type < 5) {
                    itemDo = item;
                } else if (item.template.type == 14) {
                    itemDNC = item;
                }
            }
            if (CombineSystem.isCoupleItemNangCapCheck(itemDo, itemDNC)) {
                int countDaNangCap = player.combineNew.countDaNangCap;
                int gold = player.combineNew.goldCombine;
                short countDaBaoVe = player.combineNew.countDaBaoVe;
                boolean hasProtectStone = itemDBV != null;
                boolean hasDaNguSac = itemDaNguSac != null;
                if (player.inventory.gold < gold) {
                    Service.gI().sendThongBao(player, "Không đủ vàng để thực hiện");
                    return;
                }

                if (itemDNC.quantity < countDaNangCap) {
                    return;
                }
                if (hasProtectStone && itemDBV.quantity < countDaBaoVe) {
                    return;
                }
                if (hasDaNguSac && itemDaNguSac.quantity < SO_LUONG_DA_NGU_SAC) {
                    return;
                }

                int level = 0;
                Item.ItemOption optionLevel = null;
                for (Item.ItemOption io : itemDo.itemOptions) {
                    if (io.optionTemplate.id == 72) {
                        level = io.param;
                        optionLevel = io;
                        break;
                    }
                }
                if (level < MAX_LEVEL_ITEM) {
                    if (hasDaNguSac) {
                        player.combineNew.ratioCombine = Math.min(100f,
                                (float) CombineSystem.getTileNangCapDo(level) + TILE_CONG_THEM_DA_NGU_SAC);
                    }
                    player.inventory.gold -= gold;
                    Item.ItemOption option = null;
                    Item.ItemOption option2 = null;
                    for (Item.ItemOption io : itemDo.itemOptions) {
                        if (io.optionTemplate.id == 47
                                || io.optionTemplate.id == 6
                                || io.optionTemplate.id == 0
                                || io.optionTemplate.id == 7
                                || io.optionTemplate.id == 14
                                || io.optionTemplate.id == 22
                                || io.optionTemplate.id == 23) {
                            option = io;
                        } else if (io.optionTemplate.id == 27
                                || io.optionTemplate.id == 28) {
                            option2 = io;
                        }
                    }
                    if (Util.isTrue(player.combineNew.ratioCombine, 100)) {
                        option.param += (option.param * 10 / 100) < 1 ? 1 : (option.param * 10 / 100);
                        if (option2 != null) {
                            option2.param += (option2.param * 10 / 100) < 1 ? 1 : (option2.param * 10 / 100);
                        }
                        if (optionLevel == null) {
                            itemDo.itemOptions.add(new Item.ItemOption(72, 1));
                        } else {
                            optionLevel.param++;
                        }
                        if (optionLevel != null && optionLevel.param >= 5) {
                         //   ChatGlobalService.gI().ThongBaoRoiDo(player, "Chúc mừng " + player.name + " vừa nâng cấp " + "thành công " + itemDo.template.name + " lên +" + optionLevel.param);
                        }
                        CombineService.gI().sendEffectSuccessCombine(player);
                        CombineService.gI().baHatMit.npcChat(player, "Chúc mừng con nhé");
                        if (level == 7) {
                            BadgesTaskService.updateCountBagesTask(player, ConstTaskBadges.THANH_DAP_DO_7, 1);
                        }
                    } else {
                        if ((level == 2 || level == 4 || level == 6) && !hasProtectStone) {
                            option.param -= (option.param * 11 / 100) < 1 ? 1 : (option.param * 11 / 100);
                            if (option2 != null) {
                                option2.param -= (option2.param * 11 / 100) < 1 ? 1 : (option2.param * 11 / 100);
                            }
                            optionLevel.param--;

                            Item.ItemOption downgradeOption = itemDo.itemOptions.stream()
                                    .filter(io -> io.optionTemplate.id == 209)
                                    .findFirst()
                                    .orElse(null);

                            if (downgradeOption == null) {
                                itemDo.itemOptions.add(new Item.ItemOption(209, 1));
                            } else {
                                downgradeOption.param++;
                            }
                        }
                        CombineService.gI().sendEffectFailCombine(player);
                        String[] failMessages = {
                            "Lần này xui thôi, đập tiếp đi!",
                            "Càng cay, càng phải đập!",
                            "Bình tĩnh, chưa lên thì mai lên!",
                            "Thất bại là mẹ thành công!",
                            "Lại xịt, nhân phẩm đang ngủ à?",
                            "Đập thế này thì phá sản sớm thôi!",
                            "Ai đó gọi thầy độ chưa?"
                        };
                        String msg = failMessages[Util.nextInt(failMessages.length)];
                        CombineService.gI().baHatMit.npcChat(player, msg);
                    }
                    if (hasProtectStone) {
                        InventoryService.gI().subQuantityItemsBag(player, itemDBV, countDaBaoVe);
                    }
                    if (hasDaNguSac) {
                        InventoryService.gI().subQuantityItemsBag(player, itemDaNguSac, SO_LUONG_DA_NGU_SAC);
                    }
                    InventoryService.gI().subQuantityItemsBag(player, itemDNC, player.combineNew.countDaNangCap);
                    InventoryService.gI().sendItemBags(player);
                    Service.gI().sendMoney(player);
                    CombineService.gI().reOpenItemCombine(player);
                    player.combineNew.itemsCombine.clear();
                }
            }
        }
    }

}
