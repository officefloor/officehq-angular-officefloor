package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A claim as stored: made by a person on a sheet. {@code settledDue} is the due fixed when settled, else null.
 *  {@code openedBy} is the user who opened it, else null. */
public record Claim(long id, String sheetId, long personId, BigDecimal amount, LocalDate date, String note, ClaimStatus status,
        Long number, BigDecimal settledDue, String openedBy) {
}
