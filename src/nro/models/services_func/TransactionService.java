package nro.models.services_func;
import nro.models.data.LocalManager;
import nro.models.database.PlayerDAO;
import nro.models.player.Player;
import nro.models.network.Message;
import nro.models.server.Client;
import nro.models.server.Maintenance;
import nro.models.services.Service;
import nro.models.utils.Functions;
import nro.models.utils.Logger;
import nro.models.utils.PacketValidator;
import nro.models.utils.TimeUtil;
import nro.models.utils.Util;
import java.sql.Connection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import nro.models.Bot.Bot;
import nro.models.server.ServerManager;

/**
 *
 * @author By Đức Đẹp Trai
 * 
 */

public class TransactionService implements Runnable {

    private static final int TIME_DELAY_TRADE = 10000;

    static final Map<Player, Trade> PLAYER_TRADE = new ConcurrentHashMap<>();

    private static final byte SEND_INVITE_TRADE = 0;
    private static final byte ACCEPT_TRADE = 1;
    private static final byte ADD_ITEM_TRADE = 2;
    private static final byte CANCEL_TRADE = 3;
    private static final byte LOCK_TRADE = 5;
    private static final byte ACCEPT = 7;

    private static TransactionService i;

    private TransactionService() {
    }

    public static TransactionService gI() {
        if (i == null) {
            i = new TransactionService();
            Executors.newSingleThreadExecutor().submit(i);
        }
        return i;
    }

