package kg.megalab.ministorebackend.service;

import kg.megalab.ministorebackend.dto.ClientPurchaseResponse;
import kg.megalab.ministorebackend.dto.MyBonusTransactionResponse; // US-30 шаг 4
import kg.megalab.ministorebackend.dto.MyProfileResponse;
import kg.megalab.ministorebackend.dto.MyPurchaseResponse;
import kg.megalab.ministorebackend.dto.OffsetBasedPageRequest; // US-30 шаг 4
import kg.megalab.ministorebackend.dto.PageResponse;
import kg.megalab.ministorebackend.entity.BonusTransaction; // US-30 шаг 4
import kg.megalab.ministorebackend.entity.Client;
import kg.megalab.ministorebackend.exception.ClientDisabledException;
import kg.megalab.ministorebackend.exception.ClientNotFoundException;
import kg.megalab.ministorebackend.repository.BonusTransactionRepository; // US-30 шаг 4
import kg.megalab.ministorebackend.repository.ClientRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page; // US-30 шаг 4
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// US-30: данные клиента для Mini App. clientId всегда берётся из токена, а не из запроса.
@Service
@RequiredArgsConstructor
public class ClientMeService {

    private final ClientRepository clientRepository;
    private final ClientService clientService; // история покупок из US-22
    private final BonusTransactionRepository bonusTransactionRepository; // US-30 шаг 4

    @Transactional(readOnly = true)
    public MyProfileResponse getMyProfile(Long clientId) {
        return MyProfileResponse.from(loadActiveClient(clientId));
    }

    // Мои покупки, новые сверху. Нет покупок -> пустой список (не ошибка).
    @Transactional(readOnly = true)
    public PageResponse<MyPurchaseResponse> getMyPurchases(Long clientId, int limit, int offset) {
        loadActiveClient(clientId);
        PageResponse<ClientPurchaseResponse> page = clientService.getClientPurchases(clientId, limit, offset);
        List<MyPurchaseResponse> items = page.items().stream()
                .map(MyPurchaseResponse::from)
                .toList();
        return new PageResponse<>(items, page.total(), page.limit(), page.offset());
    }

    // US-30 шаг 4: моя история бонусов, новые сверху. Нет операций -> пустой список.
    @Transactional(readOnly = true)
    public PageResponse<MyBonusTransactionResponse> getMyBonusTransactions(Long clientId, int limit, int offset) {
        loadActiveClient(clientId);
        Page<BonusTransaction> page = bonusTransactionRepository
                .findAllByClientIdOrderByCreatedAtDescIdDesc(clientId, new OffsetBasedPageRequest(offset, limit));
        List<MyBonusTransactionResponse> items = page.getContent().stream()
                .map(MyBonusTransactionResponse::from)
                .toList();
        return new PageResponse<>(items, page.getTotalElements(), limit, offset);
    }

    private Client loadActiveClient(Long clientId) {
        Client client = clientRepository.findWithLevelById(clientId)
                .orElseThrow(() -> new ClientNotFoundException(clientId));
        if (!client.getIsActive()) {
            throw new ClientDisabledException();
        }
        return client;
    }
}
