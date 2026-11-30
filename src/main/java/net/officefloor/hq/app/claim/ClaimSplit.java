package net.officefloor.hq.app.claim;

import java.math.BigDecimal;

/** A validated split: the user asking for it and the amount (two decimals) split off the claim. */
public record ClaimSplit(String user, BigDecimal amount) {
}
