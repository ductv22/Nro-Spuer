package nro.models.managers;
import nro.models.data.LocalManager;
import nro.models.player_system.GiftCode;
import nro.models.player.Player;
import nro.models.map.service.NpcService;
import nro.models.services.Service;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import nro.models.services.InventoryService;

public class GiftCodeManager {

    public String name;
    // FIX(RELOAD): CopyOnWriteArrayList giúp hot-reload giftcode không làm vỡ vòng lặp đang duyệt.
    public final List<GiftCode> listGiftCode = new CopyOnWriteArrayList<>();

    private static GiftCodeManager instance;

    public static GiftCodeManager gI() {
        if (instance == null) {
            instance = new GiftCodeManager();
        }
        return instance;
    }

    public GiftCode checkUseGiftCode(Player player, String code) {
        if (code == null || code.trim().isEmpty()) {
            Service.gI().sendThongBao(player, "Code không chính xác!");
            return null;
        }
        for (GiftCode giftCode : listGiftCode) {
            if (giftCode.code.equals(code)) {
                if (giftCode.timeCode()) {
                    Service.gI().sendThongBao(player, "Code đã hết hạn");
                    return null;
                }
                if (giftCode.countLeft == 0) {
                    Service.gI().sendThongBaoOK(player, "Giftcode đã hết");
                    return null;
                } else if (giftCode.isUsedGiftCode(player)) {
                    Service.gI().sendThongBaoOK(player, "Tham lam!");
                    return null;
                }
                if (InventoryService.gI().getCountEmptyBag(player) < giftCode.detail.size()) {
                    Service.gI().sendThongBaoOK(player, "Cần tối thiểu " + giftCode.detail.size() + " ô hành trang trống");
                    return null;
                }
                return giftCode;
            }
        }
        Service.gI().sendThongBao(player, "Code không chính xác!");
        return null;
    }

    public boolean reserveGiftCode(Player player, GiftCode giftCode) {
        if (player == null || giftCode == null) {
            return false;
        }
        synchronized (giftCode) {
            if (giftCode.timeCode()) {
                Service.gI().sendThongBao(player, "Code đã hết hạn");
                return false;
            }
            if (giftCode.countLeft == 0) {
                Service.gI().sendThongBaoOK(player, "Giftcode đã hết");
                return false;
            }
            if (giftCode.isUsedGiftCode(player)) {
                Service.gI().sendThongBaoOK(player, "Tham lam!");
                return false;
            }
            if (InventoryService.gI().getCountEmptyBag(player) < giftCode.detail.size()) {
                Service.gI().sendThongBaoOK(player, "Cần tối thiểu " + giftCode.detail.size() + " ô hành trang trống");
                return false;
            }
            try {
                int updated = LocalManager.executeUpdate(
                        "update giftcode set count_left = case when count_left = -1 then -1 else count_left - 1 end where id = ? and (count_left > 0 or count_left = -1)",
                        giftCode.id);
                if (updated <= 0) {
                    giftCode.countLeft = 0;
                    Service.gI().sendThongBaoOK(player, "Giftcode đã hết");
                    return false;
                }
                if (giftCode.countLeft > 0) {
                    giftCode.countLeft -= 1;
                }
                return true;
            } catch (Exception e) {
                e.printStackTrace();
                Service.gI().sendThongBao(player, "Có lỗi xảy ra khi sử dụng giftcode");
                return false;
            }
        }
    }

    public void rollbackGiftCodeCount(GiftCode giftCode) {
        if (giftCode == null) {
            return;
        }
        synchronized (giftCode) {
            try {
                LocalManager.executeUpdate(
                        "update giftcode set count_left = case when count_left = -1 then -1 else count_left + 1 end where id = ?",
                        giftCode.id);
                if (giftCode.countLeft > 0) {
                        giftCode.countLeft -= 1;
                    }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    public void markUsedGiftCode(Player player, String code) {
        if (player != null && code != null && !player.giftCode.isUsedGiftCode(code)) {
            player.giftCode.add(code);
        }
    }

    public void updateGiftCode(GiftCode giftcode) {
        try {
            LocalManager.executeUpdate("update giftcode set count_left = ? where id = ?", giftcode.countLeft, giftcode.id);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void checkInfomationGiftCode(Player p) {
        StringBuilder sb = new StringBuilder();
        for (GiftCode giftCode : listGiftCode) {
            sb.append("Code: ").append(giftCode.code).append(", Số lượng còn lại: ").append(giftCode.countLeft).append("\b")
                    .append("Ngày tạo: ")
                    .append(giftCode.datecreate).append(", Ngày hết hạn: ").append(giftCode.dateexpired)
                    .append("\n");
        }
        sb.deleteCharAt(sb.length() - 1);
        NpcService.gI().createTutorial(p, 5073, sb.toString());
    }

}
