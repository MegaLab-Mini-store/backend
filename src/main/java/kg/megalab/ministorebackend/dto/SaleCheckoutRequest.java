package kg.megalab.ministorebackend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.PositiveOrZero;

import java.util.List;

public record SaleCheckoutRequest(
        @NotEmpty(message = "Чек не может быть пустым")
        @Valid
        List<SaleItemRequest> items,
        String clientCode,
        @PositiveOrZero(message = "Сумма списываемых бонусов не может быть отрицательной")
        Long bonusToSpend
) {
        public SaleCheckoutRequest(List<SaleItemRequest> items, String clientCode) {
                this(items, clientCode, null);
        }
}
