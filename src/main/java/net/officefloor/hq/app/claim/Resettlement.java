package net.officefloor.hq.app.claim;

import java.math.BigDecimal;

/** The settled due of a claim before and after a status change (null for none, n/a); re-settling reports both. */
public record Resettlement(BigDecimal old, BigDecimal now) {

    String tail() {
        return " old=" + money(old) + " new=" + money(now);
    }

    private static String money(BigDecimal value) {
        return value == null ? "n/a" : value.setScale(2).toPlainString();
    }
}
