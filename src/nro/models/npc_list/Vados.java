package nro.models.npc_list;

import java.util.List;
import nro.models.consts.ConstNpc;
import nro.models.matches.TOP;
import nro.models.network.Message;
import nro.models.npc.Npc;
import nro.models.player.Player;
import nro.models.services.RankBoardService;
import nro.models.services.Service;
import nro.models.services.TaskService;

public class Vados extends Npc {

    private static final int MENU_SIDE_TASK_POINT_SWAP = 9702;
    public static final int MENU_SIDE_TASK_SWAP_CONFIRM = 9703;
    public static final int MENU_TYPE_SIDE_TASK_COMBAT_SWAP = 9704;

    public Vados(int mapId, int status, int cx, int cy, int tempId, int avartar) {
        super(mapId, status, cx, cy, tempId, avartar);
    }

    @Override
    public void openBaseMenu(Player player) {
        if (!canOpenNpc(player)) {
            return;
        }

        if (this.mapId == 0 || this.mapId == 42) {
            createOtherMenu(player, ConstNpc.BASE_MENU,
                    "Ta sẽ cho ngươi xem những chiến binh nổi bật nhất.",
                    "Top sức mạnh",
                    "Top nhiệm vụ",
                    "Top nạp",
                    "Top chiến lực",
                    "Điểm /\nHoán đổi",
                    "Đóng");
        } else {
            createOtherMenu(player, ConstNpc.BASE_MENU,
                    "Ta đang theo dõi sức mạnh của các chiến binh trong vũ trụ.",
                    "Đóng");
        }
    }

    @Override
    public void confirmMenu(Player player, int select) {
        if (!canOpenNpc(player)) {
            return;
        }

        // Vados ở Làng Aru: cho xem top và mở riêng menu Điểm / Hoán đổi.
        // Hỗ trợ cả map 0 và map 42 để đúng dữ liệu NPC hiện có của server.
        if (this.mapId != 0 && this.mapId != 42) {
            return;
        }

        if (player.idMark.isBaseMenu()) {
            switch (select) {
                case 0 -> {
                    player.idMark.setMenuType(-1);
                    Service.gI().showListTop(player, "Top Sức Mạnh", RankBoardService.gI().getTopPower());
                }
                case 1 -> {
                    player.idMark.setMenuType(-1);
                    Service.gI().showListTop(player, "Top Nhiệm Vụ", RankBoardService.gI().getTopTask());
                }
                case 2 -> {
                    player.idMark.setMenuType(-1);
                    Service.gI().showListTop(player, "Top Nạp", RankBoardService.gI().getTopNap());
                }
                case 3 -> {
                    player.idMark.setMenuType(-1);
                    Service.gI().showListTop(player, "Top Chiến Lực", RankBoardService.gI().getTopCombat());
                }
                case 4 ->
                    this.createOtherMenu(player, MENU_SIDE_TASK_POINT_SWAP,
                            TaskService.gI().getSideTaskSwapInfo(player),
                            "Top chiến\nlực",
                            "Gỡ hoán\nđổi",
                            "Đóng");
            }
            return;
        }

        if (player.idMark.getIndexMenu() == MENU_SIDE_TASK_POINT_SWAP) {
            switch (select) {
                case 0 -> showCombatSwapTop(player);
                case 1 -> TaskService.gI().clearStatSwap(player);
            }
            return;
        }

        if (player.idMark.getIndexMenu() == MENU_SIDE_TASK_SWAP_CONFIRM) {
            switch (select) {
                case 0 -> TaskService.gI().doStatSwapByCombatPlayerId(player, (int) player.idMark.tempId);
                case 1 -> {
                    player.idMark.setMenuType(-1);
                    player.idMark.setIndexMenu(-1);
                }
            }
        }
    }

    public static void showCombatSwapTop(Player player) {
        if (player == null || player.idMark == null) {
            return;
        }
        player.idMark.setMenuType(MENU_TYPE_SIDE_TASK_COMBAT_SWAP);
        Service.gI().showListTop(player, "Top Chiến Lực", RankBoardService.gI().getTopCombat());
    }

    public static void showConfirmStatSwap(Player player, int targetPlayerId) {
        if (player == null || player.idMark == null) {
            return;
        }

        List<TOP> topCombat = RankBoardService.gI().getTopCombat();
        TOP selectedTop = null;
        int rank = -1;
        for (int i = 0; i < topCombat.size(); i++) {
            TOP top = topCombat.get(i);
            if (top != null && top.getId_player() == targetPlayerId) {
                selectedTop = top;
                rank = i + 1;
                break;
            }
        }

        if (selectedTop == null) {
            // Người chơi bấm ra ngoài bảng Top Chiến Lực hoặc chọn mục không hợp lệ.
            // Thoát khỏi trạng thái chọn top, không hiện thông báo gây kẹt menu.
            player.idMark.setMenuType(-1);
            player.idMark.setIndexMenu(-1);
            return;
        }

        if (selectedTop.getId_player() == player.id) {
            Service.gI().sendThongBao(player, "Không thể hoán đổi với chính mình.");
            player.idMark.setMenuType(-1);
            player.idMark.setIndexMenu(-1);
            return;
        }

        player.idMark.tempId = selectedTop.getId_player();
        String targetName = selectedTop.getName() != null && !selectedTop.getName().isEmpty()
                ? selectedTop.getName()
                : "Không rõ";

        StringBuilder text = new StringBuilder();
        text.append("Bạn có muốn hoán đổi chỉ số với ")
                .append(targetName)
                .append(" không?");
        text.append("\nHạng chiến lực: ").append(rank);
        if (selectedTop.getInfo1() != null && !selectedTop.getInfo1().isEmpty()) {
            text.append("\n").append(selectedTop.getInfo1());
        }
        text.append("\n\nMỗi lần thách đấu tốn 50 điểm nhiệm vụ.");
        text.append("\nMỗi ngày chỉ được hoán đổi tối đa 1 lần.");
        text.append("\nNếu thắng: 15% cơ hội nhận 100% chỉ số, bỏ giới hạn.");
        text.append("\nNếu thua hoặc không may mắn: nhận 80% chỉ số có giới hạn.");
        text.append("\nThời hạn: 24 giờ kể từ lúc đổi.");

        Message msg = null;
        try {
            player.idMark.setIndexMenu(MENU_SIDE_TASK_SWAP_CONFIRM);
            msg = new Message(32);
            msg.writer().writeShort(ConstNpc.VADOS);
            msg.writer().writeUTF(text.toString());
            msg.writer().writeByte(2);
            msg.writer().writeUTF("Thách đấu");
            msg.writer().writeUTF("Đóng");
            player.sendMessage(msg);
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            if (msg != null) {
                msg.cleanup();
            }
        }
    }
}
