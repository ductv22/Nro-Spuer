package nro.models.database;

import com.google.gson.Gson;
import nro.models.radar.OptionCard;
import nro.models.radar.Card;
import nro.models.data.LocalManager;
import nro.models.consts.ConstPlayer;
import nro.models.data.DataGame;
import nro.models.clan.Clan;
import nro.models.clan.ClanMember;
import nro.models.daily_Giftcode.DailyGiftData;
import nro.models.daily_Giftcode.DailyGiftService;
import nro.models.item.Item;
import nro.models.item.ItemTime;
import nro.models.npc.MabuEgg;
import nro.models.npc.MagicTree;
import nro.models.player.Enemy;
import nro.models.player.Friend;
import nro.models.player.Fusion;
import nro.models.player.Pet;
import nro.models.player.Player;
import nro.models.player.Inventory;
import nro.models.skill.Skill;
import nro.models.task.TaskMain;
import nro.models.server.Client;
import nro.models.server.Manager;
import nro.models.network.MySession;
import nro.models.player_system.AntiLogin;
import nro.models.services.ClanService;
import nro.models.services.IntrinsicService;
import nro.models.services.ItemService;
import nro.models.map.service.MapService;
import nro.models.services.Service;
import nro.models.services.TaskService;
import nro.models.utils.Logger;
import nro.models.utils.SkillUtil;
import nro.models.utils.TimeUtil;
import java.sql.Timestamp;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.logging.Level;
import nro.models.player_system.Template.AchievementQuest;
import nro.models.utils.Util;
import org.json.simple.JSONArray;
import org.json.simple.JSONObject;
import org.json.simple.JSONValue;
import nro.models.player_badges.BadgesData;
import nro.models.services.PlayerService;
import nro.models.task.BadgesTask;
import nro.models.task.BadgesTaskService;
import nro.models.data.LocalResultSet;
import nro.models.npc.DuaHauEgg;
import nro.models.player.KOLProgressData;

public class MrBlue {

// =================== SAFETY HELPERS ===================
private static void safeClear(JSONArray arr) {
    try {
        if (arr != null) {
            arr.clear();
        }
    } catch (Exception ignored) {
    }
}

private static JSONArray parseJsonArray(String json) {
    try {
        Object o = JSONValue.parse(json);
        if (o instanceof JSONArray) {
            return (JSONArray) o;
        }
    } catch (Exception ignored) {
    }
    return new JSONArray();
}

private static long getLong(JSONArray arr, int index, long defaultValue) {
    try {
        if (arr != null && index >= 0 && index < arr.size() && arr.get(index) != null) {
            return Long.parseLong(String.valueOf(arr.get(index)));
        }
    } catch (Exception ignored) {
    }
    return defaultValue;
}

private static int getInt(JSONArray arr, int index, int defaultValue) {
    long value = getLong(arr, index, defaultValue);
    if (value > Integer.MAX_VALUE) {
        return Integer.MAX_VALUE;
    }
    if (value < Integer.MIN_VALUE) {
        return Integer.MIN_VALUE;
    }
    return (int) value;
}

private static long safeGold(long value) {
    if (value < 0) {
        return 0;
    }
    return Math.min(value, Inventory.LIMIT_GOLD);
}

private static int safeCurrency(int value) {
    return Math.max(0, value);
}
// =======================================================


    public static Player login(MySession session, AntiLogin al) {
        Player player = null;
        LocalResultSet rs = null;
        Player plInGame;
        try {
            rs = LocalManager.executeQuery("select * from account where username = ? and password = ?", session.uu, session.pp);
            if (rs.first()) {
                session.loginAccountFound = true;
                session.loginBlockReason = null;
                al.reset();
                session.userId = rs.getInt("account.id");
                session.isAdmin = rs.getBoolean("is_admin");
                session.lastTimeLogout = rs.getTimestamp("last_time_logout").getTime();
                session.actived = rs.getBoolean("active");
                session.goldBar = rs.getInt("account.thoi_vang");
                session.luotquay = rs.getInt("account.luotquay");
                session.gold = rs.getLong("account.vang");
                session.eventPoint = rs.getInt("account.event_point");
                session.bdPlayer = rs.getDouble("account.bd_player");
                session.vnd = rs.getInt("vnd");
                session.tongnap = rs.getInt("tongnap");
                session.rewardData = rs.getString("reward");
                session.vip = rs.getInt("vip");
                long lastTimeLogin = rs.getTimestamp("last_time_login").getTime();
                int secondsPass1 = (int) ((System.currentTimeMillis() - lastTimeLogin) / 1000);
                long lastTimeLogout = rs.getTimestamp("last_time_logout").getTime();
                int secondsPass = (int) ((System.currentTimeMillis() - lastTimeLogout) / 1000);
                long createTime = rs.getTimestamp("create_time").getTime();
                int deltaTime = (int) ((System.currentTimeMillis() - createTime) / 1000);

                // ✅ Xử lý đăng nhập trùng tài khoản trước cooldown:
                // tab mới đăng nhập vào account đang online sẽ đá tab cũ ra,
                // sau đó tab mới nhận thời gian chờ logout-login thay vì bị kẹt/mất kết nối liên tục.
                plInGame = Client.gI().getPlayerByUser(session.userId);
                if (plInGame != null && plInGame.getSession() != null && plInGame.getSession() != session) {
                    session.loginBlockReason = "DUPLICATE_SESSION_WAIT";
                    Client.gI().kickSession(plInGame.getSession());
                    Service.gI().sendWaitToLogin(session, Manager.SECOND_WAIT_LOGIN);
                    return null;
                }

                if (rs.getBoolean("ban")) {
                    session.loginBlockReason = "BANNED";
                    Service.gI().sendThongBaoOK(session, "Tài khoản này đang bị khóa. Liên hệ Admin để biết thêm thông tin");
                } else if (secondsPass1 < Manager.SECOND_WAIT_LOGIN) {
                    session.loginBlockReason = "WAIT_LOGIN";
                    if (secondsPass < secondsPass1) {
                        Service.gI().sendWaitToLogin(session, Manager.SECOND_WAIT_LOGIN - secondsPass);
                        return null;
                    }
                    Service.gI().sendWaitToLogin(session, Manager.SECOND_WAIT_LOGIN - secondsPass1);
                    return null;
                } else {
                    if (secondsPass < Manager.SECOND_WAIT_LOGIN) {
                        session.loginBlockReason = "WAIT_LOGOUT";
                        Service.gI().sendWaitToLogin(session, Manager.SECOND_WAIT_LOGIN - secondsPass);
                    } else {
                        rs = LocalManager.executeQuery("select * from player where account_id = ? limit 1", session.userId);
                        if (!rs.first()) {
                            //-28 -4 version data game
                            DataGame.sendVersionGame(session);
                            //-31 data item background
                            DataGame.sendDataItemBG(session);
                            session.loginBlockReason = "CREATE_CHAR";
                            Service.gI().switchToCreateChar(session);
                        } else {
                            plInGame = Client.gI().getPlayerByUser(session.userId);
                            if (plInGame != null) {
                                Client.gI().kickSession(plInGame.getSession());
                            }
                            if ((player = loadPlayer(rs, false)) != null) {
                                player.isPlayer = true;
                                player.deltaTime = deltaTime;
                                player.point_sukien = rs.getInt("point_sukien");
                                player.point_sukien1 = rs.getInt("point_sukien1");
                                player.point_sukien2 = rs.getInt("point_sukien2");
                                player.thachdauwhis = rs.getInt("thachdauwhis");
                                player.point_maydam = rs.getInt("point_maydam");
                                player.total_damage_maydam = rs.getLong("total_damage_maydam");
                                player.isNewMember = !Util.isTimeDifferenceGreaterThanNDays(createTime, 35);
                                LocalManager.executeUpdate("update account set last_time_login = ?, ip_address = ? where id = ?",
                                        new Timestamp(System.currentTimeMillis()), session.ipAddress, session.userId);
                            }
                        }
                    }
                }
                al.reset();
            } else {
                Service.gI().sendThongBaoOK(session, "Thông tin tài khoản hoặc mật khẩu không chính xác");
                Service.gI().sendLoginFail(session, false);
                al.wrong();
            }
        } catch (Exception e) {
            Logger.error(session.uu);
            if (player != null) {
                player.dispose();
                player = null;
            }
            Logger.logException(MrBlue.class, e);
        } finally {
            if (rs != null) {
                rs.dispose();
            }
        }
        return player;
    }

    public static Player loadById(long id) {
        Player player = null;
        LocalResultSet rs = null;
        try {
            rs = LocalManager.executeQuery("select * from player where id = ? limit 1", id);
            if (rs.first() && (player = loadPlayer(rs, true)) != null) {
                player.isOffline = true;
                player.idMark.setLoadedAllDataPlayer(true);
            }
        } catch (Exception e) {
            if (player != null) {
                player.dispose();
                player = null;
            }
            Logger.logException(MrBlue.class, e);
        } finally {
            if (rs != null) {
                rs.dispose();
            }
        }
        return player;
    }

