package nro.models.npc_list;

import nro.models.consts.ConstNpc;
import nro.models.item.Item;
import nro.models.matches.dai_hoi_vo_thuat.DeathOrAliveArena;
import nro.models.matches.giai_dau.DeathOrAliveArenaManager;
import nro.models.matches.dai_hoi_vo_thuat.DeathOrAliveArenaService;
import nro.models.npc.Npc;
import nro.models.player.Player;
import nro.models.services.InventoryService;
import nro.models.services.ItemService;
import nro.models.services.Service;
import nro.models.map.service.ChangeMapService;
import nro.models.combine.CombineService;
import nro.models.combine.CheTaoCuonSachCu;
import nro.models.combine.DoiSachTuyetKy;
import nro.models.combine.NangCapVatPham;
import nro.models.consts.ConstDailyGift;
import nro.models.daily_Giftcode.DailyGiftService;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import nro.models.shop.ShopService;
import nro.models.utils.Util;

/**
 *
 * @author By Đức Đẹp Trai
 *
 */
public class BaHatMit extends Npc {

    private static final int MENU_CONFIRM_REMOVE_ALL_CHARMS = 31720501;

    public BaHatMit(int mapId, int status, int cx, int cy, int tempId, int avartar) {
        super(mapId, status, cx, cy, tempId, avartar);
    }

    @Override
    public void openBaseMenu(Player player) {
        if (canOpenNpc(player)) {
            switch (this.mapId) {
                case 5 ->
                    this.createOtherMenu(player, ConstNpc.BASE_MENU,
                            "Ngươi tìm ta có việc gì?",
                            "Chức năng\npha lê",
                            "Võ đài\nSinh tử",
                            "Phân rã\nTrang bị\nKích hoạt",
                            "Tái tạo\nCapsule\nKích hoạt",
                            "Nâng cấp\nCải trang"
                    );

                case 112 -> {
                    if (Util.isAfterMidnight(player.lastTimePKVoDaiSinhTu)) {
                        player.haveRewardVDST = false;
                        player.thoiVangVoDaiSinhTu = 0;
                    }
                    if (player.haveRewardVDST) {
                        this.createOtherMenu(player, ConstNpc.BASE_MENU,
                                "Đây là phần thưởng cho con.",
                                "1 vệ tinh\nngẫu nhiên");
                        return;
                    }
                    if (DeathOrAliveArenaManager.gI().getVDST(player.zone) != null) {
                        if (DeathOrAliveArenaManager.gI().getVDST(player.zone).getPlayer().equals(player)) {
                            this.createOtherMenu(player, ConstNpc.BASE_MENU,
                                    "Ngươi muốn hủy đăng ký thi đấu võ đài?",
                                    "Top 100", "Đồng ý\n" + player.thoiVangVoDaiSinhTu + " thỏi vàng", "Từ chối", "Về\nđảo rùa");
                            return;
                        }
                        this.createOtherMenu(player, ConstNpc.BASE_MENU,
                                "Ngươi muốn đăng ký thi đấu võ đài?\nnhiều phần thưởng giá trị đang đợi ngươi đó",
                                "Top 100", "Bình chọn", "Đồng ý\n" + player.thoiVangVoDaiSinhTu + " thỏi vàng", "Từ chối", "Về\nđảo rùa");
                        return;
                    }
                    this.createOtherMenu(player, ConstNpc.BASE_MENU,
                            "Ngươi muốn đăng ký thi đấu võ đài?\nnhiều phần thưởng giá trị đang đợi ngươi đó",
                            "Top 100", "Đồng ý\n" + player.thoiVangVoDaiSinhTu + " thỏi vàng", "Từ chối", "Về\nđảo rùa");
                }
                case 174 ->
                    this.createOtherMenu(player, ConstNpc.BASE_MENU,
                            "Ngươi tìm ta có việc gì?",
                            "Quay về", "Từ chối");
                case 181 ->
                    this.createOtherMenu(player, ConstNpc.BASE_MENU,
                            "Ngươi tìm ta có việc gì?",
                            "Quay về", "Từ chối");
                default -> {
                    List<String> menu = new ArrayList<>(Arrays.asList("Sách\nTuyệt Kỹ", "Cửa hàng\nBùa", "Nâng cấp\nVật phẩm", "Làm phép\nNhập đá", "Nhập\nNgọc Rồng"));

                    // FIX: thêm option 30:0 cho Porata cấp 2/3 nếu item cũ còn thiếu.
                    ensurePorataOption30(player);

                    boolean hasBt1 = InventoryService.gI().findItem(player, 454);
                    boolean hasBt2 = InventoryService.gI().findItem(player, 921);
                    boolean hasBt3 = InventoryService.gI().findItem(player, 1816);
                    boolean isPorataMap = this.mapId == 42 || this.mapId == 43 || this.mapId == 44;

                    if (hasBt1 || hasBt2 || hasBt3) {
                        menu = new ArrayList<>(Arrays.asList(
                                "Sách\nTuyệt Kỹ",
                                "Cửa hàng\nBùa",
                                "Nâng cấp\nVật phẩm"
                        ));
                        if (isPorataMap) {
                            if (hasBt3) {
                                menu.add("Mở chỉ số\nBông tai\nPorata cấp\n3");
                            } else if (hasBt2) {
                                menu.add("Mở chỉ số\nBông tai\nPorata cấp\n2");
                                menu.add("Nâng cấp\nBông tai\nPorata cấp\n3");
                            } else {
                                menu.add("Nâng cấp\nBông tai\nPorata");
                            }
                        } else {
                            menu.add(hasBt2
                                    ? "Mở chỉ số\nBông tai\nPorata cấp\n2"
                                    : "Nâng cấp\nBông tai\nPorata");
                        }
                        menu.add("Làm phép\nNhập đá");
                        menu.add("Nhập\nNgọc Rồng");
                    }
                    if (DailyGiftService.checkDailyGift(player, ConstDailyGift.NHAN_BUA_MIEN_PHI)) {
                        menu.add(0, "Thưởng\nBùa 1h\nngẫu nhiên");
                    }
                    String[] menus = menu.toArray(new String[0]);
                    this.createOtherMenu(player, ConstNpc.BASE_MENU, "Ngươi tìm ta có việc gì?", menus);
                }
            }
        }
    }

