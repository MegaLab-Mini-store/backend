package kg.megalab.ministorebackend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import kg.megalab.ministorebackend.auth.ClientAuthService;
import kg.megalab.ministorebackend.auth.TelegramTestData;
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

// US-30: адрес входа и разделение доступа клиент / кассир
@SpringBootTest(properties = "TELEGRAM_BOT_TOKEN=" + TelegramTestData.BOT_TOKEN)
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ClientSecurityTest {

    private static final long TG_MIN = 990_000_001_000L;
    private static final long TG_MAX = 990_000_001_999L;

    @Autowired MockMvc mvc;
    @Autowired ClientAuthService clientAuthService;
    @Autowired JdbcClient jdbc;

    @BeforeEach
    void cleanUp() {
        jdbc.sql("""
                DELETE FROM client_sessions
                 WHERE client_id IN (SELECT id FROM clients WHERE telegram_id BETWEEN :min AND :max)
                """).param("min", TG_MIN).param("max", TG_MAX).update();
        jdbc.sql("DELETE FROM clients WHERE telegram_id BETWEEN :min AND :max")
                .param("min", TG_MIN).param("max", TG_MAX).update();
    }

    @Test
    void loginWorksWithoutCashierToken() throws Exception {
        String initData = TelegramTestData.initData(TG_MIN + 1, "Асель", Instant.now());

        mvc.perform(post("/api/v1/auth/telegram")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"init_data\":\"" + initData + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.access_token").isNotEmpty())
                .andExpect(jsonPath("$.token_type").value("bearer"))
                .andExpect(jsonPath("$.expires_in").value(2592000));
    }

    @Test
    void fakeInitDataGets401() throws Exception {
        String fake = TelegramTestData.initData(TG_MIN + 2, "Бекжан", Instant.now())
                .replace(String.valueOf(TG_MIN + 2), String.valueOf(TG_MIN + 3));

        mvc.perform(post("/api/v1/auth/telegram")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"init_data\":\"" + fake + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("TELEGRAM_INIT_DATA_INVALID"));
    }

    @Test
    void clientTokenCannotOpenCashierEndpoints() throws Exception {
        String token = clientAuthService.loginWithTelegram(
                TelegramTestData.initData(TG_MIN + 4, "Чынара", Instant.now())).accessToken();

        mvc.perform(get("/api/v1/workspace").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/clients").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "cashier")
    void cashierCannotOpenClientEndpoints() throws Exception {
        mvc.perform(get("/api/v1/clients/me"))
                .andExpect(status().isForbidden());
    }

    @Test
    void wrongTokenGets401() throws Exception {
        mvc.perform(get("/api/v1/workspace").header("Authorization", "Bearer not-a-real-token"))
                .andExpect(status().isUnauthorized());
    }
}