    private static Player loadPlayer(LocalResultSet rs, boolean isOffline) throws Exception {
        Player player = null;
        try {
            int plHp;
            int plMp;
            JSONArray dataArray;

            player = new Player();

            //base info
            player.id = rs.getInt("id");
            player.name = rs.getString("name");
            player.head = rs.getShort("head");
            player.gender = rs.getByte("gender");
            if (player.head == -1) {
                switch (player.gender) {
                    case 0 ->
                        player.head = 64;
                    case 1 ->
                        player.head = 9;
                    case 2 ->
                        player.head = 6;
                }
            }
            player.haveTennisSpaceShip = rs.getBoolean("have_tennis_space_ship");

            int clanId = rs.getInt("clan_id");
            if (clanId != -1) {
                try {
                    Clan clan = ClanService.gI().getClanById(clanId);
                    for (ClanMember cm : clan.getMembers()) {
                        if (cm.id == player.id) {
                            if (!isOffline) {
                                clan.addMemberOnline(player);
                            }
                            player.clan = clan;
                            player.clanMember = cm;
                            break;
                        }
                    }
                } catch (Exception e) {
                    player.clan = null;
                }
            }

            //data kim lượng
            dataArray = parseJsonArray(rs.getString("data_inventory"));
            player.inventory.gold = safeGold(getLong(dataArray, 0, 0));
            player.inventory.gem = safeCurrency(getInt(dataArray, 1, 0));
            player.inventory.ruby = safeCurrency(getInt(dataArray, 2, 0));
            player.inventory.coupon = safeCurrency(getInt(dataArray, 3, 0));
            // Hiện source đang tắt field event trong data_inventory, giữ hành vi cũ nhưng chống null/âm.
            player.inventory.event = 0;
            safeClear(dataArray);

            // data điểm danh
            try {
                Object parsed = JSONValue.parse(rs.getString("checkNhanQua"));
                int luotNhan = 1;
                int capsuleBang = 1;
                LocalDateTime lastCheckIn = null;

                if (parsed instanceof JSONArray arr) {
                    if (arr.size() > 0) {
                        luotNhan = Integer.parseInt(String.valueOf(arr.get(0)));
                    }
                    if (arr.size() > 1) {
                        capsuleBang = Integer.parseInt(String.valueOf(arr.get(1)));
                    }
                    if (arr.size() > 2 && arr.get(2) != null) {
                        lastCheckIn = LocalDateTime.parse(String.valueOf(arr.get(2)));
                    }
                }

                player.event.luotNhanNgocMienPhi = luotNhan;
                player.event.luotNhanCapsuleBang = capsuleBang;
                player.lastCheckIn = lastCheckIn;
            } catch (Exception e) {
                player.event.luotNhanNgocMienPhi = 1;
                player.event.luotNhanCapsuleBang = 1;
                player.lastCheckIn = null;
                System.err.println("Lỗi đọc checkNhanQua: " + e.getMessage());
            }

            //data tọa độ (FIX: chống lỗi JSON/map/khu làm NPE và không đăng nhập được)
JSONArray locArray = null;
try {
    locArray = parseJsonArray(rs.getString("data_location"));
    int mapId;
    if (locArray.size() >= 3) {
        mapId = Integer.parseInt(String.valueOf(locArray.get(0)));
        player.location.x = Integer.parseInt(String.valueOf(locArray.get(1)));
        player.location.y = Integer.parseInt(String.valueOf(locArray.get(2)));
    } else {
        // dữ liệu lỗi -> đưa về map an toàn
        mapId = player.gender + 21;
        player.location.x = 300;
        player.location.y = 336;
    }

    player.location.lastTimeplayerMove = System.currentTimeMillis();

    // Các map không được phép lưu vị trí
    if (mapId == 51
            || MapService.gI().isMapDoanhTrai(mapId)
            || MapService.gI().isMapBlackBallWar(mapId)
            || MapService.gI().isMapSieuThanhThuy(mapId)
            || MapService.gI().isMapMabu2H(mapId)) {
        mapId = player.gender + 21;
        player.location.x = 300;
        player.location.y = 336;
    }

    if (MapService.gI().isMapMaBu(mapId) && !TimeUtil.isMabuOpen()) {
        mapId = player.gender + 21;
        player.location.x = 300;
        player.location.y = 336;
    }

    if (mapId == 112) {
        player.location.y = 408;
    } else if (mapId == 129 || mapId == 113) {
        player.location.y = 360;
    }

    if (mapId == 49) {
        mapId = 45;
        player.location.x = 359;
        player.location.y = 408;
    }

    player.zone = MapService.gI().getMapCanJoin(player, mapId, -1);

    // Nếu vẫn không join được -> fallback map an toàn
    if (player.zone == null) {
        int safeMapId = player.gender + 21;
        player.location.x = 300;
        player.location.y = 336;
        player.zone = MapService.gI().getMapCanJoin(player, safeMapId, -1);
        if (player.zone == null) {
            player.zone = MapService.gI().getZone(safeMapId);
        }
    }
} catch (Exception e) {
    Logger.logException(MrBlue.class, e, "Lỗi đọc data_location của player: " + player.name);
    // fallback an toàn
    int safeMapId = player.gender + 21;
    player.location.x = 300;
    player.location.y = 336;
    player.zone = MapService.gI().getMapCanJoin(player, safeMapId, -1);
    if (player.zone == null) {
        player.zone = MapService.gI().getZone(safeMapId);
    }
} finally {
    safeClear(locArray);
}
//data chỉ số
            dataArray = (JSONArray) JSONValue.parse(rs.getString("data_point"));
            player.nPoint.limitPower = Byte.parseByte(String.valueOf(dataArray.get(0)));
            player.nPoint.power = Long.parseLong(String.valueOf(dataArray.get(1)));
            player.nPoint.tiemNang = Long.parseLong(String.valueOf(dataArray.get(2)));
            player.nPoint.stamina = Short.parseShort(String.valueOf(dataArray.get(3)));
            player.nPoint.maxStamina = Short.parseShort(String.valueOf(dataArray.get(4)));
            player.nPoint.hpg = Integer.parseInt(String.valueOf(dataArray.get(5)));
            player.nPoint.mpg = Integer.parseInt(String.valueOf(dataArray.get(6)));
            player.nPoint.dameg = Integer.parseInt(String.valueOf(dataArray.get(7)));
            player.nPoint.defg = Integer.parseInt(String.valueOf(dataArray.get(8)));
            player.nPoint.critg = Byte.parseByte(String.valueOf(dataArray.get(9)));
            player.nPoint.critdragon = Byte.parseByte(String.valueOf(dataArray.get(10)));
            dataArray.get(11); //** Năng động
            plHp = Integer.parseInt(String.valueOf(dataArray.get(12)));
            plMp = Integer.parseInt(String.valueOf(dataArray.get(13)));
            safeClear(dataArray);

            //data đậu thần
            dataArray = (JSONArray) JSONValue.parse(rs.getString("data_magic_tree"));
            byte level = Byte.parseByte(String.valueOf(dataArray.get(0)));
            byte currPea = Byte.parseByte(String.valueOf(dataArray.get(1)));
            boolean isUpgrade = Byte.parseByte(String.valueOf(dataArray.get(2))) == 1;
            long lastTimeHarvest = Long.parseLong(String.valueOf(dataArray.get(3)));
            long lastTimeUpgrade = Long.parseLong(String.valueOf(dataArray.get(4)));
            player.magicTree = new MagicTree(player, level, currPea, lastTimeHarvest, isUpgrade, lastTimeUpgrade);
            safeClear(dataArray);

            //data phần thưởng sao đen
            dataArray = (JSONArray) JSONValue.parse(rs.getString("data_black_ball"));
            JSONArray dataBlackBall;
            for (int i = 0; i < dataArray.size(); i++) {
                dataBlackBall = (JSONArray) JSONValue.parse(String.valueOf(dataArray.get(i)));
                player.rewardBlackBall.timeOutOfDateReward[i] = Long.parseLong(String.valueOf(dataBlackBall.get(0)));
                player.rewardBlackBall.lastTimeGetReward[i] = Long.parseLong(String.valueOf(dataBlackBall.get(1)));
                try {
                    player.rewardBlackBall.quantilyBlackBall[i] = dataBlackBall.get(2) != null ? Integer.parseInt(String.valueOf(dataBlackBall.get(2))) : 0;
                } catch (NumberFormatException e) {
                    player.rewardBlackBall.quantilyBlackBall[i] = player.rewardBlackBall.timeOutOfDateReward[i] != 0 ? 1 : 0;
                }
                dataBlackBall.clear();
            }
            safeClear(dataArray);

            //data body
            dataArray = (JSONArray) JSONValue.parse(rs.getString("items_body"));
            for (int i = 0; i < dataArray.size(); i++) {
                Item item;
                JSONArray dataItem = (JSONArray) JSONValue.parse(dataArray.get(i).toString());
                short tempId = Short.parseShort(String.valueOf(dataItem.get(0)));
                if (tempId != -1) {
                    item = ItemService.gI().createNewItem(tempId, Integer.parseInt(String.valueOf(dataItem.get(1))));
                    JSONArray options = (JSONArray) JSONValue.parse(String.valueOf(dataItem.get(2)).replaceAll("\"", ""));
                    for (int j = 0; j < options.size(); j++) {
                        JSONArray opt = (JSONArray) JSONValue.parse(String.valueOf(options.get(j)));
                        item.itemOptions.add(new Item.ItemOption(Integer.parseInt(String.valueOf(opt.get(0))),
                                Integer.parseInt(String.valueOf(opt.get(1)))));
                    }
                    item.createTime = Long.parseLong(String.valueOf(dataItem.get(3)));
                    if (ItemService.gI().isOutOfDateTime(item)) {
                        item = ItemService.gI().createItemNull();
                    }
                } else {
                    item = ItemService.gI().createItemNull();
                }
                player.inventory.itemsBody.add(item);
            }
            if (player.inventory.itemsBody.size() == 10) {
                player.inventory.itemsBody.add(ItemService.gI().createItemNull());
            }
            safeClear(dataArray);

            //data bag
            dataArray = (JSONArray) JSONValue.parse(rs.getString("items_bag"));
            for (int i = 0; i < dataArray.size(); i++) {
                Item item;
                JSONArray dataItem = (JSONArray) JSONValue.parse(dataArray.get(i).toString());
                short tempId = Short.parseShort(String.valueOf(dataItem.get(0)));
                if (tempId != -1) {
                    item = ItemService.gI().createNewItem(tempId, Integer.parseInt(String.valueOf(dataItem.get(1))));
                    JSONArray options = (JSONArray) JSONValue.parse(String.valueOf(dataItem.get(2)).replaceAll("\"", ""));
                    for (int j = 0; j < options.size(); j++) {
                        JSONArray opt = (JSONArray) JSONValue.parse(String.valueOf(options.get(j)));
                        item.itemOptions.add(new Item.ItemOption(Integer.parseInt(String.valueOf(opt.get(0))),
                                Integer.parseInt(String.valueOf(opt.get(1)))));
                    }
                    item.createTime = Long.parseLong(String.valueOf(dataItem.get(3)));
                    if (ItemService.gI().isOutOfDateTime(item)) {
                        item = ItemService.gI().createItemNull();
                    }
                } else {
                    item = ItemService.gI().createItemNull();
                }
                player.inventory.itemsBag.add(item);
            }
            safeClear(dataArray);

            //data box
            dataArray = (JSONArray) JSONValue.parse(rs.getString("items_box"));
            for (int i = 0; i < dataArray.size(); i++) {
                Item item;
                JSONArray dataItem = (JSONArray) JSONValue.parse(dataArray.get(i).toString());
                short tempId = Short.parseShort(String.valueOf(dataItem.get(0)));
                if (tempId != -1) {
                    item = ItemService.gI().createNewItem(tempId, Integer.parseInt(String.valueOf(dataItem.get(1))));
                    JSONArray options = (JSONArray) JSONValue.parse(String.valueOf(dataItem.get(2)).replaceAll("\"", ""));
                    for (int j = 0; j < options.size(); j++) {
                        JSONArray opt = (JSONArray) JSONValue.parse(String.valueOf(options.get(j)));
                        item.itemOptions.add(new Item.ItemOption(Integer.parseInt(String.valueOf(opt.get(0))),
                                Integer.parseInt(String.valueOf(opt.get(1)))));
                    }
                    item.createTime = Long.parseLong(String.valueOf(dataItem.get(3)));
                    if (item.template.id == 2132) {
                        SimpleDateFormat formatter = new SimpleDateFormat("dd/MM/yyyy");

                        try {
                            Date currentDate = new Date(item.createTime);
                            Date startDate = formatter.parse("15/03/2024");
                            Date endDate = formatter.parse("28/03/2024");
                            if (currentDate.compareTo(startDate) >= 0 && currentDate.compareTo(endDate) <= 0) {
                                System.out.println("Thu hồi cải trang rồng lộn bug.");
                                item = ItemService.gI().createItemNull();
                            }
                        } catch (ParseException e) {
                        }
                    }
                    if (ItemService.gI().isOutOfDateTime(item)) {
                        item = ItemService.gI().createItemNull();
                    }
                } else {
                    item = ItemService.gI().createItemNull();
                }
                player.inventory.itemsBox.add(item);
            }
            safeClear(dataArray);

            //data box lucky round
            dataArray = (JSONArray) JSONValue.parse(rs.getString("items_box_lucky_round"));
            for (int i = 0; i < dataArray.size(); i++) {
                Item item;
                JSONArray dataItem = (JSONArray) JSONValue.parse(dataArray.get(i).toString());
                short tempId = Short.parseShort(String.valueOf(dataItem.get(0)));
                if (tempId != -1) {
                    item = ItemService.gI().createNewItem(tempId, Integer.parseInt(String.valueOf(dataItem.get(1))));
                    JSONArray options = (JSONArray) JSONValue.parse(String.valueOf(dataItem.get(2)).replaceAll("\"", ""));
                    for (int j = 0; j < options.size(); j++) {
                        JSONArray opt = (JSONArray) JSONValue.parse(String.valueOf(options.get(j)));
                        item.itemOptions.add(new Item.ItemOption(Integer.parseInt(String.valueOf(opt.get(0))),
                                Integer.parseInt(String.valueOf(opt.get(1)))));
                    }
                    player.inventory.itemsBoxCrackBall.add(item);
                }
            }
            safeClear(dataArray);

            //data item da ban
            dataArray = (JSONArray) JSONValue.parse(rs.getString("items_daban"));
            for (int i = 0; i < dataArray.size() && i < 20; i++) {
                Item item;
                JSONArray dataItem = (JSONArray) JSONValue.parse(dataArray.get(i).toString());
                short tempId = Short.parseShort(String.valueOf(dataItem.get(0)));
                if (tempId != -1) {
                    item = ItemService.gI().createNewItem(tempId, Integer.parseInt(String.valueOf(dataItem.get(1))));
                    JSONArray options = (JSONArray) JSONValue.parse(String.valueOf(dataItem.get(2)).replaceAll("\"", ""));
                    for (int j = 0; j < options.size(); j++) {
                        JSONArray opt = (JSONArray) JSONValue.parse(String.valueOf(options.get(j)));
                        item.itemOptions.add(new Item.ItemOption(Integer.parseInt(String.valueOf(opt.get(0))),
                                Integer.parseInt(String.valueOf(opt.get(1)))));
                    }
                    item.createTime = Long.parseLong(String.valueOf(dataItem.get(3)));
                    if (item.template.id == 2322) {
                        SimpleDateFormat formatter = new SimpleDateFormat("dd/MM/yyyy");

                        try {
                            Date currentDate = new Date(item.createTime);
                            Date startDate = formatter.parse("06/02/2025");
                            Date endDate = formatter.parse("28/06/2025");
                            if (currentDate.compareTo(startDate) >= 0 && currentDate.compareTo(endDate) <= 0) {
                                System.out.println("Thu hồi đệ tử dám mặc ván bay.");
                                item = ItemService.gI().createItemNull();
                            }
                        } catch (ParseException e) {
                        }
                    }
                    if (!ItemService.gI().isOutOfDateTime(item)) {
                        player.inventory.itemsDaBan.add(item);
                    }
                    //player.inventory.itemsDaBan.add(item);
                }
            }
            safeClear(dataArray);

            //data friends
            dataArray = (JSONArray) JSONValue.parse(rs.getString("friends"));
            if (dataArray != null) {
                for (int i = 0; i < dataArray.size(); i++) {
                    JSONArray dataFE = (JSONArray) JSONValue.parse(String.valueOf(dataArray.get(i)));
                    Friend friend = new Friend();
                    friend.id = Integer.parseInt(String.valueOf(dataFE.get(0)));
                    friend.name = String.valueOf(dataFE.get(1));
                    friend.head = Short.parseShort(String.valueOf(dataFE.get(2)));
                    friend.body = Short.parseShort(String.valueOf(dataFE.get(3)));
                    friend.leg = Short.parseShort(String.valueOf(dataFE.get(4)));
                    friend.bag = Byte.parseByte(String.valueOf(dataFE.get(5)));
                    friend.power = Long.parseLong(String.valueOf(dataFE.get(6)));
                    player.friends.add(friend);
                    dataFE.clear();
                }
                safeClear(dataArray);
            }

            //data enemies
            dataArray = (JSONArray) JSONValue.parse(rs.getString("enemies"));
            if (dataArray != null) {
                for (int i = 0; i < dataArray.size(); i++) {
                    JSONArray dataFE = (JSONArray) JSONValue.parse(String.valueOf(dataArray.get(i)));
                    Enemy enemy = new Enemy();
                    enemy.id = Integer.parseInt(String.valueOf(dataFE.get(0)));
                    enemy.name = String.valueOf(dataFE.get(1));
                    enemy.head = Short.parseShort(String.valueOf(dataFE.get(2)));
                    enemy.body = Short.parseShort(String.valueOf(dataFE.get(3)));
                    enemy.leg = Short.parseShort(String.valueOf(dataFE.get(4)));
                    enemy.bag = Byte.parseByte(String.valueOf(dataFE.get(5)));
                    enemy.power = Long.parseLong(String.valueOf(dataFE.get(6)));
                    player.enemies.add(enemy);
                    dataFE.clear();
                }
                safeClear(dataArray);
            }

            //data nội tại
            dataArray = (JSONArray) JSONValue.parse(rs.getString("data_intrinsic"));
            byte intrinsicId = Byte.parseByte(String.valueOf(dataArray.get(0)));
            player.playerIntrinsic.intrinsic = IntrinsicService.gI().getIntrinsicById(intrinsicId);
            player.playerIntrinsic.intrinsic.param1 = Short.parseShort(String.valueOf(dataArray.get(1)));
            player.playerIntrinsic.intrinsic.param2 = Short.parseShort(String.valueOf(dataArray.get(2)));
            player.playerIntrinsic.countOpen = Byte.parseByte(String.valueOf(dataArray.get(3)));
            if (dataArray.size() > 4) {
                try {
                    player.effectSkill.isIntrinsic = Boolean.parseBoolean(String.valueOf(dataArray.get(4)));
                    player.effectSkill.skillID = Integer.parseInt(String.valueOf(dataArray.get(5)));
                    player.effectSkill.cooldown = Integer.parseInt(String.valueOf(dataArray.get(6)));
                    player.effectSkill.lastTimeUseSkill = Long.parseLong(String.valueOf(dataArray.get(7)));
                } catch (NumberFormatException e) {
                }
            }
            safeClear(dataArray);
            //data item time
            dataArray = (JSONArray) JSONValue.parse(rs.getString("data_item_time"));
            final long nowItemTime = System.currentTimeMillis();

            // [FIX_ITEMTIME_INDEX] Sửa lệch index data_item_time so với PlayerDAO.updatePlayer()
            // -> các item time (đặc biệt: Nước mía 1614-1616, đồ ăn 663-667) sẽ LƯU/LOAD đúng và hiển thị icon đúng.
            long timeBoHuyet = 0;
            long timeBoHuyet2 = 0;
            long timeBoKhi = 0;
            long timeBoKhi2 = 0;
            long timeGiapXen = 0;
            long timeGiapXen2 = 0;
            long timeCuongNo = 0;
            long timeCuongNo2 = 0;
            long timeAnDanh = 0;
            long timeAnDanh2 = 0;
            long timeOpenPower = 0;
            long timeMayDo = 0;
            long timeCoBonLa = 0;
            long timeKhoBauX2 = 0;
            long timeBuaSanta = 0;

            long timeMeal = 0;
            int iconMeal = 0;
            int itemIdMeal = 0;

            int timeUseTDLT = 0; // phút
            long timeUseCMS = 0;
            long timeUseGTPT = 0;
            long timeUseDK = 0;
            int timeUseRX = 0; // phút

            long timeMeal2 = 0;
            int iconMeal2 = 0;

            long timeUseNCD = 0;
            long timeNuocMia1 = 0;
            long timeNuocMia2 = 0;
            long timeNuocMia3 = 0;

            long timeKilis = 0;

            // [PERSIST_ITEMTIME] Bánh tét (752) / Bánh chưng (753) - lưu ms còn lại
            long timeBanhTet = 0;
            long timeBanhChung = 0;
            int holyWaterItemId = 0;
            long holyWaterTime = 0;
            long timeItem1820 = 0;
            long timeTrungThuCake = 0;
            int itemIdTrungThuCake = 0;
            long timeTrungThuThapCam891 = 0;
            long timeHopBanhTrungThu473 = 0;
            long timeDuoiKhi1045 = 0;
            long timeKhiDotExp = 0;

            try {
                if (dataArray.size() > 0) timeBoHuyet = Long.parseLong(String.valueOf(dataArray.get(0)));
                if (dataArray.size() > 1) timeBoHuyet2 = Long.parseLong(String.valueOf(dataArray.get(1)));
                if (dataArray.size() > 2) timeBoKhi = Long.parseLong(String.valueOf(dataArray.get(2)));
                if (dataArray.size() > 3) timeBoKhi2 = Long.parseLong(String.valueOf(dataArray.get(3)));
                if (dataArray.size() > 4) timeGiapXen = Long.parseLong(String.valueOf(dataArray.get(4)));
                if (dataArray.size() > 5) timeGiapXen2 = Long.parseLong(String.valueOf(dataArray.get(5)));
                if (dataArray.size() > 6) timeCuongNo = Long.parseLong(String.valueOf(dataArray.get(6)));
                if (dataArray.size() > 7) timeCuongNo2 = Long.parseLong(String.valueOf(dataArray.get(7)));
                if (dataArray.size() > 8) timeAnDanh = Long.parseLong(String.valueOf(dataArray.get(8)));
                if (dataArray.size() > 9) timeAnDanh2 = Long.parseLong(String.valueOf(dataArray.get(9)));

                if (dataArray.size() > 10) timeOpenPower = Long.parseLong(String.valueOf(dataArray.get(10)));
                if (dataArray.size() > 11) timeMayDo = Long.parseLong(String.valueOf(dataArray.get(11)));
                if (dataArray.size() > 12) timeCoBonLa = Long.parseLong(String.valueOf(dataArray.get(12)));
                if (dataArray.size() > 13) timeKhoBauX2 = Long.parseLong(String.valueOf(dataArray.get(13)));
                if (dataArray.size() > 14) timeBuaSanta = Long.parseLong(String.valueOf(dataArray.get(14)));

                // 663-667 (đồ ăn) + icon
                if (dataArray.size() > 15) timeMeal = Long.parseLong(String.valueOf(dataArray.get(15)));
                if (dataArray.size() > 16) iconMeal = Integer.parseInt(String.valueOf(dataArray.get(16)));

                if (dataArray.size() > 17) timeUseTDLT = Integer.parseInt(String.valueOf(dataArray.get(17)));
                if (dataArray.size() > 18) timeUseCMS = Long.parseLong(String.valueOf(dataArray.get(18)));
                if (dataArray.size() > 19) timeUseGTPT = Long.parseLong(String.valueOf(dataArray.get(19)));
                if (dataArray.size() > 20) timeUseDK = Long.parseLong(String.valueOf(dataArray.get(20)));
                if (dataArray.size() > 21) timeUseRX = Integer.parseInt(String.valueOf(dataArray.get(21)));

                if (dataArray.size() > 22) timeMeal2 = Long.parseLong(String.valueOf(dataArray.get(22)));
                if (dataArray.size() > 23) iconMeal2 = Integer.parseInt(String.valueOf(dataArray.get(23)));

                if (dataArray.size() > 25) timeUseNCD = Long.parseLong(String.valueOf(dataArray.get(25)));

                // 1614-1616 (nước mía)
                if (dataArray.size() > 26) timeNuocMia1 = Long.parseLong(String.valueOf(dataArray.get(26)));
                if (dataArray.size() > 27) timeNuocMia2 = Long.parseLong(String.valueOf(dataArray.get(27)));
                if (dataArray.size() > 28) timeNuocMia3 = Long.parseLong(String.valueOf(dataArray.get(28)));

                if (dataArray.size() > 29) timeKilis = Long.parseLong(String.valueOf(dataArray.get(29)));

                if (dataArray.size() > 30) timeBanhTet = Long.parseLong(String.valueOf(dataArray.get(30)));
                if (dataArray.size() > 31) timeBanhChung = Long.parseLong(String.valueOf(dataArray.get(31)));
                if (dataArray.size() > 32) itemIdMeal = Integer.parseInt(String.valueOf(dataArray.get(32)));
                if (dataArray.size() > 33) holyWaterItemId = Integer.parseInt(String.valueOf(dataArray.get(33)));
                if (dataArray.size() > 34) holyWaterTime = Long.parseLong(String.valueOf(dataArray.get(34)));
                if (dataArray.size() > 35) timeItem1820 = Long.parseLong(String.valueOf(dataArray.get(35)));
                if (dataArray.size() > 36) timeTrungThuCake = Long.parseLong(String.valueOf(dataArray.get(36)));
                if (dataArray.size() > 37) itemIdTrungThuCake = Integer.parseInt(String.valueOf(dataArray.get(37)));
                if (dataArray.size() > 38) timeDuoiKhi1045 = Long.parseLong(String.valueOf(dataArray.get(38)));
                if (dataArray.size() > 39) timeKhiDotExp = Long.parseLong(String.valueOf(dataArray.get(39)));
                if (dataArray.size() > 40) timeTrungThuThapCam891 = Long.parseLong(String.valueOf(dataArray.get(40)));
                if (dataArray.size() > 41) timeHopBanhTrungThu473 = Long.parseLong(String.valueOf(dataArray.get(41)));
            } catch (Exception ignored) {
            }

            // Tương thích dữ liệu cũ: bản trước lưu cả 891 vào slot bánh Trung Thu chung.
            // Từ bản này 891 và 473 dùng slot riêng để có thể dùng chung với nhóm 465/466/472/890/1313.
            if (timeTrungThuCake > 0 && itemIdTrungThuCake == 891) {
                if (timeTrungThuThapCam891 <= 0) {
                    timeTrungThuThapCam891 = timeTrungThuCake;
                }
                timeTrungThuCake = 0;
                itemIdTrungThuCake = 0;
            } else if (timeTrungThuCake > 0 && itemIdTrungThuCake == 473) {
                if (timeHopBanhTrungThu473 <= 0) {
                    timeHopBanhTrungThu473 = timeTrungThuCake;
                }
                timeTrungThuCake = 0;
                itemIdTrungThuCake = 0;
            } else if (timeTrungThuCake > 0 && !ItemTime.isExclusiveTrungThuBuffItem(itemIdTrungThuCake)) {
                itemIdTrungThuCake = 890;
            }

            // Flags + lastTime (tính ngược từ ms còn lại -> để còn lại đúng khi online, timer PAUSE khi offline)
            player.itemTime.isUseBoHuyet = timeBoHuyet > 0;
            if (player.itemTime.isUseBoHuyet) player.itemTime.lastTimeBoHuyet = nowItemTime - (ItemTime.TIME_ITEM - timeBoHuyet);

            player.itemTime.isUseBoHuyet2 = timeBoHuyet2 > 0;
            if (player.itemTime.isUseBoHuyet2) player.itemTime.lastTimeBoHuyet2 = nowItemTime - (ItemTime.TIME_ITEM - timeBoHuyet2);

            player.itemTime.isUseBoKhi = timeBoKhi > 0;
            if (player.itemTime.isUseBoKhi) player.itemTime.lastTimeBoKhi = nowItemTime - (ItemTime.TIME_ITEM - timeBoKhi);

            player.itemTime.isUseBoKhi2 = timeBoKhi2 > 0;
            if (player.itemTime.isUseBoKhi2) player.itemTime.lastTimeBoKhi2 = nowItemTime - (ItemTime.TIME_ITEM - timeBoKhi2);

            player.itemTime.isUseGiapXen = timeGiapXen > 0;
            if (player.itemTime.isUseGiapXen) player.itemTime.lastTimeGiapXen = nowItemTime - (ItemTime.TIME_ITEM - timeGiapXen);

            player.itemTime.isUseGiapXen2 = timeGiapXen2 > 0;
            if (player.itemTime.isUseGiapXen2) player.itemTime.lastTimeGiapXen2 = nowItemTime - (ItemTime.TIME_ITEM - timeGiapXen2);

            player.itemTime.isUseCuongNo = timeCuongNo > 0;
            if (player.itemTime.isUseCuongNo) player.itemTime.lastTimeCuongNo = nowItemTime - (ItemTime.TIME_ITEM - timeCuongNo);

            player.itemTime.isUseCuongNo2 = timeCuongNo2 > 0;
            if (player.itemTime.isUseCuongNo2) player.itemTime.lastTimeCuongNo2 = nowItemTime - (ItemTime.TIME_ITEM - timeCuongNo2);

            player.itemTime.isUseAnDanh = timeAnDanh > 0;
            if (player.itemTime.isUseAnDanh) player.itemTime.lastTimeAnDanh = nowItemTime - (ItemTime.TIME_ITEM - timeAnDanh);

            player.itemTime.isUseAnDanh2 = timeAnDanh2 > 0;
            if (player.itemTime.isUseAnDanh2) player.itemTime.lastTimeAnDanh2 = nowItemTime - (ItemTime.TIME_ITEM - timeAnDanh2);

            player.itemTime.isOpenPower = timeOpenPower > 0;
            if (player.itemTime.isOpenPower) player.itemTime.lastTimeOpenPower = nowItemTime - (ItemTime.TIME_OPEN_POWER - timeOpenPower);

            player.itemTime.isUseMayDo = timeMayDo > 0;
            if (player.itemTime.isUseMayDo) player.itemTime.lastTimeUseMayDo = nowItemTime - (ItemTime.TIME_MAY_DO - timeMayDo);

            timeCoBonLa = Math.max(0L, Math.min(timeCoBonLa, ItemTime.TIME_CO_BON_LA));
            player.itemTime.isUseCoBonLa = timeCoBonLa > 0;
            if (player.itemTime.isUseCoBonLa) {
                player.itemTime.lastTimeUseCoBonLa = nowItemTime - (ItemTime.TIME_CO_BON_LA - timeCoBonLa);
                player.itemTime.timeLengthCoBonLa = ItemTime.TIME_CO_BON_LA;
            }

            player.itemTime.isUseKhoBauX2 = timeKhoBauX2 > 0;
            if (player.itemTime.isUseKhoBauX2) player.itemTime.lastTimeUseKhoBauX2 = nowItemTime - (ItemTime.TIME_MAY_DO2 - timeKhoBauX2);

            player.itemTime.isUseBuaSanta = timeBuaSanta > 0;
            if (player.itemTime.isUseBuaSanta) player.itemTime.lastTimeBuaSanta = nowItemTime - (ItemTime.TIME_BUA_SANTA - timeBuaSanta);

            // 663-667 (đồ ăn)
            timeMeal = Math.max(0L, Math.min(timeMeal, ItemTime.TIME_EAT_MEAL));
            player.itemTime.isEatMeal = timeMeal > 0;
            player.itemTime.itemIdMeal = itemIdMeal;
            player.itemTime.iconMeal = iconMeal;
            if (player.itemTime.iconMeal <= 0) {
                int mealTemplateId = player.itemTime.itemIdMeal > 0 ? player.itemTime.itemIdMeal : 663;
                try {
                    player.itemTime.iconMeal = ItemService.gI().getTemplate(mealTemplateId).iconID;
                } catch (Exception ignored) {
                }
            }
            if (player.itemTime.isEatMeal) player.itemTime.lastTimeEatMeal = nowItemTime - (ItemTime.TIME_EAT_MEAL - timeMeal);

            player.itemTime.isUseTDLT = timeUseTDLT > 0;
            player.itemTime.timeTDLT = timeUseTDLT * 60 * 1000;
            player.itemTime.lastTimeUseTDLT = nowItemTime;

            player.itemTime.isUseCMS = timeUseCMS > 0;
            if (player.itemTime.isUseCMS) player.itemTime.lastTimeUseCMS = nowItemTime - (ItemTime.TIME_CMS - timeUseCMS);

            player.itemTime.isUseGTPT = timeUseGTPT > 0;
            if (player.itemTime.isUseGTPT) player.itemTime.lastTimeUseGTPT = nowItemTime - (ItemTime.TIME_ITEM - timeUseGTPT);

            player.itemTime.isUseDK = timeUseDK > 0;
            if (player.itemTime.isUseDK) player.itemTime.lastTimeUseDK = nowItemTime - (ItemTime.TIME_DK - timeUseDK);

            player.itemTime.isUseRX = timeUseRX > 0;
            player.itemTime.timeRX = timeUseRX * 60 * 1000;
            player.itemTime.lastTimeUseRX = nowItemTime;

            player.itemTime.isEatMeal2 = timeMeal2 > 0;
            player.itemTime.iconMeal2 = iconMeal2;
            if (player.itemTime.isEatMeal2) player.itemTime.lastTimeEatMeal2 = nowItemTime - (ItemTime.TIME_EAT_MEAL - timeMeal2);

            player.itemTime.isUseNCD = timeUseNCD > 0;
            if (player.itemTime.isUseNCD) player.itemTime.lastTimeUseNCD = nowItemTime - (ItemTime.TIME_NCD - timeUseNCD);

            // 1614-1616 (nước mía)
            player.itemTime.isUseNuocMia1 = timeNuocMia1 > 0;
            if (player.itemTime.isUseNuocMia1) player.itemTime.lastTimeUseNuocMia1 = nowItemTime - (ItemTime.TIME_NUOC_MIA1 - timeNuocMia1);

            player.itemTime.isUseNuocMia2 = timeNuocMia2 > 0;
            if (player.itemTime.isUseNuocMia2) player.itemTime.lastTimeUseNuocMia2 = nowItemTime - (ItemTime.TIME_NUOC_MIA2 - timeNuocMia2);

            player.itemTime.isUseNuocMia3 = timeNuocMia3 > 0;
            if (player.itemTime.isUseNuocMia3) player.itemTime.lastTimeUseNuocMia3 = nowItemTime - (ItemTime.TIME_NUOC_MIA3 - timeNuocMia3);

            // Kilis (bùa Osin) - lưu/hiển thị đúng thời gian còn lại
            player.itemTime.isUseKilis = timeKilis > 0;
            if (player.itemTime.isUseKilis) {
                player.itemTime.lastTimeUseKilis = nowItemTime;
                player.itemTime.timeLengthKilis = Math.min(timeKilis, (long) ItemTime.TIME_KILIS);
            } else {
                player.itemTime.timeLengthKilis = 0;
            }

            // [PERSIST_ITEMTIME] Bánh tét / Bánh chưng
            if (timeBanhTet > 0) {
                player.itemTime.isUseBanhTet = true;
                player.itemTime.lastTimeUseBanhTet = nowItemTime - ((long) ItemTime.TIME_BANH - Math.min(timeBanhTet, (long) ItemTime.TIME_BANH));
            }
            if (timeBanhChung > 0) {
                player.itemTime.isUseBanhChung = true;
                player.itemTime.lastTimeUseBanhChung = nowItemTime - ((long) ItemTime.TIME_BANH - Math.min(timeBanhChung, (long) ItemTime.TIME_BANH));
            }
            if (ItemTime.isHolyWaterItem(holyWaterItemId) && holyWaterTime > 0) {
                holyWaterTime = Math.max(0L, Math.min(holyWaterTime, (long) ItemTime.TIME_HOLY_WATER));
                player.itemTime.isUseHolyWater = true;
                player.itemTime.holyWaterItemId = holyWaterItemId;
                player.itemTime.lastTimeUseHolyWater = nowItemTime - ((long) ItemTime.TIME_HOLY_WATER - holyWaterTime);
            }
            timeItem1820 = Math.max(0L, Math.min(timeItem1820, (long) ItemTime.TIME_ITEM_1820));
            player.itemTime.isUseItem1820 = timeItem1820 > 0;
            if (player.itemTime.isUseItem1820) {
                player.itemTime.lastTimeUseItem1820 = nowItemTime - ((long) ItemTime.TIME_ITEM_1820 - timeItem1820);
            }
            timeTrungThuCake = Math.max(0L, Math.min(timeTrungThuCake, (long) ItemTime.TIME_TRUNG_THU_CAKE));
            player.itemTime.isUseTrungThuCake = timeTrungThuCake > 0;
            if (player.itemTime.isUseTrungThuCake) {
                player.itemTime.itemIdTrungThuCake = itemIdTrungThuCake > 0 ? itemIdTrungThuCake : 890;
                player.itemTime.lastTimeUseTrungThuCake = nowItemTime - ((long) ItemTime.TIME_TRUNG_THU_CAKE - timeTrungThuCake);
            }
            timeTrungThuThapCam891 = Math.max(0L, Math.min(timeTrungThuThapCam891, (long) ItemTime.TIME_TRUNG_THU_CAKE));
            player.itemTime.isUseTrungThuThapCam891 = timeTrungThuThapCam891 > 0;
            if (player.itemTime.isUseTrungThuThapCam891) {
                player.itemTime.lastTimeUseTrungThuThapCam891 = nowItemTime - ((long) ItemTime.TIME_TRUNG_THU_CAKE - timeTrungThuThapCam891);
            }
            timeHopBanhTrungThu473 = Math.max(0L, Math.min(timeHopBanhTrungThu473, (long) ItemTime.TIME_TRUNG_THU_CAKE));
            player.itemTime.isUseHopBanhTrungThu473 = timeHopBanhTrungThu473 > 0;
            if (player.itemTime.isUseHopBanhTrungThu473) {
                player.itemTime.lastTimeUseHopBanhTrungThu473 = nowItemTime - ((long) ItemTime.TIME_TRUNG_THU_CAKE - timeHopBanhTrungThu473);
            }
            timeDuoiKhi1045 = Math.max(0L, Math.min(timeDuoiKhi1045, (long) ItemTime.TIME_DUOI_KHI_1045));
            player.itemTime.isUseDuoiKhi1045 = timeDuoiKhi1045 > 0;
            if (player.itemTime.isUseDuoiKhi1045) {
                player.itemTime.lastTimeUseDuoiKhi1045 = nowItemTime - ((long) ItemTime.TIME_DUOI_KHI_1045 - timeDuoiKhi1045);
            }
            player.itemTime.isUseKhiDotExp = timeKhiDotExp > 0;
            if (player.itemTime.isUseKhiDotExp) {
                player.itemTime.timeLengthKhiDotExp = timeKhiDotExp;
                player.itemTime.lastTimeUseKhiDotExp = nowItemTime;
            }
            // Nếu vì lý do nào đó cả 2 bánh cùng còn thời gian -> chỉ giữ loại còn nhiều hơn (tránh stack)
            if (player.itemTime.isUseBanhTet && player.itemTime.isUseBanhChung) {
                if (timeBanhTet >= timeBanhChung) {
                    player.itemTime.isUseBanhChung = false;
                } else {
                    player.itemTime.isUseBanhTet = false;
                }
            }

            safeClear(dataArray);

            //data nhiệm vụ
            dataArray = (JSONArray) JSONValue.parse(rs.getString("data_task"));
            TaskMain taskMain = TaskService.gI().getTaskMainById(player, Byte.parseByte(String.valueOf(dataArray.get(0))));
            taskMain.index = Byte.parseByte(String.valueOf(dataArray.get(1)));
            taskMain.subTasks.get(taskMain.index).count = Short.parseShort(String.valueOf(dataArray.get(2)));
            if (dataArray.size() > 3) {
                taskMain.lastTime = Long.parseLong(String.valueOf(dataArray.get(3)));
            } else {
                taskMain.lastTime = System.currentTimeMillis();
            }
            player.playerTask.taskMain = taskMain;
            safeClear(dataArray);

            //data nhiệm vụ hàng ngày
            dataArray = (JSONArray) JSONValue.parse(rs.getString("data_side_task"));
            String format = "dd-MM-yyyy";
            long receivedTime = Long.parseLong(String.valueOf(dataArray.get(1)));

            if (dataArray.size() > 6) {
                player.playerTask.sideTask.exchangePoints = Integer.parseInt(String.valueOf(dataArray.get(6)));
            }
            if (dataArray.size() > 7) {
                player.playerTask.sideTask.swapTargetId = Long.parseLong(String.valueOf(dataArray.get(7)));
            }
            if (dataArray.size() > 8) {
                player.playerTask.sideTask.swapTargetName = String.valueOf(dataArray.get(8));
            }
            if (dataArray.size() > 9) {
                player.playerTask.sideTask.swapDame = Integer.parseInt(String.valueOf(dataArray.get(9)));
            }
            if (dataArray.size() > 10) {
                player.playerTask.sideTask.swapHp = Integer.parseInt(String.valueOf(dataArray.get(10)));
            }
            if (dataArray.size() > 11) {
                player.playerTask.sideTask.swapKi = Integer.parseInt(String.valueOf(dataArray.get(11)));
            }
            if (dataArray.size() > 12) {
                player.playerTask.sideTask.swapCrit = Integer.parseInt(String.valueOf(dataArray.get(12)));
            }
            if (dataArray.size() > 13) {
                player.playerTask.sideTask.swapExpireTime = Long.parseLong(String.valueOf(dataArray.get(13)));
            }
            if (dataArray.size() > 14) {
                player.playerTask.sideTask.swapDef = Integer.parseInt(String.valueOf(dataArray.get(14)));
            }
            if (dataArray.size() > 15) {
                player.playerTask.sideTask.swapIgnoreCap = Boolean.parseBoolean(String.valueOf(dataArray.get(15)));
            }
            if (dataArray.size() > 16) {
                player.playerTask.sideTask.lastSwapTime = Long.parseLong(String.valueOf(dataArray.get(16)));
            }

            Date date = new Date(receivedTime);
            if (TimeUtil.formatTime(date, format).equals(TimeUtil.formatTime(new Date(), format))) {
                player.playerTask.sideTask.template = TaskService.gI().getSideTaskTemplateById(Integer.parseInt(String.valueOf(dataArray.get(0))));
                player.playerTask.sideTask.count = Integer.parseInt(String.valueOf(dataArray.get(2)));
                player.playerTask.sideTask.maxCount = Integer.parseInt(String.valueOf(dataArray.get(3)));
                player.playerTask.sideTask.leftTask = Integer.parseInt(String.valueOf(dataArray.get(4)));
                player.playerTask.sideTask.level = Integer.parseInt(String.valueOf(dataArray.get(5)));
                player.playerTask.sideTask.receivedTime = receivedTime;
            }
            if (player.playerTask.sideTask.hasSwapStats() && !player.playerTask.sideTask.isSwapActive()) {
                player.playerTask.sideTask.clearSwapStats();
            }
            safeClear(dataArray);

            //data trứng bư
            dataArray = (JSONArray) JSONValue.parse(rs.getString("data_mabu_egg"));
            if (!dataArray.isEmpty()) {
                player.mabuEgg = new MabuEgg(player, Long.parseLong(String.valueOf(dataArray.get(0))),
                        Long.parseLong(String.valueOf(dataArray.get(1))));
            }
            safeClear(dataArray);

            //data dua hau
            dataArray = (JSONArray) JSONValue.parse(rs.getString("data_duahau_egg"));
            if (!dataArray.isEmpty()) {
                player.DuaHauEgg = new DuaHauEgg(player, Long.parseLong(String.valueOf(dataArray.get(0))),
                        Long.parseLong(String.valueOf(dataArray.get(1))));
            }
            safeClear(dataArray);

            //data bùa
            dataArray = (JSONArray) JSONValue.parse(rs.getString("data_charm"));
            player.charms.tdTriTue = Long.parseLong(String.valueOf(dataArray.get(0)));
            player.charms.tdManhMe = Long.parseLong(String.valueOf(dataArray.get(1)));
            player.charms.tdDaTrau = Long.parseLong(String.valueOf(dataArray.get(2)));
            player.charms.tdOaiHung = Long.parseLong(String.valueOf(dataArray.get(3)));
            player.charms.tdBatTu = Long.parseLong(String.valueOf(dataArray.get(4)));
            player.charms.tdDeoDai = Long.parseLong(String.valueOf(dataArray.get(5)));
            player.charms.tdThuHut = Long.parseLong(String.valueOf(dataArray.get(6)));
            player.charms.tdDeTu = Long.parseLong(String.valueOf(dataArray.get(7)));
            player.charms.tdTriTue3 = Long.parseLong(String.valueOf(dataArray.get(8)));
            player.charms.tdTriTue4 = Long.parseLong(String.valueOf(dataArray.get(9)));
            safeClear(dataArray);

            //data skill
            dataArray = (JSONArray) JSONValue.parse(rs.getString("skills"));
            for (int i = 0; i < dataArray.size(); i++) {
                JSONArray dataSkill = (JSONArray) JSONValue.parse(String.valueOf(dataArray.get(i)));
                int tempId = Integer.parseInt(String.valueOf(dataSkill.get(0)));
                byte point = Byte.parseByte(String.valueOf(dataSkill.get(1)));
                Skill skill;
                if (point != 0) {
                    skill = SkillUtil.createSkill(tempId, point);
                } else {
                    skill = SkillUtil.createSkillLevel0(tempId);
                }
                skill.lastTimeUseThisSkill = Long.parseLong(String.valueOf(dataSkill.get(2)));
                if (dataSkill.size() > 3) {
                    skill.currLevel = Short.parseShort(String.valueOf(dataSkill.get(3)));
                }
                player.playerSkill.skills.add(skill);
            }
            safeClear(dataArray);

            //data skill shortcut
            dataArray = (JSONArray) JSONValue.parse(rs.getString("skills_shortcut"));
            for (int i = 0; i < dataArray.size(); i++) {
                player.playerSkill.skillShortCut[i] = Byte.parseByte(String.valueOf(dataArray.get(i)));
            }

            for (int i : player.playerSkill.skillShortCut) {
                if (player.playerSkill.getSkillbyId(i) != null && player.playerSkill.getSkillbyId(i).damage > 0) {
                    player.playerSkill.skillSelect = player.playerSkill.getSkillbyId(i);
                    break;
                }
            }
            if (player.playerSkill.skillSelect == null) {
                player.playerSkill.skillSelect = player.playerSkill.getSkillbyId(player.gender == ConstPlayer.TRAI_DAT
                        ? Skill.DRAGON : (player.gender == ConstPlayer.NAMEC ? Skill.DEMON : Skill.GALICK));
            }
            safeClear(dataArray);

            //notify
            player.notify = rs.getString("notify");
            // data pet
            JSONArray petData = (JSONArray) JSONValue.parse(rs.getString("pet"));
            if (!petData.isEmpty()) {
                dataArray = (JSONArray) JSONValue.parse(String.valueOf(petData.get(0)));
                Pet pet = new Pet(player);
                pet.id = -player.id;
                pet.typePet = Byte.parseByte(String.valueOf(dataArray.get(0)));
                pet.type = (byte) Integer.parseInt(String.valueOf(dataArray.get(0)));
                pet.gender = Byte.parseByte(String.valueOf(dataArray.get(1)));
                pet.name = String.valueOf(dataArray.get(2));
                player.fusion.typeFusion = Byte.parseByte(String.valueOf(dataArray.get(3)));
                player.fusion.lastTimeFusion = System.currentTimeMillis()
                        - (Fusion.TIME_FUSION - Integer.parseInt(String.valueOf(dataArray.get(4))));
                pet.status = Byte.parseByte(String.valueOf(dataArray.get(5)));

                // data chỉ số
                dataArray = (JSONArray) JSONValue.parse(String.valueOf(petData.get(1)));
                pet.nPoint.limitPower = Byte.parseByte(String.valueOf(dataArray.get(0)));
                pet.nPoint.power = Long.parseLong(String.valueOf(dataArray.get(1)));
                long petPowerLimit = pet.nPoint.getPowerLimit();
                if (petPowerLimit > 0 && pet.nPoint.power > petPowerLimit) {
                    pet.nPoint.power = petPowerLimit;
                }
                pet.nPoint.tiemNang = Long.parseLong(String.valueOf(dataArray.get(2)));
                pet.nPoint.stamina = Short.parseShort(String.valueOf(dataArray.get(3)));
                pet.nPoint.maxStamina = Short.parseShort(String.valueOf(dataArray.get(4)));
                pet.nPoint.hpg = Integer.parseInt(String.valueOf(dataArray.get(5)));
                pet.nPoint.mpg = Integer.parseInt(String.valueOf(dataArray.get(6)));
                pet.nPoint.dameg = Integer.parseInt(String.valueOf(dataArray.get(7)));
                pet.nPoint.defg = Integer.parseInt(String.valueOf(dataArray.get(8)));
                pet.nPoint.critg = Integer.parseInt(String.valueOf(dataArray.get(9)));
                int hp = Integer.parseInt(String.valueOf(dataArray.get(10)));
                int mp = Integer.parseInt(String.valueOf(dataArray.get(11)));

                //data body
                dataArray = (JSONArray) JSONValue.parse(String.valueOf(petData.get(2)));
                for (int i = 0; i < dataArray.size(); i++) {
                    Item item;
                    JSONArray dataItem = (JSONArray) JSONValue.parse(String.valueOf(dataArray.get(i)));
                    short tempId = Short.parseShort(String.valueOf(dataItem.get(0)));
                    if (tempId != -1) {
                        item = ItemService.gI().createNewItem(tempId, Integer.parseInt(String.valueOf(dataItem.get(1))));
                        JSONArray options = (JSONArray) JSONValue.parse(String.valueOf(dataItem.get(2)).replaceAll("\"", ""));
                        for (int j = 0; j < options.size(); j++) {
                            JSONArray opt = (JSONArray) JSONValue.parse(String.valueOf(options.get(j)));
                            item.itemOptions.add(new Item.ItemOption(Integer.parseInt(String.valueOf(opt.get(0))),
                                    Integer.parseInt(String.valueOf(opt.get(1)))));
                        }
                        item.createTime = Long.parseLong(String.valueOf(dataItem.get(3)));
                        if (item.template.id == 2132) {
                            SimpleDateFormat formatter = new SimpleDateFormat("dd/MM/yyyy");

                            try {
                                Date currentDate = new Date(item.createTime);
                                Date startDate = formatter.parse("15/03/2024");
                                Date endDate = formatter.parse("28/03/2024");
                                if (currentDate.compareTo(startDate) >= 0 && currentDate.compareTo(endDate) <= 0) {
                                    System.out.println("Thu hồi cải trang rồng lộn bug.");
                                    item = ItemService.gI().createItemNull();
                                }
                            } catch (ParseException e) {
                            }
                        }
                        if (ItemService.gI().isOutOfDateTime(item)) {
                            item = ItemService.gI().createItemNull();
                        }
                    } else {
                        item = ItemService.gI().createItemNull();
                    }
                    pet.inventory.itemsBody.add(item);
                }
                int requiredSize;
                switch (pet.typePet) {
                    case 2: // Uub
                    case 3: // kid beer
                    case 4: // kid jiren
                    case 5: //kid Kakarot
                        requiredSize = 9;
                        break;
                    default:
                        requiredSize = 7;
                        break;
                }
                while (pet.inventory.itemsBody.size() < requiredSize) {
                    pet.inventory.itemsBody.add(ItemService.gI().createItemNull());
                }
                // data skills
                dataArray = (JSONArray) JSONValue.parse(String.valueOf(petData.get(3)));
                for (int i = 0; i < dataArray.size(); i++) {
                    JSONArray skillTemp = (JSONArray) JSONValue.parse(String.valueOf(dataArray.get(i)));
                    int tempId = Integer.parseInt(String.valueOf(skillTemp.get(0)));
                    byte point = Byte.parseByte(String.valueOf(skillTemp.get(1)));
                    Skill skill;
                    if (point != 0) {
                        skill = SkillUtil.createSkill(tempId, point);
                    } else {
                        skill = SkillUtil.createSkillLevel0(tempId);
                    }
                    if (skillTemp.size() > 3) {
                        skill.lastTimeUseThisSkill = Long.parseLong(String.valueOf(skillTemp.get(2)));
                    }
                    if (skillTemp.size() > 3) {
                        skill.currLevel = Short.parseShort(String.valueOf(skillTemp.get(3)));
                    }
                    switch (skill.template.id) {
                        case Skill.KAMEJOKO, Skill.MASENKO, Skill.ANTOMIC ->
                            skill.coolDown = 1000;
                    }
                    pet.playerSkill.skills.add(skill);
                }

                int maxSkillCount = 4;
                if (pet.typePet == 3 || pet.typePet == 4) {
                    maxSkillCount = 5;
                }
                while (pet.playerSkill.skills.size() < maxSkillCount) {
                    pet.playerSkill.skills.add(SkillUtil.createSkillLevel0(-1));
                }

                pet.nPoint.hp = hp;
                pet.nPoint.mp = mp;
                player.pet = pet;
            }

            //Data bảo vệ tài khoản
            try {
                dataArray = (JSONArray) JSONValue.parse(rs.getString("baovetaikhoan"));
                player.mbv = Integer.parseInt(dataArray.get(0).toString());
                player.baovetaikhoan = Boolean.parseBoolean(dataArray.get(1).toString());
                player.mbvtime = Long.parseLong(dataArray.get(2).toString());
            } catch (Exception e) {
                player.mbv = 0;
                player.baovetaikhoan = false;
                player.mbvtime = System.currentTimeMillis();
            }

            // data rada card
            dataArray = (JSONArray) JSONValue.parse(rs.getString("data_card"));
            for (int i = 0; i < dataArray.size(); i++) {
                JSONObject obj = (JSONObject) dataArray.get(i);
                player.Cards.add(new Card(Short.parseShort(obj.get("id").toString()), Byte.parseByte(obj.get("amount").toString()), Byte.parseByte(obj.get("max").toString()), Byte.parseByte(obj.get("level").toString()), loadOptionCard((JSONArray) JSONValue.parse(obj.get("option").toString())), Byte.parseByte(obj.get("used").toString())));
            }
            safeClear(dataArray);

            //data PK Commeson
            player.lastPkCommesonTime = rs.getLong("lasttimepkcommeson");

            //Data BDKB
            try {
                dataArray = (JSONArray) JSONValue.parse(rs.getString("bandokhobau"));
                player.timesPerDayBDKB = Integer.parseInt(dataArray.get(0).toString());
                player.lastTimeJoinBDKB = Long.parseLong(dataArray.get(1).toString());
            } catch (Exception e) {
                player.timesPerDayBDKB = 0;
                player.lastTimeJoinBDKB = System.currentTimeMillis();
            }

            //Data doanh trại
            player.lastTimeJoinDT = rs.getLong("doanhtrai");

            //Data CDRD
            try {
                dataArray = (JSONArray) JSONValue.parse(rs.getString("conduongrandoc"));
                player.joinCDRD = Boolean.parseBoolean(dataArray.get(0).toString());
                player.lastTimeJoinCDRD = Long.parseLong(dataArray.get(1).toString());
                player.talkToThuongDe = Boolean.parseBoolean(dataArray.get(2).toString());
                player.talkToThanMeo = Boolean.parseBoolean(dataArray.get(2).toString());
                if (player.clan.ConDuongRanDoc == null || player.lastTimeJoinCDRD != player.clan.lastTimeOpenConDuongRanDoc) {
                    player.joinCDRD = false;
                    player.talkToThuongDe = false;
                    player.talkToThanMeo = false;
                }
            } catch (Exception e) {
                player.joinCDRD = false;
                player.lastTimeJoinCDRD = 0;
                player.talkToThuongDe = false;
                player.talkToThanMeo = false;
            }

            // Sư phụ không tấn công
            try {
                player.doesNotAttack = rs.getBoolean("masterDoesAttack");
                player.lastTimePlayerNotAttack = System.currentTimeMillis();
            } catch (Exception e) {
                player.doesNotAttack = false;
                player.lastTimePlayerNotAttack = System.currentTimeMillis();
            }

            //data Nhận Thỏi Vàng
            try {
                dataArray = (JSONArray) JSONValue.parse(rs.getString("nhanthoivang"));
                player.danhanthoivang = Boolean.parseBoolean(dataArray.get(0).toString());
                player.lastRewardGoldBarTime = Long.parseLong(dataArray.get(1).toString());
            } catch (Exception e) {
                player.danhanthoivang = false;
                player.lastRewardGoldBarTime = 0;
            }

            //data Rương gỗ
            try {
                dataArray = (JSONArray) JSONValue.parse(rs.getString("ruonggo"));
                player.levelWoodChest = Integer.parseInt(dataArray.get(0).toString());
                player.goldChallenge = Long.parseLong(dataArray.get(1).toString());
                player.rubyChallenge = Long.parseLong(dataArray.get(2).toString());
                player.lastTimeRewardWoodChest = Long.parseLong(dataArray.get(3).toString());
                player.lastTimePKDHVT23 = Long.parseLong(dataArray.get(4).toString());
            } catch (Exception e) {
                player.levelWoodChest = 0;
                player.goldChallenge = 50000000;
                player.rubyChallenge = 100;
                player.lastTimeRewardWoodChest = System.currentTimeMillis();
                player.lastTimePKDHVT23 = 0;
            }

            //data Siêu Thần Thủy
            try {
                dataArray = (JSONArray) JSONValue.parse(rs.getString("sieuthanthuy"));
                player.winSTT = Boolean.parseBoolean(dataArray.get(0).toString());
                player.lastTimeWinSTT = Long.parseLong(dataArray.get(1).toString());
                player.callBossPocolo = Boolean.parseBoolean(dataArray.get(2).toString());
            } catch (Exception e) {
            }

            //data Võ đài sinh tử
            try {
                dataArray = (JSONArray) JSONValue.parse(rs.getString("vodaisinhtu"));
                player.haveRewardVDST = Boolean.parseBoolean(dataArray.get(0).toString());
                player.thoiVangVoDaiSinhTu = Integer.parseInt(dataArray.get(1).toString());
                player.lastTimePKVoDaiSinhTu = Long.parseLong(dataArray.get(2).toString());
                player.timePKVDST = Long.parseLong(dataArray.get(3).toString());
            } catch (Exception e) {
            }

            //Thời gian gọi rồng
            player.lastTimeShenronAppeared = rs.getLong("rongxuong");

            int evPoint = rs.getInt("event_point");
            // ✅ FIX: Load DB phải set giá trị tuyệt đối
            player.event.setEventPointValue(evPoint);

            //data item event
            try {
                dataArray = (JSONArray) JSONValue.parse(rs.getString("data_item_event"));
                player.itemEvent.remainingTVGSCount = Integer.parseInt(dataArray.get(0).toString());
                player.itemEvent.lastTVGSTime = Long.parseLong(dataArray.get(1).toString());
                player.itemEvent.remainingHHCount = Integer.parseInt(dataArray.get(2).toString());
                player.itemEvent.lastHHTime = Long.parseLong(dataArray.get(3).toString());
                player.itemEvent.remainingBNCount = Integer.parseInt(dataArray.get(4).toString());
                player.itemEvent.lastBNTime = Long.parseLong(dataArray.get(5).toString());
                player.itemEvent.remainingBanhQuyCount = Integer.parseInt(dataArray.get(6).toString());
                player.itemEvent.lastItemBanhQuy = Long.parseLong(dataArray.get(7).toString());
                player.itemEvent.remainingKeoNguoiTuyetCount = Integer.parseInt(dataArray.get(8).toString());
                player.itemEvent.lastItemKeoNguoiTuyet = Long.parseLong(dataArray.get(9).toString());
                player.itemEvent.remainingCaTuyetCount = Integer.parseInt(dataArray.get(10).toString());
                player.itemEvent.lastItemCaTuyet = Long.parseLong(dataArray.get(11).toString());
                player.itemEvent.remainingChuongDongCount = Integer.parseInt(dataArray.get(12).toString());
                player.itemEvent.lastItemChuongDong = Long.parseLong(dataArray.get(13).toString());
                player.itemEvent.remainingKeoDuongCount = Integer.parseInt(dataArray.get(14).toString());
                player.itemEvent.lastItemKeoDuong = Long.parseLong(dataArray.get(15).toString());
            } catch (Exception e) {
                player.itemEvent.remainingTVGSCount = 0;
                player.itemEvent.lastTVGSTime = 0;
                player.itemEvent.remainingHHCount = 0;
                player.itemEvent.lastHHTime = 0;
                player.itemEvent.remainingBNCount = 0;
                player.itemEvent.lastBNTime = 0;
                player.itemEvent.remainingBanhQuyCount = 0;
                player.itemEvent.lastItemBanhQuy = 0;
                player.itemEvent.remainingCaTuyetCount = 0;
                player.itemEvent.lastItemCaTuyet = 0;
                player.itemEvent.remainingChuongDongCount = 0;
                player.itemEvent.lastItemChuongDong = 0;
                player.itemEvent.remainingKeoDuongCount = 0;
                player.itemEvent.lastItemKeoDuong = 0;
                player.itemEvent.remainingKeoNguoiTuyetCount = 0;
                player.itemEvent.lastItemKeoNguoiTuyet = 0;

            }
            //data luyện tập
            try {
                dataArray = (JSONArray) JSONValue.parse(rs.getString("data_luyentap"));
                player.levelLuyenTap = Integer.parseInt(dataArray.get(0).toString());
                player.dangKyTapTuDong = Boolean.parseBoolean(dataArray.get(1).toString());
                player.mapIdDangTapTuDong = Integer.parseInt(dataArray.get(2).toString());
                player.tnsmLuyenTap = Integer.parseInt(dataArray.get(3).toString());
                player.lastTimeOffline = Long.parseLong(dataArray.get(4).toString());
                if (dataArray.size() > 5) {
                    player.traning.setTop(Integer.parseInt(dataArray.get(5).toString()));
                    player.traning.setTime(Integer.parseInt(dataArray.get(6).toString()));
                    player.traning.setLastTime(Long.parseLong(dataArray.get(7).toString()));
                    player.traning.setLastTop(Integer.parseInt(dataArray.get(8).toString()));
                    player.traning.setLastRewardTime(Long.parseLong(dataArray.get(9).toString()));
                }
            } catch (Exception e) {
                player.levelLuyenTap = 0;
                player.dangKyTapTuDong = false;
                player.mapIdDangTapTuDong = -1;
                player.tnsmLuyenTap = 0;
                player.lastTimeOffline = System.currentTimeMillis();
            }

            //data nhiệm vụ bang hàng ngày
            try {
                dataArray = (JSONArray) JSONValue.parse(rs.getString("data_clan_task"));
                format = "dd-MM-yyyy";
                receivedTime = Long.parseLong(String.valueOf(dataArray.get(1)));
                date = new Date(receivedTime);
                if (TimeUtil.formatTime(date, format).equals(TimeUtil.formatTime(new Date(), format))) {
                    player.playerTask.clanTask.template = TaskService.gI().getClanTaskTemplateById(Integer.parseInt(String.valueOf(dataArray.get(0))));
                    player.playerTask.clanTask.count = Integer.parseInt(String.valueOf(dataArray.get(2)));
                    player.playerTask.clanTask.maxCount = Integer.parseInt(String.valueOf(dataArray.get(3)));
                    player.playerTask.clanTask.leftTask = Integer.parseInt(String.valueOf(dataArray.get(4)));
                    player.playerTask.clanTask.level = Integer.parseInt(String.valueOf(dataArray.get(5)));
                    player.playerTask.clanTask.receivedTime = receivedTime;
                }
            } catch (Exception e) {
            }

            // data vip
            String dataVipString = rs.getString("data_vip");

            try {
                if (dataVipString != null && !dataVipString.isEmpty()) {
                    dataArray = (JSONArray) JSONValue.parse(dataVipString);
                }
                if (dataArray == null) {
                    player.timesPerDayCuuSat = 0;
                    player.lastTimeCuuSat = 0L;
                    player.nhanDeTuNangVIP = false;
                    player.nhanVangNangVIP = false;
                    player.nhanSKHVIP = false;
                    player.vip = 0;
                    player.timevip = 0L;
                    player.vipPurchaseCount = 0;
                    //   System.err.println("DEBUG: data_vip is null or empty, initializing with default values for player " + player.name);
                } else {
                    player.timesPerDayCuuSat = Integer.parseInt(String.valueOf(dataArray.get(0)));
                    player.lastTimeCuuSat = Long.parseLong(String.valueOf(dataArray.get(1)));
                    player.nhanDeTuNangVIP = Boolean.parseBoolean(String.valueOf(dataArray.get(2)));
                    player.nhanVangNangVIP = Boolean.parseBoolean(String.valueOf(dataArray.get(3)));
                    if (dataArray.size() > 7) {
                        player.nhanSKHVIP = Boolean.parseBoolean(String.valueOf(dataArray.get(4)));
                        player.vip = Byte.parseByte(dataArray.get(5).toString());
                        player.timevip = Long.parseLong(String.valueOf(dataArray.get(6)).toString());
                        player.vipPurchaseCount = Integer.parseInt(String.valueOf(dataArray.get(7)));
                    } else {
                        //   System.err.println("DEBUG: data_vip for player " + player.name + " is old format (size " + dataArray.size() + "), initializing new fields with default values.");
                        player.nhanSKHVIP = false;
                        player.vipPurchaseCount = 0;
                    }
                }

            } catch (Exception e) {
                //  System.err.println("Lỗi khi đọc data_vip cho player " + player.name + ": " + e.getMessage());
                player.timesPerDayCuuSat = 0;
                player.lastTimeCuuSat = 0L;
                player.nhanDeTuNangVIP = false;
                player.nhanVangNangVIP = false;
                player.nhanSKHVIP = false;
                player.vip = 0;
                player.timevip = 0L;
                player.vipPurchaseCount = 0;
            }

            try {
                dataArray = (JSONArray) JSONValue.parse(rs.getString("data_event"));

                if (dataArray != null && dataArray.size() >= 10) {
                    player.eventPointType1 = Integer.parseInt(String.valueOf(dataArray.get(0)));
                    player.eventPointType2 = Integer.parseInt(String.valueOf(dataArray.get(1)));
                    player.eventPointType3 = Integer.parseInt(String.valueOf(dataArray.get(2)));
                    player.eventPointType4 = Integer.parseInt(String.valueOf(dataArray.get(3)));
                    player.eventPointType5 = Integer.parseInt(String.valueOf(dataArray.get(4)));
                    player.eventPointType6 = Integer.parseInt(String.valueOf(dataArray.get(5)));

                    // Gán giá trị cho các biến boolean kiểm tra phần thưởng
                    player.checkDailyReward = Boolean.parseBoolean(String.valueOf(dataArray.get(6)));
                    player.checkTopReward1 = Boolean.parseBoolean(String.valueOf(dataArray.get(7)));
                    player.checkTopReward2 = Boolean.parseBoolean(String.valueOf(dataArray.get(8)));
                    player.checkTopReward3 = Boolean.parseBoolean(String.valueOf(dataArray.get(9)));
                } else {
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
            try {
                dataArray = (JSONArray) JSONValue.parse(rs.getString("LearnSkill"));
                player.LearnSkill.Time = Long.parseLong(String.valueOf(dataArray.get(0)));
                player.LearnSkill.ItemTemplateSkillId = Short.parseShort(String.valueOf(dataArray.get(1)));
                player.LearnSkill.Potential = Integer.parseInt(String.valueOf(dataArray.get(2)));

            } catch (Exception e) {
            }
            //data super rank
            SuperRankDAO.loadData(player);

            if (Util.isAfterMidnight(player.superRank.lastPKTime)) {
                if (player.superRank.ticket < 3) {
                    player.superRank.ticket++;
                }
                player.superRank.lastPKTime = System.currentTimeMillis();
            }

            //data achievement
            try {
                dataArray = (JSONArray) JSONValue.parse(rs.getString("data_achievement"));
                for (int i = 0; i < Manager.ACHIEVEMENT_TEMPLATE.size(); i++) {
                    AchievementQuest aq;
                    if (i < dataArray.size()) {
                        JSONArray data = (JSONArray) JSONValue.parse(dataArray.get(i).toString());
                        aq = new AchievementQuest(Long.parseLong(data.get(0).toString()), Boolean.parseBoolean(data.get(1).toString()));
                    } else {
                        aq = new AchievementQuest(0, false);
                    }
                    player.achievement.add(aq);
                }
                safeClear(dataArray);
            } catch (Exception e) {
            }

            //Giftcode
            try {
                dataArray = (JSONArray) JSONValue.parse(rs.getString("giftcode"));
                for (Object code : dataArray) {
                    player.giftCode.add((String) code);
                }
                safeClear(dataArray);
            } catch (Exception e) {
            }
            try {
                player.firstTimeLogin = rs.getTimestamp("firstTimeLogin");
            } catch (Exception e) {
            }
            try {
                dataArray = (JSONArray) JSONValue.parse(rs.getString("BoughtSkill"));
                for (Object idSkill : dataArray) {
                    player.BoughtSkill.add(((Long) idSkill).intValue());
                }
                safeClear(dataArray);
            } catch (Exception e) {
                // dữ liệu BoughtSkill lỗi -> bỏ qua, không làm crash login
                Logger.logException(MrBlue.class, e, "Lỗi BoughtSkill của player: " + player.name);
            }
            try {
                dataArray = (JSONArray) JSONValue.parse(rs.getString("dataBadges"));

                for (int i = 0; i < dataArray.size(); i++) {
                    JSONObject obj = (JSONObject) dataArray.get(i);

                    int idBadges = Integer.parseInt(obj.get("idBadGes").toString());
                    long timeOfUseBadges = Long.parseLong(obj.get("timeofUseBadges").toString());
                    boolean isUse = Boolean.parseBoolean(String.valueOf(obj.get("isUse")));

                    player.dataBadges.add(new BadgesData(idBadges, timeOfUseBadges, isUse));
                }
                safeClear(dataArray);
            } catch (Exception ex) {
            }

            try {
                dataArray = (JSONArray) JSONValue.parse(rs.getString("dataTaskBadges"));

                for (int i = 0; i < dataArray.size(); i++) {
                    JSONObject obj = (JSONObject) dataArray.get(i);

                    BadgesTask data = new BadgesTask();
                    data.id = Integer.parseInt(obj.get("id").toString());
                    data.count = Integer.parseInt(obj.get("count").toString());
                    data.countMax = Integer.parseInt(obj.get("countMax").toString());
                    data.idBadgesReward = Integer.parseInt(obj.get("idBadgesReward").toString());
                    if (obj.get("lastTimeUpdate") != null) {
                        data.lastTimeUpdate = Long.parseLong(obj.get("lastTimeUpdate").toString());
                    } else {
                        data.lastTimeUpdate = 0L;
                    }
                    player.dataTaskBadges.add(data);
                }
                safeClear(dataArray);
                BadgesTaskService.syncTaskTemplates(player);
            } catch (Exception ex) {
                BadgesTaskService.createAndResetTask(player);
            }
            try {
                dataArray = (JSONArray) JSONValue.parse(rs.getString("dailyGift"));
                if (dataArray.size() < 2) {
                    DailyGiftService.addAndReset(player);
                } else {
                    for (int i = 0; i < dataArray.size(); i++) {
                        JSONObject obj = (JSONObject) dataArray.get(i);
                        DailyGiftData data = new DailyGiftData();
                        data.id = Byte.parseByte(obj.get("id").toString());
                        data.daNhan = Boolean.parseBoolean(obj.get("daNhan").toString());
                        player.dailyGiftData.add(data);
                    }
                }
                safeClear(dataArray);
            } catch (Exception ex) {
                DailyGiftService.addAndReset(player);
            }
            // Data KOL
            try {
                String kolJson = rs.getString("nhiem_vu_kol");
                if (kolJson != null && !kolJson.isEmpty()) {
                    KOLProgressData kolData = new Gson().fromJson(kolJson, KOLProgressData.class);
                    if (kolData != null) {
                        player.kolQuestStage = kolData.kolQuestStage;
                        player.kolVIPQuestStage = kolData.kolVIPQuestStage;
                        player.destronGas70CompletionCount = kolData.destronGas70CompletionCount;
                        player.martialArtsTournamentWins = kolData.martialArtsTournamentWins;
                        player.dailySuperHardQuestCompletionCount = kolData.dailySuperHardQuestCompletionCount;
                        player.bossBabyDefeatParticipationCount = kolData.bossBabyDefeatParticipationCount;
                        player.monsterKillCountAutoTrain = (int) kolData.monsterKillCountAutoTrain;
                        player.dailyDrop674From1820 = kolData.dailyDrop674From1820;
                        player.lastResetDailyDrop674From1820 = kolData.lastResetDailyDrop674From1820;
                        player.resetDailyDrop674From1820IfNeed();
                    } else {
                        throw new Exception("kolData null");
                    }
                }
            } catch (Exception e) {
                System.err.println("Lỗi khi đọc dữ liệu KOL từ database cho player: " + e.getMessage());
                e.printStackTrace();
                player.kolQuestStage = 1;
                player.kolVIPQuestStage = 1;
                player.destronGas70CompletionCount = 0;
                player.martialArtsTournamentWins = 0;
                player.dailySuperHardQuestCompletionCount = 0;
                player.bossBabyDefeatParticipationCount = 0;
                player.monsterKillCountAutoTrain = 0;
                player.dailyDrop674From1820 = 0;
                player.lastResetDailyDrop674From1820 = 0L;
            }

            PlayerService.gI().dailyLogin(player);// RESET DATA KHI QUA 12H ĐÊM
            if (player.getSession() != null && player.getSession().actived && player.getSession().vnd < 0) {
                player.getSession().actived = false;
                player.getSession().vnd = 0;
            }
            player.nPoint.hp = plHp;
            player.nPoint.mp = plMp;
            player.idMark.setLoadedAllDataPlayer(true);
        } catch (Exception e) {
            if (player != null) {
                player.dispose();
                player = null;
            }
            e.printStackTrace();
        }
        return player;
    }

    public static List<OptionCard> loadOptionCard(JSONArray json) {
        List<OptionCard> ops = new ArrayList<>();
        try {
            for (Object o : json) {
                JSONObject ob = (JSONObject) o;
                if (ob != null) {
                    ops.add(new OptionCard(Integer.parseInt(ob.get("id").toString()), Integer.parseInt(ob.get("param").toString()), Byte.parseByte(ob.get("active").toString())));
                }
            }
        } catch (NumberFormatException e) {
        }
        return ops;
    }
}
