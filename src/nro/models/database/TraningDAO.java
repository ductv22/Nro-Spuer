package nro.models.database;
import nro.models.data.LocalManager;
import org.json.simple.JSONArray;
import nro.models.player.Player;

public class TraningDAO {

    public static void updatePlayer(Player player) {
        // FIX(NPE_GUARD): tránh save luyện tập khi player/idMark đã bị dispose.
        if (player == null || player.idMark == null || !player.idMark.isLoadedAllDataPlayer()) {
            return;
        }
        {
            try {
                JSONArray dataArray = new JSONArray();
                dataArray.add(player.levelLuyenTap);
                dataArray.add(player.dangKyTapTuDong);
                dataArray.add(player.mapIdDangTapTuDong);
                dataArray.add(player.tnsmLuyenTap);
                if (player.isOffline) {
                    dataArray.add(player.lastTimeOffline);
                } else {
                    dataArray.add(System.currentTimeMillis());
                }
                dataArray.add(player.traning.getTop());
                dataArray.add(player.traning.getTime());
                dataArray.add(player.traning.getLastTime());
                dataArray.add(player.traning.getLastTop());
                dataArray.add(player.traning.getLastRewardTime());

                String dataLuyenTap = dataArray.toJSONString();
                dataArray.clear();

                String query = "UPDATE player SET data_luyentap = ? WHERE id = ?";
                LocalManager.executeUpdate(query, dataLuyenTap, player.id);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

}
