package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** The sheet's rounding mode setting, stored as a dated setting by code: 1 half-up, 2 half-even (null: none). */
final class RoundingSetting {
    static final String HALF_UP = "half-up";
    static final String HALF_EVEN = "half-even";

    private RoundingSetting() {
    }

    /** The stored code of a mode's text, or null when it is not a rounding mode. */
    static BigDecimal code(String text) {
        return HALF_UP.equals(text) ? BigDecimal.ONE : HALF_EVEN.equals(text) ? BigDecimal.valueOf(2) : null;
    }

    static RoundingMode mode(BigDecimal code) {
        if (code == null) {
            return null;
        }
        return code.intValue() == 1 ? RoundingMode.HALF_UP : code.intValue() == 2 ? RoundingMode.HALF_EVEN : null;
    }

    /** The mode as shown and audited: half-up or half-even, blank for none. */
    static String text(BigDecimal code) {
        RoundingMode m = mode(code);
        return m == RoundingMode.HALF_UP ? HALF_UP : m == RoundingMode.HALF_EVEN ? HALF_EVEN : "";
    }
}
