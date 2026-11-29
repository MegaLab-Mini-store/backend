package kg.megalab.ministorebackend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import kg.megalab.ministorebackend.entity.Client;

// US-30: профиль клиента для Mini App. Только то, что нужно экрану клиента.
public record MyProfileResponse(
        @JsonProperty("client_code") String clientCode,
        @JsonProperty("name") String name,
        @JsonProperty("bonus_balance") Long bonusBalance,
        @JsonProperty("level") Level level
) {
    public record Level(
            @JsonProperty("name") String name,
            @JsonProperty("cashback_percentage") Integer cashbackPercentage
    ) {
    }

    public static MyProfileResponse from(Client client) {
        return new MyProfileResponse(
                client.getClientCode(),
                client.getName(),
                client.getBonusBalance(),
                new Level(client.getLoyaltyLevel().getName(), client.getLoyaltyLevel().getCashbackPercentage())
        );
    }
}
