package nro.models.services_func;

import nro.models.event.EventManager;

import nro.models.boss.Boss;
import nro.models.boss.Boss_mini.SoiHecQuyn;
import nro.models.services.shenron.SummonDragon;
import nro.models.combine.CombineService;
import nro.models.boss.BossID;
import nro.models.consts.BossStatus;
import nro.models.consts.ConstItem;
import nro.models.radar.Card;
import nro.models.services.RadarService;
import nro.models.radar.RadarCard;
import nro.models.consts.ConstMap;
import nro.models.item.Item;
import nro.models.consts.ConstNpc;
import nro.models.consts.ConstPlayer;
import nro.models.services.shenron.Shenron_Service;
import nro.models.item.Item.ItemOption;
import static java.awt.SystemColor.text;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import nro.models.consts.ConstTaskBadges;
import nro.models.map.ItemMap;
import nro.models.map.Zone;
import nro.models.player.Inventory;
import nro.models.map.service.NpcService;
import nro.models.player.Player;
import nro.models.player.PlayerGuards;
import nro.models.skill.Skill;
import nro.models.network.Message;
import nro.models.map.service.ChangeMapService;
import nro.models.utils.SkillUtil;
import nro.models.services.Service;
import nro.models.utils.Util;
import nro.models.network.MySession;
import nro.models.npc.MabuEgg;
import nro.models.services.ItemService;
import nro.models.services.ItemTimeService;
import nro.models.services.PetService;
import nro.models.services.RewardService;
import nro.models.services.PlayerService;
import nro.models.services.TaskService;
import nro.models.services.TopSeasonService;
import nro.models.services.InventoryService;
import nro.models.map.service.MapService;
import nro.models.services_dungeon.NgocRongNamecService;
import nro.models.map.service.ItemMapService;
import nro.models.npc.DuaHauEgg;
import nro.models.server.Manager;
import static nro.models.server.Manager.isTopSukienChanged;
import nro.models.services.ChatGlobalService;
import nro.models.task.BadgesTaskService;
import nro.models.utils.Logger;
import nro.models.utils.PacketValidator;
import nro.models.player.Pet;
import nro.models.boss.Boss_Manager.BossManager; // ✅ FIX: Máy dò boss 1828
import nro.models.item.ItemTime; // ✅ FIX: cỏ 4 lá 1635 cần timeLength
import nro.models.player_system.Template;

/**
 *
 * @author By Đức Đẹp Trai
 *
 */
public class UseItem {

    private static final int ITEM_BOX_TO_BODY_OR_BAG = 0;
    private static final int ITEM_BAG_TO_BOX = 1;
    private static final int ITEM_BODY_TO_BOX = 3;
    private static final int ITEM_BAG_TO_BODY = 4;
    private static final int ITEM_BODY_TO_BAG = 5;
    private static final int ITEM_BAG_TO_PET_BODY = 6;
    private static final int ITEM_BODY_PET_TO_BAG = 7;
    private static final int ITEM_BAG_TO_RUONG = 8;

    private static final byte DO_USE_ITEM = 0;
    private static final byte DO_THROW_ITEM = 1;
    private static final byte ACCEPT_THROW_ITEM = 2;
    private static final byte ACCEPT_USE_ITEM = 3;

    private static UseItem instance;
    private static final Random rand = new Random();

    private UseItem() {

    }

    public static UseItem gI() {
        if (instance == null) {
            instance = new UseItem();
        }
        return instance;
    }

    public void getItem(MySession session, Message msg) {
        Player player = session.player;
        if (!PlayerGuards.canUseInventory(player)) {
            return;
        }
        TransactionService.gI().cancelTrade(player);
        try {
            int type = msg.reader().readByte();
            int index = msg.reader().readByte();
            if (index == -1) {
                return;
            }
            switch (type) {
                case ITEM_BOX_TO_BODY_OR_BAG:
                    if (session.is_gift_box) {
                        TopSeasonService.gI().claimRewardItem(player, index);
                    } else {
                        InventoryService.gI().itemBoxToBodyOrBag(player, index);
                        TaskService.gI().checkDoneTaskGetItemBox(player);
                    }
                    break;
                case ITEM_BAG_TO_BOX:
                    if (session.is_gift_box) {
                        TopSeasonService.gI().blockPutItemIntoRewardChest(player);
                    } else {
                        InventoryService.gI().itemBagToBox(player, index);
                    }
                    break;
                case ITEM_BODY_TO_BOX:
                    if (session.is_gift_box) {
                        TopSeasonService.gI().blockPutItemIntoRewardChest(player);
                    } else {
                        InventoryService.gI().itemBodyToBox(player, index);
                    }
                    break;
                case ITEM_BAG_TO_BODY:
                    InventoryService.gI().itemBagToBody(player, index);
                    break;
                case ITEM_BODY_TO_BAG:
                    InventoryService.gI().itemBodyToBag(player, index);
                    break;
                case ITEM_BAG_TO_PET_BODY:
                    InventoryService.gI().itemBagToPetBody(player, index);
                    break;
                case ITEM_BODY_PET_TO_BAG:
                    InventoryService.gI().itemPetBodyToBag(player, index);
                    break;
            }
            if (player.setClothes != null) {
                player.setClothes.setup();
            }
            if (player.pet != null) {
                player.pet.setClothes.setup();
            }
            player.setClanMember();
            Service.gI().sendFlagBag(player);
            Service.gI().point(player);
            Service.gI().sendSpeedPlayer(player, -1);
        } catch (Exception e) {
            Logger.logException(UseItem.class, e);

        }
    }

    public Item finditem(Player player, int iditem) {
        for (Item item : player.inventory.itemsBag) {
            if (item.isNotNullItem() && item.template.id == iditem) {
                return item;
            }
        }
        return null;
    }

    public void doItem(Player player, Message _msg) {
        TransactionService.gI().cancelTrade(player);
        if (!PlayerGuards.canUseInventory(player)) {
            return;
        }
        Message msg = null;
        byte type;
        try {
            type = _msg.reader().readByte();
            int where = _msg.reader().readByte();
            int index = _msg.reader().readByte();
            switch (type) {
                case DO_USE_ITEM -> {
                    if (PlayerGuards.canUseInventory(player)) {
                        if (index != -1) {
                            if (!PacketValidator.isValidIndex(index, player.inventory.itemsBag)) {
                                Service.gI().sendThongBao(player, "Không thể thực hiện");
                                return;
                            }
                            Item item = player.inventory.itemsBag.get(index);
                            if (item.isNotNullItem()) {
                                if (item.template.type == 7) {
                                    msg = new Message(-43);
                                    msg.writer().writeByte(type);
                                    msg.writer().writeByte(where);
                                    msg.writer().writeByte(index);
                                    msg.writer().writeUTF("Bạn chắc chắn học " + player.inventory.itemsBag.get(index).template.name + "?");
                                    player.sendMessage(msg);
                                } else if (item.template.id == 570) {
                                    if (!Util.isAfterMidnight(player.lastTimeRewardWoodChest)) {
                                        Service.gI().sendThongBao(player, "Hãy chờ đến ngày mai");
                                        return;
                                    }
                                    msg = new Message(-43);
                                    msg.writer().writeByte(type);
                                    msg.writer().writeByte(where);
                                    msg.writer().writeByte(index);
                                    msg.writer().writeUTF("Bạn chắc muốn mở\n" + player.inventory.itemsBag.get(index).template.name + " ?");
                                    player.sendMessage(msg);
                                } else if (item.template.type == 22) {
                                    if (player.zone.items.stream().filter(it -> it != null && it.itemTemplate.type == 22).count() > 2) {
                                        Service.gI().sendThongBaoOK(player, "Mỗi map chỉ đặt được 3 Vệ Tinh");
                                        return;
                                    }
                                    msg = new Message(-43);
                                    msg.writer().writeByte(type);
                                    msg.writer().writeByte(where);
                                    msg.writer().writeByte(index);
                                    msg.writer().writeUTF("Bạn chắc muốn dùng\n" + player.inventory.itemsBag.get(index).template.name + " ?");
                                    player.sendMessage(msg);
                                } else {
                                    UseItem.gI().useItem(player, item, index);
                                }
                            }
                        } else {
                            int iditem = _msg.reader().readShort();
                            Item item = finditem(player, iditem);
                            UseItem.gI().useItem(player, item, index);
                        }
                    }
                }
                case DO_THROW_ITEM -> {
                    if (!(player.zone.map.mapId == 21 || player.zone.map.mapId == 22 || player.zone.map.mapId == 23)) {
                        Item item = null;
                        if (where == 0) {
                            if (!PacketValidator.isValidIndex(index, player.inventory.itemsBody)) {
                                Service.gI().sendThongBao(player, "Không thể thực hiện");
                                return;
                            }
                            item = player.inventory.itemsBody.get(index);
                        } else if (where == 1) {
                            if (!PacketValidator.isValidIndex(index, player.inventory.itemsBag)) {
                                Service.gI().sendThongBao(player, "Không thể thực hiện");
                                return;
                            }
                            item = player.inventory.itemsBag.get(index);
                        } else {
                            Service.gI().sendThongBao(player, "Không thể thực hiện");
                            return;
                        }

                        if (item.isNotNullItem() && item.template.id == 570) {
                            Service.gI().sendThongBao(player, "Không thể bỏ vật phẩm này.");
                            return;
                        }
                        if (!item.isNotNullItem()) {
                            return;
                        }
                        msg = new Message(-43);
                        msg.writer().writeByte(type);
                        msg.writer().writeByte(where);
                        msg.writer().writeByte(index);
                        msg.writer().writeUTF("Bạn chắc chắn muốn vứt " + item.template.name + "?");
                        player.sendMessage(msg);
                    } else {
                        Service.gI().sendThongBao(player, "Không thể thực hiện");
                    }
                }
                case ACCEPT_THROW_ITEM -> {
                    InventoryService.gI().throwItem(player, where, index);
                    Service.gI().point(player);
                    InventoryService.gI().sendItemBags(player);
                }
                case ACCEPT_USE_ITEM -> {
                    if (!PacketValidator.isValidIndex(index, player.inventory.itemsBag)) {
                        Service.gI().sendThongBao(player, "Không thể thực hiện");
                        return;
                    }
                    UseItem.gI().useItem(player, player.inventory.itemsBag.get(index), index);
                }
            }
        } catch (Exception e) {
            Logger.logException(UseItem.class, e);
        } finally {
            if (msg != null) {
                msg.cleanup();
            }
        }
    }