    @Override
    public void confirmMenu(Player player, int select) {
        if (canOpenNpc(player)) {
            switch (this.mapId) {
                case 5 -> {
                    if (player.idMark.isBaseMenu()) {
                        switch (select) {
                            case 0 ->
                                createOtherMenu(player, 3,
                                        "Ta có thể giúp gì cho ngươi ?",
                                        "Ép sao\ntrang bị",
                                        "Pha lê\nhóa\ntrang bị",
                                        "Nâng cấp\nSao pha lê",
                                        "Đánh bóng\nSao pha lê",
                                        "Cường hóa\nlỗ sao\npha lê",
                                        "Tạo đá\nHematite",
                                        "Ấn hóa\nTrang bị");
                            case 1 ->
                                ChangeMapService.gI().changeMapNonSpaceship(player, 112, 200 + Util.nextInt(-100, 100), 408);
                            case 2 ->
                                CombineService.gI().openTabCombine(player, CombineService.PHAN_RA_TRANG_BI_KH);
                            case 3 ->
                                CombineService.gI().openTabCombine(player, CombineService.TAI_TAO_CAPSULE_KH);
                            case 4 ->
                                CombineService.gI().openTabCombine(player, CombineService.NANG_CAP_CAI_TRANG);
                        }
                    } else if (player.idMark.getIndexMenu() == 3) {
                        switch (select) {
                            case 0:
                                CombineService.gI().openTabCombine(player, CombineService.EP_SAO_TRANG_BI);
                                break;
                            case 1:
                                CombineService.gI().openTabCombine(player, CombineService.PHA_LE_HOA_TRANG_BI);
                                break;
                            case 2:
                                CombineService.gI().openTabCombine(player, CombineService.NANG_CAP_SAO_PHA_LE);
                                break;
                            case 3:
                                CombineService.gI().openTabCombine(player, CombineService.DANH_BONG_SAO_PHA_LE);
                                break;
                            case 4:
                                CombineService.gI().openTabCombine(player, CombineService.CUONG_HOA_LO_SAO_PHA_LE);
                                break;
                            case 5:
                                CombineService.gI().openTabCombine(player, CombineService.TAO_DA_HEMATITE);
                                break;
                            case 6:
                                createOtherMenu(player, ConstNpc.MENU_AN_HOA_TRANG_BI,
                                        "Ta có thể giúp gì cho ngươi ?",
                                        "Ấn hóa", "Giải Ấn", "Đóng");
                                break;
                        }
//                    } else if (player.idMark.getIndexMenu() == 4) {
//                        switch (select) {
//                            case 0:
//                                CombineService.gI().openTabCombine(player, CombineService.CHUYEN_HOA_TRANG_BI_VANG);
//                                break;
//                            case 1:
//                                CombineService.gI().openTabCombine(player, CombineService.CHUYEN_HOA_TRANG_BI_NGOC);
//                        }
                    } else if (player.idMark.getIndexMenu() == ConstNpc.MENU_AN_HOA_TRANG_BI) {
                        switch (select) {
                            case 0 -> CombineService.gI().openTabCombine(player, CombineService.AN_HOA_TRANG_BI);
                            case 1 -> CombineService.gI().openTabCombine(player, CombineService.GIAI_AN_TRANG_BI);
                            default -> {
                            }
                        }
                    } else if (player.idMark.getIndexMenu() == ConstNpc.MENU_START_COMBINE) {
                        switch (player.combineNew.typeCombine) {
                            case CombineService.EP_SAO_TRANG_BI, CombineService.PHA_LE_HOA_TRANG_BI,
                                CombineService.CHUYEN_HOA_TRANG_BI_VANG, CombineService.CHUYEN_HOA_TRANG_BI_NGOC,
                                CombineService.PHAN_RA_TRANG_BI_KH, CombineService.TAI_TAO_CAPSULE_KH,
                                CombineService.NANG_CAP_SAO_PHA_LE, CombineService.DANH_BONG_SAO_PHA_LE,
                                CombineService.CUONG_HOA_LO_SAO_PHA_LE, CombineService.TAO_DA_HEMATITE,
                                CombineService.NANG_CAP_BONG_TAI_3, CombineService.NANG_CHI_SO_BONG_TAI_3 -> {
                               switch (select) {
                                   case 0 ->
                                       CombineService.gI().startCombine(player);
                                   case 1 ->
                                       CombineService.gI().startCombineVip(player, 10);
                                   case 2 ->
                                       CombineService.gI().startCombineVip(player, 100);
                                   default -> {
                                   }
                               }
                           }

                           case CombineService.AN_HOA_TRANG_BI, CombineService.GIAI_AN_TRANG_BI,
                                   CombineService.NANG_CAP_CAI_TRANG -> {
                               if (select == 0) {
                                   CombineService.gI().startCombine(player);
                               }
                           }
                        }
                    }
                }
                case 112 -> {
                    if (player.idMark.isBaseMenu()) {
                        if (player.haveRewardVDST) {
                            switch (select) {
                                case 0 -> {
                                    if (InventoryService.gI().getCountEmptyBag(player) > 0) {
                                        Item item = ItemService.gI().createNewItem((short) (Util.nextInt(342, 345)));
                                        item.itemOptions.add(new Item.ItemOption(93, 30));
                                        InventoryService.gI().addItemBag(player, item);
                                        InventoryService.gI().sendItemBags(player);
                                        Service.gI().sendThongBao(player, "Bạn nhận được " + item.template.name);
                                        player.haveRewardVDST = false;
                                    } else {
                                        Service.gI().sendThongBao(player, "Hành trang không còn chỗ trống, không thể nhặt thêm");
                                    }
                                }
                            }
                            return;
                        }
                        if (DeathOrAliveArenaManager.gI().getVDST(player.zone) != null) {
                            if (DeathOrAliveArenaManager.gI().getVDST(player.zone).getPlayer().equals(player)) {
                                switch (select) {
                                    case 0 -> {
                                    }
                                    case 1 ->
                                        this.npcChat("Không thể thực hiện");
                                    case 2 -> {
                                    }
                                    case 3 ->
                                        ChangeMapService.gI().changeMapBySpaceShip(player, 5, -1, 1156);
                                }
                                return;
                            }
                            switch (select) {
                                case 0 -> {
                                }
                                case 1 ->
                                    this.createOtherMenu(player, ConstNpc.DAT_CUOC_HAT_MIT,
                                            "Phí bình chọn là 1 triệu vàng\nkhi trận đấu kết thúc\n90% tổng tiền bình chọn sẽ chia đều cho phe bình chọn chính xác",
                                            "Bình chọn cho " + DeathOrAliveArenaManager.gI().getVDST(player.zone).getPlayer().name + " (" + DeathOrAliveArenaManager.gI().getVDST(player.zone).getCuocPlayer() + ")",
                                            "Bình chọn cho hạt mít (" + DeathOrAliveArenaManager.gI().getVDST(player.zone).getCuocBaHatMit() + ")");
                                case 2 ->
                                    DeathOrAliveArenaService.gI().startChallenge(player);
                                case 3 -> {
                                }
                                case 4 ->
                                    ChangeMapService.gI().changeMapBySpaceShip(player, 5, -1, 1156);
                            }
                            return;
                        }
                        switch (select) {
                            case 0 -> {
                            }
                            case 1 ->
                                DeathOrAliveArenaService.gI().startChallenge(player);
                            case 2 -> {
                            }
                            case 3 ->
                                ChangeMapService.gI().changeMapBySpaceShip(player, 5, -1, 1156);
                        }
                    } else if (player.idMark.getIndexMenu() == ConstNpc.DAT_CUOC_HAT_MIT) {
                        if (DeathOrAliveArenaManager.gI().getVDST(player.zone) != null) {
                            switch (select) {
                                case 0 -> {
                                    if (player.inventory.gold >= 1_000_000) {
                                        DeathOrAliveArena vdst = DeathOrAliveArenaManager.gI().getVDST(player.zone);
                                        vdst.setCuocPlayer(vdst.getCuocPlayer() + 1);
                                        vdst.addBinhChon(player);
                                        player.binhChonPlayer++;
                                        player.zoneBinhChon = player.zone;
                                        player.inventory.gold -= 1_000_000;
                                        Service.gI().sendMoney(player);
                                    } else {
                                        Service.gI().sendThongBao(player, "Bạn không đủ vàng, còn thiếu " + Util.numberToMoney(1_000_000 - player.inventory.gold) + " vàng nữa");
                                    }
                                }
                                case 1 -> {
                                    if (player.inventory.gold >= 1_000_000) {
                                        DeathOrAliveArena vdst = DeathOrAliveArenaManager.gI().getVDST(player.zone);
                                        vdst.setCuocBaHatMit(vdst.getCuocBaHatMit() + 1);
                                        vdst.addBinhChon(player);
                                        player.binhChonHatMit++;
                                        player.zoneBinhChon = player.zone;
                                        player.inventory.gold -= 1_000_000;
                                        Service.gI().sendMoney(player);
                                    } else {
                                        Service.gI().sendThongBao(player, "Bạn không đủ vàng, còn thiếu " + Util.numberToMoney(1_000_000 - player.inventory.gold) + " vàng nữa");
                                    }
                                }
                            }
                        }
                    }
                }
                case 174 -> {
                    if (player.idMark.isBaseMenu()) {
                        switch (select) {
                            case 0 ->
                                ChangeMapService.gI().changeMapBySpaceShip(player, 5, -1, 1156);
                        }
                    }
                }
                case 181 -> {
                    if (player.idMark.isBaseMenu()) {
                        switch (select) {
                            case 0 ->
                                ChangeMapService.gI().changeMapBySpaceShip(player, 5, -1, 1156);
                        }
                    }
                }
                case 12, 14, 15, 42, 43, 44, 84 -> {
                    if (player.idMark.isBaseMenu()) {
                        boolean hasGift = DailyGiftService.checkDailyGift(player, ConstDailyGift.NHAN_BUA_MIEN_PHI);
                        boolean hasBt1 = InventoryService.gI().findItem(player, 454);
                        boolean hasBt2 = InventoryService.gI().findItem(player, 921);
                        boolean hasBt3 = InventoryService.gI().findItem(player, 1816);
                        boolean isPorataMap = this.mapId == 42 || this.mapId == 43 || this.mapId == 44;

                        int action = select;
                        if (hasGift && action == 0) {
                            int idItem = Util.nextInt(213, 219);
                            player.charms.addTimeCharms(idItem, 60);
                            Item bua = ItemService.gI().createNewItem((short) idItem);
                            Service.gI().sendThongBao(player, "Bạn vừa nhận thưởng " + bua.template.name);
                            DailyGiftService.updateDailyGift(player, ConstDailyGift.NHAN_BUA_MIEN_PHI);
                            return;
                        }
                        if (hasGift) {
                            action--;
                        }

                        switch (action) {
                            case 0 -> createOtherMenu(player, ConstNpc.MENU_SACH_TUYET_KY, "Ta có thể giúp gì cho ngươi ?",
                                    "Đóng thành\nSách cũ",
                                    "Đổi Sách\nTuyệt kỹ",
                                    "Giám định\nSách",
                                    "Tẩy\nSách",
                                    "Nâng cấp\nSách Tuyệt kỹ\nĐệ Tử",
                                    "Nâng cấp\nSách Tuyệt kỹ\nSư Phụ",
                                    "Hồi phục\nSách",
                                    "Phân rã\nSách");
                            case 1 -> createOtherMenu(player, ConstNpc.MENU_OPTION_SHOP_BUA, "Bùa của ta rất lợi hại, nhìn ngươi yếu đuối thế này, chắc muốn mua bùa để mạnh mẽ à, mua không ta bán cho, xài rồi lại thích cho mà xem.",
                                    "Bùa\n1 giờ",
                                    "Bùa\n8 giờ",
                                    "Bùa\n1 tháng",
                                    "Xóa\nbùa",
                                    "Đóng");
                            case 2 -> CombineService.gI().openTabCombine(player, CombineService.NANG_CAP_VAT_PHAM);
                            default -> {
                                if (isPorataMap) {
                                    if (hasBt3) {
                                        if (action == 3) {
                                            CombineService.gI().openTabCombine(player, CombineService.NANG_CHI_SO_BONG_TAI_3);
                                        } else if (action == 4) {
                                            CombineService.gI().openTabCombine(player, CombineService.LAM_PHEP_NHAP_DA);
                                        } else if (action == 5) {
                                            CombineService.gI().openTabCombine(player, CombineService.NHAP_NGOC_RONG);
                                        }
                                    } else if (hasBt2) {
                                        if (action == 3) {
                                            CombineService.gI().openTabCombine(player, CombineService.NANG_CHI_SO_BONG_TAI);
                                        } else if (action == 4) {
                                            CombineService.gI().openTabCombine(player, CombineService.NANG_CAP_BONG_TAI_3);
                                        } else if (action == 5) {
                                            CombineService.gI().openTabCombine(player, CombineService.LAM_PHEP_NHAP_DA);
                                        } else if (action == 6) {
                                            CombineService.gI().openTabCombine(player, CombineService.NHAP_NGOC_RONG);
                                        }
                                    } else if (hasBt1) {
                                        if (action == 3) {
                                            CombineService.gI().openTabCombine(player, CombineService.NANG_CAP_BONG_TAI);
                                        } else if (action == 4) {
                                            CombineService.gI().openTabCombine(player, CombineService.LAM_PHEP_NHAP_DA);
                                        } else if (action == 5) {
                                            CombineService.gI().openTabCombine(player, CombineService.NHAP_NGOC_RONG);
                                        }
                                    } else {
                                        if (action == 3) {
                                            CombineService.gI().openTabCombine(player, CombineService.LAM_PHEP_NHAP_DA);
                                        } else if (action == 4) {
                                            CombineService.gI().openTabCombine(player, CombineService.NHAP_NGOC_RONG);
                                        }
                                    }
                                } else {
                                    if (hasBt2) {
                                        if (action == 3) {
                                            CombineService.gI().openTabCombine(player, CombineService.NANG_CHI_SO_BONG_TAI);
                                        } else if (action == 4) {
                                            CombineService.gI().openTabCombine(player, CombineService.LAM_PHEP_NHAP_DA);
                                        } else if (action == 5) {
                                            CombineService.gI().openTabCombine(player, CombineService.NHAP_NGOC_RONG);
                                        }
                                    } else if (hasBt1) {
                                        if (action == 3) {
                                            CombineService.gI().openTabCombine(player, CombineService.NANG_CAP_BONG_TAI);
                                        } else if (action == 4) {
                                            CombineService.gI().openTabCombine(player, CombineService.LAM_PHEP_NHAP_DA);
                                        } else if (action == 5) {
                                            CombineService.gI().openTabCombine(player, CombineService.NHAP_NGOC_RONG);
                                        }
                                    } else {
                                        if (action == 3) {
                                            CombineService.gI().openTabCombine(player, CombineService.LAM_PHEP_NHAP_DA);
                                        } else if (action == 4) {
                                            CombineService.gI().openTabCombine(player, CombineService.NHAP_NGOC_RONG);
                                        }
                                    }
                                }
                            }
                        }
                    } else if (player.idMark.getIndexMenu() == ConstNpc.MENU_SACH_TUYET_KY) {
                        switch (select) {
                            case 0:
                                CheTaoCuonSachCu.showCombine(player);
                                break;
                            case 1:
                                DoiSachTuyetKy.showCombine(player);
                                break;
                            case 2:
                                CombineService.gI().openTabCombine(player, CombineService.GIAM_DINH_SACH);
                                break;
                            case 3:
                                CombineService.gI().openTabCombine(player, CombineService.TAY_SACH);
                                break;
                            case 4:
                                CombineService.gI().openTabCombine(player, CombineService.NANG_CAP_SACH_TUYET_KY);
                                break;
                            case 5:
                                CombineService.gI().openTabCombine(player, CombineService.NANG_CAP_SACH_TUYET_KY_SU_PHU);
                                break;
                            case 6:
                                CombineService.gI().openTabCombine(player, CombineService.HOI_PHUC_SACH);
                                break;
                            case 7:
                                CombineService.gI().openTabCombine(player, CombineService.PHAN_RA_SACH);
                                break;
                        }
                    } else if (player.idMark.getIndexMenu() == ConstNpc.DONG_THANH_SACH_CU) {
                        CheTaoCuonSachCu.cheTaoCuonSachCu(player);
                    } else if (player.idMark.getIndexMenu() == ConstNpc.DOI_SACH_TUYET_KY) {
                        if (select == 0) {
                            DoiSachTuyetKy.doiSachTuyetKy(player, false);
                        } else if (select == 1 && InventoryService.gI().findItemBag(player, 1794) != null) {
                            DoiSachTuyetKy.doiSachTuyetKy(player, true);
                        }
                    } else if (player.idMark.getIndexMenu() == ConstNpc.MENU_OPTION_SHOP_BUA) {
                        switch (select) {
                            case 0 ->
                                ShopService.gI().opendShop(player, "BUA_1H", true);
                            case 1 ->
                                ShopService.gI().opendShop(player, "BUA_8H", true);
                            case 2 ->
                                ShopService.gI().opendShop(player, "BUA_1M", true);
                            case 3 ->
                                createOtherMenu(player, MENU_CONFIRM_REMOVE_ALL_CHARMS,
                                        "Ngươi có chắc chắn muốn xóa toàn bộ bùa đang có không?\nTất cả thời gian bùa sẽ bị đưa về 0 và không thể khôi phục.",
                                        "Đồng ý", "Từ chối");
                        }
                    } else if (player.idMark.getIndexMenu() == MENU_CONFIRM_REMOVE_ALL_CHARMS) {
                        if (select == 0) {
                            player.charms.removeAllCharms();
                            Service.gI().sendThongBao(player, "Đã xóa toàn bộ bùa đang có.");
                        }
                    } else if (player.idMark.getIndexMenu() == ConstNpc.MENU_AN_HOA_TRANG_BI) {
                        switch (select) {
                            case 0 -> CombineService.gI().openTabCombine(player, CombineService.AN_HOA_TRANG_BI);
                            case 1 -> CombineService.gI().openTabCombine(player, CombineService.GIAI_AN_TRANG_BI);
                            default -> {
                            }
                        }
                    } else if (player.idMark.getIndexMenu() == ConstNpc.MENU_START_COMBINE) {
                        switch (player.combineNew.typeCombine) {
                            case CombineService.NANG_CAP_BONG_TAI, CombineService.NANG_CHI_SO_BONG_TAI, CombineService.NANG_CAP_BONG_TAI_3, CombineService.NANG_CHI_SO_BONG_TAI_3, CombineService.LAM_PHEP_NHAP_DA, CombineService.NHAP_NGOC_RONG, CombineService.GIAM_DINH_SACH, CombineService.TAY_SACH, CombineService.NANG_CAP_SACH_TUYET_KY, CombineService.NANG_CAP_SACH_TUYET_KY_SU_PHU, CombineService.HOI_PHUC_SACH, CombineService.PHAN_RA_SACH -> {
                                if (select == 0) {
                                    CombineService.gI().startCombine(player);
                                }
                            }
                            case CombineService.NANG_CAP_VAT_PHAM -> {
                                if (select == 0) {
                                    CombineService.gI().startCombine(player);
                                } else if (select == 1) {
                                    NangCapVatPham.nangCapVatPham(player);
                                }
                            }
                            case CombineService.AN_HOA_TRANG_BI, CombineService.GIAI_AN_TRANG_BI -> {
                                if (select == 0) {
                                    CombineService.gI().startCombine(player);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // FIX: thêm option 30:0 cho Porata cấp 2/3 nếu item cũ còn thiếu.
    private void ensurePorataOption30(Player player) {
        ensurePorataOption30InList(player.inventory.itemsBag);
        ensurePorataOption30InList(player.inventory.itemsBox);
    }

    private void ensurePorataOption30InList(List<Item> items) {
        for (Item item : items) {
            if (item != null && item.isNotNullItem() && (item.template.id == 921 || item.template.id == 1816)) {
                boolean hasOption30 = false;
                for (Item.ItemOption io : item.itemOptions) {
                    if (io != null && io.optionTemplate != null && io.optionTemplate.id == 30) {
                        hasOption30 = true;
                        break;
                    }
                }
                if (!hasOption30) {
                    item.itemOptions.add(new Item.ItemOption(30, 0));
                }
            }
        }
    }

}
