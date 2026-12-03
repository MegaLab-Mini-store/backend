// US-28
package kg.megalab.ministorebackend.service;

import kg.megalab.ministorebackend.entity.BonusBase;
import kg.megalab.ministorebackend.entity.BonusRounding;

import java.math.BigDecimal;
import java.math.RoundingMode;

// Расчёт бонуса по правилам. Без базы и без Spring, поэтому проверяется обычным быстрым тестом.
final class BonusCalculator {

    private static final BigDecimal PERCENT_SCALE = BigDecimal.valueOf(10_000); // 100% = 10000, 1% = 100

    private BonusCalculator() {
    }

    // От какой суммы считать: после скидок (оплачено деньгами) или до скидок (весь чек)
    static long baseAmount(BonusBase accrualBase, long totalAmount, long paidAmount) {
        return switch (accrualBase) {
            case PAID_AMOUNT -> paidAmount;
            case TOTAL_AMOUNT -> totalAmount;
        };
    }

    // Бонус в тыйынах, округлённый до целого тыйына по правилу владельца
    static long bonus(long baseAmount, int percent, BonusRounding rounding) {
        return BigDecimal.valueOf(baseAmount)
                .multiply(BigDecimal.valueOf(percent))
                .divide(PERCENT_SCALE, 0, rounding.mode())
                .longValueExact();
    }

    static long maxRedeemAmount(long totalAmount, int maxRedeemPercent) {
        return BigDecimal.valueOf(totalAmount)
                .multiply(BigDecimal.valueOf(maxRedeemPercent))
                .divide(PERCENT_SCALE, 0, RoundingMode.FLOOR)
                .longValueExact();
    }
}
