// US-26
package kg.megalab.ministorebackend.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import kg.megalab.ministorebackend.dto.AssignLoyaltyLevelRequest;
import kg.megalab.ministorebackend.dto.ClientResponse;
import kg.megalab.ministorebackend.service.LoyaltyLevelService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Отдельно от ClientController (код Адиля), чтобы не менять чужой файл. Только кассир.
@RestController
@RequestMapping("/api/v1/clients")
@RequiredArgsConstructor
@Tag(name = "Клиенты", description = "Поиск и идентификация клиентов по QR-коду")
public class ClientLoyaltyLevelController {

    private final LoyaltyLevelService loyaltyLevelService;

    @PutMapping("/{id}/loyalty-level")
    @Operation(
            summary = "Назначить клиенту уровень кэшбэка",
            description = "Новый процент действует со следующей продажи. Прошлые начисления не пересчитываются"
    )
    public ClientResponse assignLoyaltyLevel(@PathVariable Long id,
                                             @Valid @RequestBody AssignLoyaltyLevelRequest request) {
        return loyaltyLevelService.assignToClient(id, request.loyaltyLevelId());
    }
}
