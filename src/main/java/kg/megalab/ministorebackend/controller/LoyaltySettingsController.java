// US-28
package kg.megalab.ministorebackend.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import kg.megalab.ministorebackend.dto.LoyaltySettingsResponse;
import kg.megalab.ministorebackend.dto.LoyaltySettingsUpdateRequest;
import kg.megalab.ministorebackend.service.LoyaltySettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Читать: кассир и клиент Mini App. Менять: только кассир (SecurityConfig).
@RestController
@RequestMapping("/api/v1/loyalty/settings")
@RequiredArgsConstructor
@Tag(name = "Лояльность", description = "Правила расчёта бонусов")
public class LoyaltySettingsController {

    private final LoyaltySettingsService loyaltySettingsService;

    @GetMapping
    @Operation(
            summary = "Правила бонусов",
            description = "База начисления, округление, момент начисления. Один ответ для кассы и Mini App"
    )
    public LoyaltySettingsResponse getSettings() {
        return loyaltySettingsService.getSettings();
    }

    @PutMapping
    @Operation(
            summary = "Изменить правила бонусов",
            description = "Действует на новые продажи. Прошлые начисления не пересчитываются"
    )
    public LoyaltySettingsResponse updateSettings(@Valid @RequestBody LoyaltySettingsUpdateRequest request) {
        return loyaltySettingsService.updateSettings(request);
    }
}
