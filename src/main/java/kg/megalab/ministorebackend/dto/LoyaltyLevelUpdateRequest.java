// US-26
package kg.megalab.ministorebackend.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// Новые условия уровня от владельца. PUT = заменить целиком, поэтому оба поля обязательны.
// Процент в сотых долях: 100 = 1%, допустимо от 0 до 10000 (0-100%), как CHECK в базе (V6).
public record LoyaltyLevelUpdateRequest(
        @NotBlank(message = "Укажите название уровня")
        @Size(max = 255, message = "Название уровня не длиннее 255 символов")
        String name,

        @NotNull(message = "Укажите процент кэшбэка")
        @Min(value = 0, message = "Процент кэшбэка не может быть меньше 0")
        @Max(value = 10000, message = "Процент кэшбэка не может быть больше 100% (10000)")
        Integer cashbackPercentage
) {
}
