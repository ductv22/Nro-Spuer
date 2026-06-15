package nro.models.task;

import nro.models.player.Player;
import nro.models.server.Manager;
import nro.models.task.ClanTaskTemplate;

/**
 *
 * @author By Đức Đẹp Trai
 * 
 */

public class BadgesTask {

    public ClanTaskTemplate template;

    public int id;
    public int count;
    public int countMax;
    public int idBadgesReward;
    /**
     * Thời điểm cộng tiến độ gần nhất.
     * Dùng cho các nhiệm vụ theo ngày, ví dụ Fan cứng online đủ 7 ngày.
     */
    public long lastTimeUpdate;

    public BadgesTask() {
        id = -1;
        count = -1;
        countMax = -1;
        idBadgesReward = -1;
        lastTimeUpdate = 0L;
    }

    public boolean isDone() {
        return this.count >= this.countMax;
    }

    public int getPercentProcess() {
        if (this.countMax <= 0) {
            return 0;
        }
        if (this.count >= this.countMax) {
            return 100;
        }
        int percent = (int) ((long) count * 100 / countMax);
        return Math.max(percent, 0);
    }



    @Override
    public String toString() {
        final String n = "\"";
        return "{" + n + "id" + n + ":" + n + id + n + ","
                + n + "count" + n + ":" + n + count + n + ","
                + n + "countMax" + n + ":" + n + countMax + n + ","
                + n + "idBadgesReward" + n + ":" + n + idBadgesReward + n + ","
                + n + "lastTimeUpdate" + n + ":" + n + lastTimeUpdate + n + "}";
    }
}
