package nro.models.services;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import nro.models.map.Zone;
import nro.models.network.Message;
import nro.models.party.Party;
import nro.models.player.Player;
import nro.models.server.Client;
import nro.models.utils.Logger;

/**
 * Party/team service - phase 1.
 * Server owns all party state. Client only sends actions and displays confirms.
 */
public class PartyService {

    public static final byte ACTION_INVITE = 0;
    public static final byte ACTION_ACCEPT = 1;
    public static final byte ACTION_DECLINE = 2;
    public static final byte ACTION_LEAVE = 3;
    public static final byte ACTION_DISBAND = 4;
    public static final byte ACTION_KICK = 5;

    private static final int MAX_MEMBER = Party.MAX_MEMBER;
    private static final long INVITE_TTL_MS = 30_000L;
    private static final long INVITE_COOLDOWN_MS = 5_000L;
    private static final long FULL_SAME_ZONE_LUCK_MS = 60L * 60L * 1000L;
    private static final int PARTY_DROP_LUCK_PERCENT = 50;

    private static final PartyService INSTANCE = new PartyService();

    private final Map<Long, Party> partyByPlayerId = new ConcurrentHashMap<>();
    private final Map<Integer, PartyInvite> invites = new ConcurrentHashMap<>();
    private final Map<Long, Long> lastInviteAtByPlayerId = new ConcurrentHashMap<>();

    private PartyService() {
    }

    public static PartyService gI() {
        return INSTANCE;
    }

    public void controller(Player player, byte action, int targetId, int code) {
        if (player == null || !player.isPl()) {
            return;
        }
        switch (action) {
            case ACTION_INVITE:
                invite(player, targetId);
                break;
            case ACTION_ACCEPT:
                accept(player, code);
                break;
            case ACTION_DECLINE:
                decline(player, code);
                break;
            case ACTION_LEAVE:
                leave(player, false);
                break;
            case ACTION_DISBAND:
                disband(player);
                break;
            case ACTION_KICK:
                kick(player, targetId);
                break;
            default:
                Service.gI().sendThongBao(player, "Không thể thực hiện");
                break;
        }
    }

    private String prefix(String text) {
        return "[Tổ đội] " + text;
    }

    private boolean hasPendingInvite(long inviterId, long targetId) {
        long now = System.currentTimeMillis();
        for (PartyInvite invite : invites.values()) {
            if (invite.expireAt >= now && invite.inviterId == inviterId && invite.targetId == targetId) {
                return true;
            }
        }
        return false;
    }

    private boolean targetHasPendingInvite(long targetId) {
        long now = System.currentTimeMillis();
        for (PartyInvite invite : invites.values()) {
            if (invite.expireAt >= now && invite.targetId == targetId) {
                return true;
            }
        }
        return false;
    }

    public synchronized void invite(Player inviter, int targetId) {
        cleanupInvites();
        if (inviter == null || !inviter.isPl()) {
            return;
        }
        if (inviter.id == targetId) {
            Service.gI().sendThongBao(inviter, prefix("Không thể mời chính mình vào tổ đội"));
            return;
        }
        Player target = Client.gI().getPlayer(targetId);
        if (target == null || target.getSession() == null || !target.isPl()) {
            Service.gI().sendThongBao(inviter, prefix("Người chơi không online"));
            return;
        }
        if (getParty(target) != null) {
            Service.gI().sendThongBao(inviter, prefix("Người này đã có tổ đội"));
            return;
        }
        Party inviterParty = getParty(inviter);
        if (inviterParty != null && inviterParty.isFull()) {
            Service.gI().sendThongBao(inviter, prefix("Tổ đội đã đủ " + MAX_MEMBER + " người"));
            return;
        }
        long now = System.currentTimeMillis();
        Long lastInviteAt = lastInviteAtByPlayerId.get(inviter.id);
        if (lastInviteAt != null && now - lastInviteAt < INVITE_COOLDOWN_MS) {
            long waitMs = INVITE_COOLDOWN_MS - (now - lastInviteAt);
            long waitSec = Math.max(1L, (waitMs + 999L) / 1000L);
            Service.gI().sendThongBao(inviter, prefix("Vui lòng chờ " + waitSec + " giây rồi mời tiếp"));
            return;
        }
        if (hasPendingInvite(inviter.id, target.id)) {
            Service.gI().sendThongBao(inviter, prefix("Bạn đã gửi lời mời cho " + target.name + ", hãy chờ phản hồi"));
            return;
        }
        if (targetHasPendingInvite(target.id)) {
            Service.gI().sendThongBao(inviter, prefix(target.name + " đang có lời mời tổ đội chưa xử lý"));
            return;
        }
        int code = newInviteCode();
        invites.put(code, new PartyInvite(code, inviter.id, target.id, now + INVITE_TTL_MS));
        lastInviteAtByPlayerId.put(inviter.id, now);
        sendInvitePopup(inviter, target, code);
        Service.gI().sendThongBao(inviter, prefix("Đã gửi lời mời tổ đội đến " + target.name));
    }

