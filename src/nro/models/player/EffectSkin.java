package nro.models.player;

import nro.models.item.Item;
import nro.models.item.Item.ItemOption;
import nro.models.mob.Mob;
import nro.models.services.ItemService;
import nro.models.services.PlayerService;
import nro.models.services.Service;
import nro.models.services.InventoryService;
import nro.models.map.Zone;
import nro.models.map.service.MapService;
import nro.models.utils.Util;
import java.util.ArrayList;
import java.util.List;
import lombok.Setter;
import nro.models.services.EffectSkillService;
import nro.models.skill.Skill;

/**
 *
 * @author By Đức Đẹp Trai
 *
 */
public class EffectSkin {

    public static final String[] textOdo = new String[]{
        "Hôi quá, tránh xa ta ra", "Biến đi", "Trời ơi đồ ở dơ",
        "Thúi quá", "Mùi gì hôi quá"
    };

    public static final String[] textXinbato = new String[]{
        "Im đi, ông xinbato", "Thôi ông câm mẹ mồm đi", "Phân tâm quá",
        "Phân tâm quá", " Phân tâm quá"
    };

    private static final String[] textThoBulma = new String[]{
        "Wow, sexy quá"
    };

    private static final String[] textBuffSD = new String[]{
        "Wow! Sexy quá",};

    @Setter
    private Player player;
    private int tlNeDon;

    public EffectSkin(Player player) {
        this.player = player;
        this.xHPKI = 1;
        this.xDame = 1;
    }

    public long lastTimeAttack;
    public long lastTimeVoHinh;
    private long lastTimeOdo;
    private long lastTimeXinbato;
    private long lastTimeltdb;
    private long lastTimeThoBulma;
    private long lastTimeMaPhongBa;
    private long lastTimeXenHutHpKi;

    public long lastTimeAddTimeTrainArmor;
    public long lastTimeSubTimeTrainArmor;

    public boolean isVoHinh;

    public long lastTimeXHPKI;
    public int xHPKI;

    public long lastTimeXDame;
    public int xDame;

    public long lastTimeUpdateCTHT;

    private long lastTimeTanHinh;
    private long lastTimeLamCham;
    private long lastTimeHoaDa;
    private long lastTimeHalloween;
    public long lastTimeXChuong;
    public boolean isXChuong;
    public boolean isXDame;
    private long lastTimeTokuda;

    /**
     * Fix spam NullPointerException:
     * - Player/zone có thể null trong lúc chuyển map hoặc lúc disconnect/dispose (race thread).
     * - Luôn dùng snapshot (Player p, Zone z, NPoint np) và null-check trước khi truy cập.
     */
    public void update() {
        final Player p = this.player;
        if (p == null) {
            return;
        }

        final NPoint np = p.nPoint;
        final Zone z = p.zone;

        updateVoHinh(p, np);

        // Các hiệu ứng cần map/zone
        if (!p.isDie() && z != null && z.map != null && !MapService.gI().isMapOffline(z.map.mapId)) {
            updateOdo(p, z);
            updateXinbato(p, z);
            updateThoBulma(p, z);
            updateMaPhongBa(p);
            updateXenHutXungQuanh(p, z);
            updateTanHinh(p, np);
            updateHoaDa(p, z, np);
            updateLamCham(p, z, np);
            updateXChuong(p, np);
            // updateHalloween();
        }

        // giáp tập luyện không phụ thuộc zone
        if (!p.isBoss && !p.isPet && !p.isNewPet) {
            updateTrainArmor(p);
        }

        if (xHPKI != 1 && Util.canDoWithTime(lastTimeXHPKI, 1800000)) {
            xHPKI = 1;
            Service.gI().point(p);
        }
        if (xDame != 1 && Util.canDoWithTime(lastTimeXDame, 1800000)) {
            xDame = 1;
            Service.gI().point(p);
        }

        updateCTHaiTac(p, z);
    }

