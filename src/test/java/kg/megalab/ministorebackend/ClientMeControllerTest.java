package kg.megalab.ministorebackend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List; // US-30 шаг 3

import kg.megalab.ministorebackend.auth.ClientAuthService;
import kg.megalab.ministorebackend.auth.TelegramTestData;
import kg.megalab.ministorebackend.dto.CompleteSaleItemRequest; // US-30 шаг 3
import kg.megalab.ministorebackend.dto.CompleteSaleRequest; // US-30 шаг 3
import kg.megalab.ministorebackend.entity.PaymentMethod; // US-30 шаг 3
import kg.megalab.ministorebackend.service.SaleService; // US-30 шаг 3
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;

// US-30: адреса /api/v1/clients/me/*
@SpringBootTest(properties = "TELEGRAM_BOT_TOKEN=" + TelegramTestData.BOT_TOKEN)
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ClientMeControllerTest {

    private static final long TG_MIN = 990_000_002_000L;
    private static final long TG_MAX = 990_000_002_999L;

    @Autowired MockMvc mvc;
    @Autowired ClientAuthService clientAuthService;
    @Autowired SaleService saleService; // US-30 шаг 3
    @Autowired JdbcClient jdbc;

    Long userId; // US-30 шаг 3
    Long breadId; // US-30 шаг 3

    @BeforeEach
    void cleanUp() {
        // US-30 шаг 3: сначала продажи и всё, что на них ссылается, потом клиенты
        jdbc.sql("""
                DELETE FROM bonus_transactions
                 WHERE client_id IN (SELECT id FROM clients WHERE telegram_id BETWEEN :min AND :max)
                """).param("min", TG_MIN).param("max", TG_MAX).update();
        jdbc.sql("ALTER TABLE inventory_movements DISABLE TRIGGER trg_inventory_movements_immutable").update();
        try {
            jdbc.sql("""
                    DELETE FROM inventory_movements
                     WHERE product_id IN (SELECT id FROM products WHERE barcode LIKE 'TEST-US30-%')
                    """).update();
        } finally {
            jdbc.sql("ALTER TABLE inventory_movements ENABLE TRIGGER trg_inventory_movements_immutable").update();
        }
        jdbc.sql("""
                DELETE FROM sale_items
                 WHERE product_id IN (SELECT id FROM products WHERE barcode LIKE 'TEST-US30-%')
                """).update();
        jdbc.sql("DELETE FROM sales WHERE client_uuid LIKE 'test-us30-%'").update();
        jdbc.sql("DELETE FROM products WHERE barcode LIKE 'TEST-US30-%'").update();
        jdbc.sql("""
                DELETE FROM client_sessions
                 WHERE client_id IN (SELECT id FROM clients WHERE telegram_id BETWEEN :min AND :max)
                """).param("min", TG_MIN).param("max", TG_MAX).update();
        jdbc.sql("DELETE FROM clients WHERE telegram_id BETWEEN :min AND :max")
                .param("min", TG_MIN).param("max", TG_MAX).update();
        jdbc.sql("DELETE FROM loyalty_levels WHERE name LIKE 'test-us30-%'").update(); // US-30 шаг 4

        // US-30 шаг 3: кассир и товар для тестовых продаж
        userId = jdbc.sql("""
                INSERT INTO users (username, password_hash, role, created_at)
                VALUES ('test-us30-cashier', 'hash', 'OWNER', now())
                ON CONFLICT (username) DO UPDATE SET username = EXCLUDED.username
                RETURNING id
                """).query(Long.class).single();
        breadId = jdbc.sql("""
                INSERT INTO products (barcode, name, purchase_price, sale_price, stock_quantity, updated_at)
                VALUES ('TEST-US30-BREAD', 'Хлеб', 1000, 5000, 100, now()) RETURNING id
                """).query(Long.class).single();
    }

    @Test
    void profileShowsBalanceAndCodeForQr() throws Exception {
        long tgId = TG_MIN + 1;
        String token = login(tgId, "Асель");
        jdbc.sql("UPDATE clients SET bonus_balance = 1250 WHERE telegram_id = :tg").param("tg", tgId).update();
        String code = codeOf(tgId);

        mvc.perform(get("/api/v1/clients/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.client_code").value(code))
                .andExpect(jsonPath("$.name").value("Асель"))
                .andExpect(jsonPath("$.bonus_balance").value(1250))
                .andExpect(jsonPath("$.level.name").isNotEmpty())
                .andExpect(jsonPath("$.level.cashback_percentage").isNumber());
    }

    @Test
    void eachClientSeesOnlyOwnProfile() throws Exception {
        String asel = login(TG_MIN + 2, "Асель");
        String bekzhan = login(TG_MIN + 3, "Бекжан");

        mvc.perform(get("/api/v1/clients/me").header("Authorization", "Bearer " + asel))
                .andExpect(jsonPath("$.client_code").value(codeOf(TG_MIN + 2)));
        mvc.perform(get("/api/v1/clients/me").header("Authorization", "Bearer " + bekzhan))
                .andExpect(jsonPath("$.client_code").value(codeOf(TG_MIN + 3)));
    }

    @Test
    void disabledClientGets403() throws Exception {
        long tgId = TG_MIN + 4;
        String token = login(tgId, "Эрмек");
        jdbc.sql("UPDATE clients SET is_active = false WHERE telegram_id = :tg").param("tg", tgId).update();

        mvc.perform(get("/api/v1/clients/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("CLIENT_DISABLED"));
    }

    @Test
    void withoutTokenGets401() throws Exception {
        mvc.perform(get("/api/v1/clients/me"))
                .andExpect(status().isUnauthorized());
    }

    // US-30 шаг 3, критерии 2 и 3: покупка с датой, суммой и составом чека
    @Test
    void purchasesShowDateAmountAndItems() throws Exception {
        long tgId = TG_MIN + 5;
        String token = login(tgId, "Асель");
        sell("test-us30-0001", codeOf(tgId), 2, 5000L); // 2 хлеба по 50 сом

        mvc.perform(get("/api/v1/clients/me/purchases").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].occurred_at").isNotEmpty())
                .andExpect(jsonPath("$.items[0].total_amount").value(10000))
                .andExpect(jsonPath("$.items[0].status").value("COMPLETED"))
                .andExpect(jsonPath("$.items[0].items[0].product_name").value("Хлеб"))
                .andExpect(jsonPath("$.items[0].items[0].quantity").value(2))
                .andExpect(jsonPath("$.items[0].items[0].unit_price").value(5000))
                .andExpect(jsonPath("$.items[0].items[0].subtotal").value(10000));
    }

    // US-30 шаг 3, критерий 4: покупок нет -> пустой список, а не ошибка
    @Test
    void noPurchasesGivesEmptyList() throws Exception {
        String token = login(TG_MIN + 6, "Бакыт");

        mvc.perform(get("/api/v1/clients/me/purchases").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.total").value(0));
    }

    // US-30 шаг 3, критерий 5: чужие покупки не видны
    @Test
    void otherClientsPurchasesAreHidden() throws Exception {
        long aselTg = TG_MIN + 7;
        login(aselTg, "Асель");
        String bekzhan = login(TG_MIN + 8, "Бекжан");
        sell("test-us30-0002", codeOf(aselTg), 1, 5000L);

        mvc.perform(get("/api/v1/clients/me/purchases").header("Authorization", "Bearer " + bekzhan))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0));
    }

    // US-30 шаг 4, критерий 2: начисление видно в истории бонусов и в балансе
    @Test
    void bonusHistoryShowsAccrual() throws Exception {
        long tgId = TG_MIN + 9;
        String token = login(tgId, "Асель");
        giveLevel(tgId, 200); // 2%
        Long saleId = sell("test-us30-0003", codeOf(tgId), 7, 10000L); // 700 сом -> 14 сом бонусов

        mvc.perform(get("/api/v1/clients/me/bonus-transactions").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].created_at").isNotEmpty())
                .andExpect(jsonPath("$.items[0].operation_type").value("ACCRUAL"))
                .andExpect(jsonPath("$.items[0].amount").value(1400))
                .andExpect(jsonPath("$.items[0].sale_id").value(saleId))
                .andExpect(jsonPath("$.items[0].base_amount").value(70000));

        mvc.perform(get("/api/v1/clients/me").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.bonus_balance").value(1400));
    }

    // US-30 шаг 4: бонусов нет -> пустой список
    @Test
    void noBonusesGivesEmptyList() throws Exception {
        String token = login(TG_MIN + 10, "Бакыт");

        mvc.perform(get("/api/v1/clients/me/bonus-transactions").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.total").value(0));
    }

    // US-30 шаг 4, критерий 5: чужие бонусы не видны
    @Test
    void otherClientsBonusesAreHidden() throws Exception {
        long aselTg = TG_MIN + 11;
        login(aselTg, "Асель");
        giveLevel(aselTg, 200);
        String bekzhan = login(TG_MIN + 12, "Бекжан");
        sell("test-us30-0004", codeOf(aselTg), 7, 10000L);

        mvc.perform(get("/api/v1/clients/me/bonus-transactions").header("Authorization", "Bearer " + bekzhan))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0));
    }

    private String login(long tgId, String name) {
        return clientAuthService.loginWithTelegram(
                TelegramTestData.initData(tgId, name, Instant.now())).accessToken();
    }

    private String codeOf(long tgId) {
        return jdbc.sql("SELECT client_code FROM clients WHERE telegram_id = :tg")
                .param("tg", tgId).query(String.class).single();
    }

    // US-30 шаг 3: продажа через настоящий сервис кассы (US-15), с кодом клиента из QR.
    // US-30 шаг 4: возвращает id продажи
    private Long sell(String clientUuid, String clientCode, int quantity, long unitPrice) {
        return saleService.completeSale(userId, new CompleteSaleRequest(
                clientUuid, PaymentMethod.CASH, null, null, clientCode, null,
                List.of(new CompleteSaleItemRequest(breadId, quantity, unitPrice)))).saleId();
    }

    // US-30 шаг 4: перевести клиента на тестовый уровень с нужным процентом (200 = 2%)
    private void giveLevel(long tgId, int cashbackPercentage) {
        Long levelId = jdbc.sql("""
                INSERT INTO loyalty_levels (name, cashback_percentage)
                VALUES (:name, :pct) RETURNING id
                """).param("name", "test-us30-" + tgId).param("pct", cashbackPercentage)
                .query(Long.class).single();
        jdbc.sql("UPDATE clients SET loyalty_level_id = :level WHERE telegram_id = :tg")
                .param("level", levelId).param("tg", tgId).update();
    }
}
