package net.officefloor.hq.app.claim;

import java.math.BigDecimal;

/** A validated share: the user sharing, the person to share with and the share percent (two decimals, above 0.00). */
public record ClaimShareChange(String user, long personId, BigDecimal share) {
}
