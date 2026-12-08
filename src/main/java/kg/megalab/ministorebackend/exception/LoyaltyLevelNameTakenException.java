// US-26
package kg.megalab.ministorebackend.exception;

import org.springframework.http.HttpStatus;

// Название уровня уже занято другим уровнем -> 409
public class LoyaltyLevelNameTakenException extends AppException {
    public LoyaltyLevelNameTakenException(String name) {
        super(
                HttpStatus.CONFLICT,
                "Название уровня занято",
                "LOYALTY_LEVEL_NAME_TAKEN",
                String.format("Уровень с названием '%s' уже есть", name)
        );
    }
}