    public synchronized void accept(Player target, int code) {
        cleanupInvites();
        PartyInvite invite = invites.remove(code);
        if (invite == null || invite.targetId != target.id) {
            Service.gI().sendThongBao(target, prefix("Lời mời tổ đội đã hết hạn"));
            return;
        }
        if (getParty(target) != null) {
            Service.gI().sendThongBao(target, prefix("Bạn đang ở trong tổ đội, hãy rời tổ đội hiện tại trước"));
            return;
        }
        Player inviter = Client.gI().getPlayer(invite.inviterId);
        if (inviter == null || inviter.getSession() == null) {
            Service.gI().sendThongBao(target, prefix("Người mời không còn online"));
            return;
        }
        Party party = getParty(inviter);
        if (party == null) {
            party = new Party(inviter.id);
            partyByPlayerId.put(inviter.id, party);
        }
        if (party.isFull()) {
            Service.gI().sendThongBao(target, prefix("Tổ đội đã đủ " + MAX_MEMBER + " người"));
            return;
        }
        if (!party.addMember(target.id)) {
            Service.gI().sendThongBao(target, prefix("Không thể vào tổ đội"));
            return;
        }
        partyByPlayerId.put(target.id, party);
        notifyParty(party, prefix(target.name + " đã vào tổ đội"));
        sendPartyUpdate(party);
    }

    public synchronized void decline(Player target, int code) {
        PartyInvite invite = invites.remove(code);
        if (invite == null || target == null || invite.targetId != target.id) {
            return;
        }
        Player inviter = Client.gI().getPlayer(invite.inviterId);
        if (inviter != null) {
            Service.gI().sendThongBao(inviter, prefix(target.name + " đã từ chối lời mời tổ đội"));
        }
        Service.gI().sendThongBao(target, prefix("Đã từ chối lời mời tổ đội"));
    }

    public synchronized void leave(Player player, boolean disconnect) {
        Party party = getParty(player);
        if (party == null) {
            if (!disconnect) {
                Service.gI().sendThongBao(player, prefix("Bạn chưa có tổ đội"));
            }
            return;
        }
        long oldLeaderId = party.getLeaderId();
        party.removeMember(player.id);
        partyByPlayerId.remove(player.id);
        sendPartyClear(player);

        if (party.size() <= 1) {
            disbandInternal(party, disconnect ? null : prefix("Tổ đội đã giải tán"));
            if (!disconnect) {
                Service.gI().sendThongBao(player, prefix("Bạn đã rời tổ đội"));
            }
            return;
        }
        if (oldLeaderId == player.id) {
            long newLeaderId = party.chooseNewLeader();
            Player newLeader = Client.gI().getPlayer(newLeaderId);
            notifyParty(party, prefix("Trưởng nhóm mới là " + (newLeader != null ? newLeader.name : "thành viên khác")));
        }
        notifyParty(party, prefix(player.name + " đã rời tổ đội"));
        sendPartyUpdate(party);
        if (!disconnect) {
            Service.gI().sendThongBao(player, prefix("Bạn đã rời tổ đội"));
        }
    }

