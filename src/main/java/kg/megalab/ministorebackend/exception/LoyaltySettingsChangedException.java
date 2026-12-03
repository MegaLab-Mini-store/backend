// US-28
package kg.megalab.ministorebackend.exception;

import org.springframework.http.HttpStatus;

// Два сохранения правил одновременно: второе проигрывает (@Version в LoyaltySettings)
public class LoyaltySettingsChangedException extends AppException {

    public LoyaltySettingsChangedException() {
        super(HttpStatus.CONFLICT, "Правила уже изменены", "LOYALTY_SETTINGS_CHANGED",
                "Правила бонусов только что изменили с другого устройства, откройте их заново");
    }
}
