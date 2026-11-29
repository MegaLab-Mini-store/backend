package kg.megalab.ministorebackend.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import kg.megalab.ministorebackend.auth.ClientPrincipal;
import kg.megalab.ministorebackend.dto.MyBonusTransactionResponse; // US-30 шаг 4
import kg.megalab.ministorebackend.dto.MyProfileResponse;
import kg.megalab.ministorebackend.dto.MyPurchaseResponse;
import kg.megalab.ministorebackend.dto.PageResponse;
import kg.megalab.ministorebackend.service.ClientMeService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// US-30: адреса Mini App "про меня". Открыты только с токеном клиента (SecurityConfig).
@RestController
@RequestMapping("/api/v1/clients/me")
@RequiredArgsConstructor
@Tag(name = "Mini App (клиент)", description = "Профиль, покупки и бонусы клиента")
public class ClientMeController {

    private final ClientMeService clientMeService;

    @GetMapping
    @Operation(
            summary = "Мой профиль",
            description = "Код для QR, имя, баланс бонусов и уровень клиента, которому принадлежит токен"
    )
    public MyProfileResponse getMyProfile(@AuthenticationPrincipal ClientPrincipal principal) {
        return clientMeService.getMyProfile(principal.clientId());
    }

    @GetMapping("/purchases")
    @Operation(
            summary = "Мои покупки",
            description = "Покупки клиента, новые сверху: дата, сумма, бонусы и состав чека. Нет покупок - пустой items"
    )
    public PageResponse<MyPurchaseResponse> getMyPurchases(
            @AuthenticationPrincipal ClientPrincipal principal,
            @RequestParam(defaultValue = "50") @Min(1) @Max(200) int limit,
            @RequestParam(defaultValue = "0") @Min(0) int offset
    ) {
        return clientMeService.getMyPurchases(principal.clientId(), limit, offset);
    }

    // US-30 шаг 4
    @GetMapping("/bonus-transactions")
    @Operation(
            summary = "Моя история бонусов",
            description = "Начисления бонусов клиента, новые сверху: сумма, от какой покупки и от какой суммы. Нет операций - пустой items"
    )
    public PageResponse<MyBonusTransactionResponse> getMyBonusTransactions(
            @AuthenticationPrincipal ClientPrincipal principal,
            @RequestParam(defaultValue = "50") @Min(1) @Max(200) int limit,
            @RequestParam(defaultValue = "0") @Min(0) int offset
    ) {
        return clientMeService.getMyBonusTransactions(principal.clientId(), limit, offset);
    }
}