    public synchronized void disband(Player leader) {
        Party party = getParty(leader);
        if (party == null) {
            Service.gI().sendThongBao(leader, prefix("Bạn chưa có tổ đội"));
            return;
        }
        if (!party.isLeader(leader.id)) {
            Service.gI().sendThongBao(leader, prefix("Chỉ trưởng nhóm mới có thể giải tán tổ đội"));
            return;
        }
        disbandInternal(party, prefix("Tổ đội đã được giải tán"));
    }

    public synchronized void kick(Player leader, int targetId) {
        Party party = getParty(leader);
        if (party == null) {
            Service.gI().sendThongBao(leader, prefix("Bạn chưa có tổ đội"));
            return;
        }
        if (!party.isLeader(leader.id)) {
            Service.gI().sendThongBao(leader, prefix("Chỉ trưởng nhóm mới có thể kích thành viên"));
            return;
        }
        if (leader.id == targetId) {
            Service.gI().sendThongBao(leader, prefix("Không thể tự kích chính mình"));
            return;
        }
        if (!party.contains(targetId)) {
            Service.gI().sendThongBao(leader, prefix("Người này không ở trong tổ đội của bạn"));
            return;
        }
        Player target = Client.gI().getPlayer(targetId);
        party.removeMember(targetId);
        partyByPlayerId.remove((long) targetId);
        if (target != null) {
            Service.gI().sendThongBao(target, prefix("Bạn đã bị kích khỏi tổ đội"));
            sendPartyClear(target);
        }
        notifyParty(party, prefix((target != null ? target.name : "Một thành viên") + " đã bị kích khỏi tổ đội"));
        sendPartyUpdate(party);
        if (party.size() <= 1) {
            disbandInternal(party, prefix("Tổ đội đã giải tán"));
        }
    }



    public int getSameZoneMemberCount(Player player) {
        Party party = getParty(player);
        if (party == null || player == null || player.zone == null) {
            return 0;
        }
        refreshFullSameZoneState(party);
        int count = 0;
        for (Long id : party.getMemberIds()) {
            Player member = Client.gI().getPlayer(id);
            if (member != null && member.getSession() != null && member.isPl() && member.zone == player.zone) {
                count++;
            }
        }
        return count;
    }

    public int getTnsmBonusPercent(Player player) {
        Party party = getParty(player);
        if (party == null) {
            return 0;
        }
        int sameZoneCount = getSameZoneMemberCount(player);
        int percent;
        if (sameZoneCount >= 4) {
            percent = 15;
        } else if (sameZoneCount == 3) {
            percent = 10;
        } else if (sameZoneCount == 2) {
            percent = 5;
        } else {
            return 0;
        }
        if (System.currentTimeMillis() - party.getCreatedAt() >= 30L * 60L * 1000L) {
            percent += 5;
        }
        return percent;
    }

    public int getDropLuckBonusPercent(Player player) {
        Party party = getParty(player);
        if (party == null) {
            return 0;
        }
        refreshFullSameZoneState(party);
        if (party.size() < MAX_MEMBER || party.getFullSameZoneSince() <= 0) {
            return 0;
        }
        if (System.currentTimeMillis() - party.getFullSameZoneSince() >= FULL_SAME_ZONE_LUCK_MS) {
            return PARTY_DROP_LUCK_PERCENT;
        }
        return 0;
    }

    public long getSecondsToDropLuckBonus(Player player) {
        Party party = getParty(player);
        if (party == null) {
            return -1L;
        }
        refreshFullSameZoneState(party);
        if (party.size() < MAX_MEMBER || party.getFullSameZoneSince() <= 0) {
            return -1L;
        }
        long remainMs = FULL_SAME_ZONE_LUCK_MS - (System.currentTimeMillis() - party.getFullSameZoneSince());
        return Math.max(0L, (remainMs + 999L) / 1000L);
    }

    public void onZoneChanged(Player player) {
        Party party = getParty(player);
        if (party == null) {
            return;
        }
        refreshFullSameZoneState(party);
        sendPartyUpdate(party);
    }

