package nro.models.server;

import nro.models.data.LocalManager;
import nro.models.database.PlayerDAO;
import lombok.Getter;
import nro.models.map.ItemMap;
import nro.models.player.Player;
import nro.models.network.SessionManager;
import nro.models.interfaces.ISession;
import nro.models.network.MySession;
import nro.models.services.Service;
import nro.models.services.PartyService;
import nro.models.map.service.ChangeMapService;
import nro.models.services.shenron.SummonDragon;
import nro.models.services_func.TransactionService;
import nro.models.services_dungeon.NgocRongNamecService;
import nro.models.utils.Functions;
import nro.models.utils.Logger;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CopyOnWriteArrayList;
import nro.models.services.shenron.SummonDragonNamek;

/**
 * Quản lý player online + cleanup session.
 *
 * NOTE: Các cấu trúc dữ liệu ở đây phải thread-safe vì:
 * - Login/logout chạy từ nhiều thread (Network/Collector)
 * - Nhiều service iterate danh sách player để broadcast
 */
public class Client implements Runnable {

    private static Client instance;

    private final ConcurrentMap<Long, Player> players_id = new ConcurrentHashMap<>();
    private final ConcurrentMap<Integer, Player> players_userId = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, Player> players_name = new ConcurrentHashMap<>();

    @Getter
    private final CopyOnWriteArrayList<Player> players = new CopyOnWriteArrayList<>();

    private Client() {
        Thread t = new Thread(this, "Update Client");
        t.setDaemon(true);
        t.start();
    }

    public static Client gI() {
        if (instance == null) {
            instance = new Client();
        }
        return instance;
    }

    public void put(Player player) {
        if (player == null) {
            return;
        }
        players_id.putIfAbsent(player.id, player);
        if (player.name != null) {
            players_name.put(player.name, player);
        }
        if (player.getSession() != null) {
            players_userId.put(player.getSession().userId, player);
        }
        players.addIfAbsent(player);
    }

    private void remove(MySession session) {
        if (session == null) {
            return;
        }
        if (session.player != null) {
            this.remove(session.player);
            try {
                session.player.dispose();
            } catch (Exception ignored) {
            }
        }
        if (session.joinedGame) {
            session.joinedGame = false;
            try {
                LocalManager.executeUpdate("update account set last_time_logout = ? where id = ?",
                        new Timestamp(System.currentTimeMillis()), session.userId);
            } catch (Exception e) {
                Logger.logException(Client.class, e);
            }
        }
        ServerManager.gI().disconnect(session);
    }

