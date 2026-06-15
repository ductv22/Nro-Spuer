package nro.models.services;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import nro.models.boss.Boss;
import nro.models.boss.sieu_hang.Rival;
import nro.models.consts.BossStatus;
import nro.models.consts.ConstPlayer;
import nro.models.map.Map;
import nro.models.map.Zone;
import nro.models.map.service.ChangeMapService;
import nro.models.map.service.MapService;
import nro.models.matches.DHVT;
import nro.models.player.Player;
import nro.models.server.Maintenance;
import nro.models.utils.Functions;
import nro.models.utils.Util;

/**
 * Võ đài thách đấu dùng riêng cho chức năng Điểm / Hoán đổi ở NPC Vados.
 * Không thay đổi xếp hạng Siêu Hạng, chỉ dùng map 113 để quyết định kết quả hoán đổi.
 */
public final class SideTaskSwapMatch implements Runnable {

    private static final Set<Long> FIGHTING = ConcurrentHashMap.newKeySet();
    private static final ExecutorService THREAD_POOL = Executors.newFixedThreadPool(1);

    public static final class TargetInfo {
        public long id;
        public String name;
        public int rank;
        public long dame;
        public long hp;
        public long ki;
        public long def;
        public long crit;

        public boolean hasStats() {
            return dame > 0 || hp > 0 || ki > 0 || def > 0 || crit > 0;
        }
    }

    private Zone zone;
    private Player player;
    private Player targetData;
    private TargetInfo targetInfo;
    private Boss rival;
    private boolean running;
    private boolean finished;
    private int timeUp;
    private int timeDown = 180;
    private int error;

    private SideTaskSwapMatch(Player player, Player targetData, TargetInfo targetInfo, Zone zone) throws Exception {
        this.player = player;
        this.targetData = targetData;
        this.targetInfo = targetInfo;
        this.zone = zone;
        this.player.isPKDHVT = true;
        this.rival = new Rival(player, targetData);
        this.rival.zoneFinal = zone;
        updateZoneInfo();
    }

    public static boolean start(Player player, Player targetData, TargetInfo targetInfo) {
        if (player == null || targetData == null || targetInfo == null || player.zone == null) {
            return false;
        }
        if (!FIGHTING.add(player.id)) {
            return false;
        }
        try {
            Zone zone = getFreeZone113();
            if (zone == null) {
                FIGHTING.remove(player.id);
                return false;
            }
            SideTaskSwapMatch match = new SideTaskSwapMatch(player, targetData, targetInfo, zone);
            match.startInternal();
            return true;
        } catch (Exception e) {
            FIGHTING.remove(player.id);
            e.printStackTrace();
            return false;
        }
    }

    public static boolean isFighting(long playerId) {
        return FIGHTING.contains(playerId);
    }

    private static Zone getFreeZone113() {
        Map map = MapService.gI().getMapById(113);
        if (map == null || map.zones == null || map.zones.isEmpty()) {
            return null;
        }
        for (Zone z : map.zones) {
            if (z != null && !z.isCompeting) {
                return z;
            }
        }
        return null;
    }

    private void updateZoneInfo() {
        this.zone.isCompeting = true;
        this.zone.rank1 = -1;
        this.zone.rank2 = targetInfo != null ? targetInfo.rank : -1;
        this.zone.rankName1 = player.name;
        this.zone.rankName2 = targetInfo != null ? targetInfo.name : null;
    }

    private void startInternal() {
        running = true;
        ChangeMapService.gI().changeMapYardrat(player, zone, 334, 264);

        // changeMap/exitMap có thể tự set isPKDHVT=false khi rời map cũ.
        // Vì vậy phải bật lại sau khi đã chuyển vào võ đài, nếu không trận sẽ không chốt kết quả đúng.
        player.isPKDHVT = true;
        player.lostByDeath = false;
        player.idMark.setMenuType(-1);
        player.idMark.setIndexMenu(-1);

        Service.gI().sendThongBao(player, "Bạn được đưa tới võ đài hoán đổi. Hãy đánh bại đối thủ để có cơ hội nhận 100% chỉ số.");
        THREAD_POOL.submit(this);
    }