    private void refreshFullSameZoneState(Party party) {
        if (party == null) {
            return;
        }
        if (party.size() < MAX_MEMBER) {
            party.resetFullSameZone();
            return;
        }
        Zone sharedZone = null;
        for (Long id : party.getMemberIds()) {
            Player member = Client.gI().getPlayer(id);
            if (member == null || member.getSession() == null || !member.isPl() || member.zone == null) {
                party.resetFullSameZone();
                return;
            }
            if (sharedZone == null) {
                sharedZone = member.zone;
            } else if (sharedZone != member.zone) {
                party.resetFullSameZone();
                return;
            }
        }
        int zoneKey = System.identityHashCode(sharedZone);
        if (party.getFullSameZoneSince() <= 0 || party.getFullSameZoneKey() != zoneKey) {
            party.startFullSameZone(System.currentTimeMillis(), zoneKey);
        }
    }

    public long applyTnsmBonus(Player player, long baseTnsm) {
        if (baseTnsm <= 0) {
            return baseTnsm;
        }
        int percent = getTnsmBonusPercent(player);
        if (percent <= 0) {
            return baseTnsm;
        }
        long bonus = baseTnsm * percent / 100L;
        if (bonus <= 0) {
            return baseTnsm;
        }
        if (Long.MAX_VALUE - baseTnsm < bonus) {
            return Long.MAX_VALUE;
        }
        return baseTnsm + bonus;
    }

    public void onPlayerDisconnect(Player player) {
        if (player != null) {
            leave(player, true);
        }
    }

    public Party getParty(Player player) {
        return player == null ? null : partyByPlayerId.get(player.id);
    }

    public boolean isInParty(Player player) {
        return getParty(player) != null;
    }

    public boolean isSameParty(Player a, Player b) {
        Party party = getParty(a);
        return party != null && b != null && party.contains(b.id);
    }

    public void showPlayerSubMenus(Player player, Player target) {
        if (player == null || target == null) {
            return;
        }
        Party party = getParty(player);
        if (party == null) {
            return;
        }
        List<SubMenuService.SubMenu> menus = new ArrayList<>();
        menus.add(new SubMenuService.SubMenu(SubMenuService.PARTY_LEAVE, "Rời tổ đội", "Thoát khỏi tổ đội hiện tại"));
        if (party.isLeader(player.id)) {
            menus.add(new SubMenuService.SubMenu(SubMenuService.PARTY_DISBAND, "Giải tán tổ đội", "Hủy tổ đội hiện tại"));
            if (target.id != player.id && party.contains(target.id)) {
                menus.add(new SubMenuService.SubMenu(SubMenuService.PARTY_KICK, "Kích tổ đội", "Kích " + target.name + " khỏi tổ đội"));
            }
        }
        if (!menus.isEmpty()) {
            SubMenuService.gI().showSubMenu(player, menus.toArray(SubMenuService.SubMenu[]::new));
        }
    }

    public void handleSubMenu(Player player, Player target, int menuId) {
        switch (menuId) {
            case SubMenuService.PARTY_LEAVE:
                leave(player, false);
                break;
            case SubMenuService.PARTY_DISBAND:
                disband(player);
                break;
            case SubMenuService.PARTY_KICK:
                if (target == null) {
                    Service.gI().sendThongBao(player, prefix("Không tìm thấy thành viên"));
                } else {
                    kick(player, (int) target.id);
                }
                break;
            default:
                break;
        }
    }

    private void disbandInternal(Party party, String message) {
        if (party == null) {
            return;
        }
        List<Long> ids = new ArrayList<>(party.getMemberIds());
        for (Long id : ids) {
            partyByPlayerId.remove(id);
            Player member = Client.gI().getPlayer(id);
            if (member != null) {
                sendPartyClear(member);
                if (message != null) {
                    Service.gI().sendThongBao(member, message);
                }
            }
        }
    }

    private void notifyParty(Party party, String message) {
        if (party == null || message == null) {
            return;
        }
        for (Long id : party.getMemberIds()) {
            Player member = Client.gI().getPlayer(id);
            if (member != null && member.getSession() != null) {
                Service.gI().sendThongBao(member, message);
            }
        }
    }

