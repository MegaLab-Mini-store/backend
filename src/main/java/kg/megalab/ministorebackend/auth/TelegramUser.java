package kg.megalab.ministorebackend.auth;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

// US-30: пользователь Telegram из поля user внутри initData
@JsonIgnoreProperties(ignoreUnknown = true)
public record TelegramUser(
        @JsonProperty("id") Long id,
        @JsonProperty("first_name") String firstName,
        @JsonProperty("last_name") String lastName,
        @JsonProperty("username") String username
) {}
