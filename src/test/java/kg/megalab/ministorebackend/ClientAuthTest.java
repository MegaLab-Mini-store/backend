package kg.megalab.ministorebackend;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;

import kg.megalab.ministorebackend.auth.ClientAuthService;
import kg.megalab.ministorebackend.auth.TelegramTestData;
import kg.megalab.ministorebackend.dto.ClientTokenResponse;
import kg.megalab.ministorebackend.exception.ClientDisabledException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

// US-30: вход клиента через Telegram и выдача токена
@SpringBootTest(properties = "TELEGRAM_BOT_TOKEN=" + TelegramTestData.BOT_TOKEN)
@Import(TestcontainersConfiguration.class)
class ClientAuthTest {

    // тестовые Telegram ID из своего диапазона, чтобы чистить только свои данные
    private static final long TG_MIN = 990_000_000_000L;
    private static final long TG_MAX = 990_000_000_999L;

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
    void newTelegramUserGetsNewClientAndToken() {
        long tgId = TG_MIN + 1;

        ClientTokenResponse response = clientAuthService.loginWithTelegram(
                TelegramTestData.initData(tgId, "Асель", Instant.now()));

        assertFalse(response.accessToken().isBlank());
        assertEquals("bearer", response.tokenType());
        assertEquals(30L * 24 * 60 * 60, response.expiresIn());

        // карточка создана: имя из Telegram, код для QR сгенерирован
        assertEquals("Асель", jdbc.sql("SELECT name FROM clients WHERE telegram_id = :tg")
                .param("tg", tgId).query(String.class).single());
        assertTrue(jdbc.sql("SELECT client_code FROM clients WHERE telegram_id = :tg")
                .param("tg", tgId).query(String.class).single().startsWith("CL-"));

        // в базе лежит отпечаток, а не сам токен
        String storedHash = jdbc.sql("""
                SELECT s.token_hash FROM client_sessions s JOIN clients c ON c.id = s.client_id
                 WHERE c.telegram_id = :tg
                """).param("tg", tgId).query(String.class).single();
        assertNotEquals(response.accessToken(), storedHash);
    }

    @Test
    void secondLoginUsesSameClient() {
        long tgId = TG_MIN + 2;

        clientAuthService.loginWithTelegram(TelegramTestData.initData(tgId, "Бакыт", Instant.now()));
        clientAuthService.loginWithTelegram(TelegramTestData.initData(tgId, "Бакыт", Instant.now()));

        assertEquals(1, jdbc.sql("SELECT count(*) FROM clients WHERE telegram_id = :tg")
                .param("tg", tgId).query(Integer.class).single());
        assertEquals(2, jdbc.sql("""
                SELECT count(*) FROM client_sessions s JOIN clients c ON c.id = s.client_id
                 WHERE c.telegram_id = :tg
                """).param("tg", tgId).query(Integer.class).single());
    }

    @Test
    void tokenIdentifiesClient() {
        long tgId = TG_MIN + 3;

        String token = clientAuthService.loginWithTelegram(
                TelegramTestData.initData(tgId, "Чынара", Instant.now())).accessToken();

        Long clientId = jdbc.sql("SELECT id FROM clients WHERE telegram_id = :tg")
                .param("tg", tgId).query(Long.class).single();
        assertEquals(clientId, clientAuthService.clientIdForToken(token).orElseThrow());
        assertTrue(clientAuthService.clientIdForToken("not-a-real-token").isEmpty());
    }

    @Test
    void expiredTokenIsNotAccepted() {
        long tgId = TG_MIN + 4;
        String token = clientAuthService.loginWithTelegram(
                TelegramTestData.initData(tgId, "Данияр", Instant.now())).accessToken();

        // делаем сессию просроченной
        jdbc.sql("""
                UPDATE client_sessions
                   SET created_at = now() - interval '31 days', expires_at = now() - interval '1 day'
                 WHERE client_id = (SELECT id FROM clients WHERE telegram_id = :tg)
                """).param("tg", tgId).update();

        assertTrue(clientAuthService.clientIdForToken(token).isEmpty());
    }

    @Test
    void disabledClientCannotLogin() {
        long tgId = TG_MIN + 5;
        clientAuthService.loginWithTelegram(TelegramTestData.initData(tgId, "Эрмек", Instant.now()));
        jdbc.sql("UPDATE clients SET is_active = false WHERE telegram_id = :tg").param("tg", tgId).update();

        assertThrows(ClientDisabledException.class, () -> clientAuthService.loginWithTelegram(
                TelegramTestData.initData(tgId, "Эрмек", Instant.now())));
    }
}
