package nro.models.services_func;

/**
 * Helper thuần cho tính toán giao dịch tiền tệ.
 * Không thao tác trực tiếp inventory để tránh đổi hành vi cũ ngoài các điểm gọi rõ ràng.
 */
public final class TransactionMath {

    private TransactionMath() {
    }

    public static boolean isValidAmount(long amount, long maxAmount) {
        return amount >= 0 && amount <= maxAmount;
    }

    public static boolean canAfford(long current, long amount) {
        return amount >= 0 && current >= amount;
    }

    public static long goldAfterExchange(long currentGold, long goldGive, long goldReceive) {
        return currentGold - goldGive + goldReceive;
    }

    public static boolean isValidGoldBalance(long gold, long limitGold) {
        return gold >= 0 && gold <= limitGold;
    }

    public static long clampGold(long gold, long limitGold) {
        if (gold < 0) {
            return 0;
        }
        return Math.min(gold, limitGold);
    }

    public static int clampNonNegativeInt(long value) {
        if (value < 0) {
            return 0;
        }
        if (value > Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }
        return (int) value;
    }
}
