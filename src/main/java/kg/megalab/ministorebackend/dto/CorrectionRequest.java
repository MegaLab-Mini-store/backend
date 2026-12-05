package kg.megalab.ministorebackend.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CorrectionRequest(
        @NotNull Long movementId,
        @NotNull Integer correctQuantityChange,
        @NotNull CorrectionReason reason,
        @Size(max = 150) String comment) {}