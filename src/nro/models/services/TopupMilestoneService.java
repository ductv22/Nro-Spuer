package nro.models.services;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import nro.models.data.LocalManager;
import nro.models.item.Item;
import nro.models.network.MySession;
import nro.models.player.Player;
import nro.models.utils.Logger;


/**
 * Mốc nạp (claim reward theo account.tongnap).
 *
 * - Tổng nạp: lấy từ session.tongnap (đã load từ DB khi login)
 * - Trạng thái đã nhận: lưu trong cột account.reward theo key "mocnap".
 *   Format: key=value;key2=value2 (VD: mocnap=10000,20000,50000)
 */
public class TopupMilestoneService {

    private static TopupMilestoneService i;

    public static TopupMilestoneService gI() {
        if (i == null) {
            i = new TopupMilestoneService();
        }
        return i;
    }

    private TopupMilestoneService() {
    }

    // Có thể thêm mốc khác sau (10tr, 20tr, ...)
    public static final int[] MILESTONES = new int[]{
        10_000,
        20_000,
        50_000,
        100_000,
        500_000,
        1_000_000,
        2_000_000,
        5_000_000,
        200_000
    };

    /**
     * Các mốc hiển thị cho người chơi.
     * Giữ MILESTONES cũ để không lệch bitmask rewardData của tài khoản cũ.
     */
    public static final int[] VISIBLE_MILESTONES = new int[]{
        50_000,
        100_000,
        200_000,
        500_000,
        1_000_000,
        2_000_000,
        5_000_000
    };

    private static final String KEY_MOCNAP = "mocnap";

    /**
     * Một số server/schema lưu account.reward kiểu số (INT) -> ghi chuỗi "mocnap=..." sẽ bị MySQL ép về 0.
     * Triệu chứng: trong runtime vẫn chặn được, nhưng restart/bảo trì thì nhận lại được.
     *
     * ✅ Fix: hỗ trợ cả 2 format:
     *  - Format key=value;... (mặc định hiện tại)
     *  - Format số (bitmask) nếu rewardData chỉ chứa chữ số (VD: "0", "3", ...)
     */
    private boolean isNumericRewardData(String s) {
        if (s == null) return false;
        String raw = s.trim();
        return !raw.isEmpty() && raw.matches("\\d+");
    }

    private int milestoneIndex(int milestone) {
        for (int i = 0; i < MILESTONES.length; i++) {
            if (MILESTONES[i] == milestone) return i;
        }
        return -1;
    }

    public boolean hasReached(Player player, int milestone) {
        MySession s = player != null ? player.getSession() : null;
        return s != null && s.tongnap >= milestone;
    }

    public boolean hasClaimed(Player player, int milestone) {
        MySession s = player != null ? player.getSession() : null;
        if (s == null) {
            return false;
        }
        return getClaimedMilestones(s.rewardData).contains(milestone);
    }

    /**
     * Claim 1 mốc. Trả về true nếu claim thành công.
     */
    public boolean claim(Player player, int milestone) {
        return claimInternal(player, milestone, true);
    }

    /**
     * Claim tất cả mốc đủ điều kiện (chưa nhận). Trả về số mốc đã claim.
     */
    public int claimAll(Player player) {
        if (player == null || player.getSession() == null) {
            return 0;
        }
        int count = 0;
        int tongNap = player.getSession().tongnap;
        for (int m : VISIBLE_MILESTONES) {
            if (hasReached(player, m) && !hasClaimed(player, m)) {
                boolean ok = claimInternal(player, m, false);
                if (ok) {
                    count++;
                } else {
                    // dừng nếu thiếu ô trống hoặc lỗi
                    break;
                }
            }
        }
        if (count > 0) {
            Service.gI().sendThongBao(player, "Bạn đã nhận " + count + " mốc nạp (Tổng nạp: " + tongNap + " VND). ");
        } else {
            Service.gI().sendThongBao(player, "Không có mốc nào đủ điều kiện để nhận.");
        }
        return count;
    }

