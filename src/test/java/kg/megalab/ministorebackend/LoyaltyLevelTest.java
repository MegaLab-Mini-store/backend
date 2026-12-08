// US-26
package kg.megalab.ministorebackend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import kg.megalab.ministorebackend.auth.ClientAuthService;
import kg.megalab.ministorebackend.auth.TelegramTestData;
import kg.megalab.ministorebackend.dto.CompleteSaleItemRequest;
import kg.megalab.ministorebackend.dto.CompleteSaleRequest;
import kg.megalab.ministorebackend.dto.CompleteSaleResult;
import kg.megalab.ministorebackend.dto.LoyaltyLevelUpdateRequest;
import kg.megalab.ministorebackend.entity.PaymentMethod;
import kg.megalab.ministorebackend.service.LoyaltyLevelService;
import kg.megalab.ministorebackend.service.SaleService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

// Уровни кэшбэка: три уровня из миграции, владелец меняет процент, кассир назначает уровень клиенту,
// новый процент действует только на новые продажи
@SpringBootTest(properties = "TELEGRAM_BOT_TOKEN=" + TelegramTestData.BOT_TOKEN)
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class LoyaltyLevelTest {

    private static final String LEVELS_URL = "/api/v1/loyalty/levels";
    private static final long TG_MIN = 990_000_004_000L;
    private static final long TG_MAX = 990_000_004_999L;

    @Autowired MockMvc mvc;
    @Autowired JdbcClient jdbc;
    @Autowired SaleService saleService;
    @Autowired LoyaltyLevelService loyaltyLevelService;
    @Autowired ClientAuthService clientAuthService;

    // Чистим только свои данные: приставка test-us26 / TEST-US26 и свой диапазон telegram_id.
    // Три уровня из миграции не трогаем - они общие для всех тестов.
    @BeforeEach
    @AfterEach
    void cleanUp() {
        jdbc.sql("""
                DELETE FROM bonus_transactions
                 WHERE client_id IN (SELECT id FROM clients WHERE client_code LIKE 'TEST-US26-%')
                """).update();
        jdbc.sql("ALTER TABLE inventory_movements DISABLE TRIGGER trg_inventory_movements_immutable").update();
        try {
            jdbc.sql("""
                    DELETE FROM inventory_movements
                     WHERE product_id IN (SELECT id FROM products WHERE barcode LIKE 'TEST-US26-%')
                    """).update();
        } finally {
            jdbc.sql("ALTER TABLE inventory_movements ENABLE TRIGGER trg_inventory_movements_immutable").update();
        }
        jdbc.sql("""
                DELETE FROM sale_items
                 WHERE product_id IN (SELECT id FROM products WHERE barcode LIKE 'TEST-US26-%')
                """).update();
        jdbc.sql("DELETE FROM sales WHERE client_uuid LIKE 'test-us26-%'").update();
        jdbc.sql("""
                DELETE FROM client_sessions
                 WHERE client_id IN (SELECT id FROM clients WHERE telegram_id BETWEEN :min AND :max)
                """).param("min", TG_MIN).param("max", TG_MAX).update();
        jdbc.sql("DELETE FROM clients WHERE telegram_id BETWEEN :min AND :max")
                .param("min", TG_MIN).param("max", TG_MAX).update();
        jdbc.sql("DELETE FROM clients WHERE client_code LIKE 'TEST-US26-%'").update();
        jdbc.sql("DELETE FROM loyalty_levels WHERE name LIKE 'test-us26-%'").update();
        jdbc.sql("DELETE FROM products WHERE barcode LIKE 'TEST-US26-%'").update();
    }

    // Критерий 1: предусмотренные уровни 0%, 1%, 2% есть сразу после запуска (миграция V11)
    @Test
    @WithMockUser(username = "cashier")
    void presetLevelsExist() throws Exception {
        mvc.perform(get(LEVELS_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'Базовый')].cashbackPercentage").value(0))
                .andExpect(jsonPath("$[?(@.name == 'Серебряный')].cashbackPercentage").value(100))
                .andExpect(jsonPath("$[?(@.name == 'Золотой')].cashbackPercentage").value(200));
    }

    // Критерий 1: владелец меняет название и процент уровня
    @Test
    @WithMockUser(username = "cashier")
    void cashierUpdatesLevel() throws Exception {
        Long levelId = createLevel("test-us26-silver", 100);

        mvc.perform(put(LEVELS_URL + "/" + levelId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"test-us26-silver-plus","cashbackPercentage":150}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("test-us26-silver-plus"))
                .andExpect(jsonPath("$.cashbackPercentage").value(150));

        assertEquals(150, levelPercent(levelId));
    }

    // Критерий 3: процент вне 0-10000 не сохраняется
    @Test
    @WithMockUser(username = "cashier")
    void percentOutOfRangeIsRejected() throws Exception {
        Long levelId = createLevel("test-us26-range", 100);

        mvc.perform(put(LEVELS_URL + "/" + levelId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"test-us26-range","cashbackPercentage":10001}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));

        mvc.perform(put(LEVELS_URL + "/" + levelId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"test-us26-range","cashbackPercentage":-1}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));

        assertEquals(100, levelPercent(levelId));
    }

    // Название занято другим уровнем -> 409, а не 500 от базы
    @Test
    @WithMockUser(username = "cashier")
    void duplicateNameIsRejected() throws Exception {
        createLevel("test-us26-gold", 200);
        Long levelId = createLevel("test-us26-other", 100);

        mvc.perform(put(LEVELS_URL + "/" + levelId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"test-us26-gold","cashbackPercentage":100}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("LOYALTY_LEVEL_NAME_TAKEN"));
    }

    @Test
    @WithMockUser(username = "cashier")
    void unknownLevelGets404() throws Exception {
        mvc.perform(put(LEVELS_URL + "/999999999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"test-us26-none","cashbackPercentage":100}
                                """))
                .andExpect(status().isNotFound());
    }

    // Критерий 2: кассир назначает клиенту уровень
    @Test
    @WithMockUser(username = "cashier")
    void cashierAssignsLevelToClient() throws Exception {
        Long baseId = createLevel("test-us26-base", 0);
        Long goldId = createLevel("test-us26-gold", 200);
        Long clientId = createClient("TEST-US26-ASSIGN", baseId);

        mvc.perform(put("/api/v1/clients/" + clientId + "/loyalty-level")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loyaltyLevelId\":" + goldId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.level.id").value(goldId.intValue()))
                .andExpect(jsonPath("$.level.cashbackPercentage").value(200));

        assertEquals(goldId, jdbc.sql("SELECT loyalty_level_id FROM clients WHERE id = :id")
                .param("id", clientId).query(Long.class).single());
    }

    @Test
    @WithMockUser(username = "cashier")
    void assignUnknownLevelOrClientGets404() throws Exception {
        Long baseId = createLevel("test-us26-base", 0);
        Long clientId = createClient("TEST-US26-404", baseId);

        mvc.perform(put("/api/v1/clients/" + clientId + "/loyalty-level")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loyaltyLevelId\":999999999}"))
                .andExpect(status().isNotFound());

        mvc.perform(put("/api/v1/clients/999999999/loyalty-level")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loyaltyLevelId\":" + baseId + "}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("CLIENT_NOT_FOUND"));
    }

    // Клиент Mini App не может ни смотреть, ни менять уровни - это работа кассира
    @Test
    void miniAppClientCannotManageLevels() throws Exception {
        String token = clientAuthService.loginWithTelegram(
                TelegramTestData.initData(TG_MIN + 1, "Клиент", Instant.now())).accessToken();

        mvc.perform(get(LEVELS_URL).header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    // Критерии 4 и 5: новый процент действует на новые продажи, старое начисление не меняется
    @Test
    void newPercentAppliesOnlyToNewSales() {
        Long userId = createCashier();
        Long breadId = createProduct();
        Long levelId = createLevel("test-us26-history", 100);
        Long clientId = createClient("TEST-US26-HISTORY", levelId);

        CompleteSaleResult first = saleService.completeSale(userId, sale("test-us26-0001", breadId));
        loyaltyLevelService.updateLevel(levelId, new LoyaltyLevelUpdateRequest("test-us26-history", 200));
        CompleteSaleResult second = saleService.completeSale(userId, sale("test-us26-0002", breadId));

        assertEquals(100L, first.earnedBonuses());
        assertEquals(200L, second.earnedBonuses());
        assertEquals(100, txPercent(first.saleId()));
        assertEquals(200, txPercent(second.saleId()));
        assertEquals(300L, jdbc.sql("SELECT bonus_balance FROM clients WHERE id = :id")
                .param("id", clientId).query(Long.class).single());
    }

    private Long createLevel(String name, int percent) {
        return jdbc.sql("""
                INSERT INTO loyalty_levels (name, cashback_percentage)
                VALUES (:name, :percent) RETURNING id
                """).param("name", name).param("percent", percent)
                .query(Long.class).single();
    }

    private Long createClient(String clientCode, Long levelId) {
        return jdbc.sql("""
                INSERT INTO clients (client_code, name, loyalty_level_id, bonus_balance, is_active, created_at, updated_at)
                VALUES (:code, 'Тест', :level, 0, true, now(), now()) RETURNING id
                """).param("code", clientCode).param("level", levelId)
                .query(Long.class).single();
    }

    private Long createCashier() {
        return jdbc.sql("""
                INSERT INTO users (username, password_hash, role, created_at)
                VALUES ('test-us26-cashier', 'hash', 'OWNER', now())
                ON CONFLICT (username) DO UPDATE SET username = EXCLUDED.username
                RETURNING id
                """).query(Long.class).single();
    }

    private Long createProduct() {
        return jdbc.sql("""
                INSERT INTO products (barcode, name, purchase_price, sale_price, stock_quantity, updated_at)
                VALUES ('TEST-US26-BREAD', 'Хлеб', 1000, 5000, 100, now()) RETURNING id
                """).query(Long.class).single();
    }

    // Продажа на 100 сом (10000 тыйынов) клиенту TEST-US26-HISTORY: 1% = 100 тыйынов, 2% = 200
    private CompleteSaleRequest sale(String clientUuid, Long breadId) {
        return new CompleteSaleRequest(clientUuid, PaymentMethod.CASH, null, null, "TEST-US26-HISTORY", null,
                List.of(new CompleteSaleItemRequest(breadId, 1, 10000L)));
    }

    private int levelPercent(Long levelId) {
        return jdbc.sql("SELECT cashback_percentage FROM loyalty_levels WHERE id = :id")
                .param("id", levelId).query(Integer.class).single();
    }

    private int txPercent(Long saleId) {
        return jdbc.sql("SELECT percent FROM bonus_transactions WHERE sale_id = :sale")
                .param("sale", saleId).query(Integer.class).single();
    }
}
