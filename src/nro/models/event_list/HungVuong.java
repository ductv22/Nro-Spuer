package nro.models.event_list;


import nro.models.boss.BossID;
import nro.models.event.Event;

public class HungVuong extends Event {

    @Override
    public void boss() {
        createBoss(BossID.THUY_TINH, 10);
        // FIX(HUNG_VUONG_EVENT_BOSSES): bo sung 3 boss truyen thuyet roi tin vat dang le.
        createBoss(BossID.VOI_CHIN_NGA_HV);
        createBoss(BossID.GA_CHIN_CUA_HV);
        createBoss(BossID.NGUA_CHIN_HONG_MAO_HV);
        createNpc(0, 52, 506, 432);   // Vua Hùng tại Làng Aru
        createNpc(5, 75, 321, 288);   // Thỏ Đỏ ChiChi - shop sự kiện tại Đảo Kame
        createNpc(5, 93, 676, 456);   // Bulma Bunny - shop đổi điểm tại Đảo Kame
        createNpc(0, 86, 704, 432);
    }
}
