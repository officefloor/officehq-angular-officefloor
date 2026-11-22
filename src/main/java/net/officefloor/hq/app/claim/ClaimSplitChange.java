package net.officefloor.hq.app.claim;

import java.math.BigDecimal;

/** A validated split of a claim: the amount (more than 0.00, two decimals) split off. */
public record ClaimSplitChange(String sheetId, String user, BigDecimal amount) {
}
