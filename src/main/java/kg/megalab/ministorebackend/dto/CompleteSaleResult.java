package kg.megalab.ministorebackend.dto;

public record CompleteSaleResult(
        Long saleId,
        Long totalAmount,
        Long bonusSpent,
        Long earnedBonuses,
        Long debtId
) {
    public CompleteSaleResult(Long saleId, Long totalAmount, Long earnedBonuses) {
        this(saleId, totalAmount, 0L, earnedBonuses, null);
    }

    public CompleteSaleResult(Long saleId, Long totalAmount, Long earnedBonuses, Long debtId) {
        this(saleId, totalAmount, 0L, earnedBonuses, debtId);
    }
}