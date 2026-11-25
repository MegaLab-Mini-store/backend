package kg.megalab.ministorebackend.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

import kg.megalab.ministorebackend.dto.ClientResponse;
import kg.megalab.ministorebackend.dto.ClientTokenResponse;
import kg.megalab.ministorebackend.dto.CreateClientRequest;
import kg.megalab.ministorebackend.entity.Client;
import kg.megalab.ministorebackend.entity.ClientSession;
import kg.megalab.ministorebackend.exception.ClientDisabledException;
import kg.megalab.ministorebackend.repository.ClientRepository;
import kg.megalab.ministorebackend.repository.ClientSessionRepository;
import kg.megalab.ministorebackend.service.ClientService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// US30: вход клиента в Mini App. initData -> клиент -> токен.
@Service
@RequiredArgsConstructor
public class ClientAuthService {

    static final Duration SESSION_LIFETIME = Duration.ofDays(30);

    private final TelegramInitDataValidator validator;
    private final ClientRepository clientRepository;
    private final ClientService clientService;
    private final ClientSessionRepository sessionRepository;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    @Transactional
    public ClientTokenResponse loginWithTelegram(String initData) {
        // 1. Проверяем подпись Telegram. Подделка -> 401.
        TelegramUser telegramUser = validator.validate(initData);

        // 2. Ищем карточку по telegram_id, нет -> заводим новую
        Client client = clientRepository.findByTelegramId(telegramUser.id())
                .orElseGet(() -> registerTelegramClient(telegramUser));
        if (!client.getIsActive()) {
            throw new ClientDisabledException();
        }

        // 3. Выдаём токен: клиенту сам токен, в базу только отпечаток
        String token = newToken();
        OffsetDateTime now = OffsetDateTime.now(clock);
        sessionRepository.save(ClientSession.issue(client.getId(), hash(token), now, now.plus(SESSION_LIFETIME)));

        return ClientTokenResponse.bearer(token, SESSION_LIFETIME.toSeconds());
    }

    // Для фильтра безопасности: по токену из заголовка узнать, какой это клиент
    @Transactional(readOnly = true)
    public Optional<Long> clientIdForToken(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        return sessionRepository
                .findByTokenHashAndRevokedAtIsNullAndExpiresAtAfter(hash(token), OffsetDateTime.now(clock))
                .map(ClientSession::getClientId);
    }

    // Новая карточка через сервис US-22: он сам генерирует client_code и ставит базовый уровень
    private Client registerTelegramClient(TelegramUser telegramUser) {
        ClientResponse created = clientService.createClient(
                new CreateClientRequest(displayName(telegramUser), null, null));
        Client client = clientRepository.findById(created.id()).orElseThrow();
        client.setTelegramId(telegramUser.id());
        return client;
    }

    private static String displayName(TelegramUser user) {
        String fullName = ((user.firstName() == null ? "" : user.firstName()) + " "
                + (user.lastName() == null ? "" : user.lastName())).trim();
        if (!fullName.isEmpty()) {
            return fullName;
        }
        if (user.username() != null && !user.username().isBlank()) {
            return user.username();
        }
        return "Клиент Telegram";
    }

    private String newToken() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 недоступен", e);
        }
    }
}
