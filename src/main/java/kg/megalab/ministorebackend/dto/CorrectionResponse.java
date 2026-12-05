package kg.megalab.ministorebackend.dto;

public record CorrectionResponse(
        Long originalMovementId,
        Long productId,
        int originalQuantityChange,
        int correctQuantityChange,
        int appliedDelta,
        int stockAfter,
        String reason) {}
