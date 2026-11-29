package kg.megalab.ministorebackend.exception;

import org.springframework.http.HttpStatus;

// US-30: карточка клиента отключена (is_active = false), входить в Mini App нельзя
public class ClientDisabledException extends AppException {

    public ClientDisabledException() {
        super(HttpStatus.FORBIDDEN, "Клиент отключён", "CLIENT_DISABLED",
                "Карточка клиента отключена, обратитесь в магазин");
    }
}
