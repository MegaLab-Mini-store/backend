package kg.megalab.ministorebackend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import kg.megalab.ministorebackend.entity.BonusBase;
import kg.megalab.ministorebackend.entity.BonusOperationType;
import kg.megalab.ministorebackend.entity.BonusRounding;
import kg.megalab.ministorebackend.entity.BonusTransaction;

import java.time.OffsetDateTime;

public record BonusTransactionResponse(
        @JsonProperty("id") Long id,
        @JsonProperty("client_id") Long clientId,
        @JsonProperty("sale_id") Long saleId,
        @JsonProperty("amount") Long amount,
        @JsonProperty("operation_type") BonusOperationType operationType,
        @JsonProperty("base_type") BonusBase baseType,
        @JsonProperty("base_amount") Long baseAmount,
        @JsonProperty("percent") Integer percent,
        @JsonProperty("rounding") BonusRounding rounding,
        @JsonProperty("bonus_value") Integer bonusValue,
        @JsonProperty("created_at") OffsetDateTime createdAt
) {
    public static BonusTransactionResponse from(BonusTransaction tx) {
        return new BonusTransactionResponse(
                tx.getId(),
                tx.getClientId(),
                tx.getSaleId(),
                tx.getAmount(),
                tx.getOperationType(),
                tx.getBaseType(),
                tx.getBaseAmount(),
                tx.getPercent(),
                tx.getRounding(),
                tx.getBonusValue(),
                tx.getCreatedAt()
        );
    }
}
