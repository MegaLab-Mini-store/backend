package kg.megalab.ministorebackend.exception;

import org.springframework.http.HttpStatus;

public class BonusRedeemLimitExceededException extends AppException {

    public BonusRedeemLimitExceededException(long requested, long maxAllowed, int maxRedeemPercent) {
        super(
                HttpStatus.CONFLICT,
                "Превышен лимит списания бонусов",
                "BONUS_REDEEM_LIMIT_EXCEEDED",
                "Нельзя списать " + requested + " бонусов: максимум " + maxAllowed
                        + " (" + formatPercent(maxRedeemPercent) + "% от суммы чека)"
        );
    }

    private static String formatPercent(int hundredths) {
        if (hundredths % 100 == 0) {
            return String.valueOf(hundredths / 100);
        }
        return String.format("%.2f", hundredths / 100.0);
    }
}
