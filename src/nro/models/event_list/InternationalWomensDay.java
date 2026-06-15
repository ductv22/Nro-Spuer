package nro.models.event_list;

import nro.models.event.Event;
import nro.models.database.EventDAO;
import nro.models.consts.ConstNpc;
import nro.models.map.Map;
import nro.models.map.service.MapService;
import nro.models.npc.Npc;

public class InternationalWomensDay extends Event {

    @Override
    public void init() {
        super.init();
        EventDAO.loadInternationalWomensDayEvent();
    }

    @Override
    public void npc() {
        // NPC sự kiện 8/3: tempId = 88 tại map 5
        // NOTE: lấy tọa độ theo NPC sẵn có trên map 5 để tránh lệch nền.
        try {
            final int MAP_ID = 5;
            final int NPC_ID = 81;
            Map map = MapService.gI().getMapById(MAP_ID);
            if (map == null || map.npcs == null) {
                return;
            }

            // Tránh spawn trùng
            for (Npc n : map.npcs) {
                if (n != null && n.tempId == NPC_ID) {
                    return;
                }
            }

            int x = 420;
            int y = 432;

            // Ưu tiên đứng cạnh Quy Lão / ChiChi / Bulma (thường có trên map 5)
            for (Npc n : map.npcs) {
                if (n == null) continue;
                if (n.tempId == ConstNpc.QUY_LAO_KAME || n.tempId == ConstNpc.CHI_CHI || n.tempId == ConstNpc.BUNMA) {
                    x = n.cx + 60;
                    y = n.cy;
                    break;
                }
            }

            createNpc(MAP_ID, NPC_ID, x, y);
        } catch (Exception ignored) {
        }
    }
}