    private boolean claimInternal(Player player, int milestone, boolean notify) {
        if (player == null || player.getSession() == null) {
            return false;
        }
        MySession session = player.getSession();

        if (session.tongnap < milestone) {
            if (notify) {
                Service.gI().sendThongBao(player, "Bạn chưa đủ tổng nạp để nhận mốc " + formatVnd(milestone) + ".");
            }
            return false;
        }
        if (hasClaimed(player, milestone)) {
            if (notify) {
                Service.gI().sendThongBao(player, "Bạn đã nhận mốc " + formatVnd(milestone) + " rồi.");
            }
            return false;
        }

        // cần số ô trống tối thiểu = số món thưởng (ước lượng an toàn)
        int needSlot = Math.max(1, getRewardConfigs(milestone).size());
        if (InventoryService.gI().getCountEmptyBag(player) < needSlot) {
            if (notify) {
                Service.gI().sendThongBao(player, "Hành trang cần trống ít nhất " + needSlot + " ô để nhận quà.");
            }
            return false;
        }

        // 1) Cộng ngọc xanh trực tiếp (không chiếm ô hành trang) - giống logic điểm danh / mua ngọc
        int gemReward = getGemReward(milestone);
        if (gemReward > 0) {
            long newGem = (long) player.inventory.gem + (long) gemReward;
            if (newGem > Integer.MAX_VALUE) {
                newGem = Integer.MAX_VALUE;
            }
            player.inventory.gem = (int) newGem;
        }

        // 2) Thêm item vào hành trang
        List<Item> rewards = createRewards(milestone);
        for (Item it : rewards) {
            InventoryService.gI().addItemBag(player, it);
        }

        // 3) Gửi lại info tiền + túi đồ
        PlayerService.gI().sendInfoHpMpMoney(player);
        InventoryService.gI().sendItemBags(player);

        if (!markClaimedAndSave(session, milestone)) {
            if (notify) {
                Service.gI().sendThongBao(player, "Nhận quà thành công nhưng lưu trạng thái thất bại, vui lòng báo Admin.");
            }
            return true; // vẫn coi là đã nhận quà
        }

        if (notify) {
            String extra = gemReward > 0 ? (" ( +" + gemReward + " ngọc xanh )") : "";
            Service.gI().sendThongBao(player, "Bạn đã nhận quà mốc nạp " + formatVnd(milestone) + " thành công!" + extra);
        }
        return true;
    }

    /**
     * Tạo quà theo mốc.
     *
     * ✅ Bạn chỉnh quà ở đây: getRewardConfigs(milestone)
     * - Mỗi CASE là 1 mốc nạp.
     * - Sửa itemId / quantity / option theo ý bạn.
     */
    private List<Item> createRewards(int milestone) {
        List<Item> items = new ArrayList<>();
        for (RewardConfig cfg : getRewardConfigs(milestone)) {
            Item it = ItemService.gI().createNewItem(cfg.itemId);
            it.quantity = Math.max(1, cfg.quantity);
            it.itemOptions.clear();
            if (cfg.options != null) {
                for (int[] op : cfg.options) {
                    if (op != null && op.length >= 2) {
                        it.itemOptions.add(new Item.ItemOption(op[0], op[1]));
                    }
                }
            }
            items.add(it);
        }
        return items;
    }

