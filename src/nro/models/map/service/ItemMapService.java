package nro.models.map.service;

import nro.models.map.ItemMap;
import nro.models.player.Player;
import nro.models.player.Pet;
import nro.models.network.Message;
import nro.models.services.Service;
import nro.models.utils.Logger;
import nro.models.utils.Util;

public class ItemMapService {

    private static ItemMapService instance;

    public static ItemMapService gI() {
        if (instance == null) {
            instance = new ItemMapService();
        }
        return instance;
    }

    public void pickItem(Player player, int itemMapId, boolean isThuHut) {
        if (player != null && player.zone != null && player.idMark != null) {
            if (isThuHut || player.isBot || Util.canDoWithTime(player.idMark.getLastTimePickItem(), 1000)) {
                player.zone.pickItem(player, itemMapId);
                player.idMark.setLastTimePickItem(System.currentTimeMillis());
            }
        }
    }



    /**
     * Bùa Thu Hút (item 219): tự nhặt vật phẩm vừa rơi nếu vật phẩm đó thuộc về
     * người chơi đang còn hiệu lực bùa. Dùng isThuHut=true để bỏ qua giới hạn
     * nhặt tay 1 giây/lần.
     */
    public void autoPickItemIfThuHut(ItemMap itemMap) {
        if (itemMap == null || itemMap.zone == null || itemMap.itemTemplate == null) {
            return;
        }
        if (itemMap.playerId == -1 || itemMap.isPickedUp) {
            return;
        }
        Player owner = itemMap.zone.getPlayerInMap(itemMap.playerId);
        if (owner == null) {
            return;
        }

        Player picker = owner;
        if (owner.isPet && owner instanceof Pet) {
            picker = ((Pet) owner).master;
        }
        if (picker == null || picker.zone == null || picker.zone != itemMap.zone || picker.charms == null) {
            return;
        }
        if (picker.charms.tdThuHut <= System.currentTimeMillis()) {
            return;
        }
        pickItem(picker, itemMap.itemMapId, true);
    }

    public void removeItemMapAndSendClient(ItemMap itemMap) {
        sendItemMapDisappear(itemMap);
        removeItemMap(itemMap);
    }

    public void sendItemMapDisappear(ItemMap itemMap) {
        Message msg;
        try {
            msg = new Message(-21);
            msg.writer().writeShort(itemMap.itemMapId);
            Service.gI().sendMessAllPlayerInMap(itemMap.zone, msg);
            msg.cleanup();
        } catch (Exception e) {
            Logger.logException(ItemMapService.class, e);
        }
    }

    public void removeItemMap(ItemMap itemMap) {
        itemMap.zone.removeItemMap(itemMap);
        itemMap.dispose();
    }

    public boolean findItemMapByPlayer(Player player, int tempId) {
        for (ItemMap it : player.zone.items) {
            if (it.playerId == player.id && it.itemTemplate.id == tempId) {
                return true;
            }
        }
        return false;
    }

    public boolean isBlackBall(int tempId) {
        return tempId >= 372 && tempId <= 378;
    }

    public boolean isNamecBall(int tempId) {
        return tempId >= 353 && tempId <= 360;
    }

    public boolean isNamecBallStone(int tempId) {
        return tempId == 362;
    }
}
