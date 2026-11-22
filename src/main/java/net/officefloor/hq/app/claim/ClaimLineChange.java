package net.officefloor.hq.app.claim;

import java.math.BigDecimal;

/** A validated claim line: its label trimmed and not empty, a whole quantity of at least 1, a unit amount with two decimals. */
public record ClaimLineChange(String sheetId, String user, String label, int qty, BigDecimal unit) {
}
