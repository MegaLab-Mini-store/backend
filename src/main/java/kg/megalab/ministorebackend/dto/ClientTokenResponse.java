package kg.megalab.ministorebackend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

// US-30: ответ на вход клиента через Telegram
public record ClientTokenResponse(
        @JsonProperty("access_token") String accessToken,
        @JsonProperty("token_type") String tokenType,
        @JsonProperty("expires_in") long expiresIn
) {
    public static ClientTokenResponse bearer(String accessToken, long expiresIn) {
        return new ClientTokenResponse(accessToken, "bearer", expiresIn);
    }
}
