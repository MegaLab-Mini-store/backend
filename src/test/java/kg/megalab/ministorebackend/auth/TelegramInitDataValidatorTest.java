package kg.megalab.ministorebackend.auth;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import kg.megalab.ministorebackend.exception.TelegramAuthException;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

// US-30: проверка подписи initData без базы и без Spring
class TelegramInitDataValidatorTest {

    private static final String BOT_TOKEN = "123456:TEST-TOKEN";
    private static final Instant NOW = Instant.parse("2026-11-25T12:00:00Z");
    private static final String USER_JSON =
            "{\"id\":777000111,\"first_name\":\"Эрлан\",\"last_name\":\"Ж\",\"username\":\"erlan\",\"language_code\":\"ru\"}";

    private final TelegramInitDataValidator validator = new TelegramInitDataValidator(
            BOT_TOKEN, Duration.ofHours(24), Clock.fixed(NOW, ZoneOffset.UTC), new JsonMapper());

    @Test
    void validDataReturnsTelegramUser() {
        String initData = signed(BOT_TOKEN, NOW.minusSeconds(60), USER_JSON);

        TelegramUser user = validator.validate(initData);

        assertEquals(777000111L, user.id());
        assertEquals("Эрлан", user.firstName());
        assertEquals("erlan", user.username());
    }

    @Test
    void signedWithAnotherBotTokenIsRejected() {
        String initData = signed("999:OTHER-TOKEN", NOW.minusSeconds(60), USER_JSON);

        assertError(TelegramAuthException.INVALID, initData);
    }

    @Test
    void changedUserAfterSigningIsRejected() {
        String initData = signed(BOT_TOKEN, NOW.minusSeconds(60), USER_JSON)
                .replace("777000111", "555");

        assertError(TelegramAuthException.INVALID, initData);
    }

    @Test
    void oldDataIsRejectedAsExpired() {
        String initData = signed(BOT_TOKEN, NOW.minus(Duration.ofHours(25)), USER_JSON);

        assertError(TelegramAuthException.EXPIRED, initData);
    }

    @Test
    void missingHashIsRejected() {
        String initData = "auth_date=" + NOW.getEpochSecond() + "&user=" + encode(USER_JSON);

        assertError(TelegramAuthException.INVALID, initData);
    }

    @Test
    void emptyDataIsRejected() {
        assertError(TelegramAuthException.INVALID, "");
        assertError(TelegramAuthException.INVALID, null);
    }

    private void assertError(String expectedCode, String initData) {
        TelegramAuthException e = assertThrows(TelegramAuthException.class, () -> validator.validate(initData));
        assertEquals(expectedCode, e.getBody().getProperties().get("errorCode"));
    }

    // Делает initData так же, как Telegram: подписывает поля токеном бота
    private static String signed(String botToken, Instant authDate, String userJson) {
        Map<String, String> fields = new TreeMap<>();
        fields.put("auth_date", String.valueOf(authDate.getEpochSecond()));
        fields.put("query_id", "AAHdF6IQAAAAAN0XohDhrOrc");
        fields.put("user", userJson);

        String dataCheckString = fields.entrySet().stream()
                .map(e -> e.getKey() + "=" + e.getValue())
                .collect(Collectors.joining("\n"));
        byte[] secretKey = hmac("WebAppData".getBytes(StandardCharsets.UTF_8), botToken);
        String hash = HexFormat.of().formatHex(hmac(secretKey, dataCheckString));

        return fields.entrySet().stream()
                .map(e -> e.getKey() + "=" + encode(e.getValue()))
                .collect(Collectors.joining("&")) + "&hash=" + hash;
    }

    private static byte[] hmac(byte[] key, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
