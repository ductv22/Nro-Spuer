package nro.models.npc_list;

import nro.models.consts.ConstNpc;
import nro.models.npc.Npc;
import nro.models.player.Player;
import nro.models.services.Service;
import nro.models.shop.ShopService;

public class BulmaBunnyDoiDiem extends Npc {

    public BulmaBunnyDoiDiem(int mapId, int status, int cx, int cy, int tempId, int avartar) {
        super(mapId, status, cx, cy, tempId, avartar);
    }

    @Override
    public void openBaseMenu(Player player) {
        if (!canOpenNpc(player)) {
            return;
        }
        createOtherMenu(player, ConstNpc.BASE_MENU,
                "Ta có thể đổi điểm sự kiện Hùng Vương cho ngươi.",
                "Đổi điểm",
                "Đóng");
    }

    @Override
    public void confirmMenu(Player player, int select) {
        if (!canOpenNpc(player)) {
            return;
        }
        if (player.idMark.isBaseMenu() && select == 0) {
            // FIX(HUNG_VUONG_EVENT_POINT_SHOP): Tách riêng shop đổi điểm khỏi Quy Lão hiện tại.
            ShopService.gI().opendShop(player, "BULMA_BUNNY_DOI_DIEM", false);
            return;
        }
        Service.gI().sendThongBao(player, "Hẹn ngươi dịp khác.");
    }
}
