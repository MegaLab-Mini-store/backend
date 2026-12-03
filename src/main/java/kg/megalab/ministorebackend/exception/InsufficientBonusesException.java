package kg.megalab.ministorebackend.exception;

import org.springframework.http.HttpStatus;

public class InsufficientBonusesException extends AppException {

    public InsufficientBonusesException(long available, long requested) {
        super(
                HttpStatus.CONFLICT,
                "Недостаточно бонусов",
                "INSUFFICIENT_BONUSES",
                "Недостаточно бонусов на балансе: доступно " + available + ", запрошено " + requested
        );
    }

    public InsufficientBonusesException(long requested) {
        super(
                HttpStatus.CONFLICT,
                "Недостаточно бонусов",
                "INSUFFICIENT_BONUSES",
                "Недостаточно бонусов на балансе для списания " + requested
        );
    }
}
