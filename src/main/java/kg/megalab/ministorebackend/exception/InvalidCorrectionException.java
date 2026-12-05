package kg.megalab.ministorebackend.exception;

import org.springframework.http.HttpStatus;

public class InvalidCorrectionException extends AppException {
    public InvalidCorrectionException(String message) {
        super(
                HttpStatus.BAD_REQUEST,
                "Некорректная корректировка",
                "INVALID_CORRECTION",
                message
        );
    }
}