package nro.models.services;

import java.util.List;
import nro.models.matches.TOP;
import nro.models.player.Player;

/**
 * Gui thong bao Top/Admin vua online vao kenh chat the gioi.
 *
 * Kenh chat the gioi dang dung ChatGlobalService -> Message(92),
 * client se luu lai tin trong khung chat ben trai kem avatar nhan vat.
 */
public class TopOnlineNotifyService {

    private static final int TOP_LIMIT = 10;
    private static TopOnlineNotifyService instance;

    public static TopOnlineNotifyService gI() {
        if (instance == null) {
            instance = new TopOnlineNotifyService();
        }
        return instance;
    }

    public void notifyPlayerOnline(Player player) {
        if (player == null || !player.isPl()) {
            return;
        }
        try {
            if (player.isAdmin()) {
                sendWorldChat(player, "Chào mừng Quản Trị Viên " + player.name + " đã online");
            }

            int rankNap = getRank(RankBoardService.gI().getTopNap(), (int) player.id);
            if (rankNap > 0) {
                sendWorldChat(player, "Chào mừng Top " + rankNap + " server nạp " + player.name + " đã online");
            }

            int rankTask = getRank(RankBoardService.gI().getTopTask(), (int) player.id);
            if (rankTask > 0) {
                sendWorldChat(player, "Chào mừng Top " + rankTask + " nhiệm vụ " + player.name + " đã online");
            }

            int rankPower = getRank(RankBoardService.gI().getTopPower(), (int) player.id);
            if (rankPower > 0) {
                sendWorldChat(player, "Chào mừng Top " + rankPower + " sức mạnh " + player.name + " đã online");
            }
        } catch (Exception ignored) {
        }
    }

    private void sendWorldChat(Player player, String text) {
        // Dung ThongBaoRoiDo de dua vao chat the gioi ma khong tru ngoc/khong dinh cooldown chat cua nguoi choi.
        ChatGlobalService.gI().ThongBaoRoiDo(player, text);
    }

    private int getRank(List<TOP> tops, int playerId) {
        if (tops == null || tops.isEmpty()) {
            return -1;
        }
        int limit = Math.min(TOP_LIMIT, tops.size());
        for (int i = 0; i < limit; i++) {
            TOP top = tops.get(i);
            if (top != null && top.getId_player() == playerId) {
                return i + 1;
            }
        }
        return -1;
    }
}
