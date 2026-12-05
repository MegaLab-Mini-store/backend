package kg.megalab.ministorebackend.exception;

import org.springframework.http.HttpStatus;

public class OperationAlreadyCorrectedException extends AppException {
    public OperationAlreadyCorrectedException(Long movementId) {
        super(
                HttpStatus.CONFLICT,
                "Операция уже скорректирована",
                "ALREADY_CORRECTED",
                "Операция №" + movementId + " уже имеет корректировку"
        );
    }
}