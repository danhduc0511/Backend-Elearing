package vn.elearning.backend_elearing.analytics.support;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class StatsMath {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private StatsMath() {
    }

    // part / whole × 100, làm tròn 2 chữ số; whole = 0 thì null
    public static BigDecimal percent(long part, long whole) {
        if (whole <= 0) {
            return null;
        }
        return BigDecimal.valueOf(part).multiply(HUNDRED).divide(BigDecimal.valueOf(whole), 2, RoundingMode.HALF_UP);
    }

    // Làm tròn 2 chữ số, giữ null
    public static BigDecimal scale(BigDecimal value) {
        return value == null ? null : value.setScale(2, RoundingMode.HALF_UP);
    }
}
