// US-28
package kg.megalab.ministorebackend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import kg.megalab.ministorebackend.auth.ClientAuthService;
import kg.megalab.ministorebackend.auth.TelegramTestData;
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

// Правила бонусов: читают кассир и клиент Mini App, меняет только кассир
@SpringBootTest(properties = "TELEGRAM_BOT_TOKEN=" + TelegramTestData.BOT_TOKEN)
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class LoyaltySettingsTest {

    private static final String URL = "/api/v1/loyalty/settings";
    private static final long TG_MIN = 990_000_003_000L;
    private static final long TG_MAX = 990_000_003_999L;

    @Autowired MockMvc mvc;
    @Autowired ClientAuthService clientAuthService;
    @Autowired JdbcClient jdbc;

    // Строка правил одна на всю базу и общая для всех тестов.
    // Возвращаем значения по умолчанию до и после каждого теста, чтобы не сломать BonusAccrualTest и другие.
    @BeforeEach
    @AfterEach
    void resetRulesAndClients() {
        jdbc.sql("""
                UPDATE loyalty_settings
                   SET accrual_base = 'PAID_AMOUNT', rounding = 'FLOOR', accrual_moment = 'ON_SALE'
                 WHERE id = 1
                """).update();
        jdbc.sql("""
                DELETE FROM client_sessions
                 WHERE client_id IN (SELECT id FROM clients WHERE telegram_id BETWEEN :min AND :max)
                """).param("min", TG_MIN).param("max", TG_MAX).update();
        jdbc.sql("DELETE FROM clients WHERE telegram_id BETWEEN :min AND :max")
                .param("min", TG_MIN).param("max", TG_MAX).update();
    }

    @Test
    @WithMockUser(username = "cashier")
    void defaultRulesAreReturned() throws Exception {
        mvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accrual_base").value("PAID_AMOUNT"))
                .andExpect(jsonPath("$.rounding").value("FLOOR"))
                .andExpect(jsonPath("$.accrual_moment").value("ON_SALE"))
                .andExpect(jsonPath("$.bonus_value").value(1))
                .andExpect(jsonPath("$.updated_at").isNotEmpty());
    }

    @Test
    @WithMockUser(username = "cashier")
    void cashierChangesRules() throws Exception {
        mvc.perform(put(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accrual_base":"TOTAL_AMOUNT","rounding":"CEIL","accrual_moment":"ON_SALE"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accrual_base").value("TOTAL_AMOUNT"))
                .andExpect(jsonPath("$.rounding").value("CEIL"));

        mvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accrual_base").value("TOTAL_AMOUNT"))
                .andExpect(jsonPath("$.rounding").value("CEIL"));
    }

    @Test
    @WithMockUser(username = "cashier")
    void missingFieldIsRejectedAndNothingChanges() throws Exception {
        mvc.perform(put(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accrual_base":"TOTAL_AMOUNT","accrual_moment":"ON_SALE"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));

        String base = jdbc.sql("SELECT accrual_base FROM loyalty_settings WHERE id = 1")
                .query(String.class).single();
        assertThat(base).isEqualTo("PAID_AMOUNT");
    }

    @Test
    @WithMockUser(username = "cashier")
    void unknownValueIsRejected() throws Exception {
        mvc.perform(put(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accrual_base":"PAID_AMOUNT","rounding":"HALF","accrual_moment":"ON_SALE"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void clientReadsSameRules() throws Exception {
        String token = clientToken(TG_MIN + 1);

        mvc.perform(get(URL).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accrual_base").value("PAID_AMOUNT"))
                .andExpect(jsonPath("$.rounding").value("FLOOR"))
                .andExpect(jsonPath("$.accrual_moment").value("ON_SALE"));
    }

    @Test
    void clientCannotChangeRules() throws Exception {
        String token = clientToken(TG_MIN + 2);

        mvc.perform(put(URL)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accrual_base":"TOTAL_AMOUNT","rounding":"CEIL","accrual_moment":"ON_SALE"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void withoutTokenGets401() throws Exception {
        mvc.perform(get(URL))
                .andExpect(status().isUnauthorized());
    }

    private String clientToken(long telegramId) {
        return clientAuthService.loginWithTelegram(
                TelegramTestData.initData(telegramId, "Клиент", Instant.now())).accessToken();
    }
}