    private void remove(Player player) {
        if (player == null) {
            return;
        }
        players_id.remove(player.id, player);
        if (player.name != null) {
            players_name.remove(player.name, player);
        }
        if (player.getSession() != null) {
            players_userId.remove(player.getSession().userId, player);
        }
        players.remove(player);

        if (!player.beforeDispose) {
            player.beforeDispose = true;
            try {
                if (player.zone != null && player.zone.map != null) {
                    player.mapIdBeforeLogout = player.zone.map.mapId;
                }
            } catch (Exception ignored) {
            }

            try {
                if (player.idNRNM != -1 && player.zone != null) {
                    ItemMap itemMap = new ItemMap(player.zone, player.idNRNM, 1, player.location.x, player.location.y, -1);
                    Service.gI().dropItemMap(player.zone, itemMap);
                    NgocRongNamecService.gI().pNrNamec[player.idNRNM - 353] = "";
                    NgocRongNamecService.gI().idpNrNamec[player.idNRNM - 353] = -1;
                    player.idNRNM = -1;
                }
            } catch (Exception e) {
                Logger.logException(Client.class, e);
            }

            try {
                PartyService.gI().onPlayerDisconnect(player);
            } catch (Exception ignored) {
            }
            try {
                ChangeMapService.gI().exitMap(player);
            } catch (Exception ignored) {
            }
            try {
                TransactionService.gI().cancelTrade(player);
            } catch (Exception ignored) {
            }
            try {
                if (player.clan != null) {
                    player.clan.removeMemberOnline(null, player);
                }
            } catch (Exception ignored) {
            }

            try {
                if (SummonDragon.gI().playerSummonShenron != null
                        && SummonDragon.gI().playerSummonShenron.id == player.id) {
                    SummonDragon.gI().isPlayerDisconnect = true;
                }
            } catch (Exception ignored) {
            }
            try {
                if (SummonDragonNamek.gI().playerSummonShenron != null
                        && SummonDragonNamek.gI().playerSummonShenron.id == player.id) {
                    SummonDragonNamek.gI().isPlayerDisconnect = true;
                }
            } catch (Exception ignored) {
            }

            try {
                if (player.shenronEvent != null) {
                    player.shenronEvent.isPlayerDisconnect = true;
                }
            } catch (Exception ignored) {
            }

            try {
                if (player.mobMe != null) {
                    player.mobMe.mobMeDie();
                }
            } catch (Exception ignored) {
            }

            try {
                if (player.pet != null) {
                    if (player.pet.mobMe != null) {
                        player.pet.mobMe.mobMeDie();
                    }
                    ChangeMapService.gI().exitMap(player.pet);
                }
            } catch (Exception ignored) {
            }
        }

        try {
            // FIX(NPE_GUARD): chỉ save khi player còn giữ đủ dữ liệu, tránh NPE sau dispose/race condition.
            if (player != null && player.idMark != null && player.idMark.isLoadedAllDataPlayer()) {
                PlayerDAO.updatePlayer(player);
            }
        } catch (Exception e) {
            Logger.logException(Client.class, e);
        }
    }

    public void kickSession(MySession session) {
        if (session != null) {
            this.remove(session);
            try {
                session.disconnect();
            } catch (Exception ignored) {
            }
        }
    }

    /**
     * Callback từ Network/Collector khi session đã disconnect.
     * Không gọi session.disconnect() nữa để tránh vòng lặp sessionDisconnect.
     */
    public void onSessionDisconnected(MySession session) {
        if (session != null) {
            this.remove(session);
        }
    }

    public Player getPlayer(long playerId) {
        return this.players_id.get(playerId);
    }

    public Player getPlayerByUser(int userId) {
        return this.players_userId.get(userId);
    }

    public Player getPlayer(String name) {
        return this.players_name.get(name);
    }

    public void close() {
        Logger.log(Logger.YELLOW, "BEGIN KICK OUT SESSION " + players.size() + "\n");

        List<Player> snapshot = new ArrayList<>(players);
        for (Player pl : snapshot) {
            if (pl != null && pl.getSession() != null) {
                this.kickSession(pl.getSession());
            }
        }

        players.clear();
        players_id.clear();
        players_userId.clear();
        players_name.clear();

        Logger.success("SUCCESSFUL\n");
    }

    private void update() {
        List<ISession> list = SessionManager.gI().getSessions();
        for (int i = list.size() - 1; i >= 0; i--) {
            ISession s = list.get(i);
            MySession session = (MySession) s;
            if (session == null) {
                list.remove(i);
                continue;
            }
            if (session.timeWait > 0) {
                session.timeWait--;
                if (session.timeWait == 0) {
                    kickSession(session);
                }
            }
        }
    }

    public Player getPlayerByID(int playerId) {
        for (Player player : players) {
            if (player != null && player.id == playerId) {
                return player;
            }
        }
        return null;
    }

    @Override
    public void run() {
        // Không dùng while(ServerManager.isRunning) vì nếu thread start sớm (isRunning=false)
        // nó sẽ exit ngay => session không được cleanup => số session tăng cao.
        while (true) {
            long st = System.currentTimeMillis();
            try {
                if (ServerManager.isRunning) {
                    update();
                }
            } catch (Exception e) {
                Logger.logException(Client.class, e);
            }
            Functions.sleep(Math.max(1000 - (System.currentTimeMillis() - st), 10));
        }
    }
}
