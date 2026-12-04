// US-28
package kg.megalab.ministorebackend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import kg.megalab.ministorebackend.entity.BonusAccrualMoment;
import kg.megalab.ministorebackend.entity.BonusBase;
import kg.megalab.ministorebackend.entity.BonusRounding;
import kg.megalab.ministorebackend.entity.LoyaltySettings;

import java.time.OffsetDateTime;

// Правила бонусов. Один ответ для Flutter и Mini App.
public record LoyaltySettingsResponse(
        @JsonProperty("accrual_base") BonusBase accrualBase,
        @JsonProperty("rounding") BonusRounding rounding,
        @JsonProperty("accrual_moment") BonusAccrualMoment accrualMoment,
        @JsonProperty("bonus_value") Integer bonusValue,
        @JsonProperty("max_redeem_percent") Integer maxRedeemPercent,
        @JsonProperty("updated_at") OffsetDateTime updatedAt
) {
    public static LoyaltySettingsResponse from(LoyaltySettings settings) {
        return new LoyaltySettingsResponse(
                settings.getAccrualBase(),
                settings.getRounding(),
                settings.getAccrualMoment(),
                settings.getBonusValue(),
                settings.getMaxRedeemPercent(),
                settings.getUpdatedAt()
        );
    }
}
