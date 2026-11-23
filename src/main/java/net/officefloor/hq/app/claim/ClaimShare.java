package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** A person's share of a claim's due: a percent (two decimals, more than 0.00). */
public record ClaimShare(long personId, BigDecimal share) {

    /** The holder's part of a claim's due: the due times the share divided by 100, rounded half to even (null due: null). */
    public BigDecimal partOf(BigDecimal due) {
        return due == null ? null : due.multiply(share).movePointLeft(2).setScale(2, RoundingMode.HALF_EVEN);
    }
}
