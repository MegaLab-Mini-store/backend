package kg.megalab.ministorebackend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import kg.megalab.ministorebackend.entity.BonusOperationType;
import kg.megalab.ministorebackend.entity.BonusTransaction;

import java.time.OffsetDateTime;

// US-30: одна операция с бонусами для Mini App (сейчас только начисление, US-29 добавит списание)
public record MyBonusTransactionResponse(
        @JsonProperty("id") Long id,
        @JsonProperty("created_at") OffsetDateTime createdAt,
        @JsonProperty("operation_type") BonusOperationType operationType,
        @JsonProperty("amount") Long amount,
        @JsonProperty("sale_id") Long saleId,
        @JsonProperty("base_amount") Long baseAmount
) {
    public static MyBonusTransactionResponse from(BonusTransaction tx) {
        return new MyBonusTransactionResponse(
                tx.getId(),
                tx.getCreatedAt(),
                tx.getOperationType(),
                tx.getAmount(),
                tx.getSaleId(),
                tx.getBaseAmount()
        );
    }
}
