package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A checked add or edit of a claim; a null date means the sheet's today. */
public record ValidClaim(String sheetId, String user, BigDecimal amount, LocalDate date, String note) {
}
