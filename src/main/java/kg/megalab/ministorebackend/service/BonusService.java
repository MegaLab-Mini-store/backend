package kg.megalab.ministorebackend.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import kg.megalab.ministorebackend.entity.BonusTransaction;
import kg.megalab.ministorebackend.entity.Client;
import kg.megalab.ministorebackend.entity.LoyaltySettings; // US-28
import kg.megalab.ministorebackend.entity.PaymentMethod; // US-28
import kg.megalab.ministorebackend.entity.Sale;
import kg.megalab.ministorebackend.exception.BonusRedeemLimitExceededException;
import kg.megalab.ministorebackend.exception.InsufficientBonusesException;
import kg.megalab.ministorebackend.repository.BonusTransactionRepository;
import kg.megalab.ministorebackend.repository.ClientRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BonusService {

    private final BonusTransactionRepository bonusTransactionRepository;
    private final ClientRepository clientRepository;
    private final LoyaltySettingsService loyaltySettingsService; // US-28
    private final Clock clock;

    @Transactional(propagation = Propagation.MANDATORY)
    public long accrueForSale(Sale sale, Client client) {
        // US-28: долг ещё не оплачен -> бонуса нет при любой базе начисления
        if (sale.getPaymentMethod() == PaymentMethod.DEBT) {
            return 0;
        }

        LoyaltySettings rules = loyaltySettingsService.currentRules(); // US-28
        int percent = client.getLoyaltyLevel().getCashbackPercentage();
        long base = BonusCalculator.baseAmount(rules.getAccrualBase(),
                sale.getTotalAmount(), sale.getPaidAmount());           // US-28
        long bonus = BonusCalculator.bonus(base, percent, rules.getRounding()); // US-28

        if (bonus == 0) {
            return 0;
        }

        bonusTransactionRepository.save(
                BonusTransaction.accrual(client.getId(), sale.getId(), bonus, base, percent, rules)); // US-28: rules
        clientRepository.addBonuses(client.getId(), bonus, OffsetDateTime.now(clock));
        return bonus;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public long redeemForSale(Sale sale, Client client, long bonusToSpend) {
        if (bonusToSpend <= 0) {
            return 0L;
        }

        LoyaltySettings rules = loyaltySettingsService.currentRules();
        long maxAllowed = BonusCalculator.maxRedeemAmount(sale.getTotalAmount(), rules.getMaxRedeemPercent());
        if (bonusToSpend > maxAllowed) {
            throw new BonusRedeemLimitExceededException(bonusToSpend, maxAllowed, rules.getMaxRedeemPercent());
        }

        if (client.getBonusBalance() < bonusToSpend) {
            throw new InsufficientBonusesException(client.getBonusBalance(), bonusToSpend);
        }

        int updated = clientRepository.spendBonuses(client.getId(), bonusToSpend, OffsetDateTime.now(clock));
        if (updated == 0) {
            throw new InsufficientBonusesException(bonusToSpend);
        }

        bonusTransactionRepository.save(
                BonusTransaction.redemption(client.getId(), sale.getId(), bonusToSpend, sale.getTotalAmount(), rules));
        return bonusToSpend;
    }
}
