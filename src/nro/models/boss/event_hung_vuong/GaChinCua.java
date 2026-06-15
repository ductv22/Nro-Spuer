package nro.models.boss.event_hung_vuong;

import nro.models.boss.BossID;
import nro.models.boss.BossesData;
import nro.models.consts.ConstItem;

public class GaChinCua extends HungVuongRelicBoss {

    public GaChinCua() throws Exception {
        super(BossID.GA_CHIN_CUA_HV, BossesData.GA_CHIN_CUA_HV, ConstItem.CUA_GA, 5);
    }
}
