package kg.megalab.ministorebackend.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import kg.megalab.ministorebackend.dto.ClientTokenResponse;
import kg.megalab.ministorebackend.dto.TelegramLoginRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// US-30: вход клиента в Mini App
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Mini App (клиент)", description = "Вход клиента через Telegram")
public class ClientAuthController {

    private final ClientAuthService clientAuthService;

    @PostMapping("/telegram")
    @Operation(
            summary = "Вход клиента по Telegram initData",
            description = "Проверяет подпись Telegram, находит или создаёт карточку клиента и выдаёт токен клиента на 30 дней"
    )
    public ClientTokenResponse loginWithTelegram(@RequestBody TelegramLoginRequest request) {
        return clientAuthService.loginWithTelegram(request.initData());
    }
}
