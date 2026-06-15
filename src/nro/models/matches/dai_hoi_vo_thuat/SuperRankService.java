package nro.models.matches.dai_hoi_vo_thuat;
import nro.models.consts.ConstSuperRank;
import java.util.List;
import nro.models.consts.ConstTaskBadges;
import nro.models.database.MrBlue;
import nro.models.database.SuperRankDAO;
import nro.models.managers.SuperRankManager;
import nro.models.matches.dai_hoi_vo_thuat.SuperRank;
import nro.models.matches.dai_hoi_vo_thuat.SuperRankBuilder;
import nro.models.map.Map;
import nro.models.map.Zone;
import nro.models.network.Message;
import nro.models.player.Player;
import nro.models.item.Item;
import nro.models.server.Client;
import nro.models.map.service.MapService;
import nro.models.services.Service;
import nro.models.services.InventoryService;
import nro.models.task.BadgesTaskService;
import nro.models.utils.Logger;
import nro.models.utils.TimeUtil;
import nro.models.utils.Util;

public class SuperRankService {

    private static SuperRankService instance;

    public static SuperRankService gI() {
        if (instance == null) {
            instance = new SuperRankService();
        }
        return instance;
    }

    public void competing(Player player, long id) {
        try {
            if (player == null || player.zone == null || player.zone.map == null || player.zone.map.mapId != 113 || id == -1) {
                return;
            }
            SuperRankDAO.syncPlayersFromPlayerTable();
            SuperRankDAO.loadData(player);
            Player pl = loadPlayer(id);
            if (pl == null || pl.superRank == null) {
                Service.gI().sendThongBao(player, "Không tìm thấy đối thủ Siêu Hạng");
                return;
            }
            SuperRankDAO.loadData(pl);
            if (SuperRankManager.gI().currentlyCompeting(player.id)) {
                Service.gI().sendThongBao(player, ConstSuperRank.TEXT_DANG_THI_DAU);
                return;
            } else if (SuperRankManager.gI().currentlyCompeting(pl.id)) {
                Service.gI().sendThongBao(player, ConstSuperRank.TEXT_DOI_THU_DANG_THI_DAU);
                return;
            } else if (SuperRankManager.gI().awaitingCompetition(player.id)) {
                Service.gI().sendThongBao(player, ConstSuperRank.TEXT_DANG_CHO);
                return;
            } else if (SuperRankManager.gI().awaitingCompetition(pl.id)) {
                Service.gI().sendThongBao(player, ConstSuperRank.TEXT_DOI_THU_CHO_THI_DAU);
                return;
            } else if (player.superRank.rank < pl.superRank.rank) {
                Service.gI().sendThongBao(player, ConstSuperRank.TEXT_DUOI_HANG);
                return;
            } else if (player.superRank.rank == pl.superRank.rank || pl.id == player.id) {
                Service.gI().sendThongBao(player, ConstSuperRank.TEXT_CHINH_MINH);
                return;
            }
            String challengeError = getChallengeRankError(player.superRank.rank, pl.superRank.rank);
            if (challengeError != null) {
                Service.gI().sendThongBao(player, challengeError);
                return;
            }
            int menuType = player.idMark.getMenuType();
            switch (menuType) {
                case 0 -> Service.gI().sendThongBao(player, ConstSuperRank.TEXT_TOP_100);
                case 1 -> {
                    if (!checkChallengeFee(player)) {
                        return;
                    }
                    if (SuperRankManager.gI().SPRCheck(player.zone)) {
                        Service.gI().sendThongBao(player, ConstSuperRank.TEXT_CHO_IT_PHUT);
                        SuperRankManager.gI().addWSPR(player.id, pl.id);
                    } else {
                        SuperRankManager.gI().addSPR(new SuperRank(player, id, player.zone));
                    }
                }
                case 2 -> {
                    Zone zone = getZone(113);
                    if (zone == null) {
                        Service.gI().sendThongBao(player, "Tất cả võ đài Siêu Hạng đang bận, vui lòng thử lại sau");
                        return;
                    }
                    if (!checkChallengeFee(player)) {
                        return;
                    }
                    SuperRankManager.gI().addSPR(new SuperRank(player, id, zone));
                }
            }
        } catch (Exception e) {
            Logger.logException(SuperRankService.class, e, "Lỗi bắt đầu thách đấu Siêu Hạng");
            Service.gI().sendThongBao(player, "Có lỗi khi bắt đầu thách đấu, vui lòng thử lại");
        }
    }

