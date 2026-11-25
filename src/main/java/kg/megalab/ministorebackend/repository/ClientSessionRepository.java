package kg.megalab.ministorebackend.repository;

import kg.megalab.ministorebackend.entity.ClientSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.OffsetDateTime;
import java.util.Optional;

// US-30
public interface ClientSessionRepository extends JpaRepository<ClientSession, Long> {

    // действующая сессия: отпечаток совпал, не отозвана, срок не вышел
    Optional<ClientSession> findByTokenHashAndRevokedAtIsNullAndExpiresAtAfter(String tokenHash, OffsetDateTime now);
}
