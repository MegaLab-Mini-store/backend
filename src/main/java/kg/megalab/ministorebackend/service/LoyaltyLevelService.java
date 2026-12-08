// US-26
package kg.megalab.ministorebackend.service;

import kg.megalab.ministorebackend.dto.LoyaltyLevelResponse;
import kg.megalab.ministorebackend.dto.LoyaltyLevelUpdateRequest;
import kg.megalab.ministorebackend.entity.LoyaltyLevel;
import kg.megalab.ministorebackend.exception.LoyaltyLevelNameTakenException;
import kg.megalab.ministorebackend.exception.ResourceNotFoundException;
import kg.megalab.ministorebackend.repository.LoyaltyLevelRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class LoyaltyLevelService {

    private final LoyaltyLevelRepository loyaltyLevelRepository;

    @Transactional(readOnly = true)
    public List<LoyaltyLevelResponse> getLevels() {
        return loyaltyLevelRepository.findAllByOrderByCashbackPercentageAscIdAsc().stream()
                .map(LoyaltyLevelResponse::from)
                .toList();
    }

    @Transactional
    public LoyaltyLevelResponse updateLevel(Long levelId, LoyaltyLevelUpdateRequest request) {
        LoyaltyLevel level = findLevel(levelId);
        String name = request.name().trim();
        if (loyaltyLevelRepository.existsByNameAndIdNot(name, levelId)) {
            throw new LoyaltyLevelNameTakenException(name);
        }
        level.changeTerms(name, request.cashbackPercentage());
        return LoyaltyLevelResponse.from(level);
    }

    private LoyaltyLevel findLevel(Long levelId) {
        return loyaltyLevelRepository.findById(levelId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Уровень лояльности с ID " + levelId + " не найден"));
    }
}
