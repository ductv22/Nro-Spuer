package nro.models.npc_list;

import nro.models.consts.ConstNpc;
import nro.models.item.Item;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import nro.models.npc.Npc;
import nro.models.player.Player;
import nro.models.services.InventoryService;
import nro.models.server.Manager;
import nro.models.services.Service;
import nro.models.services_func.Input;
import nro.models.shop.ShopService;
import nro.models.services.TopupMilestoneService;

/**
 *
 * @author By Đức Đẹp Trai
 *
 */
public class ChiChi extends Npc {

    public ChiChi(int mapId, int status, int cx, int cy, int tempId, int avartar) {
        super(mapId, status, cx, cy, tempId, avartar);
    }

    @Override
    public void openBaseMenu(Player player) {
        if (canOpenNpc(player)) {
            List<String> menu = new ArrayList<>(Arrays.asList(
                "Top\nHộp quà\nthiếu nhi\n2025",
                "Top\nNước mía",
                "Top\nKem trái cây",
                "Cửa hàng",
                "Đóng"));

            String[] menus = menu.toArray(new String[0]);

            createOtherMenu(player, ConstNpc.BASE_MENU,
                    "Xin chào, tôi có thể giúp gì cho cậu?", menus);
        }

    }

    @Override
    public void confirmMenu(Player player, int select) {
        if (canOpenNpc(player)) {
            int soLuong = 0;
            if (this.mapId == 5) {
                if (player.idMark.isBaseMenu()) {
                    switch (select) {
                        case 3:
                            ShopService.gI().opendShop(player, "SHOP_CHI_CHI", false);
                            break;
                        case 0:
                            createOtherMenu(player, ConstNpc.PHAO_BONG_VIP,
                                    "Sự kiện đua top Hộp quà thiếu nhi nhận quà khủng\n Kết thúc và trao giải sau (....)\nHạn chót nhận giải: (15 ngày nữa)\nĐến gặp ChiChi để nhận giải nhé\nChi tiết xem tại diễn đàn, Fanpage",
                                    "Top 100\nHộp quà\nthiếu nhi\n2025",
                                    "Xem điểm",
                                    "Đóng");
                            break;
                        case 1:
                            createOtherMenu(player, ConstNpc.PHAO_BONG,
                                    "Sự kiện đua top Nước mía nhận quà khủng\n Kết thúc và trao giải sau (....)\nHạn chót nhận giải: (15 ngày nữa)\nĐến gặp ChiChi để nhận giải nhé\nChi tiết xem tại diễn đàn, Fanpage",
                                    "Top 100\nNước mía",
                                    "Xem điểm",
                                    "Đóng");
                            break;
                        case 2:
                            createOtherMenu(player, ConstNpc.GOKU_DAY,
                                    "Sự kiện đua top Kem trái cây nhận quà khủng\n Kết thúc và trao giải sau (....)\nHạn chót nhận giải: (15 ngày nữa)\nĐến gặp ChiChi để nhận giải nhé\nChi tiết xem tại diễn đàn, Fanpage",
                                    "Top 100\nKem trái cây",
                                    "Xem điểm",
                                    "Đóng");
                            break;
                    }
                } else if (player.idMark.getIndexMenu() == ConstNpc.PHAO_BONG_VIP) {
                    switch (select) {
                        case 0:
                            Service.gI().showListTop(player, Manager.Topsukien);
                            break;
                        case 1:
                            Service.gI().sendThongBao(player, "Bạn có " + player.point_sukien + " điểm Hộp quà thiếu nhi.");
                            break;
                    }
                } else if (player.idMark.getIndexMenu() == ConstNpc.PHAO_BONG) {
                    switch (select) {
                        case 0:
                            Service.gI().showListTop(player, Manager.Topsukien1);
                            break;
                        case 1:
                            Service.gI().sendThongBao(player, "Bạn có " + player.point_sukien1 + " điểm Nước mía.");
                            break;
                    }
                } else if (player.idMark.getIndexMenu() == ConstNpc.GOKU_DAY) {
                    switch (select) {
                        case 0:
                            Service.gI().showListTop(player, Manager.Topsukien2);
                            break;
                        case 1:
                            Service.gI().sendThongBao(player, "Bạn có " + player.point_sukien2 + " điểm Kem trái cây.");
                            break;
                    }
                } else if (player.idMark.getIndexMenu() == ConstNpc.MOC_NAP) {
                    // Menu tầng 1: chọn mốc để xem quà
                    int len = TopupMilestoneService.VISIBLE_MILESTONES.length;
                    if (select >= 0 && select < len) {
                        int milestone = TopupMilestoneService.VISIBLE_MILESTONES[select];
                        player.idMark.tempId = milestone;
                        openTopupDetailMenu(player, milestone);
                    } else if (select == len) {
                        // Nhận tất cả
                        TopupMilestoneService.gI().claimAll(player);
                        openTopupListMenu(player);
                    }
                } else if (player.idMark.getIndexMenu() == ConstNpc.MOC_NAP_DETAIL) {
                    // Menu tầng 2: popup gọn, chỉ xem text chi tiết + nhận thưởng
                    int milestone = (int) player.idMark.tempId;
                    switch (select) {
                        case 0:
                            TopupMilestoneService.gI().claim(player, milestone);
                            openTopupDetailMenu(player, milestone);
                            break;
                        case 1:
                            openTopupListMenu(player);
                            break;
                        default:
                            break;
                    }
                }
            }
        }
    }

    /**
     * Tầng 1: Danh sách mốc nạp (chọn để xem quà).
     */
    private void openTopupListMenu(Player player) {
        int tongnap = (player.getSession() != null) ? player.getSession().tongnap : 0;
        TopupMilestoneService svc = TopupMilestoneService.gI();

        List<String> menus = new ArrayList<>();
        for (int m : TopupMilestoneService.VISIBLE_MILESTONES) {
            boolean reached = svc.hasReached(player, m);
            boolean claimed = svc.hasClaimed(player, m);
            String status = claimed ? "Đã\nnhận" : (reached ? "Có thể\nnhận" : "Chưa\nđạt");
            menus.add(svc.formatVnd(m) + "\n" + status);
        }
        menus.add("Nhận\ntất cả");
        menus.add("Đóng");

        createOtherMenu(player, ConstNpc.MOC_NAP,
                "MỐC NẠP\n"
                + "Tổng nạp: " + String.format("%,d", tongnap).replace(',', '.') + " VND\n"
                + "Các mốc hiện tại: 50k, 100k, 200k, 500k, 1tr, 2tr, 5tr.\n"
                + "Chọn mốc để xem danh sách quà và nhận thưởng.",
                menus.toArray(new String[0]));
    }

    /**
     * Tầng 2: Chi tiết quà của 1 mốc + nút Nhận.
     */
    private void openTopupDetailMenu(Player player, int milestone) {
        TopupMilestoneService svc = TopupMilestoneService.gI();
        String text = svc.buildMilestoneDetailText(player, milestone);
        createOtherMenu(player, ConstNpc.MOC_NAP_DETAIL,
                text,
                "Nhận thưởng",
                "Quay lại",
                "Đóng");
    }
}