    /**
     * ✅ CHỈNH QUÀ TỪNG MỐC Ở ĐÂY (switch-case) ✅
     *
     * Gợi ý option (bạn tự đổi theo server):
     * - 93  : Hạn sử dụng (ngày)
     * - 50/77/117/...: các chỉ số (tuỳ template option của bạn)
     * - 154 : Không bán lại (tuỳ server)
     */
    private List<RewardConfig> getRewardConfigs(int milestone) {
        switch (milestone) {
                case 50_000:
                    return Arrays.asList(
                        cfg((short) 457, 500, opt(30, 0)),
                        cfg((short) 1770, 1,
                            opt(50, 15),
                            opt(77, 15),
                            opt(103, 15),
                            opt(5, 10),
                            opt(30, 0),
                            opt(93, 7)
                        )
                    );
            case 100_000:
                return Arrays.asList(
                        cfg((short) 457, 1000, opt(30, 0)),
                        cfg((short) 222, 300, opt(30, 0)),
                        cfg((short) 223, 300, opt(30, 0)),
                        cfg((short) 224, 300, opt(30, 0)),
                        cfg((short) 14, 1, opt(30, 0)),
                        cfg((short) 15, 1, opt(30, 0)),
                        cfg((short) 16, 1, opt(30, 0)),
                        cfg((short) 17, 1, opt(30, 0)),
                        cfg((short) 18, 1, opt(30, 0)),
                        cfg((short) 19, 1, opt(30, 0)),
                        cfg((short) 20, 1, opt(30, 0)),
                        cfg((short) 987, 5, opt(73, 0)),
                        // Cải trang mẫu (860) - bạn chỉnh option tại đây
                        cfg((short) 1557, 1,
                                opt(50, 25),
                                opt(77, 25),
                                opt(103, 25),
                                opt(117, 20),
                                opt(5, 15),
                                opt(30, 0),
                                opt(93, 15)),
                        cfg((short) 1711, 1,
                                opt(50, 10),
                                opt(77, 5),
                                opt(103, 5),
                                opt(117, 5),
                                opt(30, 0),
                                opt(93, 15))
                );
            case 200_000:
                return Arrays.asList(
                        cfg((short) 457, 2000, opt(30, 0)),
                        cfg((short) 220, 400, opt(30, 0)),
                        cfg((short) 221, 400, opt(30, 0)),
                        cfg((short) 222, 400, opt(30, 0)),
                        cfg((short) 223, 400, opt(30, 0)),
                        cfg((short) 224, 400, opt(30, 0)),
                        cfg((short) 14, 2, opt(30, 0)),
                        cfg((short) 15, 2, opt(30, 0)),
                        cfg((short) 16, 2, opt(30, 0)),
                        cfg((short) 17, 2, opt(30, 0)),
                        cfg((short) 18, 2, opt(30, 0)),
                        cfg((short) 19, 2, opt(30, 0)),
                        cfg((short) 20, 2, opt(30, 0)),
                        cfg((short) 987, 7, opt(73, 0)),
                        cfg((short) 1557, 1,
                                opt(50, 28),
                                opt(77, 28),
                                opt(103, 28),
                                opt(117, 22),
                                opt(5, 18),
                                opt(30, 0),
                                opt(93, 15)),
                        cfg((short) 1711, 1,
                                opt(50, 12),
                                opt(77, 7),
                                opt(103, 7),
                                opt(117, 7),
                                opt(30, 0),
                                opt(93, 15))
                );

            case 500_000:
                return Arrays.asList(
                        cfg((short) 457, 5000, opt(30, 0)),
                        cfg((short) 220, 500, opt(30, 0)),
                        cfg((short) 221, 500, opt(30, 0)),
                        cfg((short) 222, 500, opt(30, 0)),
                        cfg((short) 223, 500, opt(30, 0)),
                        cfg((short) 224, 500, opt(30, 0)),
                        cfg((short) 14, 5, opt(30, 0)),
                        cfg((short) 15, 5, opt(30, 0)),
                        cfg((short) 16, 5, opt(30, 0)),
                        cfg((short) 17, 5, opt(30, 0)),
                        cfg((short) 18, 5, opt(30, 0)),
                        cfg((short) 19, 5, opt(30, 0)),
                        cfg((short) 20, 5, opt(30, 0)),
                        cfg((short) 987, 10, opt(73, 0)),
                        // Cải trang mẫu (860) - bạn chỉnh option tại đây
                        cfg((short) 1557, 1,
                                opt(50, 25),
                                opt(77, 25),
                                opt(103, 25),
                                opt(117, 20),
                                opt(5, 20),
                                opt(30, 0),
                                opt(93, 15)),
                        cfg((short) 1711, 1,
                                opt(50, 10),
                                opt(77, 5),
                                opt(103, 5),
                                opt(117, 5),
                                opt(30, 0),
                                opt(85, 0),
                                opt(93, 15))
                );
            case 1_000_000:
                return Arrays.asList(
                        cfg((short) 457, 10000, opt(30, 0)),
                        cfg((short) 220, 1000, opt(30, 0)),
                        cfg((short) 221, 1000, opt(30, 0)),
                        cfg((short) 222, 1000, opt(30, 0)),
                        cfg((short) 223, 1000, opt(30, 0)),
                        cfg((short) 224, 1000, opt(30, 0)),
                        cfg((short) 14, 10, opt(30, 0)),
                        cfg((short) 15, 10, opt(30, 0)),
                        cfg((short) 16, 10, opt(30, 0)),
                        cfg((short) 17, 10, opt(30, 0)),
                        cfg((short) 18,10, opt(30, 0)),
                        cfg((short) 19, 10, opt(30, 0)),
                        cfg((short) 20, 10, opt(30, 0)),
                        cfg((short) 987, 15, opt(73, 0)),
                        cfg((short) 1635, 10, opt(73, 0)),
                        cfg((short) 663, 99, opt(73, 0)),
                        cfg((short) 664, 99, opt(73, 0)),
                        cfg((short) 665, 99, opt(73, 0)),
                        cfg((short) 666, 99, opt(73, 0)),
                        cfg((short) 667, 99, opt(73, 0)),
                        cfg((short) 1537, 1, opt(73, 0)),
                        // Cải trang mẫu (860) - bạn chỉnh option tại đây
                        cfg((short) 1781, 1,
                                opt(50, 30),
                                opt(77, 30),
                                opt(103, 30),
                                opt(117, 25),
                                opt(5, 25),
                                opt(30, 0),
                                opt(93, 30)),
                        cfg((short) 1771, 1,
                                opt(50, 15),
                                opt(77, 15),
                                opt(103, 15),
                                opt(117, 15),
                                opt(5, 15),
                                opt(30, 0),
                                opt(85, 0),
                                opt(93, 30))
                );
            case 2_000_000:
                return Arrays.asList(
                        cfg((short) 457, 20000, opt(30, 0)),
                        cfg((short) 220, 1500, opt(30, 0)),
                        cfg((short) 221, 1500, opt(30, 0)),
                        cfg((short) 222, 1500, opt(30, 0)),
                        cfg((short) 223, 1500, opt(30, 0)),
                        cfg((short) 224, 1500, opt(30, 0)),
                        cfg((short) 14, 20, opt(30, 0)),
                        cfg((short) 15, 20, opt(30, 0)),
                        cfg((short) 16, 20, opt(30, 0)),
                        cfg((short) 17, 20, opt(30, 0)),
                        cfg((short) 18,20, opt(30, 0)),
                        cfg((short) 19, 20, opt(30, 0)),
                        cfg((short) 20, 20, opt(30, 0)),
                        cfg((short) 987, 50, opt(73, 0)),
                        cfg((short) 1635, 20, opt(73, 0)),
                        cfg((short) 663, 199, opt(73, 0)),
                        cfg((short) 664, 199, opt(73, 0)),
                        cfg((short) 665, 199, opt(73, 0)),
                        cfg((short) 666, 199, opt(73, 0)),
                        cfg((short) 667, 199, opt(73, 0)),
                        cfg((short) 1537, 2, opt(73, 0)),
                        cfg((short) 1798, 199, opt(73, 0)),
                        cfg((short) 1799, 199, opt(73, 0)),
                        cfg((short) 1800, 199, opt(73, 0)),
                        cfg((short) 1801, 199, opt(73, 0)),
                        cfg((short) 1802, 199, opt(73, 0)),
                        cfg((short) 1805, 199, opt(73, 0)),
                        // Cải trang mẫu (860) - bạn chỉnh option tại đây
                        cfg((short) 1567, 1,
                                opt(50, 35),
                                opt(77, 35),
                                opt(103, 35),
                                opt(117, 30),
                                opt(5, 30),
                                opt(160, 25),
                                
                                opt(30, 0),
                                opt(93, 30)),
                        cfg((short) 1771, 1,
                                opt(50, 15),
                                opt(77, 15),
                                opt(103, 15),
                                opt(117, 15),
                                opt(5, 15),
                                opt(30, 0),
                                opt(85, 0),
                                opt(93, 30))
                );
            case 5_000_000:
                return Arrays.asList(
                       cfg((short) 457, 50000, opt(30, 0)),
                        cfg((short) 220, 2000, opt(30, 0)),
                        cfg((short) 221, 2000, opt(30, 0)),
                        cfg((short) 222, 2000, opt(30, 0)),
                        cfg((short) 223, 2000, opt(30, 0)),
                        cfg((short) 224, 2000, opt(30, 0)),
                        cfg((short) 14, 50, opt(30, 0)),
                        cfg((short) 15, 50, opt(30, 0)),
                        cfg((short) 16, 50, opt(30, 0)),
                        cfg((short) 17, 50, opt(30, 0)),
                        cfg((short) 18,50, opt(30, 0)),
                        cfg((short) 19, 50, opt(30, 0)),
                        cfg((short) 20, 50, opt(30, 0)),
                        cfg((short) 987, 100, opt(73, 0)),
                        cfg((short) 1635, 50, opt(73, 0)),
                        cfg((short) 663, 500, opt(73, 0)),
                        cfg((short) 664, 500, opt(73, 0)),
                        cfg((short) 665, 500, opt(73, 0)),
                        cfg((short) 666, 500, opt(73, 0)),
                        cfg((short) 667, 500, opt(73, 0)),
                        cfg((short) 1537, 10, opt(73, 0)),
                        cfg((short) 1798, 500, opt(73, 0)),
                        cfg((short) 1799, 500, opt(73, 0)),
                        cfg((short) 1800, 500, opt(73, 0)),
                        cfg((short) 1801, 500, opt(73, 0)),
                        cfg((short) 1802, 500, opt(73, 0)),
                        cfg((short) 1805, 500, opt(73, 0)),
                        // Cải trang mẫu (860) - bạn chỉnh option tại đây
                        cfg((short) 1567, 1,
                                opt(50, 40),
                                opt(77, 40),
                                opt(103, 40),
                                opt(117, 40),
                                opt(5, 40),
                                opt(160, 30),
                                opt(106, 0),
                                opt(30, 0),
                                opt(14, 20),
                                opt(16, 30)),
                        cfg((short) 1771, 1,
                                opt(50, 20),
                                opt(77, 20),
                                opt(103, 20),
                                opt(117, 20),
                                opt(5, 20),
                                opt(30, 0),
                                opt(85, 0),
                                opt(14, 10)),
                        cfg((short) 1682, 1,
                                opt(50, 20),
                                opt(77, 20),
                                opt(103, 20),
                                opt(117, 20),
                                opt(5, 15),
                                opt(236, 15),                               
                                opt(30, 0)),
                        cfg((short) 1713, 1,
                                opt(50, 20),
                                opt(77, 20),
                                opt(103, 20),
                                opt(226, 15),
                                opt(5, 15),
                                opt(30, 0),
                                opt(236, 15),
                                opt(154, 0))
                );
            default:
                // Nếu bạn thêm mốc mới mà quên config -> rơi vào mặc định (thỏi vàng)
                return Arrays.asList(cfg((short) 457, Math.max(1, milestone / 1000), opt(30, 0)));
        }
    }

