package nro.models.event;

import nro.models.boss.Boss_Manager.BossManager;
import nro.models.ievent.IEvent;
import nro.models.map.service.MapService;
import nro.models.npc.NpcFactory;
import nro.models.utils.Logger;

public abstract class Event implements IEvent {

    @Override
    public void init() {
        npc();
        boss();
        itemMap();
        itemBoss();
    }

    @Override
    public void npc() {

    }

    @Override
    public void createNpc(int mapId, int npcId, int x, int y) {
        // FIX(EVENT_RUNTIME_CREATE_NPC): Chặn tạo trùng NPC event khi admin bấm áp dụng sự kiện nhiều lần.
        var map = MapService.gI().getMapById(mapId);
        if (map == null) {
            return;
        }
        for (var npc : map.npcs) {
            if (npc != null && npc.tempId == npcId) {
                return;
            }
        }
        map.npcs.add(NpcFactory.createNPC(mapId, 1, x, y, npcId));
    }

    @Override
    public void boss() {

    }

    @Override
    public void createBoss(int bossId, int... total) {
        int len = 1;
        if (total.length > 0) {
            len = total[0];
        }
        try {
            for (int i = 0; i < len; i++) {
                BossManager.gI().createBoss(bossId);
            }
        } catch (Exception e) {
            Logger.error(e + "\n");
        }
    }

    @Override
    public void itemMap() {

    }

    @Override
    public void itemBoss() {

    }
}
