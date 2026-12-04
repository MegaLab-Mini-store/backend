package kg.megalab.ministorebackend.dto;

import java.util.List;

public record SaleCalculationResponse(
        List<SaleItemResponse> items,
        Long totalAmount,
        ClientResponse client,
        Long maxBonusSpend, // максимум по балансу и лимиту 50%
        Long bonusSpent,    // сколько спишется с учётом запроса
        Long paidAmount     // итого к оплате деньгами
) {
    public SaleCalculationResponse(List<SaleItemResponse> items, Long totalAmount, ClientResponse client) {
        this(items, totalAmount, client, 0L, 0L, totalAmount);
    }
}
