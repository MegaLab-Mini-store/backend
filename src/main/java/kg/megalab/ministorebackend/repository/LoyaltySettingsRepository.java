// US-28
package kg.megalab.ministorebackend.repository;

import kg.megalab.ministorebackend.entity.LoyaltySettings;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LoyaltySettingsRepository extends JpaRepository<LoyaltySettings, Long> {
}
