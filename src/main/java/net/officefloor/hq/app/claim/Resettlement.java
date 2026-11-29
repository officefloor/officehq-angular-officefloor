package net.officefloor.hq.app.claim;

import java.math.BigDecimal;

/**
 * The settled due of a claim before and after a status change (null for none, n/a), and whether it was
 * settled before it; re-settling reports both figures, voiding a settled claim the figure it reversed.
 */
public record Resettlement(BigDecimal old, BigDecimal now, boolean wasSettled) {

    String tail() {
        return " old=" + money(old) + " new=" + money(now);
    }

    /** The frozen figure a voided settled claim took out of the totals. */
    String reversedTail() {
        return " reversed=" + money(old);
    }

    private static String money(BigDecimal value) {
        return value == null ? "n/a" : value.setScale(2).toPlainString();
    }
}