    /**
     * ✅ CHỈNH NGỌC XANH TỪNG MỐC Ở ĐÂY (switch-case) ✅
     *
     * - Trả về số ngọc xanh cộng thẳng vào player.inventory.gem khi claim mốc.
     * - Không chiếm ô hành trang.
     * - Bạn có thể chỉnh tuỳ ý theo server.
     */
    private int getGemReward(int milestone) {
        switch (milestone) {
            case 10_000:
                return 1000;
            case 20_000:
                return 2000;
            case 50_000:
                return 500;
            case 100_000:
                return 10000;
            case 200_000:
                return 20000;
            case 500_000:
                return 50000;
            case 1_000_000:
                return 100000;
            case 2_000_000:
                return 200000;
            case 5_000_000:
                return 500000;
            default:
                return 0;
        }
    }

    private RewardConfig cfg(short itemId, int quantity, int[]... options) {
        return new RewardConfig(itemId, quantity, options);
    }

    private int[] opt(int optionId, int param) {
        return new int[]{optionId, param};
    }

    private static class RewardConfig {
        final short itemId;
        final int quantity;
        final int[][] options;

        RewardConfig(short itemId, int quantity, int[]... options) {
            this.itemId = itemId;
            this.quantity = quantity;
            this.options = options;
        }
    }

