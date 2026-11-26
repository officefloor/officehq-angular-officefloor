package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;

/** A validated claim line: label trimmed and not blank, quantity a whole number at least 1, unit amount with two
 *  decimals, not negative. */
public record ValidClaimLine(String label, int qty, BigDecimal unit) {
}