    private void useItem(Player pl, Item item, int indexBag) {
        if (item != null && item.isNotNullItem()) {

            if (item.template.id == 570) {
                if (!Util.isAfterMidnight(pl.lastTimeRewardWoodChest)) {
                    Service.gI().sendThongBao(pl, "Hãy chờ đến ngày mai");
                } else {
                    openRuongGo(pl);
                }
                return;
            }
            // Máy dò boss 1829: chỉ mở danh sách boss SỐNG/CHẾT, không dịch chuyển
            if (item.template.id == 1829) {
                try {
                    BossManager.gI().showListBossScanner(pl);
                    InventoryService.gI().subQuantityItemsBag(pl, item, 1);
                    InventoryService.gI().sendItemBags(pl);
                } catch (Exception e) {
                    Logger.logException(UseItem.class, e, "Lỗi sử dụng máy dò boss 1829");
                    Service.gI().sendThongBao(pl, "Không thể mở danh sách boss lúc này");
                }
                return;
            }

            // Item 1850 đổi ngẫu nhiên chiêu 5 của đệ tử, không phụ thuộc strRequire của sư phụ
            if (item.template.id == 1850) {
                changePetSkill5Random(pl, item);
                return;
            }

            if (item.template.strRequire <= pl.nPoint.power) {
                switch (item.template.type) {
                    case 33: //card
                        UseCard(pl, item);
                        break;
                    case 7: //sách học, nâng skill
                        learnSkill(pl, item);
                        break;
                    case 6: //đậu thần
                        this.eatPea(pl);
                        break;
                    case 12: //ngọc rồng các loại
                        controllerCallRongThan(pl, item);
                        break;
                    case 23: //thú cưỡi mới
                    case 24: //thú cưỡi cũ
                        InventoryService.gI().itemBagToBody(pl, indexBag);
                        break;
                    case 11: //item bag
                        InventoryService.gI().itemBagToBody(pl, indexBag);
                        Service.gI().sendFlagBag(pl);
                        break;
                    case 25: {
                        InventoryService.gI().itemBagToBody(pl, indexBag);
                    }
                    default:
                        switch (item.template.id) {
                    case ConstItem.BANH_TET:   // 752
                    case ConstItem.BANH_CHUNG: // 753
                    case ConstItem.BANH_TRUNG_THU_1_TRUNG:
                    case ConstItem.BANH_TRUNG_THU_2_TRUNG:
                    case ConstItem.BANH_TRUNG_THU_DAC_BIET:
                    case ConstItem.HOP_BANH_TRUNG_THU:
                    case 890: // Bánh trung thu Gà quay
                    case 891: // Bánh trung thu thập cẩm
                    case 1313: // Bánh trung thu Hạt sen
                        useItemTime(pl, item);
                        break;
                    case 1305: // Ánh trăng tròn - gọi Khỉ đột
                        summonKhiDotByMoonItem(pl, item);
                        break;

                            case 992: // Nhan thoi khong
                                pl.type = 2;
                                pl.maxTime = 5;
                                Service.gI().Transport(pl);
                                break;
                            case 361:
                                pl.idGo = (short) Util.nextInt(0, 6);
                                NgocRongNamecService.gI().menuCheckTeleNamekBall(pl);
                                InventoryService.gI().subQuantityItemsBag(pl, item, 1);
                                InventoryService.gI().sendItemBags(pl);
                                break;
                            case 892:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 882, 883, 884);
                                Service.gI().point(pl);
                                break;
                            case 893:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 885, 886, 887);
                                Service.gI().point(pl);
                                break;
                            case 908:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 891, 892, 893);
                                Service.gI().point(pl);
                                break;
                            case 909:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 894, 895, 896);
                                Service.gI().point(pl);
                                break;
                            case 910:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 897, 898, 899);
                                Service.gI().point(pl);
                                break;
                            case 916:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 925, 926, 927);
                                Service.gI().point(pl);
                                break;
                            case 917:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 928, 929, 930);
                                Service.gI().point(pl);
                                break;
                            case 918:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 931, 932, 933);
                                Service.gI().point(pl);
                                break;
                            case 919:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 934, 935, 936);
                                Service.gI().point(pl);
                                break;
                            case 936:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 718, 719, 720);
                                Service.gI().point(pl);
                                break;
                            case 942:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 966, 967, 968);
                                Service.gI().point(pl);
                                break;
                            case 943:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 969, 970, 971);
                                Service.gI().point(pl);
                                break;
                            case 944:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 972, 973, 974);
                                Service.gI().point(pl);
                                break;
                            case 967:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1050, 1051, 1052);
                                Service.gI().point(pl);
                                break;
                            case 1008:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1074, 1075, 1076);
                                Service.gI().point(pl);
                                break;
                            case 1039:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1089, 1090, 1091);
                                Service.gI().point(pl);
                                break;
                            case 1040:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1092, 1093, 1094);
                                Service.gI().point(pl);
                                break;
                            case 1046:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, -1, -1, -1);
                                Service.gI().point(pl);
                                break;
                            case 1107:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1155, 1156, 1157);
                                Service.gI().point(pl);
                                break;
                            case 1114:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1158, 1159, 1160);
                                Service.gI().point(pl);
                                break;
                            case 1188:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1183, 1184, 1185);
                                Service.gI().point(pl);
                                break;
                            case 1202:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1201, 1202, 1203);
                                Service.gI().point(pl);
                                break;
                            case 1203:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1201, 1202, 1203);
                                Service.gI().point(pl);
                                break;
                            case 1207:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1077, 1078, 1079);
                                Service.gI().point(pl);
                                break;
                            case 1224:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1227, 1228, 1229);
                                Service.gI().point(pl);
                                break;
                            case 1225:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1233, 1234, 1235);
                                Service.gI().point(pl);
                                break;
                            case 1226:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1230, 1231, 1232);
                                Service.gI().point(pl);
                                break;
                            case 1243:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1245, 1246, 1247);
                                Service.gI().point(pl);
                                break;
                            case 1244:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1248, 1249, 1250);
                                Service.gI().point(pl);
                                break;
                            case 1256:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1267, 1268, 1269);
                                Service.gI().point(pl);
                                break;
                            case 1318:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1299, 1300, 1301);
                                Service.gI().point(pl);
                                break;
                            case 1347:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1302, 1303, 1304);
                                Service.gI().point(pl);
                                break;
                            case 1414:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1341, 1342, 1343);
                                Service.gI().point(pl);
                                break;
                            case 1435:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1347, 1348, 1349);
                                Service.gI().point(pl);
                                break;
                            case 1452:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1365, 1366, 1367);
                                Service.gI().point(pl);
                                break;
                            case 1458:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1368, 1369, 1370);
                                Service.gI().point(pl);
                                break;
                            case 1482:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1398, 1399, 1400);
                                Service.gI().point(pl);
                                break;
                            case 1497:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1401, 1402, 1403);
                                Service.gI().point(pl);
                                break;
                            case 1550:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1428, 1429, 1430);
                                Service.gI().point(pl);
                                break;
                            case 1551:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1425, 1426, 1427);
                                Service.gI().point(pl);
                                break;
                            case 1564:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1437, 1438, 1439);
                                Service.gI().point(pl);
                                break;
                            case 1568:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1443, 1444, 1445);
                                Service.gI().point(pl);
                                break;
                            case 1573:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1446, 1447, 1448);
                                Service.gI().point(pl);
                                break;
                            case 1596:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1473, 1474, 1475);
                                Service.gI().point(pl);
                                break;
                            case 1597:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1473, 1474, 1475);
                                Service.gI().point(pl);
                                break;
                            case 1611:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1488, 1494, 1495);
                                Service.gI().point(pl);
                                break;
                            case 1620:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1496, 1497, 1498);
                                Service.gI().point(pl);
                                break;
                            case 1621:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1496, 1497, 1498);
                                Service.gI().point(pl);
                                break;
                            case 1622:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1488, 1489, 1490);
                                Service.gI().point(pl);
                                break;
                            case 1629:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1505, 1506, 1507);
                                Service.gI().point(pl);
                                break;
                            case 1630:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1508, 1509, 1510);
                                Service.gI().point(pl);
                                break;
                            case 1631:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1513, 1516, 1517);
                                Service.gI().point(pl);
                                break;
                            case 1633:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1523, 1524, 1525);
                                Service.gI().point(pl);
                                break;
                            case 1654:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1526, 1529, 1530);
                                Service.gI().point(pl);
                                break;
                            case 1668:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1550, 1551, 1552);
                                Service.gI().point(pl);
                                break;
                            case 1682:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1558, 1559, 1560);
                                Service.gI().point(pl);
                                break;
                            case 1683:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1561, 1562, 1563);
                                Service.gI().point(pl);
                                break;
                            case 1686:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1572, 1573, 1574);
                                Service.gI().point(pl);
                                break;
                            case 1750:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1464, 1465, 1466);
                                Service.gI().point(pl);
                                break;
                            case 1765:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1662, 1663, 1664);
                                Service.gI().point(pl);
                                break;
                            case 1789:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1724, 1725, 1726);
                                Service.gI().point(pl);
                                break;
                            case 1727:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1616, 1617, 1618);
                                Service.gI().point(pl);
                                break;
                            case 1729:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1621, 1622, 1623);
                                Service.gI().point(pl);
                                break;
                            case 1766:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1665, 1666, 1667);
                                Service.gI().point(pl);
                                break;
                            case 1767:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1668, 1669, 1670);
                                Service.gI().point(pl);
                                break;
                            case 1768:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1671, 1672, 1673);
                                Service.gI().point(pl);
                                break;
                            case 1769:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1674, 1675, 1676);
                                Service.gI().point(pl);
                                break;
                            case 1770:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1677, 1678, 1679);
                                Service.gI().point(pl);
                                break;
                            case 1771:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1680, 1681, 1682);
                                Service.gI().point(pl);
                                break;
                            case 1862:
                                InventoryService.gI().itemBagToBody(pl, indexBag);
                                PetService.Pet2(pl, 1921, 1922, 1923);
                                Service.gI().point(pl);
                                break;
                            case 1655: // capule kich hoat
                                UseItem.gI().CapsuleKichHoat(pl, item);
                                break;
                            case 1787: // capule kich hoat
                                UseItem.gI().MapRiengTu(pl, item);
                                break;
                            case 718: // vé tặng ngọc
                                UseItem.gI().VeTangNgoc(pl, item);
                                break;
                            case 1575: // pháo bômg
                                UseItem.gI().PhaoBong(pl, item);
                                break;
                            case 1576: // pháo bômg
                                UseItem.gI().PhaoBongVip(pl, item);
                                break;
                            case 1609: // kem trai cay
                                UseItem.gI().KemTraiCay(pl, item);
                                break;
                            case 1608:
                                UseItem.gI().QuaThieuNhi(pl, item);
                                break;
                            case 1822: // rada ngọc rồng
                                UseItem.gI().RadaNgocRong(pl, item.template.id);
                                break;
                            case 1823: // rada ngọc rồng vip
                                UseItem.gI().RadaNgocRongVip(pl, item.template.id);
                                break;
                            case 1569: // kho báu hải tặc
                                UseItem.gI().KhoBauHaiTac(pl, item.template.id);
                                break;
                            case 1798:
                            case 1801:
                            case 1799:
                            case 1800:
                            case 1802:
                                UseItem.gI().ThucAnChoThan(pl, item);
                                break;
                            case 1652: // Sử dụng item Loa Thế Giới
                               try {
                                UseItem.gI().LoaTheGioi(pl, item);
                            } catch (Exception e) {
                                e.printStackTrace();
                            }
                            break;
                            case 1776:
                                UseItem.gI().OpenHopQuaThuong(pl, item.template.id);
                                break;
                            case 1777:
                                UseItem.gI().OpenHopQuaVip(pl, item.template.id);
                                break;
                            case 1592:
                                UseItem.gI().OpenHopQuaGokuDay(pl, item.template.id);
                                break;
                            case 1594:
                            case 1591:
                                UseItem.gI().OpenHopQuaGokuDayVangNgoc(pl, item.template.id);
                                break;
                            case 1840:
                                UseItem.gI().OpenHopQuaGokuDayVip(pl, item.template.id);
                                break;
                            case 1757:
                                UseItem.gI().OpenHopQuaCadic(pl, item.template.id);
                                break;
                            case 1821:
                                UseItem.gI().OpenTrungRongNhi(pl, item.template.id);
                                break;
                            case 1635: // cỏ bốn lá
                            case 1820: // buff rơi item 674 map 92-100
                                useItemTime(pl, item);
                                break;
                            case 1841:
                            case 1842:
                            case 1843:
                            case 1844:
                            case 1845:
                                useHolyWater(pl, item);
                                break;
                            case 1505:
                                Item gm = null;
                                if (item.isNotNullItem()) {
                                    if (item.isGiayMau()) {
                                        gm = item;
                                    }
                                }
                                NpcService.gI().createMenuConMeo(pl, ConstNpc.event3, -1,
                                        "|1|Gói Hộp đựng quà\n"
                                        + "|2|Giấy màu " + gm.quantity + "/99\n"
                                        + "|2|Giá vàng 2.000.000",
                                        "Đồng ý", "Đóng");

                                break;
                            case 1506:
                            case 1507:
                            case 1508:
                            case 1509:
                                NpcService.gI().createMenuConMeo(pl, ConstNpc.event3_1, -1,
                                        "Bạn muốn gói loại nào",
                                        "Gói Hộp quà nhẹ nhàng", "Gói Hộp quà chỉnh chu", "Từ chối");
                                break;
                            case 211: //nho tím
                            case 212: //nho xanh
                                eatGrapes(pl, item);
                                break;
                            case 456:
                                BinhNuocChoXinbato(pl, item);
                                break;
                            case 460:
                                XuongCho(pl, item);
                                break;
                            case 962:
                                C5(pl, item);
                                break;
                            case 963:
                                C7(pl, item);
                                break;
                            case 342:
                            case 343:
                            case 344:
                            case 345:
                                if (pl.zone.items.stream().filter(it -> it != null && it.itemTemplate.type == 22).count() < 3) {
                                    Service.gI().dropSatellite(pl, item, pl.zone, pl.location.x, pl.location.y);
                                    InventoryService.gI().subQuantityItemsBag(pl, item, 1);
                                } else {
                                    Service.gI().sendThongBaoOK(pl, "Mỗi map chỉ đặt được 3 Vệ Tinh");
                                }
                                break;
                            case 380: //cskb
                                openCSKB(pl, item);
                                break;

                            case 1614:
                            case 1615:
                            case 1616:
                            case 381: //cuồng nộ
                            case 382: //bổ huyết
                            case 383: //bổ khí
                            case 384: //giáp xên
                            case 385: //ẩn danh
                            case 379: //máy dò capsule
                            case 638: //commeson                           
                            case 579:
                            case 1045: //đuôi khỉ
                            case 663: //bánh pudding
                            case 664: //xúc xíc
                            case 665: //kem dâu
                            case 666: //mì ly
                            case 667: //sushi
                            case 764: //Khau Trang
                            case 1150:
                            case 1151:
                            case 1152:
                            case 1153:
                            case 1154:
                            case 1233:
                            case 1532:
                            case 1628:

                                useItemTime(pl, item);
                                break;
                            case 880:
                            case 881:
                            case 882:
                                if (pl.itemTime.isEatMeal2) {
                                    Service.gI().sendThongBao(pl, "Chỉ được sử dụng 1 cái");
                                    break;
                                }
                                useItemTime(pl, item);
                                break;
                            case 521: //tdlt
                                useTDLT(pl, item);
                                break;
                            case 454: //bông tai
                                UseItem.gI().usePorata(pl);
                                break;
                            case 921: //bông tai
                                UseItem.gI().usePorata2(pl);
                                break;
                            case 1816: //bông tai porata +3 (dùng chung cơ chế porata +2)
                                UseItem.gI().usePorata3(pl);
                                break;
                            case 193: //gói 10 viên capsule
                                openCapsuleUI(pl);
                                InventoryService.gI().subQuantityItemsBag(pl, item, 1);
                            case 194: //capsule đặc biệt
                                openCapsuleUI(pl);
                                break;
                            case 401: //đổi đệ tử
                                changePet(pl, item);
                                break;
                            case 402: //sách nâng chiêu 1 đệ tử
                            case 403: //sách nâng chiêu 2 đệ tử
                            case 404: //sách nâng chiêu 3 đệ tử
                            case 759: //sách nâng chiêu 4 đệ tử
                            case 1846: //sách nâng chiêu 5 đệ tử
                                upSkillPet(pl, item);
                                break;
                            case 726:
                                UseItem.gI().ItemManhGiay(pl, item);
                                break;
                            case 727:
                            case 728:
                                UseItem.gI().ItemSieuThanThuy(pl, item);
                                break;
                            case 1775:
                                // ✅ FIX: 1775 tách riêng - mở ra 1 món, random hành tinh + option 30:0 (không giao dịch)
                                UseItem.gI().OpenHopThanLinh1775(pl);
                                break;
                            case 1537:
                            case 1501:
                                // 1537/1501 giữ nguyên cơ chế (mở menu chọn hành tinh, nhận đủ set)
                                UseItem.gI().OpenHopThanlinh(pl, item.template.id);
                                break;
                            case 648:
                                UseItem.gI().NoelItemBox(pl, item);
                                break;
                            case 1171:
                                UseItem.gI().ChuLunBox(pl, item);
                                break;
                            case 1560:
                                if (InventoryService.gI().findItem(pl.inventory.itemsBag, 1561) != null) {
                                    UseItem.gI().RuongNgocRong(pl, item);
                                } else {
                                    Service.gI().sendThongBao(pl, "Bạn không có chía khoá vàng!");
                                }
                                break;

                            case 1170:
                                UseItem.gI().BlackGokuItemBoxEventNoel(pl, item);
                                break;
                            case 736:
                                ItemService.gI().OpenItem736(pl, item);
                                break;
                            case 987:
                                Service.gI().sendThongBao(pl, "Bảo vệ trang bị không bị rớt cấp"); //đá bảo vệ
                                break;
                            case 568: //quả trứng
                                if (pl.mabuEgg == null) {
                                    MabuEgg.createMabuEgg(pl);
                                    InventoryService.gI().subQuantityItemsBag(pl, item, 1);
                                    if (pl.zone.map.mapId == (21 + pl.gender)) {
                                        if (pl.mabuEgg != null) {
                                            pl.mabuEgg.sendMabuEgg();
                                        }
                                    }
                                } else {
                                    Service.gI().sendThongBao(pl, "Bạn đã có quả trứng nên không thể sử dụng");
                                }
                                break;
                            case 2006:
                                Input.gI().createFormChangeNameByItem(pl);
                                break;
                            case 1758: {
                                Player player = pl;
                                if (player.pet != null) {
                                    InventoryService.gI().subQuantityItemsBag(pl, item, 1);
                                    if (player.pet.playerSkill.skills.get(1).skillId != -1) {
                                        player.pet.openSkill2();
                                    } else {
                                        Service.gI().sendThongBao(player, "Ít nhất đệ tử ngươi phải có chiêu 2 chứ!");
                                        return;
                                    }
                                } else {
                                    Service.gI().sendThongBao(player, "Ngươi làm gì có đệ tử?");
                                    return;
                                }
                            }
                            break;
                            case 1759: {
                                Player player = pl;
                                if (player.pet != null) {
                                    InventoryService.gI().subQuantityItemsBag(pl, item, 1);
                                    if (player.pet.playerSkill.skills.get(2).skillId != -1) {
                                        player.pet.openSkill3();
                                    } else {
                                        Service.gI().sendThongBao(player, "Ít nhất đệ tử ngươi phải có chiêu 3 chứ!");
                                        return;
                                    }
                                } else {
                                    Service.gI().sendThongBao(player, "Ngươi làm gì có đệ tử?");
                                    return;
                                }
                            }
                            break;

                            // ==========================
                            // SHOP ĐỆ TỬ: ĐỔI SKILL THEO TỪNG VẬT PHẨM (mua bằng ngọc xanh)
                            // ==========================
                            case 2000: { // Đổi skill 2 -> Kamejoko
                                if (pl.pet == null) {
                                    Service.gI().sendThongBao(pl, "Bạn chưa có đệ tử!");
                                    return;
                                }
                                if (pl.pet.playerSkill.skills.get(1).skillId == -1) {
                                    Service.gI().sendThongBao(pl, "Đệ tử chưa mở chiêu 2!");
                                    return;
                                }
                                InventoryService.gI().subQuantityItemsBag(pl, item, 1);
                                Skill sk = SkillUtil.createSkill(Skill.KAMEJOKO, 1);
                                sk.coolDown = 1000;
                                pl.pet.playerSkill.skills.set(1, sk);
                                InventoryService.gI().sendItemBags(pl);
                                Service.gI().showInfoPet(pl);
                                Service.gI().sendThongBao(pl, "Đổi chiêu 2 đệ tử thành Kamejoko thành công!");
                            }
                            break;
                            case 2001: { // Đổi skill 2 -> Masenko
                                if (pl.pet == null) {
                                    Service.gI().sendThongBao(pl, "Bạn chưa có đệ tử!");
                                    return;
                                }
                                if (pl.pet.playerSkill.skills.get(1).skillId == -1) {
                                    Service.gI().sendThongBao(pl, "Đệ tử chưa mở chiêu 2!");
                                    return;
                                }
                                InventoryService.gI().subQuantityItemsBag(pl, item, 1);
                                Skill sk = SkillUtil.createSkill(Skill.MASENKO, 1);
                                sk.coolDown = 1000;
                                pl.pet.playerSkill.skills.set(1, sk);
                                InventoryService.gI().sendItemBags(pl);
                                Service.gI().showInfoPet(pl);
                                Service.gI().sendThongBao(pl, "Đổi chiêu 2 đệ tử thành Masenko thành công!");
                            }
                            break;
                            case 2002: { // Đổi skill 2 -> Antomic
                                if (pl.pet == null) {
                                    Service.gI().sendThongBao(pl, "Bạn chưa có đệ tử!");
                                    return;
                                }
                                if (pl.pet.playerSkill.skills.get(1).skillId == -1) {
                                    Service.gI().sendThongBao(pl, "Đệ tử chưa mở chiêu 2!");
                                    return;
                                }
                                InventoryService.gI().subQuantityItemsBag(pl, item, 1);
                                Skill sk = SkillUtil.createSkill(Skill.ANTOMIC, 1);
                                sk.coolDown = 1000;
                                pl.pet.playerSkill.skills.set(1, sk);
                                InventoryService.gI().sendItemBags(pl);
                                Service.gI().showInfoPet(pl);
                                Service.gI().sendThongBao(pl, "Đổi chiêu 2 đệ tử thành Antomic thành công!");
                            }
                            break;
                            case 2003: { // Đổi skill 3 -> Thái Dương Hạ San
                                if (pl.pet == null) {
                                    Service.gI().sendThongBao(pl, "Bạn chưa có đệ tử!");
                                    return;
                                }
                                if (pl.pet.playerSkill.skills.get(2).skillId == -1) {
                                    Service.gI().sendThongBao(pl, "Đệ tử chưa mở chiêu 3!");
                                    return;
                                }
                                InventoryService.gI().subQuantityItemsBag(pl, item, 1);
                                Skill sk = SkillUtil.createSkill(Skill.THAI_DUONG_HA_SAN, 1);
                                pl.pet.playerSkill.skills.set(2, sk);
                                InventoryService.gI().sendItemBags(pl);
                                Service.gI().showInfoPet(pl);
                                Service.gI().sendThongBao(pl, "Đổi chiêu 3 đệ tử thành Thái Dương Hạ San thành công!");
                            }
                            break;
                            case 2004: { // Đổi skill 3 -> Tái Tạo Năng Lượng
                                if (pl.pet == null) {
                                    Service.gI().sendThongBao(pl, "Bạn chưa có đệ tử!");
                                    return;
                                }
                                if (pl.pet.playerSkill.skills.get(2).skillId == -1) {
                                    Service.gI().sendThongBao(pl, "Đệ tử chưa mở chiêu 3!");
                                    return;
                                }
                                InventoryService.gI().subQuantityItemsBag(pl, item, 1);
                                Skill sk = SkillUtil.createSkill(Skill.TAI_TAO_NANG_LUONG, 1);
                                pl.pet.playerSkill.skills.set(2, sk);
                                InventoryService.gI().sendItemBags(pl);
                                Service.gI().showInfoPet(pl);
                                Service.gI().sendThongBao(pl, "Đổi chiêu 3 đệ tử thành Tái Tạo Năng Lượng thành công!");
                            }
                            break;
                            case 2005: { // Đổi skill 3 -> Kaioken
                                if (pl.pet == null) {
                                    Service.gI().sendThongBao(pl, "Bạn chưa có đệ tử!");
                                    return;
                                }
                                if (pl.pet.playerSkill.skills.get(2).skillId == -1) {
                                    Service.gI().sendThongBao(pl, "Đệ tử chưa mở chiêu 3!");
                                    return;
                                }
                                InventoryService.gI().subQuantityItemsBag(pl, item, 1);
                                Skill sk = SkillUtil.createSkill(Skill.KAIOKEN, 1);
                                pl.pet.playerSkill.skills.set(2, sk);
                                InventoryService.gI().sendItemBags(pl);
                                Service.gI().showInfoPet(pl);
                                Service.gI().sendThongBao(pl, "Đổi chiêu 3 đệ tử thành Kaioken thành công!");
                            }
                            break;
                            case 1795: //đổi đệ tử
                                changePetRamdom(pl, item);
                                break;
                            case 1760: {
                                Player player = pl;
                                if (player.pet != null) {
                                    InventoryService.gI().subQuantityItemsBag(pl, item, 1);
                                    if (player.pet.playerSkill.skills.get(3).skillId != -1) {
                                        player.pet.openSkill4();
                                    } else {
                                        Service.gI().sendThongBao(player, "Ít nhất đệ tử ngươi phải có chiêu 4 chứ!");
                                        return;
                                    }
                                } else {
                                    Service.gI().sendThongBao(player, "Ngươi làm gì có đệ tử?");
                                    return;
                                }
                            }
                            break;

                            case 1826: { // Sách đổi chiêu 2 đệ tử (random)
                                Player player = pl;
                                if (player.pet != null) {
                                    if (player.pet.playerSkill.skills.get(1).skillId != -1) {
                                        player.pet.openSkill2(); // random Kamejoko/Masenko/Antomic (lvl 1)
                                        InventoryService.gI().subQuantityItemsBag(pl, item, 1);
                                        InventoryService.gI().sendItemBags(pl);
                                        Service.gI().showInfoPet(pl);
                                        Service.gI().sendThongBao(pl, "Đổi chiêu 2 cho đệ tử thành công!");
                                    } else {
                                        Service.gI().sendThongBao(pl, "Ít nhất đệ tử ngươi phải có chiêu 2 chứ!");
                                        return;
                                    }
                                } else {
                                    Service.gI().sendThongBao(pl, "Ngươi làm gì có đệ tử?");
                                    return;
                                }
                            }
                            break;

                            case 1827: { // Sách đổi chiêu 3 đệ tử (random)
                                Player player = pl;
                                if (player.pet != null) {
                                    if (player.pet.playerSkill.skills.get(2).skillId != -1) {
                                        player.pet.openSkill3(); // random Tái Tạo/Thái Dương/Kaioken (lvl 1)
                                        InventoryService.gI().subQuantityItemsBag(pl, item, 1);
                                        InventoryService.gI().sendItemBags(pl);
                                        Service.gI().showInfoPet(pl);
                                        Service.gI().sendThongBao(pl, "Đổi chiêu 3 cho đệ tử thành công!");
                                    } else {
                                        Service.gI().sendThongBao(pl, "Ít nhất đệ tử ngươi phải có chiêu 3 chứ!");
                                        return;
                                    }
                                } else {
                                    Service.gI().sendThongBao(pl, "Ngươi làm gì có đệ tử?");
                                    return;
                                }
                            }
                            break;

                            case 1828: { // Sách đổi chiêu 4 đệ tử (random)
                                Player player = pl;
                                if (player.pet != null) {
                                    if (player.pet.playerSkill.skills.get(3).skillId != -1) {
                                        player.pet.openSkill4(); // random Biến Hình/Đẻ Trứng/Khiên NL (lvl 1)
                                        InventoryService.gI().subQuantityItemsBag(pl, item, 1);
                                        InventoryService.gI().sendItemBags(pl);
                                        Service.gI().showInfoPet(pl);
                                        Service.gI().sendThongBao(pl, "Đổi chiêu 4 cho đệ tử thành công!");
                                    } else {
                                        Service.gI().sendThongBao(pl, "Ít nhất đệ tử ngươi phải có chiêu 4 chứ!");
                                        return;
                                    }
                                } else {
                                    Service.gI().sendThongBao(pl, "Ngươi làm gì có đệ tử?");
                                    return;
                                }
                            }
                            break;

                        }
                        break;
                }
                TaskService.gI().checkDoneTaskUseItem(pl, item);
                InventoryService.gI().sendItemBags(pl);
            } else {
                Service.gI().sendThongBaoOK(pl, "Sức mạnh không đủ yêu cầu");
            }
        }
    }

    public void openRuongGo(Player player) {
        BadgesTaskService.updateCountBagesTask(player, ConstTaskBadges.GO_DAU_TRE, 1);
        BadgesTaskService.updateCountBagesTask(player, ConstTaskBadges.GO_DAU_TRE1, 1);
        BadgesTaskService.updateCountBagesTask(player, ConstTaskBadges.GO_DAU_TRE2, 1);
        Item ruongGo = InventoryService.gI().findItemBag(player, 570);
        if (ruongGo != null) {
            int level = InventoryService.gI().getParam(player, 72, 570);
            int requiredSlots = calculateRequiredEmptySlots(level);
            if (InventoryService.gI().getCountEmptyBag(player) < requiredSlots) {
                Service.gI().sendThongBao(player, "Cần ít nhất " + (requiredSlots - InventoryService.gI().getCountEmptyBag(player)) + " ô trống trong hành trang");
            } else {
                player.itemsWoodChest.clear();
                if (level == 0) {
                    Item item = ItemService.gI().createNewItem((short) 190);
                    item.quantity = 1;
                    grantSingleRewardFromBagItem(player, ruongGo, item, "Bạn nhận được " + item.template.name);
                    return;
                }
                int baseGoldAmount = 100 * level;
                int randomFactor = Util.nextInt(-15, 15);
                int goldAmount = baseGoldAmount + (baseGoldAmount * randomFactor / 100);

                Item itemGold = ItemService.gI().createNewItem((short) 190);
                itemGold.quantity = goldAmount * 1000;
                player.itemsWoodChest.add(itemGold);
                if (level >= 9) {
                    int quantity = 100 + (level - 9) * 20;
                    Item item77 = ItemService.gI().createNewItem((short) 77);
                    item77.quantity = quantity;
                    player.itemsWoodChest.add(item77);
                }

                // Phần thưởng đồ tại rương
                if (level == 12) {
                    // Riêng rương cấp 12 bỏ nhóm áo/quần/găng/giày/rada, thay bằng vật phẩm 1819.
                    Item item1819 = createWoodChestNonTradeReward(1819, Util.nextInt(300, 1000));
                    player.itemsWoodChest.add(item1819);

                    // Vật phẩm 16 chỉ có 5% tỉ lệ xuất hiện.
                    if (Util.isTrue(5, 100)) {
                        Item item16 = createWoodChestNonTradeReward(16, Util.nextInt(1, 3));
                        player.itemsWoodChest.add(item16);
                    }
                } else {
                    int clothesCount = 1;
                    if (level >= 5 && level <= 8) {
                        clothesCount = 2;  // Nếu cấp độ từ 5 đến 8, thưởng 2 món đồ
                    } else if (level >= 10) {
                        clothesCount = 3;  // Nếu cấp độ từ 10 đến 11, thưởng 3 món đồ
                    }

                    // Tạo đồ thưởng (clothes) và thêm vào phần thưởng
                    for (int i = 0; i < clothesCount; i++) {
                        int randItemId = randClothes(level);  // Lấy ID ngẫu nhiên của món đồ
                        Item rewardItem = ItemService.gI().createNewItem((short) randItemId);
                        List<Item.ItemOption> ops = ItemService.gI().getListOptionItemShop((short) randItemId);
                        if (ops != null && !ops.isEmpty()) {
                            rewardItem.itemOptions.addAll(ops);  // Thêm thuộc tính item
                        }
                        rewardItem.quantity = 1;  // Số lượng món đồ là 1
                        player.itemsWoodChest.add(rewardItem);  // Thêm món đồ vào phần thưởng
                    }
                }

                // Phần thưởng item ngẫu nhiên (từ rewardItems)
                int[] rewardItems = {17, 18, 19, 20, 380, 381, 382, 383, 384, 385, 1229};
                int rewardCount = 2;  // Số lượng item mặc định

                // Thay đổi số lượng phần thưởng tùy theo cấp độ
                if (level >= 5 && level <= 8) {
                    rewardCount = 3;  // Nếu cấp độ từ 5 đến 8, thưởng 3 item ngẫu nhiên
                } else if (level >= 10 && level <= 12) {
                    rewardCount = 4;  // Nếu cấp độ từ 10 đến 12, thưởng 4 item ngẫu nhiên
                }

                // Thêm item ngẫu nhiên vào phần thưởng
                Set<Integer> selectedItems = new HashSet<>();
                while (selectedItems.size() < rewardCount) {
                    int randItemId = rewardItems[Util.nextInt(0, rewardItems.length - 1)];
                    if (!selectedItems.contains(randItemId)) {
                        selectedItems.add(randItemId);
                        Item rewardItem = ItemService.gI().createNewItem((short) randItemId);
                        rewardItem.quantity = Util.nextInt(1, level);  // Số lượng item phụ thuộc vào cấp độ
                        player.itemsWoodChest.add(rewardItem);  // Thêm item vào phần thưởng
                    }
                }

                // Phần thưởng sao pha lê (nâng cấp)
                int saoPhaLeCount = (level > 9) ? 2 : 1;  // Nếu cấp độ > 9, thêm 2 sao phá lệ
                for (int i = 0; i < saoPhaLeCount; i++) {
                    int rand = Util.nextInt(0, 6);
                    Item level1 = ItemService.gI().createNewItem((short) (441 + rand));
                    level1.itemOptions.add(new Item.ItemOption(95 + rand, (rand == 3 || rand == 4) ? 3 : 5));
                    level1.quantity = Util.nextInt(1, 3);  // Số lượng sao phá lệ
                    player.itemsWoodChest.add(level1);  // Thêm sao phá lệ vào phần thưởng
                }
                int dncCount = (level > 9) ? 2 : 1;
                for (int i = 0; i < dncCount; i++) {
                    int rand = Util.nextInt(0, 4);
                    Item dnc = ItemService.gI().createNewItem((short) (220 + rand));
                    dnc.itemOptions.add(new Item.ItemOption(71 - rand, 0));
                    dnc.quantity = Util.nextInt(1, level * 2);  // Số lượng đá nâng cấp phụ thuộc vào cấp độ
                    player.itemsWoodChest.add(dnc);  // Thêm đá nâng cấp vào phần thưởng            
                }

                if (!grantRewardsFromBagItem(player, ruongGo, 1, player.itemsWoodChest, null)) {
                    return;
                }

                // Cập nhật chỉ số rương gỗ
                player.indexWoodChest = player.itemsWoodChest.size() - 1;
                int i = player.indexWoodChest;
                if (i < 0) {
                    return;
                }
                Item itemWoodChest = player.itemsWoodChest.get(i);
                player.indexWoodChest--;
                String info = "|1|" + itemWoodChest.template.name;
                if (itemWoodChest.quantity > 1) {
                    info += " (x" + itemWoodChest.quantity + ")";
                }

                String info2 = "\n|2|";
                if (!itemWoodChest.itemOptions.isEmpty()) {
                    for (Item.ItemOption io : itemWoodChest.itemOptions) {
                        if (io.optionTemplate.id != 102 && io.optionTemplate.id != 73) {
                            info2 += io.getOptionString() + "\n";
                        }
                    }
                }
                info = (info2.length() > "\n|2|".length() ? (info + info2).trim() : info.trim()) + "\n|0|" + itemWoodChest.template.description;
                NpcService.gI().createMenuConMeo(player, ConstNpc.RUONG_GO, -1, "Bạn nhận được\n"
                        + info.trim(), "OK" + (i > 0 ? " [" + i + "]" : ""));
            }
        }
    }

    public int calculateRequiredEmptySlots(int level) {
        // Khởi tạo số ô trống cần thiết
        int requiredSlots = 0;

        // Tính số lượng vàng
        int baseGoldAmount = 100 * level;
        int randomFactor = Util.nextInt(-15, 15);
        int goldAmount = baseGoldAmount + (baseGoldAmount * randomFactor / 100);

        // Vàng có ID 190, không tính vào số ô trống yêu cầu
        if (goldAmount > 0) {
            requiredSlots++;
        }

        // Tính phần thưởng quần áo / vật phẩm thay thế riêng cho rương cấp 12
        if (level == 12) {
            // 1819 luôn có, 16 có 5% tỉ lệ; tính dư 1 ô để không bị fail khi trúng item 16.
            requiredSlots += 2;
        } else {
            int clothesCount = 1;
            if (level >= 5 && level <= 8) {
                clothesCount = 2;
            } else if (level >= 10) {
                clothesCount = 3;
            }
            // Đếm số phần thưởng quần áo
            requiredSlots += clothesCount;
        }

        // Tính phần thưởng item hỗ trợ
        int[] rewardItems = {17, 18, 19, 20, 380, 381, 382, 383, 384, 385, 1229};
        int rewardCount = 2;

        if (level >= 5 && level <= 8) {
            rewardCount = 3;
        } else if (level >= 10 && level <= 12) {
            rewardCount = 4;
        }
        // Đếm phần thưởng item hỗ trợ
        requiredSlots += rewardCount;

        // Tính sao pha lê (Số lượng 2 nếu level > 9)
        int saoPhaLeCount = (level > 9) ? 2 : 1;
        requiredSlots += saoPhaLeCount;

        // Tính đá nâng cấp (Số lượng 2 nếu level > 9)
        int dncCount = (level > 9) ? 2 : 1;
        requiredSlots += dncCount;

        // Trả về tổng số ô trống cần thiết
        return requiredSlots;
    }
    
    public void RadaNgocRong(Player player, int itemUseiD) {
        if (InventoryService.gI().getCountEmptyBag(player) > 0) {
            Item itemused = InventoryService.gI().findItemBag(player, 1822);

            if (itemused == null || itemused.quantity < 1) {
                Service.gI().sendThongBao(player, "Bạn không có vật phẩm cần dùng!");
                return;
            }

            int[] itemIds = {1579, 1580, 1581, 1582, 1583, 1584, 1585};
            int randomIndex = (int) (Math.random() * itemIds.length);
            short randomItemId = (short) itemIds[randomIndex];

            Item newItem = ItemService.gI().createNewItem(randomItemId);
            RewardService.gI().initChiSoItem(newItem);

            int dame = randomInRange(10, 17);
            int hp = randomInRange(10, 17);
            int ki = randomInRange(10, 17);
            int khongthegiaodich = randomInRange(0, 0);

            newItem.itemOptions.add(new ItemOption(50, dame));
            newItem.itemOptions.add(new ItemOption(77, hp));
            newItem.itemOptions.add(new ItemOption(103, ki));
            newItem.itemOptions.add(new ItemOption(30, khongthegiaodich));

            int randomOption = (int) (Math.random() * 100);
            newItem.itemOptions.add(new ItemOption(93, randomOption < 0.5 ? 0 : 15));

            if (grantSingleRewardFromBagItem(player, itemused, newItem, null)) {
                PlayerService.gI().sendInfoHpMpMoney(player);
            }
        }
    }
    
    public void RadaNgocRongVip(Player player, int itemUseiD) {
        if (InventoryService.gI().getCountEmptyBag(player) > 0) {
            Item itemused = InventoryService.gI().findItemBag(player, 1823);

            if (itemused == null || itemused.quantity < 1) {
                Service.gI().sendThongBao(player, "Bạn không có vật phẩm cần dùng!");
                return;
            }

            int[] itemIds = {1586, 1809, 1810, 1811, 1812, 1813, 1814};
            int randomIndex = (int) (Math.random() * itemIds.length);
            short randomItemId = (short) itemIds[randomIndex];

            Item newItem = ItemService.gI().createNewItem(randomItemId);
            RewardService.gI().initChiSoItem(newItem);

            int dame = randomInRange(10, 20);
            int hp = randomInRange(10, 20);
            int ki = randomInRange(10, 20);
            int khongthegiaodich = randomInRange(0, 0);

            newItem.itemOptions.add(new ItemOption(50, dame));
            newItem.itemOptions.add(new ItemOption(77, hp));
            newItem.itemOptions.add(new ItemOption(103, ki));
            newItem.itemOptions.add(new ItemOption(210, 3));
            newItem.itemOptions.add(new ItemOption(30, khongthegiaodich));

            int randomOption = (int) (Math.random() * 100);
            newItem.itemOptions.add(new ItemOption(93, randomOption < 0.5 ? 0 : 15));

            if (grantSingleRewardFromBagItem(player, itemused, newItem, null)) {
                PlayerService.gI().sendInfoHpMpMoney(player);
            }
        }
    }
    
    public void KhoBauHaiTac(Player player, int itemUseiD) {
        if (InventoryService.gI().getCountEmptyBag(player) > 0) {
            Item itemused = InventoryService.gI().findItemBag(player, 1569);

            if (itemused == null || itemused.quantity < 1) {
                Service.gI().sendThongBao(player, "Bạn không có vật phẩm cần dùng!");
                return;
            }

            int[] itemIds = {618, 619, 620, 621, 622, 623, 624, 625,626};
            int randomIndex = (int) (Math.random() * itemIds.length);
            short randomItemId = (short) itemIds[randomIndex];

            Item newItem = ItemService.gI().createNewItem(randomItemId);
            RewardService.gI().initChiSoItem(newItem);

            int dame = randomInRange(10, 15);
            int hp = randomInRange(10, 15);
            int ki = randomInRange(10, 15);
            int khongthegiaodich = randomInRange(0, 0);

            newItem.itemOptions.add(new ItemOption(50, dame));
            newItem.itemOptions.add(new ItemOption(77, hp));
            newItem.itemOptions.add(new ItemOption(103, ki));
            newItem.itemOptions.add(new ItemOption(210, 2));
            newItem.itemOptions.add(new ItemOption(30, khongthegiaodich));

            int randomOption = (int) (Math.random() * 100);
            newItem.itemOptions.add(new ItemOption(93, randomOption < 0.5 ? 0 : 15));

            if (grantSingleRewardFromBagItem(player, itemused, newItem, null)) {
                PlayerService.gI().sendInfoHpMpMoney(player);
            }
        }
    }

    private Item createWoodChestNonTradeReward(int itemId, int quantity) {
        Item rewardItem = ItemService.gI().createNewItem((short) itemId);
        rewardItem.quantity = quantity;
        rewardItem.itemOptions.add(new ItemOption(30, 0));
        return rewardItem;
    }

    private int randClothes(int level) {
        int result = level - Util.nextInt(2, 4);
        if (result < 1) {
            result = 1;
        }
        return ConstItem.LIST_ITEM_CLOTHES[Util.nextInt(0, 2)][Util.nextInt(0, 4)][result];
    }

    private void changePet(Player player, Item item) {
        if (player.pet != null) {
            int gender = player.pet.gender + 1;
            if (gender > 2) {
                gender = 0;
            }
            PetService.gI().changeNormalPet(player, gender);
            InventoryService.gI().subQuantityItemsBag(player, item, 1);
        } else {
            Service.gI().sendThongBao(player, "Không thể thực hiện");
        }
    }

    private void changePetRamdom(Player player, Item item) {
        if (item.template.id != 1795) {
            Service.gI().sendThongBao(player, "Vật phẩm không hợp lệ!");
            return;
        }

        if (!item.hasOption(250, 3000)) {
            Service.gI().sendThongBao(player, "Cần ít nhất 3000 sức mạnh Kilis để mở!");
            return;
        }

        if (player.pet == null || player.pet.nPoint == null || player.pet.typePet != 1
                || player.pet.nPoint.power < 50_000_000_000L) {
            Service.gI().sendThongBao(player, "Cần có đệ Mabư đạt 50 tỷ sức mạnh để thực hiện!");
            return;
        }

        // Tỉ lệ đổi đệ: Uub 50%, Kid Beer 30%, Kid Jiren 20%.
        int randomPercent = rand.nextInt(100);
        byte randomType;
        if (randomPercent < 50) {
            randomType = 2;
        } else if (randomPercent < 80) {
            randomType = 3;
        } else {
            randomType = 4;
        }
        PetService.gI().changeKilisPetPreserveBaseStats(player, randomType);

        InventoryService.gI().removeItemBag(player, item);
        InventoryService.gI().sendItemBags(player);

        Service.gI().sendThongBao(player, "Bạn đã nhận được đệ tử mới!");
    }

    private void eatGrapes(Player pl, Item item) {
        int percentCurrentStatima = pl.nPoint.stamina * 100 / pl.nPoint.maxStamina;
        if (percentCurrentStatima > 50) {
            Service.gI().sendThongBao(pl, "Thể lực vẫn còn trên 50%");
            return;
        } else if (item.template.id == 211) {
            pl.nPoint.stamina = pl.nPoint.maxStamina;
            Service.gI().sendThongBao(pl, "Thể lực của bạn đã được hồi phục 100%");
        } else if (item.template.id == 212) {
            pl.nPoint.stamina += (pl.nPoint.maxStamina * 20 / 100);
            Service.gI().sendThongBao(pl, "Thể lực của bạn đã được hồi phục 20%");
        }
        InventoryService.gI().subQuantityItemsBag(pl, item, 1);
        InventoryService.gI().sendItemBags(pl);
        PlayerService.gI().sendCurrentStamina(pl);
    }

    private void PhaoBong(Player pl, Item item) {
        BadgesTaskService.updateCountBagesTask(pl, ConstTaskBadges.XSMAX, 1);
        int[][] gold = {{5000, 20000}};
        short[] icon = new short[2];
        icon[0] = item.template.iconID;
        pl.inventory.gold += Util.nextInt(gold[0][0], gold[0][1]);
        if (pl.inventory.gold > Inventory.LIMIT_GOLD) {
            pl.inventory.gold = Inventory.LIMIT_GOLD;
        }
        Service.gI().LogicEffect(pl, 62, 1, -1, 1, 1, 15000);
        Service.gI().LogicEffect(pl, 63, 1, -1, 1, 1, 5000);
        Service.gI().LogicEffect(pl, 64, 1, -1, 1, 1, 5000); // eff này live
        Service.gI().LogicEffect(pl, 65, 1, -1, 1, 1, 5000);

        /*    pl.point_sukien1 += 1;
        if (!Manager.isTopSukien1Changed) {
            Manager.isTopSukien1Changed = true;
        } */
        Item removeItem = InventoryService.gI().findItemBag(pl, 1575);
        if (removeItem != null) {
            InventoryService.gI().subQuantityItemsBag(pl, removeItem, 1);
        }

        PlayerService.gI().sendInfoHpMpMoney(pl);
        InventoryService.gI().sendItemBags(pl);
    }

    private void PhaoBongVip(Player pl, Item item) {
        BadgesTaskService.updateCountBagesTask(pl, ConstTaskBadges.XSMAX, 1);
        int[][] gold = {{500000, 2000000}};
        short[] icon = new short[2];
        icon[0] = item.template.iconID;
        pl.inventory.gold += Util.nextInt(gold[0][0], gold[0][1]);
        if (pl.inventory.gold > Inventory.LIMIT_GOLD) {
            pl.inventory.gold = Inventory.LIMIT_GOLD;
        }
        Service.gI().LogicEffect(pl, 62, 1, -1, 1, 1, 15000);
        Service.gI().LogicEffect(pl, 63, 1, -1, 1, 1, 5000);
        Service.gI().LogicEffect(pl, 64, 1, -1, 1, 1, 5000); // eff này live
        Service.gI().LogicEffect(pl, 65, 1, -1, 1, 1, 5000);
        Service.gI().LogicEffect(pl, 65, 1, -1, 1, 1, 5000);
        Service.gI().LogicEffect(pl, 65, 1, -1, 1, 1, 5000);
        Service.gI().LogicEffect(pl, 65, 1, -1, 1, 1, 5000);
        Service.gI().LogicEffect(pl, 65, 1, -1, 1, 1, 5000);

        /*  pl.point_sukien += 1;
        if (!Manager.isTopSukienChanged) {
            Manager.isTopSukienChanged = true;
        }*/
        Item removeItem = InventoryService.gI().findItemBag(pl, 1576);
        if (removeItem != null) {
            InventoryService.gI().subQuantityItemsBag(pl, removeItem, 1);
        }

        PlayerService.gI().sendInfoHpMpMoney(pl);
        InventoryService.gI().sendItemBags(pl);
    }

    private void KemTraiCay(Player player, Item item) {
        BadgesTaskService.updateCountBagesTask(player, ConstTaskBadges.XSMAX, 1);
        Item itemused = InventoryService.gI().findItemBag(player, 1609);
        if (itemused == null || itemused.quantity < 1) {
            Service.gI().sendThongBao(player, "Bạn không có vật phẩm cần dùng!");
            return;
        }

        Item newItem = ItemService.gI().createNewItem((short) 1804);
        RewardService.gI().initChiSoItem(newItem);
        newItem.itemOptions.add(new ItemOption(50, randomInRange(20, 28)));
        newItem.itemOptions.add(new ItemOption(77, randomInRange(20, 30)));
        newItem.itemOptions.add(new ItemOption(103, randomInRange(20, 30)));
        newItem.itemOptions.add(new ItemOption(30, 0));
        newItem.itemOptions.add(new ItemOption(93, ((int) (Math.random() * 100)) < 0.5 ? 0 : 15));

        if (grantSingleRewardFromBagItem(player, itemused, newItem, null)) {
            player.point_sukien2 += 1;
            if (!Manager.isTopSukien2Changed) {
                Manager.isTopSukien2Changed = true;
            }
            PlayerService.gI().sendInfoHpMpMoney(player);
        }
    }

    private void QuaThieuNhi(Player player, Item item) {
        BadgesTaskService.updateCountBagesTask(player, ConstTaskBadges.XSMAX, 1);
        Item itemused = InventoryService.gI().findItemBag(player, 1608);
        if (itemused == null || itemused.quantity < 1) {
            Service.gI().sendThongBao(player, "Bạn không có vật phẩm cần dùng!");
            return;
        }

        int[] itemIds = {1807, 1599, 1600, 1601, 1602};
        short randomItemId = (short) itemIds[(int) (Math.random() * itemIds.length)];
        Item newItem = ItemService.gI().createNewItem(randomItemId);
        if (newItem == null) {
            Service.gI().sendThongBao(player, "Không thể tạo vật phẩm. Liên hệ admin.");
            return;
        }

        RewardService.gI().initChiSoItem(newItem);
        newItem.itemOptions.add(new ItemOption(50, randomInRange(20, 25)));
        newItem.itemOptions.add(new ItemOption(77, randomInRange(20, 25)));
        newItem.itemOptions.add(new ItemOption(103, randomInRange(20, 25)));
        newItem.itemOptions.add(new ItemOption(210, 4));
        newItem.itemOptions.add(new ItemOption(30, 0));
        newItem.itemOptions.add(new ItemOption(93, Math.random() < 0.5 ? 0 : 15));

        if (grantSingleRewardFromBagItem(player, itemused, newItem, null)) {
            player.point_sukien += 1;
            Manager.isTopSukienChanged = true;
            PlayerService.gI().sendInfoHpMpMoney(player);
        }
    }

    private void ThucAnChoThan(Player player, Item item) {
        Item itemUsed = InventoryService.gI().findItemBag(player, item.template.id);
        if (itemUsed == null || itemUsed.quantity < 99) {
            Service.gI().sendThongBao(player, "Số lượng vật phẩm không đủ hoặc không đúng loại!");
            return;
        }
        int id = itemUsed.template.id;
        if (id != 1789 && id != 1799 && id != 1800 && id != 1801 && id != 1802) {
            Service.gI().sendThongBao(player, "Số lượng vật phẩm không đủ hoặc không đúng loại!");
            return;
        }

        Item newItem = ItemService.gI().createNewItem((short) 1805);
        if (grantRewardsFromBagItem(player, itemUsed, 99, java.util.Arrays.asList(newItem), "Bạn đã nhận được 1 " + newItem.template.name + "!")) {
            PlayerService.gI().sendInfoHpMpMoney(player);
        }
    }

    private void openCSKB(Player pl, Item item) {
        short[] temp = {76, 188, 189, 190, 381, 382, 383, 384, 385};
        int[][] gold = {{5000, 20000}};
        byte index = (byte) Util.nextInt(0, temp.length - 1);
        short[] icon = new short[2];
        icon[0] = item.template.iconID;
        if (index <= 3) {
            long goldAdd = Util.nextInt(gold[0][0], gold[0][1]);
            if (pl.inventory.gold + goldAdd > Inventory.LIMIT_GOLD) {
                Service.gI().sendThongBao(pl, "Vàng sau khi nhận vượt quá giới hạn");
                return;
            }
            InventoryService.gI().subQuantityItemsBag(pl, item, 1);
            pl.inventory.gold += goldAdd;
            PlayerService.gI().sendInfoHpMpMoney(pl);
            InventoryService.gI().sendItemBags(pl);
            icon[1] = 930;
            CombineService.gI().sendEffectOpenItem(pl, icon[0], icon[1]);
        } else {
            Item it = ItemService.gI().createNewItem(temp[index]);
            it.itemOptions.add(new ItemOption(73, 0));
            icon[1] = it.template.iconID;
            if (grantSingleRewardFromBagItem(pl, item, it, null)) {
                CombineService.gI().sendEffectOpenItem(pl, icon[0], icon[1]);
            }
        }
    }

    private void useItemTime(Player pl, Item item) {
        switch (item.template.id) {
            case ConstItem.BANH_TET: // bánh tét
                if (pl.itemTime.isUseBanhChung) {
                    Service.gI().sendThongBao(pl, "Chỉ có thể sử dụng cùng lúc 1 loại bánh");
                    return;
                }
                pl.itemTime.lastTimeUseBanhTet = System.currentTimeMillis();
                pl.itemTime.isUseBanhTet = true;
                Service.gI().point(pl);
                break;
            case ConstItem.BANH_CHUNG: // bánh chưng
                if (pl.itemTime.isUseBanhTet) {
                    Service.gI().sendThongBao(pl, "Chỉ có thể sử dụng cùng lúc 1 loại bánh");
                    return;
                }
                pl.itemTime.lastTimeUseBanhChung = System.currentTimeMillis();
                pl.itemTime.isUseBanhChung = true;
                Service.gI().point(pl);
                break;
            case ConstItem.BANH_TRUNG_THU_1_TRUNG:
            case ConstItem.BANH_TRUNG_THU_2_TRUNG:
            case ConstItem.BANH_TRUNG_THU_DAC_BIET:
            case 890:
            case 1313:
                if (pl.itemTime.isTrungThuCakeActive()) {
                    Service.gI().sendThongBao(pl, "Bạn đang có hiệu lực vật phẩm Trung Thu khác, hãy chờ hết rồi sử dụng tiếp");
                    ItemTimeService.gI().sendAllItemTime(pl);
                    return;
                }
                pl.itemTime.lastTimeUseTrungThuCake = System.currentTimeMillis();
                pl.itemTime.isUseTrungThuCake = true;
                pl.itemTime.itemIdTrungThuCake = item.template.id;
                Service.gI().point(pl);
                break;
            case 891:
                if (pl.itemTime.isTrungThuThapCam891Active()) {
                    Service.gI().sendThongBao(pl, "Bạn đang có hiệu lực bánh Trung Thu thập cẩm, hãy chờ hết rồi sử dụng tiếp");
                    ItemTimeService.gI().sendAllItemTime(pl);
                    return;
                }
                pl.itemTime.lastTimeUseTrungThuThapCam891 = System.currentTimeMillis();
                pl.itemTime.isUseTrungThuThapCam891 = true;
                Service.gI().point(pl);
                break;
            case ConstItem.HOP_BANH_TRUNG_THU:
                    if (pl.itemTime.isHopBanhTrungThu473Active()) {
                        Service.gI().sendThongBao(pl, "Bạn đang có hiệu lực hộp bánh Trung Thu, hãy chờ hết rồi sử dụng tiếp");
                        ItemTimeService.gI().sendAllItemTime(pl);
                        return;
                    }
                    pl.itemTime.lastTimeUseHopBanhTrungThu473 = System.currentTimeMillis();
                    pl.itemTime.isUseHopBanhTrungThu473 = true;
                    Service.gI().point(pl);
                    break;
            case 379: // máy dò capsule
                pl.itemTime.lastTimeUseMayDo = System.currentTimeMillis();
                pl.itemTime.isUseMayDo = true;
                break;
            case 1635: // cỏ bốn lá
                pl.itemTime.lastTimeUseCoBonLa = System.currentTimeMillis();
                pl.itemTime.isUseCoBonLa = true;
                pl.itemTime.timeLengthCoBonLa = ItemTime.TIME_CO_BON_LA;
                break;
            case 1820:
                if (pl.itemTime.isUseItem1820) {
                    long timeLeft = ItemTime.TIME_ITEM_1820 - (System.currentTimeMillis() - pl.itemTime.lastTimeUseItem1820);
                    if (timeLeft < 0) {
                        timeLeft = 0;
                    }
                    long minutes = timeLeft / 60000;
                    long seconds = (timeLeft % 60000) / 1000;
                    Service.gI().sendThongBao(pl, "Vật phẩm 1820 vẫn còn hiệu lực " + minutes + " phút " + seconds + " giây");
                    ItemTimeService.gI().sendAllItemTime(pl);
                    return;
                }
                pl.itemTime.lastTimeUseItem1820 = System.currentTimeMillis();
                pl.itemTime.isUseItem1820 = true;
                break;
            case 1614: // nuoc mia 1
                if (pl.itemTime.isUseNuocMia2 || pl.itemTime.isUseNuocMia3) {
                    Service.gI().sendThongBao(pl, "Chỉ có thể sự dụng cùng lúc 1 vật phẩm bổ trợ cùng loại");
                    return;
                }
                pl.itemTime.lastTimeUseNuocMia1 = System.currentTimeMillis();
                pl.itemTime.isUseNuocMia1 = true;
                Service.gI().point(pl);
                break;
            case 1615: // nuoc mia 1
                if (pl.itemTime.isUseNuocMia1 || pl.itemTime.isUseNuocMia3) {
                    Service.gI().sendThongBao(pl, "Chỉ có thể sự dụng cùng lúc 1 vật phẩm bổ trợ cùng loại");
                    return;
                }
                pl.itemTime.lastTimeUseNuocMia2 = System.currentTimeMillis();
                pl.itemTime.isUseNuocMia2 = true;
                Service.gI().point(pl);
                break;
            case 1616: // nuoc mia 1
                if (pl.itemTime.isUseNuocMia1 || pl.itemTime.isUseNuocMia2) {
                    Service.gI().sendThongBao(pl, "Chỉ có thể sự dụng cùng lúc 1 vật phẩm bổ trợ cùng loại");
                    return;
                }
                pl.itemTime.lastTimeUseNuocMia3 = System.currentTimeMillis();
                pl.itemTime.isUseNuocMia3 = true;
                Service.gI().point(pl);
                break;
            case 381: // cuồng nộ
                if (pl.itemTime.isUseCuongNo2) {
                    Service.gI().sendThongBao(pl, "Chỉ có thể sự dụng cùng lúc 1 vật phẩm bổ trợ cùng loại");
                    return;
                }
                pl.itemTime.lastTimeCuongNo = System.currentTimeMillis();
                pl.itemTime.isUseCuongNo = true;
                Service.gI().point(pl);
                break;
            case 382: //bổ huyết
                if (pl.itemTime.isUseBoHuyet2) {
                    Service.gI().sendThongBao(pl, "Chỉ có thể sự dụng cùng lúc 1 vật phẩm bổ trợ cùng loại");
                    return;
                }
                pl.itemTime.lastTimeBoHuyet = System.currentTimeMillis();
                pl.itemTime.isUseBoHuyet = true;
                Service.gI().point(pl);
                break;
            case 383: //bổ khí
                if (pl.itemTime.isUseBoKhi2) {
                    Service.gI().sendThongBao(pl, "Chỉ có thể sự dụng cùng lúc 1 vật phẩm bổ trợ cùng loại");
                    return;
                }
                pl.itemTime.lastTimeBoKhi = System.currentTimeMillis();
                pl.itemTime.isUseBoKhi = true;
                Service.gI().point(pl);
                break;
            case 384: //giáp xên
                if (pl.itemTime.isUseGiapXen2) {
                    Service.gI().sendThongBao(pl, "Chỉ có thể sự dụng cùng lúc 1 vật phẩm bổ trợ cùng loại");
                    return;
                }
                pl.itemTime.lastTimeGiapXen = System.currentTimeMillis();
                pl.itemTime.isUseGiapXen = true;
                Service.gI().point(pl);
                break;
            case 385: // ẩn danh
                pl.itemTime.lastTimeAnDanh = System.currentTimeMillis();
                pl.itemTime.isUseAnDanh = true;
                break;
            case 764: // Khau trang
                pl.itemTime.lastTimeKhauTrang = System.currentTimeMillis();
                pl.itemTime.isUseKhauTrang = true;
                break;
            case 1150: // cuồng nộ 2
                if (pl.itemTime.isUseCuongNo) {
                    Service.gI().sendThongBao(pl, "Chỉ có thể sự dụng cùng lúc 1 vật phẩm bổ trợ cùng loại");
                    return;
                }
                pl.itemTime.lastTimeCuongNo2 = System.currentTimeMillis();
                pl.itemTime.isUseCuongNo2 = true;
                Service.gI().point(pl);
                break;

            case 1151: // bổ khí 2
                if (pl.itemTime.isUseBoKhi) {
                    Service.gI().sendThongBao(pl, "Chỉ có thể sự dụng cùng lúc 1 vật phẩm bổ trợ cùng loại");
                    return;
                }
                pl.itemTime.lastTimeBoKhi2 = System.currentTimeMillis();
                pl.itemTime.isUseBoKhi2 = true;
                Service.gI().point(pl);
                break;

            case 1152: // bổ huyết 2
                if (pl.itemTime.isUseBoHuyet) {
                    Service.gI().sendThongBao(pl, "Chỉ có thể sự dụng cùng lúc 1 vật phẩm bổ trợ cùng loại");
                    return;
                }
                pl.itemTime.lastTimeBoHuyet2 = System.currentTimeMillis();
                pl.itemTime.isUseBoHuyet2 = true;
                Service.gI().point(pl);
                break;

            case 1153: // giáp xên 2
                if (pl.itemTime.isUseGiapXen) {
                    Service.gI().sendThongBao(pl, "Chỉ có thể sự dụng cùng lúc 1 vật phẩm bổ trợ cùng loại");
                    return;
                }
                pl.itemTime.lastTimeGiapXen2 = System.currentTimeMillis();
                pl.itemTime.isUseGiapXen2 = true;
                Service.gI().point(pl);
                break;

            case 1154: // an danh
                pl.itemTime.lastTimeAnDanh2 = System.currentTimeMillis();
                pl.itemTime.isUseAnDanh2 = true;
                break;

            case 638: //Commeson
                pl.itemTime.lastTimeUseCMS = System.currentTimeMillis();
                pl.itemTime.isUseCMS = true;
                break;
            case 1233: //Nồi cơm điện
                pl.itemTime.lastTimeUseNCD = System.currentTimeMillis();
                pl.itemTime.isUseNCD = true;
                break;
            case 579:
                pl.itemTime.lastTimeUseDK = System.currentTimeMillis();
                pl.itemTime.isUseDK = true;
                break;
            case 1045: // Đuôi khỉ sự kiện Trung Thu
                pl.itemTime.lastTimeUseDuoiKhi1045 = System.currentTimeMillis();
                pl.itemTime.isUseDuoiKhi1045 = true;
                Service.gI().point(pl);
                if (pl.pet != null) {
                    Service.gI().point(pl.pet);
                }
                break;
            case 663: //bánh pudding
            case 664: //xúc xíc
            case 665: //kem dâu
            case 666: //mì ly
            case 667: //sushi
                pl.itemTime.lastTimeEatMeal = System.currentTimeMillis();
                pl.itemTime.isEatMeal = true;
                ItemTimeService.gI().removeItemTime(pl, pl.itemTime.iconMeal);
                pl.itemTime.iconMeal = item.template.iconID;
                pl.itemTime.itemIdMeal = item.template.id;
                break;
            case 880:
            case 881:
            case 882:
                pl.itemTime.lastTimeEatMeal2 = System.currentTimeMillis();
                pl.itemTime.isEatMeal2 = true;
                ItemTimeService.gI().removeItemTime(pl, pl.itemTime.iconMeal2);
                pl.itemTime.iconMeal2 = item.template.iconID;
                break;

            case 1532: //máy dò đồ
                pl.itemTime.lastTimeUseKhoBauX2 = System.currentTimeMillis();
                pl.itemTime.isUseKhoBauX2 = true;

//            case 2109: //máy dò đồ
//                pl.itemTime.lastTimeUseMayDo2 = System.currentTimeMillis();
//                pl.itemTime.isUseMayDo2 = true;
                break;
            case 1628: //máy dò đồ
                long currentTime = System.currentTimeMillis();

                // +++
                if (pl.itemTime.isUseBuaSanta) {
                    pl.itemTime.lastTimeBuaSanta += 1_800_000; // 30p
                } else {
                    //null
                    pl.itemTime.lastTimeBuaSanta = currentTime + 1; // 0
                    pl.itemTime.isUseBuaSanta = true;
                }
                break;

        }
        sendItemBuffNotice(pl, item);
        Service.gI().point(pl);
        ItemTimeService.gI().sendAllItemTime(pl);
        InventoryService.gI().subQuantityItemsBag(pl, item, 1);
        InventoryService.gI().sendItemBags(pl);
        TaskService.gI().checkDoneTaskUseItem(pl, item);
    }

    private void summonKhiDotByMoonItem(Player pl, Item item) {
        if (pl == null || item == null || pl.zone == null || pl.zone.map == null) {
            return;
        }
        if (!EventManager.TRUNG_THU) {
            Service.gI().sendThongBao(pl, "Sự kiện Trung Thu chưa được mở");
            return;
        }
        int mapId = pl.zone.map.mapId;
        if (mapId != 20 && mapId != 37 && mapId != 38 && mapId != 19) {
            Service.gI().sendThongBao(pl, "Chỉ có thể dùng vật phẩm này tại Thành Phố Vegeta, Vách Núi Đen, Thung Lũng Đen và Bờ Vực Đen");
            return;
        }
        for (Player bossInMap : pl.zone.getBosses()) {
            if (bossInMap != null && bossInMap.id == BossID.KHIDOT && !bossInMap.isDie()) {
                Service.gI().sendThongBao(pl, "Khỉ đột đã xuất hiện ở khu này rồi");
                return;
            }
        }
        try {
            Boss boss = BossManager.gI().createBoss(BossID.KHIDOT);
            if (boss == null) {
                Service.gI().sendThongBao(pl, "Không thể gọi Khỉ đột lúc này");
                return;
            }
            boss.zoneFinal = pl.zone;
            boss.changeStatus(BossStatus.RESPAWN);
            InventoryService.gI().subQuantityItemsBag(pl, item, 1);
            InventoryService.gI().sendItemBags(pl);
            Service.gI().sendThongBao(pl, "Khỉ đột đã xuất hiện!");
        } catch (Exception e) {
            Logger.logException(UseItem.class, e, "Lỗi gọi boss Khỉ Đột");
            Service.gI().sendThongBao(pl, "Không thể gọi Khỉ đột lúc này");
        }
    }

        private void useHolyWater(Player pl, Item item) {
        if (pl == null || item == null || item.template == null || pl.itemTime == null) {
            return;
        }

        int itemId = item.template.id;
        String itemName = item.template.name;

        if (!ItemTime.isHolyWaterItem(itemId)) {
            return;
        }

        if (pl.itemTime.isHolyWaterActive() && pl.itemTime.holyWaterItemId != itemId) {
            nro.models.player_system.Template.ItemTemplate activeTemplate = ItemService.gI().getTemplate(pl.itemTime.holyWaterItemId);
            String activeName = activeTemplate != null ? activeTemplate.name : ("ID " + pl.itemTime.holyWaterItemId);
            long leftMs = pl.itemTime.getHolyWaterTimeLeft();
            long leftMin = Math.max(1L, (leftMs + 59999L) / 60000L);
            Service.gI().sendThongBao(pl, "Đang có hiệu lực " + activeName + ", hãy chờ hết " + leftMin + " phút rồi mới dùng bình khác");
            ItemTimeService.gI().sendAllItemTime(pl);
            return;
        }

        int multi = ItemTime.getHolyWaterMultiplierById(itemId);
        int penalty = ItemTime.getHolyWaterPenaltyPercentById(itemId);

        pl.itemTime.isUseHolyWater = true;
        pl.itemTime.holyWaterItemId = itemId;
        pl.itemTime.lastTimeUseHolyWater = System.currentTimeMillis();

        InventoryService.gI().subQuantityItemsBag(pl, item, 1);
        InventoryService.gI().sendItemBags(pl);
        Service.gI().point(pl);
        ItemTimeService.gI().sendAllItemTime(pl);

        Service.gI().sendThongBao(pl, itemName + " kích hoạt 30 phút: x" + multi
                + " TNSM khi đánh quái, giảm " + penalty + "% sức đánh/HP/KI/chí mạng và chết mất 2% sức mạnh");
    }

    private void sendItemBuffNotice(Player pl, Item item) {
        if (pl == null || item == null || item.template == null) {
            return;
        }
        switch (item.template.id) {
            case 1635:
                Service.gI().sendThongBao(pl, "Hiệu lực " + item.template.name + " còn 30 phút");
                break;
            case 1820:
                Service.gI().sendThongBao(pl, "Hiệu lực " + item.template.name + " còn 30 phút");
                break;
            case ConstItem.BANH_TRUNG_THU_1_TRUNG:
                Service.gI().sendThongBao(pl, item.template.name + " tăng 10% sức đánh, HP và KI trong 30 phút");
                break;
            case ConstItem.BANH_TRUNG_THU_2_TRUNG:
                Service.gI().sendThongBao(pl, item.template.name + " tăng 15% sức đánh, HP và KI trong 30 phút");
                break;
            case ConstItem.BANH_TRUNG_THU_DAC_BIET:
            case 890:
            case 1313:
                Service.gI().sendThongBao(pl, item.template.name + " tăng 20% sức đánh, HP và KI trong 30 phút");
                break;
            case 891:
                Service.gI().sendThongBao(pl, item.template.name + " tăng 15% sức đánh, HP, KI và 10 chí mạng trong 30 phút");
                break;
            case ConstItem.HOP_BANH_TRUNG_THU:
                Service.gI().sendThongBao(pl, item.template.name + " tăng 25% sức đánh, HP, KI và 15 chí mạng trong 30 phút");
                break;
            case 1045:
                Service.gI().sendThongBao(pl, item.template.name + " tăng 10% sức đánh, HP, KI, chí mạng và x2 TNSM cho sư phụ/đệ tử trong 30 phút");
                break;
            case 663:
            case 664:
            case 665:
            case 666:
            case 667:
                Service.gI().sendThongBao(pl, "Hiệu lực " + item.template.name + " còn 10 phút");
                break;
            default:
                break;
        }
    }

    private void controllerCallRongThan(Player pl, Item item) {
        int tempId = item.template.id;
        if (tempId >= SummonDragon.NGOC_RONG_1_SAO && tempId <= SummonDragon.NGOC_RONG_7_SAO) {
            switch (tempId) {
                case SummonDragon.NGOC_RONG_1_SAO:
                case SummonDragon.NGOC_RONG_2_SAO:
                case SummonDragon.NGOC_RONG_3_SAO:
                    SummonDragon.gI().openMenuSummonShenron(pl, (byte) (tempId - 13));
                    break;
                default:
                    NpcService.gI().createMenuConMeo(pl, ConstNpc.TUTORIAL_SUMMON_DRAGON,
                            -1, "Bạn chỉ có thể gọi rồng từ ngọc 3 sao, 2 sao, 1 sao", "Hướng\ndẫn thêm\n(mới)", "OK");
                    break;
            }
        } else if (tempId >= Shenron_Service.NGOC_RONG_1_SAO && tempId <= Shenron_Service.NGOC_RONG_7_SAO) {
            Shenron_Service.gI().openMenuSummonShenron(pl, 0);
        }
    }
            /**
         * Sách đổi chiêu đệ:
         * 1826: random lại chiêu 2 (Kamejoko/Masenko/Antomic)
         * 1827: random lại chiêu 3 (Tái tạo/Thái dương/Kaioken)
         * 1828: random lại chiêu 4 (Biến hình/Đẻ trứng/Khiên năng lượng)
         * Reset level về 1 theo cơ chế openSkill2/3/4 trong Pet.java
         */
        private void usePetSkillBook(Player pl, Item item) {
            if (pl == null) return;

            if (pl.pet == null) {
                Service.gI().sendThongBao(pl, "Bạn chưa có đệ tử!");
                return;
            }
            Pet pet = pl.pet;

            if (pet.playerSkill == null || pet.playerSkill.skills == null) {
                Service.gI().sendThongBao(pl, "Đệ tử đang lỗi kỹ năng, vui lòng thử lại!");
                return;
            }

            int idxSkill;
            String label;
            if (item.template.id == 1826) { idxSkill = 1; label = "chiêu 2"; }
            else if (item.template.id == 1827) { idxSkill = 2; label = "chiêu 3"; }
            else if (item.template.id == 1828) { idxSkill = 3; label = "chiêu 4"; }
            else return;

            // Chỉ cho dùng khi đệ đã mở chiêu tương ứng
            if (pet.playerSkill.skills.size() <= idxSkill
                    || pet.playerSkill.skills.get(idxSkill) == null
                    || pet.playerSkill.skills.get(idxSkill).skillId == -1) {
                Service.gI().sendThongBao(pl, "Đệ tử chưa mở " + label + "!");
                return;
            }

            // Random lại chiêu theo cơ chế gốc của đệ (đúng yêu cầu)
            if (item.template.id == 1826) pet.openSkill2();
            else if (item.template.id == 1827) pet.openSkill3();
            else pet.openSkill4();

            // Trừ sách -1, hết thì tự mất khỏi túi
            InventoryService.gI().subQuantityItemsBag(pl, item, 1);
            InventoryService.gI().sendItemBags(pl);

            // Refresh info đệ để thấy đổi skill ngay
            Service.gI().showInfoPet(pl);
            Service.gI().sendThongBao(pl, "Đổi " + label + " cho đệ tử thành công!");
        }
    private void learnSkill(Player pl, Item item) {
        Message msg;
        try {
            // Sách đổi chiêu đệ (1826/1827/1828) - bypass learnSkill để tránh parse tên
            if (item != null && item.template != null
                    && (item.template.id == 1826 || item.template.id == 1827 || item.template.id == 1828)) {
                usePetSkillBook(pl, item);
                return;
            }

            // Item 1850 đổi chiêu 5 đệ tử không được parse tên như sách học skill thường
            if (item != null && item.template != null && item.template.id == 1850) {
                changePetSkill5Random(pl, item);
                return;
            }

            if (item.template.gender == pl.gender || item.template.gender == 3) {
                String[] subName = item.template.name.split("");
                byte level = Byte.parseByte(subName[subName.length - 1]);
                Skill curSkill = SkillUtil.getSkillByItemID(pl, item.template.id);
                if (curSkill.point == 7) {
                    Service.gI().sendThongBao(pl, "Kỹ năng đã đạt tối đa!");
                } else {
                    if (curSkill.point == 0) {
                        if (level == 1) {//Hoc skill moi
                            curSkill = SkillUtil.createSkill(SkillUtil.getTempSkillSkillByItemID(item.template.id), level);
                            SkillUtil.setSkill(pl, curSkill);
                            InventoryService.gI().subQuantityItemsBag(pl, item, 1);
                            msg = Service.gI().messageSubCommand((byte) 23);
                            msg.writer().writeShort(curSkill.skillId);
                            pl.sendMessage(msg);
                            msg.cleanup();
                        } else { // neu chua hoc ma hoc lv cao
                            Skill skillNeed = SkillUtil.createSkill(SkillUtil.getTempSkillSkillByItemID(item.template.id), level);
                            Service.gI().sendThongBao(pl, "Vui lòng học " + skillNeed.template.name + " cấp " + skillNeed.point + " trước!");
                        }
                    } else {
                        if (curSkill.point + 1 == level) {
                            curSkill = SkillUtil.createSkill(SkillUtil.getTempSkillSkillByItemID(item.template.id), level);
                            pl.BoughtSkill.add((int) item.template.id);
                            //System.out.println(curSkill.template.name + " - " + curSkill.point);
                            SkillUtil.setSkill(pl, curSkill);
                            InventoryService.gI().subQuantityItemsBag(pl, item, 1);
                            msg = Service.gI().messageSubCommand((byte) 62);
                            msg.writer().writeShort(curSkill.skillId);
                            pl.sendMessage(msg);
                            msg.cleanup();
                        } else {
                            Service.gI().sendThongBao(pl, "Vui lòng học " + curSkill.template.name + " cấp " + (curSkill.point + 1) + " trước!");
                        }
                    }
                    InventoryService.gI().sendItemBags(pl);
                }
            } else {
                Service.gI().sendThongBao(pl, "Không thể thực hiện");
            }
        } catch (Exception e) {
            Logger.logException(UseItem.class, e);
        }
    }

    private void useTDLT(Player pl, Item item) {
        if (pl.itemTime.isUseTDLT) {
            ItemTimeService.gI().turnOffTDLT(pl, item);
        } else {
            ItemTimeService.gI().turnOnTDLT(pl, item);
        }
    }
    private void usePorata3(Player pl) {
        if (pl.pet == null || pl.fusion.typeFusion == 4) {
            Service.gI().sendThongBao(pl, "Không thể thực hiện");
        } else {
            if (pl.fusion.typeFusion == ConstPlayer.NON_FUSION) {
                pl.pet.fusion3(true);
            } else {
                pl.pet.unFusion();
            }
        }
    }

    private void usePorata2(Player pl) {
        if (pl.pet == null || pl.fusion.typeFusion == 4) {
            Service.gI().sendThongBao(pl, "Không thể thực hiện");
        } else {
            if (pl.fusion.typeFusion == ConstPlayer.NON_FUSION) {
                pl.pet.fusion2(true);
            } else {
                pl.pet.unFusion();
            }
        }
    }

    private void usePorata(Player pl) {
        if (pl.pet == null || pl.fusion.typeFusion == 4) {
            Service.gI().sendThongBao(pl, "Không thể thực hiện");
        } else {
            if (pl.fusion.typeFusion == ConstPlayer.NON_FUSION) {
                pl.pet.fusion(true);
            } else {
                pl.pet.unFusion();
            }
        }
    }

    private void openCapsuleUI(Player pl) {
        pl.idMark.setTypeChangeMap(ConstMap.CHANGE_CAPSULE);
        ChangeMapService.gI().openChangeMapTab(pl);
    }

    public void choseMapCapsule(Player pl, int index) {

        if (pl.idNRNM != -1) {
            Service.gI().sendThongBao(pl, "Không thể mang ngọc rồng này lên Phi thuyền");
            Service.gI().hideWaitDialog(pl);
            return;
        }

        int zoneId = -1;
        if (index > pl.mapCapsule.size() - 1 || index < 0) {
            Service.gI().sendThongBao(pl, "Không thể thực hiện");
            Service.gI().hideWaitDialog(pl);
            return;
        }
        Zone zoneChose = pl.mapCapsule.get(index);
        //Kiểm tra số lượng người trong khu

        if (zoneChose.getNumOfPlayers() > 25
                || MapService.gI().isMapDoanhTrai(zoneChose.map.mapId)
                || MapService.gI().isMapMaBu(zoneChose.map.mapId)
                || MapService.gI().isMapHuyDiet(zoneChose.map.mapId)) {
            Service.gI().sendThongBao(pl, "Hiện tại không thể vào được khu!");
            return;
        }
        if (index != 0 || zoneChose.map.mapId == 21
                || zoneChose.map.mapId == 22
                || zoneChose.map.mapId == 23) {
            pl.mapBeforeCapsule = pl.zone;
        } else {
            zoneId = pl.mapBeforeCapsule != null ? pl.mapBeforeCapsule.zoneId : -1;
            pl.mapBeforeCapsule = null;
        }
        pl.changeMapVIP = true;
        ChangeMapService.gI().changeMapBySpaceShip(pl, pl.mapCapsule.get(index).map.mapId, zoneId, -1);
    }

    public void eatPea(Player player) {
        if (!Util.canDoWithTime(player.lastTimeEatPea, 1000)) {
            return;
        }
        player.lastTimeEatPea = System.currentTimeMillis();
        Item pea = null;
        for (Item item : player.inventory.itemsBag) {
            if (item.isNotNullItem() && item.template.type == 6) {
                pea = item;
                break;
            }
        }
        if (pea != null) {
            int hpKiHoiPhuc = 0;
            int lvPea = Integer.parseInt(pea.template.name.substring(13));
            for (Item.ItemOption io : pea.itemOptions) {
                if (io.optionTemplate.id == 2) {
                    hpKiHoiPhuc = io.param * 1000;
                    break;
                }
                if (io.optionTemplate.id == 48) {
                    hpKiHoiPhuc = io.param;
                    break;
                }
            }
            player.nPoint.setHp(player.nPoint.hp + hpKiHoiPhuc);
            player.nPoint.setMp(player.nPoint.mp + hpKiHoiPhuc);
            PlayerService.gI().sendInfoHpMp(player);
            Service.gI().sendInfoPlayerEatPea(player);
            if (player.pet != null && player.zone.equals(player.pet.zone) && !player.pet.isDie()) {
                int statima = 100 * lvPea;
                player.pet.nPoint.stamina += statima;
                if (player.pet.nPoint.stamina > player.pet.nPoint.maxStamina) {
                    player.pet.nPoint.stamina = player.pet.nPoint.maxStamina;
                }
                player.pet.nPoint.setHp(player.pet.nPoint.hp + hpKiHoiPhuc);
                player.pet.nPoint.setMp(player.pet.nPoint.mp + hpKiHoiPhuc);
                Service.gI().sendInfoPlayerEatPea(player.pet);
                Service.gI().chatJustForMe(player, player.pet, "Cám ơn sư phụ");
            }

            InventoryService.gI().subQuantityItemsBag(player, pea, 1);
            InventoryService.gI().sendItemBags(player);
        }
    }

        private void changePetSkill5Random(Player pl, Item item) {
            if (pl == null || item == null || item.template == null) {
                return;
            }
            if (pl.pet == null) {
                Service.gI().sendThongBao(pl, "Ngươi làm gì có đệ tử?");
                return;
            }

            Pet pet = pl.pet;
            if (pet.playerSkill == null || pet.playerSkill.skills == null) {
                Service.gI().sendThongBao(pl, "Đệ tử chưa mở chiêu");
                return;
            }

            if (pet.nPoint == null || pet.nPoint.power < 60_000_000_000L) {
                Service.gI().sendThongBao(pl, "Đệ chưa mở chiêu 5");
                return;
            }

            while (pet.playerSkill.skills.size() <= 4) {
                pet.playerSkill.skills.add(SkillUtil.createEmptySkill());
            }

            Skill oldSkill = pet.playerSkill.skills.get(4);
            if (oldSkill == null || oldSkill.skillId == -1 || oldSkill.template == null) {
                Service.gI().sendThongBao(pl, "Đệ chưa mở chiêu 5");
                return;
            }

            int oldSkillId = oldSkill.template.id;

            byte[] skillIds = new byte[]{
                Skill.SUPER_KAME,
                Skill.LIEN_HOAN_CHUONG,
                Skill.MA_PHONG_BA
            };

            byte newSkillId = skillIds[Util.nextInt(0, skillIds.length - 1)];

            // Dùng item 1850 sẽ random lại chiêu 5 và luôn reset về cấp 1
            Skill newSkill = SkillUtil.createSkill(newSkillId, 1);
            if (newSkill == null) {
                Service.gI().sendThongBao(pl, "Không thể đổi chiêu 5 cho đệ tử");
                return;
            }

            pet.playerSkill.skills.set(4, newSkill);

            if (pet.playerSkill.skillSelect != null
                    && pet.playerSkill.skillSelect.template != null
                    && pet.playerSkill.skillSelect.template.id == oldSkillId) {
                pet.playerSkill.skillSelect = newSkill;
            }

            InventoryService.gI().subQuantityItemsBag(pl, item, 1);
            InventoryService.gI().sendItemBags(pl);
            Service.gI().showInfoPet(pl);
            Service.gI().sendThongBao(pl, "Đổi chiêu 5 đệ tử thành " + getPetUltimateSkillName(newSkillId) + " cấp 1 thành công!");
        }

    private boolean isPetUltimateSkill(int skillId) {
        return skillId == Skill.SUPER_KAME || skillId == Skill.LIEN_HOAN_CHUONG || skillId == Skill.MA_PHONG_BA;
    }

    private String getPetUltimateSkillName(int skillId) {
        switch (skillId) {
            case Skill.SUPER_KAME:
                return "Super Kamejoko";
            case Skill.LIEN_HOAN_CHUONG:
                return "Ca Đíc Liên Hoàn Chưởng";
            case Skill.MA_PHONG_BA:
                return "Ma Phong Ba";
            default:
                return "chiêu 5";
        }
    }

        private void upSkillPet(Player pl, Item item) {
        if (pl.pet == null) {
            Service.gI().sendThongBao(pl, "Ngươi làm gì có đệ tử?");
            return;
        }
        if (pl.pet.playerSkill == null || pl.pet.playerSkill.skills == null) {
            Service.gI().sendThongBao(pl, "Đệ tử chưa mở chiêu");
            return;
        }
        try {
            int skillIndex;
            String skillName;

            switch (item.template.id) {
                case 402: //skill 1
                    skillIndex = 0;
                    skillName = "chiêu 1";
                    break;
                case 403: //skill 2
                    skillIndex = 1;
                    skillName = "chiêu 2";
                    break;
                case 404: //skill 3
                    skillIndex = 2;
                    skillName = "chiêu 3";
                    break;
                case 759: //skill 4
                    skillIndex = 3;
                    skillName = "chiêu 4";
                    break;
                case 1846: //skill 5
                    skillIndex = 4;
                    skillName = "chiêu 5";
                    break;
                default:
                    return;
            }

            if (item.template.id == 1846 && pl.pet.nPoint.power < 60_000_000_000L) {
                Service.gI().sendThongBao(pl, "Đệ chưa mở chiêu");
                return;
            }

            if (pl.pet.playerSkill.skills.size() <= skillIndex
                    || pl.pet.playerSkill.skills.get(skillIndex) == null
                    || pl.pet.playerSkill.skills.get(skillIndex).skillId == -1
                    || pl.pet.playerSkill.skills.get(skillIndex).template == null) {
                Service.gI().sendThongBao(pl, item.template.id == 1846 ? "Đệ chưa mở chiêu" : "Đệ tử chưa mở " + skillName);
                return;
            }

            if (pl.pet.playerSkill.skills.get(skillIndex).point >= 7) {
                Service.gI().sendThongBao(pl, "Đã đạt cấp tối đa");
                return;
            }

            if (SkillUtil.upSkillPet(pl.pet.playerSkill.skills, skillIndex)) {
                Service.gI().chatJustForMe(pl, pl.pet, "Cám ơn sư phụ");
                InventoryService.gI().subQuantityItemsBag(pl, item, 1);
                Service.gI().showInfoPet(pl);
            } else {
                Service.gI().sendThongBao(pl, "Không thể thực hiện");
            }
        } catch (Exception e) {
            Service.gI().sendThongBao(pl, "Không thể thực hiện");
        }
    }

        public void OpenHopThanlinh(Player player, int itemUseiD) {
        // Mở menu chọn hành tinh khi dùng Hộp (1537/1775: đồ thần linh | 1501: set khởi đầu)
        Item itemused = InventoryService.gI().findItemBag(player, itemUseiD);
        if (itemused == null || itemused.quantity < 1) {
            Service.gI().sendThongBao(player, "Bạn không có vật phẩm cần dùng!");
            return;
        }

        // Luôn trả về 1 set 5 món -> cần đủ ô trống
        final int setSize = 5;
        int empty = InventoryService.gI().getCountEmptyBag(player);
        // Nếu hộp còn stack (quantity > 1) thì trừ xong vẫn còn slot hộp => cần đủ 5 ô trống
        // Nếu quantity == 1 thì trừ xong sẽ trống thêm 1 slot => chỉ cần 4 ô trống
        int needEmpty = (itemused.quantity > 1) ? setSize : (setSize - 1);
        if (empty < needEmpty) {
            Service.gI().sendThongBao(player, "Hành trang không đủ ô trống (cần " + needEmpty + " ô trống) để nhận đủ set.");
            return;
        }

        // Lưu lại id hộp để confirm menu lấy đúng item
        if (player.idMark != null) {
            player.idMark.tempId = itemUseiD;
        }

String textMenu = (itemUseiD == 1501)
        ? "Bạn muốn nhận SET ĐỒ KHỞI ĐẦU của hành tinh nào?\n(Nhận đủ 5 món)"
        : "Bạn muốn nhận SET ĐỒ THẦN LINH của hành tinh nào?\n(Nhận đủ 5 món)";

NpcService.gI().createMenuConMeo(player, ConstNpc.MENU_OPEN_HOP_THANLINH, -1,
        textMenu,
        "Trái Đất", "Namec", "Xayda", "Hủy");
    }
        // =============================================================