    // -------------------- Preview text (UI mốc nạp) --------------------

    public String buildMilestoneMenuText(Player player, int milestone) {
        int tongnap = (player != null && player.getSession() != null) ? player.getSession().tongnap : 0;
        boolean reached = hasReached(player, milestone);
        boolean claimed = hasClaimed(player, milestone);
        String status = claimed ? "Đã nhận" : (reached ? "Có thể nhận" : "Chưa đạt mốc");

        StringBuilder sb = new StringBuilder();
        sb.append("MỐC NẠP ").append(formatVnd(milestone)).append("\n");
        sb.append("Tổng nạp: ").append(formatNumber(tongnap)).append(" VND\n");
        sb.append("Trạng thái: ").append(status).append("\n");
        return sb.toString();
    }

    public String buildMilestoneDetailText(Player player, int milestone) {
        int tongnap = (player != null && player.getSession() != null) ? player.getSession().tongnap : 0;
        boolean reached = hasReached(player, milestone);
        boolean claimed = hasClaimed(player, milestone);
        String status = claimed ? "Đã nhận" : (reached ? "Có thể nhận" : "Chưa đạt mốc");

        StringBuilder sb = new StringBuilder();
        sb.append("MỐC NẠP ").append(formatVnd(milestone)).append("\n");
        sb.append("Tổng nạp: ").append(formatNumber(tongnap)).append(" VND\n");
        sb.append("Trạng thái: ").append(status).append("\n");
        sb.append("PHẦN THƯỞNG:\n");
        sb.append(buildRewardsPreview(milestone));
        return sb.toString().trim();
    }

