package kg.megalab.ministorebackend.repository;

import kg.megalab.ministorebackend.entity.BonusTransaction;
import org.springframework.data.domain.Page; // US-30
import org.springframework.data.domain.Pageable; // US-30
import org.springframework.data.jpa.repository.JpaRepository;

public interface BonusTransactionRepository extends JpaRepository<BonusTransaction, Long> {

    // US-30: история бонусов клиента, новые сверху
    Page<BonusTransaction> findAllByClientIdOrderByCreatedAtDescIdDesc(Long clientId, Pageable pageable);
}
