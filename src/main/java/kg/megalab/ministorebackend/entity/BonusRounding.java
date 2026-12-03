package kg.megalab.ministorebackend.entity;

import java.math.RoundingMode; // US-28

public enum BonusRounding {
    FLOOR(RoundingMode.FLOOR),    // вниз
    CEIL(RoundingMode.CEILING),   // US-28: вверх
    ROUND(RoundingMode.HALF_UP);  // US-28: до ближайшего, ровно половина - вверх

    private final RoundingMode mode; // US-28

    BonusRounding(RoundingMode mode) { // US-28
        this.mode = mode;
    }

    public RoundingMode mode() { // US-28
        return mode;
    }
}
