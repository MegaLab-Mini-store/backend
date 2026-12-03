// US-28
package kg.megalab.ministorebackend.service;

import kg.megalab.ministorebackend.dto.LoyaltySettingsResponse;
import kg.megalab.ministorebackend.dto.LoyaltySettingsUpdateRequest;
import kg.megalab.ministorebackend.entity.LoyaltySettings;
import kg.megalab.ministorebackend.exception.LoyaltySettingsChangedException;
import kg.megalab.ministorebackend.repository.LoyaltySettingsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;

@Service
@RequiredArgsConstructor
public class LoyaltySettingsService {

    private final LoyaltySettingsRepository loyaltySettingsRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public LoyaltySettingsResponse getSettings() {
        return LoyaltySettingsResponse.from(load());
    }

    @Transactional
    public LoyaltySettingsResponse updateSettings(LoyaltySettingsUpdateRequest request) {
        LoyaltySettings settings = load();
        settings.changeRules(request.accrualBase(), request.rounding(), request.accrualMoment(),
                OffsetDateTime.now(clock));
        try {
            loyaltySettingsRepository.saveAndFlush(settings);
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new LoyaltySettingsChangedException();
        }
        return LoyaltySettingsResponse.from(settings);
    }

    private LoyaltySettings load() {
        return loyaltySettingsRepository.findById(LoyaltySettings.SINGLE_ID)
                .orElseThrow(() -> new IllegalStateException(
                        "В loyalty_settings нет строки с id = 1, её должна была создать миграция V8"));
    }
}
