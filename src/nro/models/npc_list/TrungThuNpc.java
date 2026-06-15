package nro.models.npc_list;

import nro.models.consts.ConstNpc;
import nro.models.npc.Npc;
import nro.models.player.Player;
import nro.models.services.Service;
import nro.models.shop.ShopService;

public class TrungThuNpc extends Npc {

    private static final int MENU_MAIN = 9700;
    private static final int MENU_DOI_THUONG = 9701;

    public TrungThuNpc(int mapId, int status, int cx, int cy, int tempId, int avatar) {
        super(mapId, status, cx, cy, tempId, avatar);
    }

    @Override
    public void openBaseMenu(Player player) {
        if (!canOpenNpc(player)) {
            return;
        }
        createOtherMenu(player, MENU_MAIN,
                "Sự kiện Trung Thu đang mở. Ngươi muốn làm gì?",
                "Đổi\nthưởng",
                "Cửa\nhàng",
                "Đổi đuôi\nkhỉ",
                "Đóng");
    }

    @Override
    public void confirmMenu(Player player, int select) {
        if (!canOpenNpc(player)) {
            return;
        }
        switch (player.idMark.getIndexMenu()) {
            case MENU_MAIN:
                if (select == 0) {
                    createOtherMenu(player, MENU_DOI_THUONG,
                            "Chọn loại cửa hàng đổi thưởng Trung Thu.",
                            "Đổi bằng\nđiểm",
                            "Cửa hàng\nthỏi vàng",
                            "Đóng");
                } else if (select == 1) {
                    ShopService.gI().opendShop(player, "TRUNG_THU_CUA_HANG", false);
                } else if (select == 2) {
                    ShopService.gI().opendShop(player, "TRUNG_THU_DUOI_KHI", false);
                }
                break;
            case MENU_DOI_THUONG:
                if (select == 0) {
                    ShopService.gI().opendShop(player, "TRUNG_THU_DOI_DIEM", false);
                } else if (select == 1) {
                    ShopService.gI().opendShop(player, "TRUNG_THU_THOI_VANG", false);
                }
                break;
            default:
                Service.gI().sendThongBao(player, "Hẹn ngươi dịp khác.");
                break;
        }
    }
}
