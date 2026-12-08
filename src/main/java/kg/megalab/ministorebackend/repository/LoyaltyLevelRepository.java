package kg.megalab.ministorebackend.repository;

import kg.megalab.ministorebackend.entity.LoyaltyLevel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LoyaltyLevelRepository extends JpaRepository<LoyaltyLevel, Long> {
    Optional<LoyaltyLevel> findFirstByOrderByCashbackPercentageAsc();

    List<LoyaltyLevel> findAllByOrderByCashbackPercentageAscIdAsc(); // US-26: список от меньшего процента к большему

    boolean existsByNameAndIdNot(String name, Long id); // US-26: занято ли название другим уровнем
}
