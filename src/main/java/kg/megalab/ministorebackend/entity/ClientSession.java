package kg.megalab.ministorebackend.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

// US-30: сессия клиента Mini App. Храним не сам токен, а его отпечаток (SHA-256).
@Entity
@Table(name = "client_sessions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ClientSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "client_id", nullable = false)
    private Long clientId;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(name = "expires_at", nullable = false)
    private OffsetDateTime expiresAt;

    @Column(name = "revoked_at")
    private OffsetDateTime revokedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    public static ClientSession issue(Long clientId, String tokenHash, OffsetDateTime createdAt, OffsetDateTime expiresAt) {
        ClientSession session = new ClientSession();
        session.clientId = clientId;
        session.tokenHash = tokenHash;
        session.createdAt = createdAt;
        session.expiresAt = expiresAt;
        return session;
    }
}
