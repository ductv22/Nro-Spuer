package nro.models.npc_list;

import java.time.LocalDate;
import java.time.LocalDateTime;
import nro.models.consts.ConstNpc;
import nro.models.consts.ConstTask;
import nro.models.item.Item;
import nro.models.services.AchievementService;
import nro.models.npc.Npc;
import nro.models.player.Player;
import nro.models.services.InventoryService;
import nro.models.services.ItemService;
import nro.models.services.PlayerService;
import nro.models.services.Service;
import nro.models.services.TaskService;
import nro.models.services_func.Input;
import nro.models.database.PlayerDAO;
/**
 *
 * @author By Đức Đẹp Trai
 *
 */
public class BoMong extends Npc {
private static final int ACTIVATION_COST = 10000; // đổi giá tuỳ bạn
private static final int MENU_ACTIVATE_ACCOUNT = 9701;
    public BoMong(int mapId, int status, int cx, int cy, int tempId, int avartar) {
        super(mapId, status, cx, cy, tempId, avartar);
    }

    @Override
    public void openBaseMenu(Player player) {
        if (!TaskService.gI().checkDoneTaskTalkNpc(player, this)) {
            if (canOpenNpc(player)) {
                if (this.mapId == 47 || this.mapId == 84) {

                    // ✅ CHỈ map 47 mới có menu kích hoạt
                    if (this.mapId == 47 && (player.getSession() == null || !player.getSession().actived)) {
                        this.createOtherMenu(player, ConstNpc.BASE_MENU,
                        "Tài khoản của ngươi chưa kích hoạt.\nKích hoạt để mở giao dịch (trade/ký gửi).",
                        "Nhiệm vụ\nhàng ngày",
                        "Nhiệm vụ\nthành tích",
                        this.mapId == 47 ? "Đổi thỏi vàng\nkhóa" : "Nạp Ngọc",
                        "Đổi vàng",
                        "Điểm danh",
                        "MTV\n(" + (ACTIVATION_COST / 1000) + "k)",
                        "Từ chối");
                    } else {
                        // menu cũ giữ nguyên
                        this.createOtherMenu(player, ConstNpc.BASE_MENU,
                        "Ngươi muốn có thêm ngọc thì chịu khó làm vài nhiệm vụ sẽ được ngọc thưởng",
                        "Nhiệm vụ\nhàng ngày",
                        "Nhiệm vụ\nthành tích",
                        this.mapId == 47 ? "Đổi thỏi vàng\nkhóa" : "Nạp Ngọc",
                        "Đổi vàng",
                        "Điểm danh",
                        "Từ chối");
                    }
                }
            }
        }
    }

