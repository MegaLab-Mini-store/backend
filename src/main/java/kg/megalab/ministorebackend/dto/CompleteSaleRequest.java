package kg.megalab.ministorebackend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import kg.megalab.ministorebackend.entity.PaymentMethod;

public record CompleteSaleRequest(
        @JsonProperty("client_uuid") @NotNull @Size(min = 8, max = 64) String clientUuid,
        @JsonProperty("payment_method") @NotNull PaymentMethod paymentMethod,
        @JsonProperty("occurred_at") OffsetDateTime occurredAt,
        @JsonProperty("replaces_client_uuid") @Size(min = 8, max = 64) String replacesClientUuid,
        @JsonProperty("client_code") @Size(max = 255) String clientCode, // US-27: @Size
        @JsonProperty("debt_reminder_date") LocalDate debtReminderDate,
        @JsonProperty("bonus_to_spend") @PositiveOrZero Long bonusToSpend,
        @NotEmpty List<@Valid CompleteSaleItemRequest> items
) {
    public CompleteSaleRequest(
            String clientUuid,
            PaymentMethod paymentMethod,
            OffsetDateTime occurredAt,
            String replacesClientUuid,
            List<CompleteSaleItemRequest> items
    ) {
        this(clientUuid, paymentMethod, occurredAt, replacesClientUuid, null, null, null, items);
    }

    public CompleteSaleRequest(
            String clientUuid,
            PaymentMethod paymentMethod,
            OffsetDateTime occurredAt,
            String replacesClientUuid,
            String clientCode,
            LocalDate debtReminderDate,
            List<CompleteSaleItemRequest> items
    ) {
        this(clientUuid, paymentMethod, occurredAt, replacesClientUuid, clientCode, debtReminderDate, null, items);
    }
}
