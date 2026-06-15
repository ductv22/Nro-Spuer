package nro.models.npc_list;

import nro.models.consts.ConstNpc;
import nro.models.npc.Npc;
import nro.models.player.Player;
import nro.models.services.Service;
import nro.models.shop.ShopService;

public class ChiChiHungVuong extends Npc {

    public ChiChiHungVuong(int mapId, int status, int cx, int cy, int tempId, int avartar) {
        super(mapId, status, cx, cy, tempId, avartar);
    }

    @Override
    public void openBaseMenu(Player player) {
        if (!canOpenNpc(player)) {
            return;
        }
        createOtherMenu(player, ConstNpc.BASE_MENU,
                "Shop Hùng Vương ở đây, ngươi muốn xem gì?",
                "Cửa hàng",
                "Đóng");
    }

    @Override
    public void confirmMenu(Player player, int select) {
        if (!canOpenNpc(player)) {
            return;
        }
        if (player.idMark.isBaseMenu() && select == 0) {
            // FIX(HUNG_VUONG_EVENT_SHOP): Tách riêng shop sự kiện khỏi Chi Chi hiện tại.
            ShopService.gI().opendShop(player, "CHI_CHI_HUNG_VUONG", false);
            return;
        }
        Service.gI().sendThongBao(player, "Hẹn ngươi dịp khác.");
    }
}