    @Override
    public void confirmMenu(Player player, int select) {
        if (canOpenNpc(player)) {
            if (this.mapId == 47 || this.mapId == 84) {

                if (player.idMark.isBaseMenu()) {

                    // ✅ CHỈ map 47 + chưa active mới xử lý nút Kích hoạt (index 5)
                    boolean needActiveMenu = (this.mapId == 47
                            && player.getSession() != null
                            && !player.getSession().actived);

                    switch (select) {
                        case 0 -> {
                            if (player.playerTask.sideTask.template != null) {
                                String npcSay = "Nhiệm vụ hiện tại: " + player.playerTask.sideTask.getName() + " ("
                                        + player.playerTask.sideTask.getLevel() + ")"
                                        + "\nHiện tại đã hoàn thành: " + player.playerTask.sideTask.count + "/"
                                        + player.playerTask.sideTask.maxCount + " ("
                                        + player.playerTask.sideTask.getPercentProcess() + "%)\nSố nhiệm vụ còn lại trong ngày: "
                                        + player.playerTask.sideTask.leftTask + "/" + ConstTask.MAX_SIDE_TASK;
                                this.createOtherMenu(player, ConstNpc.MENU_OPTION_PAY_SIDE_TASK,
                                    npcSay + "\nĐiểm nhiệm vụ: " + player.playerTask.sideTask.exchangePoints + "/50",
                                    "Trả nhiệm\nvụ", "Hủy nhiệm\nvụ");
                            } else {
                                this.createOtherMenu(player, ConstNpc.MENU_OPTION_LEVEL_SIDE_TASK,
                                    "Tôi có vài nhiệm vụ theo cấp bậc, sức cậu có thể làm được cái nào?\n"
                                            + "Mỗi làn hoàn thành nhiệm vụ sẽ được cộng một điểm nhiệm vụ.\n"
                                            + "Điểm nhiệm vụ dùng để hoán đổi chỉ số tại NPC Vados tại làng Aru.\n"
                                            + "Cậu hãy ra gặp NPC Vados để biết thêm chi tiết.\n",
                                    "Dễ",
                                    "Bình thường",
                                    "Khó",
                                    "Rất khó",
                                    "Địa ngục",
                                    "Từ chối");
                            }
                        }
                        case 1 -> AchievementService.gI().openAchievementUI(player);
                        case 2 -> {
                            if (this.mapId == 47) {
                                Input.gI().createFormTradeGoldKhoa(player);
                            } else {
                                Input.gI().createFormTradeGem(player);
                            }
                        }
                        // ===================== TRADE GOLD MENU (NPC 17) =====================
                        // Map 47 & 84: mở form đổi VND -> Thỏi vàng (TRADE_GOLD)
                        // Logic xử lý input đã có sẵn trong Input#doInput (case TRADE_GOLD)
                        case 3 -> Input.gI().createFormTradeGold(player);
                        // =================== END TRADE GOLD MENU (NPC 17) ===================

                        case 4 -> {
                            if (player.lastCheckIn != null) {
                                LocalDate last = player.lastCheckIn.toLocalDate();
                                LocalDate today = LocalDate.now();
                                if (last.isEqual(today)) {
                                    Service.gI().sendThongBao(player, "Bạn đã điểm danh hôm nay rồi!");
                                    return;
                                }
                            }
                            player.lastCheckIn = LocalDateTime.now();
                            player.inventory.gem += 1000;

                            Item item1819 = ItemService.gI().createNewItem((short) 1819);
                            item1819.quantity = 100;
                            item1819.itemOptions.add(new Item.ItemOption(30, 0));

                            InventoryService.gI().addItemBag(player, item1819);
                            PlayerService.gI().sendInfoHpMpMoney(player);
                            InventoryService.gI().sendItemBags(player);
                            Service.gI().sendThongBao(player, "Điểm danh thành công! Bạn nhận được 1000 ngọc và 100 thỏi vàng khóa.");

                            try {
                                PlayerDAO.updatePlayer(player);
                            } catch (Exception e) {
                                System.err.println("[BoMong] Lỗi lưu điểm danh player=" + player.name + ": " + e.getMessage());
                            }
                        }

                        // ✅ Nút kích hoạt chỉ tồn tại khi map 47 và chưa active
                        case 5 -> {
                            if (needActiveMenu) {
                                this.createOtherMenu(player, MENU_ACTIVATE_ACCOUNT,
                                        "Kích hoạt tài khoản giá " + (ACTIVATION_COST / 1000) + "k VND.\n"
                                        + "Số dư hiện tại: " + player.getSession().vnd + " VND",
                                        "Đồng ý", "Đóng");
                            }
                        }
                    }
                } else if (player.idMark.getIndexMenu() == ConstNpc.MENU_OPTION_LEVEL_SIDE_TASK) {
                    switch (select) {
                        case 0, 1, 2, 3, 4 -> TaskService.gI().changeSideTask(player, (byte) select);
                    }
                } else if (player.idMark.getIndexMenu() == ConstNpc.MENU_OPTION_PAY_SIDE_TASK) {
                    switch (select) {
                        case 0 -> TaskService.gI().paySideTask(player);
                        case 1 -> TaskService.gI().removeSideTask(player);
                    }
                    
                } else if (player.idMark.getIndexMenu() == MENU_ACTIVATE_ACCOUNT) {
                    if (select == 0) {
                        boolean ok = PlayerDAO.activateAccount(player, ACTIVATION_COST); // dùng hàm bạn đã thêm
                        if (ok) {
                            this.npcChat(player, "Kích hoạt thành công! Giờ ngươi có thể giao dịch.");
                        } else {
                            this.npcChat(player, "Không đủ VND hoặc có lỗi. Vui lòng kiểm tra số dư!");
                        }
                    }
                    openBaseMenu(player); // refresh menu
                }

            }
        }
    }
}
