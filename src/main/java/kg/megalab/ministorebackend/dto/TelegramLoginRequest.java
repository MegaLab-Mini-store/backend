package kg.megalab.ministorebackend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

// US-30: тело запроса входа. init_data - строка Telegram.WebApp.initData как есть.
public record TelegramLoginRequest(
        @JsonProperty("init_data") String initData
) {
}
