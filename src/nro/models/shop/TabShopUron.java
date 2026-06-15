package nro.models.shop;

import java.util.ArrayList;
import nro.models.player.Player;
import nro.models.services.InventoryService;

/**
 *
 * @author By Đức Đẹp Trai
 * 
 */
public class TabShopUron extends TabShop {

    private final int[] listDauThan = {293, 294, 295, 296, 297, 298, 299, 596, 597, 598};

    public TabShopUron(TabShop tabShop, Player player) {
        this.itemShops = new ArrayList<>();
        this.shop = tabShop.shop;
        this.id = tabShop.id;
        this.name = tabShop.name;

        int dauCanBuyId = idDauCanBuy(player);
        boolean hasBongTai = InventoryService.gI().findItemBongTai(player);
        int tabGroup = resolveTabGroup(tabShop);

        for (ItemShop itemShop : tabShop.itemShops) {
            if (itemShop == null || itemShop.temp == null) {
                continue;
            }
            if (!isVisibleForPlanet(itemShop.temp.id, player.gender, tabGroup, itemShop.temp.gender)) {
                continue;
            }

            boolean isInListDauThan = false;
            for (int itemId : listDauThan) {
                if (itemShop.temp.id == itemId) {
                    isInListDauThan = true;
                    break;
                }
            }
            if (player.haveTennisSpaceShip && itemShop.temp.id == 453) {
                continue;
            }
            if (hasBongTai && itemShop.temp.id == 454) {
                continue;
            }

            if (!isInListDauThan || itemShop.temp.id == dauCanBuyId) {
                this.itemShops.add(new ItemShop(itemShop));
            }
        }
    }

    private int resolveTabGroup(TabShop tabShop) {
        if (tabShop == null) {
            return -1;
        }
        if (tabShop.id == 10 || tabShop.id == 41) {
            return 10;
        }
        if (tabShop.id == 11 || tabShop.id == 42) {
            return 11;
        }
        if (tabShop.id == 12 || tabShop.id == 43) {
            return 12;
        }
        String n = tabShop.name == null ? "" : tabShop.name.replace("", " ").trim().toLowerCase();
        if (n.contains("võ")) {
            return 10;
        }
        if (n.contains("chưởng")) {
            return 11;
        }
        if (n.contains("đặc biệt") || n.contains("dac biet")) {
            return 12;
        }
        return tabShop.id;
    }

    private boolean isVisibleForPlanet(int tempId, int gender, int tabGroup, int templateGender) {
        if (tabGroup == 12 && tempId >= 434 && tempId <= 440) {
            return true;
        }
        switch (tabGroup) {
            case 10:
                return switch (gender) {
                    case 0 -> inRange(tempId, 67, 72) || inRange(tempId, 300, 306) || inRange(tempId, 488, 494);
                    case 1 -> inRange(tempId, 79, 86) || inRange(tempId, 481, 487);
                    case 2 -> inRange(tempId, 87, 93);
                    default -> templateGender == gender || templateGender == 3;
                };
            case 11:
                return switch (gender) {
                    case 0 -> inRange(tempId, 94, 100) || inRange(tempId, 495, 501);
                    case 1 -> inRange(tempId, 101, 107) || inRange(tempId, 328, 334);
                    case 2 -> inRange(tempId, 108, 114) || inRange(tempId, 321, 327) || inRange(tempId, 502, 508);
                    default -> templateGender == gender || templateGender == 3;
                };
            case 12:
                return switch (gender) {
                    case 0 -> inRange(tempId, 115, 121) || inRange(tempId, 307, 313) || inRange(tempId, 434, 440);
                    case 1 -> inRange(tempId, 122, 128) || inRange(tempId, 335, 341) || inRange(tempId, 474, 480) || inRange(tempId, 434, 440);
                    case 2 -> inRange(tempId, 129, 135) || inRange(tempId, 314, 320) || inRange(tempId, 509, 515) || inRange(tempId, 434, 440);
                    default -> templateGender == gender || templateGender == 3;
                };
            default:
                return templateGender == gender || templateGender == 3;
        }
    }

    private boolean inRange(int value, int min, int max) {
        return value >= min && value <= max;
    }

    public int idDauCanBuy(Player player) {
        if (player == null || player.magicTree == null) {
            return listDauThan[0];
        }
        int level = player.magicTree.level;
        if (level <= 0) {
            return listDauThan[0];
        }
        if (level >= 10) {
            return listDauThan[9];
        }
        return listDauThan[level];
    }
}
