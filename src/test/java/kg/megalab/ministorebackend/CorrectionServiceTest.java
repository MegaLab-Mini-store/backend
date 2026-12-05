package kg.megalab.ministorebackend;

import kg.megalab.ministorebackend.dto.CorrectionReason;
import kg.megalab.ministorebackend.dto.CorrectionRequest;
import kg.megalab.ministorebackend.dto.CorrectionResponse;
import kg.megalab.ministorebackend.dto.OperationType;
import kg.megalab.ministorebackend.exception.InsufficientStockException;
import kg.megalab.ministorebackend.exception.InvalidCorrectionException;
import kg.megalab.ministorebackend.exception.OperationAlreadyCorrectedException;
import kg.megalab.ministorebackend.service.CorrectionService;
import kg.megalab.ministorebackend.service.StockService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CorrectionServiceTest {

    @Autowired CorrectionService corrections;
    @Autowired StockService stock;
    @Autowired JdbcClient jdbc;
    @Autowired TransactionTemplate tx;

    long productId;
    long deliveryMovementId;
    long saleMovementId;

    @BeforeEach
    void setUp() {
        productId = jdbc.sql("""
                INSERT INTO products (barcode, name, purchase_price, sale_price, stock_quantity, updated_at)
                VALUES (:b, 'Корректировка', 100, 150, 0, now()) RETURNING id
                """).param("b", "CORR-" + System.nanoTime()).query(Long.class).single();

        // приёмка +10, продажа -4: остаток 6
        tx.executeWithoutResult(s -> stock.apply(productId, 10, OperationType.DELIVERY, 1L, "Приёмка №1"));
        tx.executeWithoutResult(s -> stock.apply(productId, -4, OperationType.SALE, 2L, "Продажа №2"));

        deliveryMovementId = movementId("DELIVERY");
        saleMovementId = movementId("SALE");
    }

    private long movementId(String type) {
        return jdbc.sql("SELECT id FROM inventory_movements WHERE product_id = :p AND operation_type = :t")
                .param("p", productId).param("t", type).query(Long.class).single();
    }

    private int stockOf() {
        return jdbc.sql("SELECT stock_quantity FROM products WHERE id = :id")
                .param("id", productId).query(Integer.class).single();
    }

    private long movementsCount() {
        return jdbc.sql("SELECT COUNT(*) FROM inventory_movements WHERE product_id = :id")
                .param("id", productId).query(Long.class).single();
    }

    @Test
    void correction_creates_new_record_and_keeps_original() {
        // приёмка записана как +10, а должна быть +8
        CorrectionResponse r = corrections.correct(new CorrectionRequest(
                deliveryMovementId, 8, CorrectionReason.ENTRY_ERROR, "ошибка ввода"));

        assertEquals(-2, r.appliedDelta());
        assertEquals(4, stockOf());
        assertEquals(3, movementsCount());

        int originalQty = jdbc.sql("SELECT quantity_change FROM inventory_movements WHERE id = :id")
                .param("id", deliveryMovementId).query(Integer.class).single();
        assertEquals(10, originalQty);

        String reason = jdbc.sql("""
                SELECT reason FROM inventory_movements
                 WHERE operation_type = 'CORRECTION' AND reference_id = :id
                """).param("id", deliveryMovementId).query(String.class).single();
        assertEquals(true, reason.contains("Ошибка ввода"));
    }

    @Test
    void sale_correction_returns_goods_to_stock() {
        // продажа записана как -4, а должна быть -3
        corrections.correct(new CorrectionRequest(
                saleMovementId, -3, CorrectionReason.ENTRY_ERROR, null));
        assertEquals(7, stockOf());
    }

    @Test
    void same_operation_cannot_be_corrected_twice() {
        corrections.correct(new CorrectionRequest(deliveryMovementId, 9, CorrectionReason.RECOUNT, null));
        assertThrows(OperationAlreadyCorrectedException.class, () ->
                corrections.correct(new CorrectionRequest(deliveryMovementId, 8, CorrectionReason.RECOUNT, null)));
        assertEquals(5, stockOf());
    }

    @Test
    void correction_cannot_make_stock_negative() {
        // продажа -4 исправляется на -20: нужно списать ещё 16, а на складе 6
        assertThrows(InsufficientStockException.class, () ->
                corrections.correct(new CorrectionRequest(saleMovementId, -20, CorrectionReason.ENTRY_ERROR, null)));
        assertEquals(6, stockOf());
        assertEquals(2, movementsCount());
    }

    @Test
    void invalid_requests_are_rejected() {
        // совпадает с исходным
        assertThrows(InvalidCorrectionException.class, () ->
                corrections.correct(new CorrectionRequest(deliveryMovementId, 10, CorrectionReason.ENTRY_ERROR, null)));
        // приход нельзя сделать расходом
        assertThrows(InvalidCorrectionException.class, () ->
                corrections.correct(new CorrectionRequest(deliveryMovementId, -5, CorrectionReason.ENTRY_ERROR, null)));
        // «Другое» без комментария
        assertThrows(InvalidCorrectionException.class, () ->
                corrections.correct(new CorrectionRequest(deliveryMovementId, 9, CorrectionReason.OTHER, " ")));
        assertEquals(6, stockOf());
    }
}