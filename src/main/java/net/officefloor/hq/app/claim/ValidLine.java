package net.officefloor.hq.app.claim;

import java.math.BigDecimal;

/** A checked line to add to a claim: its label trimmed, a quantity of at least 1, a unit amount with two decimals. */
public record ValidLine(String sheetId, String user, String label, int qty, BigDecimal unit) {
}
