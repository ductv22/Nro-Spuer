package nro.models.boss.event_hung_vuong;

import nro.models.boss.BossID;
import nro.models.boss.BossesData;
import nro.models.consts.ConstItem;

public class NguaChinHongMao extends HungVuongRelicBoss {

    public NguaChinHongMao() throws Exception {
        super(BossID.NGUA_CHIN_HONG_MAO_HV, BossesData.NGUA_CHIN_HONG_MAO_HV, ConstItem.HONG_MAO, 5);
    }
}
