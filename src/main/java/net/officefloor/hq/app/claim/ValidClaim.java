package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A validated claim body: its date is null when the sheet's today is to be taken; corrects is the
 * number of the claim a correction (a negative amount) corrects, null for any other claim.
 */
public record ValidClaim(String user, BigDecimal amount, LocalDate date, String note, Integer corrects) {
}
