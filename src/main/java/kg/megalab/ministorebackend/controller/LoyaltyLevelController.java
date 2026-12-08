// US-26
package kg.megalab.ministorebackend.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import kg.megalab.ministorebackend.dto.LoyaltyLevelResponse;
import kg.megalab.ministorebackend.dto.LoyaltyLevelUpdateRequest;
import kg.megalab.ministorebackend.service.LoyaltyLevelService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// Только кассир (SecurityConfig: всё, что не перечислено отдельно, - только кассир)
@RestController
@RequestMapping("/api/v1/loyalty/levels")
@RequiredArgsConstructor
@Tag(name = "Лояльность", description = "Уровни кэшбэка")
public class LoyaltyLevelController {

    private final LoyaltyLevelService loyaltyLevelService;

    @GetMapping
    @Operation(
            summary = "Уровни кэшбэка",
            description = "Все уровни, от меньшего процента к большему. Процент в сотых долях: 100 = 1%"
    )
    public List<LoyaltyLevelResponse> getLevels() {
        return loyaltyLevelService.getLevels();
    }

    @PutMapping("/{id}")
    @Operation(
            summary = "Изменить уровень кэшбэка",
            description = "Название и процент (0-10000). Действует на новые продажи, прошлые начисления не пересчитываются"
    )
    public LoyaltyLevelResponse updateLevel(@PathVariable Long id,
                                            @Valid @RequestBody LoyaltyLevelUpdateRequest request) {
        return loyaltyLevelService.updateLevel(id, request);
    }
}
