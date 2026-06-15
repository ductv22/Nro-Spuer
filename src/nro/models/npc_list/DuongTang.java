package nro.models.npc_list;
// Đức
// Đẹp
// Trai
import nro.models.consts.ConstNpc;
import nro.models.npc.Npc;
import nro.models.player.Player;
import nro.models.map.service.ChangeMapService;
import nro.models.services.Service;

public class DuongTang extends Npc {

    public DuongTang(int mapId, int status, int cx, int cy, int tempId, int avartar) {
        super(mapId, status, cx, cy, tempId, avartar);
    }

    @Override
    public void openBaseMenu(Player player) {
        if (!canOpenNpc(player)) return;

        // ĐƯỜNG TĂNG ở map 0: cho vào Ngũ Hành Sơn
        if (this.mapId == 0) {
            this.createOtherMenu(player, ConstNpc.BASE_MENU,
                    "Ngươi muốn vào Ngũ Hành Sơn không?\n"
                            + "Phải Đạt 1 Triệu 5 sức mạnh và\ndưới 60 tỉ sức mạnh",
                    "Vào Ngũ Hành Sơn", "Đóng");
            return;
        }

        // ĐƯỜNG TĂNG ở map 123: cho về lại Làng Aru (map 0)
        if (this.mapId == 123) {
            this.createOtherMenu(player, ConstNpc.BASE_MENU,
                    "Ngươi muốn quay về Làng Aru không?",
                    "Về Làng Aru", "Đóng");
        }
    }
//
    @Override
    public void confirmMenu(Player player, int select) {
        if (!canOpenNpc(player)) return;
        if (!player.idMark.isBaseMenu()) return;

        // Map 0 -> Map 123 (tọa độ 98,384)
        if (this.mapId == 0) {
            if (select == 0) {
                long power = player.nPoint.power;
                if (power < 1_500_000L || power >= 60_000_000_000L) {
                    Service.gI().sendThongBao(player,
                            "Sức mạnh của bạn không đủ điều kiện");
                    return;
                }
                ChangeMapService.gI().changeMap(player, 123, -1, 98, 384);
            }
            return;
        }

        // Map 123 -> Map 0
        if (this.mapId == 123) {
            if (select == 0) {
                ChangeMapService.gI().changeMap(player, 0, -1, 505, 432);
            }
        }
    }
}