    public List<String> getRewardEntryLabels(int milestone) {
        List<String> labels = new ArrayList<>();
        int gemReward = getGemReward(milestone);
        if (gemReward > 0) {
            labels.add("Ngọc xanh\n+" + formatNumber(gemReward));
        }
        try {
            List<Item> rewards = createRewards(milestone);
            for (Item it : rewards) {
                if (it == null || it.template == null) {
                    continue;
                }
                labels.add(it.getName() + "\nx" + formatNumber(it.quantity));
            }
        } catch (Exception e) {
            Logger.logException(TopupMilestoneService.class, e);
        }
        return labels;
    }

    public int getRewardEntryCount(int milestone) {
        return getRewardEntryLabels(milestone).size();
    }

    public String buildRewardEntryDetail(int milestone, int index) {
        StringBuilder sb = new StringBuilder();
        int gemReward = getGemReward(milestone);
        int itemOffset = 0;
        if (gemReward > 0) {
            if (index == 0) {
                sb.append("Ngọc xanh\n");
                sb.append("Số lượng nhận: +").append(formatNumber(gemReward)).append("\n");
                sb.append("Nhận trực tiếp vào tài khoản, không chiếm ô hành trang.");
                return sb.toString();
            }
            itemOffset = 1;
        }

        try {
            List<Item> rewards = createRewards(milestone);
            int itemIndex = index - itemOffset;
            if (itemIndex < 0 || itemIndex >= rewards.size()) {
                return "Không tìm thấy thông tin phần thưởng.";
            }
            Item it = rewards.get(itemIndex);
            if (it == null || it.template == null) {
                return "Không tìm thấy thông tin phần thưởng.";
            }
            sb.append(it.getName()).append("\n");
            sb.append("Số lượng: x").append(formatNumber(it.quantity)).append("\n");
            if (it.itemOptions != null && !it.itemOptions.isEmpty()) {
                sb.append("\nChỉ số:\n");
                boolean wrote = false;
                for (Item.ItemOption io : it.itemOptions) {
                    String line = formatPreviewOption(io);
                    if (line == null || line.isEmpty()) {
                        continue;
                    }
                    wrote = true;
                    sb.append("- ").append(line).append("\n");
                }
                if (!wrote) {
                    sb.append("- Không có chỉ số đặc biệt\n");
                }
            } else {
                sb.append("\nKhông có chỉ số đặc biệt.\n");
            }
        } catch (Exception e) {
            Logger.logException(TopupMilestoneService.class, e);
            return "Không đọc được thông tin phần thưởng.";
        }
        return sb.toString().trim();
    }

