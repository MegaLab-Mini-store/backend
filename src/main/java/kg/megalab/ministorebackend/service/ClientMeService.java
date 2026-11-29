package kg.megalab.ministorebackend.service;

import kg.megalab.ministorebackend.dto.MyProfileResponse;
import kg.megalab.ministorebackend.entity.Client;
import kg.megalab.ministorebackend.exception.ClientDisabledException;
import kg.megalab.ministorebackend.exception.ClientNotFoundException;
import kg.megalab.ministorebackend.repository.ClientRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// US-30: данные клиента для Mini App. clientId всегда берётся из токена, а не из запроса.
@Service
@RequiredArgsConstructor
public class ClientMeService {

    private final ClientRepository clientRepository;

    @Transactional(readOnly = true)
    public MyProfileResponse getMyProfile(Long clientId) {
        return MyProfileResponse.from(loadActiveClient(clientId));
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
