// US-26
package kg.megalab.ministorebackend.dto;

import jakarta.validation.constraints.NotNull;

// Какой уровень назначить клиенту. Имя поля как в CreateClientRequest (loyaltyLevelId).
public record AssignLoyaltyLevelRequest(
        @NotNull(message = "Укажите уровень лояльности")
        Long loyaltyLevelId
) {
}
