package nro.models.services;

import nro.models.consts.ConstNpc;
import nro.models.intrinsic.Intrinsic;
import nro.models.player.Player;
import nro.models.server.Manager;
import nro.models.network.Message;
import nro.models.map.service.NpcService;
import nro.models.services.Service;
import nro.models.utils.Util;
import java.util.List;
import java.util.ArrayList;
import nro.models.item.Item;
import nro.models.server.Manager;
import java.util.LinkedHashMap; // ✅ FIX: chống trùng nội tại
import java.util.Map;

/**
 *
 * @author By Đức Đẹp Trai
 *
 */
public class IntrinsicService {

    private static IntrinsicService I;
    private static final int[] COST_OPEN = {10, 20, 40, 80, 160, 320, 640, 1280};

    public static IntrinsicService gI() {
        if (IntrinsicService.I == null) {
            IntrinsicService.I = new IntrinsicService();
        }
        return IntrinsicService.I;
    }

    public List<Intrinsic> getIntrinsics(byte playerGender) {
        switch (playerGender) {
            case 0:
                return Manager.INTRINSIC_TD;
            case 1:
                return Manager.INTRINSIC_NM;
            default:
                return Manager.INTRINSIC_XD;
        }
    }

    public Intrinsic getIntrinsicById(int id) {
        for (Intrinsic intrinsic : Manager.INTRINSICS) {
            if (intrinsic.id == id) {
                return new Intrinsic(intrinsic);
            }
        }
        return null;
    }

    public void sendInfoIntrinsic(Player player) {
        Message msg;
        try {
            // FIX(2026-03-03): Tránh NPE khi data_intrinsic lỗi/thiếu id=0 trong DB
            if (player.playerIntrinsic == null) {
                return;
            }
            if (player.playerIntrinsic.intrinsic == null) {
                player.playerIntrinsic.intrinsic = getIntrinsicById(0);
            }
            msg = new Message(112);
            msg.writer().writeByte(0);
            if (player.playerIntrinsic.intrinsic != null) {
                msg.writer().writeShort(player.playerIntrinsic.intrinsic.icon);
                msg.writer().writeUTF(player.playerIntrinsic.intrinsic.getName());
            } else {
                msg.writer().writeShort(0);
                msg.writer().writeUTF("Chưa có nội tại");
            }
            player.sendMessage(msg);
            msg.cleanup();
        } catch (Exception e) {
        }
    }
    // ✅ FIX: nội tại áp dụng cho hành tinh = nội tại hành tinh đó + nội tại dùng chung
        private boolean isApplicableForPlanet(Intrinsic in, byte gender) {
            if (in == null) return false;

            // bỏ nội tại rỗng
            if (in.id == 0) return false;

            // Các src thường dùng: 0/1/2 = 3 hành tinh, còn lại (3 hoặc -1...) = dùng chung
            boolean isUniversal = (in.gender < 0 || in.gender > 2); // ✅ an toàn cho nhiều kiểu DB
            return in.gender == gender || isUniversal;
        }

        // ✅ FIX: lấy list nội tại theo hành tinh + dùng chung, đồng thời KHỬ TRÙNG
        private List<Intrinsic> getIntrinsicsForPlayer(byte gender) {
            // Lấy toàn bộ intrinsic đang load (tuỳ src của bạn: có thể là Manager.INTRINSICS)
            // Nếu code bạn đã có getIntrinsics(gender) trả về list theo giới tính, vẫn dùng được.
            List<Intrinsic> src = getIntrinsics(gender);

            List<Intrinsic> out = new ArrayList<>();
            if (src == null || src.isEmpty()) return out;

            // khử trùng theo (icon + description) để loại các bản ghi trùng nội dung
            Map<String, Intrinsic> unique = new LinkedHashMap<>();
            for (Intrinsic in : src) {
                if (!isApplicableForPlanet(in, gender)) continue;

                String key = in.icon + "|" + in.getDescription();
                unique.putIfAbsent(key, in);
            }

            out.addAll(unique.values());
            return out;
        }

        public void showAllIntrinsic(Player player) {
            List<Intrinsic> listShow = getIntrinsicsForPlayer(player.gender);

            Message msg;
            try {
                msg = new Message(112);
                msg.writer().writeByte(1);
                msg.writer().writeByte(1);
                msg.writer().writeUTF("Nội tại");

                msg.writer().writeByte(listShow.size());
                for (Intrinsic it : listShow) {
                    msg.writer().writeShort(it.icon);
                    msg.writer().writeUTF(it.getDescription());
                }

                player.sendMessage(msg);
                msg.cleanup();
            } catch (Exception e) {
            }
        }
            // ✅ FIX 08/03: chỉ lấy nội tại đúng hành tinh + KHÔNG bị trùng lặp
            private List<Intrinsic> getIntrinsicsPlanetOnly(byte gender) {
                List<Intrinsic> src = getIntrinsics(gender);
                List<Intrinsic> out = new ArrayList<>();
                if (src == null || src.isEmpty()) return out;

                // Dedupe theo (icon + description) để loại cả trường hợp khác id nhưng cùng nội dung
                Map<String, Intrinsic> unique = new LinkedHashMap<>();

                for (Intrinsic in : src) {
                    if (in == null) continue;

                    // chỉ lấy đúng hành tinh và bỏ id=0 (nội tại rỗng)
                    if (in.id != 0 && in.gender == gender) {
                        String key = in.icon + "|" + in.getDescription(); // ✅ chống trùng UI
                        unique.putIfAbsent(key, in);
                    }
                }

                out.addAll(unique.values());
                return out;
            }

