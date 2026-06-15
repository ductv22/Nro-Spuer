package nro.models.utils;

import java.util.List;

/**
 * Validate dữ liệu do client gửi lên trước khi dùng làm index/id/quantity.
 * Class này chỉ chứa helper tĩnh, không đổi logic gameplay.
 */
public final class PacketValidator {

    public static final int MAX_CHAT_LENGTH = 500;
    public static final int MAX_NAME_LENGTH = 20;
    public static final int MAX_INPUT_FIELDS = 20;

    private PacketValidator() {
    }

    public static boolean isValidIndex(int index, List<?> list) {
        return list != null && index >= 0 && index < list.size();
    }

    public static boolean isValidIndex(int index, int size) {
        return size >= 0 && index >= 0 && index < size;
    }

    public static boolean isNonNegative(int value) {
        return value >= 0;
    }

    public static boolean isPositive(int value) {
        return value > 0;
    }

    public static boolean isPositive(long value) {
        return value > 0L;
    }

    public static boolean isRange(int value, int min, int max) {
        return value >= min && value <= max;
    }

    public static boolean isValidQuantity(int quantity, int max) {
        return quantity > 0 && quantity <= max;
    }

    public static int normalizeQuantityOneIfZero(int quantity) {
        return quantity == 0 ? 1 : quantity;
    }

    public static boolean isValidClientText(String text, int maxLength) {
        return text != null && text.length() <= maxLength;
    }

    public static boolean isValidUnsignedByteValue(int value) {
        return value >= 0 && value <= 255;
    }
}