// ✅ FIX: Hộp 1775 tách riêng với 1537
// - Chỉ mở ra 1 món
// - Random hành tinh (Trái Đất / Namec / Xayda)
// - Gắn option 30 param 0 (không giao dịch)
// - Hộp 1537/1501 giữ nguyên cơ chế chọn hành tinh & nhận đủ set
// =============================================================
public void OpenHopThanLinh1775(Player player) {
    final int boxItemId = 1775;
    Item box = InventoryService.gI().findItemBag(player, boxItemId);
    if (box == null || box.quantity < 1) {
        Service.gI().sendThongBao(player, "Bạn không có vật phẩm cần dùng!");
        return;
    }

    int selectPlanet = Util.nextInt(0, 2);
    final int[] setTraiDatThanLinh = {555, 556, 562, 563, 561};
    final int[] setNamecThanLinh = {557, 558, 564, 565, 561};
    final int[] setXaydaThanLinh = {559, 560, 566, 567, 561};

    int[] set;
    switch (selectPlanet) {
        case 0 -> set = setTraiDatThanLinh;
        case 1 -> set = setNamecThanLinh;
        case 2 -> set = setXaydaThanLinh;
        default -> { return; }
    }

    int itemId = set[Util.nextInt(0, set.length - 1)];
    Item reward = ItemService.gI().createNewItem((short) itemId);
    RewardService.gI().initChiSoItem(reward);
    upsertItemOption(reward, 30, 0);

    grantSingleRewardFromBagItem(player, box, reward, "Bạn nhận được " + reward.template.name + " (Không giao dịch)");
}

    /**
     * selectPlanet: 0=Trái Đất, 1=Namec, 2=Xayda
     * boxItemId: id item hộp trong hành trang (1537/1775 hoặc 1501)
     */
    public void openHopThanLinhByPlanet(Player player, int boxItemId, int selectPlanet) {
        if (player == null || player.inventory == null) {
            return;
        }

        final int[] setTraiDatThanLinh = {555, 556, 562, 563, 561};
        final int[] setNamecThanLinh = {557, 558, 564, 565, 561};
        final int[] setXaydaThanLinh = {559, 560, 566, 567, 561};

        final int[] setTraiDatKhoiDau = {0, 6, 21, 27, 12};
        final int[] setNamecKhoiDau = {1, 7, 22, 28, 12};
        final int[] setXaydaKhoiDau = {2, 8, 23, 29, 12};

        boolean isBoxKhoiDau = (boxItemId == 1501);

        int[] set;
        String planetName;
        switch (selectPlanet) {
            case 0 -> {
                set = isBoxKhoiDau ? setTraiDatKhoiDau : setTraiDatThanLinh;
                planetName = "Trái Đất";
            }
            case 1 -> {
                set = isBoxKhoiDau ? setNamecKhoiDau : setNamecThanLinh;
                planetName = "Namec";
            }
            case 2 -> {
                set = isBoxKhoiDau ? setXaydaKhoiDau : setXaydaThanLinh;
                planetName = "Xayda";
            }
            default -> {
                return;
            }
        }

        Item box = InventoryService.gI().findItemBag(player, boxItemId);
        if (box == null || box.quantity < 1) {
            Service.gI().sendThongBao(player, "Bạn không có hộp để mở!");
            return;
        }

        List<Item> rewards = new ArrayList<>();
        for (int itemId : set) {
            Item reward = ItemService.gI().createNewItem((short) itemId);
            if (isBoxKhoiDau) {
                upsertItemOption(reward, 107, 3);
            } else {
                RewardService.gI().initChiSoItem(reward);
            }
            rewards.add(reward);
        }

        String message = isBoxKhoiDau
                ? "Bạn đã nhận SET ĐỒ KHỞI ĐẦU (" + planetName + ") + Option 107:30 cho từng món!"
                : "Bạn đã nhận SET ĐỒ THẦN LINH (" + planetName + ") đủ 5 món!";
        grantRewardsFromBagItem(player, box, 1, rewards, message);
    }

    private void upsertItemOption(Item item, int optionId, int param) {
        if (item == null) {
            return;
        }
        if (item.itemOptions == null) {
            item.itemOptions = new ArrayList<>();
        }
        for (ItemOption io : item.itemOptions) {
            if (io != null && io.optionTemplate != null && io.optionTemplate.id == optionId) {
                io.param = param;
                return;
            }
        }
        // Chỉ thêm 1 lần nếu option chưa tồn tại, tránh duplicate chỉ số trên item thưởng.
        item.itemOptions.add(new ItemOption(optionId, param));
    }

    private boolean grantSingleRewardFromBagItem(Player player, Item itemUsed, Item reward, String successMessage) {
        List<Item> rewards = new ArrayList<>();
        rewards.add(reward);
        return grantRewardsFromBagItem(player, itemUsed, 1, rewards, successMessage);
    }

    private boolean grantRewardsFromBagItem(Player player, Item itemUsed, int consumeQuantity, List<Item> rewards, String successMessage) {
        if (player == null || player.inventory == null || itemUsed == null || !itemUsed.isNotNullItem()
                || consumeQuantity <= 0 || itemUsed.quantity < consumeQuantity || rewards == null || rewards.isEmpty()) {
            Service.gI().sendThongBao(player, "Bạn không có vật phẩm cần dùng!");
            return false;
        }
        synchronized (player.inventory.itemsBag) {
            if (!canAddRewardsAfterConsume(player, itemUsed, consumeQuantity, rewards)) {
                Service.gI().sendThongBao(player, "Hành trang không đủ chỗ trống để nhận vật phẩm.");
                return false;
            }
            InventoryService.gI().subQuantityItemsBag(player, itemUsed, consumeQuantity);
            for (Item reward : rewards) {
                if (reward == null || reward.template == null || reward.quantity <= 0
                        || !InventoryService.gI().addItemBag(player, reward)) {
                    Service.gI().sendThongBao(player, "Không thể nhận vật phẩm, vui lòng thử lại.");
                    InventoryService.gI().sendItemBags(player);
                    return false;
                }
            }
        }
        InventoryService.gI().sendItemBags(player);
        if (successMessage != null && !successMessage.isEmpty()) {
            Service.gI().sendThongBao(player, successMessage);
        }
        return true;
    }

    private boolean canAddRewardsAfterConsume(Player player, Item itemUsed, int consumeQuantity, List<Item> rewards) {
        int index = getBagIndexByReference(player, itemUsed);
        if (index < 0) {
            return false;
        }
        List<Item> previewBag = InventoryService.gI().copyItemsBag(player);
        Item previewUsed = previewBag.get(index);
        if (previewUsed == null || !previewUsed.isNotNullItem() || previewUsed.quantity < consumeQuantity) {
            return false;
        }
        previewUsed.quantity -= consumeQuantity;
        if (previewUsed.quantity <= 0) {
            previewBag.set(index, ItemService.gI().createItemNull());
        }
        for (Item reward : rewards) {
            if (reward == null || reward.template == null || reward.quantity <= 0) {
                return false;
            }
            if (reward.template.type == 9) {
                if (player.inventory.gold + (long) reward.quantity > Inventory.LIMIT_GOLD) {
                    return false;
                }
                continue;
            }
            if (!InventoryService.gI().addItemList(previewBag, ItemService.gI().copyItem(reward))) {
                return false;
            }
        }
        return true;
    }

    private int getBagIndexByReference(Player player, Item item) {
        if (player == null || player.inventory == null || player.inventory.itemsBag == null || item == null) {
            return -1;
        }
        for (int i = 0; i < player.inventory.itemsBag.size(); i++) {
            if (player.inventory.itemsBag.get(i) == item) {
                return i;
            }
        }
        return -1;
    }

    private boolean grantSingleRewardFromTwoBagItems(Player player, Item itemUsed1, int consumeQuantity1,
            Item itemUsed2, int consumeQuantity2, Item reward, String successMessage) {
        if (player == null || player.inventory == null || itemUsed1 == null || itemUsed2 == null
                || !itemUsed1.isNotNullItem() || !itemUsed2.isNotNullItem()
                || consumeQuantity1 <= 0 || consumeQuantity2 <= 0
                || itemUsed1.quantity < consumeQuantity1 || itemUsed2.quantity < consumeQuantity2
                || reward == null || reward.template == null || reward.quantity <= 0) {
            Service.gI().sendThongBao(player, "Bạn không có đủ vật phẩm cần dùng!");
            return false;
        }
        synchronized (player.inventory.itemsBag) {
            int index1 = getBagIndexByReference(player, itemUsed1);
            int index2 = getBagIndexByReference(player, itemUsed2);
            if (index1 < 0 || index2 < 0) {
                Service.gI().sendThongBao(player, "Bạn không có đủ vật phẩm cần dùng!");
                return false;
            }
            List<Item> previewBag = InventoryService.gI().copyItemsBag(player);
            Item preview1 = previewBag.get(index1);
            Item preview2 = previewBag.get(index2);
            if (preview1 == null || preview2 == null || !preview1.isNotNullItem() || !preview2.isNotNullItem()) {
                Service.gI().sendThongBao(player, "Bạn không có đủ vật phẩm cần dùng!");
                return false;
            }
            if (index1 == index2) {
                int totalConsume = consumeQuantity1 + consumeQuantity2;
                if (preview1.quantity < totalConsume) {
                    Service.gI().sendThongBao(player, "Bạn không có đủ vật phẩm cần dùng!");
                    return false;
                }
                preview1.quantity -= totalConsume;
                if (preview1.quantity <= 0) {
                    previewBag.set(index1, ItemService.gI().createItemNull());
                }
            } else {
                if (preview1.quantity < consumeQuantity1 || preview2.quantity < consumeQuantity2) {
                    Service.gI().sendThongBao(player, "Bạn không có đủ vật phẩm cần dùng!");
                    return false;
                }
                preview1.quantity -= consumeQuantity1;
                preview2.quantity -= consumeQuantity2;
                if (preview1.quantity <= 0) {
                    previewBag.set(index1, ItemService.gI().createItemNull());
                }
                if (preview2.quantity <= 0) {
                    previewBag.set(index2, ItemService.gI().createItemNull());
                }
            }
            if (!InventoryService.gI().addItemList(previewBag, ItemService.gI().copyItem(reward))) {
                Service.gI().sendThongBao(player, "Hành trang không đủ chỗ trống để nhận vật phẩm.");
                return false;
            }
            if (index1 == index2) {
                InventoryService.gI().subQuantityItemsBag(player, itemUsed1, consumeQuantity1 + consumeQuantity2);
            } else {
                InventoryService.gI().subQuantityItemsBag(player, itemUsed1, consumeQuantity1);
                InventoryService.gI().subQuantityItemsBag(player, itemUsed2, consumeQuantity2);
            }
            if (!InventoryService.gI().addItemBag(player, reward)) {
                Service.gI().sendThongBao(player, "Không thể nhận vật phẩm, vui lòng thử lại.");
                InventoryService.gI().sendItemBags(player);
                return false;
            }
        }
        InventoryService.gI().sendItemBags(player);
        if (successMessage != null && !successMessage.isEmpty()) {
            Service.gI().sendThongBao(player, successMessage);
        }
        return true;
    }

