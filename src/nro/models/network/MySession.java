package nro.models.network;

import java.net.Socket;

import nro.models.player.Player;
import nro.models.map.service.MapService;
import nro.models.server.Controller;
import nro.models.data.DataGame;
import nro.models.database.MrBlue;
import nro.models.item.Item;
import java.io.IOException;
import nro.models.network.Message;
import nro.models.server.Client;
import nro.models.server.ConnectionGuardService;
import nro.models.server.Maintenance;
import nro.models.server.Manager;
import nro.models.player_system.AntiLogin;
import nro.models.services.Service;
import nro.models.services.TopOnlineNotifyService;
import nro.models.utils.Logger;
import nro.models.utils.TimeUtil;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public class MySession extends Session {
    private static final ConcurrentMap<Integer, MySession> ONLINE_BY_USER = new ConcurrentHashMap<>();
    private static final ConcurrentMap<String, AntiLogin> ANTILOGIN = new ConcurrentHashMap<>();
    public Player player;

    public byte timeWait = 100;
    public boolean sentKey;

    public static final byte[] KEYS = {0};
    public byte curR, curW;

    public String ipAddress;
    public boolean isAdmin;
    public int userId;
    public String uu;
    public String pp;

    // Dùng để phân biệt đăng nhập sai thật với các trường hợp hợp lệ bị từ chối tạm thời
    // như đăng nhập trùng tài khoản hoặc phải chờ logout-login.
    public boolean loginAccountFound;
    public String loginBlockReason;

    public int typeClient;
    public byte zoomLevel;

    public long lastTimeLogout;
    public boolean joinedGame;

    // Audit login/logout
    private long loginAtMs;
    private boolean logoutLogged;

    public long lastTimeReadMessage;

    public boolean actived;

    public boolean check;

    public int goldBar;
    public long gold;
    public int eventPoint;
    public List<Item> itemsReward;
    public String dataReward;
    public boolean is_gift_box;
    public double bdPlayer;

    public int version;
    public int vnd;
    public int tongnap;
    public int vip;
    public int luotquay;

    // Trạng thái rương ảo quà Top Mùa Nạp (NPC 54 map 5).
    public int[] topSeasonMenuSeasonNos;
    public int topSeasonSelectedSeasonNo;
    public long topSeasonRewardId;
    public int topSeasonRewardSeasonId;

    /**
     * Lưu trạng thái nhận thưởng (mốc nạp, ...). Hiện đang dùng cột account.reward.
     * Format khuyến nghị: key=value;key2=value2 (VD: mocnap=10000,20000,50000)
     */
    public String rewardData;

    public boolean finishUpdate;

    public MySession(Socket socket) {
        super(socket);
        ipAddress = socket.getInetAddress().getHostAddress();
    }
    @Override
    public void dispose() {
        try {
            if (!logoutLogged) {
                logoutLogged = true;
                long onlineMs = (this.joinedGame && this.loginAtMs > 0) ? (System.currentTimeMillis() - this.loginAtMs) : -1;
                String playerName = (this.player != null) ? this.player.name : "";
                Logger.sessionAudit("LOGOUT | ip=" + this.ipAddress
                        + " | userId=" + this.userId
                        + " | user=" + (this.uu != null ? this.uu : "")
                        + " | player=" + playerName
                        + " | joined=" + this.joinedGame
                        + (onlineMs >= 0 ? (" | onlineMs=" + onlineMs) : ""));
            }
        } catch (Exception ignored) {
        }
        try {
            if (this.userId > 0) {
                ONLINE_BY_USER.remove(this.userId, this);
            }
        } catch (Exception ignored) {
        }
        super.dispose();
    }

    @Override
    public void sendKey() throws Exception {
        super.sendKey();
        this.startSend();
    }

    public void sendSessionKey() {
        Message msg = new Message(-27);
        try {
            msg.writer().writeByte(KEYS.length);
            msg.writer().writeByte(KEYS[0]);
            for (int i = 1; i < KEYS.length; i++) {
                msg.writer().writeByte(KEYS[i] ^ KEYS[i - 1]);
            }
            this.sendMessage(msg);
            msg.cleanup();
            sentKey = true;
        } catch (IOException e) {
        }
    }

    public void login(String username, String password) {
        AntiLogin al = ANTILOGIN.computeIfAbsent(this.ipAddress, k -> new AntiLogin());
        Logger.sessionAudit("LOGIN_ATTEMPT | ip=" + this.ipAddress + " | user=" + username);
        if (!al.canLogin()) {
            Service.gI().sendThongBaoOK(this, al.getNotifyCannotLogin());
            ConnectionGuardService.gI().onLoginFailure(this.ipAddress, username, "ANTI_LOGIN");
            Logger.sessionAudit("LOGIN_FAIL | ip=" + this.ipAddress + " | user=" + username + " | reason=ANTI_LOGIN");
            return;
        }

        if (Manager.LOCAL) {
            Service.gI().sendThongBaoOK(this, "Server này chỉ để lưu dữ liệu\nVui lòng qua server khác");
            Logger.sessionAudit("LOGIN_FAIL | ip=" + this.ipAddress + " | user=" + username + " | reason=LOCAL_ONLY");
            return;
        }
        if (Maintenance.isRunning) {
            Service.gI().sendThongBaoOK(this, "Server đang trong thời gian bảo trì, vui lòng quay lại sau");
            Logger.sessionAudit("LOGIN_FAIL | ip=" + this.ipAddress + " | user=" + username + " | reason=MAINTENANCE");
            return;
        }
        if (!this.isAdmin && Client.gI().getPlayers().size() >= Manager.MAX_PLAYER) {
            Service.gI().sendThongBaoOK(this, "Máy chủ hiện đang quá tải, "
                    + "cư dân vui lòng di chuyển sang máy chủ khác.");
            Logger.sessionAudit("LOGIN_FAIL | ip=" + this.ipAddress + " | user=" + username + " | reason=SERVER_FULL");
            return;
        }
        if (this.player == null) {
            Player pl = null;
            try {
                long st = System.currentTimeMillis();
                this.uu = username;
                this.pp = password;
                this.loginAccountFound = false;
                this.loginBlockReason = null;
                pl = MrBlue.login(this, al);
                if (pl != null) {
                    // ✅ Chỉ ghi nhận account online sau khi đã load được player thật.
                    // Tuyệt đối không put session bị WAIT_LOGIN/WAIT_LOGOUT vào ONLINE_BY_USER,
                    // nếu không account sẽ bị kẹt tới khi restart server.
                    if (this.userId > 0) {
                        MySession existing = ONLINE_BY_USER.putIfAbsent(this.userId, this);
                        if (existing != null && existing != this) {
                            ONLINE_BY_USER.remove(this.userId, existing);
                            try { existing.disconnect(); } catch (Exception ignored) {}
                            try { Client.gI().kickSession(existing); } catch (Exception ignored) {}
                            Service.gI().sendWaitToLogin(this, Manager.SECOND_WAIT_LOGIN);
                            Logger.sessionAudit("LOGIN_DUPLICATE_STALE_KICK | ip=" + this.ipAddress + " | userId=" + this.userId + " | user=" + username);
                            pl.dispose();
                            return;
                        }
                    }
                    ConnectionGuardService.gI().onLoginSuccess(this.ipAddress, username);
                    DataGame.sendSmallVersion(this);
                    DataGame.sendBgItemVersion(this);

                    this.timeWait = 0;
                    this.joinedGame = true;
                    this.loginAtMs = System.currentTimeMillis();
                    pl.nPoint.calPoint();
                    pl.nPoint.setHp(pl.nPoint.hp);
                    pl.nPoint.setMp(pl.nPoint.mp);
                    
        // FIX: một số tài khoản có thể không lấy được zone (map/khu lỗi) -> tránh NPE và hiểu nhầm "chưa mở server"
        if (pl.zone == null) {
            int safeMapId = pl.gender + 21;
            pl.location.x = 300;
            pl.location.y = 336;
            pl.zone = MapService.gI().getMapCanJoin(pl, safeMapId, -1);
            if (pl.zone == null) {
                pl.zone = MapService.gI().getZone(safeMapId);
            }
            if (pl.zone == null) {
                Service.gI().sendThongBaoOK(this, "Nhân vật đang ở khu vực lỗi, vui lòng thử lại!");
                pl.dispose();
                return;
            }
        }
                    pl.zone.addPlayer(pl);
                    if (pl.pet != null) {
                        pl.pet.nPoint.calPoint();
                        pl.pet.nPoint.setHp(pl.pet.nPoint.hp);
                        pl.pet.nPoint.setMp(pl.pet.nPoint.mp);
                    }

                    pl.setSession(this);
                    Client.gI().put(pl);
                    this.player = pl;
                    DataGame.sendVersionGame(this);
                    DataGame.sendDataItemBG(this);
                    Controller.gI().sendInfo(this);
                    TopOnlineNotifyService.gI().notifyPlayerOnline(this.player);
                    Logger.warning("[" + TimeUtil.getCurrHour() + ":" + TimeUtil.getCurrMin() + "] - Player Login: " + this.player.name + ": " + (System.currentTimeMillis() - st) + " ms\n");
                    Logger.sessionAudit("LOGIN_OK | ip=" + this.ipAddress + " | userId=" + this.userId + " | user=" + (this.uu != null ? this.uu : "") + " | player=" + this.player.name + " | loginMs=" + (System.currentTimeMillis() - st));
                    if (this.player.notify != null && !this.player.notify.equals("null") && !this.player.notify.isEmpty() && this.player.notify.length() > 0) {
                        Service.gI().sendThongBao(this.player, this.player.notify);
                        this.player.notify = null;
                    }
                } else {
                    // MrBlue.login() trả null cho nhiều trường hợp hợp lệ: chờ 15s, trùng session,
                    // tài khoản bị khóa, tạo nhân vật... Không được gom các trường hợp này thành AUTH_FAIL,
                    // vì sẽ làm bộ chống spam đăng nhập hiểu nhầm và gây kẹt kết nối.
                    String reason = this.loginBlockReason != null ? this.loginBlockReason : (this.loginAccountFound ? "LOGIN_REJECTED" : "AUTH_FAIL");
                    if (!this.loginAccountFound) {
                        ConnectionGuardService.gI().onLoginFailure(this.ipAddress, username, "AUTH_FAIL");
                    }
                    Logger.sessionAudit("LOGIN_FAIL | ip=" + this.ipAddress + " | user=" + username + " | reason=" + reason);
                }
            } catch (Exception e) {
                Logger.logThrowableThrottled(MySession.class, e, "LOGIN_EXCEPTION ip=" + this.ipAddress + " user=" + username, 2000);
                Logger.sessionAudit("LOGIN_ERROR | ip=" + this.ipAddress + " | user=" + username + " | error=" + e.getClass().getSimpleName());
                if (pl != null) {
                    pl.dispose();
                }
            }
        }
    }
}
