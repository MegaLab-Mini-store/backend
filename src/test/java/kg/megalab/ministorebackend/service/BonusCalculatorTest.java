// US-28
package kg.megalab.ministorebackend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import kg.megalab.ministorebackend.entity.BonusBase;
import kg.megalab.ministorebackend.entity.BonusRounding;
import org.junit.jupiter.api.Test;

class BonusCalculatorTest {

    // Чек 1000 сом, 300 оплачено бонусами, 700 деньгами
    @Test
    void baseAfterOrBeforeDiscounts() {
        assertEquals(70_000L, BonusCalculator.baseAmount(BonusBase.PAID_AMOUNT, 100_000L, 70_000L));
        assertEquals(100_000L, BonusCalculator.baseAmount(BonusBase.TOTAL_AMOUNT, 100_000L, 70_000L));
    }

    // 1% от 123,45 сом = 123,45 тыйына
    @Test
    void floorRoundsDown() {
        assertEquals(123L, BonusCalculator.bonus(12_345L, 100, BonusRounding.FLOOR));
    }

    @Test
    void ceilRoundsUp() {
        assertEquals(124L, BonusCalculator.bonus(12_345L, 100, BonusRounding.CEIL));
    }

    @Test
    void roundGoesToNearest() {
        assertEquals(123L, BonusCalculator.bonus(12_345L, 100, BonusRounding.ROUND)); // 123,45 -> 123
        assertEquals(124L, BonusCalculator.bonus(12_350L, 100, BonusRounding.ROUND)); // 123,50 -> 124
    }

    // Ровное число не трогается никаким правилом
    @Test
    void exactValueIsNotChanged() {
        assertEquals(1_400L, BonusCalculator.bonus(70_000L, 200, BonusRounding.CEIL));
        assertEquals(1_400L, BonusCalculator.bonus(70_000L, 200, BonusRounding.FLOOR));
    }

    // Уровень 0%: даже "вверх" не делает из нуля 1 тыйын
    @Test
    void zeroPercentStaysZeroEvenWithCeil() {
        assertEquals(0L, BonusCalculator.bonus(12_345L, 0, BonusRounding.CEIL));
    }
}