    public void controller(Player pl, Message msg) {
        try {
            byte action = msg.reader().readByte();
            int playerId = -1;
            Player plMap = null;
            Trade trade = PLAYER_TRADE.get(pl);
            if (pl == null || pl.getSession() == null) {
                return;
            }
            if (pl.baovetaikhoan) {
                Service.gI().sendThongBao(pl, "Chức năng bảo vệ đã được bật. Bạn vui lòng kiểm tra lại");
                return;
            }
            if (action == SEND_INVITE_TRADE) {
                pl.idMark.setTransactionWP(false);
                pl.idMark.setTransactionWVP(false);
            }
            switch (action) {
                case SEND_INVITE_TRADE:
                case ACCEPT_TRADE:
                    if (!pl.getSession().actived) {
                        Service.gI().sendThongBao(pl,
                                "Truy Cập: " + ServerManager.DOMAIN + "\n Để Mở Thành Viên");
                        return;
                    }
                    playerId = msg.reader().readInt();
                    if (pl.zone == null) {
                        return;
                    }
                    plMap = pl.zone.getPlayerInMap(playerId);
                    // 1) Không cho trade với chính mình (cùng nhân vật)
                    if (plMap == null) return;
                    if (plMap == pl) {
                        Service.gI().sendThongBao(pl, "Không thể giao dịch với chính mình!");
                        return;
                    }

                    // 2) Không cho trade giữa 2 session cùng 1 account (chống dup)
                    if (plMap.getSession() != null && pl.getSession() != null
                            && plMap.getSession().userId == pl.getSession().userId) {
                        Service.gI().sendThongBao(pl, "Không thể giao dịch với nhân vật cùng tài khoản!");
                        return;
                    }

                    // 3) (Khuyến nghị) bắt đối phương cũng phải kích hoạt
                    if (plMap.isPl() && (plMap.getSession() == null || !plMap.getSession().actived)) {
                        Service.gI().sendThongBao(pl, "Đối phương chưa kích hoạt tài khoản!");
                        return;
                    }
                    // ✅ Cho phép giao dịch với BOT (shop bot) - bỏ qua luồng invite/accept chuẩn (BOT không có session)
                    if (plMap != null && plMap.isBot) {
                        // chống spam trade
                        if (!Util.canDoWithTime(pl.idMark.getLastTimeTrade(), TIME_DELAY_TRADE)) {
                            Service.gI().sendThongBao(pl, "Thử lại sau "
                                    + TimeUtil.getTimeLeft(pl.idMark.getLastTimeTrade(), TIME_DELAY_TRADE / 1000));
                            return;
                        }
                        pl.idMark.setLastTimeTrade(System.currentTimeMillis());

                        if (plMap instanceof Bot) {
                            Bot bot = (Bot) plMap;
                            if (bot.shop != null) {
                                bot.shop.activeTraDe(pl); // mở tab trade trực tiếp
                            } else {
                                Service.gI().sendThongBao(pl, "Bot này không hỗ trợ giao dịch!");
                            }
                        }
                        return;
                    }
                    if (plMap != null && plMap.isPl()) {
                        if (plMap.tradeWVP) {
                            return;
                        }
                        trade = PLAYER_TRADE.get(pl);
                        if (trade == null) {
                            trade = PLAYER_TRADE.get(plMap);
                        }
                        if (trade == null) {
                            if (action == SEND_INVITE_TRADE) {
                                if (Util.canDoWithTime(pl.idMark.getLastTimeTrade(), TIME_DELAY_TRADE)
                                        && Util.canDoWithTime(plMap.idMark.getLastTimeTrade(), TIME_DELAY_TRADE)) {
                                    boolean checkLogout1 = false;
                                    boolean checkLogout2 = false;
                                    try (Connection con = LocalManager.getConnection()) {
                                        checkLogout1 = PlayerDAO.checkLogout(con, pl);
                                        checkLogout2 = PlayerDAO.checkLogout(con, plMap);
                                    } catch (Exception e) {
                                    }
                                    if (checkLogout1) {
                                        Client.gI().kickSession(pl.getSession());
                                        break;
                                    }
                                    if (checkLogout2) {
                                        Client.gI().kickSession(plMap.getSession());
                                        break;
                                    }
                                    pl.idMark.setLastTimeTrade(System.currentTimeMillis());
                                    pl.idMark.setPlayerTradeId((int) plMap.id);
                                    sendInviteTrade(pl, plMap);
                                } else {
                                    Service.gI().sendThongBao(pl, "Thử lại sau "
                                            + TimeUtil.getTimeLeft(Math.max(pl.idMark.getLastTimeTrade(), plMap.idMark.getLastTimeTrade()), TIME_DELAY_TRADE / 1000));
                                }
                            } else {
                                if (plMap.idMark.getPlayerTradeId() == pl.id) {
                                    trade = new Trade(pl, plMap);
                                    trade.openTabTrade();
                                }
                            }

                        } else {
                            Service.gI().sendThongBao(pl, "Không thể thực hiện");
                        }
                    }
                    break;
                case ADD_ITEM_TRADE:
                    if (trade != null) {
                        byte index = msg.reader().readByte();
                        int quantity = msg.reader().readInt();
                        if (!TransactionMath.isValidAmount(quantity, Trade.QUANLITY_MAX)) {
                            Service.gI().sendThongBao(pl, "Số lượng giao dịch không hợp lệ");
                            trade.cancelTrade();
                            break;
                        }
                        quantity = PacketValidator.normalizeQuantityOneIfZero(quantity);
                        if (index != -1 && (pl.inventory == null || !PacketValidator.isValidIndex(index, pl.inventory.itemsBag))) {
                            Service.gI().sendThongBao(pl, "Vị trí vật phẩm giao dịch không hợp lệ");
                            trade.cancelTrade();
                            break;
                        }
                        trade.addItemTrade(pl, index, quantity);
                    }
                    break;
                case CANCEL_TRADE:
                    if (trade != null) {
                        trade.cancelTrade();
                    }
                    break;
                case LOCK_TRADE:
                    if (trade == null) {
                        break;
                    }
                    if (Maintenance.isRunning) {
                        trade.cancelTrade();
                        break;
                    }
                    trade.lockTran(pl);
                    break;
                case ACCEPT:
                    if (trade == null) {
                        break;
                    }
                    if (Maintenance.isRunning) {
                        trade.cancelTrade();
                        break;
                    }
                    trade.acceptTrade(pl);
                    if (trade.accept == 1) {
                        Service.gI().sendThongBao(pl, "Xin chờ đối phương đồng ý");
                    } else if (trade.accept == 2) {
                        trade.dispose();
                    }
                    break;
            }
        } catch (Exception e) {
            Logger.logException(this.getClass(), e);
        }
    }

    /**
     * Mời giao dịch
     */
    private void sendInviteTrade(Player plInvite, Player plReceive) {
        if(plReceive.isBot){
              ((Bot) plReceive).shop.activeTraDe(plInvite);
        }
        Message msg = null;
        try {
            msg = new Message(-86);
            msg.writer().writeByte(0);
            msg.writer().writeInt((int) plInvite.id);
            plReceive.sendMessage(msg);
        } catch (Exception e) {
        } finally {
            if (msg != null) {
                msg.cleanup();
                msg = null;
            }
        }
    }

    /**
     * Hủy giao dịch
     *
     * @param player
     */
    public void cancelTrade(Player player) {
        Trade trade = PLAYER_TRADE.get(player);
        if (trade != null) {
            trade.cancelTrade();
        }
    }

    public boolean check(Player player) {
        return PLAYER_TRADE.get(player) != null;
    }

    @Override
    public void run() {
        while (!Maintenance.isRunning) {
            try {
                long st = System.currentTimeMillis();
                Set<Trade> trades = new HashSet<>(PLAYER_TRADE.values());
                for (Trade trade : trades) {
                    if (trade != null) {
                        trade.update();
                    }
                }
                Functions.sleep(Math.max(300 - (System.currentTimeMillis() - st), 10));
            } catch (Exception e) {
            }
        }
    }
}