    private void updateCTHaiTac(Player p, Zone z) {
        try {
            if (p == null || z == null) {
                return;
            }
            if (p.setClothes != null && p.setClothes.ctHaiTac != -1
                    && Util.canDoWithTime(lastTimeUpdateCTHT, 5000)) {
                int count = 0;
                int[] cts = new int[9];
                cts[p.setClothes.ctHaiTac - 618] = p.setClothes.ctHaiTac;
                List<Player> players = new ArrayList<>();
                players.add(p);
                for (Player pl : z.getNotBosses()) {
                    if (pl != null && !p.equals(pl) && pl.setClothes != null && pl.setClothes.ctHaiTac != -1
                            && Util.getDistance(p, pl) <= 300) {
                        cts[pl.setClothes.ctHaiTac - 618] = pl.setClothes.ctHaiTac;
                        players.add(pl);
                    }
                }

                for (int i = 0; i < cts.length; i++) {
                    if (cts[i] != 0) {
                        count++;
                    }
                }

                for (Player pl : players) {
                    if (pl == null || pl.inventory == null || pl.inventory.itemsBody == null) {
                        continue;
                    }
                    Item ct = pl.inventory.itemsBody.size() > 5 ? pl.inventory.itemsBody.get(5) : null;
                    if (ct != null && ct.isNotNullItem() && ct.template != null
                            && ct.template.id >= 618 && ct.template.id <= 626) {
                        for (Item.ItemOption io : ct.itemOptions) {
                            if (io.optionTemplate.id == 147
                                    || io.optionTemplate.id == 77
                                    || io.optionTemplate.id == 103) {
                                io.param = count * 3;
                            }
                        }
                    }
                    if (!pl.isPet && !pl.isNewPet && Util.canDoWithTime(lastTimeUpdateCTHT, 5000)) {
                        InventoryService.gI().sendItemBody(pl);
                    }
                    if (pl.effectSkin != null) {
                        pl.effectSkin.lastTimeUpdateCTHT = System.currentTimeMillis();
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void updateXenHutXungQuanh(Player p, Zone z) {
        try {
            if (p == null || z == null) {
                return;
            }
            final NPoint np = p.nPoint;
            if (np == null) {
                return;
            }
            if (np.hp >= np.hpMax && np.mp >= np.mpMax) {
                return;
            }
            int param = np.tlHutHpMpXQ;
            if (param <= 0) {
                return;
            }
            if (p.isDie() || !Util.canDoWithTime(lastTimeXenHutHpKi, 5000)) {
                return;
            }

            int hpHut = 0;
            int mpHut = 0;

            // hút từ player
            List<Player> players = new ArrayList<>();
            List<Player> playersMap = z.getNotBosses();
            for (Player pl : playersMap) {
                if (pl != null && !p.equals(pl) && !pl.isBoss && !pl.isDie()
                        && pl.nPoint != null
                        && Util.getDistance(p, pl) <= 200) {
                    players.add(pl);
                }
            }

            // hút từ mob
            if (z.mobs != null) {
                for (Mob mob : z.mobs) {
                    if (mob != null && mob.point != null && mob.point.gethp() > 1) {
                        if (Util.getDistance(p, mob) <= 200) {
                            int subHp = mob.point.getHpFull() * param / 100;
                            if (subHp >= mob.point.gethp()) {
                                subHp = mob.point.gethp() - 1;
                            }
                            if (subHp > 0) {
                                hpHut += subHp;
                                mob.injured(null, subHp, false);
                            }
                        }
                    }
                }
            }

            for (Player pl : players) {
                if (pl.nPoint == null) {
                    continue;
                }
                int subHp = (int) ((long) pl.nPoint.hpMax * param / 100);
                int subMp = (int) ((long) pl.nPoint.mpMax * param / 100);
                if (subHp >= pl.nPoint.hp) {
                    subHp = pl.nPoint.hp - 1;
                }
                if (subMp >= pl.nPoint.mp) {
                    subMp = pl.nPoint.mp - 1;
                }
                if (subHp < 0) subHp = 0;
                if (subMp < 0) subMp = 0;

                hpHut += subHp;
                mpHut += subMp;
                PlayerService.gI().sendInfoHpMpMoney(pl);
                Service.gI().Send_Info_NV(pl);
                pl.injured(null, subHp, true, false);
            }

            np.addHp(hpHut);
            np.addMp(mpHut);
            PlayerService.gI().sendInfoHpMpMoney(p);
            Service.gI().Send_Info_NV(p);
            this.lastTimeXenHutHpKi = System.currentTimeMillis();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void updateOdo(Player p, Zone z) {
        try {
            if (p == null || z == null || p.nPoint == null) {
                return;
            }
            int param = p.nPoint.tlHpGiamODo;
            if (param <= 0) {
                return;
            }
            if (!Util.canDoWithTime(lastTimeOdo, 10000)) {
                return;
            }

            List<Player> playersMap = z.getNotBosses();
            for (int i = playersMap.size() - 1; i >= 0; i--) {
                Player pl = playersMap.get(i);
                if (pl != null && pl.nPoint != null && !p.equals(pl) && !pl.isBoss && !pl.isDie()
                        && Util.getDistance(p, pl) <= 200) {
                    int subHp = (int) ((long) pl.nPoint.hpMax * param / 100);
                    if (subHp >= pl.nPoint.hp) {
                        subHp = pl.nPoint.hp - 1;
                    }
                    if (subHp < 0) subHp = 0;
                    Service.gI().chat(pl, textOdo[Util.nextInt(0, textOdo.length - 1)]);
                    PlayerService.gI().sendInfoHpMpMoney(pl);
                    Service.gI().Send_Info_NV(pl);
                    pl.injured(null, subHp, true, false);
                }
            }
            this.lastTimeOdo = System.currentTimeMillis();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void updateXinbato(Player p, Zone z) {
        try {
            if (p == null || z == null || p.nPoint == null || p.inventory == null || p.inventory.itemsBody == null) {
                return;
            }

            boolean hasXinbato = false;
            for (Item item : p.inventory.itemsBody) {
                if (item != null && item.itemOptions != null) {
                    for (ItemOption io : item.itemOptions) {
                        if (io != null && io.optionTemplate != null && io.optionTemplate.id == 111) {
                            hasXinbato = true;
                            break;
                        }
                    }
                }
                if (hasXinbato) {
                    break;
                }
            }

            if (!hasXinbato) {
                return;
            }

            if (!Util.canDoWithTime(lastTimeXinbato, 10_000)) {
                return;
            }

            int addNeDon = 50;

            List<Player> playersMap = z.getPlayers();
            for (Player pl : playersMap) {
                if (pl != null && pl.nPoint != null && !pl.isDie()
                        && Util.getDistance(p, pl) <= 200) {

                    int baseNeDon = pl.nPoint.tlNeDon;
                    int buffNeDon = Math.min(addNeDon, 90 - baseNeDon);
                    if (buffNeDon > 0) {
                        pl.nPoint.tlNeDonBuffXinbato = buffNeDon;
                        pl.nPoint.timeXinbatoBuff = System.currentTimeMillis();
                        Service.gI().chat(pl, textXinbato[Util.nextInt(0, textXinbato.length - 1)]);
                        PlayerService.gI().sendInfoHpMpMoney(pl);
                        Service.gI().Send_Info_NV(pl);
                    }
                }
            }

            if (!p.isDie()) {
                int baseNeDon = p.nPoint.tlNeDon;
                int buffNeDon = Math.min(addNeDon, 90 - baseNeDon);
                if (buffNeDon > 0) {
                    p.nPoint.tlNeDonBuffXinbato = buffNeDon;
                    p.nPoint.timeXinbatoBuff = System.currentTimeMillis();
                    Service.gI().chat(p, textXinbato[Util.nextInt(0, textXinbato.length - 1)]);
                    PlayerService.gI().sendInfoHpMpMoney(p);
                    Service.gI().Send_Info_NV(p);
                }
            }

            this.lastTimeXinbato = System.currentTimeMillis();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void updateThoBulma(Player p, Zone z) {
        try {
            if (p == null || z == null || p.nPoint == null) {
                return;
            }
            if (p.nPoint.tlSexyDame <= 0) {
                return;
            }
            if (!Util.canDoWithTime(lastTimeThoBulma, 10000)) {
                return;
            }

            List<Player> playersMap = z.getNotBosses();
            for (int i = playersMap.size() - 1; i >= 0; i--) {
                Player pl = playersMap.get(i);
                if (pl != null && pl.nPoint != null && !p.equals(pl) && !pl.isBoss && !pl.isDie()
                        && Util.getDistance(p, pl) <= 120) {
                    if (p.nPoint.isThoBulma) {
                        Service.gI().chat(pl, textThoBulma[Util.nextInt(0, textThoBulma.length - 1)]);
                    } else {
                        Service.gI().chat(pl, textBuffSD[Util.nextInt(0, textBuffSD.length - 1)]);
                    }
                    EffectSkillService.gI().setDameBuff(p, 11000, p.nPoint.tlSexyDame);
                }
            }
            this.lastTimeThoBulma = System.currentTimeMillis();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void updateTanHinh(Player p, NPoint np) {
        try {
            if (p == null || np == null) {
                return;
            }
            if (np.isTanHinh && Util.canDoWithTime(lastTimeTanHinh, 5000)) {
                EffectSkillService.gI().setIsTanHinh(p, 1500);
                this.lastTimeTanHinh = System.currentTimeMillis();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void updateHoaDa(Player p, Zone z, NPoint np) {
        try {
            if (p == null || z == null || np == null) {
                return;
            }
            if (!np.isHoaDa || !Util.canDoWithTime(lastTimeHoaDa, 30000)) {
                return;
            }

            List<Player> playersMap = z.getNotBosses();
            for (int i = playersMap.size() - 1; i >= 0; i--) {
                Player pl = playersMap.get(i);
                if (pl != null && pl.nPoint != null && !p.equals(pl) && !pl.isBoss && !pl.isDie()
                        && Util.getDistance(p, pl) <= 200) {
                    EffectSkillService.gI().setIsStone(pl, 6000);
                }
            }
            this.lastTimeHoaDa = System.currentTimeMillis();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void updateLamCham(Player p, Zone z, NPoint np) {
        try {
            if (p == null || z == null || np == null) {
                return;
            }
            if (!np.isLamCham || !Util.canDoWithTime(lastTimeLamCham, 10000)) {
                return;
            }

            List<Player> playersMap = z.getNotBosses();
            for (int i = playersMap.size() - 1; i >= 0; i--) {
                Player pl = playersMap.get(i);
                if (pl != null && pl.nPoint != null && !p.equals(pl) && !pl.isBoss && !pl.isDie()
                        && Util.getDistance(p, pl) <= 200) {
                    Service.gI().chat(pl, "Nặng quá!");
                    EffectSkillService.gI().setIsLamCham(pl, 5000);
                }
            }
            this.lastTimeLamCham = System.currentTimeMillis();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void updateXChuong(Player p, NPoint np) {
        try {
            if (p == null || np == null) {
                return;
            }
            if (np.xChuong != 0 && Util.canDoWithTime(lastTimeXChuong, 60000)) {
                this.isXChuong = true;
                this.lastTimeXChuong = System.currentTimeMillis();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private boolean isMafubaFromOwnPet(Player p, Player plUse) {
        if (p == null || plUse == null || !plUse.isPet || !(plUse instanceof Pet)) {
            return false;
        }
        Pet pet = (Pet) plUse;
        return pet.master != null && pet.master.id == p.id;
    }

    private void updateMaPhongBa(Player p) {
        try {
            if (p == null || p.effectSkill == null || p.nPoint == null) {
                return;
            }
            if (!p.effectSkill.isBinh || p.effectSkill.playerUseMafuba == null) {
                return;
            }

            final Player plUse = p.effectSkill.playerUseMafuba;
            if (isMafubaFromOwnPet(p, plUse)) {
                EffectSkillService.gI().BinhDown(p);
                return;
            }
            if (plUse.playerSkill == null || plUse.nPoint == null) {
                return;
            }

            if (!Util.canDoWithTime(lastTimeMaPhongBa, 500)) {
                return;
            }

            // đảm bảo skill MA_PHONG_BA tồn tại
            Skill mafuba = plUse.playerSkill.getSkillbyId(Skill.MA_PHONG_BA);
            if (mafuba == null) {
                return;
            }

            double param = mafuba.point * (p.effectSkill.typeBinh == 0 ? 1 : 2);
            int subHp = (int) ((long) plUse.nPoint.hpMax * param / 100);
            if (subHp >= p.nPoint.hp) {
                subHp = Math.abs(p.nPoint.hp - 100);
            }
            if (subHp < 0) subHp = 0;

            PlayerService.gI().sendInfoHpMpMoney(p);
            Service.gI().Send_Info_NV(p);
            p.injured(plUse, subHp, true, false);
            this.lastTimeMaPhongBa = System.currentTimeMillis();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    //giáp tập luyện
    private void updateTrainArmor(Player p) {
        if (p == null || p.nPoint == null || p.inventory == null) {
            return;
        }
        if (Util.canDoWithTime(lastTimeAddTimeTrainArmor, 60000) && !Util.canDoWithTime(lastTimeAttack, 30000)) {
            if (p.nPoint.wearingTrainArmor && p.inventory.trainArmor != null && p.inventory.trainArmor.itemOptions != null) {
                for (Item.ItemOption io : p.inventory.trainArmor.itemOptions) {
                    if (io.optionTemplate.id == 9) {
                        if (io.param < 1000) {
                            io.param++;
                            InventoryService.gI().sendItemBody(p);
                        }
                        break;
                    }
                }
            }
            this.lastTimeAddTimeTrainArmor = System.currentTimeMillis();
        }

        if (Util.canDoWithTime(lastTimeSubTimeTrainArmor, 60000)) {
            if (p.inventory.itemsBag != null) {
                for (Item item : p.inventory.itemsBag) {
                    if (item != null && item.isNotNullItem()) {
                        if (ItemService.gI().isTrainArmor(item)) {
                            for (Item.ItemOption io : item.itemOptions) {
                                if (io.optionTemplate.id == 9 && io.param > 0) {
                                    io.param--;
                                }
                            }
                        }
                    } else {
                        break;
                    }
                }
            }
            if (p.inventory.itemsBox != null) {
                for (Item item : p.inventory.itemsBox) {
                    if (item != null && item.isNotNullItem()) {
                        if (ItemService.gI().isTrainArmor(item)) {
                            for (Item.ItemOption io : item.itemOptions) {
                                if (io.optionTemplate.id == 9 && io.param > 0) {
                                    io.param--;
                                }
                            }
                        }
                    } else {
                        break;
                    }
                }
            }

            this.lastTimeSubTimeTrainArmor = System.currentTimeMillis();
            InventoryService.gI().sendItemBags(p);
            Service.gI().point(p);
        }
    }

    private void updateVoHinh(Player p, NPoint np) {
        if (p != null && np != null && np.wearingVoHinh) {
            if (Util.canDoWithTime(lastTimeAttack, 5000)) {
                isVoHinh = Util.canDoWithTime(lastTimeVoHinh, 5000);
            } else {
                isVoHinh = false;
            }
        } else {
            isVoHinh = false;
        }
    }

    public void dispose() {
        this.player = null;
    }
}
