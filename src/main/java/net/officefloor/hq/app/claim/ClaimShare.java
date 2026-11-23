package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** A person's share of a claim's due: a percent (two decimals, more than 0.00). */
public record ClaimShare(long personId, BigDecimal share) {

    /** The holder's part of a claim's due: the due times the share divided by 100, rounded half to even (null due: null). */
    public BigDecimal partOf(BigDecimal due) {
        return due == null ? null : due.multiply(share).movePointLeft(2).setScale(2, RoundingMode.HALF_EVEN);
    }

    /**
     * The holder's live part of a claim: the amount times the share divided by 100, times the rate of the holder's own
     * grade in force on the claim's date divided by 100, rounded with {@code mode} (0.00 when that grade has no rate).
     */
    public BigDecimal partOf(BigDecimal amount, BigDecimal ratePct, RoundingMode mode) {
        if (ratePct == null) {
            return BigDecimal.ZERO.setScale(2);
        }
        return amount.multiply(share).multiply(ratePct).movePointLeft(4).setScale(2, mode);
    }
}
