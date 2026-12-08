package kg.megalab.ministorebackend.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "loyalty_levels")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LoyaltyLevel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Long id;

    @Column(name = "name", nullable = false)
    private String name;

    @PositiveOrZero
    @Column(name = "cashback_percentage", nullable = false)
    private Integer cashbackPercentage;


    public static LoyaltyLevel create(String name, Integer cashbackPercentage) {
        LoyaltyLevel loyaltyLevel = new LoyaltyLevel();
        loyaltyLevel.name = name;
        loyaltyLevel.cashbackPercentage = cashbackPercentage;
        return loyaltyLevel;
    }

    // US-26: владелец меняет название и процент уровня. Прошлые начисления не меняются:
    // процент на момент продажи уже записан в bonus_transactions.percent
    public void changeTerms(String name, Integer cashbackPercentage) { // US-26
        this.name = name; // US-26
        this.cashbackPercentage = cashbackPercentage; // US-26
    } // US-26
}