    public String buildRewardsPreview(int milestone) {
        StringBuilder sb = new StringBuilder();
        try {
            int gemReward = getGemReward(milestone);
            if (gemReward > 0) {
                sb.append("• Ngọc xanh +").append(formatNumber(gemReward)).append("\n");
            }
            List<Item> rewards = createRewards(milestone);
            for (Item it : rewards) {
                if (it == null || it.template == null) {
                    continue;
                }
                sb.append("• ").append(it.getName()).append(" x").append(formatNumber(it.quantity)).append("\n");
                if (it.itemOptions != null && !it.itemOptions.isEmpty()) {
                    for (Item.ItemOption io : it.itemOptions) {
                        String line = formatPreviewOption(io);
                        if (line != null && !line.isEmpty()) {
                            sb.append("   + ").append(line).append("\n");
                        }
                    }
                }
            }
        } catch (Exception e) {
            Logger.logException(TopupMilestoneService.class, e);
        }
        return sb.toString().trim();
    }

    private String formatPreviewOption(Item.ItemOption io) {
        if (io == null || io.optionTemplate == null) {
            return null;
        }
        int optionId = io.optionTemplate.id;
        int param = io.param;
        switch (optionId) {
            case 73:
                return null;
            case 30:
                return "Không thể giao dịch";
            case 93:
                return "Hạn sử dụng: " + param + " ngày";
            case 154:
                return "Không thể bán lại";
            case 50:
                return "Sức đánh +" + param + "%";
            case 77:
                return "HP +" + param + "%";
            case 103:
                return "KI +" + param + "%";
            case 5:
                return "Sức đánh chí mạng +" + param + "%";
            case 14:
                return "Chí mạng +" + param + "%";
            case 16:
                return "Tốc độ di chuyển +" + param + "%";
            case 94:
                return "Giảm sát thương " + param + "%";
            case 108:
                return "Né đòn +" + param + "%";
            default:
                String raw = io.getOptionString();
                return raw != null ? raw.trim() : null;
        }
    }

    private String formatNumber(long value) {
        return String.format("%,d", value).replace(',', '.');
    }

    // -------------------- Save/Load rewardData --------------------

