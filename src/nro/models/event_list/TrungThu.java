package nro.models.event_list;

import nro.models.boss.BossID;
import nro.models.event.Event;

public class TrungThu extends Event {

    @Override
    public void npc() {
        createNpc(0, 111, 818, 432);
        createNpc(0, 68, 948, 432);
        createNpc(0, 80, 744, 432);
        createNpc(7, 111, 845, 432);
        createNpc(7, 68, 938, 432);
        createNpc(7, 80, 744, 432);
        createNpc(14, 111, 761, 408);
        createNpc(14, 68, 844, 408);
        createNpc(14, 80, 928, 408);
    }

    @Override
    public void boss() {
        // Khỉ đột không tự xuất hiện theo sự kiện nữa.
        // Boss này chỉ được gọi ra khi người chơi dùng vật phẩm 1305 đúng map yêu cầu.
        createBoss(BossID.NGUYETTHAN, 10);
    }
}
