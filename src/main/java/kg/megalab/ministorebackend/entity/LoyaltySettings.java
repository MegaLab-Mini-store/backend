// US-28
package kg.megalab.ministorebackend.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Entity
@Table(name = "loyalty_settings")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LoyaltySettings {

    // В магазине одна строка правил, всегда с этим id (см. CHECK в V8)
    public static final Long SINGLE_ID = 1L;

    @Id
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "accrual_base", nullable = false)
    private BonusBase accrualBase;

    @Enumerated(EnumType.STRING)
    @Column(name = "rounding", nullable = false)
    private BonusRounding rounding;

    @Enumerated(EnumType.STRING)
    @Column(name = "accrual_moment", nullable = false)
    private BonusAccrualMoment accrualMoment;

    @Column(name = "max_redeem_percent", nullable = false)
    private Integer maxRedeemPercent; // для US-29, здесь только читаем

    @Column(name = "bonus_value", nullable = false)
    private Integer bonusValue;

    @Column(name = "bonus_expiry_days")
    private Integer bonusExpiryDays; // сгорание бонусов не решено, не используем

    @Version
    @Column(name = "version", nullable = false)
    private Integer version;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public void changeRules(BonusBase accrualBase, BonusRounding rounding,
                            BonusAccrualMoment accrualMoment, OffsetDateTime now) {
        this.accrualBase = accrualBase;
        this.rounding = rounding;
        this.accrualMoment = accrualMoment;
        this.updatedAt = now;
    }
}
