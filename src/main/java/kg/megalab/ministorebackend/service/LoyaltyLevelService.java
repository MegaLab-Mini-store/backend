// US-26
package kg.megalab.ministorebackend.service;

import kg.megalab.ministorebackend.dto.ClientResponse; // US-26 шаг 3
import kg.megalab.ministorebackend.dto.LoyaltyLevelResponse;
import kg.megalab.ministorebackend.dto.LoyaltyLevelUpdateRequest;
import kg.megalab.ministorebackend.entity.Client; // US-26 шаг 3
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
    private final ClientService clientService; // US-26 шаг 3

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

    // US-26 шаг 3: назначить клиенту уровень. Новый процент действует со следующей продажи,
    // прошлые начисления остаются со своим процентом (он записан в bonus_transactions)
    @Transactional // US-26 шаг 3
    public ClientResponse assignToClient(Long clientId, Long levelId) { // US-26 шаг 3
        Client client = clientService.findActiveClientById(clientId); // US-26 шаг 3: нет или отключён -> 404 CLIENT_NOT_FOUND
        LoyaltyLevel level = findLevel(levelId); // US-26 шаг 3: нет уровня -> 404
        client.setLoyaltyLevel(level); // US-26 шаг 3
        return clientService.getClientById(clientId); // US-26 шаг 3: карточка как в GET /clients/{id}
    } // US-26 шаг 3

    private LoyaltyLevel findLevel(Long levelId) {
        return loyaltyLevelRepository.findById(levelId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Уровень лояльности с ID " + levelId + " не найден"));
    }
}
