package nro.models.services_dungeon;

import nro.models.consts.ConstNpc;
import nro.models.player.Player;
import nro.models.map.service.MapService;
import nro.models.services.Service;
import nro.models.map.service.ChangeMapService;
import nro.models.utils.Util;
import java.util.List;
import nro.models.map.Zone;
import nro.models.npc.Npc;
import nro.models.map.service.NpcService;
import nro.models.utils.TimeUtil;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 *
 * @author By Đức Đẹp Trai
 * 
 */

public class MajinBuuService {

    public static final byte HOUR_OPEN_MAP_MABU = 12;
    public static final byte HOUR_OPEN_MAP_MABU_2 = 14;
    public static final byte HOUR_OPEN_MAP_MABU_3 = 22;
    public static final String HOURS_OPEN_MAP_MABU_TEXT = "12h, 14h và 22h";
    public static final int AVAILABLE = 13;

    private static MajinBuuService instance;
    private final Map<Long, Long> lastTimeNotifyCloseMapMabu = new ConcurrentHashMap<>();

    public static MajinBuuService gI() {
        if (instance == null) {
            instance = new MajinBuuService();
        }
        return instance;
    }

    public Npc getNpcOsin(Player player) {
        for (Npc npc : player.zone.map.npcs) {
            if (npc.tempId == 44) {
                return npc;
            }
        }
        return null;
    }

    public Npc getNpcBabiday(Player player) {
        for (Npc npc : player.zone.map.npcs) {
            if (npc.tempId == 46) {
                return npc;
            }
        }
        return null;
    }

    public Npc getNpcBabiday(Zone zone) {
        for (Npc npc : zone.map.npcs) {
            if (npc.tempId == 46) {
                return npc;
            }
        }
        return null;
    }

    public void joinMapMabu(Player player) {
        boolean changed = false;
        if (player.clan != null) {
            List<Player> players = player.zone.getPlayers();
            for (Player pl : players) {
                if (pl.clan != null && !player.equals(pl) && player.clan.equals(pl.clan) && !player.isBoss) {
                    Service.gI().changeFlag(player, Util.nextInt(9, 10));
                    changed = true;
                    break;
                }
            }
        }
        if (!changed && !player.isBoss) {
            Service.gI().changeFlag(player, Util.nextInt(9, 10));
        }
    }

    public void xuongTangDuoi(Player player) {
        NpcService.gI().createMenuConMeo(player, ConstNpc.MENU_XUONG_TANG_DUOI, player.cFlag == 9 ? 4390 : 4388, "Mau đi với ta xuống tầng tiếp theo", "OK");
    }

    public void goHome(Player player) {
        if (player.goHome && Util.canDoWithTime(player.lastUpdateGohomeTime, 3000)) {
            if (player.timeGohome == 30) {
                NpcService.gI().createMenuConMeo(player, -1, 4390, "Trận chiến đã kết thúc, chúng ta phải rời khỏi đây ngay", "OK");
            }
            if (player.timeGohome > 0) {
                Service.gI().sendThongBao(player, "Về nhà sau " + player.timeGohome + " giây nữa");
            }
            player.timeGohome -= 3;
            if (player.timeGohome <= 0) {
                ChangeMapService.gI().changeMapBySpaceShip(player, player.gender + 21, -1, 250);
                player.goHome = false;
            }
            player.lastUpdateGohomeTime = System.currentTimeMillis();
        }
    }

    public void update(Player player) {
        if (player == null || player.zone == null || !player.isPl()) {
            return;
        }
        if (!MapService.gI().isMapMaBu(player.zone.map.mapId)) {
            lastTimeNotifyCloseMapMabu.remove(player.id);
            return;
        }
        try {
            int secondsLeft = TimeUtil.getSecondsLeftMapMabu();
            if (secondsLeft <= 0) {
                kickOutMapMabu(player);
                return;
            }
            notifyTimeLeftMapMabu(player, secondsLeft);
            if (Util.isTrue(1, 100) && player.cFlag == 9) {
                Npc babiday = getNpcBabiday(player);
                if (babiday != null) {
                    babiday.npcChat(player.zone, "Úm bala xì bùa " + player.name);
                }
                Service.gI().sendThongBao(player, "Bạn đã bị Babiđây thôi miên");
                Service.gI().changeFlag(player, 10);
            }
            if (Util.isTrue(1, 50) && player.cFlag == 10) {
                Npc osin = getNpcOsin(player);
                if (osin != null) {
                    osin.npcChat(player.zone, "Úm bala xì bùa hóa giải cho " + player.name);
                }
                Service.gI().sendThongBao(player, "Bạn đã được Ôsin giải bùa mê");
                Service.gI().changeFlag(player, 9);
            }
        } catch (Exception ignored) {
        }

    }

    private void kickOutMapMabu(Player player) {
        lastTimeNotifyCloseMapMabu.remove(player.id);
        player.goHome = false;
        player.timeGohome = 0;
        Service.gI().sendThongBao(player, "Đã hết thời gian tham gia, bạn bị đưa ra khỏi khu vực phó bản");
        ChangeMapService.gI().changeMapBySpaceShip(player, player.gender + 21, -1, 250);
    }

    private void notifyTimeLeftMapMabu(Player player, int secondsLeft) {
        int notifyDelay = getNotifyDelayMapMabu(secondsLeft);
        if (notifyDelay <= 0) {
            return;
        }
        long now = System.currentTimeMillis();
        Long lastTime = lastTimeNotifyCloseMapMabu.get(player.id);
        if (lastTime == null || now - lastTime >= notifyDelay) {
            lastTimeNotifyCloseMapMabu.put(player.id, now);
            Service.gI().sendThongBao(player, "Còn " + formatSecondsLeft(secondsLeft) + " nữa phó bản sẽ đóng");
        }
    }

    private int getNotifyDelayMapMabu(int secondsLeft) {
        if (secondsLeft <= 10) {
            return 1000;
        }
        if (secondsLeft <= 30) {
            return 10000;
        }
        if (secondsLeft <= 300) {
            return 60000;
        }
        if (secondsLeft <= 3000) {
            return 600000;
        }
        return -1;
    }

    private String formatSecondsLeft(int secondsLeft) {
        if (secondsLeft >= 60) {
            int minutes = secondsLeft / 60;
            int seconds = secondsLeft % 60;
            if (seconds > 0) {
                return minutes + " phút " + seconds + " giây";
            }
            return minutes + " phút";
        }
        return secondsLeft + " giây";
    }
}
