package kg.megalab.ministorebackend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

    private String login(long tgId, String name) {
        return clientAuthService.loginWithTelegram(
                TelegramTestData.initData(tgId, name, Instant.now())).accessToken();
    }

    private String codeOf(long tgId) {
        return jdbc.sql("SELECT client_code FROM clients WHERE telegram_id = :tg")
                .param("tg", tgId).query(String.class).single();
    }
}
