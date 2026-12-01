package net.officefloor.hq.app.claim;

import java.math.BigDecimal;

/** A validated claim line: the user adding it, its trimmed label, its quantity (1 or more) and unit amount. */
public record ClaimLine(String user, String label, int qty, BigDecimal unit) {
}
