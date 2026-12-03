// US-28
package kg.megalab.ministorebackend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import kg.megalab.ministorebackend.entity.BonusAccrualMoment;
import kg.megalab.ministorebackend.entity.BonusBase;
import kg.megalab.ministorebackend.entity.BonusRounding;

// Новые правила бонусов от владельца. PUT = заменить целиком, поэтому все поля обязательны.
public record LoyaltySettingsUpdateRequest(
        @NotNull(message = "Укажите базу начисления")
        @JsonProperty("accrual_base") BonusBase accrualBase,

        @NotNull(message = "Укажите правило округления")
        @JsonProperty("rounding") BonusRounding rounding,

        @NotNull(message = "Укажите момент начисления")
        @JsonProperty("accrual_moment") BonusAccrualMoment accrualMoment
) {
}
