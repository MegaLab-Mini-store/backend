// US-28
package kg.megalab.ministorebackend;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import kg.megalab.ministorebackend.dto.CompleteSaleItemRequest;
import kg.megalab.ministorebackend.dto.CompleteSaleRequest;
import kg.megalab.ministorebackend.dto.CompleteSaleResult;
import kg.megalab.ministorebackend.dto.LoyaltySettingsUpdateRequest;
import kg.megalab.ministorebackend.entity.BonusAccrualMoment;
import kg.megalab.ministorebackend.entity.BonusBase;
import kg.megalab.ministorebackend.entity.BonusRounding;
import kg.megalab.ministorebackend.entity.PaymentMethod;
import kg.megalab.ministorebackend.service.LoyaltySettingsService;
import kg.megalab.ministorebackend.service.SaleService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

// Начисление бонусов идёт по правилам владельца, старые начисления не пересчитываются
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class BonusRulesTest {

    @Autowired SaleService saleService;
    @Autowired LoyaltySettingsService loyaltySettingsService;
    @Autowired JdbcClient jdbc;

    Long userId;
    Long breadId;

    @BeforeEach
    void setUp() {
        resetRules();
        jdbc.sql("""
                DELETE FROM bonus_transactions
                 WHERE client_id IN (SELECT id FROM clients WHERE client_code LIKE 'TEST-US28-%')
                """).update();
        jdbc.sql("""
                DELETE FROM debts
                 WHERE client_id IN (SELECT id FROM clients WHERE client_code LIKE 'TEST-US28-%')
                """).update();
        jdbc.sql("ALTER TABLE inventory_movements DISABLE TRIGGER trg_inventory_movements_immutable").update();
        try {
            jdbc.sql("""
                    DELETE FROM inventory_movements
                     WHERE product_id IN (SELECT id FROM products WHERE barcode LIKE 'TEST-US28-%')
                    """).update();
        } finally {
            jdbc.sql("ALTER TABLE inventory_movements ENABLE TRIGGER trg_inventory_movements_immutable").update();
        }
        jdbc.sql("""
                DELETE FROM sale_items
                 WHERE product_id IN (SELECT id FROM products WHERE barcode LIKE 'TEST-US28-%')
                """).update();
        jdbc.sql("DELETE FROM sales WHERE client_uuid LIKE 'test-us28-%'").update();
        jdbc.sql("DELETE FROM clients WHERE client_code LIKE 'TEST-US28-%'").update();
        jdbc.sql("DELETE FROM loyalty_levels WHERE name LIKE 'test-us28-%'").update();
        jdbc.sql("DELETE FROM products WHERE barcode LIKE 'TEST-US28-%'").update();

        userId = jdbc.sql("""
                INSERT INTO users (username, password_hash, role, created_at)
                VALUES ('test-us28-cashier', 'hash', 'OWNER', now())
                ON CONFLICT (username) DO UPDATE SET username = EXCLUDED.username
                RETURNING id
                """).query(Long.class).single();
        breadId = jdbc.sql("""
                INSERT INTO products (barcode, name, purchase_price, sale_price, stock_quantity, updated_at)
                VALUES ('TEST-US28-BREAD', 'Хлеб', 1000, 5000, 100, now()) RETURNING id
                """).query(Long.class).single();
    }

    // Правила общие для всех тестов - после себя возвращаем значения по умолчанию
    @AfterEach
    void resetRules() {
        jdbc.sql("""
                UPDATE loyalty_settings
                   SET accrual_base = 'PAID_AMOUNT', rounding = 'FLOOR', accrual_moment = 'ON_SALE'
                 WHERE id = 1
                """).update();
    }

    // Критерий 2: правило "вверх". 1% от 123,45 сом -> 124 тыйына, в истории записано CEIL
    @Test
    void ceilRuleRoundsUp() {
        Long clientId = createClient("TEST-US28-CEIL", 100);
        setRules(BonusBase.PAID_AMOUNT, BonusRounding.CEIL);

        CompleteSaleResult result = saleService.completeSale(userId, sale("test-us28-0001", "TEST-US28-CEIL", 1, 12345L));

        assertEquals(124L, result.earnedBonuses());
        assertEquals(124L, bonusBalance(clientId));
        assertEquals("CEIL", txColumn(result.saleId(), "rounding"));
    }

    // Критерий 1: база "до скидок" записывается в историю вместе с суммой, от которой считали
    @Test
    void totalAmountBaseIsSavedInHistory() {
        createClient("TEST-US28-TOTAL", 200);
        setRules(BonusBase.TOTAL_AMOUNT, BonusRounding.FLOOR);

        CompleteSaleResult result = saleService.completeSale(userId, sale("test-us28-0002", "TEST-US28-TOTAL", 7, 10000L));

        assertEquals(1400L, result.earnedBonuses());
        assertEquals("TOTAL_AMOUNT", txColumn(result.saleId(), "base_type"));
        assertEquals("70000", txColumn(result.saleId(), "base_amount"));
    }

    // Критерий 4: правила поменяли - старое начисление осталось как было, новое по новым правилам
    @Test
    void changingRulesDoesNotRecalculatePastAccruals() {
        Long clientId = createClient("TEST-US28-HISTORY", 100);

        CompleteSaleResult first = saleService.completeSale(userId, sale("test-us28-0003", "TEST-US28-HISTORY", 1, 12345L));
        setRules(BonusBase.PAID_AMOUNT, BonusRounding.CEIL);
        CompleteSaleResult second = saleService.completeSale(userId, sale("test-us28-0004", "TEST-US28-HISTORY", 1, 12345L));

        assertEquals(123L, first.earnedBonuses());
        assertEquals(124L, second.earnedBonuses());
        assertEquals("123", txColumn(first.saleId(), "amount"));
        assertEquals("FLOOR", txColumn(first.saleId(), "rounding"));
        assertEquals("123", jdbc.sql("SELECT earned_bonuses FROM sales WHERE id = :id")
                .param("id", first.saleId()).query(String.class).single());
        assertEquals(247L, bonusBalance(clientId));
    }

    // Продажа в долг бонус не даёт даже с базой "до скидок"
    @Test
    void debtSaleGivesNoBonusEvenWithTotalBase() {
        Long clientId = createClient("TEST-US28-DEBT", 200);
        setRules(BonusBase.TOTAL_AMOUNT, BonusRounding.FLOOR);

        CompleteSaleResult result = saleService.completeSale(userId, new CompleteSaleRequest(
                "test-us28-0005", PaymentMethod.DEBT, null, null, "TEST-US28-DEBT", null,
                List.of(new CompleteSaleItemRequest(breadId, 7, 10000L))));

        assertEquals(0L, result.earnedBonuses());
        assertEquals(0L, bonusBalance(clientId));
        assertEquals(0L, jdbc.sql("SELECT count(*) FROM bonus_transactions WHERE client_id = :id")
                .param("id", clientId).query(Long.class).single());
    }

    private void setRules(BonusBase base, BonusRounding rounding) {
        loyaltySettingsService.updateSettings(
                new LoyaltySettingsUpdateRequest(base, rounding, BonusAccrualMoment.ON_SALE));
    }

    private CompleteSaleRequest sale(String clientUuid, String clientCode, int quantity, long unitPrice) {
        return new CompleteSaleRequest(clientUuid, PaymentMethod.CASH, null, null, clientCode, null,
                List.of(new CompleteSaleItemRequest(breadId, quantity, unitPrice)));
    }

    private Long createClient(String clientCode, int cashbackPercentage) {
        Long levelId = jdbc.sql("""
                INSERT INTO loyalty_levels (name, cashback_percentage)
                VALUES (:name, :percent) RETURNING id
                """).param("name", "test-us28-" + clientCode).param("percent", cashbackPercentage)
                .query(Long.class).single();
        return jdbc.sql("""
                INSERT INTO clients (client_code, name, loyalty_level_id, bonus_balance, is_active, created_at, updated_at)
                VALUES (:code, 'Тест', :level, 0, true, now(), now()) RETURNING id
                """).param("code", clientCode).param("level", levelId)
                .query(Long.class).single();
    }

    private long bonusBalance(Long clientId) {
        return jdbc.sql("SELECT bonus_balance FROM clients WHERE id = :id")
                .param("id", clientId).query(Long.class).single();
    }

    // Одна колонка начисления по продаже, как текст (чтобы сравнивать и числа, и enum одинаково)
    private String txColumn(Long saleId, String column) {
        Map<String, Object> row = jdbc.sql("SELECT " + column + " FROM bonus_transactions WHERE sale_id = :sale")
                .param("sale", saleId).query().singleRow();
        return String.valueOf(row.get(column));
    }
}