    private String getChallengeRankError(int playerRank, int rivalRank) {
        if (playerRank <= 0 || rivalRank <= 0) {
            return "Dữ liệu hạng Siêu Hạng chưa hợp lệ";
        }
        if (playerRank <= 10) {
            int rankDistance = playerRank - rivalRank;
            if (rankDistance > ConstSuperRank.MAX_CHALLENGE_DISTANCE_IN_TOP_10) {
                return ConstSuperRank.TEXT_KHONG_THE_THI_DAU_TREN_2_HANG;
            }
            return null;
        }
        if (rivalRank < 10) {
            return ConstSuperRank.TEXT_KHONG_THE_NHAY_QUA_TOP_10;
        }
        int rankDistance = playerRank - rivalRank;
        if (rankDistance > ConstSuperRank.MAX_CHALLENGE_RANK_DISTANCE) {
            return ConstSuperRank.TEXT_KHONG_THE_THI_DAU_QUA_10_HANG;
        }
        return null;
    }

    private boolean checkChallengeFee(Player player) {
        if (player == null || player.superRank == null || player.inventory == null) {
            return false;
        }
        // Vé miễn phí chỉ bị trừ khi người chơi thách đấu thua. Nếu còn vé, cho vào trận ngay.
        if (player.superRank.ticket > 0) {
            return true;
        }
        Item thoiVang = InventoryService.gI().findItemBag(player, ConstSuperRank.SUPER_RANK_FEE_ITEM_ID);
        if (thoiVang == null || thoiVang.quantity < ConstSuperRank.SUPER_RANK_FEE_QUANTITY) {
            Service.gI().sendThongBao(player, "Bạn cần " + ConstSuperRank.SUPER_RANK_FEE_QUANTITY + " thỏi vàng để thách đấu Siêu Hạng");
            return false;
        }
        InventoryService.gI().subQuantityItemsBag(player, thoiVang, ConstSuperRank.SUPER_RANK_FEE_QUANTITY);
        InventoryService.gI().sendItemBags(player);
        Service.gI().sendThongBao(player, "Đã trừ " + ConstSuperRank.SUPER_RANK_FEE_QUANTITY + " thỏi vàng để thách đấu Siêu Hạng");
        SuperRankDAO.updatePlayer(player);
        return true;
    }

    public void topList(Player player, int type) {
        long st = System.currentTimeMillis();
        player.idMark.setMenuType(type);
        Message msg = null;
        try {
            SuperRankDAO.syncPlayersFromPlayerTable();
            SuperRankDAO.loadData(player);
            List<SuperRankBuilder> list = type == 0 ? SuperRankDAO.getPlayerListInRank(player.superRank.rank, 100) : SuperRankDAO.getPlayerListInRankRange(player.superRank.rank, 11);
            msg = new Message(-96);
            msg.writer().writeByte(0);
            msg.writer().writeUTF(type == 0 ? "Top 100 Cao Thủ" : "Danh sách thách đấu Siêu Hạng");
            msg.writer().writeByte(list.size());
            for (int i = 0; i < list.size(); i++) {
                SuperRankBuilder sb = list.get(i);
                msg.writer().writeInt(sb.getRank());
                msg.writer().writeInt((int) sb.getId());
                msg.writer().writeShort(sb.getHead());
                if (214 < player.getSession().version) {
                    msg.writer().writeShort(-1);
                }
                msg.writer().writeShort(sb.getBody());
                msg.writer().writeShort(sb.getLeg());
                msg.writer().writeUTF(sb.getName());
                msg.writer().writeUTF(textStatus(sb));
                msg.writer().writeUTF(sb.getInfo());
            }
            player.sendMessage(msg);
            msg.cleanup();
            for (SuperRankBuilder sb : list) {
                sb.dispose();
            }
            list.clear();
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            if (msg != null) {
                msg.cleanup();
            }
        }
    }


