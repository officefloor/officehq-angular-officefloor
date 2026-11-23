package net.officefloor.hq.app.claim;

import java.math.BigDecimal;

/** A validated share of a claim: the person to share it with and their share (more than 0.00, two decimals). */
public record ClaimShareChange(String sheetId, String user, long personId, BigDecimal share) {
}
