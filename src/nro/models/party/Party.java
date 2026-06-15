package nro.models.party;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Runtime party data. This object is only kept in RAM; it is not persisted to DB.
 */
public class Party {

    public static final int MAX_MEMBER = 4;

    private long leaderId;
    private final List<Long> memberIds = new ArrayList<>(MAX_MEMBER);
    private final long createdAt;
    private long fullSameZoneSince;
    private int fullSameZoneKey;

    public Party(long leaderId) {
        this.leaderId = leaderId;
        this.createdAt = System.currentTimeMillis();
        this.memberIds.add(leaderId);
        this.fullSameZoneSince = 0L;
        this.fullSameZoneKey = 0;
    }

    public long getLeaderId() {
        return leaderId;
    }

    public void setLeaderId(long leaderId) {
        this.leaderId = leaderId;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public long getFullSameZoneSince() {
        return fullSameZoneSince;
    }

    public int getFullSameZoneKey() {
        return fullSameZoneKey;
    }

    public void startFullSameZone(long since, int zoneKey) {
        this.fullSameZoneSince = since;
        this.fullSameZoneKey = zoneKey;
    }

    public void resetFullSameZone() {
        this.fullSameZoneSince = 0L;
        this.fullSameZoneKey = 0;
    }

    public boolean isLeader(long playerId) {
        return leaderId == playerId;
    }

    public boolean contains(long playerId) {
        return memberIds.contains(playerId);
    }

    public boolean isFull() {
        return memberIds.size() >= MAX_MEMBER;
    }

    public int size() {
        return memberIds.size();
    }

    public List<Long> getMemberIds() {
        return Collections.unmodifiableList(memberIds);
    }

    public boolean addMember(long playerId) {
        if (contains(playerId) || isFull()) {
            return false;
        }
        memberIds.add(playerId);
        resetFullSameZone();
        return true;
    }

    public boolean removeMember(long playerId) {
        boolean removed = memberIds.remove(playerId);
        if (removed) {
            resetFullSameZone();
        }
        return removed;
    }

    public long chooseNewLeader() {
        if (memberIds.isEmpty()) {
            leaderId = -1;
            return -1;
        }
        if (!memberIds.contains(leaderId)) {
            leaderId = memberIds.get(0);
        }
        return leaderId;
    }
}
