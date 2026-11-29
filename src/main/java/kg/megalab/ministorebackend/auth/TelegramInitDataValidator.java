package kg.megalab.ministorebackend.auth;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import kg.megalab.ministorebackend.exception.TelegramAuthException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

// US-30: проверяет, что initData пришли от Telegram и не подделаны.
// Алгоритм из документации Telegram: "Validating data received via the Mini App".
@Component
public class TelegramInitDataValidator {

    private static final String HMAC = "HmacSHA256";

    private final String botToken;
    private final Duration maxAge;
    private final Clock clock;
    private final ObjectMapper objectMapper;

    @Autowired
    public TelegramInitDataValidator(
            @Value("${TELEGRAM_BOT_TOKEN:}") String botToken,
            @Value("${TELEGRAM_AUTH_MAX_AGE_SECONDS:86400}") long maxAgeSeconds,
            Clock clock,
            ObjectMapper objectMapper) {
        this(botToken, Duration.ofSeconds(maxAgeSeconds), clock, objectMapper);
    }

    // для тестов: можно передать срок как Duration
    TelegramInitDataValidator(String botToken, Duration maxAge, Clock clock, ObjectMapper objectMapper) {
        this.botToken = botToken;
        this.maxAge = maxAge;
        this.clock = clock;
        this.objectMapper = objectMapper;
    }

    public TelegramUser validate(String initData) {
        if (botToken == null || botToken.isBlank()) {
            throw new IllegalStateException("Не задан TELEGRAM_BOT_TOKEN");
        }
        if (initData == null || initData.isBlank()) {
            throw invalid();
        }

        // 1. Разбираем строку вида "a=1&b=2&hash=..." в пары ключ-значение
        Map<String, String> fields = parse(initData);

        // 2. Достаём подпись (hash), остальные поля - это то, что подписано
        String receivedHash = fields.remove("hash");
        if (receivedHash == null) {
            throw invalid();
        }

        // 3. Собираем строку для проверки: поля по алфавиту, "ключ=значение", через перевод строки
        String dataCheckString = fields.entrySet().stream()
                .map(e -> e.getKey() + "=" + e.getValue())
                .collect(Collectors.joining("\n"));

        // 4. Считаем подпись сами и сравниваем с присланной
        byte[] secretKey = hmac("WebAppData".getBytes(StandardCharsets.UTF_8), botToken);
        byte[] expected = hmac(secretKey, dataCheckString);
        byte[] received;
        try {
            received = HexFormat.of().parseHex(receivedHash.toLowerCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw invalid();
        }
        if (!MessageDigest.isEqual(expected, received)) {
            throw invalid();
        }

        // 5. Проверяем свежесть: старые данные не принимаем
        Instant authDate = parseAuthDate(fields.get("auth_date"));
        if (authDate.plus(maxAge).isBefore(Instant.now(clock))) {
            throw new TelegramAuthException(TelegramAuthException.EXPIRED,
                    "Данные входа устарели, откройте Mini App заново");
        }

        // 6. Достаём пользователя
        return parseUser(fields.get("user"));
    }

    private static Map<String, String> parse(String initData) {
        Map<String, String> fields = new TreeMap<>(); // TreeMap сам держит ключи по алфавиту
        for (String pair : initData.split("&")) {
            int eq = pair.indexOf('=');
            if (eq <= 0) {
                throw invalid();
            }
            String key = URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8);
            String value = URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
            fields.put(key, value);
        }
        return fields;
    }

    private static Instant parseAuthDate(String value) {
        try {
            return Instant.ofEpochSecond(Long.parseLong(value));
        } catch (NumberFormatException e) { // null тоже сюда
            throw invalid();
        }
    }

    private TelegramUser parseUser(String userJson) {
        if (userJson == null) {
            throw invalid();
        }
        TelegramUser user;
        try {
            user = objectMapper.readValue(userJson, TelegramUser.class);
        } catch (RuntimeException e) {
            throw invalid();
        }
        if (user.id() == null) {
            throw invalid();
        }
        return user;
    }

    private static byte[] hmac(byte[] key, String data) {
        try {
            Mac mac = Mac.getInstance(HMAC);
            mac.init(new SecretKeySpec(key, HMAC));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 недоступен", e);
        }
    }

    private static TelegramAuthException invalid() {
        return new TelegramAuthException(TelegramAuthException.INVALID, "Неверные данные входа Telegram");
    }
}