    public void showMenu(Player player) {
        NpcService.gI().createMenuConMeo(player, ConstNpc.INTRINSIC, -1,
                "Nội tại là một kỹ năng bị động hỗ trợ đặc biệt\nBạn có muốn mở hoặc thay đổi nội tại không?",
                "Xem\ntất cả\nNội Tại", "Mở\nNội Tại", "Mở VIP", "Từ chối");
    }

    public void showConfirmOpen(Player player) {
        NpcService.gI().createMenuConMeo(player, ConstNpc.CONFIRM_OPEN_INTRINSIC, -1, "Bạn muốn đổi Nội Tại khác\nvới giá là "
                + COST_OPEN[player.playerIntrinsic.countOpen] + " Tr vàng ?", "Mở\nNội Tại", "Từ chối");
    }

    public void showConfirmOpenVip(Player player) {
        NpcService.gI().createMenuConMeo(player, ConstNpc.CONFIRM_OPEN_INTRINSIC_VIP, -1,
                "Bạn có muốn mở Nội Tại\nvới giá là 100 ngọc và\ntái lập giá vàng quay lại ban đầu không?", "Mở\nNội VIP", "Từ chối");
    }

        private void changeIntrinsic(Player player) {
            // ✅ FIX 08/03: quay nội tại đúng hành tinh
            List<Intrinsic> list = getIntrinsicsForPlayer(player.gender);
            if (list.isEmpty()) {
                Service.gI().sendThongBao(player, "Chưa có nội tại cho hành tinh này!");
                return;
            }

            Intrinsic base = list.get(Util.nextInt(0, list.size() - 1));
            player.playerIntrinsic.intrinsic = new Intrinsic(base);
            player.playerIntrinsic.intrinsic.param1 = (short) Util.nextInt(base.paramFrom1, base.paramTo1);
            player.playerIntrinsic.intrinsic.param2 = (short) Util.nextInt(base.paramFrom2, base.paramTo2);

            String name = player.playerIntrinsic.intrinsic.getName();
            int index = name.indexOf(" [");
            if (index != -1) {
                Service.gI().sendThongBao(player, "Bạn nhận được Nội tại:\n" + name.substring(0, index));
            } else {
                Service.gI().sendThongBao(player, "Bạn nhận được Nội tại:\n" + name);
            }
            sendInfoIntrinsic(player);
        }

        public void doinoitai(Player player) {
            // ✅ FIX 08/03: quay nội tại đúng hành tinh
            List<Intrinsic> list = getIntrinsicsForPlayer(player.gender);
            if (list.isEmpty()) {
                Service.gI().sendThongBao(player, "Chưa có nội tại cho hành tinh này!");
                return;
            }

            Intrinsic base = list.get(Util.nextInt(0, list.size() - 1));
            player.playerIntrinsic.intrinsic = new Intrinsic(base);
            player.playerIntrinsic.intrinsic.param1 = (short) Util.nextInt(base.paramFrom1, base.paramTo1);
            player.playerIntrinsic.intrinsic.param2 = (short) Util.nextInt(base.paramFrom2, base.paramTo2);

            String name = player.playerIntrinsic.intrinsic.getName();
            int idx = name.indexOf(" [");
            Service.gI().sendThongBao(player, "Bạn nhận được Nội tại:\n" + (idx != -1 ? name.substring(0, idx) : name));
            sendInfoIntrinsic(player);
        }

    public void open(Player player) {
        if (player.nPoint.power >= 10000000000L) {
            int goldRequire = COST_OPEN[player.playerIntrinsic.countOpen] * 1000000;
            if (player.inventory.gold >= goldRequire) {
                player.inventory.gold -= goldRequire;
                PlayerService.gI().sendInfoHpMpMoney(player);
                changeIntrinsic(player);
                if (player.playerIntrinsic.countOpen < COST_OPEN.length - 1) {
                    player.playerIntrinsic.countOpen++;
                }
            } else {
                Service.gI().sendThongBao(player, "Bạn không đủ vàng, còn thiếu "
                        + Util.numberToMoney(goldRequire - player.inventory.gold) + " vàng nữa");
            }
        } else {
            Service.gI().sendThongBao(player, "Yêu cầu sức mạnh tối thiểu 10 tỷ");
        }
    }

    public void openVip(Player player) {
        if (player.nPoint.power >= 10000000000L) {
            int gemRequire = 100;
            if (player.inventory.gem >= 100) {
                player.inventory.gem -= gemRequire;
                PlayerService.gI().sendInfoHpMpMoney(player);
                changeIntrinsic(player);
                player.playerIntrinsic.countOpen = 0;
            } else {
                Service.gI().sendThongBao(player, "Bạn không có đủ ngọc, còn thiếu "
                        + (gemRequire - player.inventory.gem) + " ngọc nữa");
            }
        } else {
            Service.gI().sendThongBao(player, "Yêu cầu sức mạnh tối thiểu 10 tỷ");
        }
    }

}