public void OpenHopQuaThuong(Player player, int itemUseiD) {
        Item itemused = InventoryService.gI().findItemBag(player, itemUseiD);
        if (itemused == null || itemused.quantity < 1) {
            Service.gI().sendThongBao(player, "Bạn không có vật phẩm cần dùng!");
            return;
        }
        int[] itemIds = {1772, 1773};
        short randomItemId = (short) itemIds[(int) (Math.random() * itemIds.length)];

        Item newItem = ItemService.gI().createNewItem(randomItemId);
        RewardService.gI().initChiSoItem(newItem);
        newItem.itemOptions.add(new ItemOption(50, 10));
        newItem.itemOptions.add(new ItemOption(77, 10));
        newItem.itemOptions.add(new ItemOption(103, 10));
        newItem.itemOptions.add(new ItemOption(14, 10));
        newItem.itemOptions.add(new ItemOption(93, ((int) (Math.random() * 100)) < 0.5 ? 0 : 3));

        grantSingleRewardFromBagItem(player, itemused, newItem, "Bạn đã nhận được item ngẫu nhiên");
    }

    public void OpenTrungRongNhi(Player player, int itemUseiD) {
        Item itemused = InventoryService.gI().findItemBag(player, itemUseiD);
        if (itemused == null || itemused.quantity < 1) {
            Service.gI().sendThongBao(player, "Bạn không có vật phẩm cần dùng!");
            return;
        }

        int[] itemIds = {1765, 1766, 1767, 1768, 1769, 1770, 1771};
        short randomItemId = (short) itemIds[(int) (Math.random() * itemIds.length)];

        Item newItem = ItemService.gI().createNewItem(randomItemId);
        RewardService.gI().initChiSoItem(newItem);
        newItem.itemOptions.add(new ItemOption(50, randomInRange(10, 18)));
        newItem.itemOptions.add(new ItemOption(5, randomInRange(5, 10)));
        newItem.itemOptions.add(new ItemOption(14, randomInRange(5, 10)));
        newItem.itemOptions.add(new ItemOption(30, randomInRange(0, 1)));
        newItem.itemOptions.add(new ItemOption(93, Math.random() < 0.5 ? 0 : 15));

        grantSingleRewardFromBagItem(player, itemused, newItem, "Bạn đã nhận được vật phẩm ngẫu nhiên!");
    }

    private int randomInRange(int min, int max) {
        return min + (int) (Math.random() * (max - min + 1));
}

    public void OpenHopQuaVip(Player player, int itemUseiD) {
        Item itemused = InventoryService.gI().findItemBag(player, itemUseiD);
        if (itemused == null || itemused.quantity < 1) {
            Service.gI().sendThongBao(player, "Bạn không có vật phẩm cần dùng!");
            return;
        }
        int[] itemIds = {1761, 1731, 1732};
        short randomItemId = (short) itemIds[(int) (Math.random() * itemIds.length)];

        Item newItem = ItemService.gI().createNewItem(randomItemId);
        RewardService.gI().initChiSoItem(newItem);
        newItem.itemOptions.add(new ItemOption(50, 25));
        newItem.itemOptions.add(new ItemOption(77, 25));
        newItem.itemOptions.add(new ItemOption(103, 25));
        newItem.itemOptions.add(new ItemOption(236, 10));
        newItem.itemOptions.add(new ItemOption(93, ((int) (Math.random() * 100)) < 0.5 ? 0 : 3));

        grantSingleRewardFromBagItem(player, itemused, newItem, "Bạn đã nhận được item ngẫu nhiên");
    }

    public void OpenHopQuaGokuDay(Player player, int itemUseiD) {
        Item itemused = InventoryService.gI().findItemBag(player, itemUseiD);
        if (itemused == null || itemused.quantity < 1) {
            Service.gI().sendThongBao(player, "Bạn không có vật phẩm cần dùng!");
            return;
        }
        int[] itemIds = {1588, 1589, 1595, 1587, 1593, 1590};
        short randomItemId = (short) itemIds[(int) (Math.random() * itemIds.length)];

        Item newItem = ItemService.gI().createNewItem(randomItemId);
        RewardService.gI().initChiSoItem(newItem);
        newItem.itemOptions.add(new ItemOption(50, 25));
        newItem.itemOptions.add(new ItemOption(77, 25));
        newItem.itemOptions.add(new ItemOption(103, 25));
        newItem.itemOptions.add(new ItemOption(210, 4));
        newItem.itemOptions.add(new ItemOption(93, ((int) (Math.random() * 100)) < 0.5 ? 0 : 3));

        grantSingleRewardFromBagItem(player, itemused, newItem, "Bạn đã nhận được item ngẫu nhiên");
    }

    public void OpenHopQuaGokuDayVangNgoc(Player player, int itemUseiD) {
        Item itemused = InventoryService.gI().findItemBag(player, itemUseiD);
        if (itemused == null || itemused.quantity < 1) {
            Service.gI().sendThongBao(player, "Bạn không có vật phẩm cần dùng!");
            return;
        }
        int[] itemIds = {1588, 1589, 1595, 1587, 1593, 1590};
        short randomItemId = (short) itemIds[(int) (Math.random() * itemIds.length)];

        Item newItem = ItemService.gI().createNewItem(randomItemId);
        RewardService.gI().initChiSoItem(newItem);
        newItem.itemOptions.add(new ItemOption(50, 20));
        newItem.itemOptions.add(new ItemOption(77, 20));
        newItem.itemOptions.add(new ItemOption(103, 20));
        newItem.itemOptions.add(new ItemOption(210, 2));
        newItem.itemOptions.add(new ItemOption(93, ((int) (Math.random() * 100)) < 0.5 ? 0 : 3));

        grantSingleRewardFromBagItem(player, itemused, newItem, "Bạn đã nhận được item ngẫu nhiên");
    }

    public void OpenHopQuaGokuDayVip(Player player, int itemUseId) {
        Item itemUsed = InventoryService.gI().findItemBag(player, itemUseId);
        if (itemUsed == null || itemUsed.quantity < 1) {
            Service.gI().sendThongBao(player, "Bạn không có vật phẩm cần sử dụng.");
            return;
        }
        int[] itemIds = {1588, 1589, 1595, 1587, 1593, 1590};
        short randomItemId = (short) itemIds[Util.nextInt(0, itemIds.length - 1)];

        Item newItem = ItemService.gI().createNewItem(randomItemId);
        RewardService.gI().initChiSoItem(newItem);
        newItem.itemOptions.add(new ItemOption(50, 27));
        newItem.itemOptions.add(new ItemOption(77, 27));
        newItem.itemOptions.add(new ItemOption(103, 27));
        newItem.itemOptions.add(new ItemOption(210, 4));
        newItem.itemOptions.add(new ItemOption(93, Util.nextInt(0, 30) < 50 ? 0 : 3));

        grantSingleRewardFromBagItem(player, itemUsed, newItem, "Bạn đã nhận được " + newItem.template.name + "!");
    }

    public void OpenHopQuaCadic(Player player, int itemUseiD) {
        Item itemused = InventoryService.gI().findItemBag(player, itemUseiD);
        if (itemused == null || itemused.quantity < 1) {
            Service.gI().sendThongBao(player, "Bạn không có vật phẩm cần dùng!");
            return;
        }
        int[] itemIds = {1741, 1742, 1743, 1744, 1745, 1746};
        short randomItemId = (short) itemIds[(int) (Math.random() * itemIds.length)];

        Item newItem = ItemService.gI().createNewItem(randomItemId);
        RewardService.gI().initChiSoItem(newItem);
        newItem.itemOptions.add(new ItemOption(50, 27));
        newItem.itemOptions.add(new ItemOption(77, 27));
        newItem.itemOptions.add(new ItemOption(103, 27));
        newItem.itemOptions.add(new ItemOption(210, 4));
        newItem.itemOptions.add(new ItemOption(93, ((int) (Math.random() * 100)) < 0.5 ? 0 : 3));

        grantSingleRewardFromBagItem(player, itemused, newItem, "Bạn đã nhận được item ngẫu nhiên");
    }

    private void ItemManhGiay(Player pl, Item item) {
        if (pl.winSTT && !Util.isAfterMidnight(pl.lastTimeWinSTT)) {
            Service.gI().sendThongBao(pl, "Hãy gặp thần mèo Karin để sử dụng");
            return;
        } else if (pl.winSTT && Util.isAfterMidnight(pl.lastTimeWinSTT)) {
            pl.winSTT = false;
            pl.callBossPocolo = false;
            pl.zoneSieuThanhThuy = null;
        }
        NpcService.gI().createMenuConMeo(pl, item.template.id, 564, "Đây chính là dấu hiệu riêng của...\nĐại Ma Vương Pôcôlô\nĐó là một tên quỷ dữ đội lốt người, một kẻ đại gian ác\ncó sức mạnh vô địch và lòng tham không đáy...\nĐối phó với hắn không phải dễ\nCon có chắc chắn muốn tìm hắn không?", "Đồng ý", "Từ chối");
    }

    private void BinhNuocChoXinbato(Player pl, Item item) {
        if (pl == null || item == null || !item.isNotNullItem()) {
            return;
        }
        if (pl.zone == null || pl.zone.map == null || (pl.zone.map.mapId != 5 && pl.zone.map.mapId != 13)) {
            Service.gI().sendThongBao(pl, "Chỉ có thể tìm nước cho Xinbatô ở đảo Kame hoặc đảo Guru");
            return;
        }
        BadgesTaskService.updateCountBagesTask(pl, ConstTaskBadges.NUOC_ANH_BAO, 1);
        InventoryService.gI().subQuantityItemsBag(pl, item, 1);
        InventoryService.gI().sendItemBags(pl);
        Service.gI().sendThongBao(pl, "Bạn đã hoàn thành 1 lần nhiệm vụ tìm nước cho Xinbatô");
    }

    private void XuongCho(Player pl, Item item) {
        List<Player> bosses = pl.zone.getBosses();
        boolean checkSoi = false;

        synchronized (bosses) {
            for (Player bossPlayer : bosses) {
                if (bossPlayer.id == BossID.SOI_HEC_QUYN && !pl.isDie()) {
                    checkSoi = true;
                }
            }
        }

        if (!checkSoi) {
            Service.gI().sendThongBao(pl, "Không tìm thấy Sói hẹc quyn");
            return;
        }

        synchronized (bosses) {
            for (Player bossPlayer : bosses) {
                if (bossPlayer.id == BossID.SOI_HEC_QUYN) {
                    Boss soihecQuyn = (Boss) bossPlayer;
                    if (soihecQuyn != null) {
                        if (((SoiHecQuyn) soihecQuyn).KiemTraNhatXuong()) {
                            Service.gI().sendThongBao(pl, "Sói đã no rồi");
                            continue;
                        } else {
                            ((SoiHecQuyn) soihecQuyn).NhatXuong();
                            Service.gI().chat(soihecQuyn, "Ê, Cục xương ngon quá");
                        }

                        ItemMap itemMap = null;
                        int x = pl.location.x;
                        if (x < 0 || x >= pl.zone.map.mapWidth) {
                            return;
                        }
                        int y = pl.zone.map.yPhysicInTop(x, pl.location.y - 24);
                        itemMap = new ItemMap(pl.zone, 460, 1, x, y, pl.id);
                        BadgesTaskService.updateCountBagesTask(pl, ConstTaskBadges.KE_THAO_TUNG_SOI, 1);
                        itemMap.isPickedUp = true;
                        itemMap.createTime -= 23000;
                        if (itemMap != null) {
                            Service.gI().dropItemMap(pl.zone, itemMap);
                        }

                        InventoryService.gI().subQuantityItemsBag(pl, item, 1);
                        InventoryService.gI().sendItemBags(pl);

                        if (Util.nextInt(4) < 3) { // 75% cơ hội
                            int rand = Util.nextInt(0, 6); // Random từ 0 đến 6
                            short idItem = (short) (rand + 441); // Item 441 + rand
                            Item it = ItemService.gI().createNewItem(idItem);
                            it.itemOptions.add(new Item.ItemOption(95 + rand, (rand == 3 || rand == 4) ? 3 : 5));

                            if (InventoryService.gI().getCountEmptyBag(pl) > 0) {
                                InventoryService.gI().addItemBag(pl, it);
                                Service.gI().sendThongBao(pl, "Bạn vừa nhận được " + it.template.name);
                            } else {
                                Service.gI().sendThongBao(pl, "Hành trang không đủ chỗ trống.");
                            }
                        } else {
                            short idItem = 459; // Item 459
                            Item it = ItemService.gI().createNewItem(idItem);
                            it.itemOptions.add(new Item.ItemOption(112, 80));
                            it.itemOptions.add(new Item.ItemOption(93, 90));
                            it.itemOptions.add(new Item.ItemOption(20, Util.nextInt(10000)));
                            if (InventoryService.gI().getCountEmptyBag(pl) > 0) {
                                InventoryService.gI().addItemBag(pl, it);
                                Service.gI().sendThongBao(pl, "Bạn vừa nhận được " + it.template.name);
                            } else {
                                Service.gI().sendThongBao(pl, "Hành trang không đủ chỗ trống.");
                            }
                        }

                        try {
                            Thread.sleep(5000);
                        } catch (Exception e) {
                            e.printStackTrace();
                        }

                        ItemMapService.gI().removeItemMapAndSendClient(itemMap);
                        ((SoiHecQuyn) soihecQuyn).leaveMapNew();
                    }

                }
            }

            InventoryService.gI().sendItemBags(pl);
        }

    }

    public void NoelItemBox(Player pl, Item item) {
        if (InventoryService.gI().getCountEmptyBag(pl) > 0) {
            int spl = Util.nextInt(441, 445);
            int dnc = Util.nextInt(381, 384);
            int nr = Util.nextInt(17, 20);
            int nrBang = Util.nextInt(925, 931);
            int mts = Util.nextInt(1066, 1070);

            if (Util.isTrue(5, 90)) {
                int ruby = Util.nextInt(10, 20);
                pl.inventory.gem += ruby;
                PlayerService.gI().sendInfoHpMpMoney(pl);
                InventoryService.gI().subQuantityItemsBag(pl, item, 1);
                InventoryService.gI().sendItemBags(pl);
                Service.gI().sendThongBao(pl, "Bạn nhận được " + ruby + "  Ngọc");
            } else {
                int[] temp = {spl, dnc, nr, nrBang, mts, 533, 380};
                byte index = (byte) Util.nextInt(0, temp.length - 1);
                short[] icon = new short[2];
                icon[0] = item.template.iconID;
                Item it = ItemService.gI().createNewItem((short) temp[index]);
                /*
                # Item Vặt
                 */
                if (temp[index] >= 441 && temp[index] <= 443) {// sao pha le
                    it.itemOptions.add(new ItemOption(temp[index] - 346, 5));
                    it.quantity = Util.nextInt(1, 5);
                } else if (temp[index] >= 444 && temp[index] <= 445) {
                    it.itemOptions.add(new ItemOption(temp[index] - 346, 3));
                    it.quantity = Util.nextInt(1, 5);
                } else if (temp[index] >= 381 && temp[index] <= 384) { // da nang cap
                    it.quantity = Util.nextInt(1, 5);
                } else if (temp[index] >= 1066 && temp[index] <= 1070) { // da nang cap
                    it.quantity = Util.nextInt(1, 5);

                    /*
                   # Item Cải Trang
                     */
                } else if (temp[index] >= 387 && temp[index] <= 393) { // mu noel do
                    it.itemOptions.add(new ItemOption(50, Util.nextInt(30, 40)));
                    it.itemOptions.add(new ItemOption(77, Util.nextInt(30, 40)));
                    it.itemOptions.add(new ItemOption(103, Util.nextInt(30, 40)));
                    it.itemOptions.add(new ItemOption(80, Util.nextInt(10, 20)));
                    it.itemOptions.add(new ItemOption(106, 0));
                    it.itemOptions.add(new ItemOption(93, Util.nextInt(1, 3)));
                    it.itemOptions.add(new ItemOption(199, 0));
                    /*
                    # Item Pet
                  # Nếu Muốn Random Item Thì:  } else if (temp[index] == 936 && temp[index] == 936) {
                     */
                } else if (temp[index] == 936) { // tuan loc
                    it.itemOptions.add(new ItemOption(50, Util.nextInt(5, 10)));
                    it.itemOptions.add(new ItemOption(77, Util.nextInt(5, 10)));
                    it.itemOptions.add(new ItemOption(103, Util.nextInt(5, 10)));
                    it.itemOptions.add(new ItemOption(93, Util.nextInt(3, 30)));
                    /*
                    # Item Flag
                    # Nếu Muốn Random Item Thì:  } else if (temp[index] == 822 && temp[index] == 822) {
                     */
                } else if (temp[index] == 822) { // cay thong noel
                    it.itemOptions.add(new ItemOption(50, Util.nextInt(10, 20)));
                    it.itemOptions.add(new ItemOption(77, Util.nextInt(10, 20)));
                    it.itemOptions.add(new ItemOption(103, Util.nextInt(10, 20)));
                    it.itemOptions.add(new ItemOption(93, Util.nextInt(3, 30)));
                    it.itemOptions.add(new ItemOption(30, 0));
                    it.itemOptions.add(new ItemOption(74, 0));
                    /*
                      # Item VanBay
                      # Nếu Muốn Random Item Thì:  } else if (temp[index] == 746 && temp[index] == 746) {
                     */
                } else if (temp[index] == 746) { // xe truot tuyet
                    it.itemOptions.add(new ItemOption(74, 0));
                    it.itemOptions.add(new ItemOption(30, 0));
                    if (Util.isTrue(99, 100)) {
                        it.itemOptions.add(new ItemOption(93, Util.nextInt(30, 360)));
                    }

                } else if (temp[index] == 821) {
                    it.itemOptions.add(new ItemOption(30, 0));
                } else {
                    it.itemOptions.add(new ItemOption(73, 0));
                }
                icon[1] = it.template.iconID;
                if (!grantSingleRewardFromBagItem(pl, item, it, null)) {
                    return;
                }
            }
        } else {
            Service.gI().sendThongBao(pl, "Hàng trang đã đầy");
        }
    }

    public void HopQuaChinhChu(Player pl, Item item) {
        if (InventoryService.gI().getCountEmptyBag(pl) > 0) {
            int tst = Util.nextInt(637, 642);
            int itc1 = Util.nextInt(1150, 1154);

            {
                int[] temp = {tst, itc1};
                byte index = (byte) Util.nextInt(0, temp.length - 1);
                short[] icon = new short[2];
                icon[0] = item.template.iconID;
                Item it = ItemService.gI().createNewItem((short) temp[index]);

                /*
                   # Item Cải Trang
                 */
                if (temp[index] == 1503 && temp[index] == 1504) { //oy tiu nun
                    it.itemOptions.add(new ItemOption(50, Util.nextInt(19, 25)));
                    it.itemOptions.add(new ItemOption(77, Util.nextInt(18, 25)));
                    it.itemOptions.add(new ItemOption(103, Util.nextInt(17, 25)));
                    it.itemOptions.add(new ItemOption(47, Util.nextInt(13, 12)));
                    it.itemOptions.add(new ItemOption(106, 0));
                    it.itemOptions.add(new ItemOption(93, Util.nextInt(1, 7)));

                } else if (temp[index] == 681) { // tuan loc
                    it.itemOptions.add(new ItemOption(50, Util.nextInt(19, 25)));
                    it.itemOptions.add(new ItemOption(77, Util.nextInt(18, 25)));
                    it.itemOptions.add(new ItemOption(103, Util.nextInt(17, 25)));
                    it.itemOptions.add(new ItemOption(47, Util.nextInt(13, 12)));
                    it.itemOptions.add(new ItemOption(106, 0));
                    it.itemOptions.add(new ItemOption(93, Util.nextInt(1, 7)));
                }
                icon[1] = it.template.iconID;
                if (!grantSingleRewardFromBagItem(pl, item, it, null)) {
                    return;
                }
            }
        } else {
            Service.gI().sendThongBao(pl, "Hàng trang đã đầy");
        }
    }

    public void HopQuaNheNhang(Player pl, Item item) {
        if (InventoryService.gI().getCountEmptyBag(pl) > 0) {
            int tst = Util.nextInt(381, 385);
            int itc1 = Util.nextInt(628, 636);

            {
                int[] temp = {tst, itc1};
                byte index = (byte) Util.nextInt(0, temp.length - 1);
                short[] icon = new short[2];
                icon[0] = item.template.iconID;
                Item it = ItemService.gI().createNewItem((short) temp[index]);

                /*
                   # Item Cải Trang
                 */
                if (temp[index] == 1503 && temp[index] == 1504) { //oy tiu nun
                    it.itemOptions.add(new ItemOption(50, Util.nextInt(19, 25)));
                    it.itemOptions.add(new ItemOption(77, Util.nextInt(18, 25)));
                    it.itemOptions.add(new ItemOption(103, Util.nextInt(17, 25)));
                    it.itemOptions.add(new ItemOption(47, Util.nextInt(13, 12)));
                    it.itemOptions.add(new ItemOption(106, 0));
                    it.itemOptions.add(new ItemOption(93, Util.nextInt(1, 7)));

                } else if (temp[index] == 681) { // tuan loc
                    it.itemOptions.add(new ItemOption(50, Util.nextInt(19, 25)));
                    it.itemOptions.add(new ItemOption(77, Util.nextInt(18, 25)));
                    it.itemOptions.add(new ItemOption(103, Util.nextInt(17, 25)));
                    it.itemOptions.add(new ItemOption(47, Util.nextInt(13, 12)));
                    it.itemOptions.add(new ItemOption(106, 0));
                    it.itemOptions.add(new ItemOption(93, Util.nextInt(1, 7)));
                }
                icon[1] = it.template.iconID;
                if (!grantSingleRewardFromBagItem(pl, item, it, null)) {
                    return;
                }
            }
        } else {
            Service.gI().sendThongBao(pl, "Hàng trang đã đầy");
        }
    }

    public void BlackGokuItemBoxEventNoel(Player pl, Item item) {
        if (InventoryService.gI().getCountEmptyBag(pl) > 0) {
            int hanhtinh = pl.gender;
            int[] caitrangdietquy = {1087, 1088, 1089, 1090, 1091}; // cải trang diệt wỹ

            int itemBlackGoku = Util.nextInt(0, 3) == 0 ? 746
                    : // 1/3%
                    Util.nextInt(0, 3) == 1 ? (hanhtinh == 0 ? 1155 : hanhtinh == 1 ? 1157 : 1156)
                    : // Cải trang Noel
                    Util.nextInt(0, 3) == 2 ? (hanhtinh == 0 ? 1018 : hanhtinh == 1 ? 1019 : 1020)
                    : // Cải trang Broly
                    caitrangdietquy[Util.nextInt(0, caitrangdietquy.length - 1)]; // Cải Trang Diệt Wỹ

            Item it = ItemService.gI().createNewItem((short) itemBlackGoku);
            if (itemBlackGoku == 746) { // Xe trượt tuyết
                if (Util.isTrue(1, 100)) { // 1% ra HSD vĩnh viễn
                    it.itemOptions.add(new ItemOption(73, 0)); // Option 73 với giá trị 0: HSD vĩnh viễn
                } else {
                    it.itemOptions.add(new ItemOption(93, Util.nextInt(7, 30))); // 99% ra HSD 7-30 ngày
                }
            } else if (itemBlackGoku == 1155 || itemBlackGoku == 1156 || itemBlackGoku == 1157
                    || itemBlackGoku == 1018 || itemBlackGoku == 1019 || itemBlackGoku == 1020) { // Cải trang Noel hoặc Broly
                it.itemOptions.add(new ItemOption(50, 23));
                it.itemOptions.add(new ItemOption(77, 23));
                it.itemOptions.add(new ItemOption(103, 23));
                if (Util.isTrue(95, 100)) {
                    it.itemOptions.add(new ItemOption(93, Util.nextInt(1, 3))); // 90% ra option 93
                } else {
                    it.itemOptions.add(new ItemOption(73, 0)); // 10% ra option 73
                }
            } else if (itemBlackGoku >= 1087 && itemBlackGoku <= 1191) { // Diệt Quỷ
                it.itemOptions.add(new ItemOption(50, 22));
                it.itemOptions.add(new ItemOption(77, 21));
                it.itemOptions.add(new ItemOption(103, 21));
                if (Util.isTrue(95, 100)) {
                    it.itemOptions.add(new ItemOption(93, Util.nextInt(1, 3))); // 90% ra HSD (1-3 ngày)
                } else {
                    it.itemOptions.add(new ItemOption(73, 0)); // 5% không ra HSD
                }
            }

            // Cập nhật túi đồ
            grantSingleRewardFromBagItem(pl, item, it, null);
        } else {
            Service.gI().sendThongBao(pl, "Hàng trang đã đầy");
        }
    }

    public void C5(Player pl, Item item) {
        if (InventoryService.gI().getCountEmptyBag(pl) > 0) {
            int[] itemList = {1087, 1088, 1089, 1090, 1091};

            int itemBlackGoku = itemList[Util.nextInt(0, itemList.length - 1)];
            Item it = ItemService.gI().createNewItem((short) itemBlackGoku);
            it.itemOptions.add(new ItemOption(50, Util.nextInt(1, 16))); //
            it.itemOptions.add(new ItemOption(77, Util.nextInt(1, 17))); // 
            it.itemOptions.add(new ItemOption(103, Util.nextInt(1, 15))); // 
            it.itemOptions.add(new ItemOption(95, Util.nextInt(1, 5))); //
            it.itemOptions.add(new ItemOption(96, Util.nextInt(1, 5))); // 

            int[] options = {94, 97, 108};
            int randomOption = options[Util.nextInt(0, options.length - 1)];
            it.itemOptions.add(new ItemOption(randomOption, Util.nextInt(3, 5)));
            if (Util.isTrue(98, 100)) {
                it.itemOptions.add(new ItemOption(93, 5));
            }
            // Cập nhật túi đồ
            grantSingleRewardFromBagItem(pl, item, it, null);
        } else {
            Service.gI().sendThongBao(pl, "Hàng trang đã đầy");
        }
    }

    public void C7(Player pl, Item item) {
        if (InventoryService.gI().getCountEmptyBag(pl) > 0) {
            int[] itemList = {1087, 1088, 1089, 1090, 1091};

            int itemBlackGoku = itemList[Util.nextInt(0, itemList.length - 1)];
            Item it = ItemService.gI().createNewItem((short) itemBlackGoku);
            it.itemOptions.add(new ItemOption(50, Util.nextInt(1, 16))); //
            it.itemOptions.add(new ItemOption(77, Util.nextInt(1, 17))); // 
            it.itemOptions.add(new ItemOption(103, Util.nextInt(1, 15))); // 
            it.itemOptions.add(new ItemOption(95, Util.nextInt(1, 5))); //
            it.itemOptions.add(new ItemOption(96, Util.nextInt(1, 5))); // 

            int[] options = {94, 97, 108};
            int randomOption = options[Util.nextInt(0, options.length - 1)];
            it.itemOptions.add(new ItemOption(randomOption, Util.nextInt(3, 5)));
            if (Util.isTrue(100, 100)) {
                it.itemOptions.add(new ItemOption(93, 7));
            }
            // Cập nhật túi đồ
            grantSingleRewardFromBagItem(pl, item, it, null);
        } else {
            Service.gI().sendThongBao(pl, "Hàng trang đã đầy");
        }
    }

    public void ChuLunBox(Player pl, Item item) {
        if (InventoryService.gI().getCountEmptyBag(pl) > 0) {
            // Mảng vật phẩm không giới hạn hành tinh
            int[] itemList = {1158, 1159, 1160, 1161, 1162, 1163, 1164};

            // Chọn ngẫu nhiên một vật phẩm từ danh sách itemList
            int itemBlackGoku = itemList[Util.nextInt(0, itemList.length - 1)];

            // Tạo vật phẩm mới
            Item it = ItemService.gI().createNewItem((short) itemBlackGoku);

            // Thêm các item options cố định
            it.itemOptions.add(new ItemOption(50, 11)); // Option 50 = 11
            it.itemOptions.add(new ItemOption(77, 13)); // Option 77 = 13
            it.itemOptions.add(new ItemOption(103, 13)); // Option 103 = 13        

            int[] options = {94, 97, 108}; // Mảng chứa các option
            int randomOption = options[Util.nextInt(0, options.length - 1)]; // Chọn ngẫu nhiên một option từ mảng
            it.itemOptions.add(new ItemOption(randomOption, Util.nextInt(3, 5))); // Thêm option ngẫu nhiên
            if (Util.isTrue(98, 100)) {
                it.itemOptions.add(new ItemOption(93, Util.nextInt(1, 3))); // 90% ra HSD (1-3 ngày)
            } else {
                it.itemOptions.add(new ItemOption(73, 0)); // 5% không ra HSD
            }
            grantSingleRewardFromBagItem(pl, item, it, null);
        } else {
            Service.gI().sendThongBao(pl, "Hàng trang đã đầy");
        }
    }

    public void NonNoelDo(Player pl, Item item) {
        if (InventoryService.gI().getCountEmptyBag(pl) > 0) {
            int hanhtinh = pl.gender;

            // Chỉ giữ lại cải trang Noel
            int itemBlackGoku = (hanhtinh == 0 ? 387 : hanhtinh == 1 ? 390 : 393);

            // Tạo vật phẩm
            Item it = ItemService.gI().createNewItem((short) itemBlackGoku);
            it.itemOptions.add(new ItemOption(50, Util.nextInt(10, 20)));
            it.itemOptions.add(new ItemOption(80, Util.nextInt(30, 50)));
            it.itemOptions.add(new ItemOption(103, Util.nextInt(10, 20)));
            it.itemOptions.add(new ItemOption(106, 1));

            // 95% ra HSD 1-3 ngày, 5% ra vĩnh viễn
            if (Util.isTrue(95, 100)) {
                it.itemOptions.add(new ItemOption(93, Util.nextInt(1, 3))); // 95% ra option 93
            } else {
                it.itemOptions.add(new ItemOption(73, 0)); // 5% ra option 73
            }
            // Cập nhật túi đồ
            grantSingleRewardFromBagItem(pl, item, it, null);
        } else {
            Service.gI().sendThongBao(pl, "Hàng trang đã đầy");
        }
    }

    private void CapsuleKichHoat(Player pl, Item item) {
        NpcService.gI().createMenuConMeo(pl, item.template.id, -1, "Hãy chọn một món quà", "Áo", "Quần", "Găng", "Giày", "Rada");
    }

    private void MapRiengTu(Player pl, Item item) {
        ChangeMapService.gI().changeMapBySpaceShip(pl, 164, -1, 870);
    }

    private void VeTangNgoc(Player pl, Item item) {
        NpcService.gI().createMenuConMeo(pl, 900, -1, "Nhập tên người chơi mà bạn muốn tặng ngọc", "Tặng", "Từ chối");
    }

    public void LoaTheGioi(Player pl, Item item) {
        NpcService.gI().createMenuConMeo(pl, 901, -1, "Nhập Nội Dung Muốn Chát", "Ok", "Từ chối");
    }

    public void TuiVang(Player pl, Item item) {
        long goldAdd = Util.nextInt(100000, 10000000);
        if (pl.inventory.gold + goldAdd > Inventory.LIMIT_GOLD) {
            Service.gI().sendThongBao(pl, "Vàng sau khi nhận vượt quá giới hạn");
            return;
        }
        Item it = ItemService.gI().createNewItem((short) 190);
        int randomValue = Util.nextInt(3, 333);
        it.itemOptions.add(new ItemOption(1, randomValue));
        if (grantSingleRewardFromBagItem(pl, item, it, null)) {
            pl.inventory.gold += goldAdd;
            PlayerService.gI().sendInfoHpMpMoney(pl);
            Service.gI().sendThongBao(pl, "Happy");
        }
    }

    private void ItemSieuThanThuy(Player pl, Item item) {
        long tnsm = 5_000_000;
        int n = 0;
        switch (item.template.id) {
            case ConstItem.BANH_TET: // bánh tét
                if (pl.itemTime.isUseBanhChung) {
                    Service.gI().sendThongBao(pl, "Chỉ có thể sử dụng cùng lúc 1 loại bánh");
                    return;
                }
                pl.itemTime.lastTimeUseBanhTet = System.currentTimeMillis();
                pl.itemTime.isUseBanhTet = true;
                Service.gI().point(pl);
                break;
            case ConstItem.BANH_CHUNG: // bánh chưng
                if (pl.itemTime.isUseBanhTet) {
                    Service.gI().sendThongBao(pl, "Chỉ có thể sử dụng cùng lúc 1 loại bánh");
                    return;
                }
                pl.itemTime.lastTimeUseBanhChung = System.currentTimeMillis();
                pl.itemTime.isUseBanhChung = true;
                Service.gI().point(pl);
                break;
            case 727:
                n = 2;
                break;
            case 728:
                n = 10;
                break;
        }
        InventoryService.gI().subQuantityItemsBag(pl, item, 1);
        InventoryService.gI().sendItemBags(pl);
        if (Util.isTrue(90, 100)) {
            Service.gI().sendThongBao(pl, "Bạn đã bị chết vì độc của thuốc tăng lực siêu thần thủy.");
            pl.setDie();
        } else {
            for (int i = 0; i < n; i++) {
                Service.gI().addSMTN(pl, (byte) 2, tnsm, true);
            }
        }
    }

    public void UseCard(Player pl, Item item) {
        RadarCard radarTemplate = RadarService.gI().RADAR_TEMPLATE.stream().filter(c -> c.Id == item.template.id).findFirst().orElse(null);
        if (radarTemplate == null) {
            return;
        }
        if (radarTemplate.Require != -1) {
            RadarCard radarRequireTemplate = RadarService.gI().RADAR_TEMPLATE.stream().filter(r -> r.Id == radarTemplate.Require).findFirst().orElse(null);
            if (radarRequireTemplate == null) {
                return;
            }
            Card cardRequire = pl.Cards.stream().filter(r -> r.Id == radarRequireTemplate.Id).findFirst().orElse(null);
            if (cardRequire == null || cardRequire.Level < radarTemplate.RequireLevel) {
                Service.gI().sendThongBao(pl, "Bạn cần sưu tầm " + radarRequireTemplate.Name + " ở cấp độ " + radarTemplate.RequireLevel + " mới có thể sử dụng thẻ này");
                return;
            }
        }
        Card card = pl.Cards.stream().filter(r -> r.Id == item.template.id).findFirst().orElse(null);
        if (card == null) {
            Card newCard = new Card(item.template.id, (byte) 1, radarTemplate.Max, (byte) -1, radarTemplate.Options);
            pl.Cards.add(newCard);
            RadarService.gI().RadarSetAmount(pl, newCard.Id, newCard.Amount, newCard.MaxAmount);
            RadarService.gI().RadarSetLevel(pl, newCard.Id, newCard.Level);
            InventoryService.gI().subQuantityItemsBag(pl, item, 1);
            InventoryService.gI().sendItemBags(pl);
        } else {
            if (card.Level >= 2) {
                Service.gI().sendThongBao(pl, "Thẻ này đã đạt cấp tối đa");
                return;
            }
            card.Amount++;
            if (card.Amount >= card.MaxAmount) {
                card.Amount = 0;
                if (card.Level == -1) {
                    card.Level = 1;
                } else {
                    card.Level++;
                }
                Service.gI().point(pl);
            }
            RadarService.gI().RadarSetAmount(pl, card.Id, card.Amount, card.MaxAmount);
            RadarService.gI().RadarSetLevel(pl, card.Id, card.Level);
            InventoryService.gI().subQuantityItemsBag(pl, item, 1);
            InventoryService.gI().sendItemBags(pl);
        }
    }

    private void RuongNgocRong(Player pl, Item item) {
        if (InventoryService.gI().getCountEmptyBag(pl) > 0) {
            // Số ngẫu nhiên từ 0 đến 100 để quyết định tỷ lệ
            int random = Util.nextInt(0, 100);

            int itemBlackGoku;

            // 85% xuất hiện item 20, 19, 18, 17
            if (random < 85) {
                int[] itemList = {20, 19, 18, 17};  // Các item có tỉ lệ xuất hiện 85%
                itemBlackGoku = itemList[Util.nextInt(0, itemList.length - 1)];
            } // 10% xuất hiện item 16
            else if (random < 95) {
                itemBlackGoku = 16;  // Item 16 có tỉ lệ 10%
            } // 5% xuất hiện item 14 hoặc 15
            else {
                itemBlackGoku = Util.nextInt(14, 15);  // Item 14 hoặc 15 có tỉ lệ 5%
            }

            // Tạo vật phẩm mới từ ID đã chọn
            Item it = ItemService.gI().createNewItem((short) itemBlackGoku);

            // Kiểm tra nếu người chơi có item 1561 (chìa khóa)
            Item item1561 = InventoryService.gI().findItem(pl.inventory.itemsBag, 1561);
            if (item1561 != null) {
                grantSingleRewardFromTwoBagItems(pl, item, 1, item1561, 1, it, "Bạn vừa nhận được " + it.template.name);
            } else {
                Service.gI().sendThongBao(pl, "Bạn không có chìa khoá vàng");
            }
        } else {
            Service.gI().sendThongBao(pl, "Hàng trang đã đầy");
        }
    }

}
