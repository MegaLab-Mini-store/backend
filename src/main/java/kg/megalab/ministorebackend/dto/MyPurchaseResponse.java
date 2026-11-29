package kg.megalab.ministorebackend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import kg.megalab.ministorebackend.entity.SaleStatus;

import java.time.OffsetDateTime;
import java.util.List;

// US-30: покупка клиента для Mini App: дата, сумма, бонусы и состав чека
public record MyPurchaseResponse(
        @JsonProperty("id") Long id,
        @JsonProperty("occurred_at") OffsetDateTime occurredAt,
        @JsonProperty("total_amount") Long totalAmount,
        @JsonProperty("bonus_spent") Long bonusSpent,
        @JsonProperty("earned_bonuses") Long earnedBonuses,
        @JsonProperty("status") SaleStatus status,
        @JsonProperty("items") List<Item> items
) {
    public record Item(
            @JsonProperty("id") Long id,
            @JsonProperty("product_name") String productName,
            @JsonProperty("quantity") Integer quantity,
            @JsonProperty("unit_price") Long unitPrice,
            @JsonProperty("subtotal") Long subtotal
    ) {
    }

    // Переводим ответ кассира (US-22) в формат Mini App: только нужные поля, snake_case
    public static MyPurchaseResponse from(ClientPurchaseResponse purchase) {
        List<Item> items = purchase.items().stream()
                .map(i -> new Item(i.id(), i.productName(), i.quantity(), i.unitPrice(), i.subtotal()))
                .toList();
        return new MyPurchaseResponse(
                purchase.id(),
                purchase.occurredAt(),
                purchase.totalAmount(),
                purchase.bonusSpent(),
                purchase.earnedBonuses(),
                purchase.status(),
                items
        );
    }
}
