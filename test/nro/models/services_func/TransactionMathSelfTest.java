package nro.models.services_func;

/**
 * Test Java thuần, chạy được bằng lệnh:
 * javac -cp src test/nro/models/services_func/TransactionMathSelfTest.java
 * java -cp src:test nro.models.services_func.TransactionMathSelfTest
 */
public class TransactionMathSelfTest {

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    public static void main(String[] args) {
        check(TransactionMath.isValidAmount(0, 10_000_000), "0 gold phải hợp lệ");
        check(TransactionMath.isValidAmount(10_000_000, 10_000_000), "max gold trade phải hợp lệ");
        check(!TransactionMath.isValidAmount(-1, 10_000_000), "âm vàng phải bị chặn");
        check(!TransactionMath.isValidAmount(10_000_001, 10_000_000), "vượt max phải bị chặn");

        check(TransactionMath.canAfford(1000, 999), "đủ tiền phải hợp lệ");
        check(!TransactionMath.canAfford(1000, 1001), "không đủ tiền phải bị chặn");

        check(TransactionMath.goldAfterExchange(1000, 200, 50) == 850, "tính vàng sau trade sai");
        check(TransactionMath.clampNonNegativeInt(-10) == 0, "clamp âm sai");
        check(TransactionMath.clampNonNegativeInt(((long) Integer.MAX_VALUE) + 1L) == Integer.MAX_VALUE, "clamp int max sai");

        System.out.println("OK TransactionMathSelfTest");
    }
}
