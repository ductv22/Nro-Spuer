package nro.models.boss.event_hung_vuong;

import nro.models.boss.BossID;
import nro.models.boss.BossesData;
import nro.models.consts.ConstItem;

public class VoiChinNga extends HungVuongRelicBoss {

    public VoiChinNga() throws Exception {
        super(BossID.VOI_CHIN_NGA_HV, BossesData.VOI_CHIN_NGA_HV, ConstItem.NGA_VOI, 5);
    }
}