    @Override
    public void run() {
        while (!Maintenance.isRunning && running) {
            long start = System.currentTimeMillis();
            try {
                update();
            } catch (Exception e) {
                if (error++ < 5) {
                    e.printStackTrace();
                }
            }
            Functions.sleep(Math.max(1000 - (System.currentTimeMillis() - start), 10));
        }
    }

    private void update() {
        if (finished) {
            return;
        }
        if (timeUp < 5) {
            handleMatchStart();
            return;
        }
        if (timeDown-- > 0) {
            if (isPlayerAliveInZone()) {
                if (rival == null || rival.zone == null || rival.isDie()
                        || (rival.nPoint != null && rival.nPoint.hp <= 0)) {
                    finish(true);
                }
            } else {
                finish(false);
            }
        } else {
            finish(false);
        }
    }

    private void handleMatchStart() {
        switch (timeUp++) {
            case 0 -> {
                player.isPKDHVT = true;
                player.lostByDeath = false;

                // Không gọi trực tiếp ChangeMapService.changeMap(rival, zone, ...)
                // khi rival.zone còn null, vì ChangeMapService cần zone cũ để xử lý.
                // Rival.joinMap() là luồng chuẩn của đối thủ Siêu Hạng, tự gắn zone theo playerAtt.
                rival.joinMap();
                if (rival.zone == null) {
                    rival.zone = zone;
                    ChangeMapService.gI().goToMap(rival, zone);
                }
                if (rival.location != null) {
                    rival.location.x = 434;
                    rival.location.y = 264;
                }

                Service.gI().setPos0(player, 334, 264);
                Service.gI().setPos0(rival, 434, 264);
                Service.gI().sendThongBao(player, "Trận thách đấu hoán đổi bắt đầu");
            }
            case 2 -> Service.gI().chat(rival, "Sẵn sàng chưa?");
            case 3 -> {
                Service.gI().chat(player, "Sẵn sàng!");
                PlayerService.gI().changeAndSendTypePK(player, ConstPlayer.PK_PVP);
                PlayerService.gI().changeAndSendTypePK(rival, ConstPlayer.PK_PVP);
                Service.gI().sendTypePK(player, rival);
                new DHVT(player, rival);
            }
            case 4 -> rival.changeStatus(BossStatus.ACTIVE);
        }
    }

    private boolean isPlayerAliveInZone() {
        return player != null && player.isPKDHVT && !player.lostByDeath && player.location != null
                && !player.isDie() && player.zone != null && player.zone.equals(zone);
    }

    private void finish(boolean playerWon) {
        finished = true;
        try {
            finishCombat();
            TaskService.gI().applyStatSwapResult(player, targetInfo, playerWon);
        } catch (Exception e) {
            e.printStackTrace();
            if (player != null) {
                Service.gI().sendThongBao(player, "Có lỗi khi xử lý kết quả hoán đổi, vui lòng báo admin kiểm tra log server.");
            }
        } finally {
            dispose();
        }
    }

    private void finishCombat() {
        if (rival != null) {
            rival.leaveMap();
        }
        if (player != null && player.zone != null && player.zone.equals(zone)) {
            if (player.isDie()) {
                Service.gI().hsChar(player, player.nPoint.hpMax, player.nPoint.mpMax);
            }
            PlayerService.gI().changeAndSendTypePK(player, ConstPlayer.NON_PK);
            Service.gI().sendPlayerVS(player, null, (byte) 0);
        }
    }

    private void resetZoneInfo() {
        if (zone != null) {
            zone.isCompeting = false;
            zone.rank1 = -1;
            zone.rank2 = -1;
            zone.rankName1 = null;
            zone.rankName2 = null;
        }
    }

    private void dispose() {
        if (player != null && player.location != null) {
            Service.gI().setPos(player, Util.nextInt(250, 450), 360);
            player.isPKDHVT = false;
        }
        if (rival != null) {
            rival.dispose();
        }
        resetZoneInfo();
        running = false;
        if (player != null) {
            FIGHTING.remove(player.id);
        }
        player = null;
        targetData = null;
        targetInfo = null;
        rival = null;
        zone = null;
    }
}
