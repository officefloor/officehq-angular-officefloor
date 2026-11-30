package net.officefloor.hq.app.claim;

import java.math.BigDecimal;

/** A checked share of a claim: by the user, with the person, for the share percent (two decimals). */
public record ValidShare(String sheetId, String user, long personId, BigDecimal share) {
}