    public Player loadPlayer(long id) {
        Player pl = MrBlue.loadById(id);
        if (pl != null) {
            pl.setClothes.setup();
            if (pl.pet != null) {
                pl.pet.setClothes.setup();
            }
            pl.nPoint.calPoint();
        }
        return pl;
    }

    public Player getPlayer(long id) {
        return Client.gI().getPlayer(id);
    }

    public String textInfo(Player pl) {
        pl.setClothes.setup();
        if (pl.pet != null) {
            pl.pet.setClothes.setup();
        }
        pl.nPoint.calPoint();
        String text = "HP " + Util.formatNumber(pl.nPoint.hpMax) + "\n";
        text += "Sức đánh " + Util.formatNumber(pl.nPoint.dame) + "\n";
        text += "Giáp " + Util.formatNumber(pl.nPoint.def) + "\n";
        text += pl.superRank.win + ":" + pl.superRank.lose;
        return text;
    }

    public String textInfoNew(Player pl) {
        if (pl == null || pl.nPoint == null) {
            return "Không xác định!";
        }
        pl.setClothes.setup();
        if (pl.pet != null) {
            pl.pet.setClothes.setup();
        }
        pl.nPoint.calPoint();
        StringBuilder text = new StringBuilder("HP: " + Util.formatNumber(pl.nPoint.hpMax) + "\n");
        text.append("Sức đánh: ").append(Util.formatNumber(pl.nPoint.dame)).append("\n");
        text.append("Giáp: ").append(Util.formatNumber(pl.nPoint.def)).append("\n");
        if (pl.superRank.history.isEmpty()) {
            text.append("Thắng/Thua: ").append(pl.superRank.win).append("/").append(pl.superRank.lose);
        } else {
            text.append(pl.superRank.win).append(":").append(pl.superRank.lose);
        }
        for (int i = 0; i < pl.superRank.history.size(); i++) {
            String history = pl.superRank.history.get(i);
            long lastTime = pl.superRank.lastTime.get(i);
            text.append("\n").append(history).append(" ").append(TimeUtil.getTimeLeft(lastTime));
        }
        return text.toString();
    }

    public String textStatus(SuperRankBuilder srb) {
        if (SuperRankManager.gI().awaitingCompetition(srb.getId())) {
            return ConstSuperRank.TEXT_DANG_CHO;
        } else if (SuperRankManager.gI().currentlyCompeting(srb.getId())) {
            return SuperRankManager.gI().getCompeting(srb.getId());
        }
        return textReward(srb.getRank());
    }

    public String textReward(int rank) {
        int quantity = reward(rank);
        if (quantity <= 0) {
            return "";
        }
        return "+" + quantity + " thỏi vàng/ngày";
    }

    /**
     * Phần thưởng Siêu Hạng mỗi ngày, gửi bằng vật phẩm thỏi vàng id 1819.
     */
    public int reward(int rank) {
        if (rank == 1) {
            return 500;
        } else if (rank == 2) {
            return 300;
        } else if (rank == 3) {
            return 200;
        } else if (rank >= 4 && rank <= 10) {
            return 100;
        } else if (rank >= 11 && rank <= 100) {
            return 50;
        } else if (rank > 100) {
            return 10;
        }
        return -1;
    }

    public Zone getZone(int mapId) {
        Map map = MapService.gI().getMapById(mapId);
        try {
            if (map != null) {
                int zoneId = 0;
                while (zoneId < map.zones.size()) {
                    Zone zonez = map.zones.get(zoneId);
                    if (!SuperRankManager.gI().SPRCheck(zonez)) {
                        return zonez;
                    }
                    zoneId++;
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

}
