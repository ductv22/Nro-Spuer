package nro.models.player;

/**
 * Helper nhỏ để tách dần các điều kiện an toàn khỏi Player.java.
 * Không chứa state, không đổi cấu trúc Player hiện tại.
 */
public final class PlayerGuards {

    private PlayerGuards() {
    }

    public static boolean canUseInventory(Player player) {
        return player != null && !player.beforeDispose && player.inventory != null;
    }

    public static boolean hasZone(Player player) {
        return player != null && !player.beforeDispose && player.zone != null && player.zone.map != null;
    }

    public static boolean hasSession(Player player) {
        return player != null && !player.beforeDispose && player.getSession() != null;
    }
}