    private void sendPartyUpdate(Party party) {
        if (party == null) {
            return;
        }
        List<Long> ids = new ArrayList<>(party.getMemberIds());
        for (Long id : ids) {
            Player member = Client.gI().getPlayer(id);
            if (member != null && member.getSession() != null) {
                sendPartyUpdateTo(member, party);
            }
        }
    }

    private void sendPartyUpdateTo(Player receiver, Party party) {
        Message msg = null;
        try {
            msg = Service.gI().messageSubCommand((byte) 65);
            msg.writer().writeByte(1); // party member list update
            List<Long> ids = new ArrayList<>(party.getMemberIds());
            msg.writer().writeByte(ids.size());
            msg.writer().writeInt((int) party.getLeaderId());
            for (Long id : ids) {
                Player member = Client.gI().getPlayer(id);
                msg.writer().writeInt(id.intValue());
                msg.writer().writeUTF(member != null ? member.name : "Offline");
                msg.writer().writeByte(party.isLeader(id) ? 1 : 0);
            }
            msg.writer().writeByte(getTnsmBonusPercent(receiver));
            msg.writer().writeByte(MAX_MEMBER);
            msg.writer().writeByte(getSameZoneMemberCount(receiver));
            msg.writer().writeByte(getDropLuckBonusPercent(receiver));
            msg.writer().writeInt((int) getSecondsToDropLuckBonus(receiver));
            receiver.sendMessage(msg);
        } catch (Exception e) {
            Logger.logException(PartyService.class, e);
        } finally {
            if (msg != null) {
                msg.cleanup();
            }
        }
    }

    private void sendPartyClear(Player receiver) {
        if (receiver == null || receiver.getSession() == null) {
            return;
        }
        Message msg = null;
        try {
            msg = Service.gI().messageSubCommand((byte) 65);
            msg.writer().writeByte(1);
            msg.writer().writeByte(0);
            msg.writer().writeInt(-1);
            msg.writer().writeByte(0);
            msg.writer().writeByte(MAX_MEMBER);
            msg.writer().writeByte(0);
            msg.writer().writeByte(0);
            msg.writer().writeInt(-1);
            receiver.sendMessage(msg);
        } catch (Exception e) {
            Logger.logException(PartyService.class, e);
        } finally {
            if (msg != null) {
                msg.cleanup();
            }
        }
    }

    private void sendInvitePopup(Player inviter, Player target, int code) {
        Message msg = null;
        try {
            msg = Service.gI().messageSubCommand((byte) 65);
            msg.writer().writeByte(0);
            msg.writer().writeUTF("[Tổ đội] " + inviter.name + " mời bạn vào tổ đội\nĐồng ý tham gia?");
            msg.writer().writeInt(code);
            target.sendMessage(msg);
        } catch (Exception e) {
            Logger.logException(PartyService.class, e);
        } finally {
            if (msg != null) {
                msg.cleanup();
            }
        }
    }

    private int newInviteCode() {
        int code;
        do {
            code = ThreadLocalRandom.current().nextInt(100000, 999999999);
        } while (invites.containsKey(code));
        return code;
    }

    private void cleanupInvites() {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<Integer, PartyInvite>> it = invites.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, PartyInvite> e = it.next();
            if (e.getValue().expireAt < now) {
                it.remove();
            }
        }
        Iterator<Map.Entry<Long, Long>> cooldownIt = lastInviteAtByPlayerId.entrySet().iterator();
        while (cooldownIt.hasNext()) {
            Map.Entry<Long, Long> e = cooldownIt.next();
            if (now - e.getValue() > INVITE_COOLDOWN_MS * 4L) {
                cooldownIt.remove();
            }
        }
    }

    private static class PartyInvite {
        final int code;
        final long inviterId;
        final long targetId;
        final long expireAt;

        PartyInvite(int code, long inviterId, long targetId, long expireAt) {
            this.code = code;
            this.inviterId = inviterId;
            this.targetId = targetId;
            this.expireAt = expireAt;
        }
    }
}
