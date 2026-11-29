package net.officefloor.hq.app.claim;

import java.math.BigDecimal;

/** A checked split of a claim: the amount, above 0.00, to split off. */
public record ValidSplit(String sheetId, String user, BigDecimal amount) {
}
