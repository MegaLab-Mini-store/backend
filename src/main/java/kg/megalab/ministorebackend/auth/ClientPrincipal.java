package kg.megalab.ministorebackend.auth;

// US-30: кто сделал запрос из Mini App. Кладётся в SecurityContext по токену клиента.
public record ClientPrincipal(Long clientId) {
}
