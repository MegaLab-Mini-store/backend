package kg.megalab.ministorebackend.exception;

import org.springframework.http.HttpStatus;

// US-30: данные входа из Telegram не прошли проверку (подделка или устарели)
public class TelegramAuthException extends AppException {

    public static final String INVALID = "TELEGRAM_INIT_DATA_INVALID";
    public static final String EXPIRED = "TELEGRAM_INIT_DATA_EXPIRED";

    public TelegramAuthException(String errorCode, String message) {
        super(HttpStatus.UNAUTHORIZED, "Вход через Telegram не удался", errorCode, message);
    }
}
