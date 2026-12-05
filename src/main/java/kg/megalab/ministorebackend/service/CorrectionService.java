package kg.megalab.ministorebackend.service;

import kg.megalab.ministorebackend.dto.CorrectionReason;
import kg.megalab.ministorebackend.dto.CorrectionRequest;
import kg.megalab.ministorebackend.dto.CorrectionResponse;
import kg.megalab.ministorebackend.dto.OperationType;
import kg.megalab.ministorebackend.exception.InvalidCorrectionException;
import kg.megalab.ministorebackend.exception.OperationAlreadyCorrectedException;
import kg.megalab.ministorebackend.exception.ResourceNotFoundException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CorrectionService {

    private record Original(Long productId, String operationType, int quantityChange) {}

    private final JdbcClient jdbc;
    private final StockService stockService;

    public CorrectionService(JdbcClient jdbc, StockService stockService) {
        this.jdbc = jdbc;
        this.stockService = stockService;
    }

    @Transactional
    public CorrectionResponse correct(CorrectionRequest req) {
        Original original = jdbc.sql("""
                SELECT product_id, operation_type, quantity_change
                  FROM inventory_movements WHERE id = :id
                """)
                .param("id", req.movementId())
                .query((rs, n) -> new Original(
                        rs.getLong("product_id"),
                        rs.getString("operation_type"),
                        rs.getInt("quantity_change")))
                .optional()
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Операция не найдена (id " + req.movementId() + ")"));

        if (OperationType.CORRECTION.name().equals(original.operationType())) {
            throw new InvalidCorrectionException("Корректировку нельзя исправлять повторно");
        }
        if (req.reason() == CorrectionReason.OTHER
                && (req.comment() == null || req.comment().isBlank())) {
            throw new InvalidCorrectionException("Для причины «Другое» укажите комментарий");
        }

        int correct = req.correctQuantityChange();
        int originalQty = original.quantityChange();
        if (correct != 0 && Integer.signum(correct) != Integer.signum(originalQty)) {
            throw new InvalidCorrectionException(
                    "Приход нельзя превратить в расход и наоборот. Укажите 0, чтобы полностью отменить операцию");
        }
        int delta = correct - originalQty;
        if (delta == 0) {
            throw new InvalidCorrectionException("Новое количество совпадает с исходным");
        }

        boolean alreadyCorrected = jdbc.sql("""
                SELECT EXISTS (SELECT 1 FROM inventory_movements
                                WHERE operation_type = 'CORRECTION'
                                  AND reference_id = :id AND product_id = :p)
                """)
                .param("id", req.movementId())
                .param("p", original.productId())
                .query(Boolean.class).single();
        if (alreadyCorrected) {
            throw new OperationAlreadyCorrectedException(req.movementId());
        }

        String reason = "Корректировка операции №" + req.movementId()
                + " (" + req.reason().label() + ")"
                + (req.comment() == null || req.comment().isBlank() ? "" : ": " + req.comment().trim());

        int stockAfter;
        try {
            stockAfter = stockService.apply(
                    original.productId(), delta, OperationType.CORRECTION, req.movementId(), reason);
        } catch (DuplicateKeyException e) {
            // две корректировки одной операции одновременно
            throw new OperationAlreadyCorrectedException(req.movementId());
        }

        return new CorrectionResponse(
                req.movementId(), original.productId(), originalQty, correct, delta, stockAfter, reason);
    }
}