    private boolean markClaimedAndSave(MySession session, int milestone) {
        try {
            String current = session.rewardData;
            String newRewardData;

            // Nếu rewardData đang là số (schema INT hoặc đang lưu bitmask) HOẶC đang rỗng/null
            // => dùng bitmask để đảm bảo luôn persist được.
            if (current == null || current.trim().isEmpty() || isNumericRewardData(current)) {
                long mask;
                try {
                    mask = (current == null || current.trim().isEmpty()) ? 0L : Long.parseLong(current.trim());
                } catch (Exception ignored) {
                    mask = 0L;
                }
                int idx = milestoneIndex(milestone);
                if (idx >= 0 && idx < 62) {
                    mask |= (1L << idx);
                }
                newRewardData = String.valueOf(mask);
            } else {
                // Mặc định: lưu theo key=value;key2=value2 (dễ mở rộng sau này)
                Set<Integer> claimed = getClaimedMilestones(current);
                claimed.add(milestone);
                newRewardData = upsertKey(current, KEY_MOCNAP, joinClaimed(claimed));
            }

            int updated = LocalManager.executeUpdate(
                    "update account set reward = ? where id = ?", newRewardData, session.userId);
            if (updated <= 0) {
                return false;
            }
            session.rewardData = newRewardData;
            return true;
        } catch (Exception e) {
            Logger.logException(TopupMilestoneService.class, e);
            return false;
        }
    }

    private Set<Integer> getClaimedMilestones(String rewardData) {
        Set<Integer> set = new HashSet<>();
        if (rewardData == null || rewardData.trim().isEmpty()) {
            return set;
        }

        // ✅ Format số (bitmask): "0", "1", "3", ...
        // bit i tương ứng với MILESTONES[i]
        String raw0 = rewardData.trim();
        if (raw0.matches("\\d+")) {
            try {
                long mask = Long.parseLong(raw0);
                for (int i = 0; i < MILESTONES.length && i < 62; i++) {
                    if (((mask >> i) & 1L) == 1L) {
                        set.add(MILESTONES[i]);
                    }
                }
            } catch (Exception ignored) {
            }
            return set;
        }

        // Hỗ trợ format cũ: "MOCNAP:..." nếu có
        String raw = raw0;
        if (raw.startsWith("MOCNAP:")) {
            raw = KEY_MOCNAP + "=" + raw.substring("MOCNAP:".length());
        }

        Map<String, String> kv = parseKeyValue(raw);
        String v = kv.get(KEY_MOCNAP);
        if (v == null || v.trim().isEmpty()) {
            return set;
        }
        for (String part : v.split(",")) {
            try {
                int x = Integer.parseInt(part.trim());
                if (x > 0) {
                    set.add(x);
                }
            } catch (Exception ignored) {
            }
        }
        return set;
    }

    private Map<String, String> parseKeyValue(String raw) {
        Map<String, String> map = new HashMap<>();
        if (raw == null) {
            return map;
        }
        String[] parts = raw.split(";");
        for (String p : parts) {
            if (p == null) {
                continue;
            }
            String s = p.trim();
            if (s.isEmpty()) {
                continue;
            }
            int idx = s.indexOf('=');
            if (idx <= 0) {
                // không đúng format key=value -> bỏ qua
                continue;
            }
            String k = s.substring(0, idx).trim().toLowerCase();
            String v = s.substring(idx + 1).trim();
            if (!k.isEmpty()) {
                map.put(k, v);
            }
        }
        return map;
    }

    private String upsertKey(String rewardData, String key, String value) {
        Map<String, String> kv = parseKeyValue(rewardData);
        kv.put(key.toLowerCase(), value);
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (Map.Entry<String, String> e : kv.entrySet()) {
            if (!first) {
                sb.append(';');
            }
            first = false;
            sb.append(e.getKey()).append('=').append(e.getValue() == null ? "" : e.getValue());
        }
        return sb.toString();
    }

    private String joinClaimed(Set<Integer> claimed) {
        List<Integer> list = new ArrayList<>(claimed);
        Collections.sort(list);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(list.get(i));
        }
        return sb.toString();
    }

    // -------------------- Helpers --------------------

    public String formatVnd(int vnd) {
        if (vnd >= 1_000_000) {
            if (vnd % 1_000_000 == 0) {
                return (vnd / 1_000_000) + "tr";
            }
            return String.format("%.1ftr", vnd / 1_000_000.0);
        }
        if (vnd >= 1_000) {
            if (vnd % 1_000 == 0) {
                return (vnd / 1_000) + "k";
            }
            return String.format("%.1fk", vnd / 1_000.0);
        }
        return String.valueOf(vnd);
    }
}